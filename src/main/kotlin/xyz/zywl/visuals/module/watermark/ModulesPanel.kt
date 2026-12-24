/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.watermark

import xyz.zywl.visuals.core.ClientClock
import xyz.zywl.visuals.gui.Ui
import xyz.zywl.visuals.gui.UiProbe
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing

internal class ModulesPanel(private val wm: WaterMarkModule) {
    private val items = ArrayList<IslandItem>()
    private val details = ArrayList<String>()
    private val setup = ArrayList<Boolean>()
    private val rowAnim = ArrayList<FloatArray>()
    private var detailsAt = 0L
    private var columns = 1
    private var perColumn = 1
    private var colW = 0.0f
    private var nameW = 0.0f
    private var detailW = 0.0f
    private var rowH = 0.0f
    private var rowGap = 0.0f
    private var colGap = 0.0f
    private var headerH = 0.0f
    private var footerH = 0.0f
    private var width = 0.0f
    private var height = 0.0f
    private var laidFor = -1.0f
    private var laidColumns = -1
    private var laidCount = -1
    private var scroll = 0.0f
    private var scrollTarget = 0.0f
    private var scrollMax = 0.0f
    private var undo: BooleanArray? = null
    private var undoUntil = 0L
    private var px = 0.0f
    private var py = 0.0f
    private var pw = 0.0f
    private var ph = 0.0f
    private var allOnX = -1.0f
    private var allOnW = 0.0f
    private var allOffX = -1.0f
    private var allOffW = 0.0f
    private var undoX = -1.0f
    private var undoW = 0.0f
    private var backW = 0.0f
    private var linkX = 0.0f
    private var linkW = 0.0f

    private fun collect() {
        items.clear()
        items.addAll(wm.middleItems())
        while (rowAnim.size < items.size) rowAnim.add(floatArrayOf(-1.0f, 0.0f))
    }

    @JvmName("reset")
    internal fun reset() {
        scroll = 0.0f
        scrollTarget = 0.0f
        laidFor = -1.0f
        detailsAt = 0L
        undo = null
        undoUntil = 0L
        for (a in rowAnim) a[0] = -1.0f
    }

    private fun refreshDetails() {
        val now = System.currentTimeMillis()
        if (now - detailsAt < REFRESH_MS && details.size == items.size) return
        detailsAt = now
        details.clear()
        setup.clear()
        val live = wm.panelLiveValues.get()
        for (item in items) {
            val needs = item.panelSetup()
            if (needs != null) {
                details.add(needs)
                setup.add(true)
                continue
            }
            val value = if (live && wm.isShown(item)) item.panelValue() else null
            details.add(if (value != null && value.isNotEmpty()) value else item.panelDescription())
            setup.add(false)
        }
    }

    private fun columnsFor(s: IslandStyle, sw: Float, n: Int): Int {
        val mode = wm.panelColumns.get()
        if (mode != WaterMarkModule.PanelColumns.AUTO) return Math.max(1, Math.min(n, mode.count))
        val room = sw * 0.7f
        val one = colWidth(s, 1.0f)
        val scale = wm.scale.getFloat()
        if (sw >= 2300.0f && 3.0f * one + 2.0f * s.pad * 1.6f + 2.0f * s.pad <= room) return Math.min(3, n)
        if (scale >= 1.6f || sw < 900.0f || 2.0f * one + s.pad * 1.6f + 2.0f * s.pad > room) return 1
        return Math.min(2, n)
    }

    private fun colWidth(s: IslandStyle, detailShare: Float): Float =
        s.icon + s.gap + nameW + s.gap * 2.0f + detailW * detailShare + s.gap * 2.0f + switchW(s)

