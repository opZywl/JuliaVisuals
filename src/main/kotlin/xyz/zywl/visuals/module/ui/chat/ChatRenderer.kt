/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.ui.chat

import java.util.Calendar
import java.util.IdentityHashMap
import java.util.Locale
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.ChatLine
import net.minecraft.client.gui.FontRenderer
import net.minecraft.client.renderer.GlStateManager
import net.minecraft.util.EnumChatFormatting
import net.minecraft.util.IChatComponent
import xyz.zywl.visuals.gui.Ui
import xyz.zywl.visuals.hud.HudFont
import xyz.zywl.visuals.hud.HudLook
import xyz.zywl.visuals.hud.HudPanel
import xyz.zywl.visuals.module.ui.nametag.NametagElement
import xyz.zywl.visuals.module.watermark.Spring
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing

internal class ChatRenderer {
    private val messages = ArrayList<Message>()
    private val next = ArrayList<Message>()
    private val known = IdentityHashMap<ChatLine, Message>()
    private var seenSize = -1
    private var seenHead: ChatLine? = null
    private var seenTail: ChatLine? = null
    private var seenStack = false
    private var seenMentions = false
    private var seenName = ""
    private var initial = true
    private val arrivals = LongArray(6)
    private var arrivalAt = 0
    private var layoutVersion = 0
    private var layoutWidth = -1.0f
    private var layoutPx = -1.0f
    private var layoutMod = false
    private var layoutStamps = false
    private var layoutColors = true
    private var layoutTwelve = false
    private var stampW = 0.0f
    private var scrollTarget = 0.0f
    private val scroll = Spring()
    private var unseen = 0
    private var pillShown = 0.0f
    private var openT = 0.0f
    private var wasOpen = false
    @JvmField var lineH = 9.0f
    @JvmField var contentH = 0.0f
    @JvmField var viewOpen = 0.0f
    @JvmField var viewClosed = 0.0f
    @JvmField var textX = 0.0f
    @JvmField var textW = 0.0f
    @JvmField var panelX = 0.0f
    @JvmField var panelY = 0.0f
    @JvmField var panelW = 0.0f
    @JvmField var panelH = 0.0f
    @JvmField var panelA = 0.0f
    @JvmField var barX = 0.0f
    @JvmField var barY = 0.0f
    @JvmField var barW = 0.0f
    @JvmField var barH = 0.0f
    @JvmField var trackY = 0.0f
    @JvmField var trackH = 0.0f
    @JvmField var barShown = false
    @JvmField var pillX = 0.0f
    @JvmField var pillY = 0.0f
    @JvmField var pillW = 0.0f
    @JvmField var pillH = 0.0f
    private var hitCount = 0
    private var hitTop = FloatArray(48)
    private var hitX = FloatArray(48)
    private var hitLine = arrayOfNulls<ChatWrap.Line>(48)
    private var drawCount = 0
    private var drawMsg = arrayOfNulls<Message>(48)
    private var drawIndex = IntArray(48)
    private var drawTop = FloatArray(48)
    private var drawVis = FloatArray(48)
    private var snapPositions = false
    private var keep: List<Message>? = null
    private var moving = false
    private var barHover = false
    private var barDrag = false
    private var barShownT = 0.0f

