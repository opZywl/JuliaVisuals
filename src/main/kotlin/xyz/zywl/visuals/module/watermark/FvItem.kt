/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.watermark

import java.util.function.BooleanSupplier
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.setting.Displayable
import xyz.zywl.visuals.setting.ModeSetting
import xyz.zywl.visuals.setting.SliderSetting

internal class FvItem(wm: WaterMarkModule) : IslandItem(wm, "fv", "ZV", "The mod's initials, always first.", null) {
    @JvmField val effect: ModeSetting<Effect>
    @JvmField val speed: SliderSetting
    @JvmField val depth: SliderSetting
    private var widthF = -1.0f
    private var widthV = 0.0f
    private var measuredPx = 0
    private var clock = 0.0
    private var clockOverride = Double.NaN
    @JvmField var lastColor = 0
    private val box = FloatArray(4)
    private val projected = FloatArray(2)

    init {
        shared(wm.fvColor)
        effect = option(ModeSetting("fv.effect", "Effect", "An animation for the initials.", Effect::class.java, Effect.NONE).style(ModeSetting.Style.CHIPS))
        speed = option(
            SliderSetting("fv.speed", "Effect Speed", "How fast the effect runs.", 0.25, 3.0, 1.0, 0.05)
                .unit("\u00d7").visibleWhen<SliderSetting>(BooleanSupplier { effect.get().moves() })
        )
        depth = option(
            SliderSetting("fv.depth", "3D Depth", "How thick the 3D letters are (at font size 13).", 1.0, 10.0, 4.0, 0.5)
                .visibleWhen<SliderSetting>(BooleanSupplier { effect.get().is3d() })
        )
    }

    override fun frame(dt: Float, d: IslandDraw, s: IslandStyle) {
        clock += dt.toDouble() * speed.get()
    }

    @JvmName("effectTimeForTest")
    internal fun effectTimeForTest(seconds: Double) {
        clockOverride = seconds
    }

    private fun time(): Double = if (clockOverride.isNaN()) clock else clockOverride

    override fun measure(d: IslandDraw, s: IslandStyle): Float {
        val px = d.pixels(s.font)
        if (px != measuredPx) {
            measuredPx = px
            widthF = d.heavyCharWidth(s.font, 'Z')
            widthV = d.heavyCharWidth(s.font, 'V')
        }
        return widthF + widthV
    }

    private fun color(s: IslandStyle, x: Float): Int = s.paint(wm.fvColor.get().paint, x)

    override fun draw(d: IslandDraw, s: IslandStyle, x: Float, cy: Float) {
        measure(d, s)
        val cF = color(s, x + widthF / 2.0f)
        val cV = color(s, x + widthF + widthV / 2.0f)
        lastColor = cF
        val t = time()
        when (if (colorCheck) Effect.NONE else effect.get()) {
            Effect.SPIN -> solid(d, s, x, cy, (t % 6.0 / 6.0 * Math.PI * 2.0).toFloat(), -0.18f, cF, cV)
            Effect.SWING -> solid(d, s, x, cy, 0.62f * Math.sin(t * Math.PI * 2.0 / 4.0).toFloat(), -0.14f, cF, cV)
            Effect.FLIP -> {
                val phase = t % 4.0
                val flip = if (phase < 0.8) {
                    (Easing.inOutCubic((phase / 0.8).toFloat()).toDouble() * Math.PI * 2.0).toFloat()
                } else 0.0f
                solid(d, s, x, cy, 0.34f, -0.14f + flip, cF, cV)
            }
            Effect.TILT -> solid(d, s, x, cy, 0.38f, -0.16f, cF, cV)
            Effect.WAVE -> wave(d, s, x, cy, t, cF, cV)
            Effect.PULSE -> pulse(d, s, x, cy, t, cF, cV)
            Effect.NEON -> neon(d, s, x, cy, t, cF, cV)
            Effect.GLITCH -> glitch(d, s, x, cy, t, cF, cV)
            Effect.NONE -> plain(d, s, x, cy, cF, cV)
        }
    }

    private fun plain(d: IslandDraw, s: IslandStyle, x: Float, cy: Float, cF: Int, cV: Int) {
        val top = d.heavyMiddleTop(s.font, cy)
        d.heavyGlyph(s.font, 'Z', x, top, cF)
        d.heavyGlyph(s.font, 'V', x + widthF, top, cV)
    }

    private fun pen(i: Int): Float = if (i == 0) 0.0f else widthF

    private fun letter(
        d: IslandDraw, s: IslandStyle, i: Int, x: Float, baseline: Float, k: Float,
        px: Float, py: Float, dx: Float, dy: Float, color: Int
    ) {
        if (!d.heavyGlyphBox(s.font, LETTERS[i], box)) return
        val x0 = px + (x + pen(i) + box[0] - px) * k + dx
        val x1 = px + (x + pen(i) + box[2] - px) * k + dx
        val y0 = py + (baseline + box[1] - py) * k + dy
        val y1 = py + (baseline + box[3] - py) * k + dy
        d.heavyQuad(s.font, LETTERS[i], 0.0f, 1.0f, x0, y0, x1, y0, x1, y1, x0, y1, color)
    }

