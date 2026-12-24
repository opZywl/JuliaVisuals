/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.weapons

import net.minecraft.client.renderer.GlStateManager
import net.minecraft.client.renderer.OpenGlHelper
import net.minecraft.client.renderer.Tessellator
import net.minecraft.client.renderer.WorldRenderer
import net.minecraft.client.renderer.vertex.DefaultVertexFormats
import org.lwjgl.opengl.GL11
import org.lwjgl.opengl.GL20
import org.lwjgl.opengl.GLContext
import xyz.zywl.visuals.asset.AssetSource
import xyz.zywl.visuals.asset.ShaderFiles
import xyz.zywl.visuals.core.Core
import xyz.zywl.visuals.gui.Ui
import xyz.zywl.visuals.module.watermark.IslandGlass
import xyz.zywl.visuals.render.ColorUtil

internal object WheelShapes {
    const val FILL = 0
    const val BORDER = 1
    const val GLOW = 2
    const val GLASS = 3
    const val GLINT = 4
    const val FILL_BORDER = 5
    private const val VERTEX = "weapons/wheel.vsh"
    private const val FRAGMENT = "weapons/wheel.fsh"
    private var program = -1
    private var filesGeneration = -1
    private var uRing = 0
    private var uDir = 0
    private var uSinCos = 0
    private var uLift = 0
    private var uRound = 0
    private var uMode = 0
    private var uGlint = 0
    private var uTrail = 0
    private var uBg = 0
    private var uViewport = 0
    private var uUvScale = 0
    private var uUvMax = 0
    private var uTint = 0
    private var uBorderColor = 0
    private val BLUR = FloatArray(9)

    @JvmStatic
    fun ready(): Boolean {
        if (program < 0 || filesGeneration != AssetSource.generation()) {
            if (program > 0) GL20.glDeleteProgram(program)
            filesGeneration = AssetSource.generation()
            program = compile()
        }
        return program > 0
    }

