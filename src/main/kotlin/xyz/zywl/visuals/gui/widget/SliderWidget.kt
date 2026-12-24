/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.gui.widget

import java.util.Locale
import net.minecraft.client.gui.GuiScreen
import org.lwjgl.input.Keyboard
import xyz.zywl.visuals.gui.Density
import xyz.zywl.visuals.gui.Theme
import xyz.zywl.visuals.gui.Ui
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.setting.SliderSetting
import xyz.zywl.visuals.sound.ModSounds
import xyz.zywl.visuals.sound.Sfx

class SliderWidget(val setting: SliderSetting) : Widget() {
    private var shownLabel = ""
    private var shown = -1.0f
    private var active = 0.0f
    private var dragging = false
    private val preview = PreviewButton()
    private var typed: String? = null
    private var caret = 0.0f
    private var valueHover = 0.0f

    override fun height(): Float = if (Density.compact()) Density.row() else 36.0f

    override val isVisible: Boolean
        get() = setting.isVisible

    private fun trackX(): Float = if (Density.compact()) x + w - trackW() else x

    private fun trackW(): Float = if (Density.compact()) Math.max(56.0f, Math.min(150.0f, w * 0.38f)) else w

    private fun trackY(): Float = if (Density.compact()) y + height() / 2.0f else y + 25.0f

    fun fillMiddleForCheck(): FloatArray = floatArrayOf(trackX() + trackW() * Math.max(0.0f, shown) / 2.0f, trackY())

    private fun valueBox(): FloatArray {
        val text = typed?.let { "$it  " } ?: setting.format()
        if (Density.compact()) {
            val size = Density.small()
            val boxW = Math.max(Ui.widthBold(text, size), Ui.width("0000", size)) + 8.0f
            val boxH = Density.control()
            return floatArrayOf(trackX() - 7.0f - boxW, y + (height() - boxH) / 2.0f, boxW, boxH)
        }
        val boxW = Ui.widthBold(text, 9.2f) + 8.0f
        return floatArrayOf(x + w - boxW + 4.0f, y + 1.0f, boxW, 14.0f)
    }

    private fun overValue(mx: Float, my: Float): Boolean {
        val (bx, by, bw, bh) = valueBox()
        return mx >= bx - 2.0f && mx < bx + bw + 2.0f && my >= by - 1.0f && my < by + bh + 1.0f
    }

    private fun overTrack(mx: Float, my: Float): Boolean {
        if (Density.compact()) {
            return mx >= trackX() - 5.0f && mx < x + w + 5.0f && my >= y && my < y + height()
        }
        return contains(mx, my) && my >= y + 16.0f
    }

    override fun render(mx: Float, my: Float, dt: Float, accent: Int) {
        caret += dt
        animateHover(contains(mx, my), dt)
        valueHover = Easing.approach(valueHover, if (overValue(mx, my) || typed != null) 1.0f else 0.0f, 16.0f, dt)
        active = Easing.approach(active, if (dragging || typed != null) 1.0f else hover, 16.0f, dt)
        val target = setting.fraction.toFloat()
        shown = if (shown < 0.0f || dragging) target else Easing.approach(shown, target, 20.0f, dt)
        if (Density.compact()) {
            renderCompact(mx, my, dt, accent)
            return
        }
        val box = valueBox()
        val (boxX, boxY, boxW, boxH) = box
        val label = Ui.ellipsize(setting.label, 10.0f, boxX - 8.0f - x - (if (setting.preview != null) 20.0f else 0.0f), false)
        shownLabel = label
        Ui.text(label, x, y + 4.0f, 10.0f, Theme.TEXT)
        if (setting.preview != null) {
            preview.render(x + Ui.width(label, 10.0f) + 13.0f, y + 9.5f, mx, my, dt)
        }
        drawValue(box, 9.2f, accent)
        val info = setting.info
        if (!info.isNullOrEmpty()) {
            val room = boxX - 6.0f - x - Ui.width(label, 10.0f) - 10.0f
            if (room > 24.0f) {
                val note = Ui.ellipsize(info, 8.0f, room, false)
                Ui.text(note, boxX - 6.0f - Ui.width(note, 8.0f), y + 5.4f, 8.0f, if (setting.isInfoWarning) Theme.DANGER else Theme.TEXT_MUTED)
            }
        }
        val trackCenter = trackY()
        val thickness = 4.0f
        val knobX = x + w * shown
        val radius = 5.0f + 1.2f * active
        if (active > 0.01f) {
            Ui.glow(knobX, trackCenter, 30.0f, ColorUtil.withAlpha(accent, 0.35f * active))
        }
        Ui.roundRect(x, trackCenter - thickness / 2.0f, w, thickness, thickness / 2.0f, Theme.TRACK)
        val fillW = Math.max(thickness, w * shown)
        Ui.roundRect(x, trackCenter - thickness / 2.0f, fillW, thickness, thickness / 2.0f, accent or OPAQUE)
        Ui.shadow(knobX - radius, trackCenter - radius + 1.0f, radius * 2.0f, radius * 2.0f, radius, 1.5f, 0x66000000)
        Ui.circle(knobX, trackCenter, radius, Theme.KNOB)
        Ui.circle(knobX, trackCenter, radius * 0.42f, ColorUtil.withAlpha(accent, active))
        Ui.registerControl(x - 5.0f, trackCenter - 6.0f, w + 10.0f, 12.0f, "slider " + setting.label)
        Ui.registerControl(boxX, boxY, boxW, boxH, "value " + setting.label)
    }

