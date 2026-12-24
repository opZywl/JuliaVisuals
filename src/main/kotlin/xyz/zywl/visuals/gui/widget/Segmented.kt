/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.gui.widget

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import xyz.zywl.visuals.gui.Theme
import xyz.zywl.visuals.gui.Ui
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing

class Segmented {
    private var highlight = -1.0f
    private var shown = -1.0f
    private var hover = FloatArray(0)

    fun render(x: Float, y: Float, w: Float, h: Float, labels: Array<String>, selected: Int, mx: Float, my: Float, dt: Float, accent: Int) {
        val count = labels.size
        if (hover.size != count) {
            hover = FloatArray(count)
        }
        if (selected >= 0) {
            highlight = if (highlight < 0.0f) selected.toFloat() else Easing.approach(highlight, selected.toFloat(), 16.0f, dt)
        }
        val shownTarget = if (selected >= 0) 1.0f else 0.0f
        shown = if (shown < 0.0f) shownTarget else Easing.approach(shown, shownTarget, 16.0f, dt)
        val optionW = w / count
        Ui.registerControl(x, y, w, h, "segmented " + (if (count > 0) labels[0] else ""))
        Ui.surface(x, y, w, h, 6.0f, Theme.SURFACE)
        val highlightX = x + max(0.0f, highlight) * optionW
        if (shown > 0.01f) {
            Ui.roundRect(highlightX + 2.0f, y + 2.0f, optionW - 4.0f, h - 4.0f, 4.5f, ColorUtil.withAlpha(Theme.ACCENT_SOFT, shown))
            if (shown > 0.99f) {
                Ui.accentOutline(highlightX + 2.0f, y + 2.0f, optionW - 4.0f, h - 4.0f, 4.5f, 1.0f, accent)
            } else {
                Ui.outline(highlightX + 2.0f, y + 2.0f, optionW - 4.0f, h - 4.0f, 4.5f, 1.0f, ColorUtil.withAlpha(accent, shown))
            }
        }
        for (i in 0 until count) {
            val optionX = x + i * optionW
            val over = mx >= optionX && mx < optionX + optionW && my >= y && my < y + h
            hover[i] = Easing.approach(hover[i], if (over) 1.0f else 0.0f, 16.0f, dt)
            val closeness = max(0.0f, 1.0f - abs(highlight - i)) * shown
            val bold = closeness > 0.5f
            val color = ColorUtil.lerp(ColorUtil.lerp(Theme.TEXT_DIM, Theme.TEXT, hover[i] * 0.6f), Theme.TEXT, closeness)
            val label = Ui.ellipsize(labels[i], TEXT_SIZE, optionW - 6.0f, bold)
            val labelW = if (bold) Ui.widthBold(label, TEXT_SIZE) else Ui.width(label, TEXT_SIZE)
            Ui.textMiddle(label, optionX + (optionW - labelW) / 2.0f, y + h / 2.0f, TEXT_SIZE, color, bold)
        }
    }

    companion object {
        private const val TEXT_SIZE = 9.0f

        @JvmStatic
        fun hit(x: Float, y: Float, w: Float, h: Float, count: Int, mx: Float, my: Float): Int {
            if (mx < x || mx >= x + w || my < y || my >= y + h) {
                return -1
            }
            return min(count - 1, ((mx - x) / (w / count)).toInt())
        }

        @JvmStatic
        fun preferredWidth(labels: Array<String>): Float {
            var widest = 0.0f
            for (label in labels) {
                widest = max(widest, Ui.widthBold(label, TEXT_SIZE))
            }
            return labels.size * (widest + 16.0f)
        }
    }
}
