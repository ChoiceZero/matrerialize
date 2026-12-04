package dev.materialize.catalog

import org.junit.Assert.assertEquals
import org.junit.Test

class IconSearchTest {
    private fun ids(query: String) = IconSearch.filter(Catalog.apps, query).map { it.id }

    @Test
    fun emptyQueryKeepsEveryIcon() {
        assertEquals(Catalog.apps.map { it.id }, ids(""))
        assertEquals(Catalog.apps.map { it.id }, ids("   "))
    }

    @Test
    fun matchesNamesIgnoringCaseAndSpaces() {
        assertEquals(listOf("gmail"), ids("GMAIL"))
        assertEquals(listOf("youtube_music"), ids("yt music"))
        assertEquals(listOf("youtube", "youtube_music"), ids("youtube"))
    }

    @Test
    fun matchesPackageNames() {
        assertEquals(listOf("gallery"), ids("com.miui.gallery"))
        assertEquals(listOf("calculator"), ids("miui.calculator"))
    }

    @Test
    fun unknownAppFindsNothing() {
        assertEquals(emptyList<String>(), ids("whatsapp"))
    }
}
