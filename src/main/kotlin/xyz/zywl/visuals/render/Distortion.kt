/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.render

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sqrt
import net.minecraft.client.Minecraft
import net.minecraft.client.renderer.GlStateManager
import net.minecraft.client.renderer.OpenGlHelper
import net.minecraft.client.renderer.Tessellator
import net.minecraft.client.renderer.texture.TextureUtil
import net.minecraft.client.renderer.vertex.DefaultVertexFormats
import org.lwjgl.BufferUtils
import org.lwjgl.opengl.GL11
import org.lwjgl.opengl.GL12
import org.lwjgl.opengl.GL20
import xyz.zywl.visuals.asset.AssetSource
import xyz.zywl.visuals.asset.ShaderFiles
import xyz.zywl.visuals.core.Core

object Distortion {
    private const val VERT = "fx/distortion.vsh"
    private const val FRAG = "fx/distortion.fsh"
    private const val MAX_VERTICES = 4096
    private const val LOG_LENGTH = 2048
    private const val DRAIN_ERRORS = 16
    private val PX = DoubleArray(MAX_VERTICES)
    private val PY = DoubleArray(MAX_VERTICES)
    private val PZ = DoubleArray(MAX_VERTICES)
    private val NX = FloatArray(MAX_VERTICES)
    private val NY = FloatArray(MAX_VERTICES)
    private val NZ = FloatArray(MAX_VERTICES)
    private val A = FloatArray(MAX_VERTICES)
    private val VIEWPORT = BufferUtils.createIntBuffer(16)
    private var compiled = false
    private var broken = false
    private var missing = false
    private var filesGeneration = -1
    private var program = 0
    private var uScreen = 0
    private var uView = 0
    private var texture = -1
    private var texW = 0
    private var texH = 0
    private var copiedFrame = -1L
    private var firstCopyChecked = false
    private var count = 0
    private var strength = 0.0f
    private var alpha = 0.0f
    private var rimStrength = 0.0f
    private var tint = 0
    private var refract = false

    @JvmStatic
    fun refracts(): Boolean =
        !broken && (!missing || filesGeneration != AssetSource.generation()) && OpenGlHelper.shadersSupported && !OptiFineCompat.shadersActive()

    @JvmStatic
    fun begin(frameId: Long, strength: Float, tint: Int, rimStrength: Float, opacity: Float, allowRefract: Boolean) {
        count = 0
        this.strength = strength
        this.tint = tint
        this.rimStrength = rimStrength
        alpha = opacity
        refract = allowRefract && refracts() && prepare(frameId)
    }

    @JvmStatic
    fun vertex(x: Double, y: Double, z: Double, nx: Double, ny: Double, nz: Double) {
        vertex(x, y, z, nx, ny, nz, 1.0f)
    }

    @JvmStatic
    fun vertex(x: Double, y: Double, z: Double, nx: Double, ny: Double, nz: Double, strength: Float) {
        if (count >= MAX_VERTICES) {
            return
        }
        PX[count] = x
        PY[count] = y
        PZ[count] = z
        NX[count] = nx.toFloat()
        NY[count] = ny.toFloat()
        NZ[count] = nz.toFloat()
        A[count] = strength
        count++
    }

    @JvmStatic
    fun room(): Int = MAX_VERTICES - count

    @JvmStatic
    fun end() {
        val quads = count / 4
        if (quads == 0 || alpha <= 0.003f) {
            return
        }
        Vfx.flush()
        if (refract) {
            try {
                drawRefracting(quads)
                return
            } catch (e: LinkageError) {
                fail("drawing failed", e)
            } catch (e: RuntimeException) {
                fail("drawing failed", e)
            }
        }
        drawFallback(quads)
    }