    fun sync(source: List<ChatLine>, st: Style, ticks: Int, nowMs: Long, clockMs: Long) {
        val n = source.size
        val head = if (n > 0) source[0] else null
        val tail = if (n > 0) source[n - 1] else null
        val name = st.myName.orEmpty()
        if (n == seenSize && head === seenHead && tail === seenTail && st.stack == seenStack &&
            st.mentions == seenMentions && name == seenName
        ) return

        val rebuild = st.stack != seenStack || st.mentions != seenMentions || name != seenName
        seenSize = n
        seenHead = head
        seenTail = tail
        seenStack = st.stack
        seenMentions = st.mentions
        seenName = name
        if (rebuild) {
            messages.clear()
            initial = true
        }
        known.clear()
        val oldNewest = messages.firstOrNull()
        for (m in messages) {
            m.seen = false
            for (l in m.sources) known[l] = m
        }
        next.clear()
        var fresh: ArrayList<Message>? = null
        var prev: Message? = null
        var addedLive = 0
        for (i in n - 1 downTo 0) {
            val l = source[i]
            val existing = known[l]
            if (existing != null && existing === prev) {
                existing.sources.add(l)
                continue
            }
            if (existing != null && !existing.seen) {
                existing.seen = true
                existing.sources.clear()
                existing.sources.add(l)
                next.add(existing)
                prev = existing
                continue
            }
            if (st.stack && prev != null && prev.id == 0 && l.getChatLineID() == 0 && prev.key() == l.chatComponent.formattedText) {
                prev.sources.add(l)
                prev.counter = Math.max(prev.counter, l.updatedCounter)
                prev.time = timeOf(l, ticks, nowMs)
                if (!initial) prev.pop = 0.0f
                continue
            }
            val m = Message(l)
            m.seen = true
            m.time = timeOf(l, ticks, nowMs)
            m.mention = st.mentions && mentions(m.component.unformattedText, name)
            if (!initial) {
                m.appear = 0.0f
                ++addedLive
                if (fresh == null) fresh = ArrayList(4)
                fresh.add(m)
            }
            next.add(m)
            prev = m
        }
        messages.clear()
        for (i in next.lastIndex downTo 0) {
            val m = next[i]
            m.count = m.sources.size
            messages.add(m)
        }
        next.clear()
        if (fresh != null) {
            val burst = noteArrivals(fresh.size, clockMs)
            for (m in fresh) {
                if (burst) m.appear = 1.0f
                if (m.id == 0 || oldNewest == null || oldNewest.id != m.id || oldNewest.seen ||
                    messages[0] !== m || oldNewest.lines == null
                ) continue
                m.oldLines = oldNewest.lines
                m.replace = 0.0f
                m.appear = 1.0f
                m.y.snap(oldNewest.y.value)
            }
            if (burst) snapPositions = true
            if (scrollTarget > 0.5f) {
                keep = fresh
                snapPositions = true
                unseen += addedLive
            }
        }
        initial = false
    }

    private fun noteArrivals(count: Int, nowMs: Long): Boolean {
        for (i in 0 until count) {
            arrivals[arrivalAt] = nowMs
            arrivalAt = (arrivalAt + 1) % arrivals.size
        }
        val oldest = arrivals[arrivalAt]
        return oldest != 0L && nowMs - oldest < 250L
    }

    fun clear() {
        messages.clear()
        seenSize = -1
        seenTail = null
        seenHead = null
        initial = true
        scrollTarget = 0.0f
        scroll.snap(0.0f)
        unseen = 0
        openT = 0.0f
    }

    fun scrollBy(lines: Int) {
        scrollTarget = Math.max(0.0f, scrollTarget + lines.toFloat() * lineH)
        clampScroll()
    }

    fun scrollToBottom() {
        scrollTarget = 0.0f
        unseen = 0
    }

    fun scrollToFraction(t: Float) {
        scrollTarget = Easing.clamp01(t) * Math.max(0.0f, contentH - viewOpen)
        scroll.snap(scrollTarget)
        if (scrollTarget < 0.5f) unseen = 0
    }

    private fun clampScroll() {
        val max = Math.max(0.0f, contentH - viewOpen)
        scrollTarget = Math.max(0.0f, Math.min(max, scrollTarget))
        if (scrollTarget < 0.5f) unseen = 0
    }

    fun scrollTarget(): Float = scrollTarget

    private fun layout(st: Style, f: Frame) {
        val pad = padX(st)
        val stamp = if (st.timestamps) width(st, "00:00") + 4.0f else 0.0f
        val full = Math.floor((f.chatWidth / f.scale).toDouble()).toFloat()
        val w = (if (pad > 0.0f) full + 4.0f - 2.0f * pad else full) - stamp
        if (Math.abs(w - layoutWidth) > 0.01f || st.modFont != layoutMod || st.modFont && Ui.px != layoutPx ||
            st.timestamps != layoutStamps || f.colors != layoutColors || st.twelveHour != layoutTwelve
        ) {
            layoutWidth = w
            layoutMod = st.modFont
            layoutPx = Ui.px
            layoutStamps = st.timestamps
            layoutColors = f.colors
            layoutTwelve = st.twelveHour
            ++layoutVersion
        }
        stampW = stamp
        textW = w
        val m = if (st.modFont) ChatWrap.MOD else ChatWrap.VANILLA
        for (msg in messages) {
            if (msg.layoutVersion != layoutVersion || msg.lines == null || msg.fittedCount != msg.count) {
                var lines = ChatWrap.wrap(msg.component, w, m, f.colors)
                if (msg.count > 1 && lines.last().width + counterWidth(st, msg.count) > w) {
                    lines = ChatWrap.wrap(msg.component, w - counterWidth(st, msg.count), m, f.colors)
                }
                msg.lines = lines
                msg.widest = 0.0f
                for (l in lines) msg.widest = Math.max(msg.widest, l.width)
                if (msg.count > 1) {
                    msg.widest = Math.max(msg.widest, lines.last().width + counterWidth(st, msg.count))
                }
                msg.layoutVersion = layoutVersion
                msg.fittedCount = msg.count
                msg.stamp = null
            }
            if (st.timestamps && msg.stamp == null) msg.stamp = stamp(msg.time, st.twelveHour)
        }
    }

