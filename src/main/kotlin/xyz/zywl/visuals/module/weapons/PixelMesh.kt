/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.weapons

import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.ArrayList
import net.minecraft.client.renderer.OpenGlHelper
import org.lwjgl.opengl.GL11

internal class PixelMesh private constructor(@JvmField val far: Boolean) {
    @JvmField val parts: MutableList<Part> = ArrayList()
    @JvmField val min = FloatArray(3) { Float.MAX_VALUE }
    @JvmField val max = FloatArray(3) { -Float.MAX_VALUE }
    @JvmField var alongMin = 0.0f
    @JvmField var alongMax = 0.0f
    @JvmField var pixel = 0.0f
    @JvmField var stretch: Map<String, Float> = java.util.Collections.emptyMap()
    @JvmField var triangles = 0
    @JvmField var bakedTriangles = 0
    @JvmField var buildNanos = 0L
    private var vertexData: ByteBuffer? = null
    private var indexData: ByteBuffer? = null
    private var bakedIndexData: ByteBuffer? = null
    private var vbo = -1
    private var ibo = -1
    private var bvbo = -1
    private var bibo = -1
    @JvmField var bytes = 0L
    @JvmField var bakedQuads: IntArray? = null
    @JvmField var bakedQuadCount = 0
    private var bakedVertices: ByteBuffer? = null
    @JvmField var bakedKey = Long.MIN_VALUE

    fun uploaded(): Boolean = vbo >= 0

    fun hasBaked(): Boolean = bvbo >= 0

    fun upload() {
        if (vbo >= 0) return
        val vertices = vertexData ?: return
        vbo = buffer(OpenGlHelper.GL_ARRAY_BUFFER, vertices, OpenGlHelper.GL_STATIC_DRAW)
        val indices = indexData!!
        ibo = buffer(GL_ELEMENT_ARRAY_BUFFER, indices, OpenGlHelper.GL_STATIC_DRAW)
        bytes = (vertices.limit() + indices.limit()).toLong()
        val baked = bakedVertices
        if (baked != null) {
            bvbo = buffer(OpenGlHelper.GL_ARRAY_BUFFER, baked, GL_DYNAMIC_DRAW)
            val bakedIndices = bakedIndexData!!
            bibo = buffer(GL_ELEMENT_ARRAY_BUFFER, bakedIndices, OpenGlHelper.GL_STATIC_DRAW)
            bytes += (baked.limit() + bakedIndices.limit()).toLong()
            bakedIndexData = null
        }
        vertexData = null
        indexData = null
    }

    fun delete() {
        for (id in intArrayOf(vbo, ibo, bvbo, bibo)) {
            if (id < 0) continue
            OpenGlHelper.glDeleteBuffers(id)
        }
        bibo = -1
        bvbo = -1
        ibo = -1
        vbo = -1
        bakedIndexData = null
        indexData = null
        vertexData = null
        bakedVertices = null
    }

    fun bake(colors: IntArray, key: Long) {
        if (bvbo < 0) return
        val vertices = bakedVertices ?: return
        for (q in 0 until bakedQuadCount) {
            val c = colors[q]
            for (k in 0 until 4) {
                val at = (q * 4 + k) * STRIDE + 16
                vertices.put(at, (c shr 16).toByte()).put(at + 1, (c shr 8).toByte()).put(at + 2, c.toByte()).put(at + 3, (c ushr 24).toByte())
            }
        }
        vertices.position(0)
        OpenGlHelper.glBindBuffer(OpenGlHelper.GL_ARRAY_BUFFER, bvbo)
        OpenGlHelper.glBufferData(OpenGlHelper.GL_ARRAY_BUFFER, vertices, GL_DYNAMIC_DRAW)
        OpenGlHelper.glBindBuffer(OpenGlHelper.GL_ARRAY_BUFFER, 0)
        bakedKey = key
    }

