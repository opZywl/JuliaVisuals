/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.watermark

import net.minecraft.client.renderer.GlStateManager
import net.minecraft.client.renderer.WorldRenderer
import net.minecraft.client.renderer.WorldVertexBufferUploader
import net.minecraft.client.renderer.vertex.DefaultVertexFormats
import org.lwjgl.opengl.GL11
import xyz.zywl.visuals.gui.SmoothFont
import xyz.zywl.visuals.gui.Ui
import xyz.zywl.visuals.gui.UiProbe
import xyz.zywl.visuals.render.VisualOrder

internal class IslandDraw {
    @JvmField var ox = 0.0f
    @JvmField var oy = 0.0f
    @JvmField var u = 1.0f
    private var textU = 1.0f
    private var scale = 1.0f
    private var pivotX = 0.0f
    private var pivotY = 0.0f
    private var localAlpha = 1.0f
    private var outer = 1.0f
    private val winX0 = FloatArray(WINDOWS)
    private val winX1 = FloatArray(WINDOWS)
    private val winFade = FloatArray(WINDOWS)
    private var windows = 0
    private val uploader = WorldVertexBufferUploader()
    private val rects = WorldRenderer(2048)
    private val icons = WorldRenderer(2048)
    private val tiles = WorldRenderer(4096)
    private var rectsOpen = false
    private var iconsOpen = false
    private val texts = Array(TEXT_SLOTS) { WorldRenderer(4096) }
    private val textOpen = BooleanArray(TEXT_SLOTS)
    private val textFont = arrayOfNulls<SmoothFont>(TEXT_SLOTS)
    private val textPixels = IntArray(TEXT_SLOTS)
    private val textAtlasW = IntArray(TEXT_SLOTS)
    private val textAtlasH = IntArray(TEXT_SLOTS)
    private var textSlots = 0
    private val one = OneChar()

    @JvmName("place")
    internal fun place(ox: Float, oy: Float, u: Float) {
        place(ox, oy, u, u)
    }

    @JvmName("place")
    internal fun place(ox: Float, oy: Float, u: Float, textU: Float) {
        this.ox = ox
        this.oy = oy
        this.u = u
        this.textU = textU
        scale = 1.0f
        localAlpha = 1.0f
        outer = 1.0f
        windows = 0
    }

    @JvmName("setOuterAlpha")
    internal fun setOuterAlpha(a: Float) {
        outer = Math.max(0.0f, Math.min(1.0f, a))
    }

    @JvmName("scaleAround")
    internal fun scaleAround(s: Float, px: Float, py: Float) {
        scale = s
        pivotX = px
        pivotY = py
    }

    @JvmName("setAlpha")
    internal fun setAlpha(a: Float) {
        localAlpha = Math.max(0.0f, Math.min(1.0f, a))
    }

    @JvmName("getAlpha")
    internal fun getAlpha(): Float = localAlpha

    @JvmName("pushWindow")
    internal fun pushWindow(x0: Float, x1: Float, fade: Float) {
        if (windows < WINDOWS) {
            winX0[windows] = x0
            winX1[windows] = x1
            winFade[windows] = fade
            ++windows
        }
    }

    @JvmName("popWindow")
    internal fun popWindow() {
        if (windows > 0) --windows
    }

    @JvmName("windowAt")
    internal fun windowAt(x: Float): Float {
        var f = 1.0f
        for (i in 0 until windows) {
            if (x < winX0[i] || x > winX1[i]) return 0.0f
            if (winFade[i] > 0.0f) {
                f = Math.min(f, Math.min((x - winX0[i]) / winFade[i], (winX1[i] - x) / winFade[i]))
            }
        }
        return if (f < 0.0f) 0.0f else if (f > 1.0f) 1.0f else f
    }

    private fun clipLeft(): Float {
        var v = Float.NEGATIVE_INFINITY
        for (i in 0 until windows) v = Math.max(v, winX0[i])
        return v
    }

    private fun clipRight(): Float {
        var v = Float.POSITIVE_INFINITY
        for (i in 0 until windows) v = Math.min(v, winX1[i])
        return v
    }

    @JvmName("X")
    internal fun X(x: Float): Float {
        val s = if (scale == 1.0f) x else pivotX + (x - pivotX) * scale
        return ox + s * u
    }

