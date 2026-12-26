/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.cosmetics.art

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.material.MeshBatch

internal object Solid {
    const val MAX = 256
    private const val BALL_ROWS = 6
    private const val BALL_SIDES = 10

    @JvmField val X = DoubleArray(MAX)
    @JvmField val Y = DoubleArray(MAX)
    @JvmField val Z = DoubleArray(MAX)
    @JvmField val R = DoubleArray(MAX)
    @JvmField val C = IntArray(MAX)

    private val CIRCLES = arrayOfNulls<DoubleArray>(129)
    private val BALL = DoubleArray((BALL_ROWS + 1) * BALL_SIDES * 3).also { out ->
        var o = 0
        for (i in 0..BALL_ROWS) {
            val p = PI * i / BALL_ROWS
            for (k in 0 until BALL_SIDES) {
                val a = 2.0 * PI * k / BALL_SIDES
                out[o++] = sin(p) * cos(a)
                out[o++] = cos(p)
                out[o++] = sin(p) * sin(a)
            }
        }
    }

    fun circle(sides: Int): DoubleArray {
        CIRCLES[sides]?.let { return it }
        val out = DoubleArray(sides * 2)
        for (k in 0 until sides) {
            val a = 2.0 * PI * k / sides
            out[k * 2] = cos(a)
            out[k * 2 + 1] = sin(a)
        }
        CIRCLES[sides] = out
        return out
    }

    fun point(i: Int, x: Double, y: Double, z: Double, r: Double, color: Int) {
        X[i] = x
        Y[i] = y
        Z[i] = z
        R[i] = r
        C[i] = color
    }

    fun put(at: Int, s: Space, color: Int, glint: Float) {
        MeshBatch.vertex(at, s.x, s.y, s.z, s.nx, s.ny, s.nz, color, glint)
    }

    fun tube(s: Space, n: Int, sides: Int, closed: Boolean, flat: Double, deep: Boolean, glint: Float) {
        if (n < 2) return
        val first = MeshBatch.stage(n * sides)
        val turn = circle(sides)
        for (i in 0 until n) {
            val p = if (closed) (i + n - 1) % n else max(0, i - 1)
            val q = if (closed) (i + 1) % n else minOf(n - 1, i + 1)
            var tx = X[q] - X[p]
            var ty = Y[q] - Y[p]
            var tz = Z[q] - Z[p]
            val tl = max(1.0E-9, sqrt(tx * tx + ty * ty + tz * tz))
            tx /= tl
            ty /= tl
            tz /= tl
            var ax: Double
            var ay: Double
            var az: Double
            if (deep) {
                ax = -tz
                ay = 0.0
                az = tx
            } else {
                ax = ty
                ay = -tx
                az = 0.0
            }
            val al = max(1.0E-9, sqrt(ax * ax + ay * ay + az * az))
            ax /= al
            ay /= al
            az /= al
            val bx = ay * tz - az * ty
            val by = az * tx - ax * tz
            val bz = ax * ty - ay * tx
            for (k in 0 until sides) {
                val c = turn[k * 2]
                val d = turn[k * 2 + 1]
                val r = R[i]
                var nx = ax * c * flat + bx * d
                var ny = ay * c * flat + by * d
                var nz = az * c * flat + bz * d
                val nl = max(1.0E-9, sqrt(nx * nx + ny * ny + nz * nz))
                nx /= nl
                ny /= nl
                nz /= nl
                s.map(
                    X[i] + (ax * c + bx * d * flat) * r,
                    Y[i] + (ay * c + by * d * flat) * r,
                    Z[i] + (az * c + bz * d * flat) * r,
                    nx, ny, nz,
                )
                put(first + i * sides + k, s, C[i], glint)
            }
        }
        val rings = if (closed) n else n - 1
        for (i in 0 until rings) {
            val j = (i + 1) % n
            for (k in 0 until sides) {
                val l = (k + 1) % sides
                MeshBatch.quad(first + i * sides + k, first + i * sides + l, first + j * sides + l, first + j * sides + k)
            }
        }
    }

    fun box(s: Space, x0: Double, y0: Double, z0: Double, x1: Double, y1: Double, z1: Double, color: Int, glint: Float) {
        for (f in 0 until 6) face(s, f, x0, y0, z0, x1, y1, z1, color, glint)
    }

