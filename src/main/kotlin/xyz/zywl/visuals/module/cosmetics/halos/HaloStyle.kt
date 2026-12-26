/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.cosmetics.halos

import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import xyz.zywl.visuals.fx.pass.FxPass
import xyz.zywl.visuals.module.cosmetics.CosmeticContext
import xyz.zywl.visuals.module.cosmetics.CosmeticStyle
import xyz.zywl.visuals.module.cosmetics.art.Placed
import xyz.zywl.visuals.module.cosmetics.art.Solid
import xyz.zywl.visuals.module.cosmetics.art.Space
import xyz.zywl.visuals.render.Textures
import xyz.zywl.visuals.render.Vfx
import xyz.zywl.visuals.render.material.Finish
import xyz.zywl.visuals.render.material.Material
import xyz.zywl.visuals.render.material.MeshBatch

internal abstract class HaloStyle(key: String) : CosmeticStyle(key) {
    protected open val level = 0.70
    protected open val floats = 1.0

    protected open fun uses(pass: FxPass): Boolean = pass != FxPass.TRANSLUCENT

    protected abstract fun paint(c: CosmeticContext, pass: FxPass)

    final override fun draw(c: CosmeticContext, pass: FxPass) {
        if (uses(pass)) paint(c, pass)
    }

    protected fun height(c: CosmeticContext): Double =
        level + c.lift + (if (c.worn) 0.045 else 0.0) + floats * (0.015 * sin(c.time * 1.8) + c.move.bob * 0.35)

    protected fun ring(c: CosmeticContext, spin: Double = 0.0, dy: Double = 0.0): Placed {
        val s = c.place.reset().at(0.0, height(c) + dy, 0.0).turnX(-PI / 2 + c.tilt).turnZ(spin)
        s.scale = c.size
        return s
    }

    protected fun around(c: CosmeticContext, angle: Double, radius: Double, dy: Double = 0.0): Placed {
        val s = c.place.reset()
        val x = cos(angle) * radius * c.size
        val z = sin(angle) * radius * c.size
        val y = dy * c.size
        s.at(x, height(c) + y * cos(c.tilt) - z * sin(c.tilt) * -1.0, z * cos(c.tilt) + y * sin(c.tilt))
        s.turnX(c.tilt).turnY(PI / 2 - angle)
        s.scale = c.size
        return s
    }

    protected fun loop(c: CosmeticContext, s: Space, radius: Double, width: Double, color: Int, z: Double = 0.0) {
        val n = max(24, min(96, ceil(PI * 2 * radius / width * 5.0).toInt()))
        val soft = dim(color, 6.6 / (n * width / radius))
        for (i in 0 until n) {
            val a = PI * 2 * i / n
            s.point(cos(a) * radius, sin(a) * radius, z)
            Vfx.sprite(Textures.GLOW, s.x, s.y, s.z, width * 1.5 * c.size, 0.0f, soft)
        }
    }

    protected fun trail(c: CosmeticContext, s: Space, x: DoubleArray, y: DoubleArray, n: Int, radius: Double, width: Double, color: Int, z: Double = 0.0) {
        val soft = dim(color, 0.42)
        for (i in 0 until n) {
            s.point(x[i] * radius, y[i] * radius, z)
            Vfx.sprite(Textures.GLOW, s.x, s.y, s.z, width * 1.5 * c.size, 0.0f, soft)
        }
    }

    private fun dim(color: Int, share: Double): Int {
        val alpha = (color ushr 24) * min(1.0, share)
        return (Math.round(alpha).toInt() shl 24) or (color and 0xFFFFFF)
    }

    protected fun orbit(c: CosmeticContext, s: Space, radius: Double, color: Int) {
        for (i in 0 until LOOP) {
            val a = PI * 2 * i / LOOP
            val b = PI * 2 * (i + 1) / LOOP
            s.point(cos(a) * radius, sin(a) * radius, 0.0)
            val x = s.x
            val y = s.y
            val z = s.z
            s.point(cos(b) * radius, sin(b) * radius, 0.0)
            Vfx.line(Textures.LINE_CORE, x, y, z, s.x, s.y, s.z, 0.010 * c.size, color, color)
        }
    }

    protected fun torus(s: Space, radius: Double, thick: Double, flat: Double, color: Int, glint: Float, z: Double = 0.0) {
        for (i in 0 until LOOP) {
            val a = PI * 2 * i / LOOP
            Solid.point(i, cos(a) * radius, sin(a) * radius, z, thick, color)
        }
        Solid.tube(s, LOOP, 10, true, flat, false, glint)
    }

    protected inline fun mesh(c: CosmeticContext, material: Material, finish: Finish, rim: Float, rimColor: Int, light: Float = c.light, draw: () -> Unit) {
        MeshBatch.begin(material, finish, light, rim, rimColor, true, true)
        draw()
        MeshBatch.end()
    }

    protected fun glow(c: CosmeticContext, s: Space, x: Double, y: Double, z: Double, size: Double, color: Int, alpha: Float) {
        s.point(x, y, z)
        Vfx.sprite(Textures.GLOW, s.x, s.y, s.z, size * c.size, 0.0f, tinted(color, alpha * c.glow))
    }

    protected companion object {
        const val LOOP = 48
    }
}
