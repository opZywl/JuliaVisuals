/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.hit.styles

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import xyz.zywl.visuals.fx.Basis
import xyz.zywl.visuals.fx.FxFrame
import xyz.zywl.visuals.fx.Neon
import xyz.zywl.visuals.module.hit.HitEffectModule
import xyz.zywl.visuals.module.hit.HitFx
import xyz.zywl.visuals.module.hit.HitStyle
import xyz.zywl.visuals.module.hit.HitStyleBase
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.render.RenderState
import xyz.zywl.visuals.render.Textures
import xyz.zywl.visuals.render.Vfx
import xyz.zywl.visuals.setting.BooleanSetting
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.SliderSetting

class VortexStyle(module: HitEffectModule) : HitStyleBase(
    module,
    HitStyle.VORTEX,
    0.5f,
    ColorSetting("vortex.color", "Color", "Arms, rim and glow (gradient: centre to edge).", 0xFF9B5CFF.toInt()),
) {
    @JvmField
    val arms: SliderSetting = setting(SliderSetting("vortex.arms", "Arms", "How many spiral arms.", 5.0, 8.0, 6.0, 1.0))

    @JvmField
    val spin: SliderSetting = setting(SliderSetting("vortex.spin", "Spin", "How fast it turns.", 0.5, 2.0, 1.0, 0.05).unit("x"))

    @JvmField
    val rays: BooleanSetting = setting(BooleanSetting("vortex.rays", "Light Rays", "Soft wedges of light fanning out behind the target.", true))

    override fun render(fx: HitFx, f: FxFrame) {
        val p = fx.progress()
        val a = fx.alpha()
        if (a <= 0.003f) {
            return
        }
        val b = fx.basis
        val size = fx.size * (if (fx.crit) 1.25f else 1.0f)
        val maxR = 0.95 * size
        val r = when {
            p < 0.12f -> maxR * 0.35 * max(0.0f, Easing.outBack(p / 0.12f, 2.2f))
            p < 0.58f -> maxR * (0.35 + 0.65 * Easing.outCubic((p - 0.12f) / 0.46f))
            else -> maxR * (1.0 - Easing.inCubic(Easing.clamp01((p - 0.58f) / 0.32f)))
        }
        val t = fx.styleTime().toDouble()
        val dir = fx.hit.side
        val angle = dir * spin.get() * (13.0 * t + 22.0 * t * t)
        val twist = 1.7 + 3.4 * Easing.smoothstep(0.55f, 0.92f, p)
        val cx = fx.ix() - b.fx * 0.06
        val cy = fx.iy() - b.fy * 0.06
        val cz = fx.iz() - b.fz * 0.06
        val live = 1.0f - Easing.smoothstep(0.86f, 0.93f, p)
        if (rays.get() && !fx.lod) {
            drawRays(fx, f, p, a, size)
        }
        if (r > 0.005 && live > 0.0f) {
            val la = a * live
            RenderState.translucent(false)
            Vfx.sprite(Textures.GLOW, f.rx(cx), f.ry(cy), f.rz(cz), r * 1.9, 0.0f, ColorUtil.withAlpha(ColorUtil.shade(color.getColor(0.0f), 0.12f), 0.62f * la))
            RenderState.additive()
            Vfx.sprite(Textures.GLOW, f.rx(cx), f.ry(cy), f.rz(cz), r * 3.0, 0.0f, alpha(color.getColor(0.2f), 0.22f * la))
            spiral(f, b, cx, cy, cz, r, angle, twist, dir, arms.getInt(), 0.075 * size, la, 0)
            if (fx.crit) {
                spiral(f, b, cx, cy, cz, r * 0.55, -angle * 1.3, twist * 0.8, -dir, 4, 0.055 * size, la, INNER_OFFSET)
            }
            rim(f, b, cx, cy, cz, r, angle, la, size)
            Neon.flush()
            flakes(fx, f, b, cx, cy, cz, r, angle, la)
        }
        val flash = Easing.smoothstep(0.84f, 0.9f, p) * (1.0f - Easing.smoothstep(0.9f, 1.0f, p))
        if (flash > 0.003f) {
            val c = color.getColor(0.5f)
            val grow = 0.6f + 0.4f * flash
            RenderState.translucent(false)
            Vfx.sprite(Textures.FLARE, f.rx(cx), f.ry(cy), f.rz(cz), 1.1 * size * grow, angle.toFloat(), alpha(c, 0.7f * flash * a))
            RenderState.additive()
            Vfx.sprite(Textures.GLOW, f.rx(cx), f.ry(cy), f.rz(cz), 1.3 * size, 0.0f, alpha(c, 0.6f * flash * a))
            Vfx.sprite(Textures.FLARE, f.rx(cx), f.ry(cy), f.rz(cz), 0.8 * size * grow, angle.toFloat(), core(c, flash * a))
        }
    }

    private fun spiral(
        f: FxFrame, b: Basis, cx: Double, cy: Double, cz: Double, r: Double, angle: Double, twist: Double, dir: Int, n: Int, width: Double,
        a: Float, offset: Int,
    ) {
        for (arm in 0 until n) {
            val base = TWO_PI * arm / n + angle
            val o = offset + arm * ARM_POINTS
            for (k in 0 until ARM_POINTS) {
                val s = k / (ARM_POINTS - 1.0f)
                val rho = r * (0.1 + 0.9 * s)
                val phi = base - dir * twist * s
                val lx = cos(phi) * rho
                val ly = sin(phi) * rho
                Vfx.X[o + k] = f.rx(cx + b.rx * lx + b.ux * ly)
                Vfx.Y[o + k] = f.ry(cy + b.ry * lx + b.uy * ly)
                Vfx.Z[o + k] = f.rz(cz + b.rz * lx + b.uz * ly)
                val taper = sin(PI * s).pow(0.8).toFloat()
                Vfx.W[o + k] = (width * (0.25 + 0.75 * taper)).toFloat()
                Vfx.C[o + k] = alpha(color.getColor(s), a * (0.25f + 0.75f * taper))
            }
            Neon.add(o, ARM_POINTS, false)
        }
    }

    private fun rim(f: FxFrame, b: Basis, cx: Double, cy: Double, cz: Double, r: Double, angle: Double, a: Float, size: Float) {
        for (k in 0 until RIM_POINTS) {
            val phi = TWO_PI * k / RIM_POINTS
            val lx = cos(phi) * r
            val ly = sin(phi) * r
            val o = RIM_OFFSET + k
            Vfx.X[o] = f.rx(cx + b.rx * lx + b.ux * ly)
            Vfx.Y[o] = f.ry(cy + b.ry * lx + b.uy * ly)
            Vfx.Z[o] = f.rz(cz + b.rz * lx + b.uz * ly)
            val wave = 0.55f + 0.45f * sin(phi * 3.0 + angle * 1.5).toFloat()
            Vfx.W[o] = (0.05 * size).toFloat()
            Vfx.C[o] = alpha(color.getColor(loop(k / RIM_POINTS.toFloat() * 0.5f + 0.5f)), a * wave)
        }
        Neon.add(RIM_OFFSET, RIM_POINTS, true)
    }

    private fun flakes(fx: HitFx, f: FxFrame, b: Basis, cx: Double, cy: Double, cz: Double, r: Double, angle: Double, a: Float) {
        for (pass in 0 until 2) {
            for (k in 0 until 9) {
                val appear = Easing.smoothstep(0.06f + fx.rand(k) * 0.1f, 0.2f + fx.rand(k) * 0.1f, fx.progress())
                if (appear <= 0.0f) {
                    continue
                }
                val phi = TWO_PI * fx.rand(k + 20) + angle * (1.1 + 0.4 * fx.rand(k + 40))
                val rho = r * (1.05 + 0.4 * fx.rand(k + 60))
                val lx = cos(phi) * rho
                val ly = sin(phi) * rho
                val px = cx + b.rx * lx + b.ux * ly
                val py = cy + b.ry * lx + b.uy * ly
                val pz = cz + b.rz * lx + b.uz * ly
                val s = (0.035f + 0.03f * fx.rand(k + 80)) * fx.size
                val c = color.getColor(fx.rand(k + 90))
                if (pass == 0) {
                    Vfx.sprite(Textures.GLOW, f.rx(px), f.ry(py), f.rz(pz), (s * 3.5f).toDouble(), 0.0f, alpha(c, 0.35f * a * appear))
                } else {
                    Vfx.sprite(Textures.SPARK, f.rx(px), f.ry(py), f.rz(pz), s.toDouble(), 0.0f, alpha(Neon.tint(c), a * appear))
                }
            }
        }
    }

    private fun drawRays(fx: HitFx, f: FxFrame, p: Float, a: Float, size: Float) {
        val ra = Easing.smoothstep(0.0f, 0.06f, p) * (1.0f - Easing.smoothstep(0.14f, 0.62f, p))
        if (ra <= 0.003f) {
            return
        }
        val b = fx.basis
        val ox = fx.cx() + b.fx * fx.hit.width * 0.35
        val oy = fx.cy() + b.fy * fx.hit.width * 0.35
        val oz = fx.cz() + b.fz * fx.hit.width * 0.35
        val grow = Easing.outCubic(Easing.clamp01(p / 0.3f))
        val count = 6 + Math.round(4.0f * fx.rand(500))
        for (pass in 0 until 2) {
            if (pass == 0) {
                RenderState.translucent(false)
            } else {
                RenderState.additive()
            }
            for (k in 0 until count) {
                val phi = TWO_PI * (k + 0.5 * fx.rand(k + 510)) / count
                val spread = 0.8 + 0.4 * fx.rand(k + 520)
                val dx = b.fx * 0.6 + (b.rx * cos(phi) + b.ux * sin(phi)) * spread
                val dy = b.fy * 0.6 + (b.ry * cos(phi) + b.uy * sin(phi)) * spread
                val dz = b.fz * 0.6 + (b.rz * cos(phi) + b.uz * sin(phi)) * spread
                val len = sqrt(dx * dx + dy * dy + dz * dz)
                val length = (1.3 + 0.9 * fx.rand(k + 530)) * size * grow
                val c = color.getColor(0.3f + 0.7f * fx.rand(k + 540))
                val col = if (pass == 0) alpha(c, 0.3f * ra * a) else alpha(Neon.tint(c), 0.3f * ra * a)
                wedge(f, ox, oy, oz, dx / len, dy / len, dz / len, length, 0.03 * size, 0.45 * length, col)
            }
        }
    }

    private companion object {
        private const val ARM_POINTS = 18
        private const val RIM_POINTS = 56
        private const val INNER_OFFSET = 144
        private const val RIM_OFFSET = 216

        private fun wedge(
            f: FxFrame, ox: Double, oy: Double, oz: Double, dx: Double, dy: Double, dz: Double, length: Double, baseWidth: Double, endWidth: Double,
            col: Int,
        ) {
            val cam = Vfx.camera()
            val bx = f.rx(ox)
            val by = f.ry(oy)
            val bz = f.rz(oz)
            val ex = bx + dx * length
            val ey = by + dy * length
            val ez = bz + dz * length
            val mx = (bx + ex) * 0.5 - cam.posX
            val my = (by + ey) * 0.5 - cam.posY
            val mz = (bz + ez) * 0.5 - cam.posZ
            var sx = dy * mz - dz * my
            var sy = dz * mx - dx * mz
            var sz = dx * my - dy * mx
            val sl = sqrt(sx * sx + sy * sy + sz * sz)
            if (sl < 1.0E-9) {
                return
            }
            sx /= sl
            sy /= sl
            sz /= sl
            val h0 = baseWidth * 0.5
            val h1 = endWidth * 0.5
            Vfx.quadUV(
                Textures.RAY,
                bx - sx * h0, by - sy * h0, bz - sz * h0, 0.0, 0.0, col,
                bx + sx * h0, by + sy * h0, bz + sz * h0, 1.0, 0.0, col,
                ex + sx * h1, ey + sy * h1, ez + sz * h1, 1.0, 1.0, col,
                ex - sx * h1, ey - sy * h1, ez - sz * h1, 0.0, 1.0, col,
            )
        }
    }
}
