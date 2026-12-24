/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.render.material

import xyz.zywl.visuals.setting.Displayable

enum class Finish(private val displayName: String, private val description: String) : Displayable {
    METALLIC("Metallic", "Polished metal in your color"),
    SATIN("Satin", "A soft sheen"),
    MATTE("Matte", "No shine at all"),
    GLASS("Glass", "See-through, with bright edges"),
    PEARLESCENT("Pearlescent", "A rainbow sheen at the edges"),
    TOON("Toon", "Three flat bands of light and a crisp highlight, like a comic");

    override fun displayName(): String = displayName

    override fun description(): String = description
}
