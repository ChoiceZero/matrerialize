package dev.materialize.render

/**
 * Where the shape and glyph sit inside a square icon of side 1. Shared by the Compose preview
 * and the PNG renderer so both draw identical icons.
 */
object IconGeometry {
    /** Side of the background shape, as a fraction of the icon. */
    fun shapeSize(shapeScale: Float): Float = shapeScale

    /**
     * Side of the glyph's 24-unit box, as a fraction of the icon. Without a background shape the
     * glyph is the whole icon, so it grows to make up for the missing plate.
     */
    fun glyphSize(shapeScale: Float, glyphScale: Float, hasShape: Boolean): Float =
        shapeScale * if (hasShape) glyphScale else (glyphScale + 0.3f).coerceAtMost(1f)
}