    fun face(s: Space, f: Int, x0: Double, y0: Double, z0: Double, x1: Double, y1: Double, z1: Double, color: Int, glint: Float) {
        val at = MeshBatch.stage(4)
        val nx = if (f == 0) -1.0 else if (f == 1) 1.0 else 0.0
        val ny = if (f == 2) -1.0 else if (f == 3) 1.0 else 0.0
        val nz = if (f == 4) -1.0 else if (f == 5) 1.0 else 0.0
        for (k in 0 until 4) {
            val u = k == 1 || k == 2
            val v = k >= 2
            when (f) {
                0, 1 -> s.map(if (f == 0) x0 else x1, if (v) y1 else y0, if (u) z1 else z0, nx, ny, nz)
                2, 3 -> s.map(if (u) x1 else x0, if (f == 2) y0 else y1, if (v) z1 else z0, nx, ny, nz)
                else -> s.map(if (u) x1 else x0, if (v) y1 else y0, if (f == 4) z0 else z1, nx, ny, nz)
            }
            put(at + k, s, color, glint)
        }
        MeshBatch.quad(at, at + 1, at + 2, at + 3)
    }

    fun flat(
        s: Space,
        ax: Double, ay: Double, az: Double,
        bx: Double, by: Double, bz: Double,
        cx: Double, cy: Double, cz: Double,
        dx: Double, dy: Double, dz: Double,
        outward: Double, c0: Int, c1: Int, glint: Float,
    ) {
        val ux = cx - ax
        val uy = cy - ay
        val uz = cz - az
        val vx = dx - bx
        val vy = dy - by
        val vz = dz - bz
        var nx = uy * vz - uz * vy
        var ny = uz * vx - ux * vz
        var nz = ux * vy - uy * vx
        val nl = sqrt(nx * nx + ny * ny + nz * nz)
        if (nl < 1.0E-12) return
        val k = (if (nz * outward < 0.0) -1.0 else 1.0) / nl
        nx *= k
        ny *= k
        nz *= k
        val at = MeshBatch.stage(4)
        s.map(ax, ay, az, nx, ny, nz)
        put(at, s, c0, glint)
        s.map(bx, by, bz, nx, ny, nz)
        put(at + 1, s, c0, glint)
        s.map(cx, cy, cz, nx, ny, nz)
        put(at + 2, s, c1, glint)
        s.map(dx, dy, dz, nx, ny, nz)
        put(at + 3, s, c1, glint)
        MeshBatch.quad(at, at + 1, at + 2, at + 3)
    }

    fun ridge(
        s: Space, bx: Double, by: Double, bz: Double, angle: Double, length: Double, bow: Double,
        left: DoubleArray, right: DoubleArray, height: DoubleArray, base: Int, tip: Int, glint: Float,
    ) {
        val n = left.size
        var x = bx
        var y = by
        var plx = 0.0
        var ply = 0.0
        var prx = 0.0
        var pry = 0.0
        var pmx = 0.0
        var pmy = 0.0
        var ph = 0.0
        var pc = base
        for (i in 0 until n) {
            val t = i.toDouble() / (n - 1)
            val a = angle + bow * (t - 0.35)
            val dx = cos(a)
            val dy = sin(a)
            if (i > 0) {
                x += dx * length / (n - 1)
                y += dy * length / (n - 1)
            }
            val lx = x - dy * left[i]
            val ly = y + dx * left[i]
            val rx = x + dy * right[i]
            val ry = y - dx * right[i]
            val h = height[i]
            val c = ColorUtil.lerp(base, tip, t.toFloat())
            if (i > 0) {
                flat(s, plx, ply, bz, pmx, pmy, bz + ph, x, y, bz + h, lx, ly, bz, 1.0, pc, c, glint)
                flat(s, pmx, pmy, bz + ph, prx, pry, bz, rx, ry, bz, x, y, bz + h, 1.0, pc, c, glint)
                flat(s, plx, ply, bz, pmx, pmy, bz - ph, x, y, bz - h, lx, ly, bz, -1.0, pc, c, glint)
                flat(s, pmx, pmy, bz - ph, prx, pry, bz, rx, ry, bz, x, y, bz - h, -1.0, pc, c, glint)
            }
            plx = lx
            ply = ly
            prx = rx
            pry = ry
            pmx = x
            pmy = y
            ph = h
            pc = c
        }
    }

