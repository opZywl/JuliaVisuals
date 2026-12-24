/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.kill

import net.minecraft.client.gui.GuiScreen
import org.lwjgl.input.Keyboard
import xyz.zywl.visuals.core.ClientClock
import xyz.zywl.visuals.gui.Theme
import xyz.zywl.visuals.gui.Ui
import xyz.zywl.visuals.gui.search.SearchList
import xyz.zywl.visuals.gui.widget.Pill
import xyz.zywl.visuals.gui.widget.Widget
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.setting.TextSetting

internal class KillPatternWidget(private val setting: KillPatternSetting) : Widget(), SearchList {
    private var lastHeight = 120.0f
    private val rowY = FloatArray(MAX_ROWS)
    private val rowHover = FloatArray(MAX_ROWS)
    private val rowIndex = IntArray(MAX_ROWS)
    private var rows = 0
    private var hoverRow = -1
    private var filter: Set<Any>? = null
    private var fieldX = 0.0f
    private var fieldY = 0.0f
    private var fieldW = 0.0f
    private val add = Pill()
    private val defaults = Pill()
    private var field = ""
    private var focused = false
    private var caret = 0.0f
    private var error: String? = null
    private var errorUntil = 0L

    override fun height(): Float = lastHeight

    override val isVisible: Boolean
        get() = setting.isVisible

    override fun render(mx: Float, my: Float, dt: Float, accent: Int) {
        caret += dt
        var cy = y + 4.0f
        Ui.text(setting.name, x, cy, 10.0f, Theme.TEXT)
        val note = "{victim}  {me}  * = any text"
        Ui.text(note, x + w - Ui.width(note, 7.8f), cy + 1.5f, 7.8f, Theme.TEXT_MUTED)
        cy += ROW_H
        val list = setting.get()
        val shownKeys = filter
        rows = 0
        var i = 0
        while (i < list.size && rows < MAX_ROWS) {
            if (shownKeys == null || shownKeys.contains(list[i])) {
                rowIndex[rows++] = i
            }
            i++
        }
        hoverRow = -1
        for (r in 0 until rows) {
            rowY[r] = cy
            val over = inside(mx, my, x, cy, w, ROW_H)
            if (over) {
                hoverRow = r
            }
            rowHover[r] = Easing.approach(rowHover[r], if (over) 1.0f else 0.0f, 16.0f, dt)
            Ui.surface(x, cy, w, ROW_H, 6.0f, ColorUtil.lerp(Theme.SURFACE, Theme.SURFACE_HOVER, rowHover[r]))
            val text = Ui.ellipsize(list[rowIndex[r]], ROW_TEXT, w - 34.0f, false)
            Ui.textMiddle(text, x + 8.0f, cy + ROW_H / 2.0f, ROW_TEXT, Theme.TEXT, false)
            val xx = x + w - 11.0f
            val xy = cy + ROW_H / 2.0f
            val xc = ColorUtil.lerp(Theme.TEXT_MUTED, Theme.DANGER, rowHover[r])
            for (k in -3..3) {
                Ui.rect(xx + k * 0.8f - 0.5f, xy + k * 0.8f - 0.5f, 1.1f, 1.1f, xc)
                Ui.rect(xx + k * 0.8f - 0.5f, xy - k * 0.8f - 0.5f, 1.1f, 1.1f, xc)
            }
            cy += ROW_STEP
        }
        if (list.isEmpty()) {
            Ui.textMiddle("None: kill messages in chat are not used", x, cy + ROW_H / 2.0f, 8.6f, Theme.TEXT_MUTED, false)
            cy += ROW_STEP
        }
        val addLabel = "Add"
        val defaultsLabel = "Defaults"
        val buttonsW = Ui.width(addLabel, Pill.TEXT) + 20.0f + 6.0f + Ui.width(defaultsLabel, Pill.TEXT) + 20.0f
        val below = w - buttonsW - 8.0f < 110.0f
        val by: Float
        if (below) {
            by = cy + FIELD_H + 4.0f
        } else {
            cy += 5.0f
            by = cy
        }
        defaults.layout(x + w - (Ui.width(defaultsLabel, Pill.TEXT) + 20.0f), by, defaultsLabel)
        add.layout(defaults.x - 6.0f - (Ui.width(addLabel, Pill.TEXT) + 20.0f), by, addLabel)
        fieldX = x
        fieldY = cy
        fieldW = if (below) w else add.x - 8.0f - x
        val overField = inside(mx, my, fieldX, fieldY, fieldW, FIELD_H)
        Ui.surface(fieldX, fieldY, fieldW, FIELD_H, 6.0f, if (overField || focused) Theme.SURFACE_HOVER else Theme.SURFACE)
        Ui.outline(fieldX, fieldY, fieldW, FIELD_H, 6.0f, 0.9f, if (focused) accent or OPAQUE else Theme.OUTLINE)
        val now = ClientClock.millis()
        val message = error
        if (message != null && now < errorUntil) {
            Ui.textMiddle(Ui.ellipsize(message, ROW_TEXT, fieldW - 16.0f, false), fieldX + 8.0f, fieldY + FIELD_H / 2.0f, ROW_TEXT, Theme.DANGER, false)
        } else if (field.isEmpty() && !focused) {
            Ui.textMiddle(
                Ui.ellipsize("e.g. {victim} was eliminated by {me}", ROW_TEXT, fieldW - 16.0f, false),
                fieldX + 8.0f,
                fieldY + FIELD_H / 2.0f,
                ROW_TEXT,
                Theme.TEXT_MUTED,
                false,
            )
        } else {
            var shown = field
            val room = fieldW - 18.0f
            while (shown.length > 1 && Ui.width(shown, ROW_TEXT) > room) {
                shown = shown.substring(1)
            }
            Ui.textMiddle(shown, fieldX + 8.0f, fieldY + FIELD_H / 2.0f, ROW_TEXT, Theme.TEXT, false)
            if (focused && caret % 1.0f < 0.55f) {
                Ui.rect(fieldX + 8.0f + Ui.width(shown, ROW_TEXT) + 1.0f, fieldY + 4.5f, 0.8f, 11.0f, Theme.TEXT)
            }
        }
        add.draw(addLabel, mx, my, dt, accent, true, field.trim { it <= ' ' }.isNotEmpty())
        defaults.draw(defaultsLabel, mx, my, dt, accent, false, list != setting.defaults)
        cy += 26.0f + (if (below) 24.0f else 0.0f)
        lastHeight = cy - y
    }

