/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.landing.styles

import kotlin.math.cos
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
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.render.RenderState
import xyz.zywl.visuals.render.Textures
import xyz.zywl.visuals.render.Vfx
import xyz.zywl.visuals.setting.BooleanSetting
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.SliderSetting

class LightPillarStyle(module: LandingImpactModule) : LandingStyleBase(
    module,
    LandingStyle.LIGHT_PILLAR,
    0.8f,
    1.2f,
    ColorSetting("pillar.color", "Color", "Beam glow (gradient: bottom to top).", 0xFF7FD4FF.toInt()),
) {
    @JvmField
    val height: SliderSetting = setting(SliderSetting("pillar.height", "Height", "How tall the beam is.", 3.0, 6.0, 4.5, 0.1).unit(" blocks"))

    @JvmField
    val width: SliderSetting = setting(SliderSetting("pillar.width", "Width", "How wide the beam is.", 0.5, 2.0, 1.0, 0.05).unit("x"))

    @JvmField
    val sparks: BooleanSetting = setting(BooleanSetting("pillar.sparks", "Sparks", "Sparks rising along the beam.", true))

    private val rng = Rng()

    override fun start(fx: LandingFx) {
        if (!sparks.get() || fx.lod) {
            return
        }
        rng.seed(fx.seed)
        val n = fx.count(12.0f)
        for (i in 0 until n) {
            val ang = rng.next().toDouble() * TWO_PI
            val rad = (rng.range(0.05f, 0.3f) * fx.size).toDouble()
            fx.particles.spawn(
                1, fx.x() + cos(ang) * rad, fx.y() + rng.range(0.1f, 1.2f).toDouble(), fx.z() + sin(ang) * rad,
                0.0f, rng.range(2.2f, 5.0f), 0.0f,
                fx.seconds(rng.range(0.3f, 0.5f)), rng.range(0.04f, 0.07f),
            ).drag(1.2f).color(color, rng.next()).alpha(fx.opacity).hot(0.5f).delay(fx.life * rng.range(0.02f, 0.5f))
        }
    }

    override fun render(fx: LandingFx, f: FxFrame) {
        val p = fx.progress()
        val a = fx.alpha() * (1.0f - Easing.smoothstep(0.8f, 1.0f, p))
        if (a <= 0.003f) {
            return
        }
        val root = sqrt(fx.size.toDouble())
        val h = height.get() * root * Easing.outCubic(Easing.clamp01(p / 0.14f)).toDouble()
        val thin = 1.0f - 0.92f * Easing.smoothstep(0.5f, 0.95f, p)
        val w = 0.55 * width.get() * root * thin.toDouble() * Easing.smoothstep(0.0f, 0.06f, p).toDouble()
        val x = fx.x()
        val y = fx.y()
        val z = fx.z()
        RenderState.decal(true)
        val base = a * (1.0f - Easing.smoothstep(0.35f, 0.9f, p))
        RenderState.translucent(false)
        Ground.disc(f, fx.ground, Textures.GLOW, x, z, 0.9 * fx.size.toDouble(), 0.0, alpha(color.getColor(0.0f), 0.35f * base), 3, 20)
        RenderState.additive()
        Ground.disc(f, fx.ground, Textures.GLOW, x, z, 1.1 * fx.size.toDouble(), 0.0, alpha(color.getColor(0.0f), 0.4f * base), 3, 20)
        val ringR = (0.35 + 0.5 * Easing.outCubic(Easing.clamp01(p / 0.4f)).toDouble()) * fx.size.toDouble()
        Neon.ring(f, fx.ground, x, z, ringR, 0.07 * fx.size.toDouble(), 64, color, 0, base, 0.0f)
        RenderState.decal(false)
        if (h <= 0.02 || w <= 0.002) {
            return
        }
        for (i in 0 until POINTS) {
            val s = i.toFloat() / (POINTS - 1).toFloat()
            val py = y + h * s.toDouble()
            Vfx.X[i] = f.rx(x)
            Vfx.Y[i] = f.ry(py)
            Vfx.Z[i] = f.rz(z)
            val taper = 1.0f - 0.75f * s.toDouble().pow(1.4).toFloat()
            val near = f.nearCameraFade(x, py, z, 0.45f, 1.3f)
            val top = 1.0f - Easing.smoothstep(0.75f, 1.0f, s)
            Vfx.W[i] = (w * 1.1 * taper.toDouble()).toFloat()
            Vfx.C[i] = alpha(color.getColor(s), a * top * near)
        }
        Neon.add(0, POINTS, false)
        Neon.flush(1.2f, 0.8f, 1.0f)
    }

    private companion object {
        private const val POINTS = 14
    }
}
