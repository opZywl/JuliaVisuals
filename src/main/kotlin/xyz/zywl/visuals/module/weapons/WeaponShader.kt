/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.weapons

import org.lwjgl.opengl.GL11
import org.lwjgl.opengl.GL20
import org.lwjgl.opengl.GLContext
import xyz.zywl.visuals.asset.AssetSource
import xyz.zywl.visuals.asset.ShaderFiles
import xyz.zywl.visuals.core.Core

internal class WeaponShader {
    private var weapon: Program? = null
    private var composite: Program? = null
    private var blur: Program? = null
    private var icon: Program? = null
    private var beam: Program? = null
    private var pixel: Program? = null
    private var pixelFx: Program? = null
    private var weaponFailed = false
    private var compositeFailed = false
    private var blurFailed = false
    private var iconFailed = false
    private var beamFailed = false
    private var pixelFailed = false
    private var pixelFxFailed = false
    private var supported: Boolean? = null
    private var filesGeneration = AssetSource.generation()

    private fun checkFiles() {
        val g = AssetSource.generation()
        if (g == filesGeneration) return
        filesGeneration = g
        for (p in arrayOf(weapon, composite, blur, icon, beam, pixel, pixelFx)) {
            if (p == null) continue
            GL20.glDeleteProgram(p.id)
        }
        pixelFx = null
        pixel = null
        beam = null
        icon = null
        blur = null
        composite = null
        weapon = null
        pixelFxFailed = false
        pixelFailed = false
        beamFailed = false
        iconFailed = false
        blurFailed = false
        compositeFailed = false
        weaponFailed = false
    }

    fun pixel(): Program? {
        checkFiles()
        if (pixel == null && !pixelFailed) {
            val p = make("pixel.vsh", "pixel.fsh", "pixel")
            pixel = p
            pixelFailed = p == null
            configure(p) {
                set1i("uPalette", 0)
                set1i("uGlintTex", 2)
            }
        }
        return pixel
    }

    fun pixelFx(): Program? {
        checkFiles()
        if (pixelFx == null && !pixelFxFailed) {
            val p = make("composite.vsh", "pixelfx.fsh", "pixelfx")
            pixelFx = p
            pixelFxFailed = p == null
            configure(p) {
                set1i("uTex", 0)
                set1f("uLevels", 4.0f)
            }
        }
        return pixelFx
    }

    fun beam(): Program? {
        checkFiles()
        if (beam == null && !beamFailed) {
            val p = make("beam.vsh", "beam.fsh", "beam")
            beam = p
            beamFailed = p == null
            configure(p) { set1i("uTex", 0) }
        }
        return beam
    }

    fun supported(): Boolean {
        supported?.let { return it }
        val available = try {
            GLContext.getCapabilities().OpenGL20
        } catch (_: LinkageError) {
            false
        } catch (_: RuntimeException) {
            false
        }
        supported = available
        return available
    }

    fun weapon(): Program? {
        checkFiles()
        if (weapon == null && !weaponFailed) {
            val p = make("weapon.vsh", "weapon.fsh", "weapon")
            weapon = p
            weaponFailed = p == null
            configure(p) {
                set1i("uAlbedo", 0)
                set1i("uMaterial", 1)
                set1i("uNormalMap", 2)
            }
        }
        return weapon
    }

    fun composite(): Program? {
        checkFiles()
        if (composite == null && !compositeFailed) {
            val p = make("composite.vsh", "composite.fsh", "composite")
            composite = p
            compositeFailed = p == null
            configure(p) {
                set1i("uTex", 0)
                set1i("uBloomTex", 1)
            }
        }
        return composite
    }

    fun blur(): Program? {
        checkFiles()
        if (blur == null && !blurFailed) {
            val p = make("composite.vsh", "blur.fsh", "blur")
            blur = p
            blurFailed = p == null
            configure(p) { set1i("uTex", 0) }
        }
        return blur
    }

    fun icon(): Program? {
        checkFiles()
        if (icon == null && !iconFailed) {
            val p = make("icon.vsh", "icon.fsh", "icon")
            icon = p
            iconFailed = p == null
            configure(p) { set1i("uTex", 0) }
        }
        return icon
    }

