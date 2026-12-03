package dev.materialize.launcher

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager

/** How icons get into a launcher, which decides the setup steps the app shows. */
enum class LauncherKind {
    /** Reads icon pack apps from its own settings (Nova, Lawnchair, Smart Launcher, ColorOS...). */
    IconPack,
    /** POCO Launcher and the HyperOS/MIUI launcher: icons only come from the Themes app. */
    Xiaomi,
    /** One UI Home: icon packs go through Good Lock's Theme Park. */
    Samsung,
    /** No icon pack support at all (Pixel Launcher). */
    Unsupported,
    /** Not one we know; it may or may not take icon packs. */
    Unknown,
}

data class HomeLauncher(val packageName: String?, val label: String?, val kind: LauncherKind) {
    companion object {
        /** The launcher the home button opens, or Unknown when the user hasn't picked one. */
        fun current(context: Context): HomeLauncher {
            val pm = context.packageManager
            val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
            val info = pm.resolveActivity(home, PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo
            // With no default set, Android resolves to its chooser, which isn't a launcher.
            val pkg = info?.packageName?.takeUnless { it == "android" || it.endsWith(".resolver") }
            val label = pkg?.let { runCatching { info.applicationInfo.loadLabel(pm).toString() }.getOrNull() }
            return HomeLauncher(pkg, label, kindOf(pkg))
        }

        fun kindOf(packageName: String?): LauncherKind = when (packageName) {
            null -> LauncherKind.Unknown
            in XIAOMI -> LauncherKind.Xiaomi
            in SAMSUNG -> LauncherKind.Samsung
            in UNSUPPORTED -> LauncherKind.Unsupported
            in ICON_PACK -> LauncherKind.IconPack
            else -> LauncherKind.Unknown
        }

        private val XIAOMI = setOf("com.mi.android.globallauncher", "com.miui.home")
        private val SAMSUNG = setOf("com.sec.android.app.launcher")
        private val UNSUPPORTED = setOf("com.google.android.apps.nexuslauncher")
        private val ICON_PACK = setOf(
            // First-party launchers with icon pack settings.
            "com.android.launcher", // ColorOS, OxygenOS 13+, realme UI
            "net.oneplus.launcher",
            "com.nothing.launcher",
            "com.motorola.launcher3",
            "com.sonymobile.home",
            "com.asus.launcher",
            // Third-party launchers.
            "app.lawnchair",
            "app.lawnchair.play",
            "ch.deletescape.lawnchair.plah",
            "com.teslacoilsw.launcher",
            "ginlemon.flowerfree",
            "ginlemon.flowerpro",
            "ginlemon.flowerpro.special",
            "bitpit.launcher",
            "com.microsoft.launcher",
            "de.mm20.launcher2.release",
            "projekt.launcher",
            "com.actionlauncher.playstore",
            "com.anddoes.launcher",
            "com.lge.launcher3",
            "com.gau.go.launcherex",
            "org.adw.launcher",
            "com.chrislacy.actionlauncher.pro",
            "com.ss.squarehome2",
            "com.anddoes.launcher.pro",
            "org.adwfreak.launcher",
            "ch.deletescape.lawnchair.ci",
        )
    }
}
