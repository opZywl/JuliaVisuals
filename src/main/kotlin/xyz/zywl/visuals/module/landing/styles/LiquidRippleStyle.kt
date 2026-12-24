/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.landing.styles

import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import xyz.zywl.visuals.fx.FxFrame
import xyz.zywl.visuals.fx.Ground
import xyz.zywl.visuals.fx.Neon
import xyz.zywl.visuals.fx.Rng
import xyz.zywl.visuals.module.landing.LandingFx
import xyz.zywl.visuals.module.landing.LandingImpactModule
import xyz.zywl.visuals.module.landing.LandingStyle
import xyz.zywl.visuals.module.landing.LandingStyleBase
import xyz.zywl.visuals.render.Distortion
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.render.RenderState
import xyz.zywl.visuals.render.Textures
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.SliderSetting

class LiquidRippleStyle(module: LandingImpactModule) : LandingStyleBase(
    module,
    LandingStyle.LIQUID_RIPPLE,
    1.2f,
    2.8f,
    ColorSetting("ripple.color", "Color", "Crest glow (gradient: around each ripple).", 0xFF4FC3FF.toInt()),
) {
    @JvmField
    val ripples: SliderSetting = setting(SliderSetting("ripple.ripples", "Ripples", "How many ripples spread out.", 3.0, 4.0, 3.0, 1.0))

    @JvmField
    val refraction: SliderSetting =
        setting(SliderSetting("ripple.refraction", "Refraction", "How much the ground warps under the crests.", 0.0, 2.0, 1.0, 0.05).unit("x"))

    private val rng = Rng()

    override fun start(fx: LandingFx) {
        if (fx.lod) {
            return
        }
        rng.seed(fx.seed)
        val n = fx.count(8.0f)
        for (i in 0 until n) {
            val ang = rng.next().toDouble() * TWO_PI
            val out = rng.range(0.3f, 0.9f)
            fx.particles.spawn(
                6, fx.x() + cos(ang) * 0.1, fx.y() + 0.05, fx.z() + sin(ang) * 0.1,
                cos(ang).toFloat() * out, rng.range(2.4f, 4.0f), sin(ang).toFloat() * out,
                fx.seconds(rng.range(0.45f, 0.65f)), rng.range(0.06f, 0.09f),
            ).gravity(10.0f).color(color, rng.next()).alpha(fx.opacity).fade(0.02f, 0.6f).delay(fx.life * rng.range(0.0f, 0.2f)).ground(fx.y() + 0.03, 0, 0.3f)
        }
    }

    override fun render(fx: LandingFx, f: FxFrame) {
        val p = fx.progress()
        val n = ripples.getInt()
        val root = sqrt(fx.size.toDouble())
        val maxR = 2.4 * root
        for (k in 0 until n) {
            val q = (p - k.toFloat() * 0.12f) / 0.78f
            if (q <= 0.0f || q >= 1.0f) {
                continue
            }
            val r = 0.15 + maxR * (1.0 - (1.0 - q.toDouble()).pow(1.7))
            val amp = (1.0f - q).toDouble().pow(1.4).toFloat() * Easing.smoothstep(0.0f, 0.06f, q) * (1.0f - 0.15f * k.toFloat())
            val a = fx.alpha() * amp
            if (a <= 0.003f) {
                continue
            }
            if (!fx.lod) {
                warp(fx, f, r, 0.28 * root, a)
            }
            val shift = k.toFloat() * 0.2f
            RenderState.decal(true)
            RenderState.translucent(false)
            Ground.band(f, fx.ground, Textures.WAVE, fx.x(), fx.z(), max(0.0, r - 0.34 * root), r, 0.0, TWO_PI, SEGMENTS, color, 0, 0.45f * a, shift)
            RenderState.additive()
            Ground.band(f, fx.ground, Textures.WAVE, fx.x(), fx.z(), max(0.0, r - 0.34 * root), r, 0.0, TWO_PI, SEGMENTS, color, 0, 0.3f * a, shift)
            Neon.ring(f, fx.ground, fx.x(), fx.z(), r - 0.02, 0.05 * root, SEGMENTS, color, 0, 0.8f * a, shift)
            RenderState.decal(false)
        }
    }

    private fun warp(fx: LandingFx, f: FxFrame, r: Double, width: Double, a: Float) {
        val strength = refraction.getFloat()
        if (strength <= 0.01f) {
            return
        }
        Distortion.begin(f.frameId, 0.12f * strength, color.getColor(0.5f), 0.25f, min(1.0f, a * 1.2f), true)
        val rIn = max(0.0, r - width)
        val rOut = r + width * 0.3
        for (i in 0 until SEGMENTS) {
            val a0 = TWO_PI * i.toDouble() / SEGMENTS.toDouble()
            val a1 = TWO_PI * (i + 1).toDouble() / SEGMENTS.toDouble()
            vertex(fx, f, rIn, a0, -0.55)
            vertex(fx, f, rOut, a0, 0.7)
            vertex(fx, f, rOut, a1, 0.7)
            vertex(fx, f, rIn, a1, -0.55)
        }
        Distortion.end()
        RenderState.additive()
    }

    private companion object {
        private const val SEGMENTS = 72

        private fun vertex(fx: LandingFx, f: FxFrame, r: Double, ang: Double, tilt: Double) {
            val c = cos(ang)
            val s = sin(ang)
            val x = fx.x() + c * r
            val z = fx.z() + s * r
            val y = Ground.y(fx.ground, x, z) + 0.004
            val nx = c * tilt
            val ny = 1.0
            val nz = s * tilt
            val l = sqrt(nx * nx + ny * ny + nz * nz)
            Distortion.vertex(f.rx(x), f.ry(y), f.rz(z), nx / l, ny / l, nz / l)
        }
    }
}
