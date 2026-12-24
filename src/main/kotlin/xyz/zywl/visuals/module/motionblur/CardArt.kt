/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.motionblur

import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import xyz.zywl.visuals.gui.Theme
import xyz.zywl.visuals.gui.Ui
import xyz.zywl.visuals.render.ColorUtil

internal object CardArt {
    private const val PERIOD = 1.8f
    private const val COPIES = 5
    private const val COPY_GAP = 0.035f
    private const val STREAK = 0.1f
    private const val IDLE_BAR = 0xFFF1F3F8.toInt()

    fun draw(style: BlurStyle, x: Float, y: Float, w: Float, h: Float, time: Double, selected: Boolean, accent: Int) {
        val r = min(4.0f, h * 0.25f)
        Ui.roundRect(x, y, w, h, r, Theme.PREVIEW_STAGE)
        val phase = (time % PERIOD.toDouble() / PERIOD.toDouble()).toFloat()
        val barW = max(2.0f, h * 0.16f)
        val barH = h * 0.62f
        val pad = h * 0.3f
        val travel = w - pad * 2.0f - barW
        val by = y + (h - barH) / 2.0f
        val bar = if (selected) accent else IDLE_BAR
        Ui.pushScissor(x, y, w, h)
        val now = x + pad + travel * ease(phase)
        if (style.trails()) {
            for (k in COPIES downTo 1) {
                val p = phase - k.toFloat() * COPY_GAP
                if (p < 0.0f) {
                    continue
                }
                val a = 0.55.pow(k).toFloat() * (if (style.camera()) 0.6f else 1.0f)
                Ui.roundRect(x + pad + travel * ease(p), by, barW, barH, barW / 2.0f, ColorUtil.withAlpha(bar, a))
            }
        }
        if (style.camera()) {
            val from = x + pad + travel * ease(max(0.0f, phase - STREAK))
            if (now - from > 0.5f) {
                Ui.gradientH(from, by, now - from + barW * 0.5f, barH, barW / 2.0f, ColorUtil.withAlpha(bar, 0.0f), ColorUtil.withAlpha(bar, 0.75f))
            }
        }
        Ui.roundRect(now, by, barW, barH, barW / 2.0f, bar)
        Ui.popScissor()
    }

    private fun ease(t: Float): Float {
        val c = if (t < 0.0f) 0.0f else if (t > 1.0f) 1.0f else t
        return c * c * (3.0f - 2.0f * c)
    }
}
