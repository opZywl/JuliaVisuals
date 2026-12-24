/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.fx

import net.minecraft.world.World
import xyz.zywl.visuals.render.Camera
import xyz.zywl.visuals.render.Easing
import kotlin.math.sqrt

class FxFrame {
    @JvmField
    var cam: Camera? = null

    @JvmField
    var viewX = 0.0

    @JvmField
    var viewY = 0.0

    @JvmField
    var viewZ = 0.0

    @JvmField
    var eyeX = 0.0

    @JvmField
    var eyeY = 0.0

    @JvmField
    var eyeZ = 0.0

    @JvmField
    var partialTicks = 0f

    @JvmField
    var dt = 0f

    @JvmField
    var now = 0L

    @JvmField
    var frameId = 0L

    @JvmField
    var preview = false

    @JvmField
    var world: World? = null

    @JvmField
    var firstPerson = false

    fun rx(worldX: Double): Double = worldX - viewX

    fun ry(worldY: Double): Double = worldY - viewY

    fun rz(worldZ: Double): Double = worldZ - viewZ

    fun distanceSqToEye(x: Double, y: Double, z: Double): Double {
        val ddx = x - eyeX
        val ddy = y - eyeY
        val ddz = z - eyeZ
        return ddx * ddx + ddy * ddy + ddz * ddz
    }

    fun nearCameraFade(x: Double, y: Double, z: Double, inner: Float, outer: Float): Float {
        if (!firstPerson) {
            return 1f
        }
        return Easing.smoothstep(inner, outer, sqrt(distanceSqToEye(x, y, z)).toFloat())
    }

    companion object {
        private var frameCounter = 0L

        @JvmStatic
        fun nextFrame(): Long = ++frameCounter

        @JvmStatic
        fun currentFrame(): Long = frameCounter
    }
}
