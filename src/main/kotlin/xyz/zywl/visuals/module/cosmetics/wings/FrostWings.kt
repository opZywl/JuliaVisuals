/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.cosmetics.wings

import kotlin.math.cos
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin
import xyz.zywl.visuals.fx.pass.FxPass
import xyz.zywl.visuals.module.cosmetics.CosmeticContext
import xyz.zywl.visuals.module.cosmetics.Flakes
import xyz.zywl.visuals.module.cosmetics.art.Solid
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Textures
import xyz.zywl.visuals.render.Vfx
import xyz.zywl.visuals.render.material.Finish
import xyz.zywl.visuals.render.material.Material
import xyz.zywl.visuals.render.material.MeshBatch

internal class FrostWings : WingStyle("frost") {
    private val ice = color("color", "Ice", "The color of the crystals.", 0x8FD9FF)
    private val core = color("core", "Core", "The bright heart of each crystal.", 0xF1FCFF)
    private val glow = color("glow", "Glow", "The cold light around them.", 0x4FA9FF)
    private val snow = toggle("snow", "Snowflakes", "Snowflakes drift off the wings.", true)

    override val reach = 1.14
    override val beat = 0.8
    private val rig = FeatherRig(
        FeatherRig.Bones(upper = 0.34, fore = 0.42, hand = 0.30, a1 = 64.0, a2 = 30.0, a3 = -14.0),
        FeatherRig.Row(count = 10, from = 0.10, to = 1.0, inner = -100.0, outer = -2.0, near = 0.46, far = 1.04, width = 0.105, z = 0.0, bow = 0.0, drop = 0.10, shade = 1.0),
        FeatherRig.Row(count = 9, from = 0.04, to = 0.94, inner = -94.0, outer = 14.0, near = 0.22, far = 0.44, width = 0.085, z = 0.045, bow = 0.0, drop = 0.10, shade = 1.0),
        FeatherRig.Row(count = 8, from = 0.0, to = 0.96, inner = -70.0, outer = 62.0, near = 0.12, far = 0.22, width = 0.062, z = 0.020, bow = 0.0, drop = 0.0, shade = 1.0),
    )

    override fun uses(pass: FxPass): Boolean = true

    override fun prepare(c: CosmeticContext, pass: FxPass) {
        rig.pose(spread(c))
    }

    override fun wing(c: CosmeticContext, s: WingBend, side: Int, pass: FxPass) {
        when (pass) {
            FxPass.SOLID -> {
                MeshBatch.begin(Material.CUSTOM, Finish.PEARLESCENT, 0.35f + 0.65f * c.light, 0.35f, rgb(core), true, true)
                crystals(s, 0.52, ColorUtil.shade(rgb(ice), 0.58f), ColorUtil.lerp(rgb(ice), rgb(core), 0.35f))
                MeshBatch.end()
            }
            FxPass.TRANSLUCENT -> {
                MeshBatch.begin(Material.CUSTOM, Finish.GLASS, 0.35f + 0.65f * c.light, 0.7f, rgb(core), true, false)
                crystals(s, 1.0, tinted(ColorUtil.shade(rgb(ice), 0.82f), 0.46f), tinted(rgb(core), 0.62f))
                MeshBatch.end()
            }
            else -> {
                halo(c, s, 0.45, 0.15, 1.9, rgb(glow), 0.20f)
                halo(c, s, 0.95, 0.05, 1.5, rgb(glow), 0.13f)
                for (i in 0 until rig.count step 3) {
                    val blink = max(0.0, sin(c.time * 2.1 + i * 1.7)).pow(6.0).toFloat()
                    if (blink < 0.05f) continue
                    s.point(rig.x[i] + cos(rig.angle[i]) * rig.length[i] * 0.72, rig.y[i] + sin(rig.angle[i]) * rig.length[i] * 0.72, rig.z[i] + 0.03)
                    Vfx.sprite(Textures.SPARKLE, s.x, s.y, s.z, 0.13 * c.size * blink, 0.0f, tinted(rgb(core), blink * c.glow))
                }
            }
        }
    }

    private fun crystals(s: WingBend, fat: Double, base: Int, tip: Int) {
        for (i in 0 until rig.count) {
            val r = rig.width[i] * 0.5 * fat * (0.85 + 0.3 * hash(i, 3))
            Solid.prism(s, rig.x[i], rig.y[i], rig.z[i], rig.angle[i], rig.length[i] * (0.86 + 0.22 * hash(i, 9)), r, 6, hash(i, 4) * 1.04, 0.55, 0.70 + 0.12 * hash(i, 6), base, tip, 0.35f)
        }
    }

    override fun shed(c: CosmeticContext) {
        if (!snow.get()) return
        both(c) { s, side -> loose(c, s, if (side > 0) 0 else 1, 3.6, Flakes.Kind.SNOW, 0.2, 1.3, -0.8, 0.5, 0.085, 2.3, rgb(core), -0.18, 0.05, 0.5, 0.18, 0.06) }
    }
}
