/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.gui.popup

import java.util.Locale
import kotlin.math.max
import kotlin.math.min
import org.lwjgl.input.Keyboard
import xyz.zywl.visuals.gui.Density
import xyz.zywl.visuals.gui.Theme
import xyz.zywl.visuals.gui.Ui
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.setting.ModeSetting
import xyz.zywl.visuals.sound.ModSounds
import xyz.zywl.visuals.sound.Sfx

class ChoicePopover(private val setting: ModeSetting<*>, minWidth: Float) : Popover() {
    private val labels: Array<String>
    private val descriptions: Array<String?>
    private val hover: FloatArray
    private val minW = minWidth
    private var query = ""
    private lateinit var shown: IntArray
    private var highlight = -1
    private var scroll = 0.0f
    private var scrollShown = 0.0f
    private var caret = 0.0f

    init {
        val values = setting.values
        labels = Array(values.size) { ModeSetting.displayName(values[it]) }
        descriptions = Array<String?>(values.size) { ModeSetting.description(values[it]) }
        hover = FloatArray(values.size)
        filter()
        for (position in shown.indices) {
            if (shown[position] == setting.index) {
                highlight = position
                scroll = max(0.0f, (position - 5).toFloat() * rowHeight())
                scrollShown = scroll
            }
        }
    }

    private fun searchable(): Boolean = labels.size > SEARCH_FROM

    private fun rowHeight(): Float = max(16.0f, Density.row())

    private fun searchH(): Float = if (searchable()) rowHeight() + 4.0f else 0.0f

    private fun filter() {
        val needle = query.trim { it <= ' ' }.lowercase(Locale.ROOT)
        val matches = IntArray(labels.size)
        var count = 0
        for (index in labels.indices) {
            if (needle.isEmpty() || labels[index].lowercase(Locale.ROOT).contains(needle)) {
                matches[count++] = index
            }
        }
        shown = matches.copyOf(count)
        highlight = if (count == 0) -1 else min(max(0, highlight), count - 1)
    }

    override fun preferredW(): Float {
        var widest = 0.0f
        for (label in labels) {
            widest = max(widest, Ui.widthBold(label, Density.text()))
        }
        return max(minW, min(260.0f, widest + 34.0f))
    }

    override fun preferredH(): Float = PAD * 2.0f + searchH() + visibleRows().toFloat() * rowHeight()

    private fun visibleRows(): Int = max(1, min(MAX_ROWS, shown.size))

    private fun listTop(): Float = y + PAD + searchH()

    private fun listH(): Float = visibleRows().toFloat() * rowHeight()

    private fun maxScroll(): Float = max(0.0f, shown.size.toFloat() * rowHeight() - listH())

