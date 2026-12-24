/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.ui.crosshair

class CrosshairState {
    @JvmField var time = 0.0f
    @JvmField var scale = 1.0f
    @JvmField var move = 0.0f
    @JvmField var click = 0.0f
    @JvmField var target = 0.0f
    @JvmField var targetPlayer = false
    @JvmField var bow = -1.0f
    @JvmField var bowFull = 0.0f
    @JvmField var lowHealth = 0.0f
    @JvmField var blocking = 0.0f

    fun copyFrom(o: CrosshairState) {
        time = o.time
        scale = o.scale
        move = o.move
        click = o.click
        target = o.target
        targetPlayer = o.targetPlayer
        bow = o.bow
        bowFull = o.bowFull
        lowHealth = o.lowHealth
        blocking = o.blocking
    }
}
