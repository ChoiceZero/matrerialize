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

    fun find(id: String): IconShape? = Catalog.shapes.firstOrNull { it.id == id }
}
