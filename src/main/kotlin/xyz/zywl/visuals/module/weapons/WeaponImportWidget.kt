/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.weapons

import java.util.regex.Pattern
import xyz.zywl.visuals.gui.Theme
import xyz.zywl.visuals.gui.Ui
import xyz.zywl.visuals.gui.widget.Pill
import xyz.zywl.visuals.gui.widget.Widget

internal class WeaponImportWidget(private val module: WeaponsModule) : Widget() {
    private val importPill = Pill()
    private val folderPill = Pill()
    private val reloadPill = Pill()
    private val lines = ArrayList<String>()
    private val colors = ArrayList<Int>()

    private fun layoutText(accent: Int) {
        lines.clear()
        colors.clear()
        val message = module.importMessage()
        if (message != null) {
            wrap(message, if (module.importError()) Theme.DANGER else accent)
        }
        for ((name, problem) in module.library.importProblems()) {
            wrap("\"$name\" isn't loaded: $problem.", Theme.DANGER)
        }
    }

    private fun wrap(text: String, color: Int) {
        val line = StringBuilder()
        var added = 0
        for (word in SPACE.split(text)) {
            val next = if (line.isEmpty()) word else "$line $word"
            if (Ui.width(next, SIZE) > w && line.isNotEmpty()) {
                if (added == 2) {
                    line.append(" ").append(word)
                    continue
                }
                lines.add(line.toString())
                colors.add(color)
                ++added
                line.setLength(0)
                line.append(word)
                continue
            }
            line.setLength(0)
            line.append(next)
        }
        if (line.isNotEmpty()) {
            lines.add(Ui.ellipsize(line.toString(), SIZE, w, false))
            colors.add(color)
        }
    }

    override fun height(): Float = 26.0f + (if (lines.isEmpty()) 14.0f else lines.size.toFloat() * LINE + 4.0f)

    override fun render(mx: Float, my: Float, dt: Float, accent: Int) {
        layoutText(accent)
        var bx = x
        val imp = if (WeaponImport.isPicking()) "Picking\u2026" else "Import model\u2026"
        bx += importPill.layout(bx, y, imp) + 6.0f
        bx += folderPill.layout(bx, y, "Open folder") + 6.0f
        val rel = if (WeaponImport.isReloading()) "Reloading\u2026" else "Reload"
        reloadPill.layout(bx, y, rel)
        importPill.draw(imp, mx, my, dt, accent, true, !WeaponImport.isPicking())
        folderPill.draw("Open folder", mx, my, dt, accent, false, true)
        reloadPill.draw(rel, mx, my, dt, accent, false, !WeaponImport.isReloading())
        val ty = y + 26.0f
        if (lines.isEmpty()) {
            val n = module.library.imported().size
            val message = if (n == 0) {
                "No imported weapons yet. Each one is a folder in .zywl/visuals/weapons."
            } else {
                val noun = if (n == 1) "imported weapon" else "imported weapons"
                "$n $noun: pick one under Weapons (Imported) to set its grip."
            }
            Ui.text(message, x, ty + 2.0f, SIZE, Theme.TEXT_MUTED)
            return
        }
        for (i in lines.indices) {
            Ui.text(lines[i], x, ty + i.toFloat() * LINE, SIZE, colors[i])
        }
    }

    override fun mouseDown(mx: Float, my: Float, button: Int): Boolean {
        if (!contains(mx, my)) return false
        if (button == 0) {
            when {
                importPill.contains(mx, my) -> WeaponImport.pick(module)
                folderPill.contains(mx, my) -> WeaponImport.openFolder(module)
                reloadPill.contains(mx, my) -> WeaponImport.reload(module)
            }
        }
        return true
    }

    private companion object {
        const val SIZE = 8.2f
        const val LINE = 11.0f
        val SPACE = Pattern.compile(" ")
    }
}
