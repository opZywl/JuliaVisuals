/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.gui.widget

import java.util.Locale
import net.minecraft.client.gui.GuiScreen
import org.lwjgl.input.Keyboard
import xyz.zywl.visuals.gui.Density
import xyz.zywl.visuals.gui.MenuIcons
import xyz.zywl.visuals.gui.MenuPrefs
import xyz.zywl.visuals.gui.Theme
import xyz.zywl.visuals.gui.Ui
import xyz.zywl.visuals.gui.popup.ColorPopover
import xyz.zywl.visuals.gui.popup.Popovers
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.ModeSetting
import xyz.zywl.visuals.setting.SettingDefaults
import xyz.zywl.visuals.sound.ModSounds
import xyz.zywl.visuals.sound.Sfx

class ColorWidget(val setting: ColorSetting) : Widget() {
    private val modes: Array<ColorSetting.Mode> =
        ColorSetting.Mode.values().filter { it != ColorSetting.Mode.GLOBAL || setting.allowsGlobal() }.toTypedArray()
    private val modeLabels: Array<String> = Array(modes.size) { ModeSetting.displayName(modes[it]) }
    private val modeControl = Segmented()
    private var expanded = false
    private var alwaysExpanded = false
    private var expand = 0.0f
    private var editing = 0
    private var hue = 0.0f
    private var sat = 0.0f
    private var value = 0.0f
    private var alpha = 1.0f
    private var synced = 0
    private var hasSync = false
    private var drag = DRAG_NONE
    private var dragSlider = 0
    private var hexFocused = false
    private var hexText = ""
    private var caret = 0.0f
    private var linkHover = 0.0f
    private var inPopover = false
    private var rowModeX = 0.0f
    private var rowSwatchX = 0.0f
    private var rowSwatchW = 0.0f
    private var rowSwatchBX = 0.0f
    private var rowHexX = 0.0f
    private var rowHexW = 0.0f
    private var rowStarX = 0.0f
    private var rowResetX = 0.0f
    private var rowCh = 0.0f

    fun setExpanded(expanded: Boolean) {
        if (compactRow()) {
            if (expanded) {
                openPopover(0)
            }
            return
        }
        this.expanded = expanded
    }

    fun alwaysExpanded(): ColorWidget {
        alwaysExpanded = true
        expanded = true
        expand = 1.0f
        return this
    }

    fun inPopover(): ColorWidget {
        inPopover = true
        return this
    }

    fun editSlot(slot: Int) {
        editing = if (slot == 1 && gradient()) 1 else 0
        hasSync = false
    }

    fun applyColor(color: Int) {
        if (editing == 1 && gradient()) {
            setting.colorB = color
        } else {
            setting.colorA = color
        }
        hasSync = false
    }

    private fun compactRow(): Boolean = Density.compact() && !alwaysExpanded && !inPopover

    private fun mode(): ColorSetting.Mode = setting.mode

    private fun gradient(): Boolean = mode() == ColorSetting.Mode.GRADIENT

    private fun chroma(): Boolean = mode() == ColorSetting.Mode.CHROMA

    private fun onGlobal(): Boolean = mode() == ColorSetting.Mode.GLOBAL

    private fun expandedHeight(): Float {
        var h = 34.0f
        if (onGlobal()) {
            return h + 34.0f + 6.0f
        }
        if (gradient()) {
            h += 28.0f
        }
        h += 126.0f
        if (gradient()) {
            h += SLIDER_H
        } else if (chroma()) {
            h += SLIDER_H * 2.0f
        }
        return h + 4.0f
    }

    override fun height(): Float = if (compactRow()) Density.row() else ROW + expand * expandedHeight()

    override val isVisible: Boolean
        get() = setting.isVisible

    private fun modeY(): Float = y + ROW + 6.0f

    private fun chipsY(): Float = modeY() + 28.0f

    private fun pickerY(): Float = if (gradient()) chipsY() + 28.0f else modeY() + 28.0f

    private fun svW(): Float = w - 38.0f

    private fun hueX(): Float = x + svW() + GAP

    private fun alphaX(): Float = hueX() + STRIP_W + GAP

    private fun bottomY(): Float = pickerY() + PICKER_H + GAP

    private fun slidersY(): Float = bottomY() + 18.0f + GAP

    private fun sync() {
        val color = if (editing == 0) setting.colorA else setting.colorB
        if (hasSync && color == synced) {
            return
        }
        val hsv = ColorUtil.toHsv(color, FloatArray(3))
        if (hsv[1] > 0.001f && hsv[2] > 0.001f) {
            hue = hsv[0]
        }
        sat = hsv[1]
        value = hsv[2]
        alpha = ColorUtil.alpha(color).toFloat() / 255.0f
        synced = color
        hasSync = true
    }

