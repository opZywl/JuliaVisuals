/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.watermark

class Spring {
    @JvmField
    var value: Float = 0.0f

    @JvmField
    var velocity: Float = 0.0f

    private var started = false

    fun update(target: Float, omega: Float, dt: Float): Float {
        if (!started) {
            started = true
            value = target
            velocity = 0.0f
            return value
        }
        if (dt <= 0.0f) {
            return value
        }
        val d = value - target
        val e = Math.exp((-omega * dt).toDouble()).toFloat()
        val k = velocity + omega * d
        value = target + (d + k * dt) * e
        velocity = (velocity - omega * k * dt) * e
        if (Math.abs(value - target) < 0.001f && Math.abs(velocity) < 0.01f) {
            value = target
            velocity = 0.0f
        }
        return value
    }

    fun snap(v: Float) {
        started = true
        value = v
        velocity = 0.0f
    }

    fun isStarted(): Boolean = started

    fun isSettled(target: Float): Boolean = Math.abs(value - target) < 0.01f && Math.abs(velocity) < 0.05f
}