    private fun renderCompact(mx: Float, my: Float, dt: Float, accent: Int) {
        val h = height()
        val cy = y + h / 2.0f
        val textSize = Density.text()
        if (hover > 0.01f) {
            Ui.roundRect(x - 4.0f, y, w + 8.0f, h, 5.0f, ColorUtil.mulAlpha(Theme.SURFACE_HOVER, hover * 0.8f))
        }
        val box = valueBox()
        val (boxX, boxY, boxW, boxH) = box
        val labelRoom = boxX - x - 6.0f - (if (setting.preview != null) 16.0f else 0.0f)
        val label = Ui.ellipsize(setting.label, textSize, labelRoom, false)
        shownLabel = label
        Ui.textMiddle(label, x, cy, textSize, Theme.TEXT, false)
        if (setting.preview != null) {
            preview.render(x + Ui.width(label, textSize) + 11.0f, cy, mx, my, dt)
        }
        val info = setting.info
        if (!info.isNullOrEmpty() && setting.isInfoWarning) {
            Ui.circle(boxX - 4.0f, cy, 1.8f, Theme.DANGER)
        }
        drawValue(box, Density.small(), accent)
        val trackLeft = trackX()
        val trackWidth = trackW()
        val thickness = if (Density.dense()) 2.2f else 2.6f
        val knobX = trackLeft + trackWidth * shown
        val radius = (if (Density.dense()) 3.2f else 3.8f) + 0.9f * active
        if (active > 0.01f) {
            Ui.glow(knobX, cy, 20.0f, ColorUtil.withAlpha(accent, 0.3f * active))
        }
        Ui.roundRect(trackLeft, cy - thickness / 2.0f, trackWidth, thickness, thickness / 2.0f, Theme.TRACK)
        Ui.roundRect(trackLeft, cy - thickness / 2.0f, Math.max(thickness, trackWidth * shown), thickness, thickness / 2.0f, accent or OPAQUE)
        Ui.shadow(knobX - radius, cy - radius + 0.8f, radius * 2.0f, radius * 2.0f, radius, 1.2f, 0x55000000)
        Ui.circle(knobX, cy, radius, Theme.KNOB)
        Ui.circle(knobX, cy, radius * 0.42f, ColorUtil.withAlpha(accent, active))
        Ui.registerControl(trackLeft - 4.0f, cy - 5.0f, trackWidth + 8.0f, 10.0f, "slider " + setting.label)
        Ui.registerControl(boxX, boxY, boxW, boxH, "value " + setting.label)
    }

    private fun drawValue(box: FloatArray, size: Float, accent: Int) {
        val (bx, by, bw, bh) = box
        val text = typed
        if (text != null) {
            Ui.roundRect(bx, by, bw, bh, 4.0f, Theme.SURFACE_HOVER)
            Ui.accentOutline(bx, by, bw, bh, 4.0f, 0.9f, accent)
            Ui.textMiddle(text, bx + 4.0f, by + bh / 2.0f, size, Theme.TEXT, true)
            if (caret % 1.0f < 0.55f) {
                Ui.rect(bx + 4.0f + Ui.widthBold(text, size) + 0.6f, by + 3.0f, 0.8f, bh - 6.0f, Theme.TEXT)
            }
            return
        }
        if (valueHover > 0.01f) {
            Ui.roundRect(bx, by, bw, bh, 4.0f, ColorUtil.mulAlpha(Theme.SURFACE, valueHover * 1.6f))
        }
        val value = setting.format()
        val color = ColorUtil.lerp(Theme.TEXT_DIM, accent, Math.max(active, valueHover * 0.6f))
        Ui.textMiddle(value, bx + bw - 4.0f - Ui.widthBold(value, size), by + bh / 2.0f, size, color, true)
    }

