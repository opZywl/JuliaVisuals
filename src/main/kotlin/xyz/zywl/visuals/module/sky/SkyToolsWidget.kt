/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.sky

import xyz.zywl.visuals.core.ClientClock
import xyz.zywl.visuals.gui.Theme
import xyz.zywl.visuals.gui.Ui
import xyz.zywl.visuals.gui.widget.Pill
import xyz.zywl.visuals.gui.widget.Widget
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.sound.ModSounds
import xyz.zywl.visuals.sound.Sfx

internal class SkyToolsWidget(private val module: SkyModule) : Widget() {
    private val copyPill = Pill()
    private val allPill = Pill()
    private val resetPill = Pill()
    private val pills = arrayOf(copyPill, allPill, resetPill)
    private val values = SkyStyle.values()
    private val chipHover = FloatArray(values.size)
    private var picking = false
    private var pickOpen = 0.0f
    private var armed = 0
    private var armedUntil = 0L
    private var message: String? = null
    private var messageAt = 0L
    private var rowH = ROW

    fun showForTest(copyList: Boolean, armApply: Boolean) {
        picking = copyList
        armed = if (armApply) APPLY else 0
        armedUntil = System.currentTimeMillis() + 60000L
    }

    private fun columns(): Int = ((w + CHIP_GAP) / (MIN_CHIP_W + CHIP_GAP)).toInt().coerceIn(2, 5)

    private fun chipRows(): Int {
        val cols = columns()
        return (values.size - 1 + cols - 1) / cols
    }

    private fun chipsHeight(): Float = chipRows() * CHIP_STRIDE + 4.0f

    private fun showsMessage(): Boolean = message != null && ClientClock.millis() - messageAt < MESSAGE_MS

    override fun height(): Float =
        rowH + chipsHeight() * pickOpen + (if (showsMessage()) MESSAGE_H else 0.0f) + 4.0f

    private fun copyLabel(): String = if (picking) "Close" else "Copy from…"

    private fun allLabel(): String = if (armed == APPLY) "Click again: all ${values.size} skies" else "Apply to all skies"

    private fun resetLabel(): String = if (armed == RESET) "Click again to reset" else "Reset this sky"

    override fun render(mx: Float, my: Float, dt: Float, accent: Int) {
        module.tools = this
        val now = System.currentTimeMillis()
        if (armed != 0 && now > armedUntil) armed = 0
        pickOpen = Easing.approach(pickOpen, if (picking) 1.0f else 0.0f, 14.0f, dt)
        val sky = module.style.get()
        val labels = arrayOf(copyLabel(), allLabel(), resetLabel())
        val widths = FloatArray(labels.size) { Ui.width(labels[it], LABEL) + 20.0f }
        val buttons = widths[0] + widths[1] + widths[2] + 12.0f
        val lead = "Settings of "
        val labelW = Ui.width(lead, LABEL) + Ui.widthBold(sky.displayName(), LABEL) + 14.0f
        val wrap = labelW + buttons + 10.0f > w
        var py = if (wrap) y + ROW else y + 2.0f
        var px = if (wrap) x else x + w - buttons
        for (i in pills.indices) {
            if (wrap && px > x && px + widths[i] > x + w) {
                px = x
                py += 24.0f
            }
            pills[i].layout(px, py, labels[i])
            px += widths[i] + 6.0f
        }
        rowH = if (wrap) py + 20.0f + 6.0f - y else ROW
        val ty = y + 12.0f
        Ui.textMiddle(lead, x, ty, LABEL, Theme.TEXT_DIM, false)
        val nx = x + Ui.width(lead, LABEL)
        Ui.textMiddle(sky.displayName(), nx, ty, LABEL, Theme.TEXT, true)
        if (module.isModified(sky)) {
            val dx = nx + Ui.widthBold(sky.displayName(), LABEL) + 7.0f
            Ui.circle(dx, ty, 2.6f, accent or OPAQUE)
        }
        copyPill.draw(labels[0], mx, my, dt, accent, picking, true)
        allPill.draw(labels[1], mx, my, dt, accent, armed == APPLY, true)
        resetPill.draw(labels[2], mx, my, dt, accent, armed == RESET, true)

        var cy = y + rowH
        if (showsMessage()) {
            Ui.textHeavy(Ui.ellipsizeHeavy(message, 8.2f, w), x, cy + 1.0f, 8.2f, accent or OPAQUE)
            cy += MESSAGE_H
        }
        if (pickOpen > 0.01f) {
            Ui.pushAlpha(pickOpen)
            val cols = columns()
            val chipW = chipWidth(cols)
            var slot = 0
            for (i in values.indices) {
                val s = values[i]
                if (s == sky) continue
                val chx = x + (slot % cols) * (chipW + CHIP_GAP)
                val chy = cy + 2.0f + (slot / cols) * CHIP_STRIDE
                slot++
                val over = picking && mx >= chx && mx < chx + chipW && my >= chy && my < chy + CHIP_H
                chipHover[i] = Easing.approach(chipHover[i], if (over) 1.0f else 0.0f, 16.0f, dt)
                Ui.surface(chx, chy, chipW, CHIP_H, 9.0f, ColorUtil.lerp(Theme.SURFACE, Theme.SURFACE_HOVER, chipHover[i]))
                Ui.gradientH(chx + 5.0f, chy + 5.0f, 8.0f, 8.0f, 4.0f, s.colorA or OPAQUE, s.colorB or OPAQUE)
                val text = ColorUtil.lerp(Theme.TEXT_DIM, Theme.TEXT, 0.35f + 0.65f * chipHover[i])
                Ui.textMiddle(Ui.ellipsize(s.displayName(), 8.2f, chipW - 32.0f, false),
                    chx + 18.0f, chy + 9.0f, 8.2f, text, false)
                if (module.isModified(s)) {
                    Ui.circle(chx + chipW - 8.0f, chy + 9.0f, 2.2f, accent or OPAQUE)
                }
            }
            Ui.popAlpha()
        }
    }