    private fun counterWidth(st: Style, count: Int): Float = width(st, "×$count") + 7.0f

    private fun messageHeight(st: Style, m: Message): Float {
        val h = m.lines!!.size.toFloat() * lineH
        return if (st.background == BUBBLES) h + BUBBLE_PAD * 2.0f + BUBBLE_GAP else h
    }

    fun visible(): Boolean = panelA > 0.003f || drawCount > 0

    fun wantsClip(): Boolean {
        if (moving || openT > 0.0f && openT < 1.0f) return true
        for (m in messages) {
            if (m.appear < 1.0f || !m.y.isStarted()) return true
        }
        return false
    }

    fun draw(st: Style, f: Frame, look: HudLook, dt: Float, speed: Float, accent: Int, clip: Boolean) {
        lineH = 9.0f + st.spacing
        layout(st, f)
        val instant = speed <= 0.0f
        val omega = 26.0f * Math.max(0.3f, speed)
        val left = f.left / f.scale
        val pad = padX(st)
        textX = left + pad + stampW
        contentH = 0.0f
        for (message in messages) {
            message.height = messageHeight(st, message)
            contentH += message.height
        }
        viewOpen = Math.max(1, (f.heightOpen / lineH).toInt()).toFloat() * lineH
        viewClosed = Math.max(1, (f.heightClosed / lineH).toInt()).toFloat() * lineH
        if (!f.open && wasOpen) scrollToBottom()
        wasOpen = f.open
        val keeping = keep
        if (keeping != null) {
            var added = 0.0f
            for (message in keeping) {
                if (message.lines == null || !messages.contains(message)) continue
                added += message.height
                message.appear = 1.0f
            }
            scrollTarget += added
            scroll.snap(scroll.value + added)
            keep = null
        }
        clampScroll()
        if (instant || snapPositions) {
            scroll.snap(scrollTarget)
        } else {
            scroll.update(scrollTarget, omega * 0.8f, dt)
        }
        val sc = scroll.value
        openT = if (instant) {
            if (f.open) 1.0f else 0.0f
        } else {
            Easing.clamp01(openT + if (f.open) dt * speed / 0.18f else -dt * speed / 0.15f)
        }
        moving = !instant && !snapPositions && Math.abs(scroll.value - scrollTarget) > 0.01f
        var targetY = 0.0f
        for (m in messages) {
            if (!m.y.isStarted()) m.y.snap(if (m.appear < 1.0f) -m.height else targetY)
            if (instant || snapPositions) {
                m.y.snap(targetY)
            } else {
                m.y.update(targetY, omega, dt)
                if (m.y.value != targetY) moving = true
            }
            targetY += m.height
            m.appear = if (instant) 1.0f else Math.min(1.0f, m.appear + dt * speed / 0.2f)
            m.pop = if (instant) 1.0f else Math.min(1.0f, m.pop + dt * speed / 0.32f)
            m.replace = if (instant) 1.0f else Math.min(1.0f, m.replace + dt * speed / 0.24f)
            if (m.replace >= 1.0f) m.oldLines = null
        }
        snapPositions = false
        drawCount = 0
        hitCount = 0
        var visibleHeight = 0.0f
        val maxK = Math.max(1.0f, viewOpen / lineH - 1.0f)
        for (m in messages) {
            val msgBottom = -m.y.value + sc
            val topOfMsg = msgBottom - m.height
            if (topOfMsg > lineH * 2.0f) continue
            if (msgBottom < -Math.max(viewOpen, viewClosed) - lineH * 2.0f) break
            val age = f.ticks - m.counter.toFloat()
            val closedAge = if (age >= 200.0f) 0.0f else sq(Easing.clamp01((1.0f - age / 200.0f) * 10.0f))
            val inner = if (st.background == BUBBLES) msgBottom - BUBBLE_PAD else msgBottom
            val last = m.lines!!.lastIndex
            for (li in last downTo 0) {
                val bottomOfLine = inner - (last - li).toFloat() * lineH
                val top = bottomOfLine - lineH
                val openVis = edge(top, bottomOfLine, -viewOpen, 0.0f)
                val closedVis = closedAge * edge(top, bottomOfLine, -viewClosed, 0.0f)
                val row = Math.max(0.0f, Math.min(maxK, -bottomOfLine / lineH))
                val p = Easing.clamp01(openT * 1.6f - 0.6f * (row / maxK))
                val vis = closedVis + (openVis - closedVis) * Easing.smoothstep(0.0f, 1.0f, p)
                if (vis <= 0.003f) continue
                visibleHeight += lineH * vis
                add(m, li, top, vis)
            }
        }
        val onLight = st.themed && st.background != NONE && look.colors.light && look.background && st.bgOpacity > 0.5f
        val base = if (onLight || st.themed && st.background != NONE && look.background && st.bgOpacity > 0.5f) {
            look.colors.text or OPAQUE
        } else {
            -1
        }
        val bgAlpha = f.opacity * st.bgOpacity
        panelX = left
        panelW = if (pad > 0.0f) textW + stampW + pad * 2.0f else Math.ceil((f.chatWidth / f.scale).toDouble()).toFloat() + 4.0f
        val msgH = if (visibleHeight > 0.0f) visibleHeight + PANEL_PAD * 2.0f else 0.0f
        val row = f.row
        val inPanel = st.background == PANEL && st.themed
        panelH = msgH + if (inPanel) row else 0.0f
        panelY = if (msgH > 0.0f) 2.0f - msgH else 2.0f
        panelA = Math.min(1.0f, visibleHeight / lineH)
        if (inPanel && row > 0.0f) panelA = Math.max(panelA, f.rowIn)
        val r = Math.min(look.radius, 6.0f)
        if (inPanel && panelH > 0.5f) {
            HudPanel.background(panelX, panelY, panelW, panelH, r, look, panelA * bgAlpha)
            if (row > 0.5f && msgH > 0.0f) {
                val hair = Math.max(1.0f, Math.round(Ui.px * 0.5f).toFloat()) / Ui.px
                Ui.rect(panelX + 4.0f, 2.0f - hair / 2.0f, panelW - 8.0f, hair, ColorUtil.mulAlpha(look.colors.separator, f.rowIn * bgAlpha))
            }
        } else if (row > 0.5f && st.themed) {
            val rr = Math.min(Math.max(r, 3.0f), (row - 1.0f) / 2.0f)
            HudPanel.background(panelX, 3.0f, panelW, row - 1.0f, rr, look, f.rowIn * Math.max(0.6f, bgAlpha))
            HudPanel.foreground(panelX, 3.0f, panelW, row - 1.0f, rr, look, f.rowIn * Math.max(0.6f, bgAlpha))
        }
        if (clip) {
            val view = if (openT > 0.0f) viewOpen else viewClosed
            val below = if (st.background == BUBBLES) 4.0f else 2.0f
            val above = view + 2.0f + (if (st.background == BUBBLES) 5.0f else 1.0f)
            Ui.pushScissor(panelX - 6.0f, -above, panelW + 12.0f, above + below)
        }
        for (i in 0 until drawCount) {
            val m = drawMsg[i]!!
            val li = drawIndex[i]
            val vis = drawVis[i]
            val top = drawTop[i]
            val a = vis * Easing.outCubic(m.appear)
            if (st.background == PANEL && !st.themed) {
                Ui.rect(left, top, panelW, lineH, ColorUtil.mulAlpha(Int.MIN_VALUE, a * bgAlpha))
            } else if (st.background == BUBBLES && li == m.lines!!.lastIndex) {
                drawBubble(st, look, m, top, a * bgAlpha, left, r)
            }
            if (m.mention && li == m.lines!!.lastIndex) drawMention(st, m, top + lineH, a, left, accent)
        }
        HudFont.setOnLight(onLight)
        if (st.modFont) HudFont.beginBatch()
        var anyMoving = false
        for (i in 0 until drawCount) {
            val m = drawMsg[i]!!
            if (m.appear < 1.0f) {
                anyMoving = true
                continue
            }
            drawLine(st, m, drawIndex[i], drawTop[i], drawVis[i] * f.opacity, base, 0.0f)
        }
        if (st.modFont) HudFont.endBatch()
        if (anyMoving) {
            for (i in 0 until drawCount) {
                val m = drawMsg[i]!!
                if (m.appear >= 1.0f) continue
                val e = Easing.outCubic(m.appear)
                val s = 0.96f + 0.04f * e
                val ax = left
                val ay = drawTop[i] + lineH
                GlStateManager.pushMatrix()
                GlStateManager.translate(ax, ay, 0.0f)
                GlStateManager.scale(s, s, 1.0f)
                GlStateManager.translate(-ax, -ay, 0.0f)
                drawLine(st, m, drawIndex[i], drawTop[i], drawVis[i] * f.opacity * e, base, -(1.0f - e) * 10.0f)
                GlStateManager.popMatrix()
            }
        }
        for (i in 0 until drawCount) {
            val m = drawMsg[i]!!
            if (m.count > 1 && drawIndex[i] == m.lines!!.lastIndex) {
                drawCounter(st, m, drawTop[i], drawVis[i] * f.opacity, accent)
            }
        }
        HudFont.setOnLight(false)
        if (clip) Ui.popScissor()
        if (st.background == PANEL && st.themed && panelH > 0.5f) {
            HudPanel.foreground(panelX, panelY, panelW, panelH, r, look, panelA * bgAlpha)
        }
        drawScrollbar(st, look, accent, dt, speed)
        drawPill(st, f, accent, dt, speed)
        if (f.open) {
            for (i in 0 until drawCount) {
                val m = drawMsg[i]!!
                if (drawVis[i] * Easing.outCubic(m.appear) < 0.5f || drawTop[i] < -viewOpen - 0.5f || drawTop[i] + lineH > 0.5f) continue
                if (hitCount == hitLine.size) {
                    hitTop = hitTop.copyOf(hitCount * 2)
                    hitX = hitX.copyOf(hitCount * 2)
                    hitLine = hitLine.copyOf(hitCount * 2)
                }
                hitTop[hitCount] = drawTop[i]
                hitX[hitCount] = textX
                hitLine[hitCount] = m.lines!![drawIndex[i]]
                ++hitCount
            }
        }
    }