    fun begin() {
        OpenGlHelper.glBindBuffer(OpenGlHelper.GL_ARRAY_BUFFER, vbo)
        OpenGlHelper.glBindBuffer(GL_ELEMENT_ARRAY_BUFFER, ibo)
        GL11.glVertexPointer(3, GL11.GL_FLOAT, STRIDE, 0L)
        GL11.glNormalPointer(GL11.GL_BYTE, STRIDE, 12L)
        OpenGlHelper.setClientActiveTexture(OpenGlHelper.defaultTexUnit)
        GL11.glTexCoordPointer(2, GL11.GL_SHORT, STRIDE, 16L)
        GL11.glEnableClientState(GL11.GL_VERTEX_ARRAY)
        GL11.glEnableClientState(GL11.GL_NORMAL_ARRAY)
        GL11.glEnableClientState(GL11.GL_TEXTURE_COORD_ARRAY)
    }

    fun beginShape() {
        OpenGlHelper.glBindBuffer(OpenGlHelper.GL_ARRAY_BUFFER, vbo)
        OpenGlHelper.glBindBuffer(GL_ELEMENT_ARRAY_BUFFER, ibo)
        GL11.glVertexPointer(3, GL11.GL_FLOAT, STRIDE, 0L)
        GL11.glNormalPointer(GL11.GL_BYTE, STRIDE, 12L)
        GL11.glEnableClientState(GL11.GL_VERTEX_ARRAY)
        GL11.glEnableClientState(GL11.GL_NORMAL_ARRAY)
    }

    fun beginBaked() {
        OpenGlHelper.glBindBuffer(OpenGlHelper.GL_ARRAY_BUFFER, bvbo)
        OpenGlHelper.glBindBuffer(GL_ELEMENT_ARRAY_BUFFER, bibo)
        GL11.glVertexPointer(3, GL11.GL_FLOAT, STRIDE, 0L)
        GL11.glNormalPointer(GL11.GL_BYTE, STRIDE, 12L)
        GL11.glColorPointer(4, GL11.GL_UNSIGNED_BYTE, STRIDE, 16L)
        GL11.glEnableClientState(GL11.GL_VERTEX_ARRAY)
        GL11.glEnableClientState(GL11.GL_NORMAL_ARRAY)
        GL11.glEnableClientState(GL11.GL_COLOR_ARRAY)
    }

    fun part(name: String?): Part? {
        for (p in parts) {
            if (p.name!!.equals(name)) return p
        }
        return null
    }

    class Part(@JvmField val name: String?) {
        @JvmField var first = 0
        @JvmField var count = 0
        @JvmField var bladeFirst = 0
        @JvmField var bladeCount = 0
        @JvmField var clearFirst = 0
        @JvmField var clearCount = 0
        @JvmField var haloFirst = 0
        @JvmField var haloCount = 0
        @JvmField var edgeHaloFirst = 0
        @JvmField var edgeHaloCount = 0
        @JvmField var bFirst = 0
        @JvmField var bCount = 0
        @JvmField var bGlowFirst = 0
        @JvmField var bGlowCount = 0
        @JvmField var bClearFirst = 0
        @JvmField var bClearCount = 0
        @JvmField val min = FloatArray(3) { Float.MAX_VALUE }
        @JvmField val max = FloatArray(3) { -Float.MAX_VALUE }
    }

    private class Grid {
        var minX = 0
        var minY = 0
        var minZ = 0
        var nx = 0
        var ny = 0
        var nz = 0
        lateinit var slot: ByteArray
        lateinit var part: ByteArray
        lateinit var info: ByteArray
        lateinit var boxes: Array<IntArray?>

        fun index(x: Int, y: Int, z: Int): Int = ((x - minX) * ny + (y - minY)) * nz + (z - minZ)
    }

    private class Builder {
        private var v = ByteBuffer.allocate(20480).order(ByteOrder.nativeOrder())
        private var idx = IntArray(1536)
        private var vertexCount = 0
        var indexCount = 0
            private set
        var quads = IntArray(1536)
            private set
        var quadCount = 0
            private set

        fun reset() {
            v.clear()
            quadCount = 0
            indexCount = 0
            vertexCount = 0
        }