    fun weaponFailed(): Boolean {
        checkFiles()
        return weaponFailed
    }

    private inline fun configure(program: Program?, uniforms: Program.() -> Unit) {
        if (program == null) return
        val previous = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM)
        program.use()
        program.uniforms()
        GL20.glUseProgram(previous)
    }

    private fun make(vertex: String, fragment: String, name: String): Program? {
        if (!supported()) return null
        val vs = read(vertex)
        val fs = read(fragment)
        if (vs == null || fs == null) {
            if (AssetSource.ready()) {
                Core.LOG.warn("Weapon shader '{}' is missing from the mod's files", *arrayOf<Any>(name))
            }
            return null
        }
        val id = link(vs, fs, name)
        return if (id == 0) null else Program(id)
    }

    internal class Program(@JvmField val id: Int) {
        private val locations = HashMap<String, Int>()

        fun loc(name: String): Int =
            locations.getOrPut(name) { GL20.glGetUniformLocation(id, name) }

        fun use() {
            GL20.glUseProgram(id)
        }

        fun set1f(name: String, v: Float) {
            val l = loc(name)
            if (l >= 0) GL20.glUniform1f(l, v)
        }

        fun set2f(name: String, a: Float, b: Float) {
            val l = loc(name)
            if (l >= 0) GL20.glUniform2f(l, a, b)
        }

        fun set3f(name: String, a: Float, b: Float, c: Float) {
            val l = loc(name)
            if (l >= 0) GL20.glUniform3f(l, a, b, c)
        }

        fun set4f(name: String, a: Float, b: Float, c: Float, d: Float) {
            val l = loc(name)
            if (l >= 0) GL20.glUniform4f(l, a, b, c, d)
        }

        fun setColor(name: String, argb: Int) {
            set3f(
                name,
                ((argb shr 16) and 0xFF).toFloat() / 255.0f,
                ((argb shr 8) and 0xFF).toFloat() / 255.0f,
                (argb and 0xFF).toFloat() / 255.0f,
            )
        }

        fun set1i(name: String, v: Int) {
            val l = loc(name)
            if (l >= 0) GL20.glUniform1i(l, v)
        }
    }

    companion object {
        private const val ROOT = "weapons/"

        @JvmStatic
        fun read(path: String?): String? = ShaderFiles.text(ROOT + path)

        private fun link(vertex: String, fragment: String, name: String): Int {
            val previous = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM)
            try {
                val vs = compile(GL20.GL_VERTEX_SHADER, vertex, name)
                val fs = compile(GL20.GL_FRAGMENT_SHADER, fragment, name)
                if (vs == 0 || fs == 0) return 0
                val p = GL20.glCreateProgram()
                GL20.glAttachShader(p, vs)
                GL20.glAttachShader(p, fs)
                GL20.glLinkProgram(p)
                GL20.glDeleteShader(vs)
                GL20.glDeleteShader(fs)
                if (GL20.glGetProgrami(p, GL20.GL_LINK_STATUS) == 0) {
                    Core.LOG.warn("Weapon shader '{}' failed to link: {}", *arrayOf<Any>(name, GL20.glGetProgramInfoLog(p, 4096)))
                    GL20.glDeleteProgram(p)
                    return 0
                }
                return p
            } catch (e: LinkageError) {
                Core.LOG.warn("Weapon shader '{}' failed", *arrayOf<Any>(name, e))
                return 0
            } catch (e: RuntimeException) {
                Core.LOG.warn("Weapon shader '{}' failed", *arrayOf<Any>(name, e))
                return 0
            } finally {
                GL20.glUseProgram(previous)
            }
        }

        private fun compile(type: Int, source: String, name: String): Int {
            val s = GL20.glCreateShader(type)
            GL20.glShaderSource(s, source)
            GL20.glCompileShader(s)
            if (GL20.glGetShaderi(s, GL20.GL_COMPILE_STATUS) == 0) {
                Core.LOG.warn("Weapon shader '{}' failed to compile: {}", *arrayOf<Any>(name, GL20.glGetShaderInfoLog(s, 4096)))
                GL20.glDeleteShader(s)
                return 0
            }
            return s
        }
    }
}
