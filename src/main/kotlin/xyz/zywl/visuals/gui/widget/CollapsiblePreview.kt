/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.gui.widget

import java.util.function.Consumer
import java.util.function.Supplier
import xyz.zywl.visuals.gui.Density
import xyz.zywl.visuals.gui.Ui
import xyz.zywl.visuals.gui.UiProbe
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.sound.ModSounds
import xyz.zywl.visuals.sound.Sfx

class CollapsiblePreview(
    private val content: Widget,
    private val openState: Supplier<Boolean>,
    private val setOpen: Consumer<Boolean>,
) : Widget() {
    private var openAmount = -1.0f
    private var chipHover = 0.0f

    fun inner(): Widget = content

    fun setOpenForCheck(open: Boolean) {
        if (folding()) {
            setOpen.accept(open)
            openAmount = if (open) 1.0f else 0.0f
        }
    }

    private fun folding(): Boolean = Density.compact()

    private fun isOpen(): Boolean = !folding() || openState.get()

    private fun openness(): Float {
        val target = if (isOpen()) 1.0f else 0.0f
        return if (openAmount < 0.0f) target else openAmount
    }

    private fun chipRow(): Float = if (folding() && content !is ChipSlot) CHIP_ROW * Easing.outCubic(openness()) else 0.0f

    override fun height(): Float {
        val full = content.height()
        if (!folding()) {
            return full
        }
        val t = Easing.outCubic(openness())
        val strip = Math.min(STRIP_H, full)
        return strip + (full + CHIP_ROW * (if (content is ChipSlot) 0.0f else 1.0f) - strip) * t
    }

    override val isVisible: Boolean
        get() = content.isVisible

    private fun chip(): FloatArray {
        val chipW = chipW(isOpen())
        val t = Easing.outCubic(openness())
        val foldedX = x + w - chipW - 5.0f
        val foldedY = y + 5.0f
        val openX = x + w - chipW
        val openY = if (content is ChipSlot) {
            val row = content.topRow()
            row[0] + (row[1] - CHIP_H) / 2.0f
        } else {
            y + 2.0f
        }
        return floatArrayOf(foldedX + (openX - foldedX) * t, foldedY + (openY - foldedY) * t, chipW, CHIP_H)
    }

    private fun innerTop(): Float = y + chipRow()

    override fun render(mx: Float, my: Float, dt: Float, accent: Int) {
        val target = if (isOpen()) 1.0f else 0.0f
        openAmount = if (openAmount < 0.0f) target else Easing.approach(openAmount, target, 12.0f, dt)
        if (content is ChipSlot) {
            content.reserveRight(if (folding()) chipW(false) else 0.0f)
        }
        val h = height()
        val full = content.height()
        val top = innerTop()
        val shown = y + h - top
        content.appear = appear
        content.x = x
        content.w = w
        content.y = top - (full - shown) / 2.0f
        val strip = folding() && openAmount < 0.999f
        Ui.pushScissor(x - 10.0f, top, w + 20.0f, shown)
        val folded = strip && openAmount < 0.5f
        val innerMouse = !folded && my >= top
        if (folded) {
            UiProbe.pushInert()
        }
        content.render(if (innerMouse) mx else OFF_SCREEN, if (innerMouse) my else OFF_SCREEN, dt, accent)
        if (folded) {
            UiProbe.popInert()
        }
        Ui.popScissor()
        if (folding()) {
            Ui.pushScissor(x - 10.0f, y, w + 20.0f, h)
            val (cx, cy, cw, ch) = chip()
            val over = mx >= cx && mx < cx + cw && my >= cy && my < cy + ch
            val overStrip = !isOpen() && mx >= x && mx < x + w && my >= y && my < y + h
            chipHover = Easing.approach(chipHover, if (over || overStrip) 1.0f else 0.0f, 16.0f, dt)
            Ui.roundRect(cx, cy, cw, ch, ch / 2.0f, ColorUtil.withAlpha(BLACK, 0.55f + 0.2f * chipHover))
            arrow(cx + 8.0f, cy + ch / 2.0f, isOpen(), ColorUtil.lerp(ARROW_IDLE, accent or OPAQUE, chipHover))
            Ui.textMiddle(chipLabel(isOpen()), cx + 14.0f, cy + ch / 2.0f, CHIP_TEXT, WHITE, false)
            Ui.registerControl(cx, cy, cw, ch, "preview chip")
            Ui.popScissor()
        }
    }

    private fun onChip(mx: Float, my: Float): Boolean {
        val (cx, cy, cw, ch) = chip()
        return mx >= cx && mx < cx + cw && my >= cy && my < cy + ch
    }

    override fun mouseDown(mx: Float, my: Float, button: Int): Boolean {
        if (!contains(mx, my)) {
            return false
        }
        if (folding() && button == 0 && (!isOpen() || onChip(mx, my))) {
            val opening = !isOpen()
            setOpen.accept(opening)
            ModSounds.gui(if (opening) Sfx.DROPDOWN else Sfx.CLICK)
            return true
        }
        if (folding() && (onChip(mx, my) || my < innerTop())) {
            return true
        }
        return content.mouseDown(mx, my, button)
    }

    override fun mouseDrag(mx: Float, my: Float) {
        content.mouseDrag(mx, my)
    }

    override fun mouseUp(mx: Float, my: Float) {
        content.mouseUp(mx, my)
    }

    override fun keyTyped(c: Char, key: Int): Boolean = content.keyTyped(c, key)

    override fun mouseWheel(mx: Float, my: Float, wheel: Int): Boolean =
        isOpen() && contains(mx, my) && my >= innerTop() && content.mouseWheel(mx, my, wheel)

    override val isFocused: Boolean
        get() = content.isFocused

    override val isDragging: Boolean
        get() = content.isDragging

    override fun unfocus() {
        content.unfocus()
    }

    override fun tooltip(mx: Float, my: Float): String? {
        if (!contains(mx, my)) {
            return null
        }
        if (folding()) {
            if (onChip(mx, my)) {
                return if (isOpen()) "Fold the preview into a strip" else "Show the whole preview"
            }
            if (!isOpen()) {
                return "Click to show the whole preview"
            }
            if (my < innerTop()) {
                return null
            }
        }
        return content.tooltip(mx, my)
    }

    private companion object {
        private const val STRIP_H = 34.0f
        private const val CHIP_ROW = 17.0f
        private const val CHIP_H = 13.0f
        private const val CHIP_TEXT = 7.0f
        private const val OFF_SCREEN = -10000.0f
        private const val BLACK = 0xFF000000.toInt()
        private const val OPAQUE = 0xFF000000.toInt()
        private const val WHITE = -1
        private const val ARROW_IDLE = 0xCCFFFFFF.toInt()

        private fun chipLabel(open: Boolean): String = if (open) "Hide" else "Show preview"

        private fun chipW(open: Boolean): Float = Ui.width(chipLabel(open), CHIP_TEXT) + 18.0f

        private fun arrow(cx: Float, cy: Float, up: Boolean, color: Int) {
            val direction = if (up) -1.0f else 1.0f
            for (k in 0..4) {
                val f = k.toFloat() / 4.0f
                Ui.circle(cx - 2.6f + f * 2.6f, cy - direction * 1.3f + direction * f * 2.6f, 0.55f, color)
                Ui.circle(cx + 2.6f - f * 2.6f, cy - direction * 1.3f + direction * f * 2.6f, 0.55f, color)
            }
        }
    }
}
