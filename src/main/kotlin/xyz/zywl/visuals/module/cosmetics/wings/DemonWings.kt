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
import xyz.zywl.visuals.module.cosmetics.art.ArtTexture
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.material.Finish
import xyz.zywl.visuals.render.material.Material

internal class DemonWings : MembraneWings("demon") {
    private val skin = color("color", "Skin", "The color of the membrane.", 0x7A0F1C)
    private val dark = color("bones", "Bones", "The arms, the claws and the ragged edge.", 0x1D1216)
    private val fire = color("veins", "Veins", "The light running through the veins.", 0xFF4A1F)
    private val torn = toggle("torn", "Torn", "Rips and holes in the membrane.", true)

    override val reach = 1.20
    override val rig = MembraneRig(
        MembraneRig.Shape(
            upper = 0.40, fore = 0.46, a1 = 74.0, a2 = 42.0, shut1 = 86.0, shut2 = 4.0, hipX = 0.03, hipY = -0.52, scallop = 0.105, billow = 0.055,
            fingers = arrayOf(
                MembraneRig.Finger(8.0, -58.0, 0.92, -0.62),
                MembraneRig.Finger(-28.0, -70.0, 0.98, -0.42),
                MembraneRig.Finger(-60.0, -82.0, 0.94, -0.22),
                MembraneRig.Finger(-88.0, -94.0, 0.82, 0.0),
            ),
        ),
    )
    private val ripped = Hide(seed = 3, tears = 3, holes = 1, glowVeins = 0.9, folds = 0.6).texture("demon torn")
    private val whole = Hide(seed = 4, glowVeins = 0.9, folds = 0.6).texture("demon")

    override val art: ArtTexture
        get() = if (torn.get()) ripped else whole

    override fun look(c: CosmeticContext, look: ArtLook) {
        val beat = 0.55f + 0.45f * sin(c.time * 2.2).toFloat()
        look.palette(rgb(skin), rgb(dark), ColorUtil.shade(rgb(skin), 0.45f))
            .glow(rgb(fire), (0.30f + 0.65f * beat) * c.glow)
            .rim(rgb(fire), 0.35f)
            .surface(0.34f, 0.0f, 0.85f)
    }

    override fun bones(c: CosmeticContext, s: WingBend) {
        val bone = rgb(dark)
        val claw = ColorUtil.lerp(bone, -1, 0.22f)
        mesh(c, Material.CUSTOM, Finish.SATIN, 0.55f, rgb(fire)) {
            rig.armBones(s, 0.040, 0.012, bone, bone, 0.05f)
            rig.fingerBones(s, 0.023, 0.007, bone, claw, 0.05f)
            rig.claw(s, rig.wristX(), rig.wristY(), Math.toRadians(98.0), 0.20, 0.030, -0.9, bone, claw, 0.25f)
            rig.claw(s, rig.wristX() - 0.03, rig.wristY() - 0.01, Math.toRadians(142.0), 0.12, 0.022, -0.7, bone, claw, 0.25f)
        }
    }

    override fun wing(c: CosmeticContext, s: WingBend, side: Int, pass: FxPass) {
        super.wing(c, s, side, pass)
        if (pass == FxPass.GLOW) halo(c, s, 0.55, 0.05, 2.0, rgb(fire), 0.12f)
    }

    override fun shed(c: CosmeticContext) {
        both(c) { s, side -> loose(c, s, if (side > 0) 0 else 1, 1.8, Flakes.Kind.EMBER, 0.2, 1.4, -0.7, 0.5, 0.032, 1.4, rgb(fire), 0.35, -0.2, 0.6, 0.08) }
    }
}
