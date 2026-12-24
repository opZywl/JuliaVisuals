/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.weapons

import java.nio.ByteBuffer
import java.nio.ByteOrder
import net.minecraft.client.renderer.OpenGlHelper
import org.lwjgl.opengl.GL11

internal class WeaponMesh private constructor() {
    @JvmField val parts: MutableList<Part> = ArrayList()
    @JvmField val min = FloatArray(3)
    @JvmField val max = FloatArray(3)
    @JvmField var triangles = 0
    private var vertexData: ByteBuffer? = null
    private var indexData: ByteBuffer? = null
    private var vbo = -1
    private var ibo = -1
    private var indexCount = 0
    @JvmField var bytes = 0L

    fun uploaded(): Boolean = vbo >= 0

    fun upload() {
        val verts = vertexData
        if (vbo >= 0 || verts == null) return
        vbo = OpenGlHelper.glGenBuffers()
        OpenGlHelper.glBindBuffer(OpenGlHelper.GL_ARRAY_BUFFER, vbo)
        OpenGlHelper.glBufferData(OpenGlHelper.GL_ARRAY_BUFFER, verts, OpenGlHelper.GL_STATIC_DRAW)
        OpenGlHelper.glBindBuffer(OpenGlHelper.GL_ARRAY_BUFFER, 0)
        ibo = OpenGlHelper.glGenBuffers()
        OpenGlHelper.glBindBuffer(GL_ELEMENT_ARRAY_BUFFER, ibo)
        val indices = indexData
        OpenGlHelper.glBufferData(GL_ELEMENT_ARRAY_BUFFER, indices, OpenGlHelper.GL_STATIC_DRAW)
        OpenGlHelper.glBindBuffer(GL_ELEMENT_ARRAY_BUFFER, 0)
        bytes = (verts.limit() + indices!!.limit()).toLong()
        vertexData = null
        indexData = null
    }

    fun delete() {
        if (vbo >= 0) {
            OpenGlHelper.glDeleteBuffers(vbo)
            OpenGlHelper.glDeleteBuffers(ibo)
            ibo = -1
            vbo = -1
        }
        vertexData = null
        indexData = null
    }

    fun begin() {
        OpenGlHelper.glBindBuffer(OpenGlHelper.GL_ARRAY_BUFFER, vbo)
        OpenGlHelper.glBindBuffer(GL_ELEMENT_ARRAY_BUFFER, ibo)
        GL11.glVertexPointer(3, 5126, STRIDE, 0L)
        GL11.glNormalPointer(5122, STRIDE, 12L)
        OpenGlHelper.setClientActiveTexture(OpenGlHelper.defaultTexUnit)
        GL11.glTexCoordPointer(2, 5126, STRIDE, 20L)
        GL11.glEnableClientState(32884)
        GL11.glEnableClientState(32885)
        GL11.glEnableClientState(32888)
    }

    fun draw(p: Part) {
        if (p.count > 0) GL11.glDrawElements(4, p.count, 5125, p.first.toLong() * 4L)
    }

    fun drawAll() {
        GL11.glDrawElements(4, indexCount, 5125, 0L)
    }

    fun part(name: String?): Part? {
        for (part in parts) {
            if (part.name == name) return part
        }
        return null
    }

    class Part(@JvmField val name: String, @JvmField val first: Int, @JvmField val count: Int) {
        @JvmField val min = FloatArray(3)
        @JvmField val max = FloatArray(3)
        @JvmField val uvRect = FloatArray(4)
    }

    private class Key(src: FloatArray, at: Int) {
        private val d = FloatArray(8)
        private val hash: Int

        init {
            System.arraycopy(src, at, d, 0, 8)
            var h = 1
            for (f in d) h = 31 * h + java.lang.Float.floatToIntBits(f)
            hash = h
        }

        override fun hashCode(): Int = hash

        override fun equals(other: Any?): Boolean {
            if (other !is Key) return false
            for (i in 0 until 8) {
                if (java.lang.Float.floatToIntBits(d[i]) != java.lang.Float.floatToIntBits(other.d[i])) return false
            }
            return true
        }
    }

