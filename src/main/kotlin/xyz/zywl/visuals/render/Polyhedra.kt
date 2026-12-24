/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.render

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

object Polyhedra {
    private const val LX = 0.36
    private const val LY = 0.86
    private const val LZ = 0.36
    private val VERTS = arrayOfNulls<FloatArray>(3)
    private val EDGES = arrayOfNulls<IntArray>(3)
    private val FACES = arrayOfNulls<IntArray>(3)
    private val PX = DoubleArray(12)
    private val PY = DoubleArray(12)
    private val PZ = DoubleArray(12)

    init {
        val k = 1.0f / sqrt(3.0).toFloat()
        val cube = FloatArray(24)
        for (i in 0 until 8) {
            cube[i * 3] = (if ((i and 1) == 0) -1 else 1).toFloat() * k
            cube[i * 3 + 1] = (if ((i and 2) == 0) -1 else 1).toFloat() * k
            cube[i * 3 + 2] = (if ((i and 4) == 0) -1 else 1).toFloat() * k
        }
        VERTS[0] = cube
        EDGES[0] = intArrayOf(0, 1, 2, 3, 4, 5, 6, 7, 0, 2, 1, 3, 4, 6, 5, 7, 0, 4, 1, 5, 2, 6, 3, 7)
        FACES[0] = intArrayOf(0, 2, 6, 0, 6, 4, 1, 5, 7, 1, 7, 3, 0, 4, 5, 0, 5, 1, 2, 3, 7, 2, 7, 6, 0, 1, 3, 0, 3, 2, 4, 6, 7, 4, 7, 5)
        VERTS[1] = floatArrayOf(1.0f, 0.0f, 0.0f, -1.0f, 0.0f, 0.0f, 0.0f, 1.0f, 0.0f, 0.0f, -1.0f, 0.0f, 0.0f, 0.0f, 1.0f, 0.0f, 0.0f, -1.0f)
        EDGES[1] = intArrayOf(0, 2, 0, 3, 0, 4, 0, 5, 1, 2, 1, 3, 1, 4, 1, 5, 2, 4, 4, 3, 3, 5, 5, 2)
        FACES[1] = intArrayOf(0, 2, 4, 0, 4, 3, 0, 3, 5, 0, 5, 2, 1, 4, 2, 1, 3, 4, 1, 5, 3, 1, 2, 5)
        val p = (1.0f + sqrt(5.0).toFloat()) / 2.0f
        val n = 1.0f / sqrt((1.0f + p * p).toDouble()).toFloat()
        val ico = floatArrayOf(
            -1.0f, p, 0.0f, 1.0f, p, 0.0f, -1.0f, -p, 0.0f, 1.0f, -p, 0.0f,
            0.0f, -1.0f, p, 0.0f, 1.0f, p, 0.0f, -1.0f, -p, 0.0f, 1.0f, -p,
            p, 0.0f, -1.0f, p, 0.0f, 1.0f, -p, 0.0f, -1.0f, -p, 0.0f, 1.0f,
        )
        for (i in ico.indices) {
            ico[i] *= n
        }
        VERTS[2] = ico
        val ifaces = intArrayOf(
            0, 11, 5, 0, 5, 1, 0, 1, 7, 0, 7, 10, 0, 10, 11, 1, 5, 9, 5, 11, 4, 11, 10, 2, 10, 7, 6, 7, 1, 8,
            3, 9, 4, 3, 4, 2, 3, 2, 6, 3, 6, 8, 3, 8, 9, 4, 9, 5, 2, 4, 11, 6, 2, 10, 8, 6, 7, 9, 8, 1,
        )
        FACES[2] = ifaces
        EDGES[2] = edgesOf(ifaces)
    }

    private fun edgesOf(faces: IntArray): IntArray {
        val out = IntArray(faces.size * 2)
        var count = 0
        for (f in faces.indices step 3) {
            for (e in 0 until 3) {
                val a = faces[f + e]
                val b = faces[f + (e + 1) % 3]
                val lo = min(a, b)
                val hi = max(a, b)
                var known = false
                for (i in 0 until count step 2) {
                    if (out[i] == lo && out[i + 1] == hi) {
                        known = true
                        break
                    }
                }
                if (known) {
                    continue
                }
                out[count++] = lo
                out[count++] = hi
            }
        }
        return out.copyOf(count)
    }

