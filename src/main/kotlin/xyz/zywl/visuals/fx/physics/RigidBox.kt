/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.fx.physics

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

class RigidBox {
    @JvmField
    internal val x = DoubleArray(N)

    @JvmField
    internal val y = DoubleArray(N)

    @JvmField
    internal val z = DoubleArray(N)

    @JvmField
    internal val ox = DoubleArray(N)

    @JvmField
    internal val oy = DoubleArray(N)

    @JvmField
    internal val oz = DoubleArray(N)

    private val qx = DoubleArray(N)
    private val qy = DoubleArray(N)
    private val qz = DoubleArray(N)

    @JvmField
    var hx = 0.0

    @JvmField
    var hy = 0.0

    @JvmField
    var hz = 0.0

    @JvmField
    var invMass = 1.0

    @JvmField
    var friction = 0.6f

    @JvmField
    var restitution = 0.3f

    @JvmField
    var cx = 0.0

    @JvmField
    var cy = 0.0

    @JvmField
    var cz = 0.0

    @JvmField
    val rot = doubleArrayOf(1.0, 0.0, 0.0, 0.0, 1.0, 0.0, 0.0, 0.0, 1.0)

    private var pcx = 0.0
    private var pcy = 0.0
    private var pcz = 0.0
    private val q = doubleArrayOf(0.0, 0.0, 0.0, 1.0)
    private val pq = doubleArrayOf(0.0, 0.0, 0.0, 1.0)

    @JvmField
    var sleeping = false

    private var still = 0

    @JvmField
    var touched = false

    fun step(world: BlockCollider, gravity: Double, damping: Double) {
        integrate(PhysicsClock.STEP, gravity, damping)
        world.collide(this)
        matchShape()
        world.separate(this)
        matchShape()
        settle()
        updateSleep()
    }

    fun settle() {
        if (touched && rigidStepSq() < SETTLE_SQ) {
            damp(0.25)
        }
    }

    fun corner(i: Int, axis: Int): Double = when (axis) {
        0 -> x[i]
        1 -> y[i]
        else -> z[i]
    }

    fun place(cx: Double, cy: Double, cz: Double, r: DoubleArray, hx: Double, hy: Double, hz: Double) {
        this.hx = hx
        this.hy = hy
        this.hz = hz
        for (i in 0 until N) {
            qx[i] = (if ((i and 1) != 0) 1.0 else -1.0) * hx
            qy[i] = (if ((i and 2) != 0) 1.0 else -1.0) * hy
            qz[i] = (if ((i and 4) != 0) 1.0 else -1.0) * hz
            val wx = cx + r[0] * qx[i] + r[1] * qy[i] + r[2] * qz[i]
            val wy = cy + r[3] * qx[i] + r[4] * qy[i] + r[5] * qz[i]
            val wz = cz + r[6] * qx[i] + r[7] * qy[i] + r[8] * qz[i]
            x[i] = wx
            ox[i] = wx
            y[i] = wy
            oy[i] = wy
            z[i] = wz
            oz[i] = wz
        }
        this.cx = cx
        pcx = cx
        this.cy = cy
        pcy = cy
        this.cz = cz
        pcz = cz
        System.arraycopy(r, 0, rot, 0, 9)
        Quat.fromMatrix(r, q)
        System.arraycopy(q, 0, pq, 0, 4)
        sleeping = false
        still = 0
    }

    fun setVelocity(vx: Double, vy: Double, vz: Double, wx: Double, wy: Double, wz: Double, dt: Double) {
        for (i in 0 until N) {
            val rx = x[i] - cx
            val ry = y[i] - cy
            val rz = z[i] - cz
            val px = vx + wy * rz - wz * ry
            val py = vy + wz * rx - wx * rz
            val pz = vz + wx * ry - wy * rx
            ox[i] = x[i] - px * dt
            oy[i] = y[i] - py * dt
            oz[i] = z[i] - pz * dt
        }
        sleeping = false
        still = 0
    }

    fun push(px: Double, py: Double, pz: Double, vx: Double, vy: Double, vz: Double, dt: Double) {
        val w = W
        var sum = 0.0
        for (i in 0 until N) {
            val dx = x[i] - px
            val dy = y[i] - py
            val dz = z[i] - pz
            w[i] = 1.0 / (0.15 + sqrt(dx * dx + dy * dy + dz * dz))
            sum += w[i]
        }
        for (i in 0 until N) {
            val k = w[i] / sum * 8.0 * dt
            ox[i] = ox[i] - vx * k
            oy[i] = oy[i] - vy * k
            oz[i] = oz[i] - vz * k
        }
        sleeping = false
        still = 0
    }

    internal fun integrate(dt: Double, gravity: Double, damping: Double) {
        pcx = cx
        pcy = cy
        pcz = cz
        System.arraycopy(q, 0, pq, 0, 4)
        if (invMass == 0.0 || sleeping) {
            return
        }
        val keep = 1.0 - damping
        val g = -gravity * dt * dt
        for (i in 0 until N) {
            val nx = x[i] + (x[i] - ox[i]) * keep
            val ny = y[i] + (y[i] - oy[i]) * keep + g
            val nz = z[i] + (z[i] - oz[i]) * keep
            ox[i] = x[i]
            oy[i] = y[i]
            oz[i] = z[i]
            x[i] = nx
            y[i] = ny
            z[i] = nz
        }
        touched = false
    }

