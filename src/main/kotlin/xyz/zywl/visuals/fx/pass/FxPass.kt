/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.fx.pass

enum class FxPass {
    SOLID,
    TRANSLUCENT,
    GLOW;

    fun bit(): Int = 1 shl ordinal

    companion object {
        const val ALL = 7
    }
}
