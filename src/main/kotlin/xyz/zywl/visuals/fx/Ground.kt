/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.fx

import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Vfx
import xyz.zywl.visuals.setting.ColorSetting
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

object Ground {
    const val LIFT = 0.012
    private const val CAPACITY = 1024
    private const val GRID = 576
    private const val FULL_TURN = 6.283184307179586
    private val IX = DoubleArray(CAPACITY)
    private val IY = DoubleArray(CAPACITY)
    private val IZ = DoubleArray(CAPACITY)
    private val OX = DoubleArray(CAPACITY)
    private val OY = DoubleArray(CAPACITY)
    private val OZ = DoubleArray(CAPACITY)
    private val IA = FloatArray(CAPACITY)
    private val OA = FloatArray(CAPACITY)
    private val GX = DoubleArray(GRID)
    private val GY = DoubleArray(GRID)
    private val GZ = DoubleArray(GRID)
    private val GU = FloatArray(GRID)
    private val GV = FloatArray(GRID)
    private val GA = IntArray(GRID)
    private var lastValid = false

    @JvmField
    var lift = 0f

    private fun height(hf: Terrain.HeightField, x: Double, z: Double): Double {
        val h = hf.at(x, z)
        if (h.isNaN()) {
            lastValid = false
            return hf.baseY() + LIFT
        }
        lastValid = true
        return h + LIFT
    }

    private fun visibility(): Float = if (lastValid) 1f else 0f

    @JvmStatic
    fun loop(value: Float): Float {
        val p = value - floor(value.toDouble()).toFloat()
        return 1f - abs(2f * p - 1f)
    }

    private fun colorAt(color: ColorSetting?, fallback: Int, t: Float): Int {
        val c = color?.getColor(t) ?: fallback
        return if (lift > 0f) ColorUtil.lerp(c, c or 0xFFFFFF, lift) else c
    }

    @JvmStatic
    fun band(
        f: FxFrame,
        hf: Terrain.HeightField,
        tex: Int,
        cx: Double,
        cz: Double,
        rIn: Double,
        rOut: Double,
        a0: Double,
        span: Double,
        segments: Int,
        color: ColorSetting?,
        staticColor: Int,
        alpha: Float,
        tShift: Float,
    ) {
        if (alpha <= 0.003f || rOut <= 0.0) {
            return
        }
        val steps = max(1, min(segments, CAPACITY - 1))
        val full = span >= FULL_TURN
        for (i in 0..steps) {
            val a = a0 + span * i.toDouble() / steps.toDouble()
            val cos = cos(a)
            val sin = sin(a)
            val ix = cx + cos * rIn
            val iz = cz + sin * rIn
            val ox = cx + cos * rOut
            val oz = cz + sin * rOut
            IX[i] = ix - f.viewX
            IZ[i] = iz - f.viewZ
            IY[i] = height(hf, ix, iz) - f.viewY
            IA[i] = visibility()
            OX[i] = ox - f.viewX
            OZ[i] = oz - f.viewZ
            OY[i] = height(hf, ox, oz) - f.viewY
            OA[i] = visibility()
        }
        for (i in 0 until steps) {
            val t0 = i.toFloat() / steps.toFloat()
            val t1 = (i + 1).toFloat() / steps.toFloat()
            val p0 = if (full) loop(t0 + tShift) else t0
            val p1 = if (full) loop(t1 + tShift) else t1
            val c0 = ColorUtil.mulAlpha(colorAt(color, staticColor, p0), alpha)
            val c1 = ColorUtil.mulAlpha(colorAt(color, staticColor, p1), alpha)
            Vfx.quadUV(
                tex,
                IX[i], IY[i], IZ[i], t0.toDouble(), 0.0, ColorUtil.mulAlpha(c0, IA[i]),
                OX[i], OY[i], OZ[i], t0.toDouble(), 1.0, ColorUtil.mulAlpha(c0, OA[i]),
                OX[i + 1], OY[i + 1], OZ[i + 1], t1.toDouble(), 1.0, ColorUtil.mulAlpha(c1, OA[i + 1]),
                IX[i + 1], IY[i + 1], IZ[i + 1], t1.toDouble(), 0.0, ColorUtil.mulAlpha(c1, IA[i + 1]),
            )
        }
    }

