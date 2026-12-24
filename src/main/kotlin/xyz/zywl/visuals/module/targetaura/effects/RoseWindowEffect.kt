/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.targetaura.effects

import java.util.Locale
import xyz.zywl.visuals.fx.kit.Glass
import xyz.zywl.visuals.fx.pass.FxPass
import xyz.zywl.visuals.module.targetaura.AuraEffect
import xyz.zywl.visuals.module.targetaura.EffectContext
import xyz.zywl.visuals.module.targetaura.EffectType
import xyz.zywl.visuals.module.targetaura.TargetAuraModule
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

class RoseWindowEffect(module: TargetAuraModule) : AuraEffect(
    module, EffectType.ROSE_WINDOW, "rosewindow",
    ColorSetting("rosewindow.color", "Glass 1", "The first glass color (Tinted).", ColorSetting.Mode.STATIC, -13935399, -9794305, 1.0),
    true,
) {
    private var ox = 0.0
    private var oy = 0.0
    private var oz = 0.0
    private var rx = 0.0
    private var rz = 0.0
    private var nx = 0.0
    private var nz = 0.0
    private var radius = 0.0
    private var turn = 0.0
    private val palette = IntArray(4)
    private val tu = DoubleArray(64)
    private val tv = DoubleArray(64)
    private var tcu = 0.0
    private var tcv = 0.0
    private var dz = 0.0
    private var dy = 0.0
    private var cellAlpha = 0.0f
    private val sx = DoubleArray(SHAFTS)
    private val sy = DoubleArray(SHAFTS)
    private val sz = DoubleArray(SHAFTS)
    private val scol = IntArray(SHAFTS)
    private val pane = Glass.Pane()

    @JvmField val glass2: ColorSetting = setting(
        ColorSetting("rosewindow.glass2", "Glass 2", "The second glass color (Tinted).", ColorSetting.Mode.STATIC, -4184513, -38273, 1.0).secondary(),
    )
    @JvmField val glass3: ColorSetting = setting(
        ColorSetting("rosewindow.glass3", "Glass 3", "The third glass color (Tinted).", ColorSetting.Mode.STATIC, -868018, -6496, 1.0).secondary(),
    )
    @JvmField val leadColor: ColorSetting = setting(
        ColorSetting("rosewindow.lead", "Lead", "The lead between the panes.", ColorSetting.Mode.STATIC, -15066594, -12961212, 1.0),
    )

    init {
        signature(glass2, -4184513)
        signature(glass3, -868018)
        signature(leadColor, -15066594)
    }

    @JvmField val glassColors: ModeSetting<Glass.GlassColors> = setting(
        ModeSetting(
            "rosewindow.glassColors", "Glass Colors",
            "Cathedral: ruby, sapphire, emerald and gold. Tinted: the three glass colors. The light takes the glass colors.",
            Glass.GlassColors::class.java, Glass.GlassColors.CATHEDRAL,
        ),
    )
    @JvmField val pattern: ModeSetting<Pattern> = setting(
        ModeSetting("rosewindow.pattern", "Pattern", "The window's design.", Pattern::class.java, Pattern.ROSE).style(ModeSetting.Style.CHIPS),
    )
    @JvmField val position: ModeSetting<Position> = setting(
        ModeSetting("rosewindow.position", "Position", "Behind the head and shoulders, or behind the whole body.", Position::class.java, Position.HEAD),
    )
    @JvmField val shafts: SliderSetting = look(
        setting(SliderSetting("rosewindow.shafts", "Light Shafts", "How strong the colored light through the glass is.", 0.0, 100.0, 60.0, 5.0).unit("%")),
    )
    @JvmField val groundLight: BooleanSetting = setting(BooleanSetting("rosewindow.groundLight", "Ground Light", "Tinted patches of light on the ground.", true))
    @JvmField val opacity: SliderSetting = setting(
        SliderSetting("rosewindow.opacity", "Glass Opacity", "How much of what is behind the glass it hides.", 40.0, 100.0, 85.0, 5.0).unit("%"),
    )
    @JvmField val motes: BooleanSetting = setting(BooleanSetting("rosewindow.motes", "Motes", "Dust drifting in the light.", true))

    override fun render(c: EffectContext, pass: FxPass?) {
        val alpha = intensity(c)
        if (alpha <= 0.003f) return
        when (pass) {
            FxPass.SOLID -> {
                layout(c)
                frame(c, alpha)
            }
            FxPass.TRANSLUCENT -> {
                layout(c)
                glass(c, alpha)
            }
            FxPass.GLOW -> {
                layout(c)
                light(c, alpha)
            }
            else -> Unit
        }
    }

    private fun layout(c: EffectContext) {
        val s = size(c).toDouble()
        val cam = c.cam ?: Vfx.camera()
        var tx = cam.posX - c.x
        var tz = cam.posZ - c.z
        var tl = Math.sqrt(tx * tx + tz * tz)
        if (tl < 1.0E-6) {
            tx = 0.0
            tz = 1.0
            tl = 1.0
        }
        nx = tx / tl
        nz = tz / tl
        rx = nz
        rz = -nx
        var cy: Double
        if (position.get() == Position.BODY) {
            radius = 0.85 * s
            cy = Math.max(c.y + 0.94, c.groundY + radius + 0.05)
        } else {
            radius = 0.58 * s
            cy = c.y + c.headTop.toDouble() - 0.15
            if (c.nameBottom.toDouble() > c.headTop.toDouble() + 0.01) {
                cy = Math.min(cy, c.y + c.nameBottom.toDouble() - 0.03 - radius)
            }
        }
        ox = c.x - nx * BEHIND
        oy = cy
        oz = c.z - nz * BEHIND
        turn = c.time * speed().toDouble() * Math.toRadians(4.0)
        if (glassColors.get() == Glass.GlassColors.TINTED) {
            Glass.tinted(color(c, 0.5f), glass2.getColor(0.5f), glass3.getColor(0.5f), palette)
        } else {
            System.arraycopy(CATHEDRAL, 0, palette, 0, 4)
        }
    }

    fun stateForTest(c: EffectContext): String {
        layout(c)
        val dx = ox - c.x
        val dz2 = oz - c.z
        return String.format(
            Locale.ROOT, "%s, %d cells, center %.2f up and %.2f behind, radius %.2f (top %.2f; name tag from %.2f)",
            pattern.get().displayName(), cells(pattern.get()).n, oy - c.y, Math.sqrt(dx * dx + dz2 * dz2), radius,
            oy - c.y + radius, c.nameBottom,
        )
    }

    private fun wx(u: Double): Double = ox + rx * u * radius + nx * dz
    private fun wy(v: Double): Double = oy + v * radius + dy
    private fun wz(u: Double): Double = oz + rz * u * radius + nz * dz

    private fun place(c: EffectContext, p: Glass.Cells, i: Int): Boolean {
        val t = c.time
        val appear = 0.04 + 0.32 * Math.min(1.0, p.rad[i] / FRAME_IN) + 0.04 * hash(i, 3).toDouble()
        val grow = Easing.clamp01(((t - appear) / 0.12).toFloat())
        if (grow <= 0.0f) return false
        val sc = Easing.outBack(grow, 1.6f).toDouble()
        val a = Easing.clamp01(grow * 2.0f)
        val out = c.outro
        val f = if (out <= 0.0f) 0.0 else Easing.clamp01((out - 0.2f * hash(i, 5)) / 0.8f).toDouble()
        val spin = (hash(i, 7).toDouble() - 0.5) * 3.0 * f
        val drift = 0.3 * f
        dy = -1.5 * f * f
        dz = 0.12 * f * hash(i, 11).toDouble()
        cellAlpha = a * (1.0f - Easing.smoothstep(0.5f, 1.0f, f.toFloat()))
        if (cellAlpha <= 0.003f) return false
        val ct = if (p.turns[i]) Math.cos(turn) else 1.0
        val st = if (p.turns[i]) Math.sin(turn) else 0.0
        val cu = p.cu[i] * ct - p.cv[i] * st
        val cv = p.cu[i] * st + p.cv[i] * ct
        val len = Math.sqrt(cu * cu + cv * cv)
        val ou = if (len > 1.0E-6) cu / len else 0.0
        val ov = if (len > 1.0E-6) cv / len else -1.0
        tcu = cu + ou * drift
        tcv = cv + ov * drift
        val cs = Math.cos(spin)
        val ss = Math.sin(spin)
        val from = p.start[i]
        val n = Math.min(p.count[i], tu.size)
        for (k in 0 until n) {
            val ru = p.u[from + k] - p.cu[i]
            val rv = p.v[from + k] - p.cv[i]
            val au = ru * ct - rv * st
            val av = ru * st + rv * ct
            val bu = au * cs - av * ss
            val bv = au * ss + av * cs
            tu[k] = tcu + bu * sc
            tv[k] = tcv + bv * sc
        }
        return true
    }

    private fun pane(): Glass.Pane {
        pane.ox = ox
        pane.oy = oy
        pane.oz = oz
        pane.rx = rx
        pane.ry = 0.0
        pane.rz = rz
        pane.ux = 0.0
        pane.uy = 1.0
        pane.uz = 0.0
        pane.nx = nx
        pane.ny = 0.0
        pane.nz = nz
        pane.scale = radius
        pane.offX = nx * dz
        pane.offY = dy
        pane.offZ = nz * dz
        return pane
    }

    private fun glass(c: EffectContext, alpha: Float) {
        val p = cells(pattern.get())
        val glassLight = Math.max(c.light, 0.6f)
        val op = opacity.getFloat() / 100.0f
        val lead = ColorUtil.shade(leadColor.getColor(0.5f), c.light)
        RenderState.decal(true)
        try {
            for (i in 0 until p.n) {
                if (!place(c, p, i)) continue
                val base = ColorUtil.shade(palette[p.color[i]], glassLight * (0.9f + 0.2f * hash(i, 13)))
                val a = alpha * op * cellAlpha
                val mid = alphaOf(ColorUtil.lerp(base, -1, 0.22f), a)
                val edge = alphaOf(ColorUtil.shade(base, 0.78f), a)
                Glass.glass(pane(), tu, tv, p.count[i], tcu, tcv, mid, edge)
            }
            for (i in 0 until p.n) {
                if (!place(c, p, i)) continue
                Glass.lead(pane(), tu, tv, p.count[i], LEAD, alphaOf(lead, alpha * cellAlpha))
            }
            dz = 0.0
            dy = 0.0
            Glass.ringLead(pane(), BAND_IN, BAND_OUT, alphaOf(lead, alpha * bandAlpha(c)))
        } finally {
            RenderState.decal(false)
        }
    }

    private fun bandAlpha(c: EffectContext): Float =
        Easing.clamp01(((c.time - 0.28) / 0.1).toFloat()) * (1.0f - Easing.smoothstep(0.0f, 0.35f, c.outro))

    private fun frame(c: EffectContext, alpha: Float) {
        val t = c.time
        val fadeIn = Easing.clamp01(((t - 0.3) / 0.15).toFloat())
        if (fadeIn <= 0.0f) return
        val p = cells(pattern.get())
        MeshBatch.begin(Material.CUSTOM, Finish.MATTE, c.light, 0.06f, -1, false, true)
        val per = RING_SEGS / FRAME_PIECES
        val grow = 0.92 + 0.08 * Easing.outCubic(fadeIn).toDouble()
        for (piece in 0 until FRAME_PIECES) {
            val out = c.outro
            val f = if (out <= 0.0f) 0.0 else Easing.clamp01((out - 0.15f * hash(piece, 17)) / 0.85f).toDouble()
            val a2 = alpha * fadeIn * (1.0f - Easing.smoothstep(0.5f, 1.0f, f.toFloat()))
            if (a2 <= 0.003f) continue
            val col = alphaOf(STONE, a2)
            dy = -1.5 * f * f
            dz = 0.1 * f * hash(piece, 19).toDouble()
            val mid = (piece.toDouble() + 0.5) * (Math.PI * 2) / FRAME_PIECES.toDouble()
            val du = Math.cos(mid) * 0.25 * f
            val dv = Math.sin(mid) * 0.25 * f
            val base = MeshBatch.stage((per + 1) * 4)
            for (s in 0..per) {
                val seg = piece * per + s
                val cs = RING_COS[seg]
                val sn = RING_SIN[seg]
                for (r in 0 until 4) {
                    val rr = FRAME_R[r] * grow
                    val u = cs * rr + du
                    val v = sn * rr + dv
                    val lean = FRAME_LEAN[r]
                    val nxv = nx * (1.0 - Math.abs(lean)) + rx * cs * lean
                    val nyv = sn * lean
                    val nzv = nz * (1.0 - Math.abs(lean)) + rz * cs * lean
                    val l = Math.sqrt(nxv * nxv + nyv * nyv + nzv * nzv)
                    val zz = FRAME_Z[r] * radius
                    MeshBatch.vertex(base + s * 4 + r, wx(u) + nx * zz, wy(v), wz(u) + nz * zz, nxv / l, nyv / l, nzv / l, col, 0.0f)
                }
            }
            for (s in 0 until per) {
                for (r in 0 until 3) {
                    val a0 = base + s * 4 + r
                    val b0 = base + (s + 1) * 4 + r
                    MeshBatch.quad(a0, b0, b0 + 1, a0 + 1)
                }
            }
        }
        if (p.stone) {
            val a = alpha * fadeIn * (1.0f - Easing.smoothstep(0.0f, 0.4f, c.outro))
            if (a > 0.003f) {
                val col = alphaOf(ColorUtil.shade(STONE, 0.86f), a)
                dy = 0.0
                dz = -0.004 / Math.max(0.01, radius)
                val base = MeshBatch.stage(RING_SEGS + 1)
                MeshBatch.vertex(base, wx(0.0), wy(0.0), wz(0.0), nx, 0.0, nz, col, 0.0f)
                for (s in 0 until RING_SEGS) {
                    val u = RING_COS[s] * BAND_IN
                    val v = RING_SIN[s] * BAND_IN
                    MeshBatch.vertex(base + 1 + s, wx(u), wy(v), wz(u), nx, 0.0, nz, col, 0.0f)
                }
                for (s in 0 until RING_SEGS) {
                    MeshBatch.tri(base, base + 1 + s, base + 1 + (s + 1) % RING_SEGS)
                }
            }
        }
        MeshBatch.end()
        dz = 0.0
        dy = 0.0
    }

    private fun light(c: EffectContext, alpha: Float) {
        val strength = shafts.getFloat() / 100.0f
        val on = Easing.smoothstep(0.45f, 0.75f, c.time.toFloat()) * (1.0f - Easing.smoothstep(0.0f, 0.25f, c.outro))
        val a = alpha * on
        if (a <= 0.003f || (strength <= 0.0f && !groundLight.get())) return
        val p = cells(pattern.get())
        val cam = c.cam ?: Vfx.camera()
        val s = size(c).toDouble()
        for (k in 0 until SHAFTS) {
            val i = p.shaftCells[k]
            val ct = if (p.turns[i]) Math.cos(turn) else 1.0
            val st = if (p.turns[i]) Math.sin(turn) else 0.0
            val cu = p.cu[i] * ct - p.cv[i] * st
            val cv = p.cu[i] * st + p.cv[i] * ct
            dz = 0.0
            dy = 0.0
            val px = wx(cu)
            val py = wy(cv)
            val pz = wz(cu)
            val len0 = Math.abs(cu) + 0.2
            val spread = cu / len0 * 0.45
            var dxv = nx * 0.35 + rx * spread
            var dyv = -1.0
            var dzv = nz * 0.35 + rz * spread
            val dl = Math.sqrt(dxv * dxv + dyv * dyv + dzv * dzv)
            dxv /= dl
            dyv /= dl
            dzv /= dl
            val drop = py - (c.groundY + 0.02)
            if (drop < 0.1) continue
            val len = drop / -dyv
            val ex = px + dxv * len
            val ey = py + dyv * len
            val ez = pz + dzv * len
            val col = palette[p.color[i]]
            sx[k] = px
            sy[k] = py
            sz[k] = pz
            scol[k] = col
            if (strength > 0.0f) {
                Glass.shaft(cam, px, py, pz, ex, ey, ez, 0.1 * radius * 2.0, 0.55 * s, alphaOf(col, a * 0.8f * strength))
            }
            if (groundLight.get()) {
                Glass.patch(ex, ey + 0.015, ez, 0.42f * s.toFloat(), alphaOf(col, a * 0.5f * c.groundAlpha))
            }
            if (!motes.get() || !(strength > 0.0f)) continue
            for (m in 0 until MOTES) {
                var q = c.time * 0.08 * speed().toDouble() + k.toDouble() * 0.37 + m.toDouble() * 0.33
                q -= Math.floor(q)
                val side = Math.sin(c.time * 0.7 + m.toDouble() * 2.1 + k.toDouble()) * 0.06
                val mx = px + (ex - px) * q + rx * side
                val my = py + (ey - py) * q + Math.sin(c.time * 1.3 + m.toDouble() + k.toDouble()) * 0.02
                val mz = pz + (ez - pz) * q + rz * side
                val tw = Math.sin(Math.PI * q).toFloat()
                Vfx.sprite(Textures.SPARK, mx, my, mz, (0.035f * s.toFloat()).toDouble(), 0.0f, alphaOf(-3368, a * 0.75f * tw * strength))
            }
        }
        dz = 0.0
        dy = 0.0
    }

    enum class Pattern(private val label: String, private val details: String) : Displayable {
        ROSE("Rose", "Petals round a golden heart"),
        MANDALA("Mandala", "Rings of pointed stars"),
        LANCET("Lancet trio", "Three tall pointed windows");

        override fun displayName(): String = label
        override fun description(): String = details
    }

    enum class Position(private val label: String, private val details: String) : Displayable {
        HEAD("Behind head", "A halo behind the head and shoulders"),
        BODY("Behind body", "Larger, behind the whole body");

        override fun displayName(): String = label
        override fun description(): String = details
    }

    private companion object {
        val CATHEDRAL = intArrayOf(-5238742, -15382856, -15496642, -1527238)
        const val STONE = -7436419
        const val LEAD = 0.028
        const val FRAME_IN = 0.875
        const val BAND_IN = 0.655
        const val BAND_OUT = 0.705
        const val RING_SEGS = 48
        const val FRAME_PIECES = 8
        val RING_COS = Glass.RING_COS
        val RING_SIN = Glass.RING_SIN
        val FRAME_R = doubleArrayOf(0.875, 0.905, 0.97, 1.0)
        val FRAME_Z = doubleArrayOf(0.0, 0.025, 0.025, 0.0)
        val FRAME_LEAN = doubleArrayOf(-0.7, 0.0, 0.0, 0.7)
        const val SHAFTS = 6
        const val MOTES = 3
        const val BEHIND = 0.4

        fun cells(p: Pattern): Glass.Cells = when (p) {
            Pattern.MANDALA -> Glass.mandala()
            Pattern.LANCET -> Glass.lancet()
            Pattern.ROSE -> Glass.rose()
        }

        fun alphaOf(color: Int, a: Float): Int =
            (Math.round(255.0f * Easing.clamp01(a) * ((color ushr 24).toFloat() / 255.0f)) shl 24) or (color and 0xFFFFFF)
    }
}
