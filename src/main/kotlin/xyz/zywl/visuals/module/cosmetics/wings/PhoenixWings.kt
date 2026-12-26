/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.cosmetics.wings

import kotlin.math.sin
import xyz.zywl.visuals.fx.pass.FxPass
import xyz.zywl.visuals.module.cosmetics.CosmeticContext
import xyz.zywl.visuals.module.cosmetics.Flakes
import xyz.zywl.visuals.module.cosmetics.art.ArtLook

internal class PhoenixWings : FeatherWings("phoenix") {
    private val flame = color("color", "Flame", "The main color of the fire.", 0xFF8A1C)
    private val deep = color("deep", "Deep Flame", "The darker fire at the tips.", 0xD4150F)
    private val heart = color("heart", "Heart", "The brightest part, close to the back.", 0xFFF0A0)
    private val embers = toggle("embers", "Embers", "Embers rise from the wings.", true)

    override val reach = 1.18
    override val lag = 1.35
    override val rig = FeatherRig(
        FeatherRig.Bones(upper = 0.38, fore = 0.46, hand = 0.36, a1 = 62.0, a2 = 34.0, a3 = -14.0),
        FeatherRig.Row(count = 15, from = 0.08, to = 1.0, inner = -108.0, outer = -10.0, near = 0.56, far = 1.06, width = 0.230, z = -0.012, bow = 0.30, drop = 0.06, power = 1.05, shade = 1.0),
        FeatherRig.Row(count = 13, from = 0.06, to = 0.98, inner = -104.0, outer = -12.0, near = 0.38, far = 0.66, width = 0.210, z = 0.004, bow = 0.28, drop = 0.06, power = 1.05, shade = 1.0),
        FeatherRig.Row(count = 13, from = 0.02, to = 0.97, inner = -98.0, outer = -8.0, near = 0.22, far = 0.36, width = 0.176, z = 0.020, bow = 0.20, drop = 0.0, power = 1.05, shade = 1.0),
    )
    override val arts = arrayOf(Plume(seed = 61, notches = 5, tipFrom = 0.5, tip = 1.0, body = 0.48, barbs = 0.55, fluff = 0.0, lean = 0.22).texture("phoenix"))

    override fun art(row: Int): Int = 0

    override fun tone(i: Int): Int {
        val v = Math.round(40 + 200 * hash(i, 17)).toInt()
        return OPAQUE or (v shl 16) or (v shl 8) or v
    }

    override fun look(c: CosmeticContext, row: Int, look: ArtLook) {
        look.palette(rgb(flame), rgb(deep), rgb(heart)).glow(rgb(flame), 0.75f + 0.35f * c.glow).effect(ArtLook.FIRE, 0.30f, 1.0f)
    }

    override fun wing(c: CosmeticContext, s: WingBend, side: Int, pass: FxPass) {
        super.wing(c, s, side, pass)
        if (pass != FxPass.GLOW) return
        val flicker = (0.9 + 0.1 * sin(c.time * 11.0 + side)).toFloat()
        halo(c, s, 0.40, 0.12, 1.9, rgb(flame), 0.34f * flicker)
        halo(c, s, 0.85, -0.05, 1.9, rgb(deep), 0.30f * flicker)
        halo(c, s, 0.12, 0.05, 0.8, rgb(heart), 0.30f * flicker)
    }

    override fun shed(c: CosmeticContext) {
        if (!embers.get()) return
        both(c) { s, side -> loose(c, s, if (side > 0) 0 else 1, 11.0, Flakes.Kind.EMBER, 0.2, 1.4, -0.8, 0.5, 0.040, 1.2, if (c.rnd() < 0.6) rgb(flame) else rgb(heart), 0.55, -0.35, 0.8, 0.14, 0.18) }
    }
}
