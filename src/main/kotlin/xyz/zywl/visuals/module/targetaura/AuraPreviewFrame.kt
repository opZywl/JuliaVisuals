/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.targetaura

/** Fixed mannequin framing and fade-in for the settings preview. */
internal object AuraPreviewFrame {
    @JvmStatic
    fun advanceFade(previous: Float, dt: Float, duration: Float): Float =
        Math.min(1.0f, previous + dt / Math.max(0.01f, duration))

    @JvmStatic
    fun prepareMannequin(ctx: EffectContext) {
        ctx.x = 0.0
        ctx.y = 0.0
        ctx.z = 0.0
        ctx.groundY = 0.0
        ctx.groundAlpha = 1.0f
        ctx.worldGroundY = 0.0
        ctx.worldZ = 0.0
        ctx.worldY = 0.0
        ctx.worldX = 0.0
        ctx.width = 0.6f
        ctx.height = 1.8f
        ctx.nameTop = EffectContext.HEAD_TOP
        ctx.nameBottom = EffectContext.HEAD_TOP
        ctx.headTop = EffectContext.HEAD_TOP
        ctx.bodyYaw = 0.0f
        ctx.light = 1.0f
        ctx.lightLevel = 1.0f
    }
}
