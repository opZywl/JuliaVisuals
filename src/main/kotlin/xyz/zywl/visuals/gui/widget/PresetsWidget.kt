/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.gui.widget

import net.minecraft.client.gui.GuiScreen
import xyz.zywl.visuals.core.ClientClock
import xyz.zywl.visuals.gui.Theme
import xyz.zywl.visuals.gui.Ui
import xyz.zywl.visuals.gui.search.SearchList
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.setting.PresetSetting
import xyz.zywl.visuals.sound.ModSounds
import xyz.zywl.visuals.sound.Sfx

class PresetsWidget(private val setting: PresetSetting) : Widget(), SearchList {
    private val chipX = FloatArray(MAX_CHIPS)
    private val chipY = FloatArray(MAX_CHIPS)
    private val chipW = FloatArray(MAX_CHIPS)
    private val chipHover = FloatArray(MAX_CHIPS)
    private var chipCount = 0
    private var chipsH = CHIP_H
    private val applyButton = Pill()
    private val saveButton = Pill()
    private val copyButton = Pill()
    private val pasteButton = Pill()
    private var removeArmed: String? = null
    private var removeUntil = 0L
    private var status: String? = null
    private var statusUntil = 0L

    override fun height(): Float = chipsH + 10.0f + 24.0f + 26.0f + 6.0f

    override val isVisible: Boolean
        get() = setting.isVisible

    private fun layout(chips: List<PresetSetting.Chip>, custom: Boolean) {
        var cx = x
        var cy = y
        chipCount = Math.min(MAX_CHIPS - 1, chips.size)
        for (i in 0..chipCount) {
            val isCustom = i == chipCount
            if (isCustom && !custom) {
                break
            }
            val cw = if (isCustom) {
                Ui.width(CUSTOM_LABEL, TEXT) + 22.0f
            } else {
                val chip = chips[i]
                chipWidth(chip) + (if (chip.removable) 12.0f else 0.0f)
            }
            if (cx > x && cx + cw > x + w) {
                cx = x
                cy += CHIP_H + GAP
            }
            chipX[i] = cx
            chipY[i] = cy
            chipW[i] = cw
            cx += cw + GAP
        }
        chipsH = cy - y + CHIP_H
    }

    private fun overChip(i: Int, mx: Float, my: Float): Boolean =
        mx >= chipX[i] && mx < chipX[i] + chipW[i] && my >= chipY[i] && my < chipY[i] + CHIP_H

    override fun render(mx: Float, my: Float, dt: Float, accent: Int) {
        val chips = setting.chips()
        val current = setting.current()
        val custom = PresetSetting.CUSTOM == current
        layout(chips, custom)
        val now = System.currentTimeMillis()
        if (now > removeUntil) {
            removeArmed = null
        }
        var shown: PresetSetting.Chip? = null
        for (i in 0..chipCount) {
            val isCustom = i == chipCount
            if (isCustom && !custom) {
                break
            }
            val chip = if (isCustom) null else chips[i]
            val selected = chip == null || chip.id == current
            if (selected && chip != null) {
                shown = chip
            }
            val over = overChip(i, mx, my)
            chipHover[i] = Easing.approach(chipHover[i], if (over) 1.0f else 0.0f, 16.0f, dt)
            val cx = chipX[i]
            val cy = chipY[i]
            val cw = chipW[i]
            if (selected) {
                Ui.glow(cx + cw / 2.0f, cy + 11.0f, cw * 1.1f, ColorUtil.withAlpha(accent, 0.14f))
                Ui.roundRect(cx, cy, cw, CHIP_H, 11.0f, Theme.ACCENT_SOFT)
                Ui.accentOutline(cx, cy, cw, CHIP_H, 11.0f, 1.0f, accent)
            } else {
                Ui.surface(cx, cy, cw, CHIP_H, 11.0f, ColorUtil.lerp(Theme.SURFACE, Theme.SURFACE_HOVER, chipHover[i]))
            }
            val textColor = if (selected) Theme.TEXT else ColorUtil.lerp(Theme.TEXT_DIM, Theme.TEXT, chipHover[i])
            if (chip == null) {
                Ui.textMiddle(CUSTOM_LABEL, cx + 11.0f, cy + 11.0f, TEXT, textColor, true)
                continue
            }
            Pill.dot(cx + 12.0f, cy + 11.0f, 4.2f, chip.colorA, chip.colorB, chip.mode)
            Ui.textMiddle(chip.name, cx + 22.0f, cy + 11.0f, TEXT, textColor, selected)
            val armed = chip.id == removeArmed
            if (!chip.removable || !(chipHover[i] > 0.01f) && !armed) {
                continue
            }
            val rx = cx + cw - 12.0f
            val ry = cy + 11.0f
            Ui.circle(rx, ry, 5.5f, if (armed) Theme.DANGER else ColorUtil.withAlpha(Theme.TEXT_MUTED, 0.35f * chipHover[i]))
            Ui.textMiddle(CROSS, rx - Ui.width(CROSS, 8.6f) / 2.0f, ry - 0.5f, 8.6f, if (armed) WHITE else Theme.TEXT_DIM, false)
        }
        val rowY = y + chipsH + 10.0f
        if (shown != null) {
            Pill.dot(x + 7.0f, rowY + 10.0f, 5.5f, shown.colorA, shown.colorB, shown.mode)
            val label = Ui.ellipsize("Suggested color of " + shown.name, 8.6f, w - 170.0f, false)
            Ui.textMiddle(label, x + 18.0f, rowY + 10.0f, 8.6f, Theme.TEXT_DIM, false)
            val applyLabel = "Apply suggested color"
            applyButton.layout(x + w - (Ui.width(applyLabel, Pill.TEXT) + 20.0f), rowY, applyLabel)
            applyButton.draw(applyLabel, mx, my, dt, accent, true, true)
        } else {
            applyButton.w = 0.0f
            Ui.textMiddle("Custom: your own mix of settings", x, rowY + 10.0f, 8.6f, Theme.TEXT_MUTED, false)
        }
        val by = rowY + 26.0f
        var bx = x
        bx += saveButton.layout(bx, by, SAVE_LABEL) + GAP
        bx += copyButton.layout(bx, by, COPY_LABEL) + GAP
        pasteButton.layout(bx, by, PASTE_LABEL)
        saveButton.draw(SAVE_LABEL, mx, my, dt, accent, false, true)
        copyButton.draw(COPY_LABEL, mx, my, dt, accent, false, true)
        pasteButton.draw(PASTE_LABEL, mx, my, dt, accent, false, true)
        val clock = ClientClock.millis()
        val message = status
        if (message != null && clock < statusUntil) {
            val fade = Easing.clamp01((statusUntil - clock).toFloat() / 400.0f)
            val sx = pasteButton.x + pasteButton.w + 10.0f
            Ui.pushAlpha(fade)
            Ui.textMiddleHeavy(Ui.ellipsizeHeavy(message, 8.4f, x + w - sx), sx, by + 10.0f, 8.4f, accent or OPAQUE)
            Ui.popAlpha()
        }
    }