    @JvmStatic
    fun draw(
        cx: Float, cy: Float, r0: Float, r1: Float, mid: Double, half: Double,
        gap: Float, round: Float, liftX: Float, liftY: Float, mode: Int, extra: Float, color: Int
    ) {
        val c = if (Ui.alpha() >= 1.0f) color else ColorUtil.mulAlpha(color, Ui.alpha())
        if ((c ushr 24) == 0 || r1 <= 0.0f || !ready()) return
        val px = Ui.px
        val whole = half <= 0.0 || half >= 3.141492653589793
        GL20.glUseProgram(program)
        val inner = Math.max(0.0f, r0)
        GL20.glUniform4f(uRing, inner * px, r1 * px, if (whole) 0.0f else half.toFloat(), gap / 2.0f * px)
        val dx = Math.sin(mid).toFloat()
        val dy = (-Math.cos(mid)).toFloat()
        GL20.glUniform2f(uDir, dx, dy)
        val sine = Math.sin(half).toFloat()
        GL20.glUniform2f(uSinCos, sine, Math.cos(half).toFloat())
        GL20.glUniform2f(uLift, liftX * px, liftY * px)
        val wallRound = (r1 - inner) / 2.0f
        val maxRound = if (whole) wallRound else Math.min(wallRound, r1 * sine)
        GL20.glUniform1f(uRound, Math.max(0.0f, Math.min(round, maxRound - 0.5f)) * px)
        GL20.glUniform4f(uMode, mode.toFloat(), Math.max(0.5f, extra) * px, 0.0f, 0.0f)
        val margin = (if (mode == GLOW) extra else 0.0f) + 2.0f / px

        var x0: Float
        var y0: Float
        var x1: Float
        var y1: Float
        if (whole) {
            x0 = -r1
            y0 = -r1
            x1 = r1
            y1 = r1
        } else {
            x0 = Float.MAX_VALUE
            y0 = Float.MAX_VALUE
            x1 = -Float.MAX_VALUE
            y1 = -Float.MAX_VALUE
            val radii = floatArrayOf(inner, r1)
            for (k in 0..8) {
                val a = mid - half + 2.0 * half * k / 8.0
                val sx = Math.sin(a).toFloat()
                val sy = (-Math.cos(a)).toFloat()
                for (r in radii) {
                    x0 = Math.min(x0, sx * r)
                    x1 = Math.max(x1, sx * r)
                    y0 = Math.min(y0, sy * r)
                    y1 = Math.max(y1, sy * r)
                }
            }
            val bulge = r1 * (1.0f - Math.cos(half / 8.0).toFloat()) + 1.0f
            x0 -= bulge
            y0 -= bulge
            x1 += bulge
            y1 += bulge
        }
        val wr = Tessellator.getInstance().worldRenderer
        wr.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX_COLOR)
        x0 += liftX - margin
        y1 += liftY + margin
        vertex(wr, cx, cy, x0, y1, px, c)
        x1 += liftX + margin
        vertex(wr, cx, cy, x1, y1, px, c)
        y0 += liftY - margin
        vertex(wr, cx, cy, x1, y0, px, c)
        vertex(wr, cx, cy, x0, y0, px, c)
        Tessellator.getInstance().draw()
        GL20.glUseProgram(Ui.outerProgram())
    }

    private fun vertex(wr: WorldRenderer, cx: Float, cy: Float, lx: Float, ly: Float, px: Float, c: Int) {
        wr.pos((cx + lx).toDouble(), (cy + ly).toDouble(), 0.0).tex((lx * px).toDouble(), (ly * px).toDouble())
            .color((c shr 16) and 0xFF, (c shr 8) and 0xFF, c and 0xFF, c ushr 24).endVertex()
    }

    @JvmStatic
    fun fillBorder(
        cx: Float, cy: Float, r0: Float, r1: Float, mid: Double, half: Double,
        gap: Float, round: Float, liftX: Float, liftY: Float, fill: Int, width: Float, border: Int
    ) {
        if (!ready()) return
        val b = if (Ui.alpha() >= 1.0f) border else ColorUtil.mulAlpha(border, Ui.alpha())
        if ((b ushr 24) == 0) {
            draw(cx, cy, r0, r1, mid, half, gap, round, liftX, liftY, FILL, 0.0f, fill)
            return
        }
        GL20.glUseProgram(program)
        rgba(uBorderColor, b)
        val f = if ((fill ushr 24) == 0) (fill and 0xFFFFFF) or 0x1000000 else fill
        draw(cx, cy, r0, r1, mid, half, gap, round, liftX, liftY, FILL_BORDER, width, f)
    }

    @JvmStatic
    fun glint(
        cx: Float, cy: Float, r0: Float, r1: Float, mid: Double, half: Double,
        gap: Float, round: Float, band: Float, halfWidth: Float, angle: Float, trail: Float, color: Int
    ) {
        if (!ready() || halfWidth <= 0.0f) return
        GL20.glUseProgram(program)
        GL20.glUniform4f(uGlint, Math.cos(angle.toDouble()).toFloat(), Math.sin(angle.toDouble()).toFloat(), band, halfWidth)
        GL20.glUniform1f(uTrail, trail)
        draw(cx, cy, r0, r1, mid, half, gap, round, 0.0f, 0.0f, GLINT, 0.0f, color)
    }

    @JvmStatic
    fun glass(
        cx: Float, cy: Float, r0: Float, r1: Float, mid: Double, half: Double,
        gap: Float, round: Float, liftX: Float, liftY: Float, tint: Int, alpha: Float
    ): Boolean {
        if (!ready() || !IslandGlass.blurSource(BLUR)) return false
        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit)
        GlStateManager.enableTexture2D()
        GL20.glUseProgram(program)
        GlStateManager.bindTexture(BLUR[0].toInt())
        GL20.glUniform4f(uViewport, BLUR[1], BLUR[2], BLUR[3], BLUR[4])
        GL20.glUniform2f(uUvScale, BLUR[5], BLUR[6])
        GL20.glUniform2f(uUvMax, BLUR[7], BLUR[8])
        rgba(uTint, tint)
        val color = ColorUtil.withAlpha(-1, Math.max(0.0f, Math.min(1.0f, alpha)))
        draw(cx, cy, r0, r1, mid, half, gap, round, liftX, liftY, GLASS, 0.0f, color)
        return true
    }

    private fun rgba(location: Int, color: Int) {
        GL20.glUniform4f(
            location, ColorUtil.red(color) / 255.0f, ColorUtil.green(color) / 255.0f,
            ColorUtil.blue(color) / 255.0f, ColorUtil.alpha(color) / 255.0f
        )
    }

    private fun compile(): Int {
        try {
            if (!GLContext.getCapabilities().OpenGL20) return 0
            val vertex = ShaderFiles.text(VERTEX)
            val fragment = ShaderFiles.text(FRAGMENT)
            if (vertex == null || fragment == null) return 0
            val vs = shader(GL20.GL_VERTEX_SHADER, vertex)
            val fs = shader(GL20.GL_FRAGMENT_SHADER, fragment)
            if (vs == 0 || fs == 0) return 0
            val p = GL20.glCreateProgram()
            GL20.glAttachShader(p, vs)
            GL20.glAttachShader(p, fs)
            GL20.glLinkProgram(p)
            if (GL20.glGetProgrami(p, GL20.GL_LINK_STATUS) == 0) {
                Core.LOG.warn("Weapon wheel shader failed to link: {}", GL20.glGetProgramInfoLog(p, 2048))
                return 0
            }
            uRing = GL20.glGetUniformLocation(p, "uRing")
            uDir = GL20.glGetUniformLocation(p, "uDir")
            uSinCos = GL20.glGetUniformLocation(p, "uSinCos")
            uLift = GL20.glGetUniformLocation(p, "uLift")
            uRound = GL20.glGetUniformLocation(p, "uRound")
            uMode = GL20.glGetUniformLocation(p, "uMode")
            uGlint = GL20.glGetUniformLocation(p, "uGlint")
            uTrail = GL20.glGetUniformLocation(p, "uTrail")
            uBg = GL20.glGetUniformLocation(p, "uBg")
            uViewport = GL20.glGetUniformLocation(p, "uViewport")
            uUvScale = GL20.glGetUniformLocation(p, "uUvScale")
            uUvMax = GL20.glGetUniformLocation(p, "uUvMax")
            uTint = GL20.glGetUniformLocation(p, "uTint")
            uBorderColor = GL20.glGetUniformLocation(p, "uBorderColor")
            val previous = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM)
            GL20.glUseProgram(p)
            GL20.glUniform1i(uBg, 0)
            GL20.glUseProgram(previous)
            return p
        } catch (e: RuntimeException) {
            Core.LOG.warn("Weapon wheel shader unavailable", e)
            return 0
        }
    }

    private fun shader(type: Int, source: String): Int {
        val shader = GL20.glCreateShader(type)
        GL20.glShaderSource(shader, source)
        GL20.glCompileShader(shader)
        if (GL20.glGetShaderi(shader, GL20.GL_COMPILE_STATUS) == 0) {
            Core.LOG.warn("Weapon wheel shader failed to compile: {}", GL20.glGetShaderInfoLog(shader, 2048))
            return 0
        }
        return shader
    }
}
