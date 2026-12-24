/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.render

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

object MiniMesh {
    private const val LX = 0.36
    private const val LY = 0.86
    private const val LZ = 0.36
    private const val CORNER_NORMAL = 0.57735
    private var m00 = 0.0
    private var m01 = 0.0
    private var m02 = 0.0
    private var m10 = 0.0
    private var m11 = 0.0
    private var m12 = 0.0
    private var m20 = 0.0
    private var m21 = 0.0
    private var m22 = 0.0
    private val CX = DoubleArray(8)
    private val CY = DoubleArray(8)
    private val CZ = DoubleArray(8)
    private val NX = DoubleArray(8)
    private val NY = DoubleArray(8)
    private val NZ = DoubleArray(8)
    private val FACES = arrayOf(
        intArrayOf(0, 2, 6, 4),
        intArrayOf(1, 5, 7, 3),
        intArrayOf(0, 4, 5, 1),
        intArrayOf(2, 3, 7, 6),
        intArrayOf(0, 1, 3, 2),
        intArrayOf(4, 6, 7, 5),
    )
    private val EDGES = arrayOf(
        intArrayOf(0, 1, 2, 4),
        intArrayOf(2, 3, 3, 4),
        intArrayOf(4, 5, 2, 5),
        intArrayOf(6, 7, 3, 5),
        intArrayOf(0, 2, 0, 4),
        intArrayOf(1, 3, 1, 4),
        intArrayOf(4, 6, 0, 5),
        intArrayOf(5, 7, 1, 5),
        intArrayOf(0, 4, 0, 2),
        intArrayOf(1, 5, 1, 2),
        intArrayOf(2, 6, 0, 3),
        intArrayOf(3, 7, 1, 3),
    )
    private val VISIBLE = BooleanArray(6)
    private val TX = DoubleArray(3)
    private val TY = DoubleArray(3)
    private val TZ = DoubleArray(3)
    private var tnx = 0.0
    private var tny = 0.0
    private var tnz = 0.0

    @JvmStatic
    fun rotation(ax: Double, ay: Double, az: Double, angle: Double) {
        val len = sqrt(ax * ax + ay * ay + az * az)
        val x: Double
        val y: Double
        val z: Double
        if (len < 1.0E-9) {
            x = 0.0
            y = 1.0
            z = 0.0
        } else {
            x = ax / len
            y = ay / len
            z = az / len
        }
        val c = cos(angle)
        val s = sin(angle)
        val t = 1.0 - c
        m00 = t * x * x + c
        m01 = t * x * y - s * z
        m02 = t * x * z + s * y
        m10 = t * x * y + s * z
        m11 = t * y * y + c
        m12 = t * y * z - s * x
        m20 = t * x * z - s * y
        m21 = t * y * z + s * x
        m22 = t * z * z + c
    }

    @JvmStatic
    fun rx(x: Double, y: Double, z: Double): Double = m00 * x + m01 * y + m02 * z

    @JvmStatic
    fun ry(x: Double, y: Double, z: Double): Double = m10 * x + m11 * y + m12 * z

    @JvmStatic
    fun rz(x: Double, y: Double, z: Double): Double = m20 * x + m21 * y + m22 * z

    private fun buildCube(cx: Double, cy: Double, cz: Double, half: Double) {
        for (i in 0 until 8) {
            val lx = if ((i and 1) == 0) -1.0 else 1.0
            val ly = if ((i and 2) == 0) -1.0 else 1.0
            val lz = if ((i and 4) == 0) -1.0 else 1.0
            val wx = rx(lx, ly, lz)
            val wy = ry(lx, ly, lz)
            val wz = rz(lx, ly, lz)
            CX[i] = cx + wx * half
            CY[i] = cy + wy * half
            CZ[i] = cz + wz * half
            NX[i] = wx * CORNER_NORMAL
            NY[i] = wy * CORNER_NORMAL
            NZ[i] = wz * CORNER_NORMAL
        }
        val cam = Vfx.camera()
        for (f in 0 until 6) {
            val axis = f shr 1
            val sign = if ((f and 1) == 0) -1.0 else 1.0
            val nx = when (axis) {
                0 -> rx(sign, 0.0, 0.0)
                1 -> rx(0.0, sign, 0.0)
                else -> rx(0.0, 0.0, sign)
            }
            val ny = when (axis) {
                0 -> ry(sign, 0.0, 0.0)
                1 -> ry(0.0, sign, 0.0)
                else -> ry(0.0, 0.0, sign)
            }
            val nz = when (axis) {
                0 -> rz(sign, 0.0, 0.0)
                1 -> rz(0.0, sign, 0.0)
                else -> rz(0.0, 0.0, sign)
            }
            val fx = cx + nx * half - cam.posX
            val fy = cy + ny * half - cam.posY
            val fz = cz + nz * half - cam.posZ
            VISIBLE[f] = nx * fx + ny * fy + nz * fz < 0.0
        }
    }

    private fun shadeCorner(color: Int, i: Int, alpha: Float): Int {
        val diffuse = NX[i] * LX + NY[i] * LY + NZ[i] * LZ
        val light = (0.52 + 0.48 * max(0.0, diffuse) + 0.12 * min(0.0, diffuse)).toFloat()
        return ColorUtil.mulAlpha(ColorUtil.shade(color, min(1.1f, light)), alpha)
    }

