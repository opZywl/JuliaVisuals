/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.ui.tab

import java.util.ArrayList
import java.util.HashMap
import kotlin.math.max
import kotlin.math.min
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.FontRenderer
import net.minecraft.client.gui.Gui
import net.minecraft.client.renderer.GlStateManager
import net.minecraft.client.renderer.Tessellator
import net.minecraft.client.renderer.WorldRenderer
import net.minecraft.client.renderer.vertex.DefaultVertexFormats
import net.minecraft.util.ResourceLocation
import xyz.zywl.visuals.gui.Ui
import xyz.zywl.visuals.hud.HudFont
import xyz.zywl.visuals.hud.HudLook
import xyz.zywl.visuals.hud.HudPanel
import xyz.zywl.visuals.module.ui.nametag.NametagElement
import xyz.zywl.visuals.module.watermark.IslandIcons
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing

class TabRenderer {
    private val rows = HashMap<String, Row>()
    private val order = ArrayList<Row>()
    private var last: Frame? = null
    private var measuredFrame: Frame? = null
    private var measuredMod = false
    private var measuredScores = false
    private var measuredPx = 0.0f
    private var measuredNameW = 0.0f
    private var measuredScoreW = 0.0f
    private var open = 0.0f
    private var opening = false
    private var sinceOpen = 0.0f

    @JvmField var lastX = 0.0f
    @JvmField var lastY = 0.0f
    @JvmField var lastW = 0.0f
    @JvmField var lastH = 0.0f

    fun visible(): Boolean = open > 0.003f && last != null

    fun openAmount(): Float = open

    fun update(frame: Frame?, dt: Float, speed: Float) {
        val instant = speed <= 0.0f
        if (frame != null) {
            if (!opening) {
                opening = true
                sinceOpen = 0.0f
                if (open <= 0.003f) {
                    for (r in rows.values) {
                        r.y = Float.NaN
                        r.x = Float.NaN
                    }
                }
            }
            last = frame
            for (r in rows.values) {
                r.present = false
            }
            val n = min(MAX_PLAYERS, frame.entries.size)
            for (i in 0 until n) {
                val e = frame.entries[i]
                var r = rows[e.key]
                if (r == null) {
                    r = Row()
                    r.e = e
                    r.appear = if (open > 0.5f && !instant) 0.0f else 1.0f
                    rows[e.key] = r
                } else {
                    if (r.e.score != e.score) {
                        r.oldScore = r.e.score
                        r.scoreMix = 0.0f
                    }
                    if (r.e.ping != e.ping && !samePingText(r.e.ping, e.ping)) {
                        r.oldPing = r.e.ping
                        r.pingMix = 0.0f
                    }
                    if (r.e.name != e.name) {
                        r.oldName = r.e.name
                        r.nameMix = 0.0f
                    }
                    r.e = e
                }
                r.present = true
            }
        } else {
            opening = false
        }
        val target = if (opening) 1.0f else 0.0f
        open = if (instant) {
            target
        } else if (opening) {
            min(1.0f, open + dt * speed / OPEN_SECONDS)
        } else {
            max(0.0f, open - dt * speed / CLOSE_SECONDS)
        }
        sinceOpen += dt * max(speed, 1.0E-4f)
        val it = rows.values.iterator()
        while (it.hasNext()) {
            val r = it.next()
            if (!opening) continue
            val t = if (r.present) 1.0f else 0.0f
            r.appear = if (instant) t else Easing.approach(r.appear, t, 11.0f * speed, dt)
            r.scoreMix = if (instant) 1.0f else min(1.0f, r.scoreMix + dt * speed / 0.25f)
            r.pingMix = if (instant) 1.0f else min(1.0f, r.pingMix + dt * speed / 0.25f)
            r.nameMix = if (instant) 1.0f else min(1.0f, r.nameMix + dt * speed / 0.25f)
            if (!r.present && r.appear < 0.01f) {
                it.remove()
            }
        }
        if (open <= 0.0f && !opening) {
            rows.clear()
            last = null
        }
    }

