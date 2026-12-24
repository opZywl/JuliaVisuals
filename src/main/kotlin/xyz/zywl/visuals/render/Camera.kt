/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.render

import java.lang.reflect.Field
import java.nio.FloatBuffer
import kotlin.math.sqrt
import net.minecraft.client.renderer.ActiveRenderInfo
import org.lwjgl.BufferUtils
import org.lwjgl.opengl.GL11
import xyz.zywl.visuals.compat.ReflectionHelper

class Camera {
    @JvmField
    var rightX = 0.0

    @JvmField
    var rightY = 0.0

    @JvmField
    var rightZ = 0.0

    @JvmField
    var upX = 0.0

    @JvmField
    var upY = 0.0

    @JvmField
    var upZ = 0.0

    @JvmField
    var forwardX = 0.0

    @JvmField
    var forwardY = 0.0

    @JvmField
    var forwardZ = 0.0

    @JvmField
    var posX = 0.0

    @JvmField
    var posY = 0.0

    @JvmField
    var posZ = 0.0

    @JvmField
    var projectionScaleY = 0.0

    fun captureModelView() {
        MATRIX.clear()
        GL11.glGetFloat(GL11.GL_MODELVIEW_MATRIX, MATRIX)
        read(MATRIX)
    }

    fun captureWorld() {
        if (!looked) {
            looked = true
            try {
                worldModelView = ReflectionHelper.findField(ActiveRenderInfo::class.java, "MODELVIEW", "field_178812_b")
                worldProjection = ReflectionHelper.findField(ActiveRenderInfo::class.java, "PROJECTION", "field_178813_c")
            } catch (e: RuntimeException) {
                forgetWorld()
            }
        }
        val modelView = worldModelView
        val projection = worldProjection
        if (modelView != null && projection != null) {
            try {
                val mv = modelView.get(null) as FloatBuffer?
                val pr = projection.get(null) as FloatBuffer?
                if (mv != null && pr != null) {
                    read(mv)
                    projectionScaleY = pr.get(5).toDouble()
                    return
                }
            } catch (e: IllegalAccessException) {
                forgetWorld()
            } catch (e: RuntimeException) {
                forgetWorld()
            }
        }
        captureModelView()
        MATRIX.clear()
        GL11.glGetFloat(GL11.GL_PROJECTION_MATRIX, MATRIX)
        projectionScaleY = MATRIX.get(5).toDouble()
    }

    private fun read(m: FloatBuffer) {
        val m0 = m.get(0)
        val m1 = m.get(1)
        val m2 = m.get(2)
        val m4 = m.get(4)
        val m5 = m.get(5)
        val m6 = m.get(6)
        val m8 = m.get(8)
        val m9 = m.get(9)
        val m10 = m.get(10)
        val m12 = m.get(12)
        val m13 = m.get(13)
        val m14 = m.get(14)
        val sx = sqrt((m0 * m0 + m4 * m4 + m8 * m8).toDouble())
        val sy = sqrt((m1 * m1 + m5 * m5 + m9 * m9).toDouble())
        val sz = sqrt((m2 * m2 + m6 * m6 + m10 * m10).toDouble())
        if (sx < 1.0E-9 || sy < 1.0E-9 || sz < 1.0E-9) {
            return
        }
        rightX = m0.toDouble() / sx
        rightY = m4.toDouble() / sx
        rightZ = m8.toDouble() / sx
        upX = m1.toDouble() / sy
        upY = m5.toDouble() / sy
        upZ = m9.toDouble() / sy
        forwardX = (-m2).toDouble() / sz
        forwardY = (-m6).toDouble() / sz
        forwardZ = (-m10).toDouble() / sz
        val s2 = sx * sx
        posX = (-(m0 * m12 + m1 * m13 + m2 * m14)).toDouble() / s2
        posY = (-(m4 * m12 + m5 * m13 + m6 * m14)).toDouble() / s2
        posZ = (-(m8 * m12 + m9 * m13 + m10 * m14)).toDouble() / s2
    }

    fun distanceSq(x: Double, y: Double, z: Double): Double {
        val dx = x - posX
        val dy = y - posY
        val dz = z - posZ
        return dx * dx + dy * dy + dz * dz
    }

    private companion object {
        private val MATRIX: FloatBuffer = BufferUtils.createFloatBuffer(16)
        private var worldModelView: Field? = null
        private var worldProjection: Field? = null
        private var looked = false

        private fun forgetWorld() {
            worldModelView = null
            worldProjection = null
        }
    }
}