    private fun edge(top: Float, bottom: Float, viewTop: Float, viewBottom: Float): Float {
        val out = Math.max(viewTop - top, bottom - viewBottom)
        return if (out <= 0.0f) 1.0f else Easing.clamp01(1.0f - out / lineH)
    }

    private fun add(m: Message, li: Int, top: Float, vis: Float) {
        if (drawCount == drawMsg.size) {
            val c = drawCount * 2
            drawMsg = drawMsg.copyOf(c)
            drawIndex = drawIndex.copyOf(c)
            drawTop = drawTop.copyOf(c)
            drawVis = drawVis.copyOf(c)
        }
        drawMsg[drawCount] = m
        drawIndex[drawCount] = li
        drawTop[drawCount] = top
        drawVis[drawCount] = vis
        ++drawCount
    }

    private fun drawLine(st: Style, m: Message, li: Int, top: Float, alpha: Float, base: Int, slide: Float) {
        if (alpha <= 0.02f) return
        val ty = top + (lineH - 9.0f) / 2.0f + 1.0f
        val stamp = m.stamp
        if (st.timestamps && li == 0 && stamp != null) {
            text(st, stamp, textX - stampW + slide, ty, ColorUtil.mulAlpha(base, alpha * 0.5f))
        }
        val e = Easing.outCubic(m.replace)
        val old = m.oldLines
        val lines = m.lines!!
        if (old != null && m.replace < 1.0f) {
            val oi = li - (lines.size - old.size)
            if (oi in old.indices) {
                text(st, old[oi].text, textX + slide, ty, ColorUtil.mulAlpha(base, alpha * (1.0f - e)), st.names)
            }
            text(st, lines[li].text, textX + slide, ty, ColorUtil.mulAlpha(base, alpha * e), st.names)
            return
        }
        text(st, lines[li].text, textX + slide, ty, ColorUtil.mulAlpha(base, alpha), st.names)
    }

