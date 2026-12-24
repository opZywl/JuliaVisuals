/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.ui.crosshair

import net.minecraft.client.renderer.GlStateManager
import xyz.zywl.visuals.gui.Ui

internal class MenuPixels private constructor() {
    companion object {
        private var savedPx = 0.0f
        private var depth = 0

        @JvmStatic
        fun begin(x: Float, y: Float) {
            if (depth++ > 0) {
                throw IllegalStateException("MenuPixels.begin twice")
            }
            savedPx = Ui.px
            GlStateManager.pushMatrix()
            GlStateManager.translate(x, y, 0.0f)
            GlStateManager.scale(1.0f / savedPx, 1.0f / savedPx, 1.0f)
            Ui.px = 1.0f
        }

        @JvmStatic
        fun menuPx(): Float = if (depth > 0) savedPx else Ui.px

        @JvmStatic
        fun end() {
            depth = 0
            Ui.px = savedPx
            GlStateManager.popMatrix()
            Ui.premultiplied(false)
            GlStateManager.disableAlpha()
            GlStateManager.enableBlend()
            GlStateManager.tryBlendFuncSeparate(770, 771, 1, 771)
            GlStateManager.enableTexture2D()
            GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f)
        }
    }
}
