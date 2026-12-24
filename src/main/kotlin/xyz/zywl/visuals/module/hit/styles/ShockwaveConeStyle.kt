/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.hit.styles

import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import xyz.zywl.visuals.fx.FxFrame
import xyz.zywl.visuals.fx.Neon
import xyz.zywl.visuals.module.hit.HitEffectModule
import xyz.zywl.visuals.module.hit.HitFx
import xyz.zywl.visuals.module.hit.HitStyle
import xyz.zywl.visuals.module.hit.HitStyleBase
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.render.RenderState
import xyz.zywl.visuals.render.Textures
import xyz.zywl.visuals.render.Vfx
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.SliderSetting

class ShockwaveConeStyle(module: HitEffectModule) : HitStyleBase(
    module,
    HitStyle.SHOCKWAVE_CONE,
    0.35f,
    ColorSetting("shockwave.color", "Color", "Ring color (gradient: around each ring).", 0xFF62B8FF.toInt()),
) {
    @JvmField
    val rings: SliderSetting = setting(SliderSetting("shockwave.rings", "Rings", "How many rings burst out.", 2.0, 3.0, 3.0, 1.0))

    @JvmField
    val thickness: SliderSetting = setting(SliderSetting("shockwave.thickness", "Thickness", "Width of the rings.", 0.5, 2.0, 1.0, 0.05).unit("x"))

    private val ringX = DoubleArray(MAX_RINGS)
    private val ringY = DoubleArray(MAX_RINGS)
    private val ringZ = DoubleArray(MAX_RINGS)
    private val ringR = DoubleArray(MAX_RINGS)
    private val ringA = FloatArray(MAX_RINGS)

    override fun render(fx: HitFx, f: FxFrame) {
        val p = fx.progress()
        val a = fx.alpha()
        val b = fx.basis
        val ix = fx.ix()
        val iy = fx.iy()
        val iz = fx.iz()
        val size = fx.size
        val flash = 1.0f - Easing.smoothstep(0.0f, 0.3f, p)
        if (flash > 0.003f) {
            val c = color.getColor(0.0f)
            val x = f.rx(ix - b.fx * 0.08)
            val y = f.ry(iy - b.fy * 0.08)
            val z = f.rz(iz - b.fz * 0.08)
            val grow = 0.7f + 0.3f * flash
            RenderState.translucent(false)
            Vfx.sprite(Textures.FLARE, x, y, z, 0.9 * size * grow, 0.2f, alpha(c, 0.75f * flash * a))
            RenderState.additive()
            Vfx.sprite(Textures.GLOW, x, y, z, 1.0 * size, 0.0f, alpha(c, 0.5f * flash * a))
            Vfx.sprite(Textures.FLARE, x, y, z, 0.6 * size * grow, 0.2f, alpha(Neon.tint(c), flash * a))
        }
        val n = rings.getInt()
        val width = thickness.getFloat() * (if (fx.crit) 1.7f else 1.0f)
        for (k in 0 until n) {
            val q = (p - k * 0.13f) / 0.62f
            if (q <= 0.0f || q >= 1.0f) {
                ringA[k] = 0.0f
                continue
            }
            val d = 1.75 * size * Easing.outCubic(q) - 0.15 * size
            ringX[k] = ix + b.fx * d
            ringY[k] = iy + b.fy * d
            ringZ[k] = iz + b.fz * d
            ringR[k] = (0.16 + 0.78 * Easing.outQuad(q)) * size * (if (fx.crit) 1.15 else 1.0)
            ringA[k] = (1.0f - q).toDouble().pow(1.3).toFloat() * Easing.smoothstep(0.0f, 0.08f, q) * a
            val o = k * SEGMENTS
            for (i in 0 until SEGMENTS) {
                val phi = TWO_PI * i / SEGMENTS
                val cx = cos(phi) * ringR[k]
                val sx = sin(phi) * ringR[k]
                Vfx.X[o + i] = f.rx(ringX[k] + b.rx * cx + b.ux * sx)
                Vfx.Y[o + i] = f.ry(ringY[k] + b.ry * cx + b.uy * sx)
                Vfx.Z[o + i] = f.rz(ringZ[k] + b.rz * cx + b.uz * sx)
                Vfx.W[o + i] = (0.07 * size * width * (1.0f - 0.3f * q)).toFloat()
                Vfx.C[o + i] = alpha(color.getColor(loop(i / SEGMENTS.toFloat() + k * 0.17f)), ringA[k])
            }
            Neon.add(o, SEGMENTS, true)
        }
        Neon.flush()
        if (!fx.crit) {
            return
        }
        RenderState.translucent(false)
        for (k in 0 until n - 1) {
            if (ringA[k] <= 0.0f || ringA[k + 1] <= 0.0f) {
                continue
            }
            for (i in 0 until SEGMENTS) {
                val p0 = TWO_PI * i / SEGMENTS
                val p1 = TWO_PI * (i + 1) / SEGMENTS
                val c0 = alpha(color.getColor(loop(i / SEGMENTS.toFloat())), 0.12f * ringA[k])
                val c1 = alpha(color.getColor(loop(i / SEGMENTS.toFloat())), 0.12f * ringA[k + 1])
                val cos0 = cos(p0)
                val sin0 = sin(p0)
                val cos1 = cos(p1)
                val sin1 = sin(p1)
                Vfx.quad(
                    f.rx(ringX[k] + (b.rx * cos0 + b.ux * sin0) * ringR[k]),
                    f.ry(ringY[k] + (b.ry * cos0 + b.uy * sin0) * ringR[k]),
                    f.rz(ringZ[k] + (b.rz * cos0 + b.uz * sin0) * ringR[k]),
                    f.rx(ringX[k] + (b.rx * cos1 + b.ux * sin1) * ringR[k]),
                    f.ry(ringY[k] + (b.ry * cos1 + b.uy * sin1) * ringR[k]),
                    f.rz(ringZ[k] + (b.rz * cos1 + b.uz * sin1) * ringR[k]),
                    f.rx(ringX[k + 1] + (b.rx * cos1 + b.ux * sin1) * ringR[k + 1]),
                    f.ry(ringY[k + 1] + (b.ry * cos1 + b.uy * sin1) * ringR[k + 1]),
                    f.rz(ringZ[k + 1] + (b.rz * cos1 + b.uz * sin1) * ringR[k + 1]),
                    f.rx(ringX[k + 1] + (b.rx * cos0 + b.ux * sin0) * ringR[k + 1]),
                    f.ry(ringY[k + 1] + (b.ry * cos0 + b.uy * sin0) * ringR[k + 1]),
                    f.rz(ringZ[k + 1] + (b.rz * cos0 + b.uz * sin0) * ringR[k + 1]),
                    c0, c0, c1, c1,
                )
            }
        }
    }

    private companion object {
        private const val SEGMENTS = 56
        private const val MAX_RINGS = 3
    }
}
