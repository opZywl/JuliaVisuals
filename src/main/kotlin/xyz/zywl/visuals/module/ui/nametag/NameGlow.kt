/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.ui.nametag

import java.awt.Color
import java.awt.Font
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.util.LinkedHashMap
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import net.minecraft.client.renderer.GlStateManager
import net.minecraft.client.renderer.Tessellator
import net.minecraft.client.renderer.texture.DynamicTexture
import net.minecraft.client.renderer.vertex.DefaultVertexFormats
import org.lwjgl.opengl.GL11
import xyz.zywl.visuals.core.Core
import xyz.zywl.visuals.gui.Ui
import xyz.zywl.visuals.hud.HudGl

internal class NameGlow {
    private val cache = object : LinkedHashMap<String, Entry>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Entry>?): Boolean {
            if (size <= MAX) return false
            release(eldest!!.value)
            return true
        }
    }
    private var worker: ExecutorService? = null

    fun get(plain: String, bold: Boolean): Entry? {
        if (plain.isEmpty()) return null
        val key = (if (bold) '1' else '0') + plain
        val e = cache[key]
        if (e == null) {
            val made = Entry()
            cache[key] = made
            Ui.ensureFonts()
            val font = (if (bold) Ui.bold else Ui.font)!!.awt(30.0f)
            worker().execute { build(made, plain, font) }
            return null
        }
        if (e.failed) return null
        val pixels = e.pixels
        if (e.texture == null && pixels != null) upload(e, pixels)
        return if (e.texture != null) e else null
    }

    private fun worker(): ExecutorService {
        worker?.let { return it }
        return Executors.newSingleThreadExecutor { r ->
            Thread(r, "Julia name glow").apply {
                isDaemon = true
                priority = Thread.MIN_PRIORITY
            }
        }.also { worker = it }
    }

    fun clear() {
        val it = cache.values.iterator()
        while (it.hasNext()) {
            release(it.next())
            it.remove()
        }
    }

    fun size(): Int = cache.size

    internal class Entry {
        @Volatile @JvmField var pixels: IntArray? = null
        @Volatile @JvmField var failed = false
        @JvmField var w = 0
        @JvmField var h = 0
        @JvmField var textW = 0.0f
        @JvmField var texture: DynamicTexture? = null
    }

    fun interface Colors {
        fun at(position: Float): Int
    }

    companion object {
        private const val PX = 3
        const val PAD = 5.0f
        private const val MAX = 96

        private fun build(e: Entry, text: String, face: Font) {
            try {
                val probe = BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB)
                val pg = probe.createGraphics()
                val caps = face.createGlyphVector(pg.fontRenderContext, "H").getPixelBounds(pg.fontRenderContext, 0.0f, 0.0f)
                val font = if (caps.height > 0) face.deriveFont(face.size2D * 7.0f * PX / caps.height.toFloat()) else face
                pg.font = font
                val textPx = Math.max(1, pg.fontMetrics.stringWidth(text))
                pg.dispose()
                val pad = Math.round(PAD * PX)
                val w = textPx + pad * 2
                val h = 27 + pad * 2
                val img = BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB)
                val g = img.createGraphics()
                g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON)
                g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON)
                g.font = font
                g.color = Color.WHITE
                g.drawString(text, pad, pad + 21)
                g.dispose()
                val argb = img.getRGB(0, 0, w, h, null, 0, w)
                val a = FloatArray(w * h)
                for (i in a.indices) {
                    a[i] = (argb[i] ushr 24).toFloat() / 255.0f
                }
                val r = Math.max(1, Math.round(3.6000001f))
                val tmp = FloatArray(a.size)
                repeat(3) {
                    boxH(a, tmp, w, h, r)
                    boxV(tmp, a, w, h, r)
                }
                val out = IntArray(w * h)
                for (i in out.indices) {
                    val alpha = Math.min(255, Math.round(a[i] * 255.0f * 1.7f))
                    out[i] = (alpha shl 24) or 0xFFFFFF
                }
                e.w = w
                e.h = h
                e.textW = textPx.toFloat() / PX
                e.pixels = out
            } catch (t: Throwable) {
                Core.LOG.warn("UI: a name's glow could not be made", t)
                e.failed = true
            }
        }

        private fun boxH(src: FloatArray, dst: FloatArray, w: Int, h: Int, r: Int) {
            val k = 1.0f / (2 * r + 1).toFloat()
            for (y in 0 until h) {
                val row = y * w
                var sum = 0.0f
                for (x in -r..r) {
                    sum += src[row + Math.max(0, Math.min(w - 1, x))]
                }
                for (x in 0 until w) {
                    dst[row + x] = sum * k
                    sum += src[row + Math.min(w - 1, x + r + 1)] - src[row + Math.max(0, x - r)]
                }
            }
        }

        private fun boxV(src: FloatArray, dst: FloatArray, w: Int, h: Int, r: Int) {
            val k = 1.0f / (2 * r + 1).toFloat()
            for (x in 0 until w) {
                var sum = 0.0f
                for (y in -r..r) {
                    sum += src[Math.max(0, Math.min(h - 1, y)) * w + x]
                }
                for (y in 0 until h) {
                    dst[y * w + x] = sum * k
                    sum += src[Math.min(h - 1, y + r + 1) * w + x] - src[Math.max(0, y - r) * w + x]
                }
            }
        }

        private fun upload(e: Entry, pixels: IntArray) {
            val t = DynamicTexture(e.w, e.h)
            System.arraycopy(pixels, 0, t.textureData, 0, pixels.size)
            t.updateDynamicTexture()
            GlStateManager.bindTexture(t.glTextureId)
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR)
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR)
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, 33071)
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, 33071)
            e.texture = t
            e.pixels = null
        }

        private fun release(e: Entry) {
            if (e.texture != null) {
                e.texture!!.deleteGlTexture()
                e.texture = null
            }
        }

        @JvmStatic
        fun draw(e: Entry, left: Float, top: Float, width: Float, colors: Colors, alpha: Float) {
            val scale = if (e.textW > 0.0f) width / e.textW else 1.0f
            val x0 = left - PAD * scale
            val x1 = left + width + PAD * scale
            val y0 = top - PAD
            val y1 = top + 9.0f + PAD
            HudGl.set(GL11.GL_TEXTURE_2D, true)
            HudGl.bindTexture(e.texture!!.glTextureId)
            HudGl.blendFunc(770, 1, 770, 1)
            val tess = Tessellator.getInstance()
            val wr = tess.worldRenderer
            wr.begin(7, DefaultVertexFormats.POSITION_TEX_COLOR)
            val segments = 12
            for (i in 0 until segments) {
                val ua = i.toFloat() / segments
                val ub = (i + 1).toFloat() / segments
                val xa = x0 + (x1 - x0) * ua
                val xb = x0 + (x1 - x0) * ub
                val ca = colors.at(Math.max(0.0f, Math.min(1.0f, (xa - left) / width)))
                val cb = colors.at(Math.max(0.0f, Math.min(1.0f, (xb - left) / width)))
                val a = Math.round(255.0f * alpha)
                wr.pos(xa.toDouble(), y1.toDouble(), 0.0).tex(ua.toDouble(), 1.0)
                    .color((ca shr 16) and 0xFF, (ca shr 8) and 0xFF, ca and 0xFF, a).endVertex()
                wr.pos(xb.toDouble(), y1.toDouble(), 0.0).tex(ub.toDouble(), 1.0)
                    .color((cb shr 16) and 0xFF, (cb shr 8) and 0xFF, cb and 0xFF, a).endVertex()
                wr.pos(xb.toDouble(), y0.toDouble(), 0.0).tex(ub.toDouble(), 0.0)
                    .color((cb shr 16) and 0xFF, (cb shr 8) and 0xFF, cb and 0xFF, a).endVertex()
                wr.pos(xa.toDouble(), y0.toDouble(), 0.0).tex(ua.toDouble(), 0.0)
                    .color((ca shr 16) and 0xFF, (ca shr 8) and 0xFF, ca and 0xFF, a).endVertex()
            }
            tess.draw()
            HudGl.blendFunc(770, 771, 1, 0)
        }
    }
}
