package dev.materialize.pack

import java.io.ByteArrayOutputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Writes an icons-only HyperOS/MIUI theme (`.mtz`). POCO Launcher and the HyperOS launcher don't
 * read icon pack apps; they only take icons from the Themes app, which applies these files.
 *
 * Layout: a zip with `description.xml` and `icons`, itself a zip of PNGs. Each icon is stored
 * under `<package>.<activity>.png`, so apps that share a package (Phone and Contacts in
 * `com.android.contacts`) get their own icon, and under `<package>.png` as the fallback the
 * launcher uses when no activity name matches. The first component listed for a package wins
 * the fallback.
 */
object MtzTheme {
    const val FILE_NAME = "Materialize.mtz"

    /** [icons] pairs a launcher component (`package/fully.qualified.Activity`) with its PNG. */
    fun write(out: OutputStream, title: String, icons: List<Pair<String, ByteArray>>) {
        ZipOutputStream(out).use { zip ->
            zip.putNextEntry(ZipEntry("description.xml"))
            zip.write(description(title).toByteArray(Charsets.UTF_8))
            zip.closeEntry()
            zip.putNextEntry(ZipEntry("icons"))
            zip.write(iconsZip(icons))
            zip.closeEntry()
        }
    }

    /** The names one component's icon is stored under, most specific first. */
    fun entryNames(component: String): List<String> {
        val pkg = component.substringBefore('/')
        val activity = component.substringAfter('/').let { if (it.startsWith('.')) pkg + it else it }
        return listOf("$pkg.$activity.png", "$pkg.png")
    }

    private fun iconsZip(icons: List<Pair<String, ByteArray>>): ByteArray {
        val bytes = ByteArrayOutputStream()
        ZipOutputStream(bytes).use { zip ->
            val written = HashSet<String>()
            for ((component, png) in icons) {
                for (name in entryNames(component)) {
                    if (!written.add(name)) continue
                    zip.putNextEntry(ZipEntry(name))
                    zip.write(png)
                    zip.closeEntry()
                }
            }
        }
        return bytes.toByteArray()
    }

    private fun description(title: String): String {
        val name = title.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
        return """
            <?xml version="1.0" encoding="utf-8"?>
            <theme>
                <title>$name</title>
                <author>Materialize</author>
                <designer>Materialize</designer>
                <version>1</version>
                <platform>2</platform>
                <description>Icons only, built by the Materialize app</description>
                <defaults>0</defaults>
                <hasWallpaper>false</hasWallpaper>
                <hasLockWallpaper>false</hasLockWallpaper>
            </theme>
        """.trimIndent()
    }
}
