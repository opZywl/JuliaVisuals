/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.trails

import kotlin.math.sqrt

internal class ThrowDemo(private val module: TrailsModule, private val reach: Double, private val turn: Int, private val every: Double) {
    private val live = ArrayList<Throw>()
    private var updates = 0L
    private var thrown = turn
    private var nextAt = 0.0
    private var swungAt = Double.NEGATIVE_INFINITY

    var swing = 0.0f
        private set

    val startX: Double
        get() = -reach

    val size: Int
        get() = live.size

    fun shot(i: Int): Throw = live[i]

    fun restart(clock: Double) {
        live.clear()
        nextAt = clock + FIRST + turn * SPREAD % every
        swungAt = Double.NEGATIVE_INFINITY
        swing = 0.0f
    }

    fun step(clock: Double, dt: Float, styles: Array<TrailStyleBase?>, count: Int) {
        updates++
        if (clock >= nextAt) {
            live.add(Throw(nextKind(), FIRST_ID - thrown++ % 1000))
            nextAt = clock + every
            swungAt = clock
        }
        val swung = ((clock - swungAt) / SWING).toFloat()
        swing = if (swung in 0.0f..1.0f) swung else 0.0f
        val scale = module.shotSize.getFloat() / 100.0f
        val length = module.shotLength.getFloat()
        for (i in live.indices.reversed()) {
            val t = live[i]
            val p = t.trail
            p.scale = scale
            p.maxLength = length
            p.teamColor = module.shotTint(t.kind.color)
            if (p.flying) {
                if (!p.hasLast) {
                    place(t, 0.0)
                    p.speed = t.speed()
                    p.moveSpeed = p.speed
                    module.advance(p, true, p.speed / 20.0, false, 0, clock - dt, FIRST_STEP, styles, count, updates - 1L)
                }
                place(t, t.age + dt)
                module.advance(p, true, t.speed() / 20.0, false, 0, clock, dt, styles, count, updates)
            } else {
                module.advance(p, true, 0.0, false, 0, clock, dt, styles, count, updates)
                t.age += dt
                if (t.age > LONGEST || p.faded(styles, count)) live.removeAt(i)
            }
        }
    }

    private fun place(t: Throw, age: Double) {
        t.age = age
        if (age >= FLIGHT) t.trail.flying = false
        val u = minOf(age, FLIGHT)
        t.x = -reach + HAND + t.vx * u
        t.y = HEIGHT + RISE * u - 0.5 * GRAVITY * u * u
        t.vy = RISE - GRAVITY * u
        val speed = t.speed().toDouble()
        t.trail.pose.at(t.x - t.vx / speed * t.kind.behind, t.y - t.vy / speed * t.kind.behind, 0.0, FACING)
    }

    private fun nextKind(): ShotKind {
        val shown = ORDER.filter { module.shotKinds.includes(it) }
        return if (shown.isEmpty()) ShotKind.PEARL else shown[thrown % shown.size]
    }

    internal inner class Throw(@JvmField val kind: ShotKind, id: Int) {
        @JvmField val trail = PlayerTrail(id, true)
        @JvmField val vx = (reach * 2.0 - HAND) / FLIGHT
        @JvmField var vy = RISE
        @JvmField var x = 0.0
        @JvmField var y = 0.0
        @JvmField var age = 0.0

        init {
            trail.flying = true
        }

        fun speed(): Float = sqrt(vx * vx + vy * vy).toFloat()
    }

    companion object {
        const val FACING = -90.0f
        private const val FIRST_ID = -10
        private const val FIRST = 0.2
        const val SELDOM = 1.1
        const val OFTEN = 0.8
        private const val SPREAD = 0.37
        private const val FLIGHT = 0.62
        private const val SWING = 0.3
        private const val LONGEST = 6.0
        private const val FIRST_STEP = 0.001f
        private const val HAND = 0.35
        private const val HEIGHT = 1.45
        private const val GRAVITY = 11.0
        private const val RISE = (0.08 - HEIGHT + 0.5 * GRAVITY * FLIGHT * FLIGHT) / FLIGHT
        private val ORDER = arrayOf(ShotKind.PEARL, ShotKind.ARROW, ShotKind.SNOWBALL, ShotKind.POTION, ShotKind.FIREBALL, ShotKind.EGG, ShotKind.BOTTLE, ShotKind.HOOK)
    }
}
