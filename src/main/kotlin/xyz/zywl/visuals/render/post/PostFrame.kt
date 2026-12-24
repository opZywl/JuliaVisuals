/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.render.post

import java.nio.ByteBuffer
import kotlin.math.max
import net.minecraft.client.Minecraft
import net.minecraft.client.renderer.GlStateManager
import net.minecraft.client.renderer.OpenGlHelper
import net.minecraft.client.renderer.Tessellator
import net.minecraft.client.renderer.texture.TextureUtil
import net.minecraft.client.renderer.vertex.DefaultVertexFormats
import org.lwjgl.opengl.GL11
import org.lwjgl.opengl.GL12
import org.lwjgl.opengl.GL14
import org.lwjgl.opengl.GLContext
import xyz.zywl.visuals.core.Core
import xyz.zywl.visuals.render.GlSave

class PostFrame {
    private val save = GlSave()
    private var fbo = 0
    private var width = 0
    private var height = 0
    private var vanillaTexture = 0
    private var running = false
    private var colorTex = 0
    private var depthTex = 0
    private var colorValid = false
    private var depthValid = false
    private val checks = IntArray(POINTS)
    private val nextCheck = LongArray(POINTS)
    private val askDriver = BooleanArray(POINTS)
    private var point = 0
    private var sizeVersion = 0
    private var lastW = -1
    private var lastH = -1

