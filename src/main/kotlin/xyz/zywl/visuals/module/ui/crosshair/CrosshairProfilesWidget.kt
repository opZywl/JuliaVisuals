/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.ui.crosshair

import net.minecraft.client.gui.GuiScreen
import net.minecraft.client.settings.GameSettings
import xyz.zywl.visuals.core.Keybinds
import xyz.zywl.visuals.gui.Theme
import xyz.zywl.visuals.gui.Ui
import xyz.zywl.visuals.gui.widget.Pill
import xyz.zywl.visuals.module.ui.RowWidget
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.sound.ModSounds
import xyz.zywl.visuals.sound.Sfx

internal class CrosshairProfilesWidget(private val element: CrosshairElement) : RowWidget() {
    private val save = Pill()
    private val copy = Pill()
    private val paste = Pill()
    private var hovers = FloatArray(0)
    private var chipX = FloatArray(0)
    private var chipY = FloatArray(0)
    private var chipW = FloatArray(0)
    private var buttonsY = 0.0f
    private var messageY = 0.0f

    private fun layoutChips(): Float {
        val names = element.profiles.names()
        if (chipX.size != names.size) {
            chipX = FloatArray(names.size)
            chipY = FloatArray(names.size)
            chipW = FloatArray(names.size)
            hovers = FloatArray(names.size)
        }
        var cx = x
        var cy = y
        for (i in names.indices) {
            val cw = Ui.width(names[i], TEXT) + 34.0f
            if (cx > x && cx + cw > x + w) {
                cx = x
                cy += 25.0f
            }
            chipX[i] = cx
            chipY[i] = cy
            chipW[i] = cw
            cx += cw + GAP
        }
        return if (names.isEmpty()) 14.0f else cy - y + CHIP_H
    }

    override fun height(): Float = layoutChips() + 8.0f + CHIP_H + GAP + 26.0f

    override fun render(mx: Float, my: Float, dt: Float, accent: Int) {
        val profiles = element.profiles
        val names = profiles.names()
        val chipsH = layoutChips()
        if (names.isEmpty()) {
            Ui.text("No profiles yet: Save keeps the whole setup, situational crosshairs included.", x, y + 2.0f, 8.0f, Theme.TEXT_MUTED)
        }
        val active = profiles.active()
        val modified = profiles.modified()
        for (i in names.indices) {
            val over = overChip(i, mx, my)
            hovers[i] = Easing.approach(hovers[i], if (over) 1.0f else 0.0f, 16.0f, dt)
            val on = i == active
            if (on) {
                Ui.roundRect(chipX[i], chipY[i], chipW[i], CHIP_H, 10.0f, ColorUtil.lerp(Theme.ACCENT_SOFT, Theme.ACCENT_SOFT_HOVER, hovers[i]))
                Ui.accentOutline(chipX[i], chipY[i], chipW[i], CHIP_H, 10.0f, 0.9f, accent)
            } else {
                Ui.surface(chipX[i], chipY[i], chipW[i], CHIP_H, 10.0f, ColorUtil.lerp(Theme.SURFACE, Theme.SURFACE_HOVER, hovers[i]))
            }
            val labelColor = if (on) Theme.TEXT else ColorUtil.lerp(Theme.TEXT_DIM, Theme.TEXT, hovers[i])
            Ui.textMiddle(names[i], chipX[i] + 10.0f, chipY[i] + 10.0f, TEXT, labelColor, on)
            val right = chipX[i] + chipW[i] - 12.0f
            if (hovers[i] > 0.05f) {
                Ui.textMiddle("×", right - 2.0f, chipY[i] + 10.0f - 0.5f, 10.0f, ColorUtil.withAlpha(ERROR, hovers[i]), true)
            } else if (on && modified) {
                Ui.circle(right, chipY[i] + 10.0f, 2.6f, accent)
            }
        }
        buttonsY = y + chipsH + 8.0f
        var bx = x
        bx += pill(save, "Save", bx, buttonsY, mx, my, dt, accent, true) + GAP
        bx += pill(copy, "Copy Code", bx, buttonsY, mx, my, dt, accent, false) + GAP
        pill(paste, "Paste Code", bx, buttonsY, mx, my, dt, accent, false)
        val ty = buttonsY + CHIP_H + GAP
        messageY = ty
        val msg = profiles.message()
        if (msg != null) {
            Ui.text(Ui.ellipsize(msg, 8.0f, w, false), x, ty, 8.0f, if (profiles.messageIsError()) ERROR else Theme.TEXT_DIM)
        }
        val key = Keybinds.nextCrosshairProfile?.keyCode ?: 0
        val keyName = if (key == 0) "not bound" else GameSettings.getKeyDisplayString(key)
        Ui.text("Next crosshair profile: $keyName (Options → Controls → Julia)", x, ty + LINE, 8.0f, Theme.TEXT_MUTED)
    }

    private fun overChip(i: Int, mx: Float, my: Float): Boolean =
        mx >= chipX[i] && mx < chipX[i] + chipW[i] && my >= chipY[i] && my < chipY[i] + CHIP_H

    private fun chipAt(mx: Float, my: Float): Int {
        for (i in chipX.indices) {
            if (overChip(i, mx, my)) return i
        }
        return -1
    }

    override fun mouseDown(mx: Float, my: Float, button: Int): Boolean {
        if (button != 0 || !contains(mx, my)) return false
        val profiles = element.profiles
        val i = chipAt(mx, my)
        when {
            i >= 0 -> {
                if (mx >= chipX[i] + chipW[i] - 20.0f) {
                    profiles.delete(i)
                    ModSounds.gui(Sfx.TOGGLE_OFF)
                } else {
                    profiles.load(i)
                    ModSounds.gui(Sfx.SELECT)
                }
            }
            save.contains(mx, my) -> {
                profiles.save(profiles.nameSetting().get())
                ModSounds.gui(Sfx.SUCCESS)
            }
            copy.contains(mx, my) -> {
                val code = profiles.exportCode()
                GuiScreen.setClipboardString(code)
                ModSounds.gui(Sfx.CLICK)
                element.profiles.sayCopied(code.length)
            }
            paste.contains(mx, my) -> {
                profiles.importCode(GuiScreen.getClipboardString(), false)
                ModSounds.gui(if (profiles.messageIsError()) Sfx.ERROR else Sfx.SUCCESS)
            }
        }
        return true
    }

    override fun tooltip(mx: Float, my: Float): String? {
        val i = chipAt(mx, my)
        if (i >= 0) return if (mx >= chipX[i] + chipW[i] - 20.0f) "Delete this profile" else "Load this profile"
        if (save.contains(mx, my)) return "Saves the whole setup as a profile (the name above; a profile with that name is updated)"
        if (copy.contains(mx, my)) return "Copies the whole setup as a code to share"
        if (paste.contains(mx, my)) return "Loads a crosshair code from the clipboard"
        val msg = element.profiles.message()
        if (msg != null && my >= messageY - 2.0f && my < messageY + LINE - 2.0f && Ui.width(msg, 8.0f) > w) {
            return msg
        }
        return null
    }

    private companion object {
        const val CHIP_H = 20.0f
        const val GAP = 6.0f
        const val TEXT = 8.8f
        const val LINE = 13.0f
        const val ERROR = -34182

        fun pill(pill: Pill, label: String, x: Float, y: Float, mx: Float, my: Float, dt: Float, accent: Int, main: Boolean): Float {
            val width = pill.layout(x, y, label)
            pill.draw(label, mx, my, dt, accent, main, true)
            return width
        }
    }
}