    @JvmStatic
    fun ring(f: FxFrame, hf: Terrain.HeightField, tex: Int, cx: Double, cz: Double, radius: Double, width: Double, segments: Int, color: ColorSetting?, staticColor: Int, alpha: Float, tShift: Float) {
        band(f, hf, tex, cx, cz, max(0.0, radius - width * 0.5), radius + width * 0.5, 0.0, PI * 2, segments, color, staticColor, alpha, tShift)
    }

    @JvmStatic
    fun disc(f: FxFrame, hf: Terrain.HeightField, tex: Int, cx: Double, cz: Double, half: Double, rotation: Double, color: Int, rings: Int, segments: Int) {
        if ((color ushr 24) == 0 || half <= 0.0) {
            return
        }
        if (hf.isFlat()) {
            val c = cos(rotation) * half
            val s = sin(rotation) * half
            Vfx.flatQuad(tex, cx - f.viewX, hf.baseY() + LIFT - f.viewY, cz - f.viewZ, c, s, -s, c, 0f, 0f, 1f, 1f, color)
            return
        }
        val ringCount = min(rings, 8)
        val around = min(segments, 64)
        val reach = half * 1.4142
        val rc = cos(rotation)
        val rs = sin(rotation)
        for (r in 0..ringCount) {
            val rad = reach * r.toDouble() / ringCount.toDouble()
            for (s in 0 until around) {
                val a = PI * 2 * s.toDouble() / around.toDouble()
                val lx = cos(a) * rad
                val lz = sin(a) * rad
                val wx = cx + lx * rc - lz * rs
                val wz = cz + lx * rs + lz * rc
                val k = r * around + s
                GX[k] = wx - f.viewX
                GZ[k] = wz - f.viewZ
                GY[k] = height(hf, wx, wz) - f.viewY
                GA[k] = if (lastValid) color else color and 0xFFFFFF
                GU[k] = (0.5 + lx / (2.0 * half)).toFloat()
                GV[k] = (0.5 + lz / (2.0 * half)).toFloat()
            }
        }
        for (r in 0 until ringCount) {
            for (s in 0 until around) {
                val s1 = (s + 1) % around
                gridQuad(tex, r * around + s, (r + 1) * around + s, (r + 1) * around + s1, r * around + s1)
            }
        }
    }

    @JvmStatic
    fun decal(f: FxFrame, hf: Terrain.HeightField, tex: Int, u0: Float, v0: Float, u1: Float, v1: Float, cx: Double, cz: Double, half: Double, rotation: Double, color: Int, cells: Int) {
        if ((color ushr 24) == 0 || half <= 0.0) {
            return
        }
        val rc = cos(rotation)
        val rs = sin(rotation)
        if (hf.isFlat()) {
            val c = rc * half
            val s = rs * half
            Vfx.flatQuad(tex, cx - f.viewX, hf.baseY() + LIFT - f.viewY, cz - f.viewZ, c, s, -s, c, u0, v0, u1, v1, color)
            return
        }
        val count = max(1, min(cells, 16))
        val n = count + 1
        for (j in 0 until n) {
            for (i in 0 until n) {
                val lx = (i.toDouble() / count.toDouble() * 2.0 - 1.0) * half
                val lz = (j.toDouble() / count.toDouble() * 2.0 - 1.0) * half
                val wx = cx + lx * rc - lz * rs
                val wz = cz + lx * rs + lz * rc
                val k = j * n + i
                GX[k] = wx - f.viewX
                GZ[k] = wz - f.viewZ
                GY[k] = height(hf, wx, wz) - f.viewY
                GA[k] = if (lastValid) color else color and 0xFFFFFF
                GU[k] = u0 + (u1 - u0) * i.toFloat() / count.toFloat()
                GV[k] = v0 + (v1 - v0) * j.toFloat() / count.toFloat()
            }
        }
        for (j in 0 until count) {
            for (i in 0 until count) {
                val a = j * n + i
                gridQuad(tex, a, a + 1, a + n + 1, a + n)
            }
        }
    }