    @JvmStatic
    fun cubeFaces(cx: Double, cy: Double, cz: Double, half: Double, color: Int, alpha: Float) {
        if (alpha <= 0.003f || half <= 0.0) {
            return
        }
        buildCube(cx, cy, cz, half)
        for (f in 0 until 6) {
            if (!VISIBLE[f]) {
                continue
            }
            val q = FACES[f]
            Vfx.quad(
                CX[q[0]], CY[q[0]], CZ[q[0]],
                CX[q[1]], CY[q[1]], CZ[q[1]],
                CX[q[2]], CY[q[2]], CZ[q[2]],
                CX[q[3]], CY[q[3]], CZ[q[3]],
                shadeCorner(color, q[0], alpha),
                shadeCorner(color, q[1], alpha),
                shadeCorner(color, q[2], alpha),
                shadeCorner(color, q[3], alpha),
            )
        }
    }

    @JvmStatic
    fun cubeEdges(cx: Double, cy: Double, cz: Double, half: Double, color: Int, alpha: Float, width: Double) {
        if (alpha <= 0.003f || half <= 0.0) {
            return
        }
        buildCube(cx, cy, cz, half)
        for (e in EDGES) {
            val front = (if (VISIBLE[e[2]]) 1 else 0) + (if (VISIBLE[e[3]]) 1 else 0)
            val k = if (front == 1) 1.0f else if (front == 2) 0.55f else 0.18f
            val c = ColorUtil.mulAlpha(color, alpha * k)
            Vfx.line(Textures.LINE_CORE, CX[e[0]], CY[e[0]], CZ[e[0]], CX[e[1]], CY[e[1]], CZ[e[1]], width, c, c)
        }
    }

    @JvmStatic
    fun placeShard(
        cx: Double, cy: Double, cz: Double,
        local: FloatArray, offset: Int,
        rX: Double, rY: Double, rZ: Double,
        uX: Double, uY: Double, uZ: Double,
        scale: Double,
    ) {
        for (k in 0 until 3) {
            val lx = local[offset + k * 2].toDouble() * scale
            val ly = local[offset + k * 2 + 1].toDouble() * scale
            val px = rX * lx + uX * ly
            val py = rY * lx + uY * ly
            val pz = rZ * lx + uZ * ly
            TX[k] = cx + rx(px, py, pz)
            TY[k] = cy + ry(px, py, pz)
            TZ[k] = cz + rz(px, py, pz)
        }
        val ax = TX[1] - TX[0]
        val ay = TY[1] - TY[0]
        val az = TZ[1] - TZ[0]
        val bx = TX[2] - TX[0]
        val by = TY[2] - TY[0]
        val bz = TZ[2] - TZ[0]
        tnx = ay * bz - az * by
        tny = az * bx - ax * bz
        tnz = ax * by - ay * bx
        val len = sqrt(tnx * tnx + tny * tny + tnz * tnz)
        if (len > 1.0E-12) {
            tnx /= len
            tny /= len
            tnz /= len
        }
    }

    @JvmStatic
    fun shardGlint(): Float {
        val cam = Vfx.camera()
        val vx = cam.posX - (TX[0] + TX[1] + TX[2]) / 3.0
        val vy = cam.posY - (TY[0] + TY[1] + TY[2]) / 3.0
        val vz = cam.posZ - (TZ[0] + TZ[1] + TZ[2]) / 3.0
        val vl = sqrt(vx * vx + vy * vy + vz * vz)
        if (vl < 1.0E-9) {
            return 0.0f
        }
        val hx = LX + vx / vl
        val hy = LY + vy / vl
        val hz = LZ + vz / vl
        val hl = sqrt(hx * hx + hy * hy + hz * hz)
        val d = abs((tnx * hx + tny * hy + tnz * hz) / hl)
        return d.pow(24.0).toFloat()
    }

    @JvmStatic
    fun shardFace(color: Int, alpha: Float) {
        if (alpha <= 0.003f) {
            return
        }
        val light = (0.6 + 0.4 * abs(tnx * LX + tny * LY + tnz * LZ)).toFloat()
        val c = ColorUtil.mulAlpha(ColorUtil.shade(color, light), alpha)
        val c2 = ColorUtil.mulAlpha(ColorUtil.brighten(ColorUtil.shade(color, light), 0.35f), alpha)
        Vfx.triangle(TX[0], TY[0], TZ[0], TX[1], TY[1], TZ[1], TX[2], TY[2], TZ[2], c2, c, c)
    }

    @JvmStatic
    fun shardEdges(color: Int, alpha: Float, width: Double) {
        if (alpha <= 0.003f) {
            return
        }
        val c = ColorUtil.mulAlpha(color, alpha)
        for (k in 0 until 3) {
            val n = (k + 1) % 3
            Vfx.line(Textures.LINE_CORE, TX[k], TY[k], TZ[k], TX[n], TY[n], TZ[n], width, c, c)
        }
    }

    @JvmStatic
    fun shardCenterX(): Double = (TX[0] + TX[1] + TX[2]) / 3.0

    @JvmStatic
    fun shardCenterY(): Double = (TY[0] + TY[1] + TY[2]) / 3.0

    @JvmStatic
    fun shardCenterZ(): Double = (TZ[0] + TZ[1] + TZ[2]) / 3.0
}
