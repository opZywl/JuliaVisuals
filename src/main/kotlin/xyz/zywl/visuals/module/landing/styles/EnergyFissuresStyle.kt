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

class EnergyFissuresStyle(module: LandingImpactModule) : LandingStyleBase(
    module,
    LandingStyle.ENERGY_FISSURES,
    1.4f,
    2.6f,
    ColorSetting("fissures.color", "Color", "Crack glow (gradient: centre to tip).", 0xFFFF6A2B.toInt()),
) {
    @JvmField
    val cracks: SliderSetting = setting(SliderSetting("fissures.cracks", "Cracks", "How many cracks split out.", 3.0, 10.0, 6.0, 1.0))

    @JvmField
    val length: SliderSetting = setting(SliderSetting("fissures.length", "Length", "How long the cracks are.", 0.8, 3.0, 1.6, 0.05).unit(" blocks"))

    private val rng = Rng()
    private val cx = DoubleArray(3)
    private val cy = DoubleArray(3)
    private val cz = DoubleArray(3)

    override fun start(fx: LandingFx) {
        rng.seed(fx.seed)
        val k = fx.land.fallScale
        val main = max(2, Math.round(cracks.getFloat() * (0.8f + 0.35f * k)))
        val web = Web(main * 3)
        for (i in 0 until main) {
            val ang = TWO_PI * (i.toDouble() + rng.signed().toDouble() * 0.35) / main.toDouble()
            val len = length.get() * fx.size.toDouble() * rng.range(0.7f, 1.15f).toDouble()
            cx[0] = fx.x() + cos(ang) * 0.12
            cz[0] = fx.z() + sin(ang) * 0.12
            cx[1] = fx.x() + cos(ang + rng.signed().toDouble() * 0.25) * len * 0.55
            cz[1] = fx.z() + sin(ang + rng.signed().toDouble() * 0.25) * len * 0.55
            cx[2] = fx.x() + cos(ang + rng.signed().toDouble() * 0.3) * len
            cz[2] = fx.z() + sin(ang + rng.signed().toDouble() * 0.3) * len
            val n = Procedural.jagged(rng, 0, cx, cy, cz, 3, 3, 0.2, true)
            store(web, n, false)
            val branches = rng.nextInt(3)
            var b = 0
            while (b < branches && web.count < web.n.size) {
                val from = 4 + rng.nextInt(max(1, n - 8))
                val px = web.x[web.count - 1 - b]
                val pz = web.z[web.count - 1 - b]
                val bx = px[min(from, px.size - 1)].toDouble()
                val bz = pz[min(from, pz.size - 1)].toDouble()
                val bang = ang + ((if (rng.next() < 0.5f) -1.0f else 1.0f) * rng.range(0.5f, 1.0f)).toDouble()
                val blen = len * rng.range(0.25f, 0.45f).toDouble()
                val bn = Procedural.bolt(rng, 0, bx, 0.0, bz, bx + cos(bang) * blen, 0.0, bz + sin(bang) * blen, 3, 0.25)
                store(web, bn, true)
                b++
            }
        }
        fx.data = web
        if (!fx.lod) {
            val embers = fx.count(10.0f * (0.8f + 0.4f * k))
            for (i in 0 until embers) {
                val c = rng.nextInt(web.count)
                val idx = rng.nextInt(web.n[c])
                val ex = web.x[c][idx].toDouble()
                val ez = web.z[c][idx].toDouble()
                fx.particles.spawn(
                    7, ex, fx.ground.at(ex, ez) + 0.05, ez,
                    rng.signed() * 0.6f, rng.range(1.6f, 3.2f), rng.signed() * 0.6f,
                    fx.seconds(rng.range(0.4f, 0.65f)), rng.range(0.04f, 0.065f),
                ).gravity(8.0f).drag(0.8f).color(color, idx.toFloat() / web.n[c].toFloat()).alpha(fx.opacity)
                    .delay(fx.life * rng.range(0.14f, 0.65f)).ground(fx.y() + 0.03, 1, 0.3f)
            }
        }
    }

    override fun render(fx: LandingFx, f: FxFrame) {
        val web = fx.data as? Web ?: return
        val p = fx.progress()
        val spread = Easing.outQuad(Easing.clamp01(p / 0.11f))
        val pulse = exp(-((p - 0.16f) / 0.06f).toDouble().pow(2.0)).toFloat()
        val cool = Easing.smoothstep(0.22f, 0.9f, p)
        val a = fx.alpha() * (1.0f - Easing.smoothstep(0.62f, 1.0f, p))
        if (a <= 0.003f || spread <= 0.0f) {
            return
        }
        RenderState.decal(true)
        val crater = color.getColor(0.0f)
        RenderState.translucent(false)
        Ground.disc(
            f, fx.ground, Textures.GLOW, fx.x(), fx.z(), 0.8 * fx.size.toDouble(), 0.0,
            alpha(ColorUtil.lerp(crater, ColorUtil.shade(crater, 0.3f), cool), 0.35f * a), 3, 20,
        )
        RenderState.additive()
        Ground.disc(
            f, fx.ground, Textures.GLOW, fx.x(), fx.z(), 0.85 * fx.size.toDouble(), 0.0,
            alpha(crater, (0.25f + 0.4f * pulse) * a * (1.0f - cool)), 3, 20,
        )
        var offset = 0
        for (c in 0 until web.count) {
            val n = web.n[c]
            val shown = max(2, Math.round(n.toFloat() * spread))
            val taperBase = if (web.branch[c]) 0.6f else 1.0f
            for (i in 0 until shown) {
                Vfx.X[offset + i] = web.x[c][i].toDouble()
                Vfx.Z[offset + i] = web.z[c][i].toDouble()
                val s = i.toFloat() / (n - 1).toFloat()
                var col = color.getColor(s)
                col = ColorUtil.lerp(ColorUtil.lerp(col, Neon.tint(col), pulse * 0.6f), ColorUtil.shade(col, 0.3f), cool)
                Vfx.W[offset + i] = (0.1 * sqrt(fx.size.toDouble()) * taperBase.toDouble() * (1.0f - 0.7f * s).toDouble() * (1.0f + 0.3f * pulse).toDouble()).toFloat()
                Vfx.C[offset + i] = alpha(col, a)
            }
            Ground.toRender(f, fx.ground, offset, shown)
            Neon.addFlat(offset, shown)
            offset += shown
        }
        Neon.flush(1.0f + pulse, 1.0f, 1.0f - 0.6f * cool)
        RenderState.decal(false)
    }

    private class Web(capacity: Int) {
        var count = 0
        val x = Array(capacity) { NO_POINTS }
        val z = Array(capacity) { NO_POINTS }
        val n = IntArray(capacity)
        val branch = BooleanArray(capacity)
    }

    private companion object {
        private const val MAX_POINTS = 17
        private val NO_POINTS = FloatArray(0)

        private fun store(web: Web, n: Int, branch: Boolean) {
            val n2 = min(n, MAX_POINTS)
            val x = FloatArray(n2)
            val z = FloatArray(n2)
            for (i in 0 until n2) {
                x[i] = Vfx.X[i].toFloat()
                z[i] = Vfx.Z[i].toFloat()
            }
            web.x[web.count] = x
            web.z[web.count] = z
            web.n[web.count] = n2
            web.branch[web.count] = branch
            web.count++
        }
    }
}
