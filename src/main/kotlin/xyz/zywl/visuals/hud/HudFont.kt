/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.hud

import net.minecraft.client.Minecraft
import net.minecraft.client.renderer.GlStateManager
import net.minecraft.client.renderer.Tessellator
import net.minecraft.client.renderer.WorldRenderer
import net.minecraft.client.renderer.WorldVertexBufferUploader
import net.minecraft.client.renderer.vertex.DefaultVertexFormats
import org.lwjgl.opengl.GL11
import xyz.zywl.visuals.gui.Ui
import java.util.concurrent.ThreadLocalRandom
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

object HudFont {
    const val LINE_HEIGHT = 9f
    const val BASELINE = 7f
    private const val CAP_HEIGHT = 7f
    private const val STRIKE_RISE = CAP_HEIGHT * 0.42f
    private const val ITALIC = 0.2f
    private const val CODES = "0123456789abcdefklmnor"
    private const val OBFUSCATED_POOL = "abcdefghijkmnopqrstuvwxyzABCDEFGHJKLMNOPQRSTUVWXYZ0123456789#\$%&?"
    private const val FLAG_ITALIC = 1
    private const val FLAG_UNDERLINE = 2
    private const val FLAG_STRIKE = 4
    private const val FLAG_OBFUSCATED = 8
    private const val FACE_REGULAR: Byte = 0
    private const val FACE_BOLD: Byte = 1
    private const val FACE_MC: Byte = 2
    private const val FACE_MC_BOLD: Byte = 3
    private const val CACHE_SIZE = 2048
    private const val CACHED_SCALES = 12
    private const val BATCH_INTS = 262144
    private const val VERTEX_BYTES = 24

    @JvmField
    val COLORS = intArrayOf(
        0x000000, 0x0000AA, 0x00AA00, 0x00AAAA, 0xAA0000, 0xAA00AA, 0xFFAA00, 0xAAAAAA,
        0x555555, 0x5555FF, 0x55FF55, 0x55FFFF, 0xFF5555, 0xFF55FF, 0xFFFF55, 0xFFFFFF,
    )

    private val COLORS_ON_LIGHT = intArrayOf(
        0x000000, 0x0000AA, 0x008A00, 0x008A8F, 0xAA0000, 0xA000A0, 0xC77800, 0x6B6E75,
        0x4A4A4A, 0x3D3DE0, 0x1C9A1C, 0x0A8E9A, 0xD93636, 0xC22FC2, 0xA08400, 0x1A1D25,
    )

