/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.render

import net.minecraft.client.renderer.GlStateManager
import net.minecraft.client.renderer.OpenGlHelper
import org.lwjgl.opengl.GL11

object RenderState {
    private var depth = 0

    @JvmStatic
    fun begin() {
        if (depth++ > 0) {
            return
        }
        apply()
    }

    @JvmStatic
    fun suspend() {
        if (depth > 0) {
            Vfx.flush()
            restore()
        }
    }

    @JvmStatic
    fun resume() {
        if (depth > 0) {
            apply()
        }
    }

    private fun apply() {
        GlStateManager.setActiveTexture(OpenGlHelper.lightmapTexUnit)
        GlStateManager.disableTexture2D()
        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit)
        GlStateManager.disableLighting()
        GlStateManager.disableFog()
        GlStateManager.disableAlpha()
        GlStateManager.enableBlend()
        GlStateManager.enableTexture2D()
        GlStateManager.enableDepth()
        GlStateManager.depthFunc(GL11.GL_LEQUAL)
        GlStateManager.disableCull()
        GlStateManager.shadeModel(GL11.GL_SMOOTH)
        additive()
        Vfx.resetTextureBinding()
    }

    @JvmStatic
    fun end() {
        if (depth == 0 || --depth > 0) {
            return
        }
        Vfx.flush()
        restore()
    }

    private fun restore() {
        GlStateManager.disablePolygonOffset()
        GlStateManager.doPolygonOffset(0.0f, 0.0f)
        GlStateManager.depthMask(true)
        GlStateManager.depthFunc(GL11.GL_LEQUAL)
        GlStateManager.enableDepth()
        GlStateManager.enableCull()
        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO)
        GlStateManager.disableBlend()
        GlStateManager.enableAlpha()
        GlStateManager.alphaFunc(GL11.GL_GREATER, 0.1f)
        GlStateManager.shadeModel(GL11.GL_FLAT)
        GlStateManager.enableTexture2D()
        GlStateManager.resetColor()
        GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f)
    }

    @JvmStatic
    fun additive() {
        Vfx.flush()
        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA)
        GlStateManager.depthMask(false)
    }

    @JvmStatic
    fun translucent(writeDepth: Boolean) {
        Vfx.flush()
        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA)
        GlStateManager.depthMask(writeDepth)
    }

    @JvmStatic
    fun decal(on: Boolean) {
        Vfx.flush()
        if (on) {
            GlStateManager.enablePolygonOffset()
            GlStateManager.doPolygonOffset(-2.0f, -8.0f)
        } else {
            GlStateManager.disablePolygonOffset()
            GlStateManager.doPolygonOffset(0.0f, 0.0f)
        }
    }
}
