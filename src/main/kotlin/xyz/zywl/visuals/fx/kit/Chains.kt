/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.fx.kit

import xyz.zywl.visuals.fx.physics.PhysicsClock
import xyz.zywl.visuals.render.material.MeshBatch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

object Chains {
    const val VERTS = 72
    const val PITCH = 0.72
    const val COARSE_VERTS = 40
    const val FULL = 0
    const val COARSE = 1
    const val TINY = 2
    const val MICRO = 3
    private const val OPAQUE = 0xFF000000.toInt()
    private const val LOCK_RING = 16
    private const val KEYHOLE = 10
    private val FULL_MESH = LinkMesh(12, 6)
    private val COARSE_MESH = LinkMesh(8, 5)
    private val TINY_MESH = LinkMesh(8, 3)
    private val MICRO_MESH = LinkMesh(6, 3)
    private val AXES = DoubleArray(9)
    private val LOCK_X = DoubleArray(LOCK_RING)
    private val LOCK_Y = DoubleArray(LOCK_RING)
    private val LOCK_NX = DoubleArray(LOCK_RING)
    private val LOCK_NY = DoubleArray(LOCK_RING)
    private var lpx = 0.0
    private var lpy = 0.0
    private var lpz = 0.0
    private var lrx = 0.0
    private var lry = 0.0
    private var lrz = 0.0
    private var lux = 0.0
    private var luy = 0.0
    private var luz = 0.0
    private var lfx = 0.0
    private var lfy = 0.0
    private var lfz = 0.0

    private class LinkMesh(val path: Int, val sides: Int) {
        val x = FloatArray(path * sides)
        val y = FloatArray(path * sides)
        val z = FloatArray(path * sides)
        val nx = FloatArray(path * sides)
        val ny = FloatArray(path * sides)
        val nz = FloatArray(path * sides)

        init {
            val r = 0.2
            val a = 0.23
            val t = 0.07
            val straight = 2.0 * a
            val arc = PI * r
            val total = 2.0 * straight + 2.0 * arc
            for (p in 0 until path) {
                val s = p.toDouble() * total / path.toDouble()
                val cx: Double
                val cy: Double
                val ox0: Double
                val oy0: Double
                if (s < straight) {
                    cx = -a + s
                    cy = r
                    ox0 = 0.0
                    oy0 = 1.0
                } else if (s < straight + arc) {
                    val ang = PI / 2 - (s - straight) / r
                    ox0 = cos(ang)
                    oy0 = sin(ang)
                    cx = a + r * ox0
                    cy = r * oy0
                } else if (s < 2.0 * straight + arc) {
                    cx = a - (s - straight - arc)
                    cy = -r
                    ox0 = 0.0
                    oy0 = -1.0
                } else {
                    val ang = -(PI / 2) - (s - 2.0 * straight - arc) / r
                    ox0 = cos(ang)
                    oy0 = sin(ang)
                    cx = -a + r * ox0
                    cy = r * oy0
                }
                for (j in 0 until sides) {
                    val phi = j.toDouble() * PI * 2.0 / sides.toDouble()
                    val ox = ox0 * cos(phi)
                    val oy = oy0 * cos(phi)
                    val oz = sin(phi)
                    val i = p * sides + j
                    x[i] = (cx + ox * t).toFloat()
                    y[i] = (cy + oy * t).toFloat()
                    z[i] = (oz * t).toFloat()
                    nx[i] = ox.toFloat()
                    ny[i] = oy.toFloat()
                    nz[i] = oz.toFloat()
                }
            }
        }
    }

    private fun stageLink(m: LinkMesh, px: Double, py: Double, pz: Double, ax: Double, ay: Double, az: Double, bx: Double, by: Double, bz: Double, qx: Double, qy: Double, qz: Double, scale: Double, color: Int, glint: Float): Int {
        val verts = m.path * m.sides
        val base = MeshBatch.stage(verts)
        for (i in 0 until verts) {
            val mx = m.x[i].toDouble() * scale
            val my = m.y[i].toDouble() * scale
            val mz = m.z[i].toDouble() * scale
            val nx = m.nx[i].toDouble()
            val ny = m.ny[i].toDouble()
            val nz = m.nz[i].toDouble()
            MeshBatch.vertex(
                base + i,
                px + ax * mx + bx * my + qx * mz, py + ay * mx + by * my + qy * mz, pz + az * mx + bz * my + qz * mz,
                ax * nx + bx * ny + qx * nz, ay * nx + by * ny + qy * nz, az * nx + bz * ny + qz * nz,
                color, glint,
            )
        }
        return base
    }

