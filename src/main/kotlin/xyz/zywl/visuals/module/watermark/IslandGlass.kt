/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.watermark

import net.minecraft.client.Minecraft
import net.minecraft.client.renderer.GlStateManager
import net.minecraft.client.renderer.OpenGlHelper
import net.minecraft.client.renderer.Tessellator
import net.minecraft.client.renderer.vertex.DefaultVertexFormats
import net.minecraft.client.shader.Framebuffer
import org.lwjgl.BufferUtils
import org.lwjgl.opengl.GL11
import org.lwjgl.opengl.GL13
import org.lwjgl.opengl.GL20
import org.lwjgl.opengl.GL30
import org.lwjgl.opengl.GLContext
import xyz.zywl.visuals.asset.AssetSource
import xyz.zywl.visuals.asset.ShaderFiles
import xyz.zywl.visuals.core.Core
import xyz.zywl.visuals.fx.FxFrame
import xyz.zywl.visuals.gui.Ui
import xyz.zywl.visuals.render.ColorUtil

object IslandGlass {
    private const val PASS_VERT = "gui/island_pass.vsh"
    private const val DOWN_FRAG = "gui/island_down.fsh"
    private const val BLUR_FRAG = "gui/island_blur.fsh"
    private const val SHAPE_VERT = "gui/island_shape.vsh"
    private const val GLASS_FRAG = "gui/island_glass.fsh"
    private const val MARGIN = 16
    private val ints = BufferUtils.createIntBuffer(16)
    private val floats = BufferUtils.createFloatBuffer(16)
    private var compiled = false
    private var disabled = false
    private var ready = false
    private var checkFrames = 0
    private var filesGeneration = -1
    private var missingFiles = false
    private var downProgram = 0
    private var blurProgram = 0
    private var glassProgram = 0
    private var uDownTexel = 0
    private var uDownMax = 0
    private var uBlurDir = 0
    private var uBlurMax = 0
    private var uViewport = 0
    private var uUvScale = 0
    private var uUvMax = 0
    private var uHalf = 0
    private var uRadius = 0
    private var uTint = 0
    private var uRim = 0
    private var uAlpha = 0
    private var uBevel = 0
    private var uRefract = 0
    private var uHair = 0
    private var copy: Framebuffer? = null
    private var half: Framebuffer? = null
    private var pong: Framebuffer? = null
    private var capW = 0
    private var capH = 0
    private var regionX = 0
    private var regionY = 0
    private var regionW = 0
    private var regionH = 0
    private var halfW = 0
    private var halfH = 0
    private var lastLeft = -1
    private var lastTop = -1
    private var capturedNanos = 0L
    private var screenFrame = -1L

    @JvmStatic
    fun captureScreen(): Boolean {
        val mc = Minecraft.getMinecraft()
        val ok = captureRegion(0, 0, mc.displayWidth, mc.displayHeight, mc.displayHeight.toFloat() / 1080.0f)
        screenFrame = if (ok) FxFrame.currentFrame() else -1L
        return ok
    }

    @JvmStatic
    fun hasScreen(): Boolean = ready && screenFrame == FxFrame.currentFrame()

    @JvmStatic
    fun blurSource(out: FloatArray?): Boolean {
        if (!hasScreen() || disabled) return false
        val target = half ?: return false
        val result = out!!
        result[0] = target.framebufferTexture.toFloat()
        result[1] = regionX.toFloat()
        result[2] = regionY.toFloat()
        result[3] = regionW.toFloat()
        result[4] = regionH.toFloat()
        result[5] = halfW.toFloat() / target.framebufferTextureWidth.toFloat()
        result[6] = halfH.toFloat() / target.framebufferTextureHeight.toFloat()
        result[7] = (halfW.toFloat() - 0.5f) / target.framebufferTextureWidth.toFloat()
        result[8] = (halfH.toFloat() - 0.5f) / target.framebufferTextureHeight.toFloat()
        return true
    }

