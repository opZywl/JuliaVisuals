/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.gui.widget

import xyz.zywl.visuals.core.ClientClock
import xyz.zywl.visuals.gui.Density
import xyz.zywl.visuals.gui.MenuMemory
import xyz.zywl.visuals.gui.Theme
import xyz.zywl.visuals.gui.Ui
import xyz.zywl.visuals.gui.search.SearchList
import xyz.zywl.visuals.module.Module
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.setting.Displayable
import xyz.zywl.visuals.setting.ModeSetting
import xyz.zywl.visuals.sound.ModSounds
import xyz.zywl.visuals.sound.Sfx

class CardsWidget(private val module: Module, private val setting: ModeSetting<*>) : Widget(), SearchList {
    private val values: Array<out Enum<*>> = setting.values
    private val cardHover = FloatArray(values.size)
    private var selX = -1.0f
    private var selY = -1.0f
    private var shown: IntArray? = null

    private fun seenKey(value: Enum<*>): String = "card.${module.id}.${value.name}"

    private fun isNew(value: Enum<*>): Boolean = value is Displayable && value.isNew() && !MenuMemory.seen(seenKey(value))

    private fun artH(): Float = if (Density.dense()) 0.0f else Math.max(0.0f, module.optionArtHeight(setting))

    private fun cardH(): Float {
        val art = artH()
        return textH() + (if (art > 0.0f) art + 4.0f else 0.0f)
    }

    private fun columns(): Int = when (Density.get()) {
        Density.Mode.COMPACT -> if (w >= 420.0f) 4 else if (w >= 240.0f) 3 else 2
        Density.Mode.DENSE -> if (w >= 420.0f) 4 else if (w >= 280.0f) 3 else 2
        else -> if (w >= 330.0f) 3 else 2
    }

    private fun cardW(): Float {
        val cols = columns()
        return (w - gap() * (cols - 1).toFloat()) / cols.toFloat()
    }

    private fun count(): Int = shown?.size ?: values.size

    private fun valueAt(slot: Int): Int {
        val order = shown
        return if (order == null) slot else order[slot]
    }

    private fun slotOf(value: Int): Int {
        val order = shown ?: return value
        return order.indexOf(value)
    }

    override fun height(): Float {
        val cols = columns()
        val rows = (count() + cols - 1) / cols
        return if (rows == 0) 0.0f else rows.toFloat() * cardH() + (rows - 1).toFloat() * gap() + 4.0f
    }

    override val isVisible: Boolean
        get() = setting.isVisible

    override fun render(mx: Float, my: Float, dt: Float, accent: Int) {
        val cols = columns()
        val cardWidth = cardW()
        val cardHeight = cardH()
        val spacing = gap()
        val selectedSlot = slotOf(setting.index)
        if (selectedSlot >= 0) {
            val targetX = x + (selectedSlot % cols).toFloat() * (cardWidth + spacing)
            val targetY = (selectedSlot / cols).toFloat() * (cardHeight + spacing)
            selX = if (selX < 0.0f) targetX else Easing.approach(selX, targetX, 18.0f, dt)
            selY = if (selY < 0.0f) targetY else Easing.approach(selY, targetY, 18.0f, dt)
        }
        val time = ClientClock.seconds()
        val radius = if (Density.dense()) 5.0f else 7.0f
        var hovered: Enum<*>? = null
        for (slot in 0 until count()) {
            val index = valueAt(slot)
            val cx = x + (slot % cols).toFloat() * (cardWidth + spacing)
            val cy = y + (slot / cols).toFloat() * (cardHeight + spacing)
            val over = mx >= cx && mx < cx + cardWidth && my >= cy && my < cy + cardHeight
            if (over) {
                hovered = values[index]
            }
            cardHover[index] = Easing.approach(cardHover[index], if (over) 1.0f else 0.0f, 16.0f, dt)
            Ui.surface(cx, cy, cardWidth, cardHeight, radius, ColorUtil.lerp(Theme.SURFACE, Theme.SURFACE_HOVER, cardHover[index]))
        }
        module.onOptionHover(setting, hovered)
        if (selectedSlot >= 0) {
            val highlightY = y + selY
            Ui.glow(selX + cardWidth / 2.0f, highlightY + cardHeight / 2.0f, cardWidth * 1.25f, ColorUtil.withAlpha(accent, 0.16f))
            Ui.roundRect(selX, highlightY, cardWidth, cardHeight, radius, Theme.ACCENT_SOFT)
            Ui.accentOutline(selX, highlightY, cardWidth, cardHeight, radius, 1.2f, accent)
        }
        val selected = setting.index
        if (isNew(values[selected])) {
            MenuMemory.markSeen(seenKey(values[selected]))
        }
        val dense = Density.dense()
        val compact = Density.compact()
        val nameSize = if (dense) 7.8f else if (compact) 8.6f else 9.8f
        val descSize = if (compact) 7.0f else 8.0f
        for (slot in 0 until count()) {
            val index = valueAt(slot)
            val value = values[index]
            val cx = x + (slot % cols).toFloat() * (cardWidth + spacing)
            val cy = y + (slot / cols).toFloat() * (cardHeight + spacing)
            val isSelected = index == selected
            val dot = module.getOptionColor(setting, value, time)
            val tag = if (value is Displayable) value.tag() else null
            val textX = cx + (if (dense) 7.0f else if (compact) 8.0f else 10.0f)
            val nameY = if (dense) cy + (cardHeight - nameSize) / 2.0f - 0.5f else if (compact) cy + 4.5f else cy + 6.5f
            val midY = nameY + nameSize / 2.0f + 0.5f
            var right = cx + cardWidth - (if (dense) 5.0f else 7.0f)
            if (isNew(value)) {
                val textSize = if (dense || compact) 5.4f else 6.0f
                val pillW = Ui.widthBold(NEW, textSize) + 8.0f
                val pillH = if (dense || compact) 9.5f else 11.0f
                right -= pillW
                Ui.roundRect(right, midY - pillH / 2.0f, pillW, pillH, pillH / 2.0f, ColorUtil.withAlpha(accent, 0.92f))
                Ui.textMiddle(NEW, right + 4.0f, midY, textSize, WHITE, true)
                right -= 4.0f
            }
            if (tag != null && !dense) {
                val textSize = if (compact) 5.4f else 6.0f
                val pillW = Ui.widthBold(tag, textSize) + 8.0f
                val pillH = if (compact) 9.5f else 11.0f
                right -= pillW
                Ui.roundRect(right, midY - pillH / 2.0f, pillW, pillH, pillH / 2.0f, if (isSelected) Theme.ACCENT_SOFT else Theme.PILL)
                Ui.textMiddle(tag, right + 4.0f, midY, textSize, if (isSelected) accent else Theme.TEXT_MUTED, true)
                right -= 5.0f
            }
            if (dot != 0) {
                val dotX = right - 4.0f
                Ui.glow(dotX, midY, if (dense) 12.0f else 16.0f, ColorUtil.withAlpha(dot, if (isSelected) 0.6f else 0.3f))
                Ui.circle(dotX, midY, if (dense) 2.4f else 3.0f, dot or OPAQUE)
                right -= 10.0f
            }
            val maxW = right - textX - 2.0f
            val nameColor = if (isSelected) Theme.TEXT else ColorUtil.lerp(Theme.TEXT_DIM, Theme.TEXT, 0.35f + 0.65f * cardHover[index])
            Ui.textBold(Ui.ellipsize(ModeSetting.displayName(value), nameSize, maxW, true), textX, nameY, nameSize, nameColor)
            if (!dense) {
                val descY = if (compact) cy + 15.0f else cy + 21.0f
                val descColor = if (isSelected) ColorUtil.lerp(Theme.TEXT_DIM, accent, 0.45f) else Theme.TEXT_MUTED
                Ui.text(Ui.ellipsize(ModeSetting.description(value), descSize, cardWidth - (textX - cx) * 2.0f, false), textX, descY, descSize, descColor)
            }
            val art = artH()
            if (art > 0.0f) {
                val pad = textX - cx
                module.drawOptionArt(setting, value, textX, cy + textH() - 2.0f, cardWidth - pad * 2.0f, art, time, isSelected, accent)
            }
        }
    }

