/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.kill.styles

import xyz.zywl.visuals.core.Core
import xyz.zywl.visuals.fx.FxFrame
import xyz.zywl.visuals.fx.kit.Chains
import xyz.zywl.visuals.fx.kit.Clockwork
import xyz.zywl.visuals.fx.pass.FxPass
import xyz.zywl.visuals.fx.physics.PhysicsClock
import xyz.zywl.visuals.fx.physics.RigidBox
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
import xyz.zywl.visuals.render.look.BodyLook
import xyz.zywl.visuals.render.material.Finish
import xyz.zywl.visuals.render.material.Material
import xyz.zywl.visuals.render.material.MeshBatch
import xyz.zywl.visuals.setting.BooleanSetting
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.ModeSetting
import xyz.zywl.visuals.setting.SliderSetting
import java.util.Locale

class WindDownStyle(module: KillEffectsModule) : KillStyleBase(
    module, KillStyle.WIND_DOWN,
    ColorSetting("winddown.color", "Glow", "The glints and the last spark.", ColorSetting.Mode.STATIC, -6237, -15253, 1.0)
) {
    @JvmField val material: ModeSetting<Material>
    @JvmField val finish: ModeSetting<Finish>
    @JvmField val gears: BooleanSetting
    @JvmField val key: BooleanSetting
    @JvmField val pieces: SliderSetting
    @JvmField val scatter: SliderSetting
    @JvmField val windTime: SliderSetting

    init {
        signature(color, -6237)
        material = materialSetting("winddown", Material.BRASS, "What the automaton is made of. Custom takes its Tint, with a finish.")
        finish = finishSetting("winddown", Finish.METALLIC, material)
        gears = setting(BooleanSetting("winddown.gears", "Gears at Joints", "Small gears turn at the neck, the shoulders and the hips.", true))
        key = setting(BooleanSetting("winddown.key", "Wind-Up Key", "A wind-up key turns on its back.", true))
        pieces = look(setting(SliderSetting(
            "winddown.pieces", "Pieces", "How many pieces it falls apart into (its six parts among them).", 10.0, 40.0, 24.0, 1.0
        )))
        scatter = look(setting(SliderSetting("winddown.scatter", "Scatter", "How far the pieces fly.", 0.0, 100.0, 50.0, 5.0).unit("%")))
        windTime = look(setting(SliderSetting("winddown.windTime", "Wind-Down Time", "How long it takes to wind down.", 0.4, 2.0, 0.9, 0.1).unit("s")))
    }

    private fun wind(): Float = windTime.getFloat()

    private fun windEnd(): Float = SWEPT + wind()

    override fun seconds(fx: KillFx): Float = windEnd() + APART + SETTLE

    override fun leavesBody(): Boolean = true

    override fun passes(fx: KillFx): Int = FxPass.SOLID.bit() or FxPass.GLOW.bit()

    override fun start(fx: KillFx) {
        val s = State()
        var ax = fx.ctx.dirX
        var az = fx.ctx.dirZ
        var l = Math.sqrt(ax * ax + az * az)
        if (l < 1.0E-4) {
            ax = 0.0
            az = 1.0
            l = 1.0
        }
        s.awayX = ax / l
        s.awayZ = az / l
        val n = Math.min(MAX, Math.max(6, if (fx.lod) pieces.getInt() / 2 else pieces.getInt()))
        for (i in 0 until n) {
            val p = s.pieces[i]
            if (i < 6) {
                p.kind = PART
                p.part = i
                continue
            }
            val h = hash(fx.seed, i * 7 + 1)
            p.kind = if (h < 0.55) GEAR else if (h < 0.9) PLATE else SPRING
            p.part = (hash(fx.seed, i * 7 + 2) * 6.0).toInt() % 6
            p.size = (0.05 + 0.07 * hash(fx.seed, i * 7 + 3)) * fx.size
            p.teeth = 8 + (hash(fx.seed, i * 7 + 4) * 9.0).toInt()
            p.hx = (0.07 + 0.08 * hash(fx.seed, i * 7 + 5)) * fx.size
            p.hy = (0.05 + 0.06 * hash(fx.seed, i * 7 + 6)) * fx.size
            p.hz = 0.012 * fx.size
        }
        s.count = n
        fx.data = s
    }

    private fun winding(fx: KillFx): Float = fx.phase(SWEPT, windEnd())

    private fun ticked(k: Float, perSecond: Double, step: Double): Double {
        val runs = (1.0 - Math.pow(1.0 - k, 3.0)) / 3.0 * wind()
        return Clockwork.ratchet(runs, 1.0 / perSecond, step, false)
    }

    private fun pose(fx: KillFx, parts: Array<BodyProxy.Part>) {
        for (i in 0 until 6) parts[i].copy(fx.rest[i])
        val k = winding(fx)
        if (k <= 0.0f) return
        val sag = Easing.inOutCubic(k).toDouble()
        val jerk = twitch(k)
        val b = parts[1]
        val lx = b.r[0]
        val ly = b.r[3]
        val lz = b.r[6]
        val dx = b.r[1]
        val dy = b.r[4]
        val dz = b.r[7]
        val px = 0.05859375
        val h = parts[0]
        val nx = h.x + h.r[1] * 4.0 * px
        val ny = h.y + h.r[4] * 4.0 * px
        val nz = h.z + h.r[7] * 4.0 * px
        rotateAbout(h, nx, ny, nz, lx, ly, lz, Math.toRadians(24.0 * sag - 12.0 * jerk))
        for (arm in 2..3) {
            val a = parts[arm]
            val sx = a.x - a.r[1] * 4.0 * px
            val sy = a.y - a.r[4] * 4.0 * px
            val sz = a.z - a.r[7] * 4.0 * px
            val side = if (arm == 2) -1.0 else 1.0
            rotateAbout(a, sx, sy, sz, dz * side, 0.0, -dx * side, Math.toRadians(10.0 * jerk))
            rotateAbout(a, sx, sy, sz, lx, ly, lz, Math.toRadians(8.0 * sag))
        }
        val hx = b.x + dx * 6.0 * px
        val hy = b.y + dy * 6.0 * px
        val hz = b.z + dz * 6.0 * px
        for (i in 0 until 4) rotateAbout(parts[i], hx, hy, hz, lx, ly, lz, Math.toRadians(9.0 * sag + 3.0 * jerk))
        for (p in parts) p.y -= 0.07 * sag * fx.size
    }

    override fun update(fx: KillFx, dt: Float) {
        val s = fx.data as State? ?: return
        if (!s.apart && fx.t >= windEnd()) fallApart(fx, s)
        if (!s.apart) return
        val steps = s.clock.advance(dt.toDouble())
        for (i in 0 until s.count) {
            val p = s.pieces[i]
            repeat(steps) { p.box.step(fx.collider(), GRAVITY, DAMPING) }
        }
    }

    private fun fallApart(fx: KillFx, s: State) {
        s.apart = true
        val parts = s.drawn
        pose(fx, parts)
        val force = 0.5 + scatter.getFloat() / 100.0 * 2.5
        for (i in 0 until s.count) {
            val p = s.pieces[i]
            val q = parts[p.part]
            if (p.kind == PART) {
                val b = PlayerModel.base(p.part, fx.ctx.body.slim)
                val k = 0.029296875
                p.box.place(q.x, q.y, q.z, q.r, b.w * k, b.h * k, b.d * k)
            } else {
                val ox = (hash(fx.seed, i * 11 + 1) - 0.5) * 0.25
                val oy = (hash(fx.seed, i * 11 + 2) - 0.5) * 0.5
                val oz = (hash(fx.seed, i * 11 + 3) - 0.5) * 0.15
                val x = q.x + q.r[0] * ox + q.r[1] * oy + q.r[2] * oz
                val y = q.y + q.r[3] * ox + q.r[4] * oy + q.r[5] * oz
                val z = q.z + q.r[6] * ox + q.r[7] * oy + q.r[8] * oz
                val hx = if (p.kind == GEAR) p.size else if (p.kind == SPRING) p.size * 1.2 else p.hx
                val hy = if (p.kind == GEAR) p.size else if (p.kind == SPRING) p.size * 0.35 else p.hy
                val hz = if (p.kind == GEAR) p.size * 0.18 else if (p.kind == SPRING) p.size * 0.35 else p.hz
                p.box.place(x, y, z, q.r, hx, hy, hz)
            }
            p.box.restitution = if (p.kind == PART) 0.25f else 0.4f
            val spread = (hash(fx.seed, i * 11 + 4) - 0.5) * 2.2
            val side = -s.awayZ * spread
            val sideZ = s.awayX * spread
            val strength = if (p.kind == PART) 0.6 else 1.0
            val out = force * (0.6 + 0.8 * hash(fx.seed, i * 11 + 5)) * strength
            p.vx = (s.awayX * out + side) * fx.size
            p.vy = (1.0 + 2.2 * hash(fx.seed, i * 11 + 6)) * strength * fx.size
            p.vz = (s.awayZ * out + sideZ) * fx.size
            val spin = if (p.kind == PART) 4.0 else 12.0
            p.wx = (hash(fx.seed, i * 11 + 7) - 0.5) * spin
            p.wy = (hash(fx.seed, i * 11 + 8) - 0.5) * spin
            p.wz = (hash(fx.seed, i * 11 + 9) - 0.5) * spin
            p.box.setVelocity(p.vx, p.vy, p.vz, p.wx, p.wy, p.wz, 0.008333333333333333)
        }
    }

    override fun renderPass(fx: KillFx, f: FxFrame, pass: FxPass) {
        val s = fx.data as State? ?: return
        if (pass == FxPass.SOLID) solid(fx, f, s) else glow(fx, f, s)
    }

    private fun solid(fx: KillFx, f: FxFrame, s: State) {
        val t = fx.t
        val end = fx.endPhase()
        val look = fx.look
        look.material = material.get()
        look.finish = finish.get()
        look.materialTint = -2513855
        look.glint = 0.1f
        look.roundness = 0.9f
        look.reflectTilt = 0.35f
        look.worldLight = fx.light
        look.detail = 1
        look.dissolve = -1.0f
        if (t < SWEPT) {
            look.kind = BodyLook.SKIN
            look.sweepTo = BodyLook.MATERIAL
            look.sweep = Easing.inOutCubic(t / SWEPT)
            look.sweepMode = 1
            look.sweepOX = fx.ctx.feetX
            look.sweepOY = fx.ctx.feetY
            look.sweepOZ = fx.ctx.feetZ
            look.sweepSpan = 1.95f
            look.sweepEdgeColor = color.getColor(0.5f) or OPAQUE
        } else {
            look.kind = BodyLook.MATERIAL
            look.sweepTo = null
        }
        val parts = s.drawn
        if (!s.apart) {
            pose(fx, parts)
        } else {
            val a = s.clock.alpha()
            for (i in 0 until s.count) {
                val p = s.pieces[i]
                if (p.kind != PART) continue
                val d = parts[p.part]
                d.copy(fx.rest[p.part])
                p.box.interpolate(a, s.c, s.r)
                d.x = s.c[0]
                d.y = s.c[1]
                d.z = s.c[2]
                System.arraycopy(s.r, 0, d.r, 0, 9)
            }
        }
        var alpha = 1.0f
        var sink = 0.0
        if (end > 0.0f) {
            alpha = when (fx.bodyEnd) {
                KillEffectsModule.BodyEnd.SINK -> {
                    sink = Easing.inCubic(end) * 0.6
                    1.0f - Easing.smoothstep(0.7f, 1.0f, end)
                }
                KillEffectsModule.BodyEnd.DUST -> {
                    if (!s.dusted) {
                        s.dusted = true
                        brassDust(fx, s)
                    }
                    1.0f - Easing.smoothstep(0.0f, 0.6f, end)
                }
                else -> 1.0f - Easing.smoothstep(0.0f, 1.0f, end)
            }
        }
        if (alpha <= 0.003f) return
        if (sink > 0.0) for (p in parts) p.y -= sink
        val before = look.alpha
        look.alpha = alpha * fx.alpha()
        look.lightmap = !fx.preview
        look.now = f.now
        BodyProxy.draw(fx.ctx.body, parts, look, f.viewX, f.viewY, f.viewZ)
        look.alpha = before
        RenderState.translucent(true)
        val m = material.get()
        val tint = if (m == Material.CUSTOM) look.materialTint else -1
        MeshBatch.begin(m, finish.get(), fx.light, RIM, -1, true, alpha >= 0.999f)
        val col = ColorUtil.mulAlpha(tint, alpha * fx.alpha())
        if (!s.apart) joints(fx, f, parts, col) else loose(f, s, col, sink)
        MeshBatch.end()
        RenderState.translucent(true)
    }

    private fun joints(fx: KillFx, f: FxFrame, parts: Array<BodyProxy.Part>, col: Int) {
        val k = winding(fx)
        val px = 0.05859375
        val sc = fx.size.toDouble()
        val b = parts[1]
        if (gears.get()) {
            val turn = ticked(k, 6.0, 0.5235987755982988)
            gearAt(f, b, 0.0, -6.0 * px, -2.3 * px, b.r[2], b.r[5], b.r[8], 0.095 * sc, turn, 12, col)
            for (side in -1..1 step 2) {
                gearAt(
                    f, b, side * 4.5 * px, -4.0 * px, 0.0, b.r[0] * side, b.r[3] * side, b.r[6] * side,
                    0.085 * sc, -turn * side, 10, col
                )
                gearAt(f, b, side * 2.0 * px, 6.0 * px, -2.3 * px, b.r[2], b.r[5], b.r[8], 0.07 * sc, turn * 1.3 * side, 9, col)
            }
        }
        if (key.get()) {
            var turn = ticked(k, 3.0, 0.7853981633974483)
            if (fx.crit && k > 0.55f) {
                turn -= Easing.outCubic(Easing.clamp01((k - 0.55f) / 0.2f)) * Math.PI * 3.0
            }
            val pop = if (fx.crit) Easing.clamp01((k - 0.78f) / 0.22f).toDouble() else 0.0
            val bx = b.r[2]
            val by = b.r[5]
            val bz = b.r[8]
            val ox = b.x + bx * 2.2 * px - b.r[1] * 1.5 * px
            val oy = b.y + by * 2.2 * px - b.r[4] * 1.5 * px
            val oz = b.z + bz * 2.2 * px - b.r[7] * 1.5 * px
            val fly = pop * 0.9 * sc
            val kx = ox + bx * (0.12 * sc + fly)
            val ky = oy + by * (0.12 * sc + fly) + pop * pop * 0.4 * sc
            val kz = oz + bz * (0.12 * sc + fly)
            if (pop > 0.0) {
                Clockwork.spring(
                    f.rx(ox), f.ry(oy), f.rz(oz), f.rx(kx), f.ry(ky), f.rz(kz), 0.025 * sc, 0.005 * sc, 6, col, 0.2f
                )
            } else {
                Chains.box(
                    f.rx(ox + bx * 0.06 * sc), f.ry(oy + by * 0.06 * sc), f.rz(oz + bz * 0.06 * sc), bx, by, bz,
                    b.r[0], b.r[3], b.r[6], b.r[1], b.r[4], b.r[7], 0.06 * sc, 0.012 * sc, 0.012 * sc, col, 0.15f
                )
            }
            val c = Math.cos(turn)
            val s2 = Math.sin(turn)
            val ux = b.r[0] * c + b.r[1] * s2
            val uy = b.r[3] * c + b.r[4] * s2
            val uz = b.r[6] * c + b.r[7] * s2
            val vx = by * uz - bz * uy
            val vy = bz * ux - bx * uz
            val vz = bx * uy - by * ux
            for (lobe in -1..1 step 2) {
                val lx = kx + ux * 0.06 * sc * lobe
                val ly = ky + uy * 0.06 * sc * lobe
                val lz = kz + uz * 0.06 * sc * lobe
                Clockwork.ring(
                    f.rx(lx), f.ry(ly), f.rz(lz), vx, vy, vz, bx, by, bz, ux, uy, uz,
                    0.018 * sc, 0.045 * sc, 0.014 * sc, 12, col, 0.2f
                )
            }
        }
    }

    private fun loose(f: FxFrame, s: State, col: Int, sink: Double) {
        val a = s.clock.alpha()
        for (i in 0 until s.count) {
            val p = s.pieces[i]
            if (p.kind == PART) continue
            p.box.interpolate(a, s.c, s.r)
            val x = f.rx(s.c[0])
            val y = f.ry(s.c[1] - sink)
            val z = f.rz(s.c[2])
            val r = s.r
            when (p.kind) {
                GEAR -> Clockwork.gear(x, y, z, r[2], r[5], r[8], p.size, p.size * 0.3, 0.0, p.teeth, if (p.teeth > 12) 4 else 0, col, 0.2f)
                PLATE -> Chains.box(x, y, z, r[0], r[3], r[6], r[1], r[4], r[7], r[2], r[5], r[8], p.hx, p.hy, p.hz, col, 0.15f)
                else -> {
                    val l = p.size * 1.1
                    Clockwork.spring(
                        x - r[0] * l, y - r[3] * l, z - r[6] * l, x + r[0] * l, y + r[3] * l, z + r[6] * l,
                        p.size * 0.3, p.size * 0.06, 5, col, 0.2f
                    )
                }
            }
        }
    }

    private fun brassDust(fx: KillFx, s: State) {
        val each = Math.max(2, fx.count(6.0f, false))
        for (i in 0 until s.count) {
            val p = s.pieces[i]
            repeat(if (p.kind == PART) each * 3 else each) {
                val col = ColorUtil.lerp(-4684242, -863622, fx.rng.next())
                fx.particles.spawn(
                    12, p.box.cx + fx.rng.signed() * 0.15, p.box.cy + fx.rng.signed() * 0.1, p.box.cz + fx.rng.signed() * 0.15,
                    fx.rng.signed() * 0.25f, 0.5f + fx.rng.next() * 0.6f, fx.rng.signed() * 0.25f, 1.1f, 0.035f * fx.size
                ).drag(0.8f).color(col).end(0.01f).delay(fx.rng.next() * 0.5f).wind(DUST_WIND)
            }
        }
    }

    private fun glow(fx: KillFx, f: FxFrame, s: State) {
        if (s.apart || !key.get()) return
        val calm = Core.instance!!.isReduceFlashing
        val col = color.getColor(0.5f)
        val b = fx.rest[1]
        val px = 0.05859375
        val x = b.x + b.r[2] * (2.2 * px + 0.12 * fx.size)
        val y = b.y + b.r[5] * (2.2 * px + 0.12 * fx.size)
        val z = b.z + b.r[8] * (2.2 * px + 0.12 * fx.size)
        val k = winding(fx)
        val last = 1.0f - Easing.clamp01(Math.abs(k - 0.97f) / 0.05f)
        if (last > 0.0f) {
            val a = (if (calm) 0.4f else 0.9f) * last * fx.alpha()
            Vfx.sprite(Textures.SPARK, f.rx(x), f.ry(y), f.rz(z), 0.35 * fx.size, 0.3f, ColorUtil.mulAlpha(ColorUtil.core(col), a))
        }
        val glint = (0.5 + 0.5 * Math.sin(fx.t * 9.0)).toFloat() * speed(k).toFloat() * 0.35f
        if (glint > 0.02f) {
            Vfx.sprite(Textures.GLOW, f.rx(x), f.ry(y), f.rz(z), 0.25 * fx.size, 0.0f, ColorUtil.mulAlpha(col, glint * fx.alpha()))
        }
    }

    override fun stateForTest(fx: KillFx): String? {
        val s = fx.data as State? ?: return null
        val t = fx.t
        val phase = when {
            t < SWEPT -> "turning to brass"
            t < windEnd() -> "winding down"
            t < windEnd() + APART -> "falling apart"
            t < seconds(fx) -> "settling"
            else -> "the pile"
        }
        var asleep = 0
        for (i in 0 until s.count) if (s.pieces[i].box.sleeping) asleep++
        return String.format(
            Locale.ROOT, "%s; %s, %d pieces (%d at rest), wind-down %.1f s, speed %.2f, gears %s, key %s%s",
            phase, material.get().displayName(), s.count, asleep, wind(), speed(winding(fx)),
            if (gears.get()) "on" else "off", if (key.get()) "on" else "off", if (fx.crit) ", crit key" else ""
        )
    }

    private class Piece {
        var kind = PART
        var part = 0
        val box = RigidBox()
        var size = 0.0
        var hx = 0.0
        var hy = 0.0
        var hz = 0.0
        var teeth = 0
        var vx = 0.0
        var vy = 0.0
        var vz = 0.0
        var wx = 0.0
        var wy = 0.0
        var wz = 0.0
    }

    private class State {
        val clock = PhysicsClock()
        val pieces = Array(MAX) { Piece() }
        var count = 0
        var apart = false
        var awayX = 0.0
        var awayZ = 0.0
        var keyTurn = 0.0
        var sparked = false
        var dusted = false
        val drawn = BodyProxy.newParts()
        val c = DoubleArray(3)
        val r = DoubleArray(9)
    }

    private companion object {
        const val SWEPT = 0.4f
        const val APART = 0.5f
        const val SETTLE = 0.4f
        const val MAX = 40
        const val PART = 0
        const val GEAR = 1
        const val PLATE = 2
        const val SPRING = 3
        const val GRAVITY = 24.0
        const val DAMPING = 0.004
        const val RIM = 0.2f
        const val DUST_WIND = 0.4f
        const val OPAQUE = -0x1000000
        val ROT = DoubleArray(9)

        fun speed(k: Float): Double {
            val v = Math.max(0.0, 1.0 - k)
            return v * v
        }

        fun twitch(k: Float): Double {
            var sum = 0.0
            for (a in doubleArrayOf(0.45, 0.68, 0.86)) {
                val d = k - a
                if (!(d >= 0.0) || !(d < 0.12)) continue
                sum += Math.sin(d / 0.12 * Math.PI) * Math.exp(-d * 18.0)
            }
            return sum
        }

        fun rotateAbout(q: BodyProxy.Part, px: Double, py: Double, pz: Double, kx: Double, ky: Double, kz: Double, a: Double) {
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

        fun gearAt(
            f: FxFrame, b: BodyProxy.Part, u: Double, v: Double, w: Double,
            ax: Double, ay: Double, az: Double, r: Double, turn: Double, teeth: Int, col: Int
        ) {
            val x = b.x + b.r[0] * u + b.r[1] * v + b.r[2] * w
            val y = b.y + b.r[3] * u + b.r[4] * v + b.r[5] * w
            val z = b.z + b.r[6] * u + b.r[7] * v + b.r[8] * w
            Clockwork.gear(f.rx(x), f.ry(y), f.rz(z), ax, ay, az, r, r * 0.3, turn, teeth, if (teeth > 9) 4 else 0, col, 0.2f)
        }

        fun hash(a: Int, b: Int): Double {
            var h = (a * 668265261) xor ((b + 374761393) * -1640531535)
            h = h xor (h ushr 15)
            h *= -2048144789
            h = h xor (h ushr 13)
            return ((h ushr 8) and 0xFFFFFF) / 1.6777216E7
        }
    }
}
