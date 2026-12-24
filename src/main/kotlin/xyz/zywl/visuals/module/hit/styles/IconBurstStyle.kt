/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.hit.styles

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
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
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.Displayable
import xyz.zywl.visuals.setting.ModeSetting
import xyz.zywl.visuals.setting.SliderSetting

class IconBurstStyle(module: HitEffectModule) : HitStyleBase(
    module,
    HitStyle.ICON_BURST,
    0.8f,
    ColorSetting("icons.color", "Color", "Icon color (gradient: a random mix per icon).", 0xFFFF4F9A.toInt()),
) {
    @JvmField
    val icon: ModeSetting<Icon> = setting(ModeSetting("icons.icon", "Icon", "Which icons burst out.", Icon::class.java, Icon.BROKEN_HEARTS))

    @JvmField
    val count: SliderSetting = setting(SliderSetting("icons.count", "Icons", "How many icons pop out.", 4.0, 14.0, 7.0, 1.0))

    private val rng = Rng()

    private fun texture(kind: Icon, r: Float): Int = when (kind) {
        Icon.HEARTS -> Textures.HEART
        Icon.BROKEN_HEARTS -> Textures.BROKEN_HEART
        Icon.STARS -> Textures.STAR
        Icon.SPARKLES -> Textures.SPARKLE
        Icon.SKULLS -> Textures.SKULL
        Icon.PETALS -> Textures.PETAL
        Icon.MIXED -> {
            val all = intArrayOf(Textures.HEART, Textures.BROKEN_HEART, Textures.STAR, Textures.SPARKLE, Textures.SKULL, Textures.PETAL)
            all[min(all.size - 1, (r * all.size).toInt())]
        }
    }

    override fun start(fx: HitFx) {
        val b = fx.basis
        rng.seed(fx.seed)
        val n = fx.count(count.getFloat() * (if (fx.lod) 0.5f else 1.0f), true)
        for (i in 0 until n) {
            val theta = Math.toRadians(rng.range(25.0f, 62.0f).toDouble())
            val cosT = cos(theta)
            val sinT = sin(theta)
            val phi = rng.next() * PI * 2.0
            val dx = b.fx * cosT + (b.rx * cos(phi) + b.ux * sin(phi)) * sinT
            val dy = b.fy * cosT + (b.ry * cos(phi) + b.uy * sin(phi)) * sinT
            val dz = b.fz * cosT + (b.rz * cos(phi) + b.uz * sin(phi)) * sinT
            val speed = rng.range(1.6f, 2.8f) * sqrt(fx.size)
            val s = rng.range(0.3f, 0.42f) * fx.size * (if (fx.crit) 1.3f else 1.0f)
            val ox = fx.ix() - b.fx * 0.15
            val oy = fx.iy() - b.fy * 0.15
            val oz = fx.iz() - b.fz * 0.15
            fx.particles.spawn(
                4, ox, oy, oz, dx.toFloat() * speed, dy.toFloat() * speed + 1.3f, dz.toFloat() * speed, fx.seconds(rng.range(0.7f, 0.85f)), s,
            ).end(s * 0.8f).gravity(-0.35f).drag(2.4f).spin(rng.signed() * 0.4f, rng.signed() * 1.3f).texture(texture(icon.get(), rng.next()))
                .flags(1).fade(0.0f, 0.6f).color(color, rng.next()).alpha(fx.opacity).follow(fx.anchor, 0.5f)
        }
    }

    override fun render(fx: HitFx, f: FxFrame) {
        val p = fx.progress()
        val flash = 1.0f - Easing.smoothstep(0.0f, 0.18f, p)
        if (flash <= 0.003f) {
            return
        }
        val a = fx.alpha() * flash
        val x = f.rx(fx.ix() - fx.basis.fx * 0.15)
        val y = f.ry(fx.iy() - fx.basis.fy * 0.15)
        val z = f.rz(fx.iz() - fx.basis.fz * 0.15)
        val c = color.getColor(0.5f)
        val grow = 1.3f - 0.3f * flash
        RenderState.translucent(false)
        Vfx.sprite(Textures.SPARKLE, x, y, z, 0.6 * fx.size * grow, 0.0f, alpha(c, 0.8f * a))
        RenderState.additive()
        Vfx.sprite(Textures.GLOW, x, y, z, 0.9 * fx.size, 0.0f, alpha(c, 0.4f * a))
        Vfx.sprite(Textures.SPARKLE, x, y, z, 0.35 * fx.size * grow, 0.0f, alpha(Neon.tint(c), a))
    }

    enum class Icon(private val label: String, private val details: String) : Displayable {
        HEARTS("Hearts", "Hearts"),
        BROKEN_HEARTS("Broken Hearts", "Hearts split in two"),
        STARS("Stars", "Five-point stars"),
        SPARKLES("Sparkles", "Four-point sparkles"),
        SKULLS("Skulls", "Skulls"),
        PETALS("Petals", "Blossom petals"),
        MIXED("Mixed", "A bit of everything"),
        ;

        override fun displayName(): String = label

        override fun description(): String = details
    }
}
