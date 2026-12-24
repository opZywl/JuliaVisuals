/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.render

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import net.minecraft.client.renderer.GlStateManager
import net.minecraft.client.renderer.Tessellator
import net.minecraft.client.renderer.vertex.DefaultVertexFormats
import org.lwjgl.opengl.GL11

object Vfx {
    const val MAX_POINTS = 1024

    @JvmField
    val X = DoubleArray(MAX_POINTS)

    @JvmField
    val Y = DoubleArray(MAX_POINTS)

    @JvmField
    val Z = DoubleArray(MAX_POINTS)

    @JvmField
    val W = FloatArray(MAX_POINTS)

    @JvmField
    val C = IntArray(MAX_POINTS)

    private const val INTS_PER_VERTEX = 6
    private const val MAX_VERTICES = 4096
    private val DATA = IntArray(MAX_VERTICES * INTS_PER_VERTEX)
    private val CHUNKS = arrayOfNulls<IntArray>(Integer.numberOfTrailingZeros(MAX_POINTS) + 1)
    private var cam = Camera()
    private var drawing = false
    private var vertexCount = 0
    private var boundTexture = -1

    @JvmStatic
    fun setCamera(camera: Camera) {
        cam = camera
    }

    @JvmStatic
    fun camera(): Camera = cam

    @JvmStatic
    fun resetTextureBinding() {
        boundTexture = -1
    }

    @JvmStatic
    fun begin(texture: Int) {
        if (drawing) {
            if (texture == boundTexture) {
                return
            }
            flush()
        }
        if (texture != boundTexture) {
            GlStateManager.bindTexture(texture)
            boundTexture = texture
        }
        drawing = true
    }

    @JvmStatic
    fun flush() {
        if (!drawing) {
            return
        }
        drawing = false
        submit()
    }

