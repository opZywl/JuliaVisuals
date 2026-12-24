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
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.render.Textures
import xyz.zywl.visuals.render.Vfx
import xyz.zywl.visuals.setting.BooleanSetting
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.SliderSetting

class OrbitRingsEffect(module: TargetAuraModule) : AuraEffect(
    module,
    EffectType.ORBIT_RINGS,
    "rings",
    ColorSetting("rings.color", "Color", "Ring color. The bright core is derived from it.", -41035),
) {
    @JvmField val rings: SliderSetting
    @JvmField val thickness: SliderSetting
    @JvmField val comet: BooleanSetting
    private val headX = DoubleArray(MAX_RINGS)
    private val headY = DoubleArray(MAX_RINGS)
    private val headZ = DoubleArray(MAX_RINGS)
    private val ringGrow = FloatArray(MAX_RINGS)

    init {
        rings = setting(SliderSetting("rings.count", "Rings", "Number of rings.", 1.0, 4.0, 3.0, 1.0))
        thickness = setting(SliderSetting("rings.thickness", "Thickness", "Width of the rings and their glow.", 0.5, 2.0, 1.0, 0.05).unit("x"))
        comet = setting(BooleanSetting("rings.comet", "Comet Heads", "A bright spot travels along each ring.", true))
    }

    override fun render(c: EffectContext) {
        val sz = size(c)
        val inten = intensity(c)
        val thick = thickness.getFloat()
        val spd = speed()
        val n = rings.getInt()
        val heads = comet.get()
        layout(c, n, sz, spd)

        for (pass in 0 until 2) {
            val bloom = pass == 0
            for (i in 0 until n) {
                if (ringGrow[i] <= 0.001f) continue
                val dir = direction(i)
                val head = headAngle(c.time, i, spd, dir)
                val widthGrow = Math.min(1.0f, ringGrow[i] * 1.5f)
                val base = i * SEGMENTS
                for (k in 0 until SEGMENTS) {
                    val a = (Math.PI * 2) * k.toDouble() / SEGMENTS.toDouble()
                    val glow = if (heads) {
                        var behind = dir * (head - a)
                        behind -= Math.floor(behind / (Math.PI * 2)) * (Math.PI * 2)
                        0.3f + 0.7f * Math.exp(-behind * 1.25).toFloat()
                    } else {
                        1.0f
                    }
                    val col = color(c, loop(k.toFloat() / SEGMENTS.toFloat() + i.toFloat() * 0.33f))
                    if (bloom) {
                        Vfx.W[base + k] = 0.2f * sz * thick * widthGrow
                        Vfx.C[base + k] = alpha(col, inten * glow * 0.5f)
                    } else {
                        Vfx.W[base + k] = 0.042f * sz * thick * widthGrow
                        Vfx.C[base + k] = core(col, inten * glow)
                    }
                }
                Vfx.ribbon(if (bloom) Textures.LINE_GLOW else Textures.LINE_CORE, base, SEGMENTS, true)
            }
        }

        if (heads) {
            drawHeads(c, n, sz, inten)
        }
    }

    private fun layout(c: EffectContext, n: Int, sz: Float, spd: Float) {
        val cx = c.x
        val cy = c.y + c.height.toDouble() * 0.55
        val cz = c.z
        for (i in 0 until n) {
            val progress = Easing.clamp01((c.intro - i.toFloat() * 0.1f) / 0.75f)
            val grow = Easing.outBack(progress, 1.3f)
            ringGrow[i] = grow
            val radius = (0.6 + 0.075 * i.toDouble()) * sz.toDouble() * Math.max(0.0f, grow).toDouble()
            val dir = direction(i)
            val bob = 0.035 * Math.sin(c.time * 1.3 + i.toDouble() * 2.0)
            val az = AZIMUTH[i] + c.time * 0.3 * spd.toDouble() * dir
            val tilt = TILT[i]
            val hx = -Math.sin(az)
            val hz = Math.cos(az)
            val dx = Math.cos(az) * Math.cos(tilt)
            val dy = Math.sin(tilt)
            val dz = Math.sin(az) * Math.cos(tilt)
            val head = headAngle(c.time, i, spd, dir)
            headX[i] = cx + radius * (hx * Math.cos(head) + dx * Math.sin(head))
            headY[i] = cy + bob + radius * (dy * Math.sin(head))
            headZ[i] = cz + radius * (hz * Math.cos(head) + dz * Math.sin(head))
            val base = i * SEGMENTS
            for (k in 0 until SEGMENTS) {
                val a = (Math.PI * 2) * k.toDouble() / SEGMENTS.toDouble()
                val cos = Math.cos(a)
                val sin = Math.sin(a)
                Vfx.X[base + k] = cx + radius * (hx * cos + dx * sin)
                Vfx.Y[base + k] = cy + bob + radius * (dy * sin)
                Vfx.Z[base + k] = cz + radius * (hz * cos + dz * sin)
            }
        }
    }

    private fun drawHeads(c: EffectContext, n: Int, sz: Float, inten: Float) {
        for (i in 0 until n) {
            if (ringGrow[i] <= 0.001f) continue
            val col = color(c, i.toFloat() * 0.33f)
            Vfx.sprite(Textures.GLOW, headX[i], headY[i], headZ[i], (0.6f * sz).toDouble(), 0.0f, alpha(col, 0.6f * inten))
        }
        for (i in 0 until n) {
            if (ringGrow[i] > 0.001f) {
                Vfx.sprite(
                    Textures.FLARE, headX[i], headY[i], headZ[i], (0.42f * sz).toDouble(),
                    (c.time * 1.4 + i.toDouble()).toFloat(), core(color(c, i.toFloat() * 0.33f), 0.5f * inten),
                )
            }
        }
        for (i in 0 until n) {
            if (ringGrow[i] > 0.001f) {
                Vfx.sprite(Textures.SPARK, headX[i], headY[i], headZ[i], (0.2f * sz).toDouble(), 0.0f, core(color(c, i.toFloat() * 0.33f), inten))
            }
        }
    }

    private fun direction(i: Int): Double = if (i % 2 == 0) 1.0 else -1.0

    private fun headAngle(time: Double, i: Int, spd: Float, dir: Double): Double =
        dir * time * (Math.PI * 2) * 0.55 * spd.toDouble() + i.toDouble() * 2.1

    private companion object {
        const val SEGMENTS = 96
        const val MAX_RINGS = 4
        val TILT = doubleArrayOf(0.5, 0.5, 1.05, 0.82)
        val AZIMUTH = doubleArrayOf(0.0, Math.PI, 1.9, 4.2)
    }
}
