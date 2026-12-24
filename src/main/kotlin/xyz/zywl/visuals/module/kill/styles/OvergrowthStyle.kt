/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.kill.styles

import java.util.Locale
import xyz.zywl.visuals.core.Core
import xyz.zywl.visuals.fx.FxFrame
import xyz.zywl.visuals.fx.kit.Vines
import xyz.zywl.visuals.fx.pass.FxPass
import xyz.zywl.visuals.module.kill.KillEffectsModule
import xyz.zywl.visuals.module.kill.KillFx
import xyz.zywl.visuals.module.kill.KillStyle
import xyz.zywl.visuals.module.kill.KillStyleBase
import xyz.zywl.visuals.render.Camera
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.render.RenderState
import xyz.zywl.visuals.render.Textures
import xyz.zywl.visuals.render.Vfx
import xyz.zywl.visuals.render.look.BodyLook
import xyz.zywl.visuals.render.material.Finish
import xyz.zywl.visuals.render.material.Material
import xyz.zywl.visuals.render.material.MeshBatch
import xyz.zywl.visuals.setting.BooleanSetting
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.Displayable
import xyz.zywl.visuals.setting.ModeSetting
import xyz.zywl.visuals.setting.SliderSetting

class OvergrowthStyle(module: KillEffectsModule) : KillStyleBase(
    module,
    KillStyle.OVERGROWTH,
    ColorSetting("overgrowth.color", "Vines", "The brambles' bark.", ColorSetting.Mode.STATIC, -14734816, -12965346, 1.0),
) {
    @JvmField val thornTips: ColorSetting
    @JvmField val roses: ColorSetting
    @JvmField val vineCount: SliderSetting
    @JvmField val roseCount: SliderSetting
    @JvmField val thornDensity: SliderSetting
    @JvmField val ending: ModeSetting<Ending>
    @JvmField val petals: BooleanSetting
    private val kit = Vines(POINTS * MAX_VINES)
    private val point = DoubleArray(3)
    private val wind = FloatArray(3)

    init {
        signature(color, -14734816)
        thornTips = setting(ColorSetting("overgrowth.thornTips", "Thorn Tips", "The thorns' pale tips.", ColorSetting.Mode.STATIC, -1452088, -1, 1.0).secondary())
        signature(thornTips, -1452088)
        roses = setting(ColorSetting("overgrowth.roses", "Roses", "The roses and their petals.", ColorSetting.Mode.STATIC, -5041618, -9760982, 1.0).secondary())
        signature(roses, -5041618)
        vineCount = look(setting(SliderSetting("overgrowth.vines", "Vines", "How many brambles climb the body.", 3.0, 8.0, 5.0, 1.0)))
        roseCount = setting(SliderSetting("overgrowth.roseCount", "Roses", "How many roses bloom on the vines.", 0.0, 10.0, 6.0, 1.0))
        thornDensity = setting(SliderSetting("overgrowth.thornDensity", "Thorn Density", "How thick with thorns the vines are.", 0.0, 100.0, 60.0, 5.0).unit("%"))
        ending = setting(ModeSetting("overgrowth.ending", "Ending", "Withering into petals, or sinking into the ground.", Ending::class.java, Ending.WITHER).style(ModeSetting.Style.CHIPS))
        petals = setting(BooleanSetting("overgrowth.petals", "Petals", "Dark petals blow away as it collapses.", true))
    }

    override fun seconds(fx: KillFx): Float {
        return COLLAPSED
    }

    override fun passes(fx: KillFx): Int {
        return FxPass.SOLID.bit() or (if (fx.night > 0.01f) FxPass.GLOW.bit() else 0)
    }

    override fun start(fx: KillFx) {
        val s = State()
        var ax = fx.ctx.dirX
        var az = fx.ctx.dirZ
        var l = Math.sqrt(ax * ax + az * az)
        if (l < 1e-4) {
            ax = 0.0
            az = 1.0
            l = 1.0
        }
        s.awayX = ax / l
        s.awayZ = az / l
        val n = vines(fx)
        for (k in 0 until n) {
            s.start[k] = Math.PI * 2 * (k.toDouble() + 0.35 * hash(fx.seed, k * 3 + 1)) / n.toDouble()
            s.delay[k] = 0.12 * hash(fx.seed, k * 3 + 2)
        }
        s.roses = Math.min(MAX_ROSES, if (fx.lod) roseCount.getInt() / 2 else roseCount.getInt())
        for (i in 0 until s.roses) {
            s.roseVine[i] = i % n
            s.roseAt[i] = 0.25 + 0.65 * hash(fx.seed, 40 + i * 3)
            s.roseSize[i] = (0.1 + 0.05 * hash(fx.seed, 41 + i * 3)) * fx.size.toDouble()
        }
        fx.data = s
    }

    private fun vines(fx: KillFx): Int {
        val n = Math.min(MAX_VINES, vineCount.getInt())
        return if (fx.lod) Math.max(2, n / 2) else n
    }

    private fun sunk(fx: KillFx): Float {
        return if (ending.get() == Ending.SINK) Easing.inCubic(fx.phase(1.2f, COLLAPSED)) else 0.0f
    }

    private fun vinePoint(fx: KillFx, s: State, k: Int, u: Double, sink: Double) {
        val size = fx.size.toDouble()
        val a = s.start[k] + Math.PI * 4 * u * (if (k % 2 == 0) 1.0 else -1.0)
        val slump = if (ending.get() == Ending.WITHER) Easing.smoothstep(0.0f, 0.7f, collapsed(fx)).toDouble() else 0.0
        val r = (R_FOOT + -0.2 * u) * size * (1.0 + 0.6 * slump)
        val lean = LEAN * u * size
        point[0] = fx.ctx.feetX + Math.cos(a) * r + s.awayX * lean
        point[1] = fx.ctx.groundY + TOP * u * size * (1.0 - 0.9 * slump) - sink
        point[2] = fx.ctx.feetZ + Math.sin(a) * r + s.awayZ * lean
    }

    override fun renderPass(fx: KillFx, f: FxFrame, pass: FxPass) {
        val s = fx.data as State?
        if (s == null) {
            return
        }
        if (pass == FxPass.GLOW) {
            night(fx, f)
            return
        }
        body(fx, f)
        val cam = Vfx.camera()
        val alpha = fx.alpha()
        val c = collapsed(fx)
        val sink = sunk(fx).toDouble() * TOP * fx.size.toDouble()
        val n = vines(fx)
        val vineAlpha = alpha * (if (ending.get() == Ending.SINK) 1.0f else 1.0f - Easing.smoothstep(0.45f, 0.95f, c))
        MeshBatch.begin(Material.CUSTOM, Finish.MATTE, fx.light, 0.08f + 0.5f * fx.night, NIGHT_RIM, true, true)
        if (vineAlpha > 0.003f) {
            for (k in 0 until n) {
                vine(fx, f, s, cam, k, n, sink, vineAlpha)
            }
        }
        MeshBatch.end()
        MeshBatch.begin(Material.CUSTOM, Finish.SATIN, fx.light, 0.1f + 0.25f * fx.night, NIGHT_RIM, false, true)
        if (vineAlpha > 0.003f) {
            thorns(fx, s, n, vineAlpha)
            roses(fx, f, s, sink, vineAlpha)
        }
        if (petals.get() && ending.get() == Ending.WITHER) {
            petals(fx, f, s, alpha)
        }
        MeshBatch.end()
        RenderState.translucent(true)
    }

    private fun vine(fx: KillFx, f: FxFrame, s: State, cam: Camera, k: Int, n: Int, sink: Double, alpha: Float) {
        val g = grown(fx, s, k)
        if (g <= 0.01) {
            return
        }
        val w = withered(fx)
        val thick = 0.046 * fx.size.toDouble() * (1.0 - 0.35 * w.toDouble())
        val bark = ColorUtil.lerp(color.getColor(k.toFloat() / Math.max(1, n - 1).toFloat()), -15856630, 0.6f * w)
        val at = k * POINTS
        for (j in 0 until POINTS) {
            val u = g * j.toDouble() / (POINTS - 1).toDouble()
            vinePoint(fx, s, k, u, sink)
            val i = at + j
            kit.px[i] = f.rx(point[0])
            kit.py[i] = f.ry(point[1])
            kit.pz[i] = f.rz(point[2])
            val tip = Easing.clamp01((g - u) / 0.08 + (if (g >= 1.0) 0.35 else 0.0))
            val knots = Math.sin(u * 37.0 + k.toDouble() * 3.1) * Math.sin(u * 15.0 + k.toDouble() * 1.7)
            val under = if (point[1] < fx.ctx.groundY - 0.02) 0.0 else 1.0
            kit.rad[i] = thick * (1.0 - 0.3 * u) * (1.0 + 0.16 * knots) * Math.max(0.15, tip.toDouble()) * under
            val cc = ColorUtil.shade(bark, (0.86 + 0.18 * Math.sin(u * 31.0 + k.toDouble() * 2.3)).toFloat())
            kit.col[i] = -0x1000000 or (cc and 0xFFFFFF)
            kit.keep[i] = 1.0f
        }
        kit.frames(at, POINTS, false, f.rx(fx.ctx.feetX), f.rz(fx.ctx.feetZ))
        kit.tube(at, POINTS, false, cam, alpha)
    }

    private fun thorns(fx: KillFx, s: State, n: Int, alpha: Float) {
        val density = thornDensity.getFloat() / 100.0f
        if (density <= 0.0f) {
            return
        }
        val tip = thornTips.getColor(0.5f)
        val w = withered(fx)
        for (k in 0 until n) {
            val g = grown(fx, s, k)
            val count = Math.round(density * 22.0f)
            for (q in 0 until count) {
                val u = (q.toDouble() + 0.5 + 0.6 * (hash(k * 31 + q, 3) - 0.5)) / count.toDouble()
                if (u < 0.05 || u > g - 0.04) continue
                val at = u / Math.max(1e-6, g) * (POINTS - 1).toDouble()
                val len = 0.07 * fx.size.toDouble() * (0.8 + 0.4 * hash(k * 17 + q, 23)) * (1.0 - 0.3 * w.toDouble())
                kit.thorn(k * POINTS, POINTS, at, Math.PI * 2 * hash(k * 13 + q, 7), len, tip, w.toDouble(), alpha)
            }
        }
    }

    private fun roses(fx: KillFx, f: FxFrame, s: State, sink: Double, alpha: Float) {
        val bloom = Easing.outCubic(fx.phase(0.65f, BLOOMED))
        val w = withered(fx)
        if (bloom <= 0.0f) {
            return
        }
        val rose = roses.getColor(0.5f)
        val wilted = ColorUtil.lerp(rose, -15856630, 0.75f * w) or -0x1000000
        val open = bloom.toDouble() * (1.0 - 0.55 * w.toDouble())
        for (i in 0 until s.roses) {
            val k = s.roseVine[i]
            val g = grown(fx, s, k)
            if (s.roseAt[i] > g) continue
            vinePoint(fx, s, k, s.roseAt[i], sink)
            val x = point[0]
            val y = point[1]
            val z = point[2]
            if (y < fx.ctx.groundY) continue
            val ox = x - fx.ctx.feetX
            val oz = z - fx.ctx.feetZ
            val ol = Math.max(1e-6, Math.sqrt(ox * ox + oz * oz))
            kit.rose((fx.seed + i) and 7, f.rx(x), f.ry(y), f.rz(z), ox / ol, 0.25, oz / ol, s.roseSize[i] * (0.4 + 0.6 * bloom.toDouble()) * (1.0 - 0.25 * w.toDouble()), open, wilted, alpha)
        }
        if (fx.crit) {
            val big = Easing.outBack(fx.phase(0.85f, 1.1f), 1.4f)
            if (big > 0.0f) {
                val b = fx.rest[1]
                val tx = -s.awayX
                val tz = -s.awayZ
                val x = b.x + tx * 0.2 * fx.size.toDouble()
                val y = b.y + 0.15 * fx.size.toDouble() - sink
                val z = b.z + tz * 0.2 * fx.size.toDouble()
                kit.rose(fx.seed and 7, f.rx(x), f.ry(y), f.rz(z), tx, 0.1, tz, 0.2 * fx.size.toDouble() * big.toDouble() * (1.0 - 0.2 * w.toDouble()), Math.min(1.0, big.toDouble()) * (1.0 - 0.5 * w.toDouble()), wilted, alpha)
            }
        }
    }

    private fun body(fx: KillFx, f: FxFrame) {
        val look = fx.look
        look.kind = BodyLook.SKIN
        look.sweepTo = null
        val parts = fx.parts
        for (i in 0 until 6) {
            parts[i].copy(fx.rest[i])
        }
        val sway = Math.sin(fx.t.toDouble() * 7.0) * 0.012 * (1.0 - fx.phase(GROWN, BLOOMED).toDouble()) * fx.size.toDouble()
        val sink = sunk(fx).toDouble() * TOP * fx.size.toDouble()
        for (p in parts) {
            val h = p.y - fx.ctx.feetY
            p.x += sway * h
            p.y -= sink
            if (!(sink > 0.0)) continue
            p.clip = true
            p.cnx = 0.0
            p.cny = 1.0
            p.cnz = 0.0
            p.cd = fx.ctx.groundY + 0.002
        }
        val d = if (ending.get() == Ending.SINK) 0.0f else fx.phase(1.1f, 1.85f)
        if (d >= 1.0f) {
            return
        }
        if (d > 0.0f) {
            look.dissolve = d
            look.dissolveNoise = 0.6f
            look.sweepX = 0.0
            look.sweepY = -1.0
            look.sweepZ = 0.0
            look.sweepFrom = -(fx.ctx.feetY + 2.0)
            look.sweepLength = 2.0
            look.edgeColor = ColorUtil.shade(color.getColor(0.5f), 0.7f) or -0x1000000
            look.edgeWidth = 0.1f
        } else {
            look.dissolve = -1.0f
        }
        fx.drawBody(f)
        RenderState.translucent(true)
    }

    private fun petals(fx: KillFx, f: FxFrame, s: State, alpha: Float) {
        val c = collapsed(fx)
        if (c <= 0.0f) {
            return
        }
        if (!s.blown) {
            blow(fx, s)
        }
        val dt = Math.max(0.0, Math.min(0.1, (fx.t - s.lastT).toDouble()))
        s.lastT = fx.t
        var wx = fx.ctx.dirX * 1.4
        var wz = fx.ctx.dirZ * 1.4
        val ambience = if (fx.preview) null else Core.instance?.ambience
        if (ambience != null && ambience.windAt(fx.ctx.feetX, fx.ctx.feetY + 1.0, fx.ctx.feetZ, wind)) {
            wx = wind[0].toDouble()
            wz = wind[2].toDouble()
        }
        val petal = ColorUtil.lerp(roses.getColor(0.5f), -15856630, 0.45f) or -0x1000000
        val a = alpha * (1.0f - Easing.smoothstep(0.6f, 1.0f, c))
        val groundKeep = Math.pow(0.9, dt * 60.0)
        for (i in 0 until s.petals) {
            val flutter = Math.sin(fx.t.toDouble() * 9.0 + i.toDouble() * 1.7) * 0.9
            s.vx[i] = s.vx[i] + ((wx - s.vx[i]) * PETAL_DRAG + flutter * Math.cos(s.spin[i])) * dt
            s.vz[i] = s.vz[i] + ((wz - s.vz[i]) * PETAL_DRAG + flutter * Math.sin(s.spin[i])) * dt
            s.vy[i] = s.vy[i] + (-PETAL_GRAVITY - s.vy[i] * PETAL_DRAG * 0.6) * dt
            s.px[i] = s.px[i] + s.vx[i] * dt
            s.py[i] = s.py[i] + s.vy[i] * dt
            s.pz[i] = s.pz[i] + s.vz[i] * dt
            if (s.py[i] < fx.ctx.groundY + 0.02) {
                s.py[i] = fx.ctx.groundY + 0.02
                s.vy[i] = 0.0
                s.vx[i] = s.vx[i] * groundKeep
                s.vz[i] = s.vz[i] * groundKeep
            }
            s.spin[i] = s.spin[i] + 3.0 * dt
            s.tumble[i] = s.tumble[i] + (5.0 + 3.0 * Math.sin(i.toDouble() * 2.1)) * dt
            kit.tumblingPetal(f.rx(s.px[i]), f.ry(s.py[i]), f.rz(s.pz[i]), s.spin[i], s.tumble[i], s.size[i], petal, a)
        }
    }

    private fun blow(fx: KillFx, s: State) {
        s.blown = true
        s.lastT = fx.t
        val n = vines(fx)
        s.petals = Math.min(MAX_PETALS, Math.round((if (fx.lod) 14.0f else 28.0f) * fx.intensity) + s.roses * 2)
        for (i in 0 until s.petals) {
            var k = i % n
            val u = if (i < s.roses * 2) s.roseAt[i / 2] else 0.1 + 0.85 * hash(fx.seed, 200 + i)
            if (i < s.roses * 2) {
                k = s.roseVine[i / 2]
            }
            vinePoint(fx, s, k, u, 0.0)
            s.px[i] = point[0]
            s.py[i] = point[1]
            s.pz[i] = point[2]
            val ox = point[0] - fx.ctx.feetX
            val oz = point[2] - fx.ctx.feetZ
            val ol = Math.max(1e-6, Math.sqrt(ox * ox + oz * oz))
            val out = 0.6 + 0.8 * hash(fx.seed, 300 + i)
            s.vx[i] = ox / ol * out + fx.ctx.dirX * 0.4
            s.vy[i] = 0.4 + 0.8 * hash(fx.seed, 400 + i)
            s.vz[i] = oz / ol * out + fx.ctx.dirZ * 0.4
            s.spin[i] = Math.PI * 2 * hash(fx.seed, 500 + i)
            s.tumble[i] = Math.PI * 2 * hash(fx.seed, 600 + i)
            s.size[i] = (0.045 + 0.03 * hash(fx.seed, 700 + i)) * fx.size.toDouble()
        }
    }

    private fun night(fx: KillFx, f: FxFrame) {
        val a = fx.alpha() * fx.night * 0.14f * (1.0f - collapsed(fx))
        if (a <= 0.003f) {
            return
        }
        val b = fx.rest[1]
        Vfx.sprite(Textures.GLOW, f.rx(b.x + fx.ctx.dirX * 0.3), f.ry(b.y + 0.2), f.rz(b.z + fx.ctx.dirZ * 0.3), 2.4 * fx.size.toDouble(), 0.0f, alpha(NIGHT_RIM, a))
    }

    override fun stateForTest(fx: KillFx): String? {
        val s = fx.data as State?
        if (s == null) {
            return null
        }
        val t = fx.t
        val phase = when {
            t < GROWN -> "growing and wrapping"
            t < BLOOMED -> "blooming"
            t < WITHERED -> "withering"
            ending.get() == Ending.SINK -> "sinking"
            else -> "collapsing"
        }
        return String.format(Locale.ROOT, "%s; %d vines, %d roses, thorns %d%%, %s, %d petals out; light %.2f, night %.2f%s", phase, vines(fx), s.roses, thornDensity.getInt(), ending.get().displayName(), s.petals, fx.light, fx.night, if (fx.crit) ", crit rose" else "")
    }

    enum class Ending(private val label: String, private val help: String) : Displayable {
        WITHER("Wither", "It dries out and collapses into petals"),
        SINK("Sink into the ground", "The thicket draws the body down into the ground");

        override fun displayName(): String = label

        override fun description(): String = help
    }

    private class State {
        @JvmField var awayX = 0.0
        @JvmField var awayZ = 0.0
        @JvmField val start = DoubleArray(MAX_VINES)
        @JvmField val delay = DoubleArray(MAX_VINES)
        @JvmField val roseVine = IntArray(MAX_ROSES)
        @JvmField val roseAt = DoubleArray(MAX_ROSES)
        @JvmField val roseSize = DoubleArray(MAX_ROSES)
        @JvmField var roses = 0
        @JvmField var petals = 0
        @JvmField var blown = false
        @JvmField val px = DoubleArray(MAX_PETALS)
        @JvmField val py = DoubleArray(MAX_PETALS)
        @JvmField val pz = DoubleArray(MAX_PETALS)
        @JvmField val vx = DoubleArray(MAX_PETALS)
        @JvmField val vy = DoubleArray(MAX_PETALS)
        @JvmField val vz = DoubleArray(MAX_PETALS)
        @JvmField val spin = DoubleArray(MAX_PETALS)
        @JvmField val tumble = DoubleArray(MAX_PETALS)
        @JvmField val size = DoubleArray(MAX_PETALS)
        @JvmField var lastT = 0.0f
    }

    private companion object {
        const val GROWN = 0.7f
        const val BLOOMED = 1.0f
        const val WITHERED = 1.7f
        const val COLLAPSED = 2.4f
        const val POINTS = 26
        const val MAX_VINES = 8
        const val MAX_ROSES = 10
        const val MAX_PETALS = 48
        const val R_FOOT = 0.5
        const val TOP = 2.05
        const val LEAN = 0.18
        const val PETAL_GRAVITY = 1.6
        const val PETAL_DRAG = 2.4
        const val NIGHT_RIM = -6309633
        private fun hash(a: Int, b: Int): Double {
            var h = (a * 668265261) xor ((b + 374761393) * -1640531535)
            h = h xor (h ushr 15)
            h *= -2048144789
            h = h xor (h ushr 13)
            return ((h ushr 8) and 0xFFFFFF).toDouble() / 16777216.0
        }

        private fun grown(fx: KillFx, s: State, k: Int): Double {
            return Easing.outCubic(Easing.clamp01((fx.t.toDouble() - s.delay[k]) / (GROWN.toDouble() - s.delay[k]))).toDouble()
        }

        private fun withered(fx: KillFx): Float {
            return Easing.inOutCubic(fx.phase(BLOOMED, WITHERED))
        }

        private fun collapsed(fx: KillFx): Float {
            return fx.phase(WITHERED, COLLAPSED)
        }
    }
}
