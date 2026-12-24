/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.fx

enum class Lifecycle(private val tag: String) {
    FADE("FADE"),
    ANIMATION("ANIM");

    fun tag(): String = tag
}
