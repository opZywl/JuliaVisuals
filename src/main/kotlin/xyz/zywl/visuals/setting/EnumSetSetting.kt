/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.setting

import xyz.zywl.visuals.gui.Theme
import xyz.zywl.visuals.gui.Ui
import xyz.zywl.visuals.gui.widget.Widget
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.sound.ModSounds
import xyz.zywl.visuals.sound.Sfx

class EnumSetSetting<E : Enum<E>>(
    id: String,
    name: String,
    description: String,
    type: Class<E>,
    private val atLeastOne: Boolean,
    vararg defaults: E
) : StringListSetting(id, name, description, *names(defaults)), HasWidget, EnumChoices {
    private val values: Array<E> = type.enumConstants
    private var cachedVersion = -1
    private val cached = BooleanArray(values.size)

    fun values(): Array<E> = values

    @Suppress("UNCHECKED_CAST")
    override fun choices(): Array<Enum<*>> = values as Array<Enum<*>>

    fun includes(value: E): Boolean {
        if (cachedVersion != version()) {
            cachedVersion = version()
            for (i in values.indices) {
                cached[i] = contains(values[i].name)
            }
        }
        return cached[value.ordinal]
    }

    fun count(): Int = values.count { includes(it) }

    fun toggle(value: E): Boolean {
        if (includes(value)) {
            if (atLeastOne && count() <= 1) {
                return false
            }
            remove(value.name)
        } else {
            add(value.name)
        }
        return true
    }

    override fun showInMenu(): Boolean = true

    override fun createWidget(): Widget = SetWidget(this)

    private class SetWidget<E : Enum<E>>(private val setting: EnumSetSetting<E>) : Widget() {
        private val values = setting.values
        private val chipX = FloatArray(values.size)
        private val chipY = FloatArray(values.size)
        private val chipW = FloatArray(values.size)
        private val chipHover = FloatArray(values.size)
        private var chipsH = CHIP_H

        override fun height(): Float {
            if (w > 0.0f) {
                layout()
            }
            return 22.0f + chipsH + 6.0f
        }

        override val isVisible: Boolean
            get() = setting.isVisible

        private fun layout() {
            var cx = x
            var cy = y + 22.0f
            for (i in values.indices) {
                val cw = Ui.width(ModeSetting.displayName(values[i]), TEXT) + 18.0f
                if (cx > x && cx + cw > x + w) {
                    cx = x
                    cy += CHIP_H + GAP
                }
                chipX[i] = cx
                chipY[i] = cy
                chipW[i] = cw
                cx += cw + GAP
            }
            chipsH = cy - (y + 22.0f) + CHIP_H
        }

        private fun chipAt(mx: Float, my: Float): Int {
            for (i in values.indices) {
                if (mx >= chipX[i] && mx < chipX[i] + chipW[i] && my >= chipY[i] && my < chipY[i] + CHIP_H) {
                    return i
                }
            }
            return -1
        }

        override fun render(mx: Float, my: Float, dt: Float, accent: Int) {
            layout()
            Ui.text(setting.label, x, y + 4.0f, 10.0f, Theme.TEXT)
            val note = setting.count().toString() + " of " + values.size
            Ui.text(note, x + w - Ui.width(note, 7.8f), y + 5.5f, 7.8f, Theme.TEXT_MUTED)
            val hovered = chipAt(mx, my)
            for (i in values.indices) {
                chipHover[i] = Easing.approach(chipHover[i], if (i == hovered) 1.0f else 0.0f, 16.0f, dt)
                val on = setting.includes(values[i])
                if (on) {
                    Ui.roundRect(chipX[i], chipY[i], chipW[i], CHIP_H, 10.0f, ColorUtil.lerp(Theme.ACCENT_SOFT, Theme.ACCENT_SOFT_HOVER, chipHover[i]))
                    Ui.accentOutline(chipX[i], chipY[i], chipW[i], CHIP_H, 10.0f, 0.9f, accent)
                } else {
                    Ui.surface(chipX[i], chipY[i], chipW[i], CHIP_H, 10.0f, ColorUtil.lerp(Theme.SURFACE, Theme.SURFACE_HOVER, chipHover[i]))
                }
                val text = if (on) Theme.TEXT else ColorUtil.lerp(Theme.TEXT_MUTED, Theme.TEXT_DIM, chipHover[i])
                val label = ModeSetting.displayName(values[i])
                Ui.textMiddle(label, chipX[i] + 9.0f, chipY[i] + CHIP_H / 2.0f, TEXT, text, on)
                Ui.registerControl(chipX[i], chipY[i], chipW[i], CHIP_H, "chip $label")
            }
        }

        override fun mouseDown(mx: Float, my: Float, button: Int): Boolean {
            if (!contains(mx, my) || button != 0) {
                return false
            }
            val i = chipAt(mx, my)
            if (i >= 0) {
                if (setting.toggle(values[i])) {
                    ModSounds.toggle(setting.includes(values[i]))
                } else {
                    ModSounds.gui(Sfx.ERROR)
                }
            }
            return true
        }

        override fun tooltip(mx: Float, my: Float): String? {
            if (!contains(mx, my)) {
                return null
            }
            val i = chipAt(mx, my)
            if (i < 0) {
                return setting.description
            }
            val on = setting.includes(values[i])
            if (on && setting.atLeastOne && setting.count() <= 1) {
                return "The last one stays: pick another first"
            }
            val detail = ModeSetting.description(values[i])
            return (if (on) "In the set (click to take it out)" else "Not in the set (click to add it)") + if (detail.isEmpty()) "" else ": $detail"
        }

        private companion object {
            const val CHIP_H = 20.0f
            const val GAP = 5.0f
            const val TEXT = 8.8f
        }
    }

    private companion object {
        fun names(defaults: Array<out Enum<*>>): Array<String> = Array(defaults.size) { defaults[it].name }
    }
}