    private fun apply() {
        val color = current()
        synced = color
        if (editing == 0) {
            setting.colorA = color
        } else {
            setting.colorB = color
        }
    }

    private fun current(): Int = ColorUtil.withAlpha(ColorUtil.hsv(hue, sat, value), alpha)

    private fun modeIndex(): Int {
        val index = modes.indexOf(mode())
        return if (index < 0) 0 else index
    }

    private fun layoutRow() {
        val ch = Density.control()
        rowCh = ch
        var right = x + w
        rowResetX = right - ICON_W
        right = rowResetX - 3.0f
        val staticColor = mode() == ColorSetting.Mode.STATIC
        rowStarX = if (staticColor) right - ICON_W else -1.0f
        if (staticColor) {
            right = rowStarX - 3.0f
        }
        val small = Density.small()
        rowHexW = if (staticColor || gradient() || chroma()) Ui.width("#FFFFFF", small) + 2.0f else 0.0f
        if (gradient() || chroma()) {
            rowHexW = Ui.width("9.99×", small) + 2.0f
        } else if (onGlobal()) {
            rowHexW = Ui.width("Global", small) + 2.0f
        }
        rowHexX = right - rowHexW
        right = rowHexX - 5.0f
        if (gradient()) {
            rowSwatchW = ch * 1.15f
            rowSwatchBX = right - rowSwatchW
            rowSwatchX = rowSwatchBX - 9.0f - rowSwatchW
        } else {
            rowSwatchW = Math.max(18.0f, ch * 1.7f)
            rowSwatchX = right - rowSwatchW
            rowSwatchBX = -1.0f
        }
        right = rowSwatchX - 5.0f
        rowModeX = right - modes.size.toFloat() * MODE_W
    }

    private fun renderRow(mx: Float, my: Float, dt: Float, accent: Int) {
        layoutRow()
        val rh = Density.row()
        val cy = y + rh / 2.0f
        val ch = rowCh
        val overRow = mx >= x && mx < x + w && my >= y && my < y + rh
        animateHover(overRow, dt)
        if (hover > 0.01f) {
            Ui.roundRect(x - 4.0f, y, w + 8.0f, rh, 5.0f, ColorUtil.mulAlpha(Theme.SURFACE_HOVER, hover * 0.8f))
        }
        val textSize = Density.text()
        Ui.textMiddle(Ui.ellipsize(setting.label, textSize, rowModeX - x - 6.0f, false), x, cy, textSize, Theme.TEXT, false)
        val currentMode = modeIndex()
        for (i in modes.indices) {
            val bx = rowModeX + i.toFloat() * MODE_W
            val selected = i == currentMode
            val over = mx >= bx && mx < bx + MODE_W && my >= cy - ch / 2.0f && my < cy + ch / 2.0f
            if (selected) {
                Ui.roundRect(bx + 0.5f, cy - ch / 2.0f, 10.0f, ch, 3.5f, Theme.ACCENT_SOFT)
            } else if (over) {
                Ui.roundRect(bx + 0.5f, cy - ch / 2.0f, 10.0f, ch, 3.5f, Theme.SURFACE_HOVER)
            }
            val glyphColor = if (selected) Theme.TEXT else ColorUtil.lerp(Theme.TEXT_MUTED, Theme.TEXT, if (over) 0.7f else 0.0f)
            modeGlyph(modes[i], bx + 5.5f, cy, glyphColor)
        }
        val swatchY = cy - ch / 2.0f
        if (gradient()) {
            smallSwatch(setting.colorA, rowSwatchX, swatchY, rowSwatchW, ch)
            for (k in 0..4) {
                val f = k.toFloat() / 4.0f
                Ui.circle(rowSwatchX + rowSwatchW + 2.0f + f * 5.0f, cy, 0.55f, Theme.TEXT_MUTED)
            }
            Ui.circle(rowSwatchX + rowSwatchW + 6.0f, cy - 1.2f, 0.55f, Theme.TEXT_MUTED)
            Ui.circle(rowSwatchX + rowSwatchW + 6.0f, cy + 1.2f, 0.55f, Theme.TEXT_MUTED)
            smallSwatch(setting.colorB, rowSwatchBX, swatchY, rowSwatchW, ch)
        } else {
            drawSwatch(setting, rowSwatchX, swatchY, rowSwatchW, ch)
        }
        val side = when {
            gradient() -> if (setting.scrollSpeed <= 0.0) "still" else String.format(Locale.ROOT, "%.2f×", setting.scrollSpeed)
            chroma() -> String.format(Locale.ROOT, "%.2f×", setting.chromaSpeed)
            onGlobal() -> "Global"
            else -> ColorUtil.toHex(setting.colorA)
        }
        val small = Density.small()
        Ui.textMiddle(Ui.ellipsize(side, small, rowHexW + 4.0f, false), rowHexX, cy, small, Theme.TEXT_DIM, false)
        if (rowStarX >= 0.0f) {
            val favorite = MenuPrefs.isFavorite(setting.colorA)
            val over = mx >= rowStarX && mx < rowStarX + ICON_W && my >= y && my < y + rh
            star(rowStarX + 5.5f, cy, 3.6f, if (favorite) accent else ColorUtil.lerp(Theme.TEXT_MUTED, Theme.TEXT, if (over) 0.8f else 0.0f), favorite)
        }
        val changed = !SettingDefaults.isDefault(setting)
        val overReset = mx >= rowResetX && mx < rowResetX + ICON_W && my >= y && my < y + rh
        val resetColor = if (changed) ColorUtil.lerp(Theme.TEXT_DIM, accent, if (overReset) 1.0f else 0.0f) else ColorUtil.withAlpha(Theme.TEXT_MUTED, 0.5f)
        resetGlyph(rowResetX + 5.5f, cy, 3.4f, resetColor)
    }

