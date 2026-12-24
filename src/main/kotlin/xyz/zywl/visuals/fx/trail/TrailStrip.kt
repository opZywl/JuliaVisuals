/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.fx.trail

import xyz.zywl.visuals.render.Vfx
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

object TrailStrip {
    const val FACING = 0
    const val FLAT = 1
    const val UPRIGHT = 2
    private const val CAPACITY = 1024
    private val SX = DoubleArray(CAPACITY)
    private val SY = DoubleArray(CAPACITY)
    private val SZ = DoubleArray(CAPACITY)

    @JvmStatic
    fun sides(from: Int, to: Int, mode: Int, cx: Double, cy: Double, cz: Double, twist: Float, along: FloatArray?, alongFrom: Int) {
        if (to - from < 2) {
            return
        }
        var lastX = 0.0
        var lastY = 1.0
        var lastZ = 0.0
        var have = false
        for (i in from until to) {
            val prev = max(from, i - 1)
            val next = min(to - 1, i + 1)
            var tx = Vfx.X[next] - Vfx.X[prev]
            var ty = Vfx.Y[next] - Vfx.Y[prev]
            var tz = Vfx.Z[next] - Vfx.Z[prev]
            val tl = sqrt(tx * tx + ty * ty + tz * tz)
            if (tl > 1.0E-9) {
                tx /= tl
                ty /= tl
                tz /= tl
            } else {
                tx = 0.0
                ty = 0.0
                tz = 1.0
            }
            var sx: Double
            var sy: Double
            var sz: Double
            when (mode) {
                UPRIGHT -> {
                    sx = 0.0
                    sy = 1.0
                    sz = 0.0
                }
                FLAT -> {
                    sx = -tz
                    sy = 0.0
                    sz = tx
                }
                else -> {
                    val vx = cx - Vfx.X[i]
                    val vy = cy - Vfx.Y[i]
                    val vz = cz - Vfx.Z[i]
                    sx = ty * vz - tz * vy
                    sy = tz * vx - tx * vz
                    sz = tx * vy - ty * vx
                }
            }
            val sl = sqrt(sx * sx + sy * sy + sz * sz)
            if (sl < 1.0E-6) {
                if (have) {
                    sx = lastX
                    sy = lastY
                    sz = lastZ
                } else {
                    sx = 1.0
                    sy = 0.0
                    sz = 0.0
                }
            } else {
                sx /= sl
                sy /= sl
                sz /= sl
                if (have && sx * lastX + sy * lastY + sz * lastZ < 0.0) {
                    sx = -sx
                    sy = -sy
                    sz = -sz
                }
            }
            if (mode != FACING && twist != 0f && along != null) {
                val a = (along[alongFrom + (i - from)] * twist).toDouble() * PI * 2.0
                val cos = cos(a)
                val sin = sin(a)
                val kx = ty * sz - tz * sy
                val ky = tz * sx - tx * sz
                val kz = tx * sy - ty * sx
                sx = sx * cos + kx * sin
                sy = sy * cos + ky * sin
                sz = sz * cos + kz * sin
            }
            SX[i] = sx
            SY[i] = sy
            SZ[i] = sz
            lastX = sx
            lastY = sy
            lastZ = sz
            have = true
        }
        if (mode == FACING) {
            var px = SX[from]
            var py = SY[from]
            var pz = SZ[from]
            for (i in from + 1 until to - 1) {
                val nx = (px + SX[i] * 2.0 + SX[i + 1]) * 0.25
                val ny = (py + SY[i] * 2.0 + SY[i + 1]) * 0.25
                val nz = (pz + SZ[i] * 2.0 + SZ[i + 1]) * 0.25
                px = SX[i]
                py = SY[i]
                pz = SZ[i]
                val l = sqrt(nx * nx + ny * ny + nz * nz)
                if (l > 1.0E-6) {
                    SX[i] = nx / l
                    SY[i] = ny / l
                    SZ[i] = nz / l
                }
            }
        }
    }

    @JvmStatic
    fun draw(texture: Int, from: Int, to: Int, widthScale: Float, offset: Double, alpha: Float) {
        if (to - from < 2 || alpha <= 0f) {
            return
        }
        var pLx = 0.0
        var pLy = 0.0
        var pLz = 0.0
        var pRx = 0.0
        var pRy = 0.0
        var pRz = 0.0
        var pC = 0
        val span = (to - from).toDouble()
        for (i in from until to) {
            val hw = (Vfx.W[i] * widthScale).toDouble() * 0.5
            val o = Vfx.W[i].toDouble() * offset
            val cx = Vfx.X[i] + SX[i] * o
            val cy = Vfx.Y[i] + SY[i] * o
            val cz = Vfx.Z[i] + SZ[i] * o
            val lx = cx - SX[i] * hw
            val ly = cy - SY[i] * hw
            val lz = cz - SZ[i] * hw
            val rx = cx + SX[i] * hw
            val ry = cy + SY[i] * hw
            val rz = cz + SZ[i] * hw
            val c = if (alpha >= 0.999f) Vfx.C[i] else scaleAlpha(Vfx.C[i], alpha)
            if (i > from && ((pC or c) ushr 24) != 0) {
                val u0 = (i - 1 - from).toDouble() / span
                val u1 = (i - from).toDouble() / span
                Vfx.quadUV(texture, pLx, pLy, pLz, u0, 0.0, pC, pRx, pRy, pRz, u0, 1.0, pC, rx, ry, rz, u1, 1.0, c, lx, ly, lz, u1, 0.0, c)
            }
            pLx = lx
            pLy = ly
            pLz = lz
            pRx = rx
            pRy = ry
            pRz = rz
            pC = c
        }
    }

    @JvmStatic
    fun drawAlong(texture: Int, from: Int, to: Int, widthScale: Float, offset: Double, alpha: Float, u: FloatArray) {
        if (to - from < 2 || alpha <= 0f) {
            return
        }
        var pLx = 0.0
        var pLy = 0.0
        var pLz = 0.0
        var pRx = 0.0
        var pRy = 0.0
        var pRz = 0.0
        var pC = 0
        var pU = 0.0
        for (i in from until to) {
            val hw = (Vfx.W[i] * widthScale).toDouble() * 0.5
            val o = Vfx.W[i].toDouble() * offset
            val cx = Vfx.X[i] + SX[i] * o
            val cy = Vfx.Y[i] + SY[i] * o
            val cz = Vfx.Z[i] + SZ[i] * o
            val lx = cx - SX[i] * hw
            val ly = cy - SY[i] * hw
            val lz = cz - SZ[i] * hw
            val rx = cx + SX[i] * hw
            val ry = cy + SY[i] * hw
            val rz = cz + SZ[i] * hw
            val c = if (alpha >= 0.999f) Vfx.C[i] else scaleAlpha(Vfx.C[i], alpha)
            val uu = u[i - from].toDouble()
            if (i > from && ((pC or c) ushr 24) != 0) {
                Vfx.quadUV(texture, pLx, pLy, pLz, pU, 0.0, pC, pRx, pRy, pRz, pU, 1.0, pC, rx, ry, rz, uu, 1.0, c, lx, ly, lz, uu, 0.0, c)
            }
            pLx = lx
            pLy = ly
            pLz = lz
            pRx = rx
            pRy = ry
            pRz = rz
            pC = c
            pU = uu
        }
    }

    private fun scaleAlpha(c: Int, a: Float): Int {
        val al = Math.round((c ushr 24).toFloat() * max(0f, min(1f, a)))
        return (al shl 24) or (c and 0xFFFFFF)
    }
}
