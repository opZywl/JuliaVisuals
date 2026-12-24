/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.gui.widget

import xyz.zywl.visuals.gui.Theme
import xyz.zywl.visuals.gui.Ui
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing

class ScrollBar {
    @JvmField
    var scroll = 0.0f

    @JvmField
    var target = 0.0f

    private var content = 0.0f
    private var view = 0.0f
    private var x = 0.0f
    private var y = 0.0f
    private var h = 0.0f
    private var grab = 0.0f
    private var hover = 0.0f

    var isDragging = false
        private set

    val isNeeded: Boolean
        get() = max() > 0.5f

    fun update(contentHeight: Float, viewHeight: Float, dt: Float) {
        content = contentHeight
        view = viewHeight
        val maxScroll = max()
        target = clamp(target, 0.0f, maxScroll)
        scroll = if (isDragging) target else Easing.approach(scroll, target, 18.0f, dt)
        scroll = clamp(scroll, 0.0f, maxScroll)
    }

    fun max(): Float = Math.max(0.0f, content - view)

    private fun thumbHeight(): Float {
        if (content <= 0.0f) {
            return h
        }
        return Math.min(h, Math.max(MIN_THUMB, h * view / content))
    }

    private fun thumbY(): Float {
        val maxScroll = max()
        return y + (h - thumbHeight()) * (if (maxScroll > 0.0f) scroll / maxScroll else 0.0f)
    }

    private fun nearLine(mx: Float, my: Float): Boolean = mx >= x - REACH && mx < x + THIN + REACH && my >= y && my < y + h

    private fun onThumb(mx: Float, my: Float): Boolean {
        val thumbTop = thumbY()
        return nearLine(mx, my) && my >= thumbTop && my < thumbTop + thumbHeight()
    }

    fun draw(x: Float, y: Float, h: Float, mx: Float, my: Float, dt: Float, accent: Int) {
        this.x = x
        this.y = y
        this.h = h
        if (!isNeeded) {
            hover = 0.0f
            return
        }
        val over = isDragging || nearLine(mx, my)
        hover = Easing.approach(hover, if (over) 1.0f else 0.0f, 16.0f, dt)
        val lineW = THIN + (WIDE - THIN) * hover
        val lineX = x + THIN / 2.0f - lineW / 2.0f
        Ui.registerControl(lineX, y, lineW, h, "scrollbar")
        Ui.roundRect(lineX, y, lineW, h, lineW / 2.0f, Theme.SCROLL_TRACK)
        val thumbTop = thumbY()
        val thumbH = thumbHeight()
        if (hover > 0.01f) {
            Ui.glow(x + THIN / 2.0f, thumbTop + thumbH / 2.0f, thumbH + 18.0f, ColorUtil.withAlpha(accent, 0.12f * hover))
        }
        Ui.roundRect(lineX, thumbTop, lineW, thumbH, lineW / 2.0f, ColorUtil.lerp(Theme.ACCENT_LINE, Theme.ACCENT, hover))
    }

    fun mouseDown(mx: Float, my: Float): Boolean {
        if (!isNeeded || !nearLine(mx, my)) {
            return false
        }
        if (onThumb(mx, my)) {
            isDragging = true
            grab = my - thumbY()
        } else {
            val thumbH = thumbHeight()
            val travel = h - thumbH
            val fraction = if (travel > 0.0f) clamp((my - thumbH / 2.0f - y) / travel, 0.0f, 1.0f) else 0.0f
            target = fraction * max()
        }
        return true
    }

    fun mouseDrag(mx: Float, my: Float) {
        if (!isDragging) {
            return
        }
        val travel = h - thumbHeight()
        val fraction = if (travel > 0.0f) clamp((my - grab - y) / travel, 0.0f, 1.0f) else 0.0f
        scroll = fraction * max()
        target = scroll
    }

    fun mouseUp() {
        isDragging = false
    }

    fun wheel(dWheel: Int) {
        if (dWheel != 0) {
            target = clamp(target - Math.signum(dWheel.toFloat()) * WHEEL_STEP, 0.0f, max())
        }
    }

    fun reveal(top: Float, height: Float) {
        if (top < target) {
            target = clamp(top, 0.0f, max())
        } else if (top + height > target + view) {
            target = clamp(top + height - view, 0.0f, max())
        }
    }

    fun jumpTo(offset: Float) {
        scroll = clamp(offset, 0.0f, max())
        target = scroll
    }

    companion object {
        const val MIN_THUMB = 24.0f
        const val WHEEL_STEP = 42.0f
        private const val THIN = 2.5f
        private const val WIDE = 5.0f
        private const val REACH = 6.0f

        private fun clamp(value: Float, low: Float, high: Float): Float = if (value < low) low else if (value > high) high else value
    }
}
