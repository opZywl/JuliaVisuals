/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.ambience

import net.minecraft.util.BlockPos
import net.minecraft.world.World
import xyz.zywl.visuals.fx.Rng
import xyz.zywl.visuals.render.Camera
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.render.ViewFrustum

internal class AmbientEnv {
    @JvmField var world: World? = null
    @JvmField var camX = 0.0
    @JvmField var camY = 0.0
    @JvmField var camZ = 0.0
    @JvmField var radius = 0.0f
    @JvmField var outdoorsOnly = false
    @JvmField var dayCycle = false
    @JvmField var daylight = 0.0f
    @JvmField var light = 1.0f
    @JvmField var globalAlpha = 0.0f
    @JvmField var paused = false
    @JvmField var wind = Wind()
    @JvmField val rng = Rng()
    @JvmField var preview = false
    @JvmField var flatGround = Double.NaN
    @JvmField var previewCap = 200
    @JvmField var previewFar = 64.0f
    @JvmField var time = 0.0
    @JvmField var tickCount = 0L
    @JvmField var partialTicks = 0.0f
    @JvmField var viewX = 0.0
    @JvmField var viewY = 0.0
    @JvmField var viewZ = 0.0
    @JvmField var eyeX = 0.0
    @JvmField var eyeY = 0.0
    @JvmField var eyeZ = 0.0
    @JvmField var cam: Camera? = null
    @JvmField var frustum: ViewFrustum? = null
    @JvmField var fogStart = 1.0E9f
    @JvmField var fogEnd = 2.0E9f
    @JvmField var fogColor = -4138753
    @JvmField var frameDt = 0.0f
    @JvmField var skyPass = false

    private val groundY = IntArray(CACHE * CACHE)
    private val groundStamp = IntArray(CACHE * CACHE)
    private var cacheX0 = 0
    private var cacheZ0 = 0
    private var stamp = 1
    private val probe = BlockPos.MutableBlockPos()

    init {
        rng.seed(System.nanoTime().toInt())
    }

    fun tickCache() {
        val cx = Math.floor(camX).toInt()
        val cz = Math.floor(camZ).toInt()
        val half = CACHE / 2
        if (Math.abs(cx - (cacheX0 + half)) > 24 || Math.abs(cz - (cacheZ0 + half)) > 24) {
            cacheX0 = cx - half
            cacheZ0 = cz - half
            ++stamp
        } else if (tickCount % 20L == 0L) {
            ++stamp
        }
    }

    fun forgetGround() {
        ++stamp
    }

    fun groundAt(x: Double, z: Double): Double {
        if (preview) {
            return flatGround
        }
        val bx = Math.floor(x).toInt()
        val bz = Math.floor(z).toInt()
        val ix = bx - cacheX0
        val iz = bz - cacheZ0
        if (ix >= 0 && iz >= 0 && ix < CACHE && iz < CACHE) {
            val k = ix * CACHE + iz
            if (groundStamp[k] != stamp) {
                groundStamp[k] = stamp
                groundY[k] = lookUpGround(bx, bz)
            }
            return if (groundY[k] == Int.MIN_VALUE) Double.NaN else groundY[k].toDouble()
        }
        val y = lookUpGround(bx, bz)
        return if (y == Int.MIN_VALUE) Double.NaN else y.toDouble()
    }

    private fun lookUpGround(bx: Int, bz: Int): Int {
        if (world == null) {
            return Int.MIN_VALUE
        }
        probe.set(bx, 64, bz)
        if (!world!!.isBlockLoaded(probe)) {
            return Int.MIN_VALUE
        }
        return world!!.getPrecipitationHeight(probe).getY()
    }

    fun solidAt(x: Double, y: Double, z: Double): Boolean {
        if (preview) {
            return y < flatGround
        }
        if (world == null || y < 0.0 || y >= 256.0) {
            return false
        }
        probe.set(Math.floor(x).toInt(), Math.floor(y).toInt(), Math.floor(z).toInt())
        return world!!.getBlockState(probe).getBlock().getMaterial().blocksMovement()
    }

    fun liquidAt(x: Double, y: Double, z: Double): Boolean {
        if (preview || world == null || y < 0.0 || y >= 256.0) {
            return false
        }
        probe.set(Math.floor(x).toInt(), Math.floor(y).toInt(), Math.floor(z).toInt())
        return world!!.getBlockState(probe).getBlock().getMaterial().isLiquid()
    }

    fun floorBelow(x: Double, y: Double, z: Double, depth: Int): Double {
        if (preview) {
            return if (y >= flatGround && y - flatGround <= depth.toDouble()) flatGround else Double.NaN
        }
        if (world == null) {
            return Double.NaN
        }
        val bx = Math.floor(x).toInt()
        val bz = Math.floor(z).toInt()
        val top = Math.floor(y).toInt()
        var by = top
        while (by >= Math.max(0, top - depth)) {
            probe.set(bx, by, bz)
            val m = world!!.getBlockState(probe).getBlock().getMaterial()
            if (m.blocksMovement() || m.isLiquid()) {
                return if (by == top) Double.NaN else (by + 1).toDouble()
            }
            --by
        }
        return Double.NaN
    }

    fun headroom(x: Double, y: Double, z: Double, max: Int): Double {
        if (preview) {
            return max.toDouble()
        }
        if (world == null) {
            return 0.0
        }
        val bx = Math.floor(x).toInt()
        val bz = Math.floor(z).toInt()
        val y0 = Math.floor(y).toInt()
        var by = y0
        while (by < y0 + max && by < 256) {
            probe.set(bx, by, bz)
            if (world!!.getBlockState(probe).getBlock().getMaterial().blocksMovement()) {
                return by.toDouble() - y
            }
            ++by
        }
        return max.toDouble()
    }

    fun edgeFade(dx: Double, dz: Double, r: Float): Float {
        val d = Math.sqrt(dx * dx + dz * dz)
        return 1.0f - Easing.smoothstep(r * 0.8f, r, d.toFloat())
    }

    fun fog(dist: Double): Float {
        if (dist <= fogStart.toDouble()) {
            return 0.0f
        }
        return Easing.clamp01(((dist - fogStart.toDouble()) / Math.max(0.001, (fogEnd - fogStart).toDouble())).toFloat())
    }

    companion object {
        private const val CACHE = 200

        @JvmStatic
        fun nearFade(dist: Double): Float = Easing.smoothstep(0.55f, 1.35f, dist.toFloat())
    }
}
