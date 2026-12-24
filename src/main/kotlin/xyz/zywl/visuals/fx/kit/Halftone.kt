/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.fx.kit

import net.minecraft.client.renderer.OpenGlHelper
import org.lwjgl.opengl.GL20
import xyz.zywl.visuals.asset.AssetSource
import xyz.zywl.visuals.asset.ShaderFiles
import xyz.zywl.visuals.core.Core
import xyz.zywl.visuals.render.GlSave
import xyz.zywl.visuals.render.OptiFineCompat
import kotlin.math.max
import kotlin.math.min

object Halftone {
    private const val VERT = "kit/halftone.vsh"
    private const val FRAG = "kit/halftone.fsh"
    private const val LOG_CHARS = 2048
    private var compiled = false
    private var broken = false
    private var forceFallback = false
    private var filesGeneration = -1
    private var program = 0
    private var uPeriod = 0
    private var uDot = 0
    private var uAmount = 0
    private var previous = 0

    private fun stale(): Boolean = !compiled || filesGeneration != AssetSource.generation()

    @JvmStatic
    fun usable(): Boolean {
        if (forceFallback || OptiFineCompat.shadersActive()) {
            return false
        }
        if (stale()) {
            compile()
        }
        return program != 0 && !broken
    }

    @JvmStatic
    fun begin(periodPx: Float, dotColor: Int, amount: Float) {
        previous = GlSave.boundProgram()
        GL20.glUseProgram(program)
        GL20.glUniform1f(uPeriod, max(2f, periodPx))
        GL20.glUniform4f(
            uDot,
            ((dotColor shr 16) and 0xFF).toFloat() / 255f,
            ((dotColor shr 8) and 0xFF).toFloat() / 255f,
            (dotColor and 0xFF).toFloat() / 255f,
            (dotColor ushr 24).toFloat() / 255f,
        )
        GL20.glUniform1f(uAmount, max(0f, min(1f, amount)))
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
                Core.LOG.warn("Halftone shader failed to link: {}", GL20.glGetProgramInfoLog(p, LOG_CHARS))
                fail("the shader did not link")
                return
            }
            program = p
            uPeriod = GL20.glGetUniformLocation(p, "uPeriod")
            uDot = GL20.glGetUniformLocation(p, "uDot")
            uAmount = GL20.glGetUniformLocation(p, "uAmount")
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
        Core.LOG.warn("Halftone shader setup failed", e)
        fail("shader setup failed")
    }

    private fun shader(type: Int, source: String): Int {
        val s = GL20.glCreateShader(type)
        GL20.glShaderSource(s, source)
        GL20.glCompileShader(s)
        if (GL20.glGetShaderi(s, GL20.GL_COMPILE_STATUS) == 0) {
            Core.LOG.warn("Halftone shader failed to compile: {}", GL20.glGetShaderInfoLog(s, LOG_CHARS))
            return 0
        }
        return s
    }

    private fun fail(reason: String) {
        if (!broken) {
            broken = true
            program = 0
            Core.LOG.warn("Halftone shader switched off ({}); comic fills use their printed dots instead", reason)
        }
    }

    @JvmStatic
    fun stateForTest(): String {
        if (forceFallback) {
            return "fallback (asked)"
        }
        if (OptiFineCompat.shadersActive()) {
            return "fallback (shader pack)"
        }
        if (stale()) {
            compile()
        }
        return if (program != 0 && !broken) "shader" else "fallback (no shader)"
    }

    @JvmStatic
    fun forceFallbackForTest(on: Boolean) {
        forceFallback = on
    }
}
