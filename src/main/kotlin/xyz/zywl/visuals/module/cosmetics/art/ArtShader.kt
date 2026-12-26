/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.cosmetics.art

import net.minecraft.client.renderer.OpenGlHelper
import org.lwjgl.opengl.GL11
import org.lwjgl.opengl.GL20
import xyz.zywl.visuals.asset.AssetSource
import xyz.zywl.visuals.asset.ShaderFiles
import xyz.zywl.visuals.core.Core
import xyz.zywl.visuals.render.GlSave
import xyz.zywl.visuals.render.OptiFineCompat

internal object ArtShader {
    private const val VERT = "cosmetics/art.vsh"
    private const val FRAG = "cosmetics/art.fsh"
    private const val LOG_LENGTH = 2048
    private val NAMES = arrayOf("uA", "uB", "uC", "uGlow", "uRim", "uSurface", "uFx", "uCover")
    private val AT = IntArray(NAMES.size)
    private var compiled = false
    private var broken = false
    private var generation = -1
    private var program = 0
    private var previous = 0
    private var fallback: Boolean? = null

    fun forceFallbackForTest(on: Boolean?) {
        fallback = on
    }

    fun usable(): Boolean {
        if (fallback == true || OptiFineCompat.shadersActive()) return false
        if (!compiled || generation != AssetSource.generation()) compile()
        return program != 0 && !broken
    }

    fun begin(look: ArtLook) {
        previous = boundProgram()
        GL20.glUseProgram(program)
        color3(AT[0], look.a)
        color3(AT[1], look.b)
        color3(AT[2], look.c)
        color4(AT[3], look.glow, look.glowPower)
        color4(AT[4], look.rim, look.rimPower)
        GL20.glUniform4f(AT[5], look.gloss, look.iridescence, look.thin, look.light)
        GL20.glUniform4f(AT[6], look.mode.toFloat(), look.time, look.amount, look.scale)
        GL20.glUniform2f(AT[7], look.opacity, if (look.soft) 1.0f else 0.0f)
    }

    fun end() {
        GL20.glUseProgram(previous)
    }

    private fun color3(at: Int, c: Int) {
        GL20.glUniform3f(at, ((c shr 16) and 0xFF) / 255.0f, ((c shr 8) and 0xFF) / 255.0f, (c and 0xFF) / 255.0f)
    }

    private fun color4(at: Int, c: Int, w: Float) {
        GL20.glUniform4f(at, ((c shr 16) and 0xFF) / 255.0f, ((c shr 8) and 0xFF) / 255.0f, (c and 0xFF) / 255.0f, w)
    }

    private fun boundProgram(): Int {
        val tracked = GlSave.trackedProgram()
        return if (tracked >= 0) tracked else GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM)
    }

    private fun compile() {
        compiled = true
        generation = AssetSource.generation()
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
        if (vertex == null || fragment == null) return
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
                Core.LOG.warn("Cosmetics shader failed to link: {}", GL20.glGetProgramInfoLog(p, LOG_LENGTH))
                GL20.glDeleteProgram(p)
                fail("it did not link")
                return
            }
            program = p
            for (i in NAMES.indices) AT[i] = GL20.glGetUniformLocation(p, NAMES[i])
            GL20.glUseProgram(p)
            GL20.glUniform1i(GL20.glGetUniformLocation(p, "uArt"), 0)
        } catch (e: LinkageError) {
            setupFailed(e)
        } catch (e: RuntimeException) {
            setupFailed(e)
        } finally {
            GL20.glUseProgram(before)
        }
    }

    private fun setupFailed(e: Throwable) {
        Core.LOG.warn("Cosmetics shader setup failed", e)
        fail("its setup failed")
    }

    private fun shader(type: Int, source: String): Int {
        val s = GL20.glCreateShader(type)
        GL20.glShaderSource(s, source)
        GL20.glCompileShader(s)
        if (GL20.glGetShaderi(s, GL20.GL_COMPILE_STATUS) == 0) {
            Core.LOG.warn("Cosmetics shader failed to compile: {}", GL20.glGetShaderInfoLog(s, LOG_LENGTH))
            GL20.glDeleteShader(s)
            return 0
        }
        return s
    }

    private fun fail(why: String) {
        broken = true
        program = 0
        Core.LOG.warn("Cosmetics shader switched off ({}); plain textures stand in", why)
    }

    fun stateForTest(): String = if (usable()) "shader" else "plain textures"
}
