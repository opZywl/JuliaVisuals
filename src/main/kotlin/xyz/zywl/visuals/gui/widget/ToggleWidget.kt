/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.gui.widget

import kotlin.math.max
import xyz.zywl.visuals.gui.Density
import xyz.zywl.visuals.gui.Theme
import xyz.zywl.visuals.gui.Ui
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.setting.BooleanSetting
import xyz.zywl.visuals.sound.ModSounds

class ToggleWidget(val setting: BooleanSetting) : Widget() {
    private var knob = -1.0f
    private val preview = PreviewButton()
    private var shownLabel = ""

    override fun height(): Float = if (Density.compact()) Density.row() else 26.0f

    override val isVisible: Boolean
        get() = setting.isVisible

    override fun render(mx: Float, my: Float, dt: Float, accent: Int) {
        animateHover(contains(mx, my), dt)
        val target = if (setting.get()) 1.0f else 0.0f
        knob = if (knob < 0.0f) target else Easing.approach(knob, target, 18.0f, dt)
        if (Density.compact()) {
            renderCompact(mx, my, dt, accent)
            return
        }
        if (hover > 0.01f) {
            Ui.roundRect(x - 6.0f, y + 1.0f, w + 12.0f, height() - 2.0f, 6.0f, ColorUtil.mulAlpha(Theme.SURFACE_HOVER, hover))
        }
        val room = w - SWITCH_W - 10.0f - (if (setting.preview != null) 20.0f else 0.0f)
        shownLabel = Ui.ellipsize(setting.label, LABEL_SIZE, room, false)
        Ui.textMiddle(shownLabel, x, y + 13.0f, LABEL_SIZE, Theme.TEXT, false)
        if (setting.preview != null) {
            preview.render(x + Ui.width(shownLabel, LABEL_SIZE) + 13.0f, y + 13.0f, mx, my, dt)
        }
        drawSwitch(x + w - SWITCH_W, y + 13.0f - SWITCH_H / 2.0f, SWITCH_W, SWITCH_H, knob, accent)
    }

    private fun renderCompact(mx: Float, my: Float, dt: Float, accent: Int) {
        val h = height()
        val centerY = y + h / 2.0f
        val textSize = Density.text()
        if (hover > 0.01f) {
            Ui.roundRect(x - 4.0f, y, w + 8.0f, h, 5.0f, ColorUtil.mulAlpha(Theme.SURFACE_HOVER, hover * 0.8f))
        }
        val pillWidth = pillW()
        val room = w - pillWidth - 8.0f - (if (setting.preview != null) 16.0f else 0.0f)
        val label = Ui.ellipsize(setting.label, textSize, room, false)
        shownLabel = label
        Ui.textMiddle(label, x, centerY, textSize, Theme.TEXT, false)
        if (setting.preview != null) {
            preview.render(x + Ui.width(label, textSize) + 11.0f, centerY, mx, my, dt)
        }
        drawPill(x + w - pillWidth, centerY, pillWidth, Density.control(), knob, accent, hover)
    }

    override fun mouseDown(mx: Float, my: Float, button: Int): Boolean {
        val playPreview = setting.preview
        if (button == 0 && playPreview != null && preview.contains(mx, my)) {
            playPreview.run()
            return true
        }
        if (button == 0 && contains(mx, my)) {
            setting.toggle()
            ModSounds.toggle(setting.get())
            return true
        }
        return false
    }

    override fun tooltip(mx: Float, my: Float): String? {
        if (setting.preview != null && preview.contains(mx, my)) {
            return PreviewButton.tooltip()
        }
        if (!contains(mx, my)) {
            return null
        }
        if (shownLabel == setting.label || shownLabel.isEmpty()) {
            return setting.description
        }
        return setting.label + ": " + setting.description
    }

    companion object {
        private const val LABEL_SIZE = 10.0f
        private const val SWITCH_W = 28.0f
        private const val SWITCH_H = 15.0f
        private const val OPAQUE = 0xFF000000.toInt()

        private fun pillW(): Float = if (Density.dense()) 25.0f else 28.0f

        @JvmStatic
        fun drawPill(px: Float, cy: Float, pw: Float, ph: Float, t: Float, accent: Int, hover: Float) {
            val py = cy - ph / 2.0f
            Ui.registerControl(px, py, pw, ph, "ON/OFF pill")
            val fill = ColorUtil.lerp(ColorUtil.lerp(Theme.SURFACE, Theme.SURFACE_HOVER, hover), accent or OPAQUE, t)
            if (t > 0.01f) {
                Ui.glow(px + pw / 2.0f, cy, pw * 1.5f, ColorUtil.withAlpha(accent, 0.18f * t))
            }
            Ui.roundRect(px, py, pw, ph, ph / 2.0f, fill)
            if (t < 0.99f) {
                Ui.outline(px, py, pw, ph, ph / 2.0f, 0.7f, ColorUtil.withAlpha(Theme.OUTLINE_HOVER, 1.0f - t))
            }
            val size = max(5.6f, ph * 0.46f)
            val on = t >= 0.5f
            val text = if (on) "ON" else "OFF"
            val color = if (on) {
                ColorUtil.withAlpha(Theme.KNOB, 0.4f + 0.6f * (t - 0.5f) * 2.0f)
            } else {
                ColorUtil.withAlpha(Theme.TEXT_MUTED, 0.4f + 0.6f * (0.5f - t) * 2.0f)
            }
            Ui.textMiddle(text, px + (pw - Ui.widthBold(text, size)) / 2.0f, cy, size, color, true)
        }

        @JvmStatic
        fun drawSwitch(sx: Float, sy: Float, sw: Float, sh: Float, t: Float, accent: Int) {
            Ui.registerControl(sx, sy, sw, sh, "switch")
            val track = ColorUtil.lerp(Theme.TRACK, accent or OPAQUE, t)
            if (t > 0.01f) {
                Ui.glow(sx + sw / 2.0f, sy + sh / 2.0f, sw * 1.6f, ColorUtil.withAlpha(accent, 0.22f * t))
            }
            Ui.roundRect(sx, sy, sw, sh, sh / 2.0f, track)
            val radius = sh / 2.0f - 2.0f
            val knobX = sx + 2.0f + radius + (sw - 4.0f - 2.0f * radius) * t
            Ui.shadow(knobX - radius, sy + 2.0f, radius * 2.0f, radius * 2.0f, radius, 1.5f, 0x55000000)
            Ui.circle(knobX, sy + sh / 2.0f, radius, Theme.KNOB)
        }
    }
}
