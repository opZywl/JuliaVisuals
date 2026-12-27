/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.render.post

import org.lwjgl.opengl.GL20
import xyz.zywl.visuals.asset.ShaderFiles

class PostProgram private constructor(private val name: String, private val id: Int) {
    fun use() {
        GL20.glUseProgram(id)
    }

    fun uniform(uniform: String): Int = GL20.glGetUniformLocation(id, uniform)

    fun name(): String = name

    fun delete() {
        GL20.glDeleteProgram(id)
    }

    companion object {
        private const val VERTEX = "post/fullscreen.vsh"
        private const val LOG_LENGTH = 2048

        @JvmStatic
        fun linkFile(name: String, fragmentFile: String, vararg samplers: String): PostProgram =
            link(name, ShaderFiles.require(fragmentFile), *samplers)

        @JvmStatic
        fun link(name: String, fragment: String, vararg samplers: String): PostProgram =
            linkBoth(name, ShaderFiles.require(VERTEX), fragment, *samplers)

        @JvmStatic
        fun linkBoth(name: String, vertex: String, fragment: String, vararg samplers: String): PostProgram {
            val vs = compile(name, GL20.GL_VERTEX_SHADER, vertex)
            val fs = try {
                compile(name, GL20.GL_FRAGMENT_SHADER, fragment)
            } catch (e: IllegalStateException) {
                GL20.glDeleteShader(vs)
                throw e
            }
            val p = GL20.glCreateProgram()
            GL20.glAttachShader(p, vs)
            GL20.glAttachShader(p, fs)
            GL20.glLinkProgram(p)
            GL20.glDeleteShader(vs)
            GL20.glDeleteShader(fs)
            if (GL20.glGetProgrami(p, GL20.GL_LINK_STATUS) == 0) {
                val log = GL20.glGetProgramInfoLog(p, LOG_LENGTH)
                GL20.glDeleteProgram(p)
                throw IllegalStateException("the $name shader did not link: ${log.trim { it <= ' ' }}")
            }
            val program = PostProgram(name, p)
            GL20.glUseProgram(p)
            for (i in samplers.indices) {
                val at = GL20.glGetUniformLocation(p, samplers[i])
                if (at >= 0) {
                    GL20.glUniform1i(at, i)
                }
            }
            return program
        }

        private fun compile(name: String, type: Int, source: String): Int {
            val s = GL20.glCreateShader(type)
            GL20.glShaderSource(s, source)
            GL20.glCompileShader(s)
            if (GL20.glGetShaderi(s, GL20.GL_COMPILE_STATUS) == 0) {
                val log = GL20.glGetShaderInfoLog(s, LOG_LENGTH)
                GL20.glDeleteShader(s)
                throw IllegalStateException("the $name shader did not compile: ${log.trim { it <= ' ' }}")
            }
            return s
        }

        @JvmStatic
        fun set(at: Int, x: Float) {
            if (at >= 0) {
                GL20.glUniform1f(at, x)
            }
        }

        @JvmStatic
        fun set(at: Int, x: Float, y: Float) {
            if (at >= 0) {
                GL20.glUniform2f(at, x, y)
            }
        }

        @JvmStatic
        fun set(at: Int, x: Float, y: Float, z: Float) {
            if (at >= 0) {
                GL20.glUniform3f(at, x, y, z)
            }
        }

        @JvmStatic
        fun set(at: Int, x: Float, y: Float, z: Float, w: Float) {
            if (at >= 0) {
                GL20.glUniform4f(at, x, y, z, w)
            }
        }

        @JvmStatic
        fun delete(p: PostProgram?) {
            p?.delete()
        }
    }
}