    private fun say(message: String) {
        status = message
        statusUntil = ClientClock.millis() + 3200L
    }

    override fun mouseDown(mx: Float, my: Float, button: Int): Boolean {
        if (!contains(mx, my)) {
            return false
        }
        val chips = setting.chips()
        for (i in 0 until Math.min(chipCount, chips.size)) {
            if (!overChip(i, mx, my)) {
                continue
            }
            val chip = chips[i]
            if (button == 1) {
                GuiScreen.setClipboardString(setting.codeOf(chip.id))
                say("Code of ${chip.name} copied")
                ModSounds.gui(Sfx.SUCCESS)
            } else if (button == 0 && chip.removable && mx >= chipX[i] + chipW[i] - 20.0f) {
                if (chip.id == removeArmed) {
                    setting.remove(chip.id)
                    removeArmed = null
                    say("Removed ${chip.name}")
                    ModSounds.gui(Sfx.CLICK)
                } else {
                    removeArmed = chip.id
                    removeUntil = System.currentTimeMillis() + 3000L
                    say("Click $CROSS again to remove ${chip.name}")
                    ModSounds.gui(Sfx.CONFIRM)
                }
            } else if (button == 0) {
                setting.apply(chip.id)
                ModSounds.gui(Sfx.SUCCESS)
            }
            return true
        }
        if (button != 0) {
            return true
        }
        when {
            applyButton.w > 0.0f && applyButton.contains(mx, my) -> {
                setting.applySuggestedColor(setting.current())
                say("Colors set to the suggestion")
                ModSounds.gui(Sfx.SUCCESS)
            }
            saveButton.contains(mx, my) -> {
                val id = setting.saveCurrent()
                say("Saved as \"${id.substring(PresetSetting.USER.length)}\"")
                ModSounds.gui(Sfx.SUCCESS)
            }
            copyButton.contains(mx, my) -> {
                GuiScreen.setClipboardString(setting.exportCode())
                say("Preset code copied")
                ModSounds.gui(Sfx.SUCCESS)
            }
            pasteButton.contains(mx, my) -> {
                val result = setting.importCode(GuiScreen.getClipboardString())
                say(result)
                ModSounds.gui(if (result.startsWith("Added")) Sfx.SUCCESS else Sfx.ERROR)
            }
        }
        return true
    }

    override fun searchItems(out: SearchList.Items) {
        for (chip in setting.chips()) {
            out.item(chip.id, chip.name, chip.description, "preset")
        }
    }

    override fun searchFilter(keys: Set<Any>?) {
    }

    override fun reveal(key: Any?): Float {
        val chips = setting.chips()
        for (i in 0 until Math.min(chipCount, chips.size)) {
            if (chips[i].id == key) {
                return chipY[i] - y
            }
        }
        return 0.0f
    }

    override fun revealHeight(key: Any?): Float = CHIP_H

    override fun searchVersion(): Int {
        var version = 1
        for (chip in setting.chips()) {
            version = version * 31 + chip.id.hashCode()
        }
        return version
    }

    override fun tooltip(mx: Float, my: Float): String? {
        if (!contains(mx, my)) {
            return null
        }
        val chips = setting.chips()
        for (i in 0 until Math.min(chipCount, chips.size)) {
            if (overChip(i, mx, my)) {
                return "${chips[i].description}  (right-click: copy code)"
            }
        }
        return when {
            applyButton.w > 0.0f && applyButton.contains(mx, my) -> "Sets the glow color to this preset's suggestion"
            saveButton.contains(mx, my) -> "Keeps the current settings (and colors) as a preset of your own"
            copyButton.contains(mx, my) -> "Copies the current settings as a short code to share"
            pasteButton.contains(mx, my) -> "Adds the preset whose code is on the clipboard"
            else -> null
        }
    }

    private companion object {
        private const val CHIP_H = 22.0f
        private const val GAP = 6.0f
        private const val TEXT = 9.0f
        private const val MAX_CHIPS = 64
        private const val CUSTOM_LABEL = "Custom"
        private const val SAVE_LABEL = "Save as preset"
        private const val COPY_LABEL = "Copy code"
        private const val PASTE_LABEL = "Paste code"
        private const val CROSS = "×"
        private const val WHITE = -1
        private const val OPAQUE = 0xFF000000.toInt()

        private fun chipWidth(chip: PresetSetting.Chip): Float = 24.0f + Ui.width(chip.name, TEXT) + 10.0f
    }
}
