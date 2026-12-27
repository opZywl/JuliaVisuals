/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.trails.styles

import java.util.IdentityHashMap
import java.util.Locale
import net.minecraft.client.Minecraft
import xyz.zywl.visuals.fx.Rng
import xyz.zywl.visuals.fx.kit.Smoke
import xyz.zywl.visuals.fx.look.NearCamera
import xyz.zywl.visuals.fx.pass.FxPass
import xyz.zywl.visuals.fx.trail.TrailAnchor
import xyz.zywl.visuals.fx.trail.TrailShape
import xyz.zywl.visuals.fx.trail.TrailStrip
import xyz.zywl.visuals.module.trails.PlayerTrail
import xyz.zywl.visuals.module.trails.TrailFrame
import xyz.zywl.visuals.module.trails.TrailStyle
import xyz.zywl.visuals.module.trails.TrailStyleBase
import xyz.zywl.visuals.module.trails.TrailsModule
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.render.RenderState
import xyz.zywl.visuals.render.Textures
import xyz.zywl.visuals.render.Vfx
import xyz.zywl.visuals.setting.ModeSetting
import xyz.zywl.visuals.setting.SliderSetting

class WraithStyle(module: TrailsModule) : TrailStyleBase(
    module, TrailStyle.WRAITH,
    spec().color("Smoke", -15593964).signature(-12966848).length(1.4).anchor(TrailAnchor.BACK, false).animated().fade(TrailStyleBase.FadeCurve.LATE),
) {
    private val rng = Rng()
    private val tendrilsOf = IdentityHashMap<PlayerTrail, Array<Tendrils?>>()
    private val flow = DoubleArray(3)
    @JvmField val edgeColor = signatureColor("edgeColor", "Edge Light", "The faint light round the smoke's edges.", -4124129, -38339)
    @JvmField val embersColor = signatureColor("embersColor", "Embers", "The glowing cracks and the embers drifting up.", -45778, -15811)

    init {
        doesNotApply(size, taper)
    }

    @JvmField val tendrils = setting(SliderSetting("wraith.tendrils", "Tendrils", "How many smoke tendrils stream from your back.", 2.0, 5.0, 3.0, 1.0))
    @JvmField val width = setting(SliderSetting("wraith.width", "Width", "How wide the tendrils are.", 50.0, 150.0, 100.0, 5.0).unit("%"))
    @JvmField val curl = setting(SliderSetting("wraith.curl", "Curl", "How much the smoke curls toward the tail.", 0.0, 100.0, 50.0, 1.0).unit("%"))
    @JvmField val embers = setting(SliderSetting("wraith.embers", "Embers", "How strongly the cracks glow and how many embers drift up.", 0.0, 100.0, 40.0, 1.0).unit("%"))
    @JvmField val edgeLight = setting(ModeSetting<Smoke.EdgeLight>("wraith.edgeLight", "Edge Light", "A faint light round the smoke: where it is dark (Night Visibility), always, or never.", Smoke.EdgeLight::class.java, Smoke.EdgeLight.AUTO).style(ModeSetting.Style.CHIPS))

    override fun addLookTargets(out: MutableList<SliderSetting>) {
        out.add(width)
    }

    override fun passes(): Int = FxPass.TRANSLUCENT.bit() or FxPass.GLOW.bit()

    override fun update(f: TrailFrame) {
        super.update(f)
        if (tendrilsOf.isEmpty()) return
        val it = tendrilsOf.entries.iterator()
        while (it.hasNext()) {
            val slots = it.next().value
            var seen = -1.0
            var scene: TrailFrame? = null
            for (one in slots) {
                if (one == null) continue
                seen = Math.max(seen, one.seen)
                scene = one.scene
            }
            if (scene === f && f.now - seen > 2.0) it.remove()
        }
    }

    private fun edgeAmount(): Float = when (edgeLight.get()) {
        Smoke.EdgeLight.ON -> 1.0f
        Smoke.EdgeLight.OFF -> 0.0f
        Smoke.EdgeLight.AUTO -> night
    }

    override fun renderPass(p: PlayerTrail, f: TrailFrame, pass: FxPass) {
        val s = p.shape ?: return
        if (s.runs == 0) return
        val slots = tendrilsOf[p] ?: arrayOfNulls<Tendrils>(4).also { tendrilsOf[p] = it }
        val slot = p.side * 2 + if (p.ghost) 1 else 0
        val t = slots[slot] ?: Tendrils().also { slots[slot] = it }
        t.seen = f.now
        t.scene = f
        if (pass == FxPass.TRANSLUCENT) {
            for (k in 0 until s.runs) {
                if (layout(p, f, k, t)) smoke(f, t)
            }
            if (!p.ghost && !p.reduced && embers.getFloat() > 0.0f && spawnPass(pass)) emit(p, f)
            return
        }
        if (t.stamp != f.now) return
        light(p, f, t)
    }

    private fun layout(p: PlayerTrail, f: TrailFrame, k: Int, t: Tendrils): Boolean {
        val n = fill(p, f, k, 1.0f, 0.0f, 0.0f)
        if (n < 2) return false
        val s = p.shape!!
        val from = s.runStart[k]
        val total = Math.max(0.001f, s.length)
        val count = if (p.reduced) 2 else tendrils.getInt()
        t.ensure(n)
        t.count = count
        t.points = n
        t.stamp = f.now
        val mine = p.self && !f.preview && Minecraft.getMinecraft().gameSettings.thirdPersonView == 0
        val w0 = (BASE_WIDTH * width.getFloat() / 100.0).toFloat() * (if (p.reduced) 1.35f else 1.0f)
        val curlAmt = curl.getFloat() / 100.0f
        val time = f.now * (if (animSpeed == null) 1.0 else animSpeed.getFloat() / 100.0)
        val air = breeze(f, p.headX, p.headY, p.headZ, TENDRIL_WIND)
        val windX = air[0].toDouble()
        val windY = air[1].toDouble()
        val windZ = air[2].toDouble()
        for (j in 0 until n) {
            t.u[j] = Math.min(1.0f, s.along[from + j] / total)
            t.c[j] = Vfx.C[j] or 0xFF000000.toInt()
        }
        t.length = total
        val samples = (n - 1) / CURL_STEP + 2
        for (c in 0 until count) {
            val across = if (count == 1) 0.0 else (c.toDouble() / (count - 1) - 0.5) * SPREAD * (if (p.isShot) p.scale else 1.0f)
            val lift = (0.5 - Math.abs(c.toDouble() / Math.max(1, count - 1) - 0.5)) * -0.08 + Math.abs(across) * 0.25
            val base = c * n
            if (curlAmt > 0.0f) {
                for (i in 0 until samples) {
                    val j = Math.min(n - 1, i * CURL_STEP)
                    Smoke.curl(Vfx.X[j] + f.viewX + c * 7.3, Vfx.Y[j] + f.viewY, Vfx.Z[j] + f.viewZ - c * 4.1, time, 0.7, flow)
                    FLOW_X[i] = flow[0]
                    FLOW_Y[i] = flow[1]
                    FLOW_Z[i] = flow[2]
                }
            }
            for (j in 0 until n) {
                val u = t.u[j]
                val ja = Math.max(0, j - 1)
                val jb = Math.min(n - 1, j + 1)
                val tx = Vfx.X[jb] - Vfx.X[ja]
                val tz = Vfx.Z[jb] - Vfx.Z[ja]
                val tl = Math.sqrt(tx * tx + tz * tz)
                val sx = if (tl < 1.0E-6) 1.0 else -tz / tl
                val sz = if (tl < 1.0E-6) 0.0 else tx / tl
                val near = near(p, f, Vfx.X[j] + f.viewX, Vfx.Y[j] + f.viewY, Vfx.Z[j] + f.viewZ)
                val spread = across * (1.0 + 1.2 * u) * near
                var ox = 0.0
                var oy = 0.0
                var oz = 0.0
                if (curlAmt > 0.0f) {
                    val i0 = j / CURL_STEP
                    val i1 = Math.min(samples - 1, i0 + 1)
                    val j0 = Math.min(n - 1, i0 * CURL_STEP)
                    val j1 = Math.min(n - 1, i1 * CURL_STEP)
                    val b = if (j1 > j0) (j - j0).toDouble() / (j1 - j0) else 0.0
                    val amp = curlAmt * 0.85 * Math.pow(u.toDouble(), 1.5)
                    ox = (FLOW_X[i0] + (FLOW_X[i1] - FLOW_X[i0]) * b) * amp
                    oy = (FLOW_Y[i0] + (FLOW_Y[i1] - FLOW_Y[i0]) * b) * amp * 0.6
                    oz = (FLOW_Z[i0] + (FLOW_Z[i1] - FLOW_Z[i0]) * b) * amp
                }
                val drift = Math.min(WIND_AGE, s.age[from + j].toDouble())
                val x = Vfx.X[j] + sx * spread + ox + windX * drift
                val y = Vfx.Y[j] + lift * (1.0 - u) + oy + windY * drift
                val z = Vfx.Z[j] + sz * spread + oz + windZ * drift
                t.x[base + j] = x.toFloat()
                t.y[base + j] = y.toFloat()
                t.z[base + j] = z.toFloat()
                t.w[base + j] = w0 * (0.8f + 1.9f * u) * Math.sqrt(Math.max(0.25f, 1.0f + speedBoost(s.speed[from + j])).toDouble()).toFloat() * p.widthScale * near
                val torn = 1.0f - Easing.smoothstep(0.5f, 1.0f, u) * 0.7f * Easing.smoothstep(0.35f, 0.75f, noise(u * 9.0 - time * 0.7 + c * 3.1).toFloat())
                var a = POINT_ALPHA[j] * torn
                if (mine) a = NearCamera.dark(Vfx.camera(), x, y, z, a)
                t.a[base + j] = a
            }
        }
        return true
    }

    private fun smoke(f: TrailFrame, t: Tendrils) {
        val n = t.points
        val scroll = f.now * WISP_SPEED
        RenderState.translucent(false)
        val tex = Smoke.wisps()
        for (c in 0 until t.count) {
            val base = c * n
            for (j in 0 until n) {
                Vfx.X[j] = t.x[base + j].toDouble()
                Vfx.Y[j] = t.y[base + j].toDouble()
                Vfx.Z[j] = t.z[base + j].toDouble()
                Vfx.W[j] = t.w[base + j]
                Vfx.C[j] = ColorUtil.mulAlpha(t.c[j], t.a[base + j])
                U[j] = ((t.u[j] * t.length) / WISP_LENGTH + scroll + c * 0.31).toFloat()
            }
            TrailStrip.sides(0, n, 0, f.cam.posX, f.cam.posY, f.cam.posZ, 0.0f, null, 0)
            TrailStrip.drawAlong(tex, 0, n, 1.0f, 0.0, 1.0f, U)
        }
    }

    private fun light(p: PlayerTrail, f: TrailFrame, t: Tendrils) {
        val n = t.points
        val glowAmount = glow.getFloat() / 100.0f
        val em = if (p.reduced) 0.0f else embers.getFloat() / 100.0f
        val edge = edgeAmount()
        val time = f.now
        val colorTime = f.colorTime
        RenderState.additive()
        if (edge > 0.01f) {
            val tex = Smoke.wisps()
            val scroll = f.now * WISP_SPEED
            for (c in 0 until t.count) {
                val base = c * n
                for (j in 0 until n) {
                    Vfx.X[j] = t.x[base + j].toDouble()
                    Vfx.Y[j] = t.y[base + j].toDouble()
                    Vfx.Z[j] = t.z[base + j].toDouble()
                    Vfx.W[j] = t.w[base + j] * 1.25f
                    Vfx.C[j] = ColorUtil.mulAlpha(slotColor(edgeColor, t.u[j], colorTime), t.a[base + j] * 0.16f * edge * (0.6f + 0.4f * glowAmount))
                    U[j] = ((t.u[j] * t.length) / WISP_LENGTH + scroll + c * 0.31 + 0.5).toFloat()
                }
                TrailStrip.sides(0, n, 0, f.cam.posX, f.cam.posY, f.cam.posZ, 0.0f, null, 0)
                TrailStrip.drawAlong(tex, 0, n, 1.0f, 0.0, 1.0f, U)
            }
        }
        if (em <= 0.01f) return
        for (c in 0 until t.count) {
            val base = c * n
            var m = 0
            var side = 0.0
            for (j in 0 until n) {
                val u = t.u[j]
                val lit = Easing.smoothstep(0.1f, 0.2f, u) * (1.0f - Easing.smoothstep(0.45f, 0.6f, u))
                val crack = Easing.smoothstep(0.62f, 0.7f, noise(u * 26.0 + c * 3.3 - time * 0.15).toFloat())
                val flicker = 0.6f + 0.4f * noise(time * 9.0 + j * 0.7 + c * 5.0).toFloat()
                val a = lit * crack * flicker * t.a[base + j] * em * (0.45f + 0.45f * glowAmount)
                if (a <= 0.01f) {
                    if (m >= 2) crackLine(f, m)
                    m = 0
                    continue
                }
                if (m == 0) side = (hash(j * 3 + c * 17) - 0.5) * 0.5
                val ja = Math.max(0, j - 1)
                val jb = Math.min(n - 1, j + 1)
                val ty = (t.y[base + jb] - t.y[base + ja]).toDouble()
                val vz = f.cam.posZ - t.z[base + j]
                val tz = (t.z[base + jb] - t.z[base + ja]).toDouble()
                val vy = f.cam.posY - t.y[base + j]
                val sx = ty * vz - tz * vy
                val vx = f.cam.posX - t.x[base + j]
                val tx = (t.x[base + jb] - t.x[base + ja]).toDouble()
                val sy = tz * vx - tx * vz
                val sz = tx * vy - ty * vx
                val sl = Math.sqrt(sx * sx + sy * sy + sz * sz)
                val jag = if (sl < 1.0E-9) 0.0 else (side + (hash(j * 7 + c * 131) - 0.5) * 0.1) * t.w[base + j] / sl
                Vfx.X[m] = t.x[base + j] + sx * jag
                Vfx.Y[m] = t.y[base + j] + sy * jag
                Vfx.Z[m] = t.z[base + j] + sz * jag
                Vfx.W[m] = Math.max(0.01f, t.w[base + j] * 0.05f)
                Vfx.C[m] = ColorUtil.mulAlpha(slotColor(embersColor, u, colorTime), Math.min(1.0f, a))
                ++m
            }
            if (m >= 2) crackLine(f, m)
        }
    }

    private fun crackLine(f: TrailFrame, m: Int) {
        TrailStrip.sides(0, m, 0, f.cam.posX, f.cam.posY, f.cam.posZ, 0.0f, null, 0)
        TrailStrip.draw(Textures.LINE_GLOW, 0, m, 3.5f, 0.0, 0.4f)
        TrailStrip.draw(Textures.LINE_CORE, 0, m, 1.0f, 0.0, 0.85f)
    }

    private fun emit(p: PlayerTrail, f: TrailFrame) {
        val due = piecesDue(p, 1.6 * embers.getFloat() / 100.0, 4)
        if (due == 0) return
        val s = p.shape!!
        val k = s.runs - 1
        val to = s.runEnd[k]
        val from = s.runStart[k]
        if (to - from < 2) return
        val pool = f.pieces(type)
        val life = 0.8f + lengthNow(p.speed) * 0.4f
        for (i in 0 until due) {
            if (module.piecesFull(f)) break
            rng.seed((f.now * 4507.0).toInt() + i * 173 + p.entityId * 11)
            val want = s.length * (0.1 + rng.next() * 0.4)
            var j = to - 1
            while (j > from && s.along[j] < want) --j
            val x = s.x[j] + rng.signed() * SPREAD * 0.6
            val y = s.y[j] + rng.signed() * 0.12
            val z = s.z[j] + rng.signed() * SPREAD * 0.6
            if (f.nearFade(x, y, z) < 0.4f) continue
            pool.spawn(7, x, y, z, rng.signed() * 0.2f, 0.4f + rng.next() * 0.4f, rng.signed() * 0.2f, life * (0.7f + rng.next() * 0.6f), (0.05f + rng.next() * 0.035f) * near(p, f, x, y, z))
                .gravity(-0.15f).drag(0.6f).alpha(opacity.getFloat() / 100.0f * p.alpha).flags(2)
                .color(if (tint != 0) tint else embersColor.getColor(rng.next())).wind(EMBER_WIND)
        }
    }

    override fun renderPiecesPass(f: TrailFrame, pass: FxPass) {
        if (pass == FxPass.GLOW) f.piecesIfAny(type)?.render(f.viewX, f.viewY, f.viewZ)
    }

    private fun noise(x: Double): Double {
        val fl = Math.floor(x)
        val i = fl.toInt()
        var t = x - fl
        t = t * t * (3.0 - 2.0 * t)
        return hash(i) + (hash(i + 1) - hash(i)) * t
    }

    private fun hash(i: Int): Double {
        var h = (i * 668265261) xor 0x165667B1
        h = h xor (h ushr 15)
        h *= -2048144789
        h = h xor (h ushr 13)
        return ((h ushr 8) and 0xFFFFFF) / 1.6777216E7
    }

    override fun stateForTest(): String = String.format(
        Locale.ROOT, "%d tendril(s), width %.0f%%, curl %.0f%%, embers %.0f%%, edge light %s",
        tendrils.getInt(), width.getFloat(), curl.getFloat(), embers.getFloat(), edgeLight.get().displayName(),
    )

    private class Tendrils {
        var stamp = -1.0
        var seen = 0.0
        var scene: TrailFrame? = null
        var count = 0
        var points = 0
        var length = 0.0f
        var x = FloatArray(0)
        var y = FloatArray(0)
        var z = FloatArray(0)
        var w = FloatArray(0)
        var a = FloatArray(0)
        var u = FloatArray(0)
        var c = IntArray(0)

        fun ensure(n: Int) {
            val need = n * MAX_TENDRILS
            if (x.size < need) {
                x = FloatArray(need)
                y = FloatArray(need)
                z = FloatArray(need)
                w = FloatArray(need)
                a = FloatArray(need)
            }
            if (u.size < n) {
                u = FloatArray(n)
                c = IntArray(n)
            }
        }
    }

    companion object {
        private const val MAX_TENDRILS = 5
        private const val BASE_WIDTH = 0.3
        private const val SPREAD = 0.46
        private const val CURL_STEP = 4
        private const val WISP_LENGTH = 1.6
        private const val WISP_SPEED = 0.45
        private const val TENDRIL_WIND = 0.35f
        private const val EMBER_WIND = 0.6f
        private const val WIND_AGE = 1.5
        private val U = FloatArray(1024)
        private val FLOW_X = DoubleArray(258)
        private val FLOW_Y = DoubleArray(258)
        private val FLOW_Z = DoubleArray(258)
    }
}