    @JvmName("Y")
    internal fun Y(y: Float): Float {
        val s = if (scale == 1.0f) y else pivotY + (y - pivotY) * scale
        return oy + s * u
    }

    @JvmName("L")
    internal fun L(len: Float): Float = len * u * scale

    @JvmName("pixelsPerUnit")
    internal fun pixelsPerUnit(): Float = u * Ui.px

    private fun fade(color: Int, extra: Float): Int {
        val a = localAlpha * extra
        if (a >= 1.0f) return color
        val al = ((color ushr 24) * a + 0.5f).toInt()
        return (al shl 24) or (color and 0xFFFFFF)
    }

    private fun centerFade(x: Float): Float = if (windows == 0) 1.0f else windowAt(x)

    @JvmName("roundRect")
    internal fun roundRect(x: Float, y: Float, w: Float, h: Float, r: Float, color: Int) {
        val f = centerFade(x + w / 2.0f)
        if (f > 0.0f) Ui.roundRect(X(x), Y(y), L(w), L(h), L(r), fade(color, f))
    }

    @JvmName("roundRectUnclipped")
    internal fun roundRectUnclipped(x: Float, y: Float, w: Float, h: Float, r: Float, color: Int) {
        Ui.roundRect(X(x), Y(y), L(w), L(h), L(r), fade(color, 1.0f))
    }

    @JvmName("outline")
    internal fun outline(x: Float, y: Float, w: Float, h: Float, r: Float, thickness: Float, color: Int) {
        val f = centerFade(x + w / 2.0f)
        if (f > 0.0f) Ui.outline(X(x), Y(y), L(w), L(h), L(r), L(thickness), fade(color, f))
    }

    @JvmName("outlineUnclipped")
    internal fun outlineUnclipped(x: Float, y: Float, w: Float, h: Float, r: Float, thickness: Float, color: Int) {
        Ui.outline(X(x), Y(y), L(w), L(h), L(r), L(thickness), fade(color, 1.0f))
    }

    @JvmName("shadow")
    internal fun shadow(x: Float, y: Float, w: Float, h: Float, r: Float, blur: Float, color: Int) {
        Ui.shadow(X(x), Y(y), L(w), L(h), L(r), L(blur), fade(color, 1.0f))
    }

    @JvmName("circle")
    internal fun circle(cx: Float, cy: Float, r: Float, color: Int) {
        val f = centerFade(cx)
        if (f > 0.0f) Ui.circle(X(cx), Y(cy), L(r), fade(color, f))
    }

    @JvmName("glow")
    internal fun glow(cx: Float, cy: Float, size: Float, color: Int) {
        val f = centerFade(cx)
        if (f > 0.0f) Ui.glow(X(cx), Y(cy), L(size), fade(color, f))
    }

    @JvmName("roundedImage")
    internal fun roundedImage(texture: Int, x: Float, y: Float, w: Float, h: Float, r: Float, u0: Float, v0: Float, u1: Float, v1: Float, color: Int) {
        val f = centerFade(x + w / 2.0f)
        if (f > 0.0f) Ui.roundedImage(texture, X(x), Y(y), L(w), L(h), L(r), u0, v0, u1, v1, fade(color, f))
    }

    private fun quad(wr: WorldRenderer, textured: Boolean, x0: Float, y0: Float, x1: Float, y1: Float, u0: Float, v0: Float, u1: Float, v1: Float, color: Int) {
        var aL = 1.0f
        var aR = 1.0f
        var left = x0
        var right = x1
        var uL = u0
        var uR = u1
        if (windows > 0) {
            val cl = clipLeft()
            val cr = clipRight()
            if (right <= cl || left >= cr) return
            if (left < cl) {
                if (textured) uL += (uR - uL) * (cl - left) / (right - left)
                left = cl
            }
            if (right > cr) {
                if (textured) uR -= (uR - uL) * (right - cr) / (right - left)
                right = cr
            }
            aL = windowAt(left)
            aR = windowAt(right)
            if (aL <= 0.0f && aR <= 0.0f) return
        }
        val cL = fade(color, aL * outer)
        val cR = fade(color, aR * outer)
        val sx0 = X(left).toDouble()
        val sx1 = X(right).toDouble()
        val sy0 = Y(y0).toDouble()
        val sy1 = Y(y1).toDouble()
        if (textured) {
            vertex(wr.pos(sx0, sy1, 0.0).tex(uL.toDouble(), v1.toDouble()), cL)
            vertex(wr.pos(sx1, sy1, 0.0).tex(uR.toDouble(), v1.toDouble()), cR)
            vertex(wr.pos(sx1, sy0, 0.0).tex(uR.toDouble(), v0.toDouble()), cR)
            vertex(wr.pos(sx0, sy0, 0.0).tex(uL.toDouble(), v0.toDouble()), cL)
        } else {
            vertex(wr.pos(sx0, sy1, 0.0), cL)
            vertex(wr.pos(sx1, sy1, 0.0), cR)
            vertex(wr.pos(sx1, sy0, 0.0), cR)
            vertex(wr.pos(sx0, sy0, 0.0), cL)
        }
    }

