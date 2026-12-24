/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.fx.kit

import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.render.Vfx
import xyz.zywl.visuals.render.material.MeshBatch
import java.awt.Color
import java.awt.RenderingHints
import java.awt.geom.Area
import java.awt.geom.Ellipse2D
import java.awt.geom.Path2D
import java.awt.geom.Rectangle2D
import java.awt.image.BufferedImage
import java.util.Random
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sign
import kotlin.math.sin
import kotlin.math.sqrt
import java.awt.Shape as AwtShape

object Paper {
    private const val OPAQUE = 0xFF000000.toInt()
    private const val FIBER_SIZE = 512

    @JvmField
    val PASTEL_SET = intArrayOf(
        0xFFFFB4A2.toInt(), 0xFFFFD6A5.toInt(), 0xFFFDFFB6.toInt(), 0xFFCAFFBF.toInt(),
        0xFF9BF6FF.toInt(), 0xFFBDB2FF.toInt(), 0xFFFFC6FF.toInt(),
    )

    @JvmField
    val CRANE = Shape(
        "crane",
        arrayOf(
            doubleArrayOf(0.0, -0.3, 0.0), doubleArrayOf(0.36, 0.06, 0.0), doubleArrayOf(-0.36, 0.06, 0.0), doubleArrayOf(0.0, 0.05, -0.16),
            doubleArrayOf(0.0, 0.05, 0.16), doubleArrayOf(0.12, -0.17, -0.045), doubleArrayOf(0.12, -0.17, 0.045), doubleArrayOf(0.88, 0.62, 0.0),
            doubleArrayOf(1.03, 0.52, 0.0), doubleArrayOf(-0.12, -0.17, -0.045), doubleArrayOf(-0.12, -0.17, 0.045), doubleArrayOf(-0.92, 0.6, 0.0),
            doubleArrayOf(0.3, 0.08, 0.0), doubleArrayOf(-0.3, 0.08, 0.0), doubleArrayOf(-0.12, 0.3, -0.82), doubleArrayOf(-0.12, 0.3, 0.82),
            doubleArrayOf(0.0, 0.13, -0.42), doubleArrayOf(0.0, 0.13, 0.42),
        ),
        arrayOf(
            doubleArrayOf(0.0, 0.0, 0.0), doubleArrayOf(0.36, 0.0, 0.0), doubleArrayOf(-0.36, 0.0, 0.0), doubleArrayOf(0.0, 0.0, -0.3),
            doubleArrayOf(0.0, 0.0, 0.3), doubleArrayOf(0.4, 0.0, -0.18), doubleArrayOf(0.4, 0.0, 0.18), doubleArrayOf(0.96, 0.0, 0.0),
            doubleArrayOf(0.84, 0.0, 0.0), doubleArrayOf(-0.4, 0.0, -0.18), doubleArrayOf(-0.4, 0.0, 0.18), doubleArrayOf(-0.96, 0.0, 0.0),
            doubleArrayOf(0.3, 0.0, 0.0), doubleArrayOf(-0.3, 0.0, 0.0), doubleArrayOf(0.0, 0.0, -0.96), doubleArrayOf(0.0, 0.0, 0.96),
            doubleArrayOf(0.0, 0.0, -0.5), doubleArrayOf(0.0, 0.0, 0.5),
        ),
        arrayOf(
            intArrayOf(0, 1, 3), intArrayOf(0, 3, 2), intArrayOf(0, 2, 4), intArrayOf(0, 4, 1), intArrayOf(1, 3, 12), intArrayOf(1, 12, 4),
            intArrayOf(2, 13, 3), intArrayOf(2, 4, 13), intArrayOf(5, 1, 7), intArrayOf(1, 6, 7), intArrayOf(5, 6, 7), intArrayOf(0, 5, 6),
            intArrayOf(7, 8, 5), intArrayOf(7, 6, 8), intArrayOf(9, 2, 11), intArrayOf(2, 10, 11), intArrayOf(9, 10, 11), intArrayOf(0, 10, 9),
            intArrayOf(12, 16, 14), intArrayOf(16, 13, 14), intArrayOf(12, 13, 16), intArrayOf(12, 15, 17), intArrayOf(17, 15, 13), intArrayOf(12, 17, 13),
            intArrayOf(7, 16, 0), intArrayOf(16, 11, 0), intArrayOf(11, 17, 0), intArrayOf(17, 7, 0), intArrayOf(7, 14, 16), intArrayOf(14, 11, 16),
            intArrayOf(11, 15, 17), intArrayOf(15, 7, 17),
        ),
        24,
        0,
        intArrayOf(14, 15, 16, 17),
        0.08,
    )