    @JvmStatic
    @JvmName("capture")
    internal fun capture(x: Float, y: Float, w: Float, h: Float): Boolean {
        if (hasScreen() && Minecraft.getMinecraft().currentScreen == null) return true
        screenFrame = -1L
        val px = Ui.px
        val left = Math.floor((x * px).toDouble()).toInt() - MARGIN
        val right = Math.ceil(((x + w) * px).toDouble()).toInt() + MARGIN
        val top = Math.floor(((y + Ui.offsetY) * px).toDouble()).toInt() - MARGIN
        val bottom = Math.ceil(((y + h + Ui.offsetY) * px).toDouble()).toInt() + MARGIN
        return captureRegion(left, top, right, bottom, px)
    }

    private fun captureRegion(leftBound: Int, topBound: Int, rightBound: Int, bottomBound: Int, px: Float): Boolean {
        if (disabled || !OpenGlHelper.isFramebufferEnabled()) {
            ready = false
            return false
        }
        val mc = Minecraft.getMinecraft()
        val left = Math.max(0, leftBound)
        val top = Math.max(0, topBound)
        val right = Math.min(mc.displayWidth, rightBound)
        val bottom = Math.min(mc.displayHeight, bottomBound)
        val rw = right - left
        val rh = bottom - top
        if (rw < 8 || rh < 8) {
            ready = false
            return false
        }
        val now = System.nanoTime()
        if (ready && left == lastLeft && top == lastTop && rw == regionW && rh == regionH && now - capturedNanos < 16000000L) return true
        ready = false
        val caps = GLContext.getCapabilities()
        if (!caps.OpenGL20) return false
        if (!compiled || filesGeneration != AssetSource.generation()) {
            compile()
            if (disabled) return false
        }
        if (missingFiles) return false

        ints.clear()
        GL11.glGetInteger(GL11.GL_VIEWPORT, ints)
        val viewX = ints.get(0)
        val viewY = ints.get(1)
        val viewW = ints.get(2)
        val viewH = ints.get(3)
        val gl30 = caps.OpenGL30
        val drawFb = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING)
        val readFb = if (gl30) GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING) else drawFb
        val program = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM)
        val activeUnit = GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE)
        val scissor = GL11.glIsEnabled(GL11.GL_SCISSOR_TEST)
        val check = checkFrames > 0 || copy == null || rw > capW || rh > capH
        if (check) {
            for (i in 0 until 16) {
                if (GL11.glGetError() == GL11.GL_NO_ERROR) break
            }
        }
        var ok = false
        try {
            if (scissor) GL11.glDisable(GL11.GL_SCISSOR_TEST)
            GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit)
            GlStateManager.disableBlend()
            ensureTargets(rw, rh)
            val saved = copy!!
            val down = half!!
            val glY = viewY + viewH - bottom
            val glX = viewX + left
            if (gl30) {
                GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, readFb)
                GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, saved.framebufferObject)
                GL30.glBlitFramebuffer(glX, glY, glX + rw, glY + rh, 0, 0, rw, rh, GL11.GL_COLOR_BUFFER_BIT, GL11.GL_NEAREST)
            } else {
                OpenGlHelper.glBindFramebuffer(OpenGlHelper.GL_FRAMEBUFFER, drawFb)
                GlStateManager.bindTexture(saved.framebufferTexture)
                GL11.glCopyTexSubImage2D(GL11.GL_TEXTURE_2D, 0, 0, 0, glX, glY, rw, rh)
            }
            halfW = Math.max(1, rw / 2)
            halfH = Math.max(1, rh / 2)
            GL20.glUseProgram(downProgram)
            GL20.glUniform2f(uDownTexel, 1.0f / saved.framebufferTextureWidth, 1.0f / saved.framebufferTextureHeight)
            GL20.glUniform2f(uDownMax, (rw - 0.5f) / saved.framebufferTextureWidth, (rh - 0.5f) / saved.framebufferTextureHeight)
            pass(down, halfW, halfH, saved, rw, rh)
            GL20.glUseProgram(blurProgram)
            GL20.glUniform2f(uBlurMax, (halfW - 0.5f) / down.framebufferTextureWidth, (halfH - 0.5f) / down.framebufferTextureHeight)
            val spread = Math.max(0.8f, px * 0.9f)
            blur(spread)
            blur(spread * 2.0f)
            ok = true
        } catch (e: LinkageError) {
            disable("capture failed", e)
        } catch (e: RuntimeException) {
            disable("capture failed", e)
        } finally {
            bindFramebuffers(drawFb, readFb, gl30)
            GlStateManager.viewport(viewX, viewY, viewW, viewH)
            GL20.glUseProgram(program)
            GlStateManager.setActiveTexture(activeUnit)
            if (scissor) GL11.glEnable(GL11.GL_SCISSOR_TEST)
            GlStateManager.enableBlend()
            GlStateManager.disableDepth()
        }
        if (!ok) return false
        if (check) {
            val error = GL11.glGetError()
            if (error != GL11.GL_NO_ERROR) {
                disable("OpenGL error $error while capturing", null)
                return false
            }
            --checkFrames
        }
        regionX = viewX + left
        regionY = viewY + viewH - bottom
        regionW = rw
        regionH = rh
        lastLeft = left
        lastTop = top
        capturedNanos = now
        ready = true
        return true
    }

    private fun blur(spread: Float) {
        val down = half!!
        val temp = pong!!
        GL20.glUniform2f(uBlurDir, spread / down.framebufferTextureWidth, 0.0f)
        pass(temp, halfW, halfH, down, halfW, halfH)
        GL20.glUniform2f(uBlurDir, 0.0f, spread / temp.framebufferTextureHeight)
        pass(down, halfW, halfH, temp, halfW, halfH)
    }

    private fun pass(target: Framebuffer, tw: Int, th: Int, source: Framebuffer, sw: Int, sh: Int) {
        target.bindFramebuffer(false)
        GlStateManager.viewport(0, 0, tw, th)
        GlStateManager.bindTexture(source.framebufferTexture)
        val u = sw.toFloat() / source.framebufferTextureWidth
        val v = sh.toFloat() / source.framebufferTextureHeight
        val tess = Tessellator.getInstance()
        val wr = tess.worldRenderer
        wr.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX)
        wr.pos(0.0, 0.0, 0.0).tex(0.0, 0.0).endVertex()
        wr.pos(1.0, 0.0, 0.0).tex(u.toDouble(), 0.0).endVertex()
        wr.pos(1.0, 1.0, 0.0).tex(u.toDouble(), v.toDouble()).endVertex()
        wr.pos(0.0, 1.0, 0.0).tex(0.0, v.toDouble()).endVertex()
        tess.draw()
    }

    @JvmStatic
    fun draw(x: Float, y: Float, w: Float, h: Float, radius: Float, tint: Int, rim: Int, alpha: Float): Boolean {
        if (!ready || disabled || w <= 0.0f || h <= 0.0f || alpha <= 0.0f) return false
        val px = Ui.px
        val r = Math.max(0.5f, Math.min(radius, Math.min(w, h) / 2.0f))
        val activeUnit = GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE)
        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit)
        GL20.glUseProgram(glassProgram)
        val down = half!!
        GlStateManager.bindTexture(down.framebufferTexture)
        GL20.glUniform4f(uViewport, regionX.toFloat(), regionY.toFloat(), regionW.toFloat(), regionH.toFloat())
        GL20.glUniform2f(uUvScale, halfW.toFloat() / down.framebufferTextureWidth, halfH.toFloat() / down.framebufferTextureHeight)
        GL20.glUniform2f(uUvMax, (halfW - 0.5f) / down.framebufferTextureWidth, (halfH - 0.5f) / down.framebufferTextureHeight)
        GL20.glUniform2f(uHalf, w * px / 2.0f, h * px / 2.0f)
        GL20.glUniform1f(uRadius, r * px)
        colorUniform(uTint, tint)
        colorUniform(uRim, rim)
        GL20.glUniform1f(uAlpha, alpha * Ui.alpha())
        GL20.glUniform1f(uBevel, Math.max(1.0f, r * px * 0.8f))
        GL20.glUniform1f(uRefract, Math.max(1.0f, r * px * 0.35f))
        GL20.glUniform1f(uHair, Math.max(1.0f, 0.85f * px))
        val m = 1.5f / px
        val cx = x + w / 2.0f
        val cy = y + h / 2.0f
        val tess = Tessellator.getInstance()
        val wr = tess.worldRenderer
        wr.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX)
        wr.pos((x - m).toDouble(), (y + h + m).toDouble(), 0.0).tex(((x - m - cx) * px).toDouble(), ((y + h + m - cy) * px).toDouble()).endVertex()
        wr.pos((x + w + m).toDouble(), (y + h + m).toDouble(), 0.0)
            .tex(((x + w + m - cx) * px).toDouble(), ((y + h + m - cy) * px).toDouble()).endVertex()
        wr.pos((x + w + m).toDouble(), (y - m).toDouble(), 0.0).tex(((x + w + m - cx) * px).toDouble(), ((y - m - cy) * px).toDouble()).endVertex()
        wr.pos((x - m).toDouble(), (y - m).toDouble(), 0.0).tex(((x - m - cx) * px).toDouble(), ((y - m - cy) * px).toDouble()).endVertex()
        tess.draw()
        GL20.glUseProgram(Ui.outerProgram())
        GlStateManager.setActiveTexture(activeUnit)
        return true
    }

    private fun colorUniform(uniform: Int, color: Int) {
        GL20.glUniform4f(
            uniform, ColorUtil.red(color) / 255.0f, ColorUtil.green(color) / 255.0f,
            ColorUtil.blue(color) / 255.0f, ColorUtil.alpha(color) / 255.0f
        )
    }

    private fun bindFramebuffers(drawFb: Int, readFb: Int, gl30: Boolean) {
        if (gl30 && readFb != drawFb) {
            GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, readFb)
            GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, drawFb)
        } else {
            OpenGlHelper.glBindFramebuffer(OpenGlHelper.GL_FRAMEBUFFER, drawFb)
        }
    }

    private fun ensureTargets(w: Int, h: Int) {
        if (copy != null && w <= capW && h <= capH) return
        val nw = Math.max(capW, (w + 127) / 128 * 128)
        val nh = Math.max(capH, (h + 31) / 32 * 32)
        deleteTargets()
        floats.clear()
        GL11.glGetFloat(GL11.GL_COLOR_CLEAR_VALUE, floats)
        try {
            copy = target(nw, nh)
            half = target(Math.max(1, nw / 2), Math.max(1, nh / 2))
            pong = target(Math.max(1, nw / 2), Math.max(1, nh / 2))
            capW = nw
            capH = nh
        } finally {
            GlStateManager.clearColor(floats.get(0), floats.get(1), floats.get(2), floats.get(3))
            GlStateManager.disableDepth()
        }
        checkFrames = 3
    }

    private fun target(w: Int, h: Int): Framebuffer {
        val fb = Framebuffer(w, h, false)
        fb.setFramebufferFilter(GL11.GL_LINEAR)
        GlStateManager.bindTexture(fb.framebufferTexture)
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, 33071)
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, 33071)
        return fb
    }

    private fun deleteTargets() {
        for (fb in arrayOf(copy, half, pong)) fb?.deleteFramebuffer()
        pong = null
        half = null
        copy = null
        capH = 0
        capW = 0
    }

    private fun compile() {
        if (compiled) {
            for (p in intArrayOf(downProgram, blurProgram, glassProgram)) {
                if (p > 0) GL20.glDeleteProgram(p)
            }
            glassProgram = 0
            blurProgram = 0
            downProgram = 0
            disabled = false
        }
        compiled = true
        filesGeneration = AssetSource.generation()
        missingFiles = ShaderFiles.text(PASS_VERT) == null || ShaderFiles.text(GLASS_FRAG) == null
        if (missingFiles) return
        val previous = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM)
        try {
            downProgram = link(PASS_VERT, DOWN_FRAG)
            blurProgram = link(PASS_VERT, BLUR_FRAG)
            glassProgram = link(SHAPE_VERT, GLASS_FRAG)
            if (downProgram == 0 || blurProgram == 0 || glassProgram == 0) {
                disable("shaders did not compile", null)
                return
            }
            uDownTexel = GL20.glGetUniformLocation(downProgram, "uTexel")
            uDownMax = GL20.glGetUniformLocation(downProgram, "uMax")
            uBlurDir = GL20.glGetUniformLocation(blurProgram, "uDir")
            uBlurMax = GL20.glGetUniformLocation(blurProgram, "uMax")
            uViewport = GL20.glGetUniformLocation(glassProgram, "uViewport")
            uUvScale = GL20.glGetUniformLocation(glassProgram, "uUvScale")
            uUvMax = GL20.glGetUniformLocation(glassProgram, "uUvMax")
            uHalf = GL20.glGetUniformLocation(glassProgram, "uHalf")
            uRadius = GL20.glGetUniformLocation(glassProgram, "uRadius")
            uTint = GL20.glGetUniformLocation(glassProgram, "uTint")
            uRim = GL20.glGetUniformLocation(glassProgram, "uRim")
            uAlpha = GL20.glGetUniformLocation(glassProgram, "uAlpha")
            uBevel = GL20.glGetUniformLocation(glassProgram, "uBevel")
            uRefract = GL20.glGetUniformLocation(glassProgram, "uRefract")
            uHair = GL20.glGetUniformLocation(glassProgram, "uHair")
            GL20.glUseProgram(downProgram)
            GL20.glUniform1i(GL20.glGetUniformLocation(downProgram, "uTex"), 0)
            GL20.glUseProgram(blurProgram)
            GL20.glUniform1i(GL20.glGetUniformLocation(blurProgram, "uTex"), 0)
            GL20.glUseProgram(glassProgram)
            GL20.glUniform1i(GL20.glGetUniformLocation(glassProgram, "uBg"), 0)
        } catch (e: LinkageError) {
            disable("shaders failed", e)
        } catch (e: RuntimeException) {
            disable("shaders failed", e)
        } finally {
            GL20.glUseProgram(previous)
        }
    }

    private fun link(vertex: String, fragment: String): Int {
        val vs = shader(GL20.GL_VERTEX_SHADER, vertex)
        val fs = shader(GL20.GL_FRAGMENT_SHADER, fragment)
        if (vs == 0 || fs == 0) return 0
        val p = GL20.glCreateProgram()
        GL20.glAttachShader(p, vs)
        GL20.glAttachShader(p, fs)
        GL20.glLinkProgram(p)
        if (GL20.glGetProgrami(p, GL20.GL_LINK_STATUS) == 0) {
            Core.LOG.warn("Island glass shader failed to link: {}", GL20.glGetProgramInfoLog(p, 2048))
            return 0
        }
        return p
    }

    private fun shader(type: Int, file: String): Int {
        val source = ShaderFiles.text(file) ?: return 0
        val s = GL20.glCreateShader(type)
        GL20.glShaderSource(s, source)
        GL20.glCompileShader(s)
        if (GL20.glGetShaderi(s, GL20.GL_COMPILE_STATUS) == 0) {
            Core.LOG.warn("Island glass shader failed to compile: {}", GL20.glGetShaderInfoLog(s, 2048))
            return 0
        }
        return s
    }

    private fun disable(reason: String, error: Throwable?) {
        if (!disabled) {
            disabled = true
            if (error != null) {
                Core.LOG.warn("WaterMark glass disabled ({}); the island is drawn solid", reason, error)
            } else {
                Core.LOG.warn("WaterMark glass disabled ({}); the island is drawn solid", reason)
            }
        }
        ready = false
    }

    @JvmStatic
    @JvmName("isAvailable")
    internal fun isAvailable(): Boolean = !disabled
}
