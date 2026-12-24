/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.render.look

import java.awt.image.BufferedImage
import kotlin.math.cos
import kotlin.math.sin
import net.minecraft.client.renderer.GlStateManager
import net.minecraft.client.renderer.OpenGlHelper
import org.lwjgl.BufferUtils
import org.lwjgl.opengl.GL11
import org.lwjgl.opengl.GL12
import org.lwjgl.opengl.GL20
import xyz.zywl.visuals.core.Core
import xyz.zywl.visuals.render.BodyProxy
import xyz.zywl.visuals.render.Camera
import xyz.zywl.visuals.render.GlSave
import xyz.zywl.visuals.render.GlTarget
import xyz.zywl.visuals.render.RenderState
import xyz.zywl.visuals.render.Textures
import xyz.zywl.visuals.render.Vfx

object Portrait {
    const val W = 512
    const val H = 768
    const val VIEW_W = 1.4f
    const val VIEW_H = 2.1f
    const val FEET_AT = 0.08f
    private const val POOL = 4
    private const val EYE_DISTANCE = 12.0
    private const val EYE_HEIGHT = 0.95
    private const val DEPTH_RANGE = 20.0
    private val TARGETS = arrayOfNulls<GlTarget>(POOL)
    private var next = 0
    private var failed = false
    private val SAVE = GlSave()
    private val CAM = Camera()
    private var lastMillis = 0.0f

    @JvmStatic
    fun capture(
        s: BodyProxy.Snapshot?,
        parts: Array<BodyProxy.Part>?,
        look: BodyProxy.Look?,
        feetX: Double,
        feetY: Double,
        feetZ: Double,
        yaw: Float,
    ): Int {
        if (failed || !OpenGlHelper.framebufferSupported) {
            return -1
        }
        val start = System.nanoTime()
        Vfx.flush()
        val before = Vfx.camera()
        GlStateManager.matrixMode(GL11.GL_PROJECTION)
        GlStateManager.pushMatrix()
        GlStateManager.matrixMode(GL11.GL_MODELVIEW)
        GlStateManager.pushMatrix()
        SAVE.save()
        try {
            var t = TARGETS[next]
            if (t == null) {
                t = GlTarget.create(W, H, GL11.GL_RGBA8, GL11.GL_RGBA, true, true)
                TARGETS[next] = t
                if (t == null) {
                    failed = true
                    Core.LOG.warn("Portraits are off: no offscreen target could be made here")
                    return -1
                }
            }
            next = (next + 1) % POOL
            t.bind()
            GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit)
            Vfx.resetTextureBinding()
            GL20.glUseProgram(0)
            GL11.glDisable(GL11.GL_SCISSOR_TEST)
            GlStateManager.clearColor(0.0f, 0.0f, 0.0f, 0.0f)
            GlStateManager.clear(GL11.GL_COLOR_BUFFER_BIT or GL11.GL_DEPTH_BUFFER_BIT)
            GlStateManager.matrixMode(GL11.GL_PROJECTION)
            GlStateManager.loadIdentity()
            GlStateManager.ortho(
                (-VIEW_W / 2).toDouble(),
                (VIEW_W / 2).toDouble(),
                (-FEET_AT).toDouble(),
                (VIEW_H - FEET_AT).toDouble(),
                -DEPTH_RANGE,
                DEPTH_RANGE,
            )
            GlStateManager.matrixMode(GL11.GL_MODELVIEW)
            GlStateManager.loadIdentity()
            GlStateManager.rotate(yaw, 0.0f, 1.0f, 0.0f)
            val rad = Math.toRadians(yaw.toDouble())
            val fx = -sin(rad)
            val fz = cos(rad)
            CAM.posX = fx * EYE_DISTANCE
            CAM.posY = EYE_HEIGHT
            CAM.posZ = fz * EYE_DISTANCE
            CAM.forwardX = -fx
            CAM.forwardY = 0.0
            CAM.forwardZ = -fz
            CAM.rightX = -fz
            CAM.rightY = 0.0
            CAM.rightZ = fx
            CAM.upX = 0.0
            CAM.upY = 1.0
            CAM.upZ = 0.0
            Vfx.setCamera(CAM)
            Textures.ensureLoaded()
            RenderState.begin()
            try {
                GlStateManager.enableDepth()
                val lit = look!!.lit
                val lightmap = look.lightmap
                look.lit = false
                look.lightmap = false
                BodyProxy.draw(s, parts, look, feetX, feetY, feetZ)
                look.lit = lit
                look.lightmap = lightmap
                Vfx.flush()
            } finally {
                RenderState.end()
            }
            return t.texture
        } catch (e: LinkageError) {
            return drawFailed(e)
        } catch (e: RuntimeException) {
            return drawFailed(e)
        } finally {
            SAVE.restore()
            Vfx.resetTextureBinding()
            GlStateManager.matrixMode(GL11.GL_PROJECTION)
            GlStateManager.popMatrix()
            GlStateManager.matrixMode(GL11.GL_MODELVIEW)
            GlStateManager.popMatrix()
            Vfx.setCamera(before)
            lastMillis = (System.nanoTime() - start).toFloat() / 1000000.0f
        }
    }

    private fun drawFailed(e: Throwable): Int {
        failed = true
        Core.LOG.warn("Portraits are off: drawing one failed", e)
        return -1
    }

    @JvmStatic
    fun readForTest(texture: Int): BufferedImage? {
        if (texture < 0) {
            return null
        }
        GlStateManager.bindTexture(texture)
        Vfx.resetTextureBinding()
        val buf = BufferUtils.createIntBuffer(W * H)
        GL11.glGetTexImage(GL11.GL_TEXTURE_2D, 0, GL12.GL_BGRA, GL12.GL_UNSIGNED_INT_8_8_8_8_REV, buf)
        val px = IntArray(W * H)
        buf.get(px)
        val img = BufferedImage(W, H, BufferedImage.TYPE_INT_ARGB)
        for (y in 0 until H) {
            img.setRGB(0, H - 1 - y, W, 1, px, y * W, W)
        }
        return img
    }

    @JvmStatic
    fun lastMillisForTest(): Float = lastMillis

    @JvmStatic
    fun available(): Boolean = !failed && OpenGlHelper.framebufferSupported

    @JvmStatic
    fun failForTest(on: Boolean) {
        failed = on
    }
}
