/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.trails

import java.lang.reflect.Field
import kotlin.math.atan2
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt
import net.minecraft.block.material.Material
import net.minecraft.client.Minecraft
import net.minecraft.client.entity.EntityPlayerSP
import net.minecraft.entity.Entity
import net.minecraft.entity.projectile.EntityArrow
import net.minecraft.entity.projectile.EntityFishHook
import net.minecraft.item.ItemStack
import net.minecraft.util.BlockPos
import net.minecraft.util.MovingObjectPosition
import net.minecraft.util.Vec3
import net.minecraft.world.World
import xyz.zywl.visuals.hook.Hooks

internal class ProjectileTrails(private val module: TrailsModule) {
    private val shots = ArrayList<Shot>()
    private val refused = HashSet<Int>()
    private val claims = ThrowClaims()
    private val hand = HandUse(ShotKind.FIREBALL.ordinal)

    val size: Int
        get() = shots.size

    fun trail(i: Int): PlayerTrail = shots[i].trail

    fun drawn(i: Int): Boolean = shots[i].trail.hasLast

    fun clear() {
        shots.clear()
        refused.clear()
        claims.clear()
        hand.clear()
    }

    fun tick(mc: Minecraft) {
        val world = mc.theWorld
        val me = mc.thePlayer
        if (world == null || me == null || mc.gameSettings.hideGUI) {
            clear()
            return
        }
        if (mc.isGamePaused) return
        for (i in shots.indices.reversed()) {
            if (watch(world, shots[i])) shots.removeAt(i)
        }
        if (!module.projectiles.get()) {
            for (s in shots) s.trail.flying = false
            claims.clear()
            hand.clear()
            return
        }
        remember(mc, me)
        find(mc, world, me)
    }

    fun follow(partialTicks: Float, now: Double, dt: Float, updates: Long, styles: Array<TrailStyleBase?>, count: Int) {
        var flying = 0
        for (s in shots) if (s.trail.flying) flying++
        val crowd = min(1.0f, CROWD / max(1, flying))
        val scale = module.shotSize.getFloat() / 100.0f
        val reach = module.shotLength.getFloat()
        for (i in shots.indices.reversed()) {
            val s = shots[i]
            val p = s.trail
            if (!s.flight.started) continue
            p.scale = scale
            p.maxLength = reach
            p.teamColor = module.shotTint(s.color)
            if (dt <= 0.0f) {
                if (p.flying) s.flight.place(p.pose, partialTicks.toDouble())
                continue
            }
            if (p.flying) {
                p.density = min(1.0f, FULL_DENSITY_SPEED / max(1.0f, p.speed)) * crowd
                p.company = flying
                fly(s, partialTicks.toDouble(), now, dt, updates, styles, count)
            } else {
                module.advance(p, true, 0.0, false, 0, now, dt, styles, count, updates)
            }
            if (p.flying) continue
            if (s.endedAt.isNaN()) s.endedAt = now
            if (now - s.endedAt > LONGEST_FADE || p.faded(styles, count)) shots.removeAt(i)
        }
    }

    private fun fly(s: Shot, partialTicks: Double, now: Double, dt: Float, updates: Long, styles: Array<TrailStyleBase?>, count: Int) {
        val p = s.trail
        val flight = s.flight
        val speed = flight.speed()
        val perTick = speed / 20.0
        if (!p.hasLast) {
            flight.begin(p.pose)
            p.speed = speed
            p.moveSpeed = speed
            module.advance(p, true, perTick, false, 0, now - (flight.ticks + partialTicks) * TICK, FIRST_STEP, styles, count, updates - 1L)
        }
        flight.place(p.pose, partialTicks)
        if (flight.over(partialTicks)) p.flying = false
        p.via = flight.via
        p.viaCount = flight.viaCount
        module.advance(p, true, perTick, false, 0, now, dt, styles, count, updates)
        p.viaCount = 0
        flight.forget()
    }

