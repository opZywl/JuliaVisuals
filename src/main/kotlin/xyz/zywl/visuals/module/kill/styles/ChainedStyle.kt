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
import xyz.zywl.visuals.fx.kit.Chains
import xyz.zywl.visuals.fx.kit.Clockwork
import xyz.zywl.visuals.fx.kit.Surface
import xyz.zywl.visuals.fx.pass.FxPass
import xyz.zywl.visuals.module.kill.KillEffectsModule
import xyz.zywl.visuals.module.kill.KillFx
import xyz.zywl.visuals.module.kill.KillStyle
import xyz.zywl.visuals.module.kill.KillStyleBase
import xyz.zywl.visuals.render.BodyProxy
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.render.PlayerModel
import xyz.zywl.visuals.render.RenderState
import xyz.zywl.visuals.render.Textures
import xyz.zywl.visuals.render.Vfx
import xyz.zywl.visuals.render.material.Finish
import xyz.zywl.visuals.render.material.Material
import xyz.zywl.visuals.render.material.MeshBatch
import xyz.zywl.visuals.setting.BooleanSetting
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.ModeSetting
import xyz.zywl.visuals.setting.SliderSetting

class ChainedStyle(module: KillEffectsModule) : KillStyleBase(
    module, KillStyle.CHAINED,
    ColorSetting("chained.color", "Ring Glow", "The ring's glow and its closing flash.", ColorSetting.Mode.STATIC, -9864, -19641, 1.0)
) {
    private val a = DoubleArray(3)
    private val b = DoubleArray(3)

    init {
        signature(color, -9864)
    }

    @JvmField val material = materialSetting("chained", Material.GOLD, "What the chains and the ring are made of. Custom takes the Tint, with a finish.")
    @JvmField val finish = finishSetting("chained", Finish.METALLIC, material)
    @JvmField val tint = setting(
        ColorSetting("chained.tint", "Tint", "The metal's color with the Custom material.", ColorSetting.Mode.STATIC, -1525686, -6237, 1.0).secondary()
    )

    init {
        tint.visibleWhen<ColorSetting> { material.get() == Material.CUSTOM }
        signature(tint, -1525686)
    }

    @JvmField val chains = look(setting(SliderSetting("chained.chains", "Chains", "How many chains burst out of the ground.", 2.0, 6.0, 4.0, 1.0)))
    @JvmField val kneel = setting(BooleanSetting("chained.kneel", "Kneel", "The chains force the body down to its knees before the drag.", true))
    @JvmField val pullSpeed = look(setting(SliderSetting("chained.pullSpeed", "Pull Speed", "How fast the chains drag the body under.", 50.0, 200.0, 100.0, 5.0).unit("%")))
    @JvmField val groundRing = setting(BooleanSetting("chained.groundRing", "Ground Ring", "A gilded ring opens on the ground and swallows the body (off: the ground itself).", true))
    @JvmField val linkSize = look(setting(SliderSetting("chained.linkSize", "Link Size", "How big the links are.", 50.0, 150.0, 100.0, 5.0).unit("%")))

    private fun drag(): Float {
        return 60.000004f / pullSpeed.getFloat()
    }

    override fun seconds(fx: KillFx): Float {
        return 1.1f + drag() + 0.3f + 0.2f
    }

    override fun start(fx: KillFx) {
        val s = State()
        val n = Math.min(12, Math.round(chains.getInt().toFloat() * (if (fx.crit) 2.0f else 1.0f) * (if (fx.lod) 0.5f else 1.0f)))
        s.n = Math.max(2, n)
        s.link = 0.15 * fx.size.toDouble() * linkSize.getFloat().toDouble() / 100.0
        s.floor.y = fx.ctx.groundY
        s.floor.cx = fx.ctx.feetX
        s.floor.cz = fx.ctx.feetZ
        val toYou = Math.atan2(-fx.ctx.dirZ, -fx.ctx.dirX)
        for (k in 0 until s.n) {
            val a = toYou + Math.PI * 2 * k.toDouble() / s.n.toDouble() + (hash(fx.seed, k * 5 + 1) - 0.5) * 0.4
            val r = 0.95 * fx.size.toDouble() * (0.9 + 0.2 * hash(fx.seed, k * 5 + 2))
            s.ax[k] = fx.ctx.feetX + Math.cos(a) * r
            s.az[k] = fx.ctx.feetZ + Math.sin(a) * r
            val rank = Math.min(k, s.n - k)
            s.delay[k] = 0.05 * rank.toDouble()
            s.height[k] = 0.15 + 0.5 * (k.toDouble() * 0.618 % 1.0)
            s.turn[k] = if ((k and 1) == 0) 1 else -1
        }
        fx.data = s
    }

    override fun passes(fx: KillFx): Int {
        val body = if (material.get().translucent(finish.get())) FxPass.TRANSLUCENT.bit() else 0
        return FxPass.SOLID.bit() or body or FxPass.TRANSLUCENT.bit() or (if (fx.lod) 0 else FxPass.GLOW.bit())
    }

    private fun pose(fx: KillFx, k: Double, sink: Double) {
        val p = fx.parts
        for (i in 0 until 6) {
            p[i].copy(fx.rest[i])
        }
        if (k > 0.0) {
            val body = fx.rest[1]
            val lx = body.r[0]
            val ly = body.r[3]
            val lz = body.r[6]
            val dx = body.r[1]
            val dy = body.r[4]
            val dz = body.r[7]
            for (leg in 4..5) {
                val q = p[leg]
                val px = q.x - q.r[1] * 6.0 * 0.05859375
                val py = q.y - q.r[4] * 6.0 * 0.05859375
                val pz = q.z - q.r[7] * 6.0 * 0.05859375
                rotateAbout(q, px, py, pz, lx, ly, lz, Math.toRadians(82.0) * k)
            }
            for (arm in 2..3) {
                val q = p[arm]
                val ay = q.r[4]
                val az = q.r[7]
                val cx = ay * 0.0 - az * -1.0
                val ax = q.r[1]
                val cy = az * 0.0 - ax * 0.0
                val cz = ax * -1.0 - ay * 0.0
                val cl = Math.sqrt(cx * cx + cy * cy + cz * cz)
                if (!(cl > 1.0E-6)) continue
                val ang = Math.acos(Math.max(-1.0, Math.min(1.0, -ay))) * k
                val px = q.x - q.r[1] * 4.0 * 0.05859375
                val py = q.y - q.r[4] * 4.0 * 0.05859375
                val pz = q.z - q.r[7] * 4.0 * 0.05859375
                rotateAbout(q, px, py, pz, cx / cl, cy / cl, cz / cl, ang)
            }
            val head = p[0]
            rotateAbout(head, head.x + head.r[1] * 4.0 * 0.05859375, head.y + head.r[4] * 4.0 * 0.05859375, head.z + head.r[7] * 4.0 * 0.05859375, lx, ly, lz, Math.toRadians(12.0) * k)
            val hx = fx.ctx.dirX
            val hz = fx.ctx.dirZ
            val hl = Math.sqrt(hx * hx + hz * hz)
            if (hl > 1.0E-6) {
                val kx = hz / hl
                val kz = -(hx / hl)
                val bx = body.x + dx * 6.0 * 0.05859375
                val by = body.y + dy * 6.0 * 0.05859375
                val bz = body.z + dz * 6.0 * 0.05859375
                for (part in 0..3) {
                    rotateAbout(p[part], bx, by, bz, kx, 0.0, kz, Math.toRadians(14.0) * k)
                }
            }
        }
        val down = 0.5 * k + sink
        for (i in 0 until 6) {
            val q = p[i]
            q.y -= down
            q.clip = true
            q.cnx = 0.0
            q.cny = 1.0
            q.cnz = 0.0
            q.cd = fx.ctx.groundY + 0.002
        }
    }

    private fun rotateAbout(q: BodyProxy.Part, px: Double, py: Double, pz: Double, kx: Double, ky: Double, kz: Double, a: Double) {
        val c = Math.cos(a)
        val s = Math.sin(a)
        val t = 1.0 - c
        ROT[0] = c + kx * kx * t
        ROT[1] = kx * ky * t - kz * s
        ROT[2] = kx * kz * t + ky * s
        ROT[3] = ky * kx * t + kz * s
        ROT[4] = c + ky * ky * t
        ROT[5] = ky * kz * t - kx * s
        ROT[6] = kz * kx * t - ky * s
        ROT[7] = kz * ky * t + kx * s
        ROT[8] = c + kz * kz * t
        val ox = q.x - px
        val oy = q.y - py
        val oz = q.z - pz
        q.x = px + ROT[0] * ox + ROT[1] * oy + ROT[2] * oz
        q.y = py + ROT[3] * ox + ROT[4] * oy + ROT[5] * oz
        q.z = pz + ROT[6] * ox + ROT[7] * oy + ROT[8] * oz
        PlayerModel.mul9(ROT, q.r, q.r)
    }

    override fun update(fx: KillFx, dt: Float) {
        val s = fx.data as State? ?: return

        val t = fx.t
        val k = if (kneel.get()) Easing.inOutCubic(fx.phase(0.6f, 0.9f)).toDouble() else 0.0
        val drag = drag()
        val under = Easing.inCubic(fx.phase(1.1f, 1.1f + drag)).toDouble()
        s.sink = under * 2.3
        pose(fx, k, s.sink)
        val r = if (groundRing.get()) 0.78 * fx.size.toDouble() else 0.55 * fx.size.toDouble()
        val open = Easing.outBack(fx.phase(0.9f, 1.1f), 1.4f)
        val shut = Easing.inCubic(fx.phase(1.1f + drag, 1.1f + drag + 0.3f))
        s.ring = r * open.toDouble() * (1.0 - shut.toDouble())
        s.floor.hole = Math.max(0.0, s.ring * 0.88)
        if (t >= 0.6f && !s.physics) {
            toPhysics(fx, s)
        }
        if (s.physics) {
            ropes(fx, s, dt, under, shut.toDouble())
        }
    }

    private fun wrapStart(fx: KillFx, s: State, k: Int) {
        helix(fx, s, k, 0.0, V)
    }

    private fun helix(fx: KillFx, s: State, k: Int, u: Double, out: DoubleArray) {
        val b = fx.parts[1]
        val lx = b.r[0]
        val ly = b.r[3]
        val lz = b.r[6]
        val dx = b.r[1]
        val dy = b.r[4]
        val dz = b.r[7]
        val bx = b.r[2]
        val by = b.r[5]
        val bz = b.r[8]
        val ax = s.ax[k] - b.x
        val az = s.az[k] - b.z
        val a0 = Math.atan2(ax * bx + az * bz, ax * lx + az * lz)
        val a = a0 + s.turn[k].toDouble() * Math.PI * 1.25 * u
        val rr = 0.36 * fx.size.toDouble() * (1.0 + 0.04 * Math.sin(u * 9.0))
        val h = (s.height[k] - 0.12 * u) * fx.size.toDouble()
        val ca = Math.cos(a) * rr
        val sa = Math.sin(a) * rr
        out[0] = b.x + lx * ca + bx * sa - dx * h
        out[1] = b.y + ly * ca + by * sa - dy * h
        out[2] = b.z + lz * ca + bz * sa - dz * h
    }

    private fun run(fx: KillFx, s: State, k: Int, u: Double, t: Float, out: DoubleArray) {
        wrapStart(fx, s, k)
        val hx = V[0]
        val hy = V[1]
        val hz = V[2]
        val gx = s.ax[k]
        val gy = fx.ctx.groundY
        val gz = s.az[k]
        val local = Math.max(0.0, t.toDouble() - s.delay[k])
        val straight = Easing.smoothstep(0.25f, 0.6f, local.toFloat())
        val mx = (gx + hx) * 0.5
        val my = Math.max(gy, hy) + 0.6 * fx.size.toDouble() * (1.0 - straight)
        val mz = (gz + hz) * 0.5
        val w = 1.0 - u
        val x = w * w * gx + 2.0 * w * u * mx + u * u * hx
        val y = w * w * gy + 2.0 * w * u * my + u * u * hy
        val z = w * w * gz + 2.0 * w * u * mz + u * u * hz
        val wave = 0.18 * fx.size.toDouble() * Math.sin(u * Math.PI * 2.0 - local * 22.0) * Math.exp(-local * 6.0) * Math.sin(u * Math.PI)
        val sx = -(hz - gz)
        val sz = hx - gx
        val sl = Math.sqrt(sx * sx + sz * sz) + 1.0E-9
        out[0] = x + sx / sl * wave
        out[1] = y
        out[2] = z + sz / sl * wave
    }

    private fun toPhysics(fx: KillFx, s: State) {
        s.physics = true
        for (k in 0 until s.n) {
            wrapStart(fx, s, k)
            val dx = V[0] - s.ax[k]
            val dy = V[1] - fx.ctx.groundY
            val dz = V[2] - s.az[k]
            val len = Math.sqrt(dx * dx + dy * dy + dz * dz)
            val spacing = s.link * 0.72
            val pts = Math.max(3, Math.min(40, Math.ceil(len * 1.06 / spacing).toInt() + 1))
            s.points[k] = pts
            val r = s.rope[k]
            r.reset(pts, spacing, s.ax[k], fx.ctx.groundY, s.az[k], dx, dy, dz)
            for (i in 0 until pts) {
                run(fx, s, k, i.toDouble() / (pts.toDouble() - 1.0), 1.6f, V)
                r.place(i, V[0], V[1], V[2])
            }
        }
    }

    private fun ropes(fx: KillFx, s: State, dt: Float, under: Double, shut: Double) {
        for (k in 0 until s.n) {
            val r = s.rope[k]
            val last = s.points[k] - 1
            val toward = Easing.smoothstep(0.1f, 0.9f, under.toFloat())
            val ex = fx.ctx.feetX + (s.ax[k] - fx.ctx.feetX) * 0.35
            val ez = fx.ctx.feetZ + (s.az[k] - fx.ctx.feetZ) * 0.35
            val px = s.ax[k] + (ex - s.ax[k]) * toward
            val pz = s.az[k] + (ez - s.az[k]) * toward
            val py = fx.ctx.groundY - 1.2 * Math.max(0.0, shut) - 0.6 * Easing.smoothstep(0.7f, 1.0f, under.toFloat()).toDouble()
            r.pin(0, true, px, py, pz)
            wrapStart(fx, s, k)
            r.pin(last, true, V[0], V[1], V[2])
            r.step(dt.toDouble(), s.floor)
        }
    }

    override fun renderPass(fx: KillFx, f: FxFrame, pass: FxPass) {
        val s = fx.data as State? ?: return

        val alpha = fx.alpha()
        if (pass == FxPass.GLOW) {
            glow(fx, f, s, alpha)
            return
        }
        val glass = material.get().translucent(finish.get())
        if (pass == FxPass.TRANSLUCENT) {
            hole(fx, f, s, alpha)
            if (!glass) {
                return
            }
        }
        if (pass == FxPass.SOLID) {
            body(fx, f)
            if (glass) {
                return
            }
        }
        val custom = material.get() == Material.CUSTOM
        val col = if (custom) tint.getColor(0.5f) else -1
        val metal = (Math.round(255.0f * alpha * (if (custom) (col ushr 24).toFloat() / 255.0f else 1.0f)) shl 24) or (col and 0xFFFFFF)
        val glint = 0.06f + 0.8f * Math.exp((-Math.abs(fx.t - 0.55f)).toDouble() * 25.0).toFloat()
        MeshBatch.begin(material.get(), finish.get(), fx.light, 0.16f, -1, true, pass == FxPass.SOLID)
        for (k in 0 until s.n) {
            chain(fx, f, s, k, metal, glint)
        }
        if (s.ring > 0.01) {
            val cx = f.rx(fx.ctx.feetX)
            val cy = f.ry(fx.ctx.groundY + 0.025)
            val cz = f.rz(fx.ctx.feetZ)
            Clockwork.ring(cx, cy, cz, 0.0, 1.0, 0.0, 1.0, 0.0, 0.0, 0.0, 0.0, 1.0, s.ring * 0.92, s.ring * 1.06, 0.05 * fx.size.toDouble(), 40, metal, 0.12f)
            if (fx.crit) {
                Clockwork.ring(cx, cy - 0.005, cz, 0.0, 1.0, 0.0, 1.0, 0.0, 0.0, 0.0, 0.0, 1.0, s.ring * 1.08, s.ring * 1.26, 0.035 * fx.size.toDouble(), 48, metal, 0.12f)
            }
        }
        MeshBatch.end()
        if (fx.crit && s.ring > 0.01) {
            val cx = f.rx(fx.ctx.feetX)
            val cy = f.ry(fx.ctx.groundY + 0.025 + 0.02)
            val cz = f.rz(fx.ctx.feetZ)
            RenderState.decal(true)
            Clockwork.ticks(cx, cy, cz, 1.0, 0.0, 0.0, 0.0, 0.0, 1.0, 0.0, 0.001, 0.0, s.ring * 1.17, s.ring * 0.14, fx.t.toDouble() * 3.0, ColorUtil.mulAlpha(-14018040, 0.8f * alpha), null)
            RenderState.decal(false)
        }
    }

    private fun body(fx: KillFx, f: FxFrame) {
        if ((fx.data as State).sink > 2.25) {
            return
        }
        fx.drawBody(f)
        RenderState.translucent(true)
    }

    private fun chain(fx: KillFx, f: FxFrame, s: State, k: Int, col: Int, glint: Float) {
        val local = (fx.t.toDouble() - s.delay[k]).toFloat()
        if (local <= 0.0f) {
            return
        }
        val ground = fx.ctx.groundY
        val spacing = s.link * 0.72
        if (!s.physics) {
            val grown = Easing.outCubic(Easing.clamp01(local / 0.25f)).toDouble()
            run(fx, s, k, 0.0, fx.t, a)
            val steps = Math.max(2, Math.ceil(runLength(fx, s, k) / spacing).toInt())
            for (i2 in 1..steps) {
                val u2 = i2.toDouble() / steps.toDouble()
                if (u2 > grown) break
                run(fx, s, k, u2, fx.t, b)
                link(f, a, b, i2, s.link, col, glint, ground)
                a[0] = b[0]
                a[1] = b[1]
                a[2] = b[2]
            }
            if (grown < 0.999) {
                return
            }
        } else {
            val r = s.rope[k]
            for (i in 1 until s.points[k]) {
                a[0] = r.x(i - 1)
                a[1] = r.y(i - 1)
                a[2] = r.z(i - 1)
                b[0] = r.x(i)
                b[1] = r.y(i)
                b[2] = r.z(i)
                link(f, a, b, i, s.link, col, glint, ground)
            }
        }
        val wrapped = Easing.outCubic(Easing.clamp01((local - 0.25f) / 0.3f))
        if (wrapped <= 0.0f) {
            return
        }
        val links = Math.min(40, Math.max(4, Math.ceil(0.36 * fx.size.toDouble() * Math.PI * 1.25 / spacing).toInt()))
        helix(fx, s, k, 0.0, a)
        for (i in 1..links) {
            val u = i.toDouble() / links.toDouble()
            if (u > wrapped.toDouble()) break
            helix(fx, s, k, u, b)
            link(f, a, b, i + 1, s.link, col, glint, ground)
            a[0] = b[0]
            a[1] = b[1]
            a[2] = b[2]
        }
    }

    private fun runLength(fx: KillFx, s: State, k: Int): Double {
        wrapStart(fx, s, k)
        val dx = V[0] - s.ax[k]
        val dy = V[1] - fx.ctx.groundY
        val dz = V[2] - s.az[k]
        return Math.sqrt(dx * dx + dy * dy + dz * dz) * 1.15
    }

    private fun link(f: FxFrame, p: DoubleArray, q: DoubleArray, i: Int, size: Double, col: Int, glint: Float, ground: Double) {
        if (p[1] < ground - 0.01 && q[1] < ground - 0.01) {
            return
        }
        Chains.linkBetween(f.rx(p[0]), f.ry(p[1]), f.rz(p[2]), f.rx(q[0]), f.ry(q[1]), f.rz(q[2]), 0.0, 1.0, 0.0, (i and 1) == 1, size, col, glint)
    }

    private fun hole(fx: KillFx, f: FxFrame, s: State, alpha: Float) {
        if (s.ring <= 0.01 || !groundRing.get()) {
            return
        }
        val cx = f.rx(fx.ctx.feetX)
        val cy = f.ry(fx.ctx.groundY + 0.012)
        val cz = f.rz(fx.ctx.feetZ)
        val dark = ColorUtil.mulAlpha(-16448766, alpha)
        RenderState.decal(true)
        for (pass in 0 until 2) {
            val h = s.ring * (if (pass == 0) 1.15 else 0.8)
            Vfx.quadUV(Textures.GLOW, cx - h, cy, cz - h, 0.0, 0.0, dark, cx + h, cy, cz - h, 1.0, 0.0, dark, cx + h, cy, cz + h, 1.0, 1.0, dark, cx - h, cy, cz + h, 0.0, 1.0, dark)
        }
        RenderState.decal(false)
    }

    private fun glow(fx: KillFx, f: FxFrame, s: State, alpha: Float) {
        val col = color.getColor(0.5f)
        val calm = Core.instance!!.isReduceFlashing
        val taut = Math.exp((-Math.abs(fx.t - 0.55f)).toDouble() * 18.0).toFloat()
        if (taut > 0.02f) {
            for (k in 0 until s.n) {
                wrapStart(fx, s, k)
                Vfx.sprite(Textures.SPARK, f.rx(V[0]), f.ry(V[1]), f.rz(V[2]), 0.35 * fx.size.toDouble(), fx.t * 4.0f + k.toFloat(), coreColor(col, (if (calm) 0.35f else 0.8f) * taut * alpha))
            }
        }
        val cx = f.rx(fx.ctx.feetX)
        val cy = f.ry(fx.ctx.groundY + 0.06)
        val cz = f.rz(fx.ctx.feetZ)
        if (s.ring > 0.01) {
            Vfx.sprite(Textures.GLOW, cx, cy, cz, s.ring * 2.6, 0.0f, ColorUtil.mulAlpha(col, 0.35f * alpha))
        }
        val drag = drag()
        val shutAt = 1.1f + drag + 0.3f
        val flash = Easing.clamp01(1.0f - Math.abs(fx.t - shutAt) / 0.18f)
        if (flash > 0.0f) {
            val size = (if (calm) 1.2 else 2.4) * fx.size.toDouble()
            Vfx.sprite(Textures.GLOW, cx, cy + 0.1, cz, size, 0.0f, ColorUtil.mulAlpha(col, (if (calm) 0.3f else 0.75f) * flash * alpha))
            if (!calm) {
                Vfx.sprite(Textures.FLARE, cx, cy + 0.1, cz, size * 0.8, 0.4f, coreColor(col, 0.8f * flash * alpha))
            }
        }
    }

    override fun stateForTest(fx: KillFx): String? {
        val s = fx.data as State? ?: return null

        val t = fx.t
        val drag = drag()
        val phase = when {
            t < 0.25f -> "bursting out"
            t < 0.6f -> "wrapping"
            t < 0.9f -> "kneeling"
            t < 1.1f -> "ring opening"
            t < 1.1f + drag -> "dragged under"
            t < 1.1f + drag + 0.3f -> "ring closing"
            else -> "gone"
        }
        var stretch = 0.0
        if (s.physics) {
            for (k in 0 until s.n) {
                stretch = Math.max(stretch, s.rope[k].stretchForTest())
            }
        }
        return String.format(Locale.ROOT, "%s, %s; %d chains (link %.3f), %s, ring %.2f, sunk %.2f%s", material.get().displayName(), phase, s.n, s.link, if (s.physics) String.format(Locale.ROOT, "ropes (stretch %.4f)", stretch) else "whipping", s.ring, s.sink, if (kneel.get()) "" else ", no kneel")
    }

    private fun hash(a: Int, b: Int): Double {
        var h = (a * 668265261) xor ((b + 374761393) * -1640531535)
        h = h xor (h ushr 15)
        h *= -2048144789
        h = h xor (h ushr 13)
        return ((h ushr 8) and 0xFFFFFF).toDouble() / 1.6777216E7
    }

    private class Floor : Surface {
        var y = 0.0
        var cx = 0.0
        var cz = 0.0
        var hole = 0.0

        override fun at(x: Double, y: Double, z: Double): Double {
            val dx = x - cx
            val dz = z - cz
            return if (dx * dx + dz * dz < hole * hole) Double.NaN else this.y
        }
    }

    private class State {
        var n = 0
        val ax = DoubleArray(12)
        val az = DoubleArray(12)
        val delay = DoubleArray(12)
        val height = DoubleArray(12)
        val start = DoubleArray(12)
        val turn = IntArray(12)
        val rope = Array(12) { Chains.Rope() }
        val points = IntArray(12)
        var physics = false
        val floor = Floor()
        var link = 0.0
        var sink = 0.0
        var ring = 0.0
    }

    private companion object {
        val ROT = DoubleArray(9)
        val V = DoubleArray(3)

        fun coreColor(color: Int, alpha: Float): Int = ColorUtil.mulAlpha(ColorUtil.core(color), alpha)
    }
}
