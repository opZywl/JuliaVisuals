/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.motionblur

import java.lang.reflect.Field
import java.nio.FloatBuffer
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt
import net.minecraft.client.renderer.ActiveRenderInfo
import net.minecraft.client.renderer.GlStateManager
import org.lwjgl.BufferUtils
import org.lwjgl.opengl.GL11
import xyz.zywl.visuals.asset.ShaderFiles
import xyz.zywl.visuals.compat.ReflectionHelper
import xyz.zywl.visuals.core.Core
import xyz.zywl.visuals.render.post.Mat4f
import xyz.zywl.visuals.render.post.PostFrame
import xyz.zywl.visuals.render.post.PostProgram

internal class CameraBlur {
    private val programs = arrayOfNulls<PostProgram>(SAMPLES.size)
    private val uniforms = arrayOfNulls<IntArray>(SAMPLES.size)
    private val proj = FloatArray(16)
    private val view = FloatArray(16)
    private val vp = FloatArray(16)
    private val inv = FloatArray(16)
    private val tmp = FloatArray(16)
    private val prevVp = FloatArray(16)
    private val reproj = FloatArray(16)
    private val v4 = FloatArray(4)
    private val keptProj = Array(KEPT) { FloatArray(16) }
    private val keptView = Array(KEPT) { FloatArray(16) }
    private val keptX = DoubleArray(KEPT)
    private val keptY = DoubleArray(KEPT)
    private val keptZ = DoubleArray(KEPT)
    private val keptTime = DoubleArray(KEPT)
    private var keptHead = 0
    private var keptCount = 0
    private var span = 0.0f
    private var frameNumber = 0
    private var still = true
    private var fallbackX = 0.0f
    private var fallbackY = 0.0f

    fun prepare(x: Double, y: Double, z: Double, time: Double, movement: Float, skip: Boolean, window: Double): Boolean {
        readMatrices()
        if (skip) {
            keptCount = 0
        }
        val from = earlier(time, window)
        var ok = from >= 0
        if (ok) {
            span = (time - keptTime[from]).toFloat()
            ok = window <= 0.0 || span > 0.0f
        }
        if (ok) {
            Mat4f.mul(proj, view, vp)
            ok = Mat4f.invert(vp, inv, tmp)
        }
        if (ok) {
            Mat4f.mul(keptProj[from], keptView[from], prevVp)
            val k = movement.toDouble()
            Mat4f.translate(prevVp, ((x - keptX[from]) * k).toFloat(), ((y - keptY[from]) * k).toFloat(), ((z - keptZ[from]) * k).toFloat())
            Mat4f.mul(prevVp, inv, reproj)
            still = Mat4f.offIdentity(reproj) < 1.0E-5f
            Mat4f.transform(reproj, 0.0f, 0.0f, 1.0f, 1.0f, v4)
            if (v4[3] > 1.0E-6f) {
                fallbackX = 0.5f - (v4[0] / v4[3] * 0.5f + 0.5f)
                fallbackY = 0.5f - (v4[1] / v4[3] * 0.5f + 0.5f)
                if (!(abs(fallbackX) < 4.0f) || !(abs(fallbackY) < 4.0f)) {
                    fallbackX = 0.0f
                    fallbackY = 0.0f
                }
            } else {
                fallbackX = 0.0f
                fallbackY = 0.0f
            }
        } else {
            still = true
        }
        keep(x, y, z, time)
        return ok && !still
    }

    private fun earlier(time: Double, window: Double): Int {
        var found = -1
        for (i in 0 until keptCount) {
            val at = (keptHead - i + KEPT) % KEPT
            found = at
            if (time - keptTime[at] >= window) {
                break
            }
        }
        return found
    }

    private fun keep(x: Double, y: Double, z: Double, time: Double) {
        if (keptCount == 0 || keptTime[keptHead] != time) {
            keptHead = (keptHead + 1) % KEPT
            keptCount = min(KEPT, keptCount + 1)
        }
        System.arraycopy(proj, 0, keptProj[keptHead], 0, 16)
        System.arraycopy(view, 0, keptView[keptHead], 0, 16)
        keptX[keptHead] = x
        keptY[keptHead] = y
        keptZ[keptHead] = z
        keptTime[keptHead] = time
    }

