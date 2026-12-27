/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.watermark

import xyz.zywl.visuals.gui.JuliaIcon
import xyz.zywl.visuals.gui.MenuNav
import xyz.zywl.visuals.gui.Theme
import xyz.zywl.visuals.gui.Ui
import xyz.zywl.visuals.gui.search.SearchList
import xyz.zywl.visuals.gui.widget.ToggleWidget
import xyz.zywl.visuals.gui.widget.Widget
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.sound.ModSounds
import xyz.zywl.visuals.sound.Sfx

internal class ModuleListWidget(private val wm: WaterMarkModule) : Widget(), SearchList {
    private val rows = HashMap<IslandItem, Row>()
    private val view = ArrayList<IslandItem>()
    private var dragging: IslandItem? = null
    private var dragY = 0.0f
    private var grab = 0.0f
    private var dragFrom = -1
    private var dragTo = -1
    private var hoverTip: String? = null
    private var filter: Set<Any>? = null

    private fun shows(item: IslandItem): Boolean = filter?.contains(item) ?: true

    private fun row(item: IslandItem): Row = rows.getOrPut(item) { Row() }

    private fun hasPage(item: IslandItem): Boolean = MenuNav.hasPage(wm, pageKey(item))

    private fun openPage(item: IslandItem) {
        MenuNav.openPage(wm, pageKey(item))
    }

    override fun height(): Float {
        var h = if (shows(wm.fv)) ROW + GAP else 0.0f
        for (item in wm.middleItems()) {
            if (shows(item)) h += ROW + GAP
        }
        return h + if (shows(wm.gear)) ROW + GAP else 0.0f
    }

    private fun viewOrder(): List<IslandItem> {
        view.clear()
        view.addAll(wm.middleItems())
        if (dragging != null && dragFrom in view.indices && dragTo in view.indices) {
            view.add(dragTo, view.removeAt(dragFrom))
        }
        return view
    }

    override fun render(mx: Float, my: Float, dt: Float, accent: Int) {
        hoverTip = null
        val expand = wm.takeExpandRequest()
        if (expand != null) wm.find(expand)?.let(::openPage)

        val dragged = dragging
        val dragActive = dragged != null
        var yy = y
        if (shows(wm.fv)) yy = layoutRow(wm.fv, yy, dt)
        val order = viewOrder()
        for (item in order) {
            if (shows(item)) yy = layoutRow(item, yy, dt)
        }
        if (shows(wm.gear)) yy = layoutRow(wm.gear, yy, dt)
        val lastHeight = yy - y

        if (shows(wm.fv)) drawRow(wm.fv, mx, my, dt, accent, false, dragActive)
        for (item in order) {
            if (item !== dragged && shows(item)) drawRow(item, mx, my, dt, accent, false, dragActive)
        }
        if (shows(wm.gear)) drawRow(wm.gear, mx, my, dt, accent, false, dragActive)
        if (dragged != null) {
            row(dragged).shownY = Math.max(y, Math.min(y + lastHeight - ROW, dragY))
            drawRow(dragged, mx, my, dt, accent, true, dragActive)
        }
    }

    private fun layoutRow(item: IslandItem, top: Float, dt: Float): Float {
        val row = row(item)
        row.y = top
        row.shownY = if (row.shownY.isNaN()) top else Easing.approach(row.shownY, top, 18.0f, dt)
        if (Math.abs(row.shownY - top) < 0.05f) row.shownY = top
        return top + ROW + GAP
    }

