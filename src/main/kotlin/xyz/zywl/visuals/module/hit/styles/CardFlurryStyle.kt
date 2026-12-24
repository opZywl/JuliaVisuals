/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.hit.styles

import java.util.Locale
import java.util.function.BooleanSupplier
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin
import xyz.zywl.visuals.core.Core
import xyz.zywl.visuals.fx.FxFrame
import xyz.zywl.visuals.fx.kit.Cards
import xyz.zywl.visuals.fx.pass.FxPass
import xyz.zywl.visuals.module.hit.HitEffectModule
import xyz.zywl.visuals.module.hit.HitFx
import xyz.zywl.visuals.module.hit.HitStyle
import xyz.zywl.visuals.module.hit.HitStyleBase
import xyz.zywl.visuals.render.Camera
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.render.RenderState
import xyz.zywl.visuals.render.Textures
import xyz.zywl.visuals.render.Vfx
import xyz.zywl.visuals.render.material.Finish
import xyz.zywl.visuals.render.material.Material
import xyz.zywl.visuals.render.material.MeshBatch
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.Displayable
import xyz.zywl.visuals.setting.ModeSetting
import xyz.zywl.visuals.setting.SliderSetting

class CardFlurryStyle(module: HitEffectModule) : HitStyleBase(
    module,
    HitStyle.CARD_FLURRY,
    0.75f,
    ColorSetting("cardflurry.color", "Card", "The cards' deep background.", ColorSetting.Mode.STATIC, CARD, 0xFF1B2A5A.toInt(), 1.0),
) {
    init {
        signature(color, CARD)
    }

    @JvmField
    val symbolColor: ColorSetting = setting(
        ColorSetting("cardflurry.symbols", "Symbols", "The line art on the faces and the backs.", ColorSetting.Mode.STATIC, LINE_ART, WHITE, 1.0).secondary(),
    ).also { signature(it, LINE_ART) }

    @JvmField
    val foil: ModeSetting<Cards.Foil> = setting(
        ModeSetting(
            "cardflurry.material",
            "Foil",
            "The borders' metal leaf: Gold, Silver, Rose gold, or Custom (the Foil Tint).",
            Cards.Foil::class.java,
            Cards.Foil.GOLD,
        ).style(ModeSetting.Style.CHIPS).keywords("foil", "gold", "silver", "rose gold", "material", "metal"),
    )

    @JvmField
    val foilTint: ColorSetting = setting(
        ColorSetting("cardflurry.foilTint", "Foil Tint", "The foil's color with Custom.", ColorSetting.Mode.STATIC, FOIL, 0xFFF6E3A8.toInt(), 1.0)
            .secondary().visibleWhen<ColorSetting>(BooleanSupplier { foil.get() == Cards.Foil.CUSTOM }),
    ).also { signature(it, FOIL) }

    @JvmField
    val cards: SliderSetting = look(setting(SliderSetting("cardflurry.cards", "Cards", "How many cards fan out.", 2.0, 6.0, 3.0, 1.0)))

    @JvmField
    val design: ModeSetting<Cards.Design> = setting(
        ModeSetting(
            "cardflurry.design",
            "Card Design",
            "The frames on the faces and the pattern on the backs.",
            Cards.Design::class.java,
            Cards.Design.CELESTIAL,
        ).style(ModeSetting.Style.CHIPS),
    )

    @JvmField
    val symbols: ModeSetting<Cards.Symbols> = setting(
        ModeSetting("cardflurry.symbolSet", "Symbols", "Which symbols the faces show.", Cards.Symbols::class.java, Cards.Symbols.SKY).style(ModeSetting.Style.CHIPS),
    )

    @JvmField
    val spin: SliderSetting =
        setting(SliderSetting("cardflurry.spin", "Spin", "How fast the cards spin and flip as they fly.", 0.0, 100.0, 60.0, 5.0).unit("%"))

    @JvmField
    val exit: ModeSetting<Exit> = setting(
        ModeSetting(
            "cardflurry.exit",
            "Exit",
            "How the cards go: burning away from their edges, in sparkles, or fading.",
            Exit::class.java,
            Exit.BURN,
        ).style(ModeSetting.Style.CHIPS),
    )

    private val deck = Array(MAX_CARDS) { Cards.Card() }
    private var count = 0

    override fun passes(fx: HitFx): Int = FxPass.SOLID.bit() or FxPass.GLOW.bit()

    private fun layout(fx: HitFx, f: FxFrame, p: Float) {
        val b = fx.basis
        val s = scale(fx)
        val n = cards.getInt()
        val half = 0.12 * s
        val ox = fx.ix() - b.fx * 0.15
        val oy = fx.iy() - b.fy * 0.15
        val oz = fx.iz() - b.fz * 0.15
        val reach = half * 3.2
        val px = ox - b.ux * reach
        val py = oy - b.uy * reach
        val pz = oz - b.uz * reach
        val spread = Math.toRadians(if (n <= 3) 24.0 else if (n == 4) 18.0 else if (n == 5) 15.0 else 13.0)
        val fan = Easing.outBack(Easing.clamp01(p / FAN), 1.6f)
        val tau = max(0.0, ((p - FAN) * baseSeconds()).toDouble())
        val spinAmount = spin.getFloat() / 100.0
        val set = symbols.get().set
        val e = exitOf(p)
        val how = exit.get()
        count = 0
        val total = if (fx.crit) n + 1 else n
        for (k in 0 until total) {
            val big = fx.crit && k == n
            val id = fx.seed + k * 37
            val phi = if (big) 0.0 else (k - (n - 1) * 0.5) * spread
            val a = phi * fan
            val ca = cos(a)
            val sa = sin(a)
            val upx = b.ux * ca + b.rx * sa
            val upy = b.uy * ca + b.ry * sa
            val upz = b.uz * ca + b.rz * sa
            val acx = b.rx * ca - b.ux * sa
            val acy = b.ry * ca - b.uy * sa
            val acz = b.rz * ca - b.uz * sa
            var cx = px + upx * reach
            var cy = py + upy * reach
            var cz = pz + upz * reach
            val along = if (big) 1.6 else 0.9 + 0.5 * hash(id, 1)
            val out = if (big) 1.5 else 1.7 + 0.6 * hash(id, 2)
            val travel = (1.0 - exp(-2.4 * tau)) / 2.4
            val wide = phi * 3.0
            val fdx = cos(wide) * b.ux + sin(wide) * b.rx
            val fdy = cos(wide) * b.uy + sin(wide) * b.ry
            val fdz = cos(wide) * b.uz + sin(wide) * b.rz
            cx += (b.fx * along + fdx * out) * travel
            cy += (b.fy * along + fdy * out) * travel - 0.6 * tau * tau
            cz += (b.fz * along + fdz * out) * travel
            val psi = if (big) 0.0 else (if (hash(id, 3) < 0.5) -1.0 else 1.0) * spinAmount * (5.0 + 4.0 * hash(id, 4)) * tau
            val theta = if (big) 0.0 else spinAmount * PI * (2.0 + 1.5 * hash(id, 5)) * tau
            val cps = cos(psi)
            val sps = sin(psi)
            val rx = acx * cps + upx * sps
            val ry = acy * cps + upy * sps
            val rz = acz * cps + upz * sps
            val ux = upx * cps - acx * sps
            val uy = upy * cps - acy * sps
            val uz = upz * cps - acz * sps
            val nx0 = -b.fx
            val ny0 = -b.fy
            val nz0 = -b.fz
            val ct = cos(theta)
            val st = sin(theta)
            val c = deck[count++]
            c.x = f.rx(cx)
            c.y = f.ry(cy)
            c.z = f.rz(cz)
            c.rx = rx * ct + nx0 * st
            c.ry = ry * ct + ny0 * st
            c.rz = rz * ct + nz0 * st
            c.ux = ux
            c.uy = uy
            c.uz = uz
            c.nx = nx0 * ct - rx * st
            c.ny = ny0 * ct - ry * st
            c.nz = nz0 * ct - rz * st
            var size = half * (if (big) 1.5 else 1.0) * (0.55 + 0.45 * Easing.clamp01(p / FAN))
            if (how == Exit.SPARKLE && e > 0.0f) {
                size *= (1.0 - e).pow(0.7)
            }
            c.half = size
            c.symbol = if (big) 3 else set[k % set.size]
            var a8 = fx.alpha() * fx.keep.cover(c.x, c.y, c.z)
            if (how == Exit.FADE || how == Exit.BURN && !Cards.burnWorks()) {
                a8 *= 1.0f - e
            }
            c.alpha = a8
        }
    }

    override fun renderPass(fx: HitFx, f: FxFrame, pass: FxPass) {
        val p = fx.progress()
        if (fx.alpha() <= 0.003f) {
            return
        }
        layout(fx, f, p)
        val cam = Vfx.camera()
        val e = exitOf(p)
        val burning = exit.get() == Exit.BURN && Cards.burnWorks() && e > 0.0f
        if (pass == FxPass.SOLID) {
            if (burning) {
                for (k in 0 until count) {
                    Cards.burnHoles(deck[k], e, k % 4, cam)
                }
            }
            MeshBatch.begin(Material.CUSTOM, Finish.SATIN, fx.light, RIM, WHITE, true, true)
            val body = color.getColor(0.5f)
            for (k in 0 until count) {
                Cards.body(deck[k], Cards.withAlpha(body, deck[k].alpha))
            }
            MeshBatch.end()
            val fl = foil.get()
            MeshBatch.begin(fl.material, Finish.METALLIC, fx.light, RIM, WHITE, true, true)
            val tint = if (fl == Cards.Foil.CUSTOM) foilTint.getColor(0.5f) else WHITE
            for (k in 0 until count) {
                val sweep = (p * 2.2 + k * 0.37) % 1.8 - 0.4
                Cards.foil(deck[k], Cards.withAlpha(tint, deck[k].alpha), sweep, true)
            }
            MeshBatch.end()
            val ink = ColorUtil.shade(symbolColor.getColor(0.5f), fx.light)
            RenderState.decal(true)
            RenderState.translucent(false)
            try {
                Cards.art(deck, count, design.get().ordinal, ink, 0.9f)
            } finally {
                RenderState.decal(false)
                RenderState.translucent(true)
            }
        } else if (pass == FxPass.GLOW) {
            glow(fx, cam, p, e, burning)
        }
    }

    private fun foilColor(): Int = if (foil.get() == Cards.Foil.CUSTOM) foilTint.getColor(0.5f) else foil.get().material.swatch()

    private fun glow(fx: HitFx, cam: Camera, p: Float, e: Float, burning: Boolean) {
        if (burning) {
            for (k in 0 until count) {
                Cards.burnEdge(deck[k], e, 0.07f, k % 4, EMBER, deck[k].alpha, cam)
            }
        } else if (e > 0.0f && exit.get() != Exit.FADE && !fx.lod) {
            val col = foilColor()
            for (k in 0 until count) {
                val c = deck[k]
                val k8 = sin(PI * e).toFloat() * fx.alpha()
                for (i in 0 until 5) {
                    val a = (i + k * 0.7) * 1.2566 + e * 3.0
                    val r = c.half * (1.2 + 0.8 * e)
                    val x = c.x + (c.rx * cos(a) + c.ux * sin(a)) * r
                    val y = c.y + (c.ry * cos(a) + c.uy * sin(a)) * r
                    val z = c.z + (c.rz * cos(a) + c.uz * sin(a)) * r
                    Vfx.sprite(Textures.SPARK, x, y, z, c.half * 0.5, 0.0f, core(col, 0.8f * k8))
                }
            }
        }
        if (fx.crit && count > 0) {
            val flash = 1.0f - Easing.clamp01(abs(p - FAN) / 0.08f)
            if (flash > 0.0f && !Core.instance!!.isReduceFlashing) {
                val c = deck[count - 1]
                val col = foilColor()
                Vfx.sprite(Textures.FLARE, c.x, c.y, c.z, c.half * 4.0, 0.4f, core(col, 0.85f * flash * fx.alpha()))
                Vfx.sprite(Textures.GLOW, c.x, c.y, c.z, c.half * 5.0, 0.0f, alpha(col, 0.4f * flash * fx.alpha()))
            }
        }
    }

    override fun stateForTest(fx: HitFx): String? {
        val p = fx.progress()
        val phase = when {
            p < FAN -> "fanning out"
            p < EXIT -> "flying"
            else -> exit.get().displayName().lowercase(Locale.ROOT)
        }
        return String.format(
            Locale.ROOT,
            "%s: %d card(s)%s, %s foil, %s, %s, spin %d%%; exit %.2f, burn %s",
            phase,
            cards.getInt(),
            if (fx.crit) " and the eye" else "",
            foil.get().displayName(),
            design.get().displayName(),
            symbols.get().displayName(),
            spin.getInt(),
            exitOf(p),
            if (Cards.burnWorks()) "with holes" else "as a fade",
        )
    }

    enum class Exit(private val label: String, private val details: String) : Displayable {
        BURN("Burn away", "Each card burns away from its edges"),
        SPARKLE("Sparkle out", "The cards shrink away in sparkles"),
        FADE("Fade", "The cards fade out"),
        ;

        override fun displayName(): String = label

        override fun description(): String = details
    }

    private companion object {
        private const val FAN = 0.16f
        private const val EXIT = 0.6666667f
        private const val MAX_CARDS = 7
        private const val RIM = 0.14f
        private const val EMBER = 0xFFFFC23F.toInt()
        private const val CARD = 0xFF3B1B5A.toInt()
        private const val LINE_ART = 0xFFEDE7F6.toInt()
        private const val FOIL = 0xFFE3C16F.toInt()
        private const val WHITE = 0xFFFFFFFF.toInt()

        private fun exitOf(p: Float): Float = Easing.clamp01((p - EXIT) / (1.0f - EXIT))

        private fun hash(a: Int, b: Int): Double {
            var h = (a * 668265261) xor ((b + 374761393) * -1640531535)
            h = h xor (h ushr 15)
            h *= -2048144789
            h = h xor (h ushr 13)
            return (h ushr 8).toDouble() / 1.6777216E7
        }
    }
}