    private fun drawBubble(st: Style, look: HudLook, m: Message, lastLineTop: Float, alpha: Float, left: Float, r: Float) {
        if (alpha <= 0.003f) return
        val bw = m.widest + stampW + padX(st) * 2.0f
        val bh = m.lines!!.size.toFloat() * lineH + BUBBLE_PAD * 2.0f
        val bottom = lastLineTop + lineH + BUBBLE_PAD
        val top = bottom - bh
        val slide = -(1.0f - Easing.outCubic(m.appear)) * 10.0f
        val br = Math.min(bh / 2.0f, Math.max(r, 3.0f))
        if (st.themed) {
            HudPanel.background(left + slide, top, bw, bh, br, look, alpha)
            HudPanel.foreground(left + slide, top, bw, bh, br, look, alpha)
        } else {
            Ui.roundRect(left + slide, top, bw, bh, br, ColorUtil.mulAlpha(Int.MIN_VALUE, alpha))
        }
    }

    private fun drawMention(st: Style, m: Message, bottom: Float, alpha: Float, left: Float, accent: Int) {
        val h = m.lines!!.size.toFloat() * lineH
        val top = bottom - h
        val w = if (st.background == BUBBLES) m.widest + stampW + padX(st) * 2.0f else panelW
        val x = if (st.background == BUBBLES) left - (1.0f - Easing.outCubic(m.appear)) * 10.0f else left
        Ui.rect(x, top, w, h, ColorUtil.mulAlpha(accent or OPAQUE, 0.16f * alpha))
        val bar = Math.max(1.0f, Math.round(1.5f * Ui.px).toFloat()) / Ui.px
        Ui.roundRect(x, top + 0.5f, bar, h - 1.0f, bar / 2.0f, ColorUtil.mulAlpha(accent or OPAQUE, 0.95f * alpha))
    }