    @JvmStatic
    @JvmOverloads
    fun link(px: Double, py: Double, pz: Double, ax: Double, ay: Double, az: Double, bx: Double, by: Double, bz: Double, qx: Double, qy: Double, qz: Double, scale: Double, color: Int, glint: Float, coarse: Boolean = false) {
        val m = if (coarse) COARSE_MESH else FULL_MESH
        val base = stageLink(m, px, py, pz, ax, ay, az, bx, by, bz, qx, qy, qz, scale, color, glint)
        for (p in 0 until m.path) {
            val p2 = (p + 1) % m.path
            for (j in 0 until m.sides) {
                val j2 = (j + 1) % m.sides
                MeshBatch.quad(base + p * m.sides + j, base + p2 * m.sides + j, base + p2 * m.sides + j2, base + p * m.sides + j2)
            }
        }
    }

    @JvmStatic
    fun linkDetail(px: Double, py: Double, pz: Double, ax: Double, ay: Double, az: Double, bx: Double, by: Double, bz: Double, qx: Double, qy: Double, qz: Double, scale: Double, color: Int, glint: Float, detail: Int) {
        val m = when (detail) {
            FULL -> FULL_MESH
            COARSE -> COARSE_MESH
            TINY -> TINY_MESH
            else -> MICRO_MESH
        }
        val base = stageLink(m, px, py, pz, ax, ay, az, bx, by, bz, qx, qy, qz, scale, color, glint)
        val out = MeshBatch.facingOut(base, base + m.sides, base + m.sides + 1)
        for (p in 0 until m.path) {
            val p2 = (p + 1) % m.path
            for (j in 0 until m.sides) {
                val j2 = (j + 1) % m.sides
                MeshBatch.quad(base + p * m.sides + j, base + p2 * m.sides + j, base + p2 * m.sides + j2, base + p * m.sides + j2, out)
            }
        }
    }

    @JvmStatic
    @JvmOverloads
    fun linkBetween(x0: Double, y0: Double, z0: Double, x1: Double, y1: Double, z1: Double, ux: Double, uy: Double, uz: Double, turned: Boolean, size: Double, color: Int, glint: Float, coarse: Boolean = false) {
        if (axesBetween(x0, y0, z0, x1, y1, z1, ux, uy, uz, turned)) {
            link((x0 + x1) * 0.5, (y0 + y1) * 0.5, (z0 + z1) * 0.5, AXES[0], AXES[1], AXES[2], AXES[3], AXES[4], AXES[5], AXES[6], AXES[7], AXES[8], size, color, glint, coarse)
        }
    }

    @JvmStatic
    fun linkBetween(x0: Double, y0: Double, z0: Double, x1: Double, y1: Double, z1: Double, ux: Double, uy: Double, uz: Double, turned: Boolean, size: Double, color: Int, glint: Float, detail: Int) {
        if (axesBetween(x0, y0, z0, x1, y1, z1, ux, uy, uz, turned)) {
            linkDetail((x0 + x1) * 0.5, (y0 + y1) * 0.5, (z0 + z1) * 0.5, AXES[0], AXES[1], AXES[2], AXES[3], AXES[4], AXES[5], AXES[6], AXES[7], AXES[8], size, color, glint, detail)
        }
    }

