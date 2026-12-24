/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.landing.styles

import java.util.Locale
import java.util.function.BooleanSupplier
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import xyz.zywl.visuals.fx.FxFrame
import xyz.zywl.visuals.fx.Ground
import xyz.zywl.visuals.fx.kit.Liquid
import xyz.zywl.visuals.fx.pass.FxPass
import xyz.zywl.visuals.module.landing.LandingFx
import xyz.zywl.visuals.module.landing.LandingImpactModule
import xyz.zywl.visuals.module.landing.LandingStyle
import xyz.zywl.visuals.module.landing.LandingStyleBase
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

class ChromeSplashStyle(module: LandingImpactModule) : LandingStyleBase(
    module,
    LandingStyle.CHROME_SPLASH,
    END,
    2.0f,
    ColorSetting("chromesplash.color", "Tint", "The metal's color with the Custom material.", ColorSetting.Mode.STATIC, TINT, 0xFF9FB4C8.toInt(), 1.0),
) {
    @JvmField
    val material: ModeSetting<Material> = materialSetting("chromesplash", Material.CHROME, "What the liquid is made of. Custom takes the Tint, with a finish.")

    @JvmField
    val finish: ModeSetting<Finish> = finishSetting("chromesplash", Finish.METALLIC, material)

    init {
        color.visibleWhen<ColorSetting>(BooleanSupplier { material.get() == Material.CUSTOM })
        signature(color, TINT)
    }

    @JvmField
    val crownHeight: SliderSetting =
        look(setting(SliderSetting("chromesplash.crownHeight", "Crown Height", "How tall the crown rises.", 50.0, 150.0, 100.0, 5.0).unit("%")))

    @JvmField
    val droplets: SliderSetting =
        look(setting(SliderSetting("chromesplash.droplets", "Droplets", "How many droplet-tipped spikes the rim breaks into.", 4.0, 16.0, 10.0, 1.0)))

    @JvmField
    val puddles: BooleanSetting =
        setting(BooleanSetting("chromesplash.puddles", "Puddles", "The droplets fall back into mirror puddles that ripple and shrink away.", true))

    @JvmField
    val merge: SliderSetting =
        setting(SliderSetting("chromesplash.merge", "Merge Strength", "How far apart two drops start to flow into one.", 0.0, 100.0, 60.0, 5.0).unit("%"))

    @JvmField
    val quality: ModeSetting<Quality> = setting(
        ModeSetting(
            "chromesplash.quality",
            "Quality",
            "How fine the liquid's surface is: Low, Medium or High (a little more work each frame).",
            Quality::class.java,
            Quality.MEDIUM,
        ),
    )

    private val ringX = DoubleArray(MAX_SEGS)
    private val ringZ = DoubleArray(MAX_SEGS)
    private val ringBase = DoubleArray(MAX_SEGS)

    override fun passes(fx: LandingFx): Int {
        val body = if (material.get().translucent(finish.get())) FxPass.TRANSLUCENT.bit() else FxPass.SOLID.bit()
        return if (fx.lod) body else body or FxPass.GLOW.bit()
    }

    override fun start(fx: LandingFx) {
        val s = State()
        s.jump = fx.land.jump
        s.scale = fx.size.toDouble()
        val root = sqrt(s.scale)
        s.crown = CROWN_H * crownHeight.getFloat() / 100.0 * root * min(1.25f, 0.8f + 0.25f * fx.land.fallScale)
        val n = if (s.jump) 3 else Math.round(droplets.getInt() * min(1.3f, 0.85f + 0.2f * fx.land.fallScale))
        s.n = max(3, min(MAX_DROPLETS, n))
        s.turn = fx.rand(1) * TWO_PI
        val r = CROWN_R * s.scale * (if (s.jump) 0.6 else 1.0)
        for (i in 0 until s.n) {
            s.angle[i] = s.turn + TWO_PI * i / s.n
            s.breakAt[i] = if (s.jump) 0.05f + 0.05f * fx.rand(10 + i) else RISE + (BREAK - RISE) * (0.15f + 0.85f * fx.rand(10 + i))
            s.vOut[i] = (if (s.jump) 0.6 else 0.9 + 0.6 * fx.rand(30 + i)) * root
            s.vUp[i] = (if (s.jump) 1.3 else 1.1 + 0.6 * fx.rand(50 + i)) * root
            s.size[i] = DROP * root * (0.8 + 0.4 * fx.rand(70 + i))
            s.phase[i] = fx.rand(90 + i) * TWO_PI
            val tipR = r + FLARE * s.crown
            val tipH = if (s.jump) 0.05 else s.crown * 1.1
            val ca = cos(s.angle[i])
            val sa = sin(s.angle[i])
            s.tipX[i] = fx.x() + ca * tipR
            s.tipZ[i] = fx.z() + sa * tipR
            s.tipY[i] = fx.y() + tipH
            val tFall = flightTime(s.vUp[i], tipH)
            val lx = s.tipX[i] + ca * s.vOut[i] * tFall
            val lz = s.tipZ[i] + sa * s.vOut[i] * tFall
            val gy = Ground.y(fx.ground, lx, lz)
            s.landX[i] = lx
            s.landZ[i] = lz
            s.landY[i] = if (Ground.lastValid()) gy else Double.NaN
            s.landAt[i] = s.breakAt[i] + tFall.toFloat()
        }
        fx.data = s
    }

    override fun renderPass(fx: LandingFx, f: FxFrame, pass: FxPass) {
        val s = fx.data as State? ?: return
        val t = fx.styleTime()
        val opacity = fx.alpha()
        if (opacity <= 0.003f || s.jump && t >= JUMP_END) {
            return
        }
        if (pass == FxPass.GLOW) {
            glints(fx, f, s, t, opacity)
            return
        }
        val tint = if (material.get() == Material.CUSTOM) color.getColor(0.5f) or OPAQUE else WHITE
        MeshBatch.begin(material.get(), finish.get(), fx.light, RIM, WHITE, false, pass == FxPass.SOLID)
        try {
            if (!s.jump) {
                crown(fx, f, s, t, tint, opacity)
            }
            liquid(fx, f, s, t, tint, opacity)
        } finally {
            MeshBatch.end()
        }
    }

    private fun crown(fx: LandingFx, f: FxFrame, s: State, t: Float, tint: Int, opacity: Float) {
        val up = crownUp(t)
        if (up <= 0.01) {
            return
        }
        val per = if (fx.lod) 3 else quality.get().perSpike
        val segs = min(MAX_SEGS, s.n * per)
        val r = CROWN_R * s.scale * (1.0 + 0.25 * Easing.clamp01((t - RISE) / (MERGED - RISE)))
        val h = s.crown * up
        for (k in 0 until segs) {
            val th = s.turn + TWO_PI * k / segs
            ringX[k] = cos(th)
            ringZ[k] = sin(th)
            val gy = Ground.y(fx.ground, fx.x() + ringX[k] * r, fx.z() + ringZ[k] * r)
            ringBase[k] = if (Ground.lastValid()) gy else fx.y()
        }
        val vc = (Math.round(255.0f * Easing.clamp01(opacity * ((tint ushr 24) / 255.0f))) shl 24) or (tint and 0xFFFFFF)
        val base = MeshBatch.stage(segs * ROWS * 2)
        for (k in 0 until segs) {
            val c = 0.5 + 0.5 * cos(s.n * (TWO_PI * k / segs))
            val spike = c * c * c * c * c * c * c * c
            val top = h * (0.6 + 0.55 * spike)
            for (j in 0 until ROWS) {
                val v = j / (ROWS - 1.0)
                val rr = r + FLARE * s.crown * up * v * v
                val slope = 0.7 * s.crown * up * v / max(0.001, top)
                val nl = sqrt(1.0 + slope * slope)
                val nx = ringX[k] / nl
                val ny = -slope / nl
                val nz = ringZ[k] / nl
                val wall = WALL * sqrt(s.scale) * (1.0 - 0.6 * v)
                val wx = fx.x() + ringX[k] * rr
                val wz = fx.z() + ringZ[k] * rr
                val wy = ringBase[k] + top * v
                val o = base + (k * ROWS + j) * 2
                MeshBatch.vertex(o, f.rx(wx), f.ry(wy), f.rz(wz), nx, ny, nz, vc, 0.0f)
                MeshBatch.vertex(o + 1, f.rx(wx - ringX[k] * wall), f.ry(wy), f.rz(wz - ringZ[k] * wall), -nx, -ny, -nz, vc, 0.0f)
            }
        }
        for (k in 0 until segs) {
            val next = (k + 1) % segs
            for (j in 0 until ROWS - 1) {
                val a = base + (k * ROWS + j) * 2
                val b = base + (next * ROWS + j) * 2
                MeshBatch.quad(a, b, b + 2, a + 2)
                MeshBatch.quad(a + 1, a + 3, b + 3, b + 1)
            }
            val lip = base + (k * ROWS + ROWS - 1) * 2
            val nextLip = base + (next * ROWS + ROWS - 1) * 2
            MeshBatch.quad(lip, lip + 1, nextLip + 1, nextLip)
        }
    }

    private fun liquid(fx: LandingFx, f: FxFrame, s: State, t: Float, tint: Int, opacity: Float) {
        val fl = s.drops
        val pl = s.pool
        fl.plain = fx.lod
        pl.plain = fx.lod
        val reach = 1.5 + 0.9 * merge.getFloat() / 100.0
        fl.begin(reach)
        pl.begin(reach)
        val up = crownUp(t)
        val remain = shrink(t)
        val pud = puddles.get()
        val r = CROWN_R * s.scale
        for (i in 0 until s.n) {
            val ca = cos(s.angle[i])
            val sa = sin(s.angle[i])
            if (t < s.breakAt[i]) {
                if (s.jump || up <= 0.05) {
                    continue
                }
                val tipR = r + FLARE * s.crown * up
                val tipH = s.crown * up * 1.15
                val x = fx.x() + ca * tipR
                val z = fx.z() + sa * tipR
                val gy = Ground.y(fx.ground, x, z)
                val grow = Easing.clamp01((t - 0.120000005f) / 0.120000005f)
                fl.ball(f.rx(x), f.ry(gy + tipH + s.size[i] * 0.6), f.rz(z), s.size[i] * grow, 1.0, 0.0, 1.0, 0.0, 0.8)
            } else if (t < s.landAt[i]) {
                val dt = (t - s.breakAt[i]).toDouble()
                val x = s.tipX[i] + ca * s.vOut[i] * dt
                val z = s.tipZ[i] + sa * s.vOut[i] * dt
                val y = s.tipY[i] + s.vUp[i] * dt - 0.5 * GRAVITY * dt * dt
                val vy = s.vUp[i] - GRAVITY * dt
                fl.ball(f.rx(x), f.ry(y), f.rz(z), s.size[i], 1.0, ca * s.vOut[i], vy, sa * s.vOut[i], 0.8)
            } else if (pud && !s.landY[i].isNaN()) {
                val since = (t - s.landAt[i]).toDouble()
                val spread = Easing.outCubic(Easing.clamp01((since / 0.12).toFloat()))
                val ripple = 1.0 + 0.08 * sin(since * 22.0 + s.phase[i]) * exp(-since * 3.0)
                val pr = PUDDLE * sqrt(s.scale) * (if (s.jump) 0.6 else 1.0) * (0.5 + 0.5 * spread) * ripple * remain
                if (pr > 0.01) {
                    pl.ball(f.rx(s.landX[i]), f.ry(s.landY[i] + pr * 0.08), f.rz(s.landZ[i]), pr, 1.0, 0.0, 1.0, 0.0, 4.0)
                }
            }
        }
        if (!s.jump) {
            val poolK = Easing.smoothstep(RISE, MERGED, t) * remain
            if (poolK > 0.02) {
                val pr = POOL * s.scale * (0.6 + 0.4 * poolK) * poolK
                val gy = Ground.y(fx.ground, fx.x(), fx.z())
                if (Ground.lastValid()) {
                    pl.ball(f.rx(fx.x()), f.ry(gy + pr * 0.06), f.rz(fx.z()), pr, 1.0, 0.0, 1.0, 0.0, 5.0)
                }
            }
        }
        val ringK = if (s.jump) 1.0 - Easing.smoothstep(0.3f, JUMP_END, t) else Easing.smoothstep(MERGED - 0.1f, MERGED + 0.1f, t) * remain
        if (ringK > 0.02) {
            val rr = if (s.jump) {
                (0.15 + 0.5 * Easing.outCubic(Easing.clamp01(t / 0.5f))) * s.scale
            } else {
                POOL * s.scale * (0.9 + 0.5 * Easing.clamp01((t - MERGED) / (END - MERGED)))
            }
            val gy = Ground.y(fx.ground, fx.x(), fx.z())
            pl.ring(f.rx(fx.x()), f.ry(gy + 0.01), f.rz(fx.z()), rr, 0.035 * sqrt(s.scale), ringK, 0.012, cos(t * 9.0), sin(t * 9.0))
        }
        val q = quality.get().cell
        val root = sqrt(s.scale)
        val distSq = f.distanceSqToEye(fx.x(), fx.y(), fx.z())
        if (fl.balls() > 0) {
            fl.mesh(DROP * root * q, f.rx(fx.x()), f.ry(fx.y()), f.rz(fx.z()), distSq, opacity, tint, null)
        }
        if (pl.balls() > 0 || ringK > 0.02) {
            pl.mesh(POOL_CELL * root * q, f.rx(fx.x()), f.ry(fx.y()), f.rz(fx.z()), distSq, opacity, tint, null)
        }
    }

    private fun glints(fx: LandingFx, f: FxFrame, s: State, t: Float, opacity: Float) {
        if (s.jump) {
            return
        }
        val peak = Easing.smoothstep(0.14f, RISE, t) * (1.0f - Easing.smoothstep(BREAK, 0.5f, t))
        if (peak <= 0.01f) {
            return
        }
        RenderState.additive()
        val up = crownUp(t)
        val r = CROWN_R * s.scale + FLARE * s.crown * up
        for (i in 0 until s.n) {
            if (t >= s.breakAt[i] + 0.06f) {
                continue
            }
            val x = fx.x() + cos(s.angle[i]) * r
            val z = fx.z() + sin(s.angle[i]) * r
            val y = Ground.y(fx.ground, x, z) + s.crown * up * 1.15 + s.size[i]
            val tw = 0.6f + 0.4f * sin(t * 40.0 + s.phase[i]).toFloat()
            Vfx.sprite(Textures.SPARKLE, f.rx(x), f.ry(y), f.rz(z), 0.22 * sqrt(s.scale), s.phase[i].toFloat(), ColorUtil.mulAlpha(WHITE, opacity * peak * tw * 0.8f))
        }
    }

    override fun stateForTest(fx: LandingFx): String? {
        val s = fx.data as State? ?: return null
        val t = fx.styleTime()
        var flying = 0
        var landed = 0
        var lost = 0
        for (i in 0 until s.n) {
            if (t >= s.breakAt[i] && t < s.landAt[i]) {
                flying++
            } else if (t >= s.landAt[i]) {
                if (s.landY[i].isNaN()) lost++ else landed++
            }
        }
        val phase = if (s.jump) {
            if (t < JUMP_END) "a ripple ring and a few droplets" else "gone"
        } else {
            when {
                t < RISE -> "the crown rising"
                t < BREAK -> "the droplets breaking off"
                t < MERGED -> "falling, merging"
                t < END -> "the puddles shrinking"
                else -> "gone"
            }
        }
        return String.format(
            Locale.ROOT,
            "%s; crown %.2f of %.2f, %d droplets (%d flying, %d puddles, %d over no ground), drops %s (%d triangles), pool %s (%d triangles), %s, %s, quality %s; fall %.1f (x%.2f)%s; %s, light %.2f",
            phase,
            s.crown * crownUp(t),
            s.crown,
            s.n,
            flying,
            landed,
            lost,
            mode(s.drops),
            s.drops.lastTriangles,
            mode(s.pool),
            s.pool.lastTriangles,
            material.get().displayName(),
            finish.get().displayName(),
            quality.get().displayName(),
            fx.land.fallHeight,
            fx.land.fallScale,
            if (s.jump) ", a jump" else "",
            if (fx.lod) "far" else "near",
            fx.light,
        )
    }

    enum class Quality(private val label: String, private val details: String, internal val cell: Double, internal val perSpike: Int) : Displayable {
        LOW("Low", "Coarse drops, the least work", 0.9, 4),
        MEDIUM("Medium", "Round drops", 0.65, 6),
        HIGH("High", "The smoothest surface", 0.5, 8),
        ;

        override fun displayName(): String = label

        override fun description(): String = details
    }

    private class State {
        val drops = Liquid.Field(18)
        val pool = Liquid.Field(MAX_BALLS)
        var jump = false
        var n = 0
        var scale = 0.0
        var crown = 0.0
        var turn = 0.0
        val angle = DoubleArray(MAX_DROPLETS)
        val vOut = DoubleArray(MAX_DROPLETS)
        val vUp = DoubleArray(MAX_DROPLETS)
        val breakAt = FloatArray(MAX_DROPLETS)
        val landAt = FloatArray(MAX_DROPLETS)
        val landX = DoubleArray(MAX_DROPLETS)
        val landY = DoubleArray(MAX_DROPLETS)
        val landZ = DoubleArray(MAX_DROPLETS)
        val tipX = DoubleArray(MAX_DROPLETS)
        val tipY = DoubleArray(MAX_DROPLETS)
        val tipZ = DoubleArray(MAX_DROPLETS)
        val phase = DoubleArray(MAX_DROPLETS)
        val size = DoubleArray(MAX_DROPLETS)
    }

    private companion object {
        private const val RISE = 0.2f
        private const val BREAK = 0.4f
        private const val MERGED = 0.8f
        private const val END = 1.3f
        private const val JUMP_END = 0.8f
        private const val MAX_DROPLETS = 16
        private const val MAX_BALLS = 36
        private const val ROWS = 6
        private const val MAX_SEGS = 128
        private const val CROWN_R = 0.4
        private const val CROWN_H = 0.5
        private const val FLARE = 0.35
        private const val WALL = 0.03
        private const val DROP = 0.065
        private const val PUDDLE = 0.13
        private const val POOL = 0.5
        private const val POOL_CELL = 0.17
        private const val GRAVITY = 12.0
        private const val RIM = 0.22f
        private const val TINT = 0xFFDCE3EA.toInt()
        private const val WHITE = 0xFFFFFFFF.toInt()
        private const val OPAQUE = 0xFF000000.toInt()

        private fun flightTime(vUp: Double, h: Double): Double = (vUp + sqrt(vUp * vUp + 2.0 * GRAVITY * max(0.0, h))) / GRAVITY

        private fun crownUp(t: Float): Double {
            if (t < RISE) {
                return Easing.outBack(Easing.clamp01(t / RISE), 1.4f).toDouble()
            }
            return 1.0 - Easing.inOutCubic(Easing.clamp01((t - RISE - 0.05f) / 0.55f))
        }

        private fun shrink(t: Float): Double = 1.0 - Easing.inCubic(Easing.clamp01((t - MERGED) / (END - MERGED)))

        private fun mode(fl: Liquid.Field): String = when (fl.lastMode) {
            0 -> "meshed"
            1 -> "reused"
            2 -> "spheres"
            else -> "none"
        }
    }
}
