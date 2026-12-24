/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.render.look

import java.util.Random
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt
import net.minecraft.client.renderer.OpenGlHelper
import org.lwjgl.opengl.GL20
import xyz.zywl.visuals.asset.AssetSource
import xyz.zywl.visuals.asset.ShaderFiles
import xyz.zywl.visuals.core.Core
import xyz.zywl.visuals.render.GlSave
import xyz.zywl.visuals.render.OptiFineCompat
import xyz.zywl.visuals.render.Textures

object GlassCells {
    private const val VERT = "look/glasscells.vsh"
    private const val FRAG = "look/glasscells.fsh"
    private const val LOG_LENGTH = 2048
    private const val TONES = 4
    private const val LEAD_SIZE = 128
    private const val LEAD_CELLS = 4
    private const val LEAD_SEED = 370631L
    private var compiled = false
    private var broken = false
    private var forceFallback = false
    private var filesGeneration = -1
    private var program = 0
    private var uSpan = 0
    private var uOff = 0
    private var uCell = 0
    private var uLeadW = 0
    private var uLead = 0
    private var uPalette = 0
    private var uPortrait = 0
    private var uLight = 0
    private var uLightColor = 0
    private var uGone = 0
    private var uRange = 0
    private var uGlow = 0
    private var uDim = 0
    private var uOpacity = 0
    private val uSet = IntArray(TONES)
    private val uBack = IntArray(TONES)
    private var previous = 0
    private var leadTexture = 0

    @JvmStatic
    fun available(): Boolean {
        if (forceFallback || OptiFineCompat.shadersActive()) {
            return false
        }
        if (!compiled || filesGeneration != AssetSource.generation()) {
            compile()
        }
        return program != 0 && !broken
    }

    @JvmStatic
    fun begin(
        spanU: Float, spanV: Float, offU: Float, offV: Float,
        cell: Float, leadW: Float, lead: Int, set: IntArray, back: IntArray,
        palette: Int, portrait: Boolean, light: Float, lightColor: Int,
        gone: Float, bottom: Float, height: Float, glow: Float, dim: Float, opacity: Float,
    ) {
        previous = GlSave.boundProgram()
        GL20.glUseProgram(program)
        GL20.glUniform2f(uSpan, spanU, spanV)
        GL20.glUniform2f(uOff, offU, offV)
        GL20.glUniform1f(uCell, max(0.01f, cell))
        GL20.glUniform1f(uLeadW, leadW)
        rgb(uLead, lead)
        for (i in 0 until TONES) {
            rgb(uSet[i], set[i])
            rgb(uBack[i], back[i])
        }
        GL20.glUniform1f(uPalette, palette.toFloat())
        GL20.glUniform1f(uPortrait, if (portrait) 1.0f else 0.0f)
        GL20.glUniform1f(uLight, light)
        rgb(uLightColor, lightColor)
        GL20.glUniform1f(uGone, gone)
        GL20.glUniform2f(uRange, bottom, height)
        GL20.glUniform1f(uGlow, glow)
        GL20.glUniform1f(uDim, dim)
        GL20.glUniform1f(uOpacity, opacity)
    }

    private fun rgb(location: Int, color: Int) {
        GL20.glUniform3f(
            location,
            ((color shr 16) and 0xFF).toFloat() / 255.0f,
            ((color shr 8) and 0xFF).toFloat() / 255.0f,
            (color and 0xFF).toFloat() / 255.0f,
        )
    }

    @JvmStatic
    fun end() {
        GL20.glUseProgram(previous)
    }

