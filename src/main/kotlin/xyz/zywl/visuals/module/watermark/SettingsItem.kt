/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.watermark

import xyz.zywl.visuals.module.watermark.IslandIcons.Icon

internal class SettingsItem(wm: WaterMarkModule) : IslandItem(
    wm, "settings", "Settings \u2699", "The gear: quick settings in the island (click it with chat open).", Icon.GEAR
) {
    override fun measure(d: IslandDraw, s: IslandStyle): Float = s.icon

    override fun draw(d: IslandDraw, s: IslandStyle, x: Float, cy: Float) {
        val open = wm.isSettingsViewOpen()
        val accent = s.accentAt(x + s.icon / 2.0f)
        val color = if (open) accent else s.dim
        if (open) {
            d.glow(x + s.icon / 2.0f, cy, s.icon * 2.6f, (accent and 0xFFFFFF) or 0x40000000)
        }
        d.icon(Icon.GEAR, x, cy - s.icon / 2.0f, s.icon, color)
    }

    override fun hit(mx: Float, my: Float, x: Float, cy: Float, s: IslandStyle, hit: Hit): Boolean {
        hit.set(
            this, x - s.pad, cy - s.height / 2.0f, s.icon + s.pad * 2.0f, s.height, 1,
            if (wm.isSettingsViewOpen()) "Back to the island" else "Quick settings", true
        )
        return true
    }

    override fun click(hit: Hit, mx: Float, my: Float) {
        wm.toggleSettingsView()
    }
}