    private fun drawCounter(st: Style, m: Message, lastTop: Float, alpha: Float, accent: Int) {
        val last = m.lines!!.last()
        val label = "×${m.count}"
        val tw = width(st, label)
        val h = 8.0f
        val w = tw + 5.0f
        val x = textX + last.width + 2.0f
        val y = lastTop + (lineH - h) / 2.0f + 0.5f
        val p = Easing.outBack(m.pop, 2.2f)
        val s = if (m.pop >= 1.0f) 1.0f else 1.0f + 0.45f * (1.0f - p)
        GlStateManager.pushMatrix()
        GlStateManager.translate(x + w / 2.0f, y + h / 2.0f, 0.0f)
        GlStateManager.scale(s, s, 1.0f)
        GlStateManager.translate(-(x + w / 2.0f), -(y + h / 2.0f), 0.0f)
        Ui.roundRect(x, y, w, h, h / 2.0f, ColorUtil.mulAlpha(accent or OPAQUE, 0.28f * alpha))
        text(st, "§r$label", x + 2.5f, y - 0.5f, ColorUtil.mulAlpha(ColorUtil.lerp(accent or OPAQUE, -1, 0.55f), alpha))
        GlStateManager.popMatrix()
    }

    private fun drawScrollbar(st: Style, look: HudLook, accent: Int, dt: Float, speed: Float) {
        val max = contentH - viewOpen
        val want = openT > 0.01f && max > 0.5f
        barShownT = if (speed <= 0.0f) {
            if (want) 1.0f else 0.0f
        } else {
            Easing.approach(barShownT, if (want) 1.0f else 0.0f, 14.0f * speed, dt)
        }
        barShown = barShownT > 0.02f && max > 0.5f
        if (!barShown) return
        val a = barShownT * openT
        val thumbH = Math.max(8.0f, viewOpen * viewOpen / contentH)
        val t = Easing.clamp01(scroll.value / max)
        trackY = -viewOpen
        trackH = viewOpen
        barH = thumbH
        barY = -thumbH - (viewOpen - thumbH) * t
        if (st.themedScrollbar && st.themed) {
            val w = if (barHover || barDrag) 3.0f else 2.0f
            barW = 3.0f
            barX = panelX + panelW - 4.0f
            val text = look.colors.text or OPAQUE
            Ui.roundRect(barX + (3.0f - w) / 2.0f, trackY, w, trackH, w / 2.0f, ColorUtil.mulAlpha(text, 0.07f * a))
            val c = if (barHover || barDrag) ColorUtil.lerp(text, accent or OPAQUE, 0.6f) else text
            Ui.roundRect(
                barX + (3.0f - w) / 2.0f, barY, w, barH, w / 2.0f,
                ColorUtil.mulAlpha(c, (if (barHover || barDrag) 0.85f else 0.45f) * a)
            )
        } else {
            barX = panelX - 3.0f
            barW = 2.0f
            val strength = if (scroll.value > 0.5f) 170 else 96
            val color = if (unseen > 0) 0xCC3333 else 0x3333AA
            Ui.rect(barX, barY, 2.0f, barH, ColorUtil.mulAlpha((strength shl 24) or color, a))
            Ui.rect(barX + 1.0f, barY, 1.0f, barH, ColorUtil.mulAlpha((strength shl 24) or 0xCCCCCC, a))
        }
    }

