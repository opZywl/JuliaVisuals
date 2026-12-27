/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.trails.styles

import net.minecraft.client.Minecraft
import xyz.zywl.visuals.fx.kit.Ink
import xyz.zywl.visuals.fx.look.NearCamera
import xyz.zywl.visuals.fx.pass.FxPass
import xyz.zywl.visuals.fx.trail.GroundCache
import xyz.zywl.visuals.fx.trail.TrailAnchor
import xyz.zywl.visuals.module.trails.PlayerTrail
import xyz.zywl.visuals.module.trails.TrailFrame
import xyz.zywl.visuals.module.trails.TrailStyle
import xyz.zywl.visuals.module.trails.TrailStyleBase
import xyz.zywl.visuals.module.trails.TrailsModule
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.render.RenderState
import xyz.zywl.visuals.render.Vfx
import xyz.zywl.visuals.render.stroke.Strokes
import xyz.zywl.visuals.setting.BooleanSetting
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.Displayable
import xyz.zywl.visuals.setting.ModeSetting
import xyz.zywl.visuals.setting.SliderSetting

class BrushstrokeStyle(module: TrailsModule) : TrailStyleBase(
    module, TrailStyle.BRUSHSTROKE,
    spec().color("Ink", -15461356).signature(-10855846).size(0.05, 0.6, 0.25, 0.01).taper(25.0).length(1.6).anchor(TrailAnchor.FEET, false).fade(TrailStyleBase.FadeCurve.LATE),
) {
    @JvmField val seal: ColorSetting
    @JvmField val orientation: ModeSetting<Orientation>
    @JvmField val dryness: SliderSetting
    @JvmField val splatter: SliderSetting
    @JvmField val sealOn: BooleanSetting
    @JvmField val sealDesign: ModeSetting<Ink.SealDesign>
    private val brush = Strokes.Style()
    private val ground = GroundCache()

    init {
        seal = signatureColor("seal", "Seal", "The red seal stamped where you stop.", -3660241, -8776672)
        doesNotApply(glow)
        orientation = setting(ModeSetting("brushstroke.orientation", "Orientation", "Flat on the ground, turned to you, or standing along your path.", Orientation::class.java, Orientation.GROUND).style(ModeSetting.Style.CHIPS))
        dryness = setting(SliderSetting("brushstroke.dryness", "Dryness", "How soon the brush runs dry into bristle streaks.", 0.0, 100.0, 50.0, 5.0).unit("%"))
        splatter = setting(SliderSetting("brushstroke.splatter", "Splatter on Turns", "How many ink droplets sharp turns fling.", 0.0, 100.0, 40.0, 5.0).unit("%"))
        sealOn = setting(BooleanSetting("brushstroke.sealOn", "Seal When I Stop", "A red seal stamps at the head of the stroke where you stop.", true))
        sealDesign = setting(ModeSetting("brushstroke.sealDesign", "Seal Design", "The seal's crest.", Ink.SealDesign::class.java, Ink.SealDesign.SUN).style(ModeSetting.Style.CHIPS).visibleWhen<ModeSetting<Ink.SealDesign>> { sealOn.get() })
    }

    protected override fun addLookTargets(out: MutableList<SliderSetting>) {
        out.add(splatter)
    }

    override fun passes(): Int {
        return FxPass.TRANSLUCENT.bit()
    }

    protected override fun newStore(): TrailStyleBase.Store {
        return Drops()
    }

    override fun renderPass(p: PlayerTrail, f: TrailFrame, pass: FxPass) {
        val s = p.shape
        val mine = p.self && !f.preview && Minecraft.getMinecraft().gameSettings.thirdPersonView == 0
        if (s != null) {
            for (k in 0 until s.runs) {
                stroke(p, f, k, mine)
            }
        }
        if (!p.ghost) {
            if (splatter.getFloat() > 0.0f && !p.reduced && !p.isShot && spawnPass(pass)) {
                turns(p, f)
            }
            if (sealOn.get() && !p.isShot) {
                stamp(p, f)
            }
        }
    }

    private fun stroke(p: PlayerTrail, f: TrailFrame, k: Int, mine: Boolean) {
        val filled = fill(p, f, k, size.getFloat(), -1.0f, 0.0f)
        if (filled < 2) {
            return
        }
        val n = Math.min(filled, 512)
        val o = if (p.isShot) Orientation.FACING else orientation.get()
        var last: Double = Double.NaN
        for (j in 0 until n) {
            val i = filled - 1 - j
            val x = Vfx.X[i]
            var y: Double = Vfx.Y[i]
            val z = Vfx.Z[i]
            if (o == Orientation.GROUND) {
                val wx = x + f.viewX
                val feet = y + f.viewY - 0.06
                val wz = z + f.viewZ
                var g: Double = ground.surface(f.world, wx, feet, wz, 0.6, 3.0)
                if (g.isNaN()) {
                    g = if (last.isNaN()) feet else last
                }
                last = g
                y = g - f.viewY + 0.008
            }
            Strokes.X[j] = x
            Strokes.Y[j] = y
            Strokes.Z[j] = z
            Strokes.PC[j] = Vfx.C[i] or ALPHA_MASK
            var a: Float = POINT_ALPHA[i]
            if (mine) {
                a = NearCamera.dark(Vfx.camera(), x, y, z, a)
            }
            Strokes.A[j] = a
        }
        if (o == Orientation.UPRIGHT) {
            for (j in 0 until n) {
                val a = Math.max(0, j - 1)
                val b = Math.min(n - 1, j + 1)
                val tx = Strokes.X[b] - Strokes.X[a]
                val tz = Strokes.Z[b] - Strokes.Z[a]
                val tl = Math.sqrt(tx * tx + tz * tz)
                Strokes.NX[j] = if (tl < 1e-6) 1.0 else -tz / tl
                Strokes.NY[j] = 0.0
                Strokes.NZ[j] = if (tl < 1e-6) 0.0 else tx / tl
            }
        }
        val b = brush.reset()
        b.tool = Strokes.Tool.BRUSH
        b.color = -1
        b.pointColor = true
        b.pointAlpha = true
        b.width = (size.getFloat() * p.widthScale).toDouble()
        b.heavyStart = 1.0f
        b.thinEnd = 0.7f
        b.dryness = dryness.getFloat() / 100.0f
        b.light = matLight
        b.flat = o != Orientation.FACING
        b.pointNormal = o == Orientation.UPRIGHT
        b.normalX = 0.0
        b.normalY = 1.0
        b.normalZ = 0.0
        if (night > 0.01f) {
            b.alpha = 0.16f * night
            b.width *= 1.5
            b.pointColor = false
            b.color = NIGHT
            Strokes.draw(n, b)
            b.alpha = 1.0f
            b.width = (size.getFloat() * p.widthScale).toDouble()
            b.pointColor = true
            b.color = -1
        }
        Strokes.draw(n, b)
        val from = n * 3 / 5
        if (n - from >= 2) {
            for (j2 in from until n) {
                val t = j2 - from
                Strokes.X[t] = Strokes.X[j2]
                Strokes.Y[t] = Strokes.Y[j2]
                Strokes.Z[t] = Strokes.Z[j2]
                Strokes.PC[t] = Strokes.PC[j2]
                Strokes.A[t] = Strokes.A[j2] * 0.5f * t.toFloat() / (n - from).toFloat()
                Strokes.NX[t] = Strokes.NX[j2]
                Strokes.NY[t] = Strokes.NY[j2]
                Strokes.NZ[t] = Strokes.NZ[j2]
            }
            b.diffuse = 0.55f
            b.heavyStart = 0.0f
            b.thinEnd = 0.0f
            Strokes.draw(n - from, b)
            b.diffuse = 0.0f
        }
    }

    private fun turns(p: PlayerTrail, f: TrailFrame) {
        val s = p.shape
        if (s == null || s.runs == 0 || !p.attached) {
            return
        }
        val st = p.style!!
        val k = s.runs - 1
        val end = s.runEnd[k] - 1
        val from = s.runStart[k]
        val a = end
        var b = end
        while (b > from && s.along[b] < 0.4f) --b
        var c = b
        while (c > from && s.along[c] < 0.8f) --c
        if (c == b || b == a) {
            return
        }
        val h1x = s.x[a] - s.x[b]
        val h1z = s.z[a] - s.z[b]
        val h0x = s.x[b] - s.x[c]
        val h0z = s.z[b] - s.z[c]
        val l1 = Math.sqrt(h1x * h1x + h1z * h1z)
        val l0 = Math.sqrt(h0x * h0x + h0z * h0z)
        if (l1 < 0.001 || l0 < 0.001) {
            return
        }
        val cos = (h1x * h0x + h1z * h0z) / (l1 * l0)
        if (cos > 0.82 || f.now - st.vars[0] < 0.35) {
            return
        }
        st.vars[0] = f.now
        val cross = h0x * h1z - h0z * h1x
        val ox = (if (cross > 0.0) 1.0 else -1.0) * h1z / l1
        val oz = (if (cross > 0.0) -1.0 else 1.0) * h1x / l1
        val d = store<Drops>(f)!!
        val count = Math.round(2.0f + 5.0f * splatter.getFloat() / 100.0f)
        val life = lengthNow(p.speed) * 0.8f + FLIGHT
        val col = colorAt(0.0f, 0.0f, p.speed, f.colorTime, 0.0f) or ALPHA_MASK
        repeat(count) {
            if (d.n >= MAX_DROPS || module.piecesFull(f)) return
            val j = d.n++
            val spread = (Math.random() - 0.5) * 0.9
            val sx = ox * Math.cos(spread) - oz * Math.sin(spread)
            val sz = ox * Math.sin(spread) + oz * Math.cos(spread)
            val speed = 1.2 + Math.random() * 1.6
            d.x[j] = p.headX
            d.y[j] = p.headY + 0.05
            d.z[j] = p.headZ
            d.vx[j] = sx * speed
            d.vz[j] = sz * speed
            d.vy[j] = 1.0 + Math.random() * 1.2
            val g = ground.surface(f.world, p.headX + sx * speed * FLIGHT.toDouble(), p.headY + 0.3, p.headZ + sz * speed * FLIGHT.toDouble(), 0.6, 3.0)
            d.ground[j] = if (g.isNaN()) p.headY else g + 0.006
            d.age[j] = 0.0f
            d.life[j] = life
            d.size[j] = (size.getFloat().toDouble() * (0.12 + 0.18 * Math.random())).toFloat()
            d.turn[j] = (Math.random() * Math.PI * 2.0).toFloat()
            d.tint[j] = col
        }
    }

    private fun stamp(p: PlayerTrail, f: TrailFrame) {
        val st = p.style!!
        if (p.growing) {
            st.vars[1] = 0.0
            return
        }
        if (st.vars[1] == 0.0) {
            st.vars[1] = Math.max(1e-6, f.now)
            st.vars[2] = p.headX
            st.vars[3] = p.headZ
        }
        val x = st.vars[2]
        val z = st.vars[3]
        val g = ground.surface(f.world, x, p.headY + 0.3, z, 0.6, 3.0)
        val y = if (g.isNaN()) p.headY else g
        val since = (f.now - st.vars[1]).toFloat()
        val press = 1.0f + 0.35f * (1.0f - Easing.outCubic(Easing.clamp01(since / 0.12f)))
        val a = Easing.clamp01(since / 0.05f) * p.alpha * opacity.getFloat() / 100.0f * f.nearFade(x, y, z)
        if (a <= 0.003f) {
            return
        }
        val half = Math.max(0.12, size.getFloat().toDouble() * 0.8) * press.toDouble()
        val red = ColorUtil.shade(if (tint != 0) tint else seal.getColor(0.5f), Math.max(0.45f, matLight)) or ALPHA_MASK
        RenderState.decal(true)
        Ink.quad(Ink.seals(), sealDesign.get().ordinal, 4, x - f.viewX, y + 0.01 - f.viewY, z - f.viewZ, 1.0, 0.0, 0.0, 0.0, 0.0, 1.0, half * 2.0, half * 2.0, (p.entityId.toDouble() * 0.37).toFloat(), ColorUtil.mulAlpha(red, a))
        RenderState.decal(false)
    }

    override fun renderPiecesPass(f: TrailFrame, pass: FxPass) {
        val d = f.store(type) as Drops?
        if (d == null || d.n == 0) {
            return
        }
        RenderState.decal(true)
        for (i in 0 until d.n) {
            val k = 1.0f - Easing.smoothstep(0.55f, 1.0f, d.age[i] / d.life[i])
            val flying = d.age[i] < FLIGHT
            val r = d.size[i].toDouble() * (if (flying) 0.6 else 1.0)
            val a = k * f.nearFade(d.x[i], d.y[i], d.z[i]) * f.fog(d.x[i], d.y[i], d.z[i]) * opacity.getFloat() / 100.0f
            if (a <= 0.003f) continue
            val col = ColorUtil.mulAlpha(lit(d.tint[i], f, d.x[i], d.y[i], d.z[i]), a)
            Ink.quad(Ink.drops(), if (flying) 1 else 0, 2, d.x[i] - f.viewX, (if (flying) d.y[i] else d.ground[i]) - f.viewY, d.z[i] - f.viewZ, 1.0, 0.0, 0.0, 0.0, 0.0, 1.0, r * 2.0, r * 2.0, d.turn[i], col)
        }
        RenderState.decal(false)
    }

    enum class Orientation(private val label: String, private val help: String) : Displayable {
        GROUND("On the ground", "Flat on the ground under your path"),
        FACING("Facing camera", "Always turned to you"),
        UPRIGHT("Upright", "A ribbon standing along your path");

        override fun displayName(): String = label

        override fun description(): String = help
    }

    private class Drops : TrailStyleBase.Store {
        @JvmField val x = DoubleArray(MAX_DROPS)
        @JvmField val y = DoubleArray(MAX_DROPS)
        @JvmField val z = DoubleArray(MAX_DROPS)
        @JvmField val vx = DoubleArray(MAX_DROPS)
        @JvmField val vy = DoubleArray(MAX_DROPS)
        @JvmField val vz = DoubleArray(MAX_DROPS)
        @JvmField val ground = DoubleArray(MAX_DROPS)
        @JvmField val age = FloatArray(MAX_DROPS)
        @JvmField val life = FloatArray(MAX_DROPS)
        @JvmField val size = FloatArray(MAX_DROPS)
        @JvmField val turn = FloatArray(MAX_DROPS)
        @JvmField val tint = IntArray(MAX_DROPS)
        @JvmField var n = 0

        override fun update(dt: Float) {
            var i = 0
            while (i < n) {
                age[i] += dt
                if (age[i] >= life[i]) {
                    val last = --n
                    copy(last, i)
                    continue
                }
                if (age[i] < FLIGHT) {
                    x[i] = x[i] + vx[i] * dt.toDouble()
                    z[i] = z[i] + vz[i] * dt.toDouble()
                    vy[i] = vy[i] - 14.0 * dt.toDouble()
                    y[i] = Math.max(ground[i], y[i] + vy[i] * dt.toDouble())
                }
                ++i
            }
        }

        private fun copy(from: Int, to: Int) {
            x[to] = x[from]
            y[to] = y[from]
            z[to] = z[from]
            vx[to] = vx[from]
            vy[to] = vy[from]
            vz[to] = vz[from]
            ground[to] = ground[from]
            age[to] = age[from]
            life[to] = life[from]
            size[to] = size[from]
            turn[to] = turn[from]
            tint[to] = tint[from]
        }

        override fun size(): Int {
            return n
        }

        override fun clear() {
            n = 0
        }
    }

    private companion object {
        const val MAX_DROPS = 48
        const val NIGHT = -1448744
        const val FLIGHT = 0.22f
        const val ALPHA_MASK = -0x1000000
    }
}