    fun span(): Float = span

    fun reset() {
        keptCount = 0
    }

    fun run(frame: PostFrame, scale: Float, maxLength: Float, quality: Int, linear: Boolean) {
        val q = max(0, min(SAMPLES.size - 1, quality))
        val p = programs[q] ?: link(q)
        val depth = frame.depth()
        val color = frame.color()
        frame.bindTarget()
        p.use()
        val u = uniforms[q]!!
        PostProgram.set(u[0], frame.width().toFloat(), frame.height().toFloat())
        for (c in 0 until 4) {
            PostProgram.set(u[1 + c], reproj[c * 4], reproj[c * 4 + 1], reproj[c * 4 + 2], reproj[c * 4 + 3])
        }
        frameNumber = (frameNumber + 1) and 0x3F
        PostProgram.set(u[5], scale, maxLength, frame.width().toFloat() / max(1, frame.height()).toFloat(), frameNumber.toFloat())
        PostProgram.set(u[6], fallbackX * scale, fallbackY * scale)
        PostProgram.set(u[7], if (linear) 1.0f else 0.0f)
        PostFrame.bind(1, depth)
        PostFrame.bind(0, color)
        GlStateManager.colorMask(true, true, true, false)
        PostFrame.quad()
        GlStateManager.colorMask(true, true, true, true)
    }

    private fun link(q: Int): PostProgram {
        val source = ShaderFiles.require(FRAGMENT).replace("SAMPLES", SAMPLES[q].toString())
        val p = PostProgram.link("motion blur camera (" + SAMPLES[q] + " samples)", source, "uColor", "uDepth")
        programs[q] = p
        uniforms[q] = intArrayOf(
            p.uniform("uSize"), p.uniform("uR0"), p.uniform("uR1"), p.uniform("uR2"),
            p.uniform("uR3"), p.uniform("uBlur"), p.uniform("uFallback"), p.uniform("uLinear"),
        )
        return p
    }

    private fun readMatrices() {
        if (!looked) {
            looked = true
            try {
                modelview = ReflectionHelper.findField(ActiveRenderInfo::class.java, "MODELVIEW", "field_178812_b")
                projection = ReflectionHelper.findField(ActiveRenderInfo::class.java, "PROJECTION", "field_178813_c")
            } catch (e: RuntimeException) {
                modelview = null
                projection = null
            }
        }
        val mv = modelview
        val pr = projection
        if (mv != null && pr != null) {
            try {
                copy(mv.get(null) as FloatBuffer, view)
                copy(pr.get(null) as FloatBuffer, proj)
                return
            } catch (e: IllegalAccessException) {
                modelview = null
                projection = null
            } catch (e: RuntimeException) {
                modelview = null
                projection = null
            }
        }
        if (!toldDriver) {
            toldDriver = true
            Core.LOG.info("Motion Blur: ActiveRenderInfo's matrices can't be read here; the driver's are used")
        }
        READ.clear()
        GL11.glGetFloat(GL11.GL_MODELVIEW_MATRIX, READ)
        copy(READ, view)
        READ.clear()
        GL11.glGetFloat(GL11.GL_PROJECTION_MATRIX, READ)
        copy(READ, proj)
    }

    fun allocated(): Boolean = programs.any { it != null }

    fun farMotionForTest(aspect: Float): Float =
        if (still) 0.0f else sqrt(fallbackX * aspect * fallbackX * aspect + fallbackY * fallbackY)

    companion object {
        @JvmField
        internal val SAMPLES = intArrayOf(6, 10, 16, 24)
        internal const val WINDOW = 0.01
        private const val KEPT = 64
        private const val FRAGMENT = "motionblur/camera.fsh"
        private var looked = false
        private var modelview: Field? = null
        private var projection: Field? = null
        private val READ: FloatBuffer = BufferUtils.createFloatBuffer(16)
        private var toldDriver = false

        private fun copy(from: FloatBuffer, to: FloatArray) {
            for (i in 0 until 16) {
                to[i] = from.get(i)
            }
        }
    }
}