    private fun submit() {
        if (vertexCount == 0) {
            return
        }
        val tessellator = Tessellator.getInstance()
        val wr = tessellator.worldRenderer
        wr.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX_COLOR)
        var offset = 0
        var remaining = vertexCount
        var k = CHUNKS.size - 1
        while (k >= 0 && remaining > 0) {
            val n = 4 shl k
            if (remaining >= n) {
                val chunk = CHUNKS[k] ?: IntArray(n * INTS_PER_VERTEX).also { CHUNKS[k] = it }
                System.arraycopy(DATA, offset * INTS_PER_VERTEX, chunk, 0, n * INTS_PER_VERTEX)
                wr.addVertexData(chunk)
                offset += n
                remaining -= n
            }
            k--
        }
        tessellator.draw()
        vertexCount = 0
    }

    private fun vertex(x: Double, y: Double, z: Double, u: Double, v: Double, c: Int) {
        if (vertexCount == MAX_VERTICES) {
            submit()
        }
        val i = vertexCount * INTS_PER_VERTEX
        DATA[i] = x.toFloat().toRawBits()
        DATA[i + 1] = y.toFloat().toRawBits()
        DATA[i + 2] = z.toFloat().toRawBits()
        DATA[i + 3] = u.toFloat().toRawBits()
        DATA[i + 4] = v.toFloat().toRawBits()
        DATA[i + 5] = (c and 0xFF00FF00.toInt()) or ((c shr 16) and 0xFF) or ((c and 0xFF) shl 16)
        vertexCount++
    }

    @JvmStatic
    fun sprite(texture: Int, x: Double, y: Double, z: Double, size: Double, rotation: Float, color: Int) {
        sprite(texture, x, y, z, size * 0.5, size * 0.5, rotation, 0.0f, 0.0f, 1.0f, 1.0f, color)
    }

    @JvmStatic
    fun sprite(
        texture: Int,
        x: Double,
        y: Double,
        z: Double,
        halfW: Double,
        halfH: Double,
        rotation: Float,
        u0: Float,
        v0: Float,
        u1: Float,
        v1: Float,
        color: Int,
    ) {
        if ((color ushr 24) == 0 || halfW <= 0.0 || halfH <= 0.0) {
            return
        }
        begin(texture)
        val cos = cos(rotation.toDouble())
        val sin = sin(rotation.toDouble())
        val ax = (cam.rightX * cos + cam.upX * sin) * halfW
        val ay = (cam.rightY * cos + cam.upY * sin) * halfW
        val az = (cam.rightZ * cos + cam.upZ * sin) * halfW
        val bx = (-cam.rightX * sin + cam.upX * cos) * halfH
        val by = (-cam.rightY * sin + cam.upY * cos) * halfH
        val bz = (-cam.rightZ * sin + cam.upZ * cos) * halfH
        vertex(x - ax - bx, y - ay - by, z - az - bz, u0.toDouble(), v1.toDouble(), color)
        vertex(x + ax - bx, y + ay - by, z + az - bz, u1.toDouble(), v1.toDouble(), color)
        vertex(x + ax + bx, y + ay + by, z + az + bz, u1.toDouble(), v0.toDouble(), color)
        vertex(x - ax + bx, y - ay + by, z - az + bz, u0.toDouble(), v0.toDouble(), color)
    }

    @JvmStatic
    fun ribbon(texture: Int, n: Int, closed: Boolean) {
        ribbon(texture, 0, n, closed)
    }

    @JvmStatic
    fun ribbon(texture: Int, offset: Int, n: Int, closed: Boolean) {
        if (n < 2) {
            return
        }
        begin(texture)
        var firstLx = 0.0
        var firstLy = 0.0
        var firstLz = 0.0
        var firstRx = 0.0
        var firstRy = 0.0
        var firstRz = 0.0
        var prevLx = 0.0
        var prevLy = 0.0
        var prevLz = 0.0
        var prevRx = 0.0
        var prevRy = 0.0
        var prevRz = 0.0
        var lastSx = cam.upX
        var lastSy = cam.upY
        var lastSz = cam.upZ
        val end = offset + n - 1
        for (i in offset..end) {
            val ip = if (closed) (if (i == offset) end else i - 1) else max(offset, i - 1)
            val inext = if (closed) (if (i == end) offset else i + 1) else min(end, i + 1)
            val tx = X[inext] - X[ip]
            val ty = Y[inext] - Y[ip]
            val tz = Z[inext] - Z[ip]
            val vx = cam.posX - X[i]
            val vy = cam.posY - Y[i]
            val vz = cam.posZ - Z[i]
            var sx = ty * vz - tz * vy
            var sy = tz * vx - tx * vz
            var sz = tx * vy - ty * vx
            val len = sqrt(sx * sx + sy * sy + sz * sz)
            if (len < 1.0E-9) {
                sx = lastSx
                sy = lastSy
                sz = lastSz
            } else {
                sx /= len
                sy /= len
                sz /= len
                if (i > offset && sx * lastSx + sy * lastSy + sz * lastSz < 0.0) {
                    sx = -sx
                    sy = -sy
                    sz = -sz
                }
            }
            lastSx = sx
            lastSy = sy
            lastSz = sz
            val hw = W[i].toDouble() * 0.5
            val lx = X[i] - sx * hw
            val ly = Y[i] - sy * hw
            val lz = Z[i] - sz * hw
            val rx = X[i] + sx * hw
            val ry = Y[i] + sy * hw
            val rz = Z[i] + sz * hw
            if (i == offset) {
                firstLx = lx
                firstLy = ly
                firstLz = lz
                firstRx = rx
                firstRy = ry
                firstRz = rz
            } else if (((C[i - 1] or C[i]) ushr 24) != 0) {
                val u0 = (i - 1 - offset).toDouble() / n.toDouble()
                val u1 = (i - offset).toDouble() / n.toDouble()
                vertex(prevLx, prevLy, prevLz, u0, 0.0, C[i - 1])
                vertex(prevRx, prevRy, prevRz, u0, 1.0, C[i - 1])
                vertex(rx, ry, rz, u1, 1.0, C[i])
                vertex(lx, ly, lz, u1, 0.0, C[i])
            }
            prevLx = lx
            prevLy = ly
            prevLz = lz
            prevRx = rx
            prevRy = ry
            prevRz = rz
        }
        if (closed && ((C[end] or C[offset]) ushr 24) != 0) {
            val u = (n - 1).toDouble() / n.toDouble()
            vertex(prevLx, prevLy, prevLz, u, 0.0, C[end])
            vertex(prevRx, prevRy, prevRz, u, 1.0, C[end])
            vertex(firstRx, firstRy, firstRz, 1.0, 1.0, C[offset])
            vertex(firstLx, firstLy, firstLz, 1.0, 0.0, C[offset])
        }
    }

    @JvmStatic
    fun flatRibbon(texture: Int, offset: Int, n: Int) {
        if (n < 2) {
            return
        }
        begin(texture)
        var prevLx = 0.0
        var prevLz = 0.0
        var prevRx = 0.0
        var prevRz = 0.0
        var prevY = 0.0
        var lastSx = 1.0
        var lastSz = 0.0
        val end = offset + n - 1
        for (i in offset..end) {
            val ip = max(offset, i - 1)
            val inext = min(end, i + 1)
            val tx = X[inext] - X[ip]
            val tz = Z[inext] - Z[ip]
            val len = sqrt(tx * tx + tz * tz)
            val sx: Double
            val sz: Double
            if (len < 1.0E-9) {
                sx = lastSx
                sz = lastSz
            } else {
                sx = -tz / len
                sz = tx / len
            }
            lastSx = sx
            lastSz = sz
            val hw = W[i].toDouble() * 0.5
            val lx = X[i] - sx * hw
            val lz = Z[i] - sz * hw
            val rx = X[i] + sx * hw
            val rz = Z[i] + sz * hw
            if (i > offset && ((C[i - 1] or C[i]) ushr 24) != 0) {
                val u0 = (i - 1 - offset).toDouble() / n.toDouble()
                val u1 = (i - offset).toDouble() / n.toDouble()
                vertex(prevLx, prevY, prevLz, u0, 0.0, C[i - 1])
                vertex(prevRx, prevY, prevRz, u0, 1.0, C[i - 1])
                vertex(rx, Y[i], rz, u1, 1.0, C[i])
                vertex(lx, Y[i], lz, u1, 0.0, C[i])
            }
            prevLx = lx
            prevLz = lz
            prevRx = rx
            prevRz = rz
            prevY = Y[i]
        }
    }

    @JvmStatic
    fun quadUV(
        texture: Int,
        x1: Double, y1: Double, z1: Double, u1: Double, v1: Double, c1: Int,
        x2: Double, y2: Double, z2: Double, u2: Double, v2: Double, c2: Int,
        x3: Double, y3: Double, z3: Double, u3: Double, v3: Double, c3: Int,
        x4: Double, y4: Double, z4: Double, u4: Double, v4: Double, c4: Int,
    ) {
        if (((c1 or c2 or c3 or c4) ushr 24) == 0) {
            return
        }
        begin(texture)
        vertex(x1, y1, z1, u1, v1, c1)
        vertex(x2, y2, z2, u2, v2, c2)
        vertex(x3, y3, z3, u3, v3, c3)
        vertex(x4, y4, z4, u4, v4, c4)
    }

    @JvmStatic
    fun line(texture: Int, x1: Double, y1: Double, z1: Double, x2: Double, y2: Double, z2: Double, width: Double, c1: Int, c2: Int) {
        if (((c1 or c2) ushr 24) == 0) {
            return
        }
        begin(texture)
        val tx = x2 - x1
        val ty = y2 - y1
        val tz = z2 - z1
        val mx = (x1 + x2) * 0.5
        val my = (y1 + y2) * 0.5
        val mz = (z1 + z2) * 0.5
        val vx = cam.posX - mx
        val vy = cam.posY - my
        val vz = cam.posZ - mz
        var sx = ty * vz - tz * vy
        var sy = tz * vx - tx * vz
        var sz = tx * vy - ty * vx
        val len = sqrt(sx * sx + sy * sy + sz * sz)
        if (len < 1.0E-9) {
            return
        }
        val k = width * 0.5 / len
        sx *= k
        sy *= k
        sz *= k
        vertex(x1 - sx, y1 - sy, z1 - sz, 0.0, 0.0, c1)
        vertex(x1 + sx, y1 + sy, z1 + sz, 0.0, 1.0, c1)
        vertex(x2 + sx, y2 + sy, z2 + sz, 1.0, 1.0, c2)
        vertex(x2 - sx, y2 - sy, z2 - sz, 1.0, 0.0, c2)
    }

    @JvmStatic
    fun flatSprite(texture: Int, cx: Double, y: Double, cz: Double, half: Double, rotation: Double, color: Int) {
        val c = cos(rotation) * half
        val s = sin(rotation) * half
        flatQuad(texture, cx, y, cz, c, s, -s, c, 0.0f, 0.0f, 1.0f, 1.0f, color)
    }

    @JvmStatic
    fun flatQuad(
        texture: Int,
        cx: Double,
        y: Double,
        cz: Double,
        ax: Double,
        az: Double,
        bx: Double,
        bz: Double,
        u0: Float,
        v0: Float,
        u1: Float,
        v1: Float,
        color: Int,
    ) {
        if ((color ushr 24) == 0) {
            return
        }
        begin(texture)
        vertex(cx - ax - bx, y, cz - az - bz, u0.toDouble(), v0.toDouble(), color)
        vertex(cx - ax + bx, y, cz - az + bz, u0.toDouble(), v1.toDouble(), color)
        vertex(cx + ax + bx, y, cz + az + bz, u1.toDouble(), v1.toDouble(), color)
        vertex(cx + ax - bx, y, cz + az - bz, u1.toDouble(), v0.toDouble(), color)
    }

    @JvmStatic
    fun flatBand(texture: Int, cx: Double, y: Double, cz: Double, rIn: Double, rOut: Double, a0: Double, span: Double, segments: Int) {
        if (rOut <= 0.0 || segments < 1) {
            return
        }
        begin(texture)
        val step = span / segments.toDouble()
        var prevCos = cos(a0)
        var prevSin = sin(a0)
        for (i in 1..segments) {
            val a = a0 + step * i.toDouble()
            val cos = cos(a)
            val sin = sin(a)
            val c0 = C[i - 1]
            val c1 = C[i]
            if (((c0 or c1) ushr 24) != 0) {
                vertex(cx + prevCos * rIn, y, cz + prevSin * rIn, 0.0, 0.0, c0)
                vertex(cx + prevCos * rOut, y, cz + prevSin * rOut, 0.0, 1.0, c0)
                vertex(cx + cos * rOut, y, cz + sin * rOut, 1.0, 1.0, c1)
                vertex(cx + cos * rIn, y, cz + sin * rIn, 1.0, 0.0, c1)
            }
            prevCos = cos
            prevSin = sin
        }
    }

    @JvmStatic
    fun flatBand(texture: Int, cx: Double, y: Double, cz: Double, rIn: Double, rOut: Double, a0: Double, span: Double, segments: Int, color: Int) {
        if ((color ushr 24) == 0) {
            return
        }
        val n = min(segments, MAX_POINTS - 1)
        for (i in 0..n) {
            C[i] = color
        }
        flatBand(texture, cx, y, cz, rIn, rOut, a0, span, n)
    }

    @JvmStatic
    fun flatRing(texture: Int, cx: Double, y: Double, cz: Double, radius: Double, width: Double, segments: Int, color: Int) {
        flatBand(texture, cx, y, cz, max(0.0, radius - width * 0.5), radius + width * 0.5, 0.0, PI * 2, segments, color)
    }

    @JvmStatic
    fun flatLine(texture: Int, x1: Double, z1: Double, x2: Double, z2: Double, y: Double, width: Double, c1: Int, c2: Int) {
        if (((c1 or c2) ushr 24) == 0) {
            return
        }
        val dx = x2 - x1
        val dz = z2 - z1
        val len = sqrt(dx * dx + dz * dz)
        if (len < 1.0E-9) {
            return
        }
        begin(texture)
        val nx = -dz / len * width * 0.5
        val nz = dx / len * width * 0.5
        vertex(x1 - nx, y, z1 - nz, 0.0, 0.0, c1)
        vertex(x1 + nx, y, z1 + nz, 0.0, 1.0, c1)
        vertex(x2 + nx, y, z2 + nz, 1.0, 1.0, c2)
        vertex(x2 - nx, y, z2 - nz, 1.0, 0.0, c2)
    }

    @JvmStatic
    fun triangle(x1: Double, y1: Double, z1: Double, x2: Double, y2: Double, z2: Double, x3: Double, y3: Double, z3: Double, c1: Int, c2: Int, c3: Int) {
        if (((c1 or c2 or c3) ushr 24) == 0) {
            return
        }
        begin(Textures.WHITE)
        vertex(x1, y1, z1, 0.5, 0.5, c1)
        vertex(x2, y2, z2, 0.5, 0.5, c2)
        vertex(x3, y3, z3, 0.5, 0.5, c3)
        vertex(x3, y3, z3, 0.5, 0.5, c3)
    }

    @JvmStatic
    fun quad(
        x1: Double, y1: Double, z1: Double,
        x2: Double, y2: Double, z2: Double,
        x3: Double, y3: Double, z3: Double,
        x4: Double, y4: Double, z4: Double,
        c1: Int, c2: Int, c3: Int, c4: Int,
    ) {
        begin(Textures.WHITE)
        vertex(x1, y1, z1, 0.5, 0.5, c1)
        vertex(x2, y2, z2, 0.5, 0.5, c2)
        vertex(x3, y3, z3, 0.5, 0.5, c3)
        vertex(x4, y4, z4, 0.5, 0.5, c4)
    }
}
