/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.kill

import net.minecraft.entity.Entity
import net.minecraft.entity.EntityLivingBase
import net.minecraft.entity.player.EntityPlayer
import xyz.zywl.visuals.core.Core

object KillHooks {
    private var failed = false
    private var skipped = 0

    @JvmStatic
    fun poofsSkipped(): Int = skipped

    private fun module(): KillEffectsModule? = Core.instance?.killEffects

    @JvmStatic
    fun skipPoof(entity: EntityLivingBase?): Boolean {
        if (failed || entity !is EntityPlayer || entity.worldObj == null || !entity.worldObj.isRemote) {
            return false
        }
        return try {
            val m = module()
            if (m != null && m.skipsPoof(entity)) {
                skipped++
                true
            } else {
                false
            }
        } catch (t: Throwable) {
            fail(t)
            false
        }
    }

    @JvmStatic
    fun hideShadow(entity: Entity?): Boolean {
        if (failed || entity !is EntityPlayer) {
            return false
        }
        return try {
            val m = module()
            m != null && m.isEnabled && m.hidesPlayer(entity)
        } catch (t: Throwable) {
            fail(t)
            false
        }
    }

    private fun fail(t: Throwable) {
        if (!failed) {
            failed = true
            Core.LOG.error("Kill Effects' death hooks failed and are switched off for this session", t)
        }
    }
}
