/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.watermark

import xyz.zywl.visuals.module.watermark.IslandIcons.Icon
import xyz.zywl.visuals.module.watermark.IslandStyle.Paint
import xyz.zywl.visuals.render.VisualOrder
import xyz.zywl.visuals.setting.Displayable
import xyz.zywl.visuals.setting.ModeSetting
import xyz.zywl.visuals.setting.TextSetting

internal class TextItem(wm: WaterMarkModule) : IslandItem(wm, "text", "Custom Text", "Your own text.", null) {
    @JvmField val text = option(TextSetting("text.value", "Text", "What the island says (at most 32 characters).", "Julia", 32))
    @JvmField val color = option(ModeSetting("text.color", "Text Color", "The color of your text.", TextColor::class.java, TextColor.TEXT))
    @JvmField var lastColor = 0
    private var textW = 0.0f
    private var measuredPx = 0
    private var measured: String? = null

    init {
        icons(null, Icon.HEART, Icon.STAR, Icon.GLOW, Icon.CROWN, Icon.FLAME, Icon.SWORD, Icon.GEM, Icon.NOTE, Icon.BOLT)
            .tip(Icon.GLOW, "Sparkle")
    }

    override fun available(): Boolean = text.get().trim { it <= ' ' }.isNotEmpty()

    override fun panelValue(): String = if (available()) text.get().trim { it <= ' ' } else "Empty (write it in the menu)"

    override fun panelDescription(): String = "Your own text"

    override fun measure(d: IslandDraw, s: IslandStyle): Float {
        val px = d.pixels(s.font)
        val t = text.get()
        if (px != measuredPx || t != measured) {
            measuredPx = px
            measured = t
            textW = d.width(false, s.font, t)
        }
        return iconSpace(s) + textW
    }

    override fun draw(d: IslandDraw, s: IslandStyle, x: Float, cy: Float) {
        val cursor = drawIcon(d, s, x, cy)
        val t = text.get()
        val paint = color.get().paint
        lastColor = s.paint(paint, cursor + textW / 2.0f)
        if (s.uniform() || paint == Paint.TEXT) {
            d.textMiddle(false, s.font, t, cursor, cy, lastColor)
            return
        }
        val top = d.middleTop(false, s.font, cy)
        var px = cursor
        for (c in VisualOrder.of(t)) {
            val w = d.charWidth(false, s.font, c)
            d.glyph(false, s.font, c, px, top, s.paint(paint, px + w / 2.0f))
            px += w
        }
    }

    override fun hit(mx: Float, my: Float, x: Float, cy: Float, s: IslandStyle, hit: Hit): Boolean {
        hit.set(
            this, x - s.pad, cy - s.height / 2.0f, iconSpace(s) + textW + s.pad * 2.0f, s.height, 0,
            "Custom text (WaterMark > Modules)", false
        )
        return true
    }

    enum class TextColor(private val label: String, private val details: String, @JvmField val paint: Paint) : Displayable {
        TEXT("Text", "The theme's text color", Paint.TEXT),
        ACCENT("Accent", "The theme's accent color", Paint.ACCENT),
        GLOBAL("Global Color", "The Global Color (static, gradient or chroma)", Paint.GLOBAL);

        override fun displayName(): String = label

        override fun description(): String = details
    }
}
