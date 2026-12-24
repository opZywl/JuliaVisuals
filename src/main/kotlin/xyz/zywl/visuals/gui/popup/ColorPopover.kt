/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.gui.popup

import kotlin.math.max
import xyz.zywl.visuals.gui.MenuPrefs
import xyz.zywl.visuals.gui.Theme
import xyz.zywl.visuals.gui.Ui
import xyz.zywl.visuals.gui.widget.ColorWidget
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.sound.ModSounds
import xyz.zywl.visuals.sound.Sfx

class ColorPopover(private val setting: ColorSetting, slot: Int) : Popover() {
    private val picker = ColorWidget(setting).alwaysExpanded().inPopover()
    private val startA: Int
    private val startB: Int
    private var hoverTip: String? = null

    init {
        picker.appear = 1.0f
        picker.editSlot(slot)
        startA = setting.colorA
        startB = setting.colorB
    }

    private fun perRow(): Int = max(1, ((preferredW() - PAD * 2.0f + GAP) / STEP).toInt())

    private fun stripH(count: Int): Float {
        val rows = max(1, (count + perRow() - 1) / perRow())
        return LABEL_H + rows.toFloat() * STEP
    }

    override fun preferredW(): Float = 236.0f

    override fun preferredH(): Float {
        picker.w = preferredW() - PAD * 2.0f
        return PAD + stripH(MenuPrefs.favorites().size) + 4.0f + stripH(MenuPrefs.recents().size) + 6.0f + picker.height() + PAD
    }

    override fun renderContent(mx: Float, my: Float, dt: Float, accent: Int) {
        hoverTip = null
        var cursorY = strip("FAVORITES", MenuPrefs.favorites(), "★ a color in its row to keep it here", y + PAD, mx, my, true)
        cursorY += 4.0f
        cursorY = strip("RECENT", MenuPrefs.recents(), "Colors you pick show up here", cursorY, mx, my, false)
        cursorY += 2.0f
        Ui.rect(x + PAD, cursorY, w - PAD * 2.0f, 0.6f, Theme.DIVIDER)
        cursorY += 4.0f
        picker.x = x + PAD
        picker.y = cursorY
        picker.w = w - PAD * 2.0f
        picker.render(mx, my, dt, accent)
    }

    private fun strip(label: String, colors: List<Int>, empty: String, top: Float, mx: Float, my: Float, favorites: Boolean): Float {
        Ui.textMiddle(label, x + PAD, top + 5.0f, 6.6f, Theme.TEXT_MUTED, true)
        val swatchTop = top + LABEL_H
        if (colors.isEmpty()) {
            Ui.textMiddle(empty, x + PAD, swatchTop + 6.5f, 7.4f, Theme.TEXT_MUTED, false)
            return swatchTop + SWATCH + GAP
        }
        val columns = perRow()
        for (index in colors.indices) {
            val swatchX = x + PAD + (index % columns).toFloat() * STEP
            val swatchY = swatchTop + (index / columns).toFloat() * STEP
            val color = colors[index]
            if (color ushr 24 < 255) {
                Ui.checker(swatchX, swatchY, SWATCH, SWATCH, RADIUS, 3.0f)
            }
            Ui.roundRect(swatchX, swatchY, SWATCH, SWATCH, RADIUS, color)
            val over = mx >= swatchX && mx < swatchX + SWATCH && my >= swatchY && my < swatchY + SWATCH
            Ui.outline(swatchX, swatchY, SWATCH, SWATCH, RADIUS, if (over) 1.2f else 0.8f, if (over) ColorUtil.withAlpha(-1, 0.9f) else Theme.OUTLINE_HOVER)
            if (over) {
                hoverTip = ColorUtil.toHex(color) + (if (favorites) "  (click: use it, right-click: remove)" else "  (click: use it)")
            }
        }
        val rows = (colors.size + columns - 1) / columns
        return swatchTop + rows.toFloat() * STEP
    }

    private fun swatchAt(colors: List<Int>, top: Float, mx: Float, my: Float): Int {
        val swatchTop = top + LABEL_H
        val columns = perRow()
        for (index in colors.indices) {
            val swatchX = x + PAD + (index % columns).toFloat() * STEP
            val swatchY = swatchTop + (index / columns).toFloat() * STEP
            if (mx >= swatchX && mx < swatchX + SWATCH && my >= swatchY && my < swatchY + SWATCH) {
                return index
            }
        }
        return -1
    }

    override fun mouseDown(mx: Float, my: Float, button: Int): Boolean {
        val favoritesTop = y + PAD
        val favorites = MenuPrefs.favorites()
        val favorite = swatchAt(favorites, favoritesTop, mx, my)
        if (favorite >= 0) {
            if (button == 1) {
                MenuPrefs.toggleFavorite(favorites[favorite])
            } else {
                picker.applyColor(favorites[favorite])
            }
            ModSounds.gui(Sfx.CLICK)
            return true
        }
        val recents = MenuPrefs.recents()
        val recent = swatchAt(recents, favoritesTop + (stripH(favorites.size) + 4.0f), mx, my)
        if (recent >= 0) {
            picker.applyColor(recents[recent])
            ModSounds.gui(Sfx.CLICK)
            return true
        }
        if (picker.contains(mx, my)) {
            picker.mouseDown(mx, my, button)
        }
        return true
    }

    override fun mouseDrag(mx: Float, my: Float) {
        picker.mouseDrag(mx, my)
    }

    override fun mouseUp(mx: Float, my: Float) {
        picker.mouseUp(mx, my)
    }

    override val isDragging: Boolean
        get() = picker.isDragging

    override fun wheel(mx: Float, my: Float, wheel: Int): Boolean {
        picker.mouseWheel(mx, my, wheel)
        return contains(mx, my)
    }

    override fun wantsKeys(): Boolean = picker.isFocused

    override fun keyTyped(c: Char, key: Int): Boolean = picker.keyTyped(c, key)

    override fun tooltip(mx: Float, my: Float): String? = hoverTip ?: picker.tooltip(mx, my)

    override fun closed() {
        picker.unfocus()
        if (setting.colorA != startA) {
            MenuPrefs.used(setting.colorA)
        }
        if (setting.colorB != startB && setting.mode == ColorSetting.Mode.GRADIENT) {
            MenuPrefs.used(setting.colorB)
        }
    }

    private companion object {
        private const val PAD = 8.0f
        private const val SWATCH = 13.0f
        private const val GAP = 3.0f
        private const val STEP = SWATCH + GAP
        private const val RADIUS = 3.5f
        private const val LABEL_H = 12.0f
    }
}
