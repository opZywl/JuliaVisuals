/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.weapons

import java.nio.FloatBuffer
import org.lwjgl.BufferUtils

internal class Mat4 {
    @JvmField
    val m = FloatArray(16)

    init {
        identity()
    }

    fun identity(): Mat4 {
        for (i in 0 until 16) {
            m[i] = if (i % 5 == 0) 1.0f else 0.0f
        }
        return this
    }

    fun set(o: Mat4): Mat4 {
        System.arraycopy(o.m, 0, m, 0, 16)
        return this
    }

    fun mul(o: Mat4): Mat4 {
        return mul(o.m)
    }

    fun mul(b: FloatArray): Mat4 {
        val a = m
        for (c in 0 until 4) {
            for (r in 0 until 4) {
                T[c * 4 + r] = a[r] * b[c * 4] + a[4 + r] * b[c * 4 + 1] + a[8 + r] * b[c * 4 + 2] + a[12 + r] * b[c * 4 + 3]
            }
        }
        System.arraycopy(T, 0, m, 0, 16)
        return this
    }

    fun premul(o: Mat4): Mat4 {
        val a = o.m
        val b = m
        for (c in 0 until 4) {
            for (r in 0 until 4) {
                T[c * 4 + r] = a[r] * b[c * 4] + a[4 + r] * b[c * 4 + 1] + a[8 + r] * b[c * 4 + 2] + a[12 + r] * b[c * 4 + 3]
            }
        }
        System.arraycopy(T, 0, m, 0, 16)
        return this
    }

    fun translate(x: Float, y: Float, z: Float): Mat4 {
        m[12] = m[12] + (m[0] * x + m[4] * y + m[8] * z)
        m[13] = m[13] + (m[1] * x + m[5] * y + m[9] * z)
        m[14] = m[14] + (m[2] * x + m[6] * y + m[10] * z)
        m[15] = m[15] + (m[3] * x + m[7] * y + m[11] * z)
        return this
    }

    fun scale(x: Float, y: Float, z: Float): Mat4 {
        for (r in 0 until 4) {
            m[r] *= x
            m[4 + r] *= y
            m[8 + r] *= z
        }
        return this
    }

    fun rotate(deg: Float, ax: Float, ay: Float, az: Float): Mat4 {
        if (deg == 0.0f) {
            return this
        }
        val a = Math.toRadians(deg.toDouble()).toFloat()
        val c = Math.cos(a.toDouble()).toFloat()
        val s = Math.sin(a.toDouble()).toFloat()
        val t = 1.0f - c
        val l = Math.sqrt((ax * ax + ay * ay + az * az).toDouble()).toFloat()
        if (l < 1.0E-9f) {
            return this
        }
        val r = R
        val nx = ax / l
        val ny = ay / l
        val nz = az / l
        r[0] = t * nx * nx + c
        r[1] = t * nx * ny + s * nz
        r[2] = t * nx * nz - s * ny
        r[3] = 0.0f
        r[4] = t * nx * ny - s * nz
        r[5] = t * ny * ny + c
        r[6] = t * ny * nz + s * nx
        r[7] = 0.0f
        r[8] = t * nx * nz + s * ny
        r[9] = t * ny * nz - s * nx
        r[10] = t * nz * nz + c
        r[11] = 0.0f
        r[14] = 0.0f
        r[13] = 0.0f
        r[12] = 0.0f
        r[15] = 1.0f
        return mul(r)
    }

    fun rotate(q: FloatArray): Mat4 {
        val x = q[0]
        val y = q[1]
        val z = q[2]
        val w = q[3]
        val r = R
        r[0] = 1.0f - 2.0f * (y * y + z * z)
        r[1] = 2.0f * (x * y + w * z)
        r[2] = 2.0f * (x * z - w * y)
        r[3] = 0.0f
        r[4] = 2.0f * (x * y - w * z)
        r[5] = 1.0f - 2.0f * (x * x + z * z)
        r[6] = 2.0f * (y * z + w * x)
        r[7] = 0.0f
        r[8] = 2.0f * (x * z + w * y)
        r[9] = 2.0f * (y * z - w * x)
        r[10] = 1.0f - 2.0f * (x * x + y * y)
        r[11] = 0.0f
        r[14] = 0.0f
        r[13] = 0.0f
        r[12] = 0.0f
        r[15] = 1.0f
        return mul(r)
    }

    fun frame(x: FloatArray, y: FloatArray, z: FloatArray, px: Float, py: Float, pz: Float): Mat4 {
        m[0] = x[0]
        m[1] = x[1]
        m[2] = x[2]
        m[3] = 0.0f
        m[4] = y[0]
        m[5] = y[1]
        m[6] = y[2]
        m[7] = 0.0f
        m[8] = z[0]
        m[9] = z[1]
        m[10] = z[2]
        m[11] = 0.0f
        m[12] = px
        m[13] = py
        m[14] = pz
        m[15] = 1.0f
        return this
    }