    private fun openPopover(slot: Int) {
        Popovers.open(ColorPopover(setting, slot), x, y, w, Density.row())
    }

    private fun rowMouseDown(mx: Float, my: Float, button: Int): Boolean {
        val rh = Density.row()
        if (!(mx >= x && mx < x + w && my >= y && my < y + rh)) {
            return false
        }
        if (button != 0) {
            return true
        }
        val ch = rowCh
        val cy = y + rh / 2.0f
        for (i in modes.indices) {
            val bx = rowModeX + i.toFloat() * MODE_W
            if (mx >= bx && mx < bx + MODE_W && my >= cy - ch / 2.0f - 2.0f && my < cy + ch / 2.0f + 2.0f) {
                if (modes[i] != mode()) {
                    setting.mode = modes[i]
                    ModSounds.gui(Sfx.CLICK)
                }
                return true
            }
        }
        if (rowStarX >= 0.0f && mx >= rowStarX && mx < rowStarX + ICON_W) {
            MenuPrefs.toggleFavorite(setting.colorA)
            ModSounds.gui(Sfx.CLICK)
            return true
        }
        if (mx >= rowResetX && mx < rowResetX + ICON_W) {
            if (!SettingDefaults.isDefault(setting)) {
                setting.reset()
                hasSync = false
                ModSounds.gui(Sfx.CLICK)
            }
            return true
        }
        val editor = globalEditor
        if (onGlobal() && mx >= rowSwatchX && editor != null) {
            editor.run()
            return true
        }
        val slot = if (rowSwatchBX >= 0.0f && mx >= rowSwatchBX - 2.0f && mx < rowSwatchBX + rowSwatchW + 2.0f) 1 else 0
        ModSounds.gui(Sfx.DROPDOWN)
        openPopover(slot)
        return true
    }

    private fun rowTooltip(mx: Float, my: Float): String? {
        val rh = Density.row()
        val ch = rowCh
        val cy = y + rh / 2.0f
        if (!(mx >= x && mx < x + w && my >= y && my < y + rh)) {
            return null
        }
        for (i in modes.indices) {
            val bx = rowModeX + i.toFloat() * MODE_W
            if (mx >= bx && mx < bx + MODE_W && my >= cy - ch / 2.0f - 2.0f && my < cy + ch / 2.0f + 2.0f) {
                return "${modeLabels[i]}: ${modes[i].description()}"
            }
        }
        if (rowStarX >= 0.0f && mx >= rowStarX && mx < rowStarX + ICON_W) {
            return if (MenuPrefs.isFavorite(setting.colorA)) {
                "A favorite (click to remove it)"
            } else {
                "Add to your favorite colors (at the top of every color picker)"
            }
        }
        if (mx >= rowResetX && mx < rowResetX + ICON_W) {
            return if (SettingDefaults.isDefault(setting)) "At its default" else "Back to the default"
        }
        if (onGlobal() && mx >= rowSwatchX) {
            return "Follows the Global Color (click to edit it on the Settings page)"
        }
        return "${setting.description}  (click to pick)"
    }

