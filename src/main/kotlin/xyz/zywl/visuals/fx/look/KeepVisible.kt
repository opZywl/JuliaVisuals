/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.fx.look

import xyz.zywl.visuals.render.Camera

class KeepVisible {
    private var on = false
    private var inWay = 0.3f
    private var darkCap = 0.35f
    private var ex = 0.0
    private var ey = 0.0
    private var ez = 0.0
    private var rx = 0.0
    private var ry = 0.0
    private var rz = 0.0
    private var ux = 0.0
    private var uy = 0.0
    private var uz = 0.0
    private var fx = 0.0
    private var fy = 0.0
    private var fz = 0.0
    private var centerDepth = 0.0
    private var halfDepth = 0.0
    private var sxC = 0.0
    private var syC = 0.0
    private var halfW = 0.0
    private var halfH = 0.0
    private var soft = 0.0

    fun off() {
        on = false
    }

    fun set(cam: Camera?, feetX: Double, feetY: Double, feetZ: Double, width: Float, height: Float, enabled: Boolean, inWayOpacity: Float, darkOpacity: Float) {
        on = false
        if (!enabled || cam == null) {
            return
        }
        inWay = inWayOpacity
        darkCap = darkOpacity
        ex = cam.posX
        ey = cam.posY
        ez = cam.posZ
        rx = cam.rightX
        ry = cam.rightY
        rz = cam.rightZ
        ux = cam.upX
        uy = cam.upY
        uz = cam.upZ
        fx = cam.forwardX
        fy = cam.forwardY
        fz = cam.forwardZ
        val cx = feetX - ex
        val cy = feetY + height.toDouble() * 0.5 - ey
        val cz = feetZ - ez
        centerDepth = cx * fx + cy * fy + cz * fz
        if (centerDepth < 0.4) {
            return
        }
        halfDepth = width.toDouble() * 0.5
        sxC = (cx * rx + cy * ry + cz * rz) / centerDepth
        syC = (cx * ux + cy * uy + cz * uz) / centerDepth
        halfW = width.toDouble() * 0.71 / centerDepth
        halfH = height.toDouble() * 0.5 / centerDepth
        soft = 0.12 / centerDepth
        on = true
    }

    fun isOn(): Boolean = on

    fun solid(x: Double, y: Double, z: Double): Float {
        if (!on) {
            return 1.0f
        }
        val f = over(x, y, z, CLEARANCE)
        return (1.0 - f * (1.0 - inWay.toDouble())).toFloat()
    }

    fun face(x: Double, y: Double, z: Double): Float {
        if (!on) {
            return 1.0f
        }
        val f = over(x, y, z, FACE_CLEARANCE)
        return (1.0 - f * (1.0 - inWay.toDouble())).toFloat()
    }

    fun cover(x: Double, y: Double, z: Double): Float = face(x, y, z)

    fun darkCap(): Float = if (on) darkCap else 1.0f

    fun darkFront(x: Double, y: Double, z: Double): Float = if (on) over(x, y, z, -halfDepth).toFloat() else 0.0f

    fun dark(x: Double, y: Double, z: Double, alpha: Float): Float {
        if (!on || alpha <= darkCap) {
            return alpha
        }
        val f = over(x, y, z, -halfDepth)
        return (alpha.toDouble() + (darkCap - alpha).toDouble() * f).toFloat()
    }

    private fun over(x: Double, y: Double, z: Double, clearance: Double): Double {
        val dx = x - ex
        val dy = y - ey
        val dz = z - ez
        val d = dx * fx + dy * fy + dz * fz
        if (d <= 0.05) {
            return 0.0
        }
        val ahead = centerDepth - halfDepth - d
        val front = smooth(clearance, clearance + EASE, ahead)
        if (front <= 0.0) {
            return 0.0
        }
        val sx = Math.abs((dx * rx + dy * ry + dz * rz) / d - sxC)
        val sy = Math.abs((dx * ux + dy * uy + dz * uz) / d - syC)
        val inside = (1.0 - smooth(halfW, halfW + soft, sx)) * (1.0 - smooth(halfH, halfH + soft, sy))
        return front * inside
    }

    companion object {
        const val CLEARANCE = 0.3
        private const val FACE_CLEARANCE = -0.1
        private const val EASE = 0.2

        private fun smooth(e0: Double, e1: Double, v: Double): Double {
            val t = ((v - e0) / (e1 - e0)).coerceIn(0.0, 1.0)
            return t * t * (3.0 - 2.0 * t)
        }
    }
}
