/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.gui

import net.minecraft.client.renderer.GlStateManager
import net.minecraft.client.renderer.OpenGlHelper
import net.minecraft.client.renderer.Tessellator
import net.minecraft.client.renderer.WorldRenderer
import net.minecraft.client.renderer.vertex.DefaultVertexFormats
import net.minecraft.client.shader.Framebuffer
import org.lwjgl.BufferUtils
import org.lwjgl.opengl.GL11
import org.lwjgl.opengl.GL12
import org.lwjgl.opengl.GL13
import org.lwjgl.opengl.GL20
import org.lwjgl.opengl.GL30
import org.lwjgl.opengl.GLContext
import xyz.zywl.visuals.asset.AssetSource
import xyz.zywl.visuals.asset.ShaderFiles
import xyz.zywl.visuals.core.Core
import xyz.zywl.visuals.render.ColorUtil

internal object GlassRenderer {
    private const val PASS_VERT = "gui/glass_pass.vsh"
    private const val DOWN_FRAG = "gui/glass_down.fsh"
    private const val BLUR_FRAG = "gui/glass_blur.fsh"
    private const val SHAPE_VERT = "gui/glass_shape.vsh"
    private const val WINDOW_FRAG = "gui/glass_window.fsh"
    private const val GLASS_FRAG = "gui/glass_glass.fsh"
    private const val CHECKED_FRAMES = 3
    private val INTS = BufferUtils.createIntBuffer(16)
    private val FLOATS = BufferUtils.createFloatBuffer(16)
    private var compiled = false
    private var disabled = false
    private var ready = false
    private var checkFrames = 0
    private var filesGeneration = -1
    private var missingFiles = false
    private var downProgram = 0
    private var blurProgram = 0
    private var downTexel = 0
    private var blurDir = 0
    private var window: ShapeProgram? = null
    private var glass: ShapeProgram? = null
    private var uSharpScale = 0
    private var uBevel = 0
    private var uRefract = 0
    private var uHair = 0
    private var uTint = 0
    private var uRim = 0
    private var uLight = 0
    private var copy: Framebuffer? = null
    private var half: Framebuffer? = null
    private var pong: Framebuffer? = null
    private var viewX = 0
    private var viewY = 0
    private var viewW = 0
    private var viewH = 0
    private var lightX = -0.55f
    private var lightY = -0.83f

    @JvmStatic
    fun isReady(): Boolean = ready

    @JvmStatic
    fun skip() {
        ready = false
    }

    @JvmStatic
    fun setLight(x: Float, y: Float) {
        val len = Math.sqrt((x * x + y * y).toDouble()).toFloat()
        if (len > 1.0E-4f) {
            lightX = x / len
            lightY = y / len
        }
    }