    private fun drawPill(st: Style, f: Frame, accent: Int, dt: Float, speed: Float) {
        val want = st.newPill && f.open && unseen > 0 && scrollTarget > 0.5f
        pillShown = if (speed <= 0.0f) {
            if (want) 1.0f else 0.0f
        } else {
            Easing.approach(pillShown, if (want) 1.0f else 0.0f, 16.0f * speed, dt)
        }
        if (pillShown <= 0.02f) {
            pillW = 0.0f
            return
        }
        val label = if (unseen == 1) "1 new message" else "$unseen new messages"
        val tw = width(st, label)
        pillH = 10.0f
        pillW = tw + 16.0f
        pillX = panelX + (panelW - pillW) / 2.0f
        val e = Easing.outCubic(pillShown)
        pillY = -pillH - 3.0f + (1.0f - e) * 4.0f
        Ui.shadow(pillX, pillY + 1.0f, pillW, pillH, pillH / 2.0f, 4.0f, ColorUtil.mulAlpha(0x66000000, e))
        Ui.roundRect(pillX, pillY, pillW, pillH, pillH / 2.0f, ColorUtil.mulAlpha(accent or OPAQUE, 0.92f * e))
        val ax = pillX + 6.5f
        val ay = pillY + pillH / 2.0f
        val lw = Math.max(1.0f, Math.round(0.9f * Ui.px).toFloat()) / Ui.px
        Ui.line(ax, ay - 2.4f, ax, ay + 2.0f, lw, true, ColorUtil.mulAlpha(-1, e))
        Ui.line(ax - 1.9f, ay + 0.3f, ax, ay + 2.2f, lw, true, ColorUtil.mulAlpha(-1, e))
        Ui.line(ax + 1.9f, ay + 0.3f, ax, ay + 2.2f, lw, true, ColorUtil.mulAlpha(-1, e))
        text(st, "§r$label", pillX + 11.0f, pillY + 1.0f, ColorUtil.mulAlpha(-1, e))
    }

    fun partAt(x: Float, y: Float): IChatComponent? {
        if (overPill(x, y)) return null
        for (i in 0 until hitCount) {
            if (y >= hitTop[i] && y < hitTop[i] + lineH) {
                val lx = x - hitX[i]
                return if (lx < 0.0f) null else hitLine[i]!!.partAt(lx)
            }
        }
        return null
    }

    fun findForTest(clickValue: String): FloatArray? {
        for (i in 0 until hitCount) {
            val l = hitLine[i]!!
            for (p in l.parts.indices) {
                val c = l.parts[p].chatStyle.chatClickEvent ?: continue
                if (clickValue != c.value) continue
                return floatArrayOf(hitX[i] + (l.x0[p] + l.x1[p]) / 2.0f, hitTop[i] + lineH / 2.0f)
            }
        }
        return null
    }

    fun overPill(x: Float, y: Float): Boolean =
        pillW > 0.0f && pillShown > 0.5f && x >= pillX && x < pillX + pillW && y >= pillY && y < pillY + pillH

    fun overBar(x: Float, y: Float): Int {
        if (!(barShown && barX - 2.0f <= x && x < barX + barW + 2.0f)) return 0
        if (y >= barY && y < barY + barH) return 1
        return if (y >= trackY && y < trackY + trackH) 2 else 0
    }

    fun barState(hover: Boolean, drag: Boolean) {
        barHover = hover
        barDrag = drag
    }

    fun fractionForThumbTop(thumbTop: Float): Float {
        val room = viewOpen - barH
        if (room <= 0.0f) return 0.0f
        return Easing.clamp01((-barH - thumbTop) / room)
    }

    fun openAmount(): Float = openT

    fun messageCount(): Int = messages.size

    fun unseen(): Int = unseen

    fun scrollValue(): Float = scroll.value

    fun describeForTest(): String {
        var stacked = 0
        var maxCount = 0
        var mentions = 0
        var lines = 0
        for (m in messages) {
            if (m.count > 1) {
                ++stacked
                maxCount = Math.max(maxCount, m.count)
            }
            if (m.mention) ++mentions
            lines += m.lines?.size ?: 0
        }
        return "${messages.size} messages in $lines lines, $stacked stacked (most ×$maxCount), $mentions mentions, $drawCount lines drawn, " +
            "$hitCount clickable, scroll ${String.format("%.1f/%.1f", scroll.value, scrollTarget)}, unseen $unseen, open ${String.format("%.2f", openT)}"
    }

    class Style {
        @JvmField var themed = true
        @JvmField var modFont = true
        @JvmField var shadow = true
        @JvmField var themedScrollbar = true
        @JvmField var background = PANEL
        @JvmField var spacing = 1.0f
        @JvmField var bgOpacity = 1.0f
        @JvmField var timestamps = false
        @JvmField var twelveHour = false
        @JvmField var stack = false
        @JvmField var mentions = false
        @JvmField var newPill = false
        @JvmField var myName: String? = ""
        @JvmField var names: NametagElement? = null
    }

    class Frame {
        @JvmField var left = 2.0f
        @JvmField var bottom = 0.0f
        @JvmField var scale = 1.0f
        @JvmField var chatWidth = 320.0f
        @JvmField var heightOpen = 180.0f
        @JvmField var heightClosed = 90.0f
        @JvmField var open = false
        @JvmField var ticks = 0.0f
        @JvmField var opacity = 1.0f
        @JvmField var colors = true
        @JvmField var row = 0.0f
        @JvmField var rowFull = 0.0f
        @JvmField var rowIn = 0.0f
    }

