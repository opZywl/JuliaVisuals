/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.cosmetics.wings

import xyz.zywl.visuals.module.cosmetics.CosmeticContext
import xyz.zywl.visuals.module.cosmetics.art.ArtLook
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.material.Finish
import xyz.zywl.visuals.render.material.Material

internal class DragonWings : MembraneWings("dragon") {
    private val scales = color("color", "Scales", "The arms and the fingers.", 0x1F7A4D)
    private val skin = color("skin", "Membrane", "The skin between the fingers.", 0xE0A23A)
    private val horn = color("horn", "Horns", "The claws and the spikes.", 0xF2E3BE)

    override val reach = 1.30
    override val lag = 1.0
    override val rig = MembraneRig(
        MembraneRig.Shape(
            upper = 0.42, fore = 0.50, a1 = 66.0, a2 = 36.0, shut1 = 84.0, shut2 = 0.0, hipX = 0.03, hipY = -0.58, scallop = 0.075, billow = 0.070,
            fingers = arrayOf(
                MembraneRig.Finger(16.0, -52.0, 0.90, -0.45),
                MembraneRig.Finger(-12.0, -64.0, 0.98, -0.40),
                MembraneRig.Finger(-39.0, -74.0, 0.98, -0.30),
                MembraneRig.Finger(-65.0, -86.0, 0.94, -0.18),
                MembraneRig.Finger(-90.0, -98.0, 0.86, 0.0),
            ),
        ),
    )
    override val art = Hide(seed = 8, folds = 0.75, veins = 0.75, edge = 0.65).texture("dragon")

    override fun look(c: CosmeticContext, look: ArtLook) {
        look.palette(rgb(skin), ColorUtil.lerp(rgb(skin), rgb(scales), 0.75f), ColorUtil.shade(rgb(skin), 0.50f))
            .rim(rgb(skin), 0.25f)
            .surface(0.40f, 0.10f, 1.0f)
    }

    override fun bones(c: CosmeticContext, s: WingBend) {
        val hide = rgb(scales)
        val tip = rgb(horn)
        mesh(c, Material.CUSTOM, Finish.SATIN, 0.35f, ColorUtil.brighten(hide, 0.4f)) {
            rig.armBones(s, 0.056, 0.012, hide, ColorUtil.brighten(hide, 0.12f), 0.10f)
            rig.fingerBones(s, 0.027, 0.006, hide, tip, 0.10f)
            rig.claw(s, rig.wristX(), rig.wristY(), Math.toRadians(80.0), 0.24, 0.038, -0.8, tip, tip, 0.35f)
            for (i in 0 until 5) {
                val t = 0.14 + 0.16 * i
                rig.spike(s, t, 0.12 - 0.008 * i, 0.024, tip)
            }
        }
        mesh(c, Material.CUSTOM, Finish.PEARLESCENT, 0.2f, tip) { rig.scales(s, 0.056, ColorUtil.shade(hide, 0.80f), ColorUtil.brighten(hide, 0.28f)) }
    }
}
