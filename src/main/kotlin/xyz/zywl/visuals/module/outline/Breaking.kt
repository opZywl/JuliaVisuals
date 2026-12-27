/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.outline

import xyz.zywl.visuals.setting.Displayable

internal enum class Breaking(private val label: String, private val about: String) : Displayable {
    OFF("Off", "Nothing extra happens while you break the block"),
    CLOSE_IN("Close In", "Light closes in from the edges to the middle"),
    RISE("Rise", "Light fills the block from the bottom up"),
    HEAT("Heat", "The edges start to glow like hot metal"),
    ;

    override fun displayName(): String = label

    override fun description(): String = about
}
