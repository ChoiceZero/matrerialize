package dev.materialize.pack

import org.junit.Assert.assertEquals
import org.junit.Test

class ThemeHandoffMessageTest {
    @Test
    fun saysWhetherTheThemeWasSentOrReapplied() {
        val opened = ThemeHandoff.Opened("Download/Materialize.mtz")
        assertEquals("Theme sent. If Themes asks, tap Apply.", opened.message(reapplied = false))
        assertEquals("Theme reapplied. If Themes asks, tap Apply.", opened.message(reapplied = true))
    }

    @Test
    fun pointsAtThemesUpdatesOnlyWhenThereAreSome() {
        assertEquals(
            "Themes refused the theme. Uninstall Themes updates, then try again.",
            ThemeHandoff.Blocked("Download/Materialize.mtz", themesUpdated = true).message(reapplied = true),
        )
        assertEquals(
            "Themes refused the theme. Saved Download/Materialize.mtz.",
            ThemeHandoff.Blocked("Download/Materialize.mtz", themesUpdated = false).message(reapplied = false),
        )
    }

    @Test
    fun saysWhereTheDownloadedThemeIsAndHowToApplyIt() {
        assertEquals(
            "Saved Download/Materialize.mtz. Pick Themes or MTZ Tester to apply it.",
            ThemeHandoff.Downloaded("Download/Materialize.mtz", opened = true).message(reapplied = false),
        )
        assertEquals(
            "Saved Download/Materialize.mtz. No app on this phone opens it; try MTZ Tester.",
            ThemeHandoff.Downloaded("Download/Materialize.mtz", opened = false).message(reapplied = false),
        )
    }
}
