/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.kill

import xyz.zywl.visuals.render.BodyProxy

class KillContext {
    @JvmField
    val body = BodyProxy.Snapshot()

    @JvmField
    var feetX = 0.0

    @JvmField
    var feetY = 0.0

    @JvmField
    var feetZ = 0.0

    @JvmField
    var impactX = 0.0

    @JvmField
    var impactY = 0.0

    @JvmField
    var impactZ = 0.0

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
    var crit = false

    @JvmField
    var mine = false

    @JvmField
    var groundY = 0.0

    @JvmField
    var victimName = ""

    @JvmField
    var method = "death"

    @JvmField
    var time = 0L

    @JvmField
    var hitTime = 0L

    fun midX(): Double = feetX

    fun midY(): Double = feetY + 1.0

    fun midZ(): Double = feetZ
}
