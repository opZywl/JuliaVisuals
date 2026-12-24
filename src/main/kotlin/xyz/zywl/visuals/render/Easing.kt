/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.render

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.pow

object Easing {
    private const val BACK_OVERSHOOT = 1.70158f

    @JvmField
    var instant = false

    @JvmStatic
    fun clamp01(t: Float): Float = if (t < 0.0f) 0.0f else if (t > 1.0f) 1.0f else t

    @JvmStatic
    fun clamp01(t: Double): Float = if (t < 0.0) 0.0f else if (t > 1.0) 1.0f else t.toFloat()

    @JvmStatic
    fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t

    @JvmStatic
    fun progress(t: Double, start: Double, end: Double): Float = clamp01((t - start) / (end - start))

    @JvmStatic
    fun inQuad(t: Float): Float = t * t

    @JvmStatic
    fun outQuad(t: Float): Float = 1.0f - (1.0f - t) * (1.0f - t)

    @JvmStatic
    fun inCubic(t: Float): Float = t * t * t

    @JvmStatic
    fun outCubic(t: Float): Float {
        val u = 1.0f - t
        return 1.0f - u * u * u
    }

    @JvmStatic
    fun inOutCubic(t: Float): Float {
        if (t < 0.5f) {
            return 4.0f * t * t * t
        }
        val u = -2.0f * t + 2.0f
        return 1.0f - u * u * u / 2.0f
    }

    @JvmStatic
    fun outQuart(t: Float): Float {
        val u = 1.0f - t
        return 1.0f - u * u * u * u
    }

    @JvmStatic
    fun outQuint(t: Float): Float {
        val u = 1.0f - t
        return 1.0f - u * u * u * u * u
    }

    @JvmStatic
    fun outExpo(t: Float): Float = if (t >= 1.0f) 1.0f else 1.0f - 2.0.pow((-10.0f * t).toDouble()).toFloat()

    @JvmStatic
    fun inOutSine(t: Float): Float = (-(cos(PI * t.toDouble()) - 1.0) / 2.0).toFloat()

    @JvmStatic
    fun outBack(t: Float): Float = outBack(t, BACK_OVERSHOOT)

    @JvmStatic
    fun outBack(t: Float, overshoot: Float): Float {
        val u = t - 1.0f
        return 1.0f + (overshoot + 1.0f) * u * u * u + overshoot * u * u
    }

    @JvmStatic
    fun smoothstep(edge0: Float, edge1: Float, x: Float): Float {
        val t = clamp01((x - edge0) / (edge1 - edge0))
        return t * t * (3.0f - 2.0f * t)
    }

    @JvmStatic
    fun approach(current: Float, target: Float, rate: Float, dt: Float): Float {
        if (instant) {
            return target
        }
        return current + (target - current) * (1.0f - exp((-rate * dt).toDouble()).toFloat())
    }
}
