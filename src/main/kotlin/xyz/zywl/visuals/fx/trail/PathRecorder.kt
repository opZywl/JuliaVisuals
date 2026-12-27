/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.fx.trail

import kotlin.math.max
import kotlin.math.sqrt

class PathRecorder(private val capacity: Int) {
    private val xs = DoubleArray(capacity)
    private val ys = DoubleArray(capacity)
    private val zs = DoubleArray(capacity)
    private val dist = DoubleArray(capacity)
    private val time = DoubleArray(capacity)
    private val speed = FloatArray(capacity)
    private val yaw = FloatArray(capacity)
    private val flags = ByteArray(capacity)
    private var first = 0
    private var count = 0
    private var traveled = 0.0
    private var lastX = 0.0
    private var lastY = 0.0
    private var lastZ = 0.0
    private var lastSampleTime = 0.0
    private var hasLast = false
    private var broken = false

    fun feed(x: Double, y: Double, z: Double, t: Double, spd: Float, bodyYaw: Float, state: Int, spacing: Double, grow: Boolean): Boolean {
        if (!grow) {
            breakRun()
            return false
        }
        if (!hasLast) {
            hasLast = true
            moveTo(x, y, z, t)
            add(x, y, z, t, spd, bodyYaw, state)
            return true
        }
        val moved = fromLast(x, y, z)
        val far = moved >= spacing
        val due = moved > MIN_MOVE && t - lastSampleTime >= MOVING_SAMPLE_SECONDS
        if (!far && !due) {
            return false
        }
        traveled += moved
        moveTo(x, y, z, t)
        add(x, y, z, t, spd, bodyYaw, state)
        return true
    }

    private fun moveTo(x: Double, y: Double, z: Double, t: Double) {
        lastX = x
        lastY = y
        lastZ = z
        lastSampleTime = t
    }

    private fun fromLast(x: Double, y: Double, z: Double): Double {
        val dx = x - lastX
        val dy = y - lastY
        val dz = z - lastZ
        return sqrt(dx * dx + dy * dy + dz * dz)
    }

    private fun add(x: Double, y: Double, z: Double, t: Double, spd: Float, bodyYaw: Float, state: Int) {
        val i: Int
        if (count == capacity) {
            i = first
            first = (first + 1) % capacity
        } else {
            i = (first + count) % capacity
            count++
        }
        xs[i] = x
        ys[i] = y
        zs[i] = z
        dist[i] = traveled
        time[i] = t
        speed[i] = spd
        yaw[i] = bodyYaw
        flags[i] = (state or (if (broken) BREAK else 0)).toByte()
        broken = false
    }

    fun finish(x: Double, y: Double, z: Double, t: Double, spd: Float, bodyYaw: Float, state: Int) {
        if (!hasLast) {
            return
        }
        val moved = fromLast(x, y, z)
        if (moved > MIN_MOVE) {
            traveled += moved
            add(x, y, z, t, spd, bodyYaw, state)
        }
        hasLast = false
        broken = true
    }

    fun breakRun() {
        if (hasLast) {
            broken = true
        }
        hasLast = false
    }

    fun bend(dx: Double, dy: Double, dz: Double, reach: Double) {
        if (!attached()) return
        lastX += dx
        lastY += dy
        lastZ += dz
        var k = count - 1
        while (k >= 0) {
            val i = at(k)
            val u = (traveled - dist[i]) / reach
            if (u >= 1.0) break
            val w = 1.0 - u * u * (3.0 - 2.0 * u)
            xs[i] += dx * w
            ys[i] += dy * w
            zs[i] += dz * w
            k--
            if ((flags[i].toInt() and BREAK) != 0) break
        }
        for (j in max(1, k + 1) until count) {
            val i = at(j)
            val before = at(j - 1)
            val sx = xs[i] - xs[before]
            val sy = ys[i] - ys[before]
            val sz = zs[i] - zs[before]
            dist[i] = dist[before] + sqrt(sx * sx + sy * sy + sz * sz)
        }
        traveled = dist[at(count - 1)]
    }

    fun expire(now: Double, maxAge: Double, maxLength: Double, headTravel: Double) {
        val headDist = traveled + headTravel
        while (count > 0 && (now - time[first] > maxAge || headDist - dist[first] > maxLength)) {
            first = (first + 1) % capacity
            count--
        }
    }

    fun reset() {
        first = 0
        count = 0
        hasLast = false
        broken = false
        traveled = 0.0
    }

    fun attached(): Boolean = hasLast && count > 0

    fun count(): Int = count

    private fun at(i: Int): Int = (first + i) % capacity

    fun x(i: Int): Double = xs[at(i)]

    fun y(i: Int): Double = ys[at(i)]

    fun z(i: Int): Double = zs[at(i)]

    fun distance(i: Int): Double = dist[at(i)]

    fun time(i: Int): Double = time[at(i)]

    fun speed(i: Int): Float = speed[at(i)]

    fun yaw(i: Int): Float = yaw[at(i)]

    fun flags(i: Int): Int = flags[at(i)].toInt()

    fun traveled(): Double = traveled

    fun newestTime(): Double = if (count == 0) Double.NaN else time[at(count - 1)]

    fun sinceLast(x: Double, y: Double, z: Double): Double = if (attached()) fromLast(x, y, z) else 0.0

    companion object {
        const val ON_GROUND = 1
        const val SPRINTING = 2
        const val SNEAKING = 4
        const val IN_WATER = 8
        const val FLYING = 16
        const val RIDING = 32
        const val BREAK = 64
        private const val MOVING_SAMPLE_SECONDS = 0.05
        private const val MIN_MOVE = 0.002
    }
}
