/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.misc

import xyz.zywl.visuals.gui.Density
import xyz.zywl.visuals.gui.Theme
import xyz.zywl.visuals.gui.Ui
import xyz.zywl.visuals.gui.widget.Widget
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.sound.ModSounds
import xyz.zywl.visuals.sound.Sfx

internal class SaturationLooksWidget(private val misc: MiscModule) : Widget() {
    private val chipHover = FloatArray(MiscModule.LOOK_NAMES.size)
    private val chipX = FloatArray(chipHover.size)
    private val chipY = FloatArray(chipHover.size)
    private val chipW = FloatArray(chipHover.size)
    private var laidOutW = -1.0f
    private var laidOutTs = 0.0f
    private var lines = 1

    private fun layout() {
        val ts = chipText()
        if (Math.abs(laidOutW - w) < 0.01f && laidOutW > 0.0f && laidOutTs == ts) return

        laidOutW = w
        laidOutTs = ts
        var cx = x
        var line = 0.0f
        for (i in chipW.indices) {
            chipW[i] = Ui.width(label(i), ts) + 18.0f
            if (cx > x && cx + chipW[i] > x + w) {
                cx = x
                line += 1.0f
            }
            chipX[i] = cx - x
            chipY[i] = line
            cx += chipW[i] + 4.0f
        }
        lines = line.toInt() + 1
    }

    override fun height(): Float {
        layout()
        return rowH() + lines.toFloat() * (chipH() + 4.0f) + 2.0f
    }

    private fun chipAt(mx: Float, my: Float): Int {
        layout()
        val ch = chipH()
        for (i in chipW.indices) {
            val cx = x + chipX[i]
            val cy = y + rowH() + chipY[i] * (ch + 4.0f)
            if (mx >= cx && mx < cx + chipW[i] && my >= cy && my < cy + ch) return i
        }
        return -1
    }

    override fun render(mx: Float, my: Float, dt: Float, accent: Int) {
        layout()
        val ts = chipText()
        val ch = chipH()
        val lit = misc.currentLook()
        Ui.textMiddle(LABEL, x, y + rowH() / 2.0f, Density.text(), Theme.TEXT, false)
        if (lit < 0) {
            Ui.textMiddle("· your own", x + Ui.width(LABEL, Density.text()) + 6.0f,
                y + rowH() / 2.0f, Density.small(), Theme.TEXT_MUTED, false)
        }
        val over = chipAt(mx, my)
        for (i in chipW.indices) {
            val hover = Easing.approach(chipHover[i], if (over == i) 1.0f else 0.0f, 16.0f, dt)
            chipHover[i] = hover
            val cx = x + chipX[i]
            val cy = y + rowH() + chipY[i] * (ch + 4.0f)
            val on = lit == i
            Ui.registerControl(cx, cy, chipW[i], ch, "look ${MiscModule.LOOK_NAMES[i]}")
            if (on) {
                Ui.roundRect(cx, cy, chipW[i], ch, ch / 2.0f,
                    ColorUtil.lerp(Theme.ACCENT_SOFT, Theme.ACCENT_SOFT_HOVER, hover))
                Ui.accentOutline(cx, cy, chipW[i], ch, ch / 2.0f, 1.0f, accent)
            } else {
                Ui.surface(cx, cy, chipW[i], ch, ch / 2.0f, ColorUtil.lerp(Theme.SURFACE, Theme.SURFACE_HOVER, hover))
            }

            val name = label(i)
            val color = if (on) Theme.TEXT else ColorUtil.lerp(Theme.TEXT_DIM, Theme.TEXT, hover)
            Ui.textMiddle(name, cx + (chipW[i] - Ui.width(name, ts)) / 2.0f, cy + ch / 2.0f, ts, color, false)
        }
    }

    override fun mouseDown(mx: Float, my: Float, button: Int): Boolean {
        if (button != 0) return false
        val i = chipAt(mx, my)
        if (i < 0) return false
        misc.applyLook(i)
        ModSounds.gui(Sfx.SELECT)
        return true
    }

    override fun tooltip(mx: Float, my: Float): String? {
        val i = chipAt(mx, my)
        if (i >= 0) {
            val values = MiscModule.LOOKS[i]
            return "${MiscModule.LOOK_NAMES[i]}: Saturation ${values[0]}%, " +
                "Contrast ${values[1]}%, Vibrance ${values[2]}% (turns Saturation on)"
        }
        return if (contains(mx, my)) "One-click starting points for the sliders below; you can fine-tune them after" else null
    }

    private companion object {
        private const val LABEL = "Looks"

        private fun rowH(): Float = if (Density.compact()) Density.row() + 2.0f else 26.0f

        private fun chipH(): Float = if (Density.compact()) Density.control() + 1.0f else 20.0f

        private fun chipText(): Float = when {
            Density.dense() -> 7.6f
            Density.compact() -> 8.0f
            else -> 9.0f
        }

        private fun label(i: Int): String =
            MiscModule.LOOK_NAMES[i]
    }
}
