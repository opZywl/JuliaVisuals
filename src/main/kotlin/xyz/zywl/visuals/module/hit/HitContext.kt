/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.hit

import net.minecraft.entity.Entity
import xyz.zywl.visuals.render.PoseSnapshot

class HitContext {
    @JvmField
    var target: Entity? = null

    @JvmField
    var targetId = -1

    @JvmField
    var feetX = 0.0

    @JvmField
    var feetY = 0.0

    @JvmField
    var feetZ = 0.0

    @JvmField
    var offX = 0.0

    @JvmField
    var offY = 0.0

    @JvmField
    var offZ = 0.0

    @JvmField
    var dirX = 0.0

    @JvmField
    var dirY = 0.0

    @JvmField
    var dirZ = 1.0

    @JvmField
    var swipeX = 1.0

    @JvmField
    var swipeY = 0.0

    @JvmField
    var swipeZ = 0.0

    @JvmField
    var screenSwipeX = 1.0f

    @JvmField
    var screenSwipeY = 0.0f

    @JvmField
    var side = 1

    @JvmField
    var crit = false

    @JvmField
    var width = 0.6f

    @JvmField
    var height = 1.8f

    @JvmField
    var groundY = 0.0

    @JvmField
    var time = 0L

    @JvmField
    val pose = PoseSnapshot()

    fun impactX(): Double = feetX + offX

    fun impactY(): Double = feetY + offY

    fun impactZ(): Double = feetZ + offZ
}
