/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.watermark

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

class IslandItemOrderTest {
    private class Tile(val id: String)
    private val order = IslandItemOrder<Tile> { it.id }
    private val head = Tile("brand")
    private val settings = Tile("settings")
    private val text = Tile("text")
    private val system = Tile("system")
    private val fps = Tile("fps")
    private val all = listOf(head, text, system, fps, settings)

    @Test fun storedOrderDropsAnchorsDuplicatesAndUnknownIdsThenAppendsNewItems() {
        val displayed = arrayListOf(head)
        order.rebuild(all, listOf("settings", "fps", "fps", "missing", null, "brand", "text"),
            head, settings, displayed)
        assertEquals(listOf(fps, text, system), displayed)
        order.rebuild(all, emptyList(), head, settings, displayed)
        assertEquals(listOf(text, system, fps), displayed)
    }

    @Test fun lookupIsExactAndReturnsTheFirstRegisteredInstance() {
        assertSame(text, order.find(all + Tile("text"), "text"))
        assertNull(order.find(all, "Text"))
        assertNull(order.find(all, null))
    }

    @Test fun draggingEitherDirectionDoesNotMutateTheCurrentOrder() {
        val middle = listOf(text, system, fps)
        assertEquals(listOf("system", "fps", "text"), order.movedIds(middle, 0, 2))
        assertEquals(listOf("fps", "text", "system"), order.movedIds(middle, 2, 0))
        for ((from, to) in listOf(0 to 0, -1 to 0, 0 to 3, 3 to -1))
            assertNull(order.movedIds(middle, from, to))
        assertEquals(listOf(text, system, fps), middle)
    }
}
