/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.trails.styles

import xyz.zywl.visuals.core.ClientClock
import xyz.zywl.visuals.core.Core
import xyz.zywl.visuals.fx.trail.TrailAnchor
import xyz.zywl.visuals.fx.trail.TrailShape
import xyz.zywl.visuals.fx.trail.TrailStrip
import xyz.zywl.visuals.module.trails.PlayerTrail
import xyz.zywl.visuals.module.trails.TrailFrame
import xyz.zywl.visuals.module.trails.TrailStyle
import xyz.zywl.visuals.module.trails.TrailStyleBase
import xyz.zywl.visuals.module.trails.TrailsModule
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.render.RenderState
import xyz.zywl.visuals.render.Textures
import xyz.zywl.visuals.render.Vfx
import xyz.zywl.visuals.setting.BooleanSetting
import xyz.zywl.visuals.setting.Displayable
import xyz.zywl.visuals.setting.ModeSetting
import xyz.zywl.visuals.setting.SliderSetting

class RibbonStyle(module: TrailsModule) : TrailStyleBase(
    module, TrailStyle.RIBBON,
    spec().color("Trail", -9447169).size(0.05, 1.0, 0.25, 0.01).taper(70.0).anchor(TrailAnchor.WAIST, false),
) {
    @JvmField val orientation = setting(ModeSetting("ribbon.orientation", "Orientation", "Facing camera never looks paper-thin; Flat lies level like a scarf; Upright stands.", Orientation::class.java, Orientation.FACING))
    @JvmField val bands = setting(SliderSetting("ribbon.bands", "Bands", "Parallel bands with small gaps; with Gradient or Chroma each band gets its own hue, for a prism look.", 1.0, 5.0, 1.0, 1.0))
    @JvmField val twist = setting(SliderSetting("ribbon.twist", "Twist", "Turns the band around its path (100%: a full turn every block).", 0.0, 100.0, 0.0, 1.0).unit("%").visibleWhen<SliderSetting> { orientation.get() != Orientation.FACING })
    @JvmField val core = setting(SliderSetting("ribbon.core", "Core Brightness", "The white-hot line down the band's middle.", 0.0, 100.0, 70.0, 1.0).unit("%"))
    @JvmField val glint = setting(BooleanSetting("ribbon.glint", "Glint", "A light sweep runs from head to tail, at the same moments as the island's glint.", false))

    override fun addLookTargets(out: MutableList<SliderSetting>) {
        out.add(core)
    }

    override fun render(p: PlayerTrail, f: TrailFrame) {
        val s = p.shape!!
        val count = Math.max(1, bands.getInt())
        val size = size.getFloat()
        val bandW = if (count == 1) size else size / (count + (count - 1) * GAP)
        val mode = if (orientation.get() == Orientation.FLAT) 1 else if (orientation.get() == Orientation.UPRIGHT) 2 else 0
        val turns = twist.getFloat() / 100.0f
        val glowAmount = glow.getFloat() / 100.0f
        val coreAmount = core.getFloat() / 100.0f
        val sweep = if (glint.get()) glintAt(s.length) else Float.NaN
        for (k in 0 until s.runs) {
            val n = fill(p, f, k, bandW, -1.0f, 0.0f)
            if (n < 2) continue
            TrailStrip.sides(0, n, mode, f.cam.posX, f.cam.posY, f.cam.posZ, turns, s.along, s.runStart[k])
            for (b in 0 until count) {
                val offset = if (count == 1) 0.0 else (b - (count - 1) / 2.0) * (1.0 + GAP)
                if (b > 0) recolor(p, f, k, n, b * 0.18f)
                RenderState.translucent(false)
                TrailStrip.draw(Textures.LINE_GLOW, 0, n, 1.3f, offset, 0.6f)
                RenderState.additive()
                TrailStrip.draw(Textures.LINE_GLOW, 0, n, 1.4f + 2.4f * glowAmount, offset, 0.5f * glowAmount)
                TrailStrip.draw(Textures.LINE_GLOW, 0, n, 0.95f, offset, 0.55f)
                if (!(coreAmount > 0.0f) && sweep.isNaN()) continue
                toCore(n)
                TrailStrip.draw(Textures.LINE_CORE, 0, n, 0.26f, offset, 0.85f * coreAmount)
                if (sweep.isNaN()) continue
                glintColors(s, k, n, sweep)
                TrailStrip.draw(Textures.LINE_GLOW, 0, n, 1.25f, offset, 1.0f)
            }
        }
    }

    private fun toCore(n: Int) {
        for (j in 0 until n) {
            val c = Vfx.C[j]
            Vfx.C[j] = (c and 0xFF000000.toInt()) or (ColorUtil.core(c) and 0xFFFFFF)
        }
    }

    private fun glintColors(s: TrailShape, k: Int, n: Int, at: Float) {
        val from = s.runStart[k]
        for (j in 0 until n) {
            val d = (s.along[from + j] - at) / 0.45f
            val bump = Math.exp((-d * d).toDouble()).toFloat() * (if (Core.instance!!.isReduceFlashing) 0.45f else 0.9f)
            val a = Math.round(255.0f * POINT_ALPHA[j] * Math.min(1.0f, bump))
            Vfx.C[j] = (a shl 24) or (Vfx.C[j] and 0xFFFFFF)
        }
    }

    private fun glintAt(length: Float): Float {
        val wm = Core.instance?.waterMark
        val sweepTime = if (wm == null) 0.9f else Math.max(0.2f, wm.glintSweep())
        val every = if (wm == null) 4.0f else wm.glintEvery()
        val period = Math.max(every, sweepTime + 0.25f)
        val now = ClientClock.seconds()
        val t = (now - Math.floor(now / period) * period) / sweepTime
        if (t <= 0.0 || t >= 1.0) return Float.NaN
        return -0.5f + (length + 1.0f) * Easing.inOutSine(t.toFloat())
    }

    enum class Orientation(private val label: String, private val details: String) : Displayable {
        FACING("Facing camera", "Always turned to the camera: it never looks paper-thin"),
        FLAT("Flat", "Lies level, like a scarf in the wind"),
        UPRIGHT("Upright", "A standing band");

        override fun displayName(): String = label

        override fun description(): String = details
    }

    companion object {
        private const val GAP = 0.35f
    }
}
