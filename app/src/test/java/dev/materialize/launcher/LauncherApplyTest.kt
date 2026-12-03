package dev.materialize.launcher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LauncherApplyTest {
    private fun request(name: String, pkg: String = launcher(name).packages.first()) =
        launcher(name).request(pkg, "dev.materialize.pack")

    private fun launcher(name: String) = LauncherApply.launchers.first { it.name == name }

    @Test
    fun novaGetsThePackThroughItsApplyIntent() {
        assertEquals(
            ApplyRequest.Direct(
                "com.teslacoilsw.launcher",
                "com.teslacoilsw.launcher.APPLY_ICON_THEME",
                mapOf(
                    "com.teslacoilsw.launcher.extra.ICON_THEME_TYPE" to "GO",
                    "com.teslacoilsw.launcher.extra.ICON_THEME_PACKAGE" to "dev.materialize.pack",
                ),
            ),
            request("Nova"),
        )
    }

    @Test
    fun actionLauncherTakesThePackOnItsLaunchIntent() {
        assertEquals(
            ApplyRequest.Direct(
                "com.chrislacy.actionlauncher.pro",
                null,
                mapOf("apply_icon_pack" to "dev.materialize.pack"),
            ),
            request("Action", "com.chrislacy.actionlauncher.pro"),
        )
    }

    @Test
    fun launchersWithoutAnApplyIntentOpenTheirSettings() {
        assertEquals(
            ApplyRequest.Manual("app.lawnchair.play", "app.lawnchair.ui.preferences.PreferenceActivity"),
            request("Lawnchair", "app.lawnchair.play"),
        )
        assertEquals(ApplyRequest.Manual("de.mm20.launcher2.release"), request("Kvaesitso"))
    }

    @Test
    fun everyLauncherAppliesToThePackageFoundOnThePhone() {
        LauncherApply.launchers.forEach { launcher ->
            launcher.packages.forEach { pkg ->
                assertEquals(pkg, launcher.request(pkg, "dev.materialize").launcherPackage)
            }
        }
    }

    @Test
    fun theSetupStepsKnowEveryLauncherInTheGrid() {
        val packages = LauncherApply.launchers.flatMap { it.packages }
        assertEquals(packages.size, packages.toSet().size)
        packages.forEach { pkg ->
            assertTrue(pkg, HomeLauncher.kindOf(pkg) == LauncherKind.IconPack)
        }
    }
}
