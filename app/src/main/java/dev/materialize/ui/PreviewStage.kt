package dev.materialize.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.materialize.catalog.Catalog
import dev.materialize.catalog.IconApp
import dev.materialize.color.Palettes

/** Apps that sit in the preview's dock (and the build bar). */
val DockIds = listOf("phone", "messages", "chrome", "camera")

/**
 * A home screen painted from the palette itself, standing in for a wallpaper, with every icon of
 * the pack on it. The sun/moon switch previews the night icons.
 */
@Composable
fun PreviewStage(
    look: IconLook,
    palettes: Palettes,
    dark: Boolean,
    onDarkChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val top by animateColorAsState(
        Color(if (dark) palettes.primary.tone(30) else palettes.primary.tone(80)), tween(450), label = "top",
    )
    val bottom by animateColorAsState(
        Color(if (dark) palettes.neutral.tone(10) else palettes.tertiary.tone(60)), tween(450), label = "bottom",
    )
    val dock = DockIds.mapNotNull { id -> Catalog.apps.firstOrNull { it.id == id } }
    val grid = Catalog.apps.filterNot { it in dock }

    Column(
        modifier
            .clip(RoundedCornerShape(36.dp))
            .background(Brush.verticalGradient(listOf(top, bottom)))
            .padding(horizontal = 12.dp, vertical = 14.dp),
    ) {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
            DayNightSwitch(dark, onDarkChange)
        }
        Spacer(Modifier.height(6.dp))
        grid.chunked(COLUMNS).forEach { row ->
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                row.forEach { app -> HomeIcon(app, look.forApp(app.id), dark, Modifier.weight(1f)) }
                repeat(COLUMNS - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        Spacer(Modifier.height(14.dp))
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(28.dp))
                .background(Color.White.copy(alpha = if (dark) 0.10f else 0.22f))
                .padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            dock.forEach { app ->
                MaterialIcon(app.glyph, look.forApp(app.id), dark, Modifier.size(52.dp).semantics { contentDescription = app.label })
            }
        }
    }
}

@Composable
private fun HomeIcon(app: IconApp, look: IconLook, dark: Boolean, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        MaterialIcon(app.glyph, look, dark, Modifier.padding(horizontal = 9.dp).fillMaxWidth())
        Text(
            app.label,
            style = MaterialTheme.typography.labelSmall.copy(
                shadow = Shadow(Color.Black.copy(alpha = 0.45f), Offset(0f, 1f), 4f),
            ),
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 4.dp, start = 2.dp, end = 2.dp),
        )
    }
}

@Composable
private fun DayNightSwitch(dark: Boolean, onDarkChange: (Boolean) -> Unit) {
    Row(
        Modifier.clip(CircleShape).background(Color.Black.copy(alpha = 0.22f)).padding(3.dp),
    ) {
        DayNightOption(Icons.Rounded.LightMode, "Light icons", selected = !dark) { onDarkChange(false) }
        DayNightOption(Icons.Rounded.DarkMode, "Dark icons", selected = dark) { onDarkChange(true) }
    }
}

@Composable
private fun DayNightOption(icon: ImageVector, label: String, selected: Boolean, onClick: () -> Unit) {
    val container by animateColorAsState(if (selected) Color.White else Color.Transparent, label = "dayNight")
    val content by animateColorAsState(if (selected) Color(0xFF1B1B1F) else Color.White, label = "dayNightIcon")
    IconButton(
        onClick = onClick,
        modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(container)
            .semantics {
                role = Role.RadioButton
                this.selected = selected
            },
    ) {
        Icon(icon, contentDescription = label, tint = content, modifier = Modifier.size(20.dp))
    }
}

private const val COLUMNS = 5
