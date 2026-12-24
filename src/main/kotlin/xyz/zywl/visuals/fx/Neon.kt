/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.fx

import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.RenderState
import xyz.zywl.visuals.render.Textures
import xyz.zywl.visuals.render.Vfx
import xyz.zywl.visuals.setting.ColorSetting
import kotlin.math.max
import kotlin.math.min

object Neon {
    const val BLOOM_WIDTH = 2.6f
    const val BLOOM_ALPHA = 0.32f
    const val BODY_ALPHA = 0.85f
    const val CORE_WIDTH = 0.3f
    const val CORE_ALPHA = 0.95f
    private const val MAX_RIBBONS = 96
    private const val CAPACITY = 1024
    private val OFFSET = IntArray(MAX_RIBBONS)
    private val COUNT = IntArray(MAX_RIBBONS)
    private val CLOSED = BooleanArray(MAX_RIBBONS)
    private val FLAT = BooleanArray(MAX_RIBBONS)
    private val W = FloatArray(CAPACITY)
    private val C = IntArray(CAPACITY)
    private val GX = DoubleArray(CAPACITY)
    private val GZ = DoubleArray(CAPACITY)
    private var ribbons = 0

    @JvmStatic
    fun tint(color: Int): Int = ColorUtil.lerp(color, color or 0xFFFFFF, 0.5f)

    @JvmStatic
    fun add(offset: Int, n: Int, closed: Boolean) {
        add(offset, n, closed, false)
    }

    @JvmStatic
    fun addFlat(offset: Int, n: Int) {
        add(offset, n, false, true)
    }

    private fun add(offset: Int, n: Int, closed: Boolean, flat: Boolean) {
        if (n < 2 || ribbons >= MAX_RIBBONS) {
            return
        }
        OFFSET[ribbons] = offset
        COUNT[ribbons] = n
        CLOSED[ribbons] = closed
        FLAT[ribbons] = flat
        ribbons++
    }

    @JvmStatic
    fun flush() {
        flush(1f, 1f, 1f)
    }

    @JvmStatic
    fun flush(bloom: Float, body: Float, core: Float) {
        if (ribbons == 0) {
            return
        }
        for (r in 0 until ribbons) {
            for (i in OFFSET[r] until OFFSET[r] + COUNT[r]) {
                W[i] = Vfx.W[i]
                C[i] = Vfx.C[i]
            }
        }
        if (bloom > 0f) {
            RenderState.additive()
            layer(BLOOM_WIDTH, BLOOM_ALPHA * bloom, false, Textures.LINE_GLOW)
        }
        RenderState.translucent(false)
        if (body > 0f) {
            layer(1f, BODY_ALPHA * body, false, Textures.LINE_GLOW)
        }
        if (core > 0f) {
            layer(CORE_WIDTH, CORE_ALPHA * core, true, Textures.LINE_CORE)
        }
        RenderState.additive()
        for (r in 0 until ribbons) {
            for (i in OFFSET[r] until OFFSET[r] + COUNT[r]) {
                Vfx.W[i] = W[i]
                Vfx.C[i] = C[i]
            }
        }
        ribbons = 0
    }

    private fun layer(width: Float, alpha: Float, tinted: Boolean, tex: Int) {
        for (r in 0 until ribbons) {
            for (i in OFFSET[r] until OFFSET[r] + COUNT[r]) {
                Vfx.W[i] = W[i] * width
                Vfx.C[i] = ColorUtil.mulAlpha(if (tinted) tint(C[i]) else C[i], min(1f, alpha))
            }
            if (FLAT[r]) {
                Vfx.flatRibbon(tex, OFFSET[r], COUNT[r])
            } else {
                Vfx.ribbon(tex, OFFSET[r], COUNT[r], CLOSED[r])
            }
        }
    }

    @JvmStatic
    fun line(x1: Double, y1: Double, z1: Double, x2: Double, y2: Double, z2: Double, width: Double, c1: Int, c2: Int) {
        RenderState.additive()
        Vfx.line(Textures.LINE_GLOW, x1, y1, z1, x2, y2, z2, width * BLOOM_WIDTH.toDouble(), ColorUtil.mulAlpha(c1, BLOOM_ALPHA), ColorUtil.mulAlpha(c2, BLOOM_ALPHA))
        RenderState.translucent(false)
        Vfx.line(Textures.LINE_GLOW, x1, y1, z1, x2, y2, z2, width, ColorUtil.mulAlpha(c1, BODY_ALPHA), ColorUtil.mulAlpha(c2, BODY_ALPHA))
        Vfx.line(Textures.LINE_CORE, x1, y1, z1, x2, y2, z2, width * CORE_WIDTH.toDouble(), ColorUtil.mulAlpha(tint(c1), CORE_ALPHA), ColorUtil.mulAlpha(tint(c2), CORE_ALPHA))
        RenderState.additive()
    }

