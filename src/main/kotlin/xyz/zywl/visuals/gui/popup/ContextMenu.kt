/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.gui.popup

import kotlin.math.max
import xyz.zywl.visuals.gui.Density
import xyz.zywl.visuals.gui.Theme
import xyz.zywl.visuals.gui.Ui
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.sound.ModSounds
import xyz.zywl.visuals.sound.Sfx

class ContextMenu(private val title: String?) : Popover() {
    private val items = ArrayList<Item>()

    fun add(label: String?, hint: String?, enabled: Boolean, action: Runnable): ContextMenu {
        items.add(Item(label, hint, enabled, action))
        return this
    }

    fun add(label: String?, hint: String?, enabled: Boolean, action: Runnable, tooltip: String?): ContextMenu {
        val item = Item(label, hint, enabled, action)
        item.tooltip = tooltip
        items.add(item)
        return this
    }

    override fun tooltip(mx: Float, my: Float): String? {
        var rowY = y + PAD + titleH()
        for (item in items) {
            if (mx >= x && mx < x + w && my >= rowY && my < rowY + rowHeight()) {
                return item.tooltip
            }
            rowY += rowHeight()
        }
        return null
    }

    private fun rowHeight(): Float = max(16.0f, Density.row() - 1.0f)

    private fun titleH(): Float = if (title == null) 0.0f else 15.0f

    override fun preferredW(): Float {
        val textSize = Density.text()
        var widest = if (title == null) 0.0f else Ui.width(title, SMALL_TEXT)
        for (item in items) {
            val labelWidth = Ui.width(item.label, textSize)
            val hintWidth = if (item.hint == null) 0.0f else Ui.width(item.hint, SMALL_TEXT) + 14.0f
            widest = max(widest, labelWidth + hintWidth)
        }
        return max(110.0f, widest + 24.0f)
    }

    override fun preferredH(): Float = PAD * 2.0f + titleH() + items.size.toFloat() * rowHeight()

    override fun renderContent(mx: Float, my: Float, dt: Float, accent: Int) {
        val textSize = Density.text()
        if (title != null) {
            Ui.textMiddle(Ui.ellipsize(title, SMALL_TEXT, w - 16.0f, false), x + 9.0f, y + PAD + 7.5f, SMALL_TEXT, Theme.TEXT_MUTED, false)
        }
        var rowY = y + PAD + titleH()
        for (item in items) {
            val over = item.enabled && mx >= x && mx < x + w && my >= rowY && my < rowY + rowHeight()
            item.hover = Easing.approach(item.hover, if (over) 1.0f else 0.0f, 18.0f, dt)
            if (item.hover > 0.01f) {
                Ui.roundRect(x + PAD, rowY + 1.0f, w - PAD * 2.0f, rowHeight() - 2.0f, 5.0f, ColorUtil.withAlpha(Theme.ACCENT_SOFT, item.hover))
            }
            val color = if (item.enabled) ColorUtil.lerp(Theme.TEXT, accent, item.hover * 0.35f) else Theme.TEXT_MUTED
            Ui.textMiddle(item.label, x + 9.0f, rowY + rowHeight() / 2.0f, textSize, color, false)
            if (item.hint != null) {
                Ui.textMiddle(item.hint, x + w - 9.0f - Ui.width(item.hint, SMALL_TEXT), rowY + rowHeight() / 2.0f, SMALL_TEXT, Theme.TEXT_MUTED, false)
            }
            rowY += rowHeight()
        }
    }

    override fun mouseDown(mx: Float, my: Float, button: Int): Boolean {
        var rowY = y + PAD + titleH()
        for (item in items) {
            if (my >= rowY && my < rowY + rowHeight()) {
                if (item.enabled) {
                    Popovers.close(this)
                    item.action.run()
                } else {
                    ModSounds.gui(Sfx.ERROR)
                }
                return true
            }
            rowY += rowHeight()
        }
        return true
    }

    class Item(
        internal val label: String?,
        internal val hint: String?,
        internal val enabled: Boolean,
        internal val action: Runnable,
    ) {
        internal var tooltip: String? = null
        internal var hover = 0.0f
    }

    private companion object {
        private const val PAD = 4.0f
        private const val SMALL_TEXT = 7.4f
    }
}
