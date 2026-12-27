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
import xyz.zywl.visuals.render.VisualOrder

internal class IslandPreviewWidget(private val wm: WaterMarkModule) : Widget() {
    override fun height(): Float = 78.0f

    override fun render(mx: Float, my: Float, dt: Float, accent: Int) {
        val h = 72.0f
        val r = 10.0f
        Ui.gradientV(x, y, w, h * 0.62f + r, r, -8412195, -4402962)
        Ui.pushScissor(x, y + h * 0.62f, w, h * 0.38f)
        Ui.gradientV(x, y + h * 0.62f - r, w, h * 0.38f + r, r, -9659828, -11832524)
        Ui.popScissor()
        Ui.glow(x + w * 0.78f, y + h * 0.2f, 90.0f, 1090516696)
        if (!Theme.LIGHT) Ui.roundRect(x, y, w, h, r, 0x33000000)
        Ui.outline(x, y, w, h, r, 0.8f, Theme.OUTLINE)
        wm.island.renderPreview(x, y, w, h, mx, my)
        val where = "${wm.anchor.get().displayName()}  \u00b7  ${wm.scale.format()}"
        Ui.text(where, x + 9.0f, y + h - 13.0f, 7.4f, -855638017)
        if (!wm.isEnabled) {
            val off = "The WaterMark is off"
            val labelWidth = Ui.width(off, 7.6f)
            Ui.roundRect(x + w - labelWidth - 20.0f, y + 6.0f, labelWidth + 14.0f, 14.0f, 7.0f, ColorUtil.withAlpha(-16777216, 0.45f))
            Ui.textMiddle(off, x + w - labelWidth - 13.0f, y + 13.0f, 7.6f, -1, false)
        }
    }

    override fun mouseDown(mx: Float, my: Float, button: Int): Boolean =
        button == 0 && contains(mx, my) && wm.island.previewClick(mx, my)

    override fun tooltip(mx: Float, my: Float): String? {
        if (!contains(mx, my)) return null
        return wm.island.previewTooltip()?.let { VisualOrder.of(it).toString() } ?: "Live preview: hover and click it like the island with chat open"
    }
}
