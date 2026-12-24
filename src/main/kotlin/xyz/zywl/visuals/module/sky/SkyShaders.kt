/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.sky

import net.minecraft.client.renderer.GlStateManager
import net.minecraft.client.renderer.texture.TextureUtil
import org.lwjgl.BufferUtils
import org.lwjgl.opengl.GL11
import org.lwjgl.opengl.GL20
import org.lwjgl.opengl.GLContext
import xyz.zywl.visuals.asset.AssetSource
import xyz.zywl.visuals.asset.ShaderFiles
import xyz.zywl.visuals.core.Core
import java.nio.Buffer

internal class SkyShaders {
    private val programs = arrayOfNulls<Program>(SkyStyle.entries.size)
    private val failed = BooleanArray(SkyStyle.entries.size)
    private var head: String? = null
    private var tail: String? = null
    private var sourcesFailed = false
    private var noiseTexture = -1
    private var compositeProgram = -1
    private var compositeTex = 0
    private var compositeAlpha = 0
    private var filesGeneration = AssetSource.generation()
    private var supported: Boolean? = null

    private fun checkFiles() {
        val generation = AssetSource.generation()
        if (generation == filesGeneration) return
        filesGeneration = generation
        for (index in programs.indices) {
            val program = programs[index]
            if (program != null) {
                GL20.glDeleteProgram(program.id)
                programs[index] = null
            }
            failed[index] = false
        }
        head = null
        tail = null
        sourcesFailed = false
        if (compositeProgram > 0) GL20.glDeleteProgram(compositeProgram)
        compositeProgram = -1
    }

    fun get(style: SkyStyle): Program? {
        checkFiles()
        val index = style.ordinal
        if (programs[index] != null || failed[index]) return programs[index]
        if (!GLContext.getCapabilities().OpenGL20 || !loadSources()) {
            failed[index] = true
            return null
        }
        val body = read("styles/" + style.shaderName() + ".glsl")
        val vertex = ShaderFiles.text(VERTEX)
        val prelude = ShaderFiles.text(PRELUDE)
        if (body == null || vertex == null || prelude == null) {
            if (AssetSource.ready()) Core.LOG.warn("Sky style {} has no shader file", style.displayName())
            failed[index] = true
            return null
        }
        val id = link(vertex, prelude + head + "\n" + body + "\n" + tail, style.displayName())
        if (id == 0) {
            failed[index] = true
            return null
        }
        val program = Program(id)
        programs[index] = program
        return program
    }

    fun isAvailable(style: SkyStyle): Boolean = get(style) != null

    fun supported(): Boolean {
        val cached = supported
        if (cached != null) return cached
        val available = GLContext.getCapabilities().OpenGL20
        supported = available
        return available
    }

    fun composite(): Int {
        checkFiles()
        if (compositeProgram < 0) {
            val vertex = ShaderFiles.text(COMPOSITE_VERTEX)
            val fragment = ShaderFiles.text(COMPOSITE_FRAGMENT)
            compositeProgram = if (vertex == null || fragment == null) 0 else link(vertex, fragment, "composite")
            if (compositeProgram != 0) {
                compositeTex = GL20.glGetUniformLocation(compositeProgram, "uTex")
                compositeAlpha = GL20.glGetUniformLocation(compositeProgram, "uAlpha")
            }
        }
        return compositeProgram
    }

    fun compositeTexLocation(): Int = compositeTex

    fun compositeAlphaLocation(): Int = compositeAlpha

    private fun loadSources(): Boolean {
        if (head != null) return true
        if (sourcesFailed) return false
        head = read("head.glsl")
        tail = read("tail.glsl")
        if (head == null || tail == null) {
            if (AssetSource.ready()) Core.LOG.warn("Sky shaders are missing from the mod's files; the vanilla sky stays")
            sourcesFailed = true
            head = null
            return false
        }
        return true
    }

