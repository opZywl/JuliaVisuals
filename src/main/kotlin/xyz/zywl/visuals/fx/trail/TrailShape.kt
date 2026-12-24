/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.fx.trail

import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

class TrailShape {
    @JvmField
    val x = DoubleArray(MAX)

    @JvmField
    val y = DoubleArray(MAX)

    @JvmField
    val z = DoubleArray(MAX)

    @JvmField
    val along = FloatArray(MAX)

    @JvmField
    val age = FloatArray(MAX)

    @JvmField
    val speed = FloatArray(MAX)

    @JvmField
    var n = 0

    @JvmField
    val runStart = IntArray(MAX_RUNS)

    @JvmField
    val runEnd = IntArray(MAX_RUNS)

    @JvmField
    var runs = 0

    @JvmField
    var length = 0f

    private val cx = DoubleArray(MAX_CONTROL)
    private val cy = DoubleArray(MAX_CONTROL)
    private val cz = DoubleArray(MAX_CONTROL)
    private val sx = DoubleArray(MAX_CONTROL)
    private val sy = DoubleArray(MAX_CONTROL)
    private val sz = DoubleArray(MAX_CONTROL)
    private val cAlong = FloatArray(MAX_CONTROL)
    private val cAge = FloatArray(MAX_CONTROL)
    private val cSpeed = FloatArray(MAX_CONTROL)

    fun save(s: Saved) {
        if (s.x.size < n) {
            val cap = min(MAX, max(n, s.x.size * 2))
            s.x = DoubleArray(cap)
            s.y = DoubleArray(cap)
            s.z = DoubleArray(cap)
            s.along = FloatArray(cap)
            s.age = FloatArray(cap)
            s.speed = FloatArray(cap)
        }
        System.arraycopy(x, 0, s.x, 0, n)
        System.arraycopy(y, 0, s.y, 0, n)
        System.arraycopy(z, 0, s.z, 0, n)
        System.arraycopy(along, 0, s.along, 0, n)
        System.arraycopy(age, 0, s.age, 0, n)
        System.arraycopy(speed, 0, s.speed, 0, n)
        System.arraycopy(runStart, 0, s.runStart, 0, runs)
        System.arraycopy(runEnd, 0, s.runEnd, 0, runs)
        s.n = n
        s.runs = runs
        s.length = length
    }

    fun restore(s: Saved) {
        n = s.n
        runs = s.runs
        length = s.length
        System.arraycopy(s.x, 0, x, 0, n)
        System.arraycopy(s.y, 0, y, 0, n)
        System.arraycopy(s.z, 0, z, 0, n)
        System.arraycopy(s.along, 0, along, 0, n)
        System.arraycopy(s.age, 0, age, 0, n)
        System.arraycopy(s.speed, 0, speed, 0, n)
        System.arraycopy(s.runStart, 0, runStart, 0, runs)
        System.arraycopy(s.runEnd, 0, runEnd, 0, runs)
    }

