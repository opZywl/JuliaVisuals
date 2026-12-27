/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.render

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class VisualOrderTest {
    private val hebrew = "\u05e9\u05dc\u05d5\u05dd"
    private val arabic = "\u0633\u0644\u0627\u0645"

    @Test
    fun ordinaryTextIsLeftAlone() {
        for (text in listOf("Night Drive", "Coraz\u00f3n", "\u591c\u306b\u99c6\u3051\u308b", "\u041d\u043e\u0447\u044c", "")) assertSame(text, VisualOrder.of(text))
    }

    @Test
    fun rightToLeftWordsAreTurnedForTheScreen() {
        assertEquals(hebrew.reversed(), VisualOrder.of(hebrew).toString())
        assertEquals("Live " + hebrew.reversed(), VisualOrder.of("Live $hebrew").toString())
        assertEquals("12 " + hebrew.reversed(), VisualOrder.of("$hebrew 12").toString())
    }

    @Test
    fun arabicLettersAreJoined() {
        val shown = VisualOrder.of(arabic).toString()
        assertNotEquals(arabic.reversed(), shown)
        assertEquals("\ufee1\ufefc\ufeb3", shown.filter { it != ' ' })
    }

    @Test
    fun persianAndUrduLettersAreJoinedToo() {
        assertEquals("\ufe90\ufbff\ufe91", VisualOrder.of("\u0628\u06cc\u0628").toString())
        assertEquals("\ufede\ufb94", VisualOrder.of("\u06af\u0644").toString())
        assertEquals("\ufb8b\ufe91", VisualOrder.of("\u0628\u0698").toString())
        assertEquals("\ufb56\u0627", VisualOrder.of("\u0627\u067e").toString().replace('\ufe8d', '\u0627'))
    }

    @Test
    fun aJoinIsNotMadeAcrossTheSignThatForbidsIt() {
        assertEquals("\ufe8e\ufeeb\ufeea\ufee7\ufe8e\ufea7", VisualOrder.of("\u062e\u0627\u0646\u0647\u200c\u0647\u0627").toString().filter { it != '\u200c' })
    }

    @Test
    fun spacesAndDotsStayOnTheirOwnSide() {
        assertEquals(hebrew.reversed() + " ", VisualOrder.of("$hebrew ").toString())
        assertEquals("  \u00b7  " + hebrew.reversed(), VisualOrder.of("  \u00b7  $hebrew").toString())
        assertEquals(hebrew.reversed() + "  \u00b7  ", VisualOrder.of("$hebrew  \u00b7  ").toString())
        assertEquals("\u2026" + hebrew.reversed(), VisualOrder.of("$hebrew\u2026").toString())
    }

    @Test
    fun aPictureLetterDoesNotStopTheTurn() {
        assertEquals(hebrew.reversed(), VisualOrder.of("$hebrew\ud83d\ude80").toString())
    }

    @Test
    fun theFirstLetterSaysWhereAReaderBegins() {
        for (text in listOf(hebrew, arabic, "12 $hebrew", "\"$arabic\" Live")) assertTrue(text, VisualOrder.startsRight(text))
        for (text in listOf("Night Drive", "Live $hebrew", "\u591c\u306b", "1999", "")) assertFalse(text, VisualOrder.startsRight(text))
    }

    @Test
    fun manyTitlesDoNotPileUp() {
        for (i in 0 until 500) VisualOrder.of("$hebrew $i")
        assertEquals("7 " + hebrew.reversed(), VisualOrder.of("$hebrew 7").toString())
    }
}
