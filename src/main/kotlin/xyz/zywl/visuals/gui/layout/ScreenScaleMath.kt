/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.gui.layout

internal object ScreenScaleMath {
    private const val BASE_PX = 1.862069f

    @JvmStatic
    fun autoPx(displayWidth: Int, displayHeight: Int): Float =
        Math.max(0.75f, Math.min(displayHeight.toFloat() / 580.0f, displayWidth.toFloat() / 900.0f))

    @JvmStatic
    fun manualPx(percent: Float): Float = BASE_PX * percent / 100.0f

    @JvmStatic
    fun clampPx(displayWidth: Int, displayHeight: Int, wantedPx: Float): Float {
        val most = Math.min(displayWidth.toFloat() / 440.0f, displayHeight.toFloat() / 280.0f)
        return Math.max(0.5f, Math.min(wantedPx, most))
    }

    @JvmStatic
    fun scalePercent(targetPx: Float): Int = Math.round(targetPx / BASE_PX * 100.0f)
}
