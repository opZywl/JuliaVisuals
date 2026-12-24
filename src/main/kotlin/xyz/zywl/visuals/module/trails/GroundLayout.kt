/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.trails

import xyz.zywl.visuals.fx.trail.GroundCache
import xyz.zywl.visuals.fx.trail.TrailShape
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.render.Vfx

object GroundLayout {
    const val MAX = 400
    const val MAX_PIECES = 48
    @JvmField val X = DoubleArray(MAX)
    @JvmField val Y = DoubleArray(MAX)
    @JvmField val Z = DoubleArray(MAX)
    @JvmField val GROUND = DoubleArray(MAX)
    @JvmField val DIST = DoubleArray(MAX)
    @JvmField val SIDE_X = DoubleArray(MAX)
    @JvmField val SIDE_Z = DoubleArray(MAX)
    @JvmField val WIDTH = FloatArray(MAX)
    @JvmField val ALPHA = FloatArray(MAX)
    @JvmField val SHARE = FloatArray(MAX)
    @JvmField val AGE = FloatArray(MAX)
    @JvmField val COLOR = IntArray(MAX)
    @JvmField val PIECE = IntArray(MAX)
    @JvmField val PIECE_FROM = IntArray(MAX_PIECES)
    @JvmField val PIECE_TO = IntArray(MAX_PIECES)
    @JvmField var n = 0
    @JvmField var pieces = 0
    @JvmField var step = 0.0
    private val groundCache = GroundCache()

    @JvmStatic
    fun lay(style: TrailStyleBase, p: PlayerTrail, f: TrailFrame, k: Int, head: Double, baseWidth: Float, atStep: Double): Int {
        n = 0
        pieces = 0
        val filled = style.fill(p, f, k, baseWidth, -1.0f, 0.0f)
        if (filled < 2) return 0
        val shape = p.shape!!
        val from = shape.runStart[k]
        val a1 = head - shape.along[from + filled - 1]
        val a0 = head - shape.along[from]
        if (a1 - a0 < 0.05) return 0
        val st = Math.max(atStep, (a1 - a0) / 397.0)
        step = st
        val total = Math.max(0.001f, shape.length)
        var j = 0
        var a = a0
        var next = (Math.floor(a0 / st) + 1.0) * st
        var m = 0
        while (m < MAX) {
            while (j < filled - 2 && head - shape.along[from + j + 1] < a) ++j
            val ak = head - shape.along[from + j + 1]
            val aj = head - shape.along[from + j]
            val t = if (ak - aj > 1.0E-9) Easing.clamp01((a - aj) / (ak - aj)) else 0.0f
            sample(shape, from, j, m, t)
            DIST[m] = a
            SHARE[m] = Math.min(1.0f, ((head - a) / total).toFloat())
            if (a >= a1) break
            if (next < a1 - st * 0.25) {
                a = next
                next += st
            } else {
                a = a1
            }
            ++m
        }
        // The endpoint is a sentinel for the loop; retain the original sample count.
        n = m
        sampleGround(f, m)
        groupPieces(m)
        return m
    }

    private fun sample(shape: TrailShape, from: Int, i0: Int, m: Int, t: Float) {
        val i1 = i0 + 1
        X[m] = Vfx.X[i0] + (Vfx.X[i1] - Vfx.X[i0]) * t
        Y[m] = Vfx.Y[i0] + (Vfx.Y[i1] - Vfx.Y[i0]) * t
        Z[m] = Vfx.Z[i0] + (Vfx.Z[i1] - Vfx.Z[i0]) * t
        WIDTH[m] = Vfx.W[i0] + (Vfx.W[i1] - Vfx.W[i0]) * t
        val alpha = TrailStyleBase.POINT_ALPHA
        ALPHA[m] = alpha[i0] + (alpha[i1] - alpha[i0]) * t
        COLOR[m] = ColorUtil.lerp(Vfx.C[i0] or 0xFF000000.toInt(), Vfx.C[i1] or 0xFF000000.toInt(), t)
        AGE[m] = shape.age[from + i0] + (shape.age[from + i1] - shape.age[from + i0]) * t
    }

    private fun sampleGround(f: TrailFrame, m: Int) {
        for (q in 0 until m) {
            val wx = X[q] + f.viewX
            val feet = Y[q] + f.viewY - 0.06
            val wz = Z[q] + f.viewZ
            val g = groundCache.surface(f.world, wx, feet, wz, 0.6, 3.0)
            GROUND[q] = if (g.isNaN()) Double.NaN else g - f.viewY
            val qa = Math.max(0, q - 1)
            val qb = Math.min(m - 1, q + 1)
            val tx = X[qb] - X[qa]
            val tz = Z[qb] - Z[qa]
            val tl = Math.sqrt(tx * tx + tz * tz)
            if (tl > 1.0E-6) {
                SIDE_X[q] = -tz / tl
                SIDE_Z[q] = tx / tl
            } else {
                SIDE_X[q] = if (q > 0) SIDE_X[q - 1] else 1.0
                SIDE_Z[q] = if (q > 0) SIDE_Z[q - 1] else 0.0
            }
            PIECE[q] = -1
        }
    }

    private fun groupPieces(m: Int) {
        var b0 = 0
        while (b0 < m && pieces < MAX_PIECES) {
            while (b0 < m && GROUND[b0].isNaN()) ++b0
            var b1 = b0 + 1
            while (b1 < m && !GROUND[b1].isNaN() && Math.abs(GROUND[b1] - GROUND[b1 - 1]) <= 1.05) ++b1
            if (b1 - b0 >= 2 && b1 <= m) {
                for (q in b0 until b1) PIECE[q] = pieces
                PIECE_FROM[pieces] = b0
                PIECE_TO[pieces] = b1
                ++pieces
            }
            b0 = b1
        }
    }

    @JvmStatic
    fun indexAt(d: Double): Int {
        if (n < 2 || d <= DIST[0]) return 0
        if (d >= DIST[n - 1]) return n - 2
        val coarse = if (d < DIST[1]) 0 else 1 + ((d - DIST[1]) / step).toInt()
        var i = Math.max(0, Math.min(n - 2, coarse))
        while (i > 0 && DIST[i] > d) --i
        while (i < n - 2 && DIST[i + 1] <= d) ++i
        return i
    }
}
