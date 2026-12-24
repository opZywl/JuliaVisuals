/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.gui

import java.util.IdentityHashMap
import java.util.Locale
import xyz.zywl.visuals.gui.popup.Popover
import xyz.zywl.visuals.gui.popup.Popovers
import xyz.zywl.visuals.module.Module
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.sound.ModSounds
import xyz.zywl.visuals.sound.Sfx

@JvmSuppressWildcards
internal class SectionsPopover(
    private val host: Host,
    modules: List<Module>,
) : Popover() {
    private val rows = ArrayList<Any>()
    private val anim = IdentityHashMap<Module, FloatArray>()

    init {
        for (category in SectionCategories.NAMES) {
            val members = SectionCategories.`in`(category, modules)
            if (members.isEmpty()) continue
            rows.add(category)
            rows.addAll(members)
        }
    }

    protected override fun preferredW(): Float = 210.0f

    protected override fun preferredH(): Float {
        var height = PAD * 2.0f
        for (entry in rows) height += if (entry is Module) row() else TITLE_H
        return height
    }

    private fun dotX(): Float = x + w - PAD - 10.0f

    private fun onDot(mx: Float, my: Float, rowY: Float): Boolean =
        Math.abs(mx - dotX()) <= 8.0f && my >= rowY && my < rowY + row()

    protected override fun renderContent(mx: Float, my: Float, dt: Float, accent: Int) {
        var ry = y + PAD
        val textSize = Density.text()
        val small = Density.small()
        val shown = host.shown()
        for (entry in rows) {
            if (entry !is Module) {
                val label = (entry as String).uppercase(Locale.ROOT)
                Ui.textMiddle(label, x + PAD + 6.0f, ry + TITLE_H / 2.0f + 1.0f, 6.6f, Theme.TEXT_MUTED, true)
                ry += TITLE_H
                continue
            }
            val rh = row()
            val cy = ry + rh / 2.0f
            val over = mx >= x && mx < x + w && my >= ry && my < ry + rh
            val dot = over && onDot(mx, my, ry)
            val a = anim.getOrPut(entry) { FloatArray(2) }
            a[0] = Easing.approach(a[0], if (over && !dot) 1.0f else 0.0f, 18.0f, dt)
            a[1] = Easing.approach(a[1], if (dot) 1.0f else 0.0f, 18.0f, dt)
            val selected = entry === shown
            if (selected) {
                Ui.roundRect(x + PAD, ry + 1.0f, w - PAD * 2.0f, rh - 2.0f, 5.0f, Theme.ACCENT_SOFT)
            } else if (a[0] > 0.01f) {
                Ui.roundRect(x + PAD, ry + 1.0f, w - PAD * 2.0f, rh - 2.0f, 5.0f, ColorUtil.mulAlpha(Theme.SURFACE_HOVER, a[0]))
            }
            val iconColor = if (selected) accent else ColorUtil.lerp(Theme.TEXT_MUTED, Theme.TEXT_DIM, 0.4f + 0.6f * a[0])
            MenuIcons.section(entry.id, x + PAD + 11.0f, cy, Math.min(10.0f, rh * 0.5f), iconColor)
            val tx = x + PAD + 22.0f
            val room = dotX() - 10.0f - tx
            val name = Ui.ellipsize(entry.name, textSize, room * 0.62f, selected)
            val textColor = if (selected) Theme.TEXT else ColorUtil.lerp(Theme.TEXT_DIM, Theme.TEXT, a[0])
            Ui.textMiddle(name, tx, cy, textSize, textColor, selected)
            val summary = entry.summary()
            if (summary != null) {
                val sx = tx + (if (selected) Ui.widthBold(name, textSize) else Ui.width(name, textSize)) + 6.0f
                Ui.textMiddle(Ui.ellipsize(summary, small, dotX() - 10.0f - sx, false),
                    sx, cy, small, Theme.TEXT_MUTED, false)
            }
            ZywlScreen.navDot(dotX(), cy, entry.isEnabled, a[1], accent, if (Density.compact()) 2.4f else 2.8f)
            ry += rh
        }
    }

    private fun at(mx: Float, my: Float): Hit? {
        if (mx < x || mx >= x + w) return null
        var ry = y + PAD
        for (entry in rows) {
            val rh = if (entry is Module) row() else TITLE_H
            if (entry is Module && my >= ry && my < ry + rh) return Hit(entry, onDot(mx, my, ry))
            ry += rh
        }
        return null
    }

    override fun mouseDown(mx: Float, my: Float, button: Int): Boolean {
        val hit = at(mx, my)
        if (hit == null || button != 0) return true
        val module = hit.module
        if (hit.dot) {
            module.isEnabled = !module.isEnabled
            ModSounds.toggle(module.isEnabled)
            return true
        }
        if (module !== host.shown()) ModSounds.gui(Sfx.SECTION)
        Popovers.close(this)
        host.open(module)
        return true
    }

    override fun tooltip(mx: Float, my: Float): String? {
        val hit = at(mx, my) ?: return null
        val module = hit.module
        return if (hit.dot) "Turn ${module.name}" + (if (module.isEnabled) " off" else " on")
        else module.description
    }

    fun rowForTest(id: String, dot: Boolean): FloatArray? {
        var ry = y + PAD
        for (entry in rows) {
            val rh = if (entry is Module) row() else TITLE_H
            if (entry is Module && entry.id == id) {
                return floatArrayOf(if (dot) dotX() else x + PAD + 40.0f, ry + rh / 2.0f)
            }
            ry += rh
        }
        return null
    }

    interface Host {
        fun open(module: Module)

        fun shown(): Module?
    }

    private class Hit(val module: Module, val dot: Boolean)

    private companion object {
        const val PAD = 5.0f
        const val TITLE_H = 13.0f

        fun row(): Float = Math.max(17.0f, Density.row())
    }
}
