/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.render.look

import kotlin.math.max
import kotlin.math.min
import net.minecraft.client.renderer.OpenGlHelper
import org.lwjgl.opengl.GL20
import xyz.zywl.visuals.asset.AssetSource
import xyz.zywl.visuals.asset.ShaderFiles
import xyz.zywl.visuals.core.Core
import xyz.zywl.visuals.render.GlSave
import xyz.zywl.visuals.render.OptiFineCompat

object LineArt {
    private const val VERT = "look/lineart.vsh"
    private const val FRAG = "look/lineart.fsh"
    private const val LOG_LENGTH = 2048
    private var compiled = false
    private var broken = false
    private var forceFallback = false
    private var filesGeneration = -1
    private var program = 0
    private var uTexel = 0
    private var uLevels = 0
    private var uFill = 0
    private var uInner = 0
    private var previous = 0

    @JvmStatic
    fun usable(): Boolean {
        if (forceFallback || OptiFineCompat.shadersActive()) {
            return false
        }
        if (!compiled || filesGeneration != AssetSource.generation()) {
            compile()
        }
        return program != 0 && !broken
    }

    @JvmStatic
    fun begin(levels: Int, fill: Float, inner: Float) {
        previous = GlSave.boundProgram()
        GL20.glUseProgram(program)
        GL20.glUniform2f(uTexel, 1.0f / Portrait.W, 1.0f / Portrait.H)
        GL20.glUniform1f(uLevels, max(1, levels).toFloat())
        GL20.glUniform1f(uFill, max(0.0f, min(1.0f, fill)))
        GL20.glUniform1f(uInner, max(0.05f, inner))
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
                Core.LOG.warn("Line art shader failed to link: {}", GL20.glGetProgramInfoLog(p, LOG_LENGTH))
                fail("the shader did not link")
                return
            }
            program = p
            uTexel = GL20.glGetUniformLocation(p, "uTexel")
            uLevels = GL20.glGetUniformLocation(p, "uLevels")
            uFill = GL20.glGetUniformLocation(p, "uFill")
            uInner = GL20.glGetUniformLocation(p, "uInner")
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
        Core.LOG.warn("Line art shader setup failed", e)
        fail("shader setup failed")
    }

    private fun shader(type: Int, source: String): Int {
        val s = GL20.glCreateShader(type)
        GL20.glShaderSource(s, source)
        GL20.glCompileShader(s)
        if (GL20.glGetShaderi(s, GL20.GL_COMPILE_STATUS) == 0) {
            Core.LOG.warn("Line art shader failed to compile: {}", GL20.glGetShaderInfoLog(s, LOG_LENGTH))
            return 0
        }
        return s
    }

    private fun fail(reason: String) {
        if (!broken) {
            broken = true
            program = 0
            Core.LOG.warn("Line art shader switched off ({}); portraits show in full color instead", reason)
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