    override fun mouseDown(mx: Float, my: Float, button: Int): Boolean {
        if (button != 0 || !contains(mx, my)) {
            return false
        }
        val slot = slotAt(mx, my)
        if (slot >= 0) {
            setting.index = valueAt(slot)
            ModSounds.gui(Sfx.SELECT)
        }
        return true
    }

    private fun slotAt(mx: Float, my: Float): Int {
        val cols = columns()
        val cardWidth = cardW()
        val cardHeight = cardH()
        val spacing = gap()
        for (slot in 0 until count()) {
            val cx = x + (slot % cols).toFloat() * (cardWidth + spacing)
            val cy = y + (slot / cols).toFloat() * (cardHeight + spacing)
            if (mx >= cx && mx < cx + cardWidth && my >= cy && my < cy + cardHeight) {
                return slot
            }
        }
        return -1
    }

    override fun tooltip(mx: Float, my: Float): String? {
        if (!contains(mx, my)) {
            return null
        }
        val slot = slotAt(mx, my)
        if (slot < 0) {
            return null
        }
        val value = values[valueAt(slot)]
        val tag = if (value is Displayable) value.tag() else null
        val description = ModeSetting.description(value)
        if (Density.dense()) {
            return if (description.isEmpty()) null else description + (if (tag != null) "  ($tag)" else "")
        }
        return when (tag) {
            "FADE" -> "Fade: shows at full strength, then fades quickly (Duration slider)"
            "ANIM" -> "Animation: always plays its whole animation (Speed slider)"
            else -> if (Ui.width(description, if (Density.compact()) 7.0f else 8.0f) > cardW() - 16.0f) description else null
        }
    }

    override fun searchItems(out: SearchList.Items) {
    }

    override fun searchFilter(keys: Set<Any>?) {
        if (keys == null) {
            shown = null
            return
        }
        shown = values.indices.filter { keys.contains(values[it]) }.toIntArray()
    }

    override fun reveal(key: Any?): Float {
        val index = values.indexOfFirst { it === key }
        if (index < 0) {
            return -1.0f
        }
        val slot = slotOf(index)
        return if (slot < 0) -1.0f else (slot / columns()).toFloat() * (cardH() + gap())
    }

    override fun revealHeight(key: Any?): Float = cardH()

    override fun searchVersion(): Int = 0

    private companion object {
        private const val GAP = 6.0f
        private const val NEW = "NEW"
        private const val WHITE = -1
        private const val OPAQUE = 0xFF000000.toInt()

        private fun textH(): Float = Density.textCardH(38.0f)

        private fun gap(): Float = if (Density.dense()) 3.0f else if (Density.compact()) 5.0f else GAP
    }
}