    private fun drawRow(item: IslandItem, mx: Float, my: Float, dt: Float, accent: Int, lifted: Boolean, dragActive: Boolean) {
        val row = row(item)
        val ry = row.shownY
        val pinned = item === wm.fv || item === wm.gear
        val over = !lifted && !dragActive && mx >= x - 6.0f && mx < x + w + 6.0f && my >= ry && my < ry + ROW
        row.hover = Easing.approach(row.hover, if (over || lifted) 1.0f else 0.0f, 16.0f, dt)
        if (lifted) {
            Ui.shadow(x - 6.0f, ry + 3.0f, w + 12.0f, ROW, 8.0f, 12.0f, if (Theme.LIGHT) 0x33000000 else 0x77000000)
            Ui.roundRect(x - 6.0f, ry, w + 12.0f, ROW, 8.0f, if (Theme.LIGHT) -1 else -14933975)
            Ui.accentOutline(x - 6.0f, ry, w + 12.0f, ROW, 8.0f, 0.9f, accent)
        } else if (row.hover > 0.01f) {
            Ui.roundRect(x - 6.0f, ry, w + 12.0f, ROW, 8.0f, ColorUtil.mulAlpha(Theme.SURFACE_HOVER, row.hover))
        }
        val hx = x + 2.0f
        val hy = ry + 15.0f
        if (!pinned) {
            val overHandle = over && mx < x + 16.0f
            val hc = ColorUtil.lerp(Theme.TEXT_MUTED, Theme.TEXT, if (overHandle || lifted) 1.0f else 0.0f)
            for (col in 0..1) {
                for (k in -1..1) Ui.circle(hx + 2.0f + col * 4.5f, hy + k * 4.5f, 1.2f, hc)
            }
            if (overHandle) hoverTip = "Drag to move ${item.name}"
        }
        val ix = x + 18.0f
        val on = wm.isShown(item)
        val textColor = if (on) Theme.TEXT else Theme.TEXT_DIM
        val rowIcon = item.iconChoice?.get() ?: item.listIcon
        when {
            item === wm.fv -> JuliaIcon.draw(ix - 1.0f, hy - 7.0f, 14.0f)
            rowIcon != null -> {
                val s = 12.0f
                Ui.image(
                    IslandIcons.texture(), ix, hy - s / 2.0f, s, s,
                    IslandIcons.u0(rowIcon), IslandIcons.v0(rowIcon), IslandIcons.u0(rowIcon) + IslandIcons.du(), IslandIcons.v0(rowIcon) + IslandIcons.dv(),
                    if (on) accent else Theme.TEXT_MUTED
                )
            }
            else -> Ui.textMiddle("Aa", ix - 0.5f, hy, 8.4f, if (on) accent else Theme.TEXT_MUTED, true)
        }
        val nx = ix + INDENT - 6.0f
        val name = item.name
        Ui.textMiddle(name, nx, hy, 10.0f, textColor, false)
        val note = note(item)
        val noteX = nx + Ui.width(name, 10.0f) + 8.0f
        val page = hasPage(item)
        val rightEdge = x + w - 36.0f - (if (page) 16.0f else 0.0f)
        if (note != null) {
            Ui.textMiddle(Ui.ellipsize(note, 8.0f, rightEdge - noteX, false), noteX, hy, 8.0f, Theme.TEXT_MUTED, false)
        }
        if (page) {
            chevron(x + w - 48.0f + Easing.outCubic(row.hover) * 1.5f, hy, ColorUtil.lerp(Theme.TEXT_MUTED, accent, 0.3f + 0.7f * row.hover))
        }
        if (item !== wm.fv) {
            val target = if (on) 1.0f else 0.0f
            row.knob = if (row.knob < 0.0f) target else Easing.approach(row.knob, target, 18.0f, dt)
            ToggleWidget.drawSwitch(x + w - 28.0f, hy - 7.5f, 28.0f, 15.0f, row.knob, accent)
        }
        if (over && hoverTip == null) {
            hoverTip = item.description + if (page) "  (click for its settings)" else ""
        }
    }

    private fun note(item: IslandItem): String? = when {
        item === wm.fv -> "Always first"
        item === wm.gear -> "Always last \u00b7 quick settings with chat open"
        item === wm.ping && !item.available() -> "shows in multiplayer"
        item === wm.music && !item.available() -> "shows while a song plays"
        else -> null
    }

