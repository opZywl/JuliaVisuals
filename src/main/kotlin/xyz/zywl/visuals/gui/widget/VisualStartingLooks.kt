/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.gui.widget

import java.util.function.Supplier
import xyz.zywl.visuals.module.Module
import xyz.zywl.visuals.setting.SliderSetting

/** Menu presets over the presently selected style; no world state is involved. */
object VisualStartingLooks {
    @JvmStatic
    fun trails(targets: Supplier<List<SliderSetting>>): Module.StartingLooks = visual(
        targets,
        "style",
        "A starting point for the picked style's size, length, strength and motion; colors are never changed",
        "Thinner, shorter, softer: the style's size, length, strength and motion a third of the way down (colors stay as they are)",
        "The style's size, length, strength and motion at their defaults (colors stay as they are)",
        "Bigger, longer, brighter: the style's size, length, strength and motion a third of the way up (colors stay as they are)",
    )

    @JvmStatic
    fun aura(targets: Supplier<List<SliderSetting>>): Module.StartingLooks = visual(
        targets,
        "effect",
        "A starting point for the picked style's size, strength, density and motion; colors, range and times are never changed",
        "Smaller, softer, calmer: the style's size, strength, density and motion a third of the way down (colors stay as they are)",
        "The style's size, strength, density and motion at their defaults (colors stay as they are)",
        "Bigger, stronger, livelier: the style's size, strength, density and motion a third of the way up (colors stay as they are)",
    )

    private fun visual(
        sliders: Supplier<List<SliderSetting>>,
        after: String,
        rowTooltip: String,
        down: String,
        default: String,
        up: String,
    ): Module.StartingLooks = object : Module.StartingLooks {
        override fun targets(): List<SliderSetting> = sliders.get()
        override fun value(slider: SliderSetting, look: Int): Double = StartingLookWidget.value(slider, look)
        override fun tooltip(look: Int): String = if (look == 0) down else if (look == 1) default else up
        override fun after(): String = after
        override fun rowTooltip(): String = rowTooltip
    }
}