    @JvmName("rect")
    internal fun rect(x: Float, y: Float, w: Float, h: Float, color: Int) {
        if ((color ushr 24) == 0 || localAlpha <= 0.0f || w <= 0.0f || h <= 0.0f) return
        if (!rectsOpen) {
            rects.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR)
            rectsOpen = true
        }
        quad(rects, false, x, y, x + w, y + h, 0.0f, 0.0f, 0.0f, 0.0f, color)
    }

    @JvmName("hairline")
    internal fun hairline(x: Float, y: Float, h: Float, color: Int) {
        if ((color ushr 24) == 0 || localAlpha <= 0.0f || h <= 0.0f) return
        val px = Ui.px * u * scale
        var snapped = (Math.floor((X(x) * Ui.px).toDouble()).toFloat() / Ui.px - ox) / u
        if (scale != 1.0f) snapped = pivotX + (snapped - pivotX) / scale
        rect(snapped, y, 1.0f / px, h, color)
    }

    @JvmName("icon")
    internal fun icon(icon: IslandIcons.Icon?, x: Float, y: Float, size: Float, color: Int) {
        if ((color ushr 24) == 0 || localAlpha <= 0.0f || IslandIcons.texture() == 0) return
        if (!iconsOpen) {
            icons.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX_COLOR)
            iconsOpen = true
        }
        val u0 = IslandIcons.u0(icon)
        val v0 = IslandIcons.v0(icon)
        quad(icons, true, x, y, x + size, y + size, u0, v0, u0 + IslandIcons.du(), v0 + IslandIcons.dv(), color)
    }

    @JvmName("snapX")
    internal fun snapX(x: Float): Float = if (scale == 1.0f) (Math.round((ox + x * u) * Ui.px) / Ui.px - ox) / u else x

    @JvmName("snapY")
    internal fun snapY(y: Float): Float = if (scale == 1.0f) (Math.round((oy + y * u) * Ui.px) / Ui.px - oy) / u else y

    @JvmName("openTiles")
    internal fun openTiles() {
        tiles.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX_COLOR)
    }

    @JvmName("tile")
    internal fun tile(
        x0: Float, y0: Float, x1: Float, y1: Float, x2: Float, y2: Float, x3: Float, y3: Float,
        u0: Float, v0: Float, u1: Float, v1: Float, left: Int, right: Int
    ) {
        val l = fade(left, outer)
        val r = fade(right, outer)
        vertex(tiles.pos(X(x3).toDouble(), Y(y3).toDouble(), 0.0).tex(u0.toDouble(), v1.toDouble()), l)
        vertex(tiles.pos(X(x2).toDouble(), Y(y2).toDouble(), 0.0).tex(u1.toDouble(), v1.toDouble()), r)
        vertex(tiles.pos(X(x1).toDouble(), Y(y1).toDouble(), 0.0).tex(u1.toDouble(), v0.toDouble()), r)
        vertex(tiles.pos(X(x0).toDouble(), Y(y0).toDouble(), 0.0).tex(u0.toDouble(), v0.toDouble()), l)
    }

    @JvmName("closeTiles")
    internal fun closeTiles(texture: Int) {
        GlStateManager.enableTexture2D()
        GlStateManager.bindTexture(texture)
        tiles.finishDrawing()
        uploader.draw(tiles)
    }

    @JvmName("pixels")
    internal fun pixels(size: Float): Int = SmoothFont.pixelSize(size * textU, Ui.px)

    @JvmName("width")
    internal fun width(bold: Boolean, size: Float, s: String?): Float =
        if (s == null) 0.0f else font(bold).width(VisualOrder.of(s).toString(), size * textU, Ui.px) / textU

    @JvmName("fit")
    internal fun fit(bold: Boolean, size: Float, text: String, room: Float): String {
        if (width(bold, size, text) <= room) return text
        var end = Math.min(text.length - 1, LONGEST)
        while (end > 1 && width(bold, size, text.substring(0, end).trimEnd() + "\u2026") > room) end--
        return text.substring(0, Math.max(0, end)).trimEnd() + "\u2026"
    }

    @JvmName("digitWidth")
    internal fun digitWidth(bold: Boolean, size: Float): Float = charWidth(bold, size, '0')

    @JvmName("charWidth")
    internal fun charWidth(bold: Boolean, size: Float, c: Char): Float {
        val g = font(bold).glyph(c, pixels(size)) ?: return 0.0f
        return g.advance / Ui.px / textU
    }

    @JvmName("lineHeight")
    internal fun lineHeight(bold: Boolean, size: Float): Float = font(bold).linePixels(pixels(size)).toFloat() / Ui.px / textU

    private fun slot(f: SmoothFont, pixelSize: Int): Int {
        for (i in 0 until textSlots) {
            if (textFont[i] === f && textPixels[i] == pixelSize) return i
        }
        if (textSlots == TEXT_SLOTS) return -1
        val i = textSlots++
        textFont[i] = f
        textPixels[i] = pixelSize
        return i
    }

    @JvmName("text")
    internal fun text(bold: Boolean, size: Float, s: CharSequence, x: Float, y: Float, color: Int) {
        if (UiProbe.recording() && localAlpha >= 0.5f) {
            val lh = lineHeight(bold, size)
            val tw = width(bold, size, s.toString())
            if (windows == 0 || windowAt(x) > 0.5f && windowAt(x + tw) > 0.5f) {
                Ui.registerText(X(x), Y(y + lh * 0.15f), L(tw), L(lh * 0.7f), s.toString())
            }
        }
        emit(font(bold), size, VisualOrder.of(s), x, y, color, Float.NEGATIVE_INFINITY, Float.POSITIVE_INFINITY)
    }

    @JvmName("textMiddle")
    internal fun textMiddle(bold: Boolean, size: Float, s: CharSequence, x: Float, cy: Float, color: Int) {
        text(bold, size, s, x, middleTop(bold, size, cy), color)
    }

    @JvmName("middleTop")
    internal fun middleTop(bold: Boolean, size: Float, cy: Float): Float =
        cy - font(bold).capMiddlePixels(pixels(size)) / Ui.px / textU

    @JvmName("heavyMiddleTop")
    internal fun heavyMiddleTop(size: Float, cy: Float): Float = cy - heavy().capMiddlePixels(pixels(size)) / Ui.px / textU

    @JvmName("sameBaseline")
    internal fun sameBaseline(valueBold: Boolean, valueSize: Float, valueTop: Float, size: Float): Float {
        val k = Ui.px * textU / u
        val baseline = snap((oy + valueTop * u) * k) + font(valueBold).ascentPixels(pixels(valueSize))
        return ((baseline - font(false).ascentPixels(pixels(size))) / k - oy) / u
    }

    @JvmName("capsOffsetForTest")
    internal fun capsOffsetForTest(size: Float, cy: Float): FloatArray {
        val f = heavy()
        val pxSize = pixels(size)
        val k = Ui.px * textU / u
        val cyPx = (oy + cy * u) * k
        val capMid = f.capMiddlePixels(pxSize)
        val now = snap(cyPx - capMid) + capMid - cyPx
        val old = Math.round(cyPx - f.linePixels(pxSize) / 2.0f).toFloat() + capMid - cyPx
        return floatArrayOf(now, old)
    }

    @JvmName("glyph")
    internal fun glyph(bold: Boolean, size: Float, c: Char, x: Float, y: Float, color: Int) {
        one.c = c
        emit(font(bold), size, one, x, y, color, Float.NEGATIVE_INFINITY, Float.POSITIVE_INFINITY)
    }

    @JvmName("glyphClipped")
    internal fun glyphClipped(bold: Boolean, size: Float, c: Char, x: Float, y: Float, color: Int, clipTop: Float, clipBottom: Float) {
        one.c = c
        emit(font(bold), size, one, x, y, color, clipTop, clipBottom)
    }

    @JvmName("heavyGlyph")
    internal fun heavyGlyph(size: Float, c: Char, x: Float, y: Float, color: Int) {
        one.c = c
        emit(heavy(), size, one, x, y, color, Float.NEGATIVE_INFINITY, Float.POSITIVE_INFINITY)
    }

    @JvmName("heavyGlyphClipped")
    internal fun heavyGlyphClipped(size: Float, c: Char, x: Float, y: Float, color: Int, clipTop: Float, clipBottom: Float) {
        one.c = c
        emit(heavy(), size, one, x, y, color, clipTop, clipBottom)
    }

    @JvmName("heavyCharWidth")
    internal fun heavyCharWidth(size: Float, c: Char): Float {
        val g = heavy().glyph(c, pixels(size)) ?: return 0.0f
        return g.advance / Ui.px / textU
    }

    @JvmName("heavyLineHeight")
    internal fun heavyLineHeight(size: Float): Float = heavy().linePixels(pixels(size)).toFloat() / Ui.px / textU

    @JvmName("heavyAscent")
    internal fun heavyAscent(size: Float): Float = heavy().ascentPixels(pixels(size)).toFloat() / Ui.px / textU

    @JvmName("heavyGlyphBox")
    internal fun heavyGlyphBox(size: Float, c: Char, out: FloatArray?): Boolean {
        val g = heavy().glyph(c, pixels(size)) ?: return false
        if (g.w <= 4) return false
        val pu = Ui.px * textU
        val result = out!!
        result[0] = g.offX.toFloat() / pu
        result[1] = g.offY.toFloat() / pu
        result[2] = (g.offX + g.w).toFloat() / pu
        result[3] = (g.offY + g.h).toFloat() / pu
        return true
    }

    @JvmName("heavyQuad")
    internal fun heavyQuad(
        size: Float, c: Char, f0: Float, f1: Float, x0: Float, y0: Float, x1: Float, y1: Float,
        x2: Float, y2: Float, x3: Float, y3: Float, color: Int
    ) {
        if ((color ushr 24) == 0 || localAlpha <= 0.0f) return
        val f = heavy()
        val pxSize = pixels(size)
        val g = f.glyph(c, pxSize) ?: return
        if (g.w <= 4) return
        val i = slot(f, pxSize)
        if (i < 0) return
        val wr = openText(i, f, pxSize)
        val iw = 1.0f / textAtlasW[i]
        val ih = 1.0f / textAtlasH[i]
        val u0 = (g.x.toFloat() + g.w.toFloat() * f0) * iw
        val u1 = (g.x.toFloat() + g.w.toFloat() * f1) * iw
        val v0 = g.y.toFloat() * ih
        val v1 = (g.y + g.h).toFloat() * ih
        val cc = fade(color, outer)
        vertex(wr.pos(X(x3).toDouble(), Y(y3).toDouble(), 0.0).tex(u0.toDouble(), v1.toDouble()), cc)
        vertex(wr.pos(X(x2).toDouble(), Y(y2).toDouble(), 0.0).tex(u1.toDouble(), v1.toDouble()), cc)
        vertex(wr.pos(X(x1).toDouble(), Y(y1).toDouble(), 0.0).tex(u1.toDouble(), v0.toDouble()), cc)
        vertex(wr.pos(X(x0).toDouble(), Y(y0).toDouble(), 0.0).tex(u0.toDouble(), v0.toDouble()), cc)
    }

    private fun emit(f: SmoothFont, size: Float, s: CharSequence, x: Float, y: Float, color: Int, clipTop: Float, clipBottom: Float) {
        if ((color ushr 24) == 0 || localAlpha <= 0.0f || s.isEmpty()) return
        val pxSize = pixels(size)
        for (k in s.indices) f.glyph(s[k], pxSize)
        val i = slot(f, pxSize)
        if (i < 0) return
        val wr = openText(i, f, pxSize)
        val px = Ui.px
        val kk = textU / u
        val pu = px * textU
        val iw = 1.0f / textAtlasW[i]
        val ih = 1.0f / textAtlasH[i]
        var penPx = (ox + x * u) * px * kk
        val baselinePx = snap((oy + y * u) * px * kk) + f.ascentPixels(pxSize)
        val clipTopPx = if (clipTop == Float.NEGATIVE_INFINITY) Float.NEGATIVE_INFINITY else (oy + clipTop * u) * px * kk
        val clipBottomPx = if (clipBottom == Float.POSITIVE_INFINITY) Float.POSITIVE_INFINITY else (oy + clipBottom * u) * px * kk
        val originPx = ox * px * kk
        val originPy = oy * px * kk
        for (k in s.indices) {
            val gl = f.glyph(s[k], pxSize) ?: continue
            if (gl.w > 4) {
                val gx = (Math.round(penPx) + gl.offX).toFloat()
                var gy = baselinePx + gl.offY.toFloat()
                var gy1 = gy + gl.h.toFloat()
                var v0 = gl.y.toFloat() * ih
                var v1 = (gl.y + gl.h).toFloat() * ih
                if (gy < clipTopPx) {
                    v0 += (clipTopPx - gy) * ih
                    gy = clipTopPx
                }
                if (gy1 > clipBottomPx) {
                    v1 -= (gy1 - clipBottomPx) * ih
                    gy1 = clipBottomPx
                }
                if (gy1 > gy) {
                    quad(
                        wr, true, (gx - originPx) / pu, (gy - originPy) / pu,
                        (gx + gl.w.toFloat() - originPx) / pu, (gy1 - originPy) / pu,
                        gl.x.toFloat() * iw, v0, (gl.x + gl.w).toFloat() * iw, v1, color
                    )
                }
            }
            penPx += gl.advance
        }
    }

    private fun openText(i: Int, f: SmoothFont, pxSize: Int): WorldRenderer {
        val wr = texts[i]
        if (!textOpen[i]) {
            f.atlasTexture(pxSize)
            textAtlasW[i] = f.atlasWidth(pxSize)
            textAtlasH[i] = f.atlasHeight(pxSize)
            wr.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX_COLOR)
            textOpen[i] = true
        }
        return wr
    }

    @JvmName("flush")
    internal fun flush() {
        if (rectsOpen) {
            GlStateManager.disableTexture2D()
            rects.finishDrawing()
            uploader.draw(rects)
            GlStateManager.enableTexture2D()
            rectsOpen = false
        }
        if (iconsOpen) {
            GlStateManager.bindTexture(IslandIcons.texture())
            icons.finishDrawing()
            uploader.draw(icons)
            iconsOpen = false
        }
        for (i in 0 until textSlots) {
            if (!textOpen[i]) continue
            val f = textFont[i]!!
            GlStateManager.bindTexture(f.atlasTexture(textPixels[i]))
            texts[i].finishDrawing()
            val w = f.atlasWidth(textPixels[i])
            val h = f.atlasHeight(textPixels[i])
            val grown = w != textAtlasW[i] || h != textAtlasH[i]
            if (grown) {
                GlStateManager.matrixMode(GL11.GL_TEXTURE)
                GlStateManager.pushMatrix()
                GlStateManager.loadIdentity()
                GlStateManager.scale(textAtlasW[i].toFloat() / w, textAtlasH[i].toFloat() / h, 1.0f)
                GlStateManager.matrixMode(GL11.GL_MODELVIEW)
            }
            uploader.draw(texts[i])
            if (grown) {
                GlStateManager.matrixMode(GL11.GL_TEXTURE)
                GlStateManager.popMatrix()
                GlStateManager.matrixMode(GL11.GL_MODELVIEW)
            }
            textOpen[i] = false
        }
        textSlots = 0
    }

    private class OneChar : CharSequence {
        var c = '\u0000'

        override val length: Int
            get() = 1

        override fun get(index: Int): Char = c

        override fun subSequence(startIndex: Int, endIndex: Int): CharSequence = c.toString().subSequence(startIndex, endIndex)

        override fun toString(): String = c.toString()
    }

    private companion object {
        const val TEXT_SLOTS = 6
        const val LONGEST = 240
        const val WINDOWS = 4

        fun font(bold: Boolean): SmoothFont = if (bold) Ui.bold!! else Ui.font!!

        fun heavy(): SmoothFont = Ui.heavy ?: Ui.bold!!

        fun snap(px: Float): Float = Math.ceil((px - 0.5f).toDouble()).toFloat()

        fun vertex(wr: WorldRenderer, color: Int) {
            wr.color((color shr 16) and 0xFF, (color shr 8) and 0xFF, color and 0xFF, color ushr 24).endVertex()
        }
    }
}