        fun append(o: Builder) {
            ensure(o.vertexCount, o.indexCount)
            val base = vertexCount
            val src = o.v.duplicate()
            src.flip()
            v.put(src)
            for (i in 0 until o.indexCount) idx[indexCount++] = o.idx[i] + base
            vertexCount += o.vertexCount
            if (o.quadCount > 0) {
                val need = (quadCount + o.quadCount) * 6
                if (need > quads.size) quads = quads.copyOf(Math.max(quads.size * 2, need))
                System.arraycopy(o.quads, 0, quads, quadCount * 6, o.quadCount * 6)
                quadCount += o.quadCount
            }
        }

        private fun ensure(moreVertices: Int, moreIndices: Int) {
            if (v.remaining() < moreVertices * STRIDE) {
                val bigger = ByteBuffer.allocate(Math.max(v.capacity() * 2, v.position() + moreVertices * STRIDE)).order(ByteOrder.nativeOrder())
                v.flip()
                bigger.put(v)
                v = bigger
            }
            if (indexCount + moreIndices > idx.size) {
                idx = idx.copyOf(Math.max(idx.size * 2, indexCount + moreIndices))
            }
        }

        private fun vertex(x: Float, y: Float, z: Float, nx: Int, ny: Int, nz: Int, slot: Int, flags: Int) {
            v.putFloat(x).putFloat(y).putFloat(z)
            v.put((nx * 127).toByte()).put((ny * 127).toByte()).put((nz * 127).toByte()).put(0.toByte())
            v.putShort(slot.toShort()).putShort(flags.toShort())
            ++vertexCount
        }

        fun quad(a: Int, u: Int, w: Int, sign: Int, plane: Int, u0: Int, u1: Int, w0: Int, w1: Int, slot: Int, flags: Int, pixel: Float, part: Part?) {
            ensure(4, 6)
            val h = pixel * 0.5f
            val c = Array(4) { FloatArray(3) }
            val uw = if (sign > 0) arrayOf(intArrayOf(u0, w0), intArrayOf(u1, w0), intArrayOf(u1, w1), intArrayOf(u0, w1))
                else arrayOf(intArrayOf(u0, w0), intArrayOf(u0, w1), intArrayOf(u1, w1), intArrayOf(u1, w0))
            val base = vertexCount
            val nrm = IntArray(3)
            nrm[a] = sign
            for (k in 0 until 4) {
                c[k][a] = plane * h
                c[k][u] = uw[k][0] * h
                c[k][w] = uw[k][1] * h
                vertex(c[k][0], c[k][1], c[k][2], nrm[0], nrm[1], nrm[2], slot, flags)
                if (part == null) continue
                for (i in 0 until 3) {
                    part.min[i] = Math.min(part.min[i], c[k][i])
                    part.max[i] = Math.max(part.max[i], c[k][i])
                }
            }
            addIndices(base)
        }

        private fun addIndices(base: Int) {
            idx[indexCount++] = base
            idx[indexCount++] = base + 1
            idx[indexCount++] = base + 2
            idx[indexCount++] = base
            idx[indexCount++] = base + 2
            idx[indexCount++] = base + 3
        }

        fun bakedQuad(slot: Int, px: Int, py: Int, pz: Int, dir: Int, flags: Int) {
            if ((quadCount + 1) * 6 > quads.size) quads = quads.copyOf(quads.size * 2)
            val q = quadCount * 6
            quads[q] = slot
            quads[q + 1] = px
            quads[q + 2] = py
            quads[q + 3] = pz
            quads[q + 4] = dir
            quads[q + 5] = flags
            ++quadCount
        }

