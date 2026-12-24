/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.gui.widget

import xyz.zywl.visuals.render.Easing

abstract class Widget {
    @JvmField
    var x = 0.0f

    @JvmField
    var y = 0.0f

    @JvmField
    var w = 0.0f

    @JvmField
    var appear = -1.0f

    @JvmField
    protected var hover = 0.0f

    abstract fun height(): Float

    open val isVisible: Boolean
        get() = true

    abstract fun render(mx: Float, my: Float, dt: Float, accent: Int)

    open fun mouseDown(mx: Float, my: Float, button: Int): Boolean = false

    open fun mouseDrag(mx: Float, my: Float) {
    }

    open fun mouseUp(mx: Float, my: Float) {
    }

    open fun keyTyped(c: Char, key: Int): Boolean = false

    open fun mouseWheel(mx: Float, my: Float, wheel: Int): Boolean = false

    open val isFocused: Boolean
        get() = false

    open val isDragging: Boolean
        get() = false

    open fun unfocus() {
    }

    open fun tooltip(mx: Float, my: Float): String? = null

    open fun contains(mx: Float, my: Float): Boolean = mx >= x && mx < x + w && my >= y && my < y + height()

    protected open fun animateHover(over: Boolean, dt: Float) {
        hover = Easing.approach(hover, if (over) 1.0f else 0.0f, 16.0f, dt)
    }
}
