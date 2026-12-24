/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.landing.styles

import java.util.Locale
import java.util.function.BooleanSupplier
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import xyz.zywl.visuals.fx.FxFrame
import xyz.zywl.visuals.fx.Ground
import xyz.zywl.visuals.fx.kit.CardArt
import xyz.zywl.visuals.fx.kit.Cards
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
import xyz.zywl.visuals.render.material.Finish
import xyz.zywl.visuals.render.material.Material
import xyz.zywl.visuals.render.material.MeshBatch
import xyz.zywl.visuals.setting.BooleanSetting
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.Displayable
import xyz.zywl.visuals.setting.ModeSetting
import xyz.zywl.visuals.setting.SliderSetting

class CardSpreadStyle(module: LandingImpactModule) : LandingStyleBase(
    module,
    LandingStyle.CARD_SPREAD,
    1.7f,
    2.2f,
    ColorSetting("cardspread.color", "Card", "The cards' deep background.", ColorSetting.Mode.STATIC, CARD, 0xFF1B2A5A.toInt(), 1.0),
) {
    init {
        signature(color, CARD)
    }

    @JvmField
    val symbolColor: ColorSetting = setting(
        ColorSetting("cardspread.symbols", "Symbols", "The line art on the faces and the backs.", ColorSetting.Mode.STATIC, INK, -1, 1.0).secondary(),
    ).also { signature(it, INK) }

    @JvmField
    val foil: ModeSetting<Cards.Foil> = setting(
        ModeSetting(
            "cardspread.material",
            "Foil",
            "The borders' metal leaf: Gold, Silver, Rose gold, or Custom (the Foil Tint).",
            Cards.Foil::class.java,
            Cards.Foil.GOLD,
        ).style(ModeSetting.Style.CHIPS).keywords("foil", "gold", "silver", "rose gold", "material", "metal"),
    )

    @JvmField
    val foilTint: ColorSetting = setting(
        ColorSetting("cardspread.foilTint", "Foil Tint", "The foil's color with Custom.", ColorSetting.Mode.STATIC, FOIL, 0xFFF6E3A8.toInt(), 1.0)
            .secondary().visibleWhen<ColorSetting>(BooleanSupplier { foil.get() == Cards.Foil.CUSTOM }),
    ).also { signature(it, FOIL) }

    @JvmField
    val cards: SliderSetting = look(setting(SliderSetting("cardspread.cards", "Cards", "How many cards are dealt.", 4.0, 12.0, 8.0, 1.0)))

    @JvmField
    val spread: ModeSetting<Spread> =
        setting(ModeSetting("cardspread.spread", "Spread", "How the cards are laid out.", Spread::class.java, Spread.CIRCLE).style(ModeSetting.Style.CHIPS))

    @JvmField
    val design: ModeSetting<Cards.Design> = setting(
        ModeSetting(
            "cardspread.design",
            "Card Design",
            "The frames on the faces and the pattern on the backs.",
            Cards.Design::class.java,
            Cards.Design.CELESTIAL,
        ).style(ModeSetting.Style.CHIPS),
    )

    @JvmField
    val symbols: ModeSetting<Cards.Symbols> = setting(
        ModeSetting("cardspread.symbolSet", "Symbols", "Which symbols the faces show.", Cards.Symbols::class.java, Cards.Symbols.SKY).style(ModeSetting.Style.CHIPS),
    )

    @JvmField
    val flip: BooleanSetting = setting(BooleanSetting("cardspread.flip", "Flip", "The cards turn face up in a wave round the spread.", true))

    private val deck = Array(MAX_CARDS) { Cards.Card() }

    override fun passes(fx: LandingFx): Int = FxPass.SOLID.bit() or (if (fx.lod) 0 else FxPass.GLOW.bit())

    override fun start(fx: LandingFx) {
        val s = State()
        s.jump = fx.land.jump
        s.half = HALF * sqrt(fx.size.toDouble()) * (if (s.jump) 0.8 else 1.0)
        var n = cards.getInt() + (if (s.jump) 0 else Math.round(max(0.0f, fx.land.fallScale - 1.0f) * 4.0f))
        if (fx.lod) {
            n = max(4, n / 2)
        }
        s.n = max(2, min(MAX_CARDS, n))
        val r = RADIUS * fx.size.toDouble() * (if (s.jump) 0.55 else 1.0)
        val yaw = Math.toRadians(fx.land.yaw.toDouble())
        val fwdX = -sin(yaw)
        val fwdZ = cos(yaw)
        val facing = atan2(fwdZ, fwdX)
        val turn = fx.rand(1).toDouble() * TWO_PI
        val set = symbols.get().set
        val sp = spread.get()
        for (k in 0 until s.n) {
            val ang: Double
            val dist: Double
            when (sp) {
                Spread.ARC -> {
                    ang = facing - QUARTER_TURN + Math.PI * (k.toDouble() + 0.5) / s.n.toDouble()
                    dist = r
                }
                Spread.CROSS -> {
                    val arm = k % 4
                    val step = k / 4
                    val perArm = (s.n + 3) / 4
                    ang = facing + arm.toDouble() * Math.PI / 2.0
                    dist = r * (0.55 + 0.75 * step.toDouble() / max(1, perArm - 1 + (if (perArm == 1) 1 else 0)).toDouble())
                }
                else -> {
                    ang = turn + TWO_PI * k.toDouble() / s.n.toDouble()
                    dist = r
                }
            }
            s.ax[k] = cos(ang)
            s.az[k] = sin(ang)
            s.px[k] = s.ax[k] * dist
            s.pz[k] = s.az[k] * dist
            s.delay[k] = (if (s.jump) 0.05f else 0.09f) * k.toFloat() / max(1, s.n - 1).toFloat()
            s.spinIn[k] = fx.srand(20 + k) * 1.6f
            s.symbol[k] = set[k % set.size]
        }
        fx.data = s
    }

    private fun flipped(fx: LandingFx, s: State, k: Int): Float {
        if (s.jump || !flip.get()) {
            return 0.0f
        }
        val at = SLID + 0.34f * k.toFloat() / max(1, s.n - 1).toFloat()
        return Easing.inOutCubic(Easing.clamp01((fx.styleTime() - at) / 0.16f))
    }

    private fun layout(fx: LandingFx, f: FxFrame, s: State, cam: Camera): Int {
        val sink = sunk(fx, s)
        for (k in 0 until s.n) {
            val c = deck[k]
            val out = slid(fx, s, k)
            if (out <= 0.0f) {
                c.half = 0.0
                continue
            }
            val x = fx.x() + s.px[k] * out.toDouble()
            val z = fx.z() + s.pz[k] * out.toDouble()
            val spin = s.spinIn[k].toDouble() * (1.0 - out.toDouble())
            val ux0 = s.ax[k] * cos(spin) - s.az[k] * sin(spin)
            val uz0 = s.ax[k] * sin(spin) + s.az[k] * cos(spin)
            val sx = uz0
            val sz = -ux0
            val phi = Math.PI * flipped(fx, s, k).toDouble()
            val cp = cos(phi)
            val sp = sin(phi)
            c.nx = sx * sp
            c.ny = -cp
            c.nz = sz * sp
            c.ux = ux0
            c.uy = 0.0
            c.uz = uz0
            c.rx = c.uy * c.nz - c.uz * c.ny
            c.ry = c.uz * c.nx - c.ux * c.nz
            c.rz = c.ux * c.ny - c.uy * c.nx
            val ground = Ground.y(fx.ground, x, z)
            val on = Ground.lastValid()
            val lift = s.half * 1.05 * sp + s.half * 0.05
            val down = Easing.inCubic(sink).toDouble() * s.half * 0.6
            c.x = f.rx(x)
            c.y = f.ry(ground + lift - down)
            c.z = f.rz(z)
            c.half = s.half * (0.55 + 0.45 * out.toDouble())
            c.alpha = fx.alpha() * (if (on) 1.0f else 0.0f) * (1.0f - Easing.smoothstep(0.35f, 1.0f, sink)) * NearCamera.fade(cam, c.x, c.y, c.z)
            c.symbol = s.symbol[k]
            c.uncut()
        }
        return s.n
    }

    override fun renderPass(fx: LandingFx, f: FxFrame, pass: FxPass) {
        val s = fx.data as State? ?: return
        val cam = Vfx.camera()
        val n = layout(fx, f, s, cam)
        if (pass == FxPass.GLOW) {
            glow(fx, s, n)
            return
        }
        MeshBatch.begin(Material.CUSTOM, Finish.SATIN, fx.light, RIM, -1, true, true)
        val body = color.getColor(0.5f)
        for (k in 0 until n) {
            Cards.body(deck[k], Cards.withAlpha(body, deck[k].alpha))
        }
        MeshBatch.end()
        val fl = foil.get()
        MeshBatch.begin(fl.material, Finish.METALLIC, fx.light, RIM, -1, true, true)
        val tint = if (fl == Cards.Foil.CUSTOM) foilTint.getColor(0.5f) else -1
        for (k in 0 until n) {
            val sweep = (fx.styleTime() - (SLID + 0.34f * k.toFloat() / max(1, s.n - 1).toFloat())).toDouble() * 6.0 - 0.4
            Cards.foil(deck[k], Cards.withAlpha(tint, deck[k].alpha), sweep, true)
        }
        MeshBatch.end()
        val ink = ColorUtil.shade(symbolColor.getColor(0.5f), max(0.45f, fx.light)) or OPAQUE
        RenderState.decal(true)
        RenderState.translucent(false)
        try {
            Cards.art(deck, n, design.get().ordinal, ink, 0.9f)
        } finally {
            RenderState.decal(false)
            RenderState.translucent(true)
        }
        dust(fx, s)
    }

    private fun foilColor(): Int = if (foil.get() == Cards.Foil.CUSTOM) foilTint.getColor(0.5f) else foil.get().material.swatch()

    private fun dust(fx: LandingFx, s: State) {
        if (s.dusted || s.jump || fx.lod || sunk(fx, s) <= 0.0f) {
            return
        }
        s.dusted = true
        val col = foilColor()
        val per = max(2, fx.count(5.0f))
        for (k in 0 until s.n) {
            for (i in 0 until per) {
                val x = fx.x() + s.px[k] + (fx.rand(300 + k * 13 + i).toDouble() - 0.5) * s.half * 2.0
                val z = fx.z() + s.pz[k] + (fx.rand(400 + k * 13 + i).toDouble() - 0.5) * s.half * 2.0
                val y = Ground.y(fx.ground, x, z) + 0.05
                fx.particles.spawn(
                    if (i % 3 == 0) 5 else 1, x, y, z,
                    (fx.rand(500 + k * 13 + i) - 0.5f) * 0.3f, 0.5f + fx.rand(600 + k * 13 + i) * 0.7f, (fx.rand(700 + k * 13 + i) - 0.5f) * 0.3f,
                    fx.seconds(0.7f + fx.rand(800 + i) * 0.4f), (0.035f + fx.rand(900 + i) * 0.03f) * sqrt(fx.size),
                ).drag(1.5f).color(col).alpha(fx.alpha()).end(0.01f).wind(DUST_WIND)
            }
        }
    }

    private fun glow(fx: LandingFx, s: State, n: Int) {
        val col = foilColor()
        for (k in 0 until n) {
            val c = deck[k]
            val fl = flipped(fx, s, k)
            val k2 = sin(Math.PI * fl.toDouble()).toFloat() * c.alpha
            if (k2 <= 0.01f || c.half <= 1.0E-4) {
                continue
            }
            Vfx.sprite(Textures.GLOW, c.x, c.y + c.half * 0.3, c.z, c.half * 3.5, 0.0f, alpha(col, 0.35f * k2))
        }
    }

    override fun stateForTest(fx: LandingFx): String? {
        val s = fx.data as State? ?: return null
        val t = fx.styleTime()
        var up = 0
        for (k in 0 until s.n) {
            up += if (flipped(fx, s, k) >= 1.0f) 1 else 0
        }
        val phase = if (s.jump) {
            when {
                t < JUMP_OUT -> "sliding out"
                t < JUMP_IN -> "sliding back in"
                else -> "gone"
            }
        } else {
            when {
                t < SLID -> "sliding out"
                t < FLIPPED -> "the flip wave"
                t < HELD -> "holding"
                t < END -> "sinking into gold dust"
                else -> "gone"
            }
        }
        return String.format(
            Locale.ROOT,
            "%s; %d cards (%s), %d face up, %s, %s, %s, %s; fall %.1f (x%.2f)%s; %s, light %.2f",
            phase,
            s.n,
            spread.get().displayName(),
            up,
            design.get().displayName(),
            symbols.get().displayName(),
            foil.get().displayName(),
            CardArt.stateForTest(),
            fx.land.fallHeight,
            fx.land.fallScale,
            if (s.jump) ", a jump" else "",
            if (fx.lod) "far" else "near",
            fx.light,
        )
    }

    enum class Spread(private val label: String, private val details: String) : Displayable {
        CIRCLE("Circle", "All round the feet"),
        ARC("Arc", "A half circle in front"),
        CROSS("Cross", "Four arms"),
        ;

        override fun displayName(): String = label

        override fun description(): String = details
    }

    private class State {
        var n = 0
        var jump = false
        var half = 0.0
        val px = DoubleArray(MAX_CARDS)
        val pz = DoubleArray(MAX_CARDS)
        val ax = DoubleArray(MAX_CARDS)
        val az = DoubleArray(MAX_CARDS)
        val delay = FloatArray(MAX_CARDS)
        val spinIn = FloatArray(MAX_CARDS)
        val symbol = IntArray(MAX_CARDS)
        var dusted = false
    }

    private companion object {
        private const val SLID = 0.3f
        private const val FLIPPED = 0.8f
        private const val HELD = 1.1f
        private const val END = 1.7f
        private const val JUMP_OUT = 0.25f
        private const val JUMP_IN = 0.6f
        private const val MAX_CARDS = 16
        private const val HALF = 0.17
        private const val RADIUS = 1.15
        private const val RIM = 0.14f
        private const val DUST_WIND = 0.3f
        private const val QUARTER_TURN = 1.5707963267948966
        private const val CARD = 0xFF3B1B5A.toInt()
        private const val INK = 0xFFEDE7F6.toInt()
        private const val FOIL = 0xFFE3C16F.toInt()
        private const val OPAQUE = 0xFF000000.toInt()

        private fun slid(fx: LandingFx, s: State, k: Int): Float {
            val t = fx.styleTime() - s.delay[k]
            var out = Easing.outCubic(Easing.clamp01(t / (if (s.jump) JUMP_OUT else 0.21000001f)))
            if (s.jump) {
                out *= 1.0f - Easing.inCubic(Easing.clamp01((fx.styleTime() - JUMP_OUT - 0.08f) / 0.27000004f))
            }
            return out
        }

        private fun sunk(fx: LandingFx, s: State): Float = if (s.jump) 0.0f else Easing.clamp01((fx.styleTime() - HELD) / 0.6f)
    }
}
