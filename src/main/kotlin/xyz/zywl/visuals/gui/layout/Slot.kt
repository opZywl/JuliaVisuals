/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.gui.layout

enum class Slot(@JvmField internal val title: String?) {
    MAIN("Main"),
    COLORS("Colors"),
    SIZE("Size & strength"),
    MOTION("Motion"),
    WHEN("When it shows"),
    OPTIONS("Style options"),
    FEATURE(null),
    EXTRAS("Extras"),
    ADVANCED("Advanced")
}
