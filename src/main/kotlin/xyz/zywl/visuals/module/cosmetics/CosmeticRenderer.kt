/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.cosmetics

import java.nio.FloatBuffer
import net.minecraft.client.renderer.GlStateManager
import org.lwjgl.BufferUtils
import org.lwjgl.opengl.GL11
import xyz.zywl.visuals.fx.pass.FxPass
import xyz.zywl.visuals.fx.pass.FxPasses
import xyz.zywl.visuals.render.RenderState
import xyz.zywl.visuals.render.Textures
import xyz.zywl.visuals.render.Vfx

internal object CosmeticRenderer {
    private val PASSES = FxPass.values()
    private val MATRIX: FloatBuffer = BufferUtils.createFloatBuffer(16)

    fun onMannequin(c: CosmeticContext, style: CosmeticStyle, onHead: Boolean) {
        GlStateManager.pushMatrix()
        try {
            GlStateManager.rotate(180.0f, 0.0f, 1.0f, 0.0f)
            GlStateManager.scale(-1.0f, -1.0f, 1.0f)
            GlStateManager.scale(0.9375f, 0.9375f, 0.9375f)
            GlStateManager.translate(0.0f, -1.5078125f, 0.0f)
            draw(c, style, onHead)
        } finally {
            GlStateManager.popMatrix()
        }
    }

    fun draw(c: CosmeticContext, style: CosmeticStyle, onHead: Boolean) {
        Textures.ensureLoaded()
        GlStateManager.pushMatrix()
        GlStateManager.scale(-1.0f, -1.0f, 1.0f)
        if (onHead) GlStateManager.rotate(180.0f, 0.0f, 1.0f, 0.0f)
        RenderState.begin()
        try {
            c.cam.captureModelView()
            MATRIX.clear()
            GL11.glGetFloat(GL11.GL_PROJECTION_MATRIX, MATRIX)
            c.cam.projectionScaleY = if (MATRIX.get(15) > 0.5f) 0.0 else MATRIX.get(5).toDouble()
            Vfx.setCamera(c.cam)
            for (pass in PASSES) {
                FxPasses.state(pass)
                style.draw(c, pass)
                Vfx.flush()
            }
            if (c.canShed) style.shed(c)
        } finally {
            RenderState.end()
            GlStateManager.popMatrix()
        }
    }
}