    fun mirrorOuterX(): Mat4 {
        m[0] = -m[0]
        m[4] = -m[4]
        m[8] = -m[8]
        m[12] = -m[12]
        return this
    }

    fun transform(x: Float, y: Float, z: Float, out: FloatArray) {
        out[0] = m[0] * x + m[4] * y + m[8] * z + m[12]
        out[1] = m[1] * x + m[5] * y + m[9] * z + m[13]
        out[2] = m[2] * x + m[6] * y + m[10] * z + m[14]
        out[3] = m[3] * x + m[7] * y + m[11] * z + m[15]
    }

    fun direction(x: Float, y: Float, z: Float, out: FloatArray) {
        out[0] = m[0] * x + m[4] * y + m[8] * z
        out[1] = m[1] * x + m[5] * y + m[9] * z
        out[2] = m[2] * x + m[6] * y + m[10] * z
    }

    fun tx(): Float {
        return m[12]
    }

    fun ty(): Float {
        return m[13]
    }

    fun tz(): Float {
        return m[14]
    }

    fun mirrored(): Boolean {
        val d = m[0] * (m[5] * m[10] - m[9] * m[6]) - m[4] * (m[1] * m[10] - m[9] * m[2]) + m[8] * (m[1] * m[6] - m[5] * m[2])
        return d < 0.0f
    }

    fun buffer(): FloatBuffer {
        BUF.clear()
        BUF.put(m)
        BUF.flip()
        return BUF
    }

    fun perspective(fovY: Float, aspect: Float, near: Float, far: Float): Mat4 {
        val f = (1.0 / Math.tan(Math.toRadians(fovY.toDouble()) / 2.0)).toFloat()
        identity()
        m[0] = f / aspect
        m[5] = f
        m[10] = (far + near) / (near - far)
        m[11] = -1.0f
        m[14] = 2.0f * far * near / (near - far)
        m[15] = 0.0f
        return this
    }

    fun screenAdjust(dx: Float, dy: Float, sx: Float, sy: Float): Mat4 {
        for (c in 0 until 4) {
            val w = m[c * 4 + 3]
            m[c * 4] = sx * (m[c * 4] + dx * w)
            m[c * 4 + 1] = sy * (m[c * 4 + 1] + dy * w)
        }
        return this
    }

