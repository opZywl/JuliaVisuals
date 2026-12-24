/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.kill.styles

import java.util.Locale
import xyz.zywl.visuals.fx.Breeze
import xyz.zywl.visuals.fx.FxFrame
import xyz.zywl.visuals.fx.kit.Ink
import xyz.zywl.visuals.fx.kit.Smoke
import xyz.zywl.visuals.fx.look.NearCamera
import xyz.zywl.visuals.fx.pass.FxPass
import xyz.zywl.visuals.module.kill.KillEffectsModule
import xyz.zywl.visuals.module.kill.KillFx
import xyz.zywl.visuals.module.kill.KillStyle
import xyz.zywl.visuals.module.kill.KillStyleBase
import xyz.zywl.visuals.render.Camera
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.DissolveShader
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.render.RenderState
import xyz.zywl.visuals.render.Textures
import xyz.zywl.visuals.render.Vfx
import xyz.zywl.visuals.render.look.BodyLook
import xyz.zywl.visuals.render.stroke.Strokes
import xyz.zywl.visuals.setting.BooleanSetting
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.ModeSetting
import xyz.zywl.visuals.setting.SliderSetting

class InkWashStyle(module: KillEffectsModule) : KillStyleBase(
    module, KillStyle.INK_WASH,
    ColorSetting("inkwash.color", "Ink", "The painting's ink, its outlines and the curls.", ColorSetting.Mode.STATIC, -15461356, -14013906, 1.0)
) {
    private val style = Strokes.Style()

    init {
        signature(color, -15461356)
    }

    @JvmField val seal = setting(ColorSetting("inkwash.seal", "Seal", "The red seal's color.", ColorSetting.Mode.STATIC, -3660241, -2078886, 1.0).secondary())

    init {
        signature(seal, -3660241)
    }

    @JvmField val levels = setting(SliderSetting("inkwash.levels", "Wash Levels", "How many shades of ink the painting has.", 2.0, 5.0, 3.0, 1.0))
    @JvmField val outline = look(setting(SliderSetting("inkwash.outline", "Outline Width", "How bold the brush outlines are.", 50.0, 200.0, 100.0, 5.0).unit("%")))
    @JvmField val sealOn = setting(BooleanSetting("inkwash.sealOn", "Seal", "A red seal stamps onto the painting's side.", true))
    @JvmField val sealDesign = setting(
        ModeSetting("inkwash.sealDesign", "Seal Design", "The crest cut into the seal.", Ink.SealDesign::class.java, Ink.SealDesign.SUN).style(ModeSetting.Style.CHIPS)
    )
    @JvmField val diffuseSpeed = look(setting(
        SliderSetting("inkwash.diffuseSpeed", "Diffuse Speed", "How fast the painting diffuses away.", 50.0, 200.0, 100.0, 5.0).unit("%")
    ))
    @JvmField val grain = setting(BooleanSetting("inkwash.grain", "Paper Grain", "The grain of rice paper in the painting.", true))

    private fun diffuse(): Float = 110.0f / diffuseSpeed.getFloat()

    override fun seconds(fx: KillFx): Float = STAMPED + diffuse() + AFTER

    override fun start(fx: KillFx) {
        val s = State()
        s.n = Math.min(CURLS, fx.count(22.4f, false))
        val parts = fx.rest
        for (i in 0 until s.n) {
            val part = pick(hash(fx.seed, i * 3 + 1))
            val q = parts[part]
            val ox = (hash(fx.seed, i * 3 + 2) - 0.5) * 0.4
            val oy = (hash(fx.seed, i * 3 + 3) - 0.5) * 0.6
            val oz = (hash(fx.seed, i * 3 + 4) - 0.5) * 0.2
            s.x[i] = q.x + q.r[0] * ox + q.r[1] * oy + q.r[2] * oz
            s.y[i] = q.y + q.r[3] * ox + q.r[4] * oy + q.r[5] * oz
            s.z[i] = q.z + q.r[6] * ox + q.r[7] * oy + q.r[8] * oz
            val sweep = Easing.clamp01((fx.ctx.feetY + 2.0 - s.y[i]) / 2.0)
            val noise = DissolveShader.noiseAt(s.x[i] - fx.ctx.feetX, s.y[i] - fx.ctx.feetY, s.z[i] - fx.ctx.feetZ)
            s.at[i] = DissolveShader.thresholdAt(sweep, noise, NOISE, EDGE)
            s.size[i] = ((0.35 + 0.3 * hash(fx.seed, i * 3 + 5)) * fx.size.toDouble()).toFloat()
            s.spin[i] = ((hash(fx.seed, i * 3 + 6) - 0.5) * 2.0).toFloat()
        }
        Breeze.at(fx.ctx.feetX, fx.ctx.feetY + 1.0, fx.ctx.feetZ, fx.preview, s.wind)
        for (k in s.wind.indices) s.wind[k] *= CURL_WIND
        fx.data = s
    }

    override fun passes(fx: KillFx): Int =
        FxPass.SOLID.bit() or FxPass.TRANSLUCENT.bit() or (if (fx.night > 0.01f) FxPass.GLOW.bit() else 0)

    private fun diffused(fx: KillFx): Float = fx.phase(STAMPED, STAMPED + diffuse())

    override fun renderPass(fx: KillFx, f: FxFrame, pass: FxPass) {
        val s = fx.data as State? ?: return
        val alpha = fx.alpha()
        when (pass) {
            FxPass.SOLID -> body(fx, f)
            FxPass.TRANSLUCENT -> {
                val cam = Vfx.camera()
                if (sealOn.get()) drawSeal(fx, f, alpha)
                if (fx.crit) stroke(fx, f, cam, alpha)
                curls(fx, f, s, cam, alpha)
            }
            FxPass.GLOW -> night(fx, f, alpha)
        }
    }

    private fun body(fx: KillFx, f: FxFrame) {
        val look = fx.look
        val t = fx.t
        val ink = color.getColor(0.5f)
        look.params[1] = levels.getInt()
        look.params[2] = if (grain.get()) 1 else 0
        look.outlineColor = ink or -0x1000000
        look.outlineWidth = 2.0f * outline.getFloat() / 100.0f
        look.worldLight = fx.light
        if (t < SWEEP) {
            look.kind = BodyLook.SKIN
            look.sweepTo = BodyLook.INK
            look.sweep = Easing.inOutCubic(t / SWEEP)
            look.sweepMode = 1
            look.sweepOX = fx.ctx.feetX
            look.sweepOY = fx.ctx.feetY
            look.sweepOZ = fx.ctx.feetZ
            look.sweepSpan = 1.95f
            look.sweepEdgeColor = -790814
        } else {
            look.kind = BodyLook.INK
            look.sweepTo = null
        }
        val d = diffused(fx)
        if (d > 0.0f) {
            look.dissolve = d
            look.dissolveNoise = NOISE
            look.sweepX = 0.0
            look.sweepY = -1.0
            look.sweepZ = 0.0
            look.sweepFrom = -(fx.ctx.feetY + 2.0)
            look.sweepLength = 2.0
            look.edgeColor = ink or -0x1000000
            look.edgeWidth = EDGE
        } else {
            look.dissolve = -1.0f
        }
        fx.drawBody(f)
        RenderState.translucent(true)
    }

    private fun drawSeal(fx: KillFx, f: FxFrame, alpha: Float) {
        val stamp = fx.phase(STILL, STAMPED)
        if (stamp <= 0.0f) return
        val b = fx.parts[1]
        val tx = -fx.ctx.dirX
        val tz = -fx.ctx.dirZ
        val lx = b.r[0]
        val lz = b.r[6]
        val bx = b.r[2]
        val bz = b.r[8]
        val dl = lx * tx + lz * tz
        val db = bx * tx + bz * tz
        val nx: Double
        val ny: Double
        val nz: Double
        val half: Double
        val ax: Double
        val ay: Double
        val az: Double
        if (Math.abs(db) >= Math.abs(dl)) {
            val sg = Math.signum(db)
            nx = b.r[2] * sg
            ny = b.r[5] * sg
            nz = b.r[8] * sg
            half = 0.1171875
            ax = b.r[0]
            ay = b.r[3]
            az = b.r[6]
        } else {
            val sg = Math.signum(dl)
            nx = b.r[0] * sg
            ny = b.r[3] * sg
            nz = b.r[6] * sg
            half = 0.234375
            ax = b.r[2]
            ay = b.r[5]
            az = b.r[8]
        }
        val ux = -b.r[1]
        val uy = -b.r[4]
        val uz = -b.r[7]
        val lift = half + 0.004
        val cx = b.x + nx * lift + ux * -0.12 + ax * 0.06
        val cy = b.y + ny * lift + uy * -0.12 + ay * 0.06
        val cz = b.z + nz * lift + uz * -0.12 + az * 0.06
        val k = Easing.outBack(stamp, 1.6f)
        val w = 0.22 * fx.size.toDouble() * (1.35 - 0.35 * k.toDouble())
        val h = w * (0.8 + 0.2 * Easing.outCubic(stamp).toDouble())
        val sweep = Easing.clamp01((fx.ctx.feetY + 2.0 - cy) / 2.0)
        val gone = Easing.smoothstep(sweep * 0.7f, sweep * 0.7f + 0.15f, diffused(fx))
        val a = alpha * Easing.clamp01(stamp * 3.0f) * (1.0f - gone)
        if (a <= 0.003f) return
        val col = ColorUtil.shade(seal.getColor(0.5f), fx.light)
        RenderState.decal(true)
        Ink.quad(
            Ink.seals(), sealDesign.get().ordinal, 4, f.rx(cx), f.ry(cy), f.rz(cz),
            ax, ay, az, ux, uy, uz, w, h, 0.0f, ColorUtil.mulAlpha(col, a)
        )
        RenderState.decal(false)
    }

    private fun stroke(fx: KillFx, f: FxFrame, cam: Camera, alpha: Float) {
        val painted = Easing.outCubic(fx.phase(0.62f, STILL))
        if (painted <= 0.0f) return
        val sx = fx.ctx.swipeX
        val sy = fx.ctx.swipeY
        val sz = fx.ctx.swipeZ
        val len = 1.5 * fx.size.toDouble()
        val cx = fx.ctx.feetX - fx.ctx.dirX * 0.4
        val cy = fx.ctx.feetY + 1.05
        val cz = fx.ctx.feetZ - fx.ctx.dirZ * 0.4
        for (i in 0 until STROKE_POINTS) {
            val u = (i.toDouble() / 39.0 - 0.5) * len
            val bow = 0.08 * len * Math.sin(Math.PI * i.toDouble() / 39.0)
            val x = cx + sx * u
            val y = cy + sy * u + bow
            val z = cz + sz * u
            Strokes.X[i] = f.rx(x)
            Strokes.Y[i] = f.ry(y)
            Strokes.Z[i] = f.rz(z)
            Strokes.A[i] = NearCamera.dark(cam, Strokes.X[i], Strokes.Y[i], Strokes.Z[i], 1.0f)
        }
        Strokes.wobble(STROKE_POINTS, 0.012 * len, fx.seed, fx.ctx.dirX, fx.ctx.dirY, fx.ctx.dirZ)
        style.reset()
        style.tool = Strokes.Tool.BRUSH
        style.color = color.getColor(0.5f)
        style.width = 0.22 * fx.size.toDouble()
        style.alpha = alpha
        style.progress = painted
        style.heavyStart = 0.6f
        style.dryness = 0.55f
        style.diffuse = diffused(fx)
        style.light = fx.light
        style.flat = true
        style.normalX = fx.ctx.dirX
        style.normalY = fx.ctx.dirY
        style.normalZ = fx.ctx.dirZ
        style.pointAlpha = true
        Strokes.draw(STROKE_POINTS, style)
    }

    private fun curls(fx: KillFx, f: FxFrame, s: State, cam: Camera, alpha: Float) {
        val d = diffused(fx)
        if (d <= 0.0f) return
        val puffs = s.puffs
        puffs.count = 0
        val flow = FLOW
        val span = diffuse()
        for (i in 0 until s.n) {
            val j = puffs.count
            val born = STAMPED + s.at[i] * span
            val age = fx.t - born
            if (age <= 0.0f) continue
            val life = Math.min(1.4f, span)
            val k = age / life
            if (k >= 1.0f) continue
            val ageD = age.toDouble()
            Smoke.curl(s.x[i], s.y[i] + ageD * 0.3, s.z[i], ageD, 1.6, flow)
            val rise = 0.55 * ageD + 0.25 * ageD * ageD
            val x = s.x[i] + fx.ctx.dirX * 0.35 * ageD + flow[0] * 0.25 * ageD + (s.wind[0] * age).toDouble()
            val y = s.y[i] + rise + flow[1] * 0.15 * ageD + (s.wind[1] * age).toDouble()
            val z = s.z[i] + fx.ctx.dirZ * 0.35 * ageD + flow[2] * 0.25 * ageD + (s.wind[2] * age).toDouble()
            ++puffs.count
            puffs.x[j] = f.rx(x)
            puffs.y[j] = f.ry(y)
            puffs.z[j] = f.rz(z)
            puffs.size[j] = s.size[i] * (0.6f + 1.2f * k)
            val a = 0.55f * Easing.smoothstep(0.0f, 0.12f, k) * (1.0f - Easing.smoothstep(0.35f, 1.0f, k))
            puffs.alpha[j] = NearCamera.dark(cam, puffs.x[j], puffs.y[j], puffs.z[j], a)
            puffs.turn[j] = s.spin[i] * age
            puffs.cell[j] = i % 4
        }
        if (puffs.count == 0) return
        puffs.sort(cam)
        puffs.draw(color.getColor(0.5f), alpha, null, cam, 0.0, 0.0, 1.0)
    }

    private fun night(fx: KillFx, f: FxFrame, alpha: Float) {
        val a = alpha * fx.night * 0.12f * (1.0f - diffused(fx))
        if (a <= 0.003f) return
        val b = fx.parts[1]
        Vfx.sprite(
            Textures.GLOW, f.rx(b.x + fx.ctx.dirX * 0.3), f.ry(b.y + 0.2), f.rz(b.z + fx.ctx.dirZ * 0.3),
            2.2 * fx.size.toDouble(), 0.0f, ColorUtil.mulAlpha(NIGHT, a)
        )
    }

    override fun stateForTest(fx: KillFx): String? {
        val s = fx.data as State? ?: return null
        val t = fx.t
        val phase = when {
            t < SWEEP -> "sweeping into ink"
            t < STILL -> "a still painting"
            t < STAMPED -> "the seal stamps"
            else -> "diffusing"
        }
        var out = 0
        val span = diffuse()
        for (i in 0 until s.n) {
            if (t > STAMPED + s.at[i] * span) ++out
        }
        return String.format(
            Locale.ROOT, "%s; %d levels, outline %.1f px, dissolved %.2f (%s), %d of %d curls out%s; light %.2f, night %.2f",
            phase, levels.getInt(), 2.0f * outline.getFloat() / 100.0f, diffused(fx),
            if (DissolveShader.available()) "shader" else "fade", out, s.n, if (fx.crit) ", crit stroke" else "", fx.light, fx.night
        )
    }

    private class State {
        val puffs = Smoke.Puffs(CURLS)
        val x = DoubleArray(CURLS)
        val y = DoubleArray(CURLS)
        val z = DoubleArray(CURLS)
        val at = FloatArray(CURLS)
        val size = FloatArray(CURLS)
        val spin = FloatArray(CURLS)
        var n = 0
        val wind = FloatArray(3)
    }

    private companion object {
        const val SWEEP = 0.4f
        const val STILL = 0.7f
        const val STAMPED = 0.85f
        const val AFTER = 0.05f
        const val CURLS = 28
        const val NIGHT = -3549953
        const val STROKE_POINTS = 40
        const val NOISE = 0.55f
        const val EDGE = 0.14f
        const val CURL_WIND = 0.4f
        val FLOW = DoubleArray(3)

        fun pick(h: Double): Int = when {
            h < 0.35 -> 1
            h < 0.55 -> 0
            else -> 2 + ((h - 0.55) / 0.45 * 4.0).toInt()
        }

        fun hash(a: Int, b: Int): Double {
            var h = (a * 668265261) xor ((b + 374761393) * -1640531535)
            h = h xor (h ushr 15)
            h *= -2048144789
            h = h xor (h ushr 13)
            return ((h ushr 8) and 0xFFFFFF).toDouble() / 1.6777216E7
        }
    }
}
