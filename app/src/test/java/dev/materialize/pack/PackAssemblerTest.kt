package dev.materialize.pack

import com.android.apksig.ApkVerifier
import dev.materialize.catalog.Catalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.KeyStore
import java.security.PrivateKey
import java.security.cert.X509Certificate
import java.util.zip.ZipFile

class PackAssemblerTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private val template = File(checkNotNull(System.getProperty("materialize.template")) {
        "run through Gradle, which passes the template APK path"
    })

    @Test
    fun templateHasALightAndANightSlotForEveryApp() {
        val slots = PackAssembler.iconSlots(template)
        val expected = Catalog.apps.map { it.id }.toSet()
        assertEquals(expected, slots.filterNot { it.night }.map { it.iconId }.toSet())
        assertEquals(expected, slots.filter { it.night }.map { it.iconId }.toSet())
    }

    @Test
    fun repaintsIconsBumpsVersionAndSignsAnAlignedApk() {
        val unsigned = tmp.newFile("unsigned.apk")
        val signed = tmp.newFile("signed.apk")
        PackAssembler.assemble(
            template, unsigned, versionCode = 424242,
            extraEntries = mapOf(PackAssembler.CONFIG_ENTRY to """{"ok":true}""".toByteArray()),
        ) { slot -> "painted ${slot.entryName}".toByteArray() }

        val (key, certificate) = testKey()
        PackAssembler.sign(unsigned, signed, key, certificate)

        val verification = ApkVerifier.Builder(signed).build().verify()
        assertTrue(verification.errors.toString(), verification.isVerified)
        assertTrue(verification.isVerifiedUsingV2Scheme)

        ZipFile(signed).use { zip ->
            val slots = PackAssembler.iconSlots(signed)
            assertEquals(Catalog.apps.size * 2, slots.size)
            for (slot in slots) {
                val bytes = zip.getInputStream(zip.getEntry(slot.entryName)).use { it.readBytes() }
                assertEquals("painted ${slot.entryName}", String(bytes))
            }
            val manifest = zip.getInputStream(zip.getEntry("AndroidManifest.xml")).use { it.readBytes() }
            assertEquals(424242, BinaryManifest.versionCode(manifest))
            val stamp = zip.getInputStream(zip.getEntry(PackAssembler.CONFIG_ENTRY)).use { it.readBytes() }
            assertEquals("""{"ok":true}""", String(stamp))
            assertTrue(zip.getEntry("resources.arsc") != null)
        }
        assertStoredEntriesAligned(signed.readBytes())
    }

    @Test
    fun versionCodePatchKeepsManifestSize() {
        val manifest = ZipFile(template).use { zip ->
            zip.getInputStream(zip.getEntry("AndroidManifest.xml")).use { it.readBytes() }
        }
        assertEquals(1, BinaryManifest.versionCode(manifest))
        val patched = BinaryManifest.withVersionCode(manifest, 7)
        assertEquals(manifest.size, patched.size)
        assertEquals(7, BinaryManifest.versionCode(patched))
    }

    /** Android refuses APKs whose uncompressed entries (resources.arsc above all) aren't 4-byte aligned. */
    private fun assertStoredEntriesAligned(apk: ByteArray) {
        val buf = ByteBuffer.wrap(apk).order(ByteOrder.LITTLE_ENDIAN)
        var eocd = apk.size - 22
        while (buf.getInt(eocd) != 0x06054b50) eocd--
        val entries = buf.getShort(eocd + 10).toInt() and 0xFFFF
        var cd = buf.getInt(eocd + 16)
        repeat(entries) {
            check(buf.getInt(cd) == 0x02014b50)
            val method = buf.getShort(cd + 10).toInt()
            val nameLength = buf.getShort(cd + 28).toInt() and 0xFFFF
            val extraLength = buf.getShort(cd + 30).toInt() and 0xFFFF
            val commentLength = buf.getShort(cd + 32).toInt() and 0xFFFF
            val local = buf.getInt(cd + 42)
            val name = String(apk, cd + 46, nameLength)
            if (method == 0) {
                val dataStart = local + 30 + (buf.getShort(local + 26).toInt() and 0xFFFF) +
                    (buf.getShort(local + 28).toInt() and 0xFFFF)
                assertEquals("$name is not 4-byte aligned", 0, dataStart % 4)
            }
            cd += 46 + nameLength + extraLength + commentLength
        }
    }

    private fun testKey(): Pair<PrivateKey, X509Certificate> {
        val store = File(tmp.root, "test.p12")
        val keytool = File(System.getProperty("java.home"), "bin/keytool").path
        val process = ProcessBuilder(
            keytool, "-genkeypair", "-keystore", store.path, "-storetype", "PKCS12",
            "-storepass", "password", "-alias", "pack", "-keyalg", "RSA", "-keysize", "2048",
            "-dname", "CN=Materialize Test", "-validity", "3650",
        ).redirectErrorStream(true).start()
        val output = process.inputStream.bufferedReader().readText()
        check(process.waitFor() == 0) { "keytool failed: $output" }
        val keyStore = KeyStore.getInstance("PKCS12").apply {
            store.inputStream().use { load(it, "password".toCharArray()) }
        }
        val key = keyStore.getKey("pack", "password".toCharArray()) as PrivateKey
        return key to keyStore.getCertificate("pack") as X509Certificate
    }
}
