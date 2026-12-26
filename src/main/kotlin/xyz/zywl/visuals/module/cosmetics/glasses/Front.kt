/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.cosmetics.glasses

import kotlin.math.cos
import kotlin.math.sin
import xyz.zywl.visuals.module.cosmetics.art.Space

internal class Front : Space() {
    private var cy = 0.0
    private var cz = 0.0
    private var size = 1.0
    private var wrap = 0.0
    private var leanC = 1.0
    private var leanS = 0.0
    private var rollC = 1.0
    private var rollS = 0.0

    fun pose(y: Double, z: Double, size: Double, lean: Double, roll: Double, wrap: Double): Front {
        cy = y
        cz = z
        this.size = size
        this.wrap = wrap
        leanC = cos(lean)
        leanS = sin(lean)
        rollC = cos(roll)
        rollS = sin(roll)
        return this
    }

    override fun map(px: Double, py: Double, pz: Double, mx: Double, my: Double, mz: Double) {
        val a = px * size
        val b = py * size
        val d = pz * size - wrap * a * a
        val slope = 2.0 * wrap * a
        val ex = mx + slope * mz
        val ez = mz - slope * mx
        val fy = b * rollC + a * rollS
        val gy = my * rollC + ex * rollS
        x = a * rollC - b * rollS
        y = cy + fy * leanC - d * leanS
        z = cz + fy * leanS + d * leanC
        nx = ex * rollC - my * rollS
        ny = gy * leanC - ez * leanS
        nz = gy * leanS + ez * leanC
    }
}