    @JvmField
    val PLANE = Shape(
        "plane",
        arrayOf(
            doubleArrayOf(1.0, 0.0, 0.0), doubleArrayOf(-1.0, 0.0, 0.0), doubleArrayOf(-0.85, -0.28, 0.0),
            doubleArrayOf(-1.0, 0.07, -0.62), doubleArrayOf(-1.0, 0.07, 0.62), doubleArrayOf(0.3, -0.1, 0.0),
        ),
        arrayOf(
            doubleArrayOf(1.0, 0.0, 0.0), doubleArrayOf(-1.0, 0.0, 0.0), doubleArrayOf(-0.85, 0.0, -0.28),
            doubleArrayOf(-1.0, 0.0, -0.9), doubleArrayOf(-1.0, 0.0, 0.9), doubleArrayOf(0.3, 0.0, -0.1),
        ),
        arrayOf(intArrayOf(0, 1, 3), intArrayOf(0, 4, 1), intArrayOf(0, 5, 1), intArrayOf(5, 2, 1)),
        4,
        0,
        IntArray(0),
        0.0,
    )

    @JvmField
    val STAR = star()

    @JvmField
    val HEART = heart()

    @JvmField
    val BOAT = Shape(
        "boat",
        arrayOf(
            doubleArrayOf(1.0, 0.25, 0.0), doubleArrayOf(-1.0, 0.25, 0.0), doubleArrayOf(0.4, -0.2, 0.0), doubleArrayOf(-0.4, -0.2, 0.0),
            doubleArrayOf(0.0, 0.18, -0.32), doubleArrayOf(0.0, 0.18, 0.32), doubleArrayOf(0.0, 0.95, 0.0), doubleArrayOf(0.42, 0.22, 0.0),
            doubleArrayOf(-0.42, 0.22, 0.0),
        ),
        arrayOf(
            doubleArrayOf(1.0, 0.0, 0.0), doubleArrayOf(-1.0, 0.0, 0.0), doubleArrayOf(0.4, 0.0, 0.0), doubleArrayOf(-0.4, 0.0, 0.0),
            doubleArrayOf(0.0, 0.0, -0.6), doubleArrayOf(0.0, 0.0, 0.6), doubleArrayOf(0.0, 0.0, 0.05), doubleArrayOf(0.42, 0.0, 0.02),
            doubleArrayOf(-0.42, 0.0, 0.02),
        ),
        arrayOf(intArrayOf(0, 2, 4), intArrayOf(2, 3, 4), intArrayOf(3, 1, 4), intArrayOf(0, 5, 2), intArrayOf(2, 5, 3), intArrayOf(3, 5, 1), intArrayOf(7, 6, 8)),
        7,
        2,
        IntArray(0),
        0.0,
    )

    @JvmField
    val CONFETTI = Shape(
        "confetti",
        arrayOf(doubleArrayOf(0.5, 0.0, -0.5), doubleArrayOf(0.5, 0.0, 0.5), doubleArrayOf(-0.5, 0.0, 0.5), doubleArrayOf(-0.5, 0.0, -0.5)),
        arrayOf(doubleArrayOf(0.5, 0.0, -0.5), doubleArrayOf(0.5, 0.0, 0.5), doubleArrayOf(-0.5, 0.0, 0.5), doubleArrayOf(-0.5, 0.0, -0.5)),
        arrayOf(intArrayOf(0, 1, 2), intArrayOf(0, 2, 3)),
        2,
        0,
        IntArray(0),
        0.0,
    )

    const val TREE = 0
    const val FLOWER = 1
    const val CUT_STAR = 2
    const val CUT_HEART = 3
    const val CUTOUTS = 4
    private val WX = DoubleArray(32)
    private val WY = DoubleArray(32)
    private val WZ = DoubleArray(32)
    private val TX = DoubleArray(3)
    private val TY = DoubleArray(3)
    private val TZ = DoubleArray(3)
    private val TI = IntArray(3)
    private val FIBERS = KitTextures.Painted("paper fibers") { paintFibers() }
    private val CUTOUT_ATLAS = KitTextures.Painted("paper cutouts") { paintCutouts(false) }
    private val PRINTED_ATLAS = KitTextures.Painted("printed paper cutouts") { paintCutouts(true) }

