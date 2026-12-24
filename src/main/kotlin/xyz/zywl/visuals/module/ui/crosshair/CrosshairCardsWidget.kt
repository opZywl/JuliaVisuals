/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.ui.crosshair

import net.minecraft.client.Minecraft
import net.minecraft.client.gui.ScaledResolution
import xyz.zywl.visuals.gui.Density
import xyz.zywl.visuals.gui.Theme
import xyz.zywl.visuals.gui.Ui
import xyz.zywl.visuals.gui.search.SearchList
import xyz.zywl.visuals.gui.widget.Widget
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.sound.ModSounds
import xyz.zywl.visuals.sound.Sfx

internal class CrosshairCardsWidget(
    private val element: CrosshairElement,
    private val setting: CrosshairStyleSetting,
) : Widget(), SearchList {
    private val values = CrosshairStyle.values()
    private val cardHover = FloatArray(values.size)
    private val demo = CrosshairState()
    private var selX = -1.0f
    private var selY = -1.0f
    private var shown: IntArray? = null

    private fun columns(): Int = when (Density.get()) {
        Density.Mode.COMPACT -> when {
            w >= 420.0f -> 4
            w >= 240.0f -> 3
            else -> 2
        }
        Density.Mode.DENSE -> when {
            w >= 420.0f -> 4
            w >= 280.0f -> 3
            else -> 2
        }
        Density.Mode.COMFORTABLE -> if (w >= 330.0f) 3 else 2
    }

    private fun cardW(): Float {
        val cols = columns()
        return (w - GAP * (cols - 1)) / cols
    }

    private fun count(): Int = shown?.size ?: values.size

    private fun valueAt(slot: Int): Int = shown?.get(slot) ?: slot

    private fun slotOf(value: Int): Int {
        val list = shown ?: return value
        return list.indexOf(value)
    }

    override fun height(): Float {
        val rows = (count() + columns() - 1) / columns()
        return if (rows == 0) 0.0f else rows * cardH() + (rows - 1) * GAP + 4.0f
    }

    override val isVisible: Boolean
        get() = setting.isVisible

    override fun render(mx: Float, my: Float, dt: Float, accent: Int) {
        val cols = columns()
        val cw = cardW()
        val selectedSlot = slotOf(setting.index)
        if (selectedSlot >= 0) {
            val tx = x + (selectedSlot % cols) * (cw + GAP)
            val ty = (selectedSlot / cols) * (cardH() + GAP)
            selX = if (selX < 0.0f) tx else Easing.approach(selX, tx, 18.0f, dt)
            selY = if (selY < 0.0f) ty else Easing.approach(selY, ty, 18.0f, dt)
        }
        for (s in 0 until count()) {
            val i = valueAt(s)
            val cx = x + (s % cols) * (cw + GAP)
            val cy = y + (s / cols) * (cardH() + GAP)
            val over = mx >= cx && mx < cx + cw && my >= cy && my < cy + cardH()
            cardHover[i] = Easing.approach(cardHover[i], if (over) 1.0f else 0.0f, 16.0f, dt)
            Ui.surface(cx, cy, cw, cardH(), 7.0f, ColorUtil.lerp(Theme.SURFACE, Theme.SURFACE_HOVER, cardHover[i]))
        }
        if (selectedSlot >= 0) {
            val hy = y + selY
            Ui.glow(selX + cw / 2.0f, hy + cardH() / 2.0f, cw * 1.25f, ColorUtil.withAlpha(accent, 0.16f))
            Ui.roundRect(selX, hy, cw, cardH(), 7.0f, Theme.ACCENT_SOFT)
            Ui.accentOutline(selX, hy, cw, cardH(), 7.0f, 1.1f, accent)
        }
        val selected = setting.index
        val thumb = cardH() - 8.0f
        for (s in 0 until count()) {
            val i = valueAt(s)
            val cx = x + (s % cols) * (cw + GAP)
            val cy = y + (s / cols) * (cardH() + GAP)
            val isSelected = i == selected
            val tx = cx + THUMB_PAD
            val ty = cy + THUMB_PAD
            Ui.roundRect(tx, ty, thumb, thumb, 6.0f, -15395042)
            if (!Ui.clippedOut(tx, ty, thumb, thumb)) {
                drawThumb(values[i], tx + thumb / 2.0f, ty + thumb / 2.0f, thumb)
            }
            val textX = tx + thumb + 7.0f
            val maxW = cx + cw - textX - 6.0f
            val dense = Density.dense()
            val compact = Density.compact()
            val ns = if (dense) 7.6f else if (compact) 8.4f else 9.4f
            val nameY = if (dense) cy + (cardH() - ns) / 2.0f - 0.5f else if (compact) cy + 5.0f else cy + 7.0f
            Ui.textBold(
                Ui.ellipsize(values[i].displayName(), ns, maxW, true), textX, nameY, ns,
                if (isSelected) Theme.TEXT else ColorUtil.lerp(Theme.TEXT_DIM, Theme.TEXT, 0.35f + 0.65f * cardHover[i]),
            )
            if (dense) continue
            val ds = if (compact) 6.8f else 7.4f
            Ui.text(
                Ui.ellipsize(values[i].description(), ds, maxW, false), textX,
                if (compact) cy + 16.0f else cy + 22.0f, ds,
                if (isSelected) ColorUtil.lerp(Theme.TEXT_DIM, accent, 0.45f) else Theme.TEXT_MUTED,
            )
        }
    }

    private fun drawThumb(style: CrosshairStyle, cx: Float, cy: Float, size: Float) {
        val def = element.editor
        val px = Ui.px
        val room = size * px * 0.42f
        MenuPixels.begin(cx, cy)
        try {
            if (style == CrosshairStyle.VANILLA) {
                val sf = ScaledResolution(Minecraft.getMinecraft()).scaleFactor.toFloat()
                val s = Math.min(sf, room * 2.0f / 16.0f)
                CrosshairRenderer.drawVanilla(-s, -s, s, 1.0f)
            } else {
                demo.time = ColorSetting.clock().toFloat()
                val reach = Math.max(2.0f, CrosshairRenderer.extent(def, style) + (if (def.glow.get()) 5.0f else 1.5f))
                demo.scale = Math.min(3.0f, room / reach)
                CrosshairRenderer.draw(def, style, demo, element.reactions(), 0.0f, 0.0f, 1.0f, 1.0f)
            }
        } finally {
            MenuPixels.end()
        }
    }

    override fun mouseDown(mx: Float, my: Float, button: Int): Boolean {
        if (button != 0 || !contains(mx, my)) return false
        val cols = columns()
        val cw = cardW()
        for (s in 0 until count()) {
            val cx = x + (s % cols) * (cw + GAP)
            val cy = y + (s / cols) * (cardH() + GAP)
            if (!(mx >= cx && mx < cx + cw && my >= cy && my < cy + cardH())) continue
            setting.index = valueAt(s)
            ModSounds.gui(Sfx.SELECT)
            return true
        }
        return true
    }

    override fun tooltip(mx: Float, my: Float): String? {
        if (!contains(mx, my)) return null
        val cols = columns()
        val cw = cardW()
        for (s in 0 until count()) {
            val i = valueAt(s)
            val cx = x + (s % cols) * (cw + GAP)
            val cy = y + (s / cols) * (cardH() + GAP)
            if (!(mx >= cx && mx < cx + cw && my >= cy && my < cy + cardH())) continue
            val d = values[i].description()
            return if (Density.dense() || Ui.width(d, 7.4f) > cw - cardH() - 10.0f) d else null
        }
        return null
    }

    override fun searchItems(out: SearchList.Items) = Unit

    override fun searchFilter(keys: Set<Any>?) {
        if (keys == null) {
            shown = null
            return
        }
        var n = 0
        val idx = IntArray(values.size)
        for (i in values.indices) {
            if (values[i] in keys) idx[n++] = i
        }
        shown = idx.copyOf(n)
    }

    override fun reveal(key: Any?): Float {
        for (i in values.indices) {
            if (values[i] !== key) continue
            val slot = slotOf(i)
            return if (slot < 0) -1.0f else (slot / columns()) * (cardH() + GAP)
        }
        return -1.0f
    }

    override fun revealHeight(key: Any?): Float = cardH()

    override fun searchVersion(): Int = 0

    private companion object {
        const val GAP = 6.0f
        const val THUMB_PAD = 4.0f

        fun cardH(): Float = Density.textCardH(42.0f)
    }
}
