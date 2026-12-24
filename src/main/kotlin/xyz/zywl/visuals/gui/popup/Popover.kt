/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.gui.popup

import kotlin.math.max
import kotlin.math.min
import xyz.zywl.visuals.gui.Theme
import xyz.zywl.visuals.gui.Ui
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing

abstract class Popover {
    @JvmField
    var x = 0.0f

    @JvmField
    var y = 0.0f

    @JvmField
    var w = 0.0f

    @JvmField
    var h = 0.0f

    @JvmField
    protected var appear = 0.0f

    internal var ax = 0.0f
    internal var ay = 0.0f
    internal var aw = 0.0f
    internal var ah = 0.0f

    protected abstract fun preferredW(): Float

    protected abstract fun preferredH(): Float

    protected abstract fun renderContent(mx: Float, my: Float, dt: Float, accent: Int)

    open fun render(mx: Float, my: Float, dt: Float, accent: Int) {
        appear = Easing.approach(appear, 1.0f, 16.0f, dt)
        val eased = Easing.outCubic(appear)
        Ui.pushAlpha(eased)
        val lift = (1.0f - eased) * 4.0f
        val drawY = y - lift
        Ui.shadow(x, drawY + 3.0f, w, h, 8.0f, 14.0f, if (Theme.LIGHT) 0x40000000 else 0x99000000.toInt())
        Ui.roundRect(x, drawY, w, h, 8.0f, opaque(Theme.TOOLTIP))
        Ui.outline(x, drawY, w, h, 8.0f, 0.8f, Theme.TOOLTIP_BORDER)
        val restingY = y
        y = drawY
        renderContent(mx, my, dt, accent)
        y = restingY
        Ui.popAlpha()
    }

    private fun opaque(color: Int): Int = ColorUtil.withAlpha(color, max(0.94f, ColorUtil.alpha(color).toFloat() / 255.0f))

    open fun contains(mx: Float, my: Float): Boolean = mx >= x && mx < x + w && my >= y && my < y + h

    open fun mouseDown(mx: Float, my: Float, button: Int): Boolean = contains(mx, my)

    open fun mouseDrag(mx: Float, my: Float) {
    }

    open fun mouseUp(mx: Float, my: Float) {
    }

    open fun keyTyped(c: Char, key: Int): Boolean = false

    open fun wantsKeys(): Boolean = false

    open fun wheel(mx: Float, my: Float, wheel: Int): Boolean = contains(mx, my)

    open val isDragging: Boolean
        get() = false

    open fun tooltip(mx: Float, my: Float): String? = null

    protected open fun closed() {
    }

    internal fun notifyClosed() {
        closed()
    }

    internal fun place(viewW: Float, viewH: Float) {
        w = preferredW()
        h = preferredH()
        val below = ay + ah + 4.0f
        val above = ay - h - 4.0f
        y = if (below + h <= viewH - 8.0f || above < 8.0f) below else above
        y = max(8.0f, min(viewH - h - 8.0f, y))
        x = max(8.0f, min(viewW - w - 8.0f, if (aw <= 0.0f) ax else ax + aw - w))
    }

    internal fun keepInside(viewH: Float) {
        val preferred = preferredH()
        if (preferred != h) {
            h = preferred
            if (y + h > viewH - 8.0f) {
                y = max(8.0f, viewH - h - 8.0f)
            }
        }
    }
}