    fun build(
        r: PathRecorder,
        hx: Double,
        hy: Double,
        hz: Double,
        head: Boolean,
        headSpeed: Float,
        now: Double,
        since: Double,
        until: Double,
        maxAge: Float,
        maxAlong: Float,
        smoothing: Float,
        detail: Int,
        ex: Double,
        ey: Double,
        ez: Double,
    ) {
        val ageLimit = maxAge.toDouble()
        val alongLimit = maxAlong.toDouble()
        var count = r.count()
        var withHead = head
        n = 0
        runs = 0
        length = 0f
        if (until < Double.POSITIVE_INFINITY) {
            while (count > 0 && r.time(count - 1) > until) {
                count--
            }
            withHead = false
        }
        val headDist = when {
            count == 0 -> 0.0
            count < r.count() -> r.distance(count - 1)
            else -> r.traveled() + (if (withHead) r.sinceLast(hx, hy, hz) else 0.0)
        }
        var i = 0
        while (i < count && (r.time(i) < since || now - r.time(i) > ageLimit || headDist - r.distance(i) > alongLimit)) {
            i++
        }
        if (i == count) {
            return
        }
        var cutIn = false
        var bx = 0.0
        var by = 0.0
        var bz = 0.0
        var bAlong = 0f
        var bAge = 0f
        var bSpeed = 0f
        if (i > 0 && (r.flags(i) and PathRecorder.BREAK) == 0 && r.time(i - 1) >= since) {
            val alongA = headDist - r.distance(i - 1)
            val alongB = headDist - r.distance(i)
            val ageA = now - r.time(i - 1)
            val ageB = now - r.time(i)
            var t = 0.0
            if (alongA > alongLimit && alongA - alongB > 1.0E-9) {
                t = max(t, (alongA - alongLimit) / (alongA - alongB))
            }
            if (ageA > ageLimit && ageA - ageB > 1.0E-9) {
                t = max(t, (ageA - ageLimit) / (ageA - ageB))
            }
            t = min(1.0, t)
            if (t < 0.999) {
                cutIn = true
                bx = r.x(i - 1) + (r.x(i) - r.x(i - 1)) * t
                by = r.y(i - 1) + (r.y(i) - r.y(i - 1)) * t
                bz = r.z(i - 1) + (r.z(i) - r.z(i - 1)) * t
                bAlong = (alongA + (alongB - alongA) * t).toFloat()
                bAge = (ageA + (ageB - ageA) * t).toFloat()
                bSpeed = r.speed(i - 1) + (r.speed(i) - r.speed(i - 1)) * t.toFloat()
            }
        }
        length = if (cutIn) bAlong else (headDist - r.distance(i)).toFloat()
        var first = true
        while (i < count && runs < MAX_RUNS) {
            var end = i + 1
            while (end < count && (r.flags(end) and PathRecorder.BREAK) == 0) {
                end++
            }
            var m = 0
            if (first && cutIn) {
                control(0, bx, by, bz, bAlong, bAge, bSpeed)
                m = 1
            }
            first = false
            var k = i
            while (k < end && m < MAX_CONTROL - 1) {
                control(m, r.x(k), r.y(k), r.z(k), (headDist - r.distance(k)).toFloat(), max(0.0, now - r.time(k)).toFloat(), r.speed(k))
                m++
                k++
            }
            if (end == count && withHead) {
                control(m, hx, hy, hz, 0f, 0f, headSpeed)
                m++
            }
            if (m >= 2) {
                smooth(m, smoothing)
                val start = n
                spline(m, detail, ex, ey, ez)
                if (n - start >= 2) {
                    runStart[runs] = start
                    runEnd[runs] = n
                    runs++
                } else {
                    n = start
                }
            }
            i = end
        }
    }

    private fun control(m: Int, px: Double, py: Double, pz: Double, pAlong: Float, pAge: Float, pSpeed: Float) {
        cx[m] = px
        cy[m] = py
        cz[m] = pz
        cAlong[m] = pAlong
        cAge[m] = pAge
        cSpeed[m] = pSpeed
    }

    private fun smooth(m: Int, smoothing: Float) {
        if (smoothing <= 0f || m < 3) {
            return
        }
        val w = (min(1f, smoothing) * 0.5f).toDouble()
        repeat(2) {
            for (k in 1 until m - 1) {
                sx[k] = cx[k] + w * ((cx[k - 1] + cx[k + 1]) * 0.5 - cx[k])
                sy[k] = cy[k] + w * ((cy[k - 1] + cy[k + 1]) * 0.5 - cy[k])
                sz[k] = cz[k] + w * ((cz[k - 1] + cz[k + 1]) * 0.5 - cz[k])
            }
            for (k in 1 until m - 1) {
                cx[k] = sx[k]
                cy[k] = sy[k]
                cz[k] = sz[k]
            }
        }
    }

    private fun spline(m: Int, detail: Int, ex: Double, ey: Double, ez: Double) {
        val maxCuts = when (detail) {
            0 -> 2
            1 -> 5
            else -> 9
        }
        var k = 0
        while (k < m - 1 && n < MAX - 1) {
            val k0 = max(0, k - 1)
            val k3 = min(m - 1, k + 2)
            val segLen = dist(k, k + 1)
            val cosTurn = min(cosAngle(k0, k, k + 1), cosAngle(k, k + 1, k3))
            val camDist = sqrt(sq(cx[k] - ex) + sq(cy[k] - ey) + sq(cz[k] - ez))
            var cuts = 1
            while (cuts < maxCuts && cosTurn <= TURN_STEP_COS[cuts]) {
                cuts++
            }
            if (camDist > 24.0) {
                cuts = min(cuts, 2)
            }
            cuts = max(1, min(cuts, ceil(segLen / 0.03).toInt()))
            val t1 = knot(k0, k)
            val t2 = t1 + knot(k, k + 1)
            val t3 = t2 + knot(k + 1, k3)
            var c = 0
            while (c < cuts && n < MAX - 1) {
                emit(k0, k, k + 1, k3, c.toFloat() / cuts.toFloat(), t1, t2, t3)
                c++
            }
            k++
        }
        val a0 = max(0, m - 3)
        val a1 = m - 2
        val a2 = m - 1
        val t1 = knot(a0, a1)
        val t2 = t1 + knot(a1, a2)
        val t3 = t2 + knot(a2, a2)
        emit(a0, a1, a2, a2, 1f, t1, t2, t3)
    }

