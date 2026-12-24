/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.particles

import java.io.File
import xyz.zywl.visuals.image.ImageLoader

internal object ImageProcessor {
    const val MAX_SIDE = 4096

    @JvmStatic
    @Throws(ImageLoader.LoadException::class)
    fun process(file: File, square: Square?, maxSize: Int): Result {
        val image = ImageLoader.load(file, MAX_SIDE, true)
        val w = image.width
        val h = image.height
        val argb = image.argb
        val result = Result()
        result.originalWidth = image.fileWidth
        result.originalHeight = image.fileHeight
        val longer = Math.max(w, h)
        val shorter = Math.min(w, h)
        val size: Int
        val level0: FloatArray
        if (w == h) {
            size = Math.min(maxSize, w)
            level0 = resample(argb, w, 0, 0, w, h, size, size)
            result.how = if (size == w) "kept" else "scaled"
        } else if (square === Square.CROP) {
            size = Math.min(maxSize, shorter)
            level0 = resample(argb, w, (w - shorter) / 2, (h - shorter) / 2, shorter, shorter, size, size)
            result.how = "cropped"
        } else if (square === Square.FIT) {
            size = Math.min(maxSize, longer)
            val fw = Math.max(1, Math.round(w.toFloat() * (size.toFloat() / longer.toFloat())))
            val fh = Math.max(1, Math.round(h.toFloat() * (size.toFloat() / longer.toFloat())))
            val inner = resample(argb, w, 0, 0, w, h, fw, fh)
            level0 = FloatArray(size * size * 4)
            val ox = (size - fw) / 2
            val oy = (size - fh) / 2
            for (y in 0 until fh) {
                System.arraycopy(inner, y * fw * 4, level0, ((oy + y) * size + ox) * 4, fw * 4)
            }
            result.how = "fitted"
        } else {
            size = Math.min(maxSize, longer)
            level0 = resample(argb, w, 0, 0, w, h, size, size)
            result.how = "stretched"
        }
        result.size = size
        var levels = 1
        var s = size
        while (s > 1) {
            ++levels
            s = Math.max(1, s / 2)
        }
        val levelSizes = IntArray(levels)
        var current = level0
        var currentSize = size
        result.levels = Array(levels) { l ->
            val packed = unpremultiply(current, currentSize * currentSize)
            ImageOps.bleed(packed, currentSize, currentSize)
            levelSizes[l] = currentSize
            if (l == 0) result.average = averageOf(current, currentSize * currentSize)
            if (l + 1 < levels) {
                val nextSize = Math.max(1, currentSize / 2)
                current = resize(current, currentSize, currentSize, nextSize, nextSize)
                currentSize = nextSize
            }
            packed
        }
        result.levelSizes = levelSizes
        return result
    }

    private fun resample(argb: IntArray, stride: Int, x0: Int, y0: Int, cw: Int, ch: Int, dw: Int, dh: Int): FloatArray {
        val kx = Kernel.of(cw, dw)
        val rows = FloatArray(dw * ch * 4)
        val line = FloatArray(cw * 4)
        for (y in 0 until ch) {
            val src = (y0 + y) * stride + x0
            for (x in 0 until cw) {
                val c = argb[src + x]
                val a = (c ushr 24).toFloat() / 255.0f
                line[x * 4] = (c shr 16 and 0xff).toFloat() / 255.0f * a
                line[x * 4 + 1] = (c shr 8 and 0xff).toFloat() / 255.0f * a
                line[x * 4 + 2] = (c and 0xff).toFloat() / 255.0f * a
                line[x * 4 + 3] = a
            }
            kx.apply(line, 0, 4, rows, y * dw * 4, 4, dw)
        }
        return resizeVertical(rows, dw, ch, dh)
    }

    private fun resize(src: FloatArray, w: Int, h: Int, dw: Int, dh: Int): FloatArray {
        val kx = Kernel.of(w, dw)
        val rows = FloatArray(dw * h * 4)
        for (y in 0 until h) {
            kx.apply(src, y * w * 4, 4, rows, y * dw * 4, 4, dw)
        }
        return resizeVertical(rows, dw, h, dh)
    }

    private fun resizeVertical(rows: FloatArray, w: Int, h: Int, dh: Int): FloatArray {
        val ky = Kernel.of(h, dh)
        val out = FloatArray(w * dh * 4)
        for (x in 0 until w) ky.apply(rows, x * 4, w * 4, out, x * 4, w * 4, dh)
        for (i in out.indices step 4) {
            val a = Math.max(0.0f, Math.min(1.0f, out[i + 3]))
            out[i + 3] = a
            out[i] = Math.max(0.0f, Math.min(a, out[i]))
            out[i + 1] = Math.max(0.0f, Math.min(a, out[i + 1]))
            out[i + 2] = Math.max(0.0f, Math.min(a, out[i + 2]))
        }
        return out
    }

