/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.gui

import java.util.function.IntUnaryOperator
import xyz.zywl.visuals.render.ColorUtil

/** Draws the section heading and live or static theme previews on the settings page. */
internal object MenuThemeCards {
    @JvmStatic
    fun sectionHeader(title: String, x: Float, y: Float, w: Float, accent: Int) {
        val ty = y + 11f
        Ui.glow(x + 3f, ty + 0.5f, 14f, ColorUtil.withAlpha(accent, 0.35f))
        Ui.circle(x + 3f, ty + 0.5f, 2.2f, accent or 0xff000000.toInt())
        Ui.textMiddle(title, x + 11f, ty, 8.2f, Theme.TEXT_DIM, true)
        val tw = Ui.widthBold(title, 8.2f)
        Ui.rect(x + 17f + tw, ty, Math.max(0f, w - 17f - tw), 0.6f, Theme.DIVIDER)
    }

    @JvmStatic
    fun draw(style: Theme.Style, x: Float, y: Float, w: Float, h: Float, selected: Boolean,
             hover: Float, accent: Int, worldPresent: Boolean, palettes: Array<Theme.Palette?>,
             index: Int, paneTint: IntUnaryOperator) {
        Ui.surface(x, y, w, h, 10f, ColorUtil.lerp(Theme.SURFACE, Theme.SURFACE_HOVER, hover))
        if (selected) {
            Ui.roundRect(x, y, w, h, 10f, Theme.ACCENT_FAINT)
            Ui.accentOutline(x, y, w, h, 10f, 1.2f, accent)
        } else if (!Theme.GLASS) {
            Ui.outline(x, y, w, h, 10f, 0.8f, ColorUtil.lerp(Theme.OUTLINE, Theme.OUTLINE_HOVER, hover))
        }
        val palette = palettes[index] ?: Theme.Palette().also { palettes[index] = it }
        val p = Theme.fill(style, accent, palette)
        val mx = x + 8f
        val my = y + 8f
        val mw = w - 16f
        val mh = h - 44f
        val live = worldPresent && GlassRenderer.drawWindow(mx, my, mw, mh, 6f, Ui.alpha())
        if (!live) {
            val horizon = mh * 0.62f
            Ui.pushScissor(mx, my, mw, horizon)
            Ui.gradientV(mx, my, mw, horizon + 12f, 6f, -8410891, -4402182)
            Ui.popScissor()
            Ui.pushScissor(mx, my + horizon, mw, mh - horizon)
            Ui.gradientV(mx, my + horizon - 12f, mw, mh - horizon + 12f, 6f, -10316993, -11832271)
            Ui.popScissor()
        }
        Ui.roundRect(mx, my, mw, mh, 6f, p.backdropBottom)
        val px = mx + 10f
        val py = my + 7f
        val pw = mw - 20f
        val ph = mh - 14f
        val glassMini = p.glass && live &&
            GlassRenderer.drawGlass(px, py, pw, ph, 7f, p.glassTint, p.glassRim, 7f, 3.5f, Ui.alpha())
        val pr = if (glassMini) 7f else 5f
        if (glassMini) {
            GlassRenderer.drawGlass(px + 2f, py + 2f, pw * 0.28f - 2f, ph - 4f, 5f,
                paneTint.applyAsInt(p.glassTint), ColorUtil.withAlpha(p.glassRim, 0.75f), 4f, 2f, Ui.alpha())
        } else {
            Ui.roundRect(px, py, pw, ph, pr, p.panel)
            if (p.glass) {
                Ui.gradientV(px, py, pw, ph * 0.55f, pr, p.panelSheen, p.panelSheen and 0xffffff)
            }
            Ui.pushScissor(px, py, pw * 0.28f, ph)
            Ui.roundRect(px, py, pw * 0.28f + 6f, ph, pr, p.sidebar)
            Ui.popScissor()
        }
        Ui.roundRect(px + 5f, py + 7f, pw * 0.28f - 10f, 5f, 2.5f, accent or 0xff000000.toInt())
        Ui.roundRect(px + 5f, py + 16f, pw * 0.28f - 14f, 3.5f, 1.75f, ColorUtil.withAlpha(p.textMuted, 0.7f))
        Ui.roundRect(px + 5f, py + 23f, pw * 0.28f - 18f, 3.5f, 1.75f, ColorUtil.withAlpha(p.textMuted, 0.7f))
        val cx = px + pw * 0.28f + 7f
        val cw = pw - pw * 0.28f - 14f
        Ui.roundRect(cx, py + 7f, cw * 0.55f, 5f, 2.5f, p.text)
        Ui.roundRect(cx, py + 16f, cw * 0.8f, 3.5f, 1.75f, ColorUtil.withAlpha(p.textDim, 0.8f))
        Ui.roundRect(cx, py + ph - 14f, cw, 3f, 1.5f, p.track)
        Ui.roundRect(cx, py + ph - 14f, cw * 0.6f, 3f, 1.5f, accent)
        Ui.circle(cx + cw * 0.6f, py + ph - 12.5f, 3f, p.knob)
        if (!glassMini) {
            Ui.outline(px, py, pw, ph, pr, 0.8f, p.panelBorder)
        }
        Ui.textBold(style.displayName(), x + 10f, y + h - 32f, 10f, Theme.TEXT)
        Ui.text(Ui.ellipsize(style.description(), 8f, w - 36f, false), x + 10f, y + h - 18f, 8f, Theme.TEXT_DIM)
        if (selected) {
            val dx = x + w - 16f
            val dy = y + h - 24f
            Ui.glow(dx, dy, 18f, ColorUtil.withAlpha(accent, 0.5f))
            Ui.circle(dx, dy, 4f, accent)
            Ui.circle(dx, dy, 1.6f, Theme.KNOB)
        }
    }
}
