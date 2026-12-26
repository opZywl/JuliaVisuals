/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.cosmetics.wings

import xyz.zywl.visuals.fx.pass.FxPass
import xyz.zywl.visuals.module.cosmetics.CosmeticContext
import xyz.zywl.visuals.module.cosmetics.Flakes
import xyz.zywl.visuals.module.cosmetics.art.ArtLook
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.material.Finish
import xyz.zywl.visuals.render.material.Material

internal class BoneWings : MembraneWings("bone") {
    private val bone = color("color", "Bones", "The color of the bones.", 0xEFE6CF)
    private val soul = color("soul", "Soul", "The ghostly light between them.", 0x43F2C0)
    private val ghost = toggle("ghost", "Soul Veil", "A thin veil of light where the skin used to be.", true)

    override val reach = 1.22
    override val rig = MembraneRig(
        MembraneRig.Shape(
            upper = 0.40, fore = 0.46, a1 = 70.0, a2 = 38.0, shut1 = 86.0, shut2 = 2.0, hipX = 0.03, hipY = -0.52, scallop = 0.16, billow = 0.040,
            fingers = arrayOf(
                MembraneRig.Finger(14.0, -56.0, 0.92, -0.60),
                MembraneRig.Finger(-20.0, -68.0, 0.98, -0.46),
                MembraneRig.Finger(-52.0, -80.0, 0.94, -0.28),
                MembraneRig.Finger(-84.0, -94.0, 0.82, -0.05),
            ),
        ),
    )
    override val art = Hide(seed = 17, tears = 4, holes = 3, glowVeins = 1.0, folds = 0.3).texture("bone veil")

    override fun look(c: CosmeticContext, look: ArtLook) {
        look.palette(rgb(soul), ColorUtil.shade(rgb(soul), 0.35f), ColorUtil.brighten(rgb(soul), 0.5f)).effect(ArtLook.ENERGY, 1.0f, 1.0f)
        look.opacity = 0.42f * (0.5f + 0.5f * c.glow)
    }

    override fun bones(c: CosmeticContext, s: WingBend) {
        val ivory = rgb(bone)
        val worn = ColorUtil.shade(ivory, 0.62f)
        mesh(c, Material.CUSTOM, Finish.SATIN, 0.45f, rgb(soul)) {
            rig.armBones(s, 0.028, 0.030, ivory, worn, 0.06f)
            rig.fingerBones(s, 0.017, 0.013, ivory, worn, 0.06f)
            rig.claw(s, rig.wristX(), rig.wristY(), Math.toRadians(96.0), 0.17, 0.022, -0.9, ivory, worn, 0.15f)
        }
    }

    override fun wing(c: CosmeticContext, s: WingBend, side: Int, pass: FxPass) {
        if (pass == FxPass.SOLID) {
            bones(c, s)
            return
        }
        if (ghost.get()) membranes(c, s)
        halo(c, s, 0.55, -0.05, 1.9, rgb(soul), 0.13f)
    }

    override fun shed(c: CosmeticContext) {
        both(c) { s, side -> loose(c, s, if (side > 0) 0 else 1, 2.4, Flakes.Kind.GLOW, 0.2, 1.4, -0.8, 0.4, 0.11, 1.5, rgb(soul), 0.28, -0.1, 0.8, 0.05) }
    }
}