    fun prism(
        s: Space, bx: Double, by: Double, bz: Double, angle: Double, length: Double, radius: Double, sides: Int, turn: Double,
        waist: Double, shoulder: Double, base: Int, tip: Int, glint: Float,
    ) {
        val dx = cos(angle)
        val dy = sin(angle)
        val stops = doubleArrayOf(0.0, shoulder, 1.0)
        val radii = doubleArrayOf(radius * waist, radius, radius * 0.02)
        for (k in 0 until sides) {
            val a0 = turn + 2.0 * PI * k / sides
            val a1 = turn + 2.0 * PI * (k + 1) / sides
            val mid = (a0 + a1) * 0.5
            val ox = -dy * cos(mid)
            val oy = dx * cos(mid)
            val oz = sin(mid)
            for (j in 0 until 2) {
                val l0 = stops[j] * length
                val l1 = stops[j + 1] * length
                val r0 = radii[j]
                val r1 = radii[j + 1]
                val slope = (r0 - r1) / max(1.0E-9, l1 - l0)
                var nx = ox + dx * slope
                var ny = oy + dy * slope
                var nz = oz
                val nl = sqrt(nx * nx + ny * ny + nz * nz)
                nx /= nl
                ny /= nl
                nz /= nl
                val c0 = ColorUtil.lerp(base, tip, stops[j].toFloat())
                val c1 = ColorUtil.lerp(base, tip, stops[j + 1].toFloat())
                val at = MeshBatch.stage(4)
                corner(s, bx, by, bz, dx, dy, l0, r0, a0, nx, ny, nz)
                put(at, s, c0, glint)
                corner(s, bx, by, bz, dx, dy, l0, r0, a1, nx, ny, nz)
                put(at + 1, s, c0, glint)
                corner(s, bx, by, bz, dx, dy, l1, r1, a1, nx, ny, nz)
                put(at + 2, s, c1, glint)
                corner(s, bx, by, bz, dx, dy, l1, r1, a0, nx, ny, nz)
                put(at + 3, s, c1, glint)
                MeshBatch.quad(at, at + 1, at + 2, at + 3)
            }
        }
    }

    private fun corner(
        s: Space, bx: Double, by: Double, bz: Double, dx: Double, dy: Double, l: Double, r: Double, a: Double,
        nx: Double, ny: Double, nz: Double,
    ) {
        val c = cos(a) * r
        s.map(bx + dx * l - dy * c, by + dy * l + dx * c, bz + sin(a) * r, nx, ny, nz)
    }

    fun plate(s: Space, n: Int, cx: Double, cy: Double, z: Double, depth: Double, bevel: Double, face: Int, rim: Int, glint: Float) {
        for (side in intArrayOf(1, -1)) {
            val front = z + side * depth
            val lower = z + side * (depth - bevel)
            val hub = MeshBatch.stage(1 + n)
            s.map(cx, cy, front, 0.0, 0.0, side.toDouble())
            put(hub, s, face, glint)
            for (i in 0 until n) {
                val ex = X[i] - cx
                val ey = Y[i] - cy
                val el = max(1.0E-6, sqrt(ex * ex + ey * ey))
                val k = max(0.0, 1.0 - bevel / el)
                s.map(cx + ex * k, cy + ey * k, front, 0.0, 0.0, side.toDouble())
                put(hub + 1 + i, s, face, glint)
            }
            for (i in 0 until n) MeshBatch.tri(hub, hub + 1 + i, hub + 1 + (i + 1) % n)
            for (i in 0 until n) {
                val j = (i + 1) % n
                rimQuad(s, i, j, cx, cy, front, lower, bevel, side.toDouble(), rim, glint)
            }
        }
        for (i in 0 until n) {
            val j = (i + 1) % n
            var nx = Y[j] - Y[i]
            var ny = X[i] - X[j]
            val nl = max(1.0E-9, sqrt(nx * nx + ny * ny))
            nx /= nl
            ny /= nl
            if (nx * (X[i] - cx) + ny * (Y[i] - cy) < 0.0) {
                nx = -nx
                ny = -ny
            }
            val at = MeshBatch.stage(4)
            val top = z + depth - bevel
            val low = z - depth + bevel
            s.map(X[i], Y[i], top, nx, ny, 0.0)
            put(at, s, rim, glint)
            s.map(X[j], Y[j], top, nx, ny, 0.0)
            put(at + 1, s, rim, glint)
            s.map(X[j], Y[j], low, nx, ny, 0.0)
            put(at + 2, s, rim, glint)
            s.map(X[i], Y[i], low, nx, ny, 0.0)
            put(at + 3, s, rim, glint)
            MeshBatch.quad(at, at + 1, at + 2, at + 3)
        }
    }

