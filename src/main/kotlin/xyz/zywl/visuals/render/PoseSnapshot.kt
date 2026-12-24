/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.render

import kotlin.math.min
import kotlin.math.sqrt
import net.minecraft.client.entity.AbstractClientPlayer
import net.minecraft.client.entity.EntityPlayerSP
import net.minecraft.entity.EntityLivingBase
import net.minecraft.entity.player.EntityPlayer
import net.minecraft.item.EnumAction

class PoseSnapshot {
    @JvmField
    var x = 0.0

    @JvmField
    var y = 0.0

    @JvmField
    var z = 0.0

    @JvmField
    var bodyYaw = 0.0f

    @JvmField
    var netHeadYaw = 0.0f

    @JvmField
    var headPitch = 0.0f

    @JvmField
    var limbSwing = 0.0f

    @JvmField
    var limbSwingAmount = 0.0f

    @JvmField
    var swingProgress = 0.0f

    @JvmField
    var ageInTicks = 0.0f

    @JvmField
    var deathAngle = 0.0f

    @JvmField
    var sneaking = false

    @JvmField
    var slim = false

    @JvmField
    var aimedBow = false

    @JvmField
    var heldItemRight = 0

    @JvmField
    var scale = MODEL_SCALE

    @JvmField
    var valid = false

    fun capture(e: EntityLivingBase, pt: Float): PoseSnapshot {
        x = e.lastTickPosX + (e.posX - e.lastTickPosX) * pt.toDouble()
        y = e.lastTickPosY + (e.posY - e.lastTickPosY) * pt.toDouble()
        z = e.lastTickPosZ + (e.posZ - e.lastTickPosZ) * pt.toDouble()
        bodyYaw = interpolateRotation(e.prevRenderYawOffset, e.renderYawOffset, pt)
        val headYaw = interpolateRotation(e.prevRotationYawHead, e.rotationYawHead, pt)
        netHeadYaw = headYaw - bodyYaw
        headPitch = e.prevRotationPitch + (e.rotationPitch - e.prevRotationPitch) * pt
        ageInTicks = e.ticksExisted.toFloat() + pt
        limbSwingAmount = min(1.0f, e.prevLimbSwingAmount + (e.limbSwingAmount - e.prevLimbSwingAmount) * pt)
        limbSwing = e.limbSwing - e.limbSwingAmount * (1.0f - pt)
        swingProgress = e.getSwingProgress(pt)
        sneaking = e.isSneaking()
        deathAngle = if (e.deathTime > 0) {
            val f = sqrt(((e.deathTime.toFloat() + pt - 1.0f) / 20.0f * 1.6f).toDouble()).toFloat()
            min(1.0f, f) * 90.0f
        } else {
            0.0f
        }
        slim = e is AbstractClientPlayer && "slim" == e.getSkinType()
        heldItemRight = 0
        aimedBow = false
        if (e is EntityPlayer) {
            val held = e.inventory.getCurrentItem()
            heldItemRight = if (held == null) 0 else 1
            if (held != null && e.getItemInUseCount() > 0) {
                val action = held.getItemUseAction()
                if (action == EnumAction.BLOCK) {
                    heldItemRight = 3
                } else if (action == EnumAction.BOW) {
                    aimedBow = true
                }
            }
            if (sneaking && e !is EntityPlayerSP) {
                y -= 0.125
            }
        } else {
            heldItemRight = if (e.getHeldItem() == null) 0 else 1
        }
        scale = MODEL_SCALE
        valid = true
        return this
    }

    fun mannequin(ageInTicks: Float, slim: Boolean, feetY: Double): PoseSnapshot {
        x = 0.0
        y = feetY
        z = 0.0
        bodyYaw = 0.0f
        netHeadYaw = 0.0f
        headPitch = 0.0f
        this.ageInTicks = ageInTicks
        limbSwing = 0.0f
        limbSwingAmount = 0.0f
        swingProgress = 0.0f
        sneaking = false
        deathAngle = 0.0f
        this.slim = slim
        heldItemRight = 0
        aimedBow = false
        scale = MODEL_SCALE
        valid = true
        return this
    }

    fun copy(o: PoseSnapshot): PoseSnapshot {
        x = o.x
        y = o.y
        z = o.z
        bodyYaw = o.bodyYaw
        netHeadYaw = o.netHeadYaw
        headPitch = o.headPitch
        limbSwing = o.limbSwing
        limbSwingAmount = o.limbSwingAmount
        swingProgress = o.swingProgress
        ageInTicks = o.ageInTicks
        deathAngle = o.deathAngle
        sneaking = o.sneaking
        slim = o.slim
        aimedBow = o.aimedBow
        heldItemRight = o.heldItemRight
        scale = o.scale
        valid = o.valid
        return this
    }

    companion object {
        private const val MODEL_SCALE = 0.9375f

        @JvmField
        val PREVIEW_MANNEQUIN: PoseSnapshot = PoseSnapshot().mannequin(0.0f, false, 0.0)

        private fun interpolateRotation(prev: Float, next: Float, pt: Float): Float {
            var f = next - prev
            while (f < -180.0f) {
                f += 360.0f
            }
            while (f >= 180.0f) {
                f -= 360.0f
            }
            return prev + pt * f
        }
    }
}