    override fun render(mx: Float, my: Float, dt: Float, accent: Int) {
        if (!gradient() && editing == 1) {
            editing = 0
            hasSync = false
        }
        if (compactRow()) {
            expanded = false
            expand = 0.0f
            renderRow(mx, my, dt, accent)
            return
        }
        sync()
        val overRow = mx >= x && mx < x + w && my >= y && my < y + ROW
        animateHover(overRow, dt)
        expand = if (alwaysExpanded) 1.0f else Easing.approach(expand, if (expanded) 1.0f else 0.0f, 14.0f, dt)
        caret += dt
        if (hover > 0.01f && !alwaysExpanded) {
            Ui.roundRect(x - 6.0f, y + 1.0f, w + 12.0f, 24.0f, 6.0f, ColorUtil.mulAlpha(Theme.SURFACE_HOVER, hover))
        }
        Ui.textMiddle(setting.label, x, y + 13.0f, 10.0f, Theme.TEXT, false)
        val swatchW = 36.0f
        val swatchH = 15.0f
        val swatchX = x + w - swatchW
        val swatchY = y + (ROW - swatchH) / 2.0f
        drawSwatch(setting, swatchX, swatchY, swatchW, swatchH)
        val label = ModeSetting.displayName(mode())
        Ui.textMiddle(label, swatchX - 8.0f - Ui.width(label, 8.5f), y + 13.0f, 8.5f, Theme.TEXT_DIM, false)
        if (expand <= 0.01f) {
            return
        }
        Ui.pushScissor(x - 8.0f, y + ROW, w + 16.0f, expand * expandedHeight())
        Ui.pushAlpha(expand)
        modeControl.render(x, modeY(), w, 20.0f, modeLabels, modeIndex(), mx, my, dt, accent)
        if (onGlobal()) {
            drawGlobalRow(mx, my, dt, accent)
        } else {
            if (gradient()) {
                drawChips(mx, my, accent)
            }
            drawPicker()
            drawBottomRow(accent)
            drawSliders(accent)
        }
        Ui.popAlpha()
        Ui.popScissor()
    }

    private fun drawGlobalRow(mx: Float, my: Float, dt: Float, accent: Int) {
        val gy = modeY() + 28.0f
        val global = ColorSetting.global
        Ui.surface(x, gy, w, 34.0f, 8.0f, Theme.SURFACE)
        if (global != null) {
            drawSwatch(global, x + 8.0f, gy + 8.0f, 54.0f, 18.0f)
            Ui.textMiddle("Global Color", x + 70.0f, gy + 11.0f, 9.0f, Theme.TEXT, true)
            Ui.textMiddle(ModeSetting.displayName(global.mode), x + 70.0f, gy + 24.0f, 8.0f, Theme.TEXT_DIM, false)
        }
        val link = "Edit global color ›"
        val linkW = Ui.widthHeavy(link, 8.8f)
        val linkX = x + w - 10.0f - linkW
        val over = mx >= linkX - 4.0f && mx < x + w && my >= gy && my < gy + 34.0f
        linkHover = Easing.approach(linkHover, if (over) 1.0f else 0.0f, 16.0f, dt)
        Ui.textMiddleHeavy(link, linkX, gy + 17.0f, 8.8f, if (linkHover > 0.5f) Theme.ACCENT_HOVER else Theme.ACCENT)
        Ui.rect(linkX, gy + 23.0f, linkW * linkHover, 1.0f, accent or OPAQUE)
    }

    private fun drawPicker() {
        val py = pickerY()
        val svw = svW()
        Ui.svSquare(x, py, svw, PICKER_H, 5.0f, hue)
        Ui.outline(x, py, svw, PICKER_H, 5.0f, 0.8f, Theme.OUTLINE)
        val knobX = x + sat * svw
        val knobY = py + (1.0f - value) * PICKER_H
        Ui.shadow(knobX - 5.0f, knobY - 5.0f, 10.0f, 10.0f, 5.0f, 2.0f, KNOB_SHADOW)
        Ui.circle(knobX, knobY, 5.0f, WHITE)
        Ui.circle(knobX, knobY, 3.6f, current() or OPAQUE)
        val hx = hueX()
        Ui.hueStrip(hx, py, STRIP_W, PICKER_H, 4.0f, true)
        marker(hx, py + hue * PICKER_H, ColorUtil.hsv(hue, 1.0f, 1.0f))
        val ax = alphaX()
        Ui.checker(ax, py, STRIP_W, PICKER_H, 4.0f, 3.5f)
        val opaque = ColorUtil.hsv(hue, sat, value)
        Ui.gradientV(ax, py, STRIP_W, PICKER_H, 4.0f, opaque or OPAQUE, opaque and 0xFFFFFF)
        marker(ax, py + (1.0f - alpha) * PICKER_H, current())
    }

    private fun marker(stripX: Float, markerY: Float, color: Int) {
        Ui.shadow(stripX - 1.5f, markerY - 3.5f, 14.0f, 7.0f, 3.5f, 1.5f, KNOB_SHADOW)
        Ui.roundRect(stripX - 1.5f, markerY - 3.5f, 14.0f, 7.0f, 3.5f, WHITE)
        Ui.roundRect(stripX + 0.5f, markerY - 1.8f, 10.0f, 3.6f, 1.8f, color or OPAQUE)
    }