    private fun rimQuad(
        s: Space, i: Int, j: Int, cx: Double, cy: Double, front: Double, lower: Double, bevel: Double, side: Double, color: Int, glint: Float,
    ) {
        var nx = Y[j] - Y[i]
        var ny = X[i] - X[j]
        val nl = max(1.0E-9, sqrt(nx * nx + ny * ny))
        nx /= nl
        ny /= nl
        if (nx * (X[i] - cx) + ny * (Y[i] - cy) < 0.0) {
            nx = -nx
            ny = -ny
        }
        nx *= 0.7071
        ny *= 0.7071
        val nz = 0.7071 * side
        val at = MeshBatch.stage(4)
        inner(s, i, cx, cy, front, bevel, nx, ny, nz)
        put(at, s, color, glint)
        inner(s, j, cx, cy, front, bevel, nx, ny, nz)
        put(at + 1, s, color, glint)
        s.map(X[j], Y[j], lower, nx, ny, nz)
        put(at + 2, s, color, glint)
        s.map(X[i], Y[i], lower, nx, ny, nz)
        put(at + 3, s, color, glint)
        MeshBatch.quad(at, at + 1, at + 2, at + 3)
    }

    private fun inner(s: Space, i: Int, cx: Double, cy: Double, z: Double, bevel: Double, nx: Double, ny: Double, nz: Double) {
        val ex = X[i] - cx
        val ey = Y[i] - cy
        val k = max(0.0, 1.0 - bevel / max(1.0E-6, sqrt(ex * ex + ey * ey)))
        s.map(cx + ex * k, cy + ey * k, z, nx, ny, nz)
    }

    fun lathe(s: Space, x: Double, y: Double, z: Double, rs: DoubleArray, zs: DoubleArray, sides: Int, color: Int, glint: Float) {
        for (i in 0 until rs.size - 1) {
            val dr = rs[i + 1] - rs[i]
            val dz = zs[i + 1] - zs[i]
            val l = max(1.0E-9, sqrt(dr * dr + dz * dz))
            val nr = dz / l
            val nz = -dr / l
            val at = MeshBatch.stage(2 * sides)
            val turn = circle(sides)
            for (k in 0 until sides) {
                val c = turn[k * 2]
                val d = turn[k * 2 + 1]
                s.map(x + c * rs[i], y + d * rs[i], z + zs[i], c * nr, d * nr, nz)
                put(at + k, s, color, glint)
                s.map(x + c * rs[i + 1], y + d * rs[i + 1], z + zs[i + 1], c * nr, d * nr, nz)
                put(at + sides + k, s, color, glint)
            }
            for (k in 0 until sides) {
                val j = (k + 1) % sides
                MeshBatch.quad(at + k, at + j, at + sides + j, at + sides + k)
            }
        }
    }

    fun ball(s: Space, x: Double, y: Double, z: Double, r: Double, color: Int, glint: Float) {
        val rows = BALL_ROWS
        val sides = BALL_SIDES
        val n = (rows + 1) * sides
        val at = MeshBatch.stage(n)
        for (i in 0 until n) {
            val nx = BALL[i * 3]
            val ny = BALL[i * 3 + 1]
            val nz = BALL[i * 3 + 2]
            s.map(x + nx * r, y + ny * r, z + nz * r, nx, ny, nz)
            put(at + i, s, color, glint)
        }
        for (i in 0 until rows) {
            for (k in 0 until sides) {
                val l = (k + 1) % sides
                MeshBatch.quad(at + i * sides + k, at + i * sides + l, at + (i + 1) * sides + l, at + (i + 1) * sides + k)
            }
        }
    }

    fun sprite(s: Space, art: Array<String>, colors: Map<Char, Int>, left: Double, top: Double, cell: Double, z0: Double, z1: Double, glint: Float, tall: Double = cell) {
        for (r in art.indices) {
            val line = art[r]
            for (c in line.indices) {
                val color = colors[line[c]] ?: continue
                val x0 = left + c * cell
                val y1 = top - r * tall
                face(s, 5, x0, y1 - tall, z0, x0 + cell, y1, z1, color, glint)
                face(s, 4, x0, y1 - tall, z0, x0 + cell, y1, z1, color, glint)
                if (!filled(art, colors, r, c - 1)) face(s, 0, x0, y1 - tall, z0, x0 + cell, y1, z1, color, glint)
                if (!filled(art, colors, r, c + 1)) face(s, 1, x0, y1 - tall, z0, x0 + cell, y1, z1, color, glint)
                if (!filled(art, colors, r + 1, c)) face(s, 2, x0, y1 - tall, z0, x0 + cell, y1, z1, color, glint)
                if (!filled(art, colors, r - 1, c)) face(s, 3, x0, y1 - tall, z0, x0 + cell, y1, z1, color, glint)
            }
        }
    }

    private fun filled(art: Array<String>, colors: Map<Char, Int>, r: Int, c: Int): Boolean =
        r in art.indices && c in art[r].indices && colors.containsKey(art[r][c])
}