    private fun rowAt(my: Float): IslandItem? {
        if (hitRow(wm.fv, my)) return wm.fv
        for (item in wm.middleItems()) {
            if (hitRow(item, my)) return item
        }
        return if (hitRow(wm.gear, my)) wm.gear else null
    }

    private fun hitRow(item: IslandItem, my: Float): Boolean {
        val row = rows[item] ?: return false
        return shows(item) && my >= row.shownY && my < row.shownY + ROW
    }

    override fun mouseDown(mx: Float, my: Float, button: Int): Boolean {
        if (!contains(mx, my)) return false
        val item = rowAt(my) ?: return false
        if (button != 0) return true
        val row = row(item)
        val pinned = item === wm.fv || item === wm.gear
        if (item !== wm.fv && mx >= x + w - 34.0f) {
            val shown = item.shown ?: return true
            shown.toggle()
            ModSounds.toggle(shown.get())
            return true
        }
        if (!pinned && mx < x + 16.0f && filter == null) {
            val middle = wm.middleItems()
            dragging = item
            dragFrom = middle.indexOf(item)
            dragTo = dragFrom
            grab = my - row.shownY
            dragY = row.shownY
            return true
        }
        if (hasPage(item)) openPage(item)
        return true
    }

    override fun mouseDrag(mx: Float, my: Float) {
        val dragged = dragging ?: return
        dragY = my - grab
        val middle = wm.middleItems()
        val center = dragY + 15.0f
        var to = 0
        for (other in middle) {
            if (other === dragged) continue
            val row = rows[other] ?: continue
            if (row.y + 15.0f < center) ++to
        }
        dragTo = Math.max(0, Math.min(middle.size - 1, to))
    }

    override fun mouseUp(mx: Float, my: Float) {
        if (dragging != null) {
            if (dragFrom >= 0 && dragTo >= 0 && dragFrom != dragTo) {
                wm.moveItem(dragFrom, dragTo)
                ModSounds.gui(Sfx.SELECT)
            }
            dragging = null
            dragTo = -1
            dragFrom = -1
        }
    }

    override fun tooltip(mx: Float, my: Float): String? = if (contains(mx, my)) hoverTip else null

    private fun allItems(): List<IslandItem> {
        val all = ArrayList<IslandItem>()
        all.add(wm.fv)
        all.addAll(wm.middleItems())
        all.add(wm.gear)
        return all
    }

    override fun searchItems(out: SearchList.Items) {
        for (item in allItems()) {
            if (item === wm.fv) out.item(item, item.name, item.description, "logo", "icon")
            else out.item(item, item.name, item.description)
        }
    }

    override fun searchFilter(keys: Set<Any>?) {
        filter = keys
    }

    override fun reveal(key: Any?): Float {
        if (key !is IslandItem) return -1.0f
        var offset = 0.0f
        for (item in allItems()) {
            if (item === key) return offset
            offset += ROW + GAP
        }
        return -1.0f
    }

    override fun revealHeight(key: Any?): Float = ROW

    override fun searchVersion(): Int = 0

    private class Row {
        var shownY = Float.NaN
        var knob = -1.0f
        var hover = 0.0f
        var y = 0.0f
    }

    private companion object {
        const val ROW = 30.0f
        const val INDENT = 26.0f
        const val GAP = 3.0f

        fun pageKey(item: IslandItem): String = "module:${item.id}"

        fun chevron(cx: Float, cy: Float, color: Int) {
            for (k in 0..5) {
                val f = k.toFloat() / 5.0f
                Ui.circle(cx - 1.8f + f * 3.6f, cy - 3.6f + f * 3.6f, 0.75f, color)
                Ui.circle(cx - 1.8f + f * 3.6f, cy + 3.6f - f * 3.6f, 0.75f, color)
            }
        }
    }
}
