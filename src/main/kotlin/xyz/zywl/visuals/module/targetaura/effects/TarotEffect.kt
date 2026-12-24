/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.targetaura.effects

import java.util.function.BooleanSupplier
import xyz.zywl.visuals.fx.kit.CardArt
import xyz.zywl.visuals.fx.kit.Cards
import xyz.zywl.visuals.fx.pass.FxPass
import xyz.zywl.visuals.module.targetaura.AuraEffect
import xyz.zywl.visuals.module.targetaura.EffectContext
import xyz.zywl.visuals.module.targetaura.EffectType
import xyz.zywl.visuals.module.targetaura.TargetAuraModule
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

class TarotEffect(module: TargetAuraModule) : AuraEffect(
    module, EffectType.TAROT, "tarot",
    ColorSetting("tarot.color", "Card", "The cards' deep background.", ColorSetting.Mode.STATIC, -12903590, -14996902, 1.0),
    true
) {
    private val cardAlpha = FloatArray(MAX_CARDS)
    private var count = 0
    private var deckX = 0.0
    private var deckY = 0.0
    private var deckZ = 0.0
    private var puff = 0.0

    @JvmField val symbolColor = setting(ColorSetting("tarot.symbols", "Symbols", "The line art on the faces and the backs.", ColorSetting.Mode.STATIC, -1185802, -1, 1.0).secondary())
    @JvmField val foil = setting(
        ModeSetting("tarot.material", "Foil", "The borders' metal leaf: Gold, Silver, Rose gold, or Custom (the Foil Tint).", Cards.Foil::class.java, Cards.Foil.GOLD)
            .style(ModeSetting.Style.CHIPS)
            .keywords<ModeSetting<Cards.Foil>>("foil", "gold", "silver", "rose gold", "material", "metal")
    )
    @JvmField val foilTint = setting(
        ColorSetting("tarot.foilTint", "Foil Tint", "The foil's color with Custom.", ColorSetting.Mode.STATIC, -1851025, -597080, 1.0)
            .visibleWhen<ColorSetting>(BooleanSupplier { foil.get() == Cards.Foil.CUSTOM })
    )

    init {
        signature(symbolColor, -1185802)
        signature(foilTint, -1851025)
    }

    @JvmField val cards = look(setting(SliderSetting("tarot.cards", "Cards", "How many cards float round the target.", 3.0, 5.0, 3.0, 1.0)))
    @JvmField val arrangement = setting(ModeSetting("tarot.arrangement", "Arrangement", "An arc round the chest, all the way round, or a small crown of cards above the head.", Arrangement::class.java, Arrangement.ARC))
    @JvmField val design = setting(ModeSetting("tarot.design", "Card Design", "The frames on the faces and the pattern on the backs.", Cards.Design::class.java, Cards.Design.CELESTIAL).style(ModeSetting.Style.CHIPS))
    @JvmField val symbols = setting(ModeSetting("tarot.symbolSet", "Symbols", "Which symbols the faces show.", Cards.Symbols::class.java, Cards.Symbols.SKY).style(ModeSetting.Style.CHIPS))
    @JvmField val flip = setting(BooleanSetting("tarot.flip", "Flip", "Now and then a card flips over to show a new symbol; off: never.", true))
    @JvmField val flipEvery = look(setting(
        SliderSetting("tarot.flipEvery", "Flip Every", "Seconds between flips.", 3.0, 15.0, 5.0, 1.0).unit("s")
            .visibleWhen<SliderSetting>(BooleanSupplier { flip.get() })
    ))
    @JvmField val glint = setting(BooleanSetting("tarot.glint", "Glint", "A glint sweeps over the foil now and then.", true))
    private val cardsNow = Array(MAX_CARDS) { Cards.Card() }

    override fun render(c: EffectContext, pass: FxPass?) {
        if (pass == FxPass.SOLID) {
            val opacity = intensity(c)
            if (opacity <= 0.003f) {
                return
            }
            layout(c)
            if (count == 0) {
                return
            }
            drawBodies(c)
            drawFoil(c)
            drawArt(c)
        } else if (pass == FxPass.GLOW) {
            layout(c)
            if (puff > 0.0) {
                drawPuff(c)
            }
        }
    }

    private fun layout(c: EffectContext) {
        val s = size(c).toDouble()
        val t = c.time
        val spd = speed().toDouble()
        val n = cards.getInt()
        val arr = arrangement.get()
        val crown = arr == Arrangement.CROWN
        val scale = if (crown) 0.55 else 1.0
        val cardHalf = 0.15 * s * scale
        val radius = if (crown) (0.3 + 0.03 * n.toDouble()) * s else 0.8 * (0.8 + 0.2 * s)
        val cy = if (crown) c.y + c.nameTop.toDouble() + 0.1 + cardHalf * 1.5 + 0.05 else c.y + c.height.toDouble() * 0.64
        deckX = c.x
        deckY = c.y + c.nameTop.toDouble() + 0.32
        deckZ = c.z
        val out = c.outro
        val fan = Easing.outCubic(Easing.clamp01(t / 0.3))
        val gather = Easing.inOutCubic(Easing.clamp01(out / 0.55f))
        val vanish = Easing.smoothstep(0.55f, 0.85f, out)
        puff = if (out > 0.75f) Easing.clamp01((out - 0.75f) / 0.25f).toDouble() else 0.0
        val deckSpin = Easing.inCubic(vanish).toDouble() * Math.PI * 6.0
        val turnRate = Math.toRadians(if (arr == Arrangement.ARC) 8.0 else if (arr == Arrangement.ORBIT) 12.0 else 10.0) * spd
        val base = t * turnRate
        val spread = when {
            n <= 3 -> Math.toRadians(48.0)
            n == 4 -> Math.toRadians(40.0)
            else -> Math.toRadians(32.0)
        }
        count = n
        val set = symbols.get()
        for (k in 0 until n) {
            val a = if (arr == Arrangement.ARC) base + (k.toDouble() - (n - 1).toDouble() / 2.0) * spread else base + Math.PI * 2 * k.toDouble() / n.toDouble()
            val ca = Math.cos(a)
            val sa = Math.sin(a)
            val bob = 0.035 * s * Math.sin(t * 1.6 * spd + k.toDouble() * 1.9)
            val x = c.x + ca * radius
            val y = cy + bob
            val z = c.z + sa * radius
            val lean = if (crown) Math.toRadians(18.0) else Math.toRadians(5.0)
            val outx = ca * Math.cos(lean)
            val outy = -Math.sin(lean)
            val outz = sa * Math.cos(lean)
            val rgx = -sa
            val rgy = 0.0
            val rgz = ca
            var upx = outy * rgz - outz * rgy
            var upy = outz * rgx - outx * rgz
            var upz = outx * rgy - outy * rgx
            if (upy < 0.0) {
                upx = -upx
                upy = -upy
                upz = -upz
            }
            val roll = Math.toRadians(4.0) * Math.sin(t * 0.9 * spd + k.toDouble() * 2.3)
            val cr = Math.cos(roll)
            val sr = Math.sin(roll)
            val r1x = rgx * cr + upx * sr
            val r1y = rgy * cr + upy * sr
            val r1z = rgz * cr + upz * sr
            val u1x = upx * cr - rgx * sr
            val u1y = upy * cr - rgy * sr
            val u1z = upz * cr - rgz * sr
            var turn = 0.0
            val introFlip = Easing.inOutCubic(Easing.clamp01((t - 0.2 - 0.07 * k.toDouble()) / 0.22)).toDouble()
            turn += Math.PI * (1.0 - introFlip)
            var flips = 0
            if (flip.get() && t > 1.0) {
                val every = flipEvery.getFloat().toDouble() / spd
                val started = Math.floor(t / every).toLong()
                val passed = Math.floor((t - 0.35) / every).toLong()
                if (passed >= 1L && passed - 1L >= k.toLong()) {
                    flips = ((passed - 1L - k.toLong()) / n.toLong() + 1L).toInt()
                }
                if (started >= 1L && (started - 1L) % n.toLong() == k.toLong()) {
                    val f = (t - started.toDouble() * every) / FLIP
                    if (f < 1.0) {
                        turn += Math.PI * 2 * Easing.inOutCubic(f.toFloat()).toDouble()
                    }
                }
            }
            turn += Math.PI * gather.toDouble()
            val ct = Math.cos(turn)
            val st = Math.sin(turn)
            var fx = r1x * ct + outx * st
            val fy = r1y * ct + outy * st
            var fz = r1z * ct + outz * st
            var gx = outx * ct - r1x * st
            val gy = outy * ct - r1y * st
            var gz = outz * ct - r1z * st
            val from = 1.0 - fan.toDouble() * (1.0 - gather.toDouble())
            var qx = x + (deckX - x) * from
            val qy = y + (deckY - y) * from
            var qz = z + (deckZ - z) * from
            if (vanish > 0.0f) {
                val cs = Math.cos(deckSpin)
                val ss = Math.sin(deckSpin)
                val tx2 = fx * cs - gx * ss
                val tz2 = fz * cs - gz * ss
                val gx2 = gx * cs + fx * ss
                val gz2 = gz * cs + fz * ss
                fx = tx2
                fz = tz2
                gx = gx2
                gz = gz2
            }
            val card = cardsNow[k]
            qx += gx * 0.004 * k.toDouble() * from
            card.x = qx
            card.y = qy
            qz += gz * 0.004 * k.toDouble() * from
            card.z = qz
            card.rx = fx
            card.ry = fy
            card.rz = fz
            card.ux = u1x
            card.uy = u1y
            card.uz = u1z
            card.nx = gx
            card.ny = gy
            card.nz = gz
            card.half = cardHalf * (0.7 + 0.3 * fan.toDouble()) * (1.0 - 0.3 * gather.toDouble()) * (1.0 - vanish.toDouble())
            cardAlpha[k] = c.keep.solid(qx, qy, qz)
            val symbolsOf = set.set
            val step = if (symbolsOf.size > n) n else 1
            card.symbol = symbolsOf[(k + flips * step) % symbolsOf.size]
        }
    }

    private fun drawBodies(c: EffectContext) {
        val opacity = intensity(c)
        MeshBatch.begin(Material.CUSTOM, Finish.SATIN, c.light, RIM, -1, true, true)
        val body = color(c, 0.5f)
        for (k in 0 until count) {
            Cards.body(cardsNow[k], Cards.withAlpha(body, opacity * cardAlpha[k]))
        }
        MeshBatch.end()
    }

    private fun drawFoil(c: EffectContext) {
        val opacity = intensity(c)
        val f = foil.get()
        val custom = f == Cards.Foil.CUSTOM
        MeshBatch.begin(f.material, Finish.METALLIC, c.light, RIM, -1, true, true)
        val tint = if (custom) foilTint.getColor(0.5f) else -1
        val shine = glint.get()
        for (k in 0 until count) {
            val sweep = (c.time * 0.45 + k.toDouble() * 0.37) % 1.8 - 0.4
            Cards.foil(cardsNow[k], Cards.withAlpha(tint, opacity * cardAlpha[k]), sweep, shine)
        }
        MeshBatch.end()
    }

    private fun drawArt(c: EffectContext) {
        val opacity = intensity(c)
        val ink = ColorUtil.shade(symbolColor.getColor(0.5f), c.light)
        for (k in 0 until count) {
            cardsNow[k].alpha = opacity * cardAlpha[k]
        }
        RenderState.decal(true)
        try {
            Cards.art(cardsNow, count, design.get().ordinal, ink, 0.9f)
        } finally {
            RenderState.decal(false)
        }
    }

    private fun drawPuff(c: EffectContext) {
        val a = intensity.getFloat() / 100.0f * (1.0 - puff).toFloat() * Easing.smoothstep(0.0f, 0.15f, puff.toFloat() * 4.0f)
        val light = ColorUtil.lerp(symbolColor.getColor(0.5f), if (foil.get() == Cards.Foil.CUSTOM) foilTint.getColor(0.5f) else -6488, 0.5f)
        val size = (0.2 + 0.5 * puff).toFloat() * size(c)
        Vfx.sprite(Textures.GLOW, deckX, deckY, deckZ, size.toDouble(), 0.0f, alpha(light, 0.7f * a))
        Vfx.sprite(Textures.SPARK, deckX, deckY, deckZ, (size * 0.4f).toDouble(), 0.0f, core(light, a))
        for (i in 0 until 6) {
            val ang = i.toDouble() * (Math.PI * 2) / 6.0 + 0.3
            val r = 0.08 + 0.35 * puff
            Vfx.sprite(Textures.SPARK, deckX + Math.cos(ang) * r, deckY + Math.sin(ang * 2.0) * 0.05 + 0.1 * puff, deckZ + Math.sin(ang) * r, 0.06f.toDouble(), 0.0f, core(light, a * 0.8f))
        }
    }

    fun stateForTest(): String {
        val sb = StringBuilder("art ").append(CardArt.stateForTest()).append(", symbols")
        for (k in 0 until count) {
            sb.append(' ').append(cardsNow[k].symbol)
        }
        return sb.toString()
    }

    enum class Arrangement(private val label: String, private val detail: String) : Displayable {
        ARC("Arc", "An arc round the chest"),
        ORBIT("Orbit", "All the way round"),
        CROWN("Crown above head", "A small ring above the head");

        override fun displayName(): String = label

        override fun description(): String = detail
    }

    companion object {
        private const val FLIP = 0.7
        private const val RIM = 0.14f
        private const val MAX_CARDS = 5

        @JvmStatic
        fun paintArtForTest() {
            CardArt.paintAllForTest()
        }
    }
}
