/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.ui.scoreboard

import net.minecraft.client.Minecraft
import net.minecraft.client.gui.FontRenderer
import net.minecraft.client.renderer.GlStateManager
import org.lwjgl.opengl.GL11
import xyz.zywl.visuals.gui.Ui
import xyz.zywl.visuals.hud.HudFont
import xyz.zywl.visuals.hud.HudLook
import xyz.zywl.visuals.hud.HudPanel
import xyz.zywl.visuals.hud.HudPosition
import xyz.zywl.visuals.module.watermark.Spring
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing

internal class ScoreboardRenderer {
    private val lines = HashMap<String, Line>()
    private val drawList = ArrayList<Line>()
    private var title = ""
    private var oldTitle: String? = null
    private var titleMix = 1.0f
    private var panelW = -1.0f
    private var panelH = -1.0f
    private var titleH = -1.0f
    private var shown = 0.0f
    private var presentCount = 0
    @JvmField var lastX = 0.0f
    @JvmField var lastY = 0.0f
    @JvmField var lastW = 0.0f
    @JvmField var lastH = 0.0f
    private var avoidX = 0.0f
    private var avoidY = 0.0f
    private var avoidW = 0.0f
    private var avoidH = 0.0f
    private var avoiding = false
    private val push = Spring()

    fun update(newTitle: String?, entries: List<Entry>?, dt: Float, speed: Float) {
        val target = if (entries == null) 0.0f else 1.0f
        shown = if (speed <= 0.0f) target else Easing.approach(shown, target, 10.0f * speed, dt)
        if (entries == null) {
            for (l in lines.values) l.present = false
            animate(dt, speed, false)
            return
        }
        var changes = 0
        val nextTitle = newTitle!!
        if (nextTitle != title) {
            oldTitle = if (title.isEmpty()) null else title
            title = nextTitle
            titleMix = if (oldTitle == null) 1.0f else 0.0f
        }
        for (l in lines.values) l.present = false
        for (i in entries.indices) {
            val e = entries[i]
            var l = lines[e.key]
            val score = e.score.toString()
            if (l == null) {
                l = Line(e.key)
                l.text = e.text
                l.score = score
                l.y = i.toFloat()
                lines[e.key] = l
                ++changes
            } else {
                if (l.text != e.text) {
                    val previous = l.text
                    l.oldText = previous
                    l.text = e.text
                    l.textMix = 0.0f
                    l.rollText = ScoreboardRules.normalize(previous) == ScoreboardRules.normalize(e.text) && formatting(previous) == formatting(e.text)
                    ++changes
                }
                if (l.score != score) {
                    l.oldScore = l.score
                    l.score = score
                    l.roll = 0.0f
                    ++changes
                }
            }
            l.present = true
            l.index = i
        }
        presentCount = entries.size
        animate(dt, speed, changes > BURST)
    }

    private fun animate(dt: Float, speed: Float, burst: Boolean) {
        val instant = speed <= 0.0f || burst
        val it = lines.values.iterator()
        while (it.hasNext()) {
            val l = it.next()
            val target = if (l.present) 1.0f else 0.0f
            l.appear = if (instant) target else Easing.approach(l.appear, target, 11.0f * speed, dt)
            if (l.present) {
                l.y = if (instant || l.y.isNaN()) l.index.toFloat() else Easing.approach(l.y, l.index.toFloat(), 14.0f * speed, dt)
            }
            l.textMix = if (instant) 1.0f else Math.min(1.0f, l.textMix + dt * speed / 0.22f)
            l.roll = if (instant) 1.0f else Math.min(1.0f, l.roll + dt * speed / 0.3f)
            if (!l.present && l.appear < 0.01f) it.remove()
        }
        titleMix = if (instant) 1.0f else Math.min(1.0f, titleMix + dt * speed / 0.25f)
    }

    fun visible(): Boolean = shown > 0.003f && (lines.isNotEmpty() || presentCount > 0)

    fun avoid(island: FloatArray?, k: Float) {
        if (island == null) {
            avoidW = 0.0f
            return
        }
        avoidX = island[0] / k
        avoidY = island[1] / k
        avoidW = island[2] / k
        avoidH = island[3] / k
    }