    companion object {
        const val STRIDE = 28
        private const val GL_ELEMENT_ARRAY_BUFFER = 34963

        @JvmStatic
        fun build(model: ObjModel): WeaponMesh {
            val mesh = WeaponMesh()
            val corners = model.triangles() * 3
            var verts = ByteBuffer.allocateDirect(Math.max(1792, corners * STRIDE / 2)).order(ByteOrder.nativeOrder())
            val indices = IntArray(corners)
            var vertexCount = 0
            var n = 0
            for (k in 0 until 3) {
                mesh.min[k] = model.min[k]
                mesh.max[k] = model.max[k]
            }
            for (p in model.parts.values) {
                val seen = HashMap<Key, Int>(p.floats / 8)
                val first = n
                val part = Part(p.name, first, 0)
                val pmin = part.min
                val pmax = part.max
                pmin.fill(Float.MAX_VALUE)
                pmax.fill(-Float.MAX_VALUE)
                var u0 = Float.MAX_VALUE
                var v0 = Float.MAX_VALUE
                var u1 = -Float.MAX_VALUE
                var v1 = -Float.MAX_VALUE
                for (i in 0 until p.floats step 8) {
                    val key = Key(p.data, i)
                    var index = seen[key]
                    if (index == null) {
                        index = vertexCount++
                        seen[key] = index
                        if (verts.remaining() < STRIDE) {
                            val bigger = ByteBuffer.allocateDirect(verts.capacity() * 2).order(ByteOrder.nativeOrder())
                            verts.flip()
                            bigger.put(verts)
                            verts = bigger
                        }
                        val x = p.data[i]
                        val y = p.data[i + 1]
                        val z = p.data[i + 2]
                        verts.putFloat(x).putFloat(y).putFloat(z)
                        var nx = p.data[i + 3]
                        var ny = p.data[i + 4]
                        var nz = p.data[i + 5]
                        var l = Math.sqrt((nx * nx + ny * ny + nz * nz).toDouble()).toFloat()
                        if (l < 1.0E-6f) {
                            nx = 0.0f
                            ny = 1.0f
                            nz = 0.0f
                            l = 1.0f
                        }
                        verts.putShort(toShort(nx / l)).putShort(toShort(ny / l)).putShort(toShort(nz / l)).putShort(0)
                        val u = p.data[i + 6]
                        val v = p.data[i + 7]
                        verts.putFloat(u).putFloat(v)
                        pmin[0] = Math.min(pmin[0], x)
                        pmin[1] = Math.min(pmin[1], y)
                        pmin[2] = Math.min(pmin[2], z)
                        pmax[0] = Math.max(pmax[0], x)
                        pmax[1] = Math.max(pmax[1], y)
                        pmax[2] = Math.max(pmax[2], z)
                        u0 = Math.min(u0, u)
                        v0 = Math.min(v0, v)
                        u1 = Math.max(u1, u)
                        v1 = Math.max(v1, v)
                    }
                    indices[n++] = index
                }
                val done = Part(p.name, first, n - first)
                System.arraycopy(pmin, 0, done.min, 0, 3)
                System.arraycopy(pmax, 0, done.max, 0, 3)
                done.uvRect[0] = u0
                done.uvRect[1] = v0
                done.uvRect[2] = u1
                done.uvRect[3] = v1
                mesh.parts.add(done)
            }
            verts.flip()
            mesh.vertexData = verts
            val idx = ByteBuffer.allocateDirect(n * 4).order(ByteOrder.nativeOrder())
            for (i in 0 until n) idx.putInt(indices[i])
            idx.flip()
            mesh.indexData = idx
            mesh.indexCount = n
            mesh.triangles = n / 3
            return mesh
        }

        private fun toShort(v: Float): Short = Math.round(Math.max(-1.0f, Math.min(1.0f, v)) * 32767.0f).toShort()

        @JvmStatic
        fun end() {
            GL11.glDisableClientState(32884)
            GL11.glDisableClientState(32885)
            GL11.glDisableClientState(32888)
            OpenGlHelper.glBindBuffer(OpenGlHelper.GL_ARRAY_BUFFER, 0)
            OpenGlHelper.glBindBuffer(GL_ELEMENT_ARRAY_BUFFER, 0)
        }
    }
}
