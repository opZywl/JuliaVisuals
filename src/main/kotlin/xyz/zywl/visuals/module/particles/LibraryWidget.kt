/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.particles

import java.util.regex.Pattern
import net.minecraft.client.gui.GuiScreen
import xyz.zywl.visuals.gui.Theme
import xyz.zywl.visuals.gui.Ui
import xyz.zywl.visuals.gui.search.SearchList
import xyz.zywl.visuals.gui.widget.Pill
import xyz.zywl.visuals.gui.widget.Widget

internal class LibraryWidget(private val module: ParticlesModule) : Widget(), SearchList {
    private val library = module.library
    private val importPill = Pill()
    private val folderPill = Pill()
    private val reloadPill = Pill()
    private val renamePill = Pill()
    private val deletePill = Pill()
    private var refreshed = false
    private var shown: List<ImageLibrary.Entry>? = null
    private var rowsY = 0.0f
    private var renaming: String? = null
    private var renameText = ""
    private var caret = 0.0f
    private var deleteArmed: String? = null
    private var deleteUntil = 0L
    private var hoverRow: String? = null
    private var filter: Set<Any>? = null

    private fun rows(): Int = shown?.size ?: 0

    private fun messageLines(message: String?): List<String> {
        val lines = ArrayList<String>()
        if (message == null) return lines
        val line = StringBuilder()
        val words = SPACE.split(message)
        for (i in words.indices) {
            val next = if (line.isEmpty()) words[i] else "$line " + words[i]
            if (Ui.width(next, MESSAGE_SIZE) > w && line.isNotEmpty()) {
                lines.add(line.toString())
                line.setLength(0)
                line.append(words[i])
                if (lines.size != MESSAGE_LINES - 1) continue
                for (j in i + 1 until words.size) line.append(' ').append(words[j])
                break
            }
            line.setLength(0)
            line.append(next)
        }
        if (line.isNotEmpty()) lines.add(Ui.ellipsize(line.toString(), MESSAGE_SIZE, w, false))
        return lines
    }

    private fun messageHeight(): Float {
        val message = library.message()
        return if (message == null) 0.0f else messageLines(message).size.toFloat() * MESSAGE_LINE + 3.0f
    }

    override fun height(): Float {
        val h = 26.0f + messageHeight()
        return h + (if (rows() == 0) 30.0f else rows().toFloat() * ROW) + 4.0f
    }

    override fun render(mx: Float, my: Float, dt: Float, accent: Int) {
        module.pageShown()
        if (!refreshed) {
            refreshed = true
            library.refresh()
        }
        caret += dt
        if (System.currentTimeMillis() > deleteUntil) deleteArmed = null
        val entries = library.entries()
        val keys = filter
        val displayed = if (keys == null) entries else entries.filterTo(ArrayList()) { keys.contains(it.name) }
        shown = displayed
        var bx = x
        val imp = if (ImageImport.isPicking()) "Picking…" else "Import image…"
        bx += importPill.layout(bx, y, imp) + 6.0f
        bx += folderPill.layout(bx, y, "Open folder") + 6.0f
        reloadPill.layout(bx, y, "Reload")
        importPill.draw(imp, mx, my, dt, accent, true, !ImageImport.isPicking())
        folderPill.draw("Open folder", mx, my, dt, accent, false, true)
        reloadPill.draw("Reload", mx, my, dt, accent, false, true)
        var ty = y + 26.0f
        val message = library.message()
        if (message != null) {
            val lines = messageLines(message)
            val color = if (library.messageIsError()) Theme.DANGER else accent
            for (i in lines.indices) {
                Ui.text(lines[i], x, ty + i.toFloat() * MESSAGE_LINE, MESSAGE_SIZE, color)
            }
            ty += lines.size.toFloat() * MESSAGE_LINE + 3.0f
        }
        rowsY = ty
        if (rows() == 0) {
            val lines = messageLines("No images yet: import one, or drop images (PNG, JPG, GIF, BMP) into the folder and press Reload.")
            for (i in lines.indices) {
                Ui.text(lines[i], x, ty + 4.0f + i.toFloat() * MESSAGE_LINE, MESSAGE_SIZE, Theme.TEXT_MUTED)
            }
            return
        }
        hoverRow = null
        for (i in displayed.indices) drawRow(displayed[i], rowsY + i.toFloat() * ROW, mx, my, dt, accent)
    }

