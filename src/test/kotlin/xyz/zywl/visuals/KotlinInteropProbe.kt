/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals

import xyz.zywl.visuals.fx.Rng

object KotlinInteropProbe {
    @JvmStatic
    fun nextAfterSeed(seed: Int): Int = Rng().seed(seed).nextInt()
}
