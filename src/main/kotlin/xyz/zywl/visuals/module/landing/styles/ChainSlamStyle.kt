/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.landing.styles

import java.util.Locale
import java.util.function.BooleanSupplier
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import xyz.zywl.visuals.fx.FxFrame
import xyz.zywl.visuals.fx.Terrain
import xyz.zywl.visuals.fx.kit.Chains
import xyz.zywl.visuals.fx.kit.Clockwork
import xyz.zywl.visuals.fx.kit.Surface
import xyz.zywl.visuals.fx.look.NearCamera
import xyz.zywl.visuals.fx.pass.FxPass
import xyz.zywl.visuals.module.landing.LandingFx
import xyz.zywl.visuals.module.landing.LandingImpactModule
import xyz.zywl.visuals.module.landing.LandingStyle
import xyz.zywl.visuals.module.landing.LandingStyleBase
import xyz.zywl.visuals.render.Camera
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.render.Textures
import xyz.zywl.visuals.render.Vfx
import xyz.zywl.visuals.render.material.Finish
import xyz.zywl.visuals.render.material.Material
import xyz.zywl.visuals.render.material.MeshBatch
import xyz.zywl.visuals.setting.BooleanSetting
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.Displayable
import xyz.zywl.visuals.setting.ModeSetting
import xyz.zywl.visuals.setting.SliderSetting