    @JvmStatic
    fun ring(f: FxFrame, hf: Terrain.HeightField, cx: Double, cz: Double, radius: Double, width: Double, segments: Int, color: ColorSetting?, staticColor: Int, alpha: Float, tShift: Float) {
        if (alpha <= 0.003f) {
            return
        }
        RenderState.additive()
        Ground.ring(f, hf, Textures.LINE_GLOW, cx, cz, radius, width * BLOOM_WIDTH.toDouble(), segments, color, staticColor, alpha * BLOOM_ALPHA, tShift)
        RenderState.translucent(false)
        Ground.ring(f, hf, Textures.LINE_GLOW, cx, cz, radius, width, segments, color, staticColor, alpha * BODY_ALPHA, tShift)
        Ground.lift = 0.5f
        Ground.ring(f, hf, Textures.LINE_CORE, cx, cz, radius, width * CORE_WIDTH.toDouble(), segments, color, staticColor, alpha * CORE_ALPHA, tShift)
        Ground.lift = 0f
        RenderState.additive()
    }

    @JvmStatic
    fun arc(f: FxFrame, hf: Terrain.HeightField, cx: Double, cz: Double, radius: Double, width: Double, a0: Double, span: Double, segments: Int, color: Int, alpha: Float) {
        if (alpha <= 0.003f) {
            return
        }
        val w = width * BLOOM_WIDTH.toDouble() * 0.5
        RenderState.additive()
        Ground.band(f, hf, Textures.LINE_GLOW, cx, cz, max(0.0, radius - w), radius + w, a0, span, segments, null, color, alpha * BLOOM_ALPHA, 0f)
        RenderState.translucent(false)
        Ground.band(f, hf, Textures.LINE_GLOW, cx, cz, max(0.0, radius - width * 0.5), radius + width * 0.5, a0, span, segments, null, color, alpha * BODY_ALPHA, 0f)
        val c = width * CORE_WIDTH.toDouble() * 0.5
        Ground.band(f, hf, Textures.LINE_CORE, cx, cz, max(0.0, radius - c), radius + c, a0, span, segments, null, tint(color), alpha * CORE_ALPHA, 0f)
        RenderState.additive()
    }

    @JvmStatic
    fun groundLine(f: FxFrame, hf: Terrain.HeightField, x1: Double, z1: Double, x2: Double, z2: Double, width: Double, c1: Int, c2: Int, parts: Int) {
        RenderState.additive()
        Ground.line(f, hf, Textures.LINE_GLOW, x1, z1, x2, z2, width * BLOOM_WIDTH.toDouble(), ColorUtil.mulAlpha(c1, BLOOM_ALPHA), ColorUtil.mulAlpha(c2, BLOOM_ALPHA), parts)
        RenderState.translucent(false)
        Ground.line(f, hf, Textures.LINE_GLOW, x1, z1, x2, z2, width, ColorUtil.mulAlpha(c1, BODY_ALPHA), ColorUtil.mulAlpha(c2, BODY_ALPHA), parts)
        Ground.line(f, hf, Textures.LINE_CORE, x1, z1, x2, z2, width * CORE_WIDTH.toDouble(), ColorUtil.mulAlpha(tint(c1), CORE_ALPHA), ColorUtil.mulAlpha(tint(c2), CORE_ALPHA), parts)
        RenderState.additive()
    }

    @JvmStatic
    fun groundRibbon(f: FxFrame, hf: Terrain.HeightField, offset: Int, n: Int) {
        if (n < 2) {
            return
        }
        for (i in offset until offset + n) {
            GX[i] = Vfx.X[i]
            GZ[i] = Vfx.Z[i]
            W[i] = Vfx.W[i]
            C[i] = Vfx.C[i]
        }
        for (pass in 0 until 3) {
            for (i in offset until offset + n) {
                Vfx.X[i] = GX[i]
                Vfx.Z[i] = GZ[i]
                when (pass) {
                    0 -> {
                        Vfx.W[i] = W[i] * BLOOM_WIDTH
                        Vfx.C[i] = ColorUtil.mulAlpha(C[i], BLOOM_ALPHA)
                    }
                    1 -> {
                        Vfx.W[i] = W[i]
                        Vfx.C[i] = ColorUtil.mulAlpha(C[i], BODY_ALPHA)
                    }
                    else -> {
                        Vfx.W[i] = W[i] * CORE_WIDTH
                        Vfx.C[i] = ColorUtil.mulAlpha(tint(C[i]), CORE_ALPHA)
                    }
                }
            }
            if (pass == 0) {
                RenderState.additive()
            } else {
                RenderState.translucent(false)
            }
            Ground.ribbon(f, hf, if (pass == 2) Textures.LINE_CORE else Textures.LINE_GLOW, offset, n)
        }
        RenderState.additive()
    }
}
