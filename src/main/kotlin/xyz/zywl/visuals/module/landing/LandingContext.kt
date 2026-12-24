/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.landing

import net.minecraft.entity.player.EntityPlayer
import xyz.zywl.visuals.render.PoseSnapshot

class LandingContext {
    @JvmField
    var jump = false

    @JvmField
    var strength = 1.0f

    @JvmField
    var player: EntityPlayer? = null

    @JvmField
    var playerId = -1

    @JvmField
    var self = false

    @JvmField
    var x = 0.0

    @JvmField
    var y = 0.0

    @JvmField
    var z = 0.0

    @JvmField
    var fallHeight = 0.0f

    @JvmField
    var fallScale = 1.0f

    @JvmField
    var yaw = 0.0f

    @JvmField
    val pose = PoseSnapshot()

    @JvmField
    var blockColor = DEFAULT_BLOCK_COLOR

    companion object {
        const val DEFAULT_BLOCK_COLOR = 0xFF8A8A8A.toInt()
    }
}
