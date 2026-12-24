/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.render.look

enum class BodyLook {
    SKIN,
    MATERIAL,
    INK,
    SKETCH,
    GLASS,
    PAPER,
    SHADOW,
    TOON,
    GLITCH;

    fun derived(): Boolean = this != SKIN && this != MATERIAL && this != GLITCH

    fun outlined(): Boolean = this == INK || this == SKETCH || this == TOON

    fun seeThrough(): Boolean = this == GLASS
}
