/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.ui.crosshair

import xyz.zywl.visuals.gui.Ui
import xyz.zywl.visuals.module.watermark.IslandIcons
import xyz.zywl.visuals.render.ColorUtil

/** Emits only two-dimensional artwork at a supplied point. No game or entity state. */
internal object MarkerGlyphPainter {
    @JvmStatic
    fun drawHit(style: HitMarkers.HitStyle, x: Float, y: Float, size: Float, thickness: Float,
                color: Int, progress: Float, calm: Boolean, clear: Float) {
        val alpha = MarkerGlyphMath.fade(progress, calm)
        val pop = if (calm) 1f else 1f + 0.18f * Math.max(0f, 1f - progress * 5f)
        for (pass in 0..1) {
            val edge = pass == 0
            val col = passColor(edge, color, alpha)
            val t = if (edge) thickness + 1.5f else thickness
            when (style) {
                HitMarkers.HitStyle.BURST -> {
                    val start = Math.max(clear, 3f * size / 6f) + 9f * MarkerGlyphMath.easeOut(progress) * size / 6f
                    rays(x, y, start, start + size * 0.5f, 4, 45.0, 90.0, t, true, col)
                }
                HitMarkers.HitStyle.RING ->
                    Ui.arc(x, y, Math.max(clear, size * 0.5f) + size * 0.9f * MarkerGlyphMath.easeOut(progress), t, 0f, 360f, false, col)
                HitMarkers.HitStyle.DOT -> {
                    val radius = size * 0.35f * pop + if (edge) 0.75f else 0f
                    Ui.roundRect(x - radius, y - radius, radius * 2f, radius * 2f, radius, col)
                }
                else -> drawX(x, y, Math.max(size * 0.45f * pop, clear), size * pop, edge, t, col)
            }
        }
    }

    @JvmStatic
    fun drawKill(style: HitMarkers.KillStyle, x: Float, y: Float, size: Float, thickness: Float,
                 color: Int, progress: Float, calm: Boolean, clear: Float) {
        val alpha = MarkerGlyphMath.fade(progress, calm)
        val pop = if (calm) 1f else 1f + 0.25f * Math.max(0f, 1f - progress * 4f)
        for (pass in 0..1) {
            val edge = pass == 0
            val col = passColor(edge, color, alpha)
            val t = if (edge) thickness + 1.5f else thickness
            when (style) {
                HitMarkers.KillStyle.SKULL -> {
                    val side = size * 2.6f * pop + if (edge) 2f else 0f
                    IslandIcons.draw(IslandIcons.Icon.SKULL, x - side / 2f, y - side / 2f, side, col)
                }
                HitMarkers.KillStyle.RING_BURST -> {
                    val base = Math.max(clear, size * 0.6f)
                    val eased = MarkerGlyphMath.easeOut(progress)
                    Ui.arc(x, y, base + size * 1.2f * eased, t, 0f, 360f, false, col)
                    val start = base + size * (0.3f + 1.4f * eased)
                    rays(x, y, start, start + size * 0.45f, 8, 22.5, 45.0, t * 0.8f, true, col)
                }
                else -> drawX(x, y, Math.max(size * 0.4f * pop, clear), size * pop, edge, t, col)
            }
        }
    }

    private fun passColor(edge: Boolean, color: Int, alpha: Float): Int =
        if (edge) ColorUtil.mulAlpha(0xFF000000.toInt(), 0.45f * alpha)
        else ColorUtil.mulAlpha(color or 0xFF000000.toInt(), alpha)

    private fun drawX(x: Float, y: Float, start: Float, arm: Float, edge: Boolean, t: Float, col: Int) {
        val extra = if (edge) 0.75f else 0f
        rays(x, y, start - extra, start + arm + extra, 4, 45.0, 90.0, t, false, col)
    }

    private fun rays(x: Float, y: Float, r0: Float, r1: Float, count: Int, first: Double,
                     step: Double, t: Float, rounded: Boolean, col: Int) {
        for (i in 0 until count) {
            val angle = Math.toRadians(first + step * i)
            val cs = Math.cos(angle).toFloat()
            val sn = Math.sin(angle).toFloat()
            Ui.line(x + cs * r0, y + sn * r0, x + cs * r1, y + sn * r1, t, rounded, col)
        }
    }
}
