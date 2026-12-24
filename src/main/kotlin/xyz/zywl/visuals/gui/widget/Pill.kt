/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.gui.widget

import kotlin.math.cos
import kotlin.math.sin
import xyz.zywl.visuals.gui.Theme
import xyz.zywl.visuals.gui.Ui
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.setting.ColorSetting

class Pill {
    @JvmField
    var x = 0.0f

    @JvmField
    var y = 0.0f

    @JvmField
    var w = 0.0f

    private var hover = 0.0f

    fun layout(x: Float, y: Float, label: String?): Float {
        this.x = x
        this.y = y
        w = Ui.width(label, TEXT) + 2.0f * PADDING
        return w
    }

    fun contains(mx: Float, my: Float): Boolean = mx >= x && mx < x + w && my >= y && my < y + H

    fun draw(label: String?, mx: Float, my: Float, dt: Float, accent: Int, accentStyle: Boolean, enabled: Boolean) {
        hover = Easing.approach(hover, if (enabled && contains(mx, my)) 1.0f else 0.0f, 16.0f, dt)
        Ui.registerControl(x, y, w, H, "button $label")
        if (accentStyle) {
            Ui.roundRect(x, y, w, H, RADIUS, ColorUtil.lerp(Theme.ACCENT_SOFT, Theme.ACCENT_SOFT_HOVER, hover))
            Ui.accentOutline(x, y, w, H, RADIUS, 1.0f, if (hover > 0.5f) Theme.ACCENT_HOVER else Theme.ACCENT)
        } else {
            Ui.surface(x, y, w, H, RADIUS, ColorUtil.lerp(Theme.SURFACE, Theme.SURFACE_HOVER, hover))
        }
        val textColor = if (enabled) ColorUtil.lerp(Theme.TEXT_DIM, Theme.TEXT, 0.35f + 0.65f * hover) else Theme.TEXT_MUTED
        Ui.textMiddle(label, x + PADDING, y + H / 2.0f, TEXT, textColor, false)
    }

    companion object {
        const val H = 20.0f
        const val TEXT = 8.8f
        private const val PADDING = 10.0f
        private const val RADIUS = H / 2.0f
        private const val CHROMA_DOTS = 12
        private const val OPAQUE = 0xFF000000.toInt()

        @JvmStatic
        fun dot(cx: Float, cy: Float, r: Float, colorA: Int, colorB: Int, mode: ColorSetting.Mode?) {
            var shownMode = mode
            var first = colorA
            var second = colorB
            if (shownMode == ColorSetting.Mode.GLOBAL) {
                val global = ColorSetting.global
                if (global != null) {
                    shownMode = global.effectiveMode
                    first = global.getColor(0.0f)
                    second = global.getColor(1.0f)
                }
            }
            if (shownMode == ColorSetting.Mode.CHROMA) {
                for (i in 0 until CHROMA_DOTS) {
                    val angle = i.toDouble() / CHROMA_DOTS * Math.PI * 2.0 + ColorSetting.clock() * 1.2
                    Ui.circle(cx + cos(angle).toFloat() * r * 0.62f, cy + sin(angle).toFloat() * r * 0.62f, r * 0.42f, ColorUtil.hsv(i.toFloat() / CHROMA_DOTS, 0.85f, 1.0f))
                }
                Ui.circle(cx, cy, r * 0.32f, -1)
                return
            }
            if (shownMode == ColorSetting.Mode.GRADIENT) {
                Ui.gradientH(cx - r, cy - r, r * 2.0f, r * 2.0f, r, first or OPAQUE, second or OPAQUE)
            } else {
                Ui.circle(cx, cy, r, first or OPAQUE)
            }
            Ui.outline(cx - r, cy - r, r * 2.0f, r * 2.0f, r, 0.7f, Theme.OUTLINE_HOVER)
        }
    }
}
