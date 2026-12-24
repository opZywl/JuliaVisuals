/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.gui.widget

import kotlin.math.max
import xyz.zywl.visuals.gui.Density
import xyz.zywl.visuals.gui.Theme
import xyz.zywl.visuals.gui.Ui
import xyz.zywl.visuals.setting.Setting

class NoteWidget(private val setting: Setting) : Widget() {
    private val lines = ArrayList<String>()
    private var wrappedFor = -1.0f
    private var wrappedSize = -1.0f

    private fun wrap() {
        val size = textSize()
        if (w == wrappedFor && size == wrappedSize || w <= 0.0f) {
            return
        }
        wrappedFor = w
        wrappedSize = size
        lines.clear()
        val line = StringBuilder()
        for (word in setting.description.split(SPACE).dropLastWhile { it.isEmpty() }) {
            val candidate = if (line.isEmpty()) word else "$line $word"
            if (Ui.width(candidate, size) > w && line.isNotEmpty()) {
                lines.add(line.toString())
                line.setLength(0)
                line.append(word)
            } else {
                line.setLength(0)
                line.append(candidate)
            }
        }
        if (line.isNotEmpty()) {
            lines.add(line.toString())
        }
    }

    override fun height(): Float {
        wrap()
        return max(1, lines.size) * lineHeight() + (if (Density.compact()) 3.0f else 6.0f)
    }

    override val isVisible: Boolean
        get() = setting.isVisible

    override fun render(mx: Float, my: Float, dt: Float, accent: Int) {
        wrap()
        for (i in lines.indices) {
            Ui.text(lines[i], x, y + 2.0f + i * lineHeight(), textSize(), Theme.TEXT_MUTED)
        }
    }

    private companion object {
        private val SPACE = Regex(" ")

        private fun textSize(): Float = if (Density.compact()) 7.4f else 8.0f

        private fun lineHeight(): Float = if (Density.compact()) 10.0f else 11.0f
    }
}