    private fun keepClear(left: Float, top: Float, w: Float, h: Float, screenH: Float, dt: Float, speed: Float): Float {
        var target = 0.0f
        if (avoidW > 0.0f) {
            val gap = 3.0f
            val slack = if (avoiding) 4.0f else 0.0f
            avoiding = left < avoidX + avoidW + slack && left + w > avoidX - slack &&
                top < avoidY + avoidH + gap + slack && top + h > avoidY - gap - slack
            if (avoiding) {
                val islandHigh = avoidY + avoidH / 2.0f < screenH / 2.0f
                val to = if (islandHigh) avoidY + avoidH + gap else avoidY - gap - h
                target = Math.max(0.0f, Math.min(screenH - h, to)) - top
            }
        } else {
            avoiding = false
        }
        if (speed <= 0.0f || !push.isStarted()) push.snap(target)
        else push.update(target, 18.0f * speed, dt)
        return push.value
    }

    fun draw(st: Style, look: HudLook, screenW: Float, screenH: Float, pos: HudPosition?, posScale: Float, alphaAll: Float, dt: Float, speed: Float) {
        val alpha = alphaAll * Easing.outCubic(Math.min(1.0f, shown))
        if (alpha <= 0.003f) return
        val instant = speed <= 0.0f
        val lineH = 9.0f + st.spacing
        val pad = if (st.themed) st.pad else 2.0f
        val gap = if (st.themed) 6.0f else 4.0f
        var nameW = 0.0f
        var scoreW = 0.0f
        var count = 0
        for (l in lines.values) {
            if (!l.present) continue
            ++count
            nameW = Math.max(nameW, width(st, l.text))
            if (st.showScores) scoreW = Math.max(scoreW, width(st, "\u00a7c" + l.score))
        }
        val titleW = if (st.showTitle) width(st, title) else 0.0f
        val contentW = Math.max(titleW, nameW + (if (st.showScores) gap + scoreW else 0.0f))
        val targetW = contentW + pad * 2.0f
        val titleTarget = if (!st.showTitle) 0.0f else if (st.themed) {
            9.0f + (if (st.strip) pad + 4.0f else pad + (if (st.underline) 2.0f else st.spacing / 2.0f))
        } else 10.0f
        titleH = if (titleH < 0.0f || instant) titleTarget else Easing.approach(titleH, titleTarget, 12.0f * speed, dt)
        val targetH = titleTarget + count * lineH + (if (st.themed) pad + (if (st.showTitle) 0.0f else pad) else 0.0f)
        panelW = if (panelW < 0.0f || instant) targetW else Easing.approach(panelW, targetW, 14.0f * speed, dt)
        panelH = if (panelH < 0.0f || instant) targetH else Easing.approach(panelH, targetH, 12.0f * speed, dt)
        val w = panelW
        val h = panelH
        val left: Float
        var top: Float
        if (pos != null && pos.moved()) {
            val k = posScale
            left = pos.x(screenW * k, w * k) / k
            top = pos.y(screenH * k, h * k) / k
        } else {
            val bottom = screenH / 2.0f + count * 9.0f / 3.0f + (if (st.themed) pad else 0.0f)
            top = bottom - h
            left = screenW - (if (st.themed) 3.0f else 1.0f) - w
        }
        top += keepClear(left, top, w, h, screenH, dt, speed)
        lastX = left
        lastY = top
        lastW = w
        lastH = h
        val r = if (st.themed) look.radius else 0.0f
        if (st.themed) {
            HudPanel.background(left, top, w, h, r, look, alpha * st.bgOpacity)
            HudFont.setOnLight(look.colors.light && look.background && st.bgOpacity > 0.5f)
        } else if (look.background) {
            if (st.showTitle) Ui.rect(left, top, w, titleH, ColorUtil.mulAlpha(0x60000000, alpha * st.bgOpacity))
            Ui.rect(left, top + titleH, w, h - titleH, ColorUtil.mulAlpha(0x50000000, alpha * st.bgOpacity))
        }
        val base = if (st.themed && look.background && st.bgOpacity > 0.5f) look.colors.text or OPAQUE else -1
        if (st.showTitle) {
            val ty = top + (if (st.themed) (if (st.strip) pad * 0.5f + 2.5f else pad) else 1.0f)
            if (st.themed && st.strip && look.background) {
                Ui.roundRect(left + 2.0f, top + 2.0f, w - 4.0f, titleH - 3.0f, Math.max(0.0f, r - 2.0f), ColorUtil.mulAlpha(look.colors.text or OPAQUE, 0.07f * alpha))
            }
            val e = Easing.outCubic(titleMix)
            val previous = oldTitle
            if (previous != null && titleMix < 1.0f) {
                drawTitle(st, previous, left, w, pad, ty, ColorUtil.mulAlpha(base, alpha * (1.0f - e)))
            }
            val tw = drawTitle(st, title, left, w, pad, ty, ColorUtil.mulAlpha(base, alpha * (if (previous != null) e else 1.0f)))
            if (st.themed && st.underline) {
                val ux = if (st.titleCentered) left + (w - tw) / 2.0f else left + pad
                val uh = 1.5f / Ui.px
                Ui.rect(ux, ty + 10.0f, tw, uh, ColorUtil.mulAlpha(look.colors.accent or OPAQUE, 0.9f * alpha))
            }
        }
        drawList.clear()
        drawList.addAll(lines.values)
        drawList.sortWith(BY_Y)
        val y0 = top + titleH + (if (st.themed && !st.showTitle) pad else 0.0f)
        val nameRight = left + w - pad - (if (st.showScores) scoreW + gap else 0.0f)
        for (l in drawList) {
            if (l.y.isNaN()) continue
            val a = Easing.outCubic(Math.max(0.0f, Math.min(1.0f, l.appear)))
            if (a <= 0.01f) continue
            val ly = y0 + l.y * lineH + st.spacing / 2.0f
            val slide = (1.0f - a) * 8.0f
            val la = alpha * a
            val e = Easing.outCubic(l.textMix)
            val previous = l.oldText
            if (previous != null && l.textMix < 1.0f && l.rollText) {
                rollName(st, previous, l.text, e, left + pad + slide, nameRight + slide, ly, lineH, ColorUtil.mulAlpha(base, la))
            } else {
                if (previous != null && l.textMix < 1.0f) {
                    drawName(st, previous, left + pad + slide, nameRight + slide, ly, ColorUtil.mulAlpha(base, la * (1.0f - e)))
                }
                drawName(st, l.text, left + pad + slide, nameRight + slide, ly, ColorUtil.mulAlpha(base, la * (if (previous != null && l.textMix < 1.0f) e else 1.0f)))
            }
            if (st.showScores) drawScore(st, l, left + w - pad + slide, ly, lineH, ColorUtil.mulAlpha(st.scoreColor or OPAQUE, la))
        }
        if (st.themed) {
            HudFont.setOnLight(false)
            HudPanel.foreground(left, top, w, h, r, look, alpha)
        }
    }

