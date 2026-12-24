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
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import xyz.zywl.visuals.core.Core
import xyz.zywl.visuals.fx.Basis
import xyz.zywl.visuals.fx.FxFrame
import xyz.zywl.visuals.fx.kit.Liquid
import xyz.zywl.visuals.fx.pass.FxPass
import xyz.zywl.visuals.module.hit.HitEffectModule
import xyz.zywl.visuals.module.hit.HitFx
import xyz.zywl.visuals.module.hit.HitStyle
import xyz.zywl.visuals.module.hit.HitStyleBase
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

class QuicksilverStyle(module: HitEffectModule) : HitStyleBase(
    module,
    HitStyle.QUICKSILVER,
    SECONDS,
    ColorSetting("quicksilver.color", "Tint", "The metal's color with the Custom material.", ColorSetting.Mode.STATIC, TINT, 0xFF9FB4C8.toInt(), 1.0),
) {
    private val ringRho = DoubleArray(RINGS + 1) { 1.0 - (1.0 - it / RINGS.toDouble()).pow(1.6) }
    private val at = DoubleArray(3)

    @JvmField
    val material: ModeSetting<Material> = materialSetting("quicksilver", Material.CHROME, "What the liquid is made of. Custom takes the Tint, with a finish.")

    @JvmField
    val finish: ModeSetting<Finish> = finishSetting("quicksilver", Finish.METALLIC, material)

    init {
        color.visibleWhen<ColorSetting>(BooleanSupplier { material.get() == Material.CUSTOM })
        signature(color, TINT)
        colorLast()
    }

    @JvmField
    val droplets: SliderSetting =
        look(setting(SliderSetting("quicksilver.droplets", "Droplets", "How many droplets the splash breaks into.", 3.0, 10.0, 6.0, 1.0)))

    @JvmField
    val size: SliderSetting =
        look(setting(SliderSetting("quicksilver.size", "Size", "How big the splash and its droplets are.", 50.0, 150.0, 100.0, 5.0).unit("%")))

    @JvmField
    val merge: SliderSetting =
        setting(SliderSetting("quicksilver.merge", "Merge Strength", "How far apart two droplets start to flow into one.", 0.0, 100.0, 60.0, 5.0).unit("%"))

    @JvmField
    val disc: BooleanSetting =
        setting(BooleanSetting("quicksilver.disc", "Disc", "The drop spreads into a thin, rippling mirror disc before it breaks up.", true))

    @JvmField
    val quality: ModeSetting<Quality> = setting(
        ModeSetting(
            "quicksilver.quality",
            "Quality",
            "How fine the liquid's surface is: Low, Medium or High (a little more work each frame).",
            Quality::class.java,
            Quality.MEDIUM,
        ),
    )

    private val pool = ArrayDeque<State>()
    private var cx = 0.0
    private var cy = 0.0
    private var cz = 0.0
    private var sc = 0.0
    private lateinit var b: Basis
    private var bodyR = 0.0
    private var bodyU = 0.0
    private var halfW = 0.0
    private var halfH = 0.0
    private val segCos = DoubleArray(SEGS)
    private val segSin = DoubleArray(SEGS)
    private val edge = DoubleArray(SEGS)
    private val edgeSlope = DoubleArray(SEGS)
    private val shiftSin = DoubleArray(SEGS)
    private val shiftCos = DoubleArray(SEGS)
    private val shiftSlope = DoubleArray(SEGS)
    private val lens = DoubleArray(RINGS + 1)
    private val lensSlope = DoubleArray(RINGS + 1)
    private val crownH = DoubleArray(RINGS + 1)
    private val crownSlope = DoubleArray(RINGS + 1)
    private val env = DoubleArray(RINGS + 1)
    private val envSlope = DoubleArray(RINGS + 1)
    private val waveSin = DoubleArray(RINGS + 1)
    private val waveCos = DoubleArray(RINGS + 1)

    override fun start(fx: HitFx) {
        val s = pool.poll() ?: State()
        val n = min(MAX_DROPLETS, fx.count(droplets.getInt().toFloat(), true))
        s.droplets = n
        val pairs = (n + 1) / 2
        val turn = hash(fx.seed, 1)
        for (i in 0 until n) {
            val id = fx.seed + i * 37
            val pair = i shr 1
            val pid = fx.seed + pair * 53
            var k = (pair + 0.25 + 0.5 * hash(pid, 2) + turn) / pairs
            k -= floor(k)
            s.way[i] = Math.toRadians(-55.0 + 290.0 * k)
            s.swing[i] = if ((i xor 1) >= n) 0 else if (i % 2 == 0) 1 else -1
            s.cone[i] = Math.toRadians(12.0 + 18.0 * hash(pid, 3))
            s.speed[i] = 0.85 + 0.3 * hash(pid, 4)
            s.size[i] = 0.85 + 0.3 * hash(id, 5)
            s.lift[i] = 0.6 * hash(pid, 6) - 0.1
            s.along[i] = hash(id, 7)
        }
        s.phase1 = hash(fx.seed, 8) * TWO_PI
        s.phase2 = hash(fx.seed, 9) * TWO_PI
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
        val body = if (material.get().translucent(finish.get())) FxPass.TRANSLUCENT.bit() else FxPass.SOLID.bit()
        return if (fx.lod) body else body or FxPass.GLOW.bit()
    }

    private fun setUp(fx: HitFx, f: FxFrame) {
        b = fx.basis
        sc = scale(fx) * size.getFloat() / 100.0
        cx = f.rx(fx.ix()) - b.fx * 0.07
        cy = f.ry(fx.iy()) - b.fy * 0.07
        cz = f.rz(fx.iz()) - b.fz * 0.07
        val dx = fx.cx() - fx.ix()
        val dy = fx.cy() - fx.iy()
        val dz = fx.cz() - fx.iz()
        bodyR = dx * b.rx + dy * b.ry + dz * b.rz
        bodyU = dx * b.ux + dy * b.uy + dz * b.uz
        halfW = fx.hit.width * 0.71 + 0.05
        halfH = fx.hit.height * 0.5 + 0.05
    }

    override fun renderPass(fx: HitFx, f: FxFrame, pass: FxPass) {
        val s = fx.data as State? ?: return
        val p = fx.progress()
        val opacity = fx.alpha()
        if (opacity <= 0.003f) {
            return
        }
        setUp(fx, f)
        if (pass == FxPass.GLOW) {
            glints(fx, s, p, opacity)
            return
        }
        val custom = material.get() == Material.CUSTOM
        val tint = if (custom) color.getColor(0.5f) else WHITE
        val a = if (custom) opacity * (tint ushr 24) / 255.0f else opacity
        MeshBatch.begin(material.get(), finish.get(), fx.light, RIM, WHITE, true, pass == FxPass.SOLID)
        if (disc.get()) {
            val r = discRadius(p, fx.crit)
            if (r > 0.004 * sc) {
                disc(fx, s, p, r, a, tint)
            }
        }
        balls(fx, s, p)
        if (s.field.balls() > 0) {
            s.field.mesh(REGION * sc / quality.get().cells, cx, cy, cz, f.distanceSqToEye(fx.ix(), fx.iy(), fx.iz()), a, tint, fx.keep)
        }
        MeshBatch.end()
    }

    private fun discRadius(p: Float, crit: Boolean): Double {
        val r = DISC * sc
        if (p < ARRIVE) {
            return 0.0
        }
        if (p < SPREAD) {
            return r * Easing.outBack(Easing.clamp01((p - ARRIVE) / (SPREAD - ARRIVE)), 1.4f)
        }
        if (p < RIPPLE) {
            return r
        }
        val g = if (crit) GATHER_CRIT else GATHER
        return r * (1.0 - Easing.inCubic(Easing.clamp01((p - RIPPLE) / (g - RIPPLE))))
    }

    private fun disc(fx: HitFx, s: State, p: Float, radius: Double, opacity: Float, tint: Int) {
        val g = if (fx.crit) GATHER_CRIT else GATHER
        val spread = Easing.clamp01((p - ARRIVE) / (SPREAD - ARRIVE))
        val gather = Easing.clamp01((p - RIPPLE) / (g - RIPPLE))
        val tau = (p * SECONDS).toDouble()
        val thick = THICK * sc * (1.0 + 1.6 * (1.0 - spread) + 1.4 * gather)
        val thickBack = thick * 0.45
        val crown = 0.05 * sc * Easing.smoothstep(0.3f, 1.0f, spread) * (1.0f - Easing.smoothstep(SPREAD, SPREAD + 0.125f, p))
        val ripple = 0.013 * sc * Easing.smoothstep(ARRIVE + 0.03f, SPREAD, p) * (1.0f - Easing.smoothstep(RIPPLE, g, p))
        val wobble = 0.03 + 0.07 * (1.0f - Easing.smoothstep(SPREAD, RIPPLE, p)) + 0.05 * gather
        for (j in 0 until SEGS) {
            val th = TWO_PI * j / SEGS
            val a5 = 5.0 * th + s.phase1 + 9.0 * tau
            val a3 = 3.0 * th - s.phase2 - 6.0 * tau
            segCos[j] = cos(th)
            segSin[j] = sin(th)
            edge[j] = radius * (1.0 + wobble * sin(a5) + 0.5 * wobble * sin(a3))
            edgeSlope[j] = radius * wobble * (5.0 * cos(a5) - 1.5 * cos(a3))
            val shift = 0.6 * sin(3.0 * th + s.phase1)
            shiftSin[j] = sin(shift)
            shiftCos[j] = cos(shift)
            shiftSlope[j] = 1.8 * cos(3.0 * th + s.phase1)
        }
        for (i in 0..RINGS) {
            val rho = ringRho[i]
            val e = sqrt(max(1.0E-6, 1.0 - rho * rho))
            lens[i] = e
            lensSlope[i] = -rho / e
            val c = rho - 0.8
            val bump = crown * exp(-c * c / 0.016)
            crownH[i] = bump
            crownSlope[i] = bump * (-2.0 * c / 0.016)
            val sq = sqrt(rho)
            env[i] = sq * (1.0 - rho * rho)
            envSlope[i] = if (rho > 1.0E-6) (1.0 - rho * rho) / (2.0 * sq) - 2.0 * rho * sq else 0.0
            val wave = WAVES * rho - WAVE_SPEED * tau
            waveSin[i] = sin(wave)
            waveCos[i] = cos(wave)
        }
        for (side in 0 until 2) {
            val front = side == 0
            val base = MeshBatch.stage(1 + RINGS * SEGS)
            discVertex(fx, base, 0, 0, if (front) thick + crownH[0] else -thickBack, 0.0, 0.0, false, front, opacity, tint)
            for (i in 1..RINGS) {
                for (j in 0 until SEGS) {
                    val h: Double
                    val hr: Double
                    val ht: Double
                    if (front) {
                        val sw = waveSin[i] * shiftCos[j] + waveCos[i] * shiftSin[j]
                        val cw = waveCos[i] * shiftCos[j] - waveSin[i] * shiftSin[j]
                        h = lens[i] * (thick + crownH[i]) + ripple * sw * env[i]
                        hr = lensSlope[i] * (thick + crownH[i]) + lens[i] * crownSlope[i] + ripple * (WAVES * cw * env[i] + sw * envSlope[i])
                        ht = ripple * cw * shiftSlope[j] * env[i]
                    } else {
                        h = -lens[i] * thickBack
                        hr = -lensSlope[i] * thickBack
                        ht = 0.0
                    }
                    discVertex(fx, base + 1 + (i - 1) * SEGS + j, i, j, h, hr, ht, true, front, opacity, tint)
                }
            }
            for (j in 0 until SEGS) {
                val j2 = (j + 1) % SEGS
                MeshBatch.tri(base, base + 1 + j, base + 1 + j2)
                for (i in 1 until RINGS) {
                    val a0 = base + 1 + (i - 1) * SEGS
                    MeshBatch.quad(a0 + j, a0 + j2, a0 + SEGS + j2, a0 + SEGS + j)
                }
            }
        }
    }

    private fun discVertex(fx: HitFx, v: Int, i: Int, j: Int, h: Double, hr: Double, ht: Double, away: Boolean, front: Boolean, opacity: Float, tint: Int) {
        val ox = -b.fx
        val oy = -b.fy
        val oz = -b.fz
        val x: Double
        val y: Double
        val z: Double
        var nx: Double
        var ny: Double
        var nz: Double
        if (!away) {
            x = cx + ox * h
            y = cy + oy * h
            z = cz + oz * h
            val sgn = if (front) 1.0 else -1.0
            nx = ox * sgn
            ny = oy * sgn
            nz = oz * sgn
        } else {
            val rho = ringRho[i]
            val e = edge[j]
            val c = segCos[j]
            val s = segSin[j]
            val rx = b.rx * c + b.ux * s
            val ry = b.ry * c + b.uy * s
            val rz = b.rz * c + b.uz * s
            val tx = -b.rx * s + b.ux * c
            val ty = -b.ry * s + b.uy * c
            val tz = -b.rz * s + b.uz * c
            val rr = e * rho
            x = cx + rx * rr + ox * h
            y = cy + ry * rr + oy * h
            z = cz + rz * rr + oz * h
            var nr = -hr * e
            var nt = hr * edgeSlope[j] - e * ht / rho
            var no = e * e
            if (!front) {
                nr = -nr
                nt = -nt
                no = -no
            }
            nx = rx * nr + tx * nt + ox * no
            ny = ry * nr + ty * nt + oy * no
            nz = rz * nr + tz * nt + oz * no
            val l = sqrt(nx * nx + ny * ny + nz * nz)
            if (l < 1.0E-12) {
                nx = rx
                ny = ry
                nz = rz
            } else {
                nx /= l
                ny /= l
                nz /= l
            }
        }
        val k = opacity * fx.keep.cover(x, y, z)
        MeshBatch.vertex(v, x, y, z, nx, ny, nz, (Math.round(255.0f * Easing.clamp01(k)) shl 24) or (tint and 0xFFFFFF), 0.06f)
    }

    private fun balls(fx: HitFx, s: State, p: Float) {
        val fl = s.field
        fl.begin(1.5 + 0.9 * merge.getFloat() / 100.0)
        val ox = -b.fx
        val oy = -b.fy
        val oz = -b.fz
        val withDisc = disc.get()
        val g = if (fx.crit) GATHER_CRIT else GATHER
        if (p < ARRIVE) {
            val d = 0.5 * sc * (1.0 - (p / ARRIVE).toDouble())
            fl.ball(cx + ox * d, cy + oy * d, cz + oz * d, 0.1 * sc, 1.0, ox, oy, oz, 0.6)
        } else if (withDisc && p < SPREAD) {
            val q = (p - ARRIVE) / (SPREAD - ARRIVE)
            val r = 0.1 * sc * (1.0 - Easing.outQuad(q))
            if (r > 0.015 * sc) {
                fl.ball(cx, cy, cz, r, 1.0, ox, oy, oz, 1.0 + 2.5 * q)
            }
        }
        val big = (if (fx.crit) BIG_DROP else BLOB) * sc
        var blob = 0.0
        var squash = 1.0
        if (!withDisc && p >= ARRIVE) {
            val q2 = Easing.clamp01((p - ARRIVE) / (SPREAD - ARRIVE))
            val flat = q2 * (1.0f - Easing.smoothstep(RIPPLE, g, p))
            blob = BLOB * sc * (0.75 + 0.25 * q2) + (big - BLOB * sc) * Easing.smoothstep(RIPPLE, g, p)
            squash = 1.0 + 1.6 * flat + 0.35 * flat * sin(p * SECONDS * 9.0 * TWO_PI + s.phase1)
        } else if (withDisc && p >= RIPPLE) {
            blob = big * Easing.smoothstep(RIPPLE + 0.3f * (g - RIPPLE), g, p)
        }
        if (fx.crit) {
            spike(fl, p, blob, squash)
        } else if (blob > 0.0) {
            blob *= 1.0 - Easing.smoothstep(g, SNAP, p)
            if (blob > 0.004 * sc) {
                fl.ball(cx, cy, cz, blob, 1.0, ox, oy, oz, squash)
            }
        }
        for (i in 0 until s.droplets) {
            val r2 = droplet(fx, s, i, p)
            if (r2 > 0.004 * sc) {
                fl.ball(at[0], at[1], at[2], r2, 1.0, 0.0, 1.0, 0.0, 1.0)
            }
        }
    }

    private fun spike(fl: Liquid.Field, p: Float, blob: Double, squash: Double) {
        if (p < GATHER_CRIT) {
            if (blob > 0.004 * sc) {
                fl.ball(cx, cy, cz, blob, 1.0, -b.fx, -b.fy, -b.fz, squash)
            }
            return
        }
        val q = Easing.clamp01((p - GATHER_CRIT) / (SPIKE - GATHER_CRIT))
        val gone = Easing.clamp01((p - SPIKE) / 0.05f)
        if (gone >= 1.0f) {
            return
        }
        val e = Easing.inOutCubic(q)
        val k = 1.0 - 0.7 * e
        val r = BIG_DROP * sc * Math.cbrt(k) * (1.0 - gone)
        val shift = 0.2 * sc * e
        val x = cx + b.fx * shift
        val y = cy + b.fy * shift
        val z = cz + b.fz * shift
        fl.ball(x, y, z, r, 1.0, b.fx, b.fy, b.fz, k)
        val tip = 0.05 * sc * e * (1.0 - gone)
        if (tip > 0.004 * sc) {
            val ahead = r / k * 0.9
            fl.ball(x + b.fx * ahead, y + b.fy * ahead, z + b.fz * ahead, tip, 1.0, b.fx, b.fy, b.fz, 0.45)
        }
    }

    private fun droplet(fx: HitFx, s: State, i: Int, p: Float): Double {
        val crit = fx.crit
        val release = if (crit) SPIKE else SNAP
        val from = if (crit) SPIKE else GATHER
        if (p < from) {
            return 0.0
        }
        var r = DROPLET * sc * s.size[i] * (1.0 - Easing.smoothstep(EVAPORATE, 0.98f, p))
        val tf = max(0.0, ((p - release) * SECONDS).toDouble())
        val way = s.way[i] + s.swing[i] * SWING * sin(PI * tf / 0.12)
        val dr = cos(way)
        val du = sin(way)
        val ux = b.rx * dr + b.ux * du
        val uy = b.ry * dr + b.uy * du
        val uz = b.rz * dr + b.uz * du
        var sx = cx
        var sy = cy
        var sz = cz
        val out: Double
        if (crit) {
            val along = 0.2 * sc + 0.18 * sc / 0.3 * 0.9 * s.along[i]
            sx += b.fx * along
            sy += b.fy * along
            sz += b.fz * along
            out = 0.03 * sc
            r *= Easing.smoothstep(SPIKE, SPIKE + 0.04f, p)
        } else if (p < SNAP) {
            val q = (p - GATHER) / (SNAP - GATHER)
            out = BREAK * sc * Easing.outCubic(q)
            r *= Easing.smoothstep(0.0f, 0.5f, q)
        } else {
            out = BREAK * sc
        }
        val travel = (1.0 - exp(-DRAG * tf)) / DRAG * s.speed[i] * sc * (if (crit) 1.25 else 1.0)
        val cone = s.cone[i]
        val lateral = out + (SPEED * sin(cone) + SPILL) * travel
        var depth = SPEED * cos(cone) * travel
        val er = (dr * lateral - bodyR) / halfW
        val eu = (du * lateral - bodyU) / halfH
        val clear = Easing.smoothstep(1.0f, 1.35f, sqrt(er * er + eu * eu).toFloat())
        depth = min(depth, 0.05) + max(0.0, depth - 0.05) * clear
        val fall = (s.lift[i] * tf - 0.5 * GRAVITY * tf * tf) * sc
        at[0] = sx + ux * lateral + b.fx * depth
        at[1] = sy + uy * lateral + b.fy * depth + fall
        at[2] = sz + uz * lateral + b.fz * depth
        return r
    }

    private fun glints(fx: HitFx, s: State, p: Float, opacity: Float) {
        val calm = Core.instance!!.isReduceFlashing
        val col = if (material.get() == Material.CUSTOM) color.getColor(0.5f) else WHITE
        if (p >= ARRIVE && p < ARRIVE + 0.1f) {
            val k = 1.0f - (p - ARRIVE) / 0.1f
            Vfx.sprite(Textures.GLOW, cx, cy, cz, 0.45 * sc, 0.0f, alpha(col, (if (calm) 0.15f else 0.4f) * k * opacity))
            if (!calm) {
                Vfx.sprite(Textures.FLARE, cx, cy, cz, 0.35 * sc, 0.6f, core(col, 0.5f * k * opacity))
            }
        }
        if (p > 0.78f) {
            val k = Easing.smoothstep(0.78f, 0.88f, p) * (1.0f - Easing.smoothstep(0.9f, 1.0f, p))
            for (i in 0 until s.droplets) {
                if (droplet(fx, s, i, p) <= 0.0 && p < 0.98f) {
                    continue
                }
                val tw = 0.6f + 0.4f * sin(p * 60.0 + i * 1.7).toFloat()
                Vfx.sprite(Textures.SPARK, at[0], at[1], at[2], 0.07 * sc, (p * 8.0 + i).toFloat(), core(col, (if (calm) 0.3f else 0.6f) * k * tw * opacity))
            }
        }
    }

    override fun stateForTest(fx: HitFx): String? {
        val s = fx.data as State? ?: return null
        val p = fx.progress()
        sc = scale(fx) * size.getFloat() / 100.0
        val fl = s.field
        val how = when (fl.lastMode) {
            0 -> "meshed"
            1 -> "its last mesh"
            2 -> "spheres"
            else -> "nothing"
        }
        return String.format(
            Locale.ROOT,
            "%s, %s, %s; disc %.3f, %d droplets, %d balls, grid %d points, drawn: %s (%d vertices, %d triangles)",
            material.get().displayName(),
            quality.get().displayName(),
            phase(p, fx.crit),
            if (disc.get()) discRadius(p, fx.crit) else 0.0,
            s.droplets,
            fl.balls(),
            fl.lastPoints,
            how,
            fl.lastVertices,
            fl.lastTriangles,
        )
    }

    enum class Quality(private val label: String, private val details: String, internal val cells: Int) : Displayable {
        LOW("Low", "12 cells across the splash", 12),
        MEDIUM("Medium", "16 cells across the splash", 16),
        HIGH("High", "24 cells across the splash", 24),
        ;

        override fun displayName(): String = label

        override fun description(): String = details
    }

    private class State {
        val field = Liquid.Field(MAX_BALLS).also { it.cover = true }
        var droplets = 0
        val way = DoubleArray(MAX_DROPLETS)
        val cone = DoubleArray(MAX_DROPLETS)
        val speed = DoubleArray(MAX_DROPLETS)
        val size = DoubleArray(MAX_DROPLETS)
        val lift = DoubleArray(MAX_DROPLETS)
        val along = DoubleArray(MAX_DROPLETS)
        val swing = IntArray(MAX_DROPLETS)
        var phase1 = 0.0
        var phase2 = 0.0
    }

    private companion object {
        private const val ARRIVE = 0.06666666f
        private const val SPREAD = 0.19999999f
        private const val RIPPLE = 0.45f
        private const val GATHER = 0.55f
        private const val SNAP = 0.6166667f
        private const val EVAPORATE = 0.82f
        private const val GATHER_CRIT = 0.52f
        private const val SPIKE = 0.66f
        private const val SECONDS = 0.6f
        private const val MAX_DROPLETS = 20
        private const val MAX_BALLS = 24
        private const val POOL = 8
        private const val DISC = 0.3
        private const val THICK = 0.022
        private const val RINGS = 12
        private const val SEGS = 40
        private const val WAVES = PI * 6
        private const val WAVE_SPEED = PI * 14
        private const val REGION = 0.56
        private const val BLOB = 0.14
        private const val DROPLET = 0.066
        private const val BIG_DROP = 0.18
        private const val BREAK = 0.12
        private const val SPEED = 2.6
        private const val SPILL = 3.0
        private const val DRAG = 1.6
        private const val GRAVITY = 7.0
        private const val SWING = 0.3
        private const val RIM = 0.22f
        private const val TINT = 0xFFDCE3EA.toInt()
        private const val WHITE = 0xFFFFFFFF.toInt()

        private fun phase(p: Float, crit: Boolean): String = when {
            p < ARRIVE -> "landing"
            p < SPREAD -> "spreading"
            p < RIPPLE -> "rippling"
            crit -> if (p < GATHER_CRIT) "gathering" else if (p < SPIKE) "spiking" else if (p < EVAPORATE) "flying" else "evaporating"
            else -> if (p < GATHER) "gathering" else if (p < SNAP) "breaking up" else if (p < EVAPORATE) "flying" else "evaporating"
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
