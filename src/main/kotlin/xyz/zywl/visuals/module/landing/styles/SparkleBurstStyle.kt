/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.landing.styles

import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt
import xyz.zywl.visuals.fx.FxFrame
import xyz.zywl.visuals.fx.Ground
import xyz.zywl.visuals.fx.Neon
import xyz.zywl.visuals.module.landing.LandingFx
import xyz.zywl.visuals.module.landing.LandingImpactModule
import xyz.zywl.visuals.module.landing.LandingStyle
import xyz.zywl.visuals.module.landing.LandingStyleBase
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.render.RenderState
import xyz.zywl.visuals.render.Textures
import xyz.zywl.visuals.render.Vfx
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.SliderSetting

class SparkleBurstStyle(module: LandingImpactModule) : LandingStyleBase(
    module,
    LandingStyle.SPARKLE_BURST,
    0.9f,
    2.2f,
    ColorSetting("sparkle.color", "Color", "Sparkles and flash (gradient: a mix per sparkle).", 0xFFFFE27A.toInt()),
) {
    @JvmField
    val sparkles: SliderSetting = setting(SliderSetting("sparkle.count", "Sparkles", "How many sparkles shoot out.", 4.0, 16.0, 8.0, 1.0))

    override fun render(fx: LandingFx, f: FxFrame) {
        val p = fx.progress()
        val a = fx.alpha()
        val size = fx.size.toDouble()
        val cy = fx.y() + 0.2
        val flash = 1.0f - Easing.smoothstep(0.0f, 0.35f, p)
        if (flash > 0.003f) {
            val c = color.getColor(0.5f)
            val x = f.rx(fx.x())
            val y = f.ry(cy)
            val z = f.rz(fx.z())
            RenderState.translucent(false)
            Vfx.sprite(Textures.SPARKLE, x, y, z, 0.9 * size * (1.1f - 0.3f * flash).toDouble(), 0.0f, alpha(c, 0.8f * flash * a))
            RenderState.additive()
            Vfx.sprite(Textures.GLOW, x, y, z, 1.4 * size, 0.0f, alpha(c, 0.5f * flash * a))
            Vfx.sprite(
                Textures.STREAK, x, y, z, 1.6 * size * (1.3f - 0.3f * flash).toDouble(), 0.09 * size,
                0.0f, 0.0f, 0.0f, 1.0f, 1.0f, alpha(Neon.tint(c), flash * a),
            )
            Vfx.sprite(Textures.SPARKLE, x, y, z, 0.55 * size * (1.1f - 0.3f * flash).toDouble(), 0.0f, alpha(-1, flash * a))
        }
        val n = max(1, Math.round(sparkles.getFloat() * fx.density))
        val travel = Easing.outCubic(Easing.clamp01(p / 0.75f))
        val fade = a * Easing.smoothstep(0.0f, 0.04f, p) * (1.0f - Easing.smoothstep(0.55f, 1.0f, p))
        if (fade <= 0.003f) {
            return
        }
        val reach = 1.9 * sqrt(size)
        RenderState.decal(true)
        var offset = 0
        for (i in 0 until n) {
            val ang = angle(fx, i, n)
            val d = distance(fx, i, reach, travel)
            val c = color.getColor(fx.rand(i + 60))
            val count = Ground.linePoints(
                f, fx.ground, offset,
                fx.x() + cos(ang) * d * 0.3, fx.z() + sin(ang) * d * 0.3,
                fx.x() + cos(ang) * d, fx.z() + sin(ang) * d,
                0.06 * sqrt(size), c and 0xFFFFFF, alpha(c, 0.55f * fade), 4,
            )
            Neon.addFlat(offset, count)
            offset += count
        }
        Neon.flush()
        RenderState.decal(false)
        for (pass in 0 until 3) {
            if (pass == 0) {
                RenderState.translucent(false)
            } else if (pass == 1) {
                RenderState.additive()
            }
            for (i in 0 until n) {
                val ang = angle(fx, i, n)
                val d = distance(fx, i, reach, travel)
                val x = fx.x() + cos(ang) * d
                val z = fx.z() + sin(ang) * d
                val y = Ground.y(fx.ground, x, z) + 0.2 + 0.14 * sin(Math.PI * travel.toDouble())
                val twinkle = 0.65f + 0.35f * sin(fx.age * 26.0f + i.toFloat() * 2.1f)
                val c = color.getColor(fx.rand(i + 60))
                val s = (0.55 * sqrt(size) * twinkle.toDouble()).toFloat()
                val spin = (fx.age.toDouble() * 1.5 + i.toDouble()).toFloat()
                when (pass) {
                    0 -> Vfx.sprite(Textures.SPARKLE, f.rx(x), f.ry(y), f.rz(z), s.toDouble(), spin, alpha(c, 0.9f * fade))
                    1 -> Vfx.sprite(Textures.GLOW, f.rx(x), f.ry(y), f.rz(z), (s * 2.0f).toDouble(), 0.0f, alpha(c, 0.35f * fade))
                    else -> Vfx.sprite(Textures.SPARKLE, f.rx(x), f.ry(y), f.rz(z), (s * 0.55f).toDouble(), spin, alpha(Neon.tint(c), fade * twinkle))
                }
            }
        }
    }

    private fun angle(fx: LandingFx, i: Int, n: Int): Double = TWO_PI * (i.toDouble() + 0.4 * fx.srand(i).toDouble()) / n.toDouble()

    private fun distance(fx: LandingFx, i: Int, reach: Double, travel: Float): Double =
        reach * (0.75 + 0.35 * fx.rand(i + 30).toDouble()) * travel.toDouble()
}