    private fun drawRow(entry: ImageLibrary.Entry, ry: Float, mx: Float, my: Float, dt: Float, accent: Int) {
        val over = mx >= x - 4.0f && mx < x + w + 4.0f && my >= ry && my < ry + ROW - 2.0f
        if (over) {
            hoverRow = entry.name
            Ui.roundRect(x - 4.0f, ry, w + 8.0f, 34.0f, 7.0f, Theme.SURFACE_HOVER)
        }
        Ui.checker(x, ry + 3.0f, THUMB, THUMB, 5.0f, 3.5f)
        if (entry.state === ImageLibrary.State.READY) {
            Ui.image(entry.texture, x, ry + 3.0f, THUMB, THUMB, 0.0f, 0.0f, 1.0f, 1.0f, -1)
        }
        Ui.outline(x, ry + 3.0f, THUMB, THUMB, 5.0f, 0.8f, Theme.OUTLINE_HOVER)
        val nx = x + THUMB + 10.0f
        var right = x + w
        val armed = entry.name == deleteArmed
        val del = if (armed) "Click again" else "Delete"
        val ren = "Rename"
        val pills = over || armed || entry.name == renaming
        if (pills) {
            deletePill.layout(right - (Ui.width(del, 8.8f) + 20.0f), ry + 7.0f, del)
            renamePill.layout(deletePill.x - 6.0f - (Ui.width(ren, 8.8f) + 20.0f), ry + 7.0f, ren)
            right = renamePill.x - 8.0f
        }
        if (entry.name == renaming) {
            val fw = Math.max(80.0f, right - nx)
            Ui.roundRect(nx - 3.0f, ry + 3.0f, fw, 15.0f, 4.0f, Theme.SURFACE)
            Ui.accentOutline(nx - 3.0f, ry + 3.0f, fw, 15.0f, 4.0f, 0.9f, accent)
            val shownText = Ui.ellipsize(renameText, 9.0f, fw - 12.0f, false)
            Ui.textMiddle(shownText, nx, ry + 10.5f, 9.0f, Theme.TEXT, false)
            if (caret % 1.0f < 0.55f) {
                Ui.rect(nx + Ui.width(shownText, 9.0f) + 1.0f, ry + 5.5f, 0.8f, 10.0f, Theme.TEXT)
            }
        } else {
            Ui.textMiddle(Ui.ellipsize(entry.name, 9.2f, right - nx, false), nx, ry + 10.5f, 9.2f, Theme.TEXT, false)
        }
        val info: String?
        val infoColor: Int
        when (entry.state) {
            ImageLibrary.State.READY -> {
                info = entry.sizes() + (if (entry.pixel) "  ·  pixel" else "  ·  smooth")
                infoColor = Theme.TEXT_DIM
            }
            ImageLibrary.State.ERROR -> {
                info = entry.error
                infoColor = Theme.DANGER
            }
            ImageLibrary.State.WAITING -> {
                info = "Processing…"
                infoColor = Theme.TEXT_DIM
            }
        }
        Ui.textMiddle(Ui.ellipsize(info, MESSAGE_SIZE, right - nx, false), nx, ry + 24.0f, MESSAGE_SIZE, infoColor, false)
        if (pills) {
            renamePill.draw(ren, mx, my, dt, accent, false, true)
            deletePill.draw(del, mx, my, dt, accent, armed, true)
        }
    }