    private fun axesBetween(x0: Double, y0: Double, z0: Double, x1: Double, y1: Double, z1: Double, ux: Double, uy: Double, uz: Double, turned: Boolean): Boolean {
        var ax = x1 - x0
        var ay = y1 - y0
        var az = z1 - z0
        val al = sqrt(ax * ax + ay * ay + az * az)
        if (al < 1.0E-6) {
            return false
        }
        ax /= al
        ay /= al
        az /= al
        val d2 = ux * ax + uy * ay + uz * az
        var bx = ux - ax * d2
        var by = uy - ay * d2
        var bz = uz - az * d2
        var bl = sqrt(bx * bx + by * by + bz * bz)
        if (bl < 1.0E-6) {
            val upright = abs(ay) < 0.9
            bx = if (upright) -az else 0.0
            by = if (upright) 0.0 else az
            bz = if (upright) ax else -ay
            bl = sqrt(bx * bx + by * by + bz * bz)
        }
        bx /= bl
        by /= bl
        bz /= bl
        var qx = ay * bz - az * by
        var qy = az * bx - ax * bz
        var qz = ax * by - ay * bx
        if (turned) {
            val tx = bx
            val ty = by
            val tz = bz
            bx = qx
            by = qy
            bz = qz
            qx = -tx
            qy = -ty
            qz = -tz
        }
        AXES[0] = ax
        AXES[1] = ay
        AXES[2] = az
        AXES[3] = bx
        AXES[4] = by
        AXES[5] = bz
        AXES[6] = qx
        AXES[7] = qy
        AXES[8] = qz
        return true
    }

    @JvmStatic
    fun padlock(px: Double, py: Double, pz: Double, fx: Double, fy: Double, fz: Double, ux: Double, uy: Double, uz: Double, size: Double, open: Double, color: Int, glint: Float) {
        val rx = uy * fz - uz * fy
        val ry = uz * fx - ux * fz
        val rz = ux * fy - uy * fx
        val hw = size * 0.5
        val hh = size * 0.42
        val hd = size * 0.2
        lockBody(px, py, pz, rx, ry, rz, ux, uy, uz, fx, fy, fz, hw, hh, hd, size, color, glint)
        val lift = size * 0.32 * open
        val turn = PI / 2 * open
        val ring = hw * 0.62
        val bar = size * 0.075
        val segs = 12
        val sides = 6
        val base = MeshBatch.stage((segs + 1) * sides)
        val ct = cos(turn)
        val st = sin(turn)
        val ax = rx * ct + fx * st
        val ay = ry * ct + fy * st
        val az = rz * ct + fz * st
        val nx0 = fx * ct - rx * st
        val ny0 = fy * ct - ry * st
        val nz0 = fz * ct - rz * st
        val cx = px + ux * (hh + lift)
        val cy = py + uy * (hh + lift)
        val cz = pz + uz * (hh + lift)
        for (i in 0..segs) {
            val a = PI * i.toDouble() / segs.toDouble()
            val ca = cos(a)
            val sa = sin(a)
            val ox = ax * ca + ux * sa
            val oy = ay * ca + uy * sa
            val oz = az * ca + uz * sa
            val sx = cx + ox * ring
            val sy = cy + oy * ring
            val sz = cz + oz * ring
            for (j in 0 until sides) {
                val phi = PI * 2 * j.toDouble() / sides.toDouble()
                val cp = cos(phi)
                val sp = sin(phi)
                val nx = ox * cp + nx0 * sp
                val ny = oy * cp + ny0 * sp
                val nz = oz * cp + nz0 * sp
                MeshBatch.vertex(base + i * sides + j, sx + nx * bar, sy + ny * bar, sz + nz * bar, nx, ny, nz, color, glint)
            }
        }
        for (i in 0 until segs) {
            for (j in 0 until sides) {
                val j2 = (j + 1) % sides
                MeshBatch.quad(base + i * sides + j, base + (i + 1) * sides + j, base + (i + 1) * sides + j2, base + i * sides + j2)
            }
        }
    }