    override fun renderContent(mx: Float, my: Float, dt: Float, accent: Int) {
        caret += dt
        val textSize = Density.text()
        if (searchable()) {
            val fieldY = y + PAD
            val fieldH = rowHeight()
            Ui.surface(x + PAD, fieldY, w - PAD * 2.0f, fieldH, 6.0f, Theme.SURFACE)
            val shownQuery = if (query.isEmpty()) "Search…" else query
            Ui.textMiddle(
                Ui.ellipsize(shownQuery, textSize, w - PAD * 2.0f - 16.0f, false),
                x + PAD + 7.0f,
                fieldY + fieldH / 2.0f,
                textSize,
                if (query.isEmpty()) Theme.TEXT_MUTED else Theme.TEXT,
                false,
            )
            if (caret % 1.0f < 0.55f) {
                val caretX = x + PAD + 7.0f + (if (query.isEmpty()) 0.0f else Ui.width(query, textSize)) + 0.5f
                Ui.rect(caretX, fieldY + 4.0f, 0.8f, fieldH - 8.0f, Theme.TEXT)
            }
        }
        scroll = max(0.0f, min(maxScroll(), scroll))
        scrollShown = Easing.approach(scrollShown, scroll, 18.0f, dt)
        val top = listTop()
        val listHeight = listH()
        Ui.pushScissor(x, top, w, listHeight)
        val selected = setting.index
        val rowH = rowHeight()
        for (position in shown.indices) {
            val choice = shown[position]
            val rowY = top + position.toFloat() * rowH - scrollShown
            if (rowY + rowH < top || rowY > top + listHeight) {
                continue
            }
            val over = mx >= x && mx < x + w && my >= max(rowY, top) && my < min(rowY + rowH, top + listHeight)
            hover[choice] = Easing.approach(hover[choice], if (over) 1.0f else 0.0f, 18.0f, dt)
            if (over) {
                highlight = position
            }
            val isSelected = choice == selected
            if (isSelected) {
                Ui.roundRect(x + PAD, rowY + 1.0f, w - PAD * 2.0f, rowH - 2.0f, 5.0f, Theme.ACCENT_SOFT)
            } else if (hover[choice] > 0.01f || position == highlight) {
                Ui.roundRect(x + PAD, rowY + 1.0f, w - PAD * 2.0f, rowH - 2.0f, 5.0f, ColorUtil.mulAlpha(Theme.SURFACE_HOVER, max(hover[choice], 0.7f)))
            }
            if (isSelected) {
                Ui.circle(x + PAD + 6.0f, rowY + rowH / 2.0f, 2.0f, accent)
            }
            Ui.textMiddle(
                Ui.ellipsize(labels[choice], textSize, w - PAD * 2.0f - 18.0f, isSelected),
                x + PAD + 12.0f,
                rowY + rowH / 2.0f,
                textSize,
                if (isSelected) Theme.TEXT else ColorUtil.lerp(Theme.TEXT_DIM, Theme.TEXT, hover[choice]),
                isSelected,
            )
        }
        if (shown.isEmpty()) {
            Ui.textMiddle("Nothing matches", x + PAD + 12.0f, top + rowH / 2.0f, textSize, Theme.TEXT_MUTED, false)
        }
        Ui.popScissor()
    }

    private fun rowAt(mx: Float, my: Float): Int {
        val top = listTop()
        if (mx < x || mx >= x + w || my < top || my >= top + listH()) {
            return -1
        }
        val position = ((my - top + scrollShown) / rowHeight()).toInt()
        return if (position in shown.indices) position else -1
    }

    override fun mouseDown(mx: Float, my: Float, button: Int): Boolean {
        val position = rowAt(mx, my)
        if (position >= 0 && button == 0) {
            pick(shown[position])
        }
        return true
    }

    private fun pick(choice: Int) {
        if (choice != setting.index) {
            setting.index = choice
        }
        ModSounds.gui(Sfx.CLICK)
        Popovers.close(this)
    }

    override fun wheel(mx: Float, my: Float, wheel: Int): Boolean {
        scroll -= Math.signum(wheel.toFloat()) * rowHeight() * 2.0f
        return true
    }

    override fun wantsKeys(): Boolean = true

    override fun keyTyped(c: Char, key: Int): Boolean {
        when (key) {
            Keyboard.KEY_DOWN, Keyboard.KEY_UP -> if (shown.isNotEmpty()) {
                highlight = max(0, min(shown.size - 1, highlight + (if (key == Keyboard.KEY_DOWN) 1 else -1)))
                val rowH = rowHeight()
                val rowTop = highlight.toFloat() * rowH
                if (rowTop < scroll) {
                    scroll = rowTop
                } else if (rowTop + rowH > scroll + listH()) {
                    scroll = rowTop + rowH - listH()
                }
            }
            Keyboard.KEY_RETURN, Keyboard.KEY_NUMPADENTER -> if (highlight in shown.indices) {
                pick(shown[highlight])
            }
            Keyboard.KEY_BACK -> if (searchable() && query.isNotEmpty()) {
                query = query.dropLast(1)
                filter()
                ModSounds.key()
            }
            else -> if (searchable() && c >= ' ' && c != '\u007f' && query.length < 32) {
                query += c
                filter()
                scroll = 0.0f
                caret = 0.0f
                ModSounds.key()
            }
        }
        return true
    }

    override fun tooltip(mx: Float, my: Float): String? {
        val position = rowAt(mx, my)
        if (position < 0) {
            return null
        }
        val description = descriptions[shown[position]]
        return if (description.isNullOrEmpty()) null else description
    }

    private companion object {
        private const val PAD = 5.0f
        private const val MAX_ROWS = 10
        private const val SEARCH_FROM = 10
    }
}
