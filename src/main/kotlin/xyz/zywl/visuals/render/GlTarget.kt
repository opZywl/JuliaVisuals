/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.render

import java.nio.ByteBuffer
import net.minecraft.client.renderer.GlStateManager
import net.minecraft.client.renderer.OpenGlHelper
import net.minecraft.client.renderer.texture.TextureUtil
import org.lwjgl.opengl.GL11
import org.lwjgl.opengl.GL12
import org.lwjgl.opengl.GL14

class GlTarget private constructor(
    @JvmField val width: Int,
    @JvmField val height: Int,
    @JvmField val texture: Int,
    private val fbo: Int,
    private val depth: Int,
) {
    fun bind() {
        OpenGlHelper.glBindFramebuffer(OpenGlHelper.GL_FRAMEBUFFER, fbo)
        GlStateManager.viewport(0, 0, width, height)
    }

    fun delete() {
        if (depth >= 0) {
            OpenGlHelper.glDeleteRenderbuffers(depth)
        }
        OpenGlHelper.glDeleteFramebuffers(fbo)
        TextureUtil.deleteTexture(texture)
    }

    companion object {
        @JvmStatic
        fun create(width: Int, height: Int, internalFormat: Int, format: Int, linear: Boolean, withDepth: Boolean): GlTarget? {
            val tex = TextureUtil.glGenTextures()
            GlStateManager.bindTexture(tex)
            val filter = if (linear) GL11.GL_LINEAR else GL11.GL_NEAREST
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, filter)
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, filter)
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE)
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE)
            GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, internalFormat, width, height, 0, format, GL11.GL_UNSIGNED_BYTE, null as ByteBuffer?)
            val fb = OpenGlHelper.glGenFramebuffers()
            OpenGlHelper.glBindFramebuffer(OpenGlHelper.GL_FRAMEBUFFER, fb)
            OpenGlHelper.glFramebufferTexture2D(OpenGlHelper.GL_FRAMEBUFFER, OpenGlHelper.GL_COLOR_ATTACHMENT0, GL11.GL_TEXTURE_2D, tex, 0)
            var rb = -1
            if (withDepth) {
                rb = OpenGlHelper.glGenRenderbuffers()
                OpenGlHelper.glBindRenderbuffer(OpenGlHelper.GL_RENDERBUFFER, rb)
                OpenGlHelper.glRenderbufferStorage(OpenGlHelper.GL_RENDERBUFFER, GL14.GL_DEPTH_COMPONENT24, width, height)
                OpenGlHelper.glFramebufferRenderbuffer(OpenGlHelper.GL_FRAMEBUFFER, OpenGlHelper.GL_DEPTH_ATTACHMENT, OpenGlHelper.GL_RENDERBUFFER, rb)
            }
            val target = GlTarget(width, height, tex, fb, rb)
            if (OpenGlHelper.glCheckFramebufferStatus(OpenGlHelper.GL_FRAMEBUFFER) != OpenGlHelper.GL_FRAMEBUFFER_COMPLETE) {
                target.delete()
                return null
            }
            return target
        }

        @JvmStatic
        fun delete(target: GlTarget?) {
            target?.delete()
        }
    }
}
