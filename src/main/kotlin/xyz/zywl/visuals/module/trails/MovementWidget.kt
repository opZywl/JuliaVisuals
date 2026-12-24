/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.trails

import xyz.zywl.visuals.gui.Density
import xyz.zywl.visuals.gui.Theme
import xyz.zywl.visuals.gui.Ui
import xyz.zywl.visuals.gui.widget.ToggleWidget
import xyz.zywl.visuals.gui.widget.Widget
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.sound.ModSounds

internal class MovementWidget(private val module: TrailsModule) : Widget() {
    private val knob = FloatArray(module.movement.size) { -1.0f }
    private val glow = FloatArray(module.movement.size)

    private fun rows(): Int = (module.movement.size + 1) / 2

    private fun columnW(): Float = (w - gap()) / 2.0f

    private fun columnX(column: Int): Float = x + column * (columnW() + gap())

    private fun rowY(row: Int): Float = y + headH() + row * rowH()

    override fun height(): Float = headH() + rows() * rowH() + 3.0f

    override fun render(mx: Float, my: Float, dt: Float, accent: Int) {
        Ui.textMiddle("Movement", x, y + headH() / 2.0f, 10.0f, Theme.TEXT, false)
        val sw = switchW()
        val sh = switchH()
        val ts = if (Density.dense()) 7.6f else 8.4f
        for (i in module.movement.indices) {
            val setting = module.movement[i]
            val cx = columnX(i % 2)
            val cy = rowY(i / 2) + rowH() / 2.0f
            val sx = cx + columnW() - sw
            val sy = cy - sh / 2.0f
            val on = setting.get()
            Ui.textMiddle(
                Ui.ellipsize(setting.name, ts, Math.max(10.0f, sx - cx - 16.0f), false),
                cx + 10.0f, cy, ts, if (on) Theme.TEXT else Theme.TEXT_DIM, false
            )
            val target = if (on) 1.0f else 0.0f
            knob[i] = if (knob[i] < 0.0f) target else Easing.approach(knob[i], target, 18.0f, dt)
            val over = mx >= sx - 4.0f && mx < sx + sw + 4.0f && my >= sy - 3.0f && my < sy + sh + 3.0f
            glow[i] = Easing.approach(glow[i], if (over) 1.0f else 0.0f, 16.0f, dt)
            if (glow[i] > 0.01f) {
                Ui.roundRect(sx - 3.0f, sy - 2.0f, sw + 6.0f, sh + 4.0f, (sh + 4.0f) / 2.0f, ColorUtil.withAlpha(Theme.TEXT, 0.06f * glow[i]))
            }
            ToggleWidget.drawSwitch(sx, sy, sw, sh, knob[i], accent)
        }
    }

    private fun cellAt(mx: Float, my: Float): Int {
        for (i in module.movement.indices) {
            val cx = columnX(i % 2)
            val ry = rowY(i / 2)
            if (mx >= cx && mx < cx + columnW() && my >= ry && my < ry + rowH()) return i
        }
        return -1
    }

    override fun mouseDown(mx: Float, my: Float, button: Int): Boolean {
        if (button != 0 || !contains(mx, my)) return false
        val i = cellAt(mx, my)
        if (i >= 0) {
            val setting = module.movement[i]
            setting.set(!setting.get())
            ModSounds.toggle(setting.get())
        }
        return true
    }

    override fun tooltip(mx: Float, my: Float): String? {
        val i = cellAt(mx, my)
        if (i < 0) return if (contains(mx, my)) "The ways of moving your trail follows" else null
        val setting = module.movement[i]
        return setting.description + if (setting.get()) " (on)" else " (off)"
    }

    private companion object {
        fun headH(): Float = if (Density.dense()) 16.0f else if (Density.compact()) 19.0f else 24.0f

        fun rowH(): Float = if (Density.dense()) 14.0f else if (Density.compact()) 16.0f else 19.0f

        fun switchW(): Float = if (Density.compact()) 20.0f else 24.0f

        fun switchH(): Float = if (Density.compact()) 11.0f else 13.0f

        fun gap(): Float = if (Density.compact()) 14.0f else 20.0f
    }
}
