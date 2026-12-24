/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.landing.styles

import java.util.Locale
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import xyz.zywl.visuals.fx.Breeze
import xyz.zywl.visuals.fx.FxFrame
import xyz.zywl.visuals.fx.Ground
import xyz.zywl.visuals.fx.kit.Smoke
import xyz.zywl.visuals.fx.look.NearCamera
import xyz.zywl.visuals.fx.pass.FxPass
import xyz.zywl.visuals.module.landing.LandingFx
import xyz.zywl.visuals.module.landing.LandingImpactModule
import xyz.zywl.visuals.module.landing.LandingStyle
import xyz.zywl.visuals.module.landing.LandingStyleBase
import xyz.zywl.visuals.render.Camera
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.render.RenderState
import xyz.zywl.visuals.render.Textures
import xyz.zywl.visuals.render.Vfx
import xyz.zywl.visuals.setting.BooleanSetting
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.ModeSetting
import xyz.zywl.visuals.setting.SliderSetting

class ShadowPoolStyle(module: LandingImpactModule) : LandingStyleBase(
    module,
    LandingStyle.SHADOW_POOL,
    1.6f,
    3.4f,
    ColorSetting("shadowpool.color", "Smoke", "The smoke and the pool.", ColorSetting.Mode.STATIC, SMOKE, 0xFF2A1B30.toInt(), 1.0),
) {
    init {
        signature(color, SMOKE)
    }

    @JvmField
    val embers: ColorSetting = setting(
        ColorSetting("shadowpool.embers", "Embers", "The sparks inside the smoke.", ColorSetting.Mode.STATIC, EMBER, 0xFFFFA347.toInt(), 1.0).secondary(),
    ).also { signature(it, EMBER) }

    @JvmField
    val edgeColor: ColorSetting = setting(
        ColorSetting("shadowpool.edge", "Edge Light", "The thin rim of light round the smoke.", ColorSetting.Mode.STATIC, EDGE_RED, 0xFFFF3B3B.toInt(), 1.0).secondary(),
    ).also { signature(it, EDGE_RED) }

    @JvmField
    val ringSize: SliderSetting =
        look(setting(SliderSetting("shadowpool.ringSize", "Ring Size", "How far the ring of smoke rolls out.", 50.0, 150.0, 100.0, 5.0).unit("%")))

    @JvmField
    val density: SliderSetting = look(setting(SliderSetting("shadowpool.density", "Density", "How thick the smoke is.", 0.0, 100.0, 60.0, 5.0).unit("%")))

    @JvmField
    val emberAmount: SliderSetting =
        setting(SliderSetting("shadowpool.emberAmount", "Embers", "How many sparks ride in the smoke.", 0.0, 100.0, 40.0, 5.0).unit("%"))

    @JvmField
    val pool: BooleanSetting = setting(BooleanSetting("shadowpool.pool", "Pool", "A pool of dark mist spreads under the feet.", true))

    @JvmField
    val edgeLight: ModeSetting<Smoke.EdgeLight> = setting(
        ModeSetting(
            "shadowpool.edgeLight",
            "Edge Light",
            "A thin red rim round the smoke: where it is dark (Auto), always, or never.",
            Smoke.EdgeLight::class.java,
            Smoke.EdgeLight.AUTO,
        ).style(ModeSetting.Style.CHIPS),
    )

    private val flow = DoubleArray(3)

    override fun passes(fx: LandingFx): Int = FxPass.TRANSLUCENT.bit() or FxPass.GLOW.bit()

    override fun start(fx: LandingFx) {
        val s = State()
        s.jump = fx.land.jump
        val d = density.getFloat() / 100.0f
        s.reach = REACH * ringSize.getFloat().toDouble() / 100.0 * fx.size.toDouble() * (if (s.jump) 0.3 else 1.0)
        val n = if (s.jump) 6 else Math.round((18.0f + 22.0f * d) * (if (fx.lod) 0.5f else 1.0f) * min(1.5f, fx.density))
        s.n = max(4, min(MAX_PUFFS, n))
        for (i in 0 until s.n) {
            s.angle[i] = TWO_PI * (i.toDouble() + 0.5 * fx.rand(10 + i).toDouble()) / s.n.toDouble()
            s.far[i] = s.reach * (0.82 + 0.3 * fx.rand(30 + i).toDouble())
            s.size[i] = (0.62 + 0.4 * fx.rand(50 + i).toDouble()) * sqrt(fx.size.toDouble()) * (if (s.jump) 0.7 else 1.0) * (0.8 + 0.4 * d.toDouble())
            s.spin[i] = fx.rand(70 + i).toDouble() * TWO_PI
        }
        val e = if (s.jump || fx.lod) 0 else Math.round(24.0f * emberAmount.getFloat() / 100.0f * min(1.5f, fx.density))
        s.embers = min(MAX_EMBERS, e)
        for (i in 0 until s.embers) {
            s.eAngle[i] = fx.rand(100 + i).toDouble() * TWO_PI
            s.eLag[i] = 0.2 + 0.5 * fx.rand(130 + i).toDouble()
            s.eHeight[i] = 0.06 + 0.25 * fx.rand(160 + i).toDouble()
        }
        Breeze.at(fx.x(), fx.y() + 0.3, fx.z(), fx.preview, s.wind)
        s.wind[0] = s.wind[0] * SMOKE_WIND
        s.wind[1] = 0.0f
        s.wind[2] = s.wind[2] * SMOKE_WIND
        fx.data = s
    }

    override fun renderPass(fx: LandingFx, f: FxFrame, pass: FxPass) {
        val s = fx.data as State? ?: return
        val cam = Vfx.camera()
        if (pass == FxPass.GLOW) {
            light(fx, f, s, cam)
            return
        }
        if (pool.get()) {
            poolMist(fx, f, s, cam)
        }
        ring(fx, f, s, cam)
    }

    private fun place(fx: LandingFx, f: FxFrame, s: State, cam: Camera, i: Int, k: Int): Boolean {
        val o = out(fx)
        val th = thin(fx)
        if (th <= 0.003f) {
            return false
        }
        val r = 0.15 * s.reach + (s.far[i] - 0.15 * s.reach) * o.toDouble()
        val a = s.angle[i]
        var x = fx.x() + cos(a) * r + driftX(fx, s)
        var z = fx.z() + sin(a) * r + driftZ(fx, s)
        val age = fx.styleTime().toDouble()
        Smoke.curl(x, fx.y(), z, age, 1.3, flow)
        var size = s.size[i] * (0.6 + 0.7 * o.toDouble())
        x += flow[0] * CURL_PUSH * o.toDouble()
        z += flow[2] * CURL_PUSH * o.toDouble()
        val ground = Ground.y(fx.ground, x, z)
        if (!Ground.lastValid()) {
            return false
        }
        val y = ground + max(0.08, size * 0.22 + flow[1] * 0.05)
        val rx = f.rx(x)
        var ry = f.ry(y)
        val rz = f.rz(z)
        val a8 = NearCamera.dark(cam, rx, ry, rz, 0.74f * th)
        val close = sqrt(cam.distanceSq(rx, ry, rz))
        if (close < 2.0) {
            val cap = f.ry(fx.y() + 0.45)
            ry = min(ry, cap)
            size *= 0.6 + 0.4 * Easing.smoothstep(0.8f, 2.0f, close.toFloat()).toDouble()
        }
        val p = s.puffs
        p.x[k] = rx
        p.y[k] = ry
        p.z[k] = rz
        p.size[k] = size.toFloat()
        p.alpha[k] = a8
        p.turn[k] = (s.spin[i] + o.toDouble() * 3.0).toFloat()
        p.cell[k] = i % 4
        return true
    }

    private fun ring(fx: LandingFx, f: FxFrame, s: State, cam: Camera) {
        val p = s.puffs
        p.count = 0
        for (i in 0 until s.n) {
            if (place(fx, f, s, cam, i, p.count)) {
                p.count++
            }
        }
        if (p.count == 0) {
            return
        }
        p.sort(cam)
        RenderState.translucent(false)
        p.draw(smokeColor(fx), fx.alpha(), null, cam, 0.0, 0.0, 1.0)
    }

    private fun smokeColor(fx: LandingFx): Int = ColorUtil.shade(color.getColor(0.5f), max(0.5f, fx.light)) or 0xFF000000.toInt()

    private fun poolMist(fx: LandingFx, f: FxFrame, s: State, cam: Camera) {
        val pr = fx.progress()
        val spread = Easing.outCubic(Easing.clamp01(pr / 0.45f))
        val thinning = 1.0f - Easing.smoothstep(0.55f, 1.0f, pr)
        val a = 0.8f * thinning * fx.alpha()
        if (a <= 0.003f) {
            return
        }
        val half = s.reach * (if (s.jump) 0.9 else 0.62) * (0.4 + 0.6 * spread.toDouble())
        val smoke = smokeColor(fx)
        RenderState.decal(true)
        RenderState.translucent(false)
        for (k in 0 until POOL_PATCHES) {
            val ang = TWO_PI * k.toDouble() / POOL_PATCHES.toDouble() + fx.rand(200 + k).toDouble()
            val off = if (k == 0) 0.0 else half * 0.35
            val x = fx.x() + cos(ang) * off
            val z = fx.z() + sin(ang) * off
            val y = Ground.y(fx.ground, x, z) + 0.004 * (k + 1).toDouble()
            if (!Ground.lastValid()) {
                continue
            }
            val rx = f.rx(x)
            val ry = f.ry(y)
            val rz = f.rz(z)
            val ka = NearCamera.dark(cam, rx, ry, rz, a * (if (k == 0) 1.0f else 0.7f))
            val turn = fx.styleTime().toDouble() * 0.15 * (if (k % 2 == 0) 1.0 else -1.0) + k.toDouble()
            Smoke.mist(rx, ry, rz, half * (if (k == 0) 1.0 else 0.75), turn, k % 4, Smoke.alphaOf(smoke, ka))
        }
        RenderState.decal(false)
    }

    private fun light(fx: LandingFx, f: FxFrame, s: State, cam: Camera) {
        val o = out(fx)
        val th = thin(fx)
        val opacity = fx.alpha()
        val ember = embers.getColor(0.5f)
        val time = fx.styleTime().toDouble()
        val root = sqrt(fx.size.toDouble())
        for (i in 0 until s.embers) {
            val r = max(0.1, s.reach * o.toDouble() * (1.0 - 0.35 * s.eLag[i]))
            val x = fx.x() + cos(s.eAngle[i]) * r + driftX(fx, s)
            val z = fx.z() + sin(s.eAngle[i]) * r + driftZ(fx, s)
            val y = Ground.y(fx.ground, x, z) + s.eHeight[i] * (0.6 + 0.4 * sin(time * 5.0 + i.toDouble()))
            val flick = 0.55f + 0.45f * sin(time * 17.0 + i.toDouble() * 2.3).toFloat()
            val k = th * flick * opacity
            val rx = f.rx(x)
            val ry = f.ry(y)
            val rz = f.rz(z)
            Smoke.ember(rx, ry, rz, (0.22 * root).toFloat(), (0.06 * root).toFloat(), ember, k * NearCamera.fade(cam, rx, ry, rz))
        }
        val edge = edgeStrength(fx)
        if (edge <= 0.01f) {
            return
        }
        val r = 0.15 * s.reach + (s.reach * 0.95 - 0.15 * s.reach) * o.toDouble() + s.reach * 0.08
        val col = alpha(edgeColor.getColor(0.5f), 0.55f * edge * th * opacity)
        RenderState.decal(true)
        Ground.ring(f, fx.ground, Textures.LINE_GLOW, fx.x() + driftX(fx, s), fx.z() + driftZ(fx, s), r, 0.12 * root, 64, null, col, 1.0f, 0.0f)
        RenderState.decal(false)
    }

    private fun edgeStrength(fx: LandingFx): Float = when (edgeLight.get()) {
        Smoke.EdgeLight.ON -> 1.0f
        Smoke.EdgeLight.AUTO -> fx.night
        else -> 0.0f
    }

    override fun stateForTest(fx: LandingFx): String? {
        val s = fx.data as State? ?: return null
        val pr = fx.progress()
        val phase = when {
            pr < 0.35f -> "rolling out"
            pr < 0.7f -> "slowing, thinning"
            pr < 1.0f -> "the pool lingering"
            else -> "gone"
        }
        return String.format(
            Locale.ROOT,
            "%s; ring %.2f of %.2f, %d puffs (%d drawn), %d embers, pool %s, edge %s (%.2f); fall %.1f (x%.2f)%s; %s, light %.2f, night %.2f",
            phase,
            s.reach * out(fx).toDouble(),
            s.reach,
            s.n,
            s.puffs.count,
            s.embers,
            if (pool.get()) "on" else "off",
            edgeLight.get().displayName(),
            edgeStrength(fx),
            fx.land.fallHeight,
            fx.land.fallScale,
            if (s.jump) ", a jump" else "",
            if (fx.lod) "far" else "near",
            fx.light,
            fx.night,
        )
    }

    private class State {
        val puffs = Smoke.Puffs(MAX_PUFFS + POOL_PATCHES)
        var n = 0
        var embers = 0
        var reach = 0.0
        var jump = false
        val angle = DoubleArray(MAX_PUFFS)
        val far = DoubleArray(MAX_PUFFS)
        val size = DoubleArray(MAX_PUFFS)
        val spin = DoubleArray(MAX_PUFFS)
        val eAngle = DoubleArray(MAX_EMBERS)
        val eLag = DoubleArray(MAX_EMBERS)
        val eHeight = DoubleArray(MAX_EMBERS)
        val wind = FloatArray(3)
    }

    private companion object {
        private const val MAX_PUFFS = 44
        private const val MAX_EMBERS = 24
        private const val POOL_PATCHES = 5
        private const val REACH = 2.1
        private const val CURL_PUSH = 0.18
        private const val SMOKE_WIND = 0.25f
        private const val SMOKE = 0xFF120E14.toInt()
        private const val EMBER = 0xFFFF4D2E.toInt()
        private const val EDGE_RED = 0xFFC1121F.toInt()

        private fun driftX(fx: LandingFx, s: State): Double = (s.wind[0] * fx.styleTime()).toDouble()

        private fun driftZ(fx: LandingFx, s: State): Double = (s.wind[2] * fx.styleTime()).toDouble()

        private fun out(fx: LandingFx): Float = Easing.outQuart(Easing.clamp01(fx.progress() / 0.7f))

        private fun thin(fx: LandingFx): Float = 1.0f - Easing.smoothstep(0.35f, 0.95f, fx.progress())
    }
}
