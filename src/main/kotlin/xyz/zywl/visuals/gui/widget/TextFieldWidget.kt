/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.gui.widget

import net.minecraft.client.gui.GuiScreen
import org.lwjgl.input.Keyboard
import xyz.zywl.visuals.gui.Density
import xyz.zywl.visuals.gui.Theme
import xyz.zywl.visuals.gui.Ui
import xyz.zywl.visuals.gui.popup.Popover
import xyz.zywl.visuals.gui.popup.Popovers
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.setting.TextSetting
import xyz.zywl.visuals.sound.ModSounds
import xyz.zywl.visuals.sound.Sfx

class TextFieldWidget(private val setting: TextSetting) : Widget() {
    private var focused = false
    private var allSelected = false
    private var caret = 0.0f
    private var focus = 0.0f
    private var fieldOnly = false

    internal fun fieldOnly(): TextFieldWidget {
        fieldOnly = true
        focused = true
        return this
    }

    private fun fieldH(): Float = if (Density.compact()) Density.control() + 2.0f else 20.0f

    override fun height(): Float = if (Density.compact()) Density.row() else 28.0f

    override val isVisible: Boolean
        get() = setting.isVisible

    private fun fieldW(): Float {
        if (fieldOnly) {
            return w
        }
        return if (Density.compact()) {
            Math.max(90.0f, Math.min(200.0f, w * 0.5f))
        } else {
            Math.max(120.0f, Math.min(260.0f, w * 0.56f))
        }
    }

    private fun fieldX(): Float = x + w - fieldW()

    private fun fieldY(): Float = y + (height() - fieldH()) / 2.0f

    private fun textSize(): Float = if (Density.compact()) Density.small() + 0.4f else 9.0f

    private fun overField(mx: Float, my: Float, fieldH: Float): Boolean =
        mx >= fieldX() && mx < fieldX() + fieldW() && my >= fieldY() && my < fieldY() + fieldH

    override fun render(mx: Float, my: Float, dt: Float, accent: Int) {
        caret += dt
        val fh = fieldH()
        val textSize = textSize()
        animateHover(overField(mx, my, fh), dt)
        focus = Easing.approach(focus, if (focused) 1.0f else 0.0f, 16.0f, dt)
        if (!fieldOnly) {
            val labelSize = Density.text()
            Ui.textMiddle(Ui.ellipsize(setting.label, labelSize, w - fieldW() - 12.0f, false), x, y + height() / 2.0f, labelSize, Theme.TEXT, false)
        }
        val fx = fieldX()
        val fy = fieldY()
        val fw = fieldW()
        Ui.surface(fx, fy, fw, fh, 6.0f, ColorUtil.lerp(Theme.SURFACE, Theme.SURFACE_HOVER, Math.max(hover, focus)))
        if (focus > 0.99f) {
            Ui.accentOutline(fx, fy, fw, fh, 6.0f, 0.9f, accent)
        } else {
            Ui.outline(fx, fy, fw, fh, 6.0f, 0.9f, ColorUtil.lerp(Theme.OUTLINE, accent or OPAQUE, focus))
        }
        val text = setting.get()
        val counter = if (focused) "${text.length}/${setting.maxLength}" else ""
        val counterW = if (counter.isEmpty()) 0.0f else Ui.width(counter, 7.4f) + 6.0f
        val room = fw - 16.0f - counterW
        if (text.isEmpty() && !focused) {
            Ui.textMiddle("Empty", fx + 8.0f, fy + fh / 2.0f, textSize, Theme.TEXT_MUTED, false)
        } else {
            val shown = tail(text, textSize, room)
            if (allSelected && focused && text.isNotEmpty()) {
                Ui.roundRect(fx + 7.0f, fy + 3.0f, Ui.width(shown, textSize) + 2.0f, fh - 6.0f, 2.0f, Theme.ACCENT_SELECTION)
            }
            Ui.textMiddle(shown, fx + 8.0f, fy + fh / 2.0f, textSize, Theme.TEXT, false)
            if (focused && !allSelected && caret % 1.0f < 0.55f) {
                Ui.rect(fx + 8.0f + Ui.width(shown, textSize) + 1.0f, fy + 3.5f, 0.8f, fh - 7.0f, Theme.TEXT)
            }
        }
        if (counter.isNotEmpty()) {
            val counterColor = if (text.length >= setting.maxLength) accent else Theme.TEXT_MUTED
            Ui.textMiddle(counter, fx + fw - 7.0f - Ui.width(counter, 7.4f), fy + fh / 2.0f, 7.4f, counterColor, false)
        }
    }

