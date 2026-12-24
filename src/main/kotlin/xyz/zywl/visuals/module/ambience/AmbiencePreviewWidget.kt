/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.ambience

import xyz.zywl.visuals.gui.MenuMemory
import xyz.zywl.visuals.gui.Ui
import xyz.zywl.visuals.gui.widget.Pill
import xyz.zywl.visuals.gui.widget.Widget
import xyz.zywl.visuals.sound.ModSounds
import xyz.zywl.visuals.sound.Sfx

internal class AmbiencePreviewWidget(
    private val module: AmbienceModule,
    private val type: AmbientStyle,
) : Widget() {
    private val pills = Array(BUTTONS.size) { Pill() }
    private var day = MenuMemory.previewDay(module.id)
    private var buttonsH = 20.0f

    private fun stageH(): Float = Math.max(96.0f, Math.min(230.0f, Math.round(w * 0.42f).toFloat()))

    override fun height(): Float = stageH() + 6.0f + buttonsH + 2.0f

    override fun render(mx: Float, my: Float, dt: Float, accent: Int) {
        lastShown = this
        val sx = x
        val sy = y
        val sw = w
        val sh = stageH()
        val style = module.style(type)
        if (!Ui.clippedOut(sx, sy, sw, sh)) {
            val tex = module.previews.drawBig(type, Math.max(16, Math.round(sw * Ui.px)),
                Math.max(16, Math.round(sh * Ui.px)), day)
            if (tex > 0) {
                Ui.roundedImage(tex, sx, sy, sw, sh, RADIUS, 0.0f, 1.0f, 1.0f, 0.0f, -1)
            } else {
                Ui.gradientV(sx, sy, sw, sh, RADIUS, if (day) -13873268 else -15723493, if (day) -12820940 else -15065305)
            }
            Ui.outline(sx, sy, sw, sh, RADIUS, 0.8f, 0x24FFFFFF)
        }

        note(style)?.let { note ->
            val ns = 7.4f
            val nw = Ui.width(note, ns) + 12.0f
            Ui.roundRect(sx + 6.0f, sy + 6.0f, nw, 13.0f, 6.5f, -1610612736)
            Ui.textMiddle(note, sx + 12.0f, sy + 12.5f, ns, -251658241, false)
        }

        var tx = x
        var ty = y + sh + 6.0f
        for (i in BUTTONS.indices) {
            val tw = Ui.width(BUTTONS[i], 8.8f) + 20.0f
            if (tx > x && tx + tw > x + w) {
                tx = x
                ty += 25.0f
            }
            pills[i].layout(tx, ty, BUTTONS[i])
            val on = (i == 0 && !day) || (i == 1 && day)
            pills[i].draw(BUTTONS[i], mx, my, dt, accent, on, true)
            tx += tw + 5.0f
        }
        buttonsH = ty - (y + sh + 6.0f) + 20.0f
    }

    private fun note(style: AmbientStyleBase): String? {
        if (!style.isOn() || !module.isEnabled) {
            return if (module.isEnabled) "Switched off: its switch is in the header" else "Ambience is off"
        }
        return if (style.time.get() == AmbientStyleBase.TimeRule.NIGHT && day) "Night only: it hides by day" else null
    }

    override fun mouseDown(mx: Float, my: Float, button: Int): Boolean {
        if (button != 0 || !contains(mx, my)) return false
        for (i in BUTTONS.indices) {
            if (!pills[i].contains(mx, my)) continue
            press(i)
            ModSounds.gui(Sfx.CLICK)
            return true
        }
        return true
    }

    fun press(i: Int) {
        if (i < 2) {
            day = i == 1
            MenuMemory.previewDay(module.id, day)
        } else {
            module.previews.gust()
        }
    }

    fun dayForTest(): Boolean = day

    override fun tooltip(mx: Float, my: Float): String? {
        for (i in BUTTONS.indices) {
            if (!pills[i].contains(mx, my)) continue
            return when (i) {
                0 -> "A dark backdrop, so the effect shows clearly (night-only styles as at night)"
                1 -> "The preview by day, to check its colors in daylight (night-only styles hide, as by day)"
                else -> "A gust of the shared wind now: everything it carries speeds up, and Wind sends a bunch of streaks"
            }
        }
        return if (my < y + stageH()) "${type.displayName()} as it looks with its settings now" else null
    }

    companion object {
        private val BUTTONS = arrayOf("Dark", "Day", "Gust")
        private const val RADIUS = 8.0f

        @JvmField var lastShown: AmbiencePreviewWidget? = null
    }
}
