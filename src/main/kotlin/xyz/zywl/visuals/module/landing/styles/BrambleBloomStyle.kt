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
import xyz.zywl.visuals.fx.FxFrame
import xyz.zywl.visuals.fx.Ground
import xyz.zywl.visuals.fx.Terrain
import xyz.zywl.visuals.fx.kit.Surface
import xyz.zywl.visuals.fx.kit.Vines
import xyz.zywl.visuals.fx.look.NearCamera
import xyz.zywl.visuals.fx.pass.FxPass
import xyz.zywl.visuals.module.landing.LandingFx
import xyz.zywl.visuals.module.landing.LandingImpactModule
import xyz.zywl.visuals.module.landing.LandingStyle
import xyz.zywl.visuals.module.landing.LandingStyleBase
import xyz.zywl.visuals.render.Camera
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.render.Vfx
import xyz.zywl.visuals.render.material.Finish
import xyz.zywl.visuals.render.material.Material
import xyz.zywl.visuals.render.material.MeshBatch
import xyz.zywl.visuals.setting.BooleanSetting
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.SliderSetting

class BrambleBloomStyle(module: LandingImpactModule) : LandingStyleBase(
    module,
    LandingStyle.BRAMBLE_BLOOM,
    END,
    4.3f,
    ColorSetting("bramblebloom.color", "Vines", "The brambles' bark.", ColorSetting.Mode.STATIC, BARK, 0xFF3A2A1C.toInt(), 1.0),
) {
    init {
        signature(color, BARK)
    }

    @JvmField
    val tipColor: ColorSetting = setting(
        ColorSetting("bramblebloom.tips", "Thorn Tips", "The thorns' pale tips.", ColorSetting.Mode.STATIC, TIP, 0xFFFFF4E8.toInt(), 1.0).secondary(),
    ).also { signature(it, TIP) }

    @JvmField
    val roseColor: ColorSetting = setting(
        ColorSetting("bramblebloom.roses", "Roses", "The roses at the runners' tips, and their petals.", ColorSetting.Mode.STATIC, ROSE_RED, 0xFF5E0A1A.toInt(), 1.0)
            .secondary(),
    ).also { signature(it, ROSE_RED) }

    @JvmField
    val runners: SliderSetting = look(setting(SliderSetting("bramblebloom.runners", "Runners", "How many vines burst out.", 3.0, 10.0, 6.0, 1.0)))

    @JvmField
    val length: SliderSetting = setting(SliderSetting("bramblebloom.length", "Length", "How far the runners reach.", 1.0, 4.0, 2.0, 0.1).unit(" blocks"))

    @JvmField
    val roses: BooleanSetting = setting(BooleanSetting("bramblebloom.rosesOn", "Roses", "Roses bloom at the runners' tips.", true))

    @JvmField
    val thornDensity: SliderSetting =
        look(setting(SliderSetting("bramblebloom.thorns", "Thorn Density", "How thick with thorns the runners are.", 0.0, 100.0, 60.0, 5.0).unit("%")))

    @JvmField
    val curl: SliderSetting = setting(SliderSetting("bramblebloom.curl", "Curl", "How much the runners curl as they go.", 0.0, 100.0, 50.0, 5.0).unit("%"))

    private val kit = Vines(MAX_RUNNERS * POINTS)
    private val floor = Floor()

    override fun passes(fx: LandingFx): Int = FxPass.SOLID.bit()

    override fun start(fx: LandingFx) {
        val s = State()
        s.jump = fx.land.jump
        s.scale = fx.size.toDouble()
        val k = fx.land.fallScale
        val n = if (s.jump) max(3, Math.round(runners.getInt() * 0.6f)) else Math.round(runners.getInt() * (0.8f + 0.25f * k))
        s.n = max(3, min(MAX_RUNNERS, n))
        val base = length.getFloat() * sqrt(s.scale) * (if (s.jump) 0.45 else 1.0)
        val turn = fx.rand(1) * TWO_PI
        val c = curl.getFloat() / 100.0
        for (r in 0 until s.n) {
            val a = turn + TWO_PI * (r + 0.35 * (fx.rand(10 + r) - 0.5)) / s.n
            val dir = if (r % 2 == 0) 1.0 else -1.0
            val len = base * (0.75 + 0.4 * fx.rand(30 + r))
            val ph = fx.rand(50 + r) * TWO_PI
            var x = fx.x() + cos(a) * START * s.scale
            var z = fx.z() + sin(a) * START * s.scale
            val step = len / LAST
            for (j in 0 until POINTS) {
                val i = r * POINTS + j
                s.wx[i] = x
                s.wz[i] = z
                val u = j.toDouble() / LAST
                val th = a + dir * c * (0.45 * u + 2.8 * u * u * u) + 0.22 * sin(u * 7.0 + ph)
                x += cos(th) * step
                z += sin(th) * step
            }
            s.delay[r] = 0.04f * fx.rand(70 + r)
            s.rx[r] = Double.NaN
        }
        fx.data = s
    }

    override fun renderPass(fx: LandingFx, f: FxFrame, pass: FxPass) {
        val s = fx.data as State? ?: return
        val t = fx.styleTime()
        val opacity = fx.alpha()
        if (s.jump && t >= JUMP_GONE || opacity <= 0.003f) {
            return
        }
        val cam = Vfx.camera()
        floor.hf = fx.ground
        val w = wither(fx, s)
        val sink = sunk(fx, s)
        val vines = sink < 0.999f
        val points = if (fx.lod) POINTS / 2 else POINTS
        if (vines) {
            MeshBatch.begin(Material.CUSTOM, Finish.MATTE, fx.light, 0.1f + 0.55f * fx.night, NIGHT_RIM, true, true)
            for (r in 0 until s.n) {
                runner(fx, f, s, cam, r, points, w, sink, opacity)
            }
            MeshBatch.end()
        }
        MeshBatch.begin(Material.CUSTOM, Finish.SATIN, fx.light, 0.1f + 0.25f * fx.night, NIGHT_RIM, false, true)
        val blooming = roses.get() && !s.jump
        if (vines) {
            for (r in 0 until s.n) {
                if (!fx.lod) {
                    thorns(fx, s, r, points, w, opacity)
                }
                if (blooming) {
                    rose(fx, f, s, cam, r, w, sink, opacity)
                }
            }
        }
        if (blooming && !fx.lod) {
            if (!s.shed && t >= SHED) {
                shed(fx, s)
            }
            petals(fx, f, s, cam, t, opacity)
        }
        MeshBatch.end()
    }

    private fun runner(fx: LandingFx, f: FxFrame, s: State, cam: Camera, r: Int, points: Int, w: Float, sink: Float, opacity: Float) {
        val g = grown(fx, s, r)
        if (g <= 0.01) {
            s.rx[r] = Double.NaN
            return
        }
        val at = r * POINTS
        val bark = ColorUtil.lerp(color.getColor(r.toFloat() / max(1, s.n - 1)), WITHERED, 0.6f * w)
        val thick = THICK * sqrt(s.scale) * (if (s.jump) 0.75 else 1.0) * (1.0 - 0.45 * w)
        val mine = fx.land.self && f.firstPerson
        for (j in 0 until points) {
            val u = g * j / (points - 1.0)
            val idx = u * LAST
            val j0 = min(LAST - 1, idx.toInt())
            val fr = idx - j0
            val i0 = at + j0
            val x = s.wx[i0] + (s.wx[i0 + 1] - s.wx[i0]) * fr
            val z = s.wz[i0] + (s.wz[i0 + 1] - s.wz[i0]) * fr
            val i = at + j
            kit.px[i] = f.rx(x)
            kit.py[i] = f.ry(fx.y())
            kit.pz[i] = f.rz(z)
            val tip = Easing.clamp01((g - u) / 0.08 + if (g >= 0.999) 0.4 else 0.0).toDouble()
            val knots = sin(u * 37.0 + r * 3.1) * sin(u * 13.0 + r * 1.7)
            kit.rad[i] = thick * (1.0 - 0.55 * u) * (1.0 + 0.15 * knots) * max(0.18, tip)
            val c = ColorUtil.shade(bark, (0.86 + 0.16 * sin(u * 23.0 + r * 2.3)).toFloat())
            kit.col[i] = OPAQUE or (c and 0xFFFFFF)
            kit.keep[i] = 1.0f
        }
        val lift = -(thick * 2.3 + 0.012) * sink
        val n = kit.followGround(at, points, floor, f.viewX, f.viewY, f.viewZ, lift)
        if (n < 2) {
            s.rx[r] = Double.NaN
            return
        }
        if (mine) {
            for (i in at until at + n) {
                kit.keep[i] = NearCamera.dark(cam, kit.px[i], kit.py[i], kit.pz[i], 1.0f)
            }
        }
        kit.groundFrames(at, n)
        kit.tube(at, n, false, cam, opacity)
        val e = at + n - 1
        s.rx[r] = kit.px[e] + f.viewX
        s.ry[r] = kit.py[e] + f.viewY
        s.rz[r] = kit.pz[e] + f.viewZ
        s.rax[r] = kit.tx[e]
        s.raz[r] = kit.tz[e]
        s.reached[r] = n
    }

    private fun thorns(fx: LandingFx, s: State, r: Int, points: Int, w: Float, opacity: Float) {
        val density = thornDensity.getFloat() / 100.0f
        val g = grown(fx, s, r)
        if (density <= 0.0f || g <= 0.05 || s.rx[r].isNaN()) {
            return
        }
        val n = s.reached[r]
        val reach = length.getFloat() * sqrt(s.scale) * (if (s.jump) 0.45 else 1.0)
        val count = max(1, Math.round(density * 6.0f * reach.toFloat()))
        val tip = tipColor.getColor(0.5f)
        val flare = 0.35 + 0.65 * g
        for (q in 0 until count) {
            val u = (q + 0.5 + 0.6 * (hash(r * 31 + q, 3) - 0.5)) / count
            if (u < 0.06 || u > g - 0.04) {
                continue
            }
            val atPoint = u / g * (points - 1)
            if (atPoint > n - 1.05) {
                continue
            }
            val around = (if (q % 2 == 0) 1.0 else -1.0) * (0.35 + 0.9 * hash(r * 13 + q, 7))
            val len = 0.085 * sqrt(s.scale) * flare * (0.8 + 0.4 * hash(r * 17 + q, 23)) * (1.0 - 0.4 * w)
            kit.thorn(r * POINTS, n, atPoint, around, len, tip, w.toDouble(), opacity)
        }
    }

    private fun rose(fx: LandingFx, f: FxFrame, s: State, cam: Camera, r: Int, w: Float, sink: Float, opacity: Float) {
        val bud = Easing.smoothstep(0.55f, 0.95f, grown(fx, s, r).toFloat())
        if (bud <= 0.01f || s.rx[r].isNaN()) {
            return
        }
        val open = max(0.0, bloom(fx, s, r))
        val size = ROSE * s.scale * (0.85 + 0.3 * hash(r, 41)) * (0.3 + 0.7 * min(1.0, open)) * bud * (1.0 - 0.3 * sink)
        val ax = s.rax[r] * 0.4
        val az = s.raz[r] * 0.4
        val al = sqrt(ax * ax + 1.0 + az * az)
        val col = ColorUtil.lerp(roseColor.getColor(0.5f), WITHERED, 0.7f * w) or OPAQUE
        val x = f.rx(s.rx[r])
        val y = f.ry(s.ry[r]) - size * 0.3 * sink
        val z = f.rz(s.rz[r])
        val a = if (fx.land.self && f.firstPerson) NearCamera.dark(cam, x, y, z, opacity) else opacity
        kit.rose((fx.seed + r) and 7, x, y, z, ax / al, 1.0 / al, az / al, size, min(1.1, open) * (1.0 - 0.35 * w), col, a)
    }

    private fun shed(fx: LandingFx, s: State) {
        s.shed = true
        for (r in 0 until s.n) {
            if (s.petals >= MAX_PETALS) {
                break
            }
            if (s.rx[r].isNaN()) {
                continue
            }
            val count = if (hash(r, 61) > 0.5) 3 else 2
            for (q in 0 until count) {
                if (s.petals >= MAX_PETALS) {
                    break
                }
                val key = r * 7 + q
                val a = TWO_PI * hash(key, 67)
                val d = (0.08 + 0.22 * hash(key, 71)) * sqrt(s.scale)
                val x = s.rx[r] + cos(a) * d
                val z = s.rz[r] + sin(a) * d
                val y = Ground.y(fx.ground, x, z)
                if (!Ground.lastValid()) {
                    continue
                }
                val i = s.petals++
                s.px[i] = x
                s.py[i] = y + 0.012
                s.pz[i] = z
                s.spin[i] = TWO_PI * hash(key, 73)
                s.tumble[i] = 0.08 + 0.25 * hash(key, 79)
                s.psize[i] = ROSE * s.scale * (0.45 + 0.2 * hash(key, 83))
            }
        }
    }

    private fun petals(fx: LandingFx, f: FxFrame, s: State, cam: Camera, t: Float, opacity: Float) {
        if (s.petals == 0) {
            return
        }
        val a = opacity * Easing.smoothstep(SHED, 0.95f, t) * (1.0f - Easing.smoothstep(SINK, END, t))
        if (a <= 0.003f) {
            return
        }
        val petal = ColorUtil.lerp(roseColor.getColor(0.5f), WITHERED, 0.3f) or OPAQUE
        val mine = fx.land.self && f.firstPerson
        for (i in 0 until s.petals) {
            val x = f.rx(s.px[i])
            val y = f.ry(s.py[i])
            val z = f.rz(s.pz[i])
            kit.tumblingPetal(x, y, z, s.spin[i], s.tumble[i], s.psize[i], petal, if (mine) NearCamera.dark(cam, x, y, z, a) else a)
        }
    }

    override fun stateForTest(fx: LandingFx): String? {
        val s = fx.data as State? ?: return null
        val t = fx.styleTime()
        val phase = if (s.jump) {
            when {
                t < JUMP_GROW -> "whipping out"
                t < JUMP_WITHER -> "out"
                t < JUMP_GONE -> "withering"
                else -> "gone"
            }
        } else {
            when {
                t < GROW -> "runners shooting out"
                t < BLOOM -> "roses blooming"
                t < HOLD -> "holding"
                t < SINK -> "withering, sinking"
                t < END -> "the petals fading"
                else -> "gone"
            }
        }
        val reached = (0 until s.n).count { !s.rx[it].isNaN() }
        return String.format(
            Locale.ROOT,
            "%s; %d runners (%d reached), grown %.2f, roses %s (open %.2f), wither %.2f, sunk %.2f, %d petals, curl %.0f%%; fall %.1f (x%.2f)%s; %s, light %.2f, night %.2f",
            phase,
            s.n,
            reached,
            grown(fx, s, 0),
            if (roses.get() && !s.jump) "on" else "off",
            bloom(fx, s, 0),
            wither(fx, s),
            sunk(fx, s),
            s.petals,
            curl.getFloat(),
            fx.land.fallHeight,
            fx.land.fallScale,
            if (s.jump) ", a jump" else "",
            if (fx.lod) "far" else "near",
            fx.light,
            fx.night,
        )
    }

    private class Floor : Surface {
        lateinit var hf: Terrain.HeightField

        override fun at(x: Double, y: Double, z: Double): Double = hf.at(x, z)
    }

    private class State {
        var n = 0
        var petals = 0
        var jump = false
        var shed = false
        var scale = 0.0
        val wx = DoubleArray(MAX_RUNNERS * POINTS)
        val wz = DoubleArray(MAX_RUNNERS * POINTS)
        val delay = FloatArray(MAX_RUNNERS)
        val reached = IntArray(MAX_RUNNERS)
        val rx = DoubleArray(MAX_RUNNERS)
        val ry = DoubleArray(MAX_RUNNERS)
        val rz = DoubleArray(MAX_RUNNERS)
        val rax = DoubleArray(MAX_RUNNERS)
        val raz = DoubleArray(MAX_RUNNERS)
        val px = DoubleArray(MAX_PETALS)
        val py = DoubleArray(MAX_PETALS)
        val pz = DoubleArray(MAX_PETALS)
        val spin = DoubleArray(MAX_PETALS)
        val tumble = DoubleArray(MAX_PETALS)
        val psize = DoubleArray(MAX_PETALS)
    }

    private companion object {
        private const val GROW = 0.25f
        private const val BLOOM = 0.45f
        private const val HOLD = 0.75f
        private const val SHED = 0.83f
        private const val SINK = 1.25f
        private const val END = 1.5f
        private const val JUMP_GROW = 0.15f
        private const val JUMP_WITHER = 0.2f
        private const val JUMP_GONE = 0.55f
        private const val MAX_RUNNERS = 14
        private const val POINTS = 30
        private const val LAST = POINTS - 1
        private const val MAX_PETALS = 42
        private const val NIGHT_RIM = 0xFFC9D4FF.toInt()
        private const val BARK = 0xFF1F2A20.toInt()
        private const val TIP = 0xFFE9D7C8.toInt()
        private const val ROSE_RED = 0xFFB3122E.toInt()
        private const val WITHERED = 0xFF0E0C0A.toInt()
        private const val OPAQUE = 0xFF000000.toInt()
        private const val THICK = 0.045
        private const val ROSE = 0.13
        private const val START = 0.06

        private fun grown(fx: LandingFx, s: State, r: Int): Double {
            val t = fx.styleTime() - s.delay[r]
            return Easing.outCubic(Easing.clamp01(t / (if (s.jump) JUMP_GROW else GROW))).toDouble()
        }

        private fun wither(fx: LandingFx, s: State): Float {
            val t = fx.styleTime()
            return if (s.jump) Easing.smoothstep(JUMP_WITHER, JUMP_GONE, t) else Easing.smoothstep(HOLD, SINK, t)
        }

        private fun sunk(fx: LandingFx, s: State): Float {
            val t = fx.styleTime()
            return if (s.jump) Easing.smoothstep(0.3f, JUMP_GONE, t) else Easing.inCubic(Easing.clamp01((t - HOLD - 0.1f) / 0.4f))
        }

        private fun bloom(fx: LandingFx, s: State, r: Int): Double {
            val t = fx.styleTime() - s.delay[r]
            return Easing.outBack(Easing.clamp01((t - GROW) / (BLOOM - GROW)), 1.6f).toDouble()
        }

        private fun hash(a: Int, b: Int): Double {
            var h = (a * 668265261) xor ((b + 374761393) * -1640531535)
            h = h xor (h ushr 15)
            h *= -2048144789
            h = h xor (h ushr 13)
            return (h ushr 8).toDouble() / 1.6777216E7
        }
    }
}
