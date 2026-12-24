/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.ambience

import xyz.zywl.visuals.fx.Noise3
import xyz.zywl.visuals.fx.Rng
import xyz.zywl.visuals.render.Procedural

internal class Wind {
    @JvmField var dirX = 1.0f
    @JvmField var dirZ = 0.0f
    @JvmField var speed = 0.0f
    @JvmField var gust = 1.0f
    @JvmField var gustStarted = false
    @JvmField var time = 0.0

    private var angle = 0.0f
    private var gustT = -1.0f
    private var gustLength = 0.0f
    private var gustPeak = 0.0f
    private var gustWanted = 0.0f
    private var turbulence = 0.0f
    private val rng = Rng().seed(24301)
    private val curl = FloatArray(3)

    fun tick(dt: Float, fixedDegrees: Float, strength: Float, gustFrequency: Float, gustStrength: Float, turb: Float) {
        time += dt.toDouble()
        if (fixedDegrees.isNaN()) {
            angle = (time * 0.012 + 1.6 * Procedural.fbm((time * 0.004).toFloat(), 911).toDouble()).toFloat()
        } else {
            val target = Math.toRadians(fixedDegrees.toDouble() - 90.0).toFloat()
            val difference = (target - angle).toDouble()
            val diff = Math.atan2(Math.sin(difference), Math.cos(difference)).toFloat()
            angle += diff * Math.min(1.0f, dt * 1.5f)
        }
        dirX = Math.cos(angle.toDouble()).toFloat()
        dirZ = Math.sin(angle.toDouble()).toFloat()
        gustStarted = false
        if (gustWanted > 0.0f) {
            gustT = 0.0f
            gustLength = rng.range(2.5f, 5.0f)
            gustPeak = gustWanted * rng.range(0.9f, 1.1f)
            gustStarted = true
            gustWanted = 0.0f
        } else if (gustT < 0.0f && gustFrequency > 0.0f && gustStrength > 0.0f) {
            val perSecond = gustFrequency * 0.12f
            if (rng.next() < perSecond * dt) {
                gustT = 0.0f
                gustLength = rng.range(2.5f, 5.0f)
                gustPeak = gustStrength * rng.range(0.8f, 1.2f)
                gustStarted = true
            }
        }
        var g = 0.0f
        if (gustT >= 0.0f) {
            gustT += dt
            val up = Math.min(1.0f, gustT / 0.9f)
            val down = Math.min(1.0f, Math.max(0.0f, (gustLength - gustT) / 1.4f))
            g = up * up * (3.0f - 2.0f * up) * down
            if (gustT >= gustLength) {
                gustT = -1.0f
            }
        }
        gust = 1.0f + 1.6f * gustPeak * g
        speed = strength * MAX_SPEED * gust
        turbulence = turb
    }

    fun gustNow(strength: Float) {
        gustWanted = Math.max(0.5f, strength)
    }

    fun gustAmount(): Float = if (gust <= 1.0f) 0.0f else Math.min(1.0f, (gust - 1.0f) / 1.6f)

    fun velocity(x: Double, y: Double, z: Double, follow: Float, out: FloatArray?) {
        var tx = 0.0f
        var ty = 0.0f
        var tz = 0.0f
        if (turbulence > 0.0f) {
            Noise3.curl((x * 0.075).toFloat(), (y * 0.11).toFloat(), (z * 0.075 + time * 0.09).toFloat(), 4242, curl)
            val amp = turbulence * (0.8f + 0.25f * speed)
            tx = curl[0] * amp
            ty = curl[1] * amp * 0.45f
            tz = curl[2] * amp
        }
        val result = out!!
        result[0] = (dirX * speed + tx) * follow
        result[1] = ty * follow
        result[2] = (dirZ * speed + tz) * follow
    }

    fun swirl(x: Double, y: Double, z: Double, out: FloatArray?) {
        if (turbulence <= 0.0f) {
            val result = out!!
            result[2] = 0.0f
            result[1] = 0.0f
            result[0] = 0.0f
            return
        }
        Noise3.curl((x * 0.075).toFloat(), (y * 0.11).toFloat(), (z * 0.075 + time * 0.09).toFloat(), 4242, curl)
        val amp = turbulence * (0.8f + 0.25f * speed)
        val result = out!!
        result[0] = curl[0] * amp
        result[1] = curl[1] * amp * 0.45f
        result[2] = curl[2] * amp
    }

    fun compassDegrees(): Float {
        val degrees = Math.toDegrees(Math.atan2(dirZ.toDouble(), dirX.toDouble())).toFloat() + 90.0f
        return (degrees % 360.0f + 360.0f) % 360.0f
    }

    companion object {
        const val MAX_SPEED = 9.0f
    }
}