    fun draw(st: Style, look: HudLook, screenW: Float, alphaAll: Float, dt: Float, speed: Float) {
        val frame = last
        if (frame == null || open <= 0.003f) {
            return
        }
        val instant = speed <= 0.0f
        val e = Easing.outCubic(open)
        val alpha = alphaAll * e
        order.clear()
        for (entry in frame.entries) {
            val row = rows[entry.key]
            if (row != null && row.present) {
                order.add(row)
            }
            if (order.size == MAX_PLAYERS) break
        }
        val count = order.size
        for (row in rows.values) {
            if (!row.present) {
                order.add(row)
            }
        }
        if (frame !== measuredFrame || st.modFont != measuredMod || st.showScores != measuredScores || Ui.px != measuredPx) {
            measuredFrame = frame
            measuredMod = st.modFont
            measuredScores = st.showScores
            measuredPx = Ui.px
            measuredNameW = 0.0f
            measuredScoreW = 0.0f
            for (i in 0 until count) {
                val row = order[i]
                measuredNameW = max(measuredNameW, width(st, row.e.name))
                if (st.showScores && frame.scores == 1) {
                    measuredScoreW = max(measuredScoreW, width(st, " " + row.e.score))
                }
            }
        }
        val nameW = measuredNameW
        var scoreW = measuredScoreW
        if (st.showScores && frame.scores == 2) {
            scoreW = 90.0f
        }
        val pingW = when (st.ping) {
            3 -> 0.0f
            0 -> 11.0f
            1 -> width(st, "999ms") + 3.0f
            else -> 11.0f + width(st, "999ms") + 3.0f
        }
        var rowsPer = count
        var cols = 1
        while (rowsPer > PER_COLUMN) {
            cols++
            rowsPer = (count + cols - 1) / cols
        }
        val pad = if (st.themed) 3.0f else 0.0f
        val rowH = if (st.themed) 10.0f else 9.0f
        val cell = (if (frame.heads) 9.0f else 0.0f) + nameW + scoreW + pingW + 3.0f + pad * 2.0f
        val colW = min(cols * cell, screenW - 50.0f) / cols
        val gridW = colW * cols + (cols - 1) * 5.0f
        var panelW = gridW
        val header = if (st.headerFooter) frame.header else null
        val footer = if (st.headerFooter) frame.footer else null
        if (header != null) {
            for (s in header) {
                panelW = max(panelW, width(st, s) + pad * 2.0f)
            }
        }
        if (footer != null) {
            for (s in footer) {
                panelW = max(panelW, width(st, s) + pad * 2.0f)
            }
        }
        val cx = screenW / 2.0f
        val top = 10.0f
        GlStateManager.pushMatrix()
        val sy = 0.4f + 0.6f * e
        val sx = 0.94f + 0.06f * e
        GlStateManager.translate(cx, top, 0.0f)
        GlStateManager.scale(sx, sy, 1.0f)
        GlStateManager.translate(-cx, -top, 0.0f)
        var y = top
        val radius = if (st.themed) look.radius else 0.0f
        HudFont.setOnLight(st.themed && look.colors.light && look.background && st.bgOpacity > 0.5f)
        val base = if (st.themed && look.background && st.bgOpacity > 0.5f) look.colors.text or OPAQUE else -1
        val shadow = st.shadow && (!st.themed || !look.colors.light || !look.background)
        if (header != null && header.isNotEmpty()) {
            val h = header.size * 9.0f + if (st.themed) pad * 2.0f else 1.0f
            val hx = cx - panelW / 2.0f - if (st.themed) 0.0f else 1.0f
            val hw = panelW + if (st.themed) 0.0f else 2.0f
            panel(st, look, hx, y - if (st.themed) 0.0f else 1.0f, hw, h, radius, alpha)
            var ty = y + if (st.themed) pad else 0.0f
            for (s in header) {
                text(st, s, cx - width(st, s) / 2.0f, ty, ColorUtil.mulAlpha(base, alpha), shadow)
                ty += 9.0f
            }
            if (st.themed) {
                HudPanel.foreground(hx, y, hw, h, radius, look, alpha)
            }
            y += h + if (st.themed) 3.0f else 1.0f
        }
        val gridX = cx - gridW / 2.0f
        val gridH = rowsPer * rowH + if (st.themed) pad * 2.0f else 0.0f
        val px0 = cx - panelW / 2.0f - if (st.themed) 0.0f else 1.0f
        val pw = panelW + if (st.themed) 0.0f else 2.0f
        panel(st, look, px0, y - if (st.themed) 0.0f else 1.0f, pw, gridH + if (st.themed) 0.0f else 1.0f, radius, alpha)
        val gridTop = y + if (st.themed) pad else 0.0f
        val stagger = if (count <= 1) 0.0f else min(0.012f, STAGGER_TOTAL / count)
        QUADS.begin()
        for (i in order.indices) {
            val row = order[i]
            if (i < count) {
                val col = i / rowsPer
                val line = i % rowsPer
                val tx = gridX + col * (colW + 5.0f)
                val ty = gridTop + line * rowH
                if (row.x.isNaN() || instant) {
                    row.x = tx
                    row.y = ty
                } else {
                    row.x = Easing.approach(row.x, tx, 14.0f * speed, dt)
                    row.y = Easing.approach(row.y, ty, 14.0f * speed, dt)
                }
            }
            if (row.x.isNaN()) continue
            val fadeIn = if (opening && !instant) clamp((sinceOpen - i * stagger) / ROW_FADE) else 1.0f
            val a = alpha * Easing.outCubic(min(row.appear, fadeIn))
            row.rowAlpha = a
            if (a <= 0.01f) continue
            val slide = (1.0f - min(1.0f, row.appear)) * -8.0f
            val rx = row.x + slide
            if (st.themed) {
                if (row.e.me && st.highlightMe) {
                    QUADS.rect(rx, row.y, colW, rowH - 1.0f, ColorUtil.mulAlpha(rowAccent(look), 0.16f * a))
                    QUADS.rect(rx, row.y, 1.5f, rowH - 1.0f, ColorUtil.mulAlpha(rowAccent(look), 0.95f * a))
                } else if (st.alternate && i % rowsPer % 2 == 1) {
                    QUADS.rect(rx, row.y, colW, rowH - 1.0f, ColorUtil.mulAlpha(look.colors.text or OPAQUE, 0.05f * a))
                }
            } else {
                QUADS.rect(rx, row.y, colW, 8.0f, ColorUtil.mulAlpha(VANILLA_ROW, a))
            }
            if (st.ping == 3 || st.ping == 1 || !st.themed) continue
            bars(rx + colW - 11.0f - pad, row.y, row.e.ping, a)
        }
        QUADS.end()
        if (frame.heads) {
            Ui.beginImageBatch()
            try {
                for (row in order) {
                    if (row.x.isNaN() || row.rowAlpha <= 0.01f) continue
                    val hx = row.x + (1.0f - min(1.0f, row.appear)) * -8.0f + if (st.themed) pad else 0.0f
                    head(st, row.e, hx, row.y + if (st.themed) 0.5f else 0.0f, row.rowAlpha)
                }
            } finally {
                Ui.endImageBatch()
            }
        }
        if (st.modFont) {
            HudFont.beginBatch()
        }
        try {
            for (row in order) {
                if (row.x.isNaN() || row.rowAlpha <= 0.01f) continue
                drawRow(st, look, frame, row, row.x + (1.0f - min(1.0f, row.appear)) * -8.0f, row.y, colW, scoreW, pingW, pad, base, shadow)
            }
        } finally {
            if (st.modFont) {
                HudFont.endBatch()
            }
        }
        if (st.themed) {
            HudPanel.foreground(px0, y, pw, gridH, radius, look, alpha)
        }
        lastX = px0
        lastY = top
        lastW = pw
        y += gridH + if (st.themed) 3.0f else 1.0f
        if (footer != null && footer.isNotEmpty()) {
            val h = footer.size * 9.0f + if (st.themed) pad * 2.0f else 1.0f
            val hx = cx - panelW / 2.0f - if (st.themed) 0.0f else 1.0f
            val hw = panelW + if (st.themed) 0.0f else 2.0f
            panel(st, look, hx, y - if (st.themed) 0.0f else 1.0f, hw, h, radius, alpha)
            var ty = y + if (st.themed) pad else 0.0f
            for (s in footer) {
                text(st, s, cx - width(st, s) / 2.0f, ty, ColorUtil.mulAlpha(base, alpha), shadow)
                ty += 9.0f
            }
            if (st.themed) {
                HudPanel.foreground(hx, y, hw, h, radius, look, alpha)
            }
            y += h
        }
        lastH = y - top
        HudFont.setOnLight(false)
        GlStateManager.popMatrix()
    }