    private fun lockBody(px: Double, py: Double, pz: Double, rx: Double, ry: Double, rz: Double, ux: Double, uy: Double, uz: Double, fx: Double, fy: Double, fz: Double, hw: Double, hh: Double, hd: Double, size: Double, color: Int, glint: Float) {
        lpx = px
        lpy = py
        lpz = pz
        lrx = rx
        lry = ry
        lrz = rz
        lux = ux
        luy = uy
        luz = uz
        lfx = fx
        lfy = fy
        lfz = fz
        val corner = size * 0.13
        val bevel = size * 0.05
        for (c in 0 until 4) {
            val cx = if (c == 0 || c == 3) hw - corner else -(hw - corner)
            val cy = if (c < 2) hh - corner else -(hh - corner)
            for (j in 0 until 4) {
                val a = (c.toDouble() + j.toDouble() / 3.0) * PI * 0.5
                val k = c * 4 + j
                LOCK_NX[k] = cos(a)
                LOCK_NY[k] = sin(a)
                LOCK_X[k] = cx + LOCK_NX[k] * corner
                LOCK_Y[k] = cy + LOCK_NY[k] * corner
            }
        }
        val n = LOCK_RING
        val v = MeshBatch.stage(6 * n + 2)
        val s2 = sqrt(0.5)
        for (k in 0 until n) {
            val x = LOCK_X[k]
            val y = LOCK_Y[k]
            val nx = LOCK_NX[k]
            val ny = LOCK_NY[k]
            val ix = x - nx * bevel
            val iy = y - ny * bevel
            val edge = hd - bevel
            lockVertex(v + k, ix, iy, hd, 0.0, 0.0, 1.0, color, glint)
            lockVertex(v + n + k, x, y, edge, nx * s2, ny * s2, s2, color, glint)
            lockVertex(v + 2 * n + k, x, y, edge, nx, ny, 0.0, color, glint)
            lockVertex(v + 3 * n + k, x, y, -edge, nx, ny, 0.0, color, glint)
            lockVertex(v + 4 * n + k, x, y, -edge, nx * s2, ny * s2, -s2, color, glint)
            lockVertex(v + 5 * n + k, ix, iy, -hd, 0.0, 0.0, -1.0, color, glint)
        }
        val front = v + 6 * n
        val back = front + 1
        lockVertex(front, 0.0, 0.0, hd, 0.0, 0.0, 1.0, color, glint)
        lockVertex(back, 0.0, 0.0, -hd, 0.0, 0.0, -1.0, color, glint)
        for (k in 0 until n) {
            val k2 = (k + 1) % n
            MeshBatch.tri(front, v + k, v + k2)
            MeshBatch.quad(v + k, v + n + k, v + n + k2, v + k2)
            MeshBatch.quad(v + 2 * n + k, v + 3 * n + k, v + 3 * n + k2, v + 2 * n + k2)
            MeshBatch.quad(v + 4 * n + k, v + 5 * n + k, v + 5 * n + k2, v + 4 * n + k2)
            MeshBatch.tri(back, v + 5 * n + k2, v + 5 * n + k)
        }
        val dark = (color and OPAQUE) or
            ((((color shr 16) and 0xFF) * 3 / 16) shl 16) or
            ((((color shr 8) and 0xFF) * 3 / 16) shl 8) or
            ((color and 0xFF) * 3 / 16)
        val z = hd + size * 0.004
        val hole = size * 0.075
        val holeY = size * 0.05
        val kv = MeshBatch.stage(KEYHOLE + 5)
        lockVertex(kv, 0.0, holeY, z, 0.0, 0.0, 1.0, dark, 0f)
        for (i in 0 until KEYHOLE) {
            val a = i.toDouble() * PI * 2.0 / KEYHOLE.toDouble()
            lockVertex(kv + 1 + i, cos(a) * hole, holeY + sin(a) * hole, z, 0.0, 0.0, 1.0, dark, 0f)
        }
        for (i in 0 until KEYHOLE) {
            MeshBatch.tri(kv, kv + 1 + i, kv + 1 + (i + 1) % KEYHOLE)
        }
        val sv = kv + KEYHOLE + 1
        lockVertex(sv, -size * 0.03, holeY, z, 0.0, 0.0, 1.0, dark, 0f)
        lockVertex(sv + 1, size * 0.03, holeY, z, 0.0, 0.0, 1.0, dark, 0f)
        lockVertex(sv + 2, size * 0.045, -size * 0.16, z, 0.0, 0.0, 1.0, dark, 0f)
        lockVertex(sv + 3, -size * 0.045, -size * 0.16, z, 0.0, 0.0, 1.0, dark, 0f)
        MeshBatch.quad(sv, sv + 1, sv + 2, sv + 3)
    }

    private fun lockVertex(i: Int, x: Double, y: Double, z: Double, nx: Double, ny: Double, nz: Double, color: Int, glint: Float) {
        MeshBatch.vertex(
            i,
            lpx + lrx * x + lux * y + lfx * z, lpy + lry * x + luy * y + lfy * z, lpz + lrz * x + luz * y + lfz * z,
            lrx * nx + lux * ny + lfx * nz, lry * nx + luy * ny + lfy * nz, lrz * nx + luz * ny + lfz * nz,
            color, glint,
        )
    }

