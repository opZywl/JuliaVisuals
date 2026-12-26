/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.cosmetics.art

import kotlin.math.cos
import kotlin.math.sin

internal abstract class Space {
    @JvmField var x = 0.0
    @JvmField var y = 0.0
    @JvmField var z = 0.0
    @JvmField var nx = 0.0
    @JvmField var ny = 0.0
    @JvmField var nz = 1.0

    abstract fun map(px: Double, py: Double, pz: Double, mx: Double, my: Double, mz: Double)

    fun point(px: Double, py: Double, pz: Double) {
        map(px, py, pz, 0.0, 0.0, 1.0)
    }
}

internal class Placed : Space() {
    @JvmField var ox = 0.0
    @JvmField var oy = 0.0
    @JvmField var oz = 0.0
    @JvmField var scale = 1.0
    private val m = DoubleArray(9)

    init {
        reset()
    }

    fun reset(): Placed {
        ox = 0.0
        oy = 0.0
        oz = 0.0
        scale = 1.0
        m.fill(0.0)
        m[0] = 1.0
        m[4] = 1.0
        m[8] = 1.0
        return this
    }

    fun at(x: Double, y: Double, z: Double): Placed {
        ox = x
        oy = y
        oz = z
        return this
    }

    fun turnX(a: Double): Placed = spin(1, 2, a)

    fun turnY(a: Double): Placed = spin(2, 0, a)

    fun turnZ(a: Double): Placed = spin(0, 1, a)

    private fun spin(i: Int, j: Int, a: Double): Placed {
        val c = cos(a)
        val s = sin(a)
        for (r in 0 until 3) {
            val p = m[r * 3 + i]
            val q = m[r * 3 + j]
            m[r * 3 + i] = p * c + q * s
            m[r * 3 + j] = q * c - p * s
        }
        return this
    }

    override fun map(px: Double, py: Double, pz: Double, mx: Double, my: Double, mz: Double) {
        val a = px * scale
        val b = py * scale
        val c = pz * scale
        x = ox + m[0] * a + m[1] * b + m[2] * c
        y = oy + m[3] * a + m[4] * b + m[5] * c
        z = oz + m[6] * a + m[7] * b + m[8] * c
        nx = m[0] * mx + m[1] * my + m[2] * mz
        ny = m[3] * mx + m[4] * my + m[5] * mz
        nz = m[6] * mx + m[7] * my + m[8] * mz
    }
}
