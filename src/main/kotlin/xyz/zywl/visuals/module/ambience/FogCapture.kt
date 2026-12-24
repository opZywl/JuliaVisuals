/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.ambience

import net.minecraft.client.renderer.GlStateManager
import xyz.zywl.visuals.compat.EntityViewRenderEvent

object FogCapture {
    private var red = 0.75f
    private var green = 0.85f
    private var blue = 1.0f
    private var start = -1.0f
    private var end = -1.0f
    private var linear = false
    private val SE = FloatArray(2)

    @JvmStatic
    fun color(out: FloatArray) {
        out[0] = red
        out[1] = green
        out[2] = blue
    }

    @JvmStatic
    fun colors(event: EntityViewRenderEvent.FogColors?) {
        red = event!!.red
        green = event.green
        blue = event.blue
        linear = false
    }

    @JvmStatic
    fun fog(event: EntityViewRenderEvent.RenderFogEvent?, factor: Float) {
        if (event!!.fogMode != 0) {
            return
        }
        val se = vanilla(event)
        start = se[0] * factor
        end = se[1] * factor
        linear = true
    }

    private fun vanilla(event: EntityViewRenderEvent.RenderFogEvent): FloatArray {
        val f = event.farPlaneDistance
        if (event.fogMode == -1) {
            SE[0] = 0.0f
            SE[1] = f
            return SE
        }
        SE[0] = f * 0.75f
        SE[1] = f
        val entity = event.entity
        if (entity != null && entity.worldObj != null &&
            entity.worldObj.provider.doesXZShowFog(entity.posX.toInt(), entity.posZ.toInt())
        ) {
            SE[0] = f * 0.05f
            SE[1] = Math.min(f, 192.0f) * 0.5f
        }
        return SE
    }

    @JvmStatic
    fun fade(distance: Double): Float {
        if (!linear || end <= 0.0f) {
            return 1.0f
        }
        val e = Math.max(start + 1.0f, end)
        return Math.max(0.0, Math.min(1.0, (e.toDouble() - distance) / (e - start).toDouble())).toFloat()
    }

    @JvmStatic
    @JvmName("scaleFog")
    internal fun scaleFog(event: EntityViewRenderEvent.RenderFogEvent, factor: Float) {
        val se = vanilla(event)
        GlStateManager.setFogStart(se[0] * factor)
        GlStateManager.setFogEnd(se[1] * factor)
    }

    @JvmStatic
    @JvmName("apply")
    internal fun apply(env: AmbientEnv, fallbackEnd: Float) {
        env.fogColor = 0xFF000000.toInt() or (clamp(red) shl 16) or (clamp(green) shl 8) or clamp(blue)
        if (linear && end > 0.0f) {
            env.fogStart = start
            env.fogEnd = Math.max(start + 1.0f, end)
        } else {
            env.fogStart = fallbackEnd * 0.75f
            env.fogEnd = fallbackEnd
        }
    }

    private fun clamp(c: Float): Int = Math.max(0, Math.min(255, Math.round(c * 255.0f)))
}