    override fun mouseDown(mx: Float, my: Float, button: Int): Boolean {
        val inField = overField(mx, my, fieldH())
        if (!contains(mx, my)) {
            return false
        }
        if (button == 1 && !Density.compact() && !fieldOnly) {
            setting.reset()
            ModSounds.gui(Sfx.CLICK)
            return true
        }
        if (button == 0 && (inField || Density.compact() && !fieldOnly)) {
            if (Density.compact() && !fieldOnly && Ui.width(setting.get(), textSize()) > fieldW() - 20.0f) {
                ModSounds.gui(Sfx.DROPDOWN)
                Popovers.open(TextPopover(setting), x, y, w, height())
                return true
            }
            if (!focused) {
                ModSounds.gui(Sfx.CLICK)
            }
            focused = true
            allSelected = false
            caret = 0.0f
            return true
        }
        if (focused) {
            unfocus()
        }
        return false
    }

    override fun keyTyped(c: Char, key: Int): Boolean {
        if (!focused) {
            return false
        }
        caret = 0.0f
        if (key == Keyboard.KEY_ESCAPE || key == Keyboard.KEY_RETURN || key == Keyboard.KEY_NUMPADENTER) {
            unfocus()
            return true
        }
        val text = setting.get()
        if (GuiScreen.isKeyComboCtrlA(key)) {
            allSelected = text.isNotEmpty()
            return true
        }
        if (key == Keyboard.KEY_BACK) {
            setting.set(if (allSelected || text.isEmpty()) "" else text.dropLast(1))
            allSelected = false
            ModSounds.key()
            return true
        }
        val addition = when {
            GuiScreen.isKeyComboCtrlV(key) -> GuiScreen.getClipboardString()
            c >= ' ' && c != '\u007f' -> c.toString()
            else -> return true
        }
        setting.set((if (allSelected) "" else text) + TextSetting.clean(addition, setting.maxLength))
        allSelected = false
        ModSounds.key()
        return true
    }

    override val isFocused: Boolean
        get() = focused

    override fun unfocus() {
        focused = false
        allSelected = false
    }

    override fun tooltip(mx: Float, my: Float): String? {
        if (fieldOnly) {
            return null
        }
        return if (contains(mx, my) && !focused) setting.description else null
    }

    internal class TextPopover(private val setting: TextSetting) : Popover() {
        private val input = TextFieldWidget(setting).fieldOnly()

        init {
            input.appear = 1.0f
        }

        override fun preferredW(): Float = 300.0f

        override fun preferredH(): Float = 26.0f + input.height()

        override fun renderContent(mx: Float, my: Float, dt: Float, accent: Int) {
            Ui.textMiddle(Ui.ellipsize(setting.label, 7.4f, w - PAD * 2.0f, false), x + PAD, y + PAD + 4.0f, 7.4f, Theme.TEXT_MUTED, false)
            input.x = x + PAD
            input.y = y + PAD + 12.0f
            input.w = w - PAD * 2.0f
            input.render(mx, my, dt, accent)
            if (!input.isFocused) {
                Popovers.close(this)
            }
        }

        override fun mouseDown(mx: Float, my: Float, button: Int): Boolean {
            input.mouseDown(mx, my, button)
            return true
        }

        override fun wantsKeys(): Boolean = true

        override fun keyTyped(c: Char, key: Int): Boolean {
            val used = input.keyTyped(c, key)
            if (!input.isFocused) {
                Popovers.close(this)
            }
            return used
        }

        override fun closed() {
            input.unfocus()
        }

        private companion object {
            private const val PAD = 7.0f
        }
    }

    private companion object {
        private const val OPAQUE = 0xFF000000.toInt()
        private const val ELLIPSIS = "…"

        private fun tail(text: String, size: Float, maxWidth: Float): String {
            if (Ui.width(text, size) <= maxWidth) {
                return text
            }
            for (i in 1 until text.length) {
                val clipped = ELLIPSIS + text.substring(i)
                if (Ui.width(clipped, size) <= maxWidth) {
                    return clipped
                }
            }
            return ELLIPSIS
        }
    }
}