    @JvmName("measure")
    @Suppress("UNUSED_PARAMETER") // The existing Java contract includes the screen height.
    internal fun measure(d: IslandDraw, s: IslandStyle, sw: Float, sh: Float, minW: Float, maxH: Float): FloatArray {
        collect()
        refreshDetails()
        val n = items.size
        val px = d.pixels(s.small).toFloat()
        if (laidFor != px || laidColumns != wm.panelColumns.get().ordinal || laidCount != n) {
            laidFor = px
            laidColumns = wm.panelColumns.get().ordinal
            laidCount = n
            nameW = 0.0f
            detailW = 0.0f
            for (i in items.indices) {
                val item = items[i]
                nameW = Math.max(nameW, d.width(true, s.small, item.name))
                detailW = Math.max(detailW, d.width(false, s.small, details[i]))
                detailW = Math.max(detailW, d.width(false, s.small, item.panelDescription()))
            }
            detailW = Math.min(Math.max(detailW, d.width(false, s.small, "000 ms  ")), s.font * 11.0f)
            rowH = Math.round(s.height * 0.9f).toFloat()
            rowGap = Math.max(1.0f, s.gap * 0.4f)
            colGap = s.pad * 1.6f
            headerH = s.height
            footerH = Math.round(s.height * 0.85f).toFloat()
            columns = columnsFor(s, sw, n)
            perColumn = Math.max(1, (n + columns - 1) / columns)
        }
        val pad = s.pad
        val most = sw * 0.7f
        colW = colWidth(s, 1.0f)
        var want = pad + columns * colW + (columns - 1) * colGap + pad
        if (want > most) {
            val over = want - most
            val cut = Math.min(over / columns, detailW * 0.7f)
            colW -= cut
            want = pad + columns * colW + (columns - 1) * colGap + pad
        }
        width = Math.max(minW, Math.min(want, Math.max(minW, most)))
        if (width > want) colW += (width - want) / columns
        val contentH = perColumn * rowH + Math.max(0, perColumn - 1) * rowGap
        val full = headerH + s.gap + contentH + s.gap + footerH
        height = Math.min(full, Math.max(headerH + footerH + rowH, maxH))
        scrollMax = Math.max(0.0f, full - height)
        scrollTarget = Math.max(0.0f, Math.min(scrollMax, scrollTarget))
        scroll = Math.max(0.0f, Math.min(scrollMax, scroll))
        return floatArrayOf(width, height)
    }

    @JvmName("scroll")
    internal fun scroll(): Float = scroll

    @JvmName("draw")
    internal fun draw(
        d: IslandDraw, s: IslandStyle, x: Float, y: Float, w: Float, h: Float,
        headerA: Float, rowsT: Float, rowsA: Float, hover: IslandItem.Hit, dt: Float
    ) {
        collect()
        refreshDetails()
        px = x
        py = y
        pw = w
        ph = h
        val base = d.getAlpha()
        val cy = y + headerH / 2.0f
        scroll += (scrollTarget - scroll) * Math.min(1.0f, dt * 18.0f)
        if (Math.abs(scrollTarget - scroll) < 0.05f) scroll = scrollTarget
        d.setAlpha(base * headerA)
        val ch = s.height * 0.72f
        val lx = x + s.pad * 0.6f
        backW = s.gap * 1.2f + s.icon * 0.95f + s.gap * 1.2f
        control(d, lx, cy - ch / 2.0f, backW, ch, "panel \u2039")
        d.roundRect(lx, cy - ch / 2.0f, backW, ch, ch / 2.0f, ColorUtil.withAlpha(s.text, if (s.light) 0.08f else 0.1f))
        val ic = s.icon * 0.95f
        d.icon(IslandIcons.Icon.BACK, lx + (backW - ic) / 2.0f, cy - ic / 2.0f, ic, s.text)
        var tx = lx + backW + s.pad * 0.8f
        d.textMiddle(true, s.small, "Modules", tx, cy, s.text)
        tx += d.width(true, s.small, "Modules")
        val on = items.count { wm.isShown(it) }
        val count = " \u00b7 $on of ${items.size} on"
        d.textMiddle(false, s.small, count, tx, cy, s.muted)
        val rx = x + w - s.pad * 0.6f
        if (undo != null && ClientClock.millis() < undoUntil) {
            undoW = chipW(d, s, "Undo")
            undoX = rx - undoW
            chip(d, s, "Undo", undoX, cy, undoW, true)
            allOffX = -1.0f
            allOnX = -1.0f
        } else {
            undo = null
            undoX = -1.0f
            allOffW = chipW(d, s, "All off")
            allOffX = rx - allOffW
            allOnW = chipW(d, s, "All on")
            allOnX = allOffX - s.gap - allOnW
            chip(d, s, "All on", allOnX, cy, allOnW, false)
            chip(d, s, "All off", allOffX, cy, allOffW, false)
        }
        val lineY = y + headerH
        d.rect(x + s.pad, lineY, w - s.pad * 2.0f, 1.0f / d.pixelsPerUnit(), ColorUtil.mulAlpha(s.separator, headerA))
        val top = lineY + s.gap
        val bottom = y + h - footerH
        val rowsTop = top - scroll
        d.flush()
        Ui.pushScissor(d.X(x), d.Y(top), d.L(w), Math.max(0.0f, d.L(bottom - top)))
        try {
            for (i in items.indices) {
                val col = i / perColumn
                val row = i % perColumn
                val rx0 = x + s.pad + col * (colW + colGap)
                val ry = rowsTop + row * (rowH + rowGap)
                if (ry + rowH < top - 1.0f || ry > bottom + 1.0f) continue
                val t = if (rowsT < 0.0f) 1.0f else Easing.clamp01((rowsT - row * 0.02f - col * 0.008f) / 0.12f)
                val ease = Easing.outCubic(t)
                val a = rowsA * ease
                if (a <= 0.003f) continue
                d.setAlpha(base * a)
                drawRow(d, s, i, rx0, ry + (1.0f - ease) * 4.0f, colW, hover, dt)
            }
            d.flush()
        } finally {
            Ui.popScissor()
        }
        if (scrollMax > 0.5f) {
            val trackH = bottom - top - 4.0f
            val content = trackH + scrollMax
            val barH = Math.max(12.0f, trackH * trackH / content)
            val by = top + 2.0f + (trackH - barH) * (scroll / scrollMax)
            d.setAlpha(base * rowsA)
            d.roundRect(x + w - s.pad * 0.45f - 2.0f, by, 2.5f, barH, 1.25f, ColorUtil.withAlpha(s.text, 0.35f))
        }
        d.setAlpha(base * headerA)
        val link = "Customize in the mod menu \u203a"
        linkW = d.width(false, s.small, link)
        linkX = x + w - s.pad - linkW
        val fy = y + h - footerH / 2.0f
        val overLink = hover.action == ACT_CUSTOMIZE
        control(d, linkX - 3.0f, fy - footerH / 2.0f + 2.0f, linkW + 6.0f, footerH - 4.0f, "panel link")
        d.textMiddle(false, s.small, link, linkX, fy, if (overLink) s.text else s.muted)
        d.setAlpha(base)
    }