    private fun solid(d: IslandDraw, s: IslandStyle, x: Float, cy: Float, yaw: Float, pitch: Float, cF: Int, cV: Int) {
        val k = s.font / 13.0f
        val thick = depth.getFloat() * k
        val baseline = d.heavyMiddleTop(s.font, cy) + d.heavyAscent(s.font)
        val ox = x + (widthF + widthV) / 2.0f
        val layers = Math.max(4, Math.min(28, Math.ceil((thick * d.pixelsPerUnit() / 0.8f).toDouble()).toInt() + 1))
        val cosY = Math.cos(yaw.toDouble()).toFloat()
        val sinY = Math.sin(yaw.toDouble()).toFloat()
        val cosP = Math.cos(pitch.toDouble()).toFloat()
        val sinP = Math.sin(pitch.toDouble()).toFloat()
        val focal = 4.9f * s.font
        val frontNearest = cosY * cosP >= 0.0f
        for (n in 0 until layers) {
            val layer = if (frontNearest) layers - 1 - n else n
            val z = thick / 2.0f - thick * layer.toFloat() / (layers.toFloat() - 1.0f)
            val face = n == layers - 1
            val shade = 1.0f - ((n.toFloat() + 1.0f) / layers.toFloat())
            for (i in 0 until 2) {
                val base = if (i == 0) cF else cV
                val color = if (face) base else ColorUtil.lerp(ColorUtil.shade(base, 0.74f), ColorUtil.shade(base, 0.4f), shade)
                slab(d, s, i, x, baseline, ox, cy, z, cosY, sinY, cosP, sinP, focal, color)
            }
        }
    }

    private fun slab(
        d: IslandDraw, s: IslandStyle, i: Int, x: Float, baseline: Float, ox: Float, oy: Float, z: Float,
        cosY: Float, sinY: Float, cosP: Float, sinP: Float, focal: Float, color: Int
    ) {
        if (!d.heavyGlyphBox(s.font, LETTERS[i], box)) return
        val lx0 = x + pen(i) + box[0] - ox
        val lx1 = x + pen(i) + box[2] - ox
        val ly0 = baseline + box[1] - oy
        val ly1 = baseline + box[3] - oy
        for (j in 0 until STRIPS) {
            val f0 = j.toFloat() / 3.0f
            val f1 = (j + 1).toFloat() / 3.0f
            val a = lx0 + (lx1 - lx0) * f0
            val b = lx0 + (lx1 - lx0) * f1
            project(a, ly0, z, cosY, sinY, cosP, sinP, focal)
            val tlx = ox + projected[0]
            val tly = oy + projected[1]
            project(b, ly0, z, cosY, sinY, cosP, sinP, focal)
            val trx = ox + projected[0]
            val try0 = oy + projected[1]
            project(b, ly1, z, cosY, sinY, cosP, sinP, focal)
            val brx = ox + projected[0]
            val bry = oy + projected[1]
            project(a, ly1, z, cosY, sinY, cosP, sinP, focal)
            val blx = ox + projected[0]
            val bly = oy + projected[1]
            d.heavyQuad(s.font, LETTERS[i], f0, f1, tlx, tly, trx, try0, brx, bry, blx, bly, color)
        }
    }

    private fun project(lx: Float, ly: Float, z: Float, cosY: Float, sinY: Float, cosP: Float, sinP: Float, focal: Float) {
        val x1 = lx * cosY + z * sinY
        val z1 = -lx * sinY + z * cosY
        val y2 = ly * cosP - z1 * sinP
        val z2 = ly * sinP + z1 * cosP
        val k = focal / Math.max(focal * 0.25f, focal - z2)
        projected[0] = x1 * k
        projected[1] = y2 * k
    }

    private fun wave(d: IslandDraw, s: IslandStyle, x: Float, cy: Float, t: Double, cF: Int, cV: Int) {
        val baseline = d.heavyMiddleTop(s.font, cy) + d.heavyAscent(s.font)
        val amp = 0.13f * s.font
        for (i in 0 until 2) {
            val dy = -amp * Math.sin(t * Math.PI * 2.0 / 1.5 - i.toDouble() * 1.15).toFloat()
            letter(d, s, i, x, baseline, 1.0f, 0.0f, 0.0f, 0.0f, dy, if (i == 0) cF else cV)
        }
    }

    private fun pulse(d: IslandDraw, s: IslandStyle, x: Float, cy: Float, t: Double, cF: Int, cV: Int) {
        val beat = 0.5f + 0.5f * Math.sin(t * Math.PI * 2.0 / 2.2).toFloat()
        val k = 1.0f + 0.08f * beat
        val cx = x + (widthF + widthV) / 2.0f
        val glowA = 0.14f + 0.22f * beat
        d.glow(x + widthF / 2.0f, cy, s.font * 2.4f * k, ColorUtil.withAlpha(cF, glowA))
        d.glow(x + widthF + widthV / 2.0f, cy, s.font * 2.4f * k, ColorUtil.withAlpha(cV, glowA))
        val baseline = d.heavyMiddleTop(s.font, cy) + d.heavyAscent(s.font)
        for (i in 0 until 2) {
            letter(d, s, i, x, baseline, k, cx, cy, 0.0f, 0.0f, if (i == 0) cF else cV)
        }
    }

