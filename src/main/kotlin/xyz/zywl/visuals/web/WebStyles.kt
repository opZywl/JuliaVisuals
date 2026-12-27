/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.web

import xyz.zywl.visuals.module.Module
import xyz.zywl.visuals.module.ambience.AmbienceModule
import xyz.zywl.visuals.module.trails.TrailsModule
import xyz.zywl.visuals.module.watermark.WaterMarkModule
import xyz.zywl.visuals.module.weapons.WeaponsModule
import xyz.zywl.visuals.setting.ModeSetting
import xyz.zywl.visuals.setting.Setting

object WebStyles {
    internal fun picker(m: Module, tab: Any?, settings: List<Setting>): ModeSetting<*>? {
        if (m is WaterMarkModule) return null
        for (s in settings) {
            if (s !is ModeSetting<*> || s.owner !== tab) {
                continue
            }
            val isPicker = if (m is AmbienceModule) s.id == "editing" else s.style == ModeSetting.Style.CARDS
            if (isPicker) {
                return s
            }
        }
        return null
    }

    @JvmStatic
    fun cards(m: Module): List<Card> {
        if (m is WeaponsModule) {
            return m.cardWeapons().map { Card(WebValues.id(it.id), it.name, null, it.id) }
        }
        val pick = picker(m, null, m.settings) ?: return emptyList()
        return pick.values.map { Card(WebValues.id(it.name), ModeSetting.displayName(it), it, null) }
    }

    @JvmStatic
    fun select(m: Module, c: Card) {
        val choice = c.choice ?: return
        val pick = picker(m, null, m.settings) ?: return
        pick.index = choice.ordinal
        if (m is TrailsModule || m is AmbienceModule) {
            for (style in pick.values) {
                WebSchema.styleSwitch(m, style)?.set(style === choice)
            }
        }
    }

    class Card internal constructor(
        @JvmField val id: String,
        @JvmField val label: String,
        @JvmField val choice: Enum<*>?,
        @JvmField val weapon: String?,
    )
}