    private fun watch(world: World, s: Shot): Boolean {
        val e = s.entity
        val p = s.trail
        val flight = s.flight
        val gone = e.isDead || e.worldObj !== world || world.getEntityByID(e.entityId) !== e
        if (flight.started && !p.flying) {
            if (s.kind == ShotKind.ARROW && !gone) settle(s)
            return false
        }
        val ticked = e.ticksExisted != s.ticks
        s.ticks = e.ticksExisted
        val dx = e.posX - e.lastTickPosX
        val dy = e.posY - e.lastTickPosY
        val dz = e.posZ - e.lastTickPosZ
        val moved = if (e.ticksExisted == 0) 0.0 else sqrt(dx * dx + dy * dy + dz * dz)
        val rests = ticked && s.still.rests(moved, e.motionY)
        if (!flight.started) {
            if (gone || moved < MOVING && ++s.waited > PATIENCE) return true
            if (moved < MOVING) return false
            p.flying = true
        } else if (flight.ending || !ticked && gone || rests || flight.offBy(e.lastTickPosX, e.lastTickPosY, e.lastTickPosZ) > FAR) {
            flight.rest()
            if (s.kind == ShotKind.ARROW && !gone) settle(s)
            return false
        } else if (!ticked) {
            return false
        } else if (s.kind == ShotKind.ARROW && moved > BOUNCED && !flight.forward(dx, dy, dz)) {
            flight.endAhead(flight.step * HALFWAY)
            return false
        }
        if (flight.offBy(e.lastTickPosX, e.lastTickPosY, e.lastTickPosZ) > CORRECTED) flight.shift(p, e.lastTickPosX, e.lastTickPosY, e.lastTickPosZ)
        if (s.kind == ShotKind.HOOK) steady(s, dx, dy, dz)
        val stuck = s.kind == ShotKind.ARROW && moved < s.moved * CUT_SHORT
        s.moved = moved
        flight.next(
            e.lastTickPosX, e.lastTickPosY, e.lastTickPosZ, e.posX, e.posY, e.posZ,
            if (stuck) dx else e.motionX, if (stuck) dy else e.motionY, if (stuck) dz else e.motionZ,
        )
        when {
            s.kind == ShotKind.HOOK -> if (gone || e.onGround || wet(world, e) || (e as EntityFishHook).caughtEntity != null || e.ticksExisted > LONGEST_CAST) flight.end(1.0)
            s.kind != ShotKind.ARROW || gone -> {
                val hit = hit(world, e)
                if (hit != null) flight.endAt(hit.xCoord, hit.yCoord, hit.zCoord, start(e).distanceTo(hit) / max(moved, LEAST)) else if (gone) flight.end(HALFWAY)
            }
        }
        return false
    }

    private fun steady(s: Shot, dx: Double, dy: Double, dz: Double) {
        val e = s.entity
        val x = dx - s.nextX
        val y = dy - s.nextY
        val z = dz - s.nextZ
        val off = sqrt(x * x + y * y + z * z)
        if (s.moved > 0.0 && off > CORRECTED && off < SETTLED) s.flight.shift(s.trail, e.lastTickPosX + x, e.lastTickPosY + y, e.lastTickPosZ + z)
        s.nextX = e.motionX
        s.nextY = e.motionY
        s.nextZ = e.motionZ
    }

    private fun settle(s: Shot) {
        val e = s.entity
        val dx = e.posX - e.lastTickPosX
        val dy = e.posY - e.lastTickPosY
        val dz = e.posZ - e.lastTickPosZ
        if (dx * dx + dy * dy + dz * dz > Stillness.STILL * Stillness.STILL) return
        val off = s.flight.offBy(e.posX, e.posY, e.posZ)
        if (off <= CORRECTED || off > SETTLED) return
        s.flight.shift(s.trail, e.posX, e.posY, e.posZ)
        s.flight.place(s.trail.pose, 1.0)
    }

    private fun start(e: Entity): Vec3 = Vec3(e.lastTickPosX, e.lastTickPosY, e.lastTickPosZ)

    private fun hit(world: World, e: Entity): Vec3? {
        val hit = world.rayTraceBlocks(start(e), Vec3(e.posX, e.posY, e.posZ), false, true, false)
        return if (hit != null && hit.typeOfHit == MovingObjectPosition.MovingObjectType.BLOCK) hit.hitVec else null
    }

    private fun wet(world: World, e: Entity): Boolean =
        world.getBlockState(BlockPos(e.posX, e.posY, e.posZ)).block.material === Material.water

    private fun remember(mc: Minecraft, me: EntityPlayerSP) {
        val stack = me.heldItem
        val pressed = USE_DELAY != null && USE_DELAY.getInt(mc) == JUST_USED
        val uses = hand.uses(me.inventory.currentItem, kindOf(stack), stack?.stackSize ?: 0, pressed, USE_DELAY != null)
        claims.tick(me.posX, me.posY + me.eyeHeight, me.posZ, me.rotationYaw, hand.kind, uses)
        for (i in 0 until HandUse.SLOTS) {
            val kept = me.inventory.mainInventory[i]
            hand.keep(i, kindOf(kept), kept?.stackSize ?: 0)
        }
    }

