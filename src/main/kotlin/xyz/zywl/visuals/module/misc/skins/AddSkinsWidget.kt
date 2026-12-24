/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.misc.skins

import xyz.zywl.visuals.gui.Theme
import xyz.zywl.visuals.gui.Ui
import xyz.zywl.visuals.gui.widget.Pill
import xyz.zywl.visuals.gui.widget.Widget
import xyz.zywl.visuals.sound.ModSounds
import xyz.zywl.visuals.sound.Sfx

internal class AddSkinsWidget(private val skins: Skins) : Widget() {
    private val upload = Pill()
    private val folder = Pill()
    private val reload = Pill()
    private var refreshed = false

    private fun lines(message: String?): List<String> {
        val lines = ArrayList<String>()
        if (message == null) return lines
        val line = StringBuilder()
        val words = message.split(' ').dropLastWhile { it.isEmpty() }
        for (i in words.indices) {
            val next = if (line.isEmpty()) words[i] else line.toString() + " " + words[i]
            if (Ui.width(next, MESSAGE_SIZE) > w && line.isNotEmpty()) {
                lines.add(line.toString())
                line.clear()
                line.append(words[i])
                if (lines.size != MESSAGE_LINES - 1) continue
                for (j in i + 1 until words.size) {
                    line.append(' ').append(words[j])
                }
                break
            }
            line.clear()
            line.append(next)
        }
        if (line.isNotEmpty()) {
            lines.add(Ui.ellipsize(line.toString(), MESSAGE_SIZE, w, false))
        }
        return lines
    }

    override fun height(): Float {
        val m = skins.library().message()
        return 26.0f + (if (m == null) 0.0f else lines(m).size.toFloat() * MESSAGE_LINE + 3.0f)
    }

    override fun render(mx: Float, my: Float, dt: Float, accent: Int) {
        val lib = skins.library()
        if (!refreshed) {
            refreshed = true
            lib.refresh()
        }
        val up = if (SkinFiles.isPicking()) "Picking\u2026" else "Upload PNG\u2026"
        var bx = x
        bx += upload.layout(bx, y, up) + 6.0f
        bx += folder.layout(bx, y, "Open folder") + 6.0f
        reload.layout(bx, y, "Reload")
        upload.draw(up, mx, my, dt, accent, true, !SkinFiles.isPicking())
        folder.draw("Open folder", mx, my, dt, accent, false, true)
        reload.draw("Reload", mx, my, dt, accent, false, true)
        val m = lib.message()
        if (m != null) {
            val ls = lines(m)
            val color = if (lib.messageIsError()) Theme.DANGER else accent
            for (i in ls.indices) {
                Ui.text(ls[i], x, y + 26.0f + i.toFloat() * MESSAGE_LINE, MESSAGE_SIZE, color)
            }
        }
    }

    override fun mouseDown(mx: Float, my: Float, button: Int): Boolean {
        if (!contains(mx, my)) return false
        if (button != 0) return true
        val lib = skins.library()
        if (upload.contains(mx, my) && !SkinFiles.isPicking()) {
            ModSounds.gui(Sfx.CLICK)
            SkinFiles.pick(lib)
        } else if (folder.contains(mx, my)) {
            ModSounds.gui(Sfx.CLICK)
            SkinFiles.openFolder(lib.getDir())
        } else if (reload.contains(mx, my)) {
            ModSounds.gui(Sfx.CLICK)
            lib.refresh()
            lib.say("Looked at the skins folder again.", false)
        }
        return true
    }

    override fun tooltip(mx: Float, my: Float): String? {
        if (upload.contains(mx, my)) {
            return "Pick PNG skins: 64\u00d764, 64\u00d732 (old skins), or HD up to 1024\u00d71024, 8 MB at most. They are checked, then copied into the skins folder"
        }
        if (folder.contains(mx, my)) return ".zywl/visuals/skins: drop PNG skins there, then press Reload"
        if (reload.contains(mx, my)) return "Looks at the skins folder again"
        return null
    }

    private companion object {
        const val MESSAGE_SIZE = 8.2f
        const val MESSAGE_LINE = 11.0f
        const val MESSAGE_LINES = 3
    }
}