    private fun drawChips(mx: Float, my: Float, accent: Int) {
        val cy = chipsY()
        for (i in 0 until 2) {
            val cx = x + i.toFloat() * 62.0f
            val selected = editing == i
            Ui.roundRect(cx, cy, 56.0f, 20.0f, 6.0f, if (selected) Theme.ACCENT_SOFT else Theme.SURFACE)
            if (selected) {
                Ui.accentOutline(cx, cy, 56.0f, 20.0f, 6.0f, 1.0f, accent)
            }
            Ui.textMiddle(if (i == 0) "A" else "B", cx + 8.0f, cy + 10.0f, 9.0f, if (selected) Theme.TEXT else Theme.TEXT_DIM, true)
            val color = if (i == 0) setting.colorA else setting.colorB
            Ui.checker(cx + 22.0f, cy + 4.0f, 28.0f, 12.0f, 3.5f, 3.0f)
            Ui.roundRect(cx + 22.0f, cy + 4.0f, 28.0f, 12.0f, 3.5f, color)
        }
        val swapX = x + 124.0f
        val over = mx >= swapX && mx < swapX + 20.0f && my >= cy && my < cy + 20.0f
        Ui.roundRect(swapX, cy, 20.0f, 20.0f, 6.0f, if (over) Theme.SURFACE_HOVER else Theme.SURFACE)
        val swap = "⇄"
        Ui.textMiddle(swap, swapX + 10.0f - Ui.width(swap, 10.0f) / 2.0f, cy + 10.0f, 10.0f, Theme.TEXT_DIM, false)
    }

    private fun drawBottomRow(accent: Int) {
        val by = bottomY()
        Ui.roundRect(x, by, 78.0f, 18.0f, 5.0f, Theme.SURFACE)
        Ui.outline(x, by, 78.0f, 18.0f, 5.0f, 0.9f, if (hexFocused) accent or OPAQUE else Theme.OUTLINE)
        val text = if (hexFocused) "#$hexText" else ColorUtil.toHex(current())
        Ui.textMiddle(text, x + 7.0f, by + 9.0f, 9.2f, if (hexFocused) Theme.TEXT else Theme.TEXT_DIM, false)
        if (hexFocused && caret % 1.0f < 0.55f) {
            val caretX = x + 7.0f + Ui.width(text, 9.2f) + 1.0f
            Ui.rect(caretX, by + 4.0f, 0.8f, 10.0f, Theme.TEXT)
        }
        Ui.checker(x + 84.0f, by, 26.0f, 18.0f, 5.0f, 3.5f)
        Ui.roundRect(x + 84.0f, by, 26.0f, 18.0f, 5.0f, current())
        Ui.outline(x + 84.0f, by, 26.0f, 18.0f, 5.0f, 0.8f, Theme.OUTLINE_HOVER)
        if (gradient() || chroma()) {
            val previewW = Math.min(90.0f, w - 124.0f)
            if (previewW > 20.0f) {
                drawSwatch(setting, x + w - previewW, by, previewW, 18.0f)
            }
        }
    }

    private fun sliderCount(): Int = when {
        gradient() -> 1
        chroma() -> 4
        else -> 0
    }

    private fun sliderBox(i: Int): FloatArray {
        val sy = slidersY()
        if (gradient()) {
            return floatArrayOf(x, sy, w)
        }
        val half = (w - 14.0f) / 2.0f
        return floatArrayOf(x + (i % 2).toFloat() * (half + 14.0f), sy + (i / 2).toFloat() * SLIDER_H, half)
    }

    private fun sliderKind(i: Int): Int = if (gradient()) S_SCROLL else CHROMA_SLIDERS[i]

    private fun sliderValue(kind: Int): Float = when (kind) {
        S_SCROLL -> (setting.scrollSpeed / 3.0).toFloat()
        S_SPEED -> ((setting.chromaSpeed - 0.1) / 2.9).toFloat()
        S_SPREAD -> setting.chromaSpread
        S_SAT -> setting.chromaSaturation
        else -> setting.chromaBrightness
    }

    private fun setSliderValue(kind: Int, fraction: Float) {
        when (kind) {
            S_SCROLL -> setting.scrollSpeed = fraction.toDouble() * 3.0
            S_SPEED -> setting.chromaSpeed = 0.1 + fraction.toDouble() * 2.9
            S_SPREAD -> setting.chromaSpread = fraction
            S_SAT -> setting.chromaSaturation = fraction
            else -> setting.chromaBrightness = fraction
        }
    }

