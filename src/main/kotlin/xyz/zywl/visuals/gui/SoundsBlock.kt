/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.gui

import xyz.zywl.visuals.gui.widget.Widget
import xyz.zywl.visuals.setting.Setting
import xyz.zywl.visuals.sound.SoundSettings

@JvmSuppressWildcards
internal class SoundsBlock(sounds: SoundSettings) {
    private val settings = sounds.all()
    private val widgets = Array(settings.size) { ZywlScreen.createWidget(null, settings[it]) }
    private var pressed: Widget? = null

    fun render(x: Float, y: Float, w: Float, keys: Set<String>?, mx: Float, my: Float, dt: Float, accent: Int): Float {
        var nextY = y
        for (i in widgets.indices) {
            val widget = widgets[i]
            val setting = settings[i]
            val show = setting.isVisible && (keys == null || key(setting) in keys)
            if (!show) {
                widget.y = HIDDEN
                continue
            }
            widget.x = x
            widget.y = nextY
            widget.w = w
            widget.appear = 1.0f
            widget.render(mx, my, dt, accent)
            nextY += widget.height() + 2.0f
        }
        return nextY - y
    }

    fun mouseDown(mx: Float, my: Float, button: Int): Boolean {
        pressed = null
        for (widget in widgets) {
            if (widget.y == HIDDEN || !widget.mouseDown(mx, my, button)) continue
            pressed = widget
            return true
        }
        return false
    }

    fun pressed(): Widget? = pressed

    fun tooltip(mx: Float, my: Float): String? {
        for (widget in widgets) {
            if (widget.y != HIDDEN) widget.tooltip(mx, my)?.let { return it }
        }
        return null
    }

    companion object {
        private const val HIDDEN = -10000.0f

        @JvmStatic
        fun key(setting: Setting): String = "sound:" + setting.id
    }
}
