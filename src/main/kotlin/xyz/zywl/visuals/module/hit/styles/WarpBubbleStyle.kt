/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.hit.styles

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt
import xyz.zywl.visuals.fx.FxFrame
import xyz.zywl.visuals.fx.Rng
import xyz.zywl.visuals.fx.WarpShell
import xyz.zywl.visuals.module.hit.HitEffectModule
import xyz.zywl.visuals.module.hit.HitFx
import xyz.zywl.visuals.module.hit.HitStyle
import xyz.zywl.visuals.module.hit.HitStyleBase
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.render.Textures
import xyz.zywl.visuals.render.Vfx
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.SliderSetting

class WarpBubbleStyle(module: HitEffectModule) : HitStyleBase(
    module,
    HitStyle.WARP_BUBBLE,
    0.6f,
    ColorSetting("warpbubble.color", "Color", "Tint and rim of the bubble.", 0xFF5CE1FF.toInt()),
) {
    @JvmField
    val wobble: SliderSetting = setting(SliderSetting("warpbubble.wobble", "Wobble", "How much it squashes and stretches.", 0.0, 2.0, 1.0, 0.05).unit("x"))

    @JvmField
    val refraction: SliderSetting =
        setting(SliderSetting("warpbubble.refraction", "Refraction", "How strongly it bends what is behind it.", 0.0, 2.0, 1.0, 0.05).unit("x"))

    private val rng = Rng()

    override fun start(fx: HitFx) {
        if (fx.lod) {
            return
        }
        val b = fx.basis
        rng.seed(fx.seed)
        val r = radius(fx)
        val delay = fx.life * POP
        val n = fx.count(14.0f, true)
        for (i in 0 until n) {
            val phi = TWO_PI * (i + rng.next() * 0.6) / n
            val ox = b.rx * cos(phi) + b.ux * sin(phi)
            val oy = b.ry * cos(phi) + b.uy * sin(phi)
            val oz = b.rz * cos(phi) + b.uz * sin(phi)
            val x = centerX(fx) + ox * r
            val y = centerY(fx) + oy * r
            val z = centerZ(fx) + oz * r
            val out = rng.range(1.2f, 2.4f)
            val away = rng.range(1.2f, 2.6f)
            fx.particles.spawn(
                6, x, y, z,
                (ox * out + b.fx * away).toFloat(), (oy * out + b.fy * away).toFloat() + 0.8f, (oz * out + b.fz * away).toFloat(),
                fx.seconds(rng.range(0.35f, 0.55f)), rng.range(0.07f, 0.11f) * fx.size,
            ).end(0.03f * fx.size).gravity(7.0f).drag(1.5f).color(color, rng.next()).alpha(fx.opacity).fade(0.01f, 0.5f).delay(delay)
                .follow(fx.anchor, 0.5f).ground(fx.hit.groundY, 0, 0.3f)
        }
        for (i in 0 until n / 2) {
            val phi = rng.next() * PI * 2.0
            val lift = rng.signed() * 0.5
            val ox = b.rx * cos(phi) + b.ux * sin(phi)
            val oy = b.ry * cos(phi) + b.uy * sin(phi) + lift
            val oz = b.rz * cos(phi) + b.uz * sin(phi)
            fx.particles.spawn(
                5, centerX(fx) + ox * r * 0.8, centerY(fx) + oy * r * 0.8, centerZ(fx) + oz * r * 0.8,
                ox.toFloat() * 1.2f + b.fx.toFloat(), oy.toFloat() * 1.2f + 0.3f, oz.toFloat() * 1.2f + b.fz.toFloat(),
                fx.seconds(rng.range(0.25f, 0.4f)), rng.range(0.12f, 0.2f) * fx.size,
            ).end(0.02f).drag(3.0f).spin(rng.next() * 3.0f, rng.signed() * 4.0f).color(color, rng.next()).alpha(fx.opacity).delay(delay).follow(fx.anchor, 0.5f)
        }
    }

    override fun render(fx: HitFx, f: FxFrame) {
        val p = fx.progress()
        val a = fx.alpha()
        val b = fx.basis
        val cx = centerX(fx)
        val cy = centerY(fx)
        val cz = centerZ(fx)
        val r = radius(fx)
        val t = fx.styleTime().toDouble()
        if (p < POP + 0.06f) {
            val inflate = max(0.0f, Easing.outBack(Easing.clamp01(p / 0.28f), 2.6f))
            val w = wobble.getFloat()
            val jelly = 0.2 * w * sin(t * 34.0) * exp(-t * 5.5) * Easing.smoothstep(0.1f, 0.3f, p)
            val along = 1.0 + jelly
            val across = 1.0 - jelly * 0.5
            val popT = Easing.clamp01((p - POP) / 0.06f)
            val swell = 1.0 + 0.12 * popT
            val shellA = a * (1.0f - popT)
            val dent = 0.32 * exp(-t * 16.0) * Easing.smoothstep(0.0f, 0.05f, p)
            WarpShell.draw(
                f, cx, cy, cz, r * inflate * swell, b.fx, b.fy, b.fz, along, across, -b.fx, -b.fy, -b.fz, dent, 7.0, false,
                refraction.getFloat(), color.getColor(0.5f), 1.1f, shellA, !fx.lod,
            )
            if (inflate > 0.2f && shellA > 0.01f) {
                val cam = Vfx.camera()
                val vx = cam.posX - f.rx(cx)
                val vy = cam.posY - f.ry(cy)
                val vz = cam.posZ - f.rz(cz)
                val vl = sqrt(vx * vx + vy * vy + vz * vz)
                if (vl > 1.0E-6) {
                    val k = r * inflate * 0.62 / vl
                    val hx = f.rx(cx) + vx * k - cam.rightX * r * 0.3 + cam.upX * r * 0.35
                    val hy = f.ry(cy) + vy * k - cam.rightY * r * 0.3 + cam.upY * r * 0.35
                    val hz = f.rz(cz) + vz * k - cam.rightZ * r * 0.3 + cam.upZ * r * 0.35
                    Vfx.sprite(Textures.GLOW, hx, hy, hz, r * 0.35, 0.0f, alpha(WHITE, 0.35f * shellA))
                    Vfx.sprite(Textures.SPARK, hx, hy, hz, r * 0.12, 0.0f, alpha(WHITE, 0.6f * shellA))
                }
            }
        }
        val flash = Easing.smoothstep(POP - 0.02f, POP + 0.02f, p) * (1.0f - Easing.smoothstep(POP + 0.02f, 1.0f, p))
        if (flash > 0.003f) {
            Vfx.sprite(Textures.GLOW, f.rx(cx), f.ry(cy), f.rz(cz), r * 3.2, 0.0f, alpha(color.getColor(0.5f), 0.45f * flash * a))
            Vfx.sprite(Textures.FLARE, f.rx(cx), f.ry(cy), f.rz(cz), r * 1.6, 0.4f, core(color.getColor(0.5f), 0.6f * flash * a))
        }
    }

    private companion object {
        private const val POP = 0.8f
        private const val WHITE = 0xFFFFFFFF.toInt()

        private fun radius(fx: HitFx): Double = 0.62 * fx.size * (if (fx.crit) 1.2 else 1.0)

        private fun centerX(fx: HitFx): Double = fx.cx() + (fx.ix() - fx.cx()) * 0.25

        private fun centerY(fx: HitFx): Double {
            val torso = fx.anchor.feetY() + fx.hit.height * 0.6
            return torso + (fx.iy() - torso) * 0.25
        }

        private fun centerZ(fx: HitFx): Double = fx.cz() + (fx.iz() - fx.cz()) * 0.25
    }
}