    private fun chipW(d: IslandDraw, s: IslandStyle, label: String): Float =
        s.gap * 1.6f + d.width(false, s.small, label) + s.gap * 1.6f

    private fun chip(d: IslandDraw, s: IslandStyle, label: String, x: Float, cy: Float, w: Float, accent: Boolean) {
        val ch = s.height * 0.72f
        val fill = if (accent) ColorUtil.withAlpha(s.accentAt(x + w / 2.0f), if (s.light) 0.16f else 0.22f)
            else ColorUtil.withAlpha(s.text, if (s.light) 0.08f else 0.1f)
        control(d, x, cy - ch / 2.0f, w, ch, "panel $label")
        d.roundRect(x, cy - ch / 2.0f, w, ch, ch / 2.0f, fill)
        d.textMiddle(false, s.small, label, x + s.gap * 1.6f, cy, s.text)
    }

    private fun drawRow(d: IslandDraw, s: IslandStyle, i: Int, x: Float, y: Float, w: Float, hover: IslandItem.Hit, dt: Float) {
        val item = items[i]
        val on = if (wm.isShown(item)) 1.0f else 0.0f
        val an = rowAnim[i]
        an[0] = if (an[0] < 0.0f) on else Easing.approach(an[0], on, 16.0f, dt)
        val over = hover.action == ACT_ROW + i || hover.action == ACT_SETUP + i
        an[1] = Easing.approach(an[1], if (over) 1.0f else 0.0f, 18.0f, dt)
        val cy = y + rowH / 2.0f
        val accent = s.accentAt(x + w / 2.0f)
        control(d, x - s.gap, y, w + s.gap * 2.0f, rowH, "row ${item.name}")
        if (an[1] > 0.01f) {
            d.roundRect(x - s.gap, y, w + s.gap * 2.0f, rowH, Math.min(rowH / 2.0f, 7.0f), ColorUtil.mulAlpha(s.hover, an[1]))
        }
        val iconC = ColorUtil.lerp(s.dim, accent, an[0])
        val nameC = ColorUtil.lerp(s.dim, s.text, an[0])
        val ic = s.icon
        val icon = iconOf(item)
        if (icon != null) d.icon(icon, x, cy - ic / 2.0f, ic, iconC)
        else {
            val tw = d.width(true, s.small, "Aa")
            d.textMiddle(true, s.small, "Aa", x + (ic - tw) / 2.0f, cy, iconC)
        }
        val nx = x + ic + s.gap
        d.textMiddle(true, s.small, item.name, nx, cy, nameC)
        val dx = nx + nameW + s.gap * 2.0f
        val sw = switchW(s)
        val sh = switchH(s)
        val room = x + w - sw - s.gap * 2.0f - dx
        val detail = details[i]
        val link = setup[i]
        if (room > 4.0f) {
            val shown = ellipsize(d, s, detail, room)
            d.textMiddle(false, s.small, shown, dx, cy, if (link) accent else s.muted)
        }
        val sx = x + w - sw
        val sy = cy - sh / 2.0f
        control(d, sx, sy, sw, sh, "switch ${item.name}")
        drawSwitch(d, s, sx, sy, sw, sh, an[0], accent)
    }

