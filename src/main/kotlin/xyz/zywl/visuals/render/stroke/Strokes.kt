/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.render.stroke

import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import xyz.zywl.visuals.render.Vfx

object Strokes {
    const val MAX_POINTS = 512

    @JvmField
    val X = DoubleArray(MAX_POINTS)

    @JvmField
    val Y = DoubleArray(MAX_POINTS)

    @JvmField
    val Z = DoubleArray(MAX_POINTS)

    @JvmField
    val A = FloatArray(MAX_POINTS)

    @JvmField
    val PC = IntArray(MAX_POINTS)

    @JvmField
    val NX = DoubleArray(MAX_POINTS)

    @JvmField
    val NY = DoubleArray(MAX_POINTS)

    @JvmField
    val NZ = DoubleArray(MAX_POINTS)

    private val PX = DoubleArray(MAX_POINTS)
    private val PY = DoubleArray(MAX_POINTS)
    private val PZ = DoubleArray(MAX_POINTS)
    private val PA = FloatArray(MAX_POINTS)
    private val PPC = IntArray(MAX_POINTS)
    private val PNX = DoubleArray(MAX_POINTS)
    private val PNY = DoubleArray(MAX_POINTS)
    private val PNZ = DoubleArray(MAX_POINTS)
    private val LEN = DoubleArray(MAX_POINTS)
    private val LX = DoubleArray(MAX_POINTS)
    private val LY = DoubleArray(MAX_POINTS)
    private val LZ = DoubleArray(MAX_POINTS)
    private val RX = DoubleArray(MAX_POINTS)
    private val RY = DoubleArray(MAX_POINTS)
    private val RZ = DoubleArray(MAX_POINTS)
    private val U = FloatArray(MAX_POINTS)
    private val COL = IntArray(MAX_POINTS)

    private fun texture(tool: Tool): Int = when (tool) {
        Tool.PENCIL -> StrokeTextures.PENCIL
        Tool.MARKER -> StrokeTextures.MARKER
        Tool.CHALK -> StrokeTextures.CHALK
        Tool.BRUSH -> StrokeTextures.BRUSH
    }

    @JvmStatic
    fun wobble(n: Int, amount: Double, seed: Int, nx: Double, ny: Double, nz: Double) {
        if (n < 2 || amount <= 0.0) {
            return
        }
        lengths(n)
        val total = LEN[n - 1]
        if (total < 1.0E-9) {
            return
        }
        shake(n, amount, seed, nx, ny, nz) { i -> LEN[i] / max(0.2, total) * 3.0 }
    }

    @JvmStatic
    fun wobbleAt(n: Int, amount: Double, seed: Int, nx: Double, ny: Double, nz: Double, at: DoubleArray) {
        if (n < 2 || amount <= 0.0) {
            return
        }
        shake(n, amount, seed, nx, ny, nz) { i -> at[i] * 0.65 }
    }

    private inline fun shake(n: Int, amount: Double, seed: Int, nx: Double, ny: Double, nz: Double, along: (Int) -> Double) {
        var prevSx = 0.0
        var prevSy = 0.0
        var prevSz = 0.0
        for (i in 0 until n) {
            val a = max(0, i - 1)
            val b = min(n - 1, i + 1)
            val ty = Y[b] - Y[a]
            val tz = Z[b] - Z[a]
            var sx = ty * nz - tz * ny
            val tx = X[b] - X[a]
            var sy = tz * nx - tx * nz
            var sz = tx * ny - ty * nx
            val l = sqrt(sx * sx + sy * sy + sz * sz)
            if (l < 1.0E-9) {
                sx = prevSx
                sy = prevSy
                sz = prevSz
            } else {
                sx /= l
                sy /= l
                sz /= l
            }
            prevSx = sx
            prevSy = sy
            prevSz = sz
            val s = along(i)
            val off = (noise(s + seed * 7.13) - 0.5) * 1.4 + (noise(s * 3.1 + seed * 3.7 + 11.0) - 0.5) * 0.6
            X[i] += sx * off * amount
            Y[i] += sy * off * amount
            Z[i] += sz * off * amount
        }
    }

