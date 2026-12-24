/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.hit.styles

import kotlin.math.PI
import kotlin.math.cos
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

class BlockBurstStyle(module: HitEffectModule) : HitStyleBase(
    module,
    HitStyle.BLOCK_BURST,
    0.7f,
    ColorSetting("blockburst.color", "Color", "Cube color (gradient: a random mix per cube).", 0xFF52FF7A.toInt()),
) {
    @JvmField
    val count: SliderSetting = setting(SliderSetting("blockburst.count", "Cubes", "How many cubes burst out.", 8.0, 32.0, 16.0, 1.0))

    @JvmField
    val cubeSize: SliderSetting = setting(SliderSetting("blockburst.cubeSize", "Cube Size", "Size of the cubes.", 0.5, 2.0, 1.0, 0.05).unit("x"))

    @JvmField
    val bounce: BooleanSetting = setting(BooleanSetting("blockburst.bounce", "Bounce", "Cubes bounce once on the ground.", true))

    private val rng = Rng()

    override fun start(fx: HitFx) {
        val b = fx.basis
        rng.seed(fx.seed)
        val n = fx.count(count.getFloat() * (if (fx.lod) 0.5f else 1.0f), true)
        val big = if (fx.crit) 1.35f else 1.0f
        for (i in 0 until n) {
            val theta = Math.toRadians(rng.range(18.0f, 70.0f).toDouble())
            val cosT = cos(theta)
            val sinT = sin(theta)
            val phi = rng.next() * PI * 2.0
            val dx = b.fx * cosT + (b.rx * cos(phi) + b.ux * sin(phi)) * sinT
            val dy = b.fy * cosT + (b.ry * cos(phi) + b.uy * sin(phi)) * sinT
            val dz = b.fz * cosT + (b.rz * cos(phi) + b.uz * sin(phi)) * sinT
            val speed = rng.range(3.0f, 6.0f) * sqrt(fx.size) * (if (fx.crit) 1.2f else 1.0f)
            val s = rng.range(0.11f, 0.17f) * fx.size * cubeSize.getFloat() * big
            val ox = fx.ix() - b.fx * 0.12
            val oy = fx.iy() - b.fy * 0.12
            val oz = fx.iz() - b.fz * 0.12
            fx.particles.spawn(
                10, ox, oy, oz, dx.toFloat() * speed, dy.toFloat() * speed + 1.2f, dz.toFloat() * speed, fx.seconds(rng.range(0.55f, 0.75f)), s,
            ).end(s * 0.25f).gravity(8.5f).drag(2.3f).axis(rng.signed(), rng.signed(), rng.signed())
                .spin(rng.next() * 6.0f, rng.range(5.0f, 11.0f) * (if (rng.next() < 0.5f) -1.0f else 1.0f))
                .color(color, rng.next()).alpha(fx.opacity).fade(0.02f, 0.55f).follow(fx.anchor, 0.5f)
                .ground(fx.hit.groundY, if (bounce.get()) 1 else 0, 0.45f)
        }
        if (!fx.lod) {
            for (i in 0 until n / 2) {
                val phi = rng.next() * PI * 2.0
                val spread = rng.next() * 0.9
                val dx = b.fx + (b.rx * cos(phi) + b.ux * sin(phi)) * spread
                val dy = b.fy + (b.ry * cos(phi) + b.uy * sin(phi)) * spread
                val dz = b.fz + (b.rz * cos(phi) + b.uz * sin(phi)) * spread
                val speed = rng.range(2.0f, 5.0f)
                fx.particles.spawn(
                    1, fx.ix(), fx.iy(), fx.iz(), dx.toFloat() * speed, dy.toFloat() * speed, dz.toFloat() * speed,
                    fx.seconds(rng.range(0.25f, 0.45f)), rng.range(0.03f, 0.05f) * fx.size,
                ).gravity(4.0f).drag(3.0f).color(color, rng.next()).alpha(fx.opacity).follow(fx.anchor, 0.5f)
            }
        }
    }

    override fun render(fx: HitFx, f: FxFrame) {
        val p = fx.progress()
        val flash = 1.0f - Easing.smoothstep(0.0f, 0.22f, p)
        if (flash <= 0.003f) {
            return
        }
        val a = fx.alpha() * flash
        val x = f.rx(fx.ix() - fx.basis.fx * 0.1)
        val y = f.ry(fx.iy() - fx.basis.fy * 0.1)
        val z = f.rz(fx.iz() - fx.basis.fz * 0.1)
        val c = color.getColor(0.5f)
        val grow = 1.0f + 0.5f * (1.0f - flash)
        RenderState.translucent(false)
        Vfx.sprite(Textures.SPARK, x, y, z, 0.5 * fx.size * grow, 0.0f, alpha(c, 0.8f * a))
        RenderState.additive()
        Vfx.sprite(Textures.GLOW, x, y, z, 1.1 * fx.size * (if (fx.crit) 1.4f else 1.0f), 0.0f, alpha(c, 0.45f * a))
        Vfx.sprite(Textures.SPARK, x, y, z, 0.3 * fx.size * grow, 0.0f, alpha(Neon.tint(c), a))
    }
}
