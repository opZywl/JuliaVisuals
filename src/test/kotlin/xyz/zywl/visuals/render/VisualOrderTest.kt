/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.render

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertSame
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
    fun manyTitlesDoNotPileUp() {
        for (i in 0 until 500) VisualOrder.of("$hebrew $i")
        assertEquals("7 " + hebrew.reversed(), VisualOrder.of("$hebrew 7").toString())
    }
}
