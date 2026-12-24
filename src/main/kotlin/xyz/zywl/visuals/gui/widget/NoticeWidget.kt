/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.gui.widget

import kotlin.math.abs
import xyz.zywl.visuals.gui.Theme
import xyz.zywl.visuals.gui.Ui
import xyz.zywl.visuals.module.Module
import xyz.zywl.visuals.render.ColorUtil

class NoticeWidget(private val module: Module) : Widget() {
    private val lines = ArrayList<String>()
    private var wrappedText: String? = null
    private var wrappedWidth = 0.0f

    override val isVisible: Boolean
        get() = module.notice != null

    override fun height(): Float {
        val notice = module.notice
        if (notice == null) {
            return if (lines.isEmpty()) 0.0f else 18.0f + lines.size * LINE
        }
        wrap(notice.text)
        return 18.0f + lines.size * LINE
    }

    private fun wrap(text: String?) {
        val width = w - 40.0f
        if (text!! == wrappedText && abs(width - wrappedWidth) < 0.5f) {
            return
        }
        wrappedText = text
        wrappedWidth = width
        lines.clear()
        val line = StringBuilder()
        for (word in text.split(SPACE).dropLastWhile { it.isEmpty() }) {
            val candidate = if (line.isEmpty()) word else "$line $word"
            if (line.isNotEmpty() && Ui.width(candidate, SIZE) > width) {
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

    override fun render(mx: Float, my: Float, dt: Float, accent: Int) {
        val notice = module.notice ?: return
        wrap(notice.text)
        val boxH = height() - 8.0f
        val tone = if (notice.blocking) Theme.DANGER else accent
        Ui.roundRect(x, y + 2.0f, w, boxH, 8.0f, ColorUtil.withAlpha(tone, 0.12f))
        Ui.outline(x, y + 2.0f, w, boxH, 8.0f, 0.8f, ColorUtil.withAlpha(tone, 0.45f))
        val badgeX = x + 14.0f
        val badgeY = y + 2.0f + 7.0f + 5.5f
        Ui.circle(badgeX, badgeY, 6.5f, ColorUtil.withAlpha(tone, 0.9f))
        val mark = if (notice.blocking) "!" else "i"
        Ui.textMiddle(mark, badgeX - Ui.widthBold(mark, 8.4f) / 2.0f, badgeY, 8.4f, -1, true)
        var lineY = y + 2.0f + 7.0f
        for (line in lines) {
            Ui.text(line, x + 28.0f, lineY, SIZE, Theme.TEXT)
            lineY += LINE
        }
    }

    private companion object {
        private const val SIZE = 8.6f
        private const val LINE = 11.0f
        private val SPACE = Regex(" ")
    }
}
