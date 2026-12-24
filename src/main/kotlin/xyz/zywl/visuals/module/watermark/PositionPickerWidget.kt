/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.watermark

import xyz.zywl.visuals.gui.Theme
import xyz.zywl.visuals.gui.Ui
import xyz.zywl.visuals.gui.widget.Widget
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing

internal class PositionPickerWidget(private val wm: WaterMarkModule) : Widget() {
    private val anchors = WaterMarkModule.Anchor.values()
    private val dotHover = FloatArray(anchors.size)
    private val dotSelect = FloatArray(anchors.size)
    private var hoverDot = -1

    override fun height(): Float = 70.0f

    private fun screenX(): Float = x + w - SCREEN_W - 2.0f

    private fun screenY(): Float = y + 6.0f

    override fun render(mx: Float, my: Float, dt: Float, accent: Int) {
        val current = wm.anchor.get()
        Ui.textMiddle("Position", x, y + 18.0f, 10.0f, Theme.TEXT, false)
        Ui.textMiddleHeavy(current.displayName(), x, y + 33.0f, 9.0f, accent or -0x1000000)
        Ui.text("It grows away from its corner.", x, y + 44.0f, 8.0f, Theme.TEXT_MUTED)
        val sx = screenX()
        val sy = screenY()
        Ui.surface(sx, sy, SCREEN_W, SCREEN_H, 7.0f, Theme.SURFACE)
        Ui.outline(sx, sy, SCREEN_W, SCREEN_H, 7.0f, 0.9f, Theme.OUTLINE_HOVER)
        Ui.roundRect(sx + 52.0f - 18.0f, sy + SCREEN_H - 7.0f, 36.0f, 3.5f, 1.75f, ColorUtil.withAlpha(Theme.TEXT_MUTED, 0.5f))
        hoverDot = -1
        for (i in anchors.indices) {
            val a = anchors[i]
            val dx = sx + SCREEN_W * fx(a)
            val dy = sy + SCREEN_H * fy(a)
            val over = Math.abs(mx - dx) < 10.0f && Math.abs(my - dy) < 9.0f
            if (over) hoverDot = i
            dotHover[i] = Easing.approach(dotHover[i], if (over) 1.0f else 0.0f, 16.0f, dt)
            dotSelect[i] = Easing.approach(dotSelect[i], if (a == current) 1.0f else 0.0f, 14.0f, dt)
            val pillW = 20.0f + 6.0f * dotSelect[i]
            val pillH = 6.0f + 1.5f * dotSelect[i]
            if (dotSelect[i] > 0.02f) {
                Ui.glow(dx, dy, 34.0f, ColorUtil.withAlpha(accent, 0.45f * dotSelect[i]))
            }
            val px = when {
                a.isLeft() -> dx - 7.0f
                a.isRight() -> dx + 7.0f - pillW
                else -> dx - pillW / 2.0f
            }
            val col = ColorUtil.lerp(ColorUtil.lerp(Theme.TEXT_MUTED, Theme.TEXT_DIM, dotHover[i]), accent, dotSelect[i])
            Ui.roundRect(px, dy - pillH / 2.0f, pillW, pillH, pillH / 2.0f, col)
        }
    }

    override fun mouseDown(mx: Float, my: Float, button: Int): Boolean {
        if (button != 0 || !contains(mx, my)) return false
        val sx = screenX()
        val sy = screenY()
        var best = -1
        var bestD = Float.MAX_VALUE
        for (i in anchors.indices) {
            val dx = sx + SCREEN_W * fx(anchors[i]) - mx
            val dy = sy + SCREEN_H * fy(anchors[i]) - my
            val d = dx * dx + dy * dy
            if (d < bestD) {
                bestD = d
                best = i
            }
        }
        if (best >= 0 && mx >= sx - 6.0f && mx <= sx + SCREEN_W + 6.0f && my >= sy - 6.0f && my <= sy + SCREEN_H + 6.0f) {
            wm.anchor.set(anchors[best])
            return true
        }
        return false
    }

    override fun tooltip(mx: Float, my: Float): String? {
        if (hoverDot >= 0) return anchors[hoverDot].displayName()
        return if (contains(mx, my)) "Where the island sits: click a place on the little screen" else null
    }

    private companion object {
        const val SCREEN_W = 104.0f
        const val SCREEN_H = 58.0f

        fun fx(a: WaterMarkModule.Anchor): Float = if (a.isLeft()) 0.17f else if (a.isRight()) 0.83f else 0.5f

        fun fy(a: WaterMarkModule.Anchor): Float = if (a.isBottom()) 0.8f else 0.2f
    }
}
