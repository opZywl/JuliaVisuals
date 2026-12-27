/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.trails.styles

import java.util.Locale
import xyz.zywl.visuals.fx.Rng
import xyz.zywl.visuals.fx.kit.Glitch
import xyz.zywl.visuals.fx.pass.FxPass
import xyz.zywl.visuals.fx.trail.TrailAnchor
import xyz.zywl.visuals.fx.trail.TrailStrip
import xyz.zywl.visuals.module.hit.styles.CorruptStyle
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
import xyz.zywl.visuals.setting.ModeSetting
import xyz.zywl.visuals.setting.SliderSetting
import xyz.zywl.visuals.setting.TextSetting

class DatamoshStyle(module: TrailsModule) : TrailStyleBase(
    module, TrailStyle.DATAMOSH,
    spec().color("Channel A", -54314).signature(-30165).taper(30.0).length(1.0).anchor(TrailAnchor.WAIST, false).animated(),
) {
    private val bursts = Glitch.Bursts()
    private val plane = Glitch.Plane()
    private val hexText = StringBuilder(6)
    @JvmField var glyphEveryBurstForTest = false
    private var drawnBars = 0
    private var drawnBlocks = 0
    private var drawnGlyphs = 0
    private var lastGlitch = 0.0f
    private var counting = false
    private var band = 1.0
    @JvmField val glyphColor = signatureColor("glyphColor", "Glyphs", "The error glyphs, the blocks and the scanlines.", -657931, -1)
    @JvmField val channelB = signatureColor("channelB", "Channel B", "The second channel's color: the bars mix toward it.", -16718337, -13893752)

    init {
        doesNotApply(size, glow)
    }

    @JvmField val bars = setting(SliderSetting("datamosh.bars", "Bars", "How many bars of color stretch back from you.", 4.0, 16.0, 8.0, 1.0))
    @JvmField val bandHeight = setting(SliderSetting("datamosh.bandHeight", "Band Height", "How tall the band of bars is.", 0.4, 2.0, 1.2, 0.05).unit(" blocks"))
    @JvmField val jitter = setting(SliderSetting("datamosh.jitter", "Jitter", "How far the bars jump and smear.", 0.0, 100.0, 50.0, 1.0).unit("%"))
    @JvmField val glitchRate = setting(SliderSetting("datamosh.glitchRate", "Glitch Rate", "How often it glitches: the bars change and jump.", 0.5, 6.0, 2.0, 0.5).unit("/s"))
    @JvmField val scanlines = setting(BooleanSetting("datamosh.scanlines", "Scanlines", "Thin lines drifting down through the band.", true))
    @JvmField val glyphs = setting(BooleanSetting("datamosh.glyphs", "Glyphs", "Now and then an error glyph pops on the trail.", true))
    @JvmField val glyphSet = setting(
        ModeSetting("datamosh.glyphSet", "Glyph Set", "What the glyphs say.", CorruptStyle.GlyphSet::class.java, CorruptStyle.GlyphSet.ERRORS)
            .style(ModeSetting.Style.CHIPS).visibleWhen<ModeSetting<CorruptStyle.GlyphSet>> { glyphs.get() },
    )
    @JvmField val text = setting(
        TextSetting("datamosh.text", "Custom Text", "The glyphs' text with Custom text.", "DATAMOSH", 12)
            .visibleWhen<TextSetting> { glyphs.get() && glyphSet.get() == CorruptStyle.GlyphSet.CUSTOM },
    )

    override fun addLookTargets(out: MutableList<SliderSetting>) {
        out.add(jitter)
    }

    override fun passes(): Int = FxPass.TRANSLUCENT.bit()

    override fun renderPass(p: PlayerTrail, f: TrailFrame, pass: FxPass) {
        counting = p.self && !p.ghost && !f.preview
        band = bandHeight.getFloat().toDouble() * (if (p.isShot) p.scale * SHOT_BAND else 1.0f)
        if (counting) {
            drawnGlyphs = 0
            drawnBlocks = 0
            drawnBars = 0
        }
        val s = p.shape ?: return
        if (s.runs == 0) return
        val calm = Glitch.reduceFlashing()
        val t = f.now
        val g = bursts.at(t.toDouble(), glitchRate.getFloat().toDouble(), p.entityId * 977 + p.side * 31 + (if (p.ghost) 7 else 0), calm)
        val seed = bursts.seed
        val since = bursts.since
        if (counting) lastGlitch = g
        val cb = slotColor(channelB, 0.5f, f.colorTime) or 0xFF000000.toInt()
        val cg = slotColor(glyphColor, 0.5f, f.colorTime) or 0xFF000000.toInt()
        RenderState.translucent(false)
        for (k in 0 until s.runs) {
            val n = copyRun(p, f, k)
            if (n < 2) continue
            bars(p, f, n, t, g, seed, calm, cb, cg)
            if (scanlines.get()) scanlines(f, n, t, cg)
            if (glyphs.get() && !p.reduced && !p.ghost && k == s.runs - 1) glyph(f, n, since, seed, calm, cb, cg)
        }
    }

    private fun copyRun(p: PlayerTrail, f: TrailFrame, k: Int): Int {
        val n = fill(p, f, k, 1.0f, -1.0f, 0.0f)
        val s = p.shape!!
        val from = s.runStart[k]
        for (j in 0 until n) {
            PX[j] = Vfx.X[j]
            PY[j] = Vfx.Y[j]
            PZ[j] = Vfx.Z[j]
            PW[j] = Vfx.W[j]
            PA[j] = POINT_ALPHA[j]
            PC[j] = Vfx.C[j] or 0xFF000000.toInt()
            PL[j] = s.along[from + j]
        }
        return n
    }

    private fun bars(p: PlayerTrail, f: TrailFrame, n: Int, t: Double, g: Float, seed: Int, calm: Boolean, cb: Int, cg: Int) {
        var count = bars.getInt()
        if (p.reduced) count = (count + 1) / 2
        val jit = jitter.getFloat() / 100.0f
        val head = PL[n - 1].toDouble()
        val runLen = PL[0] - head
        if (runLen < 0.05) return
        val stepT = t * glitchRate.getFloat()
        val step = Math.floor(stepT).toInt()
        val ease = if (calm) Easing.smoothstep(0.55f, 1.0f, (stepT - Math.floor(stepT)).toFloat()) else 0.0f
        val slot = band / count
        for (i in 0 until count) {
            val yo = (0.5 - (i + 0.5) / count) * band
            val th = (slot * BAR_FILL * (0.75 + 0.5 * Rng.hash(i, 7))).toFloat()
            val h = stepped(i * 31, 11, step, ease)
            val back = stepped(i * 31, 17, step, ease)
            val len = runLen * (0.22 + 0.78 * h)
            val start = jit * 0.45 * back
            val shift = (g * jit) * (Rng.hash(seed, i * 3) - 0.5) * 0.9
            val lift = (g * jit) * (Rng.hash(seed, i * 3 + 1) - 0.5) * slot * 1.4
            val s0 = head + Math.max(0.0, start + shift)
            val s1 = Math.min(head + runLen, s0 + len)
            if (s1 - s0 < 0.04) continue
            val d = SPLIT * (1.0f + 1.5f * jit * g)
            val runs = 1 + ((if (calm) Rng.hash(i, 19) else stepped(i * 31, 19, step, 0.0f)) * 2.99f).toInt()
            var drawn = false
            var from = s0
            for (r in 0 until runs) {
                var to = s1
                var next = s1
                if (r < runs - 1) {
                    val cut = s0 + (s1 - s0) * (r + 0.3 + 0.4 * stepped(i * 31 + r * 7, 23, step, ease)) / runs
                    val gap = 0.05 + 0.15 * stepped(i * 31 + r * 7, 29, step, ease)
                    to = cut - gap * 0.5
                    next = cut + gap * 0.5
                }
                if (to - from > 0.03) {
                    val mix = if (r == 0) Rng.hash(i, 13) else Rng.hash(i * 5 + r, 13)
                    drawn = drawn or run(f, n, from, to, yo, lift, th, mix, cb, d)
                }
                from = next
            }
            if (!drawn) continue
            if (counting) ++drawnBars
            blocks(f, n, i, s0, s1, yo, lift, th, step, t, g, calm, cb, cg)
        }
    }

    private fun run(f: TrailFrame, n: Int, s0: Double, s1: Double, yo: Double, lift: Double, th: Float, mix: Float, cb: Int, d: Float): Boolean {
        val m = strip(n, s0, s1, yo, lift, th, mix, cb, 0, 1.0f)
        if (m < 2) return false
        TrailStrip.sides(0, m, 0, f.cam.posX, f.cam.posY, f.cam.posZ, 0.0f, null, 0)
        TrailStrip.draw(Textures.WHITE, 0, m, 1.0f, 0.0, 1.0f)
        System.arraycopy(CA, 0, Vfx.C, 0, m)
        TrailStrip.draw(Textures.WHITE, 0, m, d, -(0.5 + d * 0.5), 1.0f)
        System.arraycopy(CB, 0, Vfx.C, 0, m)
        TrailStrip.draw(Textures.WHITE, 0, m, d, 0.5 + d * 0.5, 1.0f)
        return true
    }

    private fun stepped(key: Int, salt: Int, step: Int, ease: Float): Float {
        val h = Rng.hash(key xor (step * -1640531535), salt)
        return if (ease <= 0.0f) h else h + (Rng.hash(key xor ((step + 1) * -1640531535), salt) - h) * ease
    }

    private fun blocks(
        f: TrailFrame, n: Int, i: Int, s0: Double, s1: Double, yo: Double, lift: Double, th: Float,
        step: Int, t: Double, g: Float, calm: Boolean, cb: Int, cg: Int,
    ) {
        val count = 1 + Math.round(2.0f * g)
        val flick = Math.floor(t * 9.0).toInt()
        for (b in 0 until count) {
            val key = i * 7 + b
            var vis = if (calm) 0.5f + 0.5f * Math.sin(t * 2.2 + key * 1.7).toFloat()
                else if (Rng.hash(key, flick) < 0.6f) 1.0f else 0.0f
            if (b > 0) vis *= g
            if (vis <= 0.02f) continue
            val bl = th * (2.0 + 2.0 * Rng.hash(key, 9))
            if (s1 - s0 < bl * 1.2) continue
            val at = s0 + (s1 - s0 - bl) * Rng.hash(key, step + 5)
            val off = lift + (Rng.hash(key, step + 6) - 0.5) * th * 0.6
            val core = if ((b and 1) == 0) cg else if (Rng.hash(key, 3) < 0.5f) CHANNEL_A else cb
            val m = strip(n, at, at + bl, yo, off, th * 1.5f, 0.0f, cb, core, vis)
            if (m < 2) continue
            TrailStrip.sides(0, m, 0, f.cam.posX, f.cam.posY, f.cam.posZ, 0.0f, null, 0)
            TrailStrip.draw(Textures.WHITE, 0, m, 1.0f, 0.0, 1.0f)
            if (counting) ++drawnBlocks
        }
    }

    private fun strip(n: Int, s0: Double, s1: Double, yo: Double, lift: Double, th: Float, mix: Float, cb: Int, flat: Int, alpha: Float): Int {
        var m = 0
        for (j in n - 1 downTo 1) {
            if (m >= 1022) break
            val a = PL[j].toDouble()
            val b = PL[j - 1].toDouble()
            if (b <= s0) continue
            if (a >= s1) break
            if (m == 0) {
                m = point(m, j, if (s0 > a) (s0 - a) / (b - a) else 0.0, s0, s1, yo, lift, th, mix, cb, flat, alpha)
            }
            if (b < s1) {
                m = point(m, j - 1, 0.0, s0, s1, yo, lift, th, mix, cb, flat, alpha)
                continue
            }
            m = point(m, j, (s1 - a) / (b - a), s0, s1, yo, lift, th, mix, cb, flat, alpha)
            break
        }
        return m
    }

    private fun point(m: Int, j: Int, w: Double, s0: Double, s1: Double, yo: Double, lift: Double, th: Float, mix: Float, cb: Int, flat: Int, alpha: Float): Int {
        val k = Math.max(0, j - 1)
        val wf = w.toFloat()
        val scale = PW[j] + (PW[k] - PW[j]) * wf
        val a = (PA[j] + (PA[k] - PA[j]) * wf) * alpha
        val along = PL[j] + (PL[k] - PL[j]) * w
        Vfx.X[m] = PX[j] + (PX[k] - PX[j]) * w
        Vfx.Y[m] = PY[j] + (PY[k] - PY[j]) * w + yo * scale + lift
        Vfx.Z[m] = PZ[j] + (PZ[k] - PZ[j]) * w
        Vfx.W[m] = th * scale
        val ca = ColorUtil.lerp(PC[j], PC[k], wf)
        if (flat != 0) {
            Vfx.C[m] = ColorUtil.mulAlpha(if (flat == CHANNEL_A) ca else flat, a)
        } else {
            val v = ((along - s0) / Math.max(1.0E-6, s1 - s0)).toFloat()
            var c = ColorUtil.lerp(ca, cb, mix)
            c = if (v < 0.25f) ColorUtil.lerp(c, -1, 0.5f * (0.25f - v) / 0.25f) else ColorUtil.shade(c, 1.0f - 0.55f * (v - 0.25f) / 0.75f)
            Vfx.C[m] = ColorUtil.mulAlpha(c or 0xFF000000.toInt(), a)
            CA[m] = ColorUtil.mulAlpha(ca, a * 0.8f)
            CB[m] = ColorUtil.mulAlpha(cb, a * 0.8f)
        }
        return m + 1
    }

    private fun scanlines(f: TrailFrame, n: Int, t: Double, cg: Int) {
        val speed = if (animSpeed == null) 1.0 else animSpeed.getFloat() / 100.0
        for (l in 0 until 2) {
            val q = t * speed / 1.6 + l * 0.5
            val pos = 0.5 - (q - Math.floor(q))
            val edge = Math.sin(Math.PI * (pos + 0.5)).toFloat()
            for (pass in 0 until 2) {
                val w = if (pass == 0) 0.09f else 0.016f
                val k = (if (pass == 0) 0.12f else 0.55f) * edge
                for (j in 0 until n) {
                    Vfx.X[j] = PX[j]
                    Vfx.Y[j] = PY[j] + pos * band * 1.05 * PW[j]
                    Vfx.Z[j] = PZ[j]
                    Vfx.W[j] = w
                    Vfx.C[j] = ColorUtil.mulAlpha(cg, PA[j] * k)
                }
                TrailStrip.sides(0, n, 0, f.cam.posX, f.cam.posY, f.cam.posZ, 0.0f, null, 0)
                TrailStrip.draw(if (pass == 0) Textures.LINE_GLOW else Textures.WHITE, 0, n, 1.0f, 0.0, 1.0f)
            }
        }
    }

    private fun glyph(f: TrailFrame, n: Int, since: Double, seed: Int, calm: Boolean, cb: Int, cg: Int) {
        if (since > GLYPH_SHOWS || Rng.hash(seed, 47) >= (if (glyphEveryBurstForTest) 1.0f else GLYPH_BURSTS)) return
        val a = if (calm) Easing.smoothstep(0.0f, 0.06f, since.toFloat()) * (1.0f - Easing.smoothstep(0.22f, 0.32f, since.toFloat())) else 1.0f
        val str = glyphText(seed)
        if (str.isNullOrEmpty() || a <= 0.01f) return
        val head = PL[n - 1].toDouble()
        val along = head + (PL[0] - head) * (0.15 + 0.55 * Rng.hash(seed, 41))
        var j = n - 1
        while (j > 1 && PL[j - 1] < along) --j
        val k = j - 1
        val diff = (PL[k] - PL[j]).toDouble()
        val w = if (diff > 1.0E-6) (along - PL[j]) / diff else 0.0
        val wf = Math.max(0.0, Math.min(1.0, w)).toFloat()
        val scale = PW[j] + (PW[k] - PW[j]) * wf
        val op = (PA[j] + (PA[k] - PA[j]) * wf) * a
        if (op <= 0.01f) return
        val gh = GLYPH_HEIGHT * scale
        val x = PX[j] + (PX[k] - PX[j]) * wf
        val z = PZ[j] + (PZ[k] - PZ[j]) * wf
        val y = PY[j] + (PY[k] - PY[j]) * wf + (Rng.hash(seed, 43) - 0.5) * band * 0.6 * scale
        val width = Glitch.textWidth(str) * gh
        plane.set(x, y, z, f.cam.rightX, f.cam.rightY, f.cam.rightZ, f.cam.upX, f.cam.upY, f.cam.upZ)
        val ca = ColorUtil.lerp(PC[j], PC[k], wf)
        plane.splitText(Glitch.atlas(), str, -width * 0.5, -gh * 0.3, gh, gh * 0.08, Glitch.alphaOf(ca, 0.7f * op), Glitch.alphaOf(cb, 0.7f * op), Glitch.alphaOf(cg, 0.95f * op))
        if (counting) ++drawnGlyphs
    }

    private fun glyphText(pick: Int): CharSequence? {
        val q = pick and Int.MAX_VALUE
        return when (glyphSet.get()) {
            CorruptStyle.GlyphSet.HEX -> {
                hexText.setLength(0)
                hexText.append('0').append('x').append(HEX_DIGITS[q % 16]).append(HEX_DIGITS[q / 16 % 16])
            }
            CorruptStyle.GlyphSet.BLOCKS -> BLOCKS[q % BLOCKS.size]
            CorruptStyle.GlyphSet.CUSTOM -> text.get()
            CorruptStyle.GlyphSet.ERRORS -> ERRORS[q % ERRORS.size]
        }
    }

    override fun stateForTest(): String = String.format(
        Locale.ROOT, "%d bar(s), band %.2f, jitter %.0f%%, %.1f glitches/s, scanlines %s, glyphs %s (%s); reduce flashing %s; glitch %.2f; drawn: %d bar(s), %d block(s), %d glyph(s)",
        bars.getInt(), bandHeight.getFloat(), jitter.getFloat(), glitchRate.getFloat(),
        if (scanlines.get()) "on" else "off", if (glyphs.get()) "on" else "off", glyphSet.get().displayName(),
        if (Glitch.reduceFlashing()) "on" else "off", lastGlitch, drawnBars, drawnBlocks, drawnGlyphs,
    )

    companion object {
        private const val MAX_BARS = 16
        private const val BAR_FILL = 0.8f
        private const val SHOT_BAND = 0.6f
        private const val SPLIT = 0.28f
        private const val GLYPH_SHOWS = 0.32
        private const val GLYPH_HEIGHT = 0.2
        private const val GLYPH_BURSTS = 0.45f
        private const val HEX_DIGITS = "0123456789ABCDEF"
        private const val CHANNEL_A = 1
        private val ERRORS = arrayOf("ERR", "NULL", "0xDEAD", "BAD DATA", "CRC", "EOF", "404", "I/O")
        private val BLOCKS = arrayOf("\u2588\u2593\u2592\u2591", "\u2592\u2591\u2593", "\u2593\u2588\u2591\u2592", "\u2591\u2592\u2593\u2588")
        private val PX = DoubleArray(1024)
        private val PY = DoubleArray(1024)
        private val PZ = DoubleArray(1024)
        private val PW = FloatArray(1024)
        private val PA = FloatArray(1024)
        private val PL = FloatArray(1024)
        private val PC = IntArray(1024)
        private val CA = IntArray(1024)
        private val CB = IntArray(1024)
    }
}
