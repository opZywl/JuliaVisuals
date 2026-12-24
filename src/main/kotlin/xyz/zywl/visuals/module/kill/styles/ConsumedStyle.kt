/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.kill.styles

import java.util.Locale
import net.minecraft.client.Minecraft
import xyz.zywl.visuals.core.Core
import xyz.zywl.visuals.fx.Breeze
import xyz.zywl.visuals.fx.FxFrame
import xyz.zywl.visuals.fx.Ground
import xyz.zywl.visuals.fx.Terrain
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
import xyz.zywl.visuals.render.SkinSampler
import xyz.zywl.visuals.render.Textures
import xyz.zywl.visuals.render.Vfx
import xyz.zywl.visuals.render.look.BodyLook
import xyz.zywl.visuals.setting.BooleanSetting
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.ModeSetting
import xyz.zywl.visuals.setting.SliderSetting

class ConsumedStyle(module: KillEffectsModule) : KillStyleBase(
    module, KillStyle.CONSUMED,
    ColorSetting("consumed.color", "Smoke", "The smoke, the mist and the charred body.", ColorSetting.Mode.STATIC, -15593964, -14017490, 1.0),
) {
    init {
        signature(color, -15593964)
    }

    @JvmField val embers = setting(ColorSetting("consumed.embers", "Embers", "The cracks glowing across the body, the crumbling edge and the sparks.", ColorSetting.Mode.STATIC, -45778, -19641, 1.0).secondary())
    init {
        signature(embers, -45778)
    }

    @JvmField val edge = setting(ColorSetting("consumed.edge", "Edge Light", "The thin light round the smoke.", ColorSetting.Mode.STATIC, -4124129, -50373, 1.0).secondary())
    init {
        signature(edge, -4124129)
    }

    @JvmField val density = look(setting(SliderSetting("consumed.density", "Smoke Density", "How thick the smoke is.", 0.0, 100.0, 60.0, 5.0).unit("%")))
    @JvmField val emberAmount = look(setting(SliderSetting("consumed.emberAmount", "Embers", "How bright the ember cracks are, and how many sparks fly.", 0.0, 100.0, 50.0, 5.0).unit("%")))
    @JvmField val crumbleSpeed = look(setting(SliderSetting("consumed.crumbleSpeed", "Crumble Speed", "How fast the body crumbles away.", 50.0, 200.0, 100.0, 5.0).unit("%")))
    @JvmField val groundMist = setting(BooleanSetting("consumed.groundMist", "Ground Mist", "Dark mist pools on the ground, then thins away.", true))
    @JvmField val edgeLight = setting(ModeSetting("consumed.edgeLight", "Edge Light", "A thin red light round the smoke: where it is dark (Auto), always, or never.", Smoke.EdgeLight::class.java, Smoke.EdgeLight.AUTO).style(ModeSetting.Style.CHIPS))

    private fun crumble(): Float = 70.0f / crumbleSpeed.getFloat()

    override fun seconds(fx: KillFx): Float = CHARRED + crumble() + MIST

    override fun passes(fx: KillFx): Int = FxPass.SOLID.bit() or FxPass.TRANSLUCENT.bit() or FxPass.GLOW.bit()

    override fun start(fx: KillFx) {
        val s = State()
        val d = density.getFloat() / 100.0f
        s.swirl = Math.min(SWIRL, Math.max(4, Math.round(30.0f * (0.35f + 0.65f * d) * (if (fx.lod) 0.5f else 1.0f))))
        for (i in 0 until s.swirl) {
            s.born[i] = (0.28 * hash(fx.seed, i * 4 + 1)).toFloat()
            s.angle[i] = (Math.PI * 2 * hash(fx.seed, i * 4 + 2)).toFloat()
            s.radius[i] = (0.42 + 0.25 * hash(fx.seed, i * 4 + 3)).toFloat()
            s.climb[i] = (2.0 + 1.2 * hash(fx.seed, i * 4 + 4)).toFloat()
        }
        val wanted = Math.min(BITS, fx.count(20.800001f, false))
        val per = Math.max(1, wanted / 6)
        var n = 0
        val ctx = fx.ctx
        for (part in 0 until 6) {
            if (n >= BITS) break
            val got = SkinSampler.sample(ctx.body, part, Math.min(per + (if (part == 1) 2 else 0), BITS - n), fx.rng, SX, SY, SZ, SC, n, -16777216)
            val q = fx.rest[part]
            for (i in n until n + got) {
                s.bx[i] = q.x + q.r[0] * SX[i] + q.r[1] * SY[i] + q.r[2] * SZ[i]
                s.by[i] = q.y + q.r[3] * SX[i] + q.r[4] * SY[i] + q.r[5] * SZ[i]
                s.bz[i] = q.z + q.r[6] * SX[i] + q.r[7] * SY[i] + q.r[8] * SZ[i]
                val sweep = Easing.clamp01((ctx.feetY + 2.0 - s.by[i]) / 2.0)
                val noise = DissolveShader.noiseAt(s.bx[i] - ctx.feetX, s.by[i] - ctx.feetY, s.bz[i] - ctx.feetZ)
                s.at[i] = DissolveShader.thresholdAt(sweep, noise, NOISE, EDGE)
            }
            n += got
        }
        s.bits = n
        s.ground = if (fx.preview) Terrain.HeightField.flat(ctx.groundY)
            else Terrain.HeightField.sample(Minecraft.getMinecraft().theWorld, ctx.feetX, ctx.groundY, ctx.feetZ, 1.6, 2)
        Breeze.at(ctx.feetX, ctx.feetY + 1.0, ctx.feetZ, fx.preview, s.wind)
        for (k in 0 until 3) s.wind[k] *= SMOKE_WIND
        fx.data = s
    }

    private fun crumbled(fx: KillFx): Float = fx.phase(CHARRED, CHARRED + crumble())

    override fun update(fx: KillFx, dt: Float) {
        val s = fx.data as State? ?: return
        if (fx.lod) return
        val c = crumbled(fx)
        val amount = emberAmount.getFloat() / 100.0f
        if (c <= 0.0f || amount <= 0.0f) return
        val col = embers.getColor(0.5f)
        for (i in 0 until s.bits) {
            if (s.sparked[i] || c < s.at[i]) continue
            s.sparked[i] = true
            val n = 1 + Math.round(2.0f * amount)
            repeat(n) {
                val vx = (fx.ctx.dirX * 0.4).toFloat() + fx.rng.signed() * 0.5f
                val vz = (fx.ctx.dirZ * 0.4).toFloat() + fx.rng.signed() * 0.5f
                fx.particles.spawn(
                    7, s.bx[i], s.by[i], s.bz[i], vx, 0.8f + fx.rng.next() * 1.2f, vz,
                    0.7f + fx.rng.next() * 0.6f, (0.035f + fx.rng.next() * 0.03f) * fx.size,
                ).gravity(-0.6f).drag(1.6f).color(col).alpha(fx.alpha()).end(0.005f).wind(EMBER_WIND)
            }
        }
    }

    override fun renderPass(fx: KillFx, f: FxFrame, pass: FxPass) {
        val s = fx.data as State? ?: return
        val a = fx.alpha()
        if (pass == FxPass.SOLID) {
            body(fx, f)
        } else if (pass == FxPass.TRANSLUCENT) {
            val cam = Vfx.camera()
            if (groundMist.get()) mist(fx, f, s, a)
            smoke(fx, f, s, cam, a)
        } else if (pass == FxPass.GLOW) {
            light(fx, f, s, a)
        }
    }

    private fun body(fx: KillFx, f: FxFrame) {
        val c = crumbled(fx)
        if (c >= 1.0f) return
        val look = fx.look
        val t = fx.t
        val ember = embers.getColor(0.5f) or 0xFF000000.toInt()
        val flare = flare(fx)
        look.emberColor = ColorUtil.lerp(ember, ColorUtil.core(ember), 0.85f * flare)
        look.embers = Math.min(1.0f, emberAmount.getFloat() / 100.0f * 1.4f + 1.6f * flare)
        look.worldLight = fx.light
        if (t < RISEN) {
            look.kind = BodyLook.SKIN
            look.sweepTo = null
        } else if (t < CHARRED) {
            look.kind = BodyLook.SKIN
            look.sweepTo = BodyLook.SHADOW
            look.sweep = Easing.inOutCubic(fx.phase(RISEN, CHARRED))
            look.sweepMode = 0
            look.sweepOX = fx.ctx.feetX
            look.sweepOY = fx.ctx.feetY
            look.sweepOZ = fx.ctx.feetZ
            look.sweepSpan = 1.95f
            look.sweepEdgeColor = ember
        } else {
            look.kind = BodyLook.SHADOW
            look.sweepTo = null
        }
        if (c > 0.0f) {
            look.dissolve = c
            look.dissolveNoise = NOISE
            look.sweepX = 0.0
            look.sweepY = -1.0
            look.sweepZ = 0.0
            look.sweepFrom = -(fx.ctx.feetY + 2.0)
            look.sweepLength = 2.0
            look.edgeColor = ember
            look.edgeWidth = EDGE
        } else {
            look.dissolve = -1.0f
        }
        fx.drawBody(f)
        RenderState.translucent(true)
    }

    private fun smoke(fx: KillFx, f: FxFrame, s: State, cam: Camera, a: Float) {
        val puffs = s.puffs
        puffs.count = 0
        val t = fx.t
        val end = seconds(fx)
        val fadeAll = 1.0f - Easing.smoothstep(end - MIST, end, t)
        val ctx = fx.ctx
        val bx = f.rx(ctx.feetX)
        val bz = f.rz(ctx.feetZ)
        var tx = cam.posX - bx
        var tz = cam.posZ - bz
        val tl = Math.max(1.0E-4, Math.sqrt(tx * tx + tz * tz))
        tx /= tl
        tz /= tl
        val flow = FLOW
        for (i in 0 until s.swirl) {
            val age = t - s.born[i]
            if (age <= 0.0f) continue
            val angle = s.angle[i] + age * 2.6
            val rise = Math.min(2.4, (s.climb[i] * age) * (1.0 - 0.2 * age))
            val r = (s.radius[i] * fx.size) * (1.0 + 0.25 * age)
            Smoke.curl(ctx.feetX + Math.cos(angle) * r, ctx.feetY + rise, ctx.feetZ + Math.sin(angle) * r, age.toDouble(), 1.4, flow)
            val drift = Math.max(0.0, (t - CHARRED).toDouble()) * 0.5
            val x = ctx.feetX + Math.cos(angle) * r + flow[0] * 0.15 + ctx.dirX * drift + (s.wind[0] * age)
            val y = ctx.feetY + rise + flow[1] * 0.1 + (s.wind[1] * age)
            val z = ctx.feetZ + Math.sin(angle) * r + flow[2] * 0.15 + ctx.dirZ * drift + (s.wind[2] * age)
            val k = Easing.smoothstep(0.0f, 0.12f, age) * (1.0f - Easing.smoothstep(1.3f, 1.9f, age))
            add(puffs, f, cam, x, y, z, ((0.6 + 0.4 * age) * fx.size).toFloat(), 0.52f * k * fadeAll, (angle * 0.5).toFloat(), i, bx, bz, tx, tz)
        }
        val span = crumble()
        for (i in 0 until s.bits) {
            val age = t - (CHARRED + s.at[i] * span)
            if (age <= 0.0f) continue
            Smoke.curl(s.bx[i], s.by[i] + age * 0.4, s.bz[i], age.toDouble(), 1.7, flow)
            val x = s.bx[i] + ctx.dirX * 0.45 * age + flow[0] * 0.25 * age + (s.wind[0] * age)
            val y = s.by[i] + 0.7 * age + 0.2 * age * age + (s.wind[1] * age)
            val z = s.bz[i] + ctx.dirZ * 0.45 * age + flow[2] * 0.25 * age + (s.wind[2] * age)
            val k = Easing.smoothstep(0.0f, 0.1f, age) * (1.0f - Easing.smoothstep(0.4f, 1.1f, age))
            add(puffs, f, cam, x, y, z, ((0.35 + 0.6 * age) * fx.size).toFloat(), 0.5f * k, (age * 1.3 + i).toFloat(), i, bx, bz, tx, tz)
        }
        if (puffs.count == 0) return
        puffs.sort(cam)
        puffs.draw(color.getColor(0.5f), a, null, cam, bx, bz, 1.0)
    }

    private fun mist(fx: KillFx, f: FxFrame, s: State, alpha: Float) {
        val t = fx.t
        val end = seconds(fx)
        val k = Easing.smoothstep(CHARRED, 1.2f, t) * (1.0f - Easing.smoothstep(end - MIST, end, t))
        if (k <= 0.003f) return
        val col = color.getColor(0.5f)
        val tex = Smoke.sheet()
        RenderState.decal(true)
        try {
            for (i in 0 until 4) {
                val a = Math.PI * 2 * i / 4.0 + fx.seed
                val r = 0.35 * fx.size
                val half = (0.55 + 0.25 * k) * fx.size
                Ground.decal(f, s.ground!!, tex, i / 4.0f, 0.0f, (i + 1) / 4.0f, 1.0f, fx.ctx.feetX + Math.cos(a) * r, fx.ctx.feetZ + Math.sin(a) * r, half, a + t * 0.3, Smoke.alphaOf(col, 0.4f * k * alpha), 4)
            }
        } finally {
            RenderState.decal(false)
        }
    }

    private fun light(fx: KillFx, f: FxFrame, s: State, a: Float) {
        val ember = embers.getColor(0.5f)
        val calm = Core.instance!!.isReduceFlashing
        val flare = flare(fx)
        if (flare > 0.02f) {
            val cam = Vfx.camera()
            val b = fx.parts[1]
            val k = (if (calm) 0.25f else 0.7f) * flare * a
            val bx = f.rx(b.x)
            val by = f.ry(b.y + 0.2)
            val bz = f.rz(b.z)
            val tx = cam.posX - bx
            val ty = cam.posY - by
            val tz = cam.posZ - bz
            val tl = Math.max(0.001, Math.sqrt(tx * tx + ty * ty + tz * tz))
            val pull = Math.min(0.45, tl * 0.5) / tl
            Vfx.sprite(Textures.GLOW, bx + tx * pull, by + ty * pull, bz + tz * pull, 2.4 * fx.size, 0.0f, alpha(ember, k))
            for (i in 0 until 6) {
                val p = fx.parts[i]
                Vfx.sprite(Textures.GLOW, f.rx(p.x) + tx * pull, f.ry(p.y) + ty * pull, f.rz(p.z) + tz * pull, 0.9 * fx.size, 0.0f, core(ember, 0.6f * k))
            }
        }
        val on = when (edgeLight.get()) {
            Smoke.EdgeLight.ON -> 1.0f
            Smoke.EdgeLight.AUTO -> fx.night
            Smoke.EdgeLight.OFF -> 0.0f
        }
        if (on <= 0.01f) return
        val col = edge.getColor(0.5f)
        val puffs = s.puffs
        for (i in 0 until puffs.count step 2) {
            val k = puffs.order(i)
            Vfx.sprite(Textures.GLOW, puffs.x[k], puffs.y[k], puffs.z[k], puffs.size[k] * 1.1, 0.0f, alpha(col, 0.12f * on * puffs.alpha[k] * a))
        }
    }

    override fun stateForTest(fx: KillFx): String? {
        val s = fx.data as State? ?: return null
        val t = fx.t
        val phase = when {
            t < RISEN -> "the smoke rises"
            t < CHARRED -> "charring"
            crumbled(fx) < 1.0f -> "crumbling"
            else -> "the mist thins"
        }
        var sparked = 0
        for (i in 0 until s.bits) if (s.sparked[i]) ++sparked
        return String.format(
            Locale.ROOT, "%s; %d swirl puffs, %d of %d places on the skin gone, %d puffs drawn, crumbled %.2f (%s), embers %.2f%s; light %.2f, night %.2f",
            phase, s.swirl, sparked, s.bits, s.puffs.count, crumbled(fx), if (DissolveShader.available()) "shader" else "fade",
            fx.look.embers, if (flare(fx) > 0.05f) " (crit flare)" else "", fx.light, fx.night,
        )
    }

    private class State {
        val puffs = Smoke.Puffs(POOL)
        var swirl = 0
        var bits = 0
        val born = FloatArray(SWIRL)
        val angle = FloatArray(SWIRL)
        val radius = FloatArray(SWIRL)
        val climb = FloatArray(SWIRL)
        val bx = DoubleArray(BITS)
        val by = DoubleArray(BITS)
        val bz = DoubleArray(BITS)
        val at = FloatArray(BITS)
        val sparked = BooleanArray(BITS)
        val wind = FloatArray(3)
        var ground: Terrain.HeightField? = null
    }

    companion object {
        private const val RISEN = 0.4f
        private const val CHARRED = 0.8f
        private const val CRUMBLE = 0.7f
        private const val MIST = 0.5f
        private const val SWIRL = 30
        private const val BITS = 26
        private const val POOL = 56
        private const val NOISE = 0.5f
        private const val EDGE = 0.1f
        private const val SMOKE_WIND = 0.4f
        private const val EMBER_WIND = 0.5f
        private val SX = FloatArray(BITS)
        private val SY = FloatArray(BITS)
        private val SZ = FloatArray(BITS)
        private val SC = IntArray(BITS)
        private val FLOW = DoubleArray(3)

        private fun flare(fx: KillFx): Float =
            if (fx.crit) Math.exp(-Math.abs(fx.t - 0.75f) * 14.0).toFloat() else 0.0f

        private fun add(puffs: Smoke.Puffs, f: FxFrame, cam: Camera, x: Double, y: Double, z: Double, size: Float, a: Float, turn: Float, cell: Int, bx: Double, bz: Double, tx: Double, tz: Double) {
            if (a <= 0.004f || puffs.count >= puffs.capacity()) return
            val j = puffs.count++
            puffs.x[j] = f.rx(x)
            puffs.y[j] = f.ry(y)
            puffs.z[j] = f.rz(z)
            puffs.size[j] = size
            val front = Easing.clamp01(((puffs.x[j] - bx) * tx + (puffs.z[j] - bz) * tz) / 0.6)
            puffs.alpha[j] = NearCamera.dark(cam, puffs.x[j], puffs.y[j], puffs.z[j], a * (1.0f - 0.35f * front))
            puffs.turn[j] = turn
            puffs.cell[j] = cell % 4
        }

        private fun hash(a: Int, b: Int): Double {
            var h = (a * 668265261) xor ((b + 374761393) * -1640531535)
            h = h xor (h ushr 15)
            h *= -2048144789
            h = h xor (h ushr 13)
            return ((h ushr 8) and 0xFFFFFF) / 1.6777216E7
        }
    }
}
