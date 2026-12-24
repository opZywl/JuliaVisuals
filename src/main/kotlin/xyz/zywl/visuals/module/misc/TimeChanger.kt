/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.misc

import net.minecraft.client.Minecraft
import net.minecraft.world.World
import xyz.zywl.visuals.core.GameClock
import xyz.zywl.visuals.module.ui.UiHooks

internal class TimeChanger(private val misc: MiscModule) {
    private var shown = Double.NaN
    private var offset = 0.0
    private var glideFrom = 0L
    private var wasOn = false
    private var wasMinute = -1
    private var wasWorld: World? = null

    fun hooked(): Boolean = UiHooks.installed("celestialAngle", World::class.java)

    fun frame(mc: Minecraft, partialTicks: Float) {
        val world = mc.theWorld
        val on = misc.timeActive()
        if (world == null || world.provider == null || world.provider.getDimensionId() != 0) {
            shown = Double.NaN
            wasWorld = world
            wasOn = on
            return
        }

        val real = wrap(world.getWorldTime().toDouble() + partialTicks.toDouble())
        val minute = misc.timeMinute()
        val target = if (on) ticksOf(minute) else real
        if (shown.isNaN()) {
            if (!on) {
                wasOn = false
                wasWorld = world
                return
            }
            shown = if (world === wasWorld) real else target
            wasOn = false
        }

        val now = GameClock.nanos()
        if (on != wasOn || (on && minute != wasMinute) || world !== wasWorld) {
            offset = if (world === wasWorld && misc.timeSmooth()) delta(target, shown) else 0.0
            glideFrom = now
            wasOn = on
            wasMinute = minute
            wasWorld = world
        }

        val progress = if (misc.timeSmooth()) Math.min(1.0, (now - glideFrom).toDouble() / GLIDE_NANOS) else 1.0
        val ease = progress * progress * (3.0 - 2.0 * progress)
        shown = wrap(target + offset * (1.0 - ease))
        if (!on && progress >= 1.0) shown = Double.NaN
    }

    fun angle(world: World?): Float {
        val ticks = shown
        if (ticks.isNaN() || world !== Minecraft.getMinecraft().theWorld) return Float.NaN
        val wholeTicks = Math.floor(ticks).toLong()
        return world!!.provider.calculateCelestialAngle(wholeTicks, (ticks - wholeTicks.toDouble()).toFloat())
    }

    fun shownForTest(): Double = shown

    companion object {
        private const val DAY = 24000.0
        private const val GLIDE_NANOS = 1000000000L

        @JvmStatic
        fun ticksOf(minute: Int): Double = ((minute - 360 + 1440) % 1440).toDouble() * 1000.0 / 60.0

        @JvmStatic
        fun minuteOf(ticks: Double): Int {
            val minute = Math.round(wrap(ticks) * 60.0 / 1000.0).toInt() + 360
            return (minute % 1440 + 1440) % 1440
        }

        private fun wrap(ticks: Double): Double {
            val remainder = ticks % DAY
            return if (remainder < 0.0) remainder + DAY else remainder
        }

        private fun delta(from: Double, to: Double): Double {
            val distance = wrap(to - from)
            return if (distance > DAY / 2.0) distance - DAY else distance
        }
    }
}
