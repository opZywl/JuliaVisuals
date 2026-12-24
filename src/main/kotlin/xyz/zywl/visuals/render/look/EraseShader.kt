/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.render.look

import net.minecraft.client.renderer.OpenGlHelper
import org.lwjgl.opengl.GL20
import xyz.zywl.visuals.asset.AssetSource
import xyz.zywl.visuals.asset.ShaderFiles
import xyz.zywl.visuals.core.Core
import xyz.zywl.visuals.render.GlSave
import xyz.zywl.visuals.render.OptiFineCompat

object EraseShader {
    const val STROKES = 3
    private const val VERT = "look/erase.vsh"
    private const val FRAG = "look/erase.fsh"
    private const val LOG_LENGTH = 2048
    private var compiled = false
    private var broken = false
    private var filesGeneration = -1
    private var program = 0
    private var uOrigin = 0
    private var uRight = 0
    private var uUp = 0
    private val uSeg = IntArray(STROKES)
    private val uRadius = IntArray(STROKES)
    private val uDone = IntArray(STROKES)
    private var previous = 0
    private var forceFallback = false

    @JvmStatic
    fun forceFallbackForTest(on: Boolean) {
        forceFallback = on
    }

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
        ox: Double, oy: Double, oz: Double,
        rx: Double, ry: Double, rz: Double,
        ux: Double, uy: Double, uz: Double,
        seg: FloatArray, radius: FloatArray, done: FloatArray,
    ) {
        previous = GlSave.boundProgram()
        GL20.glUseProgram(program)
        GL20.glUniform3f(uOrigin, ox.toFloat(), oy.toFloat(), oz.toFloat())
        GL20.glUniform3f(uRight, rx.toFloat(), ry.toFloat(), rz.toFloat())
        GL20.glUniform3f(uUp, ux.toFloat(), uy.toFloat(), uz.toFloat())
        for (i in 0 until STROKES) {
            GL20.glUniform4f(uSeg[i], seg[i * 4], seg[i * 4 + 1], seg[i * 4 + 2], seg[i * 4 + 3])
            GL20.glUniform1f(uRadius[i], radius[i])
            GL20.glUniform1f(uDone[i], done[i])
        }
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
                Core.LOG.warn("Erase shader failed to link: {}", GL20.glGetProgramInfoLog(p, LOG_LENGTH))
                fail("the shader did not link")
                return
            }
            program = p
            uOrigin = GL20.glGetUniformLocation(p, "uOrigin")
            uRight = GL20.glGetUniformLocation(p, "uRight")
            uUp = GL20.glGetUniformLocation(p, "uUp")
            for (i in 0 until STROKES) {
                uSeg[i] = GL20.glGetUniformLocation(p, "uSeg[$i]")
                uRadius[i] = GL20.glGetUniformLocation(p, "uRadius[$i]")
                uDone[i] = GL20.glGetUniformLocation(p, "uDone[$i]")
            }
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
        Core.LOG.warn("Erase shader setup failed", e)
        fail("shader setup failed")
    }

    private fun shader(type: Int, source: String): Int {
        val s = GL20.glCreateShader(type)
        GL20.glShaderSource(s, source)
        GL20.glCompileShader(s)
        if (GL20.glGetShaderi(s, GL20.GL_COMPILE_STATUS) == 0) {
            Core.LOG.warn("Erase shader failed to compile: {}", GL20.glGetShaderInfoLog(s, LOG_LENGTH))
            return 0
        }
        return s
    }

    private fun fail(reason: String) {
        if (!broken) {
            broken = true
            program = 0
            Core.LOG.warn("Erase shader switched off ({}); erased bodies fade out instead", reason)
        }
    }
}
