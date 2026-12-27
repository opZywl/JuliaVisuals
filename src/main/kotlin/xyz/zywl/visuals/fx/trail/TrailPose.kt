/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.fx.trail

import net.minecraft.entity.EntityLivingBase
import net.minecraft.entity.player.EntityPlayer
import net.minecraft.item.EnumAction
import net.minecraft.util.MathHelper
import kotlin.math.PI

class TrailPose {
    @JvmField
    var x = 0.0

    @JvmField
    var y = 0.0

    @JvmField
    var z = 0.0

    @JvmField
    var bodyYaw = 0f

    @JvmField
    var sneaking = false

    @JvmField
    var riding = false

    @JvmField
    var other = false

    @JvmField
    var limbSwing = 0f

    @JvmField
    var limbAmount = 0f

    @JvmField
    var swing = 0f

    @JvmField
    var pitch = 0f

    @JvmField
    var age = 0f

    @JvmField
    var held = 0

    @JvmField
    var point = false

    fun at(px: Double, py: Double, pz: Double, yaw: Float): TrailPose {
        point = true
        x = px
        y = py
        z = pz
        bodyYaw = yaw
        return this
    }

    fun from(e: EntityLivingBase, partialTicks: Float, other: Boolean): TrailPose {
        val pt = partialTicks.toDouble()
        x = e.lastTickPosX + (e.posX - e.lastTickPosX) * pt
        y = e.lastTickPosY + (e.posY - e.lastTickPosY) * pt
        z = e.lastTickPosZ + (e.posZ - e.lastTickPosZ) * pt
        bodyYaw = e.prevRenderYawOffset + MathHelper.wrapAngleTo180_float(e.renderYawOffset - e.prevRenderYawOffset) * partialTicks
        sneaking = e.isSneaking
        riding = e.isRiding
        this.other = other
        limbAmount = e.prevLimbSwingAmount + (e.limbSwingAmount - e.prevLimbSwingAmount) * partialTicks
        limbSwing = e.limbSwing - e.limbSwingAmount * (1f - partialTicks)
        if (limbAmount > 1f) {
            limbAmount = 1f
        }
        swing = e.getSwingProgress(partialTicks)
        pitch = e.prevRotationPitch + (e.rotationPitch - e.prevRotationPitch) * partialTicks
        age = e.ticksExisted.toFloat() + partialTicks
        held = 0
        val item = e.heldItem
        if (item != null) {
            held = if (e is EntityPlayer && e.itemInUseCount > 0 && item.itemUseAction == EnumAction.BLOCK) 3 else 1
        }
        return this
    }

    fun armAngle(right: Boolean): Float {
        var a = MathHelper.cos(limbSwing * 0.6662f + (if (right) PI_F else 0f)) * limbAmount
        if (riding) {
            a -= 0.62831855f
        }
        if (right && held != 0) {
            a = a * 0.5f - 0.31415927f * held.toFloat()
        }
        if (right && swing > 0f) {
            var f = 1f - swing
            f *= f
            f *= f
            f = 1f - f
            val lift = MathHelper.sin(f * PI_F)
            val tilt = MathHelper.sin(swing * PI_F) * -(Math.toRadians(pitch.toDouble()).toFloat() - 0.7f) * 0.75f
            a -= lift * 1.2f + tilt
        }
        if (sneaking) {
            a += 0.4f
        }
        val idle = MathHelper.sin(age * 0.067f) * 0.05f
        return if (right) a + idle else a - idle
    }

    fun legAngle(right: Boolean): Float {
        if (riding) {
            return -1.2566371f
        }
        return MathHelper.cos(limbSwing * 0.6662f + (if (right) 0f else PI_F)) * 1.4f * limbAmount
    }

    private companion object {
        private const val PI_F = PI.toFloat()
    }
}
