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

internal abstract class PanelWings(key: String) : WingStyle(key) {
    protected abstract val fore: Panel
    protected abstract val hind: Panel
    protected abstract val foreArt: ArtTexture
    protected abstract val hindArt: ArtTexture
    protected open val shutFore = -0.55
    protected open val shutHind = 0.45
    protected open val openHind = 0.0

    override val lag = 0.55
    override val curl = -0.12
    override val beat = 1.25

    protected abstract fun look(c: CosmeticContext, look: ArtLook)

    protected fun panels(c: CosmeticContext, s: WingBend, side: Int) {
        val behind = seenFromBehind(c, s, 0.5, 0.2)
        if (behind) hind(c, side)
        fore(c, side)
        if (!behind) hind(c, side)
    }

    private fun fore(c: CosmeticContext, side: Int) {
        look(c, light(c))
        if (!ArtBatch.begin(foreArt, c.look)) return
        val folded = 1.0 - spread(c).coerceIn(0.0, 1.1)
        fore.draw(bend(c, side), shutFore * folded, 0.012, 1.0, -1)
        ArtBatch.end()
    }

    private fun hind(c: CosmeticContext, side: Int) {
        look(c, light(c))
        if (!ArtBatch.begin(hindArt, c.look)) return
        val folded = 1.0 - spread(c).coerceIn(0.0, 1.1)
        val late = 0.16 * c.move.beat * c.strength * sin(c.move.flap(pace * c.tempo) - 0.9)
        hind.draw(bend(c, side, open = -0.05), openHind + shutHind * folded + late, -0.012, 1.0, -1)
        ArtBatch.end()
    }

    private fun light(c: CosmeticContext): ArtLook {
        c.look.reset()
        c.look.light = c.light
        c.look.time = (c.time % 3600.0).toFloat()
        return c.look
    }

    override fun wing(c: CosmeticContext, s: WingBend, side: Int, pass: FxPass) {
        if (pass == FxPass.SOLID) panels(c, s, side)
    }
}
