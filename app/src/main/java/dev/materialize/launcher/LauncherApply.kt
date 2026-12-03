package dev.materialize.launcher

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager

/**
 * What to start in a launcher so it uses an icon pack. The intents are the ones icon pack
 * dashboards (CandyBar, Blueprint) send; launchers without one get their settings opened instead.
 */
sealed interface ApplyRequest {
    val launcherPackage: String

    /**
     * Starts [action] in the launcher (its launch intent when null), which switches to the pack.
     * Most launchers ask to confirm first.
     */
    data class Direct(
        override val launcherPackage: String,
        val action: String?,
        val extras: Map<String, String>,
        val className: String? = null,
    ) : ApplyRequest

    /** The launcher takes no apply intent: open its settings, where the user picks the pack. */
    data class Manual(override val launcherPackage: String, val settingsClass: String? = null) : ApplyRequest
}

/** A third-party launcher that takes icon packs, under any of its [packages]. */
data class SupportedLauncher(
    val name: String,
    val packages: List<String>,
    val request: (launcherPackage: String, pack: String) -> ApplyRequest,
)

enum class ApplyOutcome {
    /** The launcher got the pack; it may ask to confirm. */
    Sent,
    /** The launcher's settings (or the launcher) opened, for picking the pack there. */
    OpenedSettings,
    Failed,
}

/** A [SupportedLauncher] as found on this phone. */
data class LauncherOnPhone(val launcher: SupportedLauncher, val installedPackage: String?) {
    val installed: Boolean get() = installedPackage != null
}

object LauncherApply {
    val launchers: List<SupportedLauncher> = listOf(
        SupportedLauncher("Nova", listOf("com.teslacoilsw.launcher")) { l, pack ->
            ApplyRequest.Direct(
                l,
                "com.teslacoilsw.launcher.APPLY_ICON_THEME",
                mapOf(
                    "com.teslacoilsw.launcher.extra.ICON_THEME_TYPE" to "GO",
                    "com.teslacoilsw.launcher.extra.ICON_THEME_PACKAGE" to pack,
                ),
            )
        },
        SupportedLauncher("Lawnchair", listOf("app.lawnchair", "app.lawnchair.play")) { l, _ ->
            ApplyRequest.Manual(l, "app.lawnchair.ui.preferences.PreferenceActivity")
        },
        SupportedLauncher("Smart", listOf("ginlemon.flowerfree", "ginlemon.flowerpro", "ginlemon.flowerpro.special")) { l, pack ->
            ApplyRequest.Direct(l, "ginlemon.smartlauncher.setGSLTHEME", mapOf("package" to pack))
        },
        SupportedLauncher("Niagara", listOf("bitpit.launcher")) { l, pack ->
            ApplyRequest.Direct(l, "bitpit.launcher.APPLY_ICONS", mapOf("packageName" to pack))
        },
        SupportedLauncher("Kvaesitso", listOf("de.mm20.launcher2.release")) { l, _ -> ApplyRequest.Manual(l) },
        SupportedLauncher("Microsoft", listOf("com.microsoft.launcher")) { l, _ -> ApplyRequest.Manual(l) },
        SupportedLauncher("Action", listOf("com.actionlauncher.playstore", "com.chrislacy.actionlauncher.pro")) { l, pack ->
            ApplyRequest.Direct(l, action = null, extras = mapOf("apply_icon_pack" to pack))
        },
        SupportedLauncher("Square Home", listOf("com.ss.squarehome2")) { l, pack ->
            ApplyRequest.Direct(
                l,
                "com.ss.squarehome2.ACTION_APPLY_ICONPACK",
                mapOf("com.ss.squarehome2.EXTRA_ICONPACK" to pack),
                className = "com.ss.squarehome2.ApplyThemeActivity",
            )
        },
        SupportedLauncher("Hyperion", listOf("projekt.launcher")) { l, _ ->
            ApplyRequest.Manual(l, "projekt.launcher.activities.SettingsActivity")
        },
        SupportedLauncher("Apex", listOf("com.anddoes.launcher", "com.anddoes.launcher.pro")) { l, pack ->
            ApplyRequest.Direct(l, "com.anddoes.launcher.SET_THEME", mapOf("com.anddoes.launcher.THEME_PACKAGE_NAME" to pack))
        },
        SupportedLauncher("ADW", listOf("org.adw.launcher", "org.adwfreak.launcher")) { l, pack ->
            ApplyRequest.Direct(l, "org.adw.launcher.SET_THEME", mapOf("org.adw.launcher.theme.NAME" to pack))
        },
        SupportedLauncher("Lawnchair 2", listOf("ch.deletescape.lawnchair.plah", "ch.deletescape.lawnchair.ci")) { l, pack ->
            ApplyRequest.Direct(l, "ch.deletescape.lawnchair.APPLY_ICONS", mapOf("packageName" to pack))
        },
    )

    /** Every supported launcher, installed ones first, each with the package found on the phone. */
    fun onPhone(context: Context): List<LauncherOnPhone> {
        val pm = context.packageManager
        return launchers
            .map { launcher -> LauncherOnPhone(launcher, launcher.packages.firstOrNull { pm.isInstalled(it) }) }
            .sortedBy { !it.installed }
    }

    /** Hands [pack] to the launcher: through its apply intent, or else by opening its settings. */
    fun apply(context: Context, on: LauncherOnPhone, pack: String): ApplyOutcome {
        val pkg = on.installedPackage ?: return ApplyOutcome.Failed
        val request = on.launcher.request(pkg, pack)
        val launch = context.packageManager.getLaunchIntentForPackage(pkg)
        val direct = (request as? ApplyRequest.Direct)?.let { directIntent(it, launch) }
        return when {
            direct != null && context.tryStart(direct) -> ApplyOutcome.Sent
            settingsIntents(request, launch).any { context.tryStart(it) } -> ApplyOutcome.OpenedSettings
            else -> ApplyOutcome.Failed
        }
    }

    /** The apply intent, or null when it rides on a launch intent the launcher doesn't have. */
    private fun directIntent(request: ApplyRequest.Direct, launch: Intent?): Intent? {
        val pkg = request.launcherPackage
        val intent = when (request.action) {
            null -> launch?.let(::Intent) ?: return null
            else -> Intent(request.action).setPackage(pkg).apply { request.className?.let { setClassName(pkg, it) } }
        }
        request.extras.forEach { (key, value) -> intent.putExtra(key, value) }
        return intent
    }

    /**
     * Screens to open, in order, for picking the pack by hand: the known settings screen, the
     * launcher's settings through the standard action, then the launcher itself.
     */
    private fun settingsIntents(request: ApplyRequest, launch: Intent?): List<Intent> {
        val pkg = request.launcherPackage
        return listOfNotNull(
            (request as? ApplyRequest.Manual)?.settingsClass?.let { Intent(Intent.ACTION_MAIN).setClassName(pkg, it) },
            Intent(Intent.ACTION_APPLICATION_PREFERENCES).setPackage(pkg),
            launch,
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).setPackage(pkg),
        )
    }

    private fun Context.tryStart(intent: Intent): Boolean = try {
        startActivity(Intent(intent).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    } catch (_: ActivityNotFoundException) {
        false
    } catch (_: SecurityException) {
        // There, but not exported.
        false
    }

    private fun PackageManager.isInstalled(pkg: String): Boolean = try {
        getApplicationInfo(pkg, 0).enabled
    } catch (_: PackageManager.NameNotFoundException) {
        false
    }
}
