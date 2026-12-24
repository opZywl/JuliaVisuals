/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.hit.styles

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import xyz.zywl.visuals.fx.DepthPull
import xyz.zywl.visuals.fx.FxFrame
import xyz.zywl.visuals.module.hit.HitEffectModule
import xyz.zywl.visuals.module.hit.HitFx
import xyz.zywl.visuals.module.hit.HitStyle
import xyz.zywl.visuals.module.hit.HitStyleBase
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.render.Silhouette
import xyz.zywl.visuals.render.Textures
import xyz.zywl.visuals.render.Vfx
import xyz.zywl.visuals.setting.BooleanSetting
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.SliderSetting

class SoulKnockStyle(module: HitEffectModule) : HitStyleBase(
    module,
    HitStyle.SOUL_KNOCK,
    0.5f,
    ColorSetting("soul.color", "Color", "Ghost color (gradient: feet to head).", 0xFF8FE3FF.toInt()),
) {
    @JvmField
    val distance: SliderSetting = setting(SliderSetting("soul.distance", "Distance", "How far the ghost is knocked.", 0.4, 1.5, 0.8, 0.05).unit(" blocks"))

    @JvmField
    val motes: BooleanSetting = setting(BooleanSetting("soul.motes", "Motes", "The ghost dissolves into small motes.", true))

    private val look = Silhouette.Look()
    private val point = DoubleArray(3)

    override fun render(fx: HitFx, f: FxFrame) {
        val pose = fx.hit.pose
        if (!pose.valid) {
            return
        }
        val p = fx.progress()
        val b = fx.basis
        val slide = Easing.outCubic(Easing.clamp01(p / 0.75f))
        val d = distance.get() * fx.size * (if (fx.crit) 1.25 else 1.0) * slide
        val a = fx.alpha() * Easing.smoothstep(0.0f, 0.05f, p) * (1.0f - Easing.smoothstep(0.82f, 1.0f, p))
        if (a <= 0.003f) {
            return
        }
        look.reset()
        look.color = color
        look.alpha = a
        look.fill = 0.8f
        look.rim = 0.9f
        look.inflate = 0.3f
        look.rimWidth = 0.8f
        val cam = Vfx.camera()
        val ex = f.rx(fx.ix()) - cam.posX
        val ey = f.ry(fx.iy()) - cam.posY
        val ez = f.rz(fx.iz()) - cam.posZ
        look.pullDistance = max(0.3, sqrt(ex * ex + ey * ey + ez * ez) - 0.12)
        look.stretchX = b.fx
        look.stretchY = b.fy
        look.stretchZ = b.fz
        look.stretch = 1.0f + 0.2f * sin(PI * Easing.clamp01(p / 0.7f)).toFloat()
        look.shiftX = b.fx * d
        look.shiftY = b.fy * d
        look.shiftZ = b.fz * d
        look.dissolve = Easing.smoothstep(0.42f, 1.0f, p) * 1.15f - 0.05f
        if (look.dissolve < 0.0f) {
            look.dissolve = -1.0f
        }
        Silhouette.draw(pose, f.viewX, f.viewY, f.viewZ, look)
        val gx = f.rx(pose.x + look.shiftX)
        val gy = f.ry(pose.y + 1.1 + look.shiftY)
        val gz = f.rz(pose.z + look.shiftZ)
        val k = DepthPull.factor(gx, gy, gz, look.pullDistance)
        Vfx.sprite(
            Textures.GLOW, cam.posX + (gx - cam.posX) * k, cam.posY + (gy - cam.posY) * k, cam.posZ + (gz - cam.posZ) * k,
            2.2 * fx.size * k, 0.0f, alpha(color.getColor(0.6f), 0.2f * a),
        )
        if (motes.get() && !fx.lod && look.dissolve > 0.0f && f.dt > 0.0f) {
            val spawn = min(6, Math.round(f.dt * 90.0f * fx.density))
            for (i in 0 until spawn) {
                val r1 = Math.random().toFloat()
                val r2 = Math.random().toFloat()
                val r3 = Math.random().toFloat()
                val h = Silhouette.randomPointHeight(r1, r2, r3)
                if (abs(h - look.dissolve) > 0.18f) {
                    continue
                }
                Silhouette.randomPoint(r1, r2, r3, point)
                fx.particles.spawn(
                    3, point[0], point[1], point[2],
                    (b.fx * 0.4 + (Math.random() - 0.5) * 0.3).toFloat(), 0.5f + Math.random().toFloat() * 0.5f, (b.fz * 0.4 + (Math.random() - 0.5) * 0.3).toFloat(),
                    fx.seconds(0.35f + Math.random().toFloat() * 0.25f), 0.05f * fx.size,
                ).end(0.01f).drag(1.5f).color(color, h).alpha(fx.opacity).flags(2).sway(0.0f, Math.random().toFloat())
            }
        }
    }
}
