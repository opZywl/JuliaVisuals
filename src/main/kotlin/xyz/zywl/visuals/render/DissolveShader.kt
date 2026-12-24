/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.render

import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import net.minecraft.client.renderer.OpenGlHelper
import org.lwjgl.opengl.GL20
import xyz.zywl.visuals.asset.AssetSource
import xyz.zywl.visuals.asset.ShaderFiles
import xyz.zywl.visuals.core.Core

object DissolveShader {
    private const val VERT = "fx/dissolve.vsh"
    private const val FRAG = "fx/dissolve.fsh"
    private const val LOG_LENGTH = 2048
    private var compiled = false
    private var broken = false
    private var filesGeneration = -1
    private var program = 0
    private var uOrigin = 0
    private var uProgress = 0
    private var uNoise = 0
    private var uEdge = 0
    private var uEdgeColor = 0
    private var uAlpha = 0
    private var uLit = 0
    private var previous = 0

    @JvmStatic
    fun noiseAt(x: Double, y: Double, z: Double): Float =
        valueNoise(x.toFloat() * 7.0f, y.toFloat() * 7.0f, z.toFloat() * 7.0f) * 0.62f +
            valueNoise(x.toFloat() * 19.0f, y.toFloat() * 19.0f, z.toFloat() * 19.0f) * 0.38f

    @JvmStatic
    fun thresholdAt(sweep: Float, noise: Float, noiseShare: Float, edge: Float): Float {
        val v = sweep + (noise - sweep) * noiseShare
        return (v + edge) / (1.0f + edge)
    }

    private fun fract(v: Float): Float = v - floor(v.toDouble()).toFloat()

    private fun hash(x: Float, y: Float, z: Float): Float {
        val hx = fract(x * 0.3183099f + 0.1f) * 17.0f
        val hy = fract(y * 0.3183099f + 0.2f) * 17.0f
        val hz = fract(z * 0.3183099f + 0.3f) * 17.0f
        return fract(hx * hy * hz * (hx + hy + hz))
    }

    private fun valueNoise(x: Float, y: Float, z: Float): Float {
        val ix = floor(x.toDouble()).toFloat()
        val iy = floor(y.toDouble()).toFloat()
        val iz = floor(z.toDouble()).toFloat()
        var fx = x - ix
        var fy = y - iy
        var fz = z - iz
        fx = fx * fx * (3.0f - 2.0f * fx)
        fy = fy * fy * (3.0f - 2.0f * fy)
        fz = fz * fz * (3.0f - 2.0f * fz)
        val a = mix(hash(ix, iy, iz), hash(ix + 1.0f, iy, iz), fx)
        val b = mix(hash(ix, iy + 1.0f, iz), hash(ix + 1.0f, iy + 1.0f, iz), fx)
        val c = mix(hash(ix, iy, iz + 1.0f), hash(ix + 1.0f, iy, iz + 1.0f), fx)
        val d = mix(hash(ix, iy + 1.0f, iz + 1.0f), hash(ix + 1.0f, iy + 1.0f, iz + 1.0f), fx)
        return mix(mix(a, b, fy), mix(c, d, fy), fz)
    }

    private fun mix(a: Float, b: Float, t: Float): Float = a + (b - a) * t

    @JvmStatic
    fun available(): Boolean {
        if (OptiFineCompat.shadersActive()) {
            return false
        }
        if (!compiled || filesGeneration != AssetSource.generation()) {
            compile()
        }
        return program != 0 && !broken
    }

    internal fun begin(look: BodyProxy.Look, ox: Double, oy: Double, oz: Double) {
        begin(look, ox, oy, oz, look.lit && look.lightmap)
    }

    internal fun begin(look: BodyProxy.Look, ox: Double, oy: Double, oz: Double, lightmap: Boolean) {
        previous = GlSave.boundProgram()
        GL20.glUseProgram(program)
        GL20.glUniform3f(uOrigin, ox.toFloat(), oy.toFloat(), oz.toFloat())
        GL20.glUniform1f(uProgress, max(0.0f, min(1.0f, look.dissolve)))
        GL20.glUniform1f(uNoise, max(0.0f, min(1.0f, look.dissolveNoise)))
        GL20.glUniform1f(uEdge, max(0.005f, look.edgeWidth))
        val c = look.edgeColor
        GL20.glUniform4f(
            uEdgeColor,
            ((c shr 16) and 0xFF).toFloat() / 255.0f,
            ((c shr 8) and 0xFF).toFloat() / 255.0f,
            (c and 0xFF).toFloat() / 255.0f,
            1.0f,
        )
        GL20.glUniform1f(uAlpha, look.alpha)
        GL20.glUniform1f(uLit, if (lightmap) 1.0f else 0.0f)
    }

    internal fun end() {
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
                fail("the shader did not compile", null)
                return
            }
            val p = GL20.glCreateProgram()
            GL20.glAttachShader(p, vs)
            GL20.glAttachShader(p, fs)
            GL20.glLinkProgram(p)
            if (GL20.glGetProgrami(p, GL20.GL_LINK_STATUS) == 0) {
                Core.LOG.warn("Dissolve shader failed to link: {}", GL20.glGetProgramInfoLog(p, LOG_LENGTH))
                fail("the shader did not link", null)
                return
            }
            program = p
            uOrigin = GL20.glGetUniformLocation(p, "uOrigin")
            uProgress = GL20.glGetUniformLocation(p, "uProgress")
            uNoise = GL20.glGetUniformLocation(p, "uNoise")
            uEdge = GL20.glGetUniformLocation(p, "uEdge")
            uEdgeColor = GL20.glGetUniformLocation(p, "uEdgeColor")
            uAlpha = GL20.glGetUniformLocation(p, "uAlpha")
            uLit = GL20.glGetUniformLocation(p, "uLit")
            GL20.glUseProgram(p)
            GL20.glUniform1i(GL20.glGetUniformLocation(p, "uTex"), 0)
            GL20.glUniform1i(GL20.glGetUniformLocation(p, "uLightmap"), 1)
        } catch (e: LinkageError) {
            fail("shader setup failed", e)
        } catch (e: RuntimeException) {
            fail("shader setup failed", e)
        } finally {
            GL20.glUseProgram(before)
        }
    }

    private fun shader(type: Int, source: String): Int {
        val s = GL20.glCreateShader(type)
        GL20.glShaderSource(s, source)
        GL20.glCompileShader(s)
        if (GL20.glGetShaderi(s, GL20.GL_COMPILE_STATUS) == 0) {
            Core.LOG.warn("Dissolve shader failed to compile: {}", GL20.glGetShaderInfoLog(s, LOG_LENGTH))
            return 0
        }
        return s
    }

    private fun fail(reason: String, e: Throwable?) {
        if (!broken) {
            broken = true
            program = 0
            if (e != null) {
                Core.LOG.warn("Dissolve shader switched off ({}); bodies fade with sparkles instead", reason, e)
            } else {
                Core.LOG.warn("Dissolve shader switched off ({}); bodies fade with sparkles instead", reason)
            }
        }
    }
}
