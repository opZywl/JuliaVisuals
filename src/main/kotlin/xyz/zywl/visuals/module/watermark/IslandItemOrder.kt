/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.watermark

import java.util.function.Function

/** Presentation order only. The fixed emblem and settings button never participate in reordering. */
internal class IslandItemOrder<T : Any>(private val idOf: Function<T, String>) {
    fun find(all: List<T>, id: String?): T? = all.firstOrNull { idOf.apply(it) == id }

    fun rebuild(all: List<T>, savedIds: List<String?>, first: T, last: T, out: MutableList<T>) {
        out.clear()
        for (id in savedIds) {
            val item = find(all, id) ?: continue
            if (item !== first && item !== last && item !in out) out.add(item)
        }
        // Unknown or newly registered display items retain registration order.
        for (item in all) {
            if (item !== first && item !== last && item !in out) out.add(item)
        }
    }

    fun movedIds(middle: List<T>, from: Int, to: Int): List<String>? {
        if (from !in middle.indices || to !in middle.indices || from == to) return null
        val ids = middle.mapTo(ArrayList(middle.size)) { idOf.apply(it) }
        ids.add(to, ids.removeAt(from))
        return ids
    }
}
