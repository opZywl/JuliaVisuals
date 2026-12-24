/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.sky

import java.util.Random

internal class Meteors {
    private val random = Random()
    private val start = FloatArray(MAX * 3)
    private val travel = FloatArray(MAX * 3)
    private val speed = FloatArray(MAX)
    private val length = FloatArray(MAX)
    private val age = FloatArray(MAX)
    private val life = FloatArray(MAX)
    private val alive = BooleanArray(MAX)
    private var showerLeft = 0.0f
    private var nextShower = 180.0f + random.nextFloat() * 240.0f
    private val heads = FloatArray(MAX * 4)
    private val tails = FloatArray(MAX * 4)

    fun update(dt: Float, frequency: Float) {
        for (i in 0 until MAX) {
            if (!alive[i]) continue
            age[i] += dt
            if (age[i] >= life[i]) alive[i] = false
        }
        if (frequency <= 0.0f || dt <= 0.0f) return

        nextShower -= dt
        if (nextShower <= 0.0f) {
            showerLeft = 25.0f
            nextShower = 240.0f + random.nextFloat() * 360.0f
        }
        showerLeft = Math.max(0.0f, showerLeft - dt)
        val perSecond = frequency * 0.3f * (if (showerLeft > 0.0f) 7.0f else 1.0f)
        if (random.nextFloat() < perSecond * dt) spawn()
    }

    private fun spawn() {
        for (i in 0 until MAX) {
            if (alive[i]) continue

            val az = random.nextDouble() * Math.PI * 2.0
            val el = Math.toRadians(20.0 + random.nextDouble() * 50.0)
            val sx = (Math.sin(az) * Math.cos(el)).toFloat()
            val sy = Math.sin(el).toFloat()
            val sz = (-Math.cos(az) * Math.cos(el)).toFloat()
            val l = Math.sqrt((sx * sx + sz * sz).toDouble()).toFloat()
            val ex = -sz / l
            val ez = sx / l
            val ux = -ez * sy
            val uy = ez * sx - ex * sz
            val uz = ex * sy
            var a = Math.toRadians(-60.0 - random.nextDouble() * 60.0)
            if (random.nextBoolean()) a = Math.PI - a
            val tx = (Math.cos(a) * ex.toDouble() + Math.sin(a) * ux.toDouble()).toFloat()
            val ty = (Math.sin(a) * uy.toDouble()).toFloat()
            val tz = (Math.cos(a) * ez.toDouble() + Math.sin(a) * uz.toDouble()).toFloat()
            val tl = Math.sqrt((tx * tx + ty * ty + tz * tz).toDouble()).toFloat()
            val base = i * 3
            start[base] = sx
            start[base + 1] = sy
            start[base + 2] = sz
            travel[base] = tx / tl
            travel[base + 1] = ty / tl
            travel[base + 2] = tz / tl
            speed[i] = Math.toRadians(28.0 + random.nextDouble() * 22.0).toFloat()
            length[i] = Math.toRadians(5.0 + random.nextDouble() * 8.0).toFloat()
            life[i] = 0.45f + random.nextFloat() * 0.6f
            age[i] = 0.0f
            alive[i] = true
            return
        }
    }

    fun heads(): FloatArray {
        fill()
        return heads
    }

    fun tails(): FloatArray = tails

    private fun fill() {
        for (i in 0 until MAX) {
            if (!alive[i]) {
                put(heads, i, 0.0f, 1.0f, 0.0f, 0.0f)
                put(tails, i, 1.0f, 0.0f, 0.0f, 0.1f)
                continue
            }
            val s = speed[i] * age[i]
            val c = Math.cos(s.toDouble()).toFloat()
            val n = Math.sin(s.toDouble()).toFloat()
            val base = i * 3
            val hx = start[base] * c + travel[base] * n
            val hy = start[base + 1] * c + travel[base + 1] * n
            val hz = start[base + 2] * c + travel[base + 2] * n
            val vx = travel[base] * c - start[base] * n
            val vy = travel[base + 1] * c - start[base + 1] * n
            val vz = travel[base + 2] * c - start[base + 2] * n
            val t = age[i] / life[i]
            val brightness = Math.min(1.0f, t * 8.0f) * (1.0f - smooth(0.55f, 1.0f, t))
            put(heads, i, hx, hy, hz, brightness)
            put(tails, i, vx, vy, vz, Math.max(0.01f, Math.min(length[i], s)))
        }
    }

    fun clear() {
        alive.fill(false)
    }

    private companion object {
        const val MAX = 4

        fun put(buffer: FloatArray, i: Int, x: Float, y: Float, z: Float, w: Float) {
            buffer[i * 4] = x
            buffer[i * 4 + 1] = y
            buffer[i * 4 + 2] = z
            buffer[i * 4 + 3] = w
        }

        fun smooth(a: Float, b: Float, x: Float): Float {
            val t = Math.max(0.0f, Math.min(1.0f, (x - a) / (b - a)))
            return t * t * (3.0f - 2.0f * t)
        }
    }
}
