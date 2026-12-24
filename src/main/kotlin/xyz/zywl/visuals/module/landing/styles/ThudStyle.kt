/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.landing.styles

import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import net.minecraft.client.Minecraft
import xyz.zywl.visuals.fx.FxFrame
import xyz.zywl.visuals.fx.Ground
import xyz.zywl.visuals.fx.kit.Comic
import xyz.zywl.visuals.fx.kit.Halftone
import xyz.zywl.visuals.fx.look.NearCamera
import xyz.zywl.visuals.fx.pass.FxPass
import xyz.zywl.visuals.module.landing.LandingFx
import xyz.zywl.visuals.module.landing.LandingImpactModule
import xyz.zywl.visuals.module.landing.LandingStyle
import xyz.zywl.visuals.module.landing.LandingStyleBase
import xyz.zywl.visuals.render.Camera
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.render.RenderState
import xyz.zywl.visuals.render.Textures
import xyz.zywl.visuals.render.Vfx
import xyz.zywl.visuals.setting.BooleanSetting
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.Displayable
import xyz.zywl.visuals.setting.EnumSetSetting
import xyz.zywl.visuals.setting.ModeSetting
import xyz.zywl.visuals.setting.SliderSetting
import xyz.zywl.visuals.setting.TextSetting

class ThudStyle(module: LandingImpactModule) : LandingStyleBase(
    module,
    LandingStyle.THUD,
    END,
    2.0f,
    ColorSetting("thud.color", "Burst", "The splat's fill (its dots a darker shade).", ColorSetting.Mode.STATIC, BURST, 0xFFFF8A3D.toInt(), 1.0),
) {
    init {
        signature(color, BURST)
    }

    @JvmField
    val lettering: ColorSetting = setting(
        ColorSetting("thud.lettering", "Lettering", "The word's letters.", ColorSetting.Mode.STATIC, LETTERING, WHITE, 1.0).secondary(),
    ).also { signature(it, LETTERING) }

    @JvmField
    val outline: ColorSetting = setting(
        ColorSetting("thud.outline", "Outline", "The outlines and the word's shadow.", ColorSetting.Mode.STATIC, INK, 0xFF2A1A4A.toInt(), 1.0).secondary(),
    ).also { signature(it, INK) }

    @JvmField
    val words: ModeSetting<Words> =
        setting(ModeSetting("thud.words", "Words", "A word from the list each landing, or always the list's first.", Words::class.java, Words.RANDOM))

    @JvmField
    val wordList: EnumSetSetting<Word> = setting(EnumSetSetting("thud.wordList", "Word List", "The words it says.", Word::class.java, false, Word.THUD, Word.WHUMP))

    @JvmField
    val custom: TextSetting =
        setting(TextSetting("thud.custom", "Custom Words", "Your own words for the list, separated by commas, up to 8 characters each.", "", 72))

    @JvmField
    val wordInFirstPerson: BooleanSetting = setting(
        BooleanSetting("thud.wordFirstPerson", "Word In First Person", "Show the word for your own landings while you look through your own eyes.", false),
    )

    @JvmField
    val halftone: BooleanSetting = setting(BooleanSetting("thud.halftone", "Halftone", "Printed halftone dots in the splat's shade.", true))

    @JvmField
    val puffs: BooleanSetting = setting(BooleanSetting("thud.puffs", "Puffs", "Two comic puffs pop out to the sides.", true))

    @JvmField
    val size: SliderSetting = look(setting(SliderSetting("thud.size", "Size", "How big the splat and the word are.", 50.0, 150.0, 100.0, 5.0).unit("%")))

    private val pool = ArrayList<String>()
    private var poolVersion = -1
    private var poolCustom: String? = null
    private val uv = FloatArray(4)
    private val ws = DoubleArray(2)

    override fun passes(fx: LandingFx): Int = FxPass.TRANSLUCENT.bit()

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
                pool.add(Word.THUD.displayName())
            }
            for (w in pool) {
                Comic.word(w)
            }
        }
        return pool
    }

    override fun start(fx: LandingFx) {
        val s = State()
        s.jump = fx.land.jump
        s.scale = (size.getFloat() / 100.0f * fx.size).toDouble()
        s.turn = fx.rand(1) * TWO_PI
        s.variant = (fx.rand(2) * 4.0f).toInt()
        s.seed = fx.seed
        s.word = if (s.jump) {
            JUMP_WORD
        } else {
            val list = pool()
            when {
                words.get() == Words.RANDOM && fx.land.fallHeight >= 5.0f -> BIG_WORD
                words.get() == Words.ONE -> list[0]
                else -> list[(fx.rand(3) * list.size).toInt() % list.size]
            }
        }
        Comic.word(s.word)
        val mc = Minecraft.getMinecraft()
        val firstPerson = fx.land.self && mc.gameSettings.thirdPersonView == 0 && !fx.preview
        s.showWord = !firstPerson || wordInFirstPerson.get()
        val eye = mc.renderViewEntity
        if (firstPerson && s.showWord && eye != null) {
            val look = eye.getLook(1.0f)
            val flat = sqrt(look.xCoord * look.xCoord + look.zCoord * look.zCoord)
            val rx = if (flat > 0.001) -look.zCoord / flat else 1.0
            val rz = if (flat > 0.001) look.xCoord / flat else 0.0
            s.ahead = true
            s.wx = fx.x() + look.xCoord * AHEAD + rx * 0.45
            s.wz = fx.z() + look.zCoord * AHEAD + rz * 0.45
            s.wy = max(fx.y() + 0.65, fx.y() + eye.eyeHeight + look.yCoord * AHEAD + 0.1)
        }
        fx.data = s
    }

    override fun renderPass(fx: LandingFx, f: FxFrame, pass: FxPass) {
        val s = fx.data as State? ?: return
        val cam = Vfx.camera()
        val opacity = fx.alpha()
        val burst = color.getColor(0.5f) or OPAQUE
        val line = outline.getColor(0.5f) or OPAQUE
        val dots = ColorUtil.shade(burst, 0.62f) or OPAQUE
        val k = splat(fx)
        RenderState.translucent(false)
        if (!s.jump && k > 0.01) {
            RenderState.decal(true)
            try {
                splatDecal(fx, f, s, k, burst, dots, line, opacity)
                lines(fx, f, s, k, line, opacity)
            } finally {
                RenderState.decal(false)
            }
        }
        if (puffs.get() && k > 0.01 && (!fx.lod || s.jump)) {
            puffPair(fx, f, s, cam, k, line, opacity)
        }
        if (s.showWord) {
            word(fx, f, s, cam, line, opacity)
        }
        RenderState.translucent(true)
    }

    private fun splatDecal(fx: LandingFx, f: FxFrame, s: State, k: Double, fill: Int, dots: Int, line: Int, opacity: Float) {
        Comic.balloonCell(0, s.variant, uv)
        val half = 0.85 * s.scale * k
        val a = ColorUtil.mulAlpha(fill, opacity * 0.95f)
        if (Halftone.usable()) {
            Vfx.flush()
            val period = max(3.0f, Minecraft.getMinecraft().displayHeight / 180.0f)
            Halftone.begin(period, if (halftone.get()) dots else 0, 1.0f)
            try {
                balloon(fx, f, s, Comic.balloonShade(), half, a)
                Vfx.flush()
            } finally {
                Halftone.end()
            }
        } else {
            balloon(fx, f, s, if (halftone.get()) Comic.balloonFill() else Comic.balloonShade(), half, a)
        }
        balloon(fx, f, s, Comic.balloonOutline(), half, ColorUtil.mulAlpha(line, opacity))
    }

    private fun balloon(fx: LandingFx, f: FxFrame, s: State, tex: Int, half: Double, col: Int) {
        Ground.decal(f, fx.ground, tex, uv[0], uv[1], uv[2], uv[3], fx.x(), fx.z(), half, s.turn, col, 6)
    }

    private fun lines(fx: LandingFx, f: FxFrame, s: State, k: Double, line: Int, opacity: Float) {
        val inner = 0.935 * s.scale * min(1.0, k)
        val outer = SPLAT_W * (0.8 + 0.55 * k) * s.scale
        val col = ColorUtil.mulAlpha(line, opacity)
        for (i in 0 until LINES) {
            val a = s.turn + TWO_PI * (i + 0.5 * fx.rand(50 + i)) / LINES
            val ca = cos(a)
            val sa = sin(a)
            val r0 = inner * (0.95 + 0.2 * fx.rand(70 + i))
            val r1 = outer * (0.8 + 0.3 * fx.rand(90 + i))
            val w = 0.07 * s.scale * (0.7 + 0.6 * fx.rand(110 + i))
            val n = Ground.linePoints(f, fx.ground, 0, fx.x() + ca * r0, fx.z() + sa * r0, fx.x() + ca * r1, fx.z() + sa * r1, w, col, col, LINE_POINTS - 1)
            for (j in 0 until n) {
                Vfx.W[j] = (w * (if (j == 0) 0.05 else j.toDouble() / (n - 1))).toFloat()
            }
            Vfx.flatRibbon(Textures.LINE_CORE, 0, n)
        }
    }

    private fun puffPair(fx: LandingFx, f: FxFrame, s: State, cam: Camera, k: Double, line: Int, opacity: Float) {
        val side = (if (s.jump) 0.5 else 0.95) * s.scale * min(1.0, k)
        val w = (if (s.jump) 0.5 else 0.75) * s.scale * k
        val h = w * 0.62
        for (d in -1..1 step 2) {
            val x = fx.x() + cam.rightX * side * d
            val z = fx.z() + cam.rightZ * side * d
            val y = Ground.y(fx.ground, x, z) + h * 0.42
            val rx = f.rx(x)
            val ry = f.ry(y)
            val rz = f.rz(z)
            val a = opacity * NearCamera.fade(cam, rx, ry, rz)
            Comic.puff(
                s.seed + d, rx, ry, rz, cam.rightX, cam.rightY, cam.rightZ, cam.upX, cam.upY, cam.upZ,
                w, h, d * 0.15, ColorUtil.mulAlpha(WHITE, a), ColorUtil.mulAlpha(line, a), 1.0f,
            )
        }
    }

    private fun word(fx: LandingFx, f: FxFrame, s: State, cam: Camera, line: Int, opacity: Float) {
        val w = Comic.word(s.word)
        wordScale(fx, ws)
        if (!w.ready() || ws[0] <= 0.01 || ws[1] <= 0.01) {
            return
        }
        val h = WORD_H * s.scale * (if (s.jump) 0.6 else 1.0)
        val x: Double
        val y: Double
        val z: Double
        if (s.ahead) {
            x = s.wx
            y = s.wy
            z = s.wz
        } else {
            x = fx.x() + cam.rightX * BESIDE * s.scale
            y = fx.y() + (if (s.jump) 0.7 else 1.35) * sqrt(s.scale)
            z = fx.z() + cam.rightZ * BESIDE * s.scale
        }
        val rx = f.rx(x)
        val ry = f.ry(y)
        val rz = f.rz(z)
        val a = opacity * NearCamera.fade(cam, rx, ry, rz)
        if (a <= 0.003f) {
            return
        }
        val letters = ColorUtil.mulAlpha(lettering.getColor(0.5f) or OPAQUE, a)
        val sx = ws[0]
        val sy = ws[1]
        Comic.lettering(
            w, rx, ry, rz, cam.rightX * sx, cam.rightY * sx, cam.rightZ * sx, cam.upX * sy, cam.upY * sy, cam.upZ * sy,
            h, -0.12, letters, ColorUtil.mulAlpha(line, a), 1.2f,
        )
    }

    override fun stateForTest(fx: LandingFx): String? {
        val s = fx.data as State? ?: return null
        val t = fx.styleTime()
        val phase = when {
            t < SPLAT -> "splat"
            t < WORD -> "the word popping up"
            t < HOLD -> "holding"
            t < END -> "popping away"
            else -> "gone"
        }
        val w = Comic.word(s.word)
        val where = when {
            !s.showWord -> ", hidden in first person"
            s.ahead -> ", ahead of you"
            else -> ""
        }
        return String.format(
            Locale.ROOT,
            "%s; \"%s\" (%s%s), splat %.2f, puffs %s, halftone %s (%s); fall %.1f (x%.2f)%s; %s, light %.2f",
            phase,
            s.word,
            if (w.ready()) "ready" else "painting",
            where,
            splat(fx),
            if (!puffs.get()) "off" else if (fx.lod && !s.jump) "on (not far away)" else "on",
            if (halftone.get()) "on" else "off",
            if (Halftone.usable()) "shader" else "printed",
            fx.land.fallHeight,
            fx.land.fallScale,
            if (s.jump) ", a jump" else "",
            if (fx.lod) "far" else "near",
            fx.light,
        )
    }

    enum class Words(private val label: String, private val details: String) : Displayable {
        RANDOM("Random from the list", "A word from the list each landing"),
        ONE("One word", "Always the list's first word"),
        ;

        override fun displayName(): String = label

        override fun description(): String = details
    }

    enum class Word(private val text: String) : Displayable {
        THUD("THUD!"),
        WHUMP("WHUMP!"),
        ;

        override fun displayName(): String = text

        override fun description(): String = "Says \"$text\""
    }

    private class State {
        var word = ""
        var jump = false
        var showWord = false
        var scale = 0.0
        var turn = 0.0
        var variant = 0
        var seed = 0
        var ahead = false
        var wx = 0.0
        var wy = 0.0
        var wz = 0.0
    }

    private companion object {
        private const val SPLAT = 0.1f
        private const val WORD = 0.25f
        private const val HOLD = 0.65f
        private const val END = 0.9f
        private const val MAX_CUSTOM = 8
        private const val MAX_WORD = 8
        private const val LINES = 9
        private const val LINE_POINTS = 3
        private const val SPLAT_W = 1.7
        private const val WORD_H = 0.42
        private const val BESIDE = 0.95
        private const val AHEAD = 2.2
        private const val BIG_WORD = "BOOM!"
        private const val JUMP_WORD = "HOP!"
        private const val BURST = 0xFFFFD23F.toInt()
        private const val LETTERING = 0xFFE63946.toInt()
        private const val INK = 0xFF111111.toInt()
        private const val WHITE = 0xFFFFFFFF.toInt()
        private const val OPAQUE = 0xFF000000.toInt()

        private fun splat(fx: LandingFx): Double {
            val t = fx.styleTime()
            return Easing.outBack(Easing.clamp01(t / SPLAT), 1.6f) * (1.0 - Easing.inCubic(Easing.clamp01((t - HOLD) / (END - HOLD))))
        }

        private fun wordScale(fx: LandingFx, out: DoubleArray) {
            val t = fx.styleTime()
            if (t < SPLAT) {
                out[1] = 0.0
                out[0] = 0.0
            } else if (t < WORD) {
                val rise = Easing.clamp01((t - SPLAT) / (WORD - SPLAT))
                val e = Easing.outBack(rise, 2.4f).toDouble()
                out[0] = e * (1.0 - 0.25 * sin(PI * rise))
                out[1] = e * (1.0 + 0.3 * sin(PI * rise))
            } else if (t < HOLD) {
                val bob = 0.04 * sin((t - WORD) * 14.0) * exp(-(t - WORD) * 4.0)
                out[0] = 1.0 - bob
                out[1] = 1.0 + bob
            } else {
                val o = Easing.clamp01((t - HOLD) / (END - HOLD))
                out[0] = (1.0 + 0.35 * Easing.outCubic(o)) * (1.0 - Easing.inCubic(o))
                out[1] = (1.0 - Easing.inCubic(o)) * (1.0 - 0.6 * o)
            }
        }
    }
}
