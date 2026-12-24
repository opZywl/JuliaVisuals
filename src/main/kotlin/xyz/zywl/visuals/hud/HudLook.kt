/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.hud

import net.minecraft.client.Minecraft
import xyz.zywl.visuals.core.Core
import xyz.zywl.visuals.module.watermark.IslandStyle
import xyz.zywl.visuals.module.watermark.WaterMarkModule
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.Displayable

class HudLook {
    @JvmField
    val colors = IslandStyle()

    @JvmField
    var background = true

    @JvmField
    var outline = false

    @JvmField
    var shadow = false

    @JvmField
    var glass = false

    @JvmField
    var glint = false

    @JvmField
    var radius = 0f

    @JvmField
    var global = 0

    fun update(
        mode: Mode,
        customBackground: Boolean,
        customOpacity: Float,
        radiusUnits: Float,
        border: Boolean,
        glassMode: WaterMarkModule.GlassMode,
        glintMode: Glint,
        px: Float,
        dt: Float,
    ) {
        val core = Core.instance!!
        val wm = core.waterMark!!
        val time = ColorSetting.clock()
        val same = mode == Mode.SAME
        background = same || customBackground
        val opacity = if (same) wm.lookOpacity() else customOpacity
        colors.colors(core.theme.get(), wm.lookAccent(time), opacity, dt)
        outline = if (same) wm.lookOutline() else border
        shadow = wm.lookShadow() && background
        val glassChoice = if (same) wm.lookGlass() else glassMode
        glass = background && (glassChoice == WaterMarkModule.GlassMode.ON || (glassChoice == WaterMarkModule.GlassMode.AUTO && colors.glass))
        glint = glintMode == Glint.SAME && wm.glintOn()
        radius = if (same) ISLAND_RADIUS_PX * Minecraft.getMinecraft().displayHeight / 1080f / px else radiusUnits
        val globalColor = ColorSetting.global
        global = if (globalColor == null) colors.accent else IslandStyle.readable(globalColor.getColor(0f, time), colors.light, colors.glass)
    }

    fun bg(alpha: Float): Int = ColorUtil.mulAlpha(colors.bg, alpha)

    enum class Mode(private val displayName: String, private val description: String) : Displayable {
        SAME("Same as WaterMark", "The island's own background, opacity, outline, glass and shadow"),
        CUSTOM("Custom", "Its own background, opacity, corner radius, border and glass");

        override fun displayName(): String = displayName

        override fun description(): String = description
    }

    enum class Glint(private val displayName: String, private val description: String) : Displayable {
        SAME("Same as WaterMark", "The island's glint, in time with it"),
        OFF("Off", "No glint");

        override fun displayName(): String = displayName

        override fun description(): String = description
    }

    private companion object {
        private const val ISLAND_RADIUS_PX = 13f
    }
}