    private fun place(s: Shape, cx: Double, cy: Double, cz: Double, radius: Double): Int {
        val v = VERTS[s.ordinal]!!
        val count = v.size / 3
        for (i in 0 until count) {
            val x = v[i * 3].toDouble()
            val y = v[i * 3 + 1].toDouble()
            val z = v[i * 3 + 2].toDouble()
            PX[i] = cx + MiniMesh.rx(x, y, z) * radius
            PY[i] = cy + MiniMesh.ry(x, y, z) * radius
            PZ[i] = cz + MiniMesh.rz(x, y, z) * radius
        }
        return count
    }

    @JvmStatic
    fun faces(s: Shape, cx: Double, cy: Double, cz: Double, radius: Double, color: Int, alpha: Float) {
        if (alpha <= 0.003f || radius <= 0.0) {
            return
        }
        place(s, cx, cy, cz, radius)
        val f = FACES[s.ordinal]!!
        for (i in f.indices step 3) {
            val a = f[i]
            val b = f[i + 1]
            val c = f[i + 2]
            val ux = PX[b] - PX[a]
            val uy = PY[b] - PY[a]
            val uz = PZ[b] - PZ[a]
            val vx = PX[c] - PX[a]
            val vy = PY[c] - PY[a]
            val vz = PZ[c] - PZ[a]
            val nx = uy * vz - uz * vy
            val ny = uz * vx - ux * vz
            val nz = ux * vy - uy * vx
            val len = sqrt(nx * nx + ny * ny + nz * nz)
            val lit = if (len < 1.0E-12) 0.5 else abs(nx * LX + ny * LY + nz * LZ) / len
            val shaded = ColorUtil.mulAlpha(ColorUtil.shade(color, (0.6 + 0.5 * lit).toFloat()), alpha)
            Vfx.triangle(PX[a], PY[a], PZ[a], PX[b], PY[b], PZ[b], PX[c], PY[c], PZ[c], shaded, shaded, shaded)
        }
    }

    @JvmStatic
    fun edges(s: Shape, cx: Double, cy: Double, cz: Double, radius: Double, texture: Int, width: Double, color: Int, alpha: Float) {
        if (alpha <= 0.003f || radius <= 0.0) {
            return
        }
        place(s, cx, cy, cz, radius)
        val cam = Vfx.camera()
        var vx = cx - cam.posX
        var vy = cy - cam.posY
        var vz = cz - cam.posZ
        val vl = sqrt(vx * vx + vy * vy + vz * vz)
        if (vl > 1.0E-9) {
            vx /= vl
            vy /= vl
            vz /= vl
        }
        val e = EDGES[s.ordinal]!!
        for (i in e.indices step 2) {
            val a = e[i]
            val b = e[i + 1]
            val mx = (PX[a] + PX[b]) * 0.5 - cx
            val my = (PY[a] + PY[b]) * 0.5 - cy
            val mz = (PZ[a] + PZ[b]) * 0.5 - cz
            val depth = (mx * vx + my * vy + mz * vz) / radius
            val k = if (depth > 0.0) (1.0 - 0.5 * min(1.0, depth * 1.4)).toFloat() else 1.0f
            val c = ColorUtil.mulAlpha(color, alpha * k)
            Vfx.line(texture, PX[a], PY[a], PZ[a], PX[b], PY[b], PZ[b], width, c, c)
        }
    }

    @JvmStatic
    fun placedX(i: Int): Double = PX[i]

    @JvmStatic
    fun placedY(i: Int): Double = PY[i]

    @JvmStatic
    fun placedZ(i: Int): Double = PZ[i]

    @JvmStatic
    fun vertexCount(s: Shape): Int = VERTS[s.ordinal]!!.size / 3

    enum class Shape {
        CUBE,
        OCTAHEDRON,
        ICOSAHEDRON,
    }
}
