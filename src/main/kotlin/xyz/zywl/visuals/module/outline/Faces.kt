/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.outline

import xyz.zywl.visuals.setting.Displayable

internal enum class Faces(private val label: String, private val about: String) : Displayable {
    ALL("Every Face", "The color lies on the whole block"),
    AIMED("Aimed Face", "Only on the side you are looking at"),
    ;

    override fun displayName(): String = label

    override fun description(): String = about
}
