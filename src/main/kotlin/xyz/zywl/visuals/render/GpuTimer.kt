/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.render

import kotlin.math.min
import org.lwjgl.opengl.GL15
import org.lwjgl.opengl.GL33
import org.lwjgl.opengl.GLContext

class GpuTimer {
    private val queries = IntArray(SLOTS)
    private val pending = BooleanArray(SLOTS)
    private var next = 0
    private var checked = false
    private var supported = false
    private var running = false
    private var millis = 0.0f
    private var least = 0.0f

    fun begin() {
        try {
            if (!checked) {
                checked = true
                supported = GLContext.getCapabilities().OpenGL33
                if (supported) {
                    for (i in 0 until SLOTS) {
                        queries[i] = GL15.glGenQueries()
                    }
                }
            }
            if (!supported || running) {
                return
            }
            collect()
            if (pending[next]) {
                return
            }
            GL15.glBeginQuery(GL33.GL_TIME_ELAPSED, queries[next])
            running = true
        } catch (e: LinkageError) {
            unsupported()
        } catch (e: RuntimeException) {
            unsupported()
        }
    }

    private fun unsupported() {
        supported = false
        running = false
    }

    fun end() {
        if (!running) {
            return
        }
        running = false
        try {
            GL15.glEndQuery(GL33.GL_TIME_ELAPSED)
            pending[next] = true
            next = (next + 1) % SLOTS
        } catch (e: LinkageError) {
            supported = false
        } catch (e: RuntimeException) {
            supported = false
        }
    }

    private fun collect() {
        for (i in 0 until SLOTS) {
            if (!pending[i] || GL15.glGetQueryObjecti(queries[i], GL15.GL_QUERY_RESULT_AVAILABLE) == 0) {
                continue
            }
            val nanos = GL33.glGetQueryObjecti64(queries[i], GL15.GL_QUERY_RESULT)
            pending[i] = false
            val ms = nanos.toFloat() / 1000000.0f
            millis = if (millis == 0.0f) ms else millis + (ms - millis) * 0.1f
            least = if (least == 0.0f) ms else min(least, ms)
        }
    }

    fun millis(): Float = millis

    fun least(): Float = least

    fun reset() {
        millis = 0.0f
        least = 0.0f
    }

    private companion object {
        private const val SLOTS = 4
    }
}
