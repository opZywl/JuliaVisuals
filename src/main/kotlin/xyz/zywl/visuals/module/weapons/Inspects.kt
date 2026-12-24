/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.weapons

import java.util.Random
import net.minecraft.client.Minecraft
import net.minecraft.client.entity.EntityPlayerSP
import xyz.zywl.visuals.core.Combat
import xyz.zywl.visuals.core.Keybinds

internal class Inspects(private val module: WeaponsModule) {
    private val random = Random()
    private var autoTimer = 0.0f
    private var autoTarget = -1.0f
    private var order = 0
    private var last: String? = null
    private var lastHurt = 0
    private var lastSlot = -1
    private var afterDraw = false

    fun tick(mc: Minecraft) {
        val p = mc.thePlayer ?: return
        val key = Keybinds.inspectWeapon
        val hand = module.activeHand()
        val slot = p.inventory.currentItem
        if (lastSlot >= 0 && slot != lastSlot && hand != null) {
            cancel(hand)
        }
        lastSlot = slot
        if (p.hurtTime > lastHurt && p.hurtTime > 0 && module.cancelOnDamage.get() && hand != null) {
            cancel(hand)
        }
        lastHurt = p.hurtTime
        while (key != null && key.isPressed()) {
            if (hand == null) continue
            if (hand.anim.inspecting()) {
                val k = module.keyAgain.get()
                if (k == WeaponOptions.KeyAgain.CANCEL) {
                    cancel(hand)
                    continue
                }
                start(hand, k == WeaponOptions.KeyAgain.NEXT)
                continue
            }
            if (!allowedByKey(p)) continue
            start(hand, false)
        }
        val auto = module.autoInspect.get()
        if (auto == WeaponOptions.AutoInspect.OFF || hand == null) {
            autoTimer = 0.0f
            autoTarget = -1.0f
        } else if (hand.anim.inspecting() || hand.anim.drawing()) {
            autoTimer = 0.0f
        } else if (idle(mc, p)) {
            if (autoTarget < 0.0f) autoTarget = nextWait(auto)
            autoTimer += 0.05f
            if (autoTimer >= autoTarget) {
                start(hand, false)
                autoTimer = 0.0f
                autoTarget = nextWait(auto)
            }
        }
        if (afterDraw && hand != null && !hand.anim.drawing()) {
            afterDraw = false
            if (allowedByKey(p)) start(hand, false)
        }
    }

    private fun nextWait(auto: WeaponOptions.AutoInspect): Float {
        if (auto == WeaponOptions.AutoInspect.EVERY) return module.autoEvery.getFloat()
        val lo = Math.min(module.autoMin.getFloat(), module.autoMax.getFloat())
        val hi = Math.max(module.autoMin.getFloat(), module.autoMax.getFloat())
        return lo + random.nextFloat() * (hi - lo)
    }

    private fun idle(mc: Minecraft, p: EntityPlayerSP): Boolean {
        if (mc.currentScreen != null || p.isUsingItem() || p.isBlocking() || Combat.fighting() || p.isSwingInProgress) {
            return false
        }
        if (module.autoNotSprinting.get() && p.isSprinting()) return false
        return !module.autoFirstPersonOnly.get() || mc.gameSettings.thirdPersonView == 0
    }

    fun drawn(hand: ViewModels.Hand?) {
        if (module.afterEquip.get() && random.nextFloat() * 100.0f < module.afterEquipChance.getFloat()) {
            afterDraw = true
        }
    }

    fun cancel(hand: ViewModels.Hand?) {
        if (hand != null) hand.anim.cancelInspect()
        val other = module.dualLeftHand()
        if (other != null && other !== hand) other.anim.cancelInspect()
    }

    fun start(hand: ViewModels.Hand, next: Boolean): Boolean {
        val def = hand.def
        val s = hand.settings
        if (def == null || s == null) return false
        val enabled = s.inspects.enabled()
        if (enabled.isEmpty()) return false
        val id = when (s.inspectOrder.get()) {
            WeaponOptions.InspectOrder.ALWAYS_SAME -> enabled[0]
            WeaponOptions.InspectOrder.IN_ORDER -> enabled[order++ % enabled.size]
            else -> weighted(s, enabled, if (next || enabled.size > 1) last else null)
        }
        if (!play(hand, id)) return false
        last = id
        return true
    }

    fun play(hand: ViewModels.Hand, id: String?): Boolean {
        val clip = clipFor(hand.def ?: return false, id) ?: return false
        hand.anim.startInspect(clip, module.inspectSpeed.getFloat())
        val other = module.dualLeftHand()
        val otherDef = other?.def
        if (other != null && other !== hand && otherDef != null) {
            val c = clipFor(otherDef, id)
            if (c != null) other.anim.startInspect(c, module.inspectSpeed.getFloat())
        }
        return true
    }

    private fun weighted(s: WeaponSettings, enabled: List<String>, not: String?): String {
        var total = 0
        for (e in enabled) {
            if (e == not) continue
            total += s.inspects.weight(e)
        }
        if (total <= 0) return enabled[0]
        var r = random.nextInt(total)
        for (e in enabled) {
            if (e == not) continue
            r -= s.inspects.weight(e)
            if (r < 0) return e
        }
        return enabled[0]
    }

    fun clipFor(def: WeaponDef, inspect: String?): Clip? = module.clips.find(inspect, def.id, def.animations, "inspect")

    fun playClip(hand: ViewModels.Hand?, name: String?): Boolean {
        val c = module.clips.get(name)
        if (c == null || hand == null) return false
        hand.anim.startInspect(c, module.inspectSpeed.getFloat())
        return true
    }

    companion object {
        private fun allowedByKey(p: EntityPlayerSP): Boolean = !p.isUsingItem() && !p.isBlocking()

        @JvmStatic
        fun displayName(id: String): String {
            val pairs = arrayOf("flip_present", "Flip & Present", "toss_catch", "Toss & Catch", "pull_start", "Pull-Start", "retract_reignite", "Retract & Re-ignite")
            for (i in pairs.indices step 2) {
                if (pairs[i] == id) return pairs[i + 1]
            }
            val sb = StringBuilder()
            for (word in id.split('_')) {
                if (word.isEmpty()) continue
                if (sb.isNotEmpty()) sb.append(' ')
                sb.append(Character.toUpperCase(word[0])).append(word.substring(1))
            }
            return sb.toString()
        }
    }
}