    override fun mouseDown(mx: Float, my: Float, button: Int): Boolean {
        val action = setting.preview
        if (button == 0 && action != null && preview.contains(mx, my)) {
            action.run()
            return true
        }
        if (typed != null && !overValue(mx, my)) {
            commit()
        }
        if (!contains(mx, my)) {
            return false
        }
        if (button == 1 && !Density.compact()) {
            setting.reset()
            ModSounds.gui(Sfx.CLICK)
            return true
        }
        if (button != 0) {
            return false
        }
        if (overValue(mx, my)) {
            typed = typed ?: if (setting.isClock) setting.format() else plain(setting.format())
            caret = 0.0f
            ModSounds.gui(Sfx.CLICK)
            return true
        }
        if (Density.compact() && !overTrack(mx, my)) {
            return true
        }
        dragging = true
        mouseDrag(mx, my)
        return true
    }

    override fun mouseDrag(mx: Float, my: Float) {
        if (!dragging) {
            return
        }
        val before = setting.get()
        setting.fraction = ((mx - trackX()) / trackW()).toDouble()
        if (setting.get() != before) {
            ModSounds.sliderTick(setting.fraction)
        }
    }

    override fun mouseUp(mx: Float, my: Float) {
        if (dragging) {
            ModSounds.gui(Sfx.SLIDER_RELEASE)
        }
        dragging = false
    }

    override fun mouseWheel(mx: Float, my: Float, wheel: Int): Boolean = false

    override fun keyTyped(c: Char, key: Int): Boolean {
        val text = typed ?: return false
        caret = 0.0f
        if (key == Keyboard.KEY_ESCAPE) {
            typed = null
            return true
        }
        if (key == Keyboard.KEY_RETURN || key == Keyboard.KEY_NUMPADENTER) {
            commit()
            return true
        }
        if (key == Keyboard.KEY_BACK) {
            if (text.isNotEmpty()) {
                typed = text.dropLast(1)
                ModSounds.key()
            }
            return true
        }
        if (GuiScreen.isKeyComboCtrlA(key)) {
            typed = ""
            return true
        }
        val accepted = if (setting.isClock) {
            c in '0'..'9' || c == ':' && text.indexOf(':') < 0
        } else {
            c in '0'..'9' || c == '.' || c == ',' || c == '-' && text.isEmpty()
        }
        if (accepted && text.length < 12) {
            typed = text + (if (c == ',') '.' else c)
            ModSounds.key()
        }
        return true
    }

    private fun commit() {
        val text = typed
        typed = null
        if (text.isNullOrEmpty() || text == "-" || text == "." || text == ":") {
            return
        }
        try {
            val before = setting.get()
            setting.set(setting.parse(text))
            if (setting.get() != before) {
                ModSounds.gui(Sfx.SLIDER_RELEASE)
            }
        } catch (e: NumberFormatException) {
            ModSounds.gui(Sfx.ERROR)
        }
    }

    override val isFocused: Boolean
        get() = typed != null

    override fun unfocus() {
        if (typed != null) {
            commit()
        }
    }

    override val isDragging: Boolean
        get() = dragging

    fun holdForTest() {
        dragging = true
    }

    fun typeForTest(text: String) {
        typed = ""
        for (c in text) {
            keyTyped(c, 0)
        }
        keyTyped('\r', Keyboard.KEY_RETURN)
    }

    override fun tooltip(mx: Float, my: Float): String? {
        if (setting.preview != null && preview.contains(mx, my)) {
            return PreviewButton.tooltip()
        }
        if (!contains(mx, my) || dragging) {
            return null
        }
        if (typed != null) {
            return String.format(Locale.ROOT, "Type a value from %s to %s, then Enter (Esc cancels)", bound(setting.min), bound(setting.max))
        }
        if (overValue(mx, my)) {
            return "Click to type a value"
        }
        val info = setting.info
        var description = setting.description
        if (Density.compact() && !info.isNullOrEmpty()) {
            description = "$description  ($info)"
        }
        return if (shownLabel.isEmpty() || shownLabel == setting.label) description else "${setting.label}: $description"
    }

    private companion object {
        private const val OPAQUE = 0xFF000000.toInt()

        private fun plain(formatted: String): String = buildString {
            for (c in formatted) {
                if (c in '0'..'9' || c == '.' || c == '-') {
                    append(c)
                } else if (isNotEmpty()) {
                    break
                }
            }
        }

        private fun bound(value: Double): String = if (value == Math.rint(value)) value.toLong().toString() else value.toString()
    }
}
