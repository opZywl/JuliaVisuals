/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.targetaura.effects

import java.util.Locale
import xyz.zywl.visuals.fx.kit.Paper
import xyz.zywl.visuals.fx.pass.FxPass
import xyz.zywl.visuals.module.targetaura.AuraEffect
import xyz.zywl.visuals.module.targetaura.EffectContext
import xyz.zywl.visuals.module.targetaura.EffectType
import xyz.zywl.visuals.module.targetaura.TargetAuraModule
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.render.RenderState
import xyz.zywl.visuals.render.material.Finish
import xyz.zywl.visuals.render.material.Material
import xyz.zywl.visuals.render.material.MeshBatch
import xyz.zywl.visuals.setting.BooleanSetting
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.Displayable
import xyz.zywl.visuals.setting.ModeSetting
import xyz.zywl.visuals.setting.SliderSetting

class PaperCranesEffect(module: TargetAuraModule) : AuraEffect(
    module, EffectType.PAPER_CRANES, "papercranes",
    ColorSetting("papercranes.color", "Paper", "The cranes' paper (the first crane's in the pastel set).", ColorSetting.Mode.STATIC, -19294, -6241025, 1.0),
    true,
) {
    private val pose = Paper.Pose()
    private val cx = DoubleArray(MAX_CRANES)
    private val cy = DoubleArray(MAX_CRANES)
    private val cz = DoubleArray(MAX_CRANES)
    private val fx = DoubleArray(MAX_CRANES)
    private val fy = DoubleArray(MAX_CRANES)
    private val fz = DoubleArray(MAX_CRANES)
    private val ux = DoubleArray(MAX_CRANES)
    private val uy = DoubleArray(MAX_CRANES)
    private val uz = DoubleArray(MAX_CRANES)
    private val rx = DoubleArray(MAX_CRANES)
    private val ry = DoubleArray(MAX_CRANES)
    private val rz = DoubleArray(MAX_CRANES)
    private val scale = DoubleArray(MAX_CRANES)
    private val fold = DoubleArray(MAX_CRANES)
    private val flap = DoubleArray(MAX_CRANES)
    private val alphaOf = FloatArray(MAX_CRANES)
    private val colorOf = IntArray(MAX_CRANES)
    private val path = DoubleArray(3)
    private val pathA = DoubleArray(3)
    private val pathB = DoubleArray(3)
    private var count = 0
    private val hsb = FloatArray(3)

    @JvmField val paperColors: ModeSetting<PaperColors> = setting(
        ModeSetting("papercranes.paperColors", "Paper Colors", "Each crane a different pastel, all the Paper color, or the Paper color's hue turning across the flock.", PaperColors::class.java, PaperColors.PASTEL),
    )
    @JvmField val cranes: SliderSetting = look(
        setting(SliderSetting("papercranes.cranes", "Cranes", "How many cranes fly round the target.", 3.0, 9.0, 6.0, 1.0)),
    )
    @JvmField val flight: ModeSetting<Flight> = setting(
        ModeSetting("papercranes.flight", "Flight", "How the cranes fly: round the target, each its own way, or rising and dipping round it.", Flight::class.java, Flight.ORBIT).style(ModeSetting.Style.CHIPS),
    )
    @JvmField val flapSpeed: SliderSetting = look(
        setting(SliderSetting("papercranes.flapSpeed", "Flap Speed", "How fast the wings beat.", 50.0, 200.0, 100.0, 5.0).unit("%")),
    )
    @JvmField val perch: BooleanSetting = setting(
        BooleanSetting("papercranes.perch", "Perch", "Now and then a crane lands on the target's shoulder for a moment.", true),
    )
    @JvmField val paperTexture: BooleanSetting = setting(
        BooleanSetting("papercranes.paperTexture", "Paper Texture", "The fine fibers of the paper.", true),
    )

    override fun render(c: EffectContext, pass: FxPass?) {
        if (pass != FxPass.SOLID) return
        val alpha = intensity(c)
        if (alpha <= 0.003f) return
        layout(c)
        MeshBatch.begin(Material.CUSTOM, Finish.MATTE, c.light, 0.08f, -1, false, true)
        for (k in 0 until count) {
            crane(k, alpha)
        }
        MeshBatch.end()
        if (paperTexture.get()) {
            RenderState.decal(true)
            try {
                for (k in 0 until count) {
                    fibersOn(c, k, alpha)
                }
            } finally {
                RenderState.decal(false)
            }
        }
    }

    private fun layout(c: EffectContext) {
        val s = size(c).toDouble()
        val t = c.time
        val spd = speed().toDouble()
        val n = cranes.getInt()
        count = n
        val out = c.outro
        val perchEvery = 6.5
        val perchLong = 3.0
        val perchIndex = Math.floor((t - 2.0) / perchEvery).toLong()
        val perchAt = t - 2.0 - perchIndex.toDouble() * perchEvery
        val percher = if (perch.get() && t > 2.0 && perchAt < perchLong) (perchIndex % n.toLong()).toInt() else -1
        val base = color(c, 0.5f)
        for (k in 0 until n) {
            pathAt(c, k, n, t * spd, s, path)
            pathAt(c, k, n, t * spd - 0.05, s, pathA)
            pathAt(c, k, n, t * spd + 0.05, s, pathB)
            var px = path[0]
            var py = path[1]
            var pz = path[2]
            var hx = pathB[0] - pathA[0]
            var hy = pathB[1] - pathA[1]
            var hz = pathB[2] - pathA[2]
            val kx = pathB[0] - 2.0 * px + pathA[0]
            val kz = pathB[2] - 2.0 * pz + pathA[2]
            val sc = 0.13 * s
            var hl = Math.sqrt(hx * hx + hz * hz) + 1.0E-9
            val side = (kx * -hz + kz * hx) / hl
            var bank = clamp(-side / Math.max(1.0E-4, hl * hl) * 1.6, -0.6, 0.6)
            if (k == percher) {
                val yaw = Math.toRadians(c.bodyYaw.toDouble())
                val perchSide = if ((perchIndex and 1L) == 0L) 1.0 else -1.0
                val sx = c.x - Math.cos(yaw) * 0.3 * perchSide
                val sy = c.y + 1.42 + sc * 0.28
                val sz = c.z - Math.sin(yaw) * 0.3 * perchSide
                val w = (Easing.smoothstep(0.0f, 0.7f, perchAt.toFloat()) *
                    (1.0f - Easing.smoothstep(2.2f, 3.0f, perchAt.toFloat()))).toDouble()
                px += (sx - px) * w
                py += (sy - py) * w + Math.sin(w * Math.PI) * 0.25
                pz += (sz - pz) * w
                val fxs = -Math.sin(yaw)
                val fzs = Math.cos(yaw)
                hx += (fxs - hx) * w
                hy *= 1.0 - w
                hz += (fzs - hz) * w
                bank *= 1.0 - w
            }
            hl = Math.sqrt(hx * hx + hy * hy + hz * hz)
            if (hl < 1.0E-9) {
                hx = 1.0
                hy = 0.0
                hz = 0.0
                hl = 1.0
            }
            hz /= hl
            var r0x = -hz
            hx /= hl
            var r0z = hx
            val rl = Math.sqrt(r0x * r0x + r0z * r0z) + 1.0E-9
            r0z /= rl
            hy /= hl
            val u0x = -r0z * hy
            r0x /= rl
            val u0y = r0z * hx - r0x * hz
            val u0z = r0x * hy
            val cb = Math.cos(bank)
            val sb = Math.sin(bank)
            val rrx = r0x * cb + u0x * sb
            val rry = u0y * sb
            val rrz = r0z * cb + u0z * sb
            val uux = u0x * cb - r0x * sb
            val uuy = u0y * cb
            val uuz = u0z * cb - r0z * sb
            val introFold = Easing.inOutCubic(Easing.clamp01((t - 0.06 * k.toDouble()) / 0.3)).toDouble()
            val unfold = Easing.smoothstep(0.0f, 0.45f, out).toDouble()
            val f = introFold * (1.0 - unfold)
            if (out > 0.0f) {
                val fall = (out * out).toDouble() * 1.1
                py -= fall
                px += rrx * Math.sin(out.toDouble() * 9.0 + k.toDouble()) * 0.12 * out.toDouble()
                pz += rrz * Math.sin(out.toDouble() * 9.0 + k.toDouble()) * 0.12 * out.toDouble()
            }
            cx[k] = px
            cy[k] = py
            cz[k] = pz
            val flatTurn = (1.0 - f) * (if (out > 0.0f) out.toDouble() * 4.0 + k.toDouble() else 0.0)
            val ct = Math.cos(flatTurn)
            val st = Math.sin(flatTurn)
            fx[k] = hx * ct + rrx * st
            fy[k] = hy * ct + rry * st
            fz[k] = hz * ct + rrz * st
            rx[k] = rrx * ct - hx * st
            ry[k] = rry * ct - hy * st
            rz[k] = rrz * ct - hz * st
            ux[k] = uux
            uy[k] = uuy
            uz[k] = uuz
            scale[k] = sc
            fold[k] = f
            val period = 1.2 / Math.max(0.25, flapSpeed.getFloat().toDouble() / 100.0 * spd)
            val cyc = (t + k.toDouble() * 0.37) % period / period
            var beat = if (cyc < 0.4) {
                Math.sin(cyc / 0.4 * Math.PI * 2.0 * 2.0) * 0.85
            } else {
                0.18 + 0.05 * Math.sin(t * 2.0 + k.toDouble())
            }
            if (k == percher) {
                val w = (Easing.smoothstep(0.5f, 0.8f, perchAt.toFloat()) *
                    (1.0f - Easing.smoothstep(2.1f, 2.4f, perchAt.toFloat()))).toDouble()
                beat += (0.95 - beat) * w
            }
            flap[k] = beat
            alphaOf[k] = (c.keep.solid(px, py, pz).toDouble() * (1.0 - Easing.smoothstep(0.7f, 1.0f, out).toDouble())).toFloat()
            colorOf[k] = paperColor(base, k, n)
        }
    }

    fun stateForTest(c: EffectContext): String {
        layout(c)
        val sb = StringBuilder(count.toString() + " cranes, folded")
        for (k in 0 until count) {
            sb.append(String.format(Locale.ROOT, " %.2f", fold[k]))
        }
        val dx = cx[0] - c.x
        val dz = cz[0] - c.z
        sb.append(String.format(Locale.ROOT, "; crane 1 %.2f up, %.2f out", cy[0] - c.y, Math.sqrt(dx * dx + dz * dz)))
        return sb.toString()
    }

    private fun pathAt(c: EffectContext, k: Int, n: Int, t: Double, s: Double, out: DoubleArray) {
        val radius = 0.9 * (0.8 + 0.2 * s)
        val phase = Math.PI * 2 * k.toDouble() / n.toDouble()
        val hk = hash(k, 41).toDouble()
        val hk2 = hash(k, 43).toDouble()
        when (flight.get()) {
            Flight.SWARM -> {
                val a = t * (0.55 + 0.35 * hk) + phase * 1.7
                val b = t * (0.37 + 0.25 * hk2) + phase
                val r = radius * (0.8 + 0.25 * Math.sin(b * 1.3 + k.toDouble()))
                out[0] = c.x + Math.cos(a) * r
                out[1] = c.y + 1.15 + 0.5 * Math.sin(b) * (0.8 + 0.4 * hk)
                out[2] = c.z + Math.sin(a) * r
            }
            Flight.FIGURE_EIGHT -> {
                val a = t * 0.8 + phase
                val r = radius * (1.0 + 0.06 * Math.sin(a * 3.0 + k.toDouble()))
                out[0] = c.x + Math.cos(a) * r
                out[1] = c.y + 1.2 + 0.42 * Math.sin(2.0 * a)
                out[2] = c.z + Math.sin(a) * r
            }
            Flight.ORBIT -> {
                val a = t * (0.7 + 0.18 * hk) + phase
                val r = radius * (1.0 + 0.08 * Math.sin(a * 2.0 + k.toDouble() * 1.3))
                out[0] = c.x + Math.cos(a) * r
                out[1] = c.y + 0.65 + 1.15 * ((k.toDouble() + 0.5) / n.toDouble()) + 0.08 * Math.sin(a * 3.0 + k.toDouble())
                out[2] = c.z + Math.sin(a) * r
            }
        }
    }

    private fun paperColor(base: Int, k: Int, n: Int): Int = when (paperColors.get()) {
        PaperColors.ONE -> base
        PaperColors.GRADIENT -> {
            val t = if (n <= 1) 0.0f else k.toFloat() / (n - 1).toFloat()
            Paper.hueTurn(base, (t - 0.5f) * 0.33f, hsb)
        }
        PaperColors.PASTEL -> if (k == 0) base else PASTELS[(k - 1) % PASTELS.size]
    }

    private fun pose(k: Int): Paper.Pose {
        pose.x = cx[k]
        pose.y = cy[k]
        pose.z = cz[k]
        pose.fx = fx[k]
        pose.fy = fy[k]
        pose.fz = fz[k]
        pose.ux = ux[k]
        pose.uy = uy[k]
        pose.uz = uz[k]
        pose.rx = rx[k]
        pose.ry = ry[k]
        pose.rz = rz[k]
        pose.scale = scale[k]
        pose.fold = fold[k]
        pose.flap = flap[k]
        return pose
    }

    private fun crane(k: Int, alpha: Float) {
        val a = alpha * alphaOf[k]
        if (a <= 0.003f || scale[k] <= 1.0E-4) return
        Paper.facets(Paper.CRANE, pose(k), (Math.round(255.0f * Easing.clamp01(a)) shl 24) or (colorOf[k] and 0xFFFFFF))
    }

    private fun fibersOn(c: EffectContext, k: Int, alpha: Float) {
        val a = alpha * alphaOf[k] * 0.55f
        if (a <= 0.01f || scale[k] <= 1.0E-4) return
        Paper.fibers(
            Paper.CRANE, pose(k),
            (Math.round(255.0f * a) shl 24) or (ColorUtil.shade(colorOf[k], 0.55f * c.light) and 0xFFFFFF),
        )
    }

    enum class PaperColors(private val label: String, private val help: String) : Displayable {
        PASTEL("Pastel set", "Each crane a different pastel"),
        ONE("One color", "Every crane the Paper color"),
        GRADIENT("Gradient across the flock", "The Paper color, its hue turning crane by crane");

        override fun displayName(): String = label
        override fun description(): String = help
    }

    enum class Flight(private val label: String, private val help: String) : Displayable {
        ORBIT("Orbit", "Round the target at different heights"),
        SWARM("Swarm", "Each on a wandering path of its own"),
        FIGURE_EIGHT("Figure-eight", "Round the target, rising and dipping twice a lap");

        override fun displayName(): String = label
        override fun description(): String = help
    }

    private companion object {
        val PASTELS = intArrayOf(-4855081, -3682582, -9535, -1904437, -801541, -6241025, -3672, -14619)
        const val MAX_CRANES = 9

        fun clamp(v: Double, lo: Double, hi: Double): Double = if (v < lo) lo else if (v > hi) hi else v
    }
}