    private val caches: MutableMap<Int, MutableMap<String, Layout>> =
        object : LinkedHashMap<Int, MutableMap<String, Layout>>(16, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Int, MutableMap<String, Layout>>?): Boolean = size > CACHED_SCALES
        }
    private val batch = arrayOfNulls<WorldRenderer>(2)
    private val batchTex = IntArray(2)
    private val batchOpen = BooleanArray(2)
    private val uploader = WorldVertexBufferUploader()
    private var onLight = false
    private var tint: IntArray? = null
    private var cachePxBits = 0
    private var cache: MutableMap<String, Layout>? = null
    private var sizedFor = -1f
    private var sizedPixels = 0
    private var batching = false

    @JvmStatic
    fun setOnLight(light: Boolean) {
        onLight = light
    }

    @JvmStatic
    fun setTint(colors: IntArray?) {
        tint = colors
    }

    @JvmStatic
    fun plain(l: Layout): String = String(l.chars, 0, l.n)

    private fun newCache(): MutableMap<String, Layout> =
        object : LinkedHashMap<String, Layout>(256, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Layout>?): Boolean = size > CACHE_SIZE
        }

    @JvmStatic
    fun pixelSize(px: Float): Int {
        if (px == sizedFor) {
            return sizedPixels
        }
        Ui.ensureFonts()
        val want = CAP_HEIGHT * px
        var best = max(6, Math.round(px * 10f))
        var bestErr = Float.MAX_VALUE
        var p = max(6, best - 4)
        while (p <= best + 4) {
            val err = abs(Ui.font!!.capHeightPixels(p).toFloat() - want)
            if (err < bestErr) {
                bestErr = err
                best = p
            }
            p++
        }
        sizedFor = px
        sizedPixels = best
        return best
    }

    @JvmStatic
    fun layout(text: String): Layout {
        val px = Ui.px
        val bits = px.toBits()
        var scaleCache = cache
        if (scaleCache == null || bits != cachePxBits) {
            scaleCache = caches.getOrPut(bits) { newCache() }
            cache = scaleCache
            cachePxBits = bits
        }
        return scaleCache.getOrPut(text) { build(text, px) }
    }

    @JvmStatic
    fun width(text: String?): Float = if (text.isNullOrEmpty()) 0f else layout(text).width()

    @JvmStatic
    fun trimToWidth(text: String, maxWidth: Float): String {
        if (width(text) <= maxWidth) {
            return text
        }
        val l = layout(text)
        val limitPx = maxWidth * l.px
        var keep = 0
        for (i in 0 until l.n) {
            if (l.pen[i] + l.advance[i] > limitPx + 0.01f) {
                break
            }
            keep = i + 1
        }
        var seen = 0
        var i = 0
        while (i < text.length) {
            if (text[i] == '§' && i + 1 < text.length) {
                i += 2
                continue
            }
            if (seen == keep) {
                return text.substring(0, i)
            }
            seen++
            i++
        }
        return text
    }

    private fun build(text: String, px: Float): Layout {
        Ui.ensureFonts()
        val pixelSize = pixelSize(px)
        val l = Layout(px, pixelSize)
        val mcFont = Minecraft.getMinecraft().fontRendererObj
        var color = -1
        var bold = false
        var flags = 0
        var pen = 0f
        var i = 0
        while (i < text.length) {
            val c = text[i]
            if (c == '§' && i + 1 < text.length) {
                val code = CODES.indexOf(text[i + 1].lowercaseChar())
                i += 2
                when {
                    code < 0 -> {}
                    code < 16 -> {
                        color = code
                        bold = false
                        flags = 0
                    }
                    code == 16 -> flags = flags or FLAG_OBFUSCATED
                    code == 17 -> bold = true
                    code == 18 -> flags = flags or FLAG_STRIKE
                    code == 19 -> flags = flags or FLAG_UNDERLINE
                    code == 20 -> flags = flags or FLAG_ITALIC
                    else -> {
                        color = -1
                        bold = false
                        flags = 0
                    }
                }
                continue
            }
            i++
            val font = if (bold) Ui.bold!! else Ui.font!!
            val face: Byte
            val adv: Float
            if (c != ' ' && !font.canDisplay(c)) {
                face = if (bold) FACE_MC_BOLD else FACE_MC
                adv = (mcFont.getCharWidth(c) + (if (bold) 1 else 0)).toFloat() * px
                l.fallback = true
            } else {
                val glyph = font.glyph(c, pixelSize) ?: continue
                face = if (bold) FACE_BOLD else FACE_REGULAR
                adv = glyph.advance
            }
            l.add(c, pen, adv, face, color.toByte(), flags.toByte())
            if ((flags and (FLAG_UNDERLINE or FLAG_STRIKE)) != 0) {
                l.decorated = true
            }
            if (bold) {
                l.bold = true
            }
            pen += adv
        }
        l.widthPx = pen
        return l
    }

    @JvmStatic
    fun draw(text: String?, x: Float, y: Float, color: Int, shadow: Boolean) {
        if (text.isNullOrEmpty() || (color ushr 24) < 4) {
            return
        }
        draw(layout(text), x, y, color, shadow)
    }

    @JvmStatic
    fun drawCentered(text: String?, cx: Float, y: Float, color: Int, shadow: Boolean) {
        if (text.isNullOrEmpty()) {
            return
        }
        val l = layout(text)
        draw(l, cx - l.width() / 2f, y, color, shadow)
    }

    @JvmStatic
    fun draw(l: Layout, x: Float, y: Float, color: Int, shadow: Boolean) {
        if (l.n == 0 || (color ushr 24) < 4) {
            return
        }
        val px = Ui.px
        if (px != l.px) {
            return
        }
        if (shadow) {
            val s = shadowPixels(px) / px
            pass(l, x + s, y + s, color, true)
        }
        pass(l, x, y, color, false)
    }

    private fun shadowPixels(px: Float): Float = max(1f, min(2f, Math.round(px * 0.6f).toFloat()))

    private fun shadowOf(argb: Int): Int = (argb and 0xFF000000.toInt()) or ((argb and 0xFCFCFC) shr 2)

    private fun pass(l: Layout, x: Float, y: Float, base: Int, shadow: Boolean) {
        val px = l.px
        val alpha = base ushr 24
        val originPx = x * px
        val baselinePx = Math.round((y + BASELINE) * px).toFloat()
        val tess = Tessellator.getInstance()
        for (slot in 0..1) {
            if (slot == 1 && !l.bold) {
                break
            }
            val want = if (slot == 0) FACE_REGULAR else FACE_BOLD
            val font = if (slot == 0) Ui.font!! else Ui.bold!!
            var allKnown = true
            if (batching) {
                for (i in 0 until l.n) {
                    if (l.face[i] == want && !font.known(glyphChar(l, i), l.pixelSize)) {
                        flushBatch()
                        allKnown = false
                        break
                    }
                }
            }
            if (!batching || !allKnown) {
                for (i in 0 until l.n) {
                    if (l.face[i] == want) {
                        font.glyph(glyphChar(l, i), l.pixelSize)
                    }
                }
            }
            val tex = font.atlasTexture(l.pixelSize)
            val iw = 1f / font.atlasWidth(l.pixelSize).toFloat()
            val ih = 1f / font.atlasHeight(l.pixelSize).toFloat()
            val wr: WorldRenderer
            if (batching) {
                if (batchOpen[slot] && batchTex[slot] != tex) {
                    flushBatch()
                }
                wr = batch[slot] ?: WorldRenderer(BATCH_INTS).also { batch[slot] = it }
            } else {
                wr = tess.worldRenderer
            }
            var open = false
            for (i in 0 until l.n) {
                if (l.face[i] != want) {
                    continue
                }
                val c = glyphChar(l, i)
                val g = font.glyph(c, l.pixelSize) ?: continue
                if (g.w <= 4) {
                    continue
                }
                if (batching && batchOpen[slot] && (wr.vertexCount + 4) * VERTEX_BYTES > wr.byteBuffer.capacity()) {
                    flushBatch()
                }
                if (!open || (batching && !batchOpen[slot])) {
                    if (batching) {
                        if (!batchOpen[slot]) {
                            wr.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX_COLOR)
                            batchOpen[slot] = true
                            batchTex[slot] = tex
                        }
                    } else {
                        HudGl.bindTexture(tex)
                        wr.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX_COLOR)
                    }
                    open = true
                }
                val col = colorOf(l, i, base, alpha, shadow)
                val centering = if (c != l.chars[i]) (l.advance[i] - g.advance) / 2f else 0f
                val gx = (Math.round(originPx + l.pen[i] + centering) + g.offX).toFloat()
                val gy = baselinePx + g.offY.toFloat()
                val x0 = gx / px
                val y0 = gy / px
                val x1 = (gx + g.w.toFloat()) / px
                val y1 = (gy + g.h.toFloat()) / px
                var lean0 = 0f
                var lean1 = 0f
                if ((l.flags[i].toInt() and FLAG_ITALIC) != 0) {
                    lean0 = (baselinePx - gy) / px * ITALIC
                    lean1 = (baselinePx - gy - g.h.toFloat()) / px * ITALIC
                }
                val u0 = g.x.toFloat() * iw
                val v0 = g.y.toFloat() * ih
                val u1 = (g.x + g.w).toFloat() * iw
                val v1 = (g.y + g.h).toFloat() * ih
                val r = (col shr 16) and 0xFF
                val gr = (col shr 8) and 0xFF
                val b = col and 0xFF
                val a = col ushr 24
                wr.pos((x0 + lean1).toDouble(), y1.toDouble(), 0.0).tex(u0.toDouble(), v1.toDouble()).color(r, gr, b, a).endVertex()
                wr.pos((x1 + lean1).toDouble(), y1.toDouble(), 0.0).tex(u1.toDouble(), v1.toDouble()).color(r, gr, b, a).endVertex()
                wr.pos((x1 + lean0).toDouble(), y0.toDouble(), 0.0).tex(u1.toDouble(), v0.toDouble()).color(r, gr, b, a).endVertex()
                wr.pos((x0 + lean0).toDouble(), y0.toDouble(), 0.0).tex(u0.toDouble(), v0.toDouble()).color(r, gr, b, a).endVertex()
            }
            if (open && !batching) {
                tess.draw()
            }
        }
        if (l.fallback) {
            drawFallback(l, x, baselinePx, base, alpha, shadow)
        }
        if (l.decorated) {
            drawLines(l, x, y, base, alpha, shadow)
        }
    }

    private fun glyphChar(l: Layout, i: Int): Char {
        if ((l.flags[i].toInt() and FLAG_OBFUSCATED) == 0 || l.chars[i] == ' ') {
            return l.chars[i]
        }
        return OBFUSCATED_POOL[ThreadLocalRandom.current().nextInt(OBFUSCATED_POOL.length)]
    }

    private fun colorOf(l: Layout, i: Int, base: Int, alpha: Int, shadow: Boolean): Int {
        val tinted = tint
        val code = l.color[i].toInt()
        val rgb = when {
            tinted != null && i < tinted.size && tinted[i] != 0 -> tinted[i] and 0xFFFFFF
            code < 0 -> base and 0xFFFFFF
            else -> (if (onLight) COLORS_ON_LIGHT else COLORS)[code]
        }
        val c = (alpha shl 24) or rgb
        return if (shadow) shadowOf(c) else c
    }

    private fun drawFallback(l: Layout, x: Float, baselinePx: Float, base: Int, alpha: Int, shadow: Boolean) {
        val mcFont = Minecraft.getMinecraft().fontRendererObj
        val px = l.px
        val top = baselinePx / px - BASELINE
        for (i in 0 until l.n) {
            val face = l.face[i]
            if (face != FACE_MC && face != FACE_MC_BOLD) {
                continue
            }
            val col = colorOf(l, i, base, alpha, shadow)
            val boldCode = if (face == FACE_MC_BOLD) "§l" else ""
            val italicCode = if ((l.flags[i].toInt() and FLAG_ITALIC) != 0) "§o" else ""
            mcFont.drawString(boldCode + italicCode + l.chars[i], x + l.pen[i] / px, top, col, false)
        }
        GlStateManager.color(1f, 1f, 1f, 1f)
        GlStateManager.enableBlend()
    }

    private fun drawLines(l: Layout, x: Float, y: Float, base: Int, alpha: Int, shadow: Boolean) {
        val px = l.px
        val thick = max(1f, Math.round(px * 0.75f).toFloat()) / px
        val underY = (Math.round((y + BASELINE) * px).toFloat() + max(1f, Math.round(px * 0.8f).toFloat())) / px
        val strikeY = Math.round((y + BASELINE - STRIKE_RISE) * px).toFloat() / px
        GlStateManager.disableTexture2D()
        val tess = Tessellator.getInstance()
        val wr = tess.worldRenderer
        wr.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR)
        for (i in 0 until l.n) {
            val fl = l.flags[i].toInt()
            if ((fl and (FLAG_UNDERLINE or FLAG_STRIKE)) == 0) {
                continue
            }
            val col = colorOf(l, i, base, alpha, shadow)
            val x0 = x + l.pen[i] / px
            val x1 = x + (l.pen[i] + l.advance[i]) / px
            if ((fl and FLAG_UNDERLINE) != 0) {
                quad(wr, x0, underY, x1, underY + thick, col)
            }
            if ((fl and FLAG_STRIKE) != 0) {
                quad(wr, x0, strikeY, x1, strikeY + thick, col)
            }
        }
        tess.draw()
        GlStateManager.enableTexture2D()
    }

    private fun quad(wr: WorldRenderer, x0: Float, y0: Float, x1: Float, y1: Float, c: Int) {
        val r = (c shr 16) and 0xFF
        val g = (c shr 8) and 0xFF
        val b = c and 0xFF
        val a = c ushr 24
        wr.pos(x0.toDouble(), y1.toDouble(), 0.0).color(r, g, b, a).endVertex()
        wr.pos(x1.toDouble(), y1.toDouble(), 0.0).color(r, g, b, a).endVertex()
        wr.pos(x1.toDouble(), y0.toDouble(), 0.0).color(r, g, b, a).endVertex()
        wr.pos(x0.toDouble(), y0.toDouble(), 0.0).color(r, g, b, a).endVertex()
    }

    @JvmStatic
    fun beginBatch() {
        batching = true
    }

    @JvmStatic
    fun endBatch() {
        flushBatch()
        batching = false
    }

    private fun flushBatch() {
        for (slot in 0..1) {
            if (!batchOpen[slot]) {
                continue
            }
            val wr = batch[slot]!!
            wr.finishDrawing()
            GlStateManager.enableTexture2D()
            HudGl.bindTexture(batchTex[slot])
            uploader.draw(wr)
            batchOpen[slot] = false
        }
    }

    @JvmStatic
    fun clearCache() {
        caches.clear()
        cache = null
        sizedFor = -1f
    }

    class Layout internal constructor(internal val px: Float, internal val pixelSize: Int) {
        internal var n = 0
        internal var chars = CharArray(16)
        internal var pen = FloatArray(16)
        internal var advance = FloatArray(16)
        internal var face = ByteArray(16)
        internal var color = ByteArray(16)
        internal var flags = ByteArray(16)
        internal var widthPx = 0f
        internal var decorated = false
        internal var fallback = false
        internal var bold = false

        fun width(): Float = widthPx / px

        internal fun add(c: Char, penPx: Float, adv: Float, f: Byte, col: Byte, fl: Byte) {
            if (n == chars.size) {
                val m = n * 2
                chars = chars.copyOf(m)
                pen = pen.copyOf(m)
                advance = advance.copyOf(m)
                face = face.copyOf(m)
                color = color.copyOf(m)
                flags = flags.copyOf(m)
            }
            chars[n] = c
            pen[n] = penPx
            advance[n] = adv
            face[n] = f
            color[n] = col
            flags[n] = fl
            n++
        }
    }
}
