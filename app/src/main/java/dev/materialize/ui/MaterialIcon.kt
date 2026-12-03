package dev.materialize.ui

import androidx.annotation.DrawableRes
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import dev.materialize.catalog.IconShape
import dev.materialize.catalog.Shapes
import dev.materialize.color.IconScheme
import dev.materialize.model.IconConfig
import dev.materialize.render.IconGeometry

/** Everything that decides how an icon looks, minus the glyph. */
@Immutable
data class IconLook(
    val shape: IconShape?,
    val scheme: IconScheme,
    val shapeScale: Float,
    val glyphScale: Float,
    /** Set when the shape mix is on: each app then wears its own shape, see [forApp]. */
    val mixSeed: Int? = null,
) {
    /** This look as [appId] wears it. */
    fun forApp(appId: String): IconLook =
        if (mixSeed == null) this else copy(shape = Shapes.forApp(Shapes.MIX, mixSeed, appId), mixSeed = null)

    companion object {
        fun of(config: IconConfig, scheme: IconScheme) = IconLook(
            Shapes.find(config.shapeId), scheme, config.shapeScale, config.glyphScale,
            mixSeed = config.mixSeed.takeIf { config.shapeId == Shapes.MIX },
        )
    }
}

/**
 * The Compose twin of IconRenderer: same geometry, drawn from the same vectors, so the preview
 * matches the PNGs in the pack.
 */
@Composable
fun MaterialIcon(
    @DrawableRes glyph: Int,
    look: IconLook,
    dark: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = look.scheme.pick(dark)
    val background by animateColorAsState(Color(colors.background), tween(350), label = "iconBackground")
    val foreground by animateColorAsState(Color(colors.foreground), tween(350), label = "iconForeground")
    BoxWithConstraints(modifier.aspectRatio(1f), contentAlignment = Alignment.Center) {
        val side = maxWidth
        Crossfade(look.shape, label = "shape") { shape ->
            if (shape != null) {
                Image(
                    painter = painterResource(shape.drawable),
                    contentDescription = null,
                    colorFilter = ColorFilter.tint(background),
                    modifier = Modifier.size(side * IconGeometry.shapeSize(look.shapeScale)),
                )
            }
        }
        Image(
            painter = painterResource(glyph),
            contentDescription = null,
            colorFilter = ColorFilter.tint(foreground),
            modifier = Modifier.size(
                side * IconGeometry.glyphSize(look.shapeScale, look.glyphScale, hasShape = look.shape != null),
            ),
        )
    }
}
