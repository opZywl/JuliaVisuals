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
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import xyz.zywl.visuals.fx.Basis
import xyz.zywl.visuals.fx.FxFrame
import xyz.zywl.visuals.fx.Neon
import xyz.zywl.visuals.fx.Rng
import xyz.zywl.visuals.module.hit.HitEffectModule
import xyz.zywl.visuals.module.hit.HitFx
import xyz.zywl.visuals.module.hit.HitStyle
import xyz.zywl.visuals.module.hit.HitStyleBase
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.render.Vfx
import xyz.zywl.visuals.setting.BooleanSetting
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.SliderSetting

class CrescentSlashStyle(module: HitEffectModule) : HitStyleBase(
    module,
    HitStyle.CRESCENT_SLASH,
    0.35f,
    ColorSetting("slash.color", "Color", "Blade glow (gradient: leading edge to tail).", 0xFFFF4D6D.toInt()),
) {
    @JvmField
    val width: SliderSetting = setting(SliderSetting("slash.width", "Blade Width", "How thick the crescent is.", 0.5, 2.0, 1.0, 0.05).unit("x"))

    @JvmField
    val sparks: BooleanSetting = setting(BooleanSetting("slash.sparks", "Sparks", "Sparks flying off the arc.", true))

    private val rng = Rng()
    private val plane = Basis()
    private val point = DoubleArray(3)
    private var slashOffset = 0

    private fun frame(fx: HitFx, k: Int) {
        val b = fx.basis
        var ux = fx.hit.swipeX
        var uy = fx.hit.swipeY
        var uz = fx.hit.swipeZ
        if (k == 1) {
            val c = cos(1.22)
            val s = sin(1.22)
            val vx = b.fy * uz - b.fz * uy
            val vy = b.fz * ux - b.fx * uz
            val vz = b.fx * uy - b.fy * ux
            ux = ux * c + vx * s
            uy = uy * c + vy * s
            uz = uz * c + vz * s
        }
        plane.rx = ux
        plane.ry = uy
        plane.rz = uz
        plane.ux = uy * b.fz - uz * b.fy
        plane.uy = uz * b.fx - ux * b.fz
        plane.uz = ux * b.fy - uy * b.fx
        val vl = sqrt(plane.ux * plane.ux + plane.uy * plane.uy + plane.uz * plane.uz)
        if (vl > 1.0E-9) {
            plane.ux /= vl
            plane.uy /= vl
            plane.uz /= vl
        }
    }

    private fun radius(fx: HitFx): Double = 0.95 * fx.size * (if (fx.crit) 1.15 else 1.0)

    override fun start(fx: HitFx) {
        if (!sparks.get() || fx.lod) {
            return
        }
        rng.seed(fx.seed)
        val b = fx.basis
        val slashes = if (fx.crit) 2 else 1
        for (k in 0 until slashes) {
            frame(fx, k)
            val r = radius(fx)
            val n = fx.count(6.0f, false)
            for (i in 0 until n) {
                val s = rng.range(0.15f, 0.9f)
                val theta = -SPAN / 2.0 + SPAN * s
                val pt = arcPoint(fx, r, theta)
                val tx = -plane.ux * sin(theta) + plane.rx * cos(theta)
                val ty = -plane.uy * sin(theta) + plane.ry * cos(theta)
                val tz = -plane.uz * sin(theta) + plane.rz * cos(theta)
                val speed = rng.range(2.5f, 5.0f)
                fx.particles.spawn(
                    2, pt[0], pt[1], pt[2],
                    (tx * speed + b.fx * 1.5).toFloat(), (ty * speed + b.fy * 1.5).toFloat() + 0.5f, (tz * speed + b.fz * 1.5).toFloat(),
                    fx.seconds(rng.range(0.22f, 0.35f)), 0.018f * fx.size,
                ).gravity(7.0f).drag(2.0f).color(color, 1.0f - s).hot(0.6f).alpha(fx.opacity).delay(fx.life * DRAW * s + k * fx.life * 0.12f)
                    .follow(fx.anchor, 0.5f)
            }
        }
    }

    private fun arcPoint(fx: HitFx, r: Double, theta: Double): DoubleArray {
        val b = fx.basis
        val cx = fx.ix() - b.fx * 0.14 - plane.ux * r * 0.82
        val cy = fx.iy() - b.fy * 0.14 - plane.uy * r * 0.82
        val cz = fx.iz() - b.fz * 0.14 - plane.uz * r * 0.82
        val c = cos(theta)
        val s = sin(theta)
        point[0] = cx + (plane.ux * c + plane.rx * s) * r
        point[1] = cy + (plane.uy * c + plane.ry * s) * r
        point[2] = cz + (plane.uz * c + plane.rz * s) * r
        return point
    }

    override fun render(fx: HitFx, f: FxFrame) {
        val slashes = if (fx.crit) 2 else 1
        slashOffset = 0
        for (k in 0 until slashes) {
            val p = Easing.clamp01((fx.progress() - k * 0.12f) / (1.0f - k * 0.12f))
            if (p <= 0.0f) {
                continue
            }
            frame(fx, k)
            drawSlash(fx, f, p, radius(fx) * (if (k == 1) 0.85 else 1.0))
        }
        Neon.flush()
    }

    private fun drawSlash(fx: HitFx, f: FxFrame, p: Float, r: Double) {
        val head = Easing.outCubic(Easing.clamp01(p / DRAW))
        val thin = 1.0f - 0.85f * Easing.smoothstep(0.25f, 1.0f, p)
        val a = fx.alpha() * (1.0f - Easing.smoothstep(0.45f, 1.0f, p))
        if (a <= 0.003f || head <= 0.01f) {
            return
        }
        val w = 0.2 * fx.size * width.getFloat() * (if (fx.crit) 1.2 else 1.0) * thin
        val n = max(2, Math.round(POINTS * head))
        val o = slashOffset
        for (i in 0 until n) {
            val s = head * i / (n - 1)
            val pt = arcPoint(fx, r, -SPAN / 2.0 + SPAN * s)
            Vfx.X[o + i] = f.rx(pt[0])
            Vfx.Y[o + i] = f.ry(pt[1])
            Vfx.Z[o + i] = f.rz(pt[2])
            val taper = sin(PI * s).pow(0.9).toFloat()
            val lead = head - s
            val hot = 1.0f + 0.6f * exp((-lead * lead).toDouble() / 0.012).toFloat() * (1.0f - Easing.smoothstep(0.0f, 0.35f, p))
            Vfx.W[o + i] = (w * taper).toFloat()
            Vfx.C[o + i] = alpha(color.getColor(1.0f - s), min(1.0f, a * hot) * (0.3f + 0.7f * taper))
        }
        Neon.add(o, n, false)
        slashOffset += n
    }

    private companion object {
        private const val POINTS = 40
        private const val DRAW = 0.2f
        private val SPAN = Math.toRadians(118.0)
    }
}
