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
import xyz.zywl.visuals.fx.Rng
import xyz.zywl.visuals.module.landing.LandingFx
import xyz.zywl.visuals.module.landing.LandingImpactModule
import xyz.zywl.visuals.module.landing.LandingStyle
import xyz.zywl.visuals.module.landing.LandingStyleBase
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.render.RenderState
import xyz.zywl.visuals.render.Textures
import xyz.zywl.visuals.setting.BooleanSetting
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.SliderSetting

class DustRingStyle(module: LandingImpactModule) : LandingStyleBase(
    module,
    LandingStyle.DUST_RING,
    1.0f,
    2.2f,
    ColorSetting("dust.color", "Color", "Dust color (gradient: a random mix per puff).", 0xFFD9C7A8.toInt()),
) {
    @JvmField
    val blockColor: BooleanSetting =
        setting(BooleanSetting("dust.blockColor", "Use Block Color", "Tints the dust with the color of the block you landed on.", false))

    @JvmField
    val puffs: SliderSetting = setting(SliderSetting("dust.puffs", "Puffs", "How many puffs roll out.", 8.0, 28.0, 16.0, 1.0))

    private val rng = Rng()

    private fun puffColor(fx: LandingFx, t: Float): Int =
        if (blockColor.get()) ColorUtil.lerp(fx.land.blockColor, -1, 0.28f) else color.getColor(t)

    override fun start(fx: LandingFx) {
        rng.seed(fx.seed)
        val n = fx.count(puffs.getFloat() * (if (fx.lod) 0.5f else 1.0f))
        val spread = sqrt(fx.size)
        for (i in 0 until n) {
            val ang = TWO_PI * (i.toDouble() + rng.next().toDouble() * 0.8) / n.toDouble()
            val cx = cos(ang)
            val cz = sin(ang)
            val out = rng.range(1.7f, 2.8f) * spread
            val s = rng.range(0.4f, 0.55f) * spread
            val x = fx.x() + cx * 0.3
            val z = fx.z() + cz * 0.3
            fx.particles.spawn(
                8, x, fx.y() + 0.14 + rng.next().toDouble() * 0.12, z,
                cx.toFloat() * out, rng.range(0.15f, 0.45f), cz.toFloat() * out,
                fx.seconds(rng.range(0.75f, 1.0f)), s,
            ).end(s * 2.5f).drag(2.8f).gravity(-0.25f).spin(rng.next() * 6.0f, rng.signed() * 0.8f).alpha(0.68f * fx.opacity).fade(0.05f, 0.35f)
            if (blockColor.get()) {
                fx.particles.color(puffColor(fx, 0.0f))
            } else {
                fx.particles.color(color, rng.next())
            }
        }
    }

    override fun render(fx: LandingFx, f: FxFrame) {
        val p = fx.progress()
        val a = fx.alpha() * 0.22f * (1.0f - Easing.smoothstep(0.3f, 0.9f, p))
        if (a <= 0.003f) {
            return
        }
        val r = 0.4 + 1.5 * sqrt(fx.size.toDouble()) * Easing.outCubic(Easing.clamp01(p / 0.7f)).toDouble()
        RenderState.translucent(false)
        RenderState.decal(true)
        Ground.band(f, fx.ground, Textures.WAVE, fx.x(), fx.z(), max(0.0, r - 0.5), r, 0.0, TWO_PI, 64, null, puffColor(fx, 0.5f), a, 0.0f)
        RenderState.decal(false)
        RenderState.additive()
    }
}