    fun noiseTexture(): Int {
        if (noiseTexture >= 0) return noiseTexture
        val red = IntArray(NOISE_SIDE * NOISE_SIDE)
        val blue = IntArray(NOISE_SIDE * NOISE_SIDE)
        var seed = -1640531527
        for (i in red.indices) {
            seed = stepNoise(seed)
            red[i] = seed and 0xFF
            seed = stepNoise(seed)
            blue[i] = seed and 0xFF
        }
        val data = BufferUtils.createByteBuffer(NOISE_SIDE * NOISE_SIDE * 4)
        for (y in 0 until NOISE_SIDE) {
            for (x in 0 until NOISE_SIDE) {
                val i = y * NOISE_SIDE + x
                val j = ((y + 17) and 0xFF) * NOISE_SIDE + ((x + 37) and 0xFF)
                data.put(red[i].toByte()).put(red[j].toByte()).put(blue[i].toByte()).put(blue[j].toByte())
            }
        }
        (data as Buffer).flip()
        noiseTexture = TextureUtil.glGenTextures()
        GlStateManager.bindTexture(noiseTexture)
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR)
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR)
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL11.GL_REPEAT)
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL11.GL_REPEAT)
        GL11.glTexImage2D(
            GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA8, NOISE_SIDE, NOISE_SIDE, 0, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, data
        )
        return noiseTexture
    }

    class Program(@JvmField val id: Int) {
        @JvmField val meteorA = IntArray(4)
        @JvmField val meteorB = IntArray(4)
        @JvmField val noise = loc(id, "uNoise")
        @JvmField val time = loc(id, "uTime")
        @JvmField val detail = loc(id, "uDetail")
        @JvmField val scale = loc(id, "uScale")
        @JvmField val colA = loc(id, "uColA")
        @JvmField val colB = loc(id, "uColB")
        @JvmField val parallax = loc(id, "uParallax")
        @JvmField val clouds = loc(id, "uClouds")
        @JvmField val sunOwn = loc(id, "uSunOwn")
        @JvmField val rain = loc(id, "uRain")
        @JvmField val flash = loc(id, "uFlash")
        @JvmField val flashDir = loc(id, "uFlashDir")
        @JvmField val stars = loc(id, "uStars")
        @JvmField val twinkle = loc(id, "uTwinkle")
        @JvmField val starCol = loc(id, "uStarCol")

        init {
            for (i in 0 until 4) {
                meteorA[i] = loc(id, "uMeteorA[" + i + "]")
                meteorB[i] = loc(id, "uMeteorB[" + i + "]")
            }
        }

        @JvmField val bright = loc(id, "uBright")
        @JvmField val sat = loc(id, "uSat")
        @JvmField val alpha = loc(id, "uAlpha")
        @JvmField val spin = loc(id, "uSpin")
        @JvmField val custom = loc(id, "uCustom")
        @JvmField val image = loc(id, "uImage")
        @JvmField val hasImage = loc(id, "uHasImage")
        @JvmField val optA = loc(id, "uOptA")
        @JvmField val optB = loc(id, "uOptB")
        @JvmField val beat = loc(id, "uBeat")
        @JvmField val look = loc(id, "uLook")
        @JvmField val contrast = loc(id, "uContrast")

        private companion object {
            fun loc(program: Int, name: String): Int = GL20.glGetUniformLocation(program, name)
        }
    }

    companion object {
        private const val VERTEX = "sky/sky.vsh"
        private const val PRELUDE = "sky/prelude.glsl"
        const val COMPOSITE_VERTEX = "sky/composite.vsh"
        const val COMPOSITE_FRAGMENT = "sky/composite.fsh"
        private const val NOISE_SIDE = 256

        private fun read(path: String): String? = ShaderFiles.text("sky/" + path)

        private fun link(vertex: String, fragment: String, name: String): Int {
            val previous = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM)
            try {
                val vs = compile(GL20.GL_VERTEX_SHADER, vertex, name)
                val fs = compile(GL20.GL_FRAGMENT_SHADER, fragment, name)
                if (vs == 0 || fs == 0) return 0
                val program = GL20.glCreateProgram()
                GL20.glAttachShader(program, vs)
                GL20.glAttachShader(program, fs)
                GL20.glLinkProgram(program)
                GL20.glDeleteShader(vs)
                GL20.glDeleteShader(fs)
                if (GL20.glGetProgrami(program, GL20.GL_LINK_STATUS) == 0) {
                    Core.LOG.warn("Sky shader '{}' failed to link: {}", name, GL20.glGetProgramInfoLog(program, 4096))
                    GL20.glDeleteProgram(program)
                    return 0
                }
                return program
            } catch (error: LinkageError) {
                Core.LOG.warn("Sky shader '{}' failed", name, error)
                return 0
            } catch (error: RuntimeException) {
                Core.LOG.warn("Sky shader '{}' failed", name, error)
                return 0
            } finally {
                GL20.glUseProgram(previous)
            }
        }

        private fun compile(type: Int, source: String, name: String): Int {
            val shader = GL20.glCreateShader(type)
            GL20.glShaderSource(shader, source)
            GL20.glCompileShader(shader)
            if (GL20.glGetShaderi(shader, GL20.GL_COMPILE_STATUS) == 0) {
                Core.LOG.warn("Sky shader '{}' failed to compile: {}", name, GL20.glGetShaderInfoLog(shader, 4096))
                GL20.glDeleteShader(shader)
                return 0
            }
            return shader
        }

        private fun stepNoise(seed: Int): Int {
            var x = seed xor (seed shl 13)
            x = x xor (x ushr 17)
            return x xor (x shl 5)
        }
    }
}
