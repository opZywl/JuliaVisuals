/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.render.material

import xyz.zywl.visuals.setting.Displayable

enum class Material(private val displayName: String, private val description: String, private val swatch: Int) : Displayable {
    GOLD("Gold", "Warm polished gold", 0xFFE8B84A.toInt()),
    ROSE_GOLD("Rose gold", "Gold with a pink blush", 0xFFE7A391.toInt()),
    SILVER("Silver", "Bright polished silver", 0xFFD5D8DC.toInt()),
    CHROME("Chrome", "A mirror of the sky and the ground", 0xFFC4CCD8.toInt()),
    BRASS("Brass", "Antique yellow brass", 0xFFC9A34E.toInt()),
    BRONZE("Bronze", "Deep reddish-brown bronze", 0xFFA8693A.toInt()),
    IRON("Iron", "Dark brushed iron", 0xFF6E7176.toInt()),
    OBSIDIAN("Obsidian", "Glossy volcanic black", 0xFF1A1620.toInt()),
    PEARL("Pearl", "Soft white with a rainbow sheen", 0xFFEDE8E2.toInt()),
    JADE("Jade", "Milky green stone", 0xFF4FA678.toInt()),
    CUSTOM("Custom", "Your color, with a finish", -1);

    override fun displayName(): String = displayName

    override fun description(): String = description

    fun translucent(finish: Finish?): Boolean = this == CUSTOM && finish == Finish.GLASS

    fun swatch(): Int = swatch
}
