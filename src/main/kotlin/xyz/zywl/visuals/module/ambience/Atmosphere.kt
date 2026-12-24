/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.ambience

import net.minecraft.util.Vec3
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing

internal class Atmosphere {
    private val r = FloatArray(3)
    private val g = FloatArray(3)
    private val b = FloatArray(3)
    private var strength = 0.0f
    private var fog = 1.0f
    private var started = false
    private val tmp = FloatArray(3)

    fun update(dt: Float, fogColor: Int, cloudColor: Int, skyColor: Int, amount: Float, fogFactor: Float) {
        val k = 1.0f - Math.exp((-dt * 3.2f).toDouble()).toFloat()
        val snap = !started || strength < 0.002f && amount > 0.0f
        started = true
        glide(FOG, fogColor, k, snap)
        glide(CLOUDS, cloudColor, k, snap)
        glide(SKY, skyColor, k, snap)
        strength += (amount - strength) * k
        fog += (fogFactor - fog) * k
        if (Math.abs(strength - amount) < 1.0e-4f) {
            strength = amount
        }
        if (Math.abs(fog - fogFactor) < 1.0e-4f) {
            fog = fogFactor
        }
    }

    private fun glide(slot: Int, color: Int, k: Float, snap: Boolean) {
        val tr = ColorUtil.red(color).toFloat() / 255.0f
        val tg = ColorUtil.green(color).toFloat() / 255.0f
        val tb = ColorUtil.blue(color).toFloat() / 255.0f
        if (snap) {
            r[slot] = tr
            g[slot] = tg
            b[slot] = tb
        } else {
            r[slot] = r[slot] + (tr - r[slot]) * k
            g[slot] = g[slot] + (tg - g[slot]) * k
            b[slot] = b[slot] + (tb - b[slot]) * k
        }
    }

    fun active(): Boolean = strength > 0.002f

    fun fogFactor(): Float = fog

    fun fogChanged(): Boolean = Math.abs(fog - 1.0f) > 0.002f

    fun reset() {
        strength = 0.0f
        fog = 1.0f
    }

    fun tint(slot: Int, cr: Float, cg: Float, cb: Float, out: FloatArray?, amount: Float) {
        val lum = 0.2126f * cr + 0.7152f * cg + 0.0722f * cb
        val tl = Math.max(0.05f, 0.2126f * r[slot] + 0.7152f * g[slot] + 0.0722f * b[slot])
        val k = lum / tl
        val tr = Math.min(1.0f, r[slot] * k)
        val tg = Math.min(1.0f, g[slot] * k)
        val tb = Math.min(1.0f, b[slot] * k)
        val s = Easing.clamp01(strength * amount)
        val result = out!!
        result[0] = cr + (tr - cr) * s
        result[1] = cg + (tg - cg) * s
        result[2] = cb + (tb - cb) * s
    }

    fun tint(slot: Int, v: Vec3?, amount: Float): Vec3? {
        if (v == null || !active()) {
            return v
        }
        tint(slot, v.xCoord.toFloat(), v.yCoord.toFloat(), v.zCoord.toFloat(), tmp, amount)
        return Vec3(tmp[0].toDouble(), tmp[1].toDouble(), tmp[2].toDouble())
    }

    companion object {
        const val FOG = 0
        const val CLOUDS = 1
        const val SKY = 2
    }
}
