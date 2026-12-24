/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.fx

import xyz.zywl.visuals.render.Distortion
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.sqrt

object WarpShell {
    private const val AROUND = 32

    @JvmStatic
    fun draw(
        f: FxFrame,
        cx: Double,
        cy: Double,
        cz: Double,
        radius: Double,
        axX: Double,
        axY: Double,
        axZ: Double,
        along: Double,
        across: Double,
        dentX: Double,
        dentY: Double,
        dentZ: Double,
        dent: Double,
        dentWidth: Double,
        dome: Boolean,
        refraction: Float,
        tint: Int,
        rim: Float,
        alpha: Float,
        allowRefract: Boolean,
    ) {
        if (alpha <= 0.003f || radius <= 0.01) {
            return
        }
        val rings = if (dome) 9 else 18
        val latMin = if (dome) 0.0 else -PI / 2
        val latMax = PI / 2
        Distortion.begin(f.frameId, (0.16 * radius * refraction.toDouble()).toFloat(), tint, rim, alpha, allowRefract)
        for (j in 0 until rings) {
            val lat0 = latMin + (latMax - latMin) * j.toDouble() / rings.toDouble()
            val lat1 = latMin + (latMax - latMin) * (j + 1).toDouble() / rings.toDouble()
            for (i in 0 until AROUND) {
                val lon0 = PI * 2 * i.toDouble() / AROUND.toDouble()
                val lon1 = PI * 2 * (i + 1).toDouble() / AROUND.toDouble()
                vertex(f, cx, cy, cz, radius, axX, axY, axZ, along, across, dentX, dentY, dentZ, dent, dentWidth, lat0, lon0)
                vertex(f, cx, cy, cz, radius, axX, axY, axZ, along, across, dentX, dentY, dentZ, dent, dentWidth, lat0, lon1)
                vertex(f, cx, cy, cz, radius, axX, axY, axZ, along, across, dentX, dentY, dentZ, dent, dentWidth, lat1, lon1)
                vertex(f, cx, cy, cz, radius, axX, axY, axZ, along, across, dentX, dentY, dentZ, dent, dentWidth, lat1, lon0)
            }
        }
        Distortion.end()
    }

    private fun vertex(
        f: FxFrame,
        cx: Double,
        cy: Double,
        cz: Double,
        radius: Double,
        axX: Double,
        axY: Double,
        axZ: Double,
        along: Double,
        across: Double,
        dentX: Double,
        dentY: Double,
        dentZ: Double,
        dent: Double,
        dentWidth: Double,
        lat: Double,
        lon: Double,
    ) {
        val cl = cos(lat)
        val dx = cl * cos(lon)
        val dy = sin(lat)
        val dz = cl * sin(lon)
        val a = dx * axX + dy * axY + dz * axZ
        val px = dx - axX * a
        val py = dy - axY * a
        val pz = dz - axZ * a
        var r = radius
        if (dent > 0.0) {
            val facing = dx * dentX + dy * dentY + dz * dentZ
            r *= 1.0 - dent * exp(-(1.0 - facing) * dentWidth)
        }
        val x = cx + (axX * a * along + px * across) * r
        val y = cy + (axY * a * along + py * across) * r
        val z = cz + (axZ * a * along + pz * across) * r
        var nx = axX * a / along + px / across
        var ny = axY * a / along + py / across
        var nz = axZ * a / along + pz / across
        var nl = sqrt(nx * nx + ny * ny + nz * nz)
        if (nl < 1.0E-9) {
            nx = dx
            ny = dy
            nz = dz
            nl = 1.0
        }
        Distortion.vertex(x - f.viewX, y - f.viewY, z - f.viewZ, nx / nl, ny / nl, nz / nl)
    }
}
