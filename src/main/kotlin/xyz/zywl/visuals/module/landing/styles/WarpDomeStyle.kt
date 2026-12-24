/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.landing.styles

import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt
import xyz.zywl.visuals.fx.FxFrame
import xyz.zywl.visuals.fx.Neon
import xyz.zywl.visuals.fx.Rng
import xyz.zywl.visuals.fx.WarpShell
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

class WarpDomeStyle(module: LandingImpactModule) : LandingStyleBase(
    module,
    LandingStyle.WARP_DOME,
    0.7f,
    1.6f,
    ColorSetting("warpdome.color", "Color", "Tint and rim of the dome.", 0xFF5CE1FF.toInt()),
) {
    @JvmField
    val wobble: SliderSetting = setting(SliderSetting("warpdome.wobble", "Wobble", "How much it squashes and stretches.", 0.0, 2.0, 1.0, 0.05).unit("x"))

    @JvmField
    val refraction: SliderSetting =
        setting(SliderSetting("warpdome.refraction", "Refraction", "How strongly it bends what is behind it.", 0.0, 2.0, 1.0, 0.05).unit("x"))

    private val rng = Rng()

    override fun start(fx: LandingFx) {
        if (fx.lod) {
            return
        }
        rng.seed(fx.seed)
        val r = radius(fx)
        val n = fx.count(18.0f)
        val delay = fx.life * POP
        for (i in 0 until n) {
            val ang = TWO_PI * (i.toDouble() + rng.next().toDouble() * 0.7) / n.toDouble()
            val cx = cos(ang)
            val cz = sin(ang)
            val out = rng.range(1.6f, 3.2f)
            val y0 = fx.y() + 0.1 + rng.next().toDouble() * r * 0.5
            fx.particles.spawn(
                6, fx.x() + cx * r * 0.95, y0, fx.z() + cz * r * 0.95,
                cx.toFloat() * out, rng.range(0.6f, 2.0f), cz.toFloat() * out,
                fx.seconds(rng.range(0.4f, 0.6f)), rng.range(0.07f, 0.11f) * sqrt(fx.size),
            ).end(0.03f).gravity(8.0f).drag(1.2f).color(color, rng.next()).alpha(fx.opacity).fade(0.01f, 0.55f).delay(delay).ground(fx.y() + 0.03, 0, 0.3f)
        }
    }

    override fun render(fx: LandingFx, f: FxFrame) {
        val p = fx.progress()
        val a = fx.alpha()
        val r = radius(fx)
        val t = fx.styleTime().toDouble()
        if (p < 0.84f) {
            val inflate = max(0.0f, Easing.outBack(Easing.clamp01(p / 0.3f), 2.4f)).toDouble()
            val jelly = 0.2 * wobble.get() * sin(t * 30.0) * exp(-t * 5.0) * Easing.smoothstep(0.12f, 0.32f, p).toDouble()
            val popT = Easing.clamp01((p - POP) / 0.06f)
            val swell = 1.0 + 0.1 * popT.toDouble()
            val shellA = a * (1.0f - popT)
            WarpShell.draw(
                f, fx.x(), fx.y() + 0.01, fx.z(), r * inflate * swell,
                0.0, 1.0, 0.0, 1.0 + jelly, 1.0 - jelly * 0.5,
                0.0, 1.0, 0.0, 0.0, 1.0,
                true, refraction.getFloat(), color.getColor(0.5f), 1.1f, shellA, !fx.lod,
            )
            RenderState.decal(true)
            Neon.ring(f, fx.ground, fx.x(), fx.z(), r * inflate * swell, 0.06 * sqrt(fx.size.toDouble()), 64, color, 0, 0.7f * shellA, 0.0f)
            RenderState.decal(false)
        }
        val flash = Easing.smoothstep(0.76f, 0.79999995f, p) * (1.0f - Easing.smoothstep(0.79999995f, 1.0f, p))
        if (flash > 0.003f) {
            val y = fx.y() + r * 0.45
            Vfx.sprite(Textures.GLOW, f.rx(fx.x()), f.ry(y), f.rz(fx.z()), r * 3.0, 0.0f, alpha(color.getColor(0.5f), 0.4f * flash * a))
            Vfx.sprite(Textures.FLARE, f.rx(fx.x()), f.ry(y), f.rz(fx.z()), r * 1.6, 0.4f, alpha(Neon.tint(color.getColor(0.5f)), 0.55f * flash * a))
        }
    }

    private companion object {
        private const val POP = 0.78f

        private fun radius(fx: LandingFx): Double = 1.05 * fx.size.toDouble()
    }
}
