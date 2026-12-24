package xyz.zywl.visuals.gui.layout

import xyz.zywl.visuals.gui.Theme
import xyz.zywl.visuals.gui.Ui
import xyz.zywl.visuals.render.Easing

internal class ScreenTooltip {
    var text: String? = null
        private set
    var elapsed: Float = 0f
        private set

    fun update(next: String?, dt: Float) {
        if (next == null || next != text) {
            text = next
            elapsed = 0f
        } else {
            elapsed += dt
        }
    }

    fun ready(): Boolean = !text.isNullOrEmpty() && elapsed >= DELAY

    fun draw(mouseX: Float, mouseY: Float, viewportW: Float, viewportH: Float) {
        if (!ready()) return
        val label = text ?: return
        val w = Ui.width(label, FONT) + 16f
        val x = positionX(mouseX, viewportW, w)
        val y = positionY(mouseY, viewportH, Ui.offsetY)
        val alpha = Easing.clamp01((elapsed - DELAY) / FADE)
        Ui.pushAlpha(alpha)
        try {
            Ui.shadow(x, y + 2f, w, 20f, 6f, 8f, if (Theme.LIGHT) 0x40000000 else -2013265920)
            Ui.roundRect(x, y, w, 20f, 6f, Theme.TOOLTIP)
            Ui.outline(x, y, w, 20f, 6f, 0.8f, Theme.TOOLTIP_BORDER)
            Ui.textMiddle(label, x + 8f, y + 10f, FONT, Theme.TEXT, false)
        } finally {
            Ui.popAlpha()
        }
    }

    companion object {
        private const val DELAY = 0.45f
        private const val FADE = 0.15f
        private const val FONT = 8.6f
        fun positionX(mouse: Float, viewport: Float, width: Float) =
            minOf(mouse + 12f, viewport - width - 6f)
        fun positionY(mouse: Float, viewport: Float, offset: Float) =
            if (mouse + 16f + 22f > viewport - offset - 4f) mouse - 28f else mouse + 16f
    }
}
