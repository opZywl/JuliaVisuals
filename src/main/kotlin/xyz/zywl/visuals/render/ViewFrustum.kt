/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.render

import kotlin.math.sqrt
import org.lwjgl.BufferUtils
import org.lwjgl.opengl.GL11

class ViewFrustum {
    private val p = FloatArray(16)
    private val m = FloatArray(16)
    private val c = FloatArray(16)
    private val planes = DoubleArray(16)
    private var valid = false

    fun capture() {
        BUF.clear()
        GL11.glGetFloat(GL11.GL_PROJECTION_MATRIX, BUF)
        BUF.get(p)
        BUF.clear()
        GL11.glGetFloat(GL11.GL_MODELVIEW_MATRIX, BUF)
        BUF.get(m)
        for (col in 0 until 4) {
            for (row in 0 until 4) {
                var s = 0.0f
                for (k in 0 until 4) {
                    s += p[k * 4 + row] * m[col * 4 + k]
                }
                c[col * 4 + row] = s
            }
        }
        plane(0, 3, 0, 1.0f)
        plane(1, 3, 0, -1.0f)
        plane(2, 3, 1, 1.0f)
        plane(3, 3, 1, -1.0f)
        valid = true
    }

    private fun plane(index: Int, w: Int, axis: Int, sign: Float) {
        val a = (c[w] + sign * c[axis]).toDouble()
        val b = (c[4 + w] + sign * c[4 + axis]).toDouble()
        val cc = (c[8 + w] + sign * c[8 + axis]).toDouble()
        val d = (c[12 + w] + sign * c[12 + axis]).toDouble()
        var len = sqrt(a * a + b * b + cc * cc)
        if (len < 1.0E-12) {
            len = 1.0
        }
        val o = index * 4
        planes[o] = a / len
        planes[o + 1] = b / len
        planes[o + 2] = cc / len
        planes[o + 3] = d / len
    }

    fun sphere(x: Double, y: Double, z: Double, radius: Double): Boolean {
        if (!valid) {
            return true
        }
        for (i in 0 until 16 step 4) {
            if (planes[i] * x + planes[i + 1] * y + planes[i + 2] * z + planes[i + 3] < -radius) {
                return false
            }
        }
        return true
    }

    private companion object {
        private val BUF = BufferUtils.createFloatBuffer(16)
    }
}
