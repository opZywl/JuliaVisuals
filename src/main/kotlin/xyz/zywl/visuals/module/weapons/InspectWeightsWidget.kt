/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.weapons

import xyz.zywl.visuals.gui.Theme
import xyz.zywl.visuals.gui.Ui
import xyz.zywl.visuals.gui.widget.Widget
import xyz.zywl.visuals.module.watermark.IslandIcons
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.sound.ModSounds
import xyz.zywl.visuals.sound.Sfx

internal class InspectWeightsWidget(
    private val module: WeaponsModule,
    private val setting: InspectWeightsSetting,
    private val def: WeaponDef
) : Widget() {
    private var rowHover = FloatArray(0)

    override fun height(): Float {
        val n = setting.inspects().size
        return TITLE + (if (n == 0) 16.0f else n.toFloat() * ROW) + 4.0f
    }

    override val isVisible: Boolean
        get() = setting.isVisible

    private fun rowY(i: Int): Float = y + TITLE + i.toFloat() * ROW

    private fun pillsX(): Float = x + w - 81.0f - 26.0f

    override fun render(mx: Float, my: Float, dt: Float, accent: Int) {
        val inspects = setting.inspects()
        if (rowHover.size != inspects.size) rowHover = FloatArray(inspects.size)
        Ui.text(setting.name, x, y + 4.0f, 10.0f, Theme.TEXT)
        val head = "How often"
        Ui.text(head, pillsX() + 39.0f - Ui.width(head, 7.0f) / 2.0f, y + 7.0f, 7.0f, Theme.TEXT_MUTED)
        if (inspects.isEmpty()) {
            Ui.text("This weapon has no inspects.", x, y + TITLE + 2.0f, 8.4f, Theme.TEXT_MUTED)
            return
        }
        for (i in inspects.indices) {
            val id = inspects[i]
            val weight = setting.weight(id)
            val on = weight > 0
            val ry = rowY(i)
            val over = mx >= x && mx < x + w && my >= ry && my < ry + ROW - 3.0f
            rowHover[i] = Easing.approach(rowHover[i], if (over) 1.0f else 0.0f, 16.0f, dt)
            Ui.surface(x, ry, w, 21.0f, 6.0f, ColorUtil.lerp(Theme.SURFACE, Theme.SURFACE_HOVER, rowHover[i]))
            val bx = x + 7.0f
            val by = ry + 10.5f - 5.5f
            if (on) {
                Ui.roundRect(bx, by, 11.0f, 11.0f, 3.0f, accent or -0x1000000)
                Ui.textMiddle("\u2713", bx + 2.0f, by + 5.5f, 8.0f, -1, true)
            } else {
                Ui.outline(bx, by, 11.0f, 11.0f, 3.0f, 1.0f, Theme.OUTLINE_HOVER)
            }
            Ui.textMiddle(Inspects.displayName(id), bx + 18.0f, ry + 10.5f, 8.8f, if (on) Theme.TEXT else Theme.TEXT_DIM, false)
            var px = pillsX()
            val py = ry + 3.0f
            for (k in 1..3) {
                val lit = on && weight == k
                val overPill = mx >= px && mx < px + PILL_W && my >= py && my < py + PILL_H
                if (lit) {
                    Ui.roundRect(px, py, PILL_W, PILL_H, 7.5f, Theme.ACCENT_SOFT)
                    Ui.accentOutline(px, py, PILL_W, PILL_H, 7.5f, 0.9f, accent)
                } else {
                    Ui.roundRect(px, py, PILL_W, PILL_H, 7.5f, if (overPill) Theme.SURFACE_HOVER else Theme.PILL)
                }
                val label = k.toString() + "\u00d7"
                Ui.textMiddle(label, px + 12.0f - Ui.width(label, 7.6f) / 2.0f, py + 7.5f, 7.6f, if (lit) Theme.TEXT else Theme.TEXT_MUTED, lit)
                px += 27.0f
            }
            val playX = x + w - 20.0f
            val pcx = playX + 9.0f
            val pcy = ry + 10.5f
            val overPlay = mx >= playX && mx < x + w && my >= ry && my < ry + ROW - 3.0f
            Ui.circle(pcx, pcy, 6.5f, if (overPlay) Theme.ACCENT_SOFT_HOVER else Theme.PILL)
            IslandIcons.drawPlay(pcx + 0.7f, pcy, 8.4f, if (overPlay) Theme.TEXT else Theme.TEXT_DIM)
        }
    }

    override fun mouseDown(mx: Float, my: Float, button: Int): Boolean {
        if (!contains(mx, my) || button != 0) return false
        val inspects = setting.inspects()
        for (i in inspects.indices) {
            val ry = rowY(i)
            if (my < ry || my >= ry + ROW - 3.0f) continue
            val id = inspects[i]
            if (mx >= x + w - 20.0f) {
                ModSounds.gui(if (module.previewInspect(def, id)) Sfx.CLICK else Sfx.ERROR)
                return true
            }
            val px = pillsX()
            if (mx >= px && mx < px + 81.0f) {
                val k = 1 + ((mx - px) / 27.0f).toInt()
                setting.setWeight(id, Math.min(3, k))
                ModSounds.gui(Sfx.SELECT)
                return true
            }
            val on = setting.weight(id) > 0
            setting.setWeight(id, if (on) 0 else 1)
            ModSounds.gui(if (on) Sfx.TOGGLE_OFF else Sfx.TOGGLE_ON)
            return true
        }
        return true
    }

    override fun tooltip(mx: Float, my: Float): String? {
        if (!contains(mx, my)) return null
        val inspects = setting.inspects()
        for (i in inspects.indices) {
            val ry = rowY(i)
            if (my < ry || my >= ry + ROW - 3.0f) continue
            if (mx >= x + w - 20.0f) return "Plays it in the preview above"
            if (mx >= pillsX() && mx < pillsX() + 81.0f) {
                return "How often it comes up next to the others (Order: Random)"
            }
            return if (setting.weight(inspects[i]) > 0) "Plays: click to leave it out" else "Left out: click to play it again"
        }
        return setting.description
    }

    private companion object {
        const val TITLE = 22.0f
        const val ROW = 24.0f
        const val PILL_W = 24.0f
        const val PILL_H = 15.0f
    }
}
