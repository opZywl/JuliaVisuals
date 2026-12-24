/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.watermark

import java.util.ArrayDeque
import java.util.function.Consumer
import java.util.function.Function
import java.util.function.ObjLongConsumer
import java.util.function.Predicate
import java.util.function.ToLongFunction

/** Local HUD notification ordering and visible lifetime; the caller still owns policy and effects. */
internal class IslandNoticeQueue<T : Any>(
    private val limit: Int,
    private val key: Function<T, String>,
    private val startedAt: ToLongFunction<T>,
    private val stamp: ObjLongConsumer<T>,
) {
    private val queued = ArrayDeque<T>()
    private var active: T? = null

    fun current(): T? = active

    fun lastQueued(): T? = queued.peekLast()

    fun queuedCount(): Int = queued.size

    fun enqueue(notice: T) {
        val noticeKey = key.apply(notice)
        dropQueued { key.apply(it) == noticeKey }
        queued.addLast(notice)
        while (queued.size > limit) queued.pollFirst()
    }

    fun dropQueued(discard: Predicate<T>) {
        val items = queued.iterator()
        while (items.hasNext()) {
            if (discard.test(items.next())) items.remove()
        }
    }

    fun replace(notice: T, nowMs: Long) {
        stamp.accept(notice, nowMs)
        active = notice
    }

    fun pause() {
        val previous = active ?: return
        queued.addFirst(previous)
        active = null
    }

    fun advance(nowMs: Long, durationMs: Long, shown: Consumer<T>): T? {
        val previous = active
        if (previous != null && nowMs - startedAt.applyAsLong(previous) < durationMs) return previous
        val next = queued.pollFirst()
        active = next
        if (next != null) {
            stamp.accept(next, nowMs)
            shown.accept(next)
        }
        return active
    }

    fun clear() {
        queued.clear()
        active = null
    }
}
