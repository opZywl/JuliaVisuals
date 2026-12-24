/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.landing.styles

import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import xyz.zywl.visuals.fx.FxFrame
import xyz.zywl.visuals.fx.Ground
import xyz.zywl.visuals.fx.Neon
import xyz.zywl.visuals.fx.Rng
import xyz.zywl.visuals.module.landing.LandingFx
import xyz.zywl.visuals.module.landing.LandingImpactModule
import xyz.zywl.visuals.module.landing.LandingStyle
import xyz.zywl.visuals.module.landing.LandingStyleBase
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.render.Procedural
import xyz.zywl.visuals.render.RenderState
import xyz.zywl.visuals.render.Textures
import xyz.zywl.visuals.render.Vfx
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.SliderSetting

class NeuralNetStyle(module: LandingImpactModule) : LandingStyleBase(
    module,
    LandingStyle.NEURAL_NET,
    1.3f,
    2.4f,
    ColorSetting("neural.color", "Color", "Tendril glow (gradient: a different mix per tendril).", 0xFF3DF2FF.toInt()),
) {
    @JvmField
    val tendrils: SliderSetting = setting(SliderSetting("neural.tendrils", "Tendrils", "How many tendrils crawl out.", 8.0, 14.0, 11.0, 1.0))

    @JvmField
    val length: SliderSetting = setting(SliderSetting("neural.length", "Length", "How far they reach.", 1.0, 3.0, 2.0, 0.05).unit(" blocks"))

    @JvmField
    val wiggle: SliderSetting = setting(SliderSetting("neural.wiggle", "Wiggle", "How much they wriggle.", 0.0, 2.0, 1.0, 0.05).unit("x"))

    private val rng = Rng()

    private fun angle(fx: LandingFx, i: Int, n: Int): Double = TWO_PI * (i.toDouble() + 0.35 * fx.srand(i * 3 + 1).toDouble()) / n.toDouble()

    private fun path(fx: LandingFx, i: Int, n: Int, offset: Int) {
        val step = length.get() * fx.size.toDouble() / LAST.toDouble() * (0.8 + 0.4 * fx.rand(i * 3 + 2).toDouble())
        Procedural.tendril(offset, POINTS, fx.x(), fx.y(), fx.z(), angle(fx, i, n), step, 0.95f * wiggle.getFloat(), 1.3f, fx.seed + i * 101)
    }

    override fun start(fx: LandingFx) {
        if (fx.lod) {
            return
        }
        rng.seed(fx.seed)
        val n = tendrils.getInt()
        for (i in 0 until n) {
            path(fx, i, n, 0)
            val sparks = fx.count(4.0f)
            for (s in 0 until sparks) {
                val along = 0.3f + 0.7f * rng.next()
                val idx = min(LAST, (along * LAST.toFloat()).toInt())
                val x = Vfx.X[idx]
                val z = Vfx.Z[idx]
                val dx = x - fx.x()
                val dz = z - fx.z()
                val dl = max(1.0E-4, sqrt(dx * dx + dz * dz))
                val out = rng.range(0.8f, 1.8f) * sqrt(fx.size)
                val at = GROW_END + 0.31f * along.toDouble().pow(1.4).toFloat()
                fx.particles.spawn(
                    7, x, fx.ground.at(x, z) + 0.06, z,
                    (dx / dl * out.toDouble()).toFloat(), rng.range(0.3f, 0.9f), (dz / dl * out.toDouble()).toFloat(),
                    fx.seconds(rng.range(0.45f, 0.65f)), rng.range(0.045f, 0.07f) * fx.size,
                ).gravity(3.0f).drag(2.6f).color(color, i.toFloat() / max(1, n - 1).toFloat()).alpha(fx.opacity).flags(2)
                    .sway(0.0f, rng.next()).delay(fx.life * at).ground(fx.y() + 0.04, 0, 0.3f)
            }
        }
    }

    override fun render(fx: LandingFx, f: FxFrame) {
        val p = fx.progress()
        val a = fx.alpha()
        val n = tendrils.getInt()
        val flash = 1.0f - Easing.smoothstep(0.0f, 0.14f, p)
        if (flash > 0.003f) {
            val x = f.rx(fx.x())
            val y = f.ry(fx.y() + 0.15)
            val z = f.rz(fx.z())
            val c = color.getColor(0.5f)
            val burst = (1.2f - 0.2f * flash).toDouble()
            RenderState.translucent(false)
            Vfx.sprite(Textures.FLARE, x, y, z, 1.2 * fx.size.toDouble() * burst, 0.3f, alpha(c, 0.7f * flash * a))
            RenderState.additive()
            Vfx.sprite(Textures.GLOW, x, y, z, 1.6 * fx.size.toDouble(), 0.0f, alpha(c, 0.5f * flash * a))
            if (color.effectiveMode == ColorSetting.Mode.CHROMA) {
                for (k in 0 until 8) {
                    val ang = TWO_PI * k.toDouble() / 8.0 + 0.2
                    val len = (0.5 + 0.3 * (k % 2).toDouble()) * fx.size.toDouble() * burst
                    val rc = color.getColor(k.toFloat() / 8.0f * 4.0f)
                    Vfx.line(Textures.LINE_GLOW, x, y, z, x + cos(ang) * len, y + 0.05, z + sin(ang) * len, 0.07 * fx.size.toDouble(), alpha(rc, flash * a), rc and 0xFFFFFF)
                }
            }
            Vfx.sprite(Textures.FLARE, x, y, z, 0.8 * fx.size.toDouble() * burst, 0.3f, alpha(Neon.tint(c), flash * a))
        }
        val grow = Easing.outCubic(Easing.clamp01((p - 0.04f) / 0.51f))
        val retract = Easing.inQuad(Easing.clamp01((p - GROW_END) / 0.31f))
        if (grow <= 0.0f || retract >= 1.0f) {
            return
        }
        RenderState.decal(true)
        var offset = 0
        for (i in 0 until n) {
            offset = addTendril(fx, f, i, n, i.toFloat() / max(1, n - 1).toFloat(), grow, retract, a, offset)
        }
        Neon.flush()
        RenderState.decal(false)
    }

    private fun addTendril(fx: LandingFx, f: FxFrame, i: Int, n: Int, t: Float, grow: Float, retract: Float, a: Float, offset: Int): Int {
        path(fx, i, n, offset)
        val head = max(1, Math.round(grow * LAST.toFloat()))
        val tail = Math.round(retract * LAST.toFloat())
        val c = color.getColor(t)
        val baseW = 0.095 * sqrt(fx.size.toDouble())
        val from = 7 + (fx.rand(i * 5 + 7) * 8.0f).toInt()
        val rootX = Vfx.X[offset + from]
        val rootZ = Vfx.Z[offset + from]
        val count = fill(offset, tail, head, c, baseW, a)
        if (count >= 2) {
            Ground.toRender(f, fx.ground, offset + tail, count)
            Neon.addFlat(offset + tail, count)
        }
        var next = offset + POINTS
        if (head > from + 1 && tail < from) {
            val dir = angle(fx, i, n) + (if (fx.rand(i * 5 + 9) < 0.5f) -0.7 else 0.7)
            val step = length.get() * fx.size.toDouble() / LAST.toDouble() * 0.8
            val forkLen = max(2, Math.round((head - from).toFloat() / (LAST - from).toFloat() * FORK_POINTS.toFloat()))
            Procedural.tendril(next, forkLen, rootX, fx.y(), rootZ, dir, step, 0.8f * wiggle.getFloat(), 1.6f, fx.seed + i * 211)
            val fc = fill(next, 0, forkLen - 1, c, baseW * 0.6, a * 0.85f)
            if (fc >= 2) {
                Ground.toRender(f, fx.ground, next, fc)
                Neon.addFlat(next, fc)
            }
            next += FORK_POINTS
        }
        return next
    }

    private companion object {
        private const val POINTS = 26
        private const val LAST = POINTS - 1
        private const val FORK_POINTS = 12
        private const val GROW_END = 0.55f

        private fun fill(offset: Int, tail: Int, head: Int, c: Int, baseW: Double, a: Float): Int {
            for (k in tail..head) {
                val s = k.toFloat() / max(1, head).toFloat()
                val taper = 1.0f - 0.7f * s
                val tipGlow = 1.0f + 0.5f * exp((-(head - k)).toDouble() * 0.6).toFloat()
                Vfx.W[offset + k] = (baseW * taper.toDouble()).toFloat()
                Vfx.C[offset + k] = ColorUtil.mulAlpha(c, min(1.0f, a * tipGlow))
            }
            return head - tail + 1
        }
    }
}