class ChainSlamStyle(module: LandingImpactModule) : LandingStyleBase(
    module,
    LandingStyle.CHAIN_SLAM,
    END,
    4.3f,
    ColorSetting("chainslam.color", "Tint", "The metal's color with the Custom material.", ColorSetting.Mode.STATIC, GILT, WARM, 1.0),
) {
    @JvmField
    val material: ModeSetting<Material> = materialSetting("chainslam", Material.GOLD, "What the chains are made of. Custom takes the Tint, with a finish.")

    @JvmField
    val finish: ModeSetting<Finish> = finishSetting("chainslam", Finish.METALLIC, material)

    init {
        color.visibleWhen<ColorSetting>(BooleanSupplier { material.get() == Material.CUSTOM })
        signature(color, GILT)
    }

    @JvmField
    val chains: SliderSetting = look(setting(SliderSetting("chainslam.chains", "Chains", "How many chains whip out.", 2.0, 8.0, 5.0, 1.0)))

    @JvmField
    val length: SliderSetting = look(setting(SliderSetting("chainslam.length", "Length", "How far the chains reach.", 1.0, 4.0, 2.5, 0.25).unit(" blocks")))

    @JvmField
    val ring: ModeSetting<Ring> = setting(
        ModeSetting(
            "chainslam.ring",
            "Ring",
            "A heavy gilded ring slams down round the feet: on drops of 4 blocks or more, always, or never.",
            Ring::class.java,
            Ring.BIG_DROPS,
        ).style(ModeSetting.Style.CHIPS),
    )

    @JvmField
    val linkSize: SliderSetting = look(setting(SliderSetting("chainslam.linkSize", "Link Size", "How big the links are.", 50.0, 150.0, 100.0, 5.0).unit("%")))

    @JvmField
    val pullBack: BooleanSetting = setting(
        BooleanSetting("chainslam.pullBack", "Pull Back", "The chains pull back into the middle and vanish. Off: they lie where they fell and fade.", true),
    )

    private val a = DoubleArray(3)
    private val b = DoubleArray(3)

    override fun passes(fx: LandingFx): Int {
        val solid = if (material.get().translucent(finish.get())) FxPass.TRANSLUCENT.bit() else FxPass.SOLID.bit()
        return solid or (if (fx.lod) 0 else FxPass.GLOW.bit())
    }

    override fun start(fx: LandingFx) {
        val s = State()
        s.jump = fx.land.jump
        val n = chains.getInt() + (if (s.jump) 0 else Math.round(max(0.0f, fx.land.fallScale - 1.0f) * 4.0f))
        s.n = max(2, min(MAX_CHAINS, n))
        s.link = LINK * linkSize.getFloat() / 100.0 * sqrt(fx.size.toDouble())
        val turn = fx.rand(1) * TWO_PI
        val spacing = s.link * PITCH
        for (k in 0 until s.n) {
            val ang = turn + TWO_PI * (k + 0.3 * fx.srand(10 + k)) / s.n
            s.dx[k] = cos(ang)
            s.dz[k] = sin(ang)
            val reach = (length.getFloat() * fx.size).toDouble() * (if (s.jump) 0.45 else 1.0) * (0.85 + 0.3 * fx.rand(20 + k))
            s.points[k] = max(3, min(MAX_POINTS, ceil(reach / spacing).toInt() + 1))
            s.len[k] = (s.points[k] - 1) * spacing
        }
        val r = ring.get()
        s.ring = !s.jump && (r == Ring.ALWAYS || r == Ring.BIG_DROPS && fx.land.fallHeight >= RING_FALL)
        s.floor.hf = fx.ground
        s.floor.lift = s.link * LINK_WIDTH * 0.5
        fx.data = s
    }

    private fun faded(fx: LandingFx, s: State): Float {
        if (pullBack.get()) {
            return 0.0f
        }
        return Easing.smoothstep(if (s.jump) JUMP_WHIP else TAUT, END, fx.styleTime())
    }

    private fun whipPoint(fx: LandingFx, s: State, k: Int, u: Double, w: Float, out: DoubleArray) {
        val t = u * (s.len[k] * Easing.outCubic(w))
        val gx = fx.x() + s.dx[k] * t
        val gz = fx.z() + s.dz[k] * t
        val ground = groundAt(fx, s, gx, gz)
        val lift = 0.45 * fx.size * sin(PI * w) * u * u
        val wave = 0.12 * fx.size * sin(u * PI * 3.0 - w * 12.0) * sin(PI * u) * (1.0 - w)
        out[0] = gx - s.dz[k] * wave
        out[1] = ground + lift
        out[2] = gz + s.dx[k] * wave
    }

    private fun groundAt(fx: LandingFx, s: State, x: Double, z: Double): Double {
        val h = fx.ground.at(x, z)
        return (if (h.isNaN()) fx.y() else h) + s.floor.lift
    }

    private fun toPhysics(fx: LandingFx, s: State) {
        s.physics = true
        val spacing = s.link * PITCH
        for (k in 0 until s.n) {
            val pts = s.points[k]
            val r = s.rope[k]
            r.reset(pts, spacing, fx.x(), fx.y(), fx.z(), s.dx[k], 0.0, s.dz[k])
            for (i in 0 until pts) {
                val u = i / (pts - 1.0)
                whipPoint(fx, s, k, u, 1.0f, a)
                r.place(i, a[0], a[1], a[2])
                val kick = (if (s.jump) 0.8 else 2.2) * sqrt(fx.size.toDouble()) * sin(PI * min(1.0, u * 1.3)) * (0.8 + 0.4 * fx.rand(40 + k * 41 + i))
                r.push(i, 0.0, kick, 0.0)
            }
            r.pin(0, true, fx.x(), groundAt(fx, s, fx.x(), fx.z()), fx.z())
        }
    }

    private fun step(fx: LandingFx, s: State, f: FxFrame) {
        if (s.frame == f.frameId) {
            return
        }
        s.frame = f.frameId
        val now = fx.styleTime()
        val dt = if (s.lastTime < 0.0f) 0.0f else max(0.0f, min(0.1f, now - s.lastTime))
        s.lastTime = now
        if (!s.physics && now >= whipEnd(s)) {
            toPhysics(fx, s)
        }
        if (s.physics && dt > 0.0f) {
            for (k in 0 until s.n) {
                s.rope[k].step(dt.toDouble(), s.floor)
            }
        }
    }

    override fun renderPass(fx: LandingFx, f: FxFrame, pass: FxPass) {
        val s = fx.data as State? ?: return
        step(fx, s, f)
        if (pass == FxPass.GLOW) {
            glow(fx, f, s)
            return
        }
        val cam = Vfx.camera()
        val custom = material.get() == Material.CUSTOM
        val col = if (custom) color.getColor(0.5f) else WHITE
        val opacity = fx.alpha() * (1.0f - faded(fx, s)) * (if (custom) (col ushr 24) / 255.0f else 1.0f)
        val t = fx.styleTime()
        val glint = 0.06f + 0.5f * exp(-abs(t - whipEnd(s)) * 22.0).toFloat() + 0.35f * exp(-abs(t - PULLED) * 18.0).toFloat()
        MeshBatch.begin(material.get(), finish.get(), fx.light, RIM, WHITE, true, pass == FxPass.SOLID)
        if (opacity > 0.003f) {
            for (k in 0 until s.n) {
                chain(fx, f, s, k, col, opacity, glint, cam)
            }
        }
        ringMesh(fx, f, s, col, cam)
        MeshBatch.end()
        dust(fx, s)
    }

    private fun chain(fx: LandingFx, f: FxFrame, s: State, k: Int, col: Int, opacity: Float, glint: Float, cam: Camera) {
        val pts = s.points[k]
        if (!s.physics) {
            val w = whip(fx, s)
            if (w <= 0.0f) {
                return
            }
            whipPoint(fx, s, k, 0.0, w, a)
            for (i in 1 until pts) {
                whipPoint(fx, s, k, i / (pts - 1.0), w, b)
                link(f, s, a, b, i, col, opacity, glint, cam)
                b.copyInto(a)
            }
            return
        }
        val r = s.rope[k]
        val pull = if (pullBack.get()) pulled(fx, s) else 0.0f
        val shift = (pull * (pts - 1)).toDouble()
        if (shift >= pts - 1.001) {
            return
        }
        along(r, pts, shift, a)
        for (i in 1 until pts) {
            val at = i + shift
            if (at > pts - 1) {
                break
            }
            along(r, pts, at, b)
            link(f, s, a, b, i, col, opacity, glint, cam)
            b.copyInto(a)
        }
    }

    private fun link(f: FxFrame, s: State, p: DoubleArray, q: DoubleArray, i: Int, col: Int, opacity: Float, glint: Float, cam: Camera) {
        val x0 = f.rx(p[0])
        val y0 = f.ry(p[1])
        val z0 = f.rz(p[2])
        val x1 = f.rx(q[0])
        val y1 = f.ry(q[1])
        val z1 = f.rz(q[2])
        val vis = opacity * NearCamera.fade(cam, (x0 + x1) * 0.5, (y0 + y1) * 0.5, (z0 + z1) * 0.5)
        if (vis <= 0.003f) {
            return
        }
        Chains.linkBetween(x0, y0, z0, x1, y1, z1, 0.0, 1.0, 0.0, (i and 1) == 1, s.link, ColorUtil.withAlpha(col, vis), glint, true)
    }

    private fun ringMesh(fx: LandingFx, f: FxFrame, s: State, col: Int, cam: Camera) {
        val rise = ringIn(fx, s)
        if (rise <= 0.0f) {
            return
        }
        val t = fx.styleTime()
        val gone = Easing.smoothstep(0.85f, END, t)
        val drop = (1.0 - Easing.outBack(rise, 1.6f)) * 1.1 * fx.size
        val sink = gone * RING_T * 1.2 * fx.size
        val cx = f.rx(fx.x())
        val cy = f.ry(fx.y() + 0.045 * fx.size + drop - sink)
        val cz = f.rz(fx.z())
        val vis = fx.alpha() * Easing.clamp01(rise * 4.0f) * (1.0f - gone) * NearCamera.fade(cam, cx, cy, cz)
        if (vis <= 0.003f) {
            return
        }
        val grow = 1.0 + 0.3 * (1.0 - rise)
        Clockwork.ring(
            cx, cy, cz, 0.0, 1.0, 0.0, 1.0, 0.0, 0.0, 0.0, 0.0, 1.0,
            RING_IN * fx.size * grow, RING_OUT * fx.size * grow, RING_T * fx.size, 48,
            ColorUtil.withAlpha(col, vis), 0.06f + 0.4f * exp(-abs(t - 0.18f) * 20.0).toFloat(),
        )
    }

    private fun dust(fx: LandingFx, s: State) {
        if (fx.lod || !s.ring || s.dusted || !(fx.styleTime() >= 0.17f)) {
            return
        }
        s.dusted = true
        val n = fx.count(14.0f)
        val r = RING_OUT * fx.size
        for (i in 0 until n) {
            val ang = TWO_PI * i / n + fx.rand(70 + i) * 0.4
            val v = 0.7f + fx.rand(90 + i) * 0.6f
            fx.particles.spawn(
                8, fx.x() + cos(ang) * r, fx.y() + 0.05, fx.z() + sin(ang) * r,
                cos(ang).toFloat() * v, 0.25f + fx.rand(110 + i) * 0.3f, sin(ang).toFloat() * v, fx.seconds(0.8f), 0.3f * fx.size,
            ).end(0.7f).drag(2.2f).color(ColorUtil.lerp(fx.land.blockColor, DUST, 0.5f)).alpha(0.55f * fx.alpha()).wind(DUST_WIND)
        }
    }

    private fun glow(fx: LandingFx, f: FxFrame, s: State) {
        val cam = Vfx.camera()
        val t = fx.styleTime()
        val opacity = fx.alpha()
        if (s.physics) {
            val run = Easing.clamp01((t - whipEnd(s)) / 0.22f)
            if (run > 0.0f && run < 1.0f) {
                for (k in 0 until s.n) {
                    val pts = s.points[k]
                    along(s.rope[k], pts, (run * (pts - 1)).toDouble(), a)
                    val x = f.rx(a[0])
                    val y = f.ry(a[1] + 0.05)
                    val z = f.rz(a[2])
                    val k2 = sin(PI * run).toFloat() * opacity * NearCamera.fade(cam, x, y, z)
                    Vfx.sprite(Textures.SPARKLE, x, y, z, 0.35 * sqrt(fx.size.toDouble()), run * 3.0f, core(WARM, 0.8f * k2))
                }
            }
        }
        if (s.ring) {
            val flash = exp(-abs(t - 0.18f) * 16.0).toFloat() * Easing.clamp01((t - 0.12f) * 30.0f)
            if (flash > 0.01f) {
                val x = f.rx(fx.x())
                val y = f.ry(fx.y() + 0.1)
                val z = f.rz(fx.z())
                Vfx.sprite(Textures.GLOW, x, y, z, 2.6 * fx.size, 0.0f, alpha(WARM, 0.35f * flash * opacity * NearCamera.fade(cam, x, y, z)))
            }
        }
        if (pullBack.get()) {
            val end = if (s.jump) JUMP_PULLED else PULLED
            val last = exp(-abs(t - end) * 14.0).toFloat() * Easing.clamp01((t - end + 0.15f) * 8.0f)
            if (last > 0.01f) {
                val x = f.rx(fx.x())
                val y = f.ry(fx.y() + 0.12)
                val z = f.rz(fx.z())
                val k = last * opacity * NearCamera.fade(cam, x, y, z)
                Vfx.sprite(Textures.GLOW, x, y, z, 1.2 * sqrt(fx.size.toDouble()), 0.0f, alpha(WARM, 0.4f * k))
                Vfx.sprite(Textures.SPARKLE, x, y, z, 0.7 * sqrt(fx.size.toDouble()), t * 2.0f, core(WARM, 0.9f * k))
            }
        }
    }

    override fun stateForTest(fx: LandingFx): String? {
        val s = fx.data as State? ?: return null
        val t = fx.styleTime()
        val phase = when {
            t < whipEnd(s) -> "whipping out"
            s.jump -> if (t < JUMP_PULLED) "pulling back" else "gone"
            t < TAUT -> "taut, bouncing"
            t < PULLED -> if (pullBack.get()) "pulling back" else "lying, fading"
            else -> "the last glint"
        }
        var stretch = 0.0
        if (s.physics) {
            for (k in 0 until s.n) {
                stretch = max(stretch, s.rope[k].stretchForTest())
            }
        }
        var shortest = Double.MAX_VALUE
        var longest = 0.0
        for (k in 0 until s.n) {
            shortest = min(shortest, s.len[k])
            longest = max(longest, s.len[k])
        }
        return String.format(
            Locale.ROOT,
            "%s; %d chains of %.2f-%.2f blocks, links %.3f, %s; ring %s; fall %.1f (x%.2f)%s; stretch %.4f; %s, light %.2f",
            phase,
            s.n,
            shortest,
            longest,
            s.link,
            material.get().displayName(),
            if (s.ring) String.format(Locale.ROOT, "%.2f", ringIn(fx, s)) else "no",
            fx.land.fallHeight,
            fx.land.fallScale,
            if (s.jump) ", a jump" else "",
            stretch,
            if (fx.lod) "far" else "near",
            fx.light,
        )
    }

    enum class Ring(private val label: String, private val details: String) : Displayable {
        BIG_DROPS("On big drops", "From 4 blocks of fall"),
        ALWAYS("Always", "On every landing"),
        NEVER("Never", "No ring"),
        ;

        override fun displayName(): String = label

        override fun description(): String = details
    }

    private class Floor : Surface {
        lateinit var hf: Terrain.HeightField
        var lift = 0.0

        override fun at(x: Double, y: Double, z: Double): Double {
            val h = hf.at(x, z)
            return if (h.isNaN()) h else h + lift
        }
    }

    private class State {
        var n = 0
        val dx = DoubleArray(MAX_CHAINS)
        val dz = DoubleArray(MAX_CHAINS)
        val len = DoubleArray(MAX_CHAINS)
        val points = IntArray(MAX_CHAINS)
        val rope = Array(MAX_CHAINS) { Chains.Rope() }
        val floor = Floor()
        var link = 0.0
        var physics = false
        var ring = false
        var jump = false
        var lastTime = -1.0f
        var frame = -1L
        var dusted = false
    }

    private companion object {
        private const val WHIP = 0.25f
        private const val TAUT = 0.6f
        private const val PULLED = 1.0f
        private const val END = 1.2f
        private const val JUMP_WHIP = 0.18f
        private const val JUMP_PULLED = 0.5f
        private const val MAX_CHAINS = 8
        private const val MAX_POINTS = 40
        private const val LINK = 0.21
        private const val PITCH = 0.72
        private const val LINK_WIDTH = 0.54
        private const val RING_IN = 0.72
        private const val RING_OUT = 0.92
        private const val RING_T = 0.09
        private const val RING_FALL = 4.0f
        private const val RIM = 0.16f
        private const val DUST_WIND = 0.3f
        private const val GILT = 0xFFE8B84A.toInt()
        private const val WARM = 0xFFFFE7A3.toInt()
        private const val DUST = 0xFFB8A888.toInt()
        private const val WHITE = 0xFFFFFFFF.toInt()

        private fun whipEnd(s: State): Float = if (s.jump) JUMP_WHIP else WHIP

        private fun whip(fx: LandingFx, s: State): Float = Easing.clamp01(fx.styleTime() / whipEnd(s))

        private fun pulled(fx: LandingFx, s: State): Float {
            val from = if (s.jump) JUMP_WHIP else TAUT
            val to = if (s.jump) JUMP_PULLED else PULLED
            return Easing.inOutCubic(Easing.clamp01((fx.styleTime() - from) / (to - from)))
        }

        private fun ringIn(fx: LandingFx, s: State): Float = if (s.ring) Easing.clamp01((fx.styleTime() - 0.04f) / 0.14f) else 0.0f

        private fun along(r: Chains.Rope, pts: Int, at: Double, out: DoubleArray) {
            val i = max(0, min(pts - 2, floor(at).toInt()))
            val t = max(0.0, min(1.0, at - i))
            out[0] = r.x(i) + (r.x(i + 1) - r.x(i)) * t
            out[1] = r.y(i) + (r.y(i + 1) - r.y(i)) * t
            out[2] = r.z(i) + (r.z(i + 1) - r.z(i)) * t
        }
    }
}
