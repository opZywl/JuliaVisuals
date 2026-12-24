/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.weapons

internal object Rig {
    @JvmField
    var maxLean = -0.62f

    private const val MIN_LEAN = 0.12f
    private const val PIXEL = 0.0625f
    private val xAxis = FloatArray(3)
    private val yAxis = FloatArray(3)
    private val zAxis = FloatArray(3)
    private val tip = FloatArray(3)
    private val edge = FloatArray(3)
    private val tmp = Mat4()

    @JvmStatic
    fun fist(pos: FloatArray, tip: FloatArray, edge: FloatArray, out: Mat4) {
        basis(tip, edge, yAxis, xAxis, zAxis)
        out.frame(xAxis, yAxis, zAxis, pos[0], pos[1], pos[2])
    }

    @JvmStatic
    fun gripToFist(grip: WeaponDef.GripPoint, scale: Float, out: Mat4) {
        out.scale(scale, scale, scale)
        tip[0] = grip.ax
        tip[1] = grip.ay
        tip[2] = grip.az
        edge[0] = grip.ex
        edge[1] = grip.ey
        edge[2] = grip.ez
        val my = FloatArray(3)
        val mx = FloatArray(3)
        val mz = FloatArray(3)
        basis(tip, edge, my, mx, mz)
        val inv = tmp
        inv.identity()
        inv.m[0] = mx[0]
        inv.m[4] = mx[1]
        inv.m[8] = mx[2]
        inv.m[1] = my[0]
        inv.m[5] = my[1]
        inv.m[9] = my[2]
        inv.m[2] = mz[0]
        inv.m[6] = mz[1]
        inv.m[10] = mz[2]
        out.mul(inv)
        out.translate(-grip.x, -grip.y, -grip.z)
    }

    @JvmStatic
    fun basis(main: FloatArray, second: FloatArray, y: FloatArray, x: FloatArray, z: FloatArray) {
        y[0] = main[0]
        y[1] = main[1]
        y[2] = main[2]
        Mat4.normalize(y)
        val d = Mat4.dot(second, y)
        x[0] = second[0] - y[0] * d
        x[1] = second[1] - y[1] * d
        x[2] = second[2] - y[2] * d
        if (Mat4.normalize(x) < 1.0E-5f) {
            val any = if (Math.abs(y[1]) < 0.9f) floatArrayOf(0.0f, 1.0f, 0.0f) else floatArrayOf(1.0f, 0.0f, 0.0f)
            Mat4.cross(any, y, x)
            Mat4.normalize(x)
        }
        Mat4.cross(x, y, z)
        Mat4.normalize(z)
    }

    @JvmStatic
    fun arm(fist: FloatArray, handle: FloatArray, shoulder: FloatArray, slim: Boolean, right: Boolean, scale: Float, out: Mat4) {
        arm(fist, handle, shoulder, slim, right, scale, false, out)
    }

    @JvmStatic
    fun arm(
        fist: FloatArray,
        handle: FloatArray,
        shoulder: FloatArray,
        slim: Boolean,
        right: Boolean,
        scale: Float,
        exact: Boolean,
        out: Mat4,
    ) {
        val h = floatArrayOf(handle[0], handle[1], handle[2])
        Mat4.normalize(h)
        val d = floatArrayOf(shoulder[0] - fist[0], shoulder[1] - fist[1], shoulder[2] - fist[2])
        Mat4.normalize(d)
        val c = Mat4.dot(d, h)
        val cc = if (exact) c else Math.max(maxLean, Math.min(MIN_LEAN, c))
        val a = FloatArray(3)
        if (cc != c) {
            var perp = floatArrayOf(d[0] - h[0] * c, d[1] - h[1] * c, d[2] - h[2] * c)
            if (Mat4.normalize(perp) < 1.0E-5f) {
                perp = if (Math.abs(h[1]) < 0.9f) floatArrayOf(0.0f, -1.0f, 0.0f) else floatArrayOf(1.0f, 0.0f, 0.0f)
            }
            val s = Math.sqrt(Math.max(0.0f, 1.0f - cc * cc).toDouble()).toFloat()
            a[0] = perp[0] * s + h[0] * cc
            a[1] = perp[1] * s + h[1] * cc
            a[2] = perp[2] * s + h[2] * cc
        } else {
            a[0] = d[0]
            a[1] = d[1]
            a[2] = d[2]
        }
        Mat4.normalize(a)
        val ha = Mat4.dot(h, a)
        val p = floatArrayOf(h[0] - a[0] * ha, h[1] - a[1] * ha, h[2] - a[2] * ha)
        Mat4.normalize(p)
        yAxis[0] = -a[0]
        yAxis[1] = -a[1]
        yAxis[2] = -a[2]
        zAxis[0] = -p[0]
        zAxis[1] = -p[1]
        zAxis[2] = -p[2]
        Mat4.cross(yAxis, zAxis, xAxis)
        Mat4.normalize(xAxis)
        out.frame(xAxis, yAxis, zAxis, fist[0], fist[1], fist[2])
        val k = PIXEL * scale
        out.scale(k, k, k)
        out.translate(-ArmRenderer.fistX(slim, right), -ArmRenderer.FIST_Y, -ArmRenderer.FIST_Z)
    }

    @JvmStatic
    fun point(m: Mat4, x: Float, y: Float, z: Float, out: FloatArray) {
        val r = FloatArray(4)
        m.transform(x, y, z, r)
        out[0] = r[0]
        out[1] = r[1]
        out[2] = r[2]
    }
}
