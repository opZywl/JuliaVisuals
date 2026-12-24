/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.hud

import net.minecraft.client.Minecraft
import xyz.zywl.visuals.gui.Ui
import xyz.zywl.visuals.module.watermark.IslandGlass
import xyz.zywl.visuals.render.ColorUtil
import kotlin.math.min

object HudPanel {
    private val SHINE = HudGlint.Shine()

    private fun units1080(pixels1080: Float): Float = pixels1080 * Minecraft.getMinecraft().displayHeight / 1080f / Ui.px

    @JvmStatic
    fun background(x: Float, y: Float, w: Float, h: Float, r: Float, look: HudLook, alpha: Float) {
        if (alpha <= 0.002f || w <= 0f || h <= 0f || !look.background) {
            return
        }
        val radius = min(r, min(w, h) / 2f)
        if (look.shadow) {
            val strength = if (look.colors.light) 0.35f else 0.6f
            Ui.shadow(x, y + units1080(2.5f), w, h, radius, units1080(9f), ColorUtil.mulAlpha(look.colors.shadow, strength * alpha))
        }
        val glassDrawn = look.glass && IslandGlass.hasScreen() &&
            IslandGlass.draw(x, y, w, h, radius, look.colors.glassTint, look.colors.glassRim, alpha)
        if (!glassDrawn) {
            Ui.roundRect(x, y, w, h, radius, look.bg(alpha))
        }
    }

    @JvmStatic
    fun foreground(x: Float, y: Float, w: Float, h: Float, r: Float, look: HudLook, alpha: Float) {
        if (alpha <= 0.002f || w <= 0f || h <= 0f) {
            return
        }
        val radius = min(r, min(w, h) / 2f)
        if (look.outline) {
            Ui.outline(x, y, w, h, radius, 1f / Ui.px, ColorUtil.mulAlpha(look.colors.outline, alpha))
        }
        if (look.glint && look.background) {
            glint(x, y, w, h, radius, look.colors.accent, look.global, look.colors.light, alpha)
        }
    }

    @JvmStatic
    @JvmOverloads
    fun glint(x: Float, y: Float, w: Float, h: Float, r: Float, accent: Int, global: Int, light: Boolean, alpha: Float, widthScale: Float = 1f) {
        val px = Ui.px
        val cx = (x + w / 2f) * px
        val cy = (y + h / 2f + Ui.offsetY) * px
        if (!HudGlint.shine(cx, cy, w * px, h * px, accent, global, light, widthScale, SHINE)) {
            return
        }
        val color = ColorUtil.mulAlpha(SHINE.color, alpha)
        Ui.glint(x, y, w, h, r, color, SHINE.band / px, SHINE.halfWidth / px, SHINE.angle, SHINE.trail)
    }
}
