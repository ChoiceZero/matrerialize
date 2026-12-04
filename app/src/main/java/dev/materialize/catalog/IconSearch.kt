package dev.materialize.catalog

object IconSearch {
    /**
     * The apps whose name, icon id or package contains [query], ignoring case and spaces, so
     * "yt music", "youtube" and "com.google.android.youtube" all find what you'd expect.
     */
    fun filter(apps: List<IconApp>, query: String): List<IconApp> {
        val needle = query.normalized()
        if (needle.isEmpty()) return apps
        return apps.filter { app ->
            app.label.normalized().contains(needle) ||
                app.id.normalized().contains(needle) ||
                app.packageNames.any { it.lowercase().contains(needle) }
        }
    }

    private fun String.normalized() = lowercase().filterNot { it.isWhitespace() || it == '_' }
}
