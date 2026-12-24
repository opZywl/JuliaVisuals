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

class IslandNoticeQueueTest {
    private class Item(val key: String, val group: String = "", var startedAt: Long = 0L)

    private val visible = mutableListOf<Item>()
    private val queue = IslandNoticeQueue<Item>(6, { it.key }, { it.startedAt }, { item, at -> item.startedAt = at })

    private fun advance(now: Long, duration: Long = 20L) = queue.advance(now, duration) { visible.add(it) }

    @Test
    fun duplicateIsReplacedAtTheTailAndCapacityDropsTheOldest() {
        val original = Item("duplicate")
        val replacement = Item("duplicate")
        queue.enqueue(original)
        for (i in 0..4) queue.enqueue(Item("notice-$i"))
        queue.enqueue(replacement)
        assertSame(replacement, queue.lastQueued())
        assertEquals(6, queue.queuedCount())
        queue.enqueue(Item("latest"))

        val order = (0..5).map { advance(20L * it)?.key }
        assertEquals(listOf("notice-1", "notice-2", "notice-3", "notice-4", "duplicate", "latest"), order)
        assertSame(replacement, visible[4])
    }

    @Test
    fun currentExpiresOnlyAtTheDurationBoundaryAndOnlyNewNoticesTriggerTheCallback() {
        val first = Item("a")
        val second = Item("b")
        queue.enqueue(first)
        queue.enqueue(second)
        assertSame(first, advance(100L))
        assertEquals(100L, first.startedAt)
        assertSame(first, advance(119L))
        assertSame(second, advance(120L))
        assertEquals(120L, second.startedAt)
        assertNull(advance(140L))
        assertEquals(listOf(first, second), visible)
    }

    @Test
    fun pauseRestoresTheCurrentNoticeToTheFrontOnceAndRestartsItsLifetime() {
        val first = Item("a")
        val next = Item("b")
        queue.enqueue(first)
        queue.enqueue(next)
        advance(10L)
        queue.pause()
        queue.pause()
        assertNull(queue.current())
        assertEquals(2, queue.queuedCount())
        assertSame(first, advance(150L))
        assertEquals(150L, first.startedAt)
        assertSame(first, advance(169L))
        assertSame(next, advance(170L))
        assertEquals(listOf(first, first, next), visible)
    }

    @Test
    fun replacingAndFilteringStaySeparateFromTheDisplayCallback() {
        val first = Item("old", "group")
        val urgent = Item("instant")
        val normal = Item("keep")
        queue.replace(first, 12L)
        queue.enqueue(Item("discard", "group"))
        queue.enqueue(normal)
        queue.dropQueued { it.group == "group" }
        assertSame(first, queue.current())
        assertEquals(1, queue.queuedCount())
        queue.replace(urgent, 25L)
        assertEquals(25L, urgent.startedAt)
        assertSame(urgent, advance(44L))
        assertEquals(emptyList<Item>(), visible)
        assertSame(normal, advance(45L))
        assertEquals(listOf(normal), visible)
        queue.clear()
        assertNull(queue.current())
        assertNull(queue.lastQueued())
        assertEquals(0, queue.queuedCount())
    }
}
