/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.targetaura.effects

import java.util.Locale
import java.util.function.BooleanSupplier
import xyz.zywl.visuals.fx.kit.Liquid
import xyz.zywl.visuals.fx.pass.FxPass
import xyz.zywl.visuals.module.targetaura.AuraEffect
import xyz.zywl.visuals.module.targetaura.EffectContext
import xyz.zywl.visuals.module.targetaura.EffectType
import xyz.zywl.visuals.module.targetaura.TargetAuraModule
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.render.Vfx
import xyz.zywl.visuals.render.material.Finish
import xyz.zywl.visuals.render.material.Material
import xyz.zywl.visuals.render.material.MeshBatch
import xyz.zywl.visuals.setting.BooleanSetting
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.Displayable
import xyz.zywl.visuals.setting.ModeSetting
import xyz.zywl.visuals.setting.SliderSetting

class LiquidChromeEffect(module: TargetAuraModule) : AuraEffect(
    module, EffectType.LIQUID_CHROME, "liquidchrome",
    ColorSetting("liquidchrome.color", "Tint", "The metal's color with the Custom material.",
        ColorSetting.Mode.STATIC, -2300950, -6310712, 1.0),
    true,
) {
    @JvmField val material: ModeSetting<Material>
    @JvmField val finish: ModeSetting<Finish>
    @JvmField val drops: SliderSetting
    @JvmField val merge: SliderSetting
    @JvmField val wobble: SliderSetting
    @JvmField val ringMoments: BooleanSetting
    @JvmField val quality: ModeSetting<Quality>
    private val liquid = Liquid.Field(MAX_BALLS)
    private var ringY = 0.0
    private var ringRadius = 0.0
    private var ringRho = 0.0
    private var ringWeight = 0.0
    private var ripple = 0.0
    private var rippleCos = 0.0
    private var rippleSin = 0.0
    private var reachRatio = 0.0
    private val orbitAt = DoubleArray(3)
    private val orbitDir = DoubleArray(3)

    init {
        material = materialSetting("liquidchrome", Material.CHROME, "What the drops are made of. Custom takes the Tint, with a finish.")
        finish = finishSetting("liquidchrome", Finish.METALLIC, material)
        color.visibleWhen<ColorSetting>(BooleanSupplier { material.get() == Material.CUSTOM })
        drops = look(setting(SliderSetting("liquidchrome.drops", "Drops", "How many drops float round the target.", 2.0, MAX_DROPS.toDouble(), 4.0, 1.0)))
        merge = look(setting(SliderSetting("liquidchrome.merge", "Merge Strength", "How far apart two drops start to flow into one.", 0.0, 100.0, 60.0, 5.0).unit("%")))
        wobble = look(setting(SliderSetting("liquidchrome.wobble", "Wobble", "How much the drops' surfaces wobble.", 0.0, 100.0, 40.0, 5.0).unit("%")))
        ringMoments = setting(BooleanSetting("liquidchrome.rings", "Ring Moments", "Every few seconds the drops gather into a rippling chrome ring round the waist, then break apart.", true))
        quality = setting(ModeSetting("liquidchrome.quality", "Quality", "How fine the drops' surface is: Low, Medium or High (a little more work each frame).", Quality::class.java, Quality.MEDIUM))
    }

    override fun render(c: EffectContext, pass: FxPass?) {
        val glass = material.get().translucent(finish.get())
        if ((pass == FxPass.SOLID && !glass) || (pass == FxPass.TRANSLUCENT && glass)) {
            val alpha = intensity(c)
            if (alpha <= 0.003f) return
            balls(c)
            if (liquid.balls() == 0 && ringWeight <= 0.0) return
            val m = material.get()
            MeshBatch.begin(m, finish.get(), c.light, RIM, -1, true, !glass)
            val s = Math.max(0.75, size(c).toDouble())
            val h = SPAN * s / quality.get().cells.toDouble()
            val half = Math.ceil(HALF * s / h).toInt()
            val below = Math.ceil(-BOTTOM / h).toInt()
            val above = Math.ceil(TOP * s / h).toInt()
            liquid.bounds(c.x - half * h, c.y - below * h, c.z - half * h, c.x + half * h, c.y + above * h, c.z + half * h)
            val cam = c.cam ?: Vfx.camera()
            liquid.mesh(h, c.x, c.y, c.z, cam.distanceSq(c.x, c.y + 1.0, c.z),
                alpha, if (m == Material.CUSTOM) color(c, 0.5f) else -1, c.keep)
            MeshBatch.end()
        }
    }

    private fun balls(c: EffectContext) {
        val s = size(c).toDouble()
        val t = c.time
        val spd = speed().toDouble()
        val n = drops.getInt()
        reachRatio = 1.5 + 0.9 * merge.getFloat().toDouble() / 100.0
        liquid.begin(reachRatio)
        val cy = c.y + 1.0
        val orbit = 0.66 * (0.7 + 0.3 * s)
        val wob = wobble.getFloat().toDouble() / 100.0
        val out = c.outro
        val phase = t % RING_EVERY
        var gather = 0.0
        var ringIn = 0.0
        if (ringMoments.get() && t > 3.0) {
            gather = (Easing.smoothstep(4.0f, 4.6f, phase.toFloat()) *
                (1.0f - Easing.smoothstep(5.3f, 6.0f, phase.toFloat()))).toDouble()
            ringIn = (Easing.smoothstep(4.35f, 4.7f, phase.toFloat()) *
                (1.0f - Easing.smoothstep(5.15f, 5.6f, phase.toFloat()))).toDouble()
        }
        ringY = c.y + 0.95
        ringRadius = 0.58 * (0.8 + 0.2 * s)
        ringRho = 0.085 * s
        ringWeight = ringIn * (1.0 - Easing.smoothstep(0.0f, 0.35f, out).toDouble())
        val rippleAt = t * 6.0 * spd
        rippleCos = Math.cos(rippleAt)
        rippleSin = Math.sin(rippleAt)
        ripple = 0.03 * s * (0.5 + wob)
        val grown = 0.3f + 0.7f * Easing.smoothstep(0.1f, 0.4f, t.toFloat())
        val rush = Easing.inQuad(Easing.clamp01(t / 0.4))
        val splash = Easing.smoothstep(0.0f, 0.35f, out)
        if (ringWeight > 0.0) {
            liquid.ring(c.x, ringY, c.z, ringRadius, ringRho, ringWeight, ripple, rippleCos, rippleSin)
        }
        for (i in 0 until n) {
            orbit(i, n, t, orbit, spd)
            var x = c.x + orbitAt[0]
            var y = cy + orbitAt[1]
            var z = c.z + orbitAt[2]
            if (gather > 0.0) {
                val ra = Math.PI * 2 * i.toDouble() / n.toDouble() + t * 0.8 * spd
                x += (c.x + Math.cos(ra) * ringRadius - x) * gather
                y += (ringY - y) * gather
                z += (c.z + Math.sin(ra) * ringRadius - z) * gather
            }
            val r = 0.15 * s * (0.92 + 0.16 * hash(i, 7).toDouble()) *
                grown.toDouble() * (1.0 - 0.45 * ringIn) * (1.0 - splash.toDouble())
            val squash = 1.0 - wob * (0.14 + 0.1 * Math.sin(t * 5.3 * spd + i.toDouble() * 1.7))
            if (r > 0.001) {
                add(x, y, z, r, 1.0, orbitDir[0], orbitDir[1], orbitDir[2], squash)
            }
            if (t < 0.45) {
                for (q in 0 until INTRO_DROPLETS) {
                    val a = Math.PI * 2 * hash(i * 7 + q, 11).toDouble()
                    val e = (hash(i * 7 + q, 13).toDouble() - 0.5) * 1.6
                    val far = 0.9 * s * (1.0 - rush.toDouble())
                    add(x + Math.cos(a) * Math.cos(e) * far, y + Math.sin(e) * far,
                        z + Math.sin(a) * Math.cos(e) * far, 0.07 * s, 1.0, 0.0, 1.0, 0.0, 1.0)
                }
            }
            if (!(out > 0.0f)) continue
            for (q in 0 until OUTRO_DROPLETS) {
                val a = Math.PI * 2 * (q.toDouble() + hash(i * 5 + q, 17).toDouble() * 0.6) / 5.0
                val up = 0.25 + 0.5 * hash(i * 5 + q, 19).toDouble()
                val fly = 0.35 * s * out.toDouble()
                val dr = 0.08 * s * (0.8 + 0.4 * hash(i * 5 + q, 23).toDouble()) *
                    (1.0 - Easing.smoothstep(0.45f, 1.0f, out).toDouble()) * splash.toDouble()
                if (!(dr > 0.001)) continue
                add(x + Math.cos(a) * fly, y + up * fly - 1.1 * out.toDouble() * out.toDouble(),
                    z + Math.sin(a) * fly, dr, 1.0, 0.0, 1.0, 0.0, 1.0)
            }
        }
    }

    private fun orbit(i: Int, n: Int, t: Double, rr: Double, spd: Double) {
        val pairs = (n + 1) / 2
        val p = i shr 1
        val m = i and 1
        val tilt = Math.toRadians((28.0f + 18.0f * hash(p, 3)).toDouble())
        val dirA = Math.PI * 2 * p.toDouble() / pairs.toDouble() + 0.4
        val ux = Math.cos(dirA)
        val uz = Math.sin(dirA)
        val vx = -uz * Math.cos(tilt)
        val vy = Math.sin(tilt)
        val vz = ux * Math.cos(tilt)
        val w = (1.0 + 0.15 * p.toDouble()) * spd * (if (m == 0) 1.0 else -0.92)
        val th = w * t + m.toDouble() * Math.PI + p.toDouble() * 1.1
        val ct = Math.cos(th)
        val st = Math.sin(th)
        val r = rr * (if (m == 0) 1.035 else 0.965)
        orbitAt[0] = (ux * ct + vx * st) * r
        orbitAt[1] = vy * st * r + 0.05 * Math.sin(t * 1.3 * spd + i.toDouble())
        orbitAt[2] = (uz * ct + vz * st) * r
        orbitDir[0] = -ux * st + vx * ct
        orbitDir[1] = vy * ct
        orbitDir[2] = -uz * st + vz * ct
    }

    fun meetForTest(n: Int, apart: Double): Double {
        val rr = 0.66
        val near = 0.15 * apart
        val p = DoubleArray(3 * n)
        var before = Double.MAX_VALUE
        var t = 1.5
        while (t < 15.0) {
            for (i in 0 until n) {
                orbit(i, n, t, rr, 1.0)
                p[3 * i] = orbitAt[0]
                p[3 * i + 1] = orbitAt[1]
                p[3 * i + 2] = orbitAt[2]
            }
            var d = Double.MAX_VALUE
            for (i in 0 until n) {
                for (j in i + 1 until n) {
                    val dx = p[3 * i] - p[3 * j]
                    val dy = p[3 * i + 1] - p[3 * j + 1]
                    val dz = p[3 * i + 2] - p[3 * j + 2]
                    d = Math.min(d, Math.sqrt(dx * dx + dy * dy + dz * dz))
                }
            }
            if (d <= near && before > near && t > 1.5) return t
            before = d
            t += 0.01
        }
        return -1.0
    }

    private fun add(x: Double, y: Double, z: Double, r: Double, weight: Double, sx: Double, sy: Double, sz: Double, squash: Double) {
        liquid.ball(x, y, z, r, weight, sx, sy, sz, squash)
    }

    fun stateForTest(): String {
        val how = when (liquid.lastMode) {
            0 -> "meshed"
            1 -> "its last mesh"
            2 -> "spheres"
            else -> "nothing"
        }
        return String.format(
            Locale.ROOT, "%s; %d balls, ring %.2f, grid %d points, drawn: %s (%d vertices, %d triangles)",
            Liquid.stateForTest(), liquid.balls(), ringWeight, liquid.lastPoints, how, liquid.lastVertices, liquid.lastTriangles,
        )
    }

    enum class Quality(private val label: String, private val detail: String, @JvmField val cells: Int) : Displayable {
        LOW("Low", "16 cells across", 16),
        MEDIUM("Medium", "24 cells across", 24),
        HIGH("High", "32 cells across", 32);

        override fun displayName(): String = label
        override fun description(): String = detail
    }

    private companion object {
        const val MAX_DROPS = 6
        const val INTRO_DROPLETS = 4
        const val OUTRO_DROPLETS = 5
        const val MAX_BALLS = 36
        const val SPAN = 1.72
        const val HALF = 1.05
        const val BOTTOM = -0.65
        const val TOP = 2.25
        const val RIM = 0.24f
        const val RING_EVERY = 6.0
    }
}
