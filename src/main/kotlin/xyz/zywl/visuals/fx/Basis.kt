/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.fx

import kotlin.math.sqrt

class Basis {
    @JvmField
    var fx = 0.0

    @JvmField
    var fy = 0.0

    @JvmField
    var fz = 0.0

    @JvmField
    var rx = 0.0

    @JvmField
    var ry = 0.0

    @JvmField
    var rz = 0.0

    @JvmField
    var ux = 0.0

    @JvmField
    var uy = 0.0

    @JvmField
    var uz = 0.0

    fun set(dx: Double, dy: Double, dz: Double): Basis {
        var x = dx
        var y = dy
        var z = dz
        var len = sqrt(x * x + y * y + z * z)
        if (len < 1.0E-9) {
            x = 0.0
            y = 0.0
            z = 1.0
            len = 1.0
        }
        fx = x / len
        fy = y / len
        fz = z / len
        var ax = -fz
        var ay = 0.0
        var az = fx
        var al = sqrt(ax * ax + az * az)
        if (al < 1.0E-4) {
            ax = 1.0
            ay = 0.0
            az = 0.0
            al = 1.0
        }
        rx = ax / al
        ry = ay / al
        rz = az / al
        ux = ry * fz - rz * fy
        uy = rz * fx - rx * fz
        uz = rx * fy - ry * fx
        return this
    }

    fun copy(o: Basis): Basis {
        fx = o.fx
        fy = o.fy
        fz = o.fz
        rx = o.rx
        ry = o.ry
        rz = o.rz
        ux = o.ux
        uy = o.uy
        uz = o.uz
        return this
    }

    fun x(a: Double, b: Double, c: Double): Double = rx * a + ux * b + fx * c

    fun y(a: Double, b: Double, c: Double): Double = ry * a + uy * b + fy * c

    fun z(a: Double, b: Double, c: Double): Double = rz * a + uz * b + fz * c
}
