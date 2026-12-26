/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.cosmetics.wings

import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt
import xyz.zywl.visuals.fx.pass.FxPass
import xyz.zywl.visuals.module.cosmetics.CosmeticContext
import xyz.zywl.visuals.module.cosmetics.CosmeticStyle
import xyz.zywl.visuals.module.cosmetics.Flakes
import xyz.zywl.visuals.render.Textures
import xyz.zywl.visuals.render.Vfx

internal abstract class WingStyle(key: String) : CosmeticStyle(key) {
    protected open val rootX = 0.075
    protected open val rootY = -0.17
    protected open val rootZ = 0.152
    protected open val lag = 1.15
    protected open val curl = -0.20
    protected open val roll = 0.0
    protected open val beat = 1.0
    protected open val pace = 1.0
    protected open val bias = 0.0
    protected open val reach = 1.0

    protected open fun uses(pass: FxPass): Boolean = pass != FxPass.TRANSLUCENT

    protected open fun prepare(c: CosmeticContext, pass: FxPass) {
    }

    protected abstract fun wing(c: CosmeticContext, s: WingBend, side: Int, pass: FxPass)

    final override fun draw(c: CosmeticContext, pass: FxPass) {
        if (!uses(pass)) return
        prepare(c, pass)
        val far = if (c.cam.posX > 0.0) -1 else 1
        for (side in intArrayOf(far, -far)) wing(c, bend(c, side), side, pass)
    }

    protected fun spread(c: CosmeticContext): Double = c.move.spread * (0.45 + 0.55 * c.open)

    protected fun bend(
        c: CosmeticContext, side: Int, size: Double = 1.0, roll: Double = 0.0, dy: Double = 0.0, dz: Double = 0.0,
        beat: Double = 1.0, late: Double = 0.0, open: Double = 0.0,
    ): WingBend {
        val m = c.move
        val rest = max(-0.35, m.open + bias + open + (1.0 - c.open) * 0.95 + side * m.turn * 0.22)
        val power = m.beat * this.beat * beat * c.strength
        val sway = 0.03 * sin(m.stride * 0.5 + (if (side > 0) 0.0 else 0.6)) * m.run
        return c.bend
            .pose(side.toDouble(), size * reach * c.size, rest, power, m.flap(pace * c.tempo) - late, lag, curl, this.roll + roll + m.raise + sway + c.lift, 0.0)
            .root(rootX, rootY + dy + m.bob * 0.5, rootZ + dz + if (c.worn) WORN else 0.0)
    }

    protected fun seenFromBehind(c: CosmeticContext, s: WingBend, x: Double = 0.55, y: Double = 0.0): Boolean {
        s.map(x, y, 0.0, 0.0, 0.0, 1.0)
        return (c.cam.posX - s.x) * s.nx + (c.cam.posY - s.y) * s.ny + (c.cam.posZ - s.z) * s.nz > 0.0
    }

    protected fun halo(c: CosmeticContext, s: WingBend, x: Double, y: Double, size: Double, color: Int, alpha: Float) {
        s.point(x, y, 0.0)
        val dx = s.x - c.cam.posX
        val dy = s.y - c.cam.posY
        val dz = s.z - c.cam.posZ
        val away = BEHIND * c.size / max(1.0E-4, sqrt(dx * dx + dy * dy + dz * dz))
        Vfx.sprite(Textures.GLOW, s.x + dx * away, s.y + dy * away, s.z + dz * away, size * c.size, 0.0f, tinted(color, alpha * c.glow))
    }

    protected fun loose(
        c: CosmeticContext, s: WingBend, slot: Int, perSecond: Double, kind: Flakes.Kind,
        x0: Double, x1: Double, y0: Double, y1: Double, size: Double, life: Double, color: Int,
        rise: Double, pull: Double, drag: Double, swing: Double, spread: Double = 0.12,
    ) {
        repeat(c.due(slot, perSecond)) {
            release(c, s, c.rnd(x0, x1), c.rnd(y0, y1), 0.0, kind, size, life, color, rise, pull, drag, swing, spread)
        }
    }

    protected inline fun both(c: CosmeticContext, action: (WingBend, Int) -> Unit) {
        action(bend(c, 1), 1)
        action(bend(c, -1), -1)
    }

    companion object {
        const val WORN = 0.05
        private const val BEHIND = 0.75
    }
}
