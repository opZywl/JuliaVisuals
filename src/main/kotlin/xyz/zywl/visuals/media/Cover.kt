/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.media

import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import javax.imageio.ImageIO

class Cover private constructor(@JvmField val pixels: IntArray, @JvmField val vivid: Int, @JvmField val second: Int) {
    companion object {
        const val SIZE = 128
        private const val HUES = 24
        internal const val PLAIN = 0xFFD5D2DC.toInt()

        @JvmStatic
        fun decode(bytes: ByteArray): Cover? {
            val image = ImageIO.read(ByteArrayInputStream(bytes)) ?: return null
            return of(image)
        }

        @JvmStatic
        fun of(image: BufferedImage): Cover {
            val side = Math.min(image.width, image.height)
            val left = (image.width - side) / 2
            val top = (image.height - side) / 2
            var from = BufferedImage(side, side, BufferedImage.TYPE_INT_ARGB)
            draw(from, image, left, top, side)
            while (from.width > SIZE * 2) {
                val half = BufferedImage(from.width / 2, from.width / 2, BufferedImage.TYPE_INT_ARGB)
                draw(half, from, 0, 0, from.width)
                from = half
            }
            val small = BufferedImage(SIZE, SIZE, BufferedImage.TYPE_INT_ARGB)
            draw(small, from, 0, 0, from.width)
            val pixels = small.getRGB(0, 0, SIZE, SIZE, null, 0, SIZE)
            for (i in pixels.indices) pixels[i] = solid(pixels[i])
            val colors = colors(pixels)
            return Cover(pixels, colors[0], colors[1])
        }

        private fun draw(to: BufferedImage, from: BufferedImage, x: Int, y: Int, side: Int) {
            val g = to.createGraphics()
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR)
            g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY)
            g.drawImage(from, 0, 0, to.width, to.height, x, y, x + side, y + side, null)
            g.dispose()
        }

        private fun solid(color: Int): Int = color or 0xFF000000.toInt()

        private fun colors(pixels: IntArray): IntArray {
            val weight = FloatArray(HUES)
            val x = FloatArray(HUES)
            val y = FloatArray(HUES)
            val saturation = FloatArray(HUES)
            val hsb = FloatArray(3)
            var i = 0
            while (i < pixels.size) {
                val c = pixels[i]
                java.awt.Color.RGBtoHSB(c shr 16 and 255, c shr 8 and 255, c and 255, hsb)
                val strength = hsb[1] * hsb[1] * hsb[2] * Math.min(1.0f, hsb[2] * 2.2f)
                if (hsb[1] > 0.16f && hsb[2] > 0.14f) {
                    val bin = (hsb[0] * HUES).toInt() % HUES
                    val angle = hsb[0] * 2.0 * Math.PI
                    weight[bin] += strength
                    x[bin] += (Math.cos(angle) * strength).toFloat()
                    y[bin] += (Math.sin(angle) * strength).toFloat()
                    saturation[bin] += hsb[1] * strength
                }
                i += 3
            }
            val first = heaviest(weight, -1)
            if (first < 0 || weight[first] < pixels.size / 3.0f * 0.0035f) return intArrayOf(PLAIN, PLAIN)
            val second = heaviest(weight, first)
            val vivid = tone(first, weight, x, y, saturation)
            return intArrayOf(vivid, if (second < 0 || weight[second] < weight[first] * 0.12f) vivid else tone(second, weight, x, y, saturation))
        }

        private fun heaviest(weight: FloatArray, not: Int): Int {
            var best = -1
            for (b in 0 until HUES) {
                val apart = if (not < 0) HUES else Math.min(Math.floorMod(b - not, HUES), Math.floorMod(not - b, HUES))
                if (apart < 3 || weight[b] <= 0.0f) continue
                if (best < 0 || weight[b] > weight[best]) best = b
            }
            return best
        }

        private fun tone(bin: Int, weight: FloatArray, x: FloatArray, y: FloatArray, saturation: FloatArray): Int {
            val hue = (Math.atan2(y[bin].toDouble(), x[bin].toDouble()) / (2.0 * Math.PI)).toFloat()
            val s = (saturation[bin] / weight[bin] * 0.9f + 0.05f).coerceIn(0.38f, 0.78f)
            return solid(java.awt.Color.HSBtoRGB(hue, s, 1.0f))
        }
    }
}
