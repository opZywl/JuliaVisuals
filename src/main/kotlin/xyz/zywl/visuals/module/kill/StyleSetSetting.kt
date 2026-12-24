/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.kill

import xyz.zywl.visuals.gui.MenuMemory
import xyz.zywl.visuals.gui.Theme
import xyz.zywl.visuals.gui.Ui
import xyz.zywl.visuals.gui.widget.Widget
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.setting.EnumChoices
import xyz.zywl.visuals.setting.HasWidget
import xyz.zywl.visuals.setting.StringListSetting

internal class StyleSetSetting(id: String, name: String, description: String) :
    StringListSetting(id, name, description, *allNames()),
    HasWidget,
    EnumChoices {
    override fun choices(): Array<Enum<*>> = arrayOf(*KillStyle.values())

    fun includes(style: KillStyle): Boolean = contains(style.name)

    fun toggle(style: KillStyle) {
        if (includes(style)) {
            remove(style.name)
        } else {
            add(style.name)
        }
    }

    override fun showInMenu(): Boolean = true

    override fun createWidget(): Widget = SetWidget(this)

    private class SetWidget(private val setting: StyleSetSetting) : Widget() {
        private val styles = KillStyle.values()
        private val chipX = FloatArray(styles.size)
        private val chipY = FloatArray(styles.size)
        private val chipW = FloatArray(styles.size)
        private val chipHover = FloatArray(styles.size)
        private var chipsH = CHIP_H

        override fun height(): Float = 22.0f + chipsH + 6.0f

        override val isVisible: Boolean
            get() = setting.isVisible

        private fun layout() {
            var cx = x
            var cy = y + 22.0f
            for (i in styles.indices) {
                val cw = Ui.width(styles[i].displayName(), TEXT) + 18.0f + (if (isNew(styles[i])) pillW() + 4.0f else 0.0f)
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

        private fun over(i: Int, mx: Float, my: Float): Boolean =
            mx >= chipX[i] && mx < chipX[i] + chipW[i] && my >= chipY[i] && my < chipY[i] + CHIP_H

        override fun render(mx: Float, my: Float, dt: Float, accent: Int) {
            layout()
            Ui.text(setting.name, x, y + 4.0f, 10.0f, Theme.TEXT)
            val n = styles.count { setting.includes(it) }
            val note = if (n == 0) "none: the selected style plays" else "$n of ${styles.size}"
            Ui.text(note, x + w - Ui.width(note, 7.8f), y + 5.5f, 7.8f, Theme.TEXT_MUTED)
            for (i in styles.indices) {
                chipHover[i] = Easing.approach(chipHover[i], if (over(i, mx, my)) 1.0f else 0.0f, 16.0f, dt)
                val on = setting.includes(styles[i])
                if (on) {
                    Ui.roundRect(chipX[i], chipY[i], chipW[i], CHIP_H, 10.0f, ColorUtil.lerp(Theme.ACCENT_SOFT, Theme.ACCENT_SOFT_HOVER, chipHover[i]))
                    Ui.accentOutline(chipX[i], chipY[i], chipW[i], CHIP_H, 10.0f, 0.9f, accent)
                } else {
                    Ui.surface(chipX[i], chipY[i], chipW[i], CHIP_H, 10.0f, ColorUtil.lerp(Theme.SURFACE, Theme.SURFACE_HOVER, chipHover[i]))
                }
                val text = if (on) Theme.TEXT else ColorUtil.lerp(Theme.TEXT_MUTED, Theme.TEXT_DIM, chipHover[i])
                Ui.textMiddle(styles[i].displayName(), chipX[i] + 9.0f, chipY[i] + CHIP_H / 2.0f, TEXT, text, on)
                if (!isNew(styles[i])) {
                    continue
                }
                val pw = pillW()
                val ph = 10.0f
                val px = chipX[i] + chipW[i] - 9.0f - pw + 4.0f
                val py = chipY[i] + (CHIP_H - ph) / 2.0f
                Ui.roundRect(px, py, pw, ph, ph / 2.0f, ColorUtil.withAlpha(accent, 0.92f))
                Ui.textMiddle("NEW", px + 4.0f, py + ph / 2.0f, PILL_TEXT, WHITE, true)
            }
        }

        override fun mouseDown(mx: Float, my: Float, button: Int): Boolean {
            if (!contains(mx, my) || button != 0) {
                return false
            }
            for (i in styles.indices) {
                if (over(i, mx, my)) {
                    setting.toggle(styles[i])
                    return true
                }
            }
            return true
        }

        override fun tooltip(mx: Float, my: Float): String? {
            if (!contains(mx, my)) {
                return null
            }
            for (i in styles.indices) {
                if (over(i, mx, my)) {
                    return (if (setting.includes(styles[i])) "In the set: " else "Not in the set: ") + styles[i].description()
                }
            }
            return setting.description
        }

        private companion object {
            private const val CHIP_H = 20.0f
            private const val GAP = 5.0f
            private const val TEXT = 8.8f
            private const val PILL_TEXT = 5.6f
            private const val WHITE = 0xFFFFFFFF.toInt()

            private fun isNew(s: KillStyle): Boolean = s.isNew() && !MenuMemory.seen("card.kill_effects." + s.name)

            private fun pillW(): Float = Ui.widthBold("NEW", PILL_TEXT) + 8.0f
        }
    }

    private companion object {
        private fun allNames(): Array<String> {
            val all = KillStyle.values()
            return Array(all.size) { all[it].name }
        }
    }
}