    internal fun begin(mc: Minecraft, at: PostChain.Point): Boolean {
        val w = mc.displayWidth
        val h = mc.displayHeight
        if (w <= 0 || h <= 0) {
            return false
        }
        point = at.ordinal
        val main = mc.framebuffer
        val vanilla = OpenGlHelper.isFramebufferEnabled() && main != null && main.framebufferObject >= 0
        val expectFbo = if (vanilla) main.framebufferObject else 0
        val expectW = if (vanilla) main.framebufferWidth else w
        val expectH = if (vanilla) main.framebufferHeight else h
        val now = System.currentTimeMillis()
        if (askDriver[point] || checks[point] < FIRST_CHECKS || now >= nextCheck[point]) {
            save.save()
            val bound = save.drawFramebuffer()
            val vp = save.viewport()
            if (!(askDriver[point] || bound == expectFbo && vp[0] == 0 && vp[1] == 0 && vp[2] == expectW && vp[3] == expectH)) {
                askDriver[point] = true
                Core.LOG.info(
                    "Post passes: the framebuffer {} is {} ({}x{} at {},{}), not the expected {} ({}x{}): asking the driver there from now on",
                    at, bound, vp[2], vp[3], vp[0], vp[1], expectFbo, expectW, expectH
                )
            }
            fbo = bound
            width = max(1, vp[2])
            height = max(1, vp[3])
            checks[point]++
            nextCheck[point] = now + CHECK_MS
        } else {
            save.saveQuick()
            fbo = expectFbo
            width = expectW
            height = expectH
        }
        vanillaTexture = if (vanilla && fbo == main.framebufferObject && main.framebufferTexture > 0 &&
            main.framebufferTextureWidth == width && main.framebufferTextureHeight == height
        ) {
            main.framebufferTexture
        } else {
            0
        }
        if (width != lastW || height != lastH) {
            lastW = width
            lastH = height
            releaseCopies()
            sizeVersion++
        }
        colorValid = false
        depthValid = false
        running = true
        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit)
        GlStateManager.disableDepth()
        GlStateManager.depthMask(false)
        GlStateManager.disableBlend()
        GlStateManager.disableAlpha()
        GlStateManager.disableCull()
        GlStateManager.disableFog()
        GlStateManager.disableLighting()
        GlStateManager.colorMask(true, true, true, true)
        GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f)
        return true
    }

    internal fun end() {
        running = false
        bindTarget()
        save.restore()
    }

    fun frameWritten() {
        colorValid = false
    }

    internal fun passDone() {
        colorValid = false
        bindTarget()
        GlStateManager.colorMask(true, true, true, true)
        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit)
    }

    fun framebuffer(): Int = fbo

    fun width(): Int = width

    fun height(): Int = height

    fun sizeVersion(): Int = sizeVersion

    fun bindTarget() {
        OpenGlHelper.glBindFramebuffer(OpenGlHelper.GL_FRAMEBUFFER, fbo)
        GlStateManager.viewport(0, 0, width, height)
    }

    fun scene(): Int = if (vanillaTexture != 0) vanillaTexture else color()

    fun color(): Int {
        if (!colorValid) {
            if (colorTex == 0) {
                colorTex = texture(GL11.GL_RGBA8, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, true)
            }
            bindTarget()
            GlStateManager.bindTexture(colorTex)
            GL11.glCopyTexSubImage2D(GL11.GL_TEXTURE_2D, 0, 0, 0, 0, 0, width, height)
            colorValid = true
        }
        return colorTex
    }

    fun depth(): Int {
        if (!depthValid) {
            if (depthTex == 0) {
                depthTex = texture(GL14.GL_DEPTH_COMPONENT24, GL11.GL_DEPTH_COMPONENT, GL11.GL_UNSIGNED_INT, false)
                GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL14.GL_TEXTURE_COMPARE_MODE, GL11.GL_NONE)
            }
            bindTarget()
            GlStateManager.bindTexture(depthTex)
            GL11.glCopyTexSubImage2D(GL11.GL_TEXTURE_2D, 0, 0, 0, 0, 0, width, height)
            depthValid = true
        }
        return depthTex
    }

    private fun texture(internalFormat: Int, format: Int, type: Int, linear: Boolean): Int {
        val tex = TextureUtil.glGenTextures()
        GlStateManager.bindTexture(tex)
        val filter = if (linear) GL11.GL_LINEAR else GL11.GL_NEAREST
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, filter)
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, filter)
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE)
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE)
        GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, internalFormat, width, height, 0, format, type, null as ByteBuffer?)
        return tex
    }

    internal fun allocated(): Boolean = colorTex != 0 || depthTex != 0

    private fun releaseCopies() {
        if (colorTex != 0) {
            TextureUtil.deleteTexture(colorTex)
            colorTex = 0
        }
        if (depthTex != 0) {
            TextureUtil.deleteTexture(depthTex)
            depthTex = 0
        }
        colorValid = false
        depthValid = false
    }

    internal fun release() {
        if (!running) {
            releaseCopies()
        }
    }

    fun direct(): Boolean = vanillaTexture != 0

    fun asksDriver(at: PostChain.Point): Boolean = askDriver[at.ordinal]

    companion object {
        private const val CHECK_MS = 2000L
        private const val FIRST_CHECKS = 20
        private val POINTS = PostChain.Point.values().size
        private var floatTextures: Boolean? = null

        @JvmStatic
        fun bind(unit: Int, texture: Int) {
            GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit + unit)
            GlStateManager.bindTexture(texture)
            if (unit != 0) {
                GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit)
            }
        }

        @JvmStatic
        fun quad() {
            val t = Tessellator.getInstance()
            val wr = t.worldRenderer
            wr.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION)
            wr.pos(-1.0, -1.0, 0.0).endVertex()
            wr.pos(1.0, -1.0, 0.0).endVertex()
            wr.pos(1.0, 1.0, 0.0).endVertex()
            wr.pos(-1.0, 1.0, 0.0).endVertex()
            t.draw()
        }

        @JvmStatic
        fun floatTextures(): Boolean {
            floatTextures?.let { return it }
            val supported = try {
                val caps = GLContext.getCapabilities()
                caps.OpenGL30 || caps.GL_ARB_texture_float
            } catch (e: LinkageError) {
                false
            } catch (e: RuntimeException) {
                false
            }
            floatTextures = supported
            return supported
        }
    }
}
