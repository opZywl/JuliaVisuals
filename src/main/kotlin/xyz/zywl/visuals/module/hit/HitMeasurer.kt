/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.hit

import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt
import net.minecraft.client.Minecraft
import net.minecraft.client.entity.EntityPlayerSP
import net.minecraft.entity.Entity
import net.minecraft.entity.EntityLivingBase
import net.minecraft.potion.Potion
import net.minecraft.util.AxisAlignedBB
import net.minecraft.util.MathHelper
import net.minecraft.util.Vec3
import xyz.zywl.visuals.fx.Basis
import xyz.zywl.visuals.fx.Rng
import xyz.zywl.visuals.fx.Terrain

class HitMeasurer {
    private val lookTime = LongArray(SAMPLES)
    private val lookYaw = FloatArray(SAMPLES)
    private val lookPitch = FloatArray(SAMPLES)
    private var head = 0
    private val basis = Basis()
    private val rng = Rng()
    private val swipe = FloatArray(2)

    fun recordLook(me: EntityPlayerSP, now: Long) {
        if (now - lookTime[head] < SAME_SAMPLE_NANOS) {
            lookYaw[head] = me.rotationYaw
            lookPitch[head] = me.rotationPitch
            return
        }
        head = (head + 1) % SAMPLES
        lookTime[head] = now
        lookYaw[head] = me.rotationYaw
        lookPitch[head] = me.rotationPitch
    }

    fun measure(mc: Minecraft, me: EntityPlayerSP, target: Entity, now: Long): HitContext {
        recordLook(me, now)
        val hit = HitContext()
        hit.target = target
        hit.targetId = target.entityId
        hit.time = now
        hit.feetX = target.posX
        hit.feetY = target.posY
        hit.feetZ = target.posZ
        hit.width = target.width
        hit.height = target.height
        val eye = me.getPositionEyes(1.0f)
        val look = me.getLook(1.0f)
        val border = target.collisionBorderSize.toDouble()
        val box = target.entityBoundingBox.expand(border, border, border)
        val over = mc.objectMouseOver
        val impact = if (over != null && over.entityHit === target && over.hitVec != null && !box.isVecInside(eye)) {
            over.hitVec
        } else {
            val m = box.calculateIntercept(eye, eye.addVector(look.xCoord * 8.0, look.yCoord * 8.0, look.zCoord * 8.0))
            if (m != null && m.hitVec != null) m.hitVec else closestPointOnBox(box, eye, look)
        }
        hit.offX = impact.xCoord - hit.feetX
        hit.offY = impact.yCoord - hit.feetY
        hit.offZ = impact.zCoord - hit.feetZ
        var dx = impact.xCoord - eye.xCoord
        var dy = impact.yCoord - eye.yCoord
        var dz = impact.zCoord - eye.zCoord
        var len = sqrt(dx * dx + dy * dy + dz * dz)
        if (len < 1.0E-4) {
            dx = look.xCoord
            dy = look.yCoord
            dz = look.zCoord
            len = sqrt(dx * dx + dy * dy + dz * dz)
        }
        hit.dirX = dx / len
        hit.dirY = dy / len
        hit.dirZ = dz / len
        val b = basis.set(hit.dirX, hit.dirY, hit.dirZ)
        hit.side = if (hit.offX * b.rx + hit.offZ * b.rz >= 0.0) 1 else -1
        swipe(hit, now, me.ticksExisted)
        hit.crit = isCrit(me, target)
        val ground = Terrain.surfaceAt(mc.theWorld, target.posX, target.posZ, target.posY, 0.3, 6.0)
        hit.groundY = if (ground.isNaN()) target.posY - 6.0 else ground
        return hit
    }

    fun screenSwipe(now: Long, out: FloatArray) {
        val yawNow = lookYaw[head]
        val pitchNow = lookPitch[head]
        var dYaw = 0.0f
        var dPitch = 0.0f
        for (k in 1 until SAMPLES) {
            val j = (head - k + SAMPLES) % SAMPLES
            if (lookTime[j] == 0L) {
                break
            }
            dYaw = MathHelper.wrapAngleTo180_float(yawNow - lookYaw[j])
            dPitch = pitchNow - lookPitch[j]
            if (now - lookTime[j] >= SWIPE_NANOS) {
                break
            }
        }
        out[0] = dYaw
        out[1] = -dPitch
    }

    private fun swipe(hit: HitContext, now: Long, tick: Int) {
        screenSwipe(now, swipe)
        var sx = swipe[0].toDouble()
        var sy = swipe[1].toDouble()
        var len = sqrt(sx * sx + sy * sy)
        if (len < MIN_SWIPE) {
            rng.seed(tick, hit.targetId)
            sx = if (rng.next() < 0.5f) 1.0 else -1.0
            sy = if (rng.next() < 0.5f) 0.75 else -0.75
            len = sqrt(sx * sx + sy * sy)
        }
        sx /= len
        sy /= len
        hit.screenSwipeX = sx.toFloat()
        hit.screenSwipeY = sy.toFloat()
        val b = basis.set(hit.dirX, hit.dirY, hit.dirZ)
        hit.swipeX = b.rx * sx + b.ux * sy
        hit.swipeY = b.ry * sx + b.uy * sy
        hit.swipeZ = b.rz * sx + b.uz * sy
    }

    companion object {
        const val MIN_SWIPE = 0.35
        private const val SWIPE_NANOS = 60_000_000L
        private const val SAME_SAMPLE_NANOS = 4_000_000L
        private const val SAMPLES = 32

        @JvmStatic
        fun isCrit(me: EntityPlayerSP, target: Entity?): Boolean =
            me.fallDistance > 0.0f && !me.onGround && !me.isOnLadder && !me.isInWater && !me.isPotionActive(Potion.blindness) &&
                me.ridingEntity == null && target is EntityLivingBase

        private fun closestPointOnBox(box: AxisAlignedBB, eye: Vec3, look: Vec3): Vec3 {
            val cx = (box.minX + box.maxX) / 2.0
            val cy = (box.minY + box.maxY) / 2.0
            val cz = (box.minZ + box.maxZ) / 2.0
            val t = max(0.0, (cx - eye.xCoord) * look.xCoord + (cy - eye.yCoord) * look.yCoord + (cz - eye.zCoord) * look.zCoord)
            val px = eye.xCoord + look.xCoord * t
            val py = eye.yCoord + look.yCoord * t
            val pz = eye.zCoord + look.zCoord * t
            return Vec3(max(box.minX, min(box.maxX, px)), max(box.minY, min(box.maxY, py)), max(box.minZ, min(box.maxZ, pz)))
        }
    }
}
