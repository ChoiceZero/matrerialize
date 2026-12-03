package dev.materialize.pack

import android.content.Context
import dev.materialize.keep.ThemeKeeper
import java.io.File

/**
 * The last theme sent to the Themes app, kept in app storage so it can be applied again without
 * repainting: after Themes switched back to the default, after the user stopped Keep theme, or
 * just to reload it.
 */
object SavedTheme {
    private const val PREFS = "saved_theme"
    private const val KEY_METHOD = "method"
    private const val KEY_SENT_AT = "sent_at"

    /** Where [dev.materialize.pack.PackBuilder.buildTheme] writes the theme. */
    fun file(context: Context): File = File(File(context.filesDir, "theme"), MtzTheme.FILE_NAME)

    /** When a saved theme was last handed to Themes, or null if there is none to reapply. */
    fun sentAt(context: Context): Long? {
        if (!file(context).isFile) return null
        return prefs(context).getLong(KEY_SENT_AT, 0L).takeIf { it > 0 }
    }

    /** Records a handoff that opened Themes, and the way in that worked. */
    fun remember(context: Context, method: ApplyMethod) {
        prefs(context).edit()
            .putString(KEY_METHOD, method.name)
            .putLong(KEY_SENT_AT, System.currentTimeMillis())
            .apply()
    }

    private fun method(context: Context): ApplyMethod =
        prefs(context).getString(KEY_METHOD, null)
            ?.let { name -> ApplyMethod.entries.firstOrNull { it.name == name } }
            ?: ApplyMethod.Apply

    /**
     * Hands the saved theme to Themes again, the way that last worked, and turns Keep theme back
     * on. Null when no theme was sent yet.
     */
    fun reapply(context: Context): ThemeHandoff? {
        val file = file(context)
        if (sentAt(context) == null) return null
        val method = method(context)
        return ThemesApp.handOff(context, file, method).also { handoff ->
            if (handoff is ThemeHandoff.Opened) {
                remember(context, method)
                ThemeKeeper.start(context)
            }
        }
    }

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}

/** What to tell the user after a handoff. */
fun ThemeHandoff.message(reapplied: Boolean): String = when (this) {
    is ThemeHandoff.Opened -> if (reapplied) "Theme reapplied. If Themes asks, tap Apply." else "Theme sent. If Themes asks, tap Apply."
    is ThemeHandoff.Blocked -> if (themesUpdated) {
        "Themes refused the theme. Uninstall Themes updates, then try again."
    } else {
        "Themes refused the theme. Saved $savedTo."
    }
    is ThemeHandoff.NoThemesApp -> "This phone has no Themes app. Saved $savedTo."
    is ThemeHandoff.Downloaded -> if (opened) {
        "Saved $savedTo. Pick Themes or MTZ Tester to apply it."
    } else {
        "Saved $savedTo. No app on this phone opens it; try MTZ Tester."
    }
}
