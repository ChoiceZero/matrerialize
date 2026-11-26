package dev.materialize.ui.theme

import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import dev.materialize.color.Palettes
import dev.materialize.color.Tones

/**
 * The app wears the palette being edited: pick a color and the whole editor re-themes, so the
 * settings screen doubles as a preview of the Material You scheme behind the icons.
 */
@Composable
fun MaterializeTheme(palettes: Palettes, dark: Boolean, content: @Composable () -> Unit) {
    val context = LocalContext.current
    val target = when {
        palettes.fromWallpaper && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        else -> schemeFrom(palettes, dark)
    }
    MaterialTheme(colorScheme = animated(target), content = content)
}

private fun c(tones: Tones, tone: Int) = Color(tones.tone(tone))

private fun schemeFrom(p: Palettes, dark: Boolean): ColorScheme = with(p) {
    if (!dark) lightColorScheme(
        primary = c(primary, 40), onPrimary = c(primary, 100),
        primaryContainer = c(primary, 90), onPrimaryContainer = c(primary, 10),
        inversePrimary = c(primary, 80),
        secondary = c(secondary, 40), onSecondary = c(secondary, 100),
        secondaryContainer = c(secondary, 90), onSecondaryContainer = c(secondary, 10),
        tertiary = c(tertiary, 40), onTertiary = c(tertiary, 100),
        tertiaryContainer = c(tertiary, 90), onTertiaryContainer = c(tertiary, 10),
        background = c(neutral, 98), onBackground = c(neutral, 10),
        surface = c(neutral, 98), onSurface = c(neutral, 10),
        surfaceVariant = c(neutralVariant, 90), onSurfaceVariant = c(neutralVariant, 30),
        surfaceTint = c(primary, 40),
        inverseSurface = c(neutral, 20), inverseOnSurface = c(neutral, 95),
        outline = c(neutralVariant, 50), outlineVariant = c(neutralVariant, 80),
        surfaceBright = c(neutral, 98), surfaceDim = c(neutral, 87),
        surfaceContainerLowest = c(neutral, 100), surfaceContainerLow = c(neutral, 96),
        surfaceContainer = c(neutral, 94), surfaceContainerHigh = c(neutral, 92),
        surfaceContainerHighest = c(neutral, 90),
    ) else darkColorScheme(
        primary = c(primary, 80), onPrimary = c(primary, 20),
        primaryContainer = c(primary, 30), onPrimaryContainer = c(primary, 90),
        inversePrimary = c(primary, 40),
        secondary = c(secondary, 80), onSecondary = c(secondary, 20),
        secondaryContainer = c(secondary, 30), onSecondaryContainer = c(secondary, 90),
        tertiary = c(tertiary, 80), onTertiary = c(tertiary, 20),
        tertiaryContainer = c(tertiary, 30), onTertiaryContainer = c(tertiary, 90),
        background = c(neutral, 6), onBackground = c(neutral, 90),
        surface = c(neutral, 6), onSurface = c(neutral, 90),
        surfaceVariant = c(neutralVariant, 30), onSurfaceVariant = c(neutralVariant, 80),
        surfaceTint = c(primary, 80),
        inverseSurface = c(neutral, 90), inverseOnSurface = c(neutral, 20),
        outline = c(neutralVariant, 60), outlineVariant = c(neutralVariant, 30),
        surfaceBright = c(neutral, 24), surfaceDim = c(neutral, 6),
        surfaceContainerLowest = c(neutral, 4), surfaceContainerLow = c(neutral, 10),
        surfaceContainer = c(neutral, 12), surfaceContainerHigh = c(neutral, 17),
        surfaceContainerHighest = c(neutral, 22),
    )
}

@Composable
private fun animated(s: ColorScheme): ColorScheme {
    @Composable
    fun a(color: Color): Color {
        val value by animateColorAsState(color, tween(450), label = "theme")
        return value
    }
    return s.copy(
        primary = a(s.primary), onPrimary = a(s.onPrimary),
        primaryContainer = a(s.primaryContainer), onPrimaryContainer = a(s.onPrimaryContainer),
        secondary = a(s.secondary), secondaryContainer = a(s.secondaryContainer),
        onSecondaryContainer = a(s.onSecondaryContainer),
        tertiary = a(s.tertiary), tertiaryContainer = a(s.tertiaryContainer),
        background = a(s.background), surface = a(s.surface), onSurface = a(s.onSurface),
        onSurfaceVariant = a(s.onSurfaceVariant), outline = a(s.outline), outlineVariant = a(s.outlineVariant),
        surfaceContainerLow = a(s.surfaceContainerLow), surfaceContainer = a(s.surfaceContainer),
        surfaceContainerHigh = a(s.surfaceContainerHigh), surfaceContainerHighest = a(s.surfaceContainerHighest),
    )
}
