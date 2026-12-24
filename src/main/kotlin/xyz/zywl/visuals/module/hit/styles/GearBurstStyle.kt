/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.hit.styles

import java.util.ArrayDeque
import java.util.Locale
import java.util.function.BooleanSupplier
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import xyz.zywl.visuals.core.Core
import xyz.zywl.visuals.fx.FxFrame
import xyz.zywl.visuals.fx.kit.Clockwork
import xyz.zywl.visuals.fx.pass.FxPass
import xyz.zywl.visuals.fx.physics.PhysicsClock
import xyz.zywl.visuals.module.hit.HitEffectModule
import xyz.zywl.visuals.module.hit.HitFx
import xyz.zywl.visuals.module.hit.HitStyle
import xyz.zywl.visuals.module.hit.HitStyleBase
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.render.RenderState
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

class GearBurstStyle(module: HitEffectModule) : HitStyleBase(
    module,
    HitStyle.GEAR_BURST,
    SECONDS,
    ColorSetting("gearburst.color", "Glow", "The hand's tip and the burst.", ColorSetting.Mode.STATIC, GLOW_COLOR, 0xFFFFC25A.toInt(), 1.0),
) {
    init {
        signature(color, GLOW_COLOR)
    }

    @JvmField
    val material: ModeSetting<Material> =
        materialSetting("gearburst", Material.BRASS, "What the dial and the gears are made of. Custom takes the Tint, with a finish.")

    @JvmField
    val finish: ModeSetting<Finish> = finishSetting("gearburst", Finish.METALLIC, material)

    @JvmField
    val tint: ColorSetting = setting(
        ColorSetting("gearburst.tint", "Tint", "The metal's color with the Custom material.", ColorSetting.Mode.STATIC, TINT_COLOR, 0xFFE8C77A.toInt(), 1.0).secondary(),
    )

    init {
        tint.visibleWhen<ColorSetting>(BooleanSupplier { material.get() == Material.CUSTOM })
        signature(tint, TINT_COLOR)
    }

    @JvmField
    val gears: SliderSetting =
        look(setting(SliderSetting("gearburst.gears", "Gears", "How many gears the dial bursts into.", 4.0, 16.0, 8.0, 1.0)))

    @JvmField
    val dial: ModeSetting<Dial> = setting(
        ModeSetting("gearburst.dial", "Dial", "What is engraved round the dial.", Dial::class.java, Dial.TICKS).style(ModeSetting.Style.CHIPS),
    )

    @JvmField
    val sweep: ModeSetting<Sweep> =
        setting(ModeSetting("gearburst.sweep", "Sweep", "How the hand goes round.", Sweep::class.java, Sweep.TICKING))

    @JvmField
    val size: SliderSetting =
        look(setting(SliderSetting("gearburst.size", "Size", "How big the dial and its gears are.", 50.0, 150.0, 100.0, 5.0).unit("%")))

    @JvmField
    val springs: BooleanSetting =
        setting(BooleanSetting("gearburst.springs", "Springs", "A few coil springs burst out with the gears.", true))

    private var dx = 0.0
    private var dy = 0.0
    private var dz = 0.0
    private var ux = 0.0
    private var uy = 0.0
    private var uz = 0.0
    private var rx = 0.0
    private var ry = 0.0
    private var rz = 0.0
    private var ox = 0.0
    private var oy = 0.0
    private var oz = 0.0
    private val pool = ArrayDeque<State>()

    override fun start(fx: HitFx) {
        val s = pool.poll() ?: State()
        s.burst = false
        s.seconds = 0.0
        s.pieces = 0
        s.floor = fx.hit.groundY
        fx.data = s
    }

    override fun finish(fx: HitFx) {
        val s = fx.data
        if (s is State && pool.size < POOL) {
            pool.push(s)
        }
        fx.data = null
    }

    override fun passes(fx: HitFx): Int {
        val solid = if (material.get().translucent(finish.get())) FxPass.TRANSLUCENT.bit() else FxPass.SOLID.bit()
        return if (fx.lod) solid else solid or FxPass.GLOW.bit()
    }

    private fun radius(fx: HitFx): Double = 0.24 * scale(fx) * size.getFloat() / 100.0

    private fun plane(fx: HitFx) {
        val b = fx.basis
        dx = fx.ix() - b.fx * 0.12
        dy = fx.iy() - b.fy * 0.12
        dz = fx.iz() - b.fz * 0.12
        ux = b.ux
        uy = b.uy
        uz = b.uz
        rx = b.rx
        ry = b.ry
        rz = b.rz
        ox = -b.fx
        oy = -b.fy
        oz = -b.fz
    }

    private fun hand(p: Float): Float {
        val t = Easing.clamp01((p - POP) / (SWEEP - POP)).toDouble()
        val turn = Clockwork.ratchet(t * 12.0, 1.0, HOUR, sweep.get() == Sweep.SMOOTH)
        return min(TWO_PI, turn).toFloat()
    }

    override fun renderPass(fx: HitFx, f: FxFrame, pass: FxPass) {
        val s = fx.data as State? ?: return
        val p = fx.progress()
        val visibility = fx.alpha() * (1.0f - Easing.smoothstep(FADE, 1.0f, p))
        if (visibility <= 0.003f) {
            return
        }
        plane(fx)
        if (pass == FxPass.GLOW) {
            glow(fx, f, s, p, visibility)
            return
        }
        val custom = material.get() == Material.CUSTOM
        val time = ColorSetting.clock()
        if (p >= SWEEP && !s.burst) {
            breakLoose(fx, s)
        }
        if (s.burst) {
            step(fx, s, f.dt * PHYS_SPEED / max(0.25f, fx.timeScale))
        }
        MeshBatch.begin(material.get(), finish.get(), fx.light, RIM, WHITE, true, pass == FxPass.SOLID)
        val dialAlpha = if (p < SWEEP) 1.0f else 1.0f - Easing.clamp01((p - SWEEP) / (BURST - SWEEP))
        if (dialAlpha > 0.003f) {
            dials(fx, f, p, visibility * dialAlpha, custom, time)
        }
        if (s.burst) {
            pieces(fx, f, s, visibility, custom, time)
        }
        MeshBatch.end()
        if (dialAlpha > 0.003f && p >= POP * 0.5f) {
            engraving(fx, f, p, visibility * dialAlpha)
        }
    }

    private fun metal(custom: Boolean, along: Float, time: Double, a: Float): Int {
        val c = if (custom) tint.getColor(along, time) else WHITE
        val a8 = Math.round(Easing.clamp01(a) * (if (custom) c ushr 24 else 255).toFloat())
        return (a8 shl 24) or (c and 0xFFFFFF)
    }

    private fun dials(fx: HitFx, f: FxFrame, p: Float, visibility: Float, custom: Boolean, time: Double) {
        val r = radius(fx)
        val pop = Easing.outBack(Easing.clamp01(p / (POP * 0.45f)), 2.2f)
        val lid = Easing.outCubic(Easing.clamp01((p - POP * 0.3f) / (POP * 0.7f)))
        val grow = if (p > SWEEP) 1.0 + 0.15 * Easing.clamp01((p - SWEEP) / (BURST - SWEEP)) else 1.0
        val sr = r * pop * grow
        if (sr <= 1.0E-4) {
            return
        }
        val cx = f.rx(dx)
        val cy = f.ry(dy)
        val cz = f.rz(dz)
        val col = metal(custom, 0.5f, time, visibility * fx.keep.cover(cx, cy, cz))
        val handAngle = hand(p)
        dialFace(cx, cy, cz, sr, col, handAngle.toDouble(), fx.crit)
        if (fx.crit) {
            val ir = sr * 0.55
            val lift = sr * 0.07
            dialFace(cx + ox * lift, cy + oy * lift, cz + oz * lift, ir, col, -handAngle.toDouble(), false)
        }
        val phi = Math.toRadians(150.0) * lid
        val t = sr * 0.06
        val cphi = cos(phi)
        val sphi = sin(phi)
        val hx = cx - rx * sr + ox * sr * 0.05
        val hy = cy - ry * sr + oy * sr * 0.05
        val hz = cz - rz * sr + oz * sr * 0.05
        val mx = rx * cphi + ox * sphi
        val my = ry * cphi + oy * sphi
        val mz = rz * cphi + oz * sphi
        val nx = ox * cphi - rx * sphi
        val ny = oy * cphi - ry * sphi
        val nz = oz * cphi - rz * sphi
        val lx = hx + mx * sr + nx * t * 0.5
        val ly = hy + my * sr + ny * t * 0.5
        val lz = hz + mz * sr + nz * t * 0.5
        val lidCol = metal(custom, 0.5f, time, visibility * fx.keep.cover(lx, ly, lz))
        Clockwork.ring(lx, ly, lz, nx, ny, nz, mx, my, mz, ux, uy, uz, sr * 0.03, sr * 0.98, t, 24, lidCol, 0.15f)
        Clockwork.ring(lx + nx * t * 0.5, ly + ny * t * 0.5, lz + nz * t * 0.5, nx, ny, nz, mx, my, mz, ux, uy, uz, sr * 0.03, sr * 0.25, t * 0.6, 16, lidCol, 0.15f)
    }

    private fun dialFace(cx: Double, cy: Double, cz: Double, r: Double, col: Int, angle: Double, hollow: Boolean) {
        val t = r * 0.1
        Clockwork.ring(cx, cy, cz, ox, oy, oz, rx, ry, rz, ux, uy, uz, r * 0.86, r, t, 32, col, 0.1f)
        val px = cx - ox * t * 0.25
        val py = cy - oy * t * 0.25
        val pz = cz - oz * t * 0.25
        Clockwork.ring(px, py, pz, ox, oy, oz, rx, ry, rz, ux, uy, uz, if (hollow) r * 0.55 else r * 0.03, r * 0.88, t * 0.4, 32, col, 0.05f)
        val c = cos(angle)
        val s = sin(angle)
        val hx = ux * c + rx * s
        val hy = uy * c + ry * s
        val hz = uz * c + rz * s
        Clockwork.hand(cx + ox * t * 0.35, cy + oy * t * 0.35, cz + oz * t * 0.35, ox, oy, oz, hx, hy, hz, r * 0.7, r * 0.13, r * 0.035, col, 0.3f)
    }

    private fun engraving(fx: HitFx, f: FxFrame, p: Float, visibility: Float) {
        val r = radius(fx) * Easing.outBack(Easing.clamp01(p / (POP * 0.45f)), 2.2f)
        if (r <= 1.0E-4) {
            return
        }
        val cx = f.rx(dx)
        val cy = f.ry(dy)
        val cz = f.rz(dz)
        val a = 0.78f * visibility * fx.keep.cover(cx, cy, cz)
        val dark = ColorUtil.withAlpha(ENGRAVING, a)
        val lift = r * 0.1 * 0.05 + 0.001
        val lx = ox * lift
        val ly = oy * lift
        val lz = oz * lift
        val face = faceSign()
        RenderState.decal(true)
        val inner = fx.crit
        Clockwork.ticks(cx, cy, cz, ux, uy, uz, rx, ry, rz, lx, ly, lz, r * 0.75, r * 0.2, 0.0, dark, null)
        val d = dial.get()
        if (d != Dial.TICKS) {
            if (inner) {
                val ir = r * 0.55
                val il = r * 0.07 + lift
                Clockwork.glyphs(cx, cy, cz, ux, uy, uz, rx, ry, rz, ox * il, oy * il, oz * il, ir * 0.62, ir * 0.3, 0.0, HOUR, face, d == Dial.ROMAN, dark, null)
            } else {
                Clockwork.glyphs(cx, cy, cz, ux, uy, uz, rx, ry, rz, lx, ly, lz, r * 0.52, r * 0.22, 0.0, HOUR, face, d == Dial.ROMAN, dark, null)
            }
        } else if (inner) {
            val ir = r * 0.55
            val il = r * 0.07 + lift
            Clockwork.ticks(cx, cy, cz, ux, uy, uz, rx, ry, rz, ox * il, oy * il, oz * il, ir * 0.75, ir * 0.2, 0.0, dark, null)
        }
        RenderState.decal(false)
    }

    private fun faceSign(): Int {
        val nx = uy * rz - uz * ry
        val ny = uz * rx - ux * rz
        val nz = ux * ry - uy * rx
        return if (nx * ox + ny * oy + nz * oz > 0.0) -1 else 1
    }

    private fun breakLoose(fx: HitFx, s: State) {
        s.burst = true
        s.seconds = 0.0
        val r = radius(fx)
        val g = min(MAX_PIECES - MAX_SPRINGS, Math.round(gears.getInt().toFloat() * fx.density * (if (fx.crit) 2.0f else 1.0f)))
        val sp = if (springs.get()) min(MAX_SPRINGS, if (fx.crit) 4 else 2) else 0
        s.gears = max(1, g)
        s.pieces = s.gears + sp
        s.floor = fx.hit.groundY
        val b = fx.basis
        for (i in 0 until s.pieces) {
            val id = fx.seed + i * 31
            val a = hash(id, 1) * PI * 2.0
            val d = r * 0.7 * sqrt(hash(id, 2))
            val ca = cos(a)
            val sa = sin(a)
            val ex = ux * ca + rx * sa
            val ey = uy * ca + ry * sa
            val ez = uz * ca + rz * sa
            s.x[i] = dx + ex * d
            s.y[i] = dy + ey * d
            s.z[i] = dz + ez * d
            s.lx[i] = s.x[i]
            s.ly[i] = s.y[i]
            s.lz[i] = s.z[i]
            val cone = Math.toRadians(45.0) * sqrt(hash(id, 3))
            val around = hash(id, 4) * PI * 2.0
            val sc = sin(cone)
            val cc = cos(cone)
            val ac = cos(around)
            val asn = sin(around)
            val wx = b.fx * cc + (b.rx * ac + b.ux * asn) * sc
            val wy = b.fy * cc + (b.ry * ac + b.uy * asn) * sc
            val wz = b.fz * cc + (b.rz * ac + b.uz * asn) * sc
            val speed = 1.0 + 0.8 * hash(id, 5)
            val out = 0.4 + 0.4 * hash(id, 6)
            s.vx[i] = wx * speed + ex * out
            s.vy[i] = wy * speed + ey * out + 0.2 + 0.7 * hash(id, 7)
            s.vz[i] = wz * speed + ez * out
            val k = hash(id, 8)
            if (i < s.gears) {
                val big = k < 0.25
                s.radius[i] = r * (if (big) 0.36 + 0.1 * hash(id, 9) else 0.18 + 0.12 * hash(id, 9))
                s.teeth[i] = if (big) 12 + 2 * (hash(id, 10) * 3.0).toInt() else 8 + 2 * (hash(id, 10) * 2.0).toInt()
                s.spokes[i] = if (big) 3 + (hash(id, 11) * 3.0).toInt() else 0
            } else {
                s.radius[i] = r * 0.42
                s.teeth[i] = 0
                s.spokes[i] = 0
            }
            s.turn[i] = hash(id, 12) * PI * 2.0
            s.spin[i] = (if (hash(id, 13) < 0.5) -1.0 else 1.0) * (10.0 + 14.0 * hash(id, 14))
            s.axle[i * 3] = ox
            s.axle[i * 3 + 1] = oy
            s.axle[i * 3 + 2] = oz
            val tx = hash(id, 15) - 0.5
            val ty = hash(id, 16) - 0.5
            val tz = hash(id, 17) - 0.5
            val tl = sqrt(tx * tx + ty * ty + tz * tz) + 1.0E-9
            s.tumbleAxis[i * 3] = tx / tl
            s.tumbleAxis[i * 3 + 1] = ty / tl
            s.tumbleAxis[i * 3 + 2] = tz / tl
            s.tumble[i] = 0.0
            s.tumbleRate[i] = 5.0 + 7.0 * hash(id, 18)
            s.phase[i] = FLYING
            s.bounced[i] = -1.0
        }
    }

    private fun step(fx: HitFx, s: State, dt: Double) {
        val steps = s.clock.advance(dt)
        val h = PhysicsClock.STEP
        repeat(steps) {
            s.seconds += h
            for (i in 0 until s.pieces) {
                s.lx[i] = s.x[i]
                s.ly[i] = s.y[i]
                s.lz[i] = s.z[i]
                when (s.phase[i]) {
                    FLYING, BOUNCED -> fly(fx, s, i, h)
                    ROLLING -> roll(s, i, h)
                }
            }
        }
    }

    private fun pieces(fx: HitFx, f: FxFrame, s: State, visibility: Float, custom: Boolean, time: Double) {
        val a = s.clock.alpha()
        val thick = radius(fx) * 0.09
        for (i in 0 until s.pieces) {
            val x = f.rx(s.lx[i] + (s.x[i] - s.lx[i]) * a)
            val y = f.ry(s.ly[i] + (s.y[i] - s.ly[i]) * a)
            val z = f.rz(s.lz[i] + (s.z[i] - s.lz[i]) * a)
            axle(s, i)
            val k = visibility * fx.keep.solid(x, y, z)
            val col = metal(custom, i.toFloat() / s.pieces.toFloat(), time, k)
            var glint = 0.05f
            if (s.bounced[i] >= 0.0) {
                val since = s.seconds - s.bounced[i]
                glint += (0.9 * exp(-since / 0.06)).toFloat()
            }
            if (i < s.gears && s.spokes[i] > 0) {
                Clockwork.gear(x, y, z, AX[0], AX[1], AX[2], s.radius[i], thick, s.turn[i], s.teeth[i], s.spokes[i], col, glint)
            } else if (i < s.gears) {
                Clockwork.kiteGear(x, y, z, AX[0], AX[1], AX[2], s.radius[i], thick * 1.2, s.turn[i], col)
            } else {
                val half = s.radius[i] * 0.5
                Clockwork.spring(
                    x - AX[0] * half,
                    y - AX[1] * half,
                    z - AX[2] * half,
                    x + AX[0] * half,
                    y + AX[1] * half,
                    z + AX[2] * half,
                    s.radius[i] * 0.22,
                    s.radius[i] * 0.05,
                    5,
                    col,
                    glint,
                )
            }
        }
    }

    private fun glow(fx: HitFx, f: FxFrame, s: State, p: Float, visibility: Float) {
        val col = color.getColor(0.5f)
        val r = radius(fx)
        val cx = f.rx(dx)
        val cy = f.ry(dy)
        val cz = f.rz(dz)
        val calm = Core.instance!!.isReduceFlashing
        if (p >= POP && p < SWEEP) {
            val angle = hand(p).toDouble()
            val c = cos(angle)
            val sn = sin(angle)
            val tip = r * 0.66
            val lift = r * 0.06
            val hx = cx + (ux * c + rx * sn) * tip + ox * lift
            val hy = cy + (uy * c + ry * sn) * tip + oy * lift
            val hz = cz + (uz * c + rz * sn) * tip + oz * lift
            val t = Easing.clamp01((p - POP) / (SWEEP - POP)) * 12.0
            val tick = if (sweep.get() == Sweep.SMOOTH) 0.6f else 0.45f + 0.55f * exp(-(t - floor(t)) * 6.0).toFloat()
            Vfx.sprite(Textures.GLOW, hx, hy, hz, r * 0.5, 0.0f, alpha(col, 0.55f * visibility * tick))
            Vfx.sprite(Textures.SPARK, hx, hy, hz, r * 0.22, 0.0f, core(col, 0.8f * visibility * tick))
        }
        if (p >= SWEEP && p < SWEEP + FLASH) {
            val q = Easing.clamp01((p - SWEEP) / FLASH)
            val k = (1.0f - q) * visibility
            if (calm) {
                Vfx.sprite(Textures.GLOW, cx, cy, cz, r * 2.2, 0.0f, alpha(col, 0.3f * k))
            } else {
                Vfx.sprite(Textures.GLOW, cx, cy, cz, r * (2.4 + 1.6 * q), 0.0f, alpha(col, 0.65f * k))
                Vfx.sprite(Textures.FLARE, cx, cy, cz, r * (1.6 + 2.0 * q), (q * 1.5).toFloat(), core(col, 0.9f * k))
            }
        }
        if (s.burst && !fx.lod) {
            val a = s.clock.alpha()
            for (i in 0 until s.pieces) {
                if (s.bounced[i] < 0.0) {
                    continue
                }
                val since = s.seconds - s.bounced[i]
                if (since > 0.12) {
                    continue
                }
                val k = (1.0 - since / 0.12).toFloat() * visibility
                val x = f.rx(s.lx[i] + (s.x[i] - s.lx[i]) * a)
                val y = f.ry(s.floor + s.radius[i] * 0.4)
                val z = f.rz(s.lz[i] + (s.z[i] - s.lz[i]) * a)
                Vfx.sprite(Textures.SPARK, x, y, z, s.radius[i] * 1.4, (since * 20.0).toFloat(), core(col, 0.7f * k))
            }
        }
    }

    override fun stateForTest(fx: HitFx): String? {
        val s = fx.data as State? ?: return null
        val p = fx.progress()
        val head = String.format(
            Locale.ROOT,
            "%s, %s, %s, dial %.3f, hand %.0f deg",
            material.get().displayName(),
            dial.get().displayName(),
            sweep.get().displayName(),
            radius(fx),
            Math.toDegrees(hand(p).toDouble()),
        )
        if (!s.burst) {
            return head + if (p < POP) "; popping open" else "; ticking round"
        }
        var flying = 0
        var bounced = 0
        var rolling = 0
        var resting = 0
        for (i in 0 until s.pieces) {
            when (s.phase[i]) {
                FLYING -> flying++
                BOUNCED -> bounced++
                ROLLING -> rolling++
                else -> resting++
            }
        }
        return head + String.format(
            Locale.ROOT,
            "; burst: %d gears and %d springs: %d flying, %d bounced, %d rolling, %d resting",
            s.gears,
            s.pieces - s.gears,
            flying,
            bounced,
            rolling,
            resting,
        )
    }

    enum class Dial(private val label: String, private val details: String) : Displayable {
        TICKS("Ticks", "Tick marks round the dial"),
        ROMAN("Roman numerals", "I to XII round the dial"),
        STARS("Stars", "A star at each hour"),
        ;

        override fun displayName(): String = label

        override fun description(): String = details
    }

    enum class Sweep(private val label: String, private val details: String) : Displayable {
        TICKING("Ticking", "The hand jumps from hour to hour"),
        SMOOTH("Smooth", "The hand glides round"),
        ;

        override fun displayName(): String = label

        override fun description(): String = details
    }

    private class State {
        val clock = PhysicsClock()
        var burst = false
        var seconds = 0.0
        var gears = 0
        var pieces = 0
        val x = DoubleArray(MAX_PIECES)
        val y = DoubleArray(MAX_PIECES)
        val z = DoubleArray(MAX_PIECES)
        val lx = DoubleArray(MAX_PIECES)
        val ly = DoubleArray(MAX_PIECES)
        val lz = DoubleArray(MAX_PIECES)
        val vx = DoubleArray(MAX_PIECES)
        val vy = DoubleArray(MAX_PIECES)
        val vz = DoubleArray(MAX_PIECES)
        val radius = DoubleArray(MAX_PIECES)
        val turn = DoubleArray(MAX_PIECES)
        val spin = DoubleArray(MAX_PIECES)
        val tumble = DoubleArray(MAX_PIECES)
        val tumbleRate = DoubleArray(MAX_PIECES)
        val axle = DoubleArray(MAX_PIECES * 3)
        val tumbleAxis = DoubleArray(MAX_PIECES * 3)
        val roll = DoubleArray(MAX_PIECES * 2)
        val teeth = IntArray(MAX_PIECES)
        val spokes = IntArray(MAX_PIECES)
        val phase = IntArray(MAX_PIECES)
        val bounced = DoubleArray(MAX_PIECES)
        var floor = 0.0
    }

    private companion object {
        private const val POP = 0.13333334f
        private const val SWEEP = 0.46666667f
        private const val BURST = 0.53333336f
        private const val FADE = 0.88f
        private const val FLASH = 0.1266667f
        private const val SECONDS = 0.75f
        private const val MAX_PIECES = 40
        private const val MAX_SPRINGS = 6
        private const val POOL = 8
        private const val GRAVITY = 18.0
        private const val BOUNCE = 0.32
        private const val ROLL_FRICTION = 3.0
        private const val PHYS_SPEED = 1.8
        private const val RIM = 0.16f
        private const val HOUR = PI / 6
        private const val ENGRAVING = 0xFF1A140C.toInt()
        private const val GLOW_COLOR = 0xFFFFE7A3.toInt()
        private const val TINT_COLOR = 0xFFC9A34E.toInt()
        private const val WHITE = 0xFFFFFFFF.toInt()
        private const val FLYING = 0
        private const val BOUNCED = 1
        private const val ROLLING = 2
        private const val RESTING = 3
        private val AX = DoubleArray(3)

        private fun fly(fx: HitFx, s: State, i: Int, h: Double) {
            s.vy[i] -= GRAVITY * h
            s.x[i] += s.vx[i] * h
            s.y[i] += s.vy[i] * h
            s.z[i] += s.vz[i] * h
            s.turn[i] += s.spin[i] * h
            s.tumble[i] += s.tumbleRate[i] * h
            val low = s.floor + s.radius[i] * 0.5
            if (!(s.y[i] < low && s.vy[i] < 0.0)) {
                return
            }
            s.y[i] = low
            if (s.phase[i] == FLYING) {
                s.vy[i] = -s.vy[i] * BOUNCE
                s.vx[i] *= 0.75
                s.vz[i] *= 0.75
                s.tumbleRate[i] *= 0.5
                s.spin[i] *= 0.6
                s.bounced[i] = s.seconds
                s.phase[i] = BOUNCED
            } else if (i < s.gears) {
                val sp = sqrt(s.vx[i] * s.vx[i] + s.vz[i] * s.vz[i])
                val wx = if (sp > 0.001) s.vx[i] / sp else fx.basis.fx
                val wz = if (sp > 0.001) s.vz[i] / sp else fx.basis.fz
                val wl = sqrt(wx * wx + wz * wz) + 1.0E-9
                s.roll[i * 2] = wx / wl
                s.roll[i * 2 + 1] = wz / wl
                s.vx[i] = max(0.4, sp) + 0.3
                s.y[i] = s.floor + s.radius[i]
                s.vy[i] = 0.0
                s.phase[i] = ROLLING
            } else {
                s.phase[i] = RESTING
            }
        }

        private fun roll(s: State, i: Int, h: Double) {
            val sp = max(0.0, s.vx[i] - ROLL_FRICTION * h)
            s.vx[i] = sp
            s.x[i] += s.roll[i * 2] * sp * h
            s.z[i] += s.roll[i * 2 + 1] * sp * h
            s.turn[i] -= sp / max(0.001, s.radius[i]) * h
            if (sp <= 0.0) {
                s.phase[i] = RESTING
            }
        }

        private fun axle(s: State, i: Int) {
            val phase = s.phase[i]
            if (phase == ROLLING || (phase == RESTING && i < s.gears && s.roll[i * 2] * s.roll[i * 2] + s.roll[i * 2 + 1] * s.roll[i * 2 + 1] > 0.5)) {
                AX[0] = -s.roll[i * 2 + 1]
                AX[1] = 0.0
                AX[2] = s.roll[i * 2]
                return
            }
            val kx = s.tumbleAxis[i * 3]
            val ky = s.tumbleAxis[i * 3 + 1]
            val kz = s.tumbleAxis[i * 3 + 2]
            val x = s.axle[i * 3]
            val y = s.axle[i * 3 + 1]
            val z = s.axle[i * 3 + 2]
            val c = cos(s.tumble[i])
            val sn = sin(s.tumble[i])
            val d = kx * x + ky * y + kz * z
            AX[0] = x * c + (ky * z - kz * y) * sn + kx * d * (1.0 - c)
            AX[1] = y * c + (kz * x - kx * z) * sn + ky * d * (1.0 - c)
            AX[2] = z * c + (kx * y - ky * x) * sn + kz * d * (1.0 - c)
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
