/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.fx.look

import net.minecraft.world.World
import xyz.zywl.visuals.fx.trail.LightCache
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.setting.BooleanSetting
import xyz.zywl.visuals.setting.ModeSetting
import xyz.zywl.visuals.setting.SliderSetting

class WorldLight(matchDescription: String, darkStyles: String, @Suppress("UNUSED_PARAMETER") wholeDescription: Boolean) {
    @JvmField
    val match: BooleanSetting = BooleanSetting("matchLighting", "Match World Lighting", matchDescription, true)
        .group<BooleanSetting>("Advanced")
        .keywords("light", "lighting", "dark", "cave", "night", "brightness", "lit")

    @JvmField
    val minimum: SliderSetting = SliderSetting("minBrightness", "Minimum Brightness", "How dark materials, paper and strokes may get in the dark, so they always stay visible.", 0.0, 100.0, 25.0, 5.0)
        .unit("%")
        .group<SliderSetting>("Advanced")
        .visibleWhen { match.get() }

    @JvmField
    val night: ModeSetting<NightVisibility> = ModeSetting("nightVisibility", "Night Visibility for Dark Styles", "Dark styles ($darkStyles) get a faint light rim so they read in the dark. Auto: only where it's dark.", NightVisibility::class.java, NightVisibility.AUTO)
        .group<ModeSetting<NightVisibility>>("Advanced")
        .keywords("night", "dark", "halo", "rim", "visible", "visibility")

    private val cache = LightCache()

    constructor(what: String, darkStyles: String) : this("$what take the light where the effect is (block light and daylight), so gold doesn't glow in a dark cave. Glowing parts stay as bright as ever.", darkStyles, true)

    fun frame(world: World?, partialTicks: Float) {
        cache.frame(world, partialTicks)
    }

    fun level(world: World?, x: Double, y: Double, z: Double): Float = if (world == null) 1.0f else levelOf(cache.at(world, x, y, z))

    fun light(level: Float): Float = light(level, match.get(), minimum.getFloat() / 100.0f)

    fun night(level: Float): Float = night(level, night.get())

    fun previewNight(): Float = if (night.get() == NightVisibility.ON) 1.0f else 0.0f

    companion object {
        @JvmStatic
        fun levelOf(cacheLight: Float): Float = Easing.clamp01((cacheLight - 0.164f) / 0.836f)

        @JvmStatic
        fun light(level: Float, match: Boolean, minimum: Float): Float = if (match) minimum + (1.0f - minimum) * level else 1.0f

        @JvmStatic
        fun night(level: Float, mode: NightVisibility): Float {
            return when (mode) {
                NightVisibility.ON -> 1.0f
                NightVisibility.OFF -> 0.0f
                NightVisibility.AUTO -> 1.0f - Easing.smoothstep(0.15f, 0.42f, level)
            }
        }
    }
}
