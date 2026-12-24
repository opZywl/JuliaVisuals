/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.gui.widget

import net.minecraft.client.Minecraft
import xyz.zywl.visuals.core.ClientClock
import xyz.zywl.visuals.gui.Theme
import xyz.zywl.visuals.gui.Ui
import xyz.zywl.visuals.gui.search.SearchList
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.setting.ItemListSetting

class ItemListWidget(private val setting: ItemListSetting) : Widget(), SearchList {
    private val addButton = Pill()
    private val chipX = FloatArray(MAX_ITEMS)
    private val chipY = FloatArray(MAX_ITEMS)
    private val chipW = FloatArray(MAX_ITEMS)
    private val chipHover = FloatArray(MAX_ITEMS)
    private var count = 0
    private var chipsH = 0.0f
    private var status: String? = null
    private var statusUntil = 0L

    override fun height(): Float = 24.0f + (if (count == 0) 16.0f else chipsH + 6.0f) + 4.0f

    override val isVisible: Boolean
        get() = setting.isVisible

    override fun render(mx: Float, my: Float, dt: Float, accent: Int) {
        Ui.textMiddle(setting.label, x, y + 10.0f, 10.0f, Theme.TEXT, false)
        val label = "Add item in hand"
        addButton.layout(x + w - (Ui.width(label, Pill.TEXT) + 20.0f), y, label)
        addButton.draw(label, mx, my, dt, accent, true, Minecraft.getMinecraft().thePlayer != null)
        val message = status
        if (message != null && ClientClock.millis() < statusUntil) {
            val sx = x + Ui.width(setting.label, 10.0f) + 12.0f
            Ui.textMiddleHeavy(Ui.ellipsizeHeavy(message, 8.2f, addButton.x - sx - 8.0f), sx, y + 10.0f, 8.2f, accent or OPAQUE)
        }
        val items = setting.get()
        count = Math.min(MAX_ITEMS, items.size)
        val top = y + 26.0f
        if (count == 0) {
            Ui.text("No items yet: hold one and click Add item in hand.", x, top + 2.0f, 8.4f, Theme.TEXT_MUTED)
            return
        }
        var cx = x
        var cy = top
        for (i in 0 until count) {
            val item = items[i]
            val name = nameOf(item)
            val cw = 30.0f + Ui.width(name, 8.8f) + 18.0f
            if (cx > x && cx + cw > x + w) {
                cx = x
                cy += CHIP_H + GAP
            }
            chipX[i] = cx
            chipY[i] = cy
            chipW[i] = cw
            val over = mx >= cx && mx < cx + cw && my >= cy && my < cy + CHIP_H
            chipHover[i] = Easing.approach(chipHover[i], if (over) 1.0f else 0.0f, 16.0f, dt)
            Ui.surface(cx, cy, cw, CHIP_H, 11.0f, ColorUtil.lerp(Theme.SURFACE, Theme.SURFACE_HOVER, chipHover[i]))
            Ui.item(ItemListSetting.stackOf(item), cx + 6.0f, cy + 3.0f, 16.0f)
            Ui.textMiddle(name, cx + 26.0f, cy + 11.0f, 8.8f, Theme.TEXT, false)
            Ui.textMiddle("×", cx + cw - 13.0f, cy + 11.0f - 0.5f, 9.0f, ColorUtil.lerp(Theme.TEXT_MUTED, Theme.DANGER, chipHover[i]), false)
            cx += cw + GAP
        }
        chipsH = cy - top + CHIP_H
    }

    override fun mouseDown(mx: Float, my: Float, button: Int): Boolean {
        if (!contains(mx, my)) {
            return false
        }
        if (button == 0 && addButton.contains(mx, my)) {
            val held = Minecraft.getMinecraft().thePlayer?.heldItem
            val id = ItemListSetting.idOf(held)
            if (held == null || id == null) {
                say("Hold an item first")
            } else {
                say(if (setting.add(id)) "Added ${held.displayName}" else "${held.displayName} is already in the list")
            }
            return true
        }
        val items = setting.get()
        for (i in 0 until Math.min(count, items.size)) {
            if (button == 0 && mx >= chipX[i] + chipW[i] - 22.0f && mx < chipX[i] + chipW[i] && my >= chipY[i] && my < chipY[i] + CHIP_H) {
                setting.remove(items[i])
                return true
            }
        }
        return true
    }

    private fun say(message: String) {
        status = message
        statusUntil = ClientClock.millis() + 3000L
    }

    override fun tooltip(mx: Float, my: Float): String? {
        if (addButton.contains(mx, my)) {
            return "Adds the item you are holding"
        }
        return if (contains(mx, my) && my < y + 22.0f) setting.description else null
    }

    override fun searchItems(out: SearchList.Items) {
        for (item in setting.get()) {
            out.item(item, nameOf(item), null)
        }
    }

    override fun searchFilter(keys: Set<Any>?) {
    }

    override fun reveal(key: Any?): Float {
        val items = setting.get()
        for (i in 0 until Math.min(count, items.size)) {
            if (items[i] == key) {
                return chipY[i] - y
            }
        }
        return 0.0f
    }

    override fun revealHeight(key: Any?): Float = CHIP_H

    override fun searchVersion(): Int = setting.get().hashCode()

    private companion object {
        private const val CHIP_H = 22.0f
        private const val GAP = 6.0f
        private const val MAX_ITEMS = 64
        private const val OPAQUE = 0xFF000000.toInt()

        private fun nameOf(item: String): String? {
            val stack = ItemListSetting.stackOf(item)
            return if (stack != null) stack.displayName else item
        }
    }
}