    private fun facesCamera(q: Int, cam: Camera): Boolean {
        val i = q * 4
        val nx = (NX[i] + NX[i + 2]).toDouble()
        val ny = (NY[i] + NY[i + 2]).toDouble()
        val nz = (NZ[i] + NZ[i + 2]).toDouble()
        val cx = (PX[i] + PX[i + 2]) * 0.5 - cam.posX
        val cy = (PY[i] + PY[i + 2]) * 0.5 - cam.posY
        val cz = (PZ[i] + PZ[i + 2]) * 0.5 - cam.posZ
        return nx * cx + ny * cy + nz * cz < 0.0
    }

    private fun drawRefracting(quads: Int) {
        val cam = Vfx.camera()
        val previous = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM)
        VIEWPORT.clear()
        GL11.glGetInteger(GL11.GL_VIEWPORT, VIEWPORT)
        val viewW = VIEWPORT.get(2)
        val viewH = VIEWPORT.get(3)
        RenderState.translucent(false)
        GlStateManager.bindTexture(texture)
        GL20.glUseProgram(program)
        GL20.glUniform2f(uScreen, texW.toFloat(), texH.toFloat())
        GL20.glUniform2f(uView, viewW.toFloat(), viewH.toFloat())
        try {
            val r = ColorUtil.red(tint)
            val g = ColorUtil.green(tint)
            val b = ColorUtil.blue(tint)
            val shell = max(0.0f, min(1.0f, alpha))
            val tess = Tessellator.getInstance()
            val wr = tess.worldRenderer
            wr.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX_COLOR_NORMAL)
            for (q in 0 until quads) {
                if (!facesCamera(q, cam)) {
                    continue
                }
                for (k in 0 until 4) {
                    val i = q * 4 + k
                    val a = Math.round(shell * max(0.0f, min(1.0f, A[i])) * 255.0f)
                    wr.pos(PX[i], PY[i], PZ[i])
                        .tex((strength * A[i]).toDouble(), rimStrength.toDouble())
                        .color(r, g, b, a)
                        .normal(NX[i], NY[i], NZ[i])
                        .endVertex()
                }
            }
            tess.draw()
        } finally {
            GL20.glUseProgram(previous)
            Vfx.resetTextureBinding()
        }
    }

    private fun drawFallback(quads: Int) {
        val cam = Vfx.camera()
        RenderState.additive()
        for (q in 0 until quads) {
            if (!facesCamera(q, cam)) {
                continue
            }
            val i = q * 4
            Vfx.quad(
                PX[i], PY[i], PZ[i],
                PX[i + 1], PY[i + 1], PZ[i + 1],
                PX[i + 2], PY[i + 2], PZ[i + 2],
                PX[i + 3], PY[i + 3], PZ[i + 3],
                fresnelColor(i, cam),
                fresnelColor(i + 1, cam),
                fresnelColor(i + 2, cam),
                fresnelColor(i + 3, cam),
            )
        }
        Vfx.flush()
    }

    private fun fresnelColor(i: Int, cam: Camera): Int {
        val vx = cam.posX - PX[i]
        val vy = cam.posY - PY[i]
        val vz = cam.posZ - PZ[i]
        val len = sqrt(vx * vx + vy * vy + vz * vz)
        var f = if (len < 1.0E-9) {
            0.0f
        } else {
            1.0f - abs((vx * NX[i].toDouble() + vy * NY[i].toDouble() + vz * NZ[i].toDouble()) / len).toFloat()
        }
        f = f.toDouble().pow(2.5).toFloat() * rimStrength
        val c = ColorUtil.lerp(tint or 0xFF000000.toInt(), -1, 0.35f * f)
        return ColorUtil.withAlpha(c, min(1.0f, (0.06f + 0.9f * f) * alpha * A[i]))
    }

    private fun prepare(frameId: Long): Boolean {
        if (!compiled || filesGeneration != AssetSource.generation()) {
            compile()
        }
        if (broken || missing) {
            return false
        }
        if (copiedFrame == frameId) {
            return true
        }
        return try {
            copyScreen()
            copiedFrame = frameId
            !broken
        } catch (e: LinkageError) {
            fail("screen copy failed", e)
            false
        } catch (e: RuntimeException) {
            fail("screen copy failed", e)
            false
        }
    }

    private fun copyScreen() {
        val mc = Minecraft.getMinecraft()
        val fb = mc.framebuffer
        val w: Int
        val h: Int
        if (OpenGlHelper.isFramebufferEnabled() && fb != null) {
            w = fb.framebufferWidth
            h = fb.framebufferHeight
        } else {
            w = mc.displayWidth
            h = mc.displayHeight
        }
        if (w <= 0 || h <= 0) {
            return
        }
        Vfx.flush()
        if (texture < 0) {
            texture = TextureUtil.glGenTextures()
        }
        if (w != texW || h != texH) {
            TextureUtil.allocateTexture(texture, w, h)
            GlStateManager.bindTexture(texture)
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR)
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR)
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE)
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE)
            texW = w
            texH = h
            firstCopyChecked = false
        }
        if (!firstCopyChecked) {
            var drained = 0
            while (drained < DRAIN_ERRORS && GL11.glGetError() != 0) {
                drained++
            }
        }
        GlStateManager.bindTexture(texture)
        GL11.glCopyTexSubImage2D(GL11.GL_TEXTURE_2D, 0, 0, 0, 0, 0, w, h)
        Vfx.resetTextureBinding()
        if (!firstCopyChecked) {
            firstCopyChecked = true
            val error = GL11.glGetError()
            if (error != 0) {
                fail("OpenGL error $error while copying the screen", null)
            }
        }
    }

    private fun compile() {
        compiled = true
        filesGeneration = AssetSource.generation()
        if (program != 0) {
            GL20.glDeleteProgram(program)
            program = 0
        }
        broken = false
        val vertex = ShaderFiles.text(VERT)
        val fragment = ShaderFiles.text(FRAG)
        missing = vertex == null || fragment == null
        if (vertex == null || fragment == null) {
            return
        }
        val previous = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM)
        try {
            val vs = shader(GL20.GL_VERTEX_SHADER, vertex)
            val fs = shader(GL20.GL_FRAGMENT_SHADER, fragment)
            if (vs == 0 || fs == 0) {
                fail("the shader did not compile", null)
                return
            }
            val p = GL20.glCreateProgram()
            GL20.glAttachShader(p, vs)
            GL20.glAttachShader(p, fs)
            GL20.glLinkProgram(p)
            if (GL20.glGetProgrami(p, GL20.GL_LINK_STATUS) == 0) {
                Core.LOG.warn("Distortion shader failed to link: {}", GL20.glGetProgramInfoLog(p, LOG_LENGTH))
                fail("the shader did not link", null)
                return
            }
            program = p
            uScreen = GL20.glGetUniformLocation(p, "uScreen")
            uView = GL20.glGetUniformLocation(p, "uView")
            GL20.glUseProgram(p)
            GL20.glUniform1i(GL20.glGetUniformLocation(p, "uScene"), 0)
        } catch (e: LinkageError) {
            fail("shader setup failed", e)
        } catch (e: RuntimeException) {
            fail("shader setup failed", e)
        } finally {
            GL20.glUseProgram(previous)
        }
    }

    private fun shader(type: Int, source: String): Int {
        val s = GL20.glCreateShader(type)
        GL20.glShaderSource(s, source)
        GL20.glCompileShader(s)
        if (GL20.glGetShaderi(s, GL20.GL_COMPILE_STATUS) == 0) {
            Core.LOG.warn("Distortion shader failed to compile: {}", GL20.glGetShaderInfoLog(s, LOG_LENGTH))
            return 0
        }
        return s
    }

    private fun fail(reason: String, e: Throwable?) {
        if (!broken) {
            broken = true
            if (e != null) {
                Core.LOG.warn("Distortion switched off ({}); shells are drawn without refraction", reason, e)
            } else {
                Core.LOG.warn("Distortion switched off ({}); shells are drawn without refraction", reason)
            }
        }
    }
}
