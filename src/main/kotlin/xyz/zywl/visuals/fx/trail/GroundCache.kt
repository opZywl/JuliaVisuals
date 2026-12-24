/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.fx.trail

import net.minecraft.world.World
import xyz.zywl.visuals.fx.Terrain
import kotlin.math.floor

class GroundCache {
    private val keys = LongArray(SIZE)
    private val tops = DoubleArray(SIZE)
    private val used = BooleanArray(SIZE)
    private var world: World? = null
    private var since = 0L

    fun surface(w: World?, x: Double, y: Double, z: Double, up: Double, down: Double): Double {
        if (w == null) {
            return if (y - down <= 0.0 && 0.0 <= y + up) 0.0 else Double.NaN
        }
        val now = System.nanoTime()
        if (w !== world || now - since > FORGET_NANOS) {
            used.fill(false)
            world = w
            since = now
        }
        val bx = floor(x).toInt()
        val by = floor(y).toInt()
        val bz = floor(z).toInt()
        val key = BlockKeys.of(bx, by, bz)
        val h = BlockKeys.hash(key, HASH_SHIFT) and MASK
        for (i in 0 until PROBES) {
            val slot = (h + i) and MASK
            if (!used[slot]) {
                val top = Terrain.surfaceAt(w, bx + 0.5, bz + 0.5, y, up, down)
                used[slot] = true
                keys[slot] = key
                tops[slot] = top
                return top
            }
            if (keys[slot] == key) {
                return tops[slot]
            }
        }
        return Terrain.surfaceAt(w, bx + 0.5, bz + 0.5, y, up, down)
    }

    private companion object {
        private const val SIZE = 1024
        private const val MASK = SIZE - 1
        private const val HASH_SHIFT = 54
        private const val PROBES = 8
        private const val FORGET_NANOS = 1_000_000_000L
    }
}
