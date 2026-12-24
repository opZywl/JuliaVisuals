/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.misc

import java.util.Locale
import xyz.zywl.visuals.gui.Density
import xyz.zywl.visuals.gui.Theme
import xyz.zywl.visuals.gui.Ui
import xyz.zywl.visuals.gui.widget.ToggleWidget
import xyz.zywl.visuals.gui.widget.Widget
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.sound.ModSounds

internal class ArmorGridWidget(private val module: MiscModule) : Widget() {
    private val knob = Array(4) { FloatArray(2) { -1.0f } }
    private val glow = Array(4) { FloatArray(2) }

    private fun columnX(who: Int): Float {
        val right = x + w - switchW()
        return if (who == 1) right else right - (if (Density.compact()) 46.0f else 56.0f)
    }

    private fun rowY(piece: Int): Float = y + headH() + piece * rowH()

    private fun noteH(): Float = if (MiscHooks.armorHooked()) 0.0f else 13.0f

    override fun height(): Float = headH() + 4.0f * rowH() + noteH() + 3.0f

    override fun render(mx: Float, my: Float, dt: Float, accent: Int) {
        val sw = switchW()
        val sh = switchH()
        val hy = y + headH() / 2.0f
        val firstColumn = columnX(0) + sw / 2.0f - Ui.width(COLUMNS[0], 7.6f) / 2.0f
        Ui.textMiddle(Ui.ellipsize("Hide Armor", 10.0f, Math.max(10.0f, firstColumn - x - 8.0f), false), x, hy, 10.0f, Theme.TEXT, false)
        for (who in 0 until 2) {
            val cw = Ui.width(COLUMNS[who], 7.6f)
            Ui.textMiddle(COLUMNS[who], columnX(who) + sw / 2.0f - cw / 2.0f, hy, 7.6f, Theme.TEXT_DIM, false)
        }
        val ts = if (Density.dense()) 7.6f else 8.4f
        for (p in 0 until 4) {
            val cy = rowY(p) + rowH() / 2.0f
            val any = module.cell(p, true) || module.cell(p, false)
            val room = columnX(0) - x - 18.0f
            Ui.textMiddle(Ui.ellipsize(MiscModule.PIECES[p], ts, room, false), x + 10.0f, cy, ts, if (any) Theme.TEXT else Theme.TEXT_DIM, false)
            for (who in 0 until 2) {
                val on = module.cell(p, who == 0)
                val target = if (on) 1.0f else 0.0f
                knob[p][who] = if (knob[p][who] < 0.0f) target else Easing.approach(knob[p][who], target, 18.0f, dt)
                val sx = columnX(who)
                val sy = cy - sh / 2.0f
                val over = overSwitch(mx, my, sx, sy, sw, sh)
                glow[p][who] = Easing.approach(glow[p][who], if (over) 1.0f else 0.0f, 16.0f, dt)
                if (glow[p][who] > 0.01f) {
                    Ui.roundRect(sx - 3.0f, sy - 2.0f, sw + 6.0f, sh + 4.0f, (sh + 4.0f) / 2.0f, ColorUtil.withAlpha(Theme.TEXT, 0.06f * glow[p][who]))
                }
                ToggleWidget.drawSwitch(sx, sy, sw, sh, knob[p][who], accent)
            }
        }
        if (!MiscHooks.armorHooked()) {
            val ny = rowY(4) + 2.0f
            Ui.text(Ui.ellipsize("Its game hooks could not be installed here: armor shows as usual.", 7.4f, w, false), x, ny, 7.4f, Theme.DANGER)
        }
    }

    private fun cellAt(mx: Float, my: Float): IntArray? {
        val sw = switchW()
        val sh = switchH()
        for (p in 0 until 4) {
            val cy = rowY(p) + rowH() / 2.0f
            for (who in 0 until 2) {
                val sx = columnX(who)
                val sy = cy - sh / 2.0f
                if (overSwitch(mx, my, sx, sy, sw, sh)) return intArrayOf(p, who)
            }
        }
        return null
    }

    override fun mouseDown(mx: Float, my: Float, button: Int): Boolean {
        if (button != 0 || !contains(mx, my)) return false
        val c = cellAt(mx, my)
        if (c != null) {
            val cell = module.hide[c[0]][c[1]]
            cell.set(!cell.get())
            if (cell.get() && !module.armorOn.get()) module.armorOn.set(true)
            ModSounds.toggle(cell.get())
        }
        return true
    }

    override fun tooltip(mx: Float, my: Float): String? {
        val c = cellAt(mx, my)
        if (c == null) return if (contains(mx, my)) "Hide pieces of armor: only the look, the armor still counts" else null
        val piece = MiscModule.PIECES[c[0]].lowercase(Locale.ROOT)
        val on = module.cell(c[0], c[1] == 0)
        val shown = if (on) "hidden" else "shown"
        return if (c[1] == 0) "Your $piece: $shown (in third person and the inventory)"
        else "Other players' $piece: $shown (on your screen only)"
    }

    companion object {
        private val COLUMNS = arrayOf("Me", "Others")

        private fun headH(): Float = if (Density.dense()) 16.0f else if (Density.compact()) 19.0f else 24.0f

        private fun rowH(): Float = if (Density.dense()) 14.0f else if (Density.compact()) 16.0f else 19.0f

        private fun switchW(): Float = if (Density.compact()) 20.0f else 24.0f

        private fun switchH(): Float = if (Density.compact()) 11.0f else 13.0f

        private fun overSwitch(mx: Float, my: Float, sx: Float, sy: Float, sw: Float, sh: Float): Boolean =
            mx >= sx - 4.0f && mx < sx + sw + 4.0f && my >= sy - 3.0f && my < sy + sh + 3.0f
    }
}
