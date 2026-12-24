/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.targetaura

import xyz.zywl.visuals.fx.look.KeepVisible
import xyz.zywl.visuals.render.Camera
import xyz.zywl.visuals.render.ParticleSystem

class EffectContext {
    @JvmField var x: Double = 0.0
    @JvmField var y: Double = 0.0
    @JvmField var z: Double = 0.0
    @JvmField var groundY: Double = 0.0
    @JvmField var groundAlpha: Float = 0.0f
    @JvmField var worldX: Double = 0.0
    @JvmField var worldY: Double = 0.0
    @JvmField var worldZ: Double = 0.0
    @JvmField var worldGroundY: Double = 0.0
    @JvmField var width: Float = 0.0f
    @JvmField var height: Float = 0.0f
    @JvmField var headTop: Float = HEAD_TOP
    @JvmField var nameBottom: Float = HEAD_TOP
    @JvmField var nameTop: Float = HEAD_TOP
    @JvmField var bodyYaw: Float = 0.0f
    @JvmField var alpha: Float = 0.0f
    @JvmField var scale: Float = 0.0f
    @JvmField var intro: Float = 0.0f
    @JvmField var time: Double = 0.0
    @JvmField var globalTime: Double = 0.0
    @JvmField var dt: Float = 0.0f
    @JvmField var seed: Int = 0
    @JvmField var spawnParticles: Boolean = false
    @JvmField var preview: Boolean = false
    @JvmField var fadingOut: Boolean = false
    @JvmField var outro: Float = 0.0f
    @JvmField var light: Float = 1.0f
    @JvmField var lightLevel: Float = 1.0f
    @JvmField var night: Float = 0.0f
    @JvmField val keep: KeepVisible = KeepVisible()
    @JvmField var distanceSq: Double = 0.0
    @JvmField var state: AuraState? = null
    @JvmField var cam: Camera? = null
    @JvmField var particles: ParticleSystem? = null

    companion object {
        const val HEAD_TOP = 1.875f
    }
}
