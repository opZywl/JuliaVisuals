/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.render.stroke

import java.util.Random
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt
import xyz.zywl.visuals.core.Core
import xyz.zywl.visuals.fx.kit.KitTextures
import xyz.zywl.visuals.render.Textures

object StrokeTextures {
    @JvmField
    var BRUSH = 0

    @JvmField
    var BRUSH_SOFT = 0

    @JvmField
    var PENCIL = 0

    @JvmField
    var MARKER = 0

    @JvmField
    var CHALK = 0

    @JvmField
    var SOFT = 0

    private const val BRISTLES = 110
    private const val BRISTLE_SEED = 6221235L
    private var loaded = false
    private val PAINTED = KitTextures.Painted("stroke textures") { paint() }

    @JvmStatic
    fun warmUp() {
        PAINTED.warm()
    }

    @JvmStatic
    fun ensureLoaded() {
        Textures.ensureLoaded()
        if (loaded) {
            return
        }
        loaded = true
        BRUSH = PAINTED.texture(0)
        BRUSH_SOFT = PAINTED.texture(1)
        PENCIL = PAINTED.texture(2)
        MARKER = PAINTED.texture(3)
        CHALK = PAINTED.texture(4)
        SOFT = PAINTED.texture(5)
    }

    private fun paint(): Array<KitTextures.Image> {
        val start = System.nanoTime()
        val bristled = brush(1024, 128)
        val blurred = blur(downsample(bristled, 1024, 128), 512, 64, 5)
        val images = arrayOf(
            KitTextures.Image.argb(white(bristled), 1024, 128, true, false),
            KitTextures.Image.argb(white(blurred), 512, 64, true, false),
            KitTextures.Image.argb(white(pencil(256, 64)), 256, 64, true, true),
            KitTextures.Image.argb(white(marker(256, 64)), 256, 64, true, true),
            KitTextures.Image.argb(white(chalk(256, 64)), 256, 64, true, true),
            KitTextures.Image.argb(white(soft(64, 64)), 64, 64, true, false),
        )
        Core.LOG.info("Generated stroke textures in {} ms", (System.nanoTime() - start) / 1000000L)
        return images
    }

    private fun brush(w: Int, h: Int): FloatArray {
        val a = FloatArray(w * h)
        val r = Random(BRISTLE_SEED)
        val pos = FloatArray(BRISTLES)
        val dry = FloatArray(BRISTLES)
        val freq = FloatArray(BRISTLES)
        val phase = FloatArray(BRISTLES)
        val strength = FloatArray(BRISTLES)
        for (i in 0 until BRISTLES) {
            pos[i] = 0.06f + 0.88f * (i.toFloat() + r.nextFloat()) / BRISTLES.toFloat()
            dry[i] = 0.68f + 0.4f * sqrt(r.nextFloat().toDouble()).toFloat() - 0.3f * abs(pos[i] - 0.5f)
            freq[i] = 9.0f + 26.0f * r.nextFloat()
            phase[i] = r.nextFloat() * 100.0f
            strength[i] = 0.55f + 0.45f * r.nextFloat()
        }
        for (y in 0 until h) {
            val v = (y.toFloat() + 0.5f) / h.toFloat()
            val side = abs(v - 0.5f) * 2.0f
            val body = (1.0f - smooth(0.82f, 0.97f, side)) * (0.82f + 0.18f * smooth(0.55f, 0.85f, side))
            for (x in 0 until w) {
                val u = (x.toFloat() + 0.5f) / w.toFloat()
                a[y * w + x] = (1.0f - smooth(0.35f, 0.85f, u)) * body * 0.92f
            }
        }
        for (i in 0 until BRISTLES) {
            val y0 = max(0, floor((pos[i] * h.toFloat() - 3.0f).toDouble()).toInt())
            val y1 = min(h - 1, ceil((pos[i] * h.toFloat() + 3.0f).toDouble()).toInt())
            for (y in y0..y1) {
                val d = ((y.toFloat() + 0.5f) / h.toFloat() - pos[i]) * h.toFloat()
                val line = exp((-d * d / 1.1f).toDouble()).toFloat() * strength[i]
                if (line < 0.01f) {
                    continue
                }
                for (x in 0 until w) {
                    val u = (x.toFloat() + 0.5f) / w.toFloat()
                    val left = (dry[i] - u) / 0.18f
                    val ink = smooth(-0.15f, 0.2f, left)
                    if (ink <= 0.0f) {
                        continue
                    }
                    var keep = 1.0f
                    if (left < 1.0f) {
                        val dash = valueNoise1(u * freq[i] + phase[i])
                        val l = max(0.0f, left)
                        keep = smooth(0.62f - 0.5f * l, 0.8f - 0.4f * l, dash)
                    }
                    a[y * w + x] += line * ink * keep
                }
            }
        }
        for (i in a.indices) {
            a[i] = clamp01(a[i])
        }
        return a
    }

