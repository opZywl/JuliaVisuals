/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.render.material

import net.minecraft.client.renderer.OpenGlHelper
import org.lwjgl.opengl.GL11
import org.lwjgl.opengl.GL20
import xyz.zywl.visuals.asset.AssetSource
import xyz.zywl.visuals.asset.ShaderFiles
import xyz.zywl.visuals.core.Core
import xyz.zywl.visuals.render.GlSave
import xyz.zywl.visuals.render.OptiFineCompat

internal object MaterialShader {
    private const val VERT = "material/material.vsh"
    private const val FRAG = "material/material.fsh"
    private const val LOG_LENGTH = 2048
    private var compiled = false
    private var broken = false
    private var filesGeneration = -1
    private var program = 0
    private var uTintable = 0
    private var uLight = 0
    private var uRim = 0
    private var uGlass = 0
    private var previous = 0
    private var checked = false
    private var askDriver = false
    private var forceFallback: Boolean? = null

    fun forceFallbackForTest(on: Boolean?) {
        forceFallback = on
    }

    fun usable(): Boolean {
        if (forceFallback == true) {
            return false
        }
        if (OptiFineCompat.shadersActive()) {
            return false
        }
        if (!compiled || filesGeneration != AssetSource.generation()) {
            compile()
        }
        return program != 0 && !broken
    }

    fun begin(tintable: Boolean, light: Float, rimColor: Int, rim: Float, glass: Boolean) {
        previous = boundProgram()
        GL20.glUseProgram(program)
        GL20.glUniform1f(uTintable, if (tintable) 1.0f else 0.0f)
        GL20.glUniform1f(uLight, light)
        GL20.glUniform4f(
            uRim,
            ((rimColor shr 16) and 0xFF).toFloat() / 255.0f,
            ((rimColor shr 8) and 0xFF).toFloat() / 255.0f,
            (rimColor and 0xFF).toFloat() / 255.0f,
            rim,
        )
        GL20.glUniform1f(uGlass, if (glass) 1.0f else 0.0f)
    }

    fun end() {
        GL20.glUseProgram(previous)
    }

    private fun boundProgram(): Int {
        val tracked = GlSave.trackedProgram()
        if (tracked >= 0) {
            return tracked
        }
        if (!checked || askDriver) {
            val p = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM)
            if (!checked) {
                checked = true
                askDriver = p != 0
            }
            return p
        }
        return 0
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
            Core.LOG.info("Materials: no shader support here; the fallback shades them")
            return
        }
        val vertex = ShaderFiles.text(VERT)
        val fragment = ShaderFiles.text(FRAG)
        if (vertex == null || fragment == null) {
            return
        }
        val before = boundProgram()
        try {
            val vs = shader(GL20.GL_VERTEX_SHADER, vertex)
            val fs = shader(GL20.GL_FRAGMENT_SHADER, fragment)
            if (vs == 0 || fs == 0) {
                fail("it did not compile")
                return
            }
            val p = GL20.glCreateProgram()
            GL20.glAttachShader(p, vs)
            GL20.glAttachShader(p, fs)
            GL20.glLinkProgram(p)
            GL20.glDeleteShader(vs)
            GL20.glDeleteShader(fs)
            if (GL20.glGetProgrami(p, GL20.GL_LINK_STATUS) == 0) {
                Core.LOG.warn("Material shader failed to link: {}", GL20.glGetProgramInfoLog(p, LOG_LENGTH))
                GL20.glDeleteProgram(p)
                fail("it did not link")
                return
            }
            program = p
            uTintable = GL20.glGetUniformLocation(p, "uTintable")
            uLight = GL20.glGetUniformLocation(p, "uLight")
            uRim = GL20.glGetUniformLocation(p, "uRim")
            uGlass = GL20.glGetUniformLocation(p, "uGlass")
            GL20.glUseProgram(p)
            GL20.glUniform1i(GL20.glGetUniformLocation(p, "uMatcap"), 0)
        } catch (e: LinkageError) {
            setupFailed(e)
        } catch (e: RuntimeException) {
            setupFailed(e)
        } finally {
            GL20.glUseProgram(before)
        }
    }

    private fun setupFailed(e: Throwable) {
        Core.LOG.warn("Material shader setup failed", e)
        fail("its setup failed")
    }

    private fun shader(type: Int, source: String): Int {
        val s = GL20.glCreateShader(type)
        GL20.glShaderSource(s, source)
        GL20.glCompileShader(s)
        if (GL20.glGetShaderi(s, GL20.GL_COMPILE_STATUS) == 0) {
            Core.LOG.warn("Material shader failed to compile: {}", GL20.glGetShaderInfoLog(s, LOG_LENGTH))
            GL20.glDeleteShader(s)
            return 0
        }
        return s
    }

    private fun fail(why: String) {
        broken = true
        program = 0
        Core.LOG.warn("Material shader switched off ({}); the fallback shades materials", why)
    }

    fun stateForTest(): String {
        usable()
        if (forceFallback == true) {
            return "fallback (asked)"
        }
        if (OptiFineCompat.shadersActive()) {
            return "fallback (shader pack)"
        }
        return if (program != 0 && !broken) "shader" else "fallback (no shader)"
    }
}
