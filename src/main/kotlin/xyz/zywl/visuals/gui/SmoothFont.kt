/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.gui

import java.awt.Color
import java.awt.Font
import java.awt.Graphics2D
import java.awt.GraphicsEnvironment
import java.awt.Rectangle
import java.awt.RenderingHints
import java.awt.font.FontRenderContext
import java.awt.font.GlyphVector
import java.awt.image.BufferedImage
import java.nio.IntBuffer
import net.minecraft.client.renderer.GlStateManager
import net.minecraft.client.renderer.Tessellator
import net.minecraft.client.renderer.texture.TextureUtil
import net.minecraft.client.renderer.vertex.DefaultVertexFormats
import org.lwjgl.BufferUtils
import org.lwjgl.opengl.GL11
import org.lwjgl.opengl.GL12
import xyz.zywl.visuals.core.Core

class SmoothFont private constructor(private val baseFont: Font) {
    private val atlases = HashMap<Int, Atlas>()

    fun awt(pixelSize: Float): Font = baseFont.deriveFont(pixelSize)

    private fun atlas(pixelSize: Int): Atlas = atlases.getOrPut(pixelSize) { build(pixelSize) }

    private fun lookup(atlas: Atlas, c: Char): Glyph? {
        if (c.code < 0x80) return atlas.ascii[c.code]
        val glyph = atlas.other.get(c) ?: (add(atlas, c) ?: MISSING).also { atlas.other.put(c, it) }
        return if (glyph === MISSING) null else glyph
    }

    private fun build(pixelSize: Int): Atlas {
        val font = baseFont.deriveFont(pixelSize.toFloat())
        val scratch = BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB)
        val sg = scratch.createGraphics()
        hints(sg)
        sg.font = font
        val frc = sg.fontRenderContext
        val atlas = Atlas(pixelSize, font, frc, sg.fontMetrics.ascent, sg.fontMetrics.descent)
        sg.dispose()

        val caps = font.createGlyphVector(frc, "H").getPixelBounds(frc, 0.0f, 0.0f)
        if (caps.height > 0) {
            atlas.capTop = caps.y
            atlas.capBottom = caps.y + caps.height
        } else {
            atlas.capTop = -Math.round(pixelSize * 0.7f)
            atlas.capBottom = 0
        }
        val width = if (pixelSize > 40) 1024 else 512
        var penX = 0
        var penY = 0
        var rowHeight = 0
        val glyphs = HashMap<Char, Glyph>()
        for (ch in CHARSET) {
            if (!font.canDisplay(ch)) continue
            val vector = font.createGlyphVector(frc, ch.toString())
            val glyph = metrics(vector, vector.getPixelBounds(frc, 0.0f, 0.0f))
            if (penX + glyph.w > width) {
                penX = 0
                penY += rowHeight
                rowHeight = 0
            }
            glyph.x = penX
            glyph.y = penY
            penX += glyph.w
            rowHeight = Math.max(rowHeight, glyph.h)
            glyphs[ch] = glyph
        }
        var height = 1
        val minHeight = penY + rowHeight + Math.max(rowHeight * 2, (penY + rowHeight) / 4)
        while (height < minHeight) height = height shl 1
        atlas.penX = penX
        atlas.penY = penY
        atlas.rowHeight = rowHeight