    private fun drawTitle(st: Style, t: String, left: Float, w: Float, pad: Float, y: Float, color: Int): Float {
        val tw = width(st, t)
        val tx = if (st.titleCentered || !st.themed) left + (w - tw) / 2.0f else left + pad
        text(st, t, tx, y, color)
        return tw
    }

    fun clear() {
        lines.clear()
        title = ""
        oldTitle = null
        titleH = -1.0f
        panelH = -1.0f
        panelW = -1.0f
        shown = 0.0f
        presentCount = 0
    }

    class Entry(@JvmField val key: String, @JvmField val text: String, @JvmField val score: Int)

    class Style {
        @JvmField var themed = true
        @JvmField var modFont = true
        @JvmField var shadow = false
        @JvmField var showTitle = true
        @JvmField var strip = true
        @JvmField var underline = true
        @JvmField var titleCentered = true
        @JvmField var showScores = true
        @JvmField var animate = true
        @JvmField var scoreColor = -43691
        @JvmField var pad = 3.0f
        @JvmField var spacing = 0.0f
        @JvmField var scale = 1.0f
        @JvmField var bgOpacity = 1.0f
        @JvmField var align = 0
    }

    private class Line(val key: String) {
        var text = ""
        var oldText: String? = null
        var textMix = 1.0f
        var rollText = false
        var score = ""
        var oldScore: String? = null
        var roll = 1.0f
        var appear = 0.0f
        var y = Float.NaN
        var index = 0
        var present = false
    }

