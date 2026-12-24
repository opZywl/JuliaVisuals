/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.web

import net.minecraft.client.Minecraft
import net.minecraft.client.renderer.GlStateManager
import net.minecraft.client.renderer.OpenGlHelper
import net.minecraft.client.shader.Framebuffer
import org.lwjgl.BufferUtils
import org.lwjgl.opengl.GL11
import xyz.zywl.visuals.gui.Ui
import java.awt.image.BufferedImage

internal object IconExport {
    @JvmStatic
    fun render(size: Int, painter: Painter): BufferedImage? {
        if (!OpenGlHelper.isFramebufferEnabled()) {
            return null
        }
        val mc = Minecraft.getMinecraft()
        val fb = Framebuffer(size, size, false)
        val oldPx = Ui.px
        GlStateManager.matrixMode(GL11.GL_PROJECTION)
        GlStateManager.pushMatrix()
        GlStateManager.matrixMode(GL11.GL_MODELVIEW)
        GlStateManager.pushMatrix()
        try {
            fb.setFramebufferColor(0f, 0f, 0f, 0f)
            fb.framebufferClear()
            fb.bindFramebuffer(true)
            GlStateManager.matrixMode(GL11.GL_PROJECTION)
            GlStateManager.loadIdentity()
            GlStateManager.ortho(0.0, size.toDouble(), size.toDouble(), 0.0, 1000.0, 3000.0)
            GlStateManager.matrixMode(GL11.GL_MODELVIEW)
            GlStateManager.loadIdentity()
            GlStateManager.translate(0f, 0f, -2000f)
            GlStateManager.disableDepth()
            GlStateManager.disableAlpha()
            GlStateManager.disableLighting()
            GlStateManager.disableTexture2D()
            GlStateManager.enableBlend()
            GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA)
            GlStateManager.color(1f, 1f, 1f, 1f)
            Ui.px = 1f
            Ui.beginFrame()
            try {
                painter.paint(size.toFloat())
            } finally {
                Ui.endFrame()
            }
            val pixels = BufferUtils.createByteBuffer(size * size * 4)
            GL11.glPixelStorei(GL11.GL_PACK_ALIGNMENT, 1)
            GL11.glReadPixels(0, 0, size, size, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, pixels)
            val img = BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB)
            for (y in 0 until size) {
                for (x in 0 until size) {
                    val cover = pixels.get((y * size + x) * 4).toInt() and 0xFF
                    img.setRGB(x, size - 1 - y, (cover shl 24) or 0xFFFFFF)
                }
            }
            return img
        } finally {
            Ui.px = oldPx
            GlStateManager.matrixMode(GL11.GL_PROJECTION)
            GlStateManager.popMatrix()
            GlStateManager.matrixMode(GL11.GL_MODELVIEW)
            GlStateManager.popMatrix()
            GlStateManager.enableTexture2D()
            GlStateManager.enableAlpha()
            GlStateManager.enableDepth()
            fb.unbindFramebuffer()
            fb.deleteFramebuffer()
            mc.framebuffer.bindFramebuffer(true)
        }
    }

    fun interface Painter {
        fun paint(size: Float)
    }
}
