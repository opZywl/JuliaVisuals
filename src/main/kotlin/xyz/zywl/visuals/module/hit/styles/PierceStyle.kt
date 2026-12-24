/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.hit.styles

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import xyz.zywl.visuals.fx.DepthPull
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
import xyz.zywl.visuals.setting.SliderSetting

class PierceStyle(module: HitEffectModule) : HitStyleBase(
    module,
    HitStyle.PIERCE,
    0.3f,
    ColorSetting("pierce.color", "Color", "Lance glow (gradient: tip to tail).", 0xFFFFE066.toInt()),
) {
    @JvmField
    val reach: SliderSetting = setting(SliderSetting("pierce.reach", "Reach", "How far past the target the lance goes.", 0.5, 3.0, 1.5, 0.1).unit(" blocks"))

    @JvmField
    val width: SliderSetting = setting(SliderSetting("pierce.width", "Width", "How thick the lance is.", 0.5, 2.0, 1.0, 0.05).unit("x"))

    private val rng = Rng()

    override fun start(fx: HitFx) {
        if (fx.lod) {
            return
        }
        val b = fx.basis
        val exit = exitDistance(fx)
        val total = exit + reach.get() * fx.size
        val ratio = min(0.99, exit / total)
        val q = (1.0 - Math.cbrt(1.0 - ratio)).toFloat()
        val delay = fx.life * STAB * q
        rng.seed(fx.seed)
        val ex = fx.ix() + b.fx * exit
        val ey = fx.iy() + b.fy * exit
        val ez = fx.iz() + b.fz * exit
        val n = fx.count(9.0f, true)
        for (i in 0 until n) {
            val speed = rng.range(0.8f, 2.2f)
            fx.particles.spawn(
                3, ex, ey, ez,
                (b.fx * speed + rng.signed() * 0.9).toFloat(), (b.fy * speed + rng.signed() * 0.9).toFloat() + 0.3f, (b.fz * speed + rng.signed() * 0.9).toFloat(),
                fx.seconds(rng.range(0.25f, 0.4f)), rng.range(0.04f, 0.07f) * fx.size,
            ).end(0.01f).drag(3.5f).color(color, rng.next()).alpha(fx.opacity).delay(delay).follow(fx.anchor, 0.5f)
        }
    }

    override fun render(fx: HitFx, f: FxFrame) {
        val p = fx.progress()
        val a = fx.alpha() * (1.0f - Easing.smoothstep(0.4f, 1.0f, p))
        if (a <= 0.003f) {
            return
        }
        val b = fx.basis
        val exit = exitDistance(fx)
        val total = exit + reach.get() * fx.size
        val stab = Easing.outCubic(Easing.clamp01(p / STAB))
        val tipD = total * stab
        val tailD = -0.3 * fx.size + tipD * 0.25 * Easing.smoothstep(0.3f, 1.0f, p)
        val thin = 1.0f - 0.8f * Easing.smoothstep(0.25f, 1.0f, p)
        val w = 0.075 * fx.size * width.getFloat() * (if (fx.crit) 1.4 else 1.0) * thin
        val ix = fx.ix()
        val iy = fx.iy()
        val iz = fx.iz()
        val limit = DepthPull.distance(f, ix, iy, iz) - 0.12
        if (tipD > tailD + 0.02) {
            for (i in 0 until POINTS) {
                val s = i / (POINTS - 1.0f)
                val d = tailD + (tipD - tailD) * s
                Vfx.X[i] = f.rx(ix + b.fx * d)
                Vfx.Y[i] = f.ry(iy + b.fy * d)
                Vfx.Z[i] = f.rz(iz + b.fz * d)
                val profile = (s.toDouble().pow(0.45) * (1.0f - s).toDouble().pow(0.35) * 1.9).toFloat()
                Vfx.W[i] = (w * 1.6 * profile).toFloat()
                Vfx.C[i] = alpha(color.getColor(1.0f - s), a)
            }
            DepthPull.apply(0, POINTS, limit)
            Neon.add(0, POINTS, false)
            Neon.flush()
        }
        val entry = 1.0f - Easing.smoothstep(0.0f, 0.3f, p)
        if (entry > 0.003f) {
            val x = f.rx(ix - b.fx * 0.1)
            val y = f.ry(iy - b.fy * 0.1)
            val z = f.rz(iz - b.fz * 0.1)
            val c = color.getColor(1.0f)
            RenderState.translucent(false)
            Vfx.sprite(Textures.FLARE, x, y, z, 0.7 * fx.size, 0.8f, alpha(c, 0.75f * entry * a))
            RenderState.additive()
            Vfx.sprite(Textures.GLOW, x, y, z, 0.7 * fx.size, 0.0f, alpha(c, 0.45f * entry * a))
            Vfx.sprite(Textures.FLARE, x, y, z, 0.45 * fx.size, 0.8f, alpha(Neon.tint(c), entry * a))
        }
        if (tipD >= exit) {
            val since = Easing.clamp01(((tipD - exit) / max(0.01, total - exit)).toFloat())
            val flare = (1.0f - Easing.smoothstep(0.2f, 1.0f, p)) * Easing.smoothstep(0.0f, 0.15f, since + 0.1f)
            val ex = f.rx(ix + b.fx * exit)
            val ey = f.ry(iy + b.fy * exit)
            val ez = f.rz(iz + b.fz * exit)
            val k = DepthPull.factor(ex, ey, ez, limit)
            val cam = Vfx.camera()
            val px = cam.posX + (ex - cam.posX) * k
            val py = cam.posY + (ey - cam.posY) * k
            val pz = cam.posZ + (ez - cam.posZ) * k
            val c = color.getColor(0.4f)
            Vfx.sprite(Textures.GLOW, px, py, pz, 0.9 * fx.size * k, 0.0f, alpha(c, 0.5f * flare * a))
            Vfx.sprite(Textures.FLARE, px, py, pz, 0.8 * fx.size * k, 0.3f, alpha(Neon.tint(c), flare * a))
        }
    }

    private companion object {
        private const val POINTS = 16
        private const val STAB = 0.2f

        private fun exitDistance(fx: HitFx): Double {
            val b = fx.basis
            val half = fx.hit.width * 0.5 + 0.1
            val minX = fx.anchor.feetX() - half
            val maxX = fx.anchor.feetX() + half
            val minY = fx.anchor.feetY() - 0.1
            val maxY = fx.anchor.feetY() + fx.hit.height + 0.1
            val minZ = fx.anchor.feetZ() - half
            val maxZ = fx.anchor.feetZ() + half
            var far = 4.0
            far = min(far, slab(fx.ix(), b.fx, minX, maxX))
            far = min(far, slab(fx.iy(), b.fy, minY, maxY))
            far = min(far, slab(fx.iz(), b.fz, minZ, maxZ))
            return max(0.15, far)
        }

        private fun slab(o: Double, d: Double, min: Double, max: Double): Double {
            if (abs(d) < 1.0E-9) {
                return Double.MAX_VALUE
            }
            return max((min - o) / d, (max - o) / d)
        }
    }
}
