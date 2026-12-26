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
import xyz.zywl.visuals.module.cosmetics.art.ArtBatch
import xyz.zywl.visuals.module.cosmetics.art.ArtLook
import xyz.zywl.visuals.module.cosmetics.art.ArtTexture
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.material.Finish
import xyz.zywl.visuals.render.material.Material
import xyz.zywl.visuals.render.material.MeshBatch

internal abstract class MembraneWings(key: String) : WingStyle(key) {
    protected abstract val rig: MembraneRig
    protected abstract val art: ArtTexture
    protected open val thick = 0.030
    protected open val knob = 0.012
    protected open val fold = 1.0

    protected abstract fun look(c: CosmeticContext, look: ArtLook)

    protected abstract fun bones(c: CosmeticContext, s: WingBend)

    override fun prepare(c: CosmeticContext, pass: FxPass) {
        rig.pose(spread(c) * fold)
    }

    override fun wing(c: CosmeticContext, s: WingBend, side: Int, pass: FxPass) {
        if (pass != FxPass.SOLID) return
        bones(c, s)
        membranes(c, s)
    }

    protected fun membranes(c: CosmeticContext, s: WingBend) {
        look(c, c.look.reset())
        c.look.light = c.light
        c.look.time = (c.time % 3600.0).toFloat()
        if (!ArtBatch.begin(art, c.look)) return
        val puff = 0.030 * sin(c.move.flap(pace * c.tempo) - 1.0) * (c.move.beat / 0.2).coerceIn(0.4, 1.6)
        for (i in 0 until rig.panels) rig.membrane(s, i, puff, -1, ColorUtil.shade(-1, 0.86f))
        ArtBatch.end()
    }

    protected fun mesh(c: CosmeticContext, material: Material, finish: Finish, rim: Float, rimColor: Int, draw: () -> Unit) {
        MeshBatch.begin(material, finish, c.light, rim, rimColor, true, true)
        draw()
        MeshBatch.end()
    }
}
