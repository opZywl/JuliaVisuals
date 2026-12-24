/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.gui.widget

import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import org.lwjgl.input.Keyboard
import xyz.zywl.visuals.gui.Density
import xyz.zywl.visuals.gui.Theme
import xyz.zywl.visuals.gui.Ui
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.setting.KeyBindSetting
import xyz.zywl.visuals.sound.ModSounds
import xyz.zywl.visuals.sound.Sfx

class KeyBindWidget(private val setting: KeyBindSetting) : Widget() {
    private var listening = false
    private var listen = 0.0f
    private var pulse = 0.0f
    private var buttonX = 0.0f
    private var buttonY = 0.0f
    private var buttonW = 0.0f
    private var buttonH = 0.0f

    override fun height(): Float = if (Density.compact()) Density.row() else 28.0f

    override val isVisible: Boolean
        get() = setting.isVisible

    override val isFocused: Boolean
        get() = listening

    private fun textSize(): Float = if (Density.compact()) Density.small() + 0.4f else 9.0f

    override fun render(mx: Float, my: Float, dt: Float, accent: Int) {
        val h = height()
        val centerY = y + h / 2.0f
        val keySize = textSize()
        listen = Easing.approach(listen, if (listening) 1.0f else 0.0f, 16.0f, dt)
        pulse += dt
        val key = if (listening) "Press a key\u2026" else setting.keyName()
        buttonH = if (Density.compact()) Density.control() + 1.0f else 20.0f
        buttonW = max(if (Density.compact()) 54.0f else 70.0f, Ui.width(key, keySize) + 18.0f)
        buttonX = x + w - buttonW
        buttonY = centerY - buttonH / 2.0f
        val over = mx >= buttonX && mx < buttonX + buttonW && my >= buttonY && my < buttonY + buttonH
        animateHover(over, dt)
        val conflict = if (listening) null else setting.conflict()
        val note = when {
            listening -> "Esc to cancel \u00b7 Backspace for none"
            conflict != null -> "Also used by $conflict"
            else -> null
        }
        val noteW = if (note == null) 0.0f else min(Ui.width(note, Density.small()), max(0.0f, w * 0.45f))
        val room = w - buttonW - 10.0f - (if (note == null) 0.0f else noteW + 8.0f)
        val labelSize = Density.text()
        Ui.textMiddle(Ui.ellipsize(setting.label, labelSize, room, false), x, centerY, labelSize, Theme.TEXT, false)
        if (note != null) {
            val shownNote = Ui.ellipsize(note, Density.small(), noteW, false)
            Ui.textMiddle(shownNote, buttonX - 8.0f - Ui.width(shownNote, Density.small()), centerY, Density.small(), if (conflict != null) Theme.DANGER else Theme.TEXT_MUTED, false)
        }
        Ui.registerControl(buttonX, buttonY, buttonW, buttonH, "key " + setting.label)
        val glow = if (listening) 0.55f + 0.45f * sin(pulse.toDouble() * 6.0).toFloat() else 0.0f
        Ui.surface(buttonX, buttonY, buttonW, buttonH, buttonH / 2.0f, ColorUtil.lerp(ColorUtil.lerp(Theme.SURFACE, Theme.SURFACE_HOVER, hover), Theme.ACCENT_SOFT, listen))
        if (listen > 0.5f) {
            Ui.accentOutline(buttonX, buttonY, buttonW, buttonH, buttonH / 2.0f, 1.0f, ColorUtil.lerp(Theme.ACCENT, Theme.ACCENT_HOVER, glow))
        } else {
            Ui.outline(buttonX, buttonY, buttonW, buttonH, buttonH / 2.0f, 0.8f, if (conflict != null) Theme.DANGER else Theme.OUTLINE)
        }
        val keyColor = when {
            listening -> Theme.TEXT
            setting.keyCode == 0 -> Theme.TEXT_MUTED
            else -> ColorUtil.lerp(Theme.TEXT_DIM, Theme.TEXT, 0.5f + 0.5f * hover)
        }
        Ui.textMiddle(key, buttonX + (buttonW - Ui.width(key, keySize)) / 2.0f, centerY, keySize, keyColor, false)
    }

    override fun mouseDown(mx: Float, my: Float, button: Int): Boolean {
        if (!contains(mx, my)) {
            unfocus()
            return false
        }
        if (listening) {
            listening = false
            if (button >= 2) {
                setting.set(button - 100)
                ModSounds.gui(Sfx.SUCCESS)
            } else {
                ModSounds.gui(Sfx.CLICK)
            }
            return true
        }
        if (button == 1 && !Density.compact()) {
            setting.reset()
            ModSounds.gui(Sfx.CLICK)
            return true
        }
        if (button == 0) {
            listening = true
            pulse = 0.0f
            ModSounds.gui(Sfx.CLICK)
            return true
        }
        return false
    }

    override fun keyTyped(c: Char, key: Int): Boolean {
        if (!listening) {
            return false
        }
        listening = false
        if (key == Keyboard.KEY_ESCAPE || key == 0 && c == '\u0000') {
            ModSounds.gui(Sfx.CLICK)
            return true
        }
        if (key == Keyboard.KEY_BACK || key == Keyboard.KEY_DELETE) {
            setting.set(0)
            ModSounds.gui(Sfx.CLICK)
            return true
        }
        setting.set(if (key == 0) c.code + 256 else key)
        ModSounds.gui(Sfx.SUCCESS)
        return true
    }

    override fun unfocus() {
        listening = false
    }

    fun listeningForTest(): Boolean = listening

    override fun tooltip(mx: Float, my: Float): String? {
        if (!contains(mx, my)) {
            return null
        }
        if (mx >= buttonX) {
            if (listening) {
                return "Press the key (or a mouse button: middle, back, forward)"
            }
            return "Click, then press a key: also in Options \u203a Controls (" + setting.label + ")"
        }
        return setting.description
    }
}
