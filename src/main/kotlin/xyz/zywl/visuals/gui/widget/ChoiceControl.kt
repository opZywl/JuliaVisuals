/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.gui.widget

import kotlin.math.max
import kotlin.math.min
import xyz.zywl.visuals.gui.Density
import xyz.zywl.visuals.gui.Theme
import xyz.zywl.visuals.gui.Ui
import xyz.zywl.visuals.gui.popup.ChoicePopover
import xyz.zywl.visuals.gui.popup.Popovers
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.setting.ModeSetting
import xyz.zywl.visuals.sound.ModSounds
import xyz.zywl.visuals.sound.Sfx

internal class ChoiceControl(private val setting: ModeSetting<*>, private val labels: Array<String>) {
    private val cycles = labels.size <= CYCLE_MAX
    private var leftHover = 0.0f
    private var rightHover = 0.0f
    private var valueHover = 0.0f
    private var boxX = 0.0f
    private var boxW = 0.0f
    private var boxH = 0.0f
    private var centerY = 0.0f

    private fun layout(row: Widget) {
        val small = Density.small()
        var widest = 0.0f
        for (label in labels) {
            widest = max(widest, Ui.widthBold(label, small))
        }
        boxW = max(if (cycles) 64.0f else 72.0f, min(row.w * 0.55f, widest + if (cycles) 32.0f else 24.0f))
        boxX = row.x + row.w - boxW
        boxH = Density.control()
        centerY = row.y + Density.row() / 2.0f
    }

    fun render(row: Widget, label: String, preview: PreviewButton?, hover: Float, mx: Float, my: Float, dt: Float, accent: Int) {
        layout(row)
        val h = Density.row()
        val textSize = Density.text()
        val small = Density.small()
        if (hover > 0.01f) {
            Ui.roundRect(row.x - 4.0f, row.y, row.w + 8.0f, h, 5.0f, ColorUtil.mulAlpha(Theme.SURFACE_HOVER, hover * 0.8f))
        }
        val room = boxX - row.x - 8.0f - (if (preview != null) 16.0f else 0.0f)
        val shownLabel = Ui.ellipsize(label, textSize, room, false)
        Ui.textMiddle(shownLabel, row.x, centerY, textSize, Theme.TEXT, false)
        preview?.render(row.x + Ui.width(shownLabel, textSize) + 11.0f, centerY, mx, my, dt)
        val overBox = mx >= boxX && mx < boxX + boxW && my >= centerY - boxH / 2.0f - 1.0f && my < centerY + boxH / 2.0f + 1.0f
        val overLeft = overBox && cycles && mx < boxX + ARROW_ZONE
        val overRight = overBox && cycles && mx >= boxX + boxW - ARROW_ZONE
        leftHover = Easing.approach(leftHover, if (overLeft) 1.0f else 0.0f, 18.0f, dt)
        rightHover = Easing.approach(rightHover, if (overRight) 1.0f else 0.0f, 18.0f, dt)
        valueHover = Easing.approach(valueHover, if (overBox && !overLeft && !overRight) 1.0f else 0.0f, 18.0f, dt)
        Ui.surface(boxX, centerY - boxH / 2.0f, boxW, boxH, min(6.0f, boxH / 2.0f), ColorUtil.lerp(Theme.SURFACE, Theme.SURFACE_HOVER, max(valueHover, 0.4f * hover)))
        val value = labels[setting.index]
        val valueColor = ColorUtil.lerp(Theme.TEXT, accent, valueHover * 0.5f)
        if (cycles) {
            arrow(boxX + 7.0f, centerY, -1, ColorUtil.lerp(Theme.TEXT_MUTED, accent, leftHover))
            arrow(boxX + boxW - 7.0f, centerY, 1, ColorUtil.lerp(Theme.TEXT_MUTED, accent, rightHover))
            val shownValue = Ui.ellipsize(value, small, boxW - 28.0f, true)
            Ui.textMiddle(shownValue, boxX + (boxW - Ui.widthBold(shownValue, small)) / 2.0f, centerY, small, valueColor, true)
        } else {
            val shownValue = Ui.ellipsize(value, small, boxW - 22.0f, true)
            Ui.textMiddle(shownValue, boxX + 7.0f, centerY, small, valueColor, true)
            down(boxX + boxW - 8.0f, centerY, ColorUtil.lerp(Theme.TEXT_MUTED, accent, valueHover))
        }
    }

    fun mouseDown(row: Widget, mx: Float, my: Float, button: Int): Boolean {
        layout(row)
        val h = Density.row()
        val inRow = mx >= row.x - 4.0f && mx < row.x + row.w + 4.0f && my >= row.y && my < row.y + h
        if (!inRow || button != 0) {
            return false
        }
        val inBox = mx >= boxX && mx < boxX + boxW
        val count = labels.size
        if (inBox && cycles && mx < boxX + ARROW_ZONE) {
            setting.index = (setting.index - 1 + count) % count
            ModSounds.gui(Sfx.CLICK)
            return true
        }
        if (inBox && cycles && mx >= boxX + boxW - ARROW_ZONE) {
            setting.index = (setting.index + 1) % count
            ModSounds.gui(Sfx.CLICK)
            return true
        }
        ModSounds.gui(Sfx.DROPDOWN)
        Popovers.open(ChoicePopover(setting, boxW), boxX, row.y, boxW, h)
        return true
    }

    fun tooltip(row: Widget, mx: Float, my: Float): String? {
        layout(row)
        val h = Density.row()
        val inRow = mx >= row.x && mx < row.x + row.w && my >= row.y && my < row.y + h
        if (!inRow) {
            return null
        }
        val count = labels.size
        val inBox = mx >= boxX && mx < boxX + boxW
        if (inBox && cycles && mx < boxX + ARROW_ZONE) {
            return "Previous: " + labels[(setting.index - 1 + count) % count]
        }
        if (inBox && cycles && mx >= boxX + boxW - ARROW_ZONE) {
            return "Next: " + labels[(setting.index + 1) % count]
        }
        val description = ModeSetting.description(setting.values[setting.index])
        if (inBox) {
            return (if (description.isEmpty()) labels[setting.index] else description) + "  (click for every choice)"
        }
        return setting.description
    }

    private companion object {
        private const val CYCLE_MAX = 6
        private const val ARROW_ZONE = 14.0f

        private fun arrow(centerX: Float, centerY: Float, direction: Int, color: Int) {
            for (k in 0..4) {
                val t = k / 4.0f
                Ui.circle(centerX + direction * (-1.4f + t * 2.8f), centerY - 2.8f + t * 2.8f, 0.6f, color)
                Ui.circle(centerX + direction * (-1.4f + t * 2.8f), centerY + 2.8f - t * 2.8f, 0.6f, color)
            }
        }

        private fun down(centerX: Float, centerY: Float, color: Int) {
            for (k in 0..4) {
                val t = k / 4.0f
                Ui.circle(centerX - 2.8f + t * 2.8f, centerY - 1.4f + t * 2.8f, 0.6f, color)
                Ui.circle(centerX + 2.8f - t * 2.8f, centerY - 1.4f + t * 2.8f, 0.6f, color)
            }
        }
    }
}
