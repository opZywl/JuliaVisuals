/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.core

import net.minecraft.client.Minecraft
import xyz.zywl.visuals.module.targetaura.TargetAuraModule

object Combat {
    private const val WINDOW_MS = 5000L
    private const val NEVER = -2305843009213693952L
    private var lastFightMs = NEVER
    private var lastHurtTime = 0

    @JvmStatic
    internal fun attacked() {
        lastFightMs = GameClock.millis()
    }

    @JvmStatic
    internal fun tick(mc: Minecraft?) {
        if (mc!!.thePlayer == null) {
            lastHurtTime = 0
            return
        }
        val hurt = mc.thePlayer.hurtTime
        if (hurt > lastHurtTime) {
            lastFightMs = GameClock.millis()
        }
        lastHurtTime = hurt
    }

    @JvmStatic
    fun fighting(): Boolean {
        if (GameClock.millis() - lastFightMs < WINDOW_MS) {
            return true
        }
        val aura = Core.instance!!.modules.get("target_aura")
        return aura is TargetAuraModule && aura.hasTarget()
    }

    @JvmStatic
    fun fightForTest(fighting: Boolean) {
        lastFightMs = if (fighting) GameClock.millis() else NEVER
    }
}
