/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.watermark.music

import xyz.zywl.visuals.module.watermark.IslandStyle
import xyz.zywl.visuals.render.ColorUtil

internal class MusicColors(private val covers: CoverTexture) {
    private var first = 0
    private var second = 0
    private var rainbow = false
    private var turn = 0.0f
    private var light = false
    var ink = 0
        private set
    var dark = 0
        private set

    fun set(kind: MusicColor, s: IslandStyle, x: Float, width: Float, clock: Double) {
        light = s.light
        ink = s.text
        dark = if (s.light) 0xFF2A2433.toInt() else 0xFF17141F.toInt()
        rainbow = kind == MusicColor.RAINBOW
        turn = (clock * 0.09 % 1.0).toFloat()
        val left = s.accentAt(x)
        val right = s.accentAt(x + width)
        when (kind) {
            MusicColor.COVER -> {
                first = fit(covers.vivid(left))
                second = fit(covers.second(right))
            }
            MusicColor.GLOBAL -> {
                first = s.globalAt(x)
                second = s.globalAt(x + width)
            }
            MusicColor.TEXT -> {
                first = s.text
                second = s.text
            }
            else -> {
                first = left
                second = right
            }
        }
    }

    fun at(place: Float): Int {
        if (!rainbow) return ColorUtil.lerp(first, second, place.coerceIn(0.0f, 1.0f))
        return fit(java.awt.Color.HSBtoRGB(turn + place * 0.55f, 0.58f, 1.0f))
    }

    private fun fit(color: Int): Int = if (light) ColorUtil.lerp(color, BLACK, 0.34f) else color

    private companion object {
        const val BLACK = 0xFF000000.toInt()
    }
}