    private fun dist(a: Int, b: Int): Double = sqrt(sq(cx[a] - cx[b]) + sq(cy[a] - cy[b]) + sq(cz[a] - cz[b]))

    private fun cosAngle(a: Int, b: Int, c: Int): Double {
        if (a == b || b == c) {
            return 1.0
        }
        val ux = cx[b] - cx[a]
        val uy = cy[b] - cy[a]
        val uz = cz[b] - cz[a]
        val vx = cx[c] - cx[b]
        val vy = cy[c] - cy[b]
        val vz = cz[c] - cz[b]
        val lu = sqrt(ux * ux + uy * uy + uz * uz)
        val lv = sqrt(vx * vx + vy * vy + vz * vz)
        if (lu < 1.0E-6 || lv < 1.0E-6) {
            return 1.0
        }
        return max(-1.0, min(1.0, (ux * vx + uy * vy + uz * vz) / (lu * lv)))
    }

    private fun emit(p0: Int, p1: Int, p2: Int, p3: Int, t: Float, t1: Double, t2: Double, t3: Double) {
        val tt = t1 + (t2 - t1) * t.toDouble()
        x[n] = cr(cx[p0], cx[p1], cx[p2], cx[p3], t1, t2, t3, tt)
        y[n] = cr(cy[p0], cy[p1], cy[p2], cy[p3], t1, t2, t3, tt)
        z[n] = cr(cz[p0], cz[p1], cz[p2], cz[p3], t1, t2, t3, tt)
        along[n] = cAlong[p1] + (cAlong[p2] - cAlong[p1]) * t
        age[n] = cAge[p1] + (cAge[p2] - cAge[p1]) * t
        speed[n] = cSpeed[p1] + (cSpeed[p2] - cSpeed[p1]) * t
        n++
    }

    private fun knot(a: Int, b: Int): Double = max(1.0E-4, sqrt(dist(a, b)))

    class Saved {
        internal var x = DoubleArray(0)
        internal var y = DoubleArray(0)
        internal var z = DoubleArray(0)
        internal var along = FloatArray(0)
        internal var age = FloatArray(0)
        internal var speed = FloatArray(0)
        internal val runStart = IntArray(MAX_RUNS)
        internal val runEnd = IntArray(MAX_RUNS)
        internal var n = 0
        internal var runs = 0
        internal var length = 0f
    }

    companion object {
        const val MAX = 1024
        private const val MAX_RUNS = 32
        private const val MAX_CONTROL = 512
        private val TURN_STEP_COS = DoubleArray(10) { k -> cos(k * PI / 24.0) }

        private fun sq(v: Double): Double = v * v

        private fun cr(p0: Double, p1: Double, p2: Double, p3: Double, t1: Double, t2: Double, t3: Double, t: Double): Double {
            val t0 = 0.0
            val a1 = (t1 - t) / (t1 - t0) * p0 + (t - t0) / (t1 - t0) * p1
            val a2 = (t2 - t) / (t2 - t1) * p1 + (t - t1) / (t2 - t1) * p2
            val a3 = (t3 - t) / (t3 - t2) * p2 + (t - t2) / (t3 - t2) * p3
            val b1 = (t2 - t) / (t2 - t0) * a1 + (t - t0) / (t2 - t0) * a2
            val b2 = (t3 - t) / (t3 - t1) * a2 + (t - t1) / (t3 - t1) * a3
            return (t2 - t) / (t2 - t1) * b1 + (t - t1) / (t2 - t1) * b2
        }
    }
}
