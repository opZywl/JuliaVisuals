/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.watermark

import xyz.zywl.visuals.gui.Theme
import xyz.zywl.visuals.gui.Ui
import xyz.zywl.visuals.gui.widget.Widget
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing

internal class IconPickerWidget(private val setting: IconSetting) : Widget() {
    private val hovers = FloatArray(setting.icons().size + 1)
    private val bx = FloatArray(hovers.size)
    private val by = FloatArray(hovers.size)
    private var hovered = -1
    private var lastHeight = ROW

    override fun height(): Float = lastHeight

    override val isVisible: Boolean
        get() = setting.isVisible

    private fun icon(i: Int): IslandIcons.Icon? = if (i == 0) null else setting.icons()[i - 1]

    override fun render(mx: Float, my: Float, dt: Float, accent: Int) {
        val n = hovers.size
        val labelW = Ui.width(setting.name, 10.0f) + 16.0f
        val room = Math.max(BTN_W, w - labelW)
        val perRow = Math.max(1, ((room + GAP) / (BTN_W + GAP)).toInt())
        val rows = (n + perRow - 1) / perRow
        lastHeight = ROW + (rows - 1) * (BTN_H + GAP)
        Ui.textMiddle(setting.name, x, y + 15.0f, 10.0f, Theme.TEXT, false)
        hovered = -1
        val chosen = setting.get()
        for (i in 0 until n) {
            val row = i / perRow
            val col = i % perRow
            val inRow = Math.min(perRow, n - row * perRow)
            val rowW = inRow * BTN_W + (inRow - 1) * GAP
            val cx = x + w - rowW + col * (BTN_W + GAP)
            val cy = y + 4.0f + row * (BTN_H + GAP)
            bx[i] = cx
            by[i] = cy
            val over = mx >= cx && mx < cx + BTN_W && my >= cy && my < cy + BTN_H
            if (over) hovered = i
            hovers[i] = Easing.approach(hovers[i], if (over) 1.0f else 0.0f, 16.0f, dt)
            val icon = icon(i)
            val selected = icon == chosen
            if (selected) {
                Ui.roundRect(cx, cy, BTN_W, BTN_H, 7.0f, Theme.ACCENT_SOFT)
                Ui.accentOutline(cx, cy, BTN_W, BTN_H, 7.0f, 0.9f, accent)
            } else {
                Ui.surface(cx, cy, BTN_W, BTN_H, 7.0f, ColorUtil.lerp(Theme.SURFACE, Theme.SURFACE_HOVER, hovers[i]))
            }
            val color = if (selected) accent else ColorUtil.lerp(Theme.TEXT_DIM, Theme.TEXT, hovers[i])
            if (icon == null) {
                val off = "Off"
                Ui.textMiddle(off, cx + (BTN_W - Ui.width(off, 7.8f)) / 2.0f, cy + 11.0f, 7.8f, color, selected)
                continue
            }
            if (IslandIcons.texture() == 0) continue
            val s = 13.0f
            Ui.image(
                IslandIcons.texture(), cx + (BTN_W - s) / 2.0f, cy + (BTN_H - s) / 2.0f, s, s, IslandIcons.u0(icon), IslandIcons.v0(icon),
                IslandIcons.u0(icon) + IslandIcons.du(), IslandIcons.v0(icon) + IslandIcons.dv(), color
            )
        }
    }

    override fun mouseDown(mx: Float, my: Float, button: Int): Boolean {
        if (button != 0 || !contains(mx, my)) return false
        for (i in hovers.indices) {
            if (mx >= bx[i] && mx < bx[i] + BTN_W && my >= by[i] && my < by[i] + BTN_H) {
                setting.set(icon(i))
                return true
            }
        }
        return false
    }

    override fun tooltip(mx: Float, my: Float): String? {
        if (hovered >= 0) return setting.describe(icon(hovered))
        return if (contains(mx, my)) setting.description else null
    }

    private companion object {
        const val BTN_W = 28.0f
        const val BTN_H = 22.0f
        const val GAP = 4.0f
        const val ROW = 30.0f
    }
}
