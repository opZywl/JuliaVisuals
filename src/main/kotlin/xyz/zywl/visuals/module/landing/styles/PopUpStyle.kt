/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.landing.styles

import java.util.Locale
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import xyz.zywl.visuals.fx.FxFrame
import xyz.zywl.visuals.fx.Ground
import xyz.zywl.visuals.fx.kit.Paper
import xyz.zywl.visuals.fx.look.NearCamera
import xyz.zywl.visuals.fx.pass.FxPass
import xyz.zywl.visuals.module.landing.LandingFx
import xyz.zywl.visuals.module.landing.LandingImpactModule
import xyz.zywl.visuals.module.landing.LandingStyle
import xyz.zywl.visuals.module.landing.LandingStyleBase
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.render.RenderState
import xyz.zywl.visuals.render.Vfx
import xyz.zywl.visuals.setting.BooleanSetting
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.Displayable
import xyz.zywl.visuals.setting.ModeSetting
import xyz.zywl.visuals.setting.SliderSetting

class PopUpStyle(module: LandingImpactModule) : LandingStyleBase(
    module,
    LandingStyle.POP_UP,
    1.6f,
    4.9f,
    ColorSetting("popup.color", "Paper", "The paper's color (One color, Gradient).", ColorSetting.Mode.STATIC, PAPER, 0xFFBDB2FF.toInt(), 1.0),
) {
    init {
        signature(color, PAPER)
    }

    @JvmField
    val paperColors: ModeSetting<PaperColors> = setting(
        ModeSetting(
            "popup.paperColors",
            "Paper Colors",
            "A pastel each, the Paper color, or its hue turning round the ring.",
            PaperColors::class.java,
            PaperColors.PASTEL,
        ).style(ModeSetting.Style.CHIPS),
    )

    @JvmField
    val cutouts: SliderSetting = look(setting(SliderSetting("popup.cutouts", "Cutouts", "How many cutouts stand in the ring.", 6.0, 16.0, 10.0, 1.0)))

    @JvmField
    val shapes: ModeSetting<Shapes> =
        setting(ModeSetting("popup.shapes", "Shapes", "Which cutouts pop up.", Shapes::class.java, Shapes.MIXED).style(ModeSetting.Style.CHIPS))

    @JvmField
    val radius: SliderSetting =
        look(setting(SliderSetting("popup.radius", "Ring Radius", "How far round the feet the ring stands.", 0.8, 3.0, 1.5, 0.1).unit(" blocks")))

    @JvmField
    val wobble: SliderSetting = setting(SliderSetting("popup.wobble", "Wobble", "How much they wobble on their hinges.", 0.0, 100.0, 50.0, 5.0).unit("%"))

    @JvmField
    val texture: BooleanSetting = setting(BooleanSetting("popup.texture", "Paper Texture", "The paper's fibers printed on the cutouts.", true))

    private val hsb = FloatArray(3)

    override fun passes(fx: LandingFx): Int = FxPass.TRANSLUCENT.bit()

    override fun start(fx: LandingFx) {
        val s = State()
        s.jump = fx.land.jump
        val r = radius.getFloat().toDouble() * sqrt(fx.size.toDouble()) * (if (s.jump) 0.5 else 1.0)
        val h = HEIGHT * fx.size.toDouble() * (if (s.jump) 0.7 else 1.0)
        val inner = if (s.jump) 6 else cutouts.getInt()
        val outer = if (!s.jump && fx.land.fallHeight >= 4.0f) Math.round(inner.toFloat() * 1.4f) else 0
        s.inner = inner
        s.n = min(MAX_CUTOUTS, inner + outer)
        val turn = fx.rand(1).toDouble() * TWO_PI
        val base = color.getColor(0.5f)
        for (i in 0 until s.n) {
            val second = i >= inner
            val k = if (second) i - inner else i
            val count = if (second) outer else inner
            s.angle[i] = turn + TWO_PI * (k.toDouble() + (if (second) 0.5 else 0.0)) / count.toDouble()
            s.ring[i] = if (second) r * 1.6 else r
            s.height[i] = h * (if (second) 1.15 else 1.0) * (0.9 + 0.2 * fx.rand(10 + i).toDouble())
            s.delay[i] = (if (second) 0.16000001f else 0.0f) + 0.120000005f * k.toFloat() / max(1, count).toFloat()
            s.phase[i] = fx.rand(30 + i) * 6.28f
            s.kind[i] = kind(i)
            s.color[i] = cutoutColor(i, count, k, base)
        }
        fx.data = s
    }

    private fun kind(i: Int): Int = when (shapes.get()) {
        Shapes.TREES -> 0
        Shapes.FLOWERS -> 1
        Shapes.STARS -> 2
        Shapes.HEARTS -> 3
        else -> i % 4
    }

    private fun cutoutColor(i: Int, count: Int, k: Int, base: Int): Int = when (paperColors.get()) {
        PaperColors.ONE -> base or OPAQUE
        PaperColors.GRADIENT -> Paper.hueTurn(base, k.toFloat() / max(1, count).toFloat(), hsb) or OPAQUE
        else -> Paper.PASTEL_SET[i % Paper.PASTEL_SET.size]
    }

    private fun stand(fx: LandingFx, s: State, i: Int): Double {
        val t = fx.styleTime() - s.delay[i]
        if (t <= 0.0f) {
            return 0.0
        }
        if (s.jump) {
            return sin(Math.PI * Easing.clamp01(t / 0.45000002f).toDouble()) * 1.05
        }
        val up = Easing.outBack(Easing.clamp01(t / POP), 2.2f).toDouble()
        val w = wobble.getFloat().toDouble() / 100.0
        val since = (t - POP).toDouble()
        val sway = if (since > 0.0) w * 0.22 * sin(since * 19.0 + s.phase[i].toDouble()) * exp(-since * 3.2) else 0.0
        val down = Easing.inOutCubic(Easing.clamp01((t - (WOBBLE_TO - s.delay[i] * 0.0f)) / FOLD)).toDouble()
        return (up + sway) * (1.0 - down)
    }

    override fun renderPass(fx: LandingFx, f: FxFrame, pass: FxPass) {
        val s = fx.data as State? ?: return
        val alpha = fx.alpha() * fade(fx, s)
        if (alpha <= 0.003f) {
            return
        }
        val cam = Vfx.camera()
        val atlas = Paper.cutouts(texture.get())
        val light = max(0.35f, fx.light)
        RenderState.translucent(true)
        for (i in 0 until s.n) {
            val stand = stand(fx, s, i)
            val ca = cos(s.angle[i])
            val sa = sin(s.angle[i])
            val x = fx.x() + ca * s.ring[i]
            val z = fx.z() + sa * s.ring[i]
            val gy = Ground.y(fx.ground, x, z)
            if (!Ground.lastValid()) {
                continue
            }
            val fx0 = -ca
            val fz0 = -sa
            val h = s.height[i]
            val w = h
            val rx = f.rx(x)
            val ry = f.ry(gy + 0.004)
            val rz = f.rz(z)
            val a = alpha * NearCamera.fade(cam, rx, ry + h * 0.5, rz)
            if (a <= 0.003f) {
                continue
            }
            val lean = (1.0 - Easing.clamp01(stand.toFloat()).toDouble()) * Math.PI * 0.5
            val nx = fx0 * cos(lean)
            val ny = sin(lean)
            val nz = fz0 * cos(lean)
            val front = (0.8 + 0.2 * max(0.0, nx * LX + ny * LY + nz * LZ)).toFloat()
            val back = (0.8 + 0.2 * max(0.0, -nx * LX - ny * LY - nz * LZ)).toFloat()
            val col = s.color[i]
            val faceFront = ColorUtil.mulAlpha(ColorUtil.shade(col, front * light) or OPAQUE, a)
            if (fx.lod) {
                Paper.popup(atlas, s.kind[i], rx, ry, rz, fx0, fz0, w, h, stand, faceFront)
                continue
            }
            val faceBack = ColorUtil.mulAlpha(ColorUtil.shade(col, back * light) or OPAQUE, a)
            val edge = ColorUtil.mulAlpha(ColorUtil.shade(-1, max(front, back) * light) or OPAQUE, a)
            val ox = nx * THICK
            val oy = ny * THICK
            val oz = nz * THICK
            Paper.popup(atlas, s.kind[i], rx - ox, ry - oy, rz - oz, fx0, fz0, w, h, stand, faceBack)
            Paper.popup(atlas, s.kind[i], rx - ox * 0.5, ry - oy * 0.5, rz - oz * 0.5, fx0, fz0, w * EDGE, h * EDGE, stand, edge)
            Paper.popup(atlas, s.kind[i], rx, ry, rz, fx0, fz0, w, h, stand, faceFront)
        }
        RenderState.translucent(false)
    }

    override fun stateForTest(fx: LandingFx): String? {
        val s = fx.data as State? ?: return null
        val t = fx.styleTime()
        var up = 0
        for (i in 0 until s.n) {
            if (stand(fx, s, i) > 0.8) {
                up++
            }
        }
        val phase = if (s.jump) {
            if (t < JUMP_END) "popping up and straight down" else "gone"
        } else {
            when {
                t < 0.35000002f -> "popping up"
                t < WOBBLE_TO -> "wobbling"
                t < FOLDED -> "folding down"
                t < END -> "fading"
                else -> "gone"
            }
        }
        return String.format(
            Locale.ROOT,
            "%s; %d cutouts (%d in a second ring), %d upright, %s, %s, ring %.2f, wobble %.0f%%, texture %s; fall %.1f (x%.2f)%s; %s, light %.2f",
            phase,
            s.n,
            s.n - s.inner,
            up,
            shapes.get().displayName(),
            paperColors.get().displayName(),
            s.ring[0],
            wobble.getFloat(),
            if (texture.get()) "on" else "off",
            fx.land.fallHeight,
            fx.land.fallScale,
            if (s.jump) ", a jump" else "",
            if (fx.lod) "far" else "near",
            fx.light,
        )
    }

    enum class PaperColors(private val label: String, private val details: String) : Displayable {
        PASTEL("Pastel set", "Each cutout a different pastel"),
        ONE("One color", "All in the Paper color"),
        GRADIENT("Gradient around the ring", "The Paper color, its hue turning round the ring"),
        ;

        override fun displayName(): String = label

        override fun description(): String = details
    }

    enum class Shapes(private val label: String, private val details: String) : Displayable {
        MIXED("Mixed", "Trees, flowers, stars and hearts in turn"),
        TREES("Trees", "Little fir trees"),
        FLOWERS("Flowers", "Little flowers"),
        STARS("Stars", "Stars"),
        HEARTS("Hearts", "Hearts"),
        ;

        override fun displayName(): String = label

        override fun description(): String = details
    }

    private class State {
        var jump = false
        var n = 0
        var inner = 0
        val angle = DoubleArray(MAX_CUTOUTS)
        val ring = DoubleArray(MAX_CUTOUTS)
        val height = DoubleArray(MAX_CUTOUTS)
        val delay = FloatArray(MAX_CUTOUTS)
        val phase = FloatArray(MAX_CUTOUTS)
        val kind = IntArray(MAX_CUTOUTS)
        val color = IntArray(MAX_CUTOUTS)
    }

    private companion object {
        private const val POP = 0.15f
        private const val WOBBLE_TO = 0.85f
        private const val FOLD = 0.3f
        private const val FOLDED = 1.25f
        private const val END = 1.6f
        private const val JUMP_END = 0.6f
        private const val MAX_CUTOUTS = 39
        private const val HEIGHT = 0.62
        private const val THICK = 0.008
        private const val EDGE = 1.07
        private const val LX = 0.35
        private const val LY = 0.86
        private const val LZ = 0.37
        private const val PAPER = 0xFFFFB4A2.toInt()
        private const val OPAQUE = 0xFF000000.toInt()

        private fun fade(fx: LandingFx, s: State): Float =
            if (s.jump) 1.0f - Easing.smoothstep(0.5f, JUMP_END, fx.styleTime()) else 1.0f - Easing.smoothstep(FOLDED, END, fx.styleTime())
    }
}
