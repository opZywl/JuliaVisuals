/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.compat

import net.minecraft.client.Minecraft
import net.minecraft.client.multiplayer.WorldClient
import net.minecraft.world.WorldProvider
import java.util.WeakHashMap

abstract class IRenderHandler {
    abstract fun render(partialTicks: Float, world: WorldClient?, mc: Minecraft?)

    companion object {
        private val SKY: MutableMap<WorldProvider?, IRenderHandler> = WeakHashMap()
        private val CLOUDS: MutableMap<WorldProvider?, IRenderHandler> = WeakHashMap()

        @JvmStatic
        fun getSkyRenderer(provider: WorldProvider?): IRenderHandler? = SKY[provider]

        @JvmStatic
        fun setSkyRenderer(provider: WorldProvider?, handler: IRenderHandler?) {
            if (handler == null) {
                SKY.remove(provider)
            } else {
                SKY[provider] = handler
            }
        }

        @JvmStatic
        fun migrate(from: WorldProvider?, to: WorldProvider?) {
            SKY.remove(from)?.let { SKY[to] = it }
            CLOUDS.remove(from)?.let { CLOUDS[to] = it }
        }

        @JvmStatic
        fun getCloudRenderer(provider: WorldProvider?): IRenderHandler? = CLOUDS[provider]

        @JvmStatic
        fun setCloudRenderer(provider: WorldProvider?, handler: IRenderHandler?) {
            if (handler == null) {
                CLOUDS.remove(provider)
            } else {
                CLOUDS[provider] = handler
            }
        }
    }
}