    private fun sliderLabel(kind: Int): String = when (kind) {
        S_SCROLL -> if (setting.scrollSpeed <= 0.0) "Scroll  off" else String.format(Locale.ROOT, "Scroll  %.2fx", setting.scrollSpeed)
        S_SPEED -> String.format(Locale.ROOT, "Speed  %.2fx", setting.chromaSpeed)
        S_SPREAD -> String.format(Locale.ROOT, "Spread  %d%%", Math.round(setting.chromaSpread * 100.0f))
        S_SAT -> String.format(Locale.ROOT, "Saturation  %d%%", Math.round(setting.chromaSaturation * 100.0f))
        else -> String.format(Locale.ROOT, "Brightness  %d%%", Math.round(setting.chromaBrightness * 100.0f))
    }

    private fun drawSliders(accent: Int) {
        for (i in 0 until sliderCount()) {
            val (bx, by, bw) = sliderBox(i)
            val kind = sliderKind(i)
            val fraction = Easing.clamp01(sliderValue(kind))
            Ui.text(sliderLabel(kind), bx, by + 1.0f, 8.0f, Theme.TEXT_DIM)
            val trackY = by + 16.0f
            Ui.roundRect(bx, trackY - 1.5f, bw, 3.0f, 1.5f, Theme.TRACK)
            Ui.roundRect(bx, trackY - 1.5f, Math.max(3.0f, bw * fraction), 3.0f, 1.5f, accent)
            Ui.circle(bx + bw * fraction, trackY, 4.0f, Theme.KNOB)
        }
    }

    override fun mouseDown(mx: Float, my: Float, button: Int): Boolean {
        if (compactRow()) {
            return rowMouseDown(mx, my, button)
        }
        if (!contains(mx, my)) {
            if (hexFocused) {
                commitHex()
            }
            return false
        }
        if (my < y + ROW) {
            if (button == 0 && !alwaysExpanded) {
                expanded = !expanded
                ModSounds.gui(if (expanded) Sfx.DROPDOWN else Sfx.CLICK)
                if (hexFocused) {
                    commitHex()
                }
            } else if (button == 1) {
                setting.reset()
                hasSync = false
                ModSounds.gui(Sfx.CLICK)
            }
            return true
        }
        if (expand < 0.95f || button != 0) {
            return true
        }
        val modeHit = Segmented.hit(x, modeY(), w, 20.0f, modeLabels.size, mx, my)
        if (modeHit >= 0) {
            setting.mode = modes[modeHit]
            ModSounds.gui(Sfx.CLICK)
            return true
        }
        if (onGlobal()) {
            val gy = modeY() + 28.0f
            if (my >= gy && my < gy + 34.0f) {
                globalEditor?.run()
            }
            return true
        }
        if (gradient()) {
            val cy = chipsY()
            if (my >= cy && my < cy + 20.0f) {
                when {
                    mx >= x && mx < x + 56.0f -> {
                        editing = 0
                        hasSync = false
                        ModSounds.gui(Sfx.CLICK)
                    }
                    mx >= x + 62.0f && mx < x + 118.0f -> {
                        editing = 1
                        hasSync = false
                        ModSounds.gui(Sfx.CLICK)
                    }
                    mx >= x + 124.0f && mx < x + 144.0f -> {
                        val first = setting.colorA
                        setting.colorA = setting.colorB
                        setting.colorB = first
                        hasSync = false
                        ModSounds.gui(Sfx.CLICK)
                    }
                }
                return true
            }
        }
        val py = pickerY()
        if (my >= py && my < py + PICKER_H) {
            when {
                mx >= x && mx < x + svW() -> drag = DRAG_SV
                mx >= hueX() - 2.0f && mx < hueX() + STRIP_W + 2.0f -> drag = DRAG_HUE
                mx >= alphaX() - 2.0f && mx < alphaX() + STRIP_W + 2.0f -> drag = DRAG_ALPHA
            }
            if (drag != DRAG_NONE) {
                mouseDrag(mx, my)
            }
            return true
        }
        val by = bottomY()
        if (my >= by - 2.0f && my < by + 20.0f) {
            if (mx >= x && mx < x + 78.0f) {
                hexFocused = true
                hexText = ColorUtil.toHex(current()).substring(1)
                caret = 0.0f
                ModSounds.gui(Sfx.CLICK)
            }
            return true
        }
        for (i in 0 until sliderCount()) {
            val (bx, sy, bw) = sliderBox(i)
            if (mx >= bx - 4.0f && mx < bx + bw + 4.0f && my >= sy && my < sy + SLIDER_H) {
                drag = DRAG_SLIDER
                dragSlider = sliderKind(i)
                mouseDrag(mx, my)
                return true
            }
        }
        return true
    }