    companion object {
        private const val BURST = 6
        private const val OPAQUE = -0x1000000
        private val BY_Y = Comparator<Line> { a, b -> java.lang.Float.compare(a.y, b.y) }

        private fun font(): FontRenderer = Minecraft.getMinecraft().fontRendererObj

        private fun width(st: Style, text: String): Float =
            if (st.modFont) HudFont.width(text) else font().getStringWidth(text).toFloat()

        private fun text(st: Style, text: String, x: Float, y: Float, color: Int) {
            if ((color ushr 24) < 6) return
            if (st.modFont) {
                HudFont.draw(text, x, y, color, st.shadow)
            } else {
                font().drawString(text, x, y, color, st.shadow)
                GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f)
                GlStateManager.enableBlend()
                GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA)
            }
        }

        private fun drawName(st: Style, t: String, left: Float, right: Float, y: Float, color: Int) {
            val tw = width(st, t)
            val x = if (st.align == 1) left + (right - left - tw) / 2.0f else if (st.align == 2) right - tw else left
            text(st, t, x, y, color)
        }

        private fun rollName(st: Style, old: String, now: String, e: Float, left: Float, right: Float, y: Float, lineH: Float, color: Int) {
            val max = Math.min(old.length, now.length)
            var start = 0
            while (start < max && old[start] == now[start]) ++start
            var endOld = old.length
            var endNow = now.length
            while (endOld > start && endNow > start && old[endOld - 1] == now[endNow - 1]) {
                --endOld
                --endNow
            }
            while (start > 0 && Character.isDigit(now[start - 1]) && (start < 2 || now[start - 2] != '\u00a7')) --start
            val prefix = now.substring(0, start)
            val midOld = old.substring(start, endOld)
            val midNow = now.substring(start, endNow)
            val suffix = now.substring(endNow)
            val wOld = width(st, old)
            val wNow = width(st, now)
            val tw = wOld + (wNow - wOld) * e
            val x = if (st.align == 1) left + (right - left - tw) / 2.0f else if (st.align == 2) right - tw else left
            val codes = formattingAt(prefix)
            val pw = width(st, prefix)
            text(st, prefix, x, y, color)
            val lift = lineH * 0.55f
            text(st, codes + midOld, x + pw, y - lift * e, ColorUtil.mulAlpha(color, 1.0f - e))
            text(st, codes + midNow, x + pw, y + lift * (1.0f - e), ColorUtil.mulAlpha(color, e))
            val sOld = width(st, prefix + midOld)
            val sNow = width(st, prefix + midNow)
            text(st, formattingAt(prefix + midNow) + suffix, x + sOld + (sNow - sOld) * e, y, color)
        }

        private fun formattingAt(s: String): String {
            var lastColor = -1
            val styles = StringBuilder()
            var i = 0
            while (i < s.length - 1) {
                if (s[i] != '\u00a7') {
                    ++i
                    continue
                }
                val c = Character.toLowerCase(s[i + 1])
                if (c in '0'..'9' || c in 'a'..'f' || c == 'r') {
                    lastColor = i
                    styles.setLength(0)
                } else if ("klmno".indexOf(c) >= 0) {
                    styles.append('\u00a7').append(c)
                }
                i += 2
            }
            return (if (lastColor >= 0) s.substring(lastColor, lastColor + 2) else "") + styles
        }

        private fun formatting(s: String): String {
            val sb = StringBuilder()
            var i = 0
            while (i < s.length - 1) {
                if (s[i] == '\u00a7') {
                    sb.append(s[i + 1])
                    ++i
                }
                ++i
            }
            return sb.toString()
        }

        private fun drawScore(st: Style, l: Line, right: Float, y: Float, lineH: Float, color: Int) {
            val now = l.score
            val old = l.oldScore
            if (old == null || l.roll >= 1.0f) {
                text(st, "\u00a7r" + now, right - width(st, now), y, color)
                return
            }
            val e = Easing.outCubic(l.roll)
            val lift = lineH * 0.55f
            if (old.length != now.length) {
                text(st, old, right - width(st, old), y - lift * e, ColorUtil.mulAlpha(color, 1.0f - e))
                text(st, now, right - width(st, now), y + lift * (1.0f - e), ColorUtil.mulAlpha(color, e))
                return
            }
            var x = right
            for (i in now.length - 1 downTo 0) {
                val cNow = now.substring(i, i + 1)
                val cOld = old.substring(i, i + 1)
                val cw = width(st, cNow)
                x -= cw
                if (cNow == cOld) {
                    text(st, cNow, x, y, color)
                    continue
                }
                text(st, cOld, x + (cw - width(st, cOld)) / 2.0f, y - lift * e, ColorUtil.mulAlpha(color, 1.0f - e))
                text(st, cNow, x, y + lift * (1.0f - e), ColorUtil.mulAlpha(color, e))
            }
        }
    }
}
