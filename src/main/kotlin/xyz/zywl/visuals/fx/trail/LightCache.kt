/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.fx.trail

import net.minecraft.util.BlockPos
import net.minecraft.world.EnumSkyBlock
import net.minecraft.world.World
import xyz.zywl.visuals.fx.look.LightBoost
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

class LightCache {
    private val keys = LongArray(SIZE)
    private val values = FloatArray(SIZE)
    private val used = BooleanArray(SIZE)
    private var world: World? = null
    private var since = 0L
    private var skyDarkening = 0

    fun frame(w: World?, partialTicks: Float) {
        val d = w?.calculateSkylightSubtracted(partialTicks) ?: 0
        if (d != skyDarkening) {
            skyDarkening = d
            used.fill(false)
        }
    }

    fun at(w: World?, x: Double, y: Double, z: Double): Float = LightBoost.lift(raw(w, x, y, z))

    private fun raw(w: World?, x: Double, y: Double, z: Double): Float {
        if (w == null) {
            return 1f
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
                val v = look(w, bx, by, bz, skyDarkening)
                used[slot] = true
                keys[slot] = key
                values[slot] = v
                return v
            }
            if (keys[slot] == key) {
                return values[slot]
            }
        }
        return look(w, bx, by, bz, skyDarkening)
    }

    private companion object {
        private const val SIZE = 512
        private const val MASK = SIZE - 1
        private const val HASH_SHIFT = 55
        private const val PROBES = 8
        private const val FORGET_NANOS = 500_000_000L
        private val CURVE = FloatArray(16) { i ->
            val f = 1f - i.toFloat() / 15f
            (1f - f) / (f * 3f + 1f) * 0.95f + 0.05f
        }

        private fun look(w: World, x: Int, y: Int, z: Int, skyDarkening: Int): Float {
            if (y < 0 || y > 255) {
                return 1f
            }
            val pos = BlockPos(x, y, z)
            val sky = w.getLightFor(EnumSkyBlock.SKY, pos) - skyDarkening
            val block = w.getLightFor(EnumSkyBlock.BLOCK, pos)
            val level = max(0, min(15, max(sky, block)))
            return 0.12f + 0.88f * CURVE[level]
        }
    }
}