    private fun neon(d: IslandDraw, s: IslandStyle, x: Float, cy: Float, t: Double, cF: Int, cV: Int) {
        val burst = Math.floor(t / 4.5).toLong()
        val phase = t - burst.toDouble() * 4.5
        var on = 1.0f
        for (k in 0 until 3) {
            val at = 0.15 + hash(burst * 7L + k.toLong()).toDouble() * 0.9
            val len = 0.04 + hash(burst * 13L + k.toLong()).toDouble() * 0.07
            if (!(phase >= at) || !(phase < at + len)) continue
            on = 0.28f
        }
        val top = d.heavyMiddleTop(s.font, cy)
        for (i in 0 until 2) {
            val c = if (i == 0) cF else cV
            val lx = x + pen(i) + (if (i == 0) widthF else widthV) / 2.0f
            d.glow(lx, cy, s.font * 3.2f, ColorUtil.withAlpha(c, 0.34f * on))
            d.glow(lx, cy, s.font * 1.7f, ColorUtil.withAlpha(c, 0.3f * on))
            val core = ColorUtil.withAlpha(ColorUtil.lerp(c, -1, 0.3f * on), 0.45f + 0.55f * on)
            d.heavyGlyph(s.font, LETTERS[i], x + pen(i), top, core)
        }
    }

    private fun glitch(d: IslandDraw, s: IslandStyle, x: Float, cy: Float, t: Double, cF: Int, cV: Int) {
        val burst = Math.floor(t / 2.8).toLong()
        val phase = t - burst.toDouble() * 2.8
        val top = d.heavyMiddleTop(s.font, cy)
        if (phase > 0.3) {
            plain(d, s, x, cy, cF, cV)
            return
        }
        val step = burst * 16L + (phase / 0.05).toLong()
        val k = s.font / 13.0f
        val split = (0.8f + 1.4f * hash(step * 3L)) * k
        val lh = d.heavyLineHeight(s.font)
        for (i in 0 until 2) {
            val px = x + pen(i)
            d.heavyGlyph(s.font, LETTERS[i], px - split, top, ColorUtil.withAlpha(GLITCH_RED, 0.7f))
            d.heavyGlyph(s.font, LETTERS[i], px + split, top, ColorUtil.withAlpha(GLITCH_CYAN, 0.7f))
            val c = if (i == 0) cF else cV
            for (band in 0 until 3) {
                val b0 = top + lh * band.toFloat() / 3.0f
                val b1 = top + lh * (band + 1).toFloat() / 3.0f
                val slip = (hash(step * 5L + band.toLong() * 17L + i.toLong()) - 0.5f) * 3.2f * k
                d.heavyGlyphClipped(s.font, LETTERS[i], px + slip, top, c, b0, b1)
            }
        }
    }

    override fun hit(mx: Float, my: Float, x: Float, cy: Float, s: IslandStyle, hit: Hit): Boolean {
        hit.set(this, x - s.pad, cy - s.height / 2.0f, widthF + widthV + s.pad * 2.0f, s.height, 0, "Julia", false)
        return true
    }

    enum class Effect(private val label: String, private val details: String) : Displayable {
        NONE("None", "Plain letters"),
        SPIN("3D Spin", "Solid 3D letters turning slowly"),
        SWING("3D Swing", "Solid 3D letters rocking from side to side"),
        FLIP("3D Flip", "Solid 3D letters that flip over now and then"),
        TILT("3D Tilt", "Solid 3D letters at a slight angle, standing still"),
        WAVE("Wave", "The letters bob up and down in turn"),
        PULSE("Pulse", "The letters breathe, with a soft glow"),
        NEON("Neon", "A glowing sign that flickers now and then"),
        GLITCH("Glitch", "Now and then the letters glitch: a color split and shifted slices");

        override fun displayName(): String = label

        override fun description(): String = details

        @JvmName("is3d")
        internal fun is3d(): Boolean = this == SPIN || this == SWING || this == FLIP || this == TILT

        @JvmName("moves")
        internal fun moves(): Boolean = this != NONE && this != TILT
    }

    companion object {
        private val LETTERS = charArrayOf('Z', 'V')
        private const val STRIPS = 3
        private const val GLITCH_RED = -50325
        private const val GLITCH_CYAN = -13244673
        @JvmField var colorCheck = false

        private fun hash(n: Long): Float {
            var h = n * -7046029254386353131L
            h = h xor (h ushr 29)
            h *= -4658895280553007687L
            h = h xor (h ushr 32)
            return (h ushr 40).toFloat() / 1.6777216E7f
        }
    }
}
