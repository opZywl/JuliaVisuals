/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.hit.styles

import kotlin.math.cos
import kotlin.math.max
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
import xyz.zywl.visuals.render.Textures
import xyz.zywl.visuals.render.Vfx
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.SliderSetting

class GlassShatterStyle(module: HitEffectModule) : HitStyleBase(
    module,
    HitStyle.GLASS_SHATTER,
    0.7f,
    ColorSetting("glass.color", "Color", "Cracks and shards (gradient: centre to edge).", 0xFFB7F4FF.toInt()),
) {
    @JvmField
    val shards: SliderSetting = setting(SliderSetting("glass.shards", "Shards", "How many pieces the pane breaks into.", 8.0, 24.0, 13.0, 1.0))

    private val rng = Rng()
    private val angle = DoubleArray(RADIALS)
    private val reach = DoubleArray(RADIALS)
    private val ringR = Array(RINGS) { DoubleArray(RADIALS) }

    private fun paneSize(fx: HitFx): Double = 0.62 * fx.size * (if (fx.crit) 1.35 else 1.0)

    private fun web(fx: HitFx) {
        rng.seed(fx.seed, 11)
        val size = paneSize(fx)
        for (k in 0 until RADIALS) {
            angle[k] = TWO_PI * (k + rng.signed() * 0.3) / RADIALS
            reach[k] = size * rng.range(0.85f, 1.1f)
            for (j in 0 until RINGS) {
                ringR[j][k] = size * (0.26 + 0.3 * j) * rng.range(0.85f, 1.12f)
            }
        }
    }

    private fun px(fx: HitFx, lx: Double, ly: Double): Double {
        val b = fx.basis
        return fx.ix() - b.fx * 0.08 + b.rx * lx + b.ux * ly
    }

    private fun py(fx: HitFx, lx: Double, ly: Double): Double {
        val b = fx.basis
        return fx.iy() - b.fy * 0.08 + b.ry * lx + b.uy * ly
    }

    private fun pz(fx: HitFx, lx: Double, ly: Double): Double {
        val b = fx.basis
        return fx.iz() - b.fz * 0.08 + b.rz * lx + b.uz * ly
    }

    override fun start(fx: HitFx) {
        web(fx)
        val b = fx.basis
        val want = fx.count(shards.getFloat() * (if (fx.lod) 0.5f else 1.0f), true)
        val cells = RADIALS * RINGS
        rng.seed(fx.seed, 29)
        val delay = fx.life * BREAK
        for (i in 0 until min(want, cells + 8)) {
            val cell = (i * 7 + (rng.next() * 3.0f).toInt()) % cells
            val k = cell % RADIALS
            val j = cell / RADIALS
            val k2 = (k + 1) % RADIALS
            val r0 = if (j == 0) 0.02 else ringR[j - 1][k]
            val r1 = ringR[j][k]
            val r0b = if (j == 0) 0.02 else ringR[j - 1][k2]
            val r1b = ringR[j][k2]
            val a0 = angle[k]
            val a1 = angle[k2] + (if (k2 == 0) TWO_PI else 0.0)
            val far = if (i % 2 == 0) r1b else r0b
            val x0 = if (i % 2 == 1) cos(a1) * r1b else cos(a0) * r0
            val y0 = if (i % 2 == 1) sin(a1) * r1b else sin(a0) * r0
            val x1 = cos(a0) * r1
            val y1 = sin(a0) * r1
            val x2 = cos(a1) * far
            val y2 = sin(a1) * far
            val mx = (x0 + x1 + x2) / 3.0
            val my = (y0 + y1 + y2) / 3.0
            val ml = max(1.0E-4, sqrt(mx * mx + my * my))
            val spread = rng.range(0.8f, 2.0f)
            val away = rng.range(1.8f, 3.6f)
            val vx = b.fx * away + (b.rx * mx + b.ux * my) / ml * spread
            val vy = b.fy * away + (b.ry * mx + b.uy * my) / ml * spread + 0.6
            val vz = b.fz * away + (b.rz * mx + b.uz * my) / ml * spread
            fx.particles.spawn(
                11, px(fx, mx, my), py(fx, mx, my), pz(fx, mx, my), vx.toFloat(), vy.toFloat(), vz.toFloat(),
                fx.life * (1.0f - BREAK) * rng.range(0.85f, 1.0f), 1.0f,
            ).end(0.75f).gravity(6.0f).drag(1.2f).axis(rng.signed(), rng.signed(), rng.signed())
                .spin(0.0f, rng.range(7.0f, 15.0f) * (if (rng.next() < 0.5f) -1.0f else 1.0f))
                .shard(
                    (x0 - mx).toFloat(), (y0 - my).toFloat(), (x1 - mx).toFloat(), (y1 - my).toFloat(), (x2 - mx).toFloat(), (y2 - my).toFloat(),
                    b.rx, b.ry, b.rz, b.ux, b.uy, b.uz,
                ).color(color, (ml / paneSize(fx)).toFloat()).alpha(fx.opacity).fade(0.01f, 0.55f).delay(delay).follow(fx.anchor, 0.5f)
        }
    }

    override fun render(fx: HitFx, f: FxFrame) {
        val p = fx.progress()
        val a = fx.alpha()
        val snap = Easing.outQuint(Easing.clamp01(p / 0.06f))
        val crackA = a * (1.0f - Easing.smoothstep(0.16f, 0.2f, p))
        if (crackA > 0.003f) {
            web(fx)
            val cx = px(fx, 0.0, 0.0)
            val cy = py(fx, 0.0, 0.0)
            val cz = pz(fx, 0.0, 0.0)
            Vfx.sprite(Textures.GLOW, f.rx(cx), f.ry(cy), f.rz(cz), paneSize(fx) * 2.2 * snap, 0.0f, alpha(color.getColor(0.3f), 0.14f * crackA))
            val w = 0.024 * fx.size
            var o = 0
            for (k in 0 until RADIALS) {
                val len = reach[k] * snap
                for (s in 0..4) {
                    val r = len * s / 4.0
                    val jitter = if (s == 0) 0.0 else (Rng.hash(fx.seed + k * 13, s) - 0.5) * 0.18
                    point(
                        fx, f, o + s, cos(angle[k] + jitter) * r, sin(angle[k] + jitter) * r, w * (1.0 - 0.5 * s / 4.0),
                        alpha(color.getColor(s / 4.0f), crackA),
                    )
                }
                Neon.add(o, 5, false)
                o += 5
            }
            val ringSnap = Easing.smoothstep(0.02f, 0.07f, p)
            if (ringSnap > 0.0f) {
                for (j in 0 until RINGS) {
                    for (k in 0 until RADIALS) {
                        if (Rng.hash(fx.seed + j * 31, k) < 0.18f) {
                            continue
                        }
                        val k2 = (k + 1) % RADIALS
                        val a0 = angle[k]
                        val a1 = angle[k2] + (if (k2 == 0) TWO_PI else 0.0)
                        val r0 = ringR[j][k] * snap
                        val r1 = ringR[j][k2] * snap
                        val mid = (a0 + a1) / 2.0
                        val rm = (r0 + r1) / 2.0 * 0.86
                        val c = alpha(color.getColor((j + 1) / 4.0f), crackA * ringSnap * 0.9f)
                        point(fx, f, o, cos(a0) * r0, sin(a0) * r0, w * 0.7, c)
                        point(fx, f, o + 1, cos(mid) * rm, sin(mid) * rm, w * 0.7, c)
                        point(fx, f, o + 2, cos(a1) * r1, sin(a1) * r1, w * 0.7, c)
                        Neon.add(o, 3, false)
                        o += 3
                    }
                }
            }
            Neon.flush()
        }
        val flash = Easing.smoothstep(0.14f, BREAK, p) * (1.0f - Easing.smoothstep(BREAK, 0.37f, p))
        if (flash > 0.003f) {
            val cx = px(fx, 0.0, 0.0)
            val cy = py(fx, 0.0, 0.0)
            val cz = pz(fx, 0.0, 0.0)
            Vfx.sprite(Textures.GLOW, f.rx(cx), f.ry(cy), f.rz(cz), paneSize(fx) * 2.8, 0.0f, alpha(color.getColor(0.5f), 0.5f * flash * a))
            Vfx.sprite(Textures.FLARE, f.rx(cx), f.ry(cy), f.rz(cz), paneSize(fx) * 2.0, 0.3f, alpha(Neon.tint(color.getColor(0.5f)), flash * a))
        }
    }

    private fun point(fx: HitFx, f: FxFrame, i: Int, lx: Double, ly: Double, w: Double, c: Int) {
        Vfx.X[i] = f.rx(px(fx, lx, ly))
        Vfx.Y[i] = f.ry(py(fx, lx, ly))
        Vfx.Z[i] = f.rz(pz(fx, lx, ly))
        Vfx.W[i] = w.toFloat()
        Vfx.C[i] = c
    }

    private companion object {
        private const val RADIALS = 8
        private const val RINGS = 3
        private const val BREAK = 0.17f
    }
}
