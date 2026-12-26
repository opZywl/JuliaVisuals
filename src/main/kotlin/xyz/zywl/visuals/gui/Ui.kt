/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.gui

import java.util.HashSet
import xyz.zywl.visuals.asset.AssetSource
import xyz.zywl.visuals.asset.ShaderFiles
import xyz.zywl.visuals.core.Core
import xyz.zywl.visuals.hud.HudGl
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Textures
import net.minecraft.client.Minecraft
import net.minecraft.client.renderer.GlStateManager
import net.minecraft.client.renderer.RenderHelper
import net.minecraft.client.renderer.Tessellator
import net.minecraft.client.renderer.WorldRenderer
import net.minecraft.client.renderer.vertex.DefaultVertexFormats
import net.minecraft.item.ItemStack
import org.lwjgl.BufferUtils
import org.lwjgl.opengl.GL11
import org.lwjgl.opengl.GL20
import org.lwjgl.opengl.GLContext

object Ui {
    @JvmField
    var px = 2.0f
    @JvmField
    var offsetY = 0.0f
    @JvmField
    var font: SmoothFont? = null
    @JvmField
    var bold: SmoothFont? = null
    @JvmField
    var heavy: SmoothFont? = null
    private var alpha = 1.0f
    private val ALPHA_STACK = FloatArray(32)
    private var alphaDepth = 0
    private val SCISSOR = FloatArray(64)
    private var scissorDepth = 0
    private var program = -1
    private var uHalf = 0
    private var uRadius = 0
    private var uBorder = 0
    private var uSoft = 0
    private var uChecker = 0
    private var uFade = 0
    private var imageProgram = -1
    private var uImageHalf = 0
    private var uImageRadius = 0
    private var uImageCenter = 0
    private var uImagePx = 0
    private var uImageFade = 0
    private var glintProgram = -1
    private var uGlintHalf = 0
    private var uGlintRadius = 0
    private var uGlintAxis = 0
    private var uGlintBand = 0
    private var uGlintFade = 0
    private var texProgram = -1
    private var uTexFade = 0
    private var fadeXProgram = -1
    private var uFadeX = 0
    private var fadeXOuter = 0
    private var fadeXOn = false
    private val FADE_OFF = floatArrayOf(-2000000.0f, -1000000.0f, 1000000.0f, 2000000.0f)
    private val FADE = FADE_OFF.clone()
    private var fadeOn = false
    private var fadeVersion = 0
    private var shapeFadeSent = -1
    private var imageFadeSent = -1
    private var glintFadeSent = -1
    private var texFadeSent = -1
    private var shadersAvailable: Boolean? = null
    private var outerProgram = 0
    private var outerScissor = false
    private val OUTER_SCISSOR_BOX = BufferUtils.createIntBuffer(16)
    private const val VERTEX = "gui/ui.vsh"
    private const val FRAGMENT = "gui/ui_shape.fsh"
    private const val IMAGE_VERTEX = "gui/ui_image.vsh"
    private const val IMAGE_FRAGMENT = "gui/ui_image.fsh"
    private const val TEX_FRAGMENT = "gui/ui_tex.fsh"
    private const val FADE_X_FRAGMENT = "gui/ui_fade_x.fsh"
    private const val GLINT_FRAGMENT = "gui/ui_glint.fsh"
    private const val ARC_FRAGMENT = "gui/ui_arc.fsh"
    private var arcProgram = -1
    private var uArcArc = 0
    private var uArcAngles = 0
    private var uArcRound = 0
    private var uArcFade = 0
    private var uArcPremul = 0
    private var arcFadeSent = -1
    private var uPremul = 0
    private var premul = false
    private var menuPx = -1.0f
    private var menuTextPx = -1.0f
    private val seenSizes = Array(3) { FloatArray(64) }
    private val seenCount = IntArray(3)
    private var filesGeneration = AssetSource.generation()
    private val SHADE_STACK = IntArray(8)
    private var shadeDepth = 0
    private var quickFrame = false
    private var imageHeld = false
    private var imageBound = false
    private val TRAILING_WHITESPACE = Regex("\\s+$")

    @JvmStatic
    fun premultiplied(on: Boolean) {
        premul = on
    }

