/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.gui.widget

import xyz.zywl.visuals.gui.Theme
import xyz.zywl.visuals.gui.Ui
import xyz.zywl.visuals.module.watermark.IslandIcons
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing

internal class PreviewButton {
    private var hover = 0.0f
    private var centerX = OFF_SCREEN
    private var centerY = OFF_SCREEN

    fun render(x: Float, y: Float, mx: Float, my: Float, dt: Float) {
        centerX = x
        centerY = y
        hover = Easing.approach(hover, if (contains(mx, my)) 1.0f else 0.0f, 18.0f, dt)
        Ui.registerControl(x - RADIUS, y - RADIUS, RADIUS * 2.0f, RADIUS * 2.0f, "\u25b6")
        Ui.circle(x, y, RADIUS, ColorUtil.lerp(Theme.PILL, Theme.ACCENT_SOFT_HOVER, hover))
        IslandIcons.drawPlay(x + 0.7f, y, 8.45f, ColorUtil.lerp(Theme.TEXT_DIM, Theme.TEXT, hover))
    }

    fun contains(mx: Float, my: Float): Boolean {
        val dx = mx - centerX
        val dy = my - centerY
        return dx * dx + dy * dy <= HIT_RADIUS * HIT_RADIUS
    }

    companion object {
        private const val RADIUS = 6.5f
        private const val HIT_RADIUS = 8.5f
        private const val OFF_SCREEN = -10000.0f

        fun tooltip(): String = "Play it"
    }
}
