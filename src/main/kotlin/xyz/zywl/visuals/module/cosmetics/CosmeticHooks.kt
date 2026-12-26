/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.cosmetics

import net.minecraft.client.Minecraft
import net.minecraft.client.entity.AbstractClientPlayer
import net.minecraft.client.model.ModelBiped
import net.minecraft.client.renderer.GlStateManager
import net.minecraft.entity.EntityLivingBase
import xyz.zywl.visuals.core.Core
import xyz.zywl.visuals.hook.Bridge
import xyz.zywl.visuals.render.GlSave

internal object CosmeticHooks {
    private val save = GlSave()
    private var module: CosmeticsModule? = null
    private var failed = false

    fun attach(module: CosmeticsModule) {
        this.module = module
    }

    fun hidesCape(entity: EntityLivingBase?): Boolean {
        val m = module ?: return false
        return entity === Minecraft.getMinecraft().thePlayer && entity != null && m.hidesOwnCape()
    }

    fun draw(player: AbstractClientPlayer?, model: ModelBiped) {
        val m = module ?: return
        if (failed || player == null || !m.isEnabled || !Bridge.active()) return
        if (player !== Minecraft.getMinecraft().thePlayer || player.isInvisible) return
        GlStateManager.pushMatrix()
        save.saveQuick()
        try {
            m.drawOn(player, model)
        } catch (e: LinkageError) {
            broke(e)
        } catch (e: RuntimeException) {
            broke(e)
        } finally {
            save.restore()
            GlStateManager.popMatrix()
        }
    }

    private fun broke(e: Throwable) {
        failed = true
        Core.LOG.error("Cosmetics could not be drawn on the player; they stay off until the game restarts", e)
    }
}
