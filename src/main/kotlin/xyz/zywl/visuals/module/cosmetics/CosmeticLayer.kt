/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.cosmetics

import net.minecraft.client.entity.AbstractClientPlayer
import net.minecraft.client.model.ModelBiped
import net.minecraft.client.renderer.entity.RendererLivingEntity
import net.minecraft.client.renderer.entity.layers.LayerRenderer

internal class CosmeticLayer(private val owner: RendererLivingEntity<*>) : LayerRenderer<AbstractClientPlayer> {
    override fun doRenderLayer(
        entity: AbstractClientPlayer?,
        limbSwing: Float,
        limbSwingAmount: Float,
        partialTicks: Float,
        ageInTicks: Float,
        netHeadYaw: Float,
        headPitch: Float,
        scale: Float,
    ) {
        CosmeticHooks.draw(entity, owner.getMainModel() as? ModelBiped ?: return)
    }

    override fun shouldCombineTextures(): Boolean = false
}
