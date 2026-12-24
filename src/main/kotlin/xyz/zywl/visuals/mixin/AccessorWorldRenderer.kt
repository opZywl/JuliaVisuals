/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.mixin

import net.minecraft.client.renderer.WorldRenderer

class AccessorWorldRenderer private constructor(private val target: WorldRenderer?) {
    var fvVertexCount: Int
        get() = VERTEX_COUNT?.let { Access.getInt(it, target) } ?: target!!.vertexCount
        set(value) {
            VERTEX_COUNT?.let { Access.setInt(it, target, value) }
        }

    companion object {
        private val VERTEX_COUNT = Access.field(WorldRenderer::class.java, "vertexCount", "field_178997_d")

        @JvmStatic
        fun available(): Boolean = VERTEX_COUNT != null

        @JvmStatic
        fun of(renderer: WorldRenderer?): AccessorWorldRenderer = AccessorWorldRenderer(renderer)
    }
}