    @JvmStatic
    fun draw(n: Int, s: Style) {
        if (n < 2 || s.alpha <= 0.003f || s.progress <= 0.0f || s.erase >= 1.0f || s.diffuse >= 1.0f) {
            return
        }
        StrokeTextures.ensureLoaded()
        val count = min(n, MAX_POINTS)
        lengths(count)
        val total = LEN[count - 1]
        if (total < 1.0E-6) {
            return
        }
        System.arraycopy(X, 0, PX, 0, count)
        System.arraycopy(Y, 0, PY, 0, count)
        System.arraycopy(Z, 0, PZ, 0, count)
        if (s.pointAlpha) {
            System.arraycopy(A, 0, PA, 0, count)
        }
        if (s.pointColor) {
            System.arraycopy(PC, 0, PPC, 0, count)
        }
        if (s.pointNormal) {
            System.arraycopy(NX, 0, PNX, 0, count)
            System.arraycopy(NY, 0, PNY, 0, count)
            System.arraycopy(NZ, 0, PNZ, 0, count)
        }
        val shown = total * min(1.0f, s.progress).toDouble()
        var last = count - 1
        if (s.progress < 1.0f) {
            var k = 1
            while (k < count - 1 && LEN[k] < shown) {
                k++
            }
            val seg = LEN[k] - LEN[k - 1]
            val f = if (seg < 1.0E-9) 1.0 else (shown - LEN[k - 1]) / seg
            PX[k] = PX[k - 1] + (PX[k] - PX[k - 1]) * f
            PY[k] = PY[k - 1] + (PY[k] - PY[k - 1]) * f
            PZ[k] = PZ[k - 1] + (PZ[k] - PZ[k - 1]) * f
            if (s.pointAlpha) {
                PA[k] = PA[k - 1] + (PA[k] - PA[k - 1]) * f.toFloat()
            }
            last = k
        }
        LEN[last] = min(LEN[last], shown)
        val d = s.diffuse
        if (d > 0.0f) {
            val spread = d * (1.0f - d * 0.35f)
            val glow = s.alpha * 0.62f * sin(PI * min(1.0f, d * 1.15f).toDouble()).toFloat() * (1.0f - d)
            ribbon(last, s, total, 1.0 + 2.4 * spread.toDouble(), glow, StrokeTextures.BRUSH_SOFT, true)
        }
        val crisp = if (d > 0.0f) (1.0f - d).toDouble().pow(1.6).toFloat() else 1.0f
        ribbon(last, s, total, 1.0 + 0.45 * d.toDouble(), s.alpha * crisp, texture(s.tool), false)
    }

    private fun ribbon(last: Int, s: Style, total: Double, grow: Double, alpha: Float, texture: Int, soft: Boolean) {
        if (alpha <= 0.003f) {
            return
        }
        val cam = Vfx.camera()
        val brush = s.tool == Tool.BRUSH || soft
        var eMin = Double.MAX_VALUE
        var eMax = -Double.MAX_VALUE
        if (s.erase > 0.0f) {
            for (i in 0..last) {
                val p = PX[i] * s.eraseX + PY[i] * s.eraseY + PZ[i] * s.eraseZ
                eMin = min(eMin, p)
                eMax = max(eMax, p)
            }
        }
        val a0 = s.color ushr 24
        val dryPow = 2.0.pow((0.5 - max(0.0f, min(1.0f, s.dryness)).toDouble()) * 2.0)
        val lr = ((s.color shr 16) and 0xFF).toFloat() * s.light
        val lg = ((s.color shr 8) and 0xFF).toFloat() * s.light
        val lb = (s.color and 0xFF).toFloat() * s.light
        val rgb = (min(255, Math.round(lr)) shl 16) or (min(255, Math.round(lg)) shl 8) or min(255, Math.round(lb))
        var lastSx = 0.0
        var lastSy = 0.0
        var lastSz = 0.0
        for (i in 0..last) {
            val at = LEN[i] / total
            var press = (0.55 + 0.45 * smooth(0.0, 0.05, at)) *
                (1.0 + 0.28 * s.heavyStart.toDouble() * exp(-((at - 0.06) / 0.06) * ((at - 0.06) / 0.06))) *
                (1.0 - s.thinEnd.toDouble() * smooth(0.35, 1.0, at))
            if (!brush) {
                press = 0.75 + 0.25 * smooth(0.0, 0.04, at) * (1.0 - smooth(0.96, 1.0, at))
            }
            val hw = s.width * 0.5 * grow * max(0.05, press)
            val ia = min(last, i + 1)
            val ib = max(0, i - 1)
            val tx = PX[ia] - PX[ib]
            val ty = PY[ia] - PY[ib]
            val tz = PZ[ia] - PZ[ib]
            val nx: Double
            val ny: Double
            val nz: Double
            if (s.flat && s.pointNormal) {
                nx = PNX[i]
                ny = PNY[i]
                nz = PNZ[i]
            } else if (s.flat) {
                nx = s.normalX
                ny = s.normalY
                nz = s.normalZ
            } else {
                nx = cam.posX - PX[i]
                ny = cam.posY - PY[i]
                nz = cam.posZ - PZ[i]
            }
            var sx = ty * nz - tz * ny
            var sy = tz * nx - tx * nz
            var sz = tx * ny - ty * nx
            val l = sqrt(sx * sx + sy * sy + sz * sz)
            if (l < 1.0E-9) {
                sx = lastSx
                sy = lastSy
                sz = lastSz
            } else {
                sx /= l
                sy /= l
                sz /= l
                if (i > 0 && sx * lastSx + sy * lastSy + sz * lastSz < 0.0) {
                    sx = -sx
                    sy = -sy
                    sz = -sz
                }
            }
            lastSx = sx
            lastSy = sy
            lastSz = sz
            LX[i] = PX[i] - sx * hw
            LY[i] = PY[i] - sy * hw
            LZ[i] = PZ[i] - sz * hw
            RX[i] = PX[i] + sx * hw
            RY[i] = PY[i] + sy * hw
            RZ[i] = PZ[i] + sz * hw
            U[i] = if (brush) at.pow(dryPow).toFloat() else (LEN[i] / max(0.05, s.tile)).toFloat()
            var k = alpha
            if (brush) {
                k *= (1.0 - (0.15 + 0.3 * s.dryness.toDouble()) * smooth(0.6, 1.0, at)).toFloat()
            }
            if (i == last && s.progress < 1.0f) {
                k *= 0.6f
            }
            if (s.pointAlpha) {
                k *= PA[i]
            }
            if (s.erase > 0.0f && eMax > eMin) {
                val f = (PX[i] * s.eraseX + PY[i] * s.eraseY + PZ[i] * s.eraseZ - eMin) / (eMax - eMin)
                k *= smooth(s.erase.toDouble() - 0.06, s.erase.toDouble() + 0.06, f).toFloat()
            }
            val shade = max(0.0f, min(1.0f, k))
            COL[i] = if (s.pointColor) {
                val pc = PPC[i]
                val pr = min(255, Math.round(((pc shr 16) and 0xFF).toFloat() * s.light))
                val pg = min(255, Math.round(((pc shr 8) and 0xFF).toFloat() * s.light))
                val pb = min(255, Math.round((pc and 0xFF).toFloat() * s.light))
                val pa = (pc ushr 24) * a0 / 255
                (min(255, Math.round(pa.toFloat() * shade)) shl 24) or (pr shl 16) or (pg shl 8) or pb
            } else {
                (min(255, Math.round(a0.toFloat() * shade)) shl 24) or rgb
            }
        }
        for (i in 0 until last) {
            Vfx.quadUV(
                texture,
                LX[i], LY[i], LZ[i], U[i].toDouble(), 0.0, COL[i],
                RX[i], RY[i], RZ[i], U[i].toDouble(), 1.0, COL[i],
                RX[i + 1], RY[i + 1], RZ[i + 1], U[i + 1].toDouble(), 1.0, COL[i + 1],
                LX[i + 1], LY[i + 1], LZ[i + 1], U[i + 1].toDouble(), 0.0, COL[i + 1],
            )
        }
    }

