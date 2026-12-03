package dev.materialize.pack

import org.junit.Assert.assertEquals
import org.junit.Test

class ThemesAppTest {
    @Test
    fun sendsWhatMtzTesterSendsByDefault() {
        assertEquals(
            mapOf(
                "api_called_from" to "com.android.thememanager",
                "theme_file_path" to "/storage/emulated/0/Download/Materialize.mtz",
                "ver2_step" to "ver2_step_apply",
            ),
            ThemesApp.applyExtras("/storage/emulated/0/Download/Materialize.mtz", ApplyMethod.Apply),
        )
    }

    @Test
    fun theLegacyWayDoesNotRestoreAnEarlierState() {
        assertEquals(
            mapOf(
                "api_called_from" to "com.android.thememanager",
                "theme_file_path" to "/x.mtz",
                "RestorFromConfigurationChange" to false,
            ),
            ThemesApp.applyExtras("/x.mtz", ApplyMethod.Legacy),
        )
    }
}
