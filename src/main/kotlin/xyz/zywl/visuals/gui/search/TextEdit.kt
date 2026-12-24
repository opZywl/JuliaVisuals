/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.gui.search

import net.minecraft.client.gui.GuiScreen

class TextEdit(private val max: Int) {
    private var text = ""
    private var caret = 0
    private var anchor = 0

    fun text(): String = text

    fun caret(): Int = caret

    fun selectionStart(): Int = minOf(caret, anchor)

    fun selectionEnd(): Int = maxOf(caret, anchor)

    fun hasSelection(): Boolean = caret != anchor

    fun set(value: String?) {
        text = clean(value.orEmpty(), max)
        caret = text.length
        anchor = caret
    }

    fun selectAll() {
        anchor = 0
        caret = text.length
    }

    fun moveTo(index: Int, extend: Boolean) {
        caret = index.coerceIn(0, text.length)
        if (!extend) anchor = caret
    }

    fun selectWord(index: Int) {
        val at = index.coerceIn(0, text.length)
        anchor = start(at)
        caret = end(at)
    }

    private fun start(index: Int): Int {
        var position = minOf(index, text.length)
        while (position > 0 && isWordChar(position - 1)) position--
        return position
    }

    private fun end(index: Int): Int {
        var position = maxOf(0, index)
        while (position < text.length && isWordChar(position)) position++
        return position
    }

    fun insert(value: String) {
        var add = clean(value, max)
        val first = selectionStart()
        val last = selectionEnd()
        val room = max - (text.length - (last - first))
        if (room <= 0) return

        if (add.length > room) add = add.substring(0, room)
        text = text.substring(0, first) + add + text.substring(last)
        caret = first + add.length
        anchor = caret
    }

    private fun deleteRange(first: Int, last: Int) {
        if (last > first) text = text.substring(0, first) + text.substring(last)
        caret = first
        anchor = first
    }

    fun key(c: Char, key: Int): Int {
        val ctrl = GuiScreen.isCtrlKeyDown()
        val shift = GuiScreen.isShiftKeyDown()

        when {
            GuiScreen.isKeyComboCtrlA(key) -> {
                selectAll()
                return MOVED
            }
            GuiScreen.isKeyComboCtrlC(key) -> {
                if (hasSelection()) copySelection()
                return MOVED
            }
            GuiScreen.isKeyComboCtrlX(key) -> {
                if (!hasSelection()) return MOVED
                copySelection()
                deleteRange(selectionStart(), selectionEnd())
                return CHANGED
            }
            GuiScreen.isKeyComboCtrlV(key) -> return insertAndReport(GuiScreen.getClipboardString())
        }

        return when (key) {
            203 -> {
                if (hasSelection() && !shift) moveTo(selectionStart(), false)
                else moveTo(if (ctrl) wordLeft(caret) else caret - 1, shift)
                MOVED
            }
            205 -> {
                if (hasSelection() && !shift) moveTo(selectionEnd(), false)
                else moveTo(if (ctrl) wordRight(caret) else caret + 1, shift)
                MOVED
            }
            199 -> {
                moveTo(0, shift)
                MOVED
            }
            207 -> {
                moveTo(text.length, shift)
                MOVED
            }
            14 -> backspace(ctrl)
            211 -> deleteForward(ctrl)
            else -> if (c >= ' ' && c != '\u007f' && !ctrl) insertAndReport(c.toString()) else IGNORED
        }
    }

    private fun copySelection() {
        GuiScreen.setClipboardString(text.substring(selectionStart(), selectionEnd()))
    }

    private fun insertAndReport(value: String): Int {
        val before = text
        insert(value)
        return if (before == text) MOVED else CHANGED
    }

    private fun backspace(ctrl: Boolean): Int {
        if (hasSelection()) deleteRange(selectionStart(), selectionEnd())
        else if (caret > 0) deleteRange(if (ctrl) wordLeft(caret) else caret - 1, caret)
        else return MOVED
        return CHANGED
    }

    private fun deleteForward(ctrl: Boolean): Int {
        if (hasSelection()) deleteRange(selectionStart(), selectionEnd())
        else if (caret < text.length) deleteRange(caret, if (ctrl) wordRight(caret) else caret + 1)
        else return MOVED
        return CHANGED
    }

    private fun isWordChar(index: Int): Boolean = index in text.indices && Character.isLetterOrDigit(text[index])

    private fun wordLeft(index: Int): Int {
        var position = index.coerceIn(0, text.length)
        while (position > 0 && !isWordChar(position - 1)) position--
        while (position > 0 && isWordChar(position - 1)) position--
        return position
    }

    private fun wordRight(index: Int): Int {
        var position = index.coerceIn(0, text.length)
        while (position < text.length && !isWordChar(position)) position++
        while (position < text.length && isWordChar(position)) position++
        return position
    }

    companion object {
        const val IGNORED = 0
        const val MOVED = 1
        const val CHANGED = 2

        @JvmStatic
        fun clean(text: String, max: Int): String {
            val b = StringBuilder(minOf(text.length, max))
            for (c in text) {
                if (b.length >= max) break
                val cleaned = if (c == '\n' || c == '\r' || c == '\t') ' ' else c
                if (cleaned >= ' ' && cleaned != '\u007f' && cleaned != '\u00a7') b.append(cleaned)
            }
            return b.toString()
        }
    }
}
