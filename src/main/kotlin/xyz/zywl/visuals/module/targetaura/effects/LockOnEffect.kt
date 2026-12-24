/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.targetaura.effects

import xyz.zywl.visuals.module.targetaura.AuraEffect
import xyz.zywl.visuals.module.targetaura.EffectContext
import xyz.zywl.visuals.module.targetaura.EffectType
import xyz.zywl.visuals.module.targetaura.TargetAuraModule
import xyz.zywl.visuals.render.Camera
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.render.Textures
import xyz.zywl.visuals.render.Vfx
import xyz.zywl.visuals.setting.BooleanSetting
import xyz.zywl.visuals.setting.ColorSetting

class LockOnEffect(module: TargetAuraModule) : AuraEffect(
    module, EffectType.LOCK_ON, "lockon", ColorSetting("lockon.color", "Color", "Bracket and ring color.", -47531),
) {
    @JvmField val ring: BooleanSetting = setting(
        BooleanSetting("lockon.ring", "Dashed Ring", "Rotating dashed ring behind the brackets.", true),
    )

    override fun render(c: EffectContext) {
        val sz = size(c)
        val inten = intensity(c)
        val spd = speed()
        val cam = c.cam
        val snapT = Easing.clamp01(c.time / 0.32)
        val snap = 1.0f + 1.3f * (1.0f - Easing.outExpo(snapT))
        val appear = Easing.outCubic(Easing.clamp01(c.time / 0.18))
        val breathe = 1.0f + 0.025f * Math.sin(c.time * 3.5 * spd.toDouble()).toFloat()
        val s = snap * breathe
        val a = inten * appear
        val top = c.y + c.height.toDouble() + 0.2 * sz.toDouble()
        val bottom = c.y + 0.06
        val cx = c.x
        val cy = (top + bottom) * 0.5
        val cz = c.z
        val hw = (c.width.toDouble() * 0.5 + 0.28) * sz.toDouble() * s.toDouble()
        val hh = (top - bottom) * 0.5 * s.toDouble()
        val hhDown = Math.min(hh, (cy - c.groundY - 0.05) / Math.max(0.25, cam!!.upY))
        val arm = Math.min(hw, Math.min(hh, hhDown)) * 0.42
        val col = color(c, 0.0f)
        if (ring.get()) {
            drawRing(c, cam, sz, inten, spd, hw / s.toDouble())
        }
        for (pass in 0 until 2) {
            val tex = if (pass == 0) Textures.LINE_GLOW else Textures.LINE_CORE
            val width = (if (pass == 0) 0.11 else 0.028) * sz.toDouble()
            for (corner in 0 until 4) {
                val sx = if (corner == 0 || corner == 3) -1.0 else 1.0
                val sy = if (corner < 2) -1.0 else 1.0
                val vy = if (sy < 0.0) hhDown else hh
                val cc = color(c, corner.toFloat() / 3.0f)
                val lineColor = if (pass == 0) {
                    alpha(cc, 0.35f * a)
                } else {
                    alpha(ColorUtil.lerp(cc, ColorUtil.core(cc), 0.35f), 0.95f * a)
                }
                val kx = cx + cam.rightX * sx * hw + cam.upX * sy * vy
                val ky = cy + cam.rightY * sx * hw + cam.upY * sy * vy
                val kz = cz + cam.rightZ * sx * hw + cam.upZ * sy * vy
                val ex = width * 0.5
                Vfx.line(
                    tex, kx + cam.rightX * sx * ex, ky + cam.rightY * sx * ex, kz + cam.rightZ * sx * ex,
                    kx - cam.rightX * sx * arm, ky - cam.rightY * sx * arm, kz - cam.rightZ * sx * arm,
                    width, lineColor, lineColor,
                )
                Vfx.line(
                    tex, kx + cam.upX * sy * ex, ky + cam.upY * sy * ex, kz + cam.upZ * sy * ex,
                    kx - cam.upX * sy * arm, ky - cam.upY * sy * arm, kz - cam.upZ * sy * arm,
                    width, lineColor, lineColor,
                )
            }
        }
        for (corner in 0 until 4) {
            val sx = if (corner == 0 || corner == 3) -1.0 else 1.0
            val sy = if (corner < 2) -1.0 else 1.0
            val vy = if (sy < 0.0) hhDown else hh
            Vfx.sprite(
                Textures.SPARK,
                cx + cam.rightX * sx * hw + cam.upX * sy * vy,
                cy + cam.rightY * sx * hw + cam.upY * sy * vy,
                cz + cam.rightZ * sx * hw + cam.upZ * sy * vy,
                (0.09f * sz).toDouble(), 0.0f, core(col, 0.8f * a),
            )
        }
    }

    private fun drawRing(c: EffectContext, cam: Camera, sz: Float, inten: Float, spd: Float, halfWidth: Double) {
        val grow = Easing.outCubic(Easing.clamp01(c.time / 0.5))
        val a = inten * grow
        if (a <= 0.003f) return
        val radius = halfWidth * 1.12 * (0.6 + 0.4 * grow.toDouble())
        val cx = c.x + cam.forwardX * 0.08
        val cy = c.y + c.height.toDouble() * 0.56 + cam.forwardY * 0.08
        val cz = c.z + cam.forwardZ * 0.08
        val rotation = c.time * 0.7 * spd.toDouble() + (1.0f - grow).toDouble() * 1.5
        val sector = 0.3141592653589793
        val dash = sector * 0.62
        var n = 0
        for (d in 0 until DASHES) {
            val start = rotation + d.toDouble() * sector
            for (k in 0 until DASH_POINTS) {
                val ang = start + dash * k.toDouble() / 4.0
                val cos = Math.cos(ang) * radius
                val sin = Math.sin(ang) * radius
                Vfx.X[n] = cx + cam.rightX * cos + cam.upX * sin
                Vfx.Y[n] = cy + cam.rightY * cos + cam.upY * sin
                Vfx.Z[n] = cz + cam.rightZ * cos + cam.upZ * sin
                Vfx.W[n] = 0.022f * sz
                Vfx.C[n] = alpha(color(c, loop(d.toFloat() / 20.0f)), 0.6f * a)
                n++
            }
        }
        for (d in 0 until DASHES) {
            Vfx.ribbon(Textures.LINE_CORE, d * DASH_POINTS, DASH_POINTS, false)
        }
        val tick = core(color(c, 0.5f), 0.8f * a)
        for (t in 0 until 4) {
            val ang = t.toDouble() * Math.PI / 2.0
            val dx = Math.cos(ang)
            val dy = Math.sin(ang)
            val r1 = radius * 0.78
            val r2 = radius * 0.93
            Vfx.line(
                Textures.LINE_CORE,
                cx + (cam.rightX * dx + cam.upX * dy) * r1,
                cy + (cam.rightY * dx + cam.upY * dy) * r1,
                cz + (cam.rightZ * dx + cam.upZ * dy) * r1,
                cx + (cam.rightX * dx + cam.upX * dy) * r2,
                cy + (cam.rightY * dx + cam.upY * dy) * r2,
                cz + (cam.rightZ * dx + cam.upZ * dy) * r2,
                0.022 * sz.toDouble(), tick, tick,
            )
        }
    }

    private companion object {
        const val DASHES = 20
        const val DASH_POINTS = 5
    }
}
