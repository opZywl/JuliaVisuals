/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.gui.widget

import xyz.zywl.visuals.gui.Density
import xyz.zywl.visuals.gui.Theme
import xyz.zywl.visuals.gui.Ui
import xyz.zywl.visuals.gui.layout.LayoutPage
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing

class PageLinkWidget(private val page: LayoutPage, private val onOpen: Runnable) : Widget() {
    override fun height(): Float = if (Density.compact()) Density.row() + 3.0f else H

    override val isVisible: Boolean
        get() = page.settings().any { it.isVisible }

    override fun render(mx: Float, my: Float, dt: Float, accent: Int) {
        animateHover(contains(mx, my), dt)
        val h = height()
        val centerY = y + h / 2.0f
        val textSize = Density.text()
        Ui.roundRect(x - 6.0f, y + 2.0f, w + 12.0f, h - 4.0f, 8.0f, ColorUtil.lerp(ColorUtil.mulAlpha(Theme.SURFACE, 0.6f), Theme.SURFACE_HOVER, hover))
        Ui.textMiddle(page.title, x + 4.0f, centerY, textSize, Theme.TEXT, false)
        val visible = page.settings().count { it.isVisible }
        val count = "$visible " + if (visible == 1) "setting" else "settings"
        val titleW = Ui.width(page.title, textSize)
        Ui.textMiddle(count, x + 4.0f + titleW + 10.0f, centerY, Density.small(), Theme.TEXT_MUTED, false)
        val arrowX = x + w - 8.0f + Easing.outCubic(hover) * 2.0f
        chevron(arrowX, centerY, ColorUtil.lerp(Theme.TEXT_MUTED, accent, 0.35f + 0.65f * hover))
    }

    override fun mouseDown(mx: Float, my: Float, button: Int): Boolean {
        if (button == 0 && contains(mx, my)) {
            onOpen.run()
            return true
        }
        return false
    }

    override fun tooltip(mx: Float, my: Float): String? {
        if (!contains(mx, my)) {
            return null
        }
        return page.description ?: "Open " + page.title
    }

    companion object {
        private const val H = 30.0f

        internal fun chevron(centerX: Float, centerY: Float, color: Int) {
            for (k in 0..4) {
                val t = k / 4.0f
                Ui.circle(centerX - 2.6f + t * 2.6f, centerY - 3.4f + t * 3.4f, 0.75f, color)
                Ui.circle(centerX - 2.6f + t * 2.6f, centerY + 3.4f - t * 3.4f, 0.75f, color)
            }
        }
    }
}
