/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.trails

import kotlin.math.min

internal class HandUse(private val shrinksLate: Int) {
    private val kinds = IntArray(SLOTS)
    private val counts = IntArray(SLOTS)

    var kind = NONE
        private set

    init {
        clear()
    }

    fun uses(slot: Int, held: Int, left: Int, pressed: Boolean, seesPresses: Boolean): Int {
        val known = slot in 0 until SLOTS
        val before = if (known) kinds[slot] else NONE
        val had = if (known) counts[slot] else 0
        kind = if (left == 0 && before != NONE) before else held
        if (seesPresses && !pressed && before == shrinksLate) return 0
        val spent = before != NONE && (held == before && left < had || left == 0 && (had == 1 || pressed))
        return if (spent && pressed) min(MOST_USES, had - left) else if (spent || pressed) 1 else 0
    }

    fun keep(slot: Int, held: Int, left: Int) {
        kinds[slot] = held
        counts[slot] = left
    }

    fun clear() {
        kinds.fill(NONE)
        counts.fill(0)
        kind = NONE
    }

    companion object {
        const val SLOTS = 9
        const val NONE = -1
        private const val MOST_USES = 4
    }
}
