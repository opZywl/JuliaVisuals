/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.gui.search

import net.minecraft.client.gui.GuiScreen
import xyz.zywl.visuals.gui.Theme
import xyz.zywl.visuals.gui.Ui
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing
import kotlin.math.abs

class SearchBar {
    private val edit = TextEdit(SearchQuery.MAX_LENGTH)
    private var focused = false
    private var focus = 0.0f
    private var hover = 0.0f
    private var clearHover = 0.0f
    private var caretTime = 0.0f
    private var scroll = 0.0f
    private var x = 0.0f
    private var y = 0.0f
    private var w = 0.0f
    private var h = H
    private var size = SIZE
    private var textX = TEXT_X
    private var selecting = false
    private var lastClickMs = 0L

    fun text(): String = edit.text()

    fun setText(value: String?) {
        edit.set(value)
        scroll = 0.0f
        caretTime = 0.0f
    }

    fun isFocused(): Boolean = focused

    fun focus() {
        focused = true
        caretTime = 0.0f
    }

    fun focusAll() {
        focus()
        edit.selectAll()
    }

    fun unfocus() {
        focused = false
        selecting = false
        edit.moveTo(edit.caret(), false)
    }

    fun contains(mx: Float, my: Float): Boolean = mx >= x && mx < x + w && my >= y && my < y + h

    private fun onClear(mx: Float, my: Float): Boolean {
        val k = h / H
        val cx = x + w - 12.0f * k
        val cy = y + h / 2.0f
        return edit.text().isNotEmpty() && abs(mx - cx) <= 9.0f * k && abs(my - cy) <= 9.0f * k
    }

    fun render(x: Float, y: Float, w: Float, mx: Float, my: Float, dt: Float, accent: Int, placeholder: String?, count: String?) =
        render(x, y, w, H, mx, my, dt, accent, placeholder, count)

    fun render(
        x: Float, y: Float, w: Float, h: Float, mx: Float, my: Float, dt: Float,
        accent: Int, placeholder: String?, count: String?
    ) {
        this.x = x
        this.y = y
        this.w = w
        this.h = h
        val k = h / H
        size = minOf(SIZE, maxOf(7.2f, SIZE * (0.35f + 0.65f * k)))
        textX = TEXT_X * k
        caretTime += dt
        hover = Easing.approach(hover, if (contains(mx, my)) 1.0f else 0.0f, 16.0f, dt)
        focus = Easing.approach(focus, if (focused) 1.0f else 0.0f, 16.0f, dt)
        clearHover = Easing.approach(clearHover, if (onClear(mx, my)) 1.0f else 0.0f, 18.0f, dt)

        Ui.registerControl(x, y, w, h, "search box $placeholder")
        drawFrame(accent)
        drawIcon(k, accent)

        val text = edit.text()
        var right = if (text.isEmpty()) x + w - 8.0f * k else drawClear(k)
        if (count != null) {
            val countSize = minOf(8.0f, size - 1.0f)
            val countWidth = Ui.width(count, countSize)
            Ui.textMiddle(count, right - countWidth, y + h / 2.0f, countSize, ColorUtil.lerp(Theme.TEXT_MUTED, accent, 0.35f), false)
            right -= countWidth + 10.0f * k
        }
        drawContent(text, placeholder, right)
    }

    private fun drawFrame(accent: Int) {
        val r = h / 2.0f
        Ui.surface(x, y, w, h, r, ColorUtil.lerp(Theme.SURFACE, Theme.SURFACE_HOVER, maxOf(hover * 0.7f, focus * 0.5f)))
        if (focus > 0.01f) {
            Ui.glow(x + w * 0.5f, y + h / 2.0f, w * 0.9f, ColorUtil.withAlpha(accent, 0.06f * focus))
        }
        if (focus > 0.99f) {
            Ui.accentOutline(x, y, w, h, r, 1.0f, accent)
        } else {
            Ui.outline(
                x, y, w, h, r, if (focus > 0.5f) 1.0f else 0.9f,
                ColorUtil.lerp(Theme.OUTLINE, accent or 0xFF000000.toInt(), focus)
            )
        }
    }

    private fun drawIcon(k: Float, accent: Int) {
        val cx = x + 13.0f * k
        val cy = y + h / 2.0f - 0.8f * k
        val ring = 4.0f * k
        val color = ColorUtil.lerp(Theme.TEXT_MUTED, accent, maxOf(focus, if (edit.text().isEmpty()) 0.0f else 0.6f))
        val scale = minOf(1.0f, k + 0.1f)
        Ui.outline(cx - ring, cy - ring, ring * 2.0f, ring * 2.0f, ring, 1.3f * scale, color)
        for (i in 0..4) {
            val t = i / 4.0f
            Ui.circle(cx + ring * 0.8f + t * 2.6f * k, cy + ring * 0.8f + t * 2.6f * k, 0.9f * scale, color)
        }
    }

