package dev.materialize.launcher

import org.junit.Assert.assertEquals
import org.junit.Test

class HomeLauncherTest {
    @Test
    fun sortsLaunchersByHowTheyTakeIcons() {
        assertEquals(LauncherKind.Xiaomi, HomeLauncher.kindOf("com.mi.android.globallauncher"))
        assertEquals(LauncherKind.Xiaomi, HomeLauncher.kindOf("com.miui.home"))
        assertEquals(LauncherKind.Samsung, HomeLauncher.kindOf("com.sec.android.app.launcher"))
        assertEquals(LauncherKind.IconPack, HomeLauncher.kindOf("com.android.launcher"))
        assertEquals(LauncherKind.IconPack, HomeLauncher.kindOf("app.lawnchair"))
        assertEquals(LauncherKind.IconPack, HomeLauncher.kindOf("ginlemon.flowerfree"))
        assertEquals(LauncherKind.Unsupported, HomeLauncher.kindOf("com.google.android.apps.nexuslauncher"))
        assertEquals(LauncherKind.Unknown, HomeLauncher.kindOf("com.example.home"))
        assertEquals(LauncherKind.Unknown, HomeLauncher.kindOf(null))
    }
}
