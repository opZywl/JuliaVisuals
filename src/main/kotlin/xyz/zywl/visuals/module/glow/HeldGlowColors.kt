/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.glow

import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.setting.ColorSetting

/** Builds the first-person item glow color ramp without allocating per sample or frame. */
internal class HeldGlowColors {
    private val hsv = FloatArray(3)

    fun sample(color: ColorSetting, around: Boolean, out: IntArray) {
        val effective = effective(color)
        val rainbow = around && effective.mode == ColorSetting.Mode.CHROMA
        for (i in out.indices) {
            val t = i.toFloat() / (out.size - 1).toFloat()
            if (rainbow) {
                ColorUtil.toHsv(effective.colorA, hsv)
                val hue = hsv[0].toDouble() + ColorSetting.clock() * effective.chromaSpeed * 0.2 + t.toDouble()
                out[i] = ColorUtil.withAlpha(
                    ColorUtil.hsv((hue - Math.floor(hue)).toFloat(), effective.chromaSaturation, effective.chromaBrightness),
                    ColorUtil.alpha(effective.colorA)
                )
            } else {
                out[i] = color.getColor(t)
            }
        }
    }

    fun mirrors(color: ColorSetting, around: Boolean): Boolean =
        around && effective(color).mode != ColorSetting.Mode.CHROMA

    private fun effective(color: ColorSetting): ColorSetting =
        if (color.mode == ColorSetting.Mode.GLOBAL) ColorSetting.global ?: color else color
}
