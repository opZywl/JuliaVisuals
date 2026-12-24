/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.hud

import net.minecraft.client.Minecraft
import net.minecraft.client.renderer.ActiveRenderInfo
import xyz.zywl.visuals.compat.ReflectionHelper
import java.lang.reflect.Field
import java.nio.FloatBuffer
import java.nio.IntBuffer

object ScreenProjection {
    private var looked = false
    private var ok = false
    private lateinit var modelview: Field
    private lateinit var projection: Field
    private lateinit var viewport: Field
    private val mv = FloatArray(16)
    private val pr = FloatArray(16)

    private fun lookUp(): Boolean {
        if (!looked) {
            looked = true
            ok = try {
                modelview = ReflectionHelper.findField(ActiveRenderInfo::class.java, "MODELVIEW", "field_178812_b")
                projection = ReflectionHelper.findField(ActiveRenderInfo::class.java, "PROJECTION", "field_178813_c")
                viewport = ReflectionHelper.findField(ActiveRenderInfo::class.java, "VIEWPORT", "field_178814_a")
                true
            } catch (e: RuntimeException) {
                false
            }
        }
        return ok
    }

    @JvmStatic
    fun project(x: Double, y: Double, z: Double, out: FloatArray): Boolean {
        if (!lookUp()) {
            return false
        }
        try {
            val modelviewBuffer = modelview.get(null) as FloatBuffer
            val projectionBuffer = projection.get(null) as FloatBuffer
            val vp = viewport.get(null) as IntBuffer
            for (i in 0 until 16) {
                mv[i] = modelviewBuffer.get(i)
                pr[i] = projectionBuffer.get(i)
            }
            val rm = Minecraft.getMinecraft().renderManager
            val rx = (x - rm.viewerPosX).toFloat()
            val ry = (y - rm.viewerPosY).toFloat()
            val rz = (z - rm.viewerPosZ).toFloat()
            val ex = mv[0] * rx + mv[4] * ry + mv[8] * rz + mv[12]
            val ey = mv[1] * rx + mv[5] * ry + mv[9] * rz + mv[13]
            val ez = mv[2] * rx + mv[6] * ry + mv[10] * rz + mv[14]
            val ew = mv[3] * rx + mv[7] * ry + mv[11] * rz + mv[15]
            val cx = pr[0] * ex + pr[4] * ey + pr[8] * ez + pr[12] * ew
            val cy = pr[1] * ex + pr[5] * ey + pr[9] * ez + pr[13] * ew
            val cw = pr[3] * ex + pr[7] * ey + pr[11] * ez + pr[15] * ew
            if (cw <= 1.0E-4f) {
                return false
            }
            val nx = cx / cw
            val ny = cy / cw
            val vx = vp.get(0).toFloat()
            val vy = vp.get(1).toFloat()
            val vw = vp.get(2).toFloat()
            val vh = vp.get(3).toFloat()
            val height = Minecraft.getMinecraft().displayHeight.toFloat()
            out[0] = vx + (nx + 1f) / 2f * vw
            out[1] = height - (vy + (ny + 1f) / 2f * vh)
            return true
        } catch (e: Exception) {
            ok = false
            return false
        }
    }

    @JvmStatic
    fun fieldOfView(): Float {
        if (!lookUp()) {
            return Float.NaN
        }
        return try {
            val p5 = (projection.get(null) as FloatBuffer).get(5)
            if (p5 <= 1.0E-6f) Float.NaN else Math.toDegrees(2.0 * Math.atan(1.0 / p5.toDouble())).toFloat()
        } catch (e: Exception) {
            Float.NaN
        }
    }
}
