/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.ui.crosshair

import xyz.zywl.visuals.gui.Theme
import xyz.zywl.visuals.gui.Ui
import xyz.zywl.visuals.module.ui.RowWidget
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.sound.ModSounds
import xyz.zywl.visuals.sound.Sfx

internal class ShooterColorsWidget(private val element: CrosshairElement) : RowWidget() {
    private val hovers = FloatArray(COLORS.size)

    override fun height(): Float = H

    private fun firstX(): Float = x + Ui.width("Shooter colors", LABEL) + 14.0f + R

    private fun chipAt(mx: Float, my: Float): Int {
        if (my < y || my >= y + H) return -1
        val first = firstX()
        for (i in COLORS.indices) {
            val cx = first + i * STEP
            if (Math.abs(mx - cx) <= 9.0f) return i
        }
        return -1
    }

    override fun render(mx: Float, my: Float, dt: Float, accent: Int) {
        Ui.textMiddle("Shooter colors", x, y + 11.0f, LABEL, Theme.TEXT_MUTED, false)
        val color = element.editor.color
        val hovered = chipAt(mx, my)
        val first = firstX()
        for (i in COLORS.indices) {
            hovers[i] = Easing.approach(hovers[i], if (hovered == i) 1.0f else 0.0f, 16.0f, dt)
            val cx = first + i * STEP
            val cy = y + 11.0f
            val picked = color.mode == ColorSetting.Mode.STATIC && (color.colorA or OPAQUE) == COLORS[i]
            val r = R + 1.0f * hovers[i]
            if (picked) {
                Ui.circle(cx, cy, r + 2.6f, accent or OPAQUE)
                Ui.circle(cx, cy, r + 1.3f, Theme.SURFACE)
            }
            Ui.circle(cx, cy, r, COLORS[i])
            Ui.outline(cx - r, cy - r, r * 2.0f, r * 2.0f, r, 0.8f, 0x40000000)
        }
    }

    override fun mouseDown(mx: Float, my: Float, button: Int): Boolean {
        if (button != 0 || !contains(mx, my)) return false
        val i = chipAt(mx, my)
        if (i >= 0) {
            val color = element.editor.color
            color.mode = ColorSetting.Mode.STATIC
            color.colorA = COLORS[i]
            ModSounds.gui(Sfx.SELECT)
        }
        return true
    }

    override fun tooltip(mx: Float, my: Float): String? {
        val i = chipAt(mx, my)
        return if (i < 0) null else NAMES[i] + String.format(" (#%06X)", COLORS[i] and 0xFFFFFF)
    }

    private companion object {
        val COLORS = intArrayOf(-16711936, -256, -16711681, -65281, -65536, -1)
        val NAMES = arrayOf("Green", "Yellow", "Cyan", "Magenta", "Red", "White")
        const val H = 22.0f
        const val R = 6.5f
        const val STEP = 19.0f
        const val LABEL = 8.5f
        const val OPAQUE = -0x1000000
    }
}