    private fun chipWidth(cols: Int): Float = (w - CHIP_GAP * (cols - 1)) / cols

    private fun chipAt(mx: Float, my: Float): SkyStyle? {
        if (!picking || pickOpen < 0.9f) return null
        val sky = module.style.get()
        val cols = columns()
        val chipW = chipWidth(cols)
        val cy = y + rowH + (if (showsMessage()) MESSAGE_H else 0.0f)
        var slot = 0
        for (s in values) {
            if (s == sky) continue
            val chx = x + (slot % cols) * (chipW + CHIP_GAP)
            val chy = cy + 2.0f + (slot / cols) * CHIP_STRIDE
            slot++
            if (mx >= chx && mx < chx + chipW && my >= chy && my < chy + CHIP_H) return s
        }
        return null
    }

    private fun say(text: String) {
        message = text
        messageAt = ClientClock.millis()
    }

    override fun mouseDown(mx: Float, my: Float, button: Int): Boolean {
        if (!contains(mx, my)) {
            armed = 0
            return false
        }
        if (button != 0) return true
        val sky = module.style.get()
        when {
            copyPill.contains(mx, my) -> {
                picking = !picking
                armed = 0
                ModSounds.gui(Sfx.DROPDOWN)
                return true
            }
            allPill.contains(mx, my) -> {
                if (armed == APPLY) {
                    armed = 0
                    module.applyToAll(sky)
                    say("Every sky now has ${sky.displayName()}'s settings (their own options stay).")
                    ModSounds.gui(Sfx.SUCCESS)
                } else {
                    arm(APPLY)
                }
                return true
            }
            resetPill.contains(mx, my) -> {
                if (armed == RESET) {
                    armed = 0
                    module.resetSky(sky)
                    say("${sky.displayName()} is back to its defaults.")
                    ModSounds.gui(Sfx.SUCCESS)
                } else {
                    arm(RESET)
                }
                return true
            }
        }
        val from = chipAt(mx, my)
        if (from != null) {
            module.copyInto(from, sky)
            picking = false
            armed = 0
            say("${sky.displayName()} now has ${from.displayName()}'s settings (its own options stay).")
            ModSounds.gui(Sfx.SELECT)
            return true
        }
        armed = 0
        return true
    }

    private fun arm(action: Int) {
        armed = action
        armedUntil = System.currentTimeMillis() + ARMED_MS
        ModSounds.gui(Sfx.CONFIRM)
    }

    override fun tooltip(mx: Float, my: Float): String? {
        val sky = module.style.get()
        if (copyPill.contains(mx, my)) {
            return if (picking) "Closes the list of skies"
            else "Gives ${sky.displayName()} another sky's settings: motion, colors, when and where, stars, clouds, music, quality (not a sky's own options)"
        }
        if (allPill.contains(mx, my)) {
            return if (armed == APPLY) "Every sky takes ${sky.displayName()}'s settings (their own options stay)"
            else "Gives every sky ${sky.displayName()}'s settings; click twice"
        }
        if (resetPill.contains(mx, my)) {
            return "Puts ${sky.displayName()} back to its defaults, its own options too; click twice"
        }
        val chip = chipAt(mx, my)
        if (chip != null) {
            val changed = if (module.isModified(chip)) " (changed from its defaults)" else ""
            return "Copy ${chip.displayName()}'s settings into ${sky.displayName()}$changed"
        }
        if (my < y + ROW && module.isModified(sky)) {
            return "${sky.displayName()}'s settings differ from its defaults"
        }
        return null
    }

    private companion object {
        const val ROW = 26.0f
        const val CHIP_H = 18.0f
        const val CHIP_GAP = 5.0f
        const val CHIP_STRIDE = CHIP_H + CHIP_GAP
        const val MIN_CHIP_W = 112.0f
        const val LABEL = 8.8f
        const val MESSAGE_H = 13.0f
        const val ARMED_MS = 3000L
        const val MESSAGE_MS = 4000L
        const val APPLY = 1
        const val RESET = 2
        const val OPAQUE = -16777216
    }
}
