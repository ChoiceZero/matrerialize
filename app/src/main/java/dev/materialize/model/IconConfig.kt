package dev.materialize.model

import android.content.Context
import android.os.Build
import dev.materialize.catalog.Catalog
import org.json.JSONObject

enum class ColorSource { Wallpaper, Preset, Custom }

/** How the background and glyph colors are picked from the tonal palettes. */
enum class IconStyle(val label: String) {
    Tonal("Tonal"),
    Vivid("Vivid"),
    Soft("Soft"),
    Accent("Accent"),
    Mono("Mono"),
}

data class Preset(val name: String, val seed: Int)

val Presets = listOf(
    Preset("Blue", 0xFF3F6FD8.toInt()),
    Preset("Teal", 0xFF00897B.toInt()),
    Preset("Green", 0xFF4C8C3A.toInt()),
    Preset("Mustard", 0xFFC9A227.toInt()),
    Preset("Orange", 0xFFE07A1F.toInt()),
    Preset("Red", 0xFFD23F3F.toInt()),
    Preset("Pink", 0xFFD0457A.toInt()),
    Preset("Purple", 0xFF7B4FD1.toInt()),
    Preset("Sand", 0xFF9C8A6E.toInt()),
    Preset("Slate", 0xFF607080.toInt()),
)

data class IconConfig(
    val shapeId: String = Catalog.DYNAMIC_SHAPE,
    /** Seeds the per-app pick when [shapeId] is the shape mix. */
    val mixSeed: Int = 0,
    val source: ColorSource =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) ColorSource.Wallpaper else ColorSource.Preset,
    val presetSeed: Int = Presets.first().seed,
    val customHue: Float = 265f,
    val customChroma: Float = 48f,
    val style: IconStyle = IconStyle.Tonal,
    val followDarkMode: Boolean = true,
    val shapeScale: Float = Catalog.DEFAULT_SHAPE_SCALE,
    val glyphScale: Float = Catalog.DEFAULT_GLYPH_SCALE,
) {
    fun toJson(): JSONObject = JSONObject()
        .put("shape", shapeId)
        .put("mixSeed", mixSeed)
        .put("source", source.name)
        .put("presetSeed", presetSeed)
        .put("customHue", customHue.toDouble())
        .put("customChroma", customChroma.toDouble())
        .put("style", style.name)
        .put("followDarkMode", followDarkMode)
        .put("shapeScale", shapeScale.toDouble())
        .put("glyphScale", glyphScale.toDouble())

    companion object {
        fun fromJson(json: JSONObject): IconConfig {
            val d = IconConfig()
            return IconConfig(
                shapeId = json.optString("shape", d.shapeId),
                mixSeed = json.optInt("mixSeed", d.mixSeed),
                source = enumOr(json.optString("source"), d.source),
                presetSeed = json.optInt("presetSeed", d.presetSeed),
                customHue = json.optDouble("customHue", d.customHue.toDouble()).toFloat(),
                customChroma = json.optDouble("customChroma", d.customChroma.toDouble()).toFloat(),
                style = enumOr(json.optString("style"), d.style),
                followDarkMode = json.optBoolean("followDarkMode", d.followDarkMode),
                shapeScale = json.optDouble("shapeScale", d.shapeScale.toDouble()).toFloat(),
                glyphScale = json.optDouble("glyphScale", d.glyphScale.toDouble()).toFloat(),
            )
        }

        private inline fun <reified E : Enum<E>> enumOr(name: String, fallback: E): E =
            enumValues<E>().firstOrNull { it.name == name } ?: fallback
    }
}

/** Persists the editor's settings between launches. */
class ConfigStore(context: Context) {
    private val prefs = context.getSharedPreferences("materialize", Context.MODE_PRIVATE)

    fun load(): IconConfig =
        prefs.getString(KEY, null)?.let { runCatching { IconConfig.fromJson(JSONObject(it)) }.getOrNull() }
            ?: IconConfig()

    fun save(config: IconConfig) {
        prefs.edit().putString(KEY, config.toJson().toString()).apply()
    }

    private companion object {
        const val KEY = "config"
    }
}
