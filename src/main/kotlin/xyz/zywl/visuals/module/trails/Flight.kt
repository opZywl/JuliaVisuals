/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.trails

import kotlin.math.atan2
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt
import xyz.zywl.visuals.fx.trail.TrailPose

internal class Flight(private val behind: Double, private val lift: Double) {
    private val from = DoubleArray(3)
    private val to = DoubleArray(3)
    private val way = DoubleArray(3)
    private val leaving = DoubleArray(3)
    private val arriving = DoubleArray(3)
    private val at = DoubleArray(3)
    private val heading = DoubleArray(3)
    private val first = DoubleArray(3)
    private var drawn = 0.0
    private var yaw = 0.0f
    private var flown = 0.0
    private var span = 1.0
    private var pace = 0.0f

    var started = false
        private set

    var ending = false
        private set

    var step = 0.0
        private set

    val via = DoubleArray(MOST_VIA * 3)
    var viaCount = 0
        private set

    var ticks = 0
        private set

    fun forget() {
        viaCount = 0
    }

    fun offBy(x: Double, y: Double, z: Double): Double {
        val dx = x - to[0]
        val dy = y - to[1]
        val dz = z - to[2]
        return if (started) sqrt(dx * dx + dy * dy + dz * dz) else 0.0
    }

    fun shift(trail: PlayerTrail?, x: Double, y: Double, z: Double) {
        set(at, x - to[0], y - to[1], z - to[2])
        val reach = max(BEND, offBy(x, y, z) * 3.0)
        for (i in 0..2) {
            from[i] += at[i]
            to[i] += at[i]
            for (k in 0 until viaCount) via[k * 3 + i] += at[i]
        }
        trail?.bend(at[0], at[1], at[2], reach)
    }

    fun next(x0: Double, y0: Double, z0: Double, x1: Double, y1: Double, z1: Double, motionX: Double, motionY: Double, motionZ: Double) {
        val dx = x1 - x0
        val dy = y1 - y0
        val dz = z1 - z0
        val long = sqrt(dx * dx + dy * dy + dz * dz)
        val fresh = !started
        if (fresh) {
            started = true
            set(to, x0, y0, z0)
            set(from, x0, y0, z0)
            set(first, x0, y0, z0)
            drawn = 1.0
        }
        depart()
        if (long > TINY) {
            set(way, dx / long, dy / long, dz / long)
            if (dx * dx + dz * dz > 1.0E-6) yaw = Math.toDegrees(atan2(-dx, dz)).toFloat()
        }
        if (fresh) way.copyInto(leaving)
        set(to, x1, y1, z1)
        val fast = sqrt(motionX * motionX + motionY * motionY + motionZ * motionZ)
        if (fast > TINY && (motionX * way[0] + motionY * way[1] + motionZ * way[2]) / fast > STEADY) {
            set(arriving, motionX / fast, motionY / fast, motionZ / fast)
        } else {
            way.copyInto(arriving)
        }
        measure()
    }

    fun end(part: Double) {
        val u = part.coerceIn(0.01, 1.0)
        endAt(from[0] + (to[0] - from[0]) * u, from[1] + (to[1] - from[1]) * u, from[2] + (to[2] - from[2]) * u, u)
    }

    fun endAt(x: Double, y: Double, z: Double, part: Double) {
        if (forward(x - from[0], y - from[1], z - from[2])) set(to, x, y, z) else from.copyInto(to)
        way.copyInto(arriving)
        span = part.coerceIn(0.01, 1.0)
        ending = true
        measure()
    }

    fun endAhead(distance: Double) {
        depart()
        for (i in 0..2) to[i] += way[i] * distance
        way.copyInto(arriving)
        span = 0.5
        ending = true
        measure()
    }

    fun rest() {
        depart()
        span = 0.01
        ending = true
        step = 0.0
    }

    fun over(partialTicks: Double): Boolean = ending && partialTicks >= span

    fun speed(): Float = pace

    fun forward(x: Double, y: Double, z: Double): Boolean = x * way[0] + y * way[1] + z * way[2] >= 0.0

    fun begin(pose: TrailPose) {
        pose.at(first[0], first[1] + lift, first[2], yaw)
    }

    fun place(pose: TrailPose, partialTicks: Double) {
        val u = min(1.0, partialTicks / span)
        note(u)
        curve(u)
        drawn = max(drawn, u)
        pose.at(at[0], at[1], at[2], yaw)
    }

    private fun note(until: Double) {
        var k = (drawn * PARTS + 1.0E-6).toInt() + 1
        while (k < until * PARTS - 1.0E-6 && viaCount < MOST_VIA) {
            curve(k.toDouble() / PARTS)
            at.copyInto(via, viaCount++ * 3)
            k++
        }
    }

    private fun curve(u: Double) {
        val u2 = u * u
        val u3 = u2 * u
        var length = 0.0
        for (i in 0..2) {
            val chord = to[i] - from[i]
            val a = leaving[i] * step
            val b = arriving[i] * step
            at[i] = from[i] + chord * (3.0 * u2 - 2.0 * u3) + a * (u3 - 2.0 * u2 + u) + b * (u3 - u2)
            heading[i] = chord * 6.0 * (u - u2) + a * (3.0 * u2 - 4.0 * u + 1.0) + b * (3.0 * u2 - 2.0 * u)
            length += heading[i] * heading[i]
        }
        length = sqrt(length)
        val back = min(behind, flown + step * u)
        for (i in 0..2) at[i] -= (if (length > TINY) heading[i] / length else arriving[i]) * back
        at[1] += lift
    }

    private fun depart() {
        if (drawn < 1.0) {
            note(1.0)
            if (viaCount < MOST_VIA) {
                curve(1.0)
                at.copyInto(via, viaCount++ * 3)
            }
        }
        drawn = 0.0
        if (flown + step > 0.0) ticks++
        flown += step
        to.copyInto(from)
        arriving.copyInto(leaving)
    }

    private fun measure() {
        val dx = to[0] - from[0]
        val dy = to[1] - from[1]
        val dz = to[2] - from[2]
        step = sqrt(dx * dx + dy * dy + dz * dz)
        pace = (step / span * 20.0).toFloat()
    }

    private fun set(v: DoubleArray, x: Double, y: Double, z: Double) {
        v[0] = x
        v[1] = y
        v[2] = z
    }

    private companion object {
        const val TINY = 1.0E-9
        const val STEADY = 0.5
        const val BEND = 8.0
        const val PARTS = 4
        const val MOST_VIA = 64
    }
}