    internal fun matchShape() {
        if (invMass == 0.0 || sleeping) {
            return
        }
        var mx = 0.0
        var my = 0.0
        var mz = 0.0
        for (i in 0 until N) {
            mx += x[i]
            my += y[i]
            mz += z[i]
        }
        mx /= 8.0
        my /= 8.0
        mz /= 8.0
        A.fill(0.0)
        for (i in 0 until N) {
            val px = x[i] - mx
            val py = y[i] - my
            val pz = z[i] - mz
            A[0] = A[0] + px * qx[i]
            A[1] = A[1] + px * qy[i]
            A[2] = A[2] + px * qz[i]
            A[3] = A[3] + py * qx[i]
            A[4] = A[4] + py * qy[i]
            A[5] = A[5] + py * qz[i]
            A[6] = A[6] + pz * qx[i]
            A[7] = A[7] + pz * qy[i]
            A[8] = A[8] + pz * qz[i]
        }
        Quat.extractRotation(A, q, 6)
        Quat.toMatrix(q, rot)
        cx = mx
        cy = my
        cz = mz
        for (i in 0 until N) {
            x[i] = mx + rot[0] * qx[i] + rot[1] * qy[i] + rot[2] * qz[i]
            y[i] = my + rot[3] * qx[i] + rot[4] * qy[i] + rot[5] * qz[i]
            z[i] = mz + rot[6] * qx[i] + rot[7] * qy[i] + rot[8] * qz[i]
        }
    }

    fun maxStepSq(): Double {
        var m = 0.0
        for (i in 0 until N) {
            val dx = x[i] - ox[i]
            val dy = y[i] - oy[i]
            val dz = z[i] - oz[i]
            m = max(m, dx * dx + dy * dy + dz * dz)
        }
        return m
    }

    fun rigidStepSq(): Double {
        val dx = cx - pcx
        val dy = cy - pcy
        val dz = cz - pcz
        val dot = abs(q[0] * pq[0] + q[1] * pq[1] + q[2] * pq[2] + q[3] * pq[3])
        val theta2 = 8.0 * max(0.0, 1.0 - dot)
        return dx * dx + dy * dy + dz * dz + theta2 * (hx * hx + hy * hy + hz * hz)
    }

    internal fun damp(k: Double) {
        val keep = 1.0 - k
        for (i in 0 until N) {
            ox[i] = x[i] - (x[i] - ox[i]) * keep
            oy[i] = y[i] - (y[i] - oy[i]) * keep
            oz[i] = z[i] - (z[i] - oz[i]) * keep
        }
    }

    internal fun sleep() {
        sleeping = true
        still = 0
        for (i in 0 until N) {
            ox[i] = x[i]
            oy[i] = y[i]
            oz[i] = z[i]
        }
        pcx = cx
        pcy = cy
        pcz = cz
        System.arraycopy(q, 0, pq, 0, 4)
    }

    internal fun updateSleep() {
        if (invMass == 0.0 || sleeping) {
            return
        }
        if (rigidStepSq() < SLEEP_SQ) {
            if (++still > SLEEP_STEPS) {
                sleep()
            }
        } else {
            still = 0
        }
    }

    fun interpolate(alpha: Double, c: DoubleArray, r: DoubleArray) {
        c[0] = pcx + (cx - pcx) * alpha
        c[1] = pcy + (cy - pcy) * alpha
        c[2] = pcz + (cz - pcz) * alpha
        Quat.nlerp(pq, q, alpha, QI)
        Quat.toMatrix(QI, r)
    }

    fun speed(dt: Double): Double {
        val dx = cx - pcx
        val dy = cy - pcy
        val dz = cz - pcz
        return sqrt(dx * dx + dy * dy + dz * dz) / dt
    }

    fun weights(lx: Double, ly: Double, lz: Double, w: DoubleArray) {
        val u = if (hx == 0.0) 0.5 else (lx / hx + 1.0) * 0.5
        val v = if (hy == 0.0) 0.5 else (ly / hy + 1.0) * 0.5
        val s = if (hz == 0.0) 0.5 else (lz / hz + 1.0) * 0.5
        for (i in 0 until N) {
            w[i] = (if ((i and 1) != 0) u else 1.0 - u) * (if ((i and 2) != 0) v else 1.0 - v) * (if ((i and 4) != 0) s else 1.0 - s)
        }
    }

    fun point(w: DoubleArray, out: DoubleArray) {
        var px = 0.0
        var py = 0.0
        var pz = 0.0
        for (i in 0 until N) {
            px += w[i] * x[i]
            py += w[i] * y[i]
            pz += w[i] * z[i]
        }
        out[0] = px
        out[1] = py
        out[2] = pz
    }

    internal fun movePoint(w: DoubleArray, dx: Double, dy: Double, dz: Double, share: Double) {
        var sum = 0.0
        for (i in 0 until N) {
            sum += w[i] * w[i]
        }
        if (sum < 1.0E-12) {
            return
        }
        val k = share / sum
        for (i in 0 until N) {
            x[i] = x[i] + w[i] * dx * k
            y[i] = y[i] + w[i] * dy * k
            z[i] = z[i] + w[i] * dz * k
        }
        if (sleeping && dx * dx + dy * dy + dz * dz > 1.0E-8) {
            sleeping = false
            still = 0
        }
    }

    fun lowest(): Double {
        var m = Double.MAX_VALUE
        for (i in 0 until N) {
            m = min(m, y[i])
        }
        return m
    }

    companion object {
        const val N = 8
        private const val SETTLE_SQ = 8.506944444444442E-6
        private const val SLEEP_SQ = 6.25E-6
        private const val SLEEP_STEPS = 36
        private val W = DoubleArray(N)
        private val A = DoubleArray(9)
        private val QI = DoubleArray(4)
    }
}
