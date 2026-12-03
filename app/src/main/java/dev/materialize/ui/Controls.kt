package dev.materialize.ui

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.materialize.catalog.Catalog
import dev.materialize.catalog.IconShape
import dev.materialize.catalog.Shapes
import dev.materialize.color.ColorResolver
import dev.materialize.color.Palettes
import dev.materialize.model.ColorSource
import dev.materialize.model.IconConfig
import dev.materialize.model.IconStyle
import dev.materialize.model.Presets
import kotlin.math.roundToInt

private val SideGutter = 20.dp
private val sampleGlyph get() = Catalog.apps.first { it.id == "materialize" }.glyph

/**
 * Selected tiles get a ring rather than a fill: a filled tile would sit in the same tonal range as
 * the icon samples inside it and swallow them.
 */
@Composable
private fun Modifier.selectionRing(selected: Boolean): Modifier {
    val shape = RoundedCornerShape(20.dp)
    return clip(shape).border(
        width = 2.dp,
        color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
        shape = shape,
    )
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = modifier.padding(start = SideGutter, end = SideGutter, top = 28.dp, bottom = 12.dp),
    )
}

@Composable
fun ShapePicker(look: IconLook, dark: Boolean, selectedId: String, onSelect: (String) -> Unit) {
    // Mix shows the shape the sample icon draws from the current seed; tapping it again reshuffles.
    val mixShape = Shapes.forApp(Shapes.MIX, look.mixSeed ?: 0, "materialize")
    val options: List<Pair<String, IconShape?>> =
        listOf(Shapes.MIX to mixShape) + Catalog.shapes.map { it.id to it } + (Shapes.NONE to null)
    LazyRow(
        contentPadding = PaddingValues(horizontal = SideGutter - 6.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        items(options, key = { it.first }) { (id, shape) ->
            val selected = id == selectedId
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .width(76.dp)
                    .selectionRing(selected)
                    .selectable(selected, role = Role.RadioButton) { onSelect(id) }
                    .padding(vertical = 10.dp),
            ) {
                MaterialIcon(sampleGlyph, look.copy(shape = shape, mixSeed = null), dark, Modifier.size(52.dp))
                Text(
                    when (id) {
                        Shapes.MIX -> "Mix"
                        else -> shape?.label ?: "None"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = if (selected) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    modifier = Modifier.padding(top = 6.dp, start = 4.dp, end = 4.dp),
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ColorControls(config: IconConfig, palettes: Palettes, onUpdate: ((IconConfig) -> IconConfig) -> Unit) {
    val wallpaperSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = SideGutter)) {
        val sources = ColorSource.entries
        sources.forEachIndexed { index, source ->
            SegmentedButton(
                selected = config.source == source,
                onClick = { onUpdate { it.copy(source = source) } },
                shape = SegmentedButtonDefaults.itemShape(index, sources.size),
                enabled = source != ColorSource.Wallpaper || wallpaperSupported,
            ) {
                Text(
                    when (source) {
                        ColorSource.Wallpaper -> "Wallpaper"
                        ColorSource.Preset -> "Presets"
                        ColorSource.Custom -> "Custom"
                    },
                )
            }
        }
    }
    Spacer(Modifier.height(16.dp))
    Column(Modifier.padding(horizontal = SideGutter)) {
        when (config.source) {
            ColorSource.Wallpaper -> {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(palettes.primary, palettes.secondary, palettes.tertiary, palettes.neutralVariant)
                        .forEach { tones ->
                            Box(Modifier.size(28.dp).clip(CircleShape).background(Color(tones.tone(60))))
                        }
                }
                Text(
                    "Taken from your wallpaper. The custom pack keeps these colors until you rebuild " +
                        "it; the built-in Materialize pack changes along with your wallpaper.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 12.dp),
                )
            }
            ColorSource.Preset -> FlowRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Presets.forEach { preset ->
                    val selected = preset.seed == config.presetSeed
                    val color = Color(preset.seed)
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(color)
                            .border(
                                width = if (selected) 3.dp else 0.dp,
                                color = if (selected) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                                shape = CircleShape,
                            )
                            .selectable(selected, role = Role.RadioButton) {
                                onUpdate { it.copy(presetSeed = preset.seed) }
                            }
                            .semantics { contentDescription = preset.name },
                    ) {
                        if (selected) {
                            Icon(
                                Icons.Rounded.Check,
                                contentDescription = null,
                                tint = if (color.luminance() > 0.5f) Color.Black else Color.White,
                            )
                        }
                    }
                }
            }
            ColorSource.Custom -> {
                val hue = config.customHue
                val chroma = config.customChroma
                GradientSlider(
                    label = "Hue",
                    valueText = "${hue.roundToInt()}°",
                    value = hue,
                    range = 0f..360f,
                    brush = Brush.horizontalGradient(
                        (0..12).map { Color(ColorResolver.swatch(it * 30f, maxOf(chroma, 48f))) },
                    ),
                ) { v -> onUpdate { it.copy(customHue = v) } }
                GradientSlider(
                    label = "Colorfulness",
                    valueText = "${chroma.roundToInt()}",
                    value = chroma,
                    range = 0f..100f,
                    brush = Brush.horizontalGradient(
                        listOf(Color(ColorResolver.swatch(hue, 0f)), Color(ColorResolver.swatch(hue, 100f))),
                    ),
                ) { v -> onUpdate { it.copy(customChroma = v) } }
            }
        }
    }
}

@Composable
private fun GradientSlider(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    brush: Brush,
    onChange: (Float) -> Unit,
) {
    Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
        Text(label, style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
        Text(valueText, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    Box(contentAlignment = Alignment.Center) {
        Box(Modifier.fillMaxWidth().height(14.dp).clip(CircleShape).background(brush))
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = MaterialTheme.colorScheme.onSurface,
                activeTrackColor = Color.Transparent,
                inactiveTrackColor = Color.Transparent,
            ),
        )
    }
}

@Composable
fun StylePicker(palettes: Palettes, look: IconLook, dark: Boolean, selected: IconStyle, onSelect: (IconStyle) -> Unit) {
    val glyph = Catalog.apps.first { it.id == "camera" }.glyph
    Row(Modifier.fillMaxWidth().padding(horizontal = SideGutter - 8.dp)) {
        IconStyle.entries.forEach { style ->
            val isSelected = style == selected
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .weight(1f)
                    .selectionRing(isSelected)
                    .selectable(isSelected, role = Role.RadioButton) { onSelect(style) }
                    .padding(vertical = 10.dp),
            ) {
                MaterialIcon(
                    glyph,
                    look.copy(scheme = ColorResolver.scheme(palettes, style)),
                    dark,
                    Modifier.size(48.dp),
                )
                Text(
                    style.label,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isSelected) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
        }
    }
}

@Composable
fun SizeControls(config: IconConfig, onUpdate: ((IconConfig) -> IconConfig) -> Unit) {
    Column(Modifier.padding(horizontal = SideGutter)) {
        LabeledSlider("Shape", config.shapeScale, 0.7f..1f) { v -> onUpdate { it.copy(shapeScale = v) } }
        LabeledSlider("Glyph", config.glyphScale, 0.4f..0.8f) { v -> onUpdate { it.copy(glyphScale = v) } }
    }
}

@Composable
private fun LabeledSlider(label: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.labelLarge, modifier = Modifier.width(56.dp))
        Slider(value = value, onValueChange = onChange, valueRange = range, modifier = Modifier.weight(1f))
        Text(
            "${(value * 100).roundToInt()}%",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.End,
            modifier = Modifier.width(48.dp),
        )
    }
}

@Composable
fun DarkModeToggle(checked: Boolean, onChange: (Boolean) -> Unit) {
    ListItem(
        headlineContent = { Text("Darker icons in dark mode") },
        supportingContent = {
            Text("The pack carries night versions that your phone uses while dark theme is on.")
        },
        trailingContent = { Switch(checked = checked, onCheckedChange = null) },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier
            .padding(horizontal = 4.dp)
            .toggleable(value = checked, role = Role.Switch, onValueChange = onChange),
    )
}