    private fun gridQuad(tex: Int, a: Int, b: Int, c: Int, d: Int) {
        Vfx.quadUV(
            tex,
            GX[a], GY[a], GZ[a], GU[a].toDouble(), GV[a].toDouble(), GA[a],
            GX[b], GY[b], GZ[b], GU[b].toDouble(), GV[b].toDouble(), GA[b],
            GX[c], GY[c], GZ[c], GU[c].toDouble(), GV[c].toDouble(), GA[c],
            GX[d], GY[d], GZ[d], GU[d].toDouble(), GV[d].toDouble(), GA[d],
        )
    }

    @JvmStatic
    fun line(f: FxFrame, hf: Terrain.HeightField, tex: Int, x1: Double, z1: Double, x2: Double, z2: Double, width: Double, c1: Int, c2: Int, parts: Int) {
        if (((c1 or c2) ushr 24) == 0) {
            return
        }
        val count = max(1, min(parts, CAPACITY - 1))
        for (i in 0..count) {
            val t = i.toFloat() / count.toFloat()
            val x = x1 + (x2 - x1) * t.toDouble()
            val z = z1 + (z2 - z1) * t.toDouble()
            Vfx.X[i] = x - f.viewX
            Vfx.Z[i] = z - f.viewZ
            Vfx.Y[i] = height(hf, x, z) - f.viewY
            Vfx.W[i] = width.toFloat()
            Vfx.C[i] = ColorUtil.mulAlpha(ColorUtil.lerp(c1, c2, t), visibility())
        }
        Vfx.flatRibbon(tex, 0, count + 1)
    }

    @JvmStatic
    fun ribbon(f: FxFrame, hf: Terrain.HeightField, tex: Int, offset: Int, n: Int) {
        toRender(f, hf, offset, n)
        Vfx.flatRibbon(tex, offset, n)
    }

    @JvmStatic
    fun toRender(f: FxFrame, hf: Terrain.HeightField, offset: Int, n: Int) {
        for (i in offset until offset + n) {
            val x = Vfx.X[i]
            val z = Vfx.Z[i]
            Vfx.Y[i] = height(hf, x, z) - f.viewY
            if (!lastValid) {
                Vfx.C[i] = Vfx.C[i] and 0xFFFFFF
            }
            Vfx.X[i] = x - f.viewX
            Vfx.Z[i] = z - f.viewZ
        }
    }

    @JvmStatic
    fun ringPoints(f: FxFrame, hf: Terrain.HeightField, offset: Int, cx: Double, cz: Double, radius: Double, width: Double, segments: Int, color: ColorSetting?, staticColor: Int, alpha: Float, tShift: Float): Int {
        val steps = max(3, min(segments, CAPACITY - offset - 2))
        for (i in 0..steps) {
            val a = PI * 2 * i.toDouble() / steps.toDouble()
            val k = offset + i
            Vfx.X[k] = cx + cos(a) * radius
            Vfx.Z[k] = cz + sin(a) * radius
            Vfx.W[k] = width.toFloat()
            Vfx.C[k] = ColorUtil.mulAlpha(colorAt(color, staticColor, loop(i.toFloat() / steps.toFloat() + tShift)), alpha)
        }
        toRender(f, hf, offset, steps + 1)
        return steps + 1
    }

    @JvmStatic
    fun linePoints(f: FxFrame, hf: Terrain.HeightField, offset: Int, x1: Double, z1: Double, x2: Double, z2: Double, width: Double, c1: Int, c2: Int, parts: Int): Int {
        val count = max(1, min(parts, CAPACITY - offset - 2))
        for (i in 0..count) {
            val t = i.toFloat() / count.toFloat()
            val k = offset + i
            Vfx.X[k] = x1 + (x2 - x1) * t.toDouble()
            Vfx.Z[k] = z1 + (z2 - z1) * t.toDouble()
            Vfx.W[k] = width.toFloat()
            Vfx.C[k] = ColorUtil.lerp(c1, c2, t)
        }
        toRender(f, hf, offset, count + 1)
        return count + 1
    }

    @JvmStatic
    fun y(hf: Terrain.HeightField, x: Double, z: Double): Double = height(hf, x, z)

    @JvmStatic
    fun lastValid(): Boolean = lastValid
}
