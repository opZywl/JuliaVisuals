/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.gui

import xyz.zywl.visuals.module.Module

@JvmSuppressWildcards
object SectionCategories {
    @JvmField
    val NAMES = arrayOf("Combat", "Items", "Player", "World", "HUD", "Other")

    @JvmStatic
    fun of(module: Module): String = when (module.id) {
        "target_aura", "hit_effect", "kill_effects", "landing_impact", "trails", "particles" -> "Combat"
        "weapons", "glow" -> "Items"
        "cosmetics" -> "Player"
        "ambience", "dynamic_skies", "motion_blur", "block_outline" -> "World"
        "watermark", "ui" -> "HUD"
        else -> "Other"
    }

    @JvmStatic
    fun `in`(category: String?, modules: List<Module>): List<Module> =
        modules.filterTo(ArrayList()) { of(it) == category }

    @JvmStatic
    fun ordered(modules: List<Module>): List<Module> = ArrayList<Module>().apply {
        for (category in NAMES) addAll(`in`(category, modules))
    }
}
