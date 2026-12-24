/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.fx

import net.minecraft.block.BlockSnow
import net.minecraft.block.material.Material
import net.minecraft.block.state.IBlockState
import net.minecraft.init.Blocks
import net.minecraft.util.AxisAlignedBB
import net.minecraft.util.BlockPos
import net.minecraft.world.World
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

object Terrain {
    private const val OPAQUE = 0xFF000000.toInt()
    private val BOXES = ArrayList<AxisAlignedBB>()

    private fun topIn(w: World, pos: BlockPos, minX: Double, minZ: Double, maxX: Double, maxZ: Double): Double {
        val state = w.getBlockState(pos)
        val block = state.block
        if (block.material == Material.air) {
            return Double.NaN
        }
        if (block === Blocks.snow_layer) {
            return pos.y.toDouble() + (state.getValue(BlockSnow.LAYERS) as Int).toDouble() * 0.125
        }
        BOXES.clear()
        val probe = AxisAlignedBB(minX, pos.y.toDouble() - 0.01, minZ, maxX, pos.y.toDouble() + 1.6, maxZ)
        try {
            block.addCollisionBoxesToList(w, pos, state, probe, BOXES, null)
        } catch (e: RuntimeException) {
            return Double.NaN
        }
        var top = Double.NaN
        for (i in BOXES.indices) {
            val maxY = BOXES[i].maxY
            if (top.isNaN() || maxY > top) {
                top = maxY
            }
        }
        return top
    }

    private fun topAt(w: World, pos: BlockPos, x: Double, z: Double): Double = topIn(w, pos, x - 0.02, z - 0.02, x + 0.02, z + 0.02)

    @JvmStatic
    fun surfaceAt(w: World?, x: Double, z: Double, refY: Double, up: Double, down: Double): Double {
        if (w == null) {
            return refY
        }
        val bx = floor(x).toInt()
        val bz = floor(z).toInt()
        val top = floor(refY + up).toInt()
        val bottom = floor(refY - down).toInt() - 1
        for (y in top downTo bottom) {
            val h = topAt(w, BlockPos(bx, y, bz), x, z)
            if (h.isNaN()) {
                continue
            }
            if (h > refY + up + 0.001) {
                return Double.NaN
            }
            return if (h >= refY - down - 0.001) h else Double.NaN
        }
        return Double.NaN
    }

    @JvmStatic
    fun standingSurface(w: World?, minX: Double, minZ: Double, maxX: Double, maxZ: Double, feetY: Double): Double {
        if (w == null) {
            return feetY
        }
        var best = Double.NaN
        val x0 = floor(minX + 0.001).toInt()
        val x1 = floor(maxX - 0.001).toInt()
        val z0 = floor(minZ + 0.001).toInt()
        val z1 = floor(maxZ - 0.001).toInt()
        val yTop = floor(feetY + 0.2).toInt()
        val yBottom = floor(feetY - 0.7).toInt()
        for (bx in x0..x1) {
            for (bz in z0..z1) {
                val sx = max(minX, min(maxX, bx.toDouble() + 0.5))
                val sz = max(minZ, min(maxZ, bz.toDouble() + 0.5))
                for (y in yTop downTo yBottom) {
                    val pos = BlockPos(bx, y, bz)
                    var h = topIn(w, pos, minX, minZ, maxX, maxZ)
                    if (h.isNaN()) {
                        h = topAt(w, pos, sx, sz)
                    }
                    if (h.isNaN() || !(h <= feetY + 0.2) || !(h >= feetY - 0.7)) {
                        continue
                    }
                    if (best.isNaN() || h > best) {
                        best = h
                    }
                    break
                }
            }
        }
        return best
    }

    @JvmStatic
    fun mapColor(w: World?, x: Double, y: Double, z: Double, fallback: Int): Int {
        if (w == null) {
            return fallback
        }
        val atFeet = w.getBlockState(BlockPos(floor(x), floor(y + 0.05), floor(z)))
        if (atFeet.block === Blocks.snow_layer || atFeet.block === Blocks.carpet) {
            return colorOf(atFeet, fallback)
        }
        var pos = BlockPos(floor(x), floor(y - 0.01), floor(z))
        for (i in 0 until 2) {
            val state = w.getBlockState(pos)
            if (state.block.material != Material.air) {
                return colorOf(state, fallback)
            }
            pos = pos.down()
        }
        return fallback
    }

    private fun colorOf(state: IBlockState, fallback: Int): Int {
        val mapColor = state.block.getMapColor(state)
        return if (mapColor != null && mapColor.colorValue != 0) OPAQUE or mapColor.colorValue else fallback
    }

    class HeightField private constructor(
        private val baseY: Double,
        private val minX: Double,
        private val minZ: Double,
        private val res: Int,
        private val size: Int,
        private val tops: FloatArray?,
    ) {
        fun baseY(): Double = baseY

        fun at(x: Double, z: Double): Double {
            val samples = tops ?: return baseY
            val i = floor((x - minX) * res.toDouble()).toInt()
            val j = floor((z - minZ) * res.toDouble()).toInt()
            if (i < 0 || j < 0 || i >= size || j >= size) {
                return baseY
            }
            val h = samples[i * size + j]
            return if (h.isNaN()) Double.NaN else baseY + h.toDouble()
        }

        fun isFlat(): Boolean = tops == null

        companion object {
            private const val MAX_SIZE = 96

            @JvmStatic
            fun flat(baseY: Double): HeightField = HeightField(baseY, 0.0, 0.0, 1, 0, null)

            @JvmStatic
            fun sample(w: World?, x: Double, baseY: Double, z: Double, radius: Double, res: Int): HeightField {
                if (w == null) {
                    return flat(baseY)
                }
                val minX = floor(x - radius)
                val minZ = floor(z - radius)
                val size = min(ceil(x + radius - minX).toInt() * res + 1, MAX_SIZE)
                val tops = FloatArray(size * size)
                var level = true
                for (i in 0 until size) {
                    for (j in 0 until size) {
                        val sx = minX + (i.toDouble() + 0.5) / res.toDouble()
                        val sz = minZ + (j.toDouble() + 0.5) / res.toDouble()
                        var h = surfaceAt(w, sx, sz, baseY, 1.0, 1.0)
                        if (!h.isNaN() && liquidOn(w, sx, h, sz)) {
                            h = Double.NaN
                        }
                        tops[i * size + j] = (if (h.isNaN()) Double.NaN else h - baseY).toFloat()
                        level = level and (!h.isNaN() && abs(h - baseY) < 0.001)
                    }
                }
                return if (level) flat(baseY) else HeightField(baseY, minX, minZ, res, size, tops)
            }

            private fun liquidOn(w: World, x: Double, top: Double, z: Double): Boolean {
                val pos = BlockPos(floor(x).toInt(), floor(top + 0.001).toInt(), floor(z).toInt())
                return w.getBlockState(pos).block.material.isLiquid
            }
        }
    }
}