        fun halo(l: PixelModel.Layer, c: Int, r: Int, depth: Float, slot: Int, pixel: Float) {
            val sides = if (depth > 0.0f) 2 else 1
            for (side in 0 until sides) {
                ensure(4, 6)
                val off = if (side == 0) depth else -depth
                val q = Array(4) { FloatArray(3) }
                val a: Int
                when (l.plane!!) {
                    PixelModel.Plane.FRONT -> {
                        a = 2
                        val x0 = l.x + c
                        val y1 = l.y - r
                        val corners = arrayOf(floatArrayOf(x0, y1 - 1.0f), floatArrayOf(x0 + 1.0f, y1 - 1.0f), floatArrayOf(x0 + 1.0f, y1), floatArrayOf(x0, y1))
                        for (k in 0 until 4) {
                            q[k][0] = corners[k][0]
                            q[k][1] = corners[k][1]
                            q[k][2] = l.z + off
                        }
                    }
                    PixelModel.Plane.SIDE -> {
                        a = 0
                        val z0 = l.z + c
                        val y1 = l.y - r
                        val corners = arrayOf(floatArrayOf(z0, y1 - 1.0f), floatArrayOf(z0 + 1.0f, y1 - 1.0f), floatArrayOf(z0 + 1.0f, y1), floatArrayOf(z0, y1))
                        for (k in 0 until 4) {
                            q[k][0] = l.x + off
                            q[k][1] = corners[k][1]
                            q[k][2] = corners[k][0]
                        }
                    }
                    PixelModel.Plane.TOP -> {
                        a = 1
                        val x0 = l.x + c
                        val z0 = l.z + r
                        val corners = arrayOf(floatArrayOf(x0, z0), floatArrayOf(x0 + 1.0f, z0), floatArrayOf(x0 + 1.0f, z0 + 1.0f), floatArrayOf(x0, z0 + 1.0f))
                        for (k in 0 until 4) {
                            q[k][0] = corners[k][0]
                            q[k][1] = l.y + off
                            q[k][2] = corners[k][1]
                        }
                    }
                }
                val base = vertexCount
                val nrm = IntArray(3)
                nrm[a] = if (side == 0) 1 else -1
                for (k in 0 until 4) vertex(q[k][0] * pixel, q[k][1] * pixel, q[k][2] * pixel, nrm[0], nrm[1], nrm[2], slot, HALO)
                addIndices(base)
            }
        }

        fun vertices(): ByteBuffer {
            val out = ByteBuffer.allocateDirect(Math.max(STRIDE, v.position())).order(ByteOrder.nativeOrder())
            v.flip()
            out.put(v)
            out.flip()
            return out
        }

        fun indices(): ByteBuffer {
            val out = ByteBuffer.allocateDirect(Math.max(4, indexCount * 4)).order(ByteOrder.nativeOrder())
            for (i in 0 until indexCount) out.putInt(idx[i])
            out.flip()
            return out
        }
    }

