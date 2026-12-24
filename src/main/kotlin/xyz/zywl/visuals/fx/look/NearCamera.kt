/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.fx.look

import xyz.zywl.visuals.render.Camera
import xyz.zywl.visuals.render.Easing

object NearCamera {
    const val OUTER = 1.2f
    const val INNER = 0.48f
    const val DARK_WITHIN = 1.5f
    const val DARK_CAP = 0.35f
    private const val DARK_GONE = 2.0f

    @JvmStatic
    fun fade(cam: Camera?, x: Double, y: Double, z: Double): Float {
        if (cam == null) {
            return 1.0f
        }
        val d = Math.sqrt(cam.distanceSq(x, y, z)).toFloat()
        return Easing.smoothstep(INNER, OUTER, d)
    }

    @JvmStatic
    fun dark(cam: Camera?, x: Double, y: Double, z: Double, alpha: Float): Float {
        if (cam == null || alpha <= DARK_CAP) {
            return alpha
        }
        val d = Math.sqrt(cam.distanceSq(x, y, z)).toFloat()
        val k = Easing.smoothstep(DARK_WITHIN, DARK_GONE, d)
        return DARK_CAP + (alpha - DARK_CAP) * k
    }
}
