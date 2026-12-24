/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.particles

import net.minecraft.client.renderer.GlStateManager
import net.minecraft.client.renderer.texture.TextureUtil
import org.lwjgl.BufferUtils
import org.lwjgl.opengl.GL11
import org.lwjgl.opengl.GL12

internal object ImageOps {
    @JvmStatic
    fun bleed(p: IntArray, w: Int, h: Int) {
        val n = w * h
        val state = ByteArray(n)
        val queue = IntArray(n)
        var tail = 0
        var any = false
        for (i in 0 until n) {
            if (p[i] ushr 24 == 0) continue
            state[i] = COLORED
            any = true
        }
        if (!any) return
        for (i in 0 until n) {
            if (state[i] != EMPTY || !touchesColored(state, i % w, i / w, w, h)) continue
            state[i] = QUEUED
            queue[tail++] = i
        }
        var head = 0
        while (head < tail) {
            val ringEnd = tail
            for (q in head until ringEnd) {
                val i = queue[q]
                val x = i % w
                val y = i / w
                var r = 0
                var g = 0
                var b = 0
                var count = 0
                for (dy in -1..1) {
                    val yy = y + dy
                    if (yy < 0 || yy >= h) continue
                    for (dx in -1..1) {
                        val xx = x + dx
                        if (dx == 0 && dy == 0 || xx < 0 || xx >= w) continue
                        val j = yy * w + xx
                        if (state[j] != COLORED) continue
                        val c = p[j]
                        r += c shr 16 and 0xff
                        g += c shr 8 and 0xff
                        b += c and 0xff
                        ++count
                    }
                }
                if (count <= 0) continue
                p[i] = ((r / count) shl 16) or ((g / count) shl 8) or (b / count)
            }
            for (q in head until ringEnd) state[queue[q]] = COLORED
            for (q in head until ringEnd) {
                val i = queue[q]
                val x = i % w
                val y = i / w
                if (x > 0 && state[i - 1] == EMPTY) {
                    state[i - 1] = QUEUED
                    queue[tail++] = i - 1
                }
                if (x < w - 1 && state[i + 1] == EMPTY) {
                    state[i + 1] = QUEUED
                    queue[tail++] = i + 1
                }
                if (y > 0 && state[i - w] == EMPTY) {
                    state[i - w] = QUEUED
                    queue[tail++] = i - w
                }
                if (y >= h - 1 || state[i + w] != EMPTY) continue
                state[i + w] = QUEUED
                queue[tail++] = i + w
            }
            head = ringEnd
        }
    }

    private fun touchesColored(state: ByteArray, x: Int, y: Int, w: Int, h: Int): Boolean =
        x > 0 && state[y * w + x - 1] == COLORED ||
            x < w - 1 && state[y * w + x + 1] == COLORED ||
            y > 0 && state[(y - 1) * w + x] == COLORED ||
            y < h - 1 && state[(y + 1) * w + x] == COLORED

    @JvmStatic
    fun halve(src: IntArray, w: Int, h: Int): IntArray {
        val nw = Math.max(1, w / 2)
        val nh = Math.max(1, h / 2)
        val dst = IntArray(nw * nh)
        for (y in 0 until nh) {
            for (x in 0 until nw) {
                var a = 0L
                var r = 0L
                var g = 0L
                var b = 0L
                var n = 0
                for (yy in y * 2 until Math.min(h, y * 2 + 2)) {
                    for (xx in x * 2 until Math.min(w, x * 2 + 2)) {
                        val c = src[yy * w + xx]
                        val ca = c ushr 24
                        a += ca.toLong()
                        r += ((c shr 16 and 0xff) * ca).toLong()
                        g += ((c shr 8 and 0xff) * ca).toLong()
                        b += ((c and 0xff) * ca).toLong()
                        ++n
                    }
                }
                dst[y * nw + x] = if (a > 0L) {
                    ((((a + (n / 2).toLong()) / n.toLong()) shl 24) or ((r / a) shl 16) or ((g / a) shl 8) or (b / a)).toInt()
                } else 0
            }
        }
        return dst
    }

    @JvmStatic
    fun average(p: IntArray, w: Int, x0: Int, y0: Int, cw: Int, ch: Int): Int {
        var a = 0L
        var r = 0L
        var g = 0L
        var b = 0L
        var y = y0
        while (y < y0 + ch) {
            var x = x0
            while (x < x0 + cw) {
                val c = p[y * w + x]
                val ca = c ushr 24
                a += ca.toLong()
                r += ((c shr 16 and 0xff) * ca).toLong()
                g += ((c shr 8 and 0xff) * ca).toLong()
                b += ((c and 0xff) * ca).toLong()
                ++x
            }
            ++y
        }
        if (a == 0L) return 0xffffff
        val coverage = Math.min(255L, a / Math.max(1L, cw.toLong() * ch.toLong())).toInt()
        return (coverage shl 24) or ((r / a).toInt() shl 16) or ((g / a).toInt() shl 8) or (b / a).toInt()
    }

    @JvmStatic
    fun upload(levels: Array<IntArray>, widths: IntArray, heights: IntArray, smooth: Boolean): Int {
        val id = TextureUtil.glGenTextures()
        GlStateManager.bindTexture(id)
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_MAX_LEVEL, levels.size - 1)
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE)
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE)
        applyFilter(smooth)
        for (l in levels.indices) {
            val size = widths[l] * heights[l]
            val buffer = BufferUtils.createIntBuffer(size)
            buffer.put(levels[l], 0, size)
            buffer.flip()
            GL11.glTexImage2D(GL11.GL_TEXTURE_2D, l, GL11.GL_RGBA8, widths[l], heights[l], 0,
                GL12.GL_BGRA, GL12.GL_UNSIGNED_INT_8_8_8_8_REV, buffer)
        }
        return id
    }

    @JvmStatic
    fun setFilter(texture: Int, smooth: Boolean) {
        GlStateManager.bindTexture(texture)
        applyFilter(smooth)
    }

    private fun applyFilter(smooth: Boolean) {
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER,
            if (smooth) GL11.GL_LINEAR_MIPMAP_LINEAR else GL11.GL_NEAREST_MIPMAP_NEAREST)
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, if (smooth) GL11.GL_LINEAR else GL11.GL_NEAREST)
    }

    @JvmStatic
    fun delete(texture: Int) {
        if (texture > 0) TextureUtil.deleteTexture(texture)
    }

    private const val EMPTY: Byte = 0
    private const val QUEUED: Byte = 1
    private const val COLORED: Byte = 2
}
