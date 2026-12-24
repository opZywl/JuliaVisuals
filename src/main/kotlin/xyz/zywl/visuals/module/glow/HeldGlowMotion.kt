/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.glow

/** Motion of the first-person item glow. Only time and visual settings drive these oscillators. */
internal class HeldGlowMotion {
    private var pulseClock = 0.0f
    private var flickerClock = 0.0f
    private var flowClock = 0.0f
    private var shimmerClock = 0.0f

    var pulseGain = 1.0f
        private set
    var pulseSize = 1.0f
        private set
    var shimmerPosition = 0.0f
        private set

    fun updatePulse(dt: Float, depth: Float, speed: Float, useHeartbeat: Boolean) {
        pulseClock = (pulseClock + dt * speed) % 1000.0f
        pulseGain = 1.0f
        pulseSize = 1.0f
        if (depth > 0.0f) {
            val phase = pulseClock - Math.floor(pulseClock.toDouble()).toFloat()
            val shape = if (useHeartbeat) {
                heartbeat(phase)
            } else {
                0.5f + 0.5f * Math.cos(phase.toDouble() * Math.PI * 2.0).toFloat()
            }
            pulseGain = 1.0f - depth + depth * shape
            pulseSize = 1.0f + 0.3f * depth * (shape - 0.5f)
        }
    }

    fun updateFlicker(dt: Float, strength: Float, speed: Float): Float {
        flickerClock = (flickerClock + dt * speed) % 4096.0f
        return if (strength > 0.0f) 1.0f - strength * 0.75f * smoothNoise(flickerClock) else 1.0f
    }

    fun updateFlow(dt: Float, speed: Float): Float {
        flowClock = (flowClock + dt * speed * 0.9f) % 4096.0f
        return flowClock
    }

    /** Advance only while shimmer is enabled; a pause retains the last position. */
    fun updateShimmer(dt: Float, speed: Float, pause: Float): Boolean {
        val sweep = 0.7f / Math.max(0.05f, speed)
        val cycle = sweep + pause
        shimmerClock = (shimmerClock + dt) % Math.max(0.05f, cycle)
        if (shimmerClock < sweep) {
            shimmerPosition = -0.25f + 1.5f * (shimmerClock / sweep)
            return true
        }
        return false
    }

    private fun heartbeat(phase: Float): Float {
        val a = (phase - 0.1f) / 0.05f
        val b = (phase - 0.3f) / 0.06f
        return Math.min(1.0f, Math.max(Math.exp((-a * a).toDouble()).toFloat(), 0.75f * Math.exp((-b * b).toDouble()).toFloat()))
    }

    private fun smoothNoise(t: Float): Float {
        val i = Math.floor(t.toDouble()).toInt()
        val f = t - i.toFloat()
        val u = f * f * (3.0f - 2.0f * f)
        return hash(i) + (hash(i + 1) - hash(i)) * u
    }

    private fun hash(n: Int): Float {
        var x = n * 668265261
        x = x xor (x ushr 15)
        x *= 739982445
        x = x xor (x ushr 12)
        return (x and 0xFFFF).toFloat() / 65535.0f
    }
}
