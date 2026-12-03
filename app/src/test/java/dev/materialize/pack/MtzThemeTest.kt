package dev.materialize.pack

import dev.materialize.catalog.Catalog
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipInputStream

class MtzThemeTest {
    private fun entries(zip: ByteArray): Map<String, ByteArray> =
        ZipInputStream(ByteArrayInputStream(zip)).use { input ->
            generateSequence { input.nextEntry }.associate { it.name to input.readBytes() }
        }

    private fun theme(icons: List<Pair<String, ByteArray>>): Map<String, ByteArray> {
        val out = ByteArrayOutputStream()
        MtzTheme.write(out, "Materialize & co", icons)
        return entries(out.toByteArray())
    }

    @Test
    fun holdsADescriptionAndANestedIconsZip() {
        val mtz = theme(listOf("com.android.chrome/com.google.android.apps.chrome.Main" to byteArrayOf(1)))
        assertEquals(setOf("description.xml", "icons"), mtz.keys)
        val description = String(mtz.getValue("description.xml"))
        assertTrue(description, description.contains("<MIUI-Theme>"))
        assertTrue(description, description.contains("<uiVersion>15</uiVersion>"))
        assertTrue(description, description.contains("<title>Materialize &amp; co</title>"))
        assertEquals(
            setOf(
                "res/drawable-xxhdpi/com.google.android.apps.chrome.Main.png",
                "res/drawable-xxhdpi/com.android.chrome.png",
            ),
            entries(mtz.getValue("icons")).keys,
        )
    }

    @Test
    fun appsSharingAPackageKeepTheirOwnIconsAndTheFirstIsTheFallback() {
        val phone = byteArrayOf(1)
        val contacts = byteArrayOf(2)
        val icons = entries(
            theme(
                listOf(
                    "com.android.contacts/com.android.contacts.activities.TwelveKeyDialer" to phone,
                    "com.android.contacts/.activities.PeopleActivity" to contacts,
                ),
            ).getValue("icons"),
        )
        assertArrayEquals(phone, icons.getValue("res/drawable-xxhdpi/com.android.contacts.activities.TwelveKeyDialer.png"))
        assertArrayEquals(contacts, icons.getValue("res/drawable-xxhdpi/com.android.contacts.activities.PeopleActivity.png"))
        assertArrayEquals(phone, icons.getValue("res/drawable-xxhdpi/com.android.contacts.png"))
    }

    @Test
    fun everyCatalogComponentGetsAnIcon() {
        val all = Catalog.apps.flatMap { app -> app.components.map { it to app.id.toByteArray() } }
        val icons = entries(theme(all).getValue("icons"))
        for (app in Catalog.apps) {
            for (component in app.components) {
                val name = MtzTheme.entryNames(component).first()
                assertEquals(app.id, String(icons.getValue(name)))
            }
            for (pkg in app.packageNames) assertTrue(pkg, "${MtzTheme.ICON_DIR}$pkg.png" in icons)
        }
    }
}
