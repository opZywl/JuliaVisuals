/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.gui.popup

object Popovers {
    private var current: Popover? = null
    private var viewW = 1000.0f
    private var viewH = 600.0f
    private var pressed = false

    @JvmStatic
    fun open(popover: Popover, x: Float, y: Float, w: Float, h: Float) {
        close()
        popover.ax = x
        popover.ay = y
        popover.aw = w
        popover.ah = h
        popover.place(viewW, viewH)
        current = popover
    }

    @JvmStatic
    fun current(): Popover? = current

    @JvmStatic
    fun isOpen(): Boolean = current != null

    @JvmStatic
    fun close() {
        val closing = current
        current = null
        pressed = false
        closing?.notifyClosed()
    }

    @JvmStatic
    fun close(popover: Popover?) {
        if (current === popover) {
            close()
        }
    }

    @JvmStatic
    fun view(w: Float, h: Float) {
        viewW = w
        viewH = h
        current?.keepInside(h)
    }

    @JvmStatic
    fun render(mx: Float, my: Float, dt: Float, accent: Int) {
        current?.render(mx, my, dt, accent)
    }

    @JvmStatic
    fun mouseDown(mx: Float, my: Float, button: Int): Boolean {
        val popover = current ?: return false
        if (popover.contains(mx, my)) {
            pressed = true
            popover.mouseDown(mx, my, button)
        } else {
            close()
        }
        return true
    }

    @JvmStatic
    fun mouseDrag(mx: Float, my: Float): Boolean {
        val popover = current
        if (popover != null && pressed) {
            popover.mouseDrag(mx, my)
            return true
        }
        return false
    }

    @JvmStatic
    fun mouseUp(mx: Float, my: Float): Boolean {
        val popover = current
        if (popover != null && pressed) {
            pressed = false
            popover.mouseUp(mx, my)
            return true
        }
        pressed = false
        return false
    }

    @JvmStatic
    fun wheel(mx: Float, my: Float, wheel: Int): Boolean {
        val popover = current
        return popover != null && popover.contains(mx, my) && popover.wheel(mx, my, wheel)
    }

    @JvmStatic
    fun covers(mx: Float, my: Float): Boolean {
        val popover = current
        return popover != null && popover.contains(mx, my)
    }

    @JvmStatic
    fun tooltip(mx: Float, my: Float): String? {
        val popover = current
        return if (popover != null && popover.contains(mx, my)) popover.tooltip(mx, my) else null
    }
}
