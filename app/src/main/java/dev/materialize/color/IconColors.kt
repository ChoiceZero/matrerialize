package dev.materialize.color

import android.annotation.SuppressLint
import android.content.Context
import android.os.Build
import com.google.android.material.color.utilities.Hct
import com.google.android.material.color.utilities.TonalPalette
import dev.materialize.model.ColorSource
import dev.materialize.model.IconConfig
import dev.materialize.model.IconStyle

/** A tonal palette: tone 0 (black) to 100 (white) of one hue. */
fun interface Tones {
    fun tone(tone: Int): Int
}

/** The five Material You palettes an icon scheme is picked from. */
class Palettes(
    val primary: Tones,
    val secondary: Tones,
    val tertiary: Tones,
    val neutral: Tones,
    val neutralVariant: Tones,
    /** True when these come from the system's live wallpaper palette. */
    val fromWallpaper: Boolean,
)

data class IconColors(val background: Int, val foreground: Int)

data class IconScheme(val light: IconColors, val dark: IconColors) {
    fun pick(dark: Boolean) = if (dark) this.dark else light
}

object ColorResolver {

    fun palettes(context: Context, config: IconConfig): Palettes = when (config.source) {
        ColorSource.Wallpaper ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) wallpaper(context) else fromSeed(DEFAULT_SEED)
        ColorSource.Preset -> fromSeed(config.presetSeed)
        ColorSource.Custom -> fromHueChroma(config.customHue.toDouble(), config.customChroma.toDouble())
    }

    fun scheme(palettes: Palettes, style: IconStyle): IconScheme = with(palettes) {
        when (style) {
            // The pairing Pixel uses for themed icons.
            IconStyle.Tonal -> IconScheme(
                light = IconColors(primary.tone(90), neutralVariant.tone(30)),
                dark = IconColors(neutral.tone(20), primary.tone(90)),
            )
            IconStyle.Vivid -> IconScheme(
                light = IconColors(primary.tone(40), primary.tone(99)),
                dark = IconColors(primary.tone(80), primary.tone(20)),
            )
            IconStyle.Soft -> IconScheme(
                light = IconColors(secondary.tone(90), primary.tone(40)),
                dark = IconColors(secondary.tone(30), primary.tone(80)),
            )
            IconStyle.Accent -> IconScheme(
                light = IconColors(tertiary.tone(90), tertiary.tone(30)),
                dark = IconColors(tertiary.tone(30), tertiary.tone(90)),
            )
            IconStyle.Mono -> IconScheme(
                light = IconColors(neutral.tone(95), neutral.tone(10)),
                dark = IconColors(neutral.tone(10), neutral.tone(95)),
            )
        }
    }

    /** A representative color for a seed, for swatches. */
    @SuppressLint("RestrictedApi")
    fun swatch(hue: Float, chroma: Float): Int = Hct.from(hue.toDouble(), chroma.toDouble(), 60.0).toInt()

    @SuppressLint("RestrictedApi")
    fun fromSeed(seed: Int): Palettes {
        val hct = Hct.fromInt(seed)
        return tonalSpot(hct.hue, maxOf(hct.chroma, 36.0))
    }

    /** Custom colors honor the chosen chroma, so low values give near-gray icons. */
    fun fromHueChroma(hue: Double, chroma: Double): Palettes = tonalSpot(hue, chroma)

    @SuppressLint("RestrictedApi")
    private fun tonalSpot(hue: Double, chroma: Double): Palettes {
        fun palette(h: Double, c: Double): Tones {
            val p = TonalPalette.fromHueAndChroma(((h % 360) + 360) % 360, c)
            return Tones { p.tone(it) }
        }
        return Palettes(
            primary = palette(hue, chroma),
            secondary = palette(hue, chroma / 3),
            tertiary = palette(hue + 60, chroma / 2),
            neutral = palette(hue, minOf(chroma / 12, 4.0)),
            neutralVariant = palette(hue, minOf(chroma / 6, 8.0)),
            fromWallpaper = false,
        )
    }

    /** Android 12+ exposes the wallpaper palettes as android.R.color.system_<palette>_<shade>. */
    @SuppressLint("DiscouragedApi")
    private fun wallpaper(context: Context): Palettes {
        fun palette(name: String) = Tones { tone ->
            val shade = when (tone) {
                100 -> 0
                99 -> 10
                95 -> 50
                else -> ((100 - tone) / 10).coerceIn(0, 10) * 100
            }
            val id = context.resources.getIdentifier("system_${name}_$shade", "color", "android")
            context.getColor(id)
        }
        return Palettes(
            primary = palette("accent1"),
            secondary = palette("accent2"),
            tertiary = palette("accent3"),
            neutral = palette("neutral1"),
            neutralVariant = palette("neutral2"),
            fromWallpaper = true,
        )
    }

    private const val DEFAULT_SEED = 0xFF3F6FD8.toInt()
}
