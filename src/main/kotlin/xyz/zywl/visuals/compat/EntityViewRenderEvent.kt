/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.compat

import net.minecraft.block.Block
import net.minecraft.client.renderer.EntityRenderer
import net.minecraft.entity.Entity

object EntityViewRenderEvent {
    class RenderFogEvent(
        @JvmField val renderer: EntityRenderer?,
        @JvmField val entity: Entity?,
        @JvmField val block: Block?,
        @JvmField val renderPartialTicks: Double,
        @JvmField val fogMode: Int,
        @JvmField val farPlaneDistance: Float
    )

    class FogColors(
        @JvmField val renderer: EntityRenderer?,
        @JvmField val entity: Entity?,
        @JvmField val block: Block?,
        @JvmField val renderPartialTicks: Double,
        @JvmField var red: Float,
        @JvmField var green: Float,
        @JvmField var blue: Float
    )
}
