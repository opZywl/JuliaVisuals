package xyz.zywl.visuals.gui.search

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchRankingTest {
    @Test
    fun matchesEveryTierAndOrdersTiesByRegistration() {
        val index = SearchIndex("render", "Render")
        index.addEntry("Clor")
        index.addEntry("Scale", keywords = arrayOf("Colors"))
        index.addEntry("Multicolor")
        index.addEntry("Opacity", group = "Color")
        index.addEntry("Reset", choices = arrayOf("Colour"))
        index.addEntry("Gradient", description = "Uses color behind the menu")
        index.addEntry("Color Gradient")
        index.addEntry("Accent Color")
        index.addEntry("Colour")
        val out = mutableListOf<SearchResult>()
        val query = SearchQuery.of("color")

        assertSame(out, index.search(query, out))
        assertEquals(listOf(1, 2, 3, 4, 5, 6, 6, 6, 7), out.map { it.tier })
        assertEquals(
            listOf("Colour", "Color Gradient", "Accent Color", "Multicolor", "Opacity", "Scale", "Reset", "Gradient", "Clor"),
            out.map { it.entry.label }
        )
        assertEquals("Also: Colors", out[5].snippet)
        assertEquals(6, out[5].snippetStart)
        assertEquals(11, out[5].snippetEnd)
        assertEquals("Colour", out[6].choice)
        assertEquals(6, out[6].choiceEnd)
        assertEquals(out.size, index.count(query))

        assertTrue(index.search(SearchQuery.of(""), out).isEmpty())
        assertEquals(0, index.count(SearchQuery.of("zx")))
    }

    @Test
    fun mergesOverlappingHighlightRangesBackInOriginalText() {
        val index = SearchIndex("render", "Render")
        val result = SearchIndex.match(index.addEntry("Caf\u00e9"), SearchQuery.of("cafe af"))!!
        assertArrayEquals(intArrayOf(0, 4), result.label)
        assertEquals(SearchResult.CONTAINS, result.tier)
        assertEquals(-1, result.groupStart)
        assertNull(result.snippet)
    }

    @Test
    fun keepsUnavailableDisplayFieldsAndFirstSuggestionForTies() {
        val index = SearchIndex(null, null)
        val entry = index.add(SearchEntry.Kind.BLOCK, null, null, null, null, null, null, null, null)
        assertNull(index.page)
        assertNull(index.title)
        assertNull(entry.key)
        assertEquals("", entry.path())
        assertEquals("", entry.description)
        assertTrue(entry.keywords.isEmpty())

        index.addEntry("Cold")
        index.addEntry("Cola")
        assertEquals("Cold", index.didYouMean(SearchQuery.of("cols")))
        assertNull(index.didYouMean(SearchQuery.of(null)))
    }

    @Test
    fun preservesOffsetsInsideCroppedDescriptionSnippets() {
        val text = "outside ".repeat(10) + "target" + " suffix".repeat(10)
        val range = IntArray(2)
        val start = text.indexOf("target")
        val snippet = SearchIndex.snippet(text, start, start + 6, range)
        assertTrue(snippet.startsWith("\u2026"))
        assertTrue(snippet.endsWith("\u2026"))
        assertEquals("target", snippet.substring(range[0], range[1]))
    }

    private fun SearchIndex.addEntry(
        label: String,
        group: String? = null,
        description: String? = null,
        choices: Array<String>? = null,
        keywords: Array<String>? = null
    ): SearchEntry = add(SearchEntry.Kind.SETTING, null, null, label, group, description, null, choices, keywords)
}
