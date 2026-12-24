/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.mixin

import net.minecraft.client.renderer.EntityRenderer

class AccessorEntityRenderer private constructor(private val target: EntityRenderer) {
    var fvLightmapUpdateNeeded: Boolean
        get() {
            return try {
                LIGHTMAP_UPDATE_NEEDED?.getBoolean(target) ?: false
            } catch (e: Exception) {
                false
            }
        }
        set(needed) {
            try {
                LIGHTMAP_UPDATE_NEEDED?.setBoolean(target, needed)
            } catch (ignored: Exception) {
            }
        }

    companion object {
        private val LIGHTMAP_UPDATE_NEEDED = Access.field(EntityRenderer::class.java, "lightmapUpdateNeeded", "field_78536_aa")

        @JvmStatic
        fun of(renderer: EntityRenderer?): AccessorEntityRenderer? {
            return if (LIGHTMAP_UPDATE_NEEDED != null && renderer != null) AccessorEntityRenderer(renderer) else null
        }
    }
}
