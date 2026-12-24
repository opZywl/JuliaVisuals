/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.gui

import xyz.zywl.visuals.render.ColorUtil

/** Small shapes shared by the menu; coordinates are in the menu's drawing space. */
internal object MenuGlyphs {
    @JvmStatic
    fun navDot(cx: Float, cy: Float, on: Boolean, hover: Float, accent: Int, r: Float) {
        if (hover > 0.01f) {
            Ui.circle(cx, cy, r + 3.4f * hover,
                ColorUtil.withAlpha(if (on) accent else Theme.TEXT_MUTED, 0.16f * hover))
            Ui.outline(cx - r - 3.4f, cy - r - 3.4f, (r + 3.4f) * 2f, (r + 3.4f) * 2f,
                r + 3.4f, 0.8f, ColorUtil.withAlpha(if (on) accent else Theme.TEXT_DIM, 0.7f * hover))
        }
        if (on) {
            Ui.glow(cx, cy, r * 6.5f, ColorUtil.withAlpha(accent, 0.5f))
            Ui.circle(cx, cy, r, accent)
        } else {
            Ui.circle(cx, cy, r, Theme.TEXT_MUTED)
        }
    }

    @JvmStatic
    fun layers(cx: Float, cy: Float, color: Int, hover: Float) {
        val spread = 3.1f + 0.8f * hover
        for (i in 1 downTo -1) {
            val ly = cy + i * spread
            val w = 12f - (i + 1) * 1.2f
            val tint = if (i == -1) color else ColorUtil.mulAlpha(color, if (i == 0) 0.75f else 0.5f)
            Ui.roundRect(cx - w / 2f, ly - 1.9f, w, 3.8f, 1.9f, tint)
        }
    }

    @JvmStatic
    fun gear(cx: Float, cy: Float, r: Float, color: Int, angle: Float) {
        for (i in 0 until 8) {
            val a = angle.toDouble() + i * Math.PI / 4.0
            Ui.circle(cx + Math.cos(a).toFloat() * r * 1.02f, cy + Math.sin(a).toFloat() * r * 1.02f,
                r * 0.3f, color)
        }
        Ui.outline(cx - r * 0.85f, cy - r * 0.85f, r * 1.7f, r * 1.7f, r * 0.85f, r * 0.42f, color)
    }

    @JvmStatic
    fun optionsArrow(cx: Float, cy: Float, t: Float, color: Int) {
        val angle = t.toDouble() * Math.PI / 2.0
        val dx = Math.cos(angle)
        val dy = Math.sin(angle)
        for (k in 0..5) {
            val f = k / 5f
            val side = f * 3.2f * 0.7071f
            val along = 1.6f - side
            for (sign in -1..1 step 2) {
                Ui.circle((cx + dx * along - dy * side * sign).toFloat(),
                    (cy + dy * along + dx * side * sign).toFloat(), 0.65f, color)
            }
        }
    }
}
