package dev.materialize.render

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.core.content.ContextCompat
import androidx.core.graphics.createBitmap
import dev.materialize.catalog.IconApp
import dev.materialize.catalog.IconShape
import dev.materialize.color.IconColors
import java.io.ByteArrayOutputStream
import kotlin.math.roundToInt

/** Paints icons to bitmaps for the generated pack. */
class IconRenderer(private val context: Context) {

    fun render(
        app: IconApp,
        shape: IconShape?,
        colors: IconColors,
        shapeScale: Float,
        glyphScale: Float,
        sizePx: Int,
    ): Bitmap {
        val bitmap = createBitmap(sizePx, sizePx)
        val canvas = Canvas(bitmap)
        if (shape != null) {
            drawCentered(canvas, shape.drawable, colors.background, sizePx * IconGeometry.shapeSize(shapeScale))
        }
        drawCentered(
            canvas, app.glyph, colors.foreground,
            sizePx * IconGeometry.glyphSize(shapeScale, glyphScale, hasShape = shape != null),
        )
        return bitmap
    }

    fun renderPng(
        app: IconApp,
        shape: IconShape?,
        colors: IconColors,
        shapeScale: Float,
        glyphScale: Float,
        sizePx: Int = ICON_SIZE_PX,
    ): ByteArray {
        val bitmap = render(app, shape, colors, shapeScale, glyphScale, sizePx)
        return ByteArrayOutputStream().use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            bitmap.recycle()
            out.toByteArray()
        }
    }

    private fun drawCentered(canvas: Canvas, drawableRes: Int, color: Int, side: Float) {
        val drawable = checkNotNull(ContextCompat.getDrawable(context, drawableRes)).mutate()
        drawable.setTint(color)
        val inset = ((canvas.width - side) / 2f).roundToInt()
        drawable.setBounds(inset, inset, canvas.width - inset, canvas.height - inset)
        drawable.draw(canvas)
    }

    companion object {
        /** Big enough for xxxhdpi launchers (192px icons) with room to spare. */
        const val ICON_SIZE_PX = 256
    }
}