    private fun drawClear(k: Float): Float {
        val bx = x + w - 12.0f * k
        val by = y + h / 2.0f
        Ui.circle(bx, by, 6.6f * k, ColorUtil.lerp(ColorUtil.withAlpha(Theme.TEXT_MUTED, 0.25f), Theme.ACCENT_SOFT_HOVER, clearHover))
        val color = ColorUtil.lerp(Theme.TEXT_DIM, Theme.TEXT, clearHover)
        for (i in -3..3) {
            val distance = i * 0.85f * k
            Ui.circle(bx + distance, by + distance, 0.62f, color)
            Ui.circle(bx + distance, by - distance, 0.62f, color)
        }
        return bx - 11.0f * k
    }

    private fun drawContent(text: String, placeholder: String?, right: Float) {
        val tx = x + textX
        val room = maxOf(10.0f, right - tx)
        if (text.isEmpty()) {
            scroll = 0.0f
            Ui.textMiddle(
                Ui.ellipsize(placeholder, size, room, false), tx, y + h / 2.0f, size,
                ColorUtil.withAlpha(Theme.TEXT_MUTED, if (focused) 0.75f else 1.0f), false
            )
        } else {
            val caretX = Ui.width(text.substring(0, edit.caret()), size)
            if (caretX - scroll > room - 2.0f) scroll = caretX - room + 2.0f
            else if (caretX - scroll < 0.0f) scroll = caretX
            scroll = maxOf(0.0f, minOf(scroll, maxOf(0.0f, Ui.width(text, size) - room + 2.0f)))
        }

        Ui.pushScissor(tx - 1.0f, y, room + 2.0f, h)
        val pad = maxOf(3.0f, h * 0.21f)
        if (text.isNotEmpty()) {
            if (focused && edit.hasSelection()) {
                val first = Ui.width(text.substring(0, edit.selectionStart()), size) - scroll
                val last = Ui.width(text.substring(0, edit.selectionEnd()), size) - scroll
                Ui.roundRect(tx + first - 0.5f, y + pad, last - first + 1.0f, h - pad * 2.0f, 2.0f, Theme.ACCENT_SELECTION)
            }
            Ui.textMiddle(text, tx - scroll, y + h / 2.0f, size, Theme.TEXT, false)
        }
        if (focused && caretTime % 1.06f < 0.6f) {
            val caretX = if (text.isEmpty()) 0.0f else Ui.width(text.substring(0, edit.caret()), size) - scroll
            Ui.rect(tx + caretX, y + pad + 1.0f, 0.8f, h - pad * 2.0f - 2.0f, Theme.TEXT)
        }
        Ui.popScissor()
    }

    private fun indexAt(mx: Float): Int {
        val text = edit.text()
        val local = mx - (x + textX) + scroll
        var best = 0
        var bestDistance = abs(local)
        for (i in 1..text.length) {
            val distance = abs(local - Ui.width(text.substring(0, i), size))
            if (distance < bestDistance) {
                bestDistance = distance
                best = i
            }
        }
        return best
    }

    fun mouseDown(mx: Float, my: Float, button: Int): Int {
        if (!contains(mx, my)) return NONE
        if ((onClear(mx, my) && button == 0) || button == 1) {
            setText("")
            focus()
            return CLEARED
        }

        val now = System.currentTimeMillis()
        val index = indexAt(mx)
        if (focused && now - lastClickMs < 350L) {
            edit.selectWord(index)
            lastClickMs = 0L
        } else {
            edit.moveTo(index, focused && GuiScreen.isShiftKeyDown())
            lastClickMs = now
            selecting = true
        }
        focus()
        return FOCUSED
    }

    @Suppress("UNUSED_PARAMETER")
    fun mouseDrag(mx: Float, my: Float) {
        if (selecting && focused) edit.moveTo(indexAt(mx), true)
    }

    fun mouseUp() {
        selecting = false
    }

    fun key(c: Char, key: Int): Int {
        caretTime = 0.0f
        return edit.key(c, key)
    }

    fun type(value: String) {
        edit.insert(value)
        caretTime = 0.0f
    }

    companion object {
        const val H = 24.0f
        private const val SIZE = 9.4f
        private const val TEXT_X = 25.0f
        const val NONE = 0
        const val FOCUSED = 1
        const val CLEARED = 2
    }
}