    private fun drawRow(
        st: Style,
        look: HudLook,
        f: Frame,
        row: Row,
        x: Float,
        y: Float,
        colW: Float,
        scoreW: Float,
        pingW: Float,
        pad: Float,
        base: Int,
        shadow: Boolean,
    ) {
        val a = row.rowAlpha
        val en = row.e
        var tx = x + if (st.themed) pad else 0.0f
        val ty = y + if (st.themed) 1.0f else 0.0f
        if (f.heads) {
            tx += 9.0f
        }
        val right = x + colW - if (st.themed) pad else 0.0f
        val scoreRight = right - pingW - 1.0f
        val nameMax = scoreRight - (if (st.showScores && f.scores != 0) scoreW + 1.0f else 0.0f) - tx
        val nameColor = if (en.spectator) ColorUtil.mulAlpha(base, 0.56f) else base
        val name = fit(st, if (en.spectator) "\u00a7o" + en.name else en.name, nameMax)
        val nm = Easing.outCubic(row.nameMix)
        if (row.oldName != null && row.nameMix < 1.0f) {
            val old = row.oldName!!
            text(st, fit(st, if (en.spectator) "\u00a7o$old" else old, nameMax), tx, ty, ColorUtil.mulAlpha(nameColor, a * (1.0f - nm)), shadow)
            text(st, name, tx, ty, ColorUtil.mulAlpha(nameColor, a * nm), shadow)
        } else if (en.me && st.names != null && a * 255.0f >= 6.0f) {
            NametagElement.drawLine(st.names, st.modFont, name, tx, ty, ColorUtil.mulAlpha(nameColor, a), shadow)
            if (!st.modFont) {
                GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f)
                GlStateManager.enableBlend()
                GlStateManager.tryBlendFuncSeparate(770, 771, 1, 771)
            }
        } else {
            text(st, name, tx, ty, ColorUtil.mulAlpha(nameColor, a), shadow)
        }
        var pingX = right
        if (st.ping != 3) {
            if (st.ping == 0 || st.ping == 2) {
                if (!st.themed) {
                    vanillaBars(right - 11.0f, y, en.ping, a)
                }
                pingX = right - 12.0f
            }
            if (st.ping == 1 || st.ping == 2) {
                val pm = Easing.outCubic(row.pingMix)
                val now = pingText(en.ping)
                if (row.pingMix < 1.0f) {
                    val old = pingText(row.oldPing)
                    text(st, "\u00a7r$old", pingX - width(st, old), ty, ColorUtil.mulAlpha(pingColor(row.oldPing), a * (1.0f - pm)), shadow)
                }
                text(st, "\u00a7r$now", pingX - width(st, now), ty, ColorUtil.mulAlpha(pingColor(en.ping), a * if (row.pingMix < 1.0f) pm else 1.0f), shadow)
            }
        }
        if (st.showScores && f.scores != 0 && !en.spectator) {
            val sx = max(tx, scoreRight - scoreW)
            if (f.scores == 1) {
                val sm = Easing.outCubic(row.scoreMix)
                val now = "\u00a7e" + en.score
                if (row.scoreMix < 1.0f) {
                    val old = "\u00a7e" + row.oldScore
                    text(st, old, scoreRight - width(st, old), ty - 4.0f * sm, ColorUtil.mulAlpha(-1, a * (1.0f - sm)), shadow)
                    text(st, now, scoreRight - width(st, now), ty + 4.0f * (1.0f - sm), ColorUtil.mulAlpha(-1, a * sm), shadow)
                } else {
                    text(st, now, scoreRight - width(st, now), ty, ColorUtil.mulAlpha(-1, a), shadow)
                }
            } else {
                hearts(st, en.score, sx, ty, min(scoreW, scoreRight - sx), a, shadow)
            }
        }
    }

    fun clear() {
        rows.clear()
        last = null
        open = 0.0f
        opening = false
    }

    class Entry(@JvmField val key: String) {
        @JvmField var name: String = ""
        @JvmField var skin: ResourceLocation? = null
        @JvmField var ping: Int = 0
        @JvmField var score: Int = 0
        @JvmField var spectator: Boolean = false
        @JvmField var hat: Boolean = true
        @JvmField var upsideDown: Boolean = false
        @JvmField var me: Boolean = false
    }

    class Frame {
        @JvmField val entries: MutableList<Entry> = ArrayList()
        @JvmField var header: List<String>? = null
        @JvmField var footer: List<String>? = null
        @JvmField var heads: Boolean = false
        @JvmField var scores: Int = 0
    }

    class Style {
        @JvmField var themed: Boolean = true
        @JvmField var modFont: Boolean = true
        @JvmField var shadow: Boolean = true
        @JvmField var roundedHeads: Boolean = true
        @JvmField var hat: Boolean = true
        @JvmField var alternate: Boolean = true
        @JvmField var highlightMe: Boolean = true
        @JvmField var headerFooter: Boolean = true
        @JvmField var showScores: Boolean = true
        @JvmField var ping: Int = 0
        @JvmField var bgOpacity: Float = 1.0f
        @JvmField var names: NametagElement? = null
    }

    private class Row {
        lateinit var e: Entry
        @JvmField var x = Float.NaN
        @JvmField var y = Float.NaN
        @JvmField var appear = 0.0f
        @JvmField var present = false
        @JvmField var oldScore = 0
        @JvmField var scoreMix = 1.0f
        @JvmField var oldPing = 0
        @JvmField var pingMix = 1.0f
        @JvmField var oldName: String? = null
        @JvmField var nameMix = 1.0f
        @JvmField var rowAlpha = 0.0f
    }

    class QuadBatch {
        private val xs = FloatArray(4096)
        private val colors = IntArray(1024)
        private var n = 0

        fun begin() {
            n = 0
        }

        fun rect(x: Float, y: Float, w: Float, h: Float, color: Int) {
            if (n == colors.size || color ushr 24 == 0) {
                return
            }
            val i = n * 4
            xs[i] = x
            xs[i + 1] = y
            xs[i + 2] = w
            xs[i + 3] = h
            colors[n++] = color
        }

        fun end() {
            if (n == 0) {
                return
            }
            val al = Ui.alpha()
            GlStateManager.disableTexture2D()
            GlStateManager.enableBlend()
            GlStateManager.tryBlendFuncSeparate(770, 771, 1, 771)
            val tess = Tessellator.getInstance()
            val wr = tess.worldRenderer
            wr.begin(7, DefaultVertexFormats.POSITION_COLOR)
            for (k in 0 until n) {
                val c = if (al < 1.0f) ColorUtil.mulAlpha(colors[k], al) else colors[k]
                val ca = c ushr 24
                val cr = c shr 16 and 0xFF
                val cg = c shr 8 and 0xFF
                val cb = c and 0xFF
                val x = xs[k * 4]
                val y = xs[k * 4 + 1]
                val w = xs[k * 4 + 2]
                val h = xs[k * 4 + 3]
                wr.pos(x.toDouble(), (y + h).toDouble(), 0.0).color(cr, cg, cb, ca).endVertex()
                wr.pos((x + w).toDouble(), (y + h).toDouble(), 0.0).color(cr, cg, cb, ca).endVertex()
                wr.pos((x + w).toDouble(), y.toDouble(), 0.0).color(cr, cg, cb, ca).endVertex()
                wr.pos(x.toDouble(), y.toDouble(), 0.0).color(cr, cg, cb, ca).endVertex()
            }
            tess.draw()
            GlStateManager.enableTexture2D()
            n = 0
        }
    }

    companion object {
        private const val MAX_PLAYERS = 80
        private const val PER_COLUMN = 20
        private const val OPEN_SECONDS = 0.2f
        private const val CLOSE_SECONDS = 0.15f
        private const val STAGGER_TOTAL = 0.14f
        private const val ROW_FADE = 0.12f
        private val OPAQUE = 0xFF000000.toInt()
        private const val VANILLA_ROW = 0x20FFFFFF
        private val QUADS = QuadBatch()

        private fun samePingText(a: Int, b: Int): Boolean = a == b

        private fun font(): FontRenderer = Minecraft.getMinecraft().fontRendererObj

        private fun width(st: Style, text: String): Float {
            return if (st.modFont) HudFont.width(text) else font().getStringWidth(text).toFloat()
        }

        private fun text(st: Style, t: String, x: Float, y: Float, color: Int, shadow: Boolean) {
            if (color ushr 24 < 6) {
                return
            }
            if (st.modFont) {
                HudFont.draw(t, x, y, color, shadow)
            } else {
                font().drawString(t, x, y, color, shadow)
                GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f)
                GlStateManager.enableBlend()
                GlStateManager.tryBlendFuncSeparate(770, 771, 1, 771)
            }
        }

        @JvmStatic fun pingColor(ms: Int): Int {
            return when {
                ms < 0 -> -5592406
                ms < 80 -> -11141291
                ms < 150 -> -171
                ms < 250 -> -22016
                else -> -43691
            }
        }

        @JvmStatic fun pingText(ms: Int): String = if (ms < 0) "?" else ms.toString() + "ms"

        private fun level(ms: Int): Int {
            return when {
                ms < 0 -> 5
                ms < 150 -> 0
                ms < 300 -> 1
                ms < 600 -> 2
                ms < 1000 -> 3
                else -> 4
            }
        }

        private fun clamp(v: Float): Float = max(0.0f, min(1.0f, v))

        private fun rowAccent(look: HudLook): Int = look.colors.accent or OPAQUE

        private fun panel(st: Style, look: HudLook, x: Float, y: Float, w: Float, h: Float, r: Float, alpha: Float) {
            if (!look.background) {
                return
            }
            if (st.themed) {
                HudPanel.background(x, y, w, h, r, look, alpha * st.bgOpacity)
            } else {
                Ui.rect(x, y, w, h, ColorUtil.mulAlpha(Int.MIN_VALUE, alpha * st.bgOpacity))
            }
        }

        private fun bars(x: Float, y: Float, ms: Int, a: Float) {
            val lvl = level(ms)
            val filled = if (lvl == 5) 0 else 5 - lvl
            val color = pingColor(ms)
            for (b in 0 until 5) {
                val bh = 2.0f + b * 1.25f
                val c = if (b < filled) color or OPAQUE else 0x40FFFFFF
                QUADS.rect(x + b * 2.0f, y + 7.5f - bh, 1.25f, bh, ColorUtil.mulAlpha(c, a))
            }
        }

        private fun fit(st: Style, t: String, maxW: Float): String {
            if (maxW <= 0.0f) {
                return ""
            }
            if (width(st, t) <= maxW + 0.5f) {
                return t
            }
            return if (st.modFont) HudFont.trimToWidth(t, maxW) else font().trimStringToWidth(t, maxW.toInt())
        }

        private fun head(st: Style, en: Entry, x: Float, y: Float, a: Float) {
            val skin = en.skin ?: return
            val mc = Minecraft.getMinecraft()
            mc.textureManager.bindTexture(skin)
            val texture = mc.textureManager.getTexture(skin) ?: return
            val id = texture.glTextureId
            val c = ColorUtil.mulAlpha(-1, a)
            val v0 = if (en.upsideDown) 0.25f else 0.125f
            val v1 = if (en.upsideDown) 0.125f else 0.25f
            Ui.roundedImagePair(id, x, y, 8.0f, 8.0f, if (st.roundedHeads) 1.6f else 0.0f, 0.125f, v0, 0.25f, v1, st.hat && en.hat, 0.625f, v0, 0.75f, v1, c)
        }

        private fun vanillaBars(x: Float, y: Float, ms: Int, a: Float) {
            Minecraft.getMinecraft().textureManager.bindTexture(Gui.icons)
            GlStateManager.enableTexture2D()
            GlStateManager.enableBlend()
            GlStateManager.color(1.0f, 1.0f, 1.0f, a)
            val lvl = level(ms)
            val u0 = 0.0f
            val v0 = (176.0f + lvl * 8.0f) / 256.0f
            val u1 = 0.0390625f
            val v1 = (184.0f + lvl * 8.0f) / 256.0f
            val tess = Tessellator.getInstance()
            val wr: WorldRenderer = tess.worldRenderer
            wr.begin(7, DefaultVertexFormats.POSITION_TEX)
            wr.pos(x.toDouble(), (y + 8.0f).toDouble(), 0.0).tex(u0.toDouble(), v1.toDouble()).endVertex()
            wr.pos((x + 10.0f).toDouble(), (y + 8.0f).toDouble(), 0.0).tex(u1.toDouble(), v1.toDouble()).endVertex()
            wr.pos((x + 10.0f).toDouble(), y.toDouble(), 0.0).tex(u1.toDouble(), v0.toDouble()).endVertex()
            wr.pos(x.toDouble(), y.toDouble(), 0.0).tex(u0.toDouble(), v0.toDouble()).endVertex()
            tess.draw()
            GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f)
        }

        private fun hearts(st: Style, score: Int, x: Float, y: Float, w: Float, a: Float, shadow: Boolean) {
            val full = score / 2
            val half = score % 2 == 1
            val shown = max(10, (score + 1) / 2)
            val step = min((w - 2.0f) / shown, 9.0f)
            if (step > 3.0f) {
                for (i in 0 until shown) {
                    val hx = x + i * step
                    IslandIcons.draw(IslandIcons.Icon.HEART, hx, y - 0.5f, 8.0f, ColorUtil.mulAlpha(0x40FFFFFF, a))
                    if (i < full) {
                        IslandIcons.draw(IslandIcons.Icon.HEART, hx, y - 0.5f, 8.0f, ColorUtil.mulAlpha(if (i >= 10) -11443 else -45747, a))
                        continue
                    }
                    if (i == full && half) {
                        IslandIcons.draw(IslandIcons.Icon.HEART, hx, y - 0.5f, 8.0f, ColorUtil.mulAlpha(-45747, 0.5f * a))
                    }
                }
            } else {
                val f = max(0.0f, min(1.0f, score / 20.0f))
                val color = OPAQUE or (((1.0f - f) * 255.0f).toInt() shl 16) or ((f * 255.0f).toInt() shl 8)
                val s = "${score / 2.0f}hp"
                text(st, s, x + (w - width(st, s)) / 2.0f, y, ColorUtil.mulAlpha(color, a), shadow)
            }
        }
    }
}
