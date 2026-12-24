/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.targetaura.effects

import xyz.zywl.visuals.fx.kit.Glitch
import xyz.zywl.visuals.fx.pass.FxPass
import xyz.zywl.visuals.module.targetaura.AuraEffect
import xyz.zywl.visuals.module.targetaura.EffectContext
import xyz.zywl.visuals.module.targetaura.EffectType
import xyz.zywl.visuals.module.targetaura.TargetAuraModule
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.render.Textures
import xyz.zywl.visuals.render.Vfx
import xyz.zywl.visuals.setting.BooleanSetting
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.Displayable
import xyz.zywl.visuals.setting.ModeSetting
import xyz.zywl.visuals.setting.SliderSetting
import xyz.zywl.visuals.setting.TextSetting

class GlitchFrameEffect(module: TargetAuraModule) : AuraEffect(
    module, EffectType.GLITCH_FRAME, "glitchframe",
    ColorSetting("glitchframe.color", "Channel A", "The first color channel of the split.", ColorSetting.Mode.STATIC, -54314, -29976, 1.0),
    true
) {
    @JvmField val channelB: ColorSetting = setting(ColorSetting(
        "glitchframe.channelB", "Channel B", "The second color channel of the split.", ColorSetting.Mode.STATIC, -16718337, -7670529, 1.0
    ).secondary())
    @JvmField val glyphColor: ColorSetting = setting(ColorSetting(
        "glitchframe.glyph", "Glyphs and Frame", "The frame's lines and the error fragments.", ColorSetting.Mode.STATIC, -657931, -1, 1.0
    ))

    init {
        signature(channelB, -16718337)
        signature(glyphColor, -657931)
    }

    @JvmField val amount: SliderSetting = look(setting(SliderSetting(
        "glitchframe.amount", "Glitch Intensity", "How much a burst corrupts the frame.", 0.0, 100.0, 60.0, 5.0
    ).unit("%")))
    @JvmField val rate: SliderSetting = look(setting(SliderSetting(
        "glitchframe.rate", "Glitch Rate", "Bursts a second (at most 2 with Reduce Flashing).", 0.5, 6.0, 2.0, 0.5
    ).unit("/s")))
    @JvmField val split: SliderSetting = setting(SliderSetting(
        "glitchframe.split", "Split Distance", "How far the color channels split apart.", 0.0, 100.0, 50.0, 5.0
    ).unit("%"))
    @JvmField val scanlines: BooleanSetting = setting(BooleanSetting(
        "glitchframe.scanlines", "Scanlines", "Bands of scanlines drifting down the frame.", true
    ))
    @JvmField val pixelSort: BooleanSetting = setting(BooleanSetting(
        "glitchframe.pixelSort", "Pixel Sort", "Blocky streaks dripping down in a burst.", true
    ))
    @JvmField val glyphs: BooleanSetting = setting(BooleanSetting(
        "glitchframe.glyphs", "Glyphs", "Error fragments flickering at the edges.", true
    ))
    @JvmField val glyphSet: ModeSetting<GlyphSet> = setting(ModeSetting(
        "glitchframe.glyphSet", "Glyph Set", "What the fragments say.", GlyphSet::class.java, GlyphSet.ERRORS
    ).style(ModeSetting.Style.CHIPS).visibleWhen<ModeSetting<GlyphSet>> { glyphs.get() })
    @JvmField val text: TextSetting = setting(TextSetting(
        "glitchframe.text", "Custom Text", "Your own fragment (up to 12 characters).", "GG", 12
    ).visibleWhen<TextSetting> { glyphs.get() && glyphSet.get() == GlyphSet.CUSTOM })
    @JvmField val frame: ModeSetting<Frame> = setting(ModeSetting(
        "glitchframe.frame", "Frame", "Corner brackets, a whole rectangle, or no frame lines.", Frame::class.java, Frame.BRACKETS
    ))

    private val plane = Glitch.Plane()
    private var hw = 0.0
    private var hh = 0.0
    private val bursts = Glitch.Bursts()
    private var burst = 0.0f
    private var flash = 0.0f
    private val hexText = StringBuilder(4)

    override fun render(c: EffectContext, pass: FxPass?) {
        val alpha = intensity(c)
        if (alpha <= 0.003f) return
        if (pass == FxPass.TRANSLUCENT) {
            layout(c)
            draw(c, alpha)
        } else if (pass == FxPass.GLOW) {
            layout(c)
            dot(c, alpha)
        }
    }

    private fun layout(c: EffectContext) {
        val s = size(c).toDouble()
        val cam = c.cam ?: Vfx.camera()
        val top = c.y + c.height.toDouble() + 0.2 * s
        val bottom = c.y + 0.06
        val cy = (top + bottom) * 0.5
        hw = (c.width.toDouble() * 0.5 + 0.28) * s
        hh = (top - bottom) * 0.5
        hh = Math.min(hh, (cy - c.groundY - 0.05) / Math.max(0.25, cam.upY))
        plane.set(
            c.x + cam.forwardX * BEHIND, cy + cam.forwardY * BEHIND, c.z + cam.forwardZ * BEHIND,
            cam.rightX, cam.rightY, cam.rightZ, cam.upX, cam.upY, cam.upZ
        )
        val t = c.time
        val reduce = Glitch.reduceFlashing()
        flash = 0.0f
        burst = bursts.at(t, (rate.getFloat() * speed()).toDouble(), c.seed, reduce)
        if (t < 0.24) {
            val intro = 1.0f - Easing.smoothstep(0.16f, 0.24f, t.toFloat())
            if (intro > burst) {
                burst = intro
                bursts.seed = c.seed
                bursts.since = t
            }
        }
        if (!reduce && burst > 0.0f && bursts.since < 0.035) {
            flash = (1.0 - bursts.since / 0.035).toFloat()
        }
        burst *= amount.getFloat() / 100.0f
    }

    fun burstsForTest(): String =
        Glitch.Bursts().countForTest((rate.getFloat() * speed()).toDouble(), Glitch.reduceFlashing())

    private fun draw(c: EffectContext, alpha: Float) {
        val t = c.time
        val reduce = Glitch.reduceFlashing()
        val open = Easing.outExpo(Easing.clamp01((t / 0.18).toFloat()))
        val out = c.outro
        val squash = Glitch.crtHeight(out)
        val narrow = Glitch.crtWidth(out)
        val h = hh * Math.max(0.0, (open * squash).toDouble())
        val w = hw * narrow.toDouble()
        val inside = alpha * Easing.clamp01(squash * 1.5f - 0.2f)
        val ca = color(c, 0.5f)
        val cb = channelB.getColor(0.5f)
        val cg = glyphColor.getColor(0.5f)
        val d = (0.004 + 0.05 * split.getFloat().toDouble() / 100.0) * (0.35 + 0.65 * burst.toDouble()) * size(c).toDouble()
        val peak = if (reduce) 0.6f else 0.92f
        val introLine = Math.max(0.0, 1.0 - t / 0.14).toFloat() * (if (reduce) 0.55f else 1.0f)
        if (introLine > 0.0f || out > 0.55f) {
            val lh = 0.013499999999999998
            val la = if (out > 0.55f) alpha * (1.0f - Easing.clamp01((out - 0.85f) / 0.15f)) else alpha * introLine
            plane.splitRect(-w, -lh, w, lh, d * 0.5, Glitch.alphaOf(ca, la * 0.7f), Glitch.alphaOf(cb, la * 0.7f), Glitch.alphaOf(cg, la))
            if (out > 0.55f) return
        }
        if (h <= LINE) return
        if (flash > 0.0f) {
            plane.rect(-w, -h, w, h, Glitch.alphaOf(cg, inside * 0.16f * flash))
        }
        if (scanlines.get()) {
            Glitch.scanlines(plane, t, speed().toDouble(), w, h, inside, burst, cg, ca, cb)
        }
        frameLines(w, h, d, inside, ca, cb, cg, peak)
        if (burst > 0.01f) {
            Glitch.blocks(plane, bursts.seed, burst, w, h, d, inside, ca, cb, cg, peak)
        }
        if (pixelSort.get()) {
            val k = Math.max(burst, Math.max(0.0, 1.0 - bursts.since / 0.7).toFloat() * 0.7f * amount.getFloat() / 100.0f)
            Glitch.streaks(plane, bursts.seed, k, STREAKS, w, h, h, inside, ca, cb, cg)
        }
        if (glyphs.get()) {
            fragments(c, t, w, h, d, inside, ca, cb, cg, reduce)
        }
    }

    private fun frameLines(w: Double, h: Double, d: Double, a: Float, ca: Int, cb: Int, cg: Int, peak: Float) {
        val f = frame.get()
        if (f == Frame.NONE) return
        val th = 0.009
        val channelA = Glitch.alphaOf(ca, a * 0.8f)
        val channelB = Glitch.alphaOf(cb, a * 0.8f)
        val glyph = Glitch.alphaOf(cg, a * peak)
        val brackets = f == Frame.BRACKETS
        val arm = Math.min(w, h) * 0.38
        for (side in 0 until 4) {
            val horizontal = side < 2
            val sign = if ((side and 1) == 0) 1.0 else -1.0
            val len = if (horizontal) 2.0 * w else 2.0 * h
            val pieces = if (brackets) 2 else 4
            for (p in 0 until pieces) {
                val s0: Double
                val s1: Double
                if (brackets) {
                    s0 = if (p == 0) -len / 2.0 else len / 2.0 - arm
                    s1 = if (p == 0) -len / 2.0 + arm else len / 2.0
                } else {
                    s0 = -len / 2.0 + len * p.toDouble() / pieces.toDouble()
                    s1 = -len / 2.0 + len * (p + 1).toDouble() / pieces.toDouble()
                }
                val jump = if (burst > 0.01f && Glitch.hash(bursts.seed + side * 7, p).toDouble() < 0.5) {
                    (Glitch.hash(bursts.seed + side * 7, p + 11).toDouble() - 0.5) * 0.55 * burst.toDouble()
                } else {
                    0.0
                }
                if (horizontal) {
                    val v = sign * h
                    plane.splitRect(s0 + jump, v - th, s1 + jump, v + th, d, channelA, channelB, glyph)
                } else {
                    val u = sign * w
                    plane.splitRect(u - th + jump, s0, u + th + jump, s1, d, channelA, channelB, glyph)
                }
            }
        }
    }

    private fun fragments(
        c: EffectContext, t: Double, w: Double, h: Double, d: Double, a: Float, ca: Int, cb: Int, cg: Int, reduce: Boolean
    ) {
        val tex = Glitch.atlas()
        val gh = 0.14 * size(c).toDouble()
        val set = glyphSet.get()
        for (slot in 0 until SLOTS) {
            val period = 0.35 + 0.3 * Glitch.hash(slot, 3).toDouble()
            val tick = Math.floor((t * speed().toDouble() + Glitch.hash(slot, 5).toDouble() * period) / period).toLong()
            val on = when {
                burst > 0.2f -> 1.0f
                reduce -> 0.35f + 0.35f * (0.5 + 0.5 * Math.sin(t * 2.2 + slot.toDouble() * 1.7)).toFloat()
                Glitch.hash(tick.toInt(), slot + 31) < 0.6f -> 1.0f
                else -> 0.0f
            }
            if (on <= 0.0f) continue
            val s = when (set) {
                GlyphSet.HEX -> hexBytes(tick.toInt() * 7 + slot)
                GlyphSet.BLOCKS -> BLOCKS[((tick + slot.toLong()) % BLOCKS.size.toLong()).toInt()]
                GlyphSet.CUSTOM -> text.get()
                GlyphSet.ERRORS -> ERRORS[((tick + slot.toLong()) % ERRORS.size.toLong()).toInt()]
            }
            if (s.isEmpty()) continue
            val width = Glitch.textWidth(s) * gh
            val startU: Double
            val v: Double
            when (slot) {
                0 -> {
                    startU = -w
                    v = h + gh * 0.45
                }
                1 -> {
                    startU = w + 0.05
                    v = h * 0.55
                }
                2 -> {
                    startU = -w - 0.05 - width
                    v = -h * 0.35
                }
                else -> {
                    startU = w + 0.05
                    v = -h + gh * 0.3
                }
            }
            val jitter = if (burst > 0.2f) (Glitch.hash(bursts.seed + slot, 17).toDouble() - 0.5) * 0.08 else 0.0
            val ga = a * on
            plane.splitText(
                tex, s, startU + jitter, v, gh, d,
                Glitch.alphaOf(ca, ga * 0.7f), Glitch.alphaOf(cb, ga * 0.7f), Glitch.alphaOf(cg, ga * 0.95f)
            )
        }
    }

    private fun hexBytes(seed: Int): CharSequence {
        hexText.setLength(0)
        hexText.append('0').append('x')
            .append(HEX_DIGITS[(Glitch.hash(seed, 1) * 16.0f).toInt()])
            .append(HEX_DIGITS[(Glitch.hash(seed, 2) * 16.0f).toInt()])
        return hexText
    }

    private fun dot(c: EffectContext, alpha: Float) {
        val out = c.outro
        val cg = glyphColor.getColor(0.5f)
        if (out > 0.75f) {
            val k = intensity.getFloat() / 100.0f * Glitch.crtDot(out)
            Vfx.sprite(
                Textures.SPARK, plane.ox, plane.oy, plane.oz, (0.12f * size(c)).toDouble(), 0.0f,
                ColorUtil.mulAlpha(ColorUtil.core(cg), k)
            )
            Vfx.sprite(
                Textures.GLOW, plane.ox, plane.oy, plane.oz, (0.3f * size(c)).toDouble(), 0.0f,
                ColorUtil.mulAlpha(cg, 0.35f * k)
            )
        } else if (c.time < 0.12 && !Glitch.reduceFlashing()) {
            val k = 1.0f - Easing.clamp01((c.time / 0.12).toFloat())
            Vfx.sprite(
                Textures.GLOW, plane.ox, plane.oy, plane.oz, (hw * 2.4).toFloat().toDouble(), 0.0f,
                ColorUtil.mulAlpha(cg, 0.25f * alpha * k)
            )
        }
    }

    enum class GlyphSet(private val displayName: String, private val description: String) : Displayable {
        ERRORS("Errors", "ERR, 0x7F, NULL"),
        HEX("Hex", "Hex bytes"),
        BLOCKS("Blocks", "Shade blocks"),
        CUSTOM("Custom text", "Your own text (up to 12 characters)");

        override fun displayName(): String = displayName

        override fun description(): String = description
    }

    enum class Frame(private val displayName: String, private val description: String) : Displayable {
        BRACKETS("Brackets", "Four corner brackets"),
        FULL("Full frame", "A whole rectangle"),
        NONE("None", "No frame lines");

        override fun displayName(): String = displayName

        override fun description(): String = description
    }

    private companion object {
        val ERRORS = arrayOf("ERR", "0x7F", "NULL", "▓▒░")
        val BLOCKS = arrayOf("▓▒░", "░▒▓", "█▓▒", "▒▒░")
        const val HEX_DIGITS = "0123456789ABCDEF"
        const val SLOTS = 4
        const val LINE = 0.018
        const val BEHIND = 0.06
        const val STREAKS = 7
    }
}
