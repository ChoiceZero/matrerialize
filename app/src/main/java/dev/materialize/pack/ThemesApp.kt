package dev.materialize.pack

import android.content.ComponentName
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.Settings
import java.io.File

/** What happened when a theme was handed to the HyperOS/MIUI Themes app. */
sealed interface ThemeHandoff {
    /** The Themes app opened on the theme. It may still want a tap on Apply. */
    data class Opened(val savedTo: String) : ThemeHandoff
    /** The Themes app refused the theme (a store update usually closes its entry point). */
    data class Blocked(val savedTo: String, val themesUpdated: Boolean) : ThemeHandoff
    /** There is no Themes app on this phone. */
    data class NoThemesApp(val savedTo: String) : ThemeHandoff
}

/**
 * The two ways theme tools call the Themes app's entry point. MTZ Tester sends [Apply] by
 * default; [Legacy] is its other variant (a VIEW intent), which some Themes versions need.
 */
enum class ApplyMethod { Apply, Legacy }

/** Whether the Themes app can take a theme from Materialize right now. */
sealed interface ThemesState {
    data object Missing : ThemesState
    /** [updated]: a store update replaced the version the phone shipped with. */
    data class Open(val updated: Boolean) : ThemesState
    data class Closed(val updated: Boolean) : ThemesState
}

/**
 * Hands a `.mtz` to the HyperOS/MIUI Themes app through `ApplyThemeForScreenshot`, the entry
 * point theme tools such as MTZ Tester use to apply a local file. It takes an absolute path the
 * Themes app can read, so the file goes to the public Downloads folder first.
 *
 * Outside China this is the only way in: global Themes apps have no import button. Themes treats
 * such a theme as a trial and later reverts it; [dev.materialize.keep.ThemeKeeper] stops that.
 */
object ThemesApp {
    const val PACKAGE = "com.android.thememanager"
    const val APPLY_ACTIVITY = "com.android.thememanager.ApplyThemeForScreenshot"

    /** The extras MTZ Tester sends, for each [method] (read from its version 26.2.1). */
    fun applyExtras(themePath: String, method: ApplyMethod): Map<String, Any> = buildMap {
        put("api_called_from", PACKAGE)
        put("theme_file_path", themePath)
        when (method) {
            ApplyMethod.Apply -> put("ver2_step", "ver2_step_apply")
            ApplyMethod.Legacy -> put("RestorFromConfigurationChange", false)
        }
    }

    fun applyIntent(themePath: String, method: ApplyMethod): Intent {
        val intent = Intent()
            .setComponent(ComponentName(PACKAGE, APPLY_ACTIVITY))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (method == ApplyMethod.Legacy) intent.action = Intent.ACTION_VIEW
        for ((key, value) in applyExtras(themePath, method)) {
            when (value) {
                is String -> intent.putExtra(key, value)
                is Boolean -> intent.putExtra(key, value)
            }
        }
        return intent
    }

    fun state(context: Context): ThemesState {
        val pm = context.packageManager
        val app = try {
            pm.getApplicationInfo(PACKAGE, 0)
        } catch (_: PackageManager.NameNotFoundException) {
            return ThemesState.Missing
        }
        val updated = app.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP != 0
        val entry = pm.resolveActivity(applyIntent("", ApplyMethod.Apply), 0)?.activityInfo
        return if (entry != null && entry.exported && entry.enabled) ThemesState.Open(updated) else ThemesState.Closed(updated)
    }

    fun handOff(context: Context, mtz: File, method: ApplyMethod): ThemeHandoff {
        val saved = saveToDownloads(context, mtz)
        val shown = displayPath(saved)
        return when (val state = state(context)) {
            ThemesState.Missing -> ThemeHandoff.NoThemesApp(shown)
            is ThemesState.Closed -> ThemeHandoff.Blocked(shown, state.updated)
            is ThemesState.Open -> {
                val opened = runCatching { context.startActivity(applyIntent(saved.absolutePath, method)) }.isSuccess
                if (opened) ThemeHandoff.Opened(shown) else ThemeHandoff.Blocked(shown, state.updated)
            }
        }
    }

    /** The Themes app's system page, where "Uninstall updates" brings the entry point back. */
    fun detailsIntent(): Intent =
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$PACKAGE"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    private fun displayPath(file: File): String =
        file.absolutePath.removePrefix(Environment.getExternalStorageDirectory().absolutePath + "/")

    /** Replaces this app's earlier copies, so the Themes app always reads the latest build. */
    private fun saveToDownloads(context: Context, mtz: File): File {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            // Before Android 10, apps with storage access (the Themes app) can read this folder.
            val dir = checkNotNull(context.getExternalFilesDir(null)) { "shared storage is unavailable" }
            return mtz.copyTo(File(dir, mtz.name), overwrite = true)
        }
        val resolver = context.contentResolver
        val collection = MediaStore.Downloads.EXTERNAL_CONTENT_URI
        // Also the "Materialize (1).mtz" copies MediaStore names when the plain name is taken
        // (by a copy an earlier install left behind). Android 10+ only lets an app delete its
        // own files, so other apps' downloads are safe.
        resolver.delete(
            collection,
            "${MediaStore.MediaColumns.DISPLAY_NAME} LIKE ? AND ${MediaStore.MediaColumns.RELATIVE_PATH} = ?",
            arrayOf(mtz.nameWithoutExtension + "%." + mtz.extension, Environment.DIRECTORY_DOWNLOADS + "/"),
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
