/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.sky

import net.minecraft.client.Minecraft
import net.minecraft.client.multiplayer.WorldClient
import net.minecraft.client.renderer.GlStateManager
import net.minecraft.client.renderer.OpenGlHelper
import net.minecraft.client.renderer.Tessellator
import net.minecraft.client.renderer.vertex.DefaultVertexFormats
import net.minecraft.client.shader.Framebuffer
import net.minecraft.util.ResourceLocation
import org.lwjgl.BufferUtils
import org.lwjgl.opengl.GL11
import org.lwjgl.opengl.GL20
import org.lwjgl.opengl.GL30
import org.lwjgl.opengl.GLContext
import org.lwjgl.util.glu.Project
import xyz.zywl.visuals.render.ColorUtil
import java.nio.Buffer

internal class SkyRenderer {
    private val shaders = SkyShaders()
    private val ints = BufferUtils.createIntBuffer(16)
    private val floats = BufferUtils.createFloatBuffer(16)
    private var lowRes: Framebuffer? = null
    private var savedProgram = 0
    private var savedCull = false
    private var thumbs: Framebuffer? = null
    private var thumbW = 0
    private var thumbH = 0
    private var thumbRows = 0

    fun shaders(): SkyShaders = shaders

    fun begin(blend: Boolean) {
        savedProgram = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM)
        savedCull = GL11.glIsEnabled(GL11.GL_CULL_FACE)
        GlStateManager.disableCull()
        GlStateManager.disableAlpha()
        GlStateManager.depthMask(false)
        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit)
        SkyRenderer.blend(blend)
    }

    fun end() {
        GL20.glUseProgram(savedProgram)
        if (savedCull) GlStateManager.enableCull() else GlStateManager.disableCull()
        GlStateManager.enableAlpha()
        GlStateManager.depthMask(true)
        GlStateManager.disableBlend()
        GlStateManager.enableTexture2D()
        GlStateManager.enableFog()
        GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f)
    }

    fun restoreProgram() {
        GL20.glUseProgram(savedProgram)
    }

    fun draw(style: SkyStyle, f: Frame, alpha: Float): Boolean {
        val p = shaders.get(style) ?: return false
        f.prepare?.apply(style, f)
        val texture = if (style == SkyStyle.CUSTOM_IMAGE && f.image >= 0) f.image else shaders.noiseTexture()
        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit)
        GlStateManager.bindTexture(texture)
        GL20.glUseProgram(p.id)
        GL20.glUniform1i(p.noise, 0)
        GL20.glUniform1i(p.image, 0)
        GL20.glUniform1f(p.time, f.time)
        GL20.glUniform1f(p.detail, f.detail)
        GL20.glUniform1f(p.scale, f.scale)
        color3(p.colA, if (f.useStyleColors) style.colorA else f.colA)
        color3(p.colB, if (f.useStyleColors) style.colorB else f.colB)
        GL20.glUniform3f(p.parallax, f.parallaxX, f.parallaxY, f.parallaxZ)
        GL20.glUniform1f(p.clouds, f.clouds)
        GL20.glUniform1f(p.sunOwn, f.sunOwn)
        GL20.glUniform1f(p.rain, f.rain)
        GL20.glUniform1f(p.flash, f.flash)
        GL20.glUniform3f(p.flashDir, f.flashX, f.flashY, f.flashZ)
        GL20.glUniform1f(p.stars, f.stars)
        GL20.glUniform1f(p.twinkle, f.twinkle)
        color3(p.starCol, f.starColor)
        val heads = f.meteorHeads
        if (heads != null) {
            val tails = f.meteorTails!!
            for (i in 0 until 4) {
                val base = i * 4
                GL20.glUniform4f(p.meteorA[i], heads[base], heads[base + 1], heads[base + 2], heads[base + 3])
                GL20.glUniform4f(p.meteorB[i], tails[base], tails[base + 1], tails[base + 2], tails[base + 3])
            }
        }
        GL20.glUniform1f(p.bright, f.brightness)
        GL20.glUniform1f(p.sat, f.saturation)
        GL20.glUniform1f(p.alpha, alpha)
        GL20.glUniform2f(p.spin, Math.cos(f.spin.toDouble()).toFloat(), Math.sin(f.spin.toDouble()).toFloat())
        GL20.glUniform1f(p.custom, f.custom)
        GL20.glUniform1f(p.hasImage, if (f.image >= 0) 1.0f else 0.0f)
        val options = f.options
        val o = if (options != null) options.of(style) else NO_OPTIONS
        GL20.glUniform4f(p.optA, o[0], o[1], o[2], o[3])
        GL20.glUniform4f(p.optB, o[4], o[5], o[6], o[7])
        GL20.glUniform1f(p.beat, f.beat)
        GL20.glUniform3f(p.look, f.lookX, f.lookY, f.lookZ)
        GL20.glUniform1f(p.contrast, f.contrast)
        drawBox()
        return true
    }

    fun drawLowRes(from: SkyStyle?, to: SkyStyle, mix: Float, f: Frame, alpha: Float, scale: Float): Boolean {
        if (!OpenGlHelper.isFramebufferEnabled() || shaders.composite() == 0) return false
        (ints as Buffer).clear()
        GL11.glGetInteger(GL11.GL_VIEWPORT, ints)
        val vx = ints.get(0)
        val vy = ints.get(1)
        val vw = ints.get(2)
        val vh = ints.get(3)
        if (vw < 16 || vh < 16) return false

        val w = Math.max(16, Math.round(vw.toFloat() * scale))
        val h = Math.max(16, Math.round(vh.toFloat() * scale))
        val gl30 = GLContext.getCapabilities().OpenGL30
        val drawFb = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING)
        val readFb = if (gl30) GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING) else drawFb
        val drawn: Boolean
        try {
            ensureLowRes(w, h)
            lowRes!!.bindFramebuffer(true)
            blend(false)
            drawn = draw(from ?: to, f, 1.0f)
            if (drawn && from != null && mix > 0.0f) {
                blend(true)
                draw(to, f, mix)
            }
        } finally {
            bindFramebuffers(drawFb, readFb, gl30)
            GlStateManager.viewport(vx, vy, vw, vh)
        }
        if (!drawn) return false

        blend(alpha < 1.0f)
        GL20.glUseProgram(shaders.composite())
        GL20.glUniform1i(shaders.compositeTexLocation(), 0)
        GL20.glUniform1f(shaders.compositeAlphaLocation(), alpha)
        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit)
        val target = lowRes!!
        GlStateManager.bindTexture(target.framebufferTexture)
        val u = target.framebufferWidth.toFloat() / target.framebufferTextureWidth.toFloat()
        val v = target.framebufferHeight.toFloat() / target.framebufferTextureHeight.toFloat()
        val tess = Tessellator.getInstance()
        val wr = tess.worldRenderer
        wr.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX)
        wr.pos(-1.0, -1.0, 0.0).tex(0.0, 0.0).endVertex()
        wr.pos(1.0, -1.0, 0.0).tex(u.toDouble(), 0.0).endVertex()
        wr.pos(1.0, 1.0, 0.0).tex(u.toDouble(), v.toDouble()).endVertex()
        wr.pos(-1.0, 1.0, 0.0).tex(0.0, v.toDouble()).endVertex()
        tess.draw()
        return true
    }

    private fun ensureLowRes(w: Int, h: Int) {
        val current = lowRes
        if (current != null && current.framebufferWidth == w && current.framebufferHeight == h) return
        (floats as Buffer).clear()
        GL11.glGetFloat(GL11.GL_COLOR_CLEAR_VALUE, floats)
        val depth = GL11.glIsEnabled(GL11.GL_DEPTH_TEST)
        try {
            if (current == null) {
                lowRes = Framebuffer(w, h, false)
            } else {
                current.createBindFramebuffer(w, h)
            }
            lowRes!!.setFramebufferFilter(GL11.GL_LINEAR)
        } finally {
            GlStateManager.clearColor(floats.get(0), floats.get(1), floats.get(2), floats.get(3))
            if (depth) GlStateManager.enableDepth() else GlStateManager.disableDepth()
        }
    }

    fun drawVanillaSunMoon(mc: Minecraft, world: WorldClient, partialTicks: Float) {
        GlStateManager.enableTexture2D()
        GlStateManager.enableBlend()
        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ONE, GL11.GL_ZERO)
        GlStateManager.pushMatrix()
        GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f - world.getRainStrength(partialTicks))
        GlStateManager.rotate(-90.0f, 0.0f, 1.0f, 0.0f)
        GlStateManager.rotate(world.getCelestialAngle(partialTicks) * 360.0f, 1.0f, 0.0f, 0.0f)
        val tess = Tessellator.getInstance()
        val wr = tess.worldRenderer
        var size = 30.0
        mc.textureManager.bindTexture(SUN)
        wr.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX)
        wr.pos(-size, 100.0, -size).tex(0.0, 0.0).endVertex()
        wr.pos(size, 100.0, -size).tex(1.0, 0.0).endVertex()
        wr.pos(size, 100.0, size).tex(1.0, 1.0).endVertex()
        wr.pos(-size, 100.0, size).tex(0.0, 1.0).endVertex()
        tess.draw()

        size = 20.0
        mc.textureManager.bindTexture(MOON)
        val phase = world.getMoonPhase()
        val col = phase % 4
        val row = phase / 4 % 2
        val u0 = col.toDouble() / 4.0
        val v0 = row.toDouble() / 2.0
        val u1 = (col + 1).toDouble() / 4.0
        val v1 = (row + 1).toDouble() / 2.0
        wr.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX)
        wr.pos(-size, -100.0, size).tex(u1, v1).endVertex()
        wr.pos(size, -100.0, size).tex(u0, v1).endVertex()
        wr.pos(size, -100.0, -size).tex(u0, v0).endVertex()
        wr.pos(-size, -100.0, -size).tex(u1, v0).endVertex()
        tess.draw()
        GlStateManager.popMatrix()
        GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f)
    }

    fun drawPreview(style: SkyStyle, f: Frame, yaw: Float, pitch: Float): Boolean {
        (ints as Buffer).clear()
        GL11.glGetInteger(GL11.GL_VIEWPORT, ints)
        val aspect = ints.get(2).toFloat() / Math.max(1, ints.get(3)).toFloat()
        val program = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM)
        GlStateManager.matrixMode(GL11.GL_PROJECTION)
        GlStateManager.pushMatrix()
        GlStateManager.loadIdentity()
        Project.gluPerspective(75.0f, aspect, 0.05f, 100.0f)
        GlStateManager.matrixMode(GL11.GL_MODELVIEW)
        GlStateManager.pushMatrix()
        GlStateManager.loadIdentity()
        GlStateManager.rotate(pitch - 22.0f, 1.0f, 0.0f, 0.0f)
        GlStateManager.rotate(yaw, 0.0f, 1.0f, 0.0f)
        GlStateManager.depthMask(false)
        try {
            return draw(style, f, 1.0f)
        } finally {
            GL20.glUseProgram(program)
            GlStateManager.depthMask(true)
            GlStateManager.matrixMode(GL11.GL_PROJECTION)
            GlStateManager.popMatrix()
            GlStateManager.matrixMode(GL11.GL_MODELVIEW)
            GlStateManager.popMatrix()
        }
    }

    fun drawThumbnails(styles: Array<SkyStyle>, views: FloatArray, w: Int, h: Int, f: Frame): Boolean {
        if (!OpenGlHelper.isFramebufferEnabled() || w < 4 || h < 4) return false
        val rows = (styles.size + THUMB_COLS - 1) / THUMB_COLS
        (ints as Buffer).clear()
        GL11.glGetInteger(GL11.GL_VIEWPORT, ints)
        val vx = ints.get(0)
        val vy = ints.get(1)
        val vw = ints.get(2)
        val vh = ints.get(3)
        val gl30 = GLContext.getCapabilities().OpenGL30
        val drawFb = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING)
        val readFb = if (gl30) GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING) else drawFb
        val program = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM)
        val scissor = GL11.glIsEnabled(GL11.GL_SCISSOR_TEST)
        val depth = GL11.glIsEnabled(GL11.GL_DEPTH_TEST)
        val cull = GL11.glIsEnabled(GL11.GL_CULL_FACE)
        val alphaTest = GL11.glIsEnabled(GL11.GL_ALPHA_TEST)
        GlStateManager.matrixMode(GL11.GL_PROJECTION)
        GlStateManager.pushMatrix()
        GlStateManager.matrixMode(GL11.GL_MODELVIEW)
        GlStateManager.pushMatrix()
        try {
            if (scissor) GL11.glDisable(GL11.GL_SCISSOR_TEST)
            ensureThumbs(w, h, rows)
            thumbs!!.bindFramebuffer(false)
            GlStateManager.disableBlend()
            GlStateManager.disableCull()
            GlStateManager.disableAlpha()
            GlStateManager.disableDepth()
            GlStateManager.depthMask(false)
            for (i in styles.indices) {
                GlStateManager.viewport(i % THUMB_COLS * w, i / THUMB_COLS * h, w, h)
                GlStateManager.matrixMode(GL11.GL_PROJECTION)
                GlStateManager.loadIdentity()
                Project.gluPerspective(78.0f, w.toFloat() / h.toFloat(), 0.05f, 100.0f)
                GlStateManager.matrixMode(GL11.GL_MODELVIEW)
                GlStateManager.loadIdentity()
                GlStateManager.rotate(-views[i * 2 + 1], 1.0f, 0.0f, 0.0f)
                GlStateManager.rotate(views[i * 2], 0.0f, 1.0f, 0.0f)
                val yaw = Math.toRadians(views[i * 2].toDouble()).toFloat()
                val pitch = Math.toRadians(views[i * 2 + 1].toDouble()).toFloat()
                f.lookX = (Math.sin(yaw.toDouble()) * Math.cos(pitch.toDouble())).toFloat()
                f.lookY = Math.sin(pitch.toDouble()).toFloat()
                f.lookZ = (-Math.cos(yaw.toDouble()) * Math.cos(pitch.toDouble())).toFloat()
                if (!draw(styles[i], f, 1.0f)) GL20.glUseProgram(program)
            }
        } finally {
            GL20.glUseProgram(program)
            bindFramebuffers(drawFb, readFb, gl30)
            GlStateManager.viewport(vx, vy, vw, vh)
            if (scissor) GL11.glEnable(GL11.GL_SCISSOR_TEST)
            GlStateManager.matrixMode(GL11.GL_PROJECTION)
            GlStateManager.popMatrix()
            GlStateManager.matrixMode(GL11.GL_MODELVIEW)
            GlStateManager.popMatrix()
            if (depth) GlStateManager.enableDepth() else GlStateManager.disableDepth()
            if (cull) GlStateManager.enableCull() else GlStateManager.disableCull()
            if (alphaTest) GlStateManager.enableAlpha() else GlStateManager.disableAlpha()
            GlStateManager.enableBlend()
            GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA)
            GlStateManager.depthMask(true)
            GlStateManager.enableTexture2D()
            GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f)
        }
        return true
    }

    private fun ensureThumbs(w: Int, h: Int, rows: Int) {
        val current = thumbs
        if (current != null && thumbW == w && thumbH == h && thumbRows == rows) return
        (floats as Buffer).clear()
        GL11.glGetFloat(GL11.GL_COLOR_CLEAR_VALUE, floats)
        val depth = GL11.glIsEnabled(GL11.GL_DEPTH_TEST)
        try {
            if (current == null) {
                thumbs = Framebuffer(w * THUMB_COLS, h * rows, false)
            } else {
                current.createBindFramebuffer(w * THUMB_COLS, h * rows)
            }
            thumbs!!.setFramebufferFilter(GL11.GL_LINEAR)
            thumbW = w
            thumbH = h
            thumbRows = rows
        } finally {
            GlStateManager.clearColor(floats.get(0), floats.get(1), floats.get(2), floats.get(3))
            if (depth) GlStateManager.enableDepth() else GlStateManager.disableDepth()
        }
    }

    fun thumbTexture(): Int = thumbs?.framebufferTexture ?: -1

    fun thumbUv(i: Int): FloatArray {
        val target = thumbs!!
        val tw = target.framebufferTextureWidth.toFloat()
        val th = target.framebufferTextureHeight.toFloat()
        val u0 = (i % THUMB_COLS * thumbW).toFloat() / tw
        val vBottom = (i / THUMB_COLS * thumbH).toFloat() / th
        return floatArrayOf(u0, vBottom + thumbH.toFloat() / th, u0 + thumbW.toFloat() / tw, vBottom)
    }

    fun releaseLowRes() {
        val target = lowRes ?: return
        val gl30 = GLContext.getCapabilities().OpenGL30
        val drawFb = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING)
        val readFb = if (gl30) GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING) else drawFb
        try {
            target.deleteFramebuffer()
            lowRes = null
        } finally {
            bindFramebuffers(drawFb, readFb, gl30)
        }
    }

    class Frame {
        @JvmField var time = 0.0f
        @JvmField var detail = 5.0f
        @JvmField var scale = 1.0f
        @JvmField var colA = -1
        @JvmField var colB = -1
        @JvmField var parallaxX = 0.0f
        @JvmField var parallaxY = 0.0f
        @JvmField var parallaxZ = 0.0f
        @JvmField var clouds = 1.0f
        @JvmField var sunOwn = 1.0f
        @JvmField var rain = 0.0f
        @JvmField var flash = 0.0f
        @JvmField var flashX = 0.0f
        @JvmField var flashY = 1.0f
        @JvmField var flashZ = 0.0f
        @JvmField var stars = 0.0f
        @JvmField var twinkle = 0.0f
        @JvmField var starColor = -1
        @JvmField var meteorHeads: FloatArray? = null
        @JvmField var meteorTails: FloatArray? = null
        @JvmField var brightness = 1.0f
        @JvmField var saturation = 1.0f
        @JvmField var spin = 0.0f
        @JvmField var custom = 0.0f
        @JvmField var image = -1
        @JvmField var useStyleColors = false
        @JvmField var beat = 0.0f
        @JvmField var contrast = 1.0f
        @JvmField var lookX = 0.0f
        @JvmField var lookY = 0.0f
        @JvmField var lookZ = -1.0f
        @JvmField var options: Options? = null
        @JvmField var prepare: Prepare? = null
    }

    fun interface Options {
        fun of(style: SkyStyle): FloatArray
    }

    fun interface Prepare {
        fun apply(style: SkyStyle, frame: Frame)
    }

    companion object {
        private val SUN = ResourceLocation("textures/environment/sun.png")
        private val MOON = ResourceLocation("textures/environment/moon_phases.png")
        private const val BOX = 10.0
        private val NO_OPTIONS = FloatArray(8)
        private const val THUMB_COLS = 8

        @JvmStatic
        fun blend(on: Boolean) {
            if (on) {
                GlStateManager.enableBlend()
                GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO)
            } else {
                GlStateManager.disableBlend()
            }
        }

        private fun color3(location: Int, argb: Int) {
            GL20.glUniform3f(
                location,
                ColorUtil.red(argb).toFloat() / 255.0f,
                ColorUtil.green(argb).toFloat() / 255.0f,
                ColorUtil.blue(argb).toFloat() / 255.0f
            )
        }

        private fun drawBox() {
            val b = BOX
            val tess = Tessellator.getInstance()
            val wr = tess.worldRenderer
            wr.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION)
            wr.pos(b, -b, -b).endVertex()
            wr.pos(b, b, -b).endVertex()
            wr.pos(b, b, b).endVertex()
            wr.pos(b, -b, b).endVertex()
            wr.pos(-b, -b, b).endVertex()
            wr.pos(-b, b, b).endVertex()
            wr.pos(-b, b, -b).endVertex()
            wr.pos(-b, -b, -b).endVertex()
            wr.pos(-b, b, -b).endVertex()
            wr.pos(-b, b, b).endVertex()
            wr.pos(b, b, b).endVertex()
            wr.pos(b, b, -b).endVertex()
            wr.pos(-b, -b, b).endVertex()
            wr.pos(-b, -b, -b).endVertex()
            wr.pos(b, -b, -b).endVertex()
            wr.pos(b, -b, b).endVertex()
            wr.pos(b, -b, b).endVertex()
            wr.pos(b, b, b).endVertex()
            wr.pos(-b, b, b).endVertex()
            wr.pos(-b, -b, b).endVertex()
            wr.pos(-b, -b, -b).endVertex()
            wr.pos(-b, b, -b).endVertex()
            wr.pos(b, b, -b).endVertex()
            wr.pos(b, -b, -b).endVertex()
            tess.draw()
        }

        private fun bindFramebuffers(drawFb: Int, readFb: Int, gl30: Boolean) {
            if (gl30 && readFb != drawFb) {
                GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, readFb)
                GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, drawFb)
            } else {
                OpenGlHelper.glBindFramebuffer(OpenGlHelper.GL_FRAMEBUFFER, drawFb)
            }
        }
    }
}