    @JvmStatic
    fun arc(cx: Float, cy: Float, radius: Float, thickness: Float, startDeg: Float, sweepDeg: Float, roundEnds: Boolean, color: Int) {
        val c = fade(color)
        if ((c ushr 24) == 0 || thickness <= 0.0f || radius <= 0.0f || sweepDeg <= 0.0f) return
        if (arcProgram < 0) {
            arcProgram = compileWith(ARC_FRAGMENT, "Arc")
            if (arcProgram > 0) {
                uArcArc = GL20.glGetUniformLocation(arcProgram, "uArc")
                uArcAngles = GL20.glGetUniformLocation(arcProgram, "uAngles")
                uArcRound = GL20.glGetUniformLocation(arcProgram, "uRound")
                uArcFade = GL20.glGetUniformLocation(arcProgram, "uFade")
                uArcPremul = GL20.glGetUniformLocation(arcProgram, "uPremul")
                arcFadeSent = -1
            }
        }
        if (arcProgram <= 0) return
        GL20.glUseProgram(arcProgram)
        arcFadeSent = sendFade(uArcFade, arcFadeSent)
        GL20.glUniform1f(uArcPremul, if (premul) 1.0f else 0.0f)
        GL20.glUniform2f(uArcArc, radius * px, thickness * px / 2.0f)
        val start = Math.toRadians(((startDeg % 360.0f + 360.0f) % 360.0f).toDouble()).toFloat()
        GL20.glUniform2f(uArcAngles, start, Math.toRadians(Math.min(sweepDeg, 360.0f).toDouble()).toFloat())
        GL20.glUniform1f(uArcRound, if (roundEnds) 1.0f else 0.0f)
        val m = radius + thickness / 2.0f + 1.5f / px
        val wr = Tessellator.getInstance().worldRenderer
        wr.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX_COLOR)
        quad(wr, cx, cy, cx - m, cy - m, cx + m, cy + m, c, c, c, c)
        Tessellator.getInstance().draw()
        GL20.glUseProgram(outerProgram)
    }

    @JvmStatic
    fun line(x0: Float, y0: Float, x1: Float, y1: Float, thickness: Float, roundEnds: Boolean, color: Int) {
        val dx = x1 - x0
        val dy = y1 - y0
        val len = Math.sqrt((dx * dx + dy * dy).toDouble()).toFloat()
        if (len <= 0.0f || thickness <= 0.0f) {
            return
        }
        val cx = (x0 + x1) / 2.0f
        val cy = (y0 + y1) / 2.0f
        val w = if (roundEnds) len + thickness else len
        val deg = Math.toDegrees(Math.atan2(dy.toDouble(), dx.toDouble())).toFloat()
        GlStateManager.pushMatrix()
        GlStateManager.translate(cx, cy, 0.0f)
        if (deg != 0.0f) {
            GlStateManager.rotate(deg, 0.0f, 0.0f, 1.0f)
        }
        roundRect(-w / 2.0f, -thickness / 2.0f, w, thickness, if (roundEnds) thickness / 2.0f else 0.0f, color)
        GlStateManager.popMatrix()
    }

    private fun compileWith(fragment: String, what: String): Int {
        try {
            if (!GLContext.getCapabilities().OpenGL20) {
                return 0
            }
            val vs = shader(GL20.GL_VERTEX_SHADER, VERTEX)
            val fs = shader(GL20.GL_FRAGMENT_SHADER, fragment)
            if (vs == 0 || fs == 0) {
                return 0
            }
            val p = GL20.glCreateProgram()
            GL20.glAttachShader(p, vs)
            GL20.glAttachShader(p, fs)
            GL20.glLinkProgram(p)
            if (GL20.glGetProgrami(p, GL20.GL_LINK_STATUS) == 0) {
                Core.LOG.warn("{} shader failed to link: {}", what, GL20.glGetProgramInfoLog(p, 2048))
                return 0
            }
            return p
        } catch (e: RuntimeException) {
            Core.LOG.warn("{} shader unavailable", what, e)
            return 0
        }
    }

    @JvmStatic
    fun ensureFonts() {
        if (font == null) {
            val fonts = SmoothFont.createDefaults()
            font = fonts[0]
            bold = fonts[1]
            heavy = fonts[2]
        }
    }

    @JvmStatic
    fun setScale(pixelsPerUnit: Float, textPixelsPerUnit: Float) {
        px = pixelsPerUnit
        menuPx = pixelsPerUnit
        if (menuTextPx < 0.0f || font == null) {
            menuTextPx = textPixelsPerUnit
            return
        }
        if (Math.abs(textPixelsPerUnit - menuTextPx) <= 0.001f) return

        val fonts = arrayOf(font, bold, heavy)
        var built = false
        var ready = true
        for (f in fonts.indices) {
            for (i in 0 until seenCount[f]) {
                val p = SmoothFont.pixelSize(seenSizes[f][i], textPixelsPerUnit)
                if (fonts[f]!!.has(p)) continue
                if (!built) {
                    fonts[f]!!.warm(p)
                    built = true
                    continue
                }
                ready = false
            }
        }
        if (ready) {
            val old = menuTextPx
            menuTextPx = textPixelsPerUnit
            for (f in fonts.indices) {
                val keep = HashSet<Int>()
                for (i in 0 until seenCount[f]) {
                    keep.add(SmoothFont.pixelSize(seenSizes[f][i], textPixelsPerUnit))
                    keep.add(SmoothFont.pixelSize(seenSizes[f][i], old))
                }
                fonts[f]!!.retain(keep)
            }
        }
    }

    @JvmStatic
    fun endMenuScale() {
        menuPx = -1.0f
        menuTextPx = -1.0f
        seenCount[2] = 0
        seenCount[1] = 0
        seenCount[0] = 0
    }

    private fun textPx(): Float {
        return if (px == menuPx) menuTextPx else px
    }

    private fun noteSize(f: SmoothFont?, size: Float) {
        if (px != menuPx) {
            return
        }
        val fi = if (f === font) 0 else if (f === bold) 1 else 2
        val arr = seenSizes[fi]
        val n = seenCount[fi]
        for (i in 0 until n) {
            if (arr[i] != size) continue
            return
        }
        if (n < arr.size) {
            arr[n] = size
            seenCount[fi] = n + 1
        }
    }

    @JvmStatic
    fun pushAlpha(a: Float) {
        ALPHA_STACK[alphaDepth++] = alpha
        alpha *= Math.max(0.0f, Math.min(1.0f, a))
    }

    @JvmStatic
    fun popAlpha() {
        alpha = ALPHA_STACK[--alphaDepth]
    }

    @JvmStatic
    fun pushAlphaAbsolute(a: Float) {
        ALPHA_STACK[alphaDepth++] = alpha
        alpha = Math.max(0.0f, Math.min(1.0f, a))
    }

    @JvmStatic
    fun alpha(): Float {
        return alpha
    }

    @JvmStatic
    fun resetStacks() {
        alpha = 1.0f
        alphaDepth = 0
        scissorDepth = 0
        if (fadeOn) {
            popFadeV()
        }
    }

    @JvmStatic
    fun pushFadeV(top: Float, fadeTop: Float, bottom: Float, fadeBottom: Float) {
        val displayHeight = Minecraft.getMinecraft().displayHeight.toFloat()
        val t = displayHeight - (top + offsetY) * px
        val b = displayHeight - (bottom + offsetY) * px
        FADE[0] = b
        FADE[1] = Math.max(b + 0.01f, b + Math.max(0.0f, fadeBottom) * px)
        FADE[3] = t
        FADE[2] = Math.min(t - 0.01f, t - Math.max(0.0f, fadeTop) * px)
        fadeOn = true
        fadeVersion++
    }

    @JvmStatic
    fun popFadeV() {
        System.arraycopy(FADE_OFF, 0, FADE, 0, 4)
        fadeOn = false
        ++fadeVersion
    }

    private fun sendFade(location: Int, sent: Int): Int {
        if (sent != fadeVersion) {
            GL20.glUniform4f(location, FADE[0], FADE[1], FADE[2], FADE[3])
        }
        return fadeVersion
    }

    private fun beginTextured(): Boolean {
        if (!fadeOn) {
            return false
        }
        if (texProgram < 0) {
            texProgram = compileTextured()
        }
        if (texProgram == 0) {
            return false
        }
        GL20.glUseProgram(texProgram)
        texFadeSent = sendFade(uTexFade, texFadeSent)
        return true
    }

    private fun endTextured(used: Boolean) {
        if (used) {
            GL20.glUseProgram(outerProgram)
        }
    }

    private fun checkFiles() {
        val g = AssetSource.generation()
        if (g == filesGeneration) {
            return
        }
        filesGeneration = g
        for (p in intArrayOf(program, imageProgram, glintProgram, texProgram, fadeXProgram, arcProgram)) {
            if (p <= 0) continue
            GL20.glDeleteProgram(p)
        }
        arcProgram = -1
        fadeXProgram = -1
        texProgram = -1
        glintProgram = -1
        imageProgram = -1
        program = -1
        arcFadeSent = -1
        texFadeSent = -1
        glintFadeSent = -1
        imageFadeSent = -1
        shapeFadeSent = -1
    }

    @JvmStatic
    fun beginFrame() {
        resetStacks()
        checkFiles()
        if (shadersAvailable == null) {
            shadersAvailable = GLContext.getCapabilities().OpenGL20
        }
        outerProgram = if (shadersAvailable != false) GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM) else 0
        outerScissor = GL11.glIsEnabled(GL11.GL_SCISSOR_TEST)
        OUTER_SCISSOR_BOX.clear()
        GL11.glGetInteger(GL11.GL_SCISSOR_BOX, OUTER_SCISSOR_BOX)
        quickFrame = false
        smoothShading()
    }

    private fun smoothShading() {
        val outer = HudGl.recordedShadeModel()
        if (shadeDepth < SHADE_STACK.size) {
            SHADE_STACK[shadeDepth] = outer
        }
        ++shadeDepth
        if (outer != GL11.GL_SMOOTH) {
            GlStateManager.shadeModel(GL11.GL_SMOOTH)
        }
    }

    private fun restoreShading() {
        if (shadeDepth <= 0) return
        shadeDepth--
        val outer = if (shadeDepth < SHADE_STACK.size) SHADE_STACK[shadeDepth] else GL11.GL_SMOOTH
        if (outer != GL11.GL_SMOOTH) GlStateManager.shadeModel(outer)
    }

    @JvmStatic
    fun beginFrameQuick(programInUse: Int) {
        resetStacks()
        checkFiles()
        if (shadersAvailable == null) {
            shadersAvailable = GLContext.getCapabilities().OpenGL20
        }
        outerProgram = if (shadersAvailable != false) programInUse else 0
        quickFrame = true
        smoothShading()
    }

    @JvmStatic
    fun endFrame() {
        resetStacks()
        if (!quickFrame) {
            restoreOuterScissor()
        }
        quickFrame = false
        if (shadersAvailable == true) {
            GL20.glUseProgram(outerProgram)
        }
        restoreShading()
    }

    @JvmStatic
    fun outerProgram(): Int {
        return outerProgram
    }

    @JvmStatic
    fun shadersWork(): Boolean {
        if (program < 0) {
            program = compile()
        }
        return program != 0
    }

    private fun restoreOuterScissor() {
        if (outerScissor) {
            GL11.glEnable(GL11.GL_SCISSOR_TEST)
            GL11.glScissor(OUTER_SCISSOR_BOX.get(0), OUTER_SCISSOR_BOX.get(1), OUTER_SCISSOR_BOX.get(2), OUTER_SCISSOR_BOX.get(3))
        } else {
            GL11.glDisable(GL11.GL_SCISSOR_TEST)
        }
    }

    private fun fade(color: Int): Int {
        return if (alpha >= 1.0f) color else ColorUtil.mulAlpha(color, alpha)
    }

    @JvmStatic
    fun rect(x: Float, y: Float, w: Float, h: Float, color: Int) {
        shape(x, y, w, h, 0.0f, 0.0f, 0.0f, 0.0f, color, color, color, color)
    }

    @JvmStatic
    fun roundRect(x: Float, y: Float, w: Float, h: Float, radius: Float, color: Int) {
        shape(x, y, w, h, radius, 0.0f, 0.0f, 0.0f, color, color, color, color)
    }

    @JvmStatic
    fun gradientV(x: Float, y: Float, w: Float, h: Float, radius: Float, top: Int, bottom: Int) {
        shape(x, y, w, h, radius, 0.0f, 0.0f, 0.0f, top, top, bottom, bottom)
    }

    @JvmStatic
    fun gradientH(x: Float, y: Float, w: Float, h: Float, radius: Float, left: Int, right: Int) {
        shape(x, y, w, h, radius, 0.0f, 0.0f, 0.0f, left, right, right, left)
    }

    @JvmStatic
    fun outline(x: Float, y: Float, w: Float, h: Float, radius: Float, thickness: Float, color: Int) {
        shape(x, y, w, h, radius, thickness, 0.0f, 0.0f, color, color, color, color)
    }

    @JvmStatic
    fun accentOutline(x: Float, y: Float, w: Float, h: Float, radius: Float, thickness: Float, color: Int) {
        val x0 = Math.round(x * px).toFloat() / px
        val x1 = Math.round((x + w) * px).toFloat() / px
        val y0 = Math.round((y + offsetY) * px).toFloat() / px - offsetY
        val y1 = Math.round((y + h + offsetY) * px).toFloat() / px - offsetY
        val t = Math.max(2.0f, Math.round(thickness * px).toFloat()) / px
        outline(x0, y0, x1 - x0, y1 - y0, radius, t, color or -0x1000000)
    }

    @JvmStatic
    fun outlineV(x: Float, y: Float, w: Float, h: Float, radius: Float, thickness: Float, top: Int, bottom: Int) {
        shape(x, y, w, h, radius, thickness, 0.0f, 0.0f, top, top, bottom, bottom)
    }

    @JvmStatic
    fun surface(x: Float, y: Float, w: Float, h: Float, radius: Float, fill: Int) {
        roundRect(x, y, w, h, radius, fill)
        if (Theme.GLASS) {
            outlineV(x, y, w, h, radius, 0.8f, ColorUtil.withAlpha(Theme.GLASS_RIM, 0.26f), ColorUtil.withAlpha(Theme.GLASS_RIM, 0.05f))
        }
    }

    @JvmStatic
    fun shadow(x: Float, y: Float, w: Float, h: Float, radius: Float, blur: Float, color: Int) {
        shape(x, y, w, h, radius, 0.0f, blur, 0.0f, color, color, color, color)
    }

    @JvmStatic
    fun circle(cx: Float, cy: Float, radius: Float, color: Int) {
        roundRect(cx - radius, cy - radius, radius * 2.0f, radius * 2.0f, radius, color)
    }

    @JvmStatic
    fun checker(x: Float, y: Float, w: Float, h: Float, radius: Float, cell: Float) {
        shape(x, y, w, h, radius, 0.0f, 0.0f, cell, -1, -1, -1, -1)
    }

    @JvmStatic
    fun hueStrip(x: Float, y: Float, w: Float, h: Float, radius: Float, vertical: Boolean) {
        if (!beginShape(x, y, w, h, radius, 0.0f, 0.0f, 0.0f)) {
            return
        }
        val wr = Tessellator.getInstance().worldRenderer
        wr.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX_COLOR)
        val cx = x + w / 2.0f
        val cy = y + h / 2.0f
        for (i in 0 until 6) {
            val c0 = fade(ColorUtil.hsv(i / 6.0f, 1.0f, 1.0f))
            val c1 = fade(ColorUtil.hsv((i + 1) / 6.0f, 1.0f, 1.0f))
            if (vertical) {
                val y0 = y + h * i / 6.0f
                val y1 = y + h * (i + 1) / 6.0f
                quad(wr, cx, cy, x, y0, x + w, y1, c0, c0, c1, c1)
                continue
            }
            val x0 = x + w * i / 6.0f
            val x1 = x + w * (i + 1) / 6.0f
            quad(wr, cx, cy, x0, y, x1, y + h, c0, c1, c1, c0)
        }
        Tessellator.getInstance().draw()
        endShape()
    }

    @JvmStatic
    fun svSquare(x: Float, y: Float, w: Float, h: Float, radius: Float, hue: Float) {
        val pure = ColorUtil.hsv(hue, 1.0f, 1.0f)
        gradientH(x, y, w, h, radius, -1, pure)
        gradientV(x, y, w, h, radius, 0, -16777216)
    }

    @JvmStatic
    fun glow(cx: Float, cy: Float, size: Float, color: Int) {
        if ((fade(color) ushr 24) == 0) {
            return
        }
        val c = fade(color)
        Textures.ensureLoaded()
        GlStateManager.enableTexture2D()
        GlStateManager.blendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE)
        GlStateManager.bindTexture(Textures.GLOW)
        val masked = beginTextured()
        val wr = Tessellator.getInstance().worldRenderer
        wr.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX_COLOR)
        val h = size / 2.0f
        val a = c ushr 24
        val r = (c shr 16) and 0xFF
        val g = (c shr 8) and 0xFF
        val b = c and 0xFF
        wr.pos((cx - h).toDouble(), (cy + h).toDouble(), 0.0).tex(0.0, 1.0).color(r, g, b, a).endVertex()
        wr.pos((cx + h).toDouble(), (cy + h).toDouble(), 0.0).tex(1.0, 1.0).color(r, g, b, a).endVertex()
        wr.pos((cx + h).toDouble(), (cy - h).toDouble(), 0.0).tex(1.0, 0.0).color(r, g, b, a).endVertex()
        wr.pos((cx - h).toDouble(), (cy - h).toDouble(), 0.0).tex(0.0, 0.0).color(r, g, b, a).endVertex()
        Tessellator.getInstance().draw()
        endTextured(masked)
        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA)
    }

    @JvmStatic
    fun image(texture: Int, x: Float, y: Float, w: Float, h: Float, u0: Float, v0: Float, u1: Float, v1: Float, color: Int) {
        val c = fade(color)
        if ((c ushr 24) == 0 || texture <= 0) {
            return
        }
        GlStateManager.enableTexture2D()
        GlStateManager.bindTexture(texture)
        val masked = beginTextured()
        val wr = Tessellator.getInstance().worldRenderer
        wr.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX_COLOR)
        val a = c ushr 24
        val r = (c shr 16) and 0xFF
        val g = (c shr 8) and 0xFF
        val b = c and 0xFF
        wr.pos(x.toDouble(), (y + h).toDouble(), 0.0).tex(u0.toDouble(), v1.toDouble()).color(r, g, b, a).endVertex()
        wr.pos((x + w).toDouble(), (y + h).toDouble(), 0.0).tex(u1.toDouble(), v1.toDouble()).color(r, g, b, a).endVertex()
        wr.pos((x + w).toDouble(), y.toDouble(), 0.0).tex(u1.toDouble(), v0.toDouble()).color(r, g, b, a).endVertex()
        wr.pos(x.toDouble(), y.toDouble(), 0.0).tex(u0.toDouble(), v0.toDouble()).color(r, g, b, a).endVertex()
        Tessellator.getInstance().draw()
        endTextured(masked)
    }

    @JvmStatic
    fun roundedImage(texture: Int, x: Float, y: Float, w: Float, h: Float, radius: Float, u0: Float, v0: Float, u1: Float, v1: Float, color: Int) {
        roundedImagePair(texture, x, y, w, h, radius, u0, v0, u1, v1, false, 0.0f, 0.0f, 0.0f, 0.0f, color)
    }

    @JvmStatic
    fun beginImageBatch() {
        imageHeld = true
        imageBound = false
    }

    @JvmStatic
    fun endImageBatch() {
        if (imageBound) {
            GL20.glUseProgram(outerProgram)
        }
        imageHeld = false
        imageBound = false
    }

    @JvmStatic
    fun roundedImagePair(texture: Int, x: Float, y: Float, w: Float, h: Float, radius: Float, u0: Float, v0: Float, u1: Float, v1: Float, second: Boolean, su0: Float, sv0: Float, su1: Float, sv1: Float, color: Int) {
        val c = fade(color)
        if ((c ushr 24) == 0 || texture <= 0 || w <= 0.0f || h <= 0.0f) {
            return
        }
        if (imageProgram < 0) {
            imageProgram = compileImage()
        }
        if (imageProgram == 0) {
            image(texture, x, y, w, h, u0, v0, u1, v1, color)
            if (second) {
                image(texture, x, y, w, h, su0, sv0, su1, sv1, color)
            }
            return
        }
        if (!imageHeld || !imageBound) {
            GL20.glUseProgram(imageProgram)
            imageBound = imageHeld
        }
        imageFadeSent = sendFade(uImageFade, imageFadeSent)
        GL20.glUniform2f(uImageCenter, (x + w / 2.0f), (y + h / 2.0f))
        GL20.glUniform1f(uImagePx, px)
        GL20.glUniform2f(uImageHalf, (w * px / 2.0f), (h * px / 2.0f))
        GL20.glUniform1f(uImageRadius, Math.min(radius * px, Math.min(w, h) * px / 2.0f))
        GlStateManager.enableTexture2D()
        GlStateManager.bindTexture(texture)
        val wr = Tessellator.getInstance().worldRenderer
        wr.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX_COLOR)
        val a = c ushr 24
        val r = (c shr 16) and 0xFF
        val g = (c shr 8) and 0xFF
        val b = c and 0xFF
        wr.pos(x.toDouble(), (y + h).toDouble(), 0.0).tex(u0.toDouble(), v1.toDouble()).color(r, g, b, a).endVertex()
        wr.pos((x + w).toDouble(), (y + h).toDouble(), 0.0).tex(u1.toDouble(), v1.toDouble()).color(r, g, b, a).endVertex()
        wr.pos((x + w).toDouble(), y.toDouble(), 0.0).tex(u1.toDouble(), v0.toDouble()).color(r, g, b, a).endVertex()
        wr.pos(x.toDouble(), y.toDouble(), 0.0).tex(u0.toDouble(), v0.toDouble()).color(r, g, b, a).endVertex()
        if (second) {
            wr.pos(x.toDouble(), (y + h).toDouble(), 0.0).tex(su0.toDouble(), sv1.toDouble()).color(r, g, b, a).endVertex()
            wr.pos((x + w).toDouble(), (y + h).toDouble(), 0.0).tex(su1.toDouble(), sv1.toDouble()).color(r, g, b, a).endVertex()
            wr.pos((x + w).toDouble(), y.toDouble(), 0.0).tex(su1.toDouble(), sv0.toDouble()).color(r, g, b, a).endVertex()
            wr.pos(x.toDouble(), y.toDouble(), 0.0).tex(su0.toDouble(), sv0.toDouble()).color(r, g, b, a).endVertex()
        }
        Tessellator.getInstance().draw()
        if (!imageHeld) {
            GL20.glUseProgram(outerProgram)
        }
    }

    @JvmStatic
    fun glint(x: Float, y: Float, w: Float, h: Float, radius: Float, color: Int, band: Float, halfWidth: Float, angle: Float, trail: Float) {
        val c = fade(color)
        if ((c ushr 24) == 0 || w <= 0.0f || h <= 0.0f || halfWidth <= 0.0f) {
            return
        }
        if (glintProgram < 0) {
            glintProgram = compileGlint()
        }
        if (glintProgram == 0) {
            return
        }
        GL20.glUseProgram(glintProgram)
        glintFadeSent = sendFade(uGlintFade, glintFadeSent)
        GL20.glUniform2f(uGlintHalf, (w * px / 2.0f), (h * px / 2.0f))
        GL20.glUniform1f(uGlintRadius, Math.min(radius * px, Math.min(w, h) * px / 2.0f))
        GL20.glUniform2f(uGlintAxis, Math.cos(angle.toDouble()).toFloat(), Math.sin(angle.toDouble()).toFloat())
        GL20.glUniform3f(uGlintBand, (band * px), (halfWidth * px), trail)
        val m = 1.5f / px
        val wr = Tessellator.getInstance().worldRenderer
        wr.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX_COLOR)
        quad(wr, x + w / 2.0f, y + h / 2.0f, x - m, y - m, x + w + m, y + h + m, c, c, c, c)
        Tessellator.getInstance().draw()
        GL20.glUseProgram(outerProgram)
    }

    private fun compileGlint(): Int {
        try {
            if (!GLContext.getCapabilities().OpenGL20) {
                return 0
            }
            val vs = shader(GL20.GL_VERTEX_SHADER, VERTEX)
            val fs = shader(GL20.GL_FRAGMENT_SHADER, GLINT_FRAGMENT)
            if (vs == 0 || fs == 0) {
                return 0
            }
            val p = GL20.glCreateProgram()
            GL20.glAttachShader(p, vs)
            GL20.glAttachShader(p, fs)
            GL20.glLinkProgram(p)
            if (GL20.glGetProgrami(p, GL20.GL_LINK_STATUS) == 0) {
                Core.LOG.warn("Glint shader failed to link: {}", GL20.glGetProgramInfoLog(p, 2048))
                return 0
            }
            uGlintHalf = GL20.glGetUniformLocation(p, "uHalf")
            uGlintRadius = GL20.glGetUniformLocation(p, "uRadius")
            uGlintAxis = GL20.glGetUniformLocation(p, "uAxis")
            uGlintBand = GL20.glGetUniformLocation(p, "uBand")
            uGlintFade = GL20.glGetUniformLocation(p, "uFade")
            glintFadeSent = -1
            return p
        } catch (e: RuntimeException) {
            Core.LOG.warn("Glint shader unavailable, no glint", e)
            return 0
        }
    }

    private fun compileImage(): Int {
        try {
            if (!GLContext.getCapabilities().OpenGL20) {
                return 0
            }
            val vs = shader(GL20.GL_VERTEX_SHADER, IMAGE_VERTEX)
            val fs = shader(GL20.GL_FRAGMENT_SHADER, IMAGE_FRAGMENT)
            if (vs == 0 || fs == 0) {
                return 0
            }
            val p = GL20.glCreateProgram()
            GL20.glAttachShader(p, vs)
            GL20.glAttachShader(p, fs)
            GL20.glLinkProgram(p)
            if (GL20.glGetProgrami(p, GL20.GL_LINK_STATUS) == 0) {
                Core.LOG.warn("Image shader failed to link: {}", GL20.glGetProgramInfoLog(p, 2048))
                return 0
            }
            uImageCenter = GL20.glGetUniformLocation(p, "uCenter")
            uImagePx = GL20.glGetUniformLocation(p, "uPx")
            uImageHalf = GL20.glGetUniformLocation(p, "uHalf")
            uImageRadius = GL20.glGetUniformLocation(p, "uRadius")
            uImageFade = GL20.glGetUniformLocation(p, "uFade")
            imageFadeSent = -1
            val previous = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM)
            GL20.glUseProgram(p)
            GL20.glUniform1i(GL20.glGetUniformLocation(p, "uTex"), 0)
            GL20.glUseProgram(previous)
            return p
        } catch (e: RuntimeException) {
            Core.LOG.warn("Image shader unavailable, using square corners", e)
            return 0
        }
    }

    @JvmStatic
    fun beginFadeX(left: Float, fadeLeft: Float, right: Float, fadeRight: Float): Boolean {
        if (fadeXProgram < 0) {
            fadeXProgram = compileFadeX()
        }
        if (fadeXProgram == 0) {
            return false
        }
        fadeXOuter = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM)
        GL20.glUseProgram(fadeXProgram)
        val a = if (fadeLeft > 0.0f) left else -2000000.0f
        val b = if (fadeLeft > 0.0f) left + fadeLeft else -1000000.0f
        val c = if (fadeRight > 0.0f) right - fadeRight else 1000000.0f
        val d = if (fadeRight > 0.0f) right else 2000000.0f
        GL20.glUniform4f(uFadeX, a, b, c, d)
        fadeXOn = true
        return true
    }

    @JvmStatic
    fun endFadeX() {
        if (fadeXOn) {
            GL20.glUseProgram(fadeXOuter)
            fadeXOn = false
        }
    }

    private fun compileFadeX(): Int {
        try {
            if (!GLContext.getCapabilities().OpenGL20) {
                return 0
            }
            val vs = shader(GL20.GL_VERTEX_SHADER, VERTEX)
            val fs = shader(GL20.GL_FRAGMENT_SHADER, FADE_X_FRAGMENT)
            if (vs == 0 || fs == 0) {
                return 0
            }
            val p = GL20.glCreateProgram()
            GL20.glAttachShader(p, vs)
            GL20.glAttachShader(p, fs)
            GL20.glLinkProgram(p)
            if (GL20.glGetProgrami(p, GL20.GL_LINK_STATUS) == 0) {
                Core.LOG.warn("Side fade shader failed to link: {}", GL20.glGetProgramInfoLog(p, 2048))
                return 0
            }
            uFadeX = GL20.glGetUniformLocation(p, "uFadeX")
            val previous = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM)
            GL20.glUseProgram(p)
            GL20.glUniform1i(GL20.glGetUniformLocation(p, "uTex"), 0)
            GL20.glUseProgram(previous)
            return p
        } catch (e: RuntimeException) {
            Core.LOG.warn("Side fade shader unavailable, long text in the chat's typing bar is cut without fading", e)
            return 0
        }
    }

    private fun compileTextured(): Int {
        try {
            if (!GLContext.getCapabilities().OpenGL20) {
                return 0
            }
            val vs = shader(GL20.GL_VERTEX_SHADER, VERTEX)
            val fs = shader(GL20.GL_FRAGMENT_SHADER, TEX_FRAGMENT)
            if (vs == 0 || fs == 0) {
                return 0
            }
            val p = GL20.glCreateProgram()
            GL20.glAttachShader(p, vs)
            GL20.glAttachShader(p, fs)
            GL20.glLinkProgram(p)
            if (GL20.glGetProgrami(p, GL20.GL_LINK_STATUS) == 0) {
                Core.LOG.warn("Fade shader failed to link: {}", GL20.glGetProgramInfoLog(p, 2048))
                return 0
            }
            uTexFade = GL20.glGetUniformLocation(p, "uFade")
            texFadeSent = -1
            val previous = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM)
            GL20.glUseProgram(p)
            GL20.glUniform1i(GL20.glGetUniformLocation(p, "uTex"), 0)
            GL20.glUseProgram(previous)
            return p
        } catch (e: RuntimeException) {
            Core.LOG.warn("Fade shader unavailable, lists' text is cut without fading", e)
            return 0
        }
    }

    private fun shape(x: Float, y: Float, w: Float, h: Float, radius: Float, border: Float, soft: Float, checker: Float, c00: Int, c10: Int, c11: Int, c01: Int) {
        if (w <= 0.0f || h <= 0.0f) {
            return
        }
        if (!beginShape(x, y, w, h, radius, border, soft, checker)) {
            fallback(x, y, w, h, border, soft, c00, c10, c11, c01)
            return
        }
        val m = soft * 2.0f + 1.5f / px
        val wr = Tessellator.getInstance().worldRenderer
        wr.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX_COLOR)
        quad(wr, x + w / 2.0f, y + h / 2.0f, x - m, y - m, x + w + m, y + h + m, fade(c00), fade(c10), fade(c11), fade(c01))
        Tessellator.getInstance().draw()
        endShape()
    }

    private fun quad(wr: WorldRenderer, cx: Float, cy: Float, x0: Float, y0: Float, x1: Float, y1: Float, c00: Int, c10: Int, c11: Int, c01: Int) {
        vertex(wr, x0, y1, (x0 - cx) * px, (y1 - cy) * px, c01)
        vertex(wr, x1, y1, (x1 - cx) * px, (y1 - cy) * px, c11)
        vertex(wr, x1, y0, (x1 - cx) * px, (y0 - cy) * px, c10)
        vertex(wr, x0, y0, (x0 - cx) * px, (y0 - cy) * px, c00)
    }

    private fun vertex(wr: WorldRenderer, x: Float, y: Float, u: Float, v: Float, c: Int) {
        wr.pos(x.toDouble(), y.toDouble(), 0.0).tex(u.toDouble(), v.toDouble()).color((c shr 16) and 0xFF, (c shr 8) and 0xFF, c and 0xFF, c ushr 24).endVertex()
    }

    private fun beginShape(x: Float, y: Float, w: Float, h: Float, radius: Float, border: Float, soft: Float, checker: Float): Boolean {
        if (program < 0) {
            program = compile()
        }
        if (program == 0) {
            return false
        }
        GL20.glUseProgram(program)
        shapeFadeSent = sendFade(uFade, shapeFadeSent)
        GL20.glUniform1f(uPremul, if (premul) 1.0f else 0.0f)
        GL20.glUniform2f(uHalf, (w * px / 2.0f), (h * px / 2.0f))
        GL20.glUniform1f(uRadius, Math.min(radius * px, Math.min(w, h) * px / 2.0f))
        GL20.glUniform1f(uBorder, (border * px))
        GL20.glUniform1f(uSoft, (soft * px))
        GL20.glUniform1f(uChecker, (checker * px))
        return true
    }

    private fun endShape() {
        GL20.glUseProgram(outerProgram)
    }

    private fun fallback(x: Float, y: Float, w: Float, h: Float, border: Float, soft: Float, c00: Int, c10: Int, c11: Int, c01: Int) {
        if (soft > 0.0f) {
            return
        }
        GlStateManager.disableTexture2D()
        val wr = Tessellator.getInstance().worldRenderer
        wr.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR)
        if (border > 0.0f) {
            val c = fade(c00)
            plain(wr, x, y, w, border, c)
            plain(wr, x, y + h - border, w, border, c)
            plain(wr, x, y, border, h, c)
            plain(wr, x + w - border, y, border, h, c)
        } else {
            wr.pos(x.toDouble(), (y + h).toDouble(), 0.0).color((fade(c01) shr 16) and 0xFF, (fade(c01) shr 8) and 0xFF, fade(c01) and 0xFF, fade(c01) ushr 24).endVertex()
            wr.pos((x + w).toDouble(), (y + h).toDouble(), 0.0).color((fade(c11) shr 16) and 0xFF, (fade(c11) shr 8) and 0xFF, fade(c11) and 0xFF, fade(c11) ushr 24).endVertex()
            wr.pos((x + w).toDouble(), y.toDouble(), 0.0).color((fade(c10) shr 16) and 0xFF, (fade(c10) shr 8) and 0xFF, fade(c10) and 0xFF, fade(c10) ushr 24).endVertex()
            wr.pos(x.toDouble(), y.toDouble(), 0.0).color((fade(c00) shr 16) and 0xFF, (fade(c00) shr 8) and 0xFF, fade(c00) and 0xFF, fade(c00) ushr 24).endVertex()
        }
        Tessellator.getInstance().draw()
        GlStateManager.enableTexture2D()
    }

    private fun plain(wr: WorldRenderer, x: Float, y: Float, w: Float, h: Float, c: Int) {
        val r = (c shr 16) and 0xFF
        val g = (c shr 8) and 0xFF
        val b = c and 0xFF
        val a = c ushr 24
        wr.pos(x.toDouble(), (y + h).toDouble(), 0.0).color(r, g, b, a).endVertex()
        wr.pos((x + w).toDouble(), (y + h).toDouble(), 0.0).color(r, g, b, a).endVertex()
        wr.pos((x + w).toDouble(), y.toDouble(), 0.0).color(r, g, b, a).endVertex()
        wr.pos(x.toDouble(), y.toDouble(), 0.0).color(r, g, b, a).endVertex()
    }

    private fun compile(): Int {
        try {
            if (!GLContext.getCapabilities().OpenGL20) {
                Core.LOG.warn("OpenGL 2.0 not available, GUI uses square corners")
                return 0
            }
            val vs = shader(GL20.GL_VERTEX_SHADER, VERTEX)
            val fs = shader(GL20.GL_FRAGMENT_SHADER, FRAGMENT)
            if (vs == 0 || fs == 0) {
                return 0
            }
            val p = GL20.glCreateProgram()
            GL20.glAttachShader(p, vs)
            GL20.glAttachShader(p, fs)
            GL20.glLinkProgram(p)
            if (GL20.glGetProgrami(p, GL20.GL_LINK_STATUS) == 0) {
                Core.LOG.warn("GUI shader failed to link: {}", GL20.glGetProgramInfoLog(p, 2048))
                return 0
            }
            uHalf = GL20.glGetUniformLocation(p, "uHalf")
            uRadius = GL20.glGetUniformLocation(p, "uRadius")
            uBorder = GL20.glGetUniformLocation(p, "uBorder")
            uSoft = GL20.glGetUniformLocation(p, "uSoft")
            uChecker = GL20.glGetUniformLocation(p, "uChecker")
            uFade = GL20.glGetUniformLocation(p, "uFade")
            uPremul = GL20.glGetUniformLocation(p, "uPremul")
            shapeFadeSent = -1
            return p
        } catch (e: RuntimeException) {
            Core.LOG.warn("GUI shader unavailable, using square corners", e)
            return 0
        }
    }

    private fun shader(type: Int, file: String): Int {
        val source = ShaderFiles.text(file)
        if (source == null) {
            return 0
        }
        val s = GL20.glCreateShader(type)
        GL20.glShaderSource(s, source)
        GL20.glCompileShader(s)
        if (GL20.glGetShaderi(s, GL20.GL_COMPILE_STATUS) == 0) {
            Core.LOG.warn("GUI shader failed to compile: {}", GL20.glGetShaderInfoLog(s, 2048))
            return 0
        }
        return s
    }

    @JvmStatic
    fun item(stack: ItemStack?, x: Float, y: Float, size: Float) {
        if (stack == null || alpha < 0.6f) {
            return
        }
        GlStateManager.pushMatrix()
        GlStateManager.translate(x, y, 0.0f)
        GlStateManager.scale((size / 16.0f), (size / 16.0f), 1.0f)
        GlStateManager.enableDepth()
        GlStateManager.enableRescaleNormal()
        RenderHelper.enableGUIStandardItemLighting()
        Minecraft.getMinecraft().renderItem.renderItemAndEffectIntoGUI(stack, 0, 0)
        RenderHelper.disableStandardItemLighting()
        GlStateManager.shadeModel(GL11.GL_SMOOTH)
        GlStateManager.disableRescaleNormal()
        GlStateManager.disableDepth()
        GlStateManager.popMatrix()
        GlStateManager.disableLighting()
        GlStateManager.disableAlpha()
        GlStateManager.enableBlend()
        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA)
        GlStateManager.enableTexture2D()
        GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f)
    }

    @JvmStatic
    fun text(s: String?, x: Float, y: Float, size: Float, color: Int) {
        draw(font, s, x, y, size, color)
    }

    @JvmStatic
    fun textBold(s: String?, x: Float, y: Float, size: Float, color: Int) {
        draw(bold, s, x, y, size, color)
    }

    private fun draw(f: SmoothFont?, s: String?, x: Float, y: Float, size: Float, color: Int) {
        noteSize(f, size)
        if (UiProbe.recording() && s!!.trim { it <= ' ' }.isNotEmpty()) {
            val lh = f!!.lineHeight(size, textPx())
            UiProbe.add(x, y + lh * 0.15f, f.width(TRAILING_WHITESPACE.replace(s, ""), size, textPx()), lh * 0.7f, s, true)
        }
        val masked = beginTextured()
        f!!.draw(s, x, y, size, textPx(), fade(color))
        endTextured(masked)
    }

    @JvmStatic
    fun registerControl(x: Float, y: Float, w: Float, h: Float, label: String?) {
        if (UiProbe.recording()) {
            UiProbe.add(x, y, w, h, label, false)
        }
    }

    @JvmStatic
    fun registerText(x: Float, y: Float, w: Float, h: Float, label: String?) {
        if (UiProbe.recording()) {
            UiProbe.add(x, y, w, h, label, true)
        }
    }

    @JvmStatic
    fun currentClip(): FloatArray? {
        if (scissorDepth == 0) {
            return null
        }
        val i = (scissorDepth - 1) * 4
        return floatArrayOf(SCISSOR[i], SCISSOR[i + 1], SCISSOR[i + 2], SCISSOR[i + 3])
    }

    @JvmStatic
    fun width(s: String?, size: Float): Float {
        val f = font
        noteSize(f, size)
        return f!!.width(s, size, textPx())
    }

    @JvmStatic
    fun widthBold(s: String?, size: Float): Float {
        val f = bold
        noteSize(f, size)
        return f!!.width(s, size, textPx())
    }

    @JvmStatic
    fun widthHeavy(s: String?, size: Float): Float {
        val f = heavy ?: bold
        noteSize(f, size)
        return f!!.width(s, size, textPx())
    }

    @JvmStatic
    fun lineHeight(size: Float): Float {
        val f = font
        noteSize(f, size)
        return f!!.lineHeight(size, textPx())
    }

    @JvmStatic
    fun textMiddle(s: String?, x: Float, cy: Float, size: Float, color: Int, isBold: Boolean) {
        val f = if (isBold) bold else font
        draw(f, s, x, cy - f!!.lineHeight(size, textPx()) / 2.0f, size, color)
    }

    @JvmStatic
    fun textMiddleHeavy(s: String?, x: Float, cy: Float, size: Float, color: Int) {
        val f = heavy ?: bold
        draw(f, s, x, cy - f!!.lineHeight(size, textPx()) / 2.0f, size, color)
    }

    @JvmStatic
    fun textHeavy(s: String?, x: Float, y: Float, size: Float, color: Int) {
        draw(heavy ?: bold, s, x, y, size, color)
    }

    @JvmStatic
    fun ellipsizeHeavy(s: String?, size: Float, maxWidth: Float): String {
        return ellipsizeWith(heavy ?: bold, s, size, maxWidth)
    }

    @JvmStatic
    fun ellipsize(s: String?, size: Float, maxWidth: Float, isBold: Boolean): String {
        return ellipsizeWith(if (isBold) bold else font, s, size, maxWidth)
    }

    private fun ellipsizeWith(f: SmoothFont?, s: String?, size: Float, maxWidth: Float): String {
        noteSize(f, size)
        val tp = textPx()
        if (f!!.width(s, size, tp) <= maxWidth) return s!!
        val text = s!!
        val dots = "…"
        for (n in text.length - 1 downTo 1) {
            val t = text.substring(0, n).trim { it <= ' ' } + dots
            if (f.width(t, size, tp) <= maxWidth) return t
        }
        return dots
    }

    @JvmStatic
    fun pushScissor(x: Float, y: Float, w: Float, h: Float) {
        val i = scissorDepth * 4
        if (scissorDepth > 0) {
            val p = i - 4
            val x1 = Math.max(x, SCISSOR[p])
            val y1 = Math.max(y, SCISSOR[p + 1])
            val x2 = Math.min(x + w, SCISSOR[p] + SCISSOR[p + 2])
            val y2 = Math.min(y + h, SCISSOR[p + 1] + SCISSOR[p + 3])
            SCISSOR[i] = x1
            SCISSOR[i + 1] = y1
            SCISSOR[i + 2] = Math.max(0.0f, x2 - x1)
            SCISSOR[i + 3] = Math.max(0.0f, y2 - y1)
        } else {
            SCISSOR[i] = x
            SCISSOR[i + 1] = y
            SCISSOR[i + 2] = w
            SCISSOR[i + 3] = h
        }
        scissorDepth++
        applyScissor()
    }

    @JvmStatic
    fun popScissor() {
        if (scissorDepth > 0) {
            --scissorDepth
        }
        applyScissor()
    }

    private fun applyScissor() {
        if (scissorDepth == 0) {
            restoreOuterScissor()
            return
        }
        val i = (scissorDepth - 1) * 4
        val displayHeight = Minecraft.getMinecraft().displayHeight
        val x0 = Math.floor((SCISSOR[i] * px).toDouble()).toInt()
        val y1 = Math.ceil(((SCISSOR[i + 1] + SCISSOR[i + 3] + offsetY) * px).toDouble()).toInt()
        val x1 = Math.ceil(((SCISSOR[i] + SCISSOR[i + 2]) * px).toDouble()).toInt()
        val y0 = Math.floor(((SCISSOR[i + 1] + offsetY) * px).toDouble()).toInt()
        GL11.glEnable(GL11.GL_SCISSOR_TEST)
        GL11.glScissor(x0, (displayHeight - y1), Math.max(0, x1 - x0), Math.max(0, y1 - y0))
    }

    @JvmStatic
    fun clippedOut(x: Float, y: Float, w: Float, h: Float): Boolean {
        if (scissorDepth == 0) {
            return false
        }
        val i = (scissorDepth - 1) * 4
        return x + w <= SCISSOR[i] || x >= SCISSOR[i] + SCISSOR[i + 2] || y + h <= SCISSOR[i + 1] || y >= SCISSOR[i + 1] + SCISSOR[i + 3]
    }

    @JvmStatic
    fun currentScissorPixels(): IntArray? {
        if (scissorDepth == 0) {
            return null
        }
        val i = (scissorDepth - 1) * 4
        val displayHeight = Minecraft.getMinecraft().displayHeight
        val x0 = Math.floor((SCISSOR[i] * px).toDouble()).toInt()
        val y1 = Math.ceil(((SCISSOR[i + 1] + SCISSOR[i + 3] + offsetY) * px).toDouble()).toInt()
        val x1 = Math.ceil(((SCISSOR[i] + SCISSOR[i + 2]) * px).toDouble()).toInt()
        val y0 = Math.floor(((SCISSOR[i + 1] + offsetY) * px).toDouble()).toInt()
        return intArrayOf(x0, displayHeight - y1, Math.max(0, x1 - x0), Math.max(0, y1 - y0))
    }
}
