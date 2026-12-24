/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.hit.styles

import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import xyz.zywl.visuals.core.Core
import xyz.zywl.visuals.fx.Basis
import xyz.zywl.visuals.fx.FxFrame
import xyz.zywl.visuals.fx.kit.Glass
import xyz.zywl.visuals.fx.pass.FxPass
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

class MosaicStyle(module: HitEffectModule) : HitStyleBase(
    module,
    HitStyle.MOSAIC,
    SECONDS,
    ColorSetting("mosaic.color", "Glass 1", "The first glass color (Tinted).", ColorSetting.Mode.STATIC, GLASS_1, 0xFF6A8CFF.toInt(), 1.0),
) {
    @JvmField
    val glass2: ColorSetting = setting(
        ColorSetting("mosaic.glass2", "Glass 2", "The second glass color (Tinted).", ColorSetting.Mode.STATIC, GLASS_2, 0xFFFF6A7F.toInt(), 1.0).secondary(),
    )

    @JvmField
    val glass3: ColorSetting = setting(
        ColorSetting("mosaic.glass3", "Glass 3", "The third glass color (Tinted).", ColorSetting.Mode.STATIC, GLASS_3, 0xFFFFE6A0.toInt(), 1.0).secondary(),
    )

    @JvmField
    val lead: ColorSetting =
        setting(ColorSetting("mosaic.lead", "Lead", "The lead between the cells.", ColorSetting.Mode.STATIC, LEAD_COLOR, 0xFF3A3A44.toInt(), 1.0))

    init {
        signature(color, GLASS_1)
        signature(glass2, GLASS_2)
        signature(glass3, GLASS_3)
        signature(lead, LEAD_COLOR)
    }

    @JvmField
    val glassColors: ModeSetting<Glass.GlassColors> = setting(
        ModeSetting(
            "mosaic.glassColors",
            "Glass Colors",
            "Cathedral: ruby, sapphire, emerald and gold. Tinted: the three glass colors. The light takes the glass colors.",
            Glass.GlassColors::class.java,
            Glass.GlassColors.CATHEDRAL,
        ),
    )

    @JvmField
    val pattern: ModeSetting<Pattern> = setting(
        ModeSetting("mosaic.pattern", "Pattern", "The medallion's design.", Pattern::class.java, Pattern.ROSE).style(ModeSetting.Style.CHIPS),
    )

    @JvmField
    val size: SliderSetting =
        look(setting(SliderSetting("mosaic.size", "Size", "How wide the medallion is.", 0.3, 1.2, 0.6, 0.05).unit(" blocks")))

    @JvmField
    val cells: SliderSetting =
        look(setting(SliderSetting("mosaic.cells", "Cells", "About how many glass cells the medallion has.", 12.0, 48.0, 24.0, 1.0)))

    @JvmField
    val flecks: BooleanSetting =
        setting(BooleanSetting("mosaic.flecks", "Light Flecks", "Small flecks of colored light land on the target.", true))

    @JvmField
    val opacity: SliderSetting = setting(
        SliderSetting("mosaic.opacity", "Glass Opacity", "How much of what is behind the glass it hides.", 40.0, 100.0, 75.0, 5.0).unit("%"),
    )

    private var mx = 0.0
    private var my = 0.0
    private var mz = 0.0
    private var radius = 0.0
    private var ground = 0.0
    private lateinit var b: Basis
    private val palette = IntArray(4)
    private val tu = DoubleArray(64)
    private val tv = DoubleArray(64)
    private val pane = Glass.Pane()
    private val shard = Glass.Pane()
    private var shardX = 0.0
    private var shardY = 0.0
    private var shardZ = 0.0
    private var shardGlint = 0.0f
    private var shardBounced = false

    override fun passes(fx: HitFx): Int {
        val base = FxPass.SOLID.bit() or FxPass.TRANSLUCENT.bit()
        return if (fx.lod) base else base or FxPass.GLOW.bit()
    }

    private fun medallionRadius(fx: HitFx): Double = 0.5 * size.getFloat() * scale(fx) * (if (fx.crit) CRIT_SIZE else 1.0f)

    private fun setUp(fx: HitFx, f: FxFrame) {
        b = fx.basis
        radius = medallionRadius(fx)
        mx = f.rx(fx.ix()) - b.fx * 0.08
        my = f.ry(fx.iy()) - b.fy * 0.08
        mz = f.rz(fx.iz()) - b.fz * 0.08
        ground = f.ry(fx.hit.groundY)
        orient(pane, mx, my, mz, b.rx, b.ry, b.rz, b.ux, b.uy, b.uz)
        if (glassColors.get() == Glass.GlassColors.TINTED) {
            Glass.tinted(color.getColor(0.5f), glass2.getColor(0.5f), glass3.getColor(0.5f), palette)
        } else {
            Glass.CATHEDRAL_SET.copyInto(palette, 0, 0, 4)
        }
    }

    private fun orient(p: Glass.Pane, x: Double, y: Double, z: Double, rx: Double, ry: Double, rz: Double, ux: Double, uy: Double, uz: Double) {
        p.ox = x
        p.oy = y
        p.oz = z
        p.rx = rx
        p.ry = ry
        p.rz = rz
        p.ux = ux
        p.uy = uy
        p.uz = uz
        p.nx = ry * uz - rz * uy
        p.ny = rz * ux - rx * uz
        p.nz = rx * uy - ry * ux
        p.scale = radius
        p.offX = 0.0
        p.offY = 0.0
        p.offZ = 0.0
    }

    override fun renderPass(fx: HitFx, f: FxFrame, pass: FxPass) {
        val p = fx.progress()
        val visibility = fx.alpha() * (1.0f - Easing.smoothstep(FADE, 1.0f, p))
        if (visibility <= 0.003f) {
            return
        }
        val m = medallion(pattern.get(), cells.getInt(), fx.crit)
        setUp(fx, f)
        if (pass == FxPass.SOLID) {
            rim(fx, p, visibility)
        } else if (pass == FxPass.TRANSLUCENT) {
            glass(fx, m, p, visibility)
        } else if (pass == FxPass.GLOW) {
            light(fx, f, m, p, visibility)
        }
    }

    private fun place(c: Glass.Cells, i: Int, k: Double): Int {
        val from = c.start[i]
        val n = min(c.count[i], tu.size)
        for (q in 0 until n) {
            tu[q] = c.cu[i] + (c.u[from + q] - c.cu[i]) * k
            tv[q] = c.cv[i] + (c.v[from + q] - c.cv[i]) * k
        }
        return n
    }

    private fun cover(fx: HitFx, c: Glass.Cells, i: Int): Float =
        fx.keep.cover(pane.x(c.cu[i], c.cv[i]), pane.y(c.cu[i], c.cv[i]), pane.z(c.cu[i], c.cv[i]))

    private fun cellColor(c: Glass.Cells, i: Int, light: Float): Int =
        ColorUtil.shade(palette[c.color[i]], light * (0.9f + 0.2f * hash(i, 13).toFloat()))

    private fun glass(fx: HitFx, m: Medallion, p: Float, visibility: Float) {
        val c = m.cells
        val op = opacity.getFloat() / 100.0f
        val light = max(fx.light, 0.6f)
        val glow = glowAmount(p)
        val tr = tracery(p)
        val leadCol = ColorUtil.shade(lead.getColor(0.5f), fx.light)
        RenderState.decal(true)
        try {
            for (i in 0 until c.n) {
                val out = outAt(m, i, fx.seed)
                if (p < out) {
                    continue
                }
                fall(fx, c, i, ((p - out) * SECONDS).toDouble())
                val n = Glass.shard(c, i, 0.0, 1.0, 0.0, 0.0, tu, tv)
                val seen = fx.keep.cover(shardX, shardY, shardZ)
                val a = visibility * op * seen
                val base = cellColor(c, i, light)
                val mid = alpha(ColorUtil.lerp(base, WHITE, 0.2f + 0.6f * shardGlint), a)
                val edge = alpha(ColorUtil.lerp(ColorUtil.shade(base, 0.78f), WHITE, 0.4f * shardGlint), a)
                Glass.glass(shard, tu, tv, n, 0.0, 0.0, mid, edge)
                Glass.lead(shard, tu, tv, n, 0.027, alpha(leadCol, visibility * seen))
            }
            for (i in 0 until c.n) {
                val g = grown(c, i, p)
                if (g <= 0.0f || p >= outAt(m, i, fx.seed)) {
                    continue
                }
                val n = place(c, i, Easing.outBack(g, 1.6f).toDouble())
                val a = visibility * op * Easing.clamp01(g * 2.0f) * cover(fx, c, i)
                val base = cellColor(c, i, light)
                val mid = alpha(ColorUtil.lerp(base, WHITE, 0.18f + 0.22f * glow), a)
                val edge = alpha(ColorUtil.shade(base, 0.78f), a)
                Glass.glass(pane, tu, tv, n, c.cu[i], c.cv[i], mid, edge)
            }
            for (i in 0 until c.n) {
                val g = grown(c, i, p)
                if (g <= 0.0f) {
                    continue
                }
                val n = place(c, i, Easing.outBack(g, 1.6f).toDouble())
                val a = visibility * tr * Easing.clamp01(g * 2.0f) * cover(fx, c, i)
                if (a > 0.003f) {
                    Glass.lead(pane, tu, tv, n, LEAD, alpha(leadCol, a))
                }
            }
            if (fx.crit) {
                val a = visibility * tr * Easing.clamp01((p - ASSEMBLE * 0.6f) / (ASSEMBLE * 0.4f)) * fx.keep.cover(mx, my, mz)
                Glass.ringLead(pane, CRIT_INNER, CRIT_BAND, alpha(leadCol, a))
            }
        } finally {
            RenderState.decal(false)
        }
    }

    private fun fall(fx: HitFx, c: Glass.Cells, i: Int, t: Double) {
        val id = fx.seed + i * 41
        val s = radius / 0.3
        var ou = c.cu[i]
        var ov = c.cv[i]
        val ol = sqrt(ou * ou + ov * ov)
        if (ol > 1.0E-6) {
            ou /= ol
            ov /= ol
        } else {
            ou = 0.0
            ov = 0.0
        }
        val along = FALL_ALONG * (0.75 + 0.5 * hash(id, 1)) * s
        val out = FALL_OUT * (0.5 + hash(id, 2)) * s
        val vx = b.fx * along + (b.rx * ou + b.ux * ov) * out
        val vy = b.fy * along + (b.ry * ou + b.uy * ov) * out + POP * (0.6 + 0.8 * hash(id, 3)) * s
        val vz = b.fz * along + (b.rz * ou + b.uz * ov) * out
        val g = GRAVITY * s
        val x0 = pane.x(c.cu[i], c.cv[i])
        val y0 = pane.y(c.cu[i], c.cv[i])
        val z0 = pane.z(c.cu[i], c.cv[i])
        val floorY = ground + 0.01
        val h0 = max(0.0, y0 - floorY)
        val t1 = (vy + sqrt(vy * vy + 2.0 * g * h0)) / g
        val rate = 8.0 + 8.0 * hash(id, 4)
        val travel: Double
        val y: Double
        val spin: Double
        if (t <= t1) {
            travel = t
            y = y0 + vy * t - 0.5 * g * t * t
            spin = rate * t
            shardBounced = false
        } else {
            val vb = -(vy - g * t1) * BOUNCE
            val t2 = t1 + 2.0 * vb / g
            val tt = min(t, t2) - t1
            travel = t1 + 0.5 * tt + 0.15 * max(0.0, min(t - t2, 0.1))
            y = floorY + (if (t <= t2) vb * tt - 0.5 * g * tt * tt else 0.0)
            spin = rate * (t1 + 0.4 * (t - t1))
            shardBounced = true
        }
        shardX = x0 + vx * travel
        shardY = y
        shardZ = z0 + vz * travel
        var kx = hash(id, 5) - 0.5
        var ky = hash(id, 6) - 0.5
        var kz = hash(id, 7) - 0.5
        val kl = sqrt(kx * kx + ky * ky + kz * kz) + 1.0E-9
        kx /= kl
        ky /= kl
        kz /= kl
        val cs = cos(spin)
        val sn = sin(spin)
        var d = kx * b.rx + ky * b.ry + kz * b.rz
        val rx = b.rx * cs + (ky * b.rz - kz * b.ry) * sn + kx * d * (1.0 - cs)
        val ry = b.ry * cs + (kz * b.rx - kx * b.rz) * sn + ky * d * (1.0 - cs)
        val rz = b.rz * cs + (kx * b.ry - ky * b.rx) * sn + kz * d * (1.0 - cs)
        d = kx * b.ux + ky * b.uy + kz * b.uz
        val ux = b.ux * cs + (ky * b.uz - kz * b.uy) * sn + kx * d * (1.0 - cs)
        val uy = b.uy * cs + (kz * b.ux - kx * b.uz) * sn + ky * d * (1.0 - cs)
        val uz = b.uz * cs + (kx * b.uy - ky * b.ux) * sn + kz * d * (1.0 - cs)
        orient(shard, shardX, shardY, shardZ, rx, ry, rz, ux, uy, uz)
        val hx = -b.fx * 0.5 - b.fx
        val hy = 1.0 - b.fy
        val hz = -b.fz * 0.5 - b.fz
        val hl = sqrt(hx * hx + hy * hy + hz * hz) + 1.0E-9
        val facing = abs((shard.nx * hx + shard.ny * hy + shard.nz * hz) / hl)
        shardGlint = facing.pow(24.0).toFloat()
    }

    private fun rim(fx: HitFx, p: Float, visibility: Float) {
        val rise = Easing.clamp01((p - ASSEMBLE * 0.5f) / (ASSEMBLE * 0.6f))
        val a = visibility * rise * tracery(p)
        if (a <= 0.003f) {
            return
        }
        MeshBatch.begin(Material.CUSTOM, Finish.MATTE, fx.light, 0.06f, WHITE, false, true)
        val grow = 0.92 + 0.08 * Easing.outCubic(rise)
        val ox = -b.fx
        val oy = -b.fy
        val oz = -b.fz
        val rows = RIM_R.size
        val base = MeshBatch.stage((RING_SEGS + 1) * rows)
        for (s in 0..RING_SEGS) {
            val cs = Glass.RING_COS[s]
            val sn = Glass.RING_SIN[s]
            val dx = b.rx * cs + b.ux * sn
            val dy = b.ry * cs + b.uy * sn
            val dz = b.rz * cs + b.uz * sn
            for (r in 0 until rows) {
                val rr = RIM_R[r] * grow * radius
                val lift = RIM_Z[r] * radius
                val lean = RIM_LEAN[r]
                val nx = ox * (1.0 - abs(lean)) + dx * lean
                val ny = oy * (1.0 - abs(lean)) + dy * lean
                val nz = oz * (1.0 - abs(lean)) + dz * lean
                val l = sqrt(nx * nx + ny * ny + nz * nz)
                val x = mx + dx * rr + ox * lift
                val y = my + dy * rr + oy * lift
                val z = mz + dz * rr + oz * lift
                MeshBatch.vertex(base + s * rows + r, x, y, z, nx / l, ny / l, nz / l, alpha(STONE, a * fx.keep.cover(x, y, z)), 0.0f)
            }
        }
        for (s in 0 until RING_SEGS) {
            for (r in 0 until rows - 1) {
                val a0 = base + s * rows + r
                val b0 = base + (s + 1) * rows + r
                MeshBatch.quad(a0, b0, b0 + 1, a0 + 1)
            }
        }
        MeshBatch.end()
    }

    private fun light(fx: HitFx, f: FxFrame, m: Medallion, p: Float, visibility: Float) {
        val c = m.cells
        val calm = Core.instance!!.isReduceFlashing
        val warm = ColorUtil.lerp(palette[GOLD], WHITE, 0.45f)
        if (p < ASSEMBLE * 1.5f) {
            val k = Easing.smoothstep(0.0f, ASSEMBLE * 0.25f, p) * (1.0f - Easing.smoothstep(ASSEMBLE * 0.4f, ASSEMBLE * 1.5f, p))
            Vfx.sprite(Textures.GLOW, mx, my, mz, radius * 3.2, 0.0f, alpha(warm, (if (calm) 0.18f else 0.5f) * k * visibility))
        }
        val glow = glowAmount(p)
        if (glow > 0.003f) {
            for (i in 0 until c.n) {
                val g = grown(c, i, p)
                if (g <= 0.0f || p >= outAt(m, i, fx.seed)) {
                    continue
                }
                val n = place(c, i, Easing.outBack(g, 1.6f).toDouble())
                val col = palette[c.color[i]]
                Glass.glass(pane, tu, tv, n, c.cu[i], c.cv[i], alpha(col, 0.3f * glow * visibility), alpha(col, 0.06f * glow * visibility))
            }
            val back = radius * 0.05
            Vfx.sprite(Textures.GLOW, mx + b.fx * back, my + b.fy * back, mz + b.fz * back, radius * 2.4, 0.0f, alpha(warm, 0.22f * glow * visibility))
        }
        for (i in 0 until c.n) {
            val out = outAt(m, i, fx.seed)
            if (p < out) {
                continue
            }
            fall(fx, c, i, ((p - out) * SECONDS).toDouble())
            if (shardGlint < 0.05f) {
                continue
            }
            val k = shardGlint * (if (calm) 0.35f else 0.75f) * visibility
            Vfx.sprite(Textures.SPARK, shardX, shardY, shardZ, radius * 0.3, (p * 6.0 + i).toFloat(), core(ColorUtil.lerp(palette[c.color[i]], WHITE, 0.6f), k))
        }
        if (flecks.get()) {
            drawFlecks(fx, f, c, p, visibility)
        }
        if (fx.crit) {
            beam(fx, p, visibility, warm)
        }
    }

    private fun drawFlecks(fx: HitFx, f: FxFrame, c: Glass.Cells, p: Float, visibility: Float) {
        val n = if (fx.crit) 12 else FLECKS
        val dx = fx.cx() - fx.ix()
        val dy = fx.cy() - fx.iy()
        val dz = fx.cz() - fx.iz()
        val bodyR = dx * b.rx + dy * b.ry + dz * b.rz
        val bodyU = dx * b.ux + dy * b.uy + dz * b.uz
        val hw = fx.hit.width * 0.45
        val hh = fx.hit.height * 0.42
        val ix = f.rx(fx.ix()) - b.fx * 0.03
        val iy = f.ry(fx.iy()) - b.fy * 0.03
        val iz = f.rz(fx.iz()) - b.fz * 0.03
        val dot = 0.05 * radius / 0.3
        val fade = 1.0f - Easing.smoothstep(0.78f, 0.96f, p)
        for (k in 0 until n) {
            val id = fx.seed + k * 59
            val start = 0.13f + 0.14f * hash(id, 1).toFloat()
            if (p < start) {
                continue
            }
            val q = Easing.clamp01((p - start) / 0.07f)
            val e = Easing.outCubic(q)
            val cell = 1 + (hash(id, 2) * (c.n - 1)).toInt()
            val sx = pane.x(c.cu[cell], c.cv[cell])
            val sy = pane.y(c.cu[cell], c.cv[cell])
            val sz = pane.z(c.cu[cell], c.cv[cell])
            val lr = bodyR + (hash(id, 3) * 2.0 - 1.0) * hw
            val lu = bodyU + (hash(id, 4) * 2.0 - 1.0) * hh
            val tx = ix + b.rx * lr + b.ux * lu
            val ty = iy + b.ry * lr + b.uy * lu
            val tz = iz + b.rz * lr + b.uz * lu
            val x = sx + (tx - sx) * e
            val y = sy + (ty - sy) * e
            val z = sz + (tz - sz) * e
            val a = visibility * (0.4f + 0.6f * q) * fade * (0.75f + 0.25f * sin(p * 40.0 + k).toFloat())
            val col = palette[c.color[cell]]
            Vfx.sprite(Textures.GLOW, x, y, z, dot * 2.6, 0.0f, alpha(col, 0.55f * a))
            Vfx.sprite(Textures.SPARK, x, y, z, dot, 0.0f, core(col, 0.45f * a))
        }
    }

    private fun beam(fx: HitFx, p: Float, visibility: Float, warm: Int) {
        val k = Easing.smoothstep(ASSEMBLE, GLOWING, p) * (1.0f - Easing.smoothstep(GLOWING + 0.1f, 0.61f, p)) * visibility
        if (k <= 0.003f) {
            return
        }
        val s = radius / 0.3
        val len = fx.hit.width + 1.6 * s
        Glass.shaft(Vfx.camera(), mx, my, mz, mx + b.fx * len, my + b.fy * len, mz + b.fz * len, radius * 1.1, radius * 2.0, alpha(warm, 0.5f * k))
        val back = fx.hit.width * 0.5 + 0.43
        Vfx.sprite(Textures.GLOW, mx + b.fx * back, my + b.fy * back, mz + b.fz * back, radius * 3.0, 0.0f, alpha(warm, 0.45f * k))
    }

    override fun stateForTest(fx: HitFx): String? {
        val p = fx.progress()
        val m = medallion(pattern.get(), cells.getInt(), fx.crit)
        val c = m.cells
        val r = medallionRadius(fx)
        var inPlace = 0
        var falling = 0
        var bounced = 0
        for (i in 0 until c.n) {
            if (grown(c, i, p) <= 0.0f) {
                continue
            }
            if (p < outAt(m, i, fx.seed)) {
                inPlace++
            } else {
                falling++
            }
        }
        if (falling > 0 && this::b.isInitialized) {
            for (i in 0 until c.n) {
                val out = outAt(m, i, fx.seed)
                if (p >= out) {
                    fall(fx, c, i, ((p - out) * SECONDS).toDouble())
                    if (shardBounced) {
                        bounced++
                    }
                }
            }
        }
        return String.format(
            Locale.ROOT,
            "%s, %d cells (ring of %d), radius %.2f; %d in the lead, %d falling (%d bounced), tracery %.2f, glow %.2f",
            pattern.get().displayName(),
            c.n,
            m.petals,
            r,
            inPlace,
            falling,
            bounced,
            tracery(p),
            glowAmount(p),
        )
    }

    enum class Pattern(private val label: String, private val details: String) : Displayable {
        ROSE("Rose", "Petals round a golden heart"),
        QUATREFOIL("Quatrefoil", "Four round lobes"),
        STAR("Star", "A many-pointed star"),
        ;

        override fun displayName(): String = label

        override fun description(): String = details
    }

    private class Medallion(val cells: Glass.Cells, val order: FloatArray, val petals: Int)

    private companion object {
        private const val RUBY = 0
        private const val SAPPHIRE = 1
        private const val EMERALD = 2
        private const val GOLD = 3
        private const val ASSEMBLE = 0.13333334f
        private const val GLOWING = 0.33333334f
        private const val FIRST_OUT = 0.33333334f
        private const val LAST_OUT = 0.56f
        private const val FADE = 0.8f
        private const val SECONDS = 0.75f
        private const val STONE = 0xFF8E877D.toInt()
        private const val FLECKS = 8
        private const val RING_SEGS = 48
        private const val LEAD = 0.045
        private const val FALL_ALONG = 1.1
        private const val FALL_OUT = 0.55
        private const val POP = 0.8
        private const val GRAVITY = 30.0
        private const val BOUNCE = 0.3
        private const val CRIT_SIZE = 1.35f
        private const val OUTER = 0.875
        private const val CRIT_INNER = 0.655
        private const val CRIT_BAND = 0.705
        private const val MIN_PETALS = 4
        private const val MAX_PETALS = 16
        private const val GLASS_1 = 0xFF2B5CD9.toInt()
        private const val GLASS_2 = 0xFFC0263F.toInt()
        private const val GLASS_3 = 0xFFF2C14E.toInt()
        private const val LEAD_COLOR = 0xFF1A1A1E.toInt()
        private const val WHITE = 0xFFFFFFFF.toInt()
        private val RIM_R = doubleArrayOf(OUTER, 0.905, 0.97, 1.0)
        private val RIM_Z = doubleArrayOf(0.0, 0.03, 0.03, 0.0)
        private val RIM_LEAN = doubleArrayOf(-0.7, 0.0, 0.0, 0.7)
        private val MEDALLIONS = arrayOfNulls<Medallion>(Pattern.entries.size * (MAX_PETALS + 1) * 2)

        private fun petals(p: Pattern, wanted: Int): Int {
            val a = (wanted - 1) / 3.0
            val n = if (p == Pattern.QUATREFOIL) (a / 4.0).roundToInt() * 4 else a.roundToInt()
            return n.coerceIn(MIN_PETALS, MAX_PETALS)
        }

        private fun medallion(p: Pattern, wanted: Int, crit: Boolean): Medallion {
            val a = petals(p, wanted)
            val key = (p.ordinal * (MAX_PETALS + 1) + a) * 2 + (if (crit) 1 else 0)
            return MEDALLIONS[key] ?: build(p, a, crit).also { MEDALLIONS[key] = it }
        }

        private fun build(p: Pattern, a: Int, crit: Boolean): Medallion {
            val b = Glass.Builder()
            val outer = if (crit) CRIT_INNER else OUTER
            val w = 360.0 / a
            var start = -w / 2.0
            val edge: DoubleArray
            val inner: IntArray
            val middle: IntArray
            val heart: Int
            if (p == Pattern.QUATREFOIL) {
                edge = Glass.pointed(0.3, 0.26, 90.0, -45.0, 0.5)
                start = -45.0
                val per = a / 4
                inner = IntArray(per * 2) { if (it < per) SAPPHIRE else RUBY }
                middle = intArrayOf(GOLD, EMERALD)
                heart = GOLD
            } else if (p == Pattern.STAR) {
                edge = Glass.pointed(0.2, 0.42, w, start, 1.0)
                inner = intArrayOf(GOLD)
                middle = intArrayOf(SAPPHIRE, RUBY)
                heart = RUBY
            } else {
                edge = Glass.pointed(0.36, 0.14, w, start, 1.4)
                inner = intArrayOf(RUBY, SAPPHIRE)
                middle = intArrayOf(EMERALD, GOLD)
                heart = GOLD
            }
            val segs = 2 * max(2, 24 / a)
            Glass.disc(b, 0.0, 0.0, 0.1, heart, false)
            Glass.ring(b, a, start, Glass.arc(0.1), edge, inner, false, segs)
            Glass.ring(b, a * 2, start, edge, Glass.arc(outer), middle, false, segs / 2)
            if (crit) {
                Glass.ring(b, a * 2, start + w / 4.0, Glass.arc(CRIT_BAND), Glass.arc(OUTER), intArrayOf(SAPPHIRE, RUBY, SAPPHIRE, GOLD), false, 2)
            }
            val c = b.build(false)
            val key = DoubleArray(c.n) { i ->
                val ring = when {
                    i == 0 -> 0
                    i <= a -> 1
                    i <= 3 * a -> 2
                    else -> 3
                }
                val clock = (PI / 2 - atan2(c.cv[i], c.cu[i])) / (PI * 2)
                (-ring * 10).toDouble() + (clock - floor(clock))
            }
            val order = FloatArray(c.n)
            (0 until c.n).sortedBy { key[it] }.forEachIndexed { rank, i ->
                order[i] = if (c.n > 1) rank.toFloat() / (c.n - 1).toFloat() else 0.0f
            }
            return Medallion(c, order, a)
        }

        private fun grown(c: Glass.Cells, i: Int, p: Float): Float {
            val at = ASSEMBLE * 0.7f * min(1.0, c.rad[i] / OUTER).toFloat()
            return Easing.clamp01((p - at) / (ASSEMBLE * 0.3f))
        }

        private fun outAt(m: Medallion, i: Int, seed: Int): Float =
            FIRST_OUT + (LAST_OUT - FIRST_OUT) * m.order[i] + 0.012f * hash(seed + i * 41, 9).toFloat()

        private fun glowAmount(p: Float): Float =
            Easing.smoothstep(ASSEMBLE * 0.4f, ASSEMBLE, p) * (1.0f - 0.6f * Easing.smoothstep(FIRST_OUT, LAST_OUT, p))

        private fun tracery(p: Float): Float = 1.0f - Easing.smoothstep(GLOWING + 0.1f, FADE, p)

        private fun hash(a: Int, b: Int): Double {
            var h = (a * 668265261) xor ((b + 374761393) * -1640531535)
            h = h xor (h ushr 15)
            h *= -2048144789
            h = h xor (h ushr 13)
            return (h ushr 8).toDouble() / 1.6777216E7
        }
    }
}
