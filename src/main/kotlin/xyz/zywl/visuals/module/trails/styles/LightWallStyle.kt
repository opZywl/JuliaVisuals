/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.trails.styles

import xyz.zywl.visuals.fx.trail.GroundCache
import xyz.zywl.visuals.fx.trail.TrailAnchor
import xyz.zywl.visuals.fx.trail.TrailShape
import xyz.zywl.visuals.fx.trail.TrailStrip
import xyz.zywl.visuals.module.trails.PlayerTrail
import xyz.zywl.visuals.module.trails.TrailFrame
import xyz.zywl.visuals.module.trails.TrailStyle
import xyz.zywl.visuals.module.trails.TrailStyleBase
import xyz.zywl.visuals.module.trails.TrailsModule
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.RenderState
import xyz.zywl.visuals.render.Textures
import xyz.zywl.visuals.render.Vfx
import xyz.zywl.visuals.setting.BooleanSetting
import xyz.zywl.visuals.setting.Displayable
import xyz.zywl.visuals.setting.ModeSetting
import xyz.zywl.visuals.setting.SliderSetting

class LightWallStyle(module: TrailsModule) : TrailStyleBase(
    module, TrailStyle.LIGHT_WALL,
    spec().color("Wall", -11540737).size(0.02, 0.2, 0.06, 0.01).taper(20.0).anchor(TrailAnchor.FEET, true).animated(),
) {
    private val ground = GroundCache()
    private var wallPieces = 0
    @JvmField val variant = setting(ModeSetting("light_wall.variant", "Variant", "A standing wall, a line on the ground, or both.", Variant::class.java, Variant.WALL))
    @JvmField val height = setting(SliderSetting("light_wall.height", "Height", "How tall the wall stands.", 0.2, 2.0, 0.6, 0.05).unit(" blocks"))
    @JvmField val rise = setting(BooleanSetting("light_wall.rise", "Rise with Jumps", "The wall's top follows your feet when you jump.", false))
    @JvmField val edge = setting(SliderSetting("light_wall.edge", "Edge Brightness", "How bright the top edge and the base line are.", 0.0, 100.0, 80.0, 1.0).unit("%"))
    @JvmField val fillOpacity = setting(SliderSetting("light_wall.fill", "Fill Opacity", "How strong the light between the edges is.", 0.0, 100.0, 35.0, 1.0).unit("%"))
    @JvmField val scan = setting(BooleanSetting("light_wall.scan", "Scan Lines", "Thin lines drifting up the wall.", false))
    @JvmField val dashed = setting(BooleanSetting("light_wall.dashed", "Dashed", "The wall in dashes.", false))

    override fun addLookTargets(out: MutableList<SliderSetting>) {
        out.add(height)
        out.add(edge)
        out.add(fillOpacity)
    }

    fun wallPiecesForTest(): Int = wallPieces

    override fun render(p: PlayerTrail, f: TrailFrame) {
        val s = p.shape!!
        val v = variant.get()
        wallPieces = 0
        for (k in 0 until s.runs) {
            val n = fill(p, f, k, size.getFloat(), -1.0f, 0.0f)
            if (n < 2) continue
            groundOf(p, f, s, k, n)
            var start = 0
            for (j in 1..n) {
                if (j != n && !(Math.abs(BASE[j] - BASE[j - 1]) > 1.05)) continue
                if (j - start >= 2) {
                    piece(f, start, j, v)
                    ++wallPieces
                }
                start = j
            }
        }
    }

    private fun groundOf(p: PlayerTrail, f: TrailFrame, s: TrailShape, k: Int, n: Int) {
        val from = s.runStart[k]
        val h = height.getFloat() * Math.sqrt(p.widthScale.toDouble())
        val dash = dashed.get()
        var last = Double.NaN
        for (j in 0 until n) {
            PX[j] = Vfx.X[j]
            PY[j] = Vfx.Y[j]
            PZ[j] = Vfx.Z[j]
            WID[j] = Vfx.W[j]
            var c = Vfx.C[j]
            if (dash && (Math.floor((s.along[from + j] / 0.35f).toDouble()).toInt() and 1) == 1) {
                c = ColorUtil.mulAlpha(c, 0.12f)
            }
            COL[j] = c
            val wx = PX[j] + f.viewX
            if (p.isShot) {
                BASE[j] = PY[j] - h * 0.5
                TOP[j] = PY[j] + h * 0.5
                continue
            }
            val feet = PY[j] + f.viewY - 0.06
            val wz = PZ[j] + f.viewZ
            var g = ground.surface(f.world, wx, feet, wz, 0.6, 3.0)
            if (g.isNaN()) g = if (last.isNaN()) feet else last
            last = g
            BASE[j] = g - f.viewY + 0.012
            TOP[j] = if (rise.get()) Math.max(BASE[j], feet - f.viewY) + h else BASE[j] + h
        }
    }

    private fun piece(f: TrailFrame, a: Int, b: Int, v: Variant) {
        val edges = edge.getFloat() / 100.0f
        val fillA = fillOpacity.getFloat() / 100.0f
        val glowAmount = glow.getFloat() / 100.0f
        RenderState.additive()
        if (v != Variant.LINE) {
            if (fillA > 0.0f) {
                for (pass in 0 until 2) {
                    if (pass == 0) RenderState.translucent(false) else RenderState.additive()
                    val bottom = if (pass == 0) 0.95f else 0.45f
                    val top = if (pass == 0) 0.12f else 0.16f
                    for (j in a + 1 until b) {
                        val c0 = COL[j - 1]
                        val c1 = COL[j]
                        val b0 = ColorUtil.mulAlpha(c0, fillA * bottom)
                        val b1 = ColorUtil.mulAlpha(c1, fillA * bottom)
                        val t0 = ColorUtil.mulAlpha(c0, fillA * top)
                        val t1 = ColorUtil.mulAlpha(c1, fillA * top)
                        Vfx.quad(PX[j - 1], BASE[j - 1], PZ[j - 1], PX[j - 1], TOP[j - 1], PZ[j - 1], PX[j], TOP[j], PZ[j], PX[j], BASE[j], PZ[j], b0, t0, t1, b1)
                    }
                }
            }
            RenderState.translucent(false)
            edgeLine(f, a, b, 1.0, Textures.LINE_GLOW, 1.4f, 0.45f * edges, 0.0f)
            edgeLine(f, a, b, 0.0, Textures.LINE_GLOW, 1.8f, 0.55f * edges, 0.0f)
            RenderState.additive()
            if (scan.get()) {
                val rate = 0.45 * animSpeed!!.getFloat() / 100.0
                for (line in 0 until 3) {
                    val u = (f.now * rate + line / 3.0) % 1.0
                    edgeLine(f, a, b, u, Textures.LINE_GLOW, 0.6f, 0.35f * (1.0 - u).toFloat(), 0.0f)
                }
            }
            edgeLine(f, a, b, 1.0, Textures.LINE_GLOW, 2.2f + 3.0f * glowAmount, 0.35f * edges * (0.4f + glowAmount), 0.0f)
            edgeLine(f, a, b, 1.0, Textures.LINE_CORE, 0.9f, 0.85f * edges, 1.0f)
            edgeLine(f, a, b, 0.0, Textures.LINE_GLOW, 2.6f + 3.0f * glowAmount, 0.45f * edges * (0.4f + glowAmount), 0.0f)
            edgeLine(f, a, b, 0.0, Textures.LINE_CORE, 1.2f, edges, 1.0f)
        }
        if (v != Variant.WALL) {
            var n = 0
            for (j in a until b) {
                Vfx.X[n] = PX[j]
                Vfx.Y[n] = BASE[j] + 0.004
                Vfx.Z[n] = PZ[j]
                Vfx.W[n] = WID[j] * 4.0f
                Vfx.C[n] = COL[j]
                ++n
            }
            TrailStrip.sides(0, n, 1, f.cam.posX, f.cam.posY, f.cam.posZ, 0.0f, null, 0)
            RenderState.translucent(false)
            TrailStrip.draw(Textures.LINE_GLOW, 0, n, 1.0f, 0.0, 0.6f)
            RenderState.additive()
            TrailStrip.draw(Textures.LINE_GLOW, 0, n, 1.6f + 2.0f * glowAmount, 0.0, 0.5f)
            TrailStrip.draw(Textures.LINE_CORE, 0, n, 0.45f, 0.0, Math.max(0.3f, edges))
        }
    }

    private fun edgeLine(f: TrailFrame, a: Int, b: Int, u: Double, texture: Int, widthScale: Float, alpha: Float, white: Float) {
        if (alpha <= 0.0f) return
        var n = 0
        for (j in a until b) {
            Vfx.X[n] = PX[j]
            Vfx.Y[n] = BASE[j] + (TOP[j] - BASE[j]) * u
            Vfx.Z[n] = PZ[j]
            Vfx.W[n] = WID[j]
            val c = COL[j]
            Vfx.C[n] = if (white > 0.0f) (c and 0xFF000000.toInt()) or (ColorUtil.lerp(c, ColorUtil.core(c), white) and 0xFFFFFF) else c
            ++n
        }
        TrailStrip.sides(0, n, 0, f.cam.posX, f.cam.posY, f.cam.posZ, 0.0f, null, 0)
        TrailStrip.draw(texture, 0, n, widthScale, 0.0, alpha)
    }

    enum class Variant(private val label: String, private val details: String) : Displayable {
        WALL("Wall", "A standing sheet of light"),
        LINE("Ground line", "A flat glowing line on the ground"),
        BOTH("Both", "The wall and the line");

        override fun displayName(): String = label

        override fun description(): String = details
    }

    companion object {
        private val PX = DoubleArray(1024)
        private val PY = DoubleArray(1024)
        private val PZ = DoubleArray(1024)
        private val BASE = DoubleArray(1024)
        private val TOP = DoubleArray(1024)
        private val COL = IntArray(1024)
        private val WID = FloatArray(1024)
    }
}
