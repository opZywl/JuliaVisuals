/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.gui

import net.minecraft.client.gui.GuiScreen
import xyz.zywl.visuals.compat.OpenFolder
import xyz.zywl.visuals.core.ClientClock
import xyz.zywl.visuals.core.Core
import xyz.zywl.visuals.core.PresetManager.Preset
import xyz.zywl.visuals.gui.search.SearchEntry
import xyz.zywl.visuals.gui.search.SearchIndex
import xyz.zywl.visuals.gui.search.SearchQuery
import xyz.zywl.visuals.gui.search.SearchResult
import xyz.zywl.visuals.gui.widget.Pill
import xyz.zywl.visuals.gui.widget.ScrollBar
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.setting.TextSetting
import xyz.zywl.visuals.sound.ModSounds
import xyz.zywl.visuals.sound.Sfx
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal class PresetsPage {
    private val presets = Core.instance!!.presets!!
    private val bar = ScrollBar()
    private val save = Pill()
    private val importCode = Pill()
    private val folder = Pill()
    private val date = SimpleDateFormat("MMM d, yyyy \u00b7 HH:mm", Locale.ENGLISH)
    private var rows = arrayOfNulls<RowPills>(0)
    private var hoverIndex = -1
    private var x = 0.0f
    private var y = 0.0f
    private var w = 0.0f
    private var h = 0.0f
    private var listY = 0.0f
    private var listH = 0.0f
    private var fieldX = 0.0f
    private var fieldW = 0.0f
    private var fieldFocused = false
    private var fieldText = ""
    private var caret = 0.0f
    private var renaming: String? = null
    private var renameText = ""
    private var deleteArmed: String? = null
    private var deleteUntil = 0L
    private var hoverRow: String? = null
    private var lastClick: String? = null
    private var lastClickMs = 0L
    private var message: String? = null
    private var messageError = false
    private var messageUntil = 0L
    private var pencilX = -1.0f
    private var filterText = ""
    private var filterQuery = SearchQuery.of("")
    private val filtered = ArrayList<Preset>()
    private val filterResults = ArrayList<SearchResult>()
    private var filteredFrom: List<Preset>? = null
    private var filteredFromSize = -1
    private var restore = -1.0f
    private var extraTop = 0.0f

    fun filter(text: String) {
        if (text != filterText) {
            filterText = text
            filterQuery = SearchQuery.of(text)
            filteredFrom = null
            bar.jumpTo(0.0f)
        }
    }

    fun isFiltering(): Boolean = !filterQuery.isEmpty()

    fun matchCount(): Int {
        visible()
        return filtered.size
    }

    private fun visible(): List<Preset> {
        val all = presets.list()
        if (filterQuery.isEmpty()) return all
        var signature = all.size
        for (p in all) signature = signature * 31 + p.name.hashCode()
        if (filteredFrom !== all || filteredFromSize != signature) {
            filteredFrom = all
            filteredFromSize = signature
            val index = SearchIndex("#presets", "Presets")
            for (p in all) index.add(SearchEntry.Kind.BLOCK, null, p, p.name, null, null, null, null, null)
            index.search(filterQuery, filterResults)
            filtered.clear()
            for (result in filterResults) filtered.add(result.entry.key as Preset)
        }
        return filtered
    }

    fun opened() {
        presets.refresh()
        fieldFocused = false
        renaming = null
    }

    fun restoreScroll(units: Float) {
        restore = units
    }

    fun scrollTarget(): Float = if (restore >= 0.0f) restore else bar.target

    fun render(x: Float, y: Float, w: Float, h: Float, mx: Float, my: Float, dt: Float, accent: Int) {
        this.x = x
        this.y = y
        this.w = w
        this.h = h
        caret += dt
        if (System.currentTimeMillis() > deleteUntil) deleteArmed = null

        val saveLabel = "Save as new"
        val importLabel = "Import code"
        val folderLabel = "Open folder"
        val right = x + w
        val buttonsW = Ui.width(folderLabel, 8.8f) + 20.0f + 6.0f +
            Ui.width(importLabel, 8.8f) + 20.0f + 12.0f + Ui.width(saveLabel, 8.8f) + 20.0f
        val below = w - buttonsW - 8.0f < 120.0f
        val by = if (below) y + FIELD_H + 4.0f else y + 1.0f
        extraTop = if (below) 24.0f else 0.0f
        folder.layout(right - (Ui.width(folderLabel, 8.8f) + 20.0f), by, folderLabel)
        importCode.layout(folder.x - 6.0f - (Ui.width(importLabel, 8.8f) + 20.0f), by, importLabel)
        save.layout(importCode.x - 12.0f - (Ui.width(saveLabel, 8.8f) + 20.0f), by, saveLabel)
        fieldX = x
        fieldW = if (below) w else save.x - 8.0f - x
        val overField = inside(mx, my, fieldX, y, fieldW, FIELD_H)
        Ui.surface(fieldX, y, fieldW, FIELD_H, 7.0f, if (overField || fieldFocused) Theme.SURFACE_HOVER else Theme.SURFACE)
        Ui.outline(fieldX, y, fieldW, FIELD_H, 7.0f, 0.9f, if (fieldFocused) accent or 0xFF000000.toInt() else Theme.OUTLINE)
        if (fieldText.isEmpty() && !fieldFocused) {
            Ui.textMiddle(
                Ui.ellipsize("Name for a new preset\u2026", 9.0f, fieldW - 18.0f, false),
                fieldX + 9.0f, y + 11.0f, 9.0f, Theme.TEXT_MUTED, false
            )
        } else {
            val shown = tail(fieldText, 9.0f, fieldW - 20.0f)
            Ui.textMiddle(shown, fieldX + 9.0f, y + 11.0f, 9.0f, Theme.TEXT, false)
            if (fieldFocused && caret % 1.0f < 0.55f) {
                Ui.rect(fieldX + 9.0f + Ui.width(shown, 9.0f) + 1.0f, y + 5.0f, 0.8f, 12.0f, Theme.TEXT)
            }
        }
        save.draw(saveLabel, mx, my, dt, accent, true, true)
        importCode.draw(importLabel, mx, my, dt, accent, false, true)
        folder.draw(folderLabel, mx, my, dt, accent, false, true)

        val sy = y + FIELD_H + 9.0f + extraTop
        val clock = ClientClock.millis()
        val notice = message
        if (notice != null && clock < messageUntil) {
            val alpha = Easing.clamp01((messageUntil - clock).toFloat() / 400.0f)
            Ui.pushAlpha(alpha)
            Ui.text(Ui.ellipsize(notice, 8.4f, w, false), x, sy, 8.4f, if (messageError) Theme.DANGER else accent)
            Ui.popAlpha()
        } else {
            val hint = "Everything is saved: every section, the WaterMark, the Global Color and the theme."
            Ui.text(Ui.ellipsize(hint, 8.4f, w, false), x, sy, 8.4f, Theme.TEXT_MUTED)
        }

        listY = y + TOP - 18.0f + extraTop
        listH = y + h - listY
        Ui.rect(x, listY - 7.0f, w, 0.6f, Theme.DIVIDER)
        val list = visible()
        val active = presets.active
        val inList = inside(mx, my, x - 6.0f, listY, w + 14.0f, listH)
        val rmx = if (inList && !bar.isDragging) mx else -10000.0f
        val rmy = if (inList && !bar.isDragging) my else -10000.0f
        hoverRow = null
        hoverIndex = -1
        Ui.pushScissor(x - 8.0f, listY, w + 16.0f, listH)
        if (list.isEmpty()) {
            val none = if (isFiltering()) {
                "No presets match \u201c${Ui.ellipsize(trimName(filterText), 9.0f, w * 0.6f, false)}\u201d"
            } else "No presets yet: name the current settings above and click Save as new."
            Ui.textMiddle(none, x, listY + 18.0f, 9.0f, Theme.TEXT_MUTED, false)
        }
        for ((i, p) in list.withIndex()) {
            val ry = listY + i * rowH() - bar.scroll
            if (ry + rowH() < listY || ry > listY + listH) continue
            drawRow(i, p, p === active, ry, rmx, rmy, dt, accent)
        }
        Ui.popScissor()
        bar.update(list.size * rowH() + 4.0f, listH, dt)
        if (restore >= 0.0f) {
            bar.jumpTo(restore)
            restore = -1.0f
        }
        bar.draw(x + w + 5.0f, listY, listH, mx, my, dt, accent)
    }

    private fun pills(i: Int): RowPills {
        if (i >= rows.size) rows = rows.copyOf(Math.max(i + 1, rows.size * 2))
        return rows[i] ?: RowPills().also { rows[i] = it }
    }

    private fun layoutRow(rp: RowPills, ry: Float, all: Boolean, armed: Boolean): Float {
        rp.all = all
        var right = x + w - 2.0f
        val py = ry + (rowH() - 3.0f - 20.0f) / 2.0f
        if (all) {
            val del = if (armed) "Click again" else "Delete"
            right -= rp.delete.layout(right - (Ui.width(del, 8.8f) + 20.0f), py, del) + 5.0f
            right -= rp.export.layout(right - (Ui.width("Export", 8.8f) + 20.0f), py, "Export") + 5.0f
            right -= rp.duplicate.layout(right - (Ui.width("Duplicate", 8.8f) + 20.0f), py, "Duplicate") + 5.0f
            right -= rp.update.layout(right - (Ui.width("Update", 8.8f) + 20.0f), py, "Update") + 5.0f
        } else {
            rp.update.w = 0.0f
            rp.duplicate.w = 0.0f
            rp.export.w = 0.0f
            rp.delete.w = 0.0f
        }
        right -= rp.load.layout(right - (Ui.width("Load", 8.8f) + 20.0f), py, "Load") + 10.0f
        return right
    }

    private fun drawRow(index: Int, p: Preset, isActive: Boolean, ry: Float, mx: Float, my: Float, dt: Float, accent: Int) {
        val over = inside(mx, my, x - 6.0f, ry, w + 6.0f, rowH() - 3.0f)
        val armed = p.name == deleteArmed
        val editing = p.name == renaming
        if (over) {
            hoverRow = p.name
            hoverIndex = index
            Ui.roundRect(x - 6.0f, ry, w + 6.0f, rowH() - 3.0f, 8.0f, Theme.SURFACE_HOVER)
        } else if (isActive) {
            Ui.roundRect(x - 6.0f, ry, w + 6.0f, rowH() - 3.0f, 8.0f, Theme.ACCENT_FAINT)
        }
        if (isActive) Ui.roundRect(x - 6.0f, ry + 9.0f, 3.0f, rowH() - 21.0f, 1.5f, accent)

        val rp = pills(index)
        val all = over || armed || editing
        val right = layoutRow(rp, ry, all, armed)
        val del = if (armed) "Click again" else "Delete"
        val nx = x + 4.0f
        val nameW = right - nx - 26.0f
        val ny = nameY()
        val ns = nameSize()
        if (editing) {
            val fw = Math.max(90.0f, nameW)
            Ui.roundRect(nx - 3.0f, ry + ny - 8.0f, fw, 16.0f, 4.0f, Theme.SURFACE)
            Ui.accentOutline(nx - 3.0f, ry + ny - 8.0f, fw, 16.0f, 4.0f, 0.9f, accent)
            val shown = tail(renameText, ns, fw - 12.0f)
            Ui.textMiddle(shown, nx, ry + ny, ns, Theme.TEXT, true)
            if (caret % 1.0f < 0.55f) {
                Ui.rect(nx + Ui.widthBold(shown, ns) + 1.0f, ry + ny - 5.5f, 0.8f, 11.0f, Theme.TEXT)
            }
        } else {
            val name = Ui.ellipsize(p.name, ns, nameW, true)
            Ui.textMiddle(name, nx, ry + ny, ns, if (p.isBroken) Theme.TEXT_MUTED else Theme.TEXT, true)
            var after = nx + Ui.widthBold(name, ns) + 7.0f
            if (!p.isBroken && presets.isModified(p) && isActive) {
                Ui.glow(after + 2.5f, ry + ny + 0.5f, 12.0f, ColorUtil.withAlpha(MODIFIED, 0.5f))
                Ui.circle(after + 2.5f, ry + ny + 0.5f, 2.5f, MODIFIED)
                after += 10.0f
            }
            if (over && !p.isBroken) {
                pencilX = after
                val overPencil = inside(mx, my, after - 2.0f, ry + ny - 9.0f, 14.0f, 18.0f)
                pencil(after + 4.0f, ry + ny, ColorUtil.lerp(Theme.TEXT_MUTED, accent, if (overPencil) 1.0f else 0.3f))
            }
        }
        val sub = if (p.isBroken) p.error else {
            val marker = if (!isActive) "" else if (presets.isModified(p)) "  \u00b7  active, changed since" else "  \u00b7  active"
            "Saved ${date.format(Date(p.saved))}$marker"
        }
        val ss = subSize()
        Ui.text(Ui.ellipsize(sub, ss, right - nx - 4.0f, false), nx, ry + subY(), ss, if (p.isBroken) Theme.DANGER else Theme.TEXT_DIM)
        rp.load.draw("Load", mx, my, dt, accent, true, !p.isBroken)
        if (all) {
            rp.update.draw("Update", mx, my, dt, accent, false, !p.isBroken)
            rp.duplicate.draw("Duplicate", mx, my, dt, accent, false, !p.isBroken)
            rp.export.draw("Export", mx, my, dt, accent, false, !p.isBroken)
            rp.delete.draw(del, mx, my, dt, accent, armed, true)
        }
    }

    private fun say(text: String, error: Boolean) {
        say(text, error, if (error) Sfx.ERROR else Sfx.SUCCESS)
    }

    private fun say(text: String, error: Boolean, sound: Sfx) {
        message = text
        messageError = error
        messageUntil = ClientClock.millis() + if (error) 5000L else 3200L
        ModSounds.gui(sound)
    }

    fun mouseDown(mx: Float, my: Float, button: Int): Boolean {
        if (renaming != null && !(hoverRow == renaming && inside(mx, my, x, listY, w, listH))) commitRename()
        if (bar.mouseDown(mx, my)) return true
        if (button != 0) return inside(mx, my, x, y, w, h)

        val wasFocused = fieldFocused
        fieldFocused = inside(mx, my, fieldX, y, fieldW, FIELD_H)
        if (fieldFocused) {
            if (!wasFocused) ModSounds.gui(Sfx.CLICK)
            caret = 0.0f
            return true
        }
        if (save.contains(mx, my)) {
            createFromField()
            return true
        }
        if (importCode.contains(mx, my)) {
            val result = presets.importCode(GuiScreen.getClipboardString())
            if (result.startsWith("!")) {
                say(result.substring(1), true)
            } else {
                say("Imported \"$result\" (load it to use it)", false)
                reveal(result)
            }
            return true
        }
        if (folder.contains(mx, my)) {
            ModSounds.gui(Sfx.CLICK)
            openFolder()
            return true
        }
        if (!inside(mx, my, x - 6.0f, listY, w + 6.0f, listH)) return inside(mx, my, x, y, w, h)

        val list = visible()
        val i = Math.floor(((my - listY + bar.scroll) / rowH()).toDouble()).toInt()
        if (i !in list.indices) return true
        val p = list[i]
        val ry = listY + i * rowH() - bar.scroll
        val rp = pills(i)
        val all = p.name == hoverRow || p.name == deleteArmed || p.name == renaming
        layoutRow(rp, ry, all, p.name == deleteArmed)
        if (rp.load.contains(mx, my) && !p.isBroken) {
            val warning = presets.load(p)
            val loaded = "Loaded \"${p.name}\""
            say(if (warning == null) loaded else "$loaded. $warning", warning != null, Sfx.SUCCESS)
            return true
        }
        if (all && rp.update.contains(mx, my) && !p.isBroken) {
            report(presets.update(p), "Updated \"${p.name}\" with the current settings")
            return true
        }
        if (all && rp.duplicate.contains(mx, my) && !p.isBroken) {
            report(presets.duplicate(p), "Duplicated \"${p.name}\"")
            return true
        }
        if (all && rp.export.contains(mx, my) && !p.isBroken) {
            GuiScreen.setClipboardString(presets.exportCode(p))
            say("Code of \"${p.name}\" copied (without your weather city)", false)
            return true
        }
        if (all && rp.delete.contains(mx, my)) {
            if (p.name == deleteArmed) {
                deleteArmed = null
                report(presets.delete(p), "Deleted \"${p.name}\"")
            } else {
                deleteArmed = p.name
                deleteUntil = System.currentTimeMillis() + 3000L
                ModSounds.gui(Sfx.CONFIRM)
            }
            return true
        }
        if (p.isBroken) return true
        val onPencil = pencilX > 0.0f && inside(mx, my, pencilX - 2.0f, ry + 3.0f, 14.0f, 18.0f)
        val onName = my < ry + 20.0f
        val now = System.currentTimeMillis()
        val doubleClick = p.name == lastClick && now - lastClickMs < 400L
        lastClick = p.name
        lastClickMs = now
        if (onPencil || onName && doubleClick) {
            renaming = p.name
            renameText = p.name
            caret = 0.0f
            ModSounds.gui(Sfx.CLICK)
        }
        return true
    }

    fun mouseDrag(mx: Float, my: Float) {
        bar.mouseDrag(mx, my)
    }

    fun mouseUp() {
        bar.mouseUp()
    }

    fun wheel(mx: Float, my: Float, dWheel: Int) {
        if (inside(mx, my, x - 8.0f, listY, w + 20.0f, listH)) bar.wheel(dWheel)
    }

    fun isFocused(): Boolean = fieldFocused || renaming != null

    fun unfocus() {
        fieldFocused = false
        if (renaming != null) commitRename()
    }

    fun keyTyped(c: Char, key: Int): Boolean {
        if (renaming != null) {
            when (key) {
                1 -> renaming = null
                28, 156 -> commitRename()
                else -> {
                    renameText = edit(renameText, c, key)
                    ModSounds.key()
                }
            }
            caret = 0.0f
            return true
        }
        if (fieldFocused) {
            when (key) {
                1 -> fieldFocused = false
                28, 156 -> createFromField()
                else -> {
                    fieldText = edit(fieldText, c, key)
                    ModSounds.key()
                }
            }
            caret = 0.0f
            return true
        }
        return false
    }

    private fun createFromField() {
        val name = trimName(fieldText)
        val error = presets.create(name)
        if (error != null) {
            say(error, true)
            fieldFocused = true
            return
        }
        say("Saved the current settings as \"$name\"", false)
        fieldText = ""
        fieldFocused = false
        reveal(name)
    }

    private fun commitRename() {
        val from = renaming
        renaming = null
        if (from == null) return
        val p = presets.find(from) ?: return
        val newName = trimName(renameText)
        if (newName == p.name) return
        val error = presets.rename(p, renameText)
        if (error != null) {
            say(error, true)
        } else {
            say("Renamed to \"$newName\"", false)
        }
    }

    private fun report(error: String?, success: String) {
        if (error != null) say(error, true) else say(success, false)
    }

    private fun reveal(name: String) {
        for ((i, preset) in presets.list().withIndex()) {
            if (!preset.name.equals(name, ignoreCase = true)) continue
            bar.reveal(i * rowH(), rowH())
            return
        }
    }

    private fun openFolder() {
        val dir = presets.dir
        val thread = Thread({
            try {
                OpenFolder.open(dir)
            } catch (e: Throwable) {
                Core.LOG.warn("Could not open {}", dir, e)
            }
        }, "Julia open folder")
        thread.isDaemon = true
        thread.start()
    }

    fun tooltip(mx: Float, my: Float): String? {
        if (save.contains(mx, my)) return "Saves every setting of the mod under the name on the left"
        if (importCode.contains(mx, my)) {
            return "Adds the preset whose code is on the clipboard (FVP2-\u2026, from the game or the website; older FVP1-\u2026 codes too)"
        }
        if (folder.contains(mx, my)) return ".zywl/visuals/presets: one .json file per preset"
        if (hoverRow == null) return null
        val rp = rows.getOrNull(hoverIndex) ?: return null
        return when {
            rp.load.contains(mx, my) -> "Applies this preset now"
            rp.all && rp.update.contains(mx, my) -> "Overwrites this preset with the current settings"
            rp.all && rp.duplicate.contains(mx, my) -> "Makes a copy of this preset"
            rp.all && rp.export.contains(mx, my) -> "Copies this preset as a code to share (your weather city is left out)"
            rp.all && rp.delete.contains(mx, my) -> "Deletes this preset (click twice)"
            else -> "Double-click the name to rename it"
        }
    }

    fun typeNameForTest(name: String) {
        fieldText = name
    }

    fun createForTest() {
        createFromField()
    }

    fun messageForTest(): String? = message

    private class RowPills {
        val load = Pill()
        val update = Pill()
        val duplicate = Pill()
        val export = Pill()
        val delete = Pill()
        var all = false
    }

    private companion object {
        const val TOP = 64.0f
        const val FIELD_H = 22.0f
        const val MODIFIED = -19129

        fun rowH(): Float = if (Density.dense()) 30.0f else if (Density.compact()) 36.0f else 44.0f

        fun nameY(): Float = if (Density.dense()) 10.0f else if (Density.compact()) 11.0f else 12.0f

        fun subY(): Float = if (Density.dense()) 16.5f else if (Density.compact()) 19.0f else 21.0f

        fun nameSize(): Float = if (Density.dense()) 8.8f else if (Density.compact()) 9.4f else 10.0f

        fun subSize(): Float = if (Density.dense()) 7.2f else if (Density.compact()) 7.6f else 8.2f

        fun pencil(cx: Float, cy: Float, color: Int) {
            for (i in 0 until 7) {
                val t = i.toFloat() / 6.0f
                Ui.circle(cx - 3.5f + 7.0f * t, cy + 3.5f - 7.0f * t, 0.9f, color)
            }
            Ui.circle(cx - 4.0f, cy + 4.0f, 0.7f, color)
        }

        fun edit(text: String, c: Char, key: Int): String {
            if (key == 14) return text.dropLast(1)
            if (GuiScreen.isKeyComboCtrlA(key)) return ""
            val add = if (GuiScreen.isKeyComboCtrlV(key)) GuiScreen.getClipboardString() else c.toString()
            return TextSetting.clean(text + TextSetting.clean(add, 32), 32)
        }

        fun tail(text: String, size: Float, maxWidth: Float): String {
            var s = text
            while (s.isNotEmpty() && Ui.width(s, size) > maxWidth) s = s.substring(1)
            return s
        }

        fun inside(mx: Float, my: Float, x: Float, y: Float, w: Float, h: Float): Boolean =
            mx >= x && mx < x + w && my >= y && my < y + h

        fun trimName(text: String): String = text.trim { it <= ' ' }
    }
}
