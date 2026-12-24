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
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.sound.ModSounds
import xyz.zywl.visuals.sound.Sfx

class SectionLinkWidget(private val title: String?, private val where: String?, private val tooltipText: String?, private val go: Runnable) : Widget() {
    override fun height(): Float = if (Density.compact()) Density.row() + 3.0f else H

    override fun render(mx: Float, my: Float, dt: Float, accent: Int) {
        animateHover(contains(mx, my), dt)
        val h = height()
        val centerY = y + h / 2.0f
        val textSize = Density.text()
        Ui.roundRect(x - 6.0f, y + 2.0f, w + 12.0f, h - 4.0f, 8.0f, ColorUtil.lerp(ColorUtil.mulAlpha(Theme.SURFACE, 0.6f), Theme.SURFACE_HOVER, hover))
        Ui.registerControl(x - 6.0f, y + 2.0f, w + 12.0f, h - 4.0f, title)
        Ui.textMiddle(title, x + 4.0f, centerY, textSize, Theme.TEXT, false)
        val titleW = Ui.width(title, textSize)
        Ui.textMiddle(Ui.ellipsize(where, Density.small(), max(0.0f, w - titleW - 30.0f), false), x + 4.0f + titleW + 10.0f, centerY, Density.small(), Theme.TEXT_MUTED, false)
        val arrowX = x + w - 8.0f + Easing.outCubic(hover) * 2.0f
        PageLinkWidget.chevron(arrowX, centerY, ColorUtil.lerp(Theme.TEXT_MUTED, accent, 0.35f + 0.65f * hover))
    }

    override fun mouseDown(mx: Float, my: Float, button: Int): Boolean {
        if (button == 0 && contains(mx, my)) {
            ModSounds.gui(Sfx.SECTION)
            go.run()
            return true
        }
        return false
    }

    override fun tooltip(mx: Float, my: Float): String? = if (contains(mx, my)) tooltipText else null

    private companion object {
        private const val H = 30.0f
    }
}