    @JvmName("hit")
    internal fun hit(mx: Float, my: Float, s: IslandStyle, hit: IslandItem.Hit): Boolean {
        if (mx < px || mx > px + pw || my < py || my > py + ph) return false
        val cy = py + headerH / 2.0f
        val ch = s.height * 0.72f
        if (my < py + headerH) {
            val lx = px + s.pad * 0.6f
            when {
                mx >= lx && mx < lx + backW ->
                    hit.set(null, lx, cy - ch / 2.0f, backW, ch, ACT_BACK, "Back to the quick settings (Esc)", true)
                undoX >= 0.0f && mx >= undoX && mx < undoX + undoW ->
                    hit.set(null, undoX, cy - ch / 2.0f, undoW, ch, ACT_UNDO, "Every module back as it was", true)
                allOnX >= 0.0f && mx >= allOnX && mx < allOnX + allOnW ->
                    hit.set(null, allOnX, cy - ch / 2.0f, allOnW, ch, ACT_ALL_ON, "Turn every module on", true)
                allOffX >= 0.0f && mx >= allOffX && mx < allOffX + allOffW ->
                    hit.set(null, allOffX, cy - ch / 2.0f, allOffW, ch, ACT_ALL_OFF, "Turn every module off", true)
                else -> hit.set(null, px, py, pw, headerH, 0, null, false)
            }
            return true
        }
        val fy = py + ph - footerH
        if (my >= fy) {
            if (mx >= linkX - 2.0f && mx < linkX + linkW + 2.0f) {
                hit.set(null, linkX - 3.0f, fy + 2.0f, linkW + 6.0f, footerH - 4.0f, ACT_CUSTOMIZE, "Opens the menu at WaterMark \u203a Modules (order, options, icons)", true)
            } else {
                hit.set(null, px, fy, pw, footerH, 0, null, false)
            }
            return true
        }
        val top = py + headerH + s.gap
        val rowsTop = top - scroll
        for (i in items.indices) {
            val col = i / perColumn
            val row = i % perColumn
            val rx0 = px + s.pad + col * (colW + colGap)
            val ry = rowsTop + row * (rowH + rowGap)
            if (!(mx >= rx0 - s.gap && mx < rx0 + colW + s.gap && my >= Math.max(ry, top) && my < Math.min(ry + rowH, fy))) continue
            val item = items[i]
            val on = wm.isShown(item)
            if (i < setup.size && setup[i] && mx < rx0 + colW - switchW(s) - s.gap) {
                val detail = details[i].replace(" \u203a", "")
                hit.set(null, rx0 - s.gap, ry, colW + s.gap * 2.0f, rowH, ACT_SETUP + i, "${item.name}: $detail (opens its page in the menu)", true)
                return true
            }
            val tip = item.name + if (on) ": on (click to turn off)" else ": off (click to turn on)"
            hit.set(null, rx0 - s.gap, ry, colW + s.gap * 2.0f, rowH, ACT_ROW + i, tip, true)
            return true
        }
        hit.set(null, px, py, pw, ph, 0, null, false)
        return true
    }

    @JvmName("wheel")
    internal fun wheel(dwheel: Int): Boolean {
        if (scrollMax <= 0.5f || dwheel == 0) return false
        scrollTarget = Math.max(0.0f, Math.min(scrollMax, scrollTarget - Math.signum(dwheel.toFloat()) * (rowH + rowGap) * 2.0f))
        return true
    }

    @JvmName("click")
    internal fun click(action: Int) {
        collect()
        when (action) {
            ACT_BACK -> wm.openModulesRow(false)
            ACT_ALL_ON, ACT_ALL_OFF -> {
                val target = action == ACT_ALL_ON
                val saved = BooleanArray(items.size)
                undo = saved
                for (i in items.indices) {
                    val item = items[i]
                    saved[i] = wm.isShown(item)
                    item.shown?.set(target)
                }
                undoUntil = ClientClock.millis() + UNDO_MS
                detailsAt = 0L
                wm.islandToggle(target)
            }
            ACT_UNDO -> {
                val saved = undo ?: return
                for (i in 0 until Math.min(items.size, saved.size)) items[i].shown?.set(saved[i])
                undo = null
                undoUntil = 0L
                detailsAt = 0L
                wm.islandClick()
            }
            ACT_CUSTOMIZE -> {
                wm.islandClick()
                wm.openMenuAtModules(null)
            }
            in ACT_SETUP until ACT_ROW -> {
                val item = items.getOrNull(action - ACT_SETUP) ?: return
                wm.islandClick()
                wm.openMenuAtModules(item)
            }
            in ACT_ROW until ACT_END -> {
                val shown = items.getOrNull(action - ACT_ROW)?.shown ?: return
                shown.set(!shown.get())
                detailsAt = 0L
                wm.islandToggle(shown.get())
            }
        }
    }