    private class Message(source: ChatLine) {
        val sources = ArrayList<ChatLine>(2).apply { add(source) }
        val component: IChatComponent = source.chatComponent
        val id = source.getChatLineID()
        var counter = source.updatedCounter
        var time = 0L
        private var key: String? = null
        var count = 1
        var mention = false
        var stamp: String? = null
        var lines: List<ChatWrap.Line>? = null
        var layoutVersion = -1
        var fittedCount = 0
        var height = 0.0f
        var widest = 0.0f
        val y = Spring()
        var appear = 1.0f
        var pop = 1.0f
        var oldLines: List<ChatWrap.Line>? = null
        var replace = 1.0f
        var seen = false

        fun key(): String {
            val previous = key
            if (previous != null) return previous
            return component.formattedText.also { key = it }
        }
    }

    companion object {
        const val PANEL = 0
        const val BUBBLES = 1
        const val NONE = 2
        private const val BUBBLE_PAD = 1.5f
        private const val BUBBLE_GAP = 2.0f
        private const val PANEL_PAD = 2.0f
        private const val OPAQUE = -0x1000000

        @JvmStatic
        fun mentions(text: String?, name: String?): Boolean {
            if (name == null || name.length < 2) return false
            val plain = EnumChatFormatting.getTextWithoutFormattingCodes(text)
            val lower = plain.lowercase(Locale.ROOT)
            val n = name.lowercase(Locale.ROOT)
            var at = lower.indexOf(n)
            while (at >= 0) {
                val end = at + n.length
                val wordStart = at == 0 || !isNameChar(lower[at - 1])
                val wordEnd = end >= lower.length || !isNameChar(lower[end])
                if (wordStart && wordEnd) {
                    val after = if (end < lower.length) lower[end] else ' '
                    if (after != '>' && after != ':' && after != '»') return true
                }
                at = lower.indexOf(n, at + 1)
            }
            return false
        }

        @JvmStatic
        fun openBox(st: Style, f: Frame): FloatArray {
            val lineH = 9.0f + st.spacing
            val view = Math.max(1, (f.heightOpen / lineH).toInt()).toFloat() * lineH
            val w = if (padX(st) > 0.0f) Math.floor((f.chatWidth / f.scale).toDouble()).toFloat() + 4.0f
            else Math.ceil((f.chatWidth / f.scale).toDouble()).toFloat() + 4.0f
            return floatArrayOf(w, view + 2.0f, 2.0f + f.rowFull)
        }

        @JvmStatic
        fun rowTop(): Float = 2.0f

        @JvmStatic
        fun boxExtra(f: Frame): Float = 4.0f + f.rowFull

        private fun timeOf(l: ChatLine, ticks: Int, nowMs: Long): Long =
            nowMs - Math.max(0, ticks - l.updatedCounter).toLong() * 50L

        private fun isNameChar(c: Char): Boolean = Character.isLetterOrDigit(c) || c == '_'

        private fun font(): FontRenderer = Minecraft.getMinecraft().fontRendererObj

        private fun width(st: Style, s: String): Float = if (st.modFont) HudFont.width(s) else font().getStringWidth(s).toFloat()

        private fun stamp(time: Long, twelve: Boolean): String {
            val c = Calendar.getInstance()
            c.timeInMillis = time
            var h = c.get(Calendar.HOUR_OF_DAY)
            val min = c.get(Calendar.MINUTE)
            if (twelve) h = if (h % 12 == 0) 12 else h % 12
            return (if (twelve) h.toString() else (if (h < 10) "0" else "") + h) + ":" + (if (min < 10) "0" else "") + min
        }

        private fun padX(st: Style): Float = if (st.background != NONE && (st.themed || st.background == BUBBLES)) 3.0f else 0.0f

        private fun sq(v: Float): Float = v * v

        private fun text(st: Style, s: String, x: Float, y: Float, color: Int, names: NametagElement? = null) {
            if ((color ushr 24) < 6) return
            val shadow = st.shadow || st.background == NONE
            if (names != null) {
                NametagElement.drawLine(names, st.modFont, s, x, y, color, shadow)
                if (!st.modFont) restoreTextState()
                return
            }
            if (st.modFont) {
                HudFont.draw(s, x, y, color, shadow)
            } else {
                font().drawString(s, x, y, color, shadow)
                restoreTextState()
            }
        }

        private fun restoreTextState() {
            GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f)
            GlStateManager.enableBlend()
            GlStateManager.tryBlendFuncSeparate(770, 771, 1, 771)
        }
    }
}
