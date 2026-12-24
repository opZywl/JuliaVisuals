/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.hit.styles

import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import xyz.zywl.visuals.fx.FxFrame
import xyz.zywl.visuals.fx.kit.Comic
import xyz.zywl.visuals.fx.kit.Halftone
import xyz.zywl.visuals.fx.pass.FxPass
import xyz.zywl.visuals.module.hit.HitEffectModule
import xyz.zywl.visuals.module.hit.HitFx
import xyz.zywl.visuals.module.hit.HitStyle
import xyz.zywl.visuals.module.hit.HitStyleBase
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.render.Textures
import xyz.zywl.visuals.render.Vfx
import xyz.zywl.visuals.setting.BooleanSetting
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.Displayable
import xyz.zywl.visuals.setting.EnumSetSetting
import xyz.zywl.visuals.setting.ModeSetting
import xyz.zywl.visuals.setting.SliderSetting
import xyz.zywl.visuals.setting.TextSetting

class PowStyle(module: HitEffectModule) : HitStyleBase(
    module,
    HitStyle.POW,
    0.55f,
    ColorSetting("pow.color", "Burst", "The balloon's fill (its dots a darker shade).", ColorSetting.Mode.STATIC, BURST, 0xFFFF8A3D.toInt(), 1.0),
) {
    init {
        signature(color, BURST)
    }

    @JvmField
    val lettering: ColorSetting = setting(
        ColorSetting("pow.lettering", "Lettering", "The word's letters.", ColorSetting.Mode.STATIC, LETTERING, WHITE, 1.0).secondary(),
    ).also { signature(it, LETTERING) }

    @JvmField
    val outline: ColorSetting = setting(
        ColorSetting("pow.outline", "Outline", "The outlines and the word's shadow.", ColorSetting.Mode.STATIC, INK, 0xFF2A1A4A.toInt(), 1.0).secondary(),
    ).also { signature(it, INK) }

    @JvmField
    val words: ModeSetting<Words> = setting(ModeSetting("pow.words", "Words", "A word from the list each hit, or always the list's first.", Words::class.java, Words.RANDOM))

    @JvmField
    val wordList: EnumSetSetting<Word> = setting(
        EnumSetSetting("pow.wordList", "Word List", "The words it says.", Word::class.java, false, Word.POW, Word.BAM, Word.WHAM, Word.SMACK, Word.BONK),
    )

    @JvmField
    val custom: TextSetting =
        setting(TextSetting("pow.custom", "Custom Words", "Your own words for the list, separated by commas, up to 8 characters each.", "", 72))

    @JvmField
    val shape: ModeSetting<Shape> =
        setting(ModeSetting("pow.shape", "Burst Shape", "The balloon's shape.", Shape::class.java, Shape.SPIKY).style(ModeSetting.Style.CHIPS))

    @JvmField
    val halftone: BooleanSetting = setting(BooleanSetting("pow.halftone", "Halftone", "Printed halftone dots in the balloon's shade.", true))

    @JvmField
    val actionLines: BooleanSetting = setting(BooleanSetting("pow.actionLines", "Action Lines", "Speed lines all round the balloon.", true))

    @JvmField
    val size: SliderSetting = look(setting(SliderSetting("pow.size", "Size", "How big the balloon and the word are.", 50.0, 150.0, 100.0, 5.0).unit("%")))

    @JvmField
    val fill: SliderSetting = setting(SliderSetting("pow.fill", "Fill Opacity", "How solid the balloon's fill is.", 40.0, 100.0, 85.0, 5.0).unit("%"))

    private val pool = ArrayList<String>()
    private var poolVersion = -1
    private var poolCustom: String? = null

    private fun pool(): List<String> {
        val c = custom.get()
        if (poolVersion != wordList.version() || c != poolCustom) {
            poolVersion = wordList.version()
            poolCustom = c
            pool.clear()
            for (w in Word.entries) {
                if (wordList.includes(w)) {
                    pool.add(w.displayName())
                }
            }
            for (part in c.split(',')) {
                val t = part.trim { it <= ' ' }
                if (t.isNotEmpty() && pool.size < Word.entries.size + MAX_CUSTOM) {
                    pool.add(t.take(MAX_WORD))
                }
            }
            if (pool.isEmpty()) {
                pool.add(Word.POW.displayName())
            }
            for (w in pool) {
                Comic.word(w)
            }
        }
        return pool
    }

    private fun wordOf(fx: HitFx): String {
        if (fx.crit) {
            return CRIT_WORDS[(hash(fx.seed, 3) * CRIT_WORDS.size).toInt() % CRIT_WORDS.size]
        }
        val list = pool()
        return if (words.get() == Words.ONE) list[0] else list[(hash(fx.seed, 5) * list.size).toInt() % list.size]
    }

    override fun start(fx: HitFx) {
        val word = wordOf(fx)
        fx.data = word
        Comic.word(word)
    }

    override fun passes(fx: HitFx): Int = FxPass.TRANSLUCENT.bit()

    override fun renderPass(fx: HitFx, f: FxFrame, pass: FxPass) {
        val p = fx.progress()
        val opacity = fx.alpha()
        val text = fx.data as? String
        if (opacity <= 0.003f || text == null) {
            return
        }
        val cam = Vfx.camera()
        val rx = cam.rightX
        val ry = cam.rightY
        val rz = cam.rightZ
        val ux = cam.upX
        val uy = cam.upY
        val uz = cam.upZ
        val s = scale(fx) * size.getFloat() / 100.0 * (if (fx.crit) 1.3 else 1.0)
        val nudge = 0.22 * s * fx.hit.side
        val x = f.rx(fx.ix() - fx.basis.fx * 0.3) + rx * nudge
        val y = f.ry(fx.iy() - fx.basis.fy * 0.3) + ry * nudge + uy * 0.05 * s
        val z = f.rz(fx.iz() - fx.basis.fz * 0.3) + rz * nudge
        val sw = if (fx.hit.screenSwipeX >= 0.0f) 1.0 else -1.0
        val rise = Easing.clamp01(p / POP)
        val bx: Double
        val by: Double
        if (p < POP) {
            val e = Easing.outBack(rise, 2.4f).toDouble()
            bx = e * (1.0 - 0.25 * sin(PI * rise))
            by = e * (1.0 + 0.3 * sin(PI * rise))
        } else if (p < HOLD) {
            val wob = 0.04 * exp(-(p - POP) * 18.0) * sin((p - POP) * 60.0)
            bx = 1.0 + wob
            by = 1.0 - wob
        } else {
            val out = Easing.clamp01((p - HOLD) / (1.0f - HOLD))
            if (out < 0.45f) {
                val q = Easing.outCubic(out / 0.45f).toDouble()
                bx = 1.0 + 0.35 * q
                by = 1.0 - 0.55 * q
            } else {
                val q = Easing.inCubic((out - 0.45f) / 0.55f).toDouble()
                bx = 1.35 * (1.0 + 0.3 * q) * (1.0 - q)
                by = 0.45 * (1.0 - q)
            }
        }
        val w = 0.95 * s * bx
        val h = 0.8 * s * by
        if (w <= 0.001 || h <= 0.001) {
            return
        }
        val burst = color.getColor(0.5f)
        val line = outline.getColor(0.5f)
        val fillCol = ColorUtil.mulAlpha(burst, opacity * fill.getFloat() / 100.0f)
        val dots = ColorUtil.mulAlpha(ColorUtil.shade(burst, 0.7f), opacity)
        val lineCol = ColorUtil.mulAlpha(line, opacity)
        val variant = (hash(fx.seed, 7) * 4.0).toInt() % 4
        val turn = sw * Math.toRadians(-6.0)
        if (actionLines.get() && p < HOLD + 0.1f) {
            val la = opacity * Easing.clamp01(rise * 2.0f) * (1.0f - Easing.smoothstep(HOLD - 0.05f, HOLD + 0.1f, p))
            Comic.actionLines(x, y, z, rx, ry, rz, ux, uy, uz, 0.56 * s, 0.86 * s, 12, fx.seed, 0.018 * s, ColorUtil.mulAlpha(line, la))
        }
        val kind = shape.get().kit
        if (fx.crit) {
            Comic.balloon(kind, variant, x, y, z, rx, ry, rz, ux, uy, uz, w * 1.14, h * 1.14, turn, ColorUtil.mulAlpha(WHITE, opacity), 0, false, lineCol, 1.6f)
        }
        Comic.balloon(kind, variant, x, y, z, rx, ry, rz, ux, uy, uz, w, h, turn, fillCol, dots, halftone.get(), lineCol, 1.4f)
        if (p >= WORD_IN) {
            val word = Comic.word(text)
            val slam = Easing.clamp01((p - WORD_IN) / (SLAM - WORD_IN))
            val grow = 1.0 + 1.2 * (1.0 - Easing.outCubic(slam))
            val shake = if (p < SHAKE) 0.035 * s * exp(-(p - SLAM) * 9.0) * max(0.0, Math.signum(p - SLAM).toDouble()) else 0.0
            val sx = shake * sin(p * 210.0 + fx.seed)
            val sy = shake * cos(p * 170.0 + fx.seed * 0.7)
            val wordH = 0.3 * s * grow * min(bx, 1.2) * min(by * 1.2, 1.0)
            val tilt = sw * Math.toRadians(-11.0) + (if (p < SHAKE) Math.toRadians(4.0) * sin(p * 90.0) * exp(-(p - SLAM) * 8.0) else 0.0)
            val wa = opacity * Easing.clamp01(slam * 3.0f)
            Comic.lettering(
                word, x + rx * sx + ux * sy, y + ry * sx + uy * sy, z + rz * sx + uz * sy, rx, ry, rz, ux, uy, uz, wordH, tilt,
                ColorUtil.mulAlpha(lettering.getColor(0.5f), wa), ColorUtil.mulAlpha(line, wa), 1.0f,
            )
        }
        if (fx.crit) {
            stars(x, y, z, rx, ry, rz, ux, uy, uz, s, p, opacity, burst, line)
        }
    }

    private fun stars(
        x: Double, y: Double, z: Double, rx: Double, ry: Double, rz: Double, ux: Double, uy: Double, uz: Double, s: Double, p: Float, opacity: Float,
        fillColor: Int, lineColor: Int,
    ) {
        val t = Easing.clamp01((p - POP) / (1.0f - POP))
        if (t <= 0.0f) {
            return
        }
        for (k in 0 until 2) {
            val side = if (k == 0) -1.0 else 1.0
            val d = s * (0.5 + 0.45 * Easing.outCubic(t))
            val up = s * (0.3 + 0.45 * t - 0.6 * t * t)
            val px = x + rx * side * d + ux * up
            val py = y + ry * side * d + uy * up
            val pz = z + rz * side * d + uz * up
            val spinA = (side * t * 9.0).toFloat()
            val size = 0.2 * s * (1.0 - 0.4 * t)
            val a = opacity * (1.0f - Easing.smoothstep(0.6f, 1.0f, t))
            Vfx.sprite(Textures.STAR, px, py, pz, size * 1.28, spinA, ColorUtil.mulAlpha(lineColor, a))
            Vfx.sprite(Textures.STAR, px, py, pz, size, spinA, ColorUtil.mulAlpha(fillColor, a))
        }
    }

    override fun stateForTest(fx: HitFx): String? {
        val p = fx.progress()
        val phase = when {
            p < POP -> "popping in"
            p < SLAM -> "the word slams in"
            p < SHAKE -> "shaking"
            p < HOLD -> "holding"
            else -> "popping away"
        }
        val w = (fx.data as? String)?.let { Comic.word(it) }
        return String.format(
            Locale.ROOT,
            "%s: \"%s\" (%s), %s, halftone %s, %d word(s) to pick from",
            phase,
            fx.data,
            if (w == null) "none" else if (w.ready()) "ready" else "painting",
            shape.get().displayName(),
            if (Halftone.usable()) "shader" else "printed",
            pool().size,
        )
    }

    enum class Words(private val label: String, private val details: String) : Displayable {
        RANDOM("Random from the list", "A word from the list each hit"),
        ONE("One word", "Always the list's first word"),
        ;

        override fun displayName(): String = label

        override fun description(): String = details
    }

    enum class Word(private val text: String) : Displayable {
        POW("POW!"),
        BAM("BAM!"),
        WHAM("WHAM!"),
        SMACK("SMACK!"),
        BONK("BONK!"),
        ;

        override fun displayName(): String = text

        override fun description(): String = ""
    }

    enum class Shape(private val label: String, private val details: String, internal val kit: Int) : Displayable {
        SPIKY("Spiky", "A jagged starburst", 0),
        CLOUD("Cloud", "A puffy cloud", 1),
        ROUND("Round", "A round balloon", 2),
        ;

        override fun displayName(): String = label

        override fun description(): String = details
    }

    private companion object {
        private const val POP = 0.14545454f
        private const val SLAM = 0.25454545f
        private const val SHAKE = 0.5272727f
        private const val HOLD = 0.7090909f
        private const val WORD_IN = 0.087272726f
        private const val MAX_CUSTOM = 8
        private const val MAX_WORD = 8
        private const val BURST = 0xFFFFD23F.toInt()
        private const val LETTERING = 0xFFE63946.toInt()
        private const val INK = 0xFF111111.toInt()
        private const val WHITE = 0xFFFFFFFF.toInt()
        private val CRIT_WORDS = arrayOf("KAPOW!", "KRAK!")

        private fun hash(a: Int, b: Int): Double {
            var h = (a * 668265261) xor ((b + 374761393) * -1640531535)
            h = h xor (h ushr 15)
            h *= -2048144789
            h = h xor (h ushr 13)
            return (h ushr 8).toDouble() / 1.6777216E7
        }
    }
}