    companion object {
        private val T = FloatArray(16)
        private val BUF: FloatBuffer = BufferUtils.createFloatBuffer(16)
        private val R = FloatArray(16)

        @JvmStatic
        fun euler(xDeg: Float, yDeg: Float, zDeg: Float, out: FloatArray) {
            val hx = Math.toRadians(xDeg.toDouble()) / 2.0
            val hy = Math.toRadians(yDeg.toDouble()) / 2.0
            val hz = Math.toRadians(zDeg.toDouble()) / 2.0
            val cx = Math.cos(hx)
            val sx = Math.sin(hx)
            val cy = Math.cos(hy)
            val sy = Math.sin(hy)
            val cz = Math.cos(hz)
            val sz = Math.sin(hz)
            out[0] = (cz * cy * sx - sz * sy * cx).toFloat()
            out[1] = (cz * sy * cx + sz * cy * sx).toFloat()
            out[2] = (sz * cy * cx - cz * sy * sx).toFloat()
            out[3] = (cz * cy * cx + sz * sy * sx).toFloat()
        }

        @JvmStatic
        fun qmul(a: FloatArray, b: FloatArray, out: FloatArray) {
            val x = a[3] * b[0] + a[0] * b[3] + a[1] * b[2] - a[2] * b[1]
            val y = a[3] * b[1] - a[0] * b[2] + a[1] * b[3] + a[2] * b[0]
            val z = a[3] * b[2] + a[0] * b[1] - a[1] * b[0] + a[2] * b[3]
            val w = a[3] * b[3] - a[0] * b[0] - a[1] * b[1] - a[2] * b[2]
            out[0] = x
            out[1] = y
            out[2] = z
            out[3] = w
        }

        @JvmStatic
        fun slerp(a: FloatArray, b: FloatArray, t: Float, out: FloatArray) {
            val kb: Float
            val ka: Float
            var dot = a[0] * b[0] + a[1] * b[1] + a[2] * b[2] + a[3] * b[3]
            var sign = 1.0f
            if (dot < 0.0f) {
                dot = -dot
                sign = -1.0f
            }
            if (dot > 0.9995f) {
                ka = 1.0f - t
                kb = t * sign
            } else {
                val th = Math.acos(dot.toDouble())
                val s = Math.sin(th)
                ka = (Math.sin((1.0f - t).toDouble() * th) / s).toFloat()
                kb = (Math.sin(t.toDouble() * th) / s).toFloat() * sign
            }
            out[0] = a[0] * ka + b[0] * kb
            out[1] = a[1] * ka + b[1] * kb
            out[2] = a[2] * ka + b[2] * kb
            out[3] = a[3] * ka + b[3] * kb
            qnormalize(out)
        }

        @JvmStatic
        fun qnormalize(q: FloatArray) {
            val l = Math.sqrt((q[0] * q[0] + q[1] * q[1] + q[2] * q[2] + q[3] * q[3]).toDouble()).toFloat()
            if (l < 1.0E-9f) {
                q[2] = 0.0f
                q[1] = 0.0f
                q[0] = 0.0f
                q[3] = 1.0f
                return
            }
            q[0] = q[0] / l
            q[1] = q[1] / l
            q[2] = q[2] / l
            q[3] = q[3] / l
        }

        @JvmStatic
        fun fromBasis(x: FloatArray, y: FloatArray, z: FloatArray, out: FloatArray) {
            val m00 = x[0]
            val m10 = x[1]
            val m20 = x[2]
            val m01 = y[0]
            val m11 = y[1]
            val m21 = y[2]
            val m02 = z[0]
            val m12 = z[1]
            val m22 = z[2]
            val trace = m00 + m11 + m22
            if (trace > 0.0f) {
                val s = Math.sqrt((trace + 1.0f).toDouble()).toFloat() * 2.0f
                out[3] = 0.25f * s
                out[0] = (m21 - m12) / s
                out[1] = (m02 - m20) / s
                out[2] = (m10 - m01) / s
            } else if (m00 > m11 && m00 > m22) {
                val s = Math.sqrt((1.0f + m00 - m11 - m22).toDouble()).toFloat() * 2.0f
                out[3] = (m21 - m12) / s
                out[0] = 0.25f * s
                out[1] = (m01 + m10) / s
                out[2] = (m02 + m20) / s
            } else if (m11 > m22) {
                val s = Math.sqrt((1.0f + m11 - m00 - m22).toDouble()).toFloat() * 2.0f
                out[3] = (m02 - m20) / s
                out[0] = (m01 + m10) / s
                out[1] = 0.25f * s
                out[2] = (m12 + m21) / s
            } else {
                val s = Math.sqrt((1.0f + m22 - m00 - m11).toDouble()).toFloat() * 2.0f
                out[3] = (m10 - m01) / s
                out[0] = (m02 + m20) / s
                out[1] = (m12 + m21) / s
                out[2] = 0.25f * s
            }
            qnormalize(out)
        }

        @JvmStatic
        fun qconj(q: FloatArray, out: FloatArray) {
            out[0] = -q[0]
            out[1] = -q[1]
            out[2] = -q[2]
            out[3] = q[3]
        }

        @JvmStatic
        fun qidentity(q: FloatArray) {
            q[2] = 0.0f
            q[1] = 0.0f
            q[0] = 0.0f
            q[3] = 1.0f
        }

        @JvmStatic
        fun axisAngle(deg: Float, ax: Float, ay: Float, az: Float, out: FloatArray) {
            val h = Math.toRadians(deg.toDouble()) / 2.0
            val s = Math.sin(h).toFloat()
            val l = Math.sqrt((ax * ax + ay * ay + az * az).toDouble()).toFloat()
            if (l < 1.0E-9f) {
                qidentity(out)
                return
            }
            out[0] = ax / l * s
            out[1] = ay / l * s
            out[2] = az / l * s
            out[3] = Math.cos(h).toFloat()
        }

        @JvmStatic
        fun dot(a: FloatArray, b: FloatArray): Float {
            return a[0] * b[0] + a[1] * b[1] + a[2] * b[2]
        }

        @JvmStatic
        fun cross(a: FloatArray, b: FloatArray, out: FloatArray) {
            val x = a[1] * b[2] - a[2] * b[1]
            val y = a[2] * b[0] - a[0] * b[2]
            val z = a[0] * b[1] - a[1] * b[0]
            out[0] = x
            out[1] = y
            out[2] = z
        }

        @JvmStatic
        fun normalize(v: FloatArray): Float {
            val l = Math.sqrt((v[0] * v[0] + v[1] * v[1] + v[2] * v[2]).toDouble()).toFloat()
            if (l > 1.0E-9f) {
                v[0] = v[0] / l
                v[1] = v[1] / l
                v[2] = v[2] / l
            }
            return l
        }

        @JvmStatic
        fun set(v: FloatArray, x: Float, y: Float, z: Float) {
            v[0] = x
            v[1] = y
            v[2] = z
        }
    }
}