    override fun mouseDown(mx: Float, my: Float, button: Int): Boolean {
        if (!contains(mx, my)) {
            if (renaming != null) commitRename()
            return false
        }
        if (button != 0) return true
        if (importPill.contains(mx, my)) {
            ImageImport.pick(library)
            return true
        }
        if (folderPill.contains(mx, my)) {
            ImageImport.openFolder(library)
            return true
        }
        if (reloadPill.contains(mx, my)) {
            library.refresh()
            library.say("Reloaded the particles folder", false)
            return true
        }
        val displayed = shown ?: return true
        for (i in displayed.indices) {
            val entry = displayed[i]
            val ry = rowsY + i.toFloat() * ROW
            if (my < ry || my >= ry + ROW - 2.0f) continue
            val pills = entry.name == hoverRow || entry.name == deleteArmed || entry.name == renaming
            if (pills && deletePill.contains(mx, my)) {
                if (entry.name == deleteArmed) {
                    deleteArmed = null
                    if (library.delete(entry.name)) {
                        module.critImages.remove(entry.name)
                        module.sharpImages.remove(entry.name)
                    }
                } else {
                    deleteArmed = entry.name
                    deleteUntil = System.currentTimeMillis() + 3000L
                }
                return true
            }
            if (pills && renamePill.contains(mx, my)) {
                if (entry.name == renaming) {
                    commitRename()
                } else {
                    renaming = entry.name
                    val dot = entry.name.lastIndexOf('.')
                    renameText = if (dot > 0) entry.name.substring(0, dot) else entry.name
                    caret = 0.0f
                }
                return true
            }
            if (renaming != null && entry.name != renaming) commitRename()
            return true
        }
        return true
    }

    private fun commitRename() {
        val from = renaming
        renaming = null
        if (from == null) return
        val to = library.rename(from, renameText)
        if (to != null && to != from) {
            module.critImages.rename(from, to)
            module.sharpImages.rename(from, to)
        }
    }

    override fun keyTyped(c: Char, key: Int): Boolean {
        if (renaming == null) return false
        when {
            key == 1 -> renaming = null
            key == 28 || key == 156 -> commitRename()
            key == 14 -> if (renameText.isNotEmpty()) renameText = renameText.substring(0, renameText.length - 1)
            GuiScreen.isKeyComboCtrlV(key) -> append(GuiScreen.getClipboardString())
            GuiScreen.isKeyComboCtrlA(key) -> renameText = ""
            else -> append(c.toString())
        }
        caret = 0.0f
        return true
    }

    private fun append(text: String?) {
        if (text == null) return
        for (ch in text) {
            if (ch < ' ' || ch == '\u007f' || "\\/:*?\"<>|".indexOf(ch) >= 0 || renameText.length >= 64) continue
            renameText += ch
        }
    }

    override val isFocused: Boolean
        get() = renaming != null

    override fun unfocus() {
        if (renaming != null) commitRename()
    }

    override fun searchItems(out: SearchList.Items) {
        for (entry in library.entries()) {
            out.item(entry.name, entry.name, null)
        }
    }

    override fun searchFilter(keys: Set<Any>?) {
        filter = keys
    }

    override fun reveal(key: Any?): Float {
        val all = library.entries()
        for (i in all.indices) {
            if (all[i].name == key) return 26.0f + messageHeight() + i.toFloat() * ROW
        }
        return -1.0f
    }

    override fun revealHeight(key: Any?): Float = 34.0f

    override fun searchVersion(): Int {
        var version = 1
        for (entry in library.entries()) {
            version = version * 31 + entry.name.hashCode() + (if (entry.state === ImageLibrary.State.READY) 1 else 0)
        }
        return version
    }

    override fun tooltip(mx: Float, my: Float): String? {
        if (importPill.contains(mx, my)) {
            return "Pick PNG, JPG, GIF (first frame) or BMP images, up to 25 MB (big ones are scaled down); they are copied into the particles folder"
        }
        if (folderPill.contains(mx, my)) return ".zywl/visuals/particles: drop images there, then press Reload"
        if (reloadPill.contains(mx, my)) return "Looks at the particles folder again"
        val displayed = shown
        if (displayed != null && hoverRow != null && !deletePill.contains(mx, my) && !renamePill.contains(mx, my)) {
            for (entry in displayed) {
                if (entry.name != hoverRow || entry.state !== ImageLibrary.State.ERROR || entry.error == null) continue
                return entry.error
            }
        }
        return null
    }

    private companion object {
        const val ROW = 36.0f
        const val THUMB = 28.0f
        const val MESSAGE_SIZE = 8.2f
        const val MESSAGE_LINE = 11.0f
        const val MESSAGE_LINES = 3
        val SPACE = Pattern.compile(" ")
    }
}