    override fun mouseDrag(mx: Float, my: Float) {
        val py = pickerY()
        when (drag) {
            DRAG_SV -> {
                val before = value + sat
                sat = Easing.clamp01((mx - x) / svW())
                value = 1.0f - Easing.clamp01((my - py) / PICKER_H)
                apply()
                if (value + sat != before) {
                    ModSounds.sliderTick(value.toDouble())
                }
            }
            DRAG_HUE -> {
                val before = hue
                hue = Math.min(0.9999f, Easing.clamp01((my - py) / PICKER_H))
                apply()
                if (hue != before) {
                    ModSounds.sliderTick((1.0f - hue).toDouble())
                }
            }
            DRAG_ALPHA -> {
                val before = alpha
                alpha = 1.0f - Easing.clamp01((my - py) / PICKER_H)
                apply()
                if (alpha != before) {
                    ModSounds.sliderTick(alpha.toDouble())
                }
            }
            DRAG_SLIDER -> {
                for (i in 0 until sliderCount()) {
                    if (sliderKind(i) != dragSlider) {
                        continue
                    }
                    val (bx, _, bw) = sliderBox(i)
                    val before = sliderValue(dragSlider)
                    setSliderValue(dragSlider, Easing.clamp01((mx - bx) / bw))
                    if (sliderValue(dragSlider) != before) {
                        ModSounds.sliderTick(sliderValue(dragSlider).toDouble())
                    }
                }
            }
        }
    }

    override fun mouseUp(mx: Float, my: Float) {
        if (drag != DRAG_NONE) {
            ModSounds.gui(Sfx.SLIDER_RELEASE)
        }
        drag = DRAG_NONE
    }

    override fun mouseWheel(mx: Float, my: Float, wheel: Int): Boolean {
        if (compactRow() || expand < 0.95f || onGlobal() || wheel == 0) {
            return false
        }
        val py = pickerY()
        if (my < py || my >= py + PICKER_H) {
            return false
        }
        sync()
        val step = Math.signum(wheel.toFloat()) * (if (GuiScreen.isShiftKeyDown()) 0.25f else 1.0f) / 60.0f
        if (mx >= hueX() - 2.0f && mx < hueX() + STRIP_W + 2.0f) {
            val before = hue
            hue = Math.min(0.9999f, Easing.clamp01(hue - step))
            apply()
            if (hue != before) {
                ModSounds.sliderTick((1.0f - hue).toDouble())
            }
            return true
        }
        if (mx >= alphaX() - 2.0f && mx < alphaX() + STRIP_W + 2.0f) {
            val before = alpha
            alpha = Easing.clamp01(alpha + step)
            apply()
            if (alpha != before) {
                ModSounds.sliderTick(alpha.toDouble())
            }
            return true
        }
        return false
    }

    fun hueStripForTest(): FloatArray? {
        if (compactRow() || expand < 0.95f || onGlobal()) {
            return null
        }
        return floatArrayOf(hueX() + 5.5f, pickerY() + 46.0f, hue)
    }

    override val isDragging: Boolean
        get() = drag != DRAG_NONE

    override fun keyTyped(c: Char, key: Int): Boolean {
        if (!hexFocused) {
            return false
        }
        when {
            key == Keyboard.KEY_ESCAPE -> hexFocused = false
            key == Keyboard.KEY_RETURN || key == Keyboard.KEY_NUMPADENTER -> commitHex()
            key == Keyboard.KEY_BACK -> if (hexText.isNotEmpty()) hexText = hexText.dropLast(1)
            GuiScreen.isKeyComboCtrlV(key) -> append(GuiScreen.getClipboardString())
            GuiScreen.isKeyComboCtrlA(key) -> hexText = ""
            else -> append(c.toString())
        }
        if (key != Keyboard.KEY_ESCAPE && key != Keyboard.KEY_RETURN && key != Keyboard.KEY_NUMPADENTER) {
            ModSounds.key()
        }
        caret = 0.0f
        return true
    }

    private fun append(text: String?) {
        if (text == null) {
            return
        }
        for (ch in text) {
            if (Character.digit(ch, 16) >= 0 && hexText.length < 6) {
                hexText += ch.uppercaseChar()
            }
        }
    }

    private fun commitHex() {
        hexFocused = false
        if (hexText.length == 6 || hexText.length == 3) {
            val hsv = ColorUtil.toHsv(ColorUtil.parseHex(hexText, 0), FloatArray(3))
            if (hsv[1] > 0.001f && hsv[2] > 0.001f) {
                hue = hsv[0]
            }
            sat = hsv[1]
            value = hsv[2]
            apply()
        }
    }

    override val isFocused: Boolean
        get() = hexFocused

    override fun unfocus() {
        if (hexFocused) {
            commitHex()
        }
    }

    override fun tooltip(mx: Float, my: Float): String? {
        if (compactRow()) {
            return rowTooltip(mx, my)
        }
        if (inPopover) {
            return null
        }
        val overHeader = mx >= x && mx < x + w && my >= y && my < y + ROW
        return if (overHeader && !expanded) "${setting.description}  (click to edit, right-click for more)" else null
    }