    override fun mouseDown(mx: Float, my: Float, button: Int): Boolean {
        if (!contains(mx, my) || button != 0) {
            if (focused && !inside(mx, my, fieldX, fieldY, fieldW, FIELD_H)) {
                focused = false
            }
            return false
        }
        val list = setting.get()
        for (r in 0 until rows) {
            if (rowIndex[r] >= list.size) {
                continue
            }
            if (inside(mx, my, x + w - 22.0f, rowY[r], 22.0f, ROW_H)) {
                setting.remove(list[rowIndex[r]])
                return true
            }
            if (inside(mx, my, x, rowY[r], w - 22.0f, ROW_H)) {
                field = list[rowIndex[r]]
                focused = true
                caret = 0.0f
                return true
            }
        }
        if (inside(mx, my, fieldX, fieldY, fieldW, FIELD_H)) {
            focused = true
            caret = 0.0f
            return true
        }
        if (add.contains(mx, my)) {
            commit()
            return true
        }
        if (defaults.contains(mx, my)) {
            setting.reset()
            return true
        }
        focused = false
        return false
    }

    private fun commit() {
        val p = field.trim { it <= ' ' }
        if (p.isEmpty()) {
            return
        }
        val problem = KillPatternSetting.problem(p) ?: if (setting.contains(p)) "That pattern is already in the list" else null
        if (problem != null) {
            error = problem
            errorUntil = ClientClock.millis() + ERROR_MILLIS
            return
        }
        setting.add(p)
        field = ""
    }

    override fun keyTyped(c: Char, key: Int): Boolean {
        if (!focused) {
            return false
        }
        caret = 0.0f
        error = null
        when {
            key == Keyboard.KEY_ESCAPE -> focused = false
            key == Keyboard.KEY_RETURN || key == Keyboard.KEY_NUMPADENTER -> commit()
            key == Keyboard.KEY_BACK -> field = field.dropLast(1)
            GuiScreen.isKeyComboCtrlA(key) -> field = ""
            GuiScreen.isKeyComboCtrlV(key) -> field = TextSetting.clean(field + GuiScreen.getClipboardString(), KillPatternSetting.MAX_LENGTH)
            c >= ' ' && c != '\u007f' -> field = TextSetting.clean(field + c, KillPatternSetting.MAX_LENGTH)
        }
        return true
    }

    override val isFocused: Boolean
        get() = focused

    override fun unfocus() {
        focused = false
    }

    override fun tooltip(mx: Float, my: Float): String? {
        val list = setting.get()
        if (hoverRow >= 0 && hoverRow < rows && rowIndex[hoverRow] < list.size) {
            if (inside(mx, my, x + w - 22.0f, rowY[hoverRow], 22.0f, ROW_H)) {
                return "Remove this pattern"
            }
            return list[rowIndex[hoverRow]] + "  (click to edit a copy)"
        }
        return if (contains(mx, my)) setting.description else null
    }

    override fun searchItems(out: SearchList.Items) {
        for (p in setting.get()) {
            out.item(p, p, null)
        }
    }

    override fun searchFilter(keys: Set<Any>?) {
        filter = keys
    }

    override fun reveal(key: Any?): Float {
        val patterns: List<Any?> = setting.get()
        val i = patterns.indexOf(key)
        return if (i < 0) -1.0f else 22.0f + i * ROW_STEP
    }

    override fun revealHeight(key: Any?): Float = ROW_H

    override fun searchVersion(): Int = setting.version()

    private companion object {
        private const val ROW_H = 18.0f
        private const val ROW_STEP = 21.0f
        private const val ROW_TEXT = 8.4f
        private const val FIELD_H = 20.0f
        private const val MAX_ROWS = 64
        private const val ERROR_MILLIS = 3500L
        private const val OPAQUE = 0xFF000000.toInt()

        private fun inside(mx: Float, my: Float, x: Float, y: Float, w: Float, h: Float): Boolean =
            mx >= x && mx < x + w && my >= y && my < y + h
    }
}
