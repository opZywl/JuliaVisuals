/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.outline.styles

import xyz.zywl.visuals.setting.Displayable

internal enum class BeadShape(private val label: String, private val about: String) : Displayable {
    HEARTS("Hearts", "Little hearts"),
    STARS("Stars", "Five-pointed stars"),
    FLOWERS("Flowers", "Flowers with five petals"),
    DIAMONDS("Diamonds", "Slim diamonds"),
    PAWS("Paws", "Paw prints"),
    PEARLS("Pearls", "Round pearls"),
    ;

    override fun displayName(): String = label

    override fun description(): String = about
}
