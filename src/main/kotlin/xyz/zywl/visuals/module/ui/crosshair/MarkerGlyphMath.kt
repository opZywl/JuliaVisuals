/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.ui.crosshair

/** Alpha and easing curves for screen-space marker glyphs. */
internal object MarkerGlyphMath {
    @JvmStatic
    fun fade(progress: Float, calm: Boolean): Float {
        val alpha = if (progress < 0.55f) 1.0f else 1.0f - (progress - 0.55f) / 0.45f
        return Math.max(0.0f, alpha) * (if (calm) 0.65f else 1.0f)
    }

    @JvmStatic
    fun easeOut(progress: Float): Float {
        val remaining = 1.0f - Math.min(1.0f, Math.max(0.0f, progress))
        return 1.0f - remaining * remaining * remaining
    }
}