    @JvmStatic
    fun hueTurn(color: Int, turns: Float, hsb: FloatArray): Int {
        Color.RGBtoHSB((color shr 16) and 0xFF, (color shr 8) and 0xFF, color and 0xFF, hsb)
        var h = hsb[0] + turns
        h -= floor(h.toDouble()).toFloat()
        return (color and OPAQUE) or (Color.HSBtoRGB(h, hsb[1], hsb[2]) and 0xFFFFFF)
    }

    private fun star(): Shape {
        val f = arrayOfNulls<DoubleArray>(12)
        val s = arrayOfNulls<DoubleArray>(12)
        f[0] = doubleArrayOf(0.0, 0.24, 0.0)
        f[1] = doubleArrayOf(0.0, -0.24, 0.0)
        s[0] = doubleArrayOf(0.0, 0.0, 0.0)
        s[1] = doubleArrayOf(0.0, 0.0, 0.0)
        for (k in 0 until 5) {
            val a = Math.toRadians((72 * k).toDouble())
            val b = Math.toRadians((72 * k + 36).toDouble())
            f[2 + k] = doubleArrayOf(cos(a), 0.0, sin(a))
            f[7 + k] = doubleArrayOf(cos(b) * 0.42, 0.0, sin(b) * 0.42)
            s[2 + k] = f[2 + k]!!.copyOf()
            s[7 + k] = f[7 + k]!!.copyOf()
        }
        val facets = arrayOfNulls<IntArray>(20)
        for (k in 0 until 5) {
            val o = 2 + k
            val inner = 7 + k
            val next = 2 + (k + 1) % 5
            facets[k * 4] = intArrayOf(0, o, inner)
            facets[k * 4 + 1] = intArrayOf(0, inner, next)
            facets[k * 4 + 2] = intArrayOf(1, inner, o)
            facets[k * 4 + 3] = intArrayOf(1, next, inner)
        }
        return Shape("star", f.requireNoNulls(), s.requireNoNulls(), facets.requireNoNulls(), 20, 0, IntArray(0), 0.0)
    }

    private fun heart(): Shape {
        val n = 12
        val f = arrayOfNulls<DoubleArray>(n + 2)
        val s = arrayOfNulls<DoubleArray>(n + 2)
        f[0] = doubleArrayOf(0.1, 0.16, 0.0)
        f[1] = doubleArrayOf(0.1, -0.16, 0.0)
        s[0] = doubleArrayOf(0.1, 0.0, 0.0)
        s[1] = doubleArrayOf(0.1, 0.0, 0.0)
        for (k in 0 until n) {
            val t = PI * 2 * k.toDouble() / n.toDouble()
            val hx = 16.0 * sin(t).pow(3.0)
            val hy = 13.0 * cos(t) - 5.0 * cos(2.0 * t) - 2.0 * cos(3.0 * t) - cos(4.0 * t)
            f[2 + k] = doubleArrayOf(hy / 17.0, 0.0, hx / 17.0)
            s[2 + k] = f[2 + k]!!.copyOf()
        }
        val facets = arrayOfNulls<IntArray>(n * 2)
        for (k in 0 until n) {
            val a = 2 + k
            val b = 2 + (k + 1) % n
            facets[k * 2] = intArrayOf(0, a, b)
            facets[k * 2 + 1] = intArrayOf(1, b, a)
        }
        return Shape("heart", f.requireNoNulls(), s.requireNoNulls(), facets.requireNoNulls(), n * 2, 0, IntArray(0), 0.0)
    }

    @JvmStatic
    fun facetsForTest(s: Shape): Int = s.facets.size

    @JvmStatic
    fun degenerateFacetsForTest(s: Shape): Int {
        var bad = 0
        for (q in s.facets.indices) {
            val f = s.facets[q]
            if (f.size != 3 || f[0] >= s.folded.size || f[1] >= s.folded.size || f[2] >= s.folded.size) {
                bad++
                continue
            }
            if (q >= s.flapsFrom) {
                continue
            }
            val a = s.folded[f[0]]
            val b = s.folded[f[1]]
            val c = s.folded[f[2]]
            val e1x = b[0] - a[0]
            val e1y = b[1] - a[1]
            val e1z = b[2] - a[2]
            val e2x = c[0] - a[0]
            val e2y = c[1] - a[1]
            val e2z = c[2] - a[2]
            val nx = e1y * e2z - e1z * e2y
            val ny = e1z * e2x - e1x * e2z
            val nz = e1x * e2y - e1y * e2x
            if (sqrt(nx * nx + ny * ny + nz * nz) < 1.0E-6) {
                bad++
            }
        }
        return bad
    }

