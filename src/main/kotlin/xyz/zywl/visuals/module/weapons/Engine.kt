/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.weapons

import java.util.Random

internal class Engine {
    @JvmField var running = true
    @JvmField var throttle = 0.0f
    @JvmField var phase = 0.0f
    private var sinceRev = 10.0f
    private var sinceStart = 10.0f
    @JvmField val shake = FloatArray(3)
    private val random = Random()
    @JvmField var started = false
    @JvmField var cut = false

    fun rev() {
        if (running) {
            sinceRev = 0.0f
        }
    }

    fun draw() {
        reset()
        started = true
        sinceStart = 0.0f
    }

    fun start() {
        if (!running) {
            running = true
            started = true
            sinceStart = 0.0f
        }
    }

    fun caught() {
        if (!running) {
            running = true
            sinceStart = -0.3f
        }
    }

    fun stop() {
        if (running) {
            running = false
            cut = true
            throttle = 0.0f
        }
    }

    fun idleShare(): Float {
        val t = Math.max(0.0f, Math.min(1.0f, (sinceStart - 0.35f) / 0.4f))
        return t * t * (3.0f - 2.0f * t)
    }

    fun update(dt: Float, vibration: Boolean) {
        sinceRev += dt
        sinceStart = Math.min(10.0f, sinceStart + dt)
        val target = when {
            !running -> 0.0f
            sinceRev < HOLD -> 1.0f
            else -> Math.max(0.0f, 1.0f - (sinceRev - HOLD) / FALL)
        }
        throttle = if (target > throttle) Math.min(target, throttle + dt / 0.06f) else target
        val speed = if (running) CRAWL + 4.48f * throttle else 0.0f
        phase = (phase + speed * dt) % 1000.0f
        val amp = if (!running || !vibration) 0.0f else 9.0E-4f + 0.0048f * throttle
        if (dt > 0.0f || amp == 0.0f) {
            shake[0] = (random.nextFloat() - 0.5f) * 2.0f * amp
            shake[1] = (random.nextFloat() - 0.5f) * 2.0f * amp
            shake[2] = (random.nextFloat() - 0.5f) * amp
        }
    }

    fun reset() {
        running = true
        throttle = 0.0f
        sinceRev = 10.0f
        sinceStart = 10.0f
        started = false
        cut = false
        shake[2] = 0.0f
        shake[1] = 0.0f
        shake[0] = 0.0f
    }

    companion object {
        private const val HOLD = 0.25f
        private const val FALL = 0.35f
        const val CRAWL = 0.12f
        const val RACE = 4.6f
    }
}
