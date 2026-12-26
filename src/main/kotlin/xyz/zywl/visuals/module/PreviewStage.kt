/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module

class PreviewStage(
    @JvmField val yaw: Float,
    @JvmField val sway: Float,
    @JvmField val pitch: Float,
    @JvmField val distance: Float,
    @JvmField val focus: Float,
) {
    fun yawAt(seconds: Double): Float = yaw + sway * Math.sin(seconds * 0.55).toFloat()
}