    private fun points(s: Shape, p: Pose) {
        val sc = p.scale
        val pointFold = p.pointFold
        val pointLift = p.pointLift
        for (q in s.folded.indices) {
            val f = if (pointFold != null) pointFold[q].toDouble() else p.fold
            val mx = s.folded[q][0] - s.sheet[q][0]
            val my = s.folded[q][1] - s.sheet[q][1]
            val mz = s.folded[q][2] - s.sheet[q][2]
            val x = s.sheet[q][0] + mx * f
            var y = s.sheet[q][1] + my * f
            var z = s.sheet[q][2] + mz * f
            if (p.arc > 0.0 && f > 0.0 && f < 1.0) {
                y += sin(PI * f) * sqrt(mx * mx + my * my + mz * mz) * p.arc
            }
            if (pointLift != null) {
                y += pointLift[q].toDouble()
            }
            val wingUp = p.flap * f
            if (s.wing[q]) {
                val reach = abs(z)
                val side = sign(z)
                val dy = y - s.hingeY
                val r = sqrt(reach * reach + dy * dy)
                val a = atan2(dy, reach) + wingUp
                y = s.hingeY + sin(a) * r
                z = side * cos(a) * r
            }
            WX[q] = p.x + (p.fx * x + p.ux * y + p.rx * z) * sc
            WY[q] = p.y + (p.fy * x + p.uy * y + p.ry * z) * sc
            WZ[q] = p.z + (p.fz * x + p.uz * y + p.rz * z) * sc
        }
    }

    private fun flapsShow(fold: Double): Double = 1.0 - Easing.smoothstep(0.55f, 0.95f, fold.toFloat()).toDouble()

    @JvmStatic
    fun facets(s: Shape, p: Pose, col: Int) {
        if (p.scale <= 1.0E-4 || (col ushr 24) == 0) {
            return
        }
        points(s, p)
        val show = flapsShow(p.fold)
        val facets = if (show > 0.01) s.facets.size else s.flapsFrom
        for (q in 0 until facets) {
            val tri = s.facets[q]
            var ax = WX[tri[0]]
            var ay = WY[tri[0]]
            var az = WZ[tri[0]]
            var bx = WX[tri[1]]
            var by = WY[tri[1]]
            var bz = WZ[tri[1]]
            var qx = WX[tri[2]]
            var qy = WY[tri[2]]
            var qz = WZ[tri[2]]
            if (q >= s.flapsFrom) {
                val kx = WX[s.keel]
                val ky = WY[s.keel]
                val kz = WZ[s.keel]
                ax = kx + (ax - kx) * show
                ay = ky + (ay - ky) * show
                az = kz + (az - kz) * show
                bx = kx + (bx - kx) * show
                by = ky + (by - ky) * show
                bz = kz + (bz - kz) * show
                qx = kx + (qx - kx) * show
                qy = ky + (qy - ky) * show
                qz = kz + (qz - kz) * show
            }
            val e1x = bx - ax
            val e1y = by - ay
            val e1z = bz - az
            val e2x = qx - ax
            val e2y = qy - ay
            val e2z = qz - az
            val nx = e1y * e2z - e1z * e2y
            val ny = e1z * e2x - e1x * e2z
            val nz = e1x * e2y - e1y * e2x
            val l = sqrt(nx * nx + ny * ny + nz * nz)
            if (l < 1.0E-12) {
                continue
            }
            val base = MeshBatch.stage(3)
            MeshBatch.vertex(base, ax, ay, az, nx / l, ny / l, nz / l, col, 0f)
            MeshBatch.vertex(base + 1, bx, by, bz, nx / l, ny / l, nz / l, col, 0f)
            MeshBatch.vertex(base + 2, qx, qy, qz, nx / l, ny / l, nz / l, col, 0f)
            MeshBatch.tri(base, base + 1, base + 2)
        }
    }

    private fun backwards(s: Shape, q: Int): Boolean {
        val tri = s.facets[q]
        val a = s.sheet[tri[0]]
        val b = s.sheet[tri[1]]
        val c = s.sheet[tri[2]]
        return (b[2] - a[2]) * (c[0] - a[0]) - (b[0] - a[0]) * (c[2] - a[2]) < 0.0
    }

