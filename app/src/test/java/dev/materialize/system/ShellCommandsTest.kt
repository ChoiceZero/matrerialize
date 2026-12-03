package dev.materialize.system

import org.junit.Assert.assertEquals
import org.junit.Test

class ShellCommandsTest {
    @Test
    fun uninstallsOnlyTheThemesAppUpdates() {
        assertEquals(
            listOf(listOf("pm", "uninstall-system-updates", "com.android.thememanager")),
            ShellCommands.uninstallThemesUpdates,
        )
    }

    @Test
    fun keepAliveTargetsTheGivenPackage() {
        assertEquals(
            listOf(
                listOf("cmd", "deviceidle", "whitelist", "+dev.materialize"),
                listOf("cmd", "appops", "set", "dev.materialize", "RUN_ANY_IN_BACKGROUND", "allow"),
            ),
            ShellCommands.keepAlive("dev.materialize"),
        )
        assertEquals(
            listOf("cmd", "appops", "set", "dev.materialize", "10008", "allow"),
            ShellCommands.autostart("dev.materialize"),
        )
    }
}
