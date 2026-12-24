/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.gui

import java.awt.Color
import java.awt.RenderingHints
import java.awt.geom.AffineTransform
import java.awt.image.BufferedImage
import java.io.IOException
import net.minecraft.client.renderer.GlStateManager
import net.minecraft.client.renderer.texture.TextureUtil
import org.lwjgl.BufferUtils
import org.lwjgl.opengl.GL11
import xyz.zywl.visuals.core.Core
import xyz.zywl.visuals.module.watermark.SvgPath

internal object BrandMark {
    const val SITE_URL = "https://lucas-lima.xyz/"
    const val DISCORD_URL = "https://discord.com/invite/3XRFGeqEYD"
    const val GITHUB_URL = "https://github.com/opZywl/JuliaVisuals"
    const val WORD_RATIO = 2.0f
    const val CREDIT_RATIO = 8.0f
    const val CREDIT_INK = 0.896f

    @JvmField val CREDIT = Art("/assets/julia/brand/by-zywl.svg", 512, 64)
    @JvmField val DISCORD = Art("/assets/julia/discord/Discord-Symbol-Blurple.svg", 128, 128)
    @JvmField val GITHUB = Art("/assets/julia/brand/github.svg", 128, 128)

    private val wordmarks = Array(8) { Art("/assets/julia/brand/julia-$it.svg", 512, 256) }

    class Art internal constructor(internal val resource: String, internal val width: Int, internal val height: Int) {
        internal var texture = 0
        internal var tried = false
    }

    @JvmStatic
    fun nextWordmark(): Art = wordmarks[MenuMemory.nextWordmark(wordmarks.size)]

    @JvmStatic
    fun draw(art: Art, x: Float, y: Float, w: Float, h: Float, color: Int): Boolean {
        if (!art.tried) {
            art.tried = true
            try {
                art.texture = build(art)
            } catch (failure: IOException) {
                Core.LOG.warn("Could not draw {}", art.resource, failure)
            } catch (failure: RuntimeException) {
                Core.LOG.warn("Could not draw {}", art.resource, failure)
            }
        }
        if (art.texture == 0) return false
        Ui.image(art.texture, x, y, w, h, 0.0f, 0.0f, 1.0f, 1.0f, color)
        return true
    }

    private fun build(art: Art): Int {
        val svg = SvgPath.resource(art.resource)
        val box = svg.viewBox
        val scale = Math.min(art.width / box[2], art.height / box[3])
        val fit = AffineTransform()
        fit.translate((art.width - box[2] * scale) / 2.0, (art.height - box[3] * scale) / 2.0)
        fit.scale(scale, scale)
        fit.translate(-box[0], -box[1])
        val image = BufferedImage(art.width, art.height, BufferedImage.TYPE_INT_ARGB)
        val graphics = image.createGraphics()
        graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        graphics.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY)
        graphics.color = Color.WHITE
        graphics.fill(fit.createTransformedShape(svg.path))
        graphics.dispose()

        var alpha = image.getRGB(0, 0, art.width, art.height, null, 0, art.width)
        for (i in alpha.indices) alpha[i] = alpha[i] ushr 24
        var levels = 0
        var size = minOf(art.width, art.height)
        while (size >= 8) {
            levels++
            size /= 2
        }
        val id = TextureUtil.glGenTextures()
        GlStateManager.bindTexture(id)
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, 33085, levels - 1)
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR_MIPMAP_LINEAR)
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR)
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, 33071)
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, 33071)
        var w = art.width
        var h = art.height
        for (level in 0 until levels) {
            val pixels = BufferUtils.createIntBuffer(w * h)
            for (i in 0 until w * h) pixels.put((alpha[i] shl 24) or 0xFFFFFF)
            pixels.flip()
            GL11.glTexImage2D(GL11.GL_TEXTURE_2D, level, 32856, w, h, 0, 32993, 33639, pixels)
            if (level + 1 < levels) {
                alpha = half(alpha, w, h)
                w /= 2
                h /= 2
            }
        }
        return id
    }

    private fun half(alpha: IntArray, w: Int, h: Int): IntArray {
        val nw = w / 2
        val nh = h / 2
        val next = IntArray(nw * nh)
        for (y in 0 until nh) {
            for (x in 0 until nw) {
                val i = y * 2 * w + x * 2
                next[y * nw + x] = (alpha[i] + alpha[i + 1] + alpha[i + w] + alpha[i + w + 1] + 2) / 4
            }
        }
        return next
    }
}