    private fun pencil(w: Int, h: Int): FloatArray {
        val a = FloatArray(w * h)
        for (y in 0 until h) {
            val v = (y.toFloat() + 0.5f) / h.toFloat()
            val side = abs(v - 0.5f) * 2.0f
            val band = 1.0f - smooth(0.55f, 1.0f, side)
            for (x in 0 until w) {
                val u = (x.toFloat() + 0.5f) / w.toFloat()
                val grain = tiled(u * 32.0f, v * 10.0f, 32, 10, 3) * 0.6f + tiled(u * 96.0f, v * 26.0f, 96, 26, 5) * 0.4f
                val tooth = smooth(0.18f, 0.42f, tiled(u * 64.0f, v * 18.0f, 64, 18, 9))
                a[y * w + x] = clamp01(band * (0.35f + 0.65f * grain) * (0.45f + 0.55f * tooth) * 1.15f)
            }
        }
        return a
    }

    private fun marker(w: Int, h: Int): FloatArray {
        val a = FloatArray(w * h)
        for (y in 0 until h) {
            val v = (y.toFloat() + 0.5f) / h.toFloat()
            val side = abs(v - 0.5f) * 2.0f
            val band = 1.0f - smooth(0.86f, 0.99f, side)
            val pooled = 0.58f + 0.2f * smooth(0.6f, 0.9f, side)
            for (x in 0 until w) {
                val u = (x.toFloat() + 0.5f) / w.toFloat()
                val streak = tiled(u * 2.0f, v * 40.0f, 2, 40, 13)
                a[y * w + x] = clamp01(band * (pooled + 0.06f * (streak - 0.5f)))
            }
        }
        return a
    }

    private fun chalk(w: Int, h: Int): FloatArray {
        val a = FloatArray(w * h)
        for (y in 0 until h) {
            val v = (y.toFloat() + 0.5f) / h.toFloat()
            val side = abs(v - 0.5f) * 2.0f
            for (x in 0 until w) {
                val u = (x.toFloat() + 0.5f) / w.toFloat()
                val edge = 0.62f + 0.22f * tiled(u * 12.0f, if (v > 0.5f) 3.7f else 1.3f, 12, 8, 17)
                val body = 1.0f - smooth(edge - 0.08f, edge + 0.05f, side)
                val grit = tiled(u * 80.0f, v * 22.0f, 80, 22, 21)
                val holes = smooth(0.2f, 0.36f, grit)
                val dust = if (side > edge) {
                    smooth(0.86f, 0.93f, tiled(u * 120.0f, v * 30.0f, 120, 30, 23)) * 0.5f * (1.0f - side)
                } else {
                    0.0f
                }
                a[y * w + x] = clamp01(body * (0.55f + 0.45f * grit) * holes + dust)
            }
        }
        return a
    }

    private fun soft(w: Int, h: Int): FloatArray {
        val a = FloatArray(w * h)
        for (y in 0 until h) {
            val v = abs((y.toFloat() + 0.5f) / h.toFloat() - 0.5f) * 2.0f
            val s = 1.0f - smooth(0.0f, 1.0f, v)
            for (x in 0 until w) {
                a[y * w + x] = s * s
            }
        }
        return a
    }