    private fun unpremultiply(p: FloatArray, n: Int): IntArray {
        val out = IntArray(n)
        for (i in 0 until n) {
            val a = p[i * 4 + 3]
            val ai = Math.round(a * 255.0f)
            if (ai <= 0) {
                out[i] = 0
                continue
            }
            val r = Math.min(255, Math.round(p[i * 4] / a * 255.0f))
            val g = Math.min(255, Math.round(p[i * 4 + 1] / a * 255.0f))
            val b = Math.min(255, Math.round(p[i * 4 + 2] / a * 255.0f))
            out[i] = (ai shl 24) or (r shl 16) or (g shl 8) or b
        }
        return out
    }

    private fun averageOf(p: FloatArray, n: Int): Int {
        var r = 0.0
        var g = 0.0
        var b = 0.0
        var a = 0.0
        for (i in 0 until n) {
            r += p[i * 4].toDouble()
            g += p[i * 4 + 1].toDouble()
            b += p[i * 4 + 2].toDouble()
            a += p[i * 4 + 3].toDouble()
        }
        if (a <= 0.0) return 0xffffff
        val ai = Math.min(255L, Math.round(a / n.toDouble() * 255.0)).toInt()
        return (ai shl 24) or (Math.min(255L, Math.round(r / a * 255.0)).toInt() shl 16) or
            (Math.min(255L, Math.round(g / a * 255.0)).toInt() shl 8) or Math.min(255L, Math.round(b / a * 255.0)).toInt()
    }

    enum class Square { STRETCH, FIT, CROP }

    class Result {
        @JvmField var originalWidth = 0
        @JvmField var originalHeight = 0
        @JvmField var size = 0
        @JvmField var levels: Array<IntArray>? = null
        @JvmField var levelSizes: IntArray? = null
        @JvmField var average = 0
        @JvmField var how: String? = null
    }

    private class Kernel(
        private val srcLen: Int,
        private val start: IntArray?,
        private val count: IntArray?,
        private val offset: IntArray?,
        private val weights: FloatArray?,
        private val identity: Boolean
    ) {
        fun apply(input: FloatArray, inBase: Int, inStep: Int, out: FloatArray, outBase: Int, outStep: Int, dstLen: Int) {
            if (identity) {
                for (i in 0 until dstLen) {
                    System.arraycopy(input, inBase + i * inStep, out, outBase + i * outStep, 4)
                }
                return
            }
            val last = srcLen - 1
            for (i in 0 until dstLen) {
                var r = 0.0f
                var g = 0.0f
                var b = 0.0f
                var a = 0.0f
                val s = start!![i]
                val n = count!![i]
                val o = offset!![i]
                for (k in 0 until n) {
                    var j = s + k
                    if (j < 0) {
                        j = 0
                    } else if (j > last) {
                        j = last
                    }
                    val w = weights!![o + k]
                    val p = inBase + j * inStep
                    r += input[p] * w
                    g += input[p + 1] * w
                    b += input[p + 2] * w
                    a += input[p + 3] * w
                }
                val q = outBase + i * outStep
                out[q] = r
                out[q + 1] = g
                out[q + 2] = b
                out[q + 3] = a
            }
        }

        companion object {
            fun of(src: Int, dst: Int): Kernel {
                if (src == dst) return Kernel(src, null, null, null, null, true)
                val start = IntArray(dst)
                val count = IntArray(dst)
                val offset = IntArray(dst)
                val weights: FloatArray
                if (dst < src) {
                    val scale = src.toDouble() / dst.toDouble()
                    val taps = Math.ceil(scale).toInt() + 2
                    weights = FloatArray(dst * taps)
                    for (i in 0 until dst) {
                        val s0 = i.toDouble() * scale
                        val s1 = (i + 1).toDouble() * scale
                        val j0 = Math.floor(s0).toInt()
                        val j1 = Math.min(src - 1, Math.ceil(s1).toInt() - 1)
                        start[i] = j0
                        offset[i] = i * taps
                        var n = 0
                        for (j in j0..j1) {
                            val overlap = Math.min(s1, (j + 1).toDouble()) - Math.max(s0, j.toDouble())
                            weights[i * taps + n++] = (Math.max(0.0, overlap) / scale).toFloat()
                        }
                        count[i] = n
                    }
                } else {
                    weights = FloatArray(dst * 4)
                    val scale = src.toDouble() / dst.toDouble()
                    for (i in 0 until dst) {
                        val x = (i.toDouble() + 0.5) * scale - 0.5
                        val ix = Math.floor(x).toInt()
                        val t = (x - ix.toDouble()).toFloat()
                        start[i] = ix - 1
                        count[i] = 4
                        offset[i] = i * 4
                        weights[i * 4] = ((-0.5f * t + 1.0f) * t - 0.5f) * t
                        weights[i * 4 + 1] = (1.5f * t - 2.5f) * t * t + 1.0f
                        weights[i * 4 + 2] = ((-1.5f * t + 2.0f) * t + 0.5f) * t
                        weights[i * 4 + 3] = (0.5f * t - 0.5f) * t * t
                    }
                }
                return Kernel(src, start, count, offset, weights, false)
            }
        }
    }
}