    private fun corners(s: Shape, q: Int, show: Double) {
        val tri = s.facets[q]
        val flip = backwards(s, q)
        TI[0] = tri[0]
        TI[1] = if (flip) tri[2] else tri[1]
        TI[2] = if (flip) tri[1] else tri[2]
        for (k in 0 until 3) {
            val i = TI[k]
            TX[k] = WX[i]
            TY[k] = WY[i]
            TZ[k] = WZ[i]
            if (q < s.flapsFrom) {
                continue
            }
            val kx = WX[s.keel]
            val ky = WY[s.keel]
            val kz = WZ[s.keel]
            TX[k] = kx + (TX[k] - kx) * show
            TY[k] = ky + (TY[k] - ky) * show
            TZ[k] = kz + (TZ[k] - kz) * show
        }
    }

    @JvmStatic
    fun sides(s: Shape, p: Pose, front: Int, back: Int) {
        if (p.scale <= 1.0E-4 || ((front ushr 24) == 0 && (back ushr 24) == 0)) {
            return
        }
        points(s, p)
        val show = flapsShow(p.fold)
        val facets = if (show > 0.01) s.facets.size else s.flapsFrom
        for (q in 0 until facets) {
            corners(s, q, show)
            val e1x = TX[1] - TX[0]
            val e1y = TY[1] - TY[0]
            val e1z = TZ[1] - TZ[0]
            val e2x = TX[2] - TX[0]
            val e2y = TY[2] - TY[0]
            val e2z = TZ[2] - TZ[0]
            var nx = e1y * e2z - e1z * e2y
            var ny = e1z * e2x - e1x * e2z
            var nz = e1x * e2y - e1y * e2x
            val l = sqrt(nx * nx + ny * ny + nz * nz)
            if (l < 1.0E-12) {
                continue
            }
            nx /= l
            ny /= l
            nz /= l
            val base = MeshBatch.stage(6)
            for (k in 0 until 3) {
                MeshBatch.vertex(base + k, TX[k], TY[k], TZ[k], nx, ny, nz, front, 0f)
                MeshBatch.vertex(base + 3 + k, TX[k], TY[k], TZ[k], -nx, -ny, -nz, back, 0f)
            }
            MeshBatch.tri(base, base + 1, base + 2)
            MeshBatch.tri(base + 3, base + 4, base + 5)
        }
    }

    @JvmStatic
    fun print(s: Shape, p: Pose, texture: Int, map: DoubleArray, col: Int) {
        if (p.scale <= 1.0E-4 || (col ushr 24) == 0) {
            return
        }
        points(s, p)
        val show = flapsShow(p.fold)
        val facets = if (show > 0.01) s.facets.size else s.flapsFrom
        for (q in 0 until facets) {
            corners(s, q, show)
            val e1x = TX[1] - TX[0]
            val e1y = TY[1] - TY[0]
            val e1z = TZ[1] - TZ[0]
            val e2x = TX[2] - TX[0]
            val e2y = TY[2] - TY[0]
            val e2z = TZ[2] - TZ[0]
            val nx = e1y * e2z - e1z * e2y
            val ny = e1z * e2x - e1x * e2z
            val nz = e1x * e2y - e1y * e2x
            val l = sqrt(nx * nx + ny * ny + nz * nz)
            if (l < 1.0E-12) {
                continue
            }
            val k = (0.72 + 0.28 * max(-1.0, min(1.0, ny / l))).toFloat()
            val c = (col and OPAQUE) or
                ((((col shr 16) and 0xFF).toFloat() * k).toInt() shl 16) or
                ((((col shr 8) and 0xFF).toFloat() * k).toInt() shl 8) or
                ((col and 0xFF).toFloat() * k).toInt()
            val u0 = mapU(s, TI[0], map)
            val v0 = mapV(s, TI[0], map)
            val u1 = mapU(s, TI[1], map)
            val v1 = mapV(s, TI[1], map)
            val u2 = mapU(s, TI[2], map)
            val v2 = mapV(s, TI[2], map)
            Vfx.quadUV(
                texture,
                TX[0], TY[0], TZ[0], u0, v0, c,
                TX[1], TY[1], TZ[1], u1, v1, c,
                TX[2], TY[2], TZ[2], u2, v2, c,
                TX[2], TY[2], TZ[2], u2, v2, c,
            )
        }
    }

    private fun mapU(s: Shape, i: Int, map: DoubleArray): Double = map[0] * s.sheet[i][0] + map[1] * s.sheet[i][2] + map[2]