    private fun lengths(n: Int) {
        LEN[0] = 0.0
        for (i in 1 until n) {
            val dx = X[i] - X[i - 1]
            val dy = Y[i] - Y[i - 1]
            val dz = Z[i] - Z[i - 1]
            LEN[i] = LEN[i - 1] + sqrt(dx * dx + dy * dy + dz * dz)
        }
    }

    private fun noise(x: Double): Double {
        val fl = floor(x)
        val i = fl.toInt()
        var f = x - fl
        f = f * f * (3.0 - 2.0 * f)
        return hash(i) + (hash(i + 1) - hash(i)) * f
    }

    private fun hash(i: Int): Double {
        var h = (i * 668265261) xor 0x165667B1
        h = h xor (h ushr 15)
        h *= -2048144789
        h = h xor (h ushr 13)
        return ((h ushr 8) and 0xFFFFFF).toDouble() / 1.6777216E7
    }

    private fun smooth(e0: Double, e1: Double, x: Double): Double {
        var t = (x - e0) / (e1 - e0)
        t = if (t < 0.0) 0.0 else if (t > 1.0) 1.0 else t
        return t * t * (3.0 - 2.0 * t)
    }

    enum class Tool {
        BRUSH,
        PENCIL,
        MARKER,
        CHALK,
    }

    class Style {
        @JvmField
        var tool = Tool.BRUSH

        @JvmField
        var color = 0xFF141414.toInt()

        @JvmField
        var width = 0.18

        @JvmField
        var alpha = 1.0f

        @JvmField
        var progress = 1.0f

        @JvmField
        var heavyStart = 1.0f

        @JvmField
        var thinEnd = 0.55f

        @JvmField
        var dryness = 0.5f

        @JvmField
        var diffuse = 0.0f

        @JvmField
        var erase = 0.0f

        @JvmField
        var eraseX = 1.0

        @JvmField
        var eraseY = 0.0

        @JvmField
        var eraseZ = 0.0

        @JvmField
        var flat = false

        @JvmField
        var normalX = 0.0

        @JvmField
        var normalY = 1.0

        @JvmField
        var normalZ = 0.0

        @JvmField
        var tile = 0.5

        @JvmField
        var light = 1.0f

        @JvmField
        var pointAlpha = false

        @JvmField
        var pointColor = false

        @JvmField
        var pointNormal = false

        fun reset(): Style {
            progress = 1.0f
            diffuse = 0.0f
            erase = 0.0f
            flat = false
            alpha = 1.0f
            light = 1.0f
            pointAlpha = false
            pointColor = false
            pointNormal = false
            return this
        }
    }
}