    private fun kindOf(stack: ItemStack?): Int = ShotKind.thrownFrom(stack)?.ordinal ?: HandUse.NONE

    private fun find(mc: Minecraft, world: World, me: EntityPlayerSP) {
        val all = world.loadedEntityList
        for (i in 0 until all.size) {
            val e = all[i]
            if (e.ticksExisted > NEW) continue
            val kind = ShotKind.of(e) ?: continue
            if (!module.shotKinds.includes(kind) || refused.contains(e.entityId) || shots.any { it.entity === e }) continue
            if (mine(mc, world, me, e, kind)) follow(e, kind) else refused.add(e.entityId)
        }
        if (refused.size > REFUSED_KEPT) refused.removeAll { world.getEntityByID(it) == null }
    }

    private fun mine(mc: Minecraft, world: World, me: EntityPlayerSP, e: Entity, kind: ShotKind): Boolean {
        if (e is EntityArrow) return e.shootingEntity?.entityId == me.entityId
        if (e is EntityFishHook) return e.angler === me
        val x = e.serverPosX / PACKET_UNITS
        val y = e.serverPosY / PACKET_UNITS
        val z = e.serverPosZ / PACKET_UNITS
        val ping = mc.netHandler?.getPlayerInfo(me.uniqueID)?.responseTime ?: 0
        val reach = if (kind == ShotKind.FIREBALL) FIREBALL_REACH else REACH
        return claims.claim(kind.ordinal, x, y, z, reach, max(LEAST_WINDOW, ping / 50 + SPARE_TICKS), if (crowded(world, me, x, y, z)) heading(e) else Float.NaN)
    }

    private fun crowded(world: World, me: EntityPlayerSP, x: Double, y: Double, z: Double): Boolean {
        val players = world.playerEntities
        for (i in 0 until players.size) {
            val o = players[i]
            if (o !== me && o.getDistanceSq(x, y - o.eyeHeight, z) < CROWDED * CROWDED) return true
        }
        return false
    }

    private fun heading(e: Entity): Float {
        val flat = e.motionX * e.motionX + e.motionZ * e.motionZ
        return if (flat < e.motionY * e.motionY * 0.1 || flat < 1.0E-4) Float.NaN else Math.toDegrees(atan2(-e.motionX, e.motionZ)).toFloat()
    }

    private fun follow(e: Entity, kind: ShotKind) {
        while (shots.size >= MOST) {
            val old = shots.indexOfFirst { !it.trail.flying }
            shots.removeAt(max(0, old))
        }
        val s = Shot(e, kind, kind.colorOf(e))
        s.trail.reduced = shots.count { it.trail.flying } >= FULL_DETAIL
        if (!watch(e.worldObj, s)) shots.add(s)
    }

    private class Shot(@JvmField val entity: Entity, @JvmField val kind: ShotKind, @JvmField val color: Int) {
        @JvmField val trail = PlayerTrail(entity.entityId, true)
        @JvmField val flight = Flight(kind.behind, if (kind == ShotKind.FIREBALL) FIREBALL_MIDDLE else 0.0)
        @JvmField var waited = 0
        @JvmField var ticks = -1
        @JvmField var moved = 0.0
        @JvmField val still = Stillness()
        @JvmField var nextX = 0.0
        @JvmField var nextY = 0.0
        @JvmField var nextZ = 0.0
        @JvmField var endedAt = Double.NaN
    }

    private companion object {
        const val MOST = 12
        const val FULL_DETAIL = 5
        const val CROWD = 5.0f
        const val NEW = 3
        const val PATIENCE = 10
        const val SPARE_TICKS = 4
        const val LEAST_WINDOW = 12
        const val REFUSED_KEPT = 64
        const val JUST_USED = 4
        const val TICK = 0.05
        const val FIRST_STEP = 0.001f
        const val FULL_DENSITY_SPEED = 30.0f
        const val MOVING = 0.05
        const val LEAST = 1.0E-6
        const val HALFWAY = 0.5
        const val FAR = 16.0
        const val CORRECTED = 0.001
        const val SETTLED = 2.0
        const val BOUNCED = 0.06
        const val CUT_SHORT = 0.9
        const val LONGEST_FADE = 6.0
        const val LONGEST_CAST = 60
        const val PACKET_UNITS = 32.0
        const val REACH = 1.0
        const val FIREBALL_REACH = 2.5
        const val FIREBALL_MIDDLE = 0.5
        const val CROWDED = 2.0
        val USE_DELAY: Field? = Hooks.field(Minecraft::class.java, "rightClickDelayTimer", "field_71467_ac")
    }
}
