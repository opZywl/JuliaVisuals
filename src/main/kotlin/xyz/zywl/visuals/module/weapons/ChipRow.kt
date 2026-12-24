/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.weapons

import xyz.zywl.visuals.gui.Theme
import xyz.zywl.visuals.gui.Ui
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing

internal class ChipRow {
    @JvmField val cx = FloatArray(MAX)
    @JvmField val cy = FloatArray(MAX)
    @JvmField val cw = FloatArray(MAX)
    @JvmField val hover = FloatArray(MAX)
    @JvmField var count = 0
    @JvmField var height = H

    fun layout(x: Float, y: Float, w: Float, labels: Array<out String?>, dots: BooleanArray?): Float {
        count = Math.min(MAX, labels.size)
        var px = x
        var py = y
        for (i in 0 until count) {
            val pw = Ui.width(labels[i], TEXT) + 18.0f + if (dots != null && dots[i]) 12.0f else 0.0f
            if (px > x && px + pw > x + w) {
                px = x
                py += H + GAP
            }
            cx[i] = px
            cy[i] = py
            cw[i] = pw
            px += pw + GAP
        }
        height = if (count == 0) 0.0f else py - y + H
        return height
    }

    fun layoutFixed(x: Float, y: Float, n: Int, pw: Float): Float {
        count = Math.min(MAX, n)
        for (i in 0 until count) {
            cx[i] = x + i * (pw + GAP)
            cy[i] = y
            cw[i] = pw
        }
        height = if (count == 0) 0.0f else H
        return height
    }

    fun at(mx: Float, my: Float): Int {
        for (i in 0 until count) if (over(i, mx, my)) return i
        return -1
    }

    fun draw(
        labels: Array<out String?>, selected: BooleanArray?, enabled: BooleanArray?, dotColors: IntArray?,
        mx: Float, my: Float, dt: Float, accent: Int
    ) {
        for (i in 0 until count) {
            val on = enabled == null || enabled[i]
            val over = on && over(i, mx, my)
            hover[i] = Easing.approach(hover[i], if (over) 1.0f else 0.0f, 16.0f, dt)
            val sel = selected != null && selected[i]
            Ui.registerControl(cx[i], cy[i], cw[i], H, "chip ${labels[i]}")
            Ui.pushAlpha(if (on) 1.0f else 0.4f)
            if (sel) {
                Ui.roundRect(cx[i], cy[i], cw[i], H, 10.0f, ColorUtil.lerp(Theme.ACCENT_SOFT, Theme.ACCENT_SOFT_HOVER, hover[i]))
                Ui.accentOutline(cx[i], cy[i], cw[i], H, 10.0f, 1.0f, accent)
            } else {
                Ui.surface(cx[i], cy[i], cw[i], H, 10.0f, ColorUtil.lerp(Theme.SURFACE, Theme.SURFACE_HOVER, hover[i]))
            }
            var tx = cx[i] + 9.0f
            if (dotColors != null && dotColors[i] != 0) {
                Ui.circle(tx + 3.5f, cy[i] + 10.0f, 3.6f, dotColors[i] or 0xFF000000.toInt())
                Ui.outline(tx, cy[i] + 10.0f - 3.6f, 7.2f, 7.2f, 3.6f, 0.6f, Theme.OUTLINE_HOVER)
                tx += 12.0f
            }
            val text = if (sel) Theme.TEXT else ColorUtil.lerp(Theme.TEXT_DIM, Theme.TEXT, hover[i])
            Ui.textMiddle(labels[i], tx, cy[i] + 10.0f, TEXT, text, sel)
            Ui.popAlpha()
        }
    }

    private fun over(i: Int, mx: Float, my: Float): Boolean =
        mx >= cx[i] && mx < cx[i] + cw[i] && my >= cy[i] && my < cy[i] + H

    companion object {
        const val H = 20.0f
        const val GAP = 5.0f
        const val TEXT = 8.8f
        private const val MAX = 48
    }
}