    private fun mapV(s: Shape, i: Int, map: DoubleArray): Double = map[3] * s.sheet[i][0] + map[4] * s.sheet[i][2] + map[5]

    @JvmStatic
    fun fibers(s: Shape, p: Pose, ink: Int) {
        if (p.scale <= 1.0E-4 || (ink ushr 24) == 0) {
            return
        }
        points(s, p)
        val tex = fiberTexture()
        val show = flapsShow(p.fold)
        val facets = if (show > 0.01) s.facets.size else s.flapsFrom
        for (q in 0 until min(facets, s.flapsFrom)) {
            val tri = s.facets[q]
            val p0 = tri[0]
            val p1 = tri[1]
            val p2 = tri[2]
            val s0u = s.sheet[p0][0] * 1.1
            val s0v = s.sheet[p0][2] * 1.1
            val s1u = s.sheet[p1][0] * 1.1
            val s1v = s.sheet[p1][2] * 1.1
            val s2u = s.sheet[p2][0] * 1.1
            val s2v = s.sheet[p2][2] * 1.1
            Vfx.quadUV(
                tex,
                WX[p0], WY[p0], WZ[p0], s0u, s0v, ink,
                WX[p1], WY[p1], WZ[p1], s1u, s1v, ink,
                WX[p2], WY[p2], WZ[p2], s2u, s2v, ink,
                WX[p2], WY[p2], WZ[p2], s2u, s2v, ink,
            )
        }
    }

    internal fun warmUp() {
        FIBERS.warm()
        CUTOUT_ATLAS.warm()
        PRINTED_ATLAS.warm()
    }

    @JvmStatic
    fun fiberTexture(): Int = FIBERS.texture()

    private fun paintFibers(): Array<KitTextures.Image> {
        val a = fiberField(FIBER_SIZE)
        val px = IntArray(FIBER_SIZE * FIBER_SIZE) { i -> (Math.round(min(1f, a[i]) * 255f) shl 24) or 0xFFFFFF }
        return arrayOf(KitTextures.Image.argb(px, FIBER_SIZE, FIBER_SIZE, true, true))
    }

    private fun fiberField(size: Int): FloatArray {
        val r = Random(633314L)
        val a = FloatArray(size * size) { r.nextFloat() * 0.08f }
        for (f in 0 until 900) {
            var x = r.nextDouble() * size.toDouble()
            var y = r.nextDouble() * size.toDouble()
            var ang = r.nextDouble() * PI * 2.0
            val len = 20 + r.nextInt(60)
            val dark = 0.12f + r.nextFloat() * 0.25f
            for (s in 0 until len) {
                ang += (r.nextDouble() - 0.5) * 0.35
                x += cos(ang)
                val ix = (floor(x).toInt() % size + size) % size
                y += sin(ang)
                val iy = (floor(y).toInt() % size + size) % size
                val p = iy * size + ix
                a[p] = min(1f, a[p] + dark)
            }
        }
        return a
    }

    @JvmStatic
    fun cutouts(): Int = cutouts(false)

    @JvmStatic
    fun cutouts(printed: Boolean): Int = if (printed) PRINTED_ATLAS.texture() else CUTOUT_ATLAS.texture()

