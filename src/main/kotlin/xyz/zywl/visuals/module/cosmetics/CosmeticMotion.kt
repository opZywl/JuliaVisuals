/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.cosmetics

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

internal class CosmeticMotion {
    @JvmField var run = 0.0
    @JvmField var climb = 0.0
    @JvmField var air = 0.0
    @JvmField var fly = 0.0
    @JvmField var sneak = 0.0
    @JvmField var turn = 0.0
    @JvmField var stride = 0.0
    @JvmField var phase = 0.0
    @JvmField var beat = IDLE_BEAT
    @JvmField var open = IDLE_OPEN
    @JvmField var spread = IDLE_SPREAD
    @JvmField var raise = 0.0
    @JvmField var bob = 0.0
    private var burst = 0.0
    private var pace = IDLE_PACE
    private var bobSpeed = 0.0
    private var grounded = true

    fun step(dt: Double, speed: Double, climbing: Double, onGround: Boolean, flying: Boolean, sneaking: Boolean, turning: Double, reacts: Boolean) {
        val t = min(0.1, max(0.0, dt))
        if (!reacts) {
            settle(t, 0.0, 0.0, false, false, false, 0.0)
            return
        }
        if (grounded && !onGround && climbing > 1.0) burst = 1.0
        if (!grounded && onGround) bobSpeed -= min(5.0, abs(climb) * 0.35)
        grounded = onGround
        settle(t, min(1.35, speed / SPRINT), max(-24.0, min(12.0, climbing)), !onGround, flying, sneaking, turning)
    }

    fun demo(dt: Double, time: Double) {
        val t = min(0.1, max(0.0, dt))
        val at = time % DEMO
        burst = max(burst, if (at in 3.2..4.9) 0.85 else 0.0)
        settle(t, 0.0, 0.0, false, false, false, 0.0)
    }

    private fun settle(dt: Double, toRun: Double, toClimb: Double, inAir: Boolean, flying: Boolean, sneaking: Boolean, turning: Double) {
        run = near(run, toRun, 7.0, dt)
        climb = near(climb, toClimb, 12.0, dt)
        air = near(air, if (inAir) 1.0 else 0.0, 9.0, dt)
        fly = near(fly, if (flying) 1.0 else 0.0, 6.0, dt)
        sneak = near(sneak, if (sneaking) 1.0 else 0.0, 9.0, dt)
        turn = near(turn, max(-1.0, min(1.0, turning / 420.0)), 8.0, dt)
        stride += dt * (2.0 + 10.5 * run) * (1.0 - air)
        burst = max(0.0, burst - dt * 1.7)
        val fall = min(1.0, max(0.0, -climb - 1.5) / 9.0) * (1.0 - fly)
        val push = smooth(min(1.0, burst * 1.6))
        val still = 1.0 - min(1.0, run + air)
        var toBeat = IDLE_BEAT * still + 0.095 * min(1.0, run) + 0.05 * air
        toBeat += push * 0.42 + fly * (0.34 + 0.08 * min(1.0, run))
        toBeat *= 1.0 - 0.65 * sneak
        var toPace = IDLE_PACE + 3.4 * min(1.0, run) + 2.0 * air
        toPace += push * 7.0 + fly * 4.6 + fall * 5.0
        var toOpen = IDLE_OPEN + 0.34 * min(1.2, run) * (1.0 - air) - 0.30 * push - 0.34 * fall - 0.26 * fly
        toOpen += sneak * 0.42
        var toSpread = IDLE_SPREAD - 0.30 * min(1.2, run) * (1.0 - air) + 0.14 * push + 0.18 * fall + 0.14 * fly
        toSpread -= sneak * 0.46
        val toRaise = 0.30 * fall + 0.10 * push + 0.08 * fly - 0.10 * sneak - 0.05 * run * (1.0 - air)
        beat = near(beat, toBeat, 6.5, dt)
        pace = near(pace, toPace, 7.0, dt)
        open = near(open, toOpen, 6.0, dt)
        spread = near(spread, toSpread, 6.0, dt)
        raise = near(raise, toRaise, 6.0, dt)
        phase += pace * dt
        if (phase > 4096.0 * PI) phase -= 4096.0 * PI
        bobSpeed += (-bob * 150.0 - bobSpeed * 13.0) * dt
        bob = max(-0.22, min(0.22, bob + bobSpeed * dt))
    }

    fun flap(tempo: Double): Double {
        val p = phase * tempo
        return p + 0.34 * sin(p)
    }

    companion object {
        const val IDLE_BEAT = 0.075
        const val IDLE_OPEN = 0.50
        const val IDLE_SPREAD = 0.94
        const val IDLE_PACE = 1.9
        const val SPRINT = 5.6
        const val DEMO = 8.0

        fun near(from: Double, to: Double, rate: Double, dt: Double): Double = to + (from - to) * exp(-rate * dt)

        private fun smooth(t: Double): Double = t * t * (3.0 - 2.0 * t)
    }
}
