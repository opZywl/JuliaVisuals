/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.cosmetics.wings

import xyz.zywl.visuals.module.cosmetics.CosmeticContext
import xyz.zywl.visuals.module.cosmetics.Flakes
import xyz.zywl.visuals.module.cosmetics.art.ArtLook
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.material.Finish
import xyz.zywl.visuals.render.material.Material

internal class LittleBatWings : MembraneWings("littleBat") {
    private val skin = color("color", "Membrane", "The skin of the wings.", 0x8A5BD6)
    private val fur = color("fur", "Arms", "The soft arms and fingers.", 0x2B1C45)
    private val hearts = toggle("hearts", "Hearts", "Tiny hearts pop out when the wings flap.", true)

    override val reach = 0.74
    override val beat = 1.5
    override val pace = 1.9
    override val lag = 0.9
    override val rootY = -0.24
    override val rig = MembraneRig(
        MembraneRig.Shape(
            upper = 0.34, fore = 0.38, a1 = 70.0, a2 = 26.0, shut1 = 84.0, shut2 = 0.0, hipX = 0.04, hipY = -0.42, scallop = 0.15, billow = 0.05,
            fingers = arrayOf(
                MembraneRig.Finger(-6.0, -50.0, 0.66, -0.5),
                MembraneRig.Finger(-46.0, -72.0, 0.74, -0.3),
                MembraneRig.Finger(-84.0, -92.0, 0.68, 0.0),
            ),
        ),
    )
    override val art = Hide(seed = 12, folds = 0.22, veins = 0.25, edge = 0.35).texture("little bat")

    override fun look(c: CosmeticContext, look: ArtLook) {
        look.palette(rgb(skin), rgb(fur), ColorUtil.shade(rgb(skin), 0.6f)).rim(ColorUtil.brighten(rgb(skin), 0.5f), 0.45f).surface(0.25f, 0.0f, 0.7f)
    }

    override fun bones(c: CosmeticContext, s: WingBend) {
        val arm = rgb(fur)
        mesh(c, Material.CUSTOM, Finish.MATTE, 0.45f, rgb(skin)) {
            rig.armBones(s, 0.050, 0.016, arm, arm, 0.0f)
            rig.fingerBones(s, 0.028, 0.004, arm, arm, 0.0f)
            rig.claw(s, rig.wristX(), rig.wristY(), Math.toRadians(88.0), 0.13, 0.030, -0.5, ColorUtil.brighten(arm, 0.5f), ColorUtil.brighten(arm, 0.7f), 0.2f)
        }
    }

    override fun shed(c: CosmeticContext) {
        if (!hearts.get()) return
        both(c) { s, side -> loose(c, s, if (side > 0) 0 else 1, 0.8 * (c.move.beat / 0.2).coerceIn(0.3, 1.6), Flakes.Kind.HEART, 0.4, 1.0, -0.4, 0.3, 0.075, 1.3, ColorUtil.lerp(rgb(skin), 0xFFFF8FC0.toInt(), 0.6f), 0.30, -0.05, 0.8, 0.08) }
    }
}
