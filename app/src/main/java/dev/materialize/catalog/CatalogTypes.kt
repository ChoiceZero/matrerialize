package dev.materialize.catalog

import androidx.annotation.DrawableRes

enum class IconCategory { Google, System }

/** One themed app: the drawable name in both packs is [id]; [components] go to appfilter.xml. */
data class IconApp(
    val id: String,
    val label: String,
    val category: IconCategory,
    @param:DrawableRes val glyph: Int,
    val components: List<String>,
) {
    val packageNames: Set<String> get() = components.mapTo(mutableSetOf()) { it.substringBefore('/') }
}

/** A background shape: a white 100x100 vector, tinted when drawn. */
data class IconShape(
    val id: String,
    val label: String,
    @param:DrawableRes val drawable: Int,
)

object Shapes {
    const val NONE = "none"

    /** Every icon gets one of the shapes, picked at random per app from [mixSeed]. */
    const val MIX = "mix"

    fun find(id: String): IconShape? = Catalog.shapes.firstOrNull { it.id == id }

    /** The shape [appId] wears: stable for a given seed, so the preview matches the built pack. */
    fun forApp(shapeId: String, mixSeed: Int, appId: String): IconShape? =
        if (shapeId == MIX) Catalog.shapes[java.util.Random(mixSeed.toLong() * 31 + appId.hashCode()).nextInt(Catalog.shapes.size)]
        else find(shapeId)
}
