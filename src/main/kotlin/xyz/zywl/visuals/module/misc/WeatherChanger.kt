/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.misc

import net.minecraft.client.Minecraft
import net.minecraft.client.renderer.EntityRenderer
import net.minecraft.util.BlockPos
import net.minecraft.world.World
import net.minecraft.world.biome.BiomeGenBase
import xyz.zywl.visuals.module.ui.UiHooks

internal class WeatherChanger(private val misc: MiscModule) {
    private var overriding = false
    private var rain = 0.0f
    private var thunder = 0.0f
    private var snow = false

    fun hooked(): Boolean =
        UiHooks.installed("rainStrength", World::class.java) &&
            UiHooks.installed("thunderStrength", World::class.java)

    fun snowHooked(): Boolean =
        UiHooks.installed("snowFall", EntityRenderer::class.java)

    fun frame(mc: Minecraft, partialTicks: Float, dt: Float) {
        val world = mc.theWorld
        val on = misc.weatherActive()
        if (world == null || world.provider == null || world.provider.getDimensionId() != 0) {
            overriding = false
            snow = false
            return
        }

        val realRain = world.getRainStrength(partialTicks)
        val realThunder = world.getThunderStrength(partialTicks)
        var targetRain = realRain
        var targetThunder = realThunder
        var targetSnow = false
        if (on) {
            val strength = misc.weatherStrength()
            val kind = misc.weatherKind()
            targetRain = if (kind == MiscModule.Weather.CLEAR) 0.0f else strength
            targetThunder = if (kind == MiscModule.Weather.THUNDERSTORM) strength else 0.0f
            targetSnow = kind == MiscModule.Weather.SNOW && snowHooked()
        }

        if (!overriding) {
            if (!on) return
            overriding = true
            rain = realRain
            thunder = realThunder
            snow = false
        }

        if (!misc.weatherSmooth()) {
            rain = targetRain
            thunder = targetThunder
            snow = targetSnow
        } else if (dt > 0.0f) {
            val step = dt / FADE_SECONDS
            if (snow != targetSnow && rain > 0.0f) {
                rain = Math.max(0.0f, rain - step)
            } else {
                snow = targetSnow
                rain = toward(rain, targetRain, step)
            }
            thunder = toward(thunder, targetThunder, step)
        }

        if (!on && !snow && Math.abs(rain - realRain) < 0.002f && Math.abs(thunder - realThunder) < 0.002f) {
            overriding = false
        }
    }

    fun rain(world: World?): Float =
        if (!overriding || world !== Minecraft.getMinecraft().theWorld) Float.NaN else rain

    fun thunder(world: World?): Float =
        if (!overriding || world !== Minecraft.getMinecraft().theWorld) Float.NaN else Math.min(thunder, rain)

    fun temperature(biome: BiomeGenBase?, pos: BlockPos?): Float =
        if (overriding && snow) 0.0f else biome!!.getFloatTemperature(pos)

    fun stateForTest(): FloatArray =
        floatArrayOf(if (overriding) 1.0f else 0.0f, rain, thunder, if (snow) 1.0f else 0.0f)

    private fun toward(value: Float, target: Float, step: Float): Float =
        if (value < target) Math.min(target, value + step) else Math.max(target, value - step)

    private companion object {
        const val FADE_SECONDS = 2.0f
    }
}
