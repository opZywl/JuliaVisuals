/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.fx.look

import xyz.zywl.visuals.setting.Displayable

enum class NightVisibility(private val displayName: String, private val description: String) : Displayable {
    AUTO("Auto", "Only where it's dark"),
    ON("On", "Always"),
    OFF("Off", "Never");

    override fun displayName(): String = displayName

    override fun description(): String = description
}