    @JvmStatic
    fun box(cx: Double, cy: Double, cz: Double, ax: Double, ay: Double, az: Double, bx: Double, by: Double, bz: Double, qx: Double, qy: Double, qz: Double, ha: Double, hb: Double, hq: Double, color: Int, glint: Float) {
        var v = MeshBatch.stage(24)
        for (axis in 0 until 3) {
            for (sign in -1..1 step 2) {
                val nx = (if (axis == 0) ax else if (axis == 1) bx else qx) * sign.toDouble()
                val ny = (if (axis == 0) ay else if (axis == 1) by else qy) * sign.toDouble()
                val nz = (if (axis == 0) az else if (axis == 1) bz else qz) * sign.toDouble()
                val h = if (axis == 0) ha else if (axis == 1) hb else hq
                val ux = if (axis == 0) bx else ax
                val uy = if (axis == 0) by else ay
                val uz = if (axis == 0) bz else az
                val hu = if (axis == 0) hb else ha
                val wx = if (axis == 2) bx else qx
                val wy = if (axis == 2) by else qy
                val wz = if (axis == 2) bz else qz
                val hw = if (axis == 2) hb else hq
                val fx = cx + nx * h
                val fy = cy + ny * h
                val fz = cz + nz * h
                val f = v
                for (k in 0 until 4) {
                    val su = if (k == 1 || k == 2) 1.0 else -1.0
                    val sw = if (k >= 2) 1.0 else -1.0
                    MeshBatch.vertex(v++, fx + ux * hu * su + wx * hw * sw, fy + uy * hu * su + wy * hw * sw, fz + uz * hu * su + wz * hw * sw, nx, ny, nz, color, glint)
                }
                MeshBatch.quad(f, f + 1, f + 2, f + 3)
            }
        }
    }

    class Rope {
        private val x = DoubleArray(MAX)
        private val y = DoubleArray(MAX)
        private val z = DoubleArray(MAX)
        private val lx = DoubleArray(MAX)
        private val ly = DoubleArray(MAX)
        private val lz = DoubleArray(MAX)
        private val px = DoubleArray(MAX)
        private val py = DoubleArray(MAX)
        private val pz = DoubleArray(MAX)
        private val pinned = BooleanArray(MAX)
        private val loose = BooleanArray(MAX)
        private val settled = BooleanArray(MAX)
        private val bounces = IntArray(MAX)
        private val clock = PhysicsClock()
        private var n = 0
        private var rest = 0.0
        private var gravity = GRAVITY

        fun reset(count: Int, rest: Double, x0: Double, y0: Double, z0: Double, dx: Double, dy: Double, dz: Double): Rope {
            n = max(2, min(MAX, count))
            this.rest = rest
            var ddx = dx
            var ddy = dy
            var ddz = dz
            var l = sqrt(ddx * ddx + ddy * ddy + ddz * ddz)
            if (l < 1.0E-9) {
                ddx = 0.0
                ddy = -1.0
                ddz = 0.0
                l = 1.0
            }
            for (i in 0 until n) {
                val t = i.toDouble() * rest / l
                moveTo(i, x0 + ddx * t, y0 + ddy * t, z0 + ddz * t)
                settled[i] = false
                loose[i] = false
                pinned[i] = false
                bounces[i] = 0
            }
            return this
        }

        private fun moveTo(i: Int, nx: Double, ny: Double, nz: Double) {
            px[i] = nx
            lx[i] = nx
            x[i] = nx
            py[i] = ny
            ly[i] = ny
            y[i] = ny
            pz[i] = nz
            lz[i] = nz
            z[i] = nz
        }

        fun place(i: Int, nx: Double, ny: Double, nz: Double) {
            moveTo(i, nx, ny, nz)
        }

        fun push(i: Int, vx: Double, vy: Double, vz: Double) {
            lx[i] = x[i] - vx * PhysicsClock.STEP
            ly[i] = y[i] - vy * PhysicsClock.STEP
            lz[i] = z[i] - vz * PhysicsClock.STEP
        }

        fun pin(i: Int, on: Boolean, ax: Double, ay: Double, az: Double) {
            pinned[i] = on
            if (on) {
                x[i] = ax
                y[i] = ay
                z[i] = az
            }
        }