    private fun white(alpha: FloatArray): IntArray {
        val px = IntArray(alpha.size)
        for (i in alpha.indices) {
            px[i] = (Math.round(clamp01(alpha[i]) * 255.0f) shl 24) or 0xFFFFFF
        }
        return px
    }

    private fun downsample(a: FloatArray, w: Int, h: Int): FloatArray {
        val nw = w / 2
        val nh = h / 2
        val o = FloatArray(nw * nh)
        for (y in 0 until nh) {
            for (x in 0 until nw) {
                o[y * nw + x] = (a[2 * y * w + 2 * x] + a[2 * y * w + 2 * x + 1] + a[(2 * y + 1) * w + 2 * x] + a[(2 * y + 1) * w + 2 * x + 1]) * 0.25f
            }
        }
        return o
    }

    private fun blur(a: FloatArray, w: Int, h: Int, radius: Int): FloatArray {
        val tmp = FloatArray(w * h)
        repeat(3) {
            box(a, tmp, w, h, radius, true)
            box(tmp, a, w, h, radius, false)
        }
        return a
    }

    private fun box(src: FloatArray, out: FloatArray, w: Int, h: Int, r: Int, horizontal: Boolean) {
        val lines = if (horizontal) h else w
        val len = if (horizontal) w else h
        val norm = 1.0f / (2 * r + 1).toFloat()
        for (line in 0 until lines) {
            var sum = 0.0f
            for (i in -r..r) {
                sum += at(src, w, horizontal, line, i, len)
            }
            for (i in 0 until len) {
                out[if (horizontal) line * w + i else i * w + line] = sum * norm
                sum += at(src, w, horizontal, line, i + r + 1, len) - at(src, w, horizontal, line, i - r, len)
            }
        }
    }

    private fun at(a: FloatArray, w: Int, horizontal: Boolean, line: Int, i: Int, len: Int): Float {
        if (i < 0 || i >= len) {
            return 0.0f
        }
        return if (horizontal) a[line * w + i] else a[i * w + line]
    }

    private fun valueNoise1(x: Float): Float {
        val i = floor(x.toDouble()).toInt()
        var f = x - i.toFloat()
        f = f * f * (3.0f - 2.0f * f)
        return lerp(hash(i, 0, 1), hash(i + 1, 0, 1), f)
    }

    private fun tiled(x: Float, y: Float, px: Int, py: Int, seed: Int): Float {
        val ix = floor(x.toDouble()).toInt()
        val iy = floor(y.toDouble()).toInt()
        var fx = x - ix.toFloat()
        var fy = y - iy.toFloat()
        fx = fx * fx * (3.0f - 2.0f * fx)
        fy = fy * fy * (3.0f - 2.0f * fy)
        val x0 = Math.floorMod(ix, px)
        val x1 = Math.floorMod(ix + 1, px)
        val y0 = Math.floorMod(iy, py)
        val y1 = Math.floorMod(iy + 1, py)
        return lerp(lerp(hash(x0, y0, seed), hash(x1, y0, seed), fx), lerp(hash(x0, y1, seed), hash(x1, y1, seed), fx), fy)
    }

    private fun hash(x: Int, y: Int, seed: Int): Float {
        var h = (x * 668265261) xor (y * 374761393) xor (seed * -1640531535)
        h = h xor (h ushr 15)
        h *= -2048144789
        h = h xor (h ushr 13)
        h *= -1028477387
        h = h xor (h ushr 16)
        return (h ushr 8).toFloat() / 1.6777216E7f
    }

    private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t

    private fun smooth(e0: Float, e1: Float, x: Float): Float {
        val t = clamp01((x - e0) / (e1 - e0))
        return t * t * (3.0f - 2.0f * t)
    }

    private fun clamp01(v: Float): Float = if (v < 0.0f) 0.0f else if (v > 1.0f) 1.0f else v
}