    private fun paintCutouts(printed: Boolean): Array<KitTextures.Image> {
        val cell = 256
        val w = cell * CUTOUTS
        val img = BufferedImage(w, cell, BufferedImage.TYPE_INT_ARGB)
        val g = img.createGraphics()
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE)
        g.color = Color.WHITE
        for (k in 0 until CUTOUTS) {
            g.fill(cutout(k, (k * cell).toDouble(), cell.toDouble()))
        }
        g.dispose()
        val px = img.getRGB(0, 0, w, cell, null, 0, w)
        val fibers = if (printed) fiberField(FIBER_SIZE) else null
        val la = ByteArray(w * cell * 2)
        for (i in px.indices) {
            var lum = 255
            if (fibers != null) {
                val x = i % w
                val y = i / w
                lum = Math.round(255f * (1f - 0.3f * min(1f, fibers[y % FIBER_SIZE * FIBER_SIZE + x % FIBER_SIZE])))
            }
            la[i * 2] = lum.toByte()
            la[i * 2 + 1] = (px[i] ushr 24).toByte()
        }
        return arrayOf(KitTextures.Image.la(la, w, cell, false))
    }

    private fun cutout(k: Int, x0: Double, c: Double): AwtShape {
        val cx = x0 + c / 2.0
        val bottom = c * 0.97
        val a = Area()
        when (k) {
            TREE -> {
                for (t in 0 until 3) {
                    val top = c * (0.06 + 0.22 * t.toDouble())
                    val base = c * (0.42 + 0.2 * t.toDouble())
                    val half = c * (0.2 + 0.08 * t.toDouble())
                    val p = Path2D.Double()
                    p.moveTo(cx, top)
                    p.lineTo(cx + half, base)
                    p.lineTo(cx - half, base)
                    p.closePath()
                    a.add(Area(p))
                }
                a.add(Area(Rectangle2D.Double(cx - c * 0.05, c * 0.8, c * 0.1, bottom - c * 0.8)))
            }
            FLOWER -> {
                val fy = c * 0.3
                val r = c * 0.11
                for (i in 0 until 6) {
                    val ang = PI * 2 * i.toDouble() / 6.0
                    a.add(Area(Ellipse2D.Double(cx + cos(ang) * r * 1.25 - r, fy + sin(ang) * r * 1.25 - r, r * 2.0, r * 2.0)))
                }
                a.add(Area(Ellipse2D.Double(cx - r, fy - r, r * 2.0, r * 2.0)))
                a.add(Area(Rectangle2D.Double(cx - c * 0.025, fy, c * 0.05, bottom - fy)))
                a.add(Area(Ellipse2D.Double(cx, c * 0.62, c * 0.2, c * 0.08)))
                a.add(Area(Ellipse2D.Double(cx - c * 0.2, c * 0.72, c * 0.2, c * 0.08)))
            }
            CUT_STAR -> {
                val p = Path2D.Double()
                val sy = c * 0.5
                val ro = c * 0.44
                val ri = c * 0.18
                for (i in 0 until 10) {
                    val ang = -(PI / 2) + PI * i.toDouble() / 5.0
                    val r = if ((i and 1) == 0) ro else ri
                    val x = cx + cos(ang) * r
                    val y = sy + sin(ang) * r + (bottom - (sy + ro * 0.81))
                    if (i == 0) {
                        p.moveTo(x, y)
                    } else {
                        p.lineTo(x, y)
                    }
                }
                p.closePath()
                a.add(Area(p))
            }
            else -> {
                val p = Path2D.Double()
                val n = 48
                for (i in 0 until n) {
                    val t = PI * 2 * i.toDouble() / n.toDouble()
                    val hx = 16.0 * sin(t).pow(3.0)
                    val hy = 13.0 * cos(t) - 5.0 * cos(2.0 * t) - 2.0 * cos(3.0 * t) - cos(4.0 * t)
                    val x = cx + hx * c * 0.026
                    val y = c * 0.5 - hy * c * 0.026 + c * 0.05
                    if (i == 0) {
                        p.moveTo(x, y)
                    } else {
                        p.lineTo(x, y)
                    }
                }
                p.closePath()
                a.add(Area(p))
            }
        }
        return a
    }

    @JvmStatic
    fun popup(kind: Int, x: Double, y: Double, z: Double, fx: Double, fz: Double, width: Double, height: Double, stand: Double, col: Int) {
        popup(cutouts(), kind, x, y, z, fx, fz, width, height, stand, col)
    }

    @JvmStatic
    fun popup(atlas: Int, kind: Int, x: Double, y: Double, z: Double, fx: Double, fz: Double, width: Double, height: Double, stand: Double, col: Int) {
        if ((col ushr 24) == 0 || height <= 1.0E-4) {
            return
        }
        val ax = -fz * width * 0.5
        val az = fx * width * 0.5
        val lean = (1.0 - Easing.clamp01(stand.toFloat()).toDouble()) * PI * 0.5
        val ux = -fx * sin(lean) * height
        val uy = cos(lean) * height
        val uz = -fz * sin(lean) * height
        val u0 = (kind.toFloat() / CUTOUTS.toFloat()).toDouble()
        val u1 = ((kind + 1).toFloat() / CUTOUTS.toFloat()).toDouble()
        Vfx.quadUV(
            atlas,
            x - ax, y, z - az, u0, 1.0, col,
            x + ax, y, z + az, u1, 1.0, col,
            x + ax + ux, y + uy, z + az + uz, u1, 0.0, col,
            x - ax + ux, y + uy, z - az + uz, u0, 0.0, col,
        )
    }

    class Shape internal constructor(
        @JvmField val name: String,
        internal val folded: Array<DoubleArray>,
        internal val sheet: Array<DoubleArray>,
        internal val facets: Array<IntArray>,
        internal val flapsFrom: Int,
        internal val keel: Int,
        wingPoints: IntArray,
        internal val hingeY: Double,
    ) {
        internal val wing = BooleanArray(folded.size).also { wing ->
            for (p in wingPoints) {
                wing[p] = true
            }
        }

        fun points(): Int = folded.size
    }

    class Pose {
        @JvmField
        var x = 0.0

        @JvmField
        var y = 0.0

        @JvmField
        var z = 0.0

        @JvmField
        var fx = 0.0

        @JvmField
        var fy = 0.0

        @JvmField
        var fz = 0.0

        @JvmField
        var ux = 0.0

        @JvmField
        var uy = 0.0

        @JvmField
        var uz = 0.0

        @JvmField
        var rx = 0.0

        @JvmField
        var ry = 0.0

        @JvmField
        var rz = 0.0

        @JvmField
        var scale = 0.0

        @JvmField
        var fold = 0.0

        @JvmField
        var flap = 0.0

        @JvmField
        var pointFold: FloatArray? = null

        @JvmField
        var pointLift: FloatArray? = null

        @JvmField
        var arc = 0.0
    }

    class Flutter {
        @JvmField
        var x = 0.0

        @JvmField
        var y = 0.0

        @JvmField
        var z = 0.0

        @JvmField
        var vx = 0.0

        @JvmField
        var vy = 0.0

        @JvmField
        var vz = 0.0

        @JvmField
        var yaw = 0.0

        @JvmField
        var spin = 0.0

        @JvmField
        var age = 0.0

        @JvmField
        var phase = 0f

        @JvmField
        var sway = 0f

        @JvmField
        var landed = false

        fun start(x: Double, y: Double, z: Double, vx: Double, vy: Double, vz: Double, phase: Float, sway: Float, spin: Double) {
            this.x = x
            this.y = y
            this.z = z
            this.vx = vx
            this.vy = vy
            this.vz = vz
            this.phase = phase
            this.sway = sway
            this.spin = spin
            yaw = phase.toDouble() * 6.28
            age = 0.0
            landed = false
        }

        @JvmOverloads
        fun step(dt: Double, ground: Surface?, offX: Double, offY: Double, offZ: Double, wx: Double = 0.0, wy: Double = 0.0, wz: Double = 0.0) {
            age += dt
            if (landed) {
                val damp = exp(-6.0 * dt)
                vx *= damp
                vz *= damp
                x += vx * dt
                z += vz * dt
                return
            }
            vy -= 2.6 * dt
            val damp = exp(-2.9 * dt)
            vx *= damp
            vy *= damp
            vz *= damp
            val side = sqrt(vx * vx + vz * vz)
            vy += min(side * 0.9, 2.2) * dt
            val w = 3.1f + phase % 1f
            val s = (sway * w).toDouble() * cos(age * w.toDouble() + phase.toDouble()) * dt
            vx += s * cos(phase.toDouble() * 7.3)
            vz += s * sin(phase.toDouble() * 7.3)
            x += (vx + wx) * dt
            y += (vy + wy) * dt
            z += (vz + wz) * dt
            yaw += spin * dt
            if (ground != null && vy <= 0.0) {
                val g = ground.at(x + offX, y + offY, z + offZ)
                if (!g.isNaN() && y + offY <= g + 0.01) {
                    y = g + 0.01 - offY
                    vy = 0.0
                    landed = true
                    spin = 0.0
                }
            }
        }

        fun rock(): Double = if (landed) 0.0 else 0.55 * sin(age * 5.3 + phase.toDouble() * 6.0)

        fun pose(p: Pose, scale: Double, fold: Double) {
            val cy = cos(yaw)
            val sy = sin(yaw)
            val r = rock()
            val cr = cos(r)
            val sr = sin(r)
            p.x = x
            p.y = y
            p.z = z
            p.fx = cy
            p.fy = 0.0
            p.fz = sy
            val ux0 = 0.0
            val uy0 = 1.0
            val uz0 = 0.0
            val rx0 = -sy
            val ry0 = 0.0
            val rz0 = cy
            p.ux = ux0 * cr + rx0 * sr
            p.uy = uy0 * cr + ry0 * sr
            p.uz = uz0 * cr + rz0 * sr
            p.rx = rx0 * cr - ux0 * sr
            p.ry = ry0 * cr - uy0 * sr
            p.rz = rz0 * cr - uz0 * sr
            p.scale = scale
            p.fold = fold
            p.flap = 0.0
        }
    }
}