    companion object {
        const val STRIDE = 20
        private const val GL_ELEMENT_ARRAY_BUFFER = 34963
        private const val GL_DYNAMIC_DRAW = 35048
        const val EDGE = 1
        const val HALF_X = 2
        const val HALF_Y = 4
        const val HALF_Z = 8
        const val HALO = 16
        const val FRONT = 32

        @JvmStatic
        fun draw(first: Int, count: Int) {
            if (count > 0) GL11.glDrawElements(GL11.GL_TRIANGLES, count, GL11.GL_UNSIGNED_INT, first * 4L)
        }

        @JvmStatic
        fun end() {
            GL11.glDisableClientState(GL11.GL_VERTEX_ARRAY)
            GL11.glDisableClientState(GL11.GL_NORMAL_ARRAY)
            GL11.glDisableClientState(GL11.GL_TEXTURE_COORD_ARRAY)
            GL11.glDisableClientState(GL11.GL_COLOR_ARRAY)
            OpenGlHelper.glBindBuffer(OpenGlHelper.GL_ARRAY_BUFFER, 0)
            OpenGlHelper.glBindBuffer(GL_ELEMENT_ARRAY_BUFFER, 0)
        }

        private fun buffer(target: Int, data: ByteBuffer, usage: Int): Int {
            val id = OpenGlHelper.glGenBuffers()
            OpenGlHelper.glBindBuffer(target, id)
            OpenGlHelper.glBufferData(target, data, usage)
            OpenGlHelper.glBindBuffer(target, 0)
            return id
        }

        @JvmStatic
        fun build(m: PixelModel, far: Boolean): PixelMesh {
            val t0 = System.nanoTime()
            val mesh = PixelMesh(far)
            mesh.pixel = m.pixel
            mesh.stretch = m.stretch
            val partNames = ArrayList<String?>()
            for (l in m.layers) {
                if (partNames.contains(l.part) || far && l.plane != PixelModel.Plane.FRONT) continue
                partNames.add(l.part)
            }
            val clear = BooleanArray(PixelModel.SLOTS)
            val glow = BooleanArray(PixelModel.SLOTS)
            for (s in 1 until PixelModel.SLOTS) {
                val mat = PixelModel.material(s)
                val f = if (mat >= PixelModel.MATERIAL_NAMES.size) m.fixed[mat - PixelModel.MATERIAL_NAMES.size] else null
                clear[s] = f != null && f.alpha < 0.999f
                glow[s] = mat == 5 || f != null && f.glow
            }
            val g = grid(m, far, partNames)
            for (name in partNames) mesh.parts.add(Part(name))
            val merged = Builder()
            val baked = if (far) null else Builder()
            val kind = IntArray(PixelModel.SLOTS)
            for (s in 1 until PixelModel.SLOTS) {
                val mat = PixelModel.material(s)
                kind[s] = if (clear[s]) 2 else if (mat == 0 || mat == 1) 1 else 0
            }
            val byKind = Array(3) { Builder() }
            val bakedByKind = if (baked != null) Array(3) { Builder() } else null
            for (pi in partNames.indices) {
                val part = mesh.parts[pi]
                for (b in byKind) b.reset()
                faces(g, pi, kind, clear, byKind, m.pixel, part)
                part.first = merged.indexCount
                merged.append(byKind[0])
                part.count = merged.indexCount - part.first
                part.bladeFirst = merged.indexCount
                merged.append(byKind[1])
                part.bladeCount = merged.indexCount - part.bladeFirst
                part.clearFirst = merged.indexCount
                merged.append(byKind[2])
                part.clearCount = merged.indexCount - part.clearFirst
                if (baked == null || bakedByKind == null) continue
                for (b in bakedByKind) b.reset()
                bakedFaces(g, pi, clear, glow, bakedByKind, m.pixel)
                part.bFirst = baked.indexCount
                baked.append(bakedByKind[0])
                part.bCount = baked.indexCount - part.bFirst
                part.bGlowFirst = baked.indexCount
                baked.append(bakedByKind[1])
                part.bGlowCount = baked.indexCount - part.bGlowFirst
                part.bClearFirst = baked.indexCount
                baked.append(bakedByKind[2])
                part.bClearCount = baked.indexCount - part.bClearFirst
            }
            for (pi in partNames.indices) {
                val part = mesh.parts[pi]
                var start = merged.indexCount
                halos(m, far, partNames[pi], glow, false, merged, m.pixel)
                part.haloFirst = start
                part.haloCount = merged.indexCount - start
                start = merged.indexCount
                halos(m, far, partNames[pi], glow, true, merged, m.pixel)
                part.edgeHaloFirst = start
                part.edgeHaloCount = merged.indexCount - start
            }
            for (p in mesh.parts) {
                for (k in 0 until 3) {
                    mesh.min[k] = Math.min(mesh.min[k], p.min[k])
                    mesh.max[k] = Math.max(mesh.max[k], p.max[k])
                }
            }
            mesh.alongMin = mesh.min[1] / m.pixel
            mesh.alongMax = mesh.max[1] / m.pixel
            mesh.vertexData = merged.vertices()
            mesh.indexData = merged.indices()
            mesh.triangles = merged.indexCount / 3
            if (baked != null) {
                mesh.bakedVertices = baked.vertices()
                mesh.bakedIndexData = baked.indices()
                mesh.bakedQuads = baked.quads
                mesh.bakedQuadCount = baked.quadCount
                mesh.bakedTriangles = baked.indexCount / 3
            }
            mesh.buildNanos = System.nanoTime() - t0
            return mesh
        }

        private fun grid(m: PixelModel, far: Boolean, partNames: List<String?>): Grid {
            val lo = IntArray(3) { Int.MAX_VALUE }
            val hi = IntArray(3) { Int.MIN_VALUE }
            val box = IntArray(6)
            for (l in m.layers) {
                if (far && l.plane != PixelModel.Plane.FRONT) continue
                for (r in 0 until l.h) {
                    for (c in 0 until l.w) {
                        if (l.slot(c, r) == 0) continue
                        writeBox(l, c, r, box)
                        for (i in 0 until 3) {
                            lo[i] = Math.min(lo[i], box[i])
                            hi[i] = Math.max(hi[i], box[3 + i])
                        }
                    }
                }
            }
            val g = Grid()
            g.boxes = arrayOfNulls<IntArray>(partNames.size)
            if (lo[0] > hi[0]) {
                g.nz = 1
                g.ny = 1
                g.nx = 1
                g.slot = ByteArray(1)
                g.part = ByteArray(1)
                g.info = ByteArray(1)
                return g
            }
            g.minX = lo[0]
            g.minY = lo[1]
            g.minZ = lo[2]
            g.nx = hi[0] - lo[0]
            g.ny = hi[1] - lo[1]
            g.nz = hi[2] - lo[2]
            val n = g.nx * g.ny * g.nz
            g.slot = ByteArray(n)
            g.part = ByteArray(n)
            g.info = ByteArray(n)
            for (l in m.layers) {
                if (far && l.plane != PixelModel.Plane.FRONT) continue
                val pi = partNames.indexOf(l.part)
                val axis = if (l.plane == PixelModel.Plane.FRONT) 2 else if (l.plane == PixelModel.Plane.SIDE) 0 else 1
                val thick = 1 shl axis
                val lateralParity = parity(l) and thick.inv()
                val planeHalf = (parity(l) and thick) != 0
                for (r in 0 until l.h) {
                    for (c in 0 until l.w) {
                        val s = l.slot(c, r)
                        if (s == 0) continue
                        writeBox(l, c, r, box)
                        val pb = g.boxes[pi] ?: intArrayOf(Int.MAX_VALUE, Int.MAX_VALUE, Int.MAX_VALUE, Int.MIN_VALUE, Int.MIN_VALUE, Int.MIN_VALUE).also { g.boxes[pi] = it }
                        for (i in 0 until 3) {
                            pb[i] = Math.min(pb[i], box[i])
                            pb[3 + i] = Math.max(pb[3 + i], box[3 + i])
                        }
                        val edge = l.slot(c - 1, r) == 0 || l.slot(c + 1, r) == 0 || l.slot(c, r - 1) == 0 || l.slot(c, r + 1) == 0
                        val halfThick = ((l.depth(c, r) and 1) == 1) != planeHalf
                        val info = (axis or (if (edge) 4 else 0) or ((lateralParity or (if (halfThick) thick else 0)) shl 3)).toByte()
                        for (x in box[0] until box[3]) {
                            for (y in box[1] until box[4]) {
                                for (z in box[2] until box[5]) {
                                    val i = g.index(x, y, z)
                                    g.slot[i] = s.toByte()
                                    g.part[i] = pi.toByte()
                                    g.info[i] = info
                                }
                            }
                        }
                    }
                }
            }
            return g
        }

        private fun parity(l: PixelModel.Layer): Int {
            var p = 0
            if (Math.abs(l.x - Math.floor(l.x.toDouble())) > 0.25) p = p or 1
            if (Math.abs(l.y - Math.floor(l.y.toDouble())) > 0.25) p = p or 2
            if (Math.abs(l.z - Math.floor(l.z.toDouble())) > 0.25) p = p or 4
            return p
        }

        private fun writeBox(l: PixelModel.Layer, c: Int, r: Int, out: IntArray) {
            val d = l.depth(c, r)
            val x0: Float
            val x1: Float
            val y0: Float
            val y1: Float
            val z0: Float
            val z1: Float
            when (l.plane!!) {
                PixelModel.Plane.FRONT -> {
                    x0 = l.x + c
                    x1 = x0 + 1.0f
                    y1 = l.y - r
                    y0 = y1 - 1.0f
                    z0 = l.z - d / 2.0f
                    z1 = l.z + d / 2.0f
                }
                PixelModel.Plane.SIDE -> {
                    z0 = l.z + c
                    z1 = z0 + 1.0f
                    y1 = l.y - r
                    y0 = y1 - 1.0f
                    x0 = l.x - d / 2.0f
                    x1 = l.x + d / 2.0f
                }
                PixelModel.Plane.TOP -> {
                    x0 = l.x + c
                    x1 = x0 + 1.0f
                    z0 = l.z + r
                    z1 = z0 + 1.0f
                    y0 = l.y - d / 2.0f
                    y1 = l.y + d / 2.0f
                }
            }
            out[0] = Math.round(x0 * 2.0f)
            out[1] = Math.round(y0 * 2.0f)
            out[2] = Math.round(z0 * 2.0f)
            out[3] = Math.round(x1 * 2.0f)
            out[4] = Math.round(y1 * 2.0f)
            out[5] = Math.round(z1 * 2.0f)
        }

        private fun faceSlot(slot: Int, info: Int, axis: Int): Int =
            if ((info and 3) == axis || PixelModel.shade(slot) == 0) slot else slot - 1

        private fun sweep(g: Grid, pi: Int, kind: IntArray?, clear: BooleanArray, glow: BooleanArray?, baked: Boolean, out: Array<Builder>, pixel: Float, part: Part?) {
            val box = g.boxes[pi] ?: return
            val gmin = intArrayOf(g.minX, g.minY, g.minZ)
            val gn = intArrayOf(g.nx, g.ny, g.nz)
            val stride = intArrayOf(g.ny * g.nz, g.nz, 1)
            val p = IntArray(3)
            for (a in 0 until 3) {
                val u = (a + 1) % 3
                val w = (a + 2) % 3
                val nu = box[3 + u] - box[u]
                val nw = box[3 + w] - box[w]
                val mask = IntArray(nu * nw)
                for (sign in -1..1 step 2) {
                    for (s in box[a] until box[3 + a]) {
                        var any = false
                        val beyondInside = s + sign >= gmin[a] && s + sign < gmin[a] + gn[a]
                        val sliceBase = (s - gmin[a]) * stride[a]
                        for (i in 0 until nu) {
                            val rowBase = sliceBase + (box[u] + i - gmin[u]) * stride[u] + (box[w] - gmin[w]) * stride[w]
                            for (j in 0 until nw) {
                                val idx = rowBase + j * stride[w]
                                val slot = g.slot[idx].toInt() and 0xFF
                                var key = 0
                                if (slot != 0 && g.part[idx].toInt() == pi) {
                                    val k = if (baked) (if (clear[slot]) 2 else if (glow!![slot]) 1 else 0) else kind!![slot]
                                    var hidden = false
                                    if (beyondInside) {
                                        val nIdx = idx + sign * stride[a]
                                        val nb = g.slot[nIdx].toInt() and 0xFF
                                        hidden = nb != 0 && g.part[nIdx].toInt() == pi && (!clear[nb] || k == 2)
                                    }
                                    if (!hidden) {
                                        val info = g.info[idx].toInt()
                                        val fs = faceSlot(slot, info, a)
                                        val flags = (if ((info and 4) != 0) EDGE else 0) or (((info shr 3) and 7) shl 1) or
                                            (if ((info and 3) == a) FRONT else 0)
                                        if (baked) {
                                            p[a] = s
                                            p[u] = box[u] + i
                                            p[w] = box[w] + j
                                            val pu = pixelOf(p[u], ((info shr 3) shr u) and 1)
                                            val pw = pixelOf(p[w], ((info shr 3) shr w) and 1)
                                            key = fs or (flags shl 8) or ((((pu and 0xF) shl 4) or (pw and 0xF)) shl 14) or (k shl 22) or 0x1000000
                                        } else {
                                            key = fs or (flags shl 8) or (k shl 14) or 0x10000
                                        }
                                        any = true
                                    }
                                }
                                mask[i * nw + j] = key
                            }
                        }
                        if (!any) continue
                        val plane = s + (if (sign > 0) 1 else 0)
                        if (baked) mergeBaked(mask, nu, nw, a, u, w, sign, plane, box[u], box[w], out, pixel)
                        else merge(mask, nu, nw, a, u, w, sign, plane, box[u], box[w], out, pixel, part)
                    }
                }
            }
        }

        private fun faces(g: Grid, pi: Int, kind: IntArray, clear: BooleanArray, out: Array<Builder>, pixel: Float, part: Part) {
            sweep(g, pi, kind, clear, null, false, out, pixel, part)
        }

        private fun merge(mask: IntArray, nu: Int, nw: Int, a: Int, u: Int, w: Int, sign: Int, plane: Int, lu: Int, lw: Int, out: Array<Builder>, pixel: Float, part: Part?) {
            for (i in 0 until nu) {
                var j = 0
                while (j < nw) {
                    val k = mask[i * nw + j]
                    if (k == 0) {
                        ++j
                        continue
                    }
                    var len = 1
                    while (j + len < nw && mask[i * nw + j + len] == k) ++len
                    var rows = 1
                    scan@ while (i + rows < nu) {
                        for (t in 0 until len) {
                            if (mask[(i + rows) * nw + j + t] != k) break@scan
                        }
                        ++rows
                    }
                    for (r in 0 until rows) {
                        for (t in 0 until len) mask[(i + r) * nw + j + t] = 0
                    }
                    out[(k shr 14) and 3].quad(a, u, w, sign, plane, lu + i, lu + i + rows, lw + j, lw + j + len, k and 0xFF, (k shr 8) and 0x3F, pixel, part)
                    j += len
                }
            }
        }

        private fun bakedFaces(g: Grid, pi: Int, clear: BooleanArray, glow: BooleanArray, out: Array<Builder>, pixel: Float) {
            sweep(g, pi, null, clear, glow, true, out, pixel, null)
        }

        private fun pixelOf(cell: Int, half: Int): Int = Math.floor((cell - half) / 2.0).toInt()

        private fun mergeBaked(mask: IntArray, nu: Int, nw: Int, a: Int, u: Int, w: Int, sign: Int, plane: Int, lu: Int, lw: Int, kinds: Array<Builder>, pixel: Float) {
            for (i in 0 until nu) {
                var j = 0
                while (j < nw) {
                    val k = mask[i * nw + j]
                    if (k == 0) {
                        ++j
                        continue
                    }
                    var len = 1
                    while (j + len < nw && mask[i * nw + j + len] == k) ++len
                    var rows = 1
                    scan@ while (i + rows < nu) {
                        for (t in 0 until len) {
                            if (mask[(i + rows) * nw + j + t] != k) break@scan
                        }
                        ++rows
                    }
                    for (r in 0 until rows) {
                        for (t in 0 until len) mask[(i + r) * nw + j + t] = 0
                    }
                    val slot = k and 0xFF
                    val flags = (k shr 8) and 0x3F
                    val out = kinds[(k shr 22) and 3]
                    out.quad(a, u, w, sign, plane, lu + i, lu + i + rows, lw + j, lw + j + len, slot, flags, pixel, null)
                    val cell = IntArray(3)
                    cell[a] = plane - (if (sign > 0) 1 else 0)
                    cell[u] = lu + i
                    cell[w] = lw + j
                    val half = flags shr 1
                    out.bakedQuad(slot, pixelOf(cell[0], half and 1), pixelOf(cell[1], (half shr 1) and 1), pixelOf(cell[2], (half shr 2) and 1), a * 2 + (if (sign > 0) 1 else 0), flags)
                    j += len
                }
            }
        }

        private fun halos(m: PixelModel, far: Boolean, part: String?, glow: BooleanArray, edges: Boolean, out: Builder, pixel: Float) {
            for (l in m.layers) {
                if (!l.part!!.equals(part) || far && l.plane != PixelModel.Plane.FRONT) continue
                val done = BooleanArray((l.w + 2) * (l.h + 2))
                for (r in 0 until l.h) {
                    for (c in 0 until l.w) {
                        val s = l.slot(c, r)
                        val lit = s != 0 && (if (edges) PixelModel.material(s) == 1 else glow[s])
                        if (!lit) continue
                        for (dr in -1..1) {
                            for (dc in -1..1) {
                                val nc = c + dc
                                val nr = r + dr
                                val ns = l.slot(nc, nr)
                                val nLit = ns != 0 && (if (edges) PixelModel.material(ns) == 1 else glow[ns])
                                val key = (nr + 1) * (l.w + 2) + nc + 1
                                if (nLit || done[key]) continue
                                done[key] = true
                                val depth = if (ns != 0) l.depth(nc, nr) / 2.0f + 0.03f else 0.0f
                                out.halo(l, nc, nr, depth, s, pixel)
                            }
                        }
                    }
                }
            }
        }
    }
}