        fun loosen(i: Int) {
            loose[i] = true
            pinned[i] = false
        }

        fun isLoose(i: Int): Boolean = loose[i]

        fun gravity(g: Double) {
            gravity = g
        }

        fun count(): Int = n

        fun rest(): Double = rest

        fun step(dt: Double, ground: Surface?) {
            val steps = clock.advance(dt)
            repeat(steps) {
                System.arraycopy(x, 0, px, 0, n)
                System.arraycopy(y, 0, py, 0, n)
                System.arraycopy(z, 0, pz, 0, n)
                val g = gravity * PhysicsClock.STEP * PhysicsClock.STEP
                for (i in 0 until n) {
                    if (pinned[i] || settled[i]) {
                        continue
                    }
                    val vx = (x[i] - lx[i]) * DAMPING
                    val vy = (y[i] - ly[i]) * DAMPING
                    val vz = (z[i] - lz[i]) * DAMPING
                    lx[i] = x[i]
                    ly[i] = y[i]
                    lz[i] = z[i]
                    x[i] = x[i] + vx
                    y[i] = y[i] + (vy - g)
                    z[i] = z[i] + vz
                }
                repeat(ITERATIONS) {
                    for (i in 1 until n) {
                        if (!loose[i]) {
                            constrain(i - 1, i)
                        }
                    }
                }
                if (ground != null) {
                    for (i in 0 until n) {
                        if (!pinned[i] && !settled[i]) {
                            collide(i, ground)
                        }
                    }
                }
            }
        }

        private fun constrain(a: Int, b: Int) {
            val dx = x[b] - x[a]
            val dy = y[b] - y[a]
            val dz = z[b] - z[a]
            val d = sqrt(dx * dx + dy * dy + dz * dz)
            if (d < 1.0E-9) {
                return
            }
            val diff = (d - rest) / d
            val pa = pinned[a] || settled[a]
            val pb = pinned[b] || settled[b]
            if (pa && pb) {
                return
            }
            val ka = if (pa) 0.0 else if (pb) 1.0 else 0.5
            val kb = if (pb) 0.0 else if (pa) 1.0 else 0.5
            x[a] = x[a] + dx * diff * ka
            y[a] = y[a] + dy * diff * ka
            z[a] = z[a] + dz * diff * ka
            x[b] = x[b] - dx * diff * kb
            y[b] = y[b] - dy * diff * kb
            z[b] = z[b] - dz * diff * kb
        }

        private fun collide(i: Int, ground: Surface) {
            val gy = ground.at(x[i], y[i], z[i])
            if (gy.isNaN()) {
                return
            }
            val floor = gy + rest * 0.12
            if (y[i] >= floor) {
                return
            }
            val vy = y[i] - ly[i]
            y[i] = floor
            lx[i] = x[i] - (x[i] - lx[i]) * FRICTION
            lz[i] = z[i] - (z[i] - lz[i]) * FRICTION
            if (loose[i] && bounces[i] == 0 && vy < -0.01) {
                bounces[i] = bounces[i] + 1
                ly[i] = y[i] + vy * BOUNCE
            } else {
                ly[i] = y[i]
                if (loose[i] && abs(x[i] - lx[i]) + abs(z[i] - lz[i]) < 1.0E-4) {
                    settled[i] = true
                }
            }
        }

        fun x(i: Int): Double = px[i] + (x[i] - px[i]) * clock.alpha()

        fun y(i: Int): Double = py[i] + (y[i] - py[i]) * clock.alpha()

        fun z(i: Int): Double = pz[i] + (z[i] - pz[i]) * clock.alpha()

        fun stretchForTest(): Double {
            var worst = 0.0
            for (i in 1 until n) {
                if (loose[i]) {
                    continue
                }
                val dx = x[i] - x[i - 1]
                val dy = y[i] - y[i - 1]
                val dz = z[i] - z[i - 1]
                worst = max(worst, abs(sqrt(dx * dx + dy * dy + dz * dz) - rest))
            }
            return worst
        }

        companion object {
            const val MAX = 40
            private const val GRAVITY = 19.6
            private const val DAMPING = 0.995
            private const val BOUNCE = 0.35
            private const val FRICTION = 0.6
            private const val ITERATIONS = 6
        }
    }
}
