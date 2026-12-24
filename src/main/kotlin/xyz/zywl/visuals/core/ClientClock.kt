/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.core

import net.minecraft.client.Minecraft
import net.minecraft.util.Timer
import xyz.zywl.visuals.mixin.AccessorMinecraft

object ClientClock {
    private const val TICK_NANOS = 50000000L
    private var ticks = 0L
    private var nanos = 0L
    private var timerChecked = false
    private var timerReadable = false

    @JvmStatic
    internal fun tick() {
        ticks++
    }

    @JvmStatic
    internal fun frame(mc: Minecraft?, partialTicks: Float) {
        val timer = timer(mc)
        val partial = if (timer != null) timer.elapsedPartialTicks else partialTicks
        val t = ticks * TICK_NANOS + (Math.max(0.0f, Math.min(1.0f, partial)) * 5.0E7f).toLong()
        if (t > nanos) {
            nanos = t
        }
    }

    private fun timer(mc: Minecraft?): Timer? {
        if (!timerChecked) {
            timerChecked = true
            timerReadable = AccessorMinecraft.available()
            if (!timerReadable) {
                Core.LOG.warn("Minecraft's timer is out of reach: while the game is paused, the menus' animations move once a tick")
            }
        }
        return if (timerReadable) AccessorMinecraft.getFvTimer(mc) else null
    }

    @JvmStatic
    fun nanos(): Long = nanos

    @JvmStatic
    fun millis(): Long = nanos / 1000000L

    @JvmStatic
    fun seconds(): Double = nanos.toDouble() / 1.0E9
}