    private fun compile() {
        compiled = true
        filesGeneration = AssetSource.generation()
        if (program != 0) {
            GL20.glDeleteProgram(program)
            program = 0
        }
        broken = false
        if (!OpenGlHelper.shadersSupported) {
            broken = true
            return
        }
        val vertex = ShaderFiles.text(VERT)
        val fragment = ShaderFiles.text(FRAG)
        if (vertex == null || fragment == null) {
            return
        }
        val before = GlSave.boundProgram()
        try {
            val vs = shader(GL20.GL_VERTEX_SHADER, vertex)
            val fs = shader(GL20.GL_FRAGMENT_SHADER, fragment)
            if (vs == 0 || fs == 0) {
                fail("the shader did not compile")
                return
            }
            val p = GL20.glCreateProgram()
            GL20.glAttachShader(p, vs)
            GL20.glAttachShader(p, fs)
            GL20.glLinkProgram(p)
            if (GL20.glGetProgrami(p, GL20.GL_LINK_STATUS) == 0) {
                Core.LOG.warn("Glass cells shader failed to link: {}", GL20.glGetProgramInfoLog(p, LOG_LENGTH))
                fail("the shader did not link")
                return
            }
            program = p
            uSpan = GL20.glGetUniformLocation(p, "uSpan")
            uOff = GL20.glGetUniformLocation(p, "uOff")
            uCell = GL20.glGetUniformLocation(p, "uCell")
            uLeadW = GL20.glGetUniformLocation(p, "uLeadW")
            uLead = GL20.glGetUniformLocation(p, "uLead")
            for (i in 0 until TONES) {
                uSet[i] = GL20.glGetUniformLocation(p, "uSet$i")
                uBack[i] = GL20.glGetUniformLocation(p, "uBack$i")
            }
            uPalette = GL20.glGetUniformLocation(p, "uPalette")
            uPortrait = GL20.glGetUniformLocation(p, "uPortrait")
            uLight = GL20.glGetUniformLocation(p, "uLight")
            uLightColor = GL20.glGetUniformLocation(p, "uLightColor")
            uGone = GL20.glGetUniformLocation(p, "uGone")
            uRange = GL20.glGetUniformLocation(p, "uRange")
            uGlow = GL20.glGetUniformLocation(p, "uGlow")
            uDim = GL20.glGetUniformLocation(p, "uDim")
            uOpacity = GL20.glGetUniformLocation(p, "uOpacity")
            GL20.glUseProgram(p)
            GL20.glUniform1i(GL20.glGetUniformLocation(p, "uTex"), 0)
        } catch (e: LinkageError) {
            setupFailed(e)
        } catch (e: RuntimeException) {
            setupFailed(e)
        } finally {
            GL20.glUseProgram(before)
        }
    }

    private fun setupFailed(e: Throwable) {
        Core.LOG.warn("Glass cells shader setup failed", e)
        fail("shader setup failed")
    }

    private fun shader(type: Int, source: String): Int {
        val s = GL20.glCreateShader(type)
        GL20.glShaderSource(s, source)
        GL20.glCompileShader(s)
        if (GL20.glGetShaderi(s, GL20.GL_COMPILE_STATUS) == 0) {
            Core.LOG.warn("Glass cells shader failed to compile: {}", GL20.glGetShaderInfoLog(s, LOG_LENGTH))
            return 0
        }
        return s
    }

    private fun fail(reason: String) {
        if (!broken) {
            broken = true
            program = 0
            Core.LOG.warn("Glass cells shader switched off ({}); windows show their figure under a lead pattern instead", reason)
        }
    }

    @JvmStatic
    fun leadTexture(): Int {
        if (leadTexture == 0) {
            leadTexture = Textures.uploadImage(leadPixels(), LEAD_SIZE, LEAD_SIZE, true, true)
        }
        return leadTexture
    }

    private fun leadPixels(): IntArray {
        val cell = LEAD_SIZE.toFloat() / LEAD_CELLS.toFloat()
        val r = Random(LEAD_SEED)
        val jx = FloatArray(LEAD_CELLS * LEAD_CELLS)
        val jy = FloatArray(LEAD_CELLS * LEAD_CELLS)
        for (k in jx.indices) {
            jx[k] = 0.15f + 0.7f * r.nextFloat()
            jy[k] = 0.15f + 0.7f * r.nextFloat()
        }
        val px = IntArray(LEAD_SIZE * LEAD_SIZE)
        for (y in 0 until LEAD_SIZE) {
            val cj = (y.toFloat() / cell).toInt()
            for (x in 0 until LEAD_SIZE) {
                val ci = (x.toFloat() / cell).toInt()
                var d1 = Float.MAX_VALUE
                var d2 = Float.MAX_VALUE
                for (dj in -1..1) {
                    for (di in -1..1) {
                        val k = (cj + dj + LEAD_CELLS) % LEAD_CELLS * LEAD_CELLS + (ci + di + LEAD_CELLS) % LEAD_CELLS
                        val dx = x.toFloat() + 0.5f - ((ci + di).toFloat() + jx[k]) * cell
                        val dy = y.toFloat() + 0.5f - ((cj + dj).toFloat() + jy[k]) * cell
                        val d = sqrt((dx * dx + dy * dy).toDouble()).toFloat()
                        if (d < d1) {
                            d2 = d1
                            d1 = d
                        } else if (d < d2) {
                            d2 = d
                        }
                    }
                }
                val edge = (d2 - d1) * 0.5f
                val a = max(0.0f, min(1.0f, (2.6f - edge) / 1.2f))
                px[y * LEAD_SIZE + x] = (Math.round(a * 255.0f) shl 24) or 0xFFFFFF
            }
        }
        return px
    }

    @JvmStatic
    fun stateForTest(): String {
        if (forceFallback) {
            return "fallback (asked)"
        }
        if (OptiFineCompat.shadersActive()) {
            return "fallback (shader pack)"
        }
        if (!compiled || filesGeneration != AssetSource.generation()) {
            compile()
        }
        return if (program != 0 && !broken) "shader" else "fallback (no shader)"
    }

    @JvmStatic
    fun forceFallbackForTest(on: Boolean) {
        forceFallback = on
    }
}
