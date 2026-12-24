/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.misc.skins

import java.nio.ByteBuffer
import java.security.MessageDigest
import java.security.NoSuchAlgorithmException
import java.util.Arrays
import java.util.Locale
import xyz.zywl.visuals.image.ImageLoader

class SkinImage private constructor(
    @JvmField val size: Int,
    @JvmField val argb: IntArray,
    @JvmField val slim: Boolean,
    @JvmField val legacy: Boolean,
    @JvmField val hash: String,
) {
    fun hd(): Boolean = size > 64

    fun face(sideOut: IntArray): IntArray {
        val s = size / 64
        val n = 8 * s
        val step = Math.max(1, n / 32)
        val side = n / step
        val out = IntArray(side * side)
        for (y in 0 until side) {
            for (x in 0 until side) {
                val fx = x * step
                val fy = y * step
                val base = argb[(8 * s + fy) * size + 8 * s + fx] or 0xFF000000.toInt()
                val hat = argb[(8 * s + fy) * size + 40 * s + fx]
                out[y * side + x] = over(hat, base)
            }
        }
        sideOut[0] = side
        return out
    }

    companion object {
        const val MAX_FILE = 0x800000L
        private val WIDTHS = intArrayOf(64, 128, 256, 512, 1024)

        @JvmStatic
        @Throws(ImageLoader.LoadException::class)
        fun read(bytes: ByteArray, name: String): SkinImage {
            if (bytes.size.toLong() > MAX_FILE) {
                throw ImageLoader.LoadException(String.format(Locale.ROOT, "This file is %.1f MB; skins can be up to 8 MB.", bytes.size.toDouble() / 1048576.0))
            }
            val format = ImageLoader.detect(bytes)
            if (format != ImageLoader.Format.PNG && format.readable) {
                throw ImageLoader.LoadException("Skins are PNG images (they need see-through parts); this file is " + format.description + ". Save it as PNG and try again.")
            }
            val wh = ImageLoader.dimensions(bytes, name)
            check(wh[0], wh[1])
            val image = ImageLoader.decodeBytes(bytes, name, 1024, false)
            check(image.width, image.height)
            return process(image.width, image.height, image.argb)
        }

        @JvmStatic
        @JvmName("check")
        @Throws(ImageLoader.LoadException::class)
        internal fun check(w: Int, h: Int) {
            for (s in WIDTHS) {
                if (w == s && (h == s || h == s / 2)) return
            }
            throw ImageLoader.LoadException("Skins must be 64\u00d764, 64\u00d732, or an HD size like 128\u00d7128. This image is " + w + "\u00d7" + h + ".")
        }

        @JvmStatic
        fun process(w: Int, h: Int, src: IntArray): SkinImage {
            val s = w / 64
            val legacy = h == w / 2
            val px = IntArray(w * w)
            System.arraycopy(src, 0, px, 0, w * h)
            if (legacy) {
                mirrorLimb(px, w, s, 0, 16, 16, 48)
                mirrorLimb(px, w, s, 40, 16, 32, 48)
            }
            val slim = seeThrough(px, w, s, 54, 20, 56, 32)
            solid(px, w, s, 0, 0, 32, 16)
            emptyIfSolid(px, w, s, 32, 0, 64, 32)
            solid(px, w, s, 0, 16, 64, 32)
            emptyIfSolid(px, w, s, 0, 32, 16, 48)
            emptyIfSolid(px, w, s, 16, 32, 40, 48)
            emptyIfSolid(px, w, s, 40, 32, 56, 48)
            emptyIfSolid(px, w, s, 0, 48, 16, 64)
            solid(px, w, s, 16, 48, 48, 64)
            emptyIfSolid(px, w, s, 48, 48, 64, 64)
            return SkinImage(w, px, slim, legacy, hash(w, px))
        }

        private fun mirrorLimb(px: IntArray, w: Int, s: Int, sx: Int, sy: Int, dx: Int, dy: Int) {
            flipCopy(px, w, s, sx + 4, sy, dx + 4, dy, 4, 4)
            flipCopy(px, w, s, sx + 8, sy, dx + 8, dy, 4, 4)
            flipCopy(px, w, s, sx + 8, sy + 4, dx, dy + 4, 4, 12)
            flipCopy(px, w, s, sx + 4, sy + 4, dx + 4, dy + 4, 4, 12)
            flipCopy(px, w, s, sx, sy + 4, dx + 8, dy + 4, 4, 12)
            flipCopy(px, w, s, sx + 12, sy + 4, dx + 12, dy + 4, 4, 12)
        }

        private fun flipCopy(px: IntArray, w: Int, s: Int, sx: Int, sy: Int, dx: Int, dy: Int, fw: Int, fh: Int) {
            val cw = fw * s
            val ch = fh * s
            val x0 = sx * s
            val y0 = sy * s
            val x1 = dx * s
            val y1 = dy * s
            for (y in 0 until ch) {
                val from = (y0 + y) * w + x0
                val to = (y1 + y) * w + x1 + cw - 1
                for (x in 0 until cw) {
                    px[to - x] = px[from + x]
                }
            }
        }

        private fun seeThrough(px: IntArray, w: Int, s: Int, x0: Int, y0: Int, x1: Int, y1: Int): Boolean {
            for (y in y0 * s until y1 * s) {
                for (x in x0 * s until x1 * s) {
                    if ((px[y * w + x] ushr 24) != 0) return false
                }
            }
            return true
        }

        private fun solid(px: IntArray, w: Int, s: Int, x0: Int, y0: Int, x1: Int, y1: Int) {
            for (y in y0 * s until y1 * s) {
                for (x in x0 * s until x1 * s) {
                    val n = y * w + x
                    px[n] = px[n] or 0xFF000000.toInt()
                }
            }
        }

        private fun emptyIfSolid(px: IntArray, w: Int, s: Int, x0: Int, y0: Int, x1: Int, y1: Int) {
            for (y in y0 * s until y1 * s) {
                for (x in x0 * s until x1 * s) {
                    if ((px[y * w + x] ushr 24) < 128) return
                }
            }
            for (y in y0 * s until y1 * s) {
                for (x in x0 * s until x1 * s) {
                    val n = y * w + x
                    px[n] = px[n] and 0xFFFFFF
                }
            }
        }

        @JvmStatic
        @JvmName("hash")
        internal fun hash(size: Int, px: IntArray): String {
            try {
                val md = MessageDigest.getInstance("SHA-1")
                val b = ByteBuffer.allocate(4 + px.size * 4)
                b.putInt(size)
                b.asIntBuffer().put(px)
                md.update(b.array())
                val d = md.digest()
                val sb = StringBuilder(d.size * 2)
                for (v in d) {
                    val value = v.toInt()
                    sb.append(Character.forDigit((value shr 4) and 0xF, 16)).append(Character.forDigit(value and 0xF, 16))
                }
                return sb.toString()
            } catch (_: NoSuchAlgorithmException) {
                return Integer.toHexString(Arrays.hashCode(px)) + Integer.toHexString(size)
            }
        }

        private fun over(top: Int, bottom: Int): Int {
            val a = top ushr 24
            if (a == 0) return bottom
            if (a == 255) return top
            val r = (((top shr 16) and 0xFF) * a + ((bottom shr 16) and 0xFF) * (255 - a)) / 255
            val g = (((top shr 8) and 0xFF) * a + ((bottom shr 8) and 0xFF) * (255 - a)) / 255
            val bl = ((top and 0xFF) * a + (bottom and 0xFF) * (255 - a)) / 255
            return 0xFF000000.toInt() or (r shl 16) or (g shl 8) or bl
        }
    }
}
