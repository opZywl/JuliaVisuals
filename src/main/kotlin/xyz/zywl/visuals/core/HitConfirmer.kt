/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.core

import net.minecraft.client.Minecraft
import net.minecraft.entity.Entity
import net.minecraft.entity.EntityLivingBase

class HitConfirmer {
    private val pending = ArrayList<Attack>()
    private val seenHurt = HashMap<Int, Int>()
    private val listeners = ArrayList<Listener?>()
    private var last: Attack? = null

    fun addListener(listener: Listener?) {
        listeners.add(listener)
    }

    internal fun attack(target: Entity?): Attack? {
        if (target !is EntityLivingBase) {
            last = null
            return null
        }
        val id = target.entityId
        if (!seenHurt.containsKey(id)) {
            seenHurt[id] = target.hurtTime
        }
        val attack = Attack(target, GameClock.nanos())
        last = attack
        pending.add(attack)
        return attack
    }

    fun lastAttack(): Attack? = last

    fun isPending(attack: Attack?): Boolean = attack in pending

    internal fun tick(mc: Minecraft?) {
        if (pending.isEmpty()) {
            seenHurt.clear()
            return
        }
        val world = mc!!.theWorld
        val now = GameClock.nanos()
        val pingMs = ping(mc)
        val window = CONFIRM_WINDOW_NANOS + Math.min(600L, pingMs) * 1000000L
        val entries = seenHurt.entries.iterator()
        while (entries.hasNext()) {
            val entry = entries.next()
            val id = entry.key
            val e = world?.getEntityByID(id)
            if (e !is EntityLivingBase) {
                drop(id)
                entries.remove()
                continue
            }
            val hurt = e.hurtTime
            if (hurt > entry.value) {
                confirm(id, now, pingMs)
            }
            entry.setValue(hurt)
        }
        for (i in pending.size - 1 downTo 0) {
            if (now - pending[i].nanos > window) {
                pending.removeAt(i)
            }
        }
        val ids = seenHurt.keys.iterator()
        while (ids.hasNext()) {
            val id = ids.next()
            var any = false
            var i = 0
            while (i < pending.size && !any) {
                any = pending[i].targetId == id
                i++
            }
            if (!any) {
                ids.remove()
            }
        }
    }

    private fun confirm(id: Int, now: Long, pingMs: Long) {
        val expected = now - pingMs * 1000000L
        var best: Attack? = null
        for (i in pending.indices) {
            val a = pending[i]
            if (a.targetId == id && (best == null || Math.abs(a.nanos - expected) < Math.abs(best.nanos - expected))) {
                best = a
            }
        }
        if (best == null) {
            return
        }
        drop(id)
        var i = 0
        while (i < listeners.size) {
            try {
                listeners[i]!!.onConfirmedHit(best)
            } catch (e: LinkageError) {
                Core.LOG.error("A confirmed-hit listener failed", e)
            } catch (e: RuntimeException) {
                Core.LOG.error("A confirmed-hit listener failed", e)
            }
            i++
        }
    }

    private fun drop(id: Int) {
        for (i in pending.size - 1 downTo 0) {
            if (pending[i].targetId == id) {
                pending.removeAt(i)
            }
        }
    }

    internal fun clear() {
        pending.clear()
        seenHurt.clear()
        last = null
    }

    class Attack internal constructor(@JvmField val target: Entity, @JvmField val nanos: Long) {
        @JvmField
        val targetId: Int = target.entityId
    }

    interface Listener {
        fun onConfirmedHit(attack: Attack)
    }

    companion object {
        private const val CONFIRM_WINDOW_NANOS = 400000000L

        private fun ping(mc: Minecraft): Long {
            if (mc.netHandler == null || mc.thePlayer == null) {
                return 0L
            }
            val info = mc.netHandler.getPlayerInfo(mc.thePlayer.uniqueID)
            return if (info == null) 0L else Math.max(0, Math.min(1000, info.responseTime)).toLong()
        }
    }
}
