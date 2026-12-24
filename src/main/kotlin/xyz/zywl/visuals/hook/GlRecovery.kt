/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.hook

import java.lang.reflect.Field
import net.minecraft.client.renderer.Tessellator
import net.minecraft.client.renderer.WorldRenderer

object GlRecovery {
    private val IS_DRAWING: Field? = Hooks.field(WorldRenderer::class.java, "isDrawing", "field_179010_r")

    @JvmStatic
    fun afterFailure() {
        val drawing = IS_DRAWING ?: return
        try {
            val renderer = Tessellator.getInstance().worldRenderer
            if (drawing.getBoolean(renderer)) {
                renderer.finishDrawing()
                renderer.reset()
            }
        } catch (ignored: Throwable) {
        }
    }
}
