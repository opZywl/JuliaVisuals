/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.render.look

import kotlin.math.max
import net.minecraft.client.renderer.OpenGlHelper
import org.lwjgl.opengl.GL20
import xyz.zywl.visuals.asset.AssetSource
import xyz.zywl.visuals.asset.ShaderFiles
import xyz.zywl.visuals.core.Core
import xyz.zywl.visuals.render.GlSave
import xyz.zywl.visuals.render.OptiFineCompat

object ItemLookShader {
    private const val VERT = "look/item.vsh"
    private const val FRAG = "look/item.fsh"
    private const val LOG_LENGTH = 2048
    private var compiled = false
    private var broken = false
    private var filesGeneration = -1
    private var program = 0
    private var uLook = 0
    private var uTint = 0
    private var uLevels = 0
    private var previous = 0

    @JvmStatic
    fun usable(): Boolean {
        if (OptiFineCompat.shadersActive()) {
            return false
        }
        if (!compiled || filesGeneration != AssetSource.generation()) {
            compile()
        }
        return program != 0 && !broken
    }

    @JvmStatic
    fun begin(look: BodyLook, tint: Int, levels: Int) {
        previous = GlSave.boundProgram()
        GL20.glUseProgram(program)
        GL20.glUniform1i(uLook, look.ordinal)
        GL20.glUniform4f(
            uTint,
            ((tint shr 16) and 0xFF).toFloat() / 255.0f,
            ((tint shr 8) and 0xFF).toFloat() / 255.0f,
            (tint and 0xFF).toFloat() / 255.0f,
            1.0f,
        )
        GL20.glUniform1f(uLevels, max(2, levels).toFloat())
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
                broken = true
                return
            }
            val p = GL20.glCreateProgram()
            GL20.glAttachShader(p, vs)
            GL20.glAttachShader(p, fs)
            GL20.glLinkProgram(p)
            if (GL20.glGetProgrami(p, GL20.GL_LINK_STATUS) == 0) {
                Core.LOG.warn("Item look shader failed to link: {}", GL20.glGetProgramInfoLog(p, LOG_LENGTH))
                broken = true
                return
            }
            program = p
            uLook = GL20.glGetUniformLocation(p, "uLook")
            uTint = GL20.glGetUniformLocation(p, "uTint")
            uLevels = GL20.glGetUniformLocation(p, "uLevels")
            GL20.glUseProgram(p)
            GL20.glUniform1i(GL20.glGetUniformLocation(p, "uTex"), 0)
            GL20.glUniform1i(GL20.glGetUniformLocation(p, "uLightmap"), 1)
        } catch (e: LinkageError) {
            setupFailed(e)
        } catch (e: RuntimeException) {
            setupFailed(e)
        } finally {
            GL20.glUseProgram(before)
        }
    }

    private fun setupFailed(e: Throwable) {
        Core.LOG.warn("Item look shader setup failed; held items keep their colors in the body looks", e)
        broken = true
        program = 0
    }

    private fun shader(type: Int, source: String): Int {
        val s = GL20.glCreateShader(type)
        GL20.glShaderSource(s, source)
        GL20.glCompileShader(s)
        if (GL20.glGetShaderi(s, GL20.GL_COMPILE_STATUS) == 0) {
            Core.LOG.warn("Item look shader failed to compile: {}", GL20.glGetShaderInfoLog(s, LOG_LENGTH))
            return 0
        }
        return s
    }
}
