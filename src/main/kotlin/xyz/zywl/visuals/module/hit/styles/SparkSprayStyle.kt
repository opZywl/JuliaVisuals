/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.hit.styles

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import xyz.zywl.visuals.fx.FxFrame
import xyz.zywl.visuals.fx.Neon
import xyz.zywl.visuals.fx.Rng
import xyz.zywl.visuals.module.hit.HitEffectModule
import xyz.zywl.visuals.module.hit.HitFx
import xyz.zywl.visuals.module.hit.HitStyle
import xyz.zywl.visuals.module.hit.HitStyleBase
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.render.RenderState
import xyz.zywl.visuals.render.Textures
import xyz.zywl.visuals.render.Vfx
import xyz.zywl.visuals.setting.BooleanSetting
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.SliderSetting

class SparkSprayStyle(module: HitEffectModule) : HitStyleBase(
    module,
    HitStyle.SPARK_SPRAY,
    0.5f,
    ColorSetting("sparks.color", "Color", "Spark color (gradient: a random mix per spark).", 0xFFFFB13B.toInt()),
) {
    @JvmField
    val count: SliderSetting = setting(SliderSetting("sparks.count", "Sparks", "How many sparks fly.", 10.0, 60.0, 30.0, 1.0))

    @JvmField
    val bounce: BooleanSetting = setting(BooleanSetting("sparks.bounce", "Bounce", "Sparks bounce once off the ground.", true))

    private val rng = Rng()

    override fun start(fx: HitFx) {
        val b = fx.basis
        rng.seed(fx.seed)
        val n = fx.count(count.getFloat() * (if (fx.lod) 0.4f else 1.0f), true)
        val hot = if (fx.crit) 1.0f else 0.3f
        for (i in 0 until n) {
            val theta = Math.toRadians(50.0) * sqrt(0.15 + 0.85 * rng.next())
            val cosT = cos(theta)
            val sinT = sin(theta)
            val phi = rng.next() * PI * 2.0
            val dx = b.fx * cosT + (b.rx * cos(phi) + b.ux * sin(phi)) * sinT
            val dy = b.fy * cosT + (b.ry * cos(phi) + b.uy * sin(phi)) * sinT
            val dz = b.fz * cosT + (b.rz * cos(phi) + b.uz * sin(phi)) * sinT
            val speed = rng.range(4.5f, 10.5f) * sqrt(fx.size)
            fx.particles.spawn(
                2, fx.ix(), fx.iy(), fx.iz(),
                dx.toFloat() * speed, dy.toFloat() * speed + 1.0f, dz.toFloat() * speed,
                fx.seconds(rng.range(0.3f, 0.5f)), rng.range(0.016f, 0.028f) * fx.size,
            ).gravity(15.0f).drag(1.4f).color(color, rng.next()).hot(hot).alpha(fx.opacity).fade(0.0f, 0.6f).follow(fx.anchor, 0.5f)
                .ground(fx.hit.groundY, if (bounce.get()) 1 else 0, 0.35f)
        }
    }

    override fun render(fx: HitFx, f: FxFrame) {
        val p = fx.progress()
        val flash = (1.0f - Easing.smoothstep(0.0f, 0.4f, p)).pow(2)
        if (flash <= 0.003f) {
            return
        }
        val a = fx.alpha() * flash
        val x = f.rx(fx.ix() - fx.basis.fx * 0.1)
        val y = f.ry(fx.iy() - fx.basis.fy * 0.1)
        val z = f.rz(fx.iz() - fx.basis.fz * 0.1)
        val c = color.getColor(0.5f)
        val s = fx.size * (if (fx.crit) 1.45f else 1.0f)
        RenderState.translucent(false)
        Vfx.sprite(Textures.FLARE, x, y, z, 0.8 * s, 0.15f + p * 0.8f, alpha(c, 0.8f * a))
        RenderState.additive()
        Vfx.sprite(Textures.GLOW, x, y, z, 0.9 * s, 0.0f, alpha(c, 0.45f * a))
        Vfx.sprite(Textures.FLARE, x, y, z, 0.55 * s, 0.15f + p * 0.8f, alpha(Neon.tint(c), a))
        if (fx.crit) {
            Vfx.sprite(Textures.SPARK, x, y, z, 0.3 * s, 0.0f, alpha(WHITE, a))
        }
    }

    private companion object {
        private const val WHITE = 0xFFFFFFFF.toInt()
    }
}
