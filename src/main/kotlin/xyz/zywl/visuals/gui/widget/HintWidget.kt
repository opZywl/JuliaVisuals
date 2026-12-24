/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.gui.widget

import java.util.function.BooleanSupplier
import kotlin.math.abs
import xyz.zywl.visuals.gui.Density
import xyz.zywl.visuals.gui.Theme
import xyz.zywl.visuals.gui.Ui
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing

class HintWidget(private val text: String?, private val due: BooleanSupplier, private val dismissed: Runnable) : Widget() {
    private var closed = false
    private var closeHover = 0.0f

    override fun height(): Float = (if (Density.compact()) Density.row() + 4.0f else 28.0f) + BOTTOM_GAP

    override val isVisible: Boolean
        get() = !closed && due.asBoolean

    private fun onClose(mx: Float, my: Float): Boolean {
        val h = height() - BOTTOM_GAP
        val closeX = x + w - h / 2.0f
        val closeY = y + h / 2.0f
        return abs(mx - closeX) <= h / 2.0f && abs(my - closeY) <= h / 2.0f
    }

    override fun render(mx: Float, my: Float, dt: Float, accent: Int) {
        val h = height() - BOTTOM_GAP
        val centerY = y + h / 2.0f
        closeHover = Easing.approach(closeHover, if (onClose(mx, my)) 1.0f else 0.0f, 16.0f, dt)
        Ui.roundRect(x - 6.0f, y, w + 12.0f, h, h / 2.0f, Theme.ACCENT_FAINT)
        Ui.outline(x - 6.0f, y, w + 12.0f, h, h / 2.0f, 0.8f, Theme.ACCENT_LINE)
        val sparkX = x + 4.0f
        Ui.line(sparkX, centerY - 3.6f, sparkX, centerY + 3.6f, 1.0f, true, accent)
        Ui.line(sparkX - 3.6f, centerY, sparkX + 3.6f, centerY, 1.0f, true, accent)
        Ui.circle(sparkX, centerY, 1.1f, accent)
        val textSize = if (Density.compact()) Density.text() else 9.4f
        Ui.textMiddle(Ui.ellipsize(text, textSize, w - 34.0f, false), x + 14.0f, centerY, textSize, Theme.TEXT, false)
        val closeX = x + w - h / 2.0f
        val crossColor = ColorUtil.lerp(Theme.TEXT_MUTED, Theme.TEXT, closeHover)
        if (closeHover > 0.01f) {
            Ui.circle(closeX, centerY, h * 0.36f, ColorUtil.mulAlpha(Theme.SURFACE_HOVER, closeHover))
        }
        Ui.line(closeX - 2.6f, centerY - 2.6f, closeX + 2.6f, centerY + 2.6f, 1.0f, true, crossColor)
        Ui.line(closeX - 2.6f, centerY + 2.6f, closeX + 2.6f, centerY - 2.6f, 1.0f, true, crossColor)
    }

    override fun mouseDown(mx: Float, my: Float, button: Int): Boolean {
        if (button == 0 && onClose(mx, my)) {
            closed = true
            dismissed.run()
            return true
        }
        return false
    }

    override fun tooltip(mx: Float, my: Float): String? = if (onClose(mx, my)) "Close this hint" else null

    private companion object {
        private const val BOTTOM_GAP = 4.0f
    }
}