        val image = BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB)
        val graphics = image.createGraphics()
        hints(graphics)
        graphics.font = font
        graphics.color = Color.WHITE
        for ((ch, glyph) in glyphs) {
            if (ch != ' ') graphics.drawString(ch.toString(), glyph.x - glyph.offX, glyph.y - glyph.offY)
            if (ch.code < 0x80) {
                atlas.ascii[ch.code] = glyph
            } else {
                atlas.other.put(ch, glyph)
            }
        }
        graphics.dispose()
        val buffer = pixels(image, width, height)
        atlas.texture = TextureUtil.glGenTextures()
        GlStateManager.bindTexture(atlas.texture)
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR)
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR)
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE)
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE)
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_MAX_LEVEL, 0)
        GL11.glTexImage2D(
            GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA8, width, height, 0, GL12.GL_BGRA, GL12.GL_UNSIGNED_INT_8_8_8_8_REV, buffer
        )
        atlas.width = width
        atlas.height = height
        return atlas
    }

    private fun add(atlas: Atlas, c: Char): Glyph? {
        if (c < ' ' || Character.isSurrogate(c) || Character.isISOControl(c)) return null
        val font = if (atlas.font.canDisplay(c)) atlas.font else fallback(c, atlas.pixelSize) ?: return null
        try {
            val vector = font.createGlyphVector(atlas.frc, c.toString())
            val glyph = metrics(vector, vector.getPixelBounds(atlas.frc, 0.0f, 0.0f))
            if (glyph.w > atlas.width) return null
            if (atlas.penX + glyph.w > atlas.width) {
                atlas.penX = 0
                atlas.penY += atlas.rowHeight
                atlas.rowHeight = 0
            }
            while (atlas.penY + glyph.h > atlas.height) {
                if (atlas.height * 2 > MAX_HEIGHT) return null
                grow(atlas)
            }
            glyph.x = atlas.penX
            glyph.y = atlas.penY
            atlas.penX += glyph.w
            atlas.rowHeight = Math.max(atlas.rowHeight, glyph.h)
            val image = BufferedImage(glyph.w, glyph.h, BufferedImage.TYPE_INT_ARGB)
            val graphics = image.createGraphics()
            hints(graphics)
            graphics.font = font
            graphics.color = Color.WHITE
            if (!Character.isWhitespace(c)) graphics.drawString(c.toString(), -glyph.offX, -glyph.offY)
            graphics.dispose()
            val buffer = pixels(image, glyph.w, glyph.h)
            GlStateManager.bindTexture(atlas.texture)
            GL11.glTexSubImage2D(
                GL11.GL_TEXTURE_2D, 0, glyph.x, glyph.y, glyph.w, glyph.h, GL12.GL_BGRA, GL12.GL_UNSIGNED_INT_8_8_8_8_REV, buffer
            )
            return glyph
        } catch (e: RuntimeException) {
            Core.LOG.debug("Could not add glyph U+{}", Integer.toHexString(c.code), e)
            return null
        }
    }

    fun glyph(c: Char, pixelSize: Int): Glyph? = lookup(atlas(pixelSize), c)

    fun known(c: Char, pixelSize: Int): Boolean {
        val atlas = atlases[pixelSize] ?: return false
        return c.code < 0x80 || atlas.other.get(c) != null
    }

    fun atlasTexture(pixelSize: Int): Int = atlas(pixelSize).texture

    fun atlasWidth(pixelSize: Int): Int = atlas(pixelSize).width

    fun atlasHeight(pixelSize: Int): Int = atlas(pixelSize).height

    fun ascentPixels(pixelSize: Int): Int = atlas(pixelSize).ascent

    fun capMiddlePixels(pixelSize: Int): Float {
        val a = atlas(pixelSize)
        return a.ascent + (a.capTop + a.capBottom) / 2.0f
    }

    fun canDisplay(c: Char): Boolean = baseFont.canDisplay(c)

    fun capHeightPixels(pixelSize: Int): Int {
        val a = atlas(pixelSize)
        return a.capBottom - a.capTop
    }

    fun linePixels(pixelSize: Int): Int {
        val a = atlas(pixelSize)
        return a.ascent + a.descent
    }

    fun width(text: String?, size: Float, px: Float): Float {
        val atlas = atlas(pixelSize(size, px))
        var width = 0.0f
        for (ch in text!!) {
            val glyph = lookup(atlas, ch) ?: continue
            width += glyph.advance
        }
        return width / px
    }

    fun lineHeight(size: Float, px: Float): Float {
        val atlas = atlas(pixelSize(size, px))
        return (atlas.ascent + atlas.descent) / px
    }

    fun ascent(size: Float, px: Float): Float = atlas(pixelSize(size, px)).ascent / px

    fun draw(text: String?, x: Float, y: Float, size: Float, px: Float, color: Int) {
        if ((color ushr 24) == 0 || text!!.isEmpty()) return
        val atlas = atlas(pixelSize(size, px))
        for (ch in text) lookup(atlas, ch)
        GlStateManager.bindTexture(atlas.texture)
        val tess = Tessellator.getInstance()
        val wr = tess.worldRenderer
        wr.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX_COLOR)
        val a = color ushr 24
        val r = (color shr 16) and 0xFF
        val gC = (color shr 8) and 0xFF
        val b = color and 0xFF
        var penPx = x * px
        val baselinePx = (Math.round(y * px) + atlas.ascent).toFloat()
        val iw = 1.0f / atlas.width
        val ih = 1.0f / atlas.height
        for (ch in text) {
            val glyph = lookup(atlas, ch) ?: continue
            if (glyph.w > 4) {
                val gx = (Math.round(penPx) + glyph.offX).toFloat()
                val gy = baselinePx + glyph.offY
                val x0 = (gx / px).toDouble()
                val y0 = (gy / px).toDouble()
                val x1 = ((gx + glyph.w) / px).toDouble()
                val y1 = ((gy + glyph.h) / px).toDouble()
                val u0 = (glyph.x * iw).toDouble()
                val v0 = (glyph.y * ih).toDouble()
                val u1 = ((glyph.x + glyph.w) * iw).toDouble()
                val v1 = ((glyph.y + glyph.h) * ih).toDouble()
                wr.pos(x0, y1, 0.0).tex(u0, v1).color(r, gC, b, a).endVertex()
                wr.pos(x1, y1, 0.0).tex(u1, v1).color(r, gC, b, a).endVertex()
                wr.pos(x1, y0, 0.0).tex(u1, v0).color(r, gC, b, a).endVertex()
                wr.pos(x0, y0, 0.0).tex(u0, v0).color(r, gC, b, a).endVertex()
            }
            penPx += glyph.advance
        }
        tess.draw()
    }

    fun clear() {
        for (atlas in atlases.values) TextureUtil.deleteTexture(atlas.texture)
        atlases.clear()
    }

    fun has(pixelSize: Int): Boolean = atlases.containsKey(pixelSize)

    fun warm(pixelSize: Int) {
        atlas(pixelSize)
    }

    @JvmSuppressWildcards
    fun retain(keep: Set<Int>) {
        val iterator = atlases.entries.iterator()
        while (iterator.hasNext()) {
            val entry = iterator.next()
            if (entry.key in keep) continue
            TextureUtil.deleteTexture(entry.value.texture)
            iterator.remove()
        }
    }

    fun cachedSizes(): Int = atlases.size

    class Glyph {
        @JvmField var advance = 0.0f
        @JvmField var x = 0
        @JvmField var y = 0
        @JvmField var w = 0
        @JvmField var h = 0
        @JvmField var offX = 0
        @JvmField var offY = 0
    }

    private class Atlas(
        val pixelSize: Int,
        val font: Font,
        val frc: FontRenderContext,
        val ascent: Int,
        val descent: Int
    ) {
        var texture = 0
        var width = 0
        var height = 0
        var capTop = 0
        var capBottom = 0
        var penX = 0
        var penY = 0
        var rowHeight = 0
        val ascii = arrayOfNulls<Glyph>(128)
        val other = CharMap()
    }

    private class CharMap {
        private var keys = CharArray(64)
        private var values = arrayOfNulls<Glyph>(64)
        private var size = 0

        fun get(c: Char): Glyph? {
            val mask = keys.size - 1
            var i = (c.code * 40503) and mask
            while (true) {
                val glyph = values[i] ?: return null
                if (keys[i] == c) return glyph
                i = (i + 1) and mask
            }
        }

        fun put(c: Char, glyph: Glyph) {
            if ((size + 1) * 2 > keys.size) {
                val oldKeys = keys
                val oldValues = values
                keys = CharArray(oldKeys.size * 2)
                values = arrayOfNulls(oldValues.size * 2)
                size = 0
                for (i in oldKeys.indices) {
                    val value = oldValues[i] ?: continue
                    put(oldKeys[i], value)
                }
            }
            val mask = keys.size - 1
            var i = (c.code * 40503) and mask
            while (true) {
                if (values[i] == null) {
                    keys[i] = c
                    values[i] = glyph
                    size++
                    return
                }
                if (keys[i] == c) {
                    values[i] = glyph
                    return
                }
                i = (i + 1) and mask
            }
        }
    }

    companion object {
        private val CHARSET = buildString {
            for (c in ' '..'~') append(c)
            append("°·×•–—…←→↑↓✓⇄")
        }
        private val PREFERRED = arrayOf("Segoe UI", "SF Pro Text", "Helvetica Neue", "Inter", "Roboto", "Noto Sans", "Ubuntu", "DejaVu Sans", "Arial")
        private val FALLBACKS = arrayOf(
            "Segoe UI Symbol", "Segoe UI Historic", "Nirmala UI", "Microsoft YaHei UI", "Microsoft YaHei", "Yu Gothic UI", "Meiryo",
            "Malgun Gothic", "Microsoft JhengHei UI", "Noto Sans CJK JP", "Noto Sans", "Arial Unicode MS", "Apple SD Gothic Neo",
            "PingFang SC", "Hiragino Sans", "Dialog"
        )
        private const val MAX_HEIGHT = 4096
        private const val PAD = 2
        private val MISSING = Glyph()
        private var fallbackFonts: List<Font>? = null

        @JvmStatic
        fun createDefaults(): Array<SmoothFont> {
            val available = HashSet<String>()
            try {
                available.addAll(GraphicsEnvironment.getLocalGraphicsEnvironment().availableFontFamilyNames)
            } catch (t: Throwable) {
                Core.LOG.warn("Could not list system fonts, using SansSerif", t)
            }
            val family = PREFERRED.firstOrNull { it in available } ?: "SansSerif"
            val regular = Font(family, Font.PLAIN, 12)
            val bold = if ("$family Semibold" in available) Font("$family Semibold", Font.PLAIN, 12) else Font(family, Font.BOLD, 12)
            val heavy = Font(family, Font.BOLD, 12)
            Core.LOG.info("GUI font: {}", family)
            return arrayOf(SmoothFont(regular), SmoothFont(bold), SmoothFont(heavy))
        }

        @JvmStatic
        fun pixelSize(size: Float, px: Float): Int = Math.max(6, Math.round(size * px))

        private fun metrics(vector: GlyphVector, bounds: Rectangle): Glyph = Glyph().apply {
            advance = vector.getGlyphMetrics(0).advanceX
            w = Math.max(1, bounds.width) + PAD * 2
            h = Math.max(1, bounds.height) + PAD * 2
            offX = bounds.x - PAD
            offY = bounds.y - PAD
        }

        private fun pixels(image: BufferedImage, width: Int, height: Int): IntBuffer {
            val pixels = image.getRGB(0, 0, width, height, null, 0, width)
            for (i in pixels.indices) {
                val alpha = (pixels[i] ushr 24) / 255.0f
                val boosted = Math.round(Math.pow(alpha.toDouble(), 0.85).toFloat() * 255.0f)
                pixels[i] = (boosted shl 24) or 0xFFFFFF
            }
            val buffer = BufferUtils.createIntBuffer(pixels.size)
            buffer.put(pixels).flip()
            return buffer
        }

        private fun grow(atlas: Atlas) {
            val newHeight = atlas.height * 2
            val old = BufferUtils.createIntBuffer(atlas.width * atlas.height)
            GlStateManager.bindTexture(atlas.texture)
            GL11.glGetTexImage(GL11.GL_TEXTURE_2D, 0, GL12.GL_BGRA, GL12.GL_UNSIGNED_INT_8_8_8_8_REV, old)
            val grown = BufferUtils.createIntBuffer(atlas.width * newHeight)
            grown.put(old)
            grown.position(0)
            GL11.glTexImage2D(
                GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA8, atlas.width, newHeight, 0, GL12.GL_BGRA, GL12.GL_UNSIGNED_INT_8_8_8_8_REV, grown
            )
            atlas.height = newHeight
        }

        private fun fallback(c: Char, pixelSize: Int): Font? {
            val fonts = fallbackFonts ?: loadFallbackFonts().also { fallbackFonts = it }
            return fonts.firstOrNull { it.canDisplay(c) }?.deriveFont(pixelSize.toFloat())
        }

        private fun loadFallbackFonts(): List<Font> {
            val available = HashSet<String>()
            try {
                available.addAll(GraphicsEnvironment.getLocalGraphicsEnvironment().availableFontFamilyNames)
            } catch (_: Throwable) {
                // Keep the logical Dialog fallback if the system font list is unavailable.
            }
            val fonts = ArrayList<Font>()
            for (name in FALLBACKS) {
                if (name == "Dialog" || name in available) fonts.add(Font(name, Font.PLAIN, 12))
            }
            return fonts
        }

        private fun hints(g: Graphics2D) {
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON)
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
            g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON)
            g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY)
        }
    }
}
