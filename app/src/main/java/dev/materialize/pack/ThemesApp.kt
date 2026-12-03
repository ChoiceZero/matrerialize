package dev.materialize.pack

import android.content.ComponentName
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import java.io.File

/** What happened when a theme was handed to the HyperOS/MIUI Themes app. */
sealed interface ThemeHandoff {
    /** The Themes app opened on the theme, ready to apply. */
    data class Opened(val savedTo: String) : ThemeHandoff
    /** The direct entry point is missing; the Themes app opened and the file waits in Downloads. */
    data class ImportByHand(val savedTo: String) : ThemeHandoff
}

/**
 * Hands a `.mtz` to the HyperOS/MIUI Themes app. Its `ApplyThemeForScreenshot` activity is the
 * entry point theme tools use to apply a local file; it takes an absolute path that the Themes
 * app can read, so the file goes to the public Downloads folder first.
 */
object ThemesApp {
    const val PACKAGE = "com.android.thememanager"
    private const val APPLY_ACTIVITY = "com.android.thememanager.ApplyThemeForScreenshot"

    fun handOff(context: Context, mtz: File): ThemeHandoff {
        val saved = saveToDownloads(context, mtz)
        val apply = Intent()
            .setComponent(ComponentName(PACKAGE, APPLY_ACTIVITY))
            .putExtra("theme_file_path", saved.absolutePath)
            .putExtra("api_called_from", PACKAGE)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        if (context.packageManager.resolveActivity(apply, 0) != null) {
            val opened = runCatching { context.startActivity(apply) }.isSuccess
            if (opened) return ThemeHandoff.Opened(displayPath(saved))
        }
        context.packageManager.getLaunchIntentForPackage(PACKAGE)?.let {
            runCatching { context.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        }
        return ThemeHandoff.ImportByHand(displayPath(saved))
    }

    private fun displayPath(file: File): String =
        file.absolutePath.removePrefix(Environment.getExternalStorageDirectory().absolutePath + "/")

    /** Replaces any earlier copy, so the Themes app always reads the latest build. */
    private fun saveToDownloads(context: Context, mtz: File): File {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            // Before Android 10, apps with storage access (the Themes app) can read this folder.
            val dir = checkNotNull(context.getExternalFilesDir(null)) { "shared storage is unavailable" }
            return mtz.copyTo(File(dir, mtz.name), overwrite = true)
        }
        val resolver = context.contentResolver
        val collection = MediaStore.Downloads.EXTERNAL_CONTENT_URI
        resolver.delete(
            collection,
            "${MediaStore.MediaColumns.DISPLAY_NAME} = ? AND ${MediaStore.MediaColumns.RELATIVE_PATH} = ?",
            arrayOf(mtz.name, Environment.DIRECTORY_DOWNLOADS + "/"),
        )
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, mtz.name)
            put(MediaStore.MediaColumns.MIME_TYPE, "application/octet-stream")
            put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val uri = checkNotNull(resolver.insert(collection, values)) { "couldn't save to Downloads" }
        checkNotNull(resolver.openOutputStream(uri)) { "couldn't save to Downloads" }.use { out ->
            mtz.inputStream().use { it.copyTo(out) }
        }
        resolver.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
        @Suppress("DEPRECATION") // The Themes app needs a real path, which only DATA gives.
        val path = resolver.query(uri, arrayOf(MediaStore.MediaColumns.DATA), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
        return File(path ?: File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), mtz.name).path)
    }
}
