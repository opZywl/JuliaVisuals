/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.glow

internal class GlowParams {
    @JvmField var rimWidth = 0.0f
    @JvmField var rimSoftness = 0.0f
    @JvmField var rimIntensity = 0.0f
    @JvmField var hotCore = 0.0f
    @JvmField var haloRadius = 0.0f
    @JvmField var haloIntensity = 0.0f
    @JvmField var haloCurve = 0.0f
    @JvmField var haloFalloff = 0
    @JvmField var innerGlow = 0.0f
    @JvmField var itemTint = 0.0f
    @JvmField var trailSeconds = 0.0f
    @JvmField var trailIntensity = 0.0f
    @JvmField var trailSpread = 0.0f
    @JvmField var trailEcho = false
    @JvmField var trailColorByAge = false
    @JvmField var trailCapture = false
    @JvmField var flowAmount = 0.0f
    @JvmField var flowCell = 0.0f
    @JvmField var flowTravel = 0.0f
    @JvmField var flowDirection = 0
    @JvmField var shimmerPos = 0.0f
    @JvmField var shimmerWidth = 0.0f
    @JvmField var shimmerStrength = 0.0f
    @JvmField var gain = 0.0f
    @JvmField var flash = 0.0f
    @JvmField var opacity = 0.0f
    @JvmField var blend = 0
    @JvmField var direction = 0
    @JvmField var mirror = false
    @JvmField var gradientReach = 0.0f
    @JvmField val glowColors = IntArray(64)
    @JvmField val rimColors = IntArray(64)
}
