/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.trails

internal class Stillness {
    private var ticks = 0
    private var fall = Double.NaN

    fun rests(moved: Double, motionY: Double): Boolean {
        ticks = if (moved >= STILL) 0 else if (motionY == fall) LASTING else ticks + 1
        fall = motionY
        return ticks >= LASTING
    }

    companion object {
        const val STILL = 0.02
        private const val LASTING = 3
    }
}
