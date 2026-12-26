/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.cosmetics.wings

import xyz.zywl.visuals.fx.pass.FxPass
import xyz.zywl.visuals.module.cosmetics.CosmeticContext
import xyz.zywl.visuals.module.cosmetics.art.ArtBatch
import xyz.zywl.visuals.module.cosmetics.art.ArtLook
import xyz.zywl.visuals.module.cosmetics.art.ArtTexture
import xyz.zywl.visuals.render.ColorUtil

internal abstract class FeatherWings(key: String) : WingStyle(key) {
    protected abstract val rig: FeatherRig
    protected abstract val arts: Array<ArtTexture>

    protected abstract fun look(c: CosmeticContext, row: Int, look: ArtLook)

    protected open fun art(row: Int): Int = Math.min(row, arts.size - 1)

    protected open fun shown(i: Int): Boolean = true

    protected open fun tone(i: Int): Int = ColorUtil.shade(-1, (0.955 + 0.045 * hash(i, 5)).toFloat())

    override fun uses(pass: FxPass): Boolean = pass == FxPass.SOLID || pass == FxPass.GLOW

    override fun prepare(c: CosmeticContext, pass: FxPass) {
        rig.pose(spread(c))
    }

    override fun wing(c: CosmeticContext, s: WingBend, side: Int, pass: FxPass) {
        if (pass == FxPass.SOLID) feathers(c, s)
    }

    protected fun feathers(c: CosmeticContext, s: WingBend, grow: Double = 1.0) {
        val behind = seenFromBehind(c, s)
        val rows = rig.rows.size
        for (n in 0 until rows) {
            val row = if (behind) n else rows - 1 - n
            look(c, row, c.look.reset())
            c.look.light = c.light
            c.look.time = (c.time % 3600.0).toFloat()
            if (!ArtBatch.begin(arts[art(row)], c.look)) continue
            rig.each(behind) { i ->
                if (rig.row[i] == row && shown(i)) rig.feather(s, i, tone(i), grow)
            }
            ArtBatch.end()
        }
    }
}