    companion object {
        private const val ROW = 26.0f
        private const val PICKER_H = 92.0f
        private const val STRIP_W = 11.0f
        private const val GAP = 8.0f
        private const val SLIDER_H = 26.0f
        private const val MODE_W = 11.0f
        private const val ICON_W = 11.0f
        private const val DRAG_NONE = 0
        private const val DRAG_SV = 1
        private const val DRAG_HUE = 2
        private const val DRAG_ALPHA = 3
        private const val DRAG_SLIDER = 4
        private const val S_SCROLL = 0
        private const val S_SPEED = 1
        private const val S_SPREAD = 2
        private const val S_SAT = 3
        private const val S_BRIGHT = 4
        private const val STAR_POINTS = 10
        private const val OPAQUE = 0xFF000000.toInt()
        private const val WHITE = -1
        private const val KNOB_SHADOW = 0x70000000
        private val CHROMA_SLIDERS = intArrayOf(S_SPEED, S_SPREAD, S_SAT, S_BRIGHT)

        @JvmField
        var globalEditor: Runnable? = null

        @JvmStatic
        fun star(cx: Float, cy: Float, r: Float, color: Int, filled: Boolean) {
            val px = FloatArray(STAR_POINTS)
            val py = FloatArray(STAR_POINTS)
            for (i in 0 until STAR_POINTS) {
                val angle = -Math.PI / 2.0 + i.toDouble() * Math.PI / 5.0
                val radius = if (i % 2 == 0) r else r * 0.45f
                px[i] = cx + Math.cos(angle).toFloat() * radius
                py[i] = cy + Math.sin(angle).toFloat() * radius
            }
            for (i in 0 until STAR_POINTS) {
                val next = (i + 1) % STAR_POINTS
                Ui.line(px[i], py[i], px[next], py[next], 0.8f, true, color)
            }
            if (filled) {
                Ui.circle(cx, cy + 0.2f, r * 0.5f, color)
                for (i in 0 until STAR_POINTS step 2) {
                    Ui.line(cx, cy + 0.2f, px[i], py[i], r * 0.42f, true, color)
                }
            }
        }

        @JvmStatic
        fun resetGlyph(cx: Float, cy: Float, r: Float, color: Int) {
            MenuIcons.reset(cx, cy, r, color)
        }

        private fun smallSwatch(color: Int, sx: Float, sy: Float, sw: Float, sh: Float) {
            if ((color ushr 24) < 255) {
                Ui.checker(sx, sy, sw, sh, 3.5f, 3.0f)
            }
            Ui.roundRect(sx, sy, sw, sh, 3.5f, color)
            Ui.outline(sx, sy, sw, sh, 3.5f, 0.8f, Theme.OUTLINE_HOVER)
        }

        private fun modeGlyph(mode: ColorSetting.Mode, cx: Float, cy: Float, color: Int) {
            when (mode) {
                ColorSetting.Mode.GLOBAL -> {
                    Ui.outline(cx - 3.2f, cy - 3.2f, 6.4f, 6.4f, 3.2f, 0.8f, color)
                    Ui.rect(cx - 3.2f, cy - 0.3f, 6.4f, 0.6f, color)
                    Ui.outline(cx - 1.3f, cy - 3.2f, 2.6f, 6.4f, 1.3f, 0.6f, color)
                }
                ColorSetting.Mode.STATIC -> Ui.roundRect(cx - 2.8f, cy - 2.8f, 5.6f, 5.6f, 1.4f, color)
                ColorSetting.Mode.GRADIENT -> Ui.gradientH(cx - 3.4f, cy - 2.4f, 6.8f, 4.8f, 1.4f, color, ColorUtil.withAlpha(color, 0.25f))
                else -> Ui.hueStrip(cx - 3.4f, cy - 2.4f, 6.8f, 4.8f, 1.4f, false)
            }
        }

        private fun drawSwatch(source: ColorSetting, sx: Float, sy: Float, sw: Float, sh: Float) {
            val start = source.getColor(0.0f)
            val end = source.getColor(1.0f)
            if ((start ushr 24) < 255 || (end ushr 24) < 255) {
                Ui.checker(sx, sy, sw, sh, 4.5f, 3.5f)
            }
            if (source.effectiveMode == ColorSetting.Mode.STATIC) {
                Ui.roundRect(sx, sy, sw, sh, 4.5f, start)
            } else {
                Ui.gradientH(sx, sy, sw, sh, 4.5f, start, end)
            }
            Ui.outline(sx, sy, sw, sh, 4.5f, 0.8f, Theme.OUTLINE_HOVER)
        }
    }
}
