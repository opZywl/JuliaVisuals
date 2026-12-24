/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.core

import net.minecraft.client.Minecraft

object GameClock {
    private var ticks = 0L
    private var now = Double.NaN
    private var dt = 0.0f
    private var paused = true
    private var frame = 0L
    private var partialTicks = 0.0f

    @JvmStatic
    internal fun tick(mc: Minecraft?) {
        if (mc!!.theWorld != null && !mc.isGamePaused) {
            ticks++
        }
    }

    @JvmStatic
    internal fun frame(mc: Minecraft?, partialTicks: Float) {
        frame++
        this.partialTicks = partialTicks
        paused = mc!!.theWorld == null || mc.isGamePaused
        if (paused) {
            dt = 0.0f
            return
        }
        val t = (ticks.toFloat() + Math.max(0.0f, Math.min(1.0f, partialTicks))).toDouble() / 20.0
        if (now.isNaN()) {
            now = t
            dt = 0.0f
            return
        }
        val d = t - now
        if (d > 0.0) {
            dt = Math.min(0.5, d).toFloat()
            now = t
        } else {
            dt = 0.0f
        }
    }

    @JvmStatic
    fun seconds(): Double = if (now.isNaN()) 0.0 else now

    @JvmStatic
    fun nanos(): Long = if (now.isNaN()) 0L else Math.round(now * 1.0E9)

    @JvmStatic
    fun millis(): Long = if (now.isNaN()) 0L else Math.round(now * 1000.0)

    @JvmStatic
    fun dt(): Float = dt

    @JvmStatic
    fun paused(): Boolean = paused

    @JvmStatic
    fun frame(): Long = frame

    @JvmStatic
    fun partialTicks(): Float = partialTicks
}
