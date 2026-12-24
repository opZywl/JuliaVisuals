/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.hit.styles

import kotlin.math.PI
import kotlin.math.atan2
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
import xyz.zywl.visuals.render.Procedural
import xyz.zywl.visuals.render.Textures
import xyz.zywl.visuals.render.Vfx
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.SliderSetting

class ArcLightningStyle(module: HitEffectModule) : HitStyleBase(
    module,
    HitStyle.ARC_LIGHTNING,
    0.4f,
    ColorSetting("lightning.color", "Color", "Glow of the arcs (gradient: along each arc).", 0xFF7AA8FF.toInt()),
) {
    @JvmField
    val arcs: SliderSetting = setting(SliderSetting("lightning.arcs", "Arcs", "How many arcs crawl over the body.", 2.0, 4.0, 3.0, 1.0))

    @JvmField
    val branches: SliderSetting = setting(SliderSetting("lightning.branches", "Branches", "How much the arcs fork.", 0.0, 2.0, 1.0, 0.1).unit("x"))

    private val rng = Rng()
    private val cx = DoubleArray(CONTROLS)
    private val cy = DoubleArray(CONTROLS)
    private val cz = DoubleArray(CONTROLS)
    private val tipX = DoubleArray(MAX_TIPS)
    private val tipY = DoubleArray(MAX_TIPS)
    private val tipZ = DoubleArray(MAX_TIPS)
    private var tips = 0

    override fun render(fx: HitFx, f: FxFrame) {
        val p = fx.progress()
        val a = fx.alpha() * (1.0f - Easing.smoothstep(0.5f, 1.0f, p)) * Easing.smoothstep(0.0f, 0.03f, p)
        if (a <= 0.003f) {
            return
        }
        val b = fx.basis
        val bucket = (fx.age / (FLICKER_SECONDS * fx.timeScale)).toInt()
        val bodyX = fx.cx()
        val bodyZ = fx.cz()
        val ix = fx.ix()
        val iy = fx.iy()
        val iz = fx.iz()
        val hugR = fx.hit.width * 0.5 + 0.12
        val startAngle = atan2(iz - bodyZ, ix - bodyX)
        val n = arcs.getInt() + (if (fx.crit) 1 else 0)
        val size = fx.size
        val crawl = Easing.outCubic(Easing.clamp01(p / 0.3f))
        val c0 = color.getColor(0.0f)
        Vfx.sprite(Textures.GLOW, f.rx(ix), f.ry(iy), f.rz(iz), 0.8 * size, 0.0f, alpha(c0, 0.45f * a))
        var offset = 0
        tips = 0
        for (k in 0 until n) {
            rng.seed(fx.seed + k * 977, bucket)
            val count: Int
            if (k == 0) {
                val exitDist = hugR * 1.1
                cx[0] = ix
                cy[0] = iy
                cz[0] = iz
                cx[1] = bodyX + b.fx * exitDist * 0.3
                cy[1] = iy + b.fy * 0.2
                cz[1] = bodyZ + b.fz * exitDist * 0.3
                val out = exitDist + (0.7 + 0.5 * fx.rand(3)) * size * crawl
                cx[2] = bodyX + b.fx * out
                cy[2] = iy + b.fy * out
                cz[2] = bodyZ + b.fz * out
                count = 3
            } else {
                val side = ((if (k % 2 == 0) 1 else -1) * fx.hit.side).toDouble()
                val sweep = side * Math.toRadians((110.0f + 90.0f * fx.rand(k * 7 + 1)).toDouble()) * crawl
                val rise = fx.srand(k * 7 + 2) * 0.8 * fx.hit.height * 0.5 * crawl
                for (i in 0 until CONTROLS) {
                    val t = i / (CONTROLS - 1.0)
                    val ang = startAngle + sweep * t
                    val r = hugR * (1.0 + 0.12 * sin(t * PI))
                    cx[i] = bodyX + cos(ang) * r
                    cz[i] = bodyZ + sin(ang) * r
                    cy[i] = max(fx.anchor.feetY() + 0.1, min(fx.anchor.feetY() + fx.hit.height, iy + rise * t))
                }
                cx[0] = ix
                cy[0] = iy
                cz[0] = iz
                count = CONTROLS
            }
            val points = Procedural.jagged(rng, offset, cx, cy, cz, count, 3, 0.22, false)
            val flicker = 0.75f + 0.25f * rng.next()
            val forks = Math.round(branches.getFloat() * (1 + rng.nextInt(2)))
            var branchOffset = offset + points
            var j = 0
            while (j < forks && points > 4) {
                val from = offset + 2 + rng.nextInt(points - 3)
                val bx = Vfx.X[from]
                val by = Vfx.Y[from]
                val bz = Vfx.Z[from]
                val len = (0.2 + 0.25 * rng.next()) * size
                val dx = rng.signed().toDouble()
                val dy = rng.signed() * 0.6
                val dz = rng.signed().toDouble()
                val dl = max(1.0E-4, sqrt(dx * dx + dy * dy + dz * dz))
                val bp = Procedural.bolt(rng, branchOffset, bx, by, bz, bx + dx / dl * len, by + dy / dl * len, bz + dz / dl * len, 2, 0.3)
                bolt(f, branchOffset, bp, 0.045 * size, a * flicker * 0.8f, (from - offset).toFloat() / points)
                if (tips < MAX_TIPS) {
                    val tip = branchOffset + bp - 1
                    tipX[tips] = Vfx.X[tip]
                    tipY[tips] = Vfx.Y[tip]
                    tipZ[tips] = Vfx.Z[tip]
                    tips++
                }
                branchOffset += bp
                j++
            }
            bolt(f, offset, points, 0.07 * size, a * flicker, 0.0f)
            offset = branchOffset
        }
        Neon.flush()
        val c = color.getColor(1.0f)
        for (i in 0 until tips) {
            Vfx.sprite(Textures.GLOW, tipX[i], tipY[i], tipZ[i], 0.14 * size, 0.0f, alpha(c, 0.55f * a))
        }
        for (i in 0 until tips) {
            Vfx.sprite(Textures.SPARK, tipX[i], tipY[i], tipZ[i], 0.06 * size, 0.0f, alpha(Neon.tint(c), a))
        }
    }

    private fun bolt(f: FxFrame, offset: Int, n: Int, width: Double, a: Float, t0: Float) {
        if (n < 2) {
            return
        }
        for (i in offset until offset + n) {
            val s = (i - offset).toFloat() / (n - 1)
            Vfx.X[i] = f.rx(Vfx.X[i])
            Vfx.Y[i] = f.ry(Vfx.Y[i])
            Vfx.Z[i] = f.rz(Vfx.Z[i])
            Vfx.W[i] = (width * (1.0f - 0.6f * s)).toFloat()
            Vfx.C[i] = alpha(color.getColor(t0 + (1.0f - t0) * s), a)
        }
        Neon.add(offset, n, false)
    }

    private companion object {
        private const val FLICKER_SECONDS = 0.04f
        private const val CONTROLS = 5
        private const val MAX_TIPS = 16
    }
}
