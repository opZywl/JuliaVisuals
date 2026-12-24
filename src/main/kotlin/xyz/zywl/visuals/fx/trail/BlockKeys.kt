/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.fx.trail

internal object BlockKeys {
    private const val GOLDEN_GAMMA = -7046029254386353131L

    fun of(x: Int, y: Int, z: Int): Long =
        ((x.toLong() and 0x3FFFFFFL) shl 38) or ((z.toLong() and 0x3FFFFFFL) shl 12) or (y.toLong() and 0xFFFL)

    fun hash(key: Long, shift: Int): Int = ((key * GOLDEN_GAMMA) ushr shift).toInt()
}
