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
import xyz.zywl.visuals.render.Camera
import xyz.zywl.visuals.render.GlSave
import xyz.zywl.visuals.render.OptiFineCompat

object BodyLookShader {
    const val FEET_UP = 0
    const val HEAD_DOWN = 1
    const val FROM_POINT = 2
    private const val VERT = "look/body.vsh"
    private const val FRAG = "look/body.fsh"
    private const val LOG_LENGTH = 2048
    private var compiled = false
    private var broken = false
    private var filesGeneration = -1
    private var program = 0
    private var uRight = 0
    private var uUp = 0
    private var uBack = 0
    private var uEye = 0
    private var uLit = 0
    private var uMode = 0
    private var uOrigin = 0
    private var uSpan = 0
    private var uProgress = 0
    private var uNoise = 0
    private var uEdge = 0
    private var uEdgeColor = 0
    private var uSide = 0
    private var uAlphaCut = 0
    private var previous = 0
    private var forceFallback = false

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
    fun begin(
        cam: Camera,
        mode: Int,
        ox: Double, oy: Double, oz: Double,
        span: Float, progress: Float, noise: Float, edge: Float,
        edgeColor: Int, side: Int, lit: Boolean, alphaCut: Float,
    ) {
        previous = GlSave.boundProgram()
        GL20.glUseProgram(program)
        GL20.glUniform3f(uRight, cam.rightX.toFloat(), cam.rightY.toFloat(), cam.rightZ.toFloat())
        GL20.glUniform3f(uUp, cam.upX.toFloat(), cam.upY.toFloat(), cam.upZ.toFloat())
        GL20.glUniform3f(uBack, (-cam.forwardX).toFloat(), (-cam.forwardY).toFloat(), (-cam.forwardZ).toFloat())
        GL20.glUniform3f(uEye, cam.posX.toFloat(), cam.posY.toFloat(), cam.posZ.toFloat())
        GL20.glUniform1i(uMode, mode)
        GL20.glUniform3f(uOrigin, ox.toFloat(), oy.toFloat(), oz.toFloat())
        GL20.glUniform1f(uSpan, max(0.05f, span))
        GL20.glUniform1f(uProgress, max(0.0f, min(1.0f, progress)))
        GL20.glUniform1f(uNoise, max(0.0f, min(1.0f, noise)))
        GL20.glUniform1f(uEdge, max(0.005f, edge))
        GL20.glUniform4f(
            uEdgeColor,
            ((edgeColor shr 16) and 0xFF).toFloat() / 255.0f,
            ((edgeColor shr 8) and 0xFF).toFloat() / 255.0f,
            (edgeColor and 0xFF).toFloat() / 255.0f,
            (edgeColor ushr 24).toFloat() / 255.0f,
        )
        GL20.glUniform1f(uSide, side.toFloat())
        GL20.glUniform1f(uLit, if (lit) 1.0f else 0.0f)
        GL20.glUniform1f(uAlphaCut, alphaCut)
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
                Core.LOG.warn("Body look shader failed to link: {}", GL20.glGetProgramInfoLog(p, LOG_LENGTH))
                fail("the shader did not link")
                return
            }
            program = p
            uRight = GL20.glGetUniformLocation(p, "uRight")
            uUp = GL20.glGetUniformLocation(p, "uUp")
            uBack = GL20.glGetUniformLocation(p, "uBack")
            uEye = GL20.glGetUniformLocation(p, "uEye")
            uLit = GL20.glGetUniformLocation(p, "uLit")
            uMode = GL20.glGetUniformLocation(p, "uMode")
            uOrigin = GL20.glGetUniformLocation(p, "uOrigin")
            uSpan = GL20.glGetUniformLocation(p, "uSpan")
            uProgress = GL20.glGetUniformLocation(p, "uProgress")
            uNoise = GL20.glGetUniformLocation(p, "uNoise")
            uEdge = GL20.glGetUniformLocation(p, "uEdge")
            uEdgeColor = GL20.glGetUniformLocation(p, "uEdgeColor")
            uSide = GL20.glGetUniformLocation(p, "uSide")
            uAlphaCut = GL20.glGetUniformLocation(p, "uAlphaCut")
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
        Core.LOG.warn("Body look shader setup failed", e)
        fail("shader setup failed")
    }

    private fun shader(type: Int, source: String): Int {
        val s = GL20.glCreateShader(type)
        GL20.glShaderSource(s, source)
        GL20.glCompileShader(s)
        if (GL20.glGetShaderi(s, GL20.GL_COMPILE_STATUS) == 0) {
            Core.LOG.warn("Body look shader failed to compile: {}", GL20.glGetShaderInfoLog(s, LOG_LENGTH))
            return 0
        }
        return s
    }

    private fun fail(reason: String) {
        if (!broken) {
            broken = true
            program = 0
            Core.LOG.warn("Body look shader switched off ({}); looks change with a crossfade instead", reason)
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