    @JvmStatic
    fun capture(px: Float) {
        ready = false
        if (disabled || !OpenGlHelper.isFramebufferEnabled()) return
        val caps = GLContext.getCapabilities()
        if (!caps.OpenGL20) return
        if (!compiled || filesGeneration != AssetSource.generation()) {
            compile()
            if (disabled) return
        }
        if (missingFiles) return

        INTS.clear()
        GL11.glGetInteger(GL11.GL_VIEWPORT, INTS)
        viewX = INTS.get(0)
        viewY = INTS.get(1)
        viewW = INTS.get(2)
        viewH = INTS.get(3)
        if (viewW < 16 || viewH < 16) return

        val gl30 = caps.OpenGL30
        val drawFb = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING)
        val readFb = if (gl30) GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING) else drawFb
        val program = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM)
        val activeUnit = GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE)
        val scissor = GL11.glIsEnabled(GL11.GL_SCISSOR_TEST)
        val previousCopy = copy
        val check = checkFrames > 0 || previousCopy == null || previousCopy.framebufferWidth != viewW || previousCopy.framebufferHeight != viewH
        if (check) {
            var errors = 0
            while (errors < 16 && GL11.glGetError() != GL11.GL_NO_ERROR) errors++
        }
        try {
            if (scissor) GL11.glDisable(GL11.GL_SCISSOR_TEST)
            GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit)
            GlStateManager.disableBlend()
            ensureTargets(viewW, viewH)
            val sharp = copy!!
            if (gl30) {
                GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, readFb)
                GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, sharp.framebufferObject)
                GL30.glBlitFramebuffer(
                    viewX, viewY, viewX + viewW, viewY + viewH,
                    0, 0, viewW, viewH, GL11.GL_COLOR_BUFFER_BIT, GL11.GL_NEAREST
                )
            } else {
                OpenGlHelper.glBindFramebuffer(OpenGlHelper.GL_FRAMEBUFFER, drawFb)
                GlStateManager.bindTexture(sharp.framebufferTexture)
                GL11.glCopyTexSubImage2D(GL11.GL_TEXTURE_2D, 0, 0, 0, viewX, viewY, viewW, viewH)
            }
            val spread = Math.max(0.6f, px / 1.9f)
            GL20.glUseProgram(downProgram)
            GL20.glUniform2f(downTexel, 1.0f / sharp.framebufferTextureWidth, 1.0f / sharp.framebufferTextureHeight)
            pass(half!!, sharp)
            GL20.glUseProgram(blurProgram)
            blur(spread)
            blur(spread * 2.0f)
        } catch (e: RuntimeException) {
            disable("glass setup failed", e)
            return
        } finally {
            bindFramebuffers(drawFb, readFb, gl30)
            GlStateManager.viewport(viewX, viewY, viewW, viewH)
            GL20.glUseProgram(program)
            GlStateManager.setActiveTexture(activeUnit)
            if (scissor) GL11.glEnable(GL11.GL_SCISSOR_TEST)
            GlStateManager.enableBlend()
            GlStateManager.disableDepth()
        }
        if (check) {
            val error = GL11.glGetError()
            if (error != GL11.GL_NO_ERROR) {
                disable("OpenGL error $error while capturing the screen", null)
                return
            }
            checkFrames--
        }
        ready = true
    }

    private fun blur(spread: Float) {
        val first = half!!
        val second = pong!!
        GL20.glUniform2f(blurDir, spread / first.framebufferTextureWidth, 0.0f)
        pass(second, first)
        GL20.glUniform2f(blurDir, 0.0f, spread / second.framebufferTextureHeight)
        pass(first, second)
    }

    @JvmStatic
    fun drawGlass(
        x: Float, y: Float, w: Float, h: Float, radius: Float,
        tint: Int, rim: Int, bevel: Float, refract: Float, alpha: Float
    ): Boolean {
        if (!ready || w <= 0.0f || h <= 0.0f || alpha <= 0.0f) return false
        val px = Ui.px
        val r = Math.max(0.5f, Math.min(radius, Math.min(w, h) / 2.0f))
        val activeUnit = GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE)
        GlStateManager.setActiveTexture(OpenGlHelper.lightmapTexUnit)
        val unit1 = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D)
        val sharp = copy!!
        GlStateManager.bindTexture(sharp.framebufferTexture)
        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit)
        glass!!.use(half!!, w, h, r, alpha)
        GL20.glUniform2f(uSharpScale, uScale(sharp), vScale(sharp))
        GL20.glUniform1f(uBevel, Math.max(1.0f, Math.min(bevel, r) * px))
        GL20.glUniform1f(uRefract, refract * px)
        GL20.glUniform1f(uHair, Math.max(1.0f, 0.85f * px))
        color(uTint, tint)
        color(uRim, rim)
        GL20.glUniform2f(uLight, lightX, lightY)
        quad(x, y, w, h, px)
        GL20.glUseProgram(Ui.outerProgram())
        GlStateManager.setActiveTexture(OpenGlHelper.lightmapTexUnit)
        GlStateManager.bindTexture(unit1)
        GlStateManager.setActiveTexture(activeUnit)
        return true
    }

    @JvmStatic
    fun drawWindow(x: Float, y: Float, w: Float, h: Float, radius: Float, alpha: Float): Boolean {
        if (!ready || w <= 0.0f || h <= 0.0f || alpha <= 0.0f) return false
        val activeUnit = GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE)
        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit)
        window!!.use(copy!!, w, h, Math.min(radius, Math.min(w, h) / 2.0f), alpha)
        quad(x, y, w, h, Ui.px)
        GL20.glUseProgram(Ui.outerProgram())
        GlStateManager.setActiveTexture(activeUnit)
        return true
    }

    private fun color(uniform: Int, color: Int) {
        GL20.glUniform4f(
            uniform, ColorUtil.red(color) / 255.0f, ColorUtil.green(color) / 255.0f,
            ColorUtil.blue(color) / 255.0f, ColorUtil.alpha(color) / 255.0f
        )
    }

    private fun quad(x: Float, y: Float, w: Float, h: Float, px: Float) {
        val m = 1.5f / px
        val cx = x + w / 2.0f
        val cy = y + h / 2.0f
        val tess = Tessellator.getInstance()
        val wr = tess.worldRenderer
        wr.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX)
        vertex(wr, x - m, y + h + m, cx, cy, px)
        vertex(wr, x + w + m, y + h + m, cx, cy, px)
        vertex(wr, x + w + m, y - m, cx, cy, px)
        vertex(wr, x - m, y - m, cx, cy, px)
        tess.draw()
    }

    private fun vertex(wr: WorldRenderer, x: Float, y: Float, cx: Float, cy: Float, px: Float) {
        wr.pos(x.toDouble(), y.toDouble(), 0.0).tex(((x - cx) * px).toDouble(), ((y - cy) * px).toDouble()).endVertex()
    }

    private fun pass(target: Framebuffer, source: Framebuffer) {
        target.bindFramebuffer(true)
        GlStateManager.bindTexture(source.framebufferTexture)
        val u = uScale(source).toDouble()
        val v = vScale(source).toDouble()
        val tess = Tessellator.getInstance()
        val wr = tess.worldRenderer
        wr.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX)
        wr.pos(0.0, 0.0, 0.0).tex(0.0, 0.0).endVertex()
        wr.pos(1.0, 0.0, 0.0).tex(u, 0.0).endVertex()
        wr.pos(1.0, 1.0, 0.0).tex(u, v).endVertex()
        wr.pos(0.0, 1.0, 0.0).tex(0.0, v).endVertex()
        tess.draw()
    }

    private fun uScale(fb: Framebuffer): Float = fb.framebufferWidth.toFloat() / fb.framebufferTextureWidth

    private fun vScale(fb: Framebuffer): Float = fb.framebufferHeight.toFloat() / fb.framebufferTextureHeight

    private fun bindFramebuffers(drawFb: Int, readFb: Int, gl30: Boolean) {
        if (gl30 && readFb != drawFb) {
            GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, readFb)
            GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, drawFb)
        } else {
            OpenGlHelper.glBindFramebuffer(OpenGlHelper.GL_FRAMEBUFFER, drawFb)
        }
    }

    private fun ensureTargets(w: Int, h: Int) {
        val previousCopy = copy
        if (previousCopy != null && previousCopy.framebufferWidth == w && previousCopy.framebufferHeight == h) return
        deleteTargets()
        FLOATS.clear()
        GL11.glGetFloat(GL11.GL_COLOR_CLEAR_VALUE, FLOATS)
        try {
            copy = target(w, h)
            half = target(Math.max(1, w / 2), Math.max(1, h / 2))
            pong = target(Math.max(1, w / 2), Math.max(1, h / 2))
        } finally {
            GlStateManager.clearColor(FLOATS.get(0), FLOATS.get(1), FLOATS.get(2), FLOATS.get(3))
            GlStateManager.disableDepth()
        }
        checkFrames = CHECKED_FRAMES
    }

    private fun target(w: Int, h: Int): Framebuffer {
        val fb = Framebuffer(w, h, false)
        fb.setFramebufferFilter(GL11.GL_LINEAR)
        GlStateManager.bindTexture(fb.framebufferTexture)
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE)
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE)
        return fb
    }

    private fun deleteTargets() {
        copy?.deleteFramebuffer()
        half?.deleteFramebuffer()
        pong?.deleteFramebuffer()
        pong = null
        half = null
        copy = null
    }

    @JvmStatic
    fun release() {
        ready = false
        if (copy == null && half == null && pong == null) return
        val gl30 = GLContext.getCapabilities().OpenGL30
        val drawFb = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING)
        val readFb = if (gl30) GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING) else drawFb
        try {
            deleteTargets()
        } finally {
            bindFramebuffers(drawFb, readFb, gl30)
        }
    }

    private fun compile() {
        if (compiled) {
            for (program in intArrayOf(downProgram, blurProgram, window?.id ?: 0, glass?.id ?: 0)) {
                if (program > 0) GL20.glDeleteProgram(program)
            }
            blurProgram = 0
            downProgram = 0
            glass = null
            window = null
            disabled = false
        }
        compiled = true
        filesGeneration = AssetSource.generation()
        missingFiles = ShaderFiles.text(PASS_VERT) == null || ShaderFiles.text(GLASS_FRAG) == null
        if (missingFiles) return

        val previousProgram = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM)
        try {
            downProgram = link(PASS_VERT, DOWN_FRAG)
            blurProgram = link(PASS_VERT, BLUR_FRAG)
            val windowProgram = link(SHAPE_VERT, WINDOW_FRAG)
            val glassProgram = link(SHAPE_VERT, GLASS_FRAG)
            if (downProgram == 0 || blurProgram == 0 || windowProgram == 0 || glassProgram == 0) {
                disable("glass shaders did not compile", null)
                return
            }
            downTexel = GL20.glGetUniformLocation(downProgram, "uTexel")
            blurDir = GL20.glGetUniformLocation(blurProgram, "uDir")
            window = ShapeProgram(windowProgram)
            glass = ShapeProgram(glassProgram)
            uSharpScale = GL20.glGetUniformLocation(glassProgram, "uSharpScale")
            uBevel = GL20.glGetUniformLocation(glassProgram, "uBevel")
            uRefract = GL20.glGetUniformLocation(glassProgram, "uRefract")
            uHair = GL20.glGetUniformLocation(glassProgram, "uHair")
            uTint = GL20.glGetUniformLocation(glassProgram, "uTint")
            uRim = GL20.glGetUniformLocation(glassProgram, "uRim")
            uLight = GL20.glGetUniformLocation(glassProgram, "uLight")
            GL20.glUseProgram(downProgram)
            GL20.glUniform1i(GL20.glGetUniformLocation(downProgram, "uTex"), 0)
            GL20.glUseProgram(blurProgram)
            GL20.glUniform1i(GL20.glGetUniformLocation(blurProgram, "uTex"), 0)
            GL20.glUseProgram(windowProgram)
            GL20.glUniform1i(GL20.glGetUniformLocation(windowProgram, "uBg"), 0)
            GL20.glUseProgram(glassProgram)
            GL20.glUniform1i(GL20.glGetUniformLocation(glassProgram, "uBg"), 0)
            GL20.glUniform1i(GL20.glGetUniformLocation(glassProgram, "uSharp"), 1)
        } catch (e: RuntimeException) {
            disable("glass shaders failed", e)
        } finally {
            GL20.glUseProgram(previousProgram)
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
            Core.LOG.warn("Glass shader failed to link: {}", GL20.glGetProgramInfoLog(p, 2048))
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
            Core.LOG.warn("Glass shader failed to compile: {}", GL20.glGetShaderInfoLog(s, 2048))
            return 0
        }
        return s
    }

    private fun disable(reason: String, error: Throwable?) {
        if (!disabled) {
            disabled = true
            val message = "Liquid glass disabled ({}); glass themes use plain translucent panels"
            if (error != null) {
                Core.LOG.warn(message, reason, error)
            } else {
                Core.LOG.warn(message, reason)
            }
        }
        ready = false
    }

    private class ShapeProgram(val id: Int) {
        private val viewport = GL20.glGetUniformLocation(id, "uViewport")
        private val uvScale = GL20.glGetUniformLocation(id, "uUvScale")
        private val alpha = GL20.glGetUniformLocation(id, "uAlpha")
        private val halfSize = GL20.glGetUniformLocation(id, "uHalf")
        private val radius = GL20.glGetUniformLocation(id, "uRadius")

        fun use(source: Framebuffer, w: Float, h: Float, r: Float, a: Float) {
            val px = Ui.px
            GL20.glUseProgram(id)
            GL20.glUniform4f(viewport, viewX.toFloat(), viewY.toFloat(), viewW.toFloat(), viewH.toFloat())
            GL20.glUniform2f(uvScale, uScale(source), vScale(source))
            GL20.glUniform1f(alpha, a)
            GL20.glUniform2f(halfSize, w * px / 2.0f, h * px / 2.0f)
            GL20.glUniform1f(radius, r * px)
            GlStateManager.bindTexture(source.framebufferTexture)
        }
    }
}