    @JvmName("layoutForTest")
    internal fun layoutForTest(): FloatArray =
        floatArrayOf(columns.toFloat(), perColumn.toFloat(), width, height, scroll, scrollMax)

    @JvmName("rowForTest")
    internal fun rowForTest(id: String?, s: IslandStyle): FloatArray? {
        val top = py + headerH + s.gap - scroll
        for (i in items.indices) {
            if (items[i].id != id) continue
            val col = i / perColumn
            val row = i % perColumn
            val rx0 = px + s.pad + col * (colW + colGap)
            val ry = top + row * (rowH + rowGap)
            return floatArrayOf(rx0 + colW - switchW(s) / 2.0f, ry + rowH / 2.0f)
        }
        return null
    }

    @JvmName("detailsForTest")
    internal fun detailsForTest(): List<String> {
        collect()
        refreshDetails()
        val out = ArrayList<String>()
        for (i in items.indices) {
            out.add("${items[i].id} ${details[i]}" + if (setup[i]) " [setup]" else "")
        }
        return out
    }

    @JvmName("buttonsForTest")
    internal fun buttonsForTest(s: IslandStyle): FloatArray {
        val cy = py + headerH / 2.0f
        val fy = py + ph - footerH / 2.0f
        val nan = Float.NaN
        return floatArrayOf(
            px + s.pad * 0.6f + backW / 2.0f, cy,
            if (allOnX < 0.0f) nan else allOnX + allOnW / 2.0f, cy,
            if (allOffX < 0.0f) nan else allOffX + allOffW / 2.0f, cy,
            if (undoX < 0.0f) nan else undoX + undoW / 2.0f, cy,
            linkX + linkW / 2.0f, fy
        )
    }

    companion object {
        const val ACT_BACK = 600
        const val ACT_ALL_ON = 601
        const val ACT_ALL_OFF = 602
        const val ACT_UNDO = 603
        const val ACT_CUSTOMIZE = 604
        const val ACT_SETUP = 610
        const val ACT_ROW = 640
        const val ACT_END = 700
        private const val UNDO_MS = 5000L
        private const val REFRESH_MS = 250L

        @JvmStatic
        @JvmName("control")
        internal fun control(d: IslandDraw, x: Float, y: Float, w: Float, h: Float, label: String?) {
            if (UiProbe.recording() && d.getAlpha() >= 0.5f) {
                Ui.registerControl(d.X(x), d.Y(y), d.L(w), d.L(h), label)
            }
        }

        @JvmStatic
        @JvmName("drawSwitch")
        internal fun drawSwitch(d: IslandDraw, s: IslandStyle, sx: Float, sy: Float, sw: Float, sh: Float, on: Float, accent: Int) {
            val track = ColorUtil.lerp(ColorUtil.withAlpha(s.text, 0.2f), accent, on)
            d.roundRect(sx, sy, sw, sh, sh / 2.0f, track)
            val r = sh / 2.0f - 1.6f
            val kx = sx + 1.6f + r + (sw - 3.2f - 2.0f * r) * on
            d.circle(kx, sy + sh / 2.0f, r, -1)
        }

        @JvmStatic
        @JvmName("iconOf")
        internal fun iconOf(item: IslandItem): IslandIcons.Icon? = item.iconChoice?.get() ?: item.listIcon

        private fun switchW(s: IslandStyle): Float = s.icon * 1.9f
        private fun switchH(s: IslandStyle): Float = s.icon * 1.05f

        private fun ellipsize(d: IslandDraw, s: IslandStyle, text: String, room: Float): String {
            if (d.width(false, s.small, text) <= room) return text
            for (end in text.length - 1 downTo 1) {
                val short = text.substring(0, end).trim { it <= ' ' } + "\u2026"
                if (d.width(false, s.small, short) <= room) return short
            }
            return "\u2026"
        }
    }
}
