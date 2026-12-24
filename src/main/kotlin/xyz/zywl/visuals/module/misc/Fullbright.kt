/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.misc

import net.minecraft.client.Minecraft
import net.minecraft.client.renderer.EntityRenderer
import xyz.zywl.visuals.fx.look.LightBoost
import xyz.zywl.visuals.module.ui.UiHooks

internal class Fullbright(private val misc: MiscModule) {
    private var fade = 0.0f
    private var built = Float.NaN
    private var around = false
    private var endSeen = false
    private var hooked: Boolean? = null
    private var rebuilding = false
    private var known = false
    private var redirected = false
    private var raised = false
    private var saved = 0.0f
    private var rebuilds = 0
    private var raisedRebuilds = 0

    fun hooked(): Boolean {
        hooked?.let { return it }

        val redirect = UiHooks.installed("gamma", EntityRenderer::class.java)
        val startEnd = UiHooks.installed("lightmapStart", EntityRenderer::class.java) &&
            UiHooks.installed("lightmapEnd", EntityRenderer::class.java)
        around = around || !redirect
        return (redirect || startEnd).also { hooked = it }
    }

    fun frame(dt: Float) {
        if (raised) {
            Minecraft.getMinecraft().gameSettings.gammaSetting = saved
            raised = false
            endSeen = false
            around = false
        }

        val target = if (misc.fullbrightActive()) 1.0f else 0.0f
        if (fade != target) {
            if (dt > 0.0f) {
                val step = dt / FADE_SECONDS
                fade = if (fade < target) minOf(target, fade + step) else maxOf(target, fade - step)
            } else if (Minecraft.getMinecraft().theWorld == null) {
                fade = target
            }
        }
        LightBoost.set(amount())
    }

    fun amount(): Float = if (fade <= 0.0f) 0.0f else fade * misc.fullbrightStrength()

    fun gamma(real: Float): Float {
        val amount = amount()
        return if (amount <= 0.0f) real else real + (FULL_GAMMA - real) * amount
    }

    fun lightmapStart(needed: Boolean?): Boolean {
        val amount = amount()
        val force = built != amount
        known = needed != null
        rebuilding = !known || needed != false || force
        redirected = false
        if (rebuilding && amount > 0.0f && around && endSeen) {
            val settings = Minecraft.getMinecraft().gameSettings
            saved = settings.gammaSetting
            raised = true
            settings.gammaSetting = gamma(saved)
        }
        return force && known && needed == false
    }

    fun gammaRead(value: Float): Float {
        redirected = true
        return if (raised) value else gamma(value)
    }

    fun lightmapEnd() {
        endSeen = true
        val wasRaised = raised
        if (raised) {
            Minecraft.getMinecraft().gameSettings.gammaSetting = saved
            raised = false
        }
        if (!rebuilding) return

        rebuilding = false
        if (Minecraft.getMinecraft().theWorld == null) return

        rebuilds++
        if (wasRaised) raisedRebuilds++

        val amount = amount()
        if (amount > 0.0f && known && !around && !redirected) {
            around = true
            built = Float.NaN
            return
        }
        built = amount
    }

    fun stateForTest(): FloatArray = floatArrayOf(
        fade,
        amount(),
        gamma(0.5f),
        rebuilds.toFloat(),
        raisedRebuilds.toFloat(),
        if (around) 1.0f else 0.0f
    )

    fun aroundForTest(on: Boolean) {
        around = on || !UiHooks.installed("gamma", EntityRenderer::class.java)
        built = Float.NaN
    }

    companion object {
        const val FULL_GAMMA = 12.0f
        private const val FADE_SECONDS = 0.25f
    }
}
