/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.cosmetics.glasses

import xyz.zywl.visuals.fx.pass.FxPass
import xyz.zywl.visuals.module.cosmetics.CosmeticContext
import xyz.zywl.visuals.module.cosmetics.CosmeticStyle
import xyz.zywl.visuals.module.cosmetics.art.ArtLook
import xyz.zywl.visuals.module.cosmetics.art.Solid
import xyz.zywl.visuals.module.cosmetics.art.Space
import xyz.zywl.visuals.render.material.Finish
import xyz.zywl.visuals.render.material.Material
import xyz.zywl.visuals.render.material.MeshBatch

internal abstract class GlassesStyle(key: String) : CosmeticStyle(key) {
    protected open val level = 0.190
    protected open val stand = 0.312
    protected open val wrap = 0.32
    private val front = Front()

    protected open fun uses(pass: FxPass): Boolean = pass != FxPass.GLOW

    protected abstract fun frame(c: CosmeticContext, s: Front)

    protected open fun lens(c: CosmeticContext, s: Front) {
    }

    protected open fun shine(c: CosmeticContext, s: Front) {
    }

    final override fun draw(c: CosmeticContext, pass: FxPass) {
        if (!uses(pass)) return
        val slip = c.move.sneak * c.open
        front.pose(level + c.lift - 0.055 * slip, stand + padding(c) + 0.012 * slip, c.size, 0.22 * slip, c.tilt, wrap)
        when (pass) {
            FxPass.SOLID -> frame(c, front)
            FxPass.TRANSLUCENT -> lens(c, front)
            else -> shine(c, front)
        }
    }

    protected fun padding(c: CosmeticContext): Double = if (c.worn) 0.045 else 0.0

    protected inline fun mesh(c: CosmeticContext, material: Material, finish: Finish, rim: Float, rimColor: Int, draw: () -> Unit) {
        MeshBatch.begin(material, finish, c.light, rim, rimColor, true, true)
        draw()
        MeshBatch.end()
    }

    protected fun glass(c: CosmeticContext, top: Int, bottom: Int, shine: Int, opacity: Float, mirror: Float): ArtLook {
        val look = c.look.reset().palette(top, bottom, shine).effect(ArtLook.LENS, c.strength.toFloat(), 1.0f).surface(0.7f, mirror, 0.0f)
        look.light = c.light
        look.time = ((c.time * c.tempo) % 3600.0).toFloat()
        look.opacity = opacity
        return look
    }

    protected fun arms(c: CosmeticContext, hx: Double, hy: Double, thick: Double, tall: Double, color: Int, tip: Int, glint: Float) {
        val s = c.place.reset()
        val ear = level + 0.028 + c.lift
        for (side in intArrayOf(1, -1)) {
            front.point(hx * side, hy, 0.0)
            val x = front.x
            val y = front.y
            val z = front.z
            val e = side * (EDGE + padding(c) + thick)
            Solid.point(0, x, y, z, thick, color)
            Solid.point(1, x + (e - x) * 0.80, y, z - 0.008, thick, color)
            Solid.point(2, e, y + (ear - y) * 0.06, z - 0.034, thick, color)
            Solid.point(3, e, y + (ear - y) * 0.50, z - 0.16, thick * 0.92, color)
            Solid.point(4, e, ear, 0.02, thick * 0.92, color)
            Solid.point(5, e, ear - 0.012, -0.036, thick * 1.05, tip)
            Solid.point(6, e, ear - 0.050, -0.078, thick * 1.10, tip)
            Solid.point(7, e, ear - 0.092, -0.100, thick * 0.85, tip)
            Solid.point(8, e, ear - 0.100, -0.102, 0.0, tip)
            Solid.tube(s, 9, 6, false, tall, true, glint)
        }
    }

    protected fun strap(c: CosmeticContext, y: Double, half: Double, from: Double, color: Int, stripe: Int) {
        val s = c.place.reset()
        val e = EDGE + padding(c) + 0.003
        val o = e + 0.012
        val m = level + c.lift + y
        band(s, m, half, e, o, from, color)
        band(s, m, half * 0.34, e, o + 0.003, from, stripe)
    }

    private fun band(s: Space, m: Double, half: Double, e: Double, o: Double, from: Double, color: Int) {
        Solid.box(s, e, m - half, -o, o, m + half, from, color, 0.0f)
        Solid.box(s, -o, m - half, -o, -e, m + half, from, color, 0.0f)
        Solid.box(s, -e, m - half, -o, e, m + half, -e, color, 0.0f)
    }

    protected fun link(s: Space, x: Double, y: Double, rise: Double, thick: Double, flat: Double, color: Int, glint: Float, z: Double = 0.0) {
        for (i in 0..6) {
            val t = i / 3.0 - 1.0
            Solid.point(i, x * t, y + rise * (1.0 - t * t), z, thick, color)
        }
        Solid.tube(s, 7, 8, false, flat, false, glint)
    }

    companion object {
        const val EDGE = 0.2830
    }
}
