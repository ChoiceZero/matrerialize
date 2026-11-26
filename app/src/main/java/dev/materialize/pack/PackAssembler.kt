package dev.materialize.pack

import com.android.apksig.ApkSigner
import java.io.BufferedOutputStream
import java.io.File
import java.security.PrivateKey
import java.security.cert.X509Certificate
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

/**
 * Turns the template pack APK into the user's pack: swaps every icon PNG, bumps the version so
 * launchers notice the update, and signs the result. Pure JVM, so it is unit tested directly.
 */
object PackAssembler {
    private val ICON_ENTRY = Regex("""res/drawable-(night-)?nodpi(?:-v\d+)?/([a-z0-9_]+)\.png""")

    /** Written into the pack so the app can tell which settings an installed pack was built with. */
    const val CONFIG_ENTRY = "assets/materialize.json"
    const val CONFIG_ASSET = "materialize.json"

    data class IconSlot(val entryName: String, val iconId: String, val night: Boolean)

    fun iconSlots(template: File): List<IconSlot> = ZipFile(template).use { zip ->
        zip.entries().asSequence().mapNotNull { slotOf(it.name) }.toList()
    }

    /**
     * Writes an unsigned copy of [template] to [output]. Every entry is stored uncompressed (PNGs
     * and the resource table gain nothing from deflate); [sign] adds the 4-byte alignment Android
     * requires for stored entries.
     */
    fun assemble(
        template: File,
        output: File,
        versionCode: Int,
        extraEntries: Map<String, ByteArray> = emptyMap(),
        paintIcon: (IconSlot) -> ByteArray,
    ) {
        ZipFile(template).use { zip ->
            ZipOutputStream(BufferedOutputStream(output.outputStream())).use { out ->
                for (entry in zip.entries()) {
                    val name = entry.name
                    // Old signatures and build metadata don't belong in a re-signed APK.
                    if (entry.isDirectory || name.startsWith("META-INF/") || name in extraEntries) continue
                    val slot = slotOf(name)
                    val bytes = when {
                        slot != null -> paintIcon(slot)
                        name == "AndroidManifest.xml" ->
                            BinaryManifest.withVersionCode(zip.readBytes(entry), versionCode)
                        else -> zip.readBytes(entry)
                    }
                    out.putStored(name, bytes)
                }
                extraEntries.forEach { (name, bytes) -> out.putStored(name, bytes) }
            }
        }
    }

    /** APK Signature Scheme v2 (Android 7+), which is all a minSdk 26 APK needs. */
    fun sign(unsigned: File, signed: File, key: PrivateKey, certificate: X509Certificate) {
        val signer = ApkSigner.SignerConfig.Builder("materialize", key, listOf(certificate)).build()
        ApkSigner.Builder(listOf(signer))
            .setInputApk(unsigned)
            .setOutputApk(signed)
            .setV1SigningEnabled(false)
            .setV2SigningEnabled(true)
            .setV3SigningEnabled(false)
            .setCreatedBy("Materialize")
            .build()
            .sign()
    }

    private fun slotOf(name: String): IconSlot? = ICON_ENTRY.matchEntire(name)?.let {
        IconSlot(name, iconId = it.groupValues[2], night = it.groupValues[1].isNotEmpty())
    }

    private fun ZipFile.readBytes(entry: ZipEntry): ByteArray = getInputStream(entry).use { it.readBytes() }

    private fun ZipOutputStream.putStored(name: String, bytes: ByteArray) {
        val entry = ZipEntry(name).apply {
            method = ZipEntry.STORED
            size = bytes.size.toLong()
            compressedSize = bytes.size.toLong()
            crc = CRC32().apply { update(bytes) }.value
            time = FIXED_TIME
        }
        putNextEntry(entry)
        write(bytes)
        closeEntry()
    }

    private const val FIXED_TIME = 315532800000L // 1980-01-01, like AGP's reproducible zips
}
