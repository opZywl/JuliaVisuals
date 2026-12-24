/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.gui.widget

import xyz.zywl.visuals.gui.Density
import xyz.zywl.visuals.gui.Theme
import xyz.zywl.visuals.gui.Ui
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.setting.ModeSetting

class ChipsWidget(private val setting: ModeSetting<*>) : Widget() {
    private val labels: Array<String>
    private val chipX: FloatArray
    private val chipY: FloatArray
    private val chipW: FloatArray
    private val chipHover: FloatArray
    private var chipsH = CHIP_H
    private val choice: ChoiceControl

    init {
        val values = setting.values
        labels = Array(values.size) { ModeSetting.displayName(values[it]) }
        chipX = FloatArray(labels.size)
        chipY = FloatArray(labels.size)
        chipW = FloatArray(labels.size)
        chipHover = FloatArray(labels.size)
        choice = ChoiceControl(setting, labels)
    }

    override fun height(): Float {
        if (Density.compact()) {
            return Density.row()
        }
        return LABEL_H + chipsH + 6.0f
    }

    override val isVisible: Boolean
        get() = setting.isVisible

    private fun layout() {
        var chipLeft = x
        var chipTop = y + LABEL_H
        for (i in labels.indices) {
            val width = Ui.width(labels[i], TEXT) + 18.0f
            if (chipLeft > x && chipLeft + width > x + w) {
                chipLeft = x
                chipTop += CHIP_H + GAP
            }
            chipX[i] = chipLeft
            chipY[i] = chipTop
            chipW[i] = width
            chipLeft += width + GAP
        }
        chipsH = chipTop - (y + LABEL_H) + CHIP_H
    }

    private fun overChip(i: Int, mx: Float, my: Float): Boolean = mx >= chipX[i] && mx < chipX[i] + chipW[i] && my >= chipY[i] && my < chipY[i] + CHIP_H

    override fun render(mx: Float, my: Float, dt: Float, accent: Int) {
        if (Density.compact()) {
            animateHover(contains(mx, my), dt)
            choice.render(this, setting.label, null, hover, mx, my, dt, accent)
            return
        }
        layout()
        Ui.text(setting.label, x, y + 4.0f, 10.0f, Theme.TEXT)
        val selected = setting.index
        for (i in labels.indices) {
            chipHover[i] = Easing.approach(chipHover[i], if (overChip(i, mx, my)) 1.0f else 0.0f, 16.0f, dt)
            val isSelected = i == selected
            if (isSelected) {
                Ui.roundRect(chipX[i], chipY[i], chipW[i], CHIP_H, CHIP_H / 2.0f, Theme.ACCENT_SOFT)
                Ui.accentOutline(chipX[i], chipY[i], chipW[i], CHIP_H, CHIP_H / 2.0f, 1.0f, accent)
            } else {
                Ui.surface(chipX[i], chipY[i], chipW[i], CHIP_H, CHIP_H / 2.0f, ColorUtil.lerp(Theme.SURFACE, Theme.SURFACE_HOVER, chipHover[i]))
            }
            val textColor = if (isSelected) Theme.TEXT else ColorUtil.lerp(Theme.TEXT_DIM, Theme.TEXT, chipHover[i])
            Ui.textMiddle(labels[i], chipX[i] + 9.0f, chipY[i] + CHIP_H / 2.0f, TEXT, textColor, isSelected)
        }
    }

    override fun mouseDown(mx: Float, my: Float, button: Int): Boolean {
        if (Density.compact()) {
            return choice.mouseDown(this, mx, my, button)
        }
        if (!contains(mx, my) || button != 0) {
            return false
        }
        for (i in labels.indices) {
            if (overChip(i, mx, my)) {
                setting.index = i
                return true
            }
        }
        return true
    }

    override fun tooltip(mx: Float, my: Float): String? {
        if (Density.compact()) {
            return choice.tooltip(this, mx, my)
        }
        if (!contains(mx, my)) {
            return null
        }
        val values = setting.values
        for (i in labels.indices) {
            if (overChip(i, mx, my)) {
                val description = ModeSetting.description(values[i])
                return if (description.isEmpty()) setting.description else description
            }
        }
        return setting.description
    }

    private companion object {
        private const val CHIP_H = 20.0f
        private const val GAP = 5.0f
        private const val TEXT = 8.8f
        private const val LABEL_H = 22.0f
    }
}
