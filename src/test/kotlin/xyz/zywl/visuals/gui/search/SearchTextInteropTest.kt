package xyz.zywl.visuals.gui.search

import java.lang.reflect.Field
import java.lang.reflect.Method
import java.lang.reflect.Modifier
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchTextInteropTest {
    @Test
    fun javaCallsStaticFactoriesAndReadsQueryFields() {
        val textType = SearchText::class.java
        val queryType = SearchQuery::class.java
        val foldedType = SearchText.Folded::class.java
        val fold = staticMethod(textType, "fold", foldedType, String::class.java)
        val of = staticMethod(queryType, "of", queryType, String::class.java)

        assertSame(field(textType, "EMPTY", foldedType, true).get(null), fold.invoke(null, null))
        val empty = of.invoke(null, null) as SearchQuery
        assertTrue(empty.isEmpty())
        val raw = field(queryType, "raw", String::class.java)
        assertEquals("", raw.get(empty))
        val intType = Int::class.javaPrimitiveType!!
        assertEquals(64, field(queryType, "MAX_LENGTH", intType, true).getInt(null))

        val query = of.invoke(null, "  Colour scale ") as SearchQuery
        assertEquals("  Colour scale ", raw.get(query))
        assertEquals("colour scale", field(queryType, "folded", String::class.java).get(query))
        assertArrayEquals(arrayOf("colour", "scale"), field(queryType, "words", Array<String>::class.java).get(query) as Array<*>)
        val alternatives = field(queryType, "alternatives", Array<Array<String>>::class.java).get(query) as Array<*>
        assertArrayEquals(arrayOf("colour", "color"), alternatives[0] as Array<*>)
        assertArrayEquals(arrayOf("scale", "size"), alternatives[1] as Array<*>)
    }

    @Test
    fun highlightsUseOriginalUtf16OffsetsAfterFolding() {
        val foldedType = SearchText.Folded::class.java
        val text = field(foldedType, "text", String::class.java)
        val words = field(foldedType, "words", Array<String>::class.java)
        val wordStart = field(foldedType, "wordStart", IntArray::class.java)
        val from = field(foldedType, "from", IntArray::class.java)
        val length = field(foldedType, "length", Int::class.javaPrimitiveType!!)

        val input = "  Caf\u00e9 d\u2019\u00c6gir \u2014 Gr\u00f6\u00dfe  "
        val folded = SearchText.fold(input)
        assertEquals("cafe daegir grosse", text.get(folded))
        assertArrayEquals(arrayOf("cafe", "daegir", "grosse"), words.get(folded) as Array<*>)
        assertArrayEquals(intArrayOf(0, 5, 12), wordStart.get(folded) as IntArray)
        assertEquals(input.length, length.getInt(folded))
        assertEquals(9, folded.originalStart(6))
        assertEquals(9, folded.originalStart(7))
        assertEquals(10, folded.originalEnd(8))
        assertTrue(folded.wordStartAt(12))
        assertFalse(folded.wordStartAt(13))
        assertEquals("Gr\u00f6\u00dfe", input.substring(folded.originalStart(12), folded.originalEnd(folded.text.length)))

        val astral = SearchText.fold("A\ud83d\ude80B")
        assertEquals("a b", text.get(astral))
        assertArrayEquals(intArrayOf(0, 1, 3), from.get(astral) as IntArray)
    }

    @Test
    fun synonymPrefixesAndTypoCutoffsAreUnchanged() {
        val textType = SearchText::class.java
        val stringType = String::class.java
        val intType = Int::class.javaPrimitiveType!!
        val booleanType = Boolean::class.javaPrimitiveType!!
        val alternatives = staticMethod(textType, "alternatives", Array<String>::class.java, stringType)
        val withinOneTypo = staticMethod(textType, "withinOneTypo", booleanType, stringType, intType, stringType, intType)
        val typoMatch = staticMethod(textType, "typoMatch", booleanType, stringType, stringType)
        val distance = staticMethod(textType, "distance", intType, stringType, stringType, intType)

        assertArrayEquals(arrayOf("colo"), alternatives.invoke(null, "colo") as Array<*>)
        assertArrayEquals(
            arrayOf("transparency", "opacity", "alpha", "transparent"),
            alternatives.invoke(null, "transparency") as Array<*>
        )
        assertArrayEquals(arrayOf("zzz"), alternatives.invoke(null, "zzz") as Array<*>)

        assertTrue(withinOneTypo.invoke(null, "cf", 2, "fc", 2) as Boolean)
        assertTrue(typoMatch.invoke(null, "clor", "color") as Boolean)
        assertTrue(typoMatch.invoke(null, "cros", "crosshair") as Boolean)
        assertFalse(typoMatch.invoke(null, "zxy", "color") as Boolean)
        assertEquals(1, distance.invoke(null, "colour", "coluor", 2))
        assertEquals(2, distance.invoke(null, "rarity", "scope", 1))
    }

    private fun staticMethod(owner: Class<*>, name: String, result: Class<*>, vararg parameters: Class<*>): Method =
        owner.getMethod(name, *parameters).also {
            assertTrue(Modifier.isStatic(it.modifiers))
            assertEquals(result, it.returnType)
        }

    private fun field(owner: Class<*>, name: String, type: Class<*>, static: Boolean = false): Field =
        owner.getField(name).also {
            assertEquals(static, Modifier.isStatic(it.modifiers))
            assertEquals(type, it.type)
        }
}
