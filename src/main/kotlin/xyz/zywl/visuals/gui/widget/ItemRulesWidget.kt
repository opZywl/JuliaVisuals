/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.gui.widget

import java.util.IdentityHashMap
import net.minecraft.client.Minecraft
import xyz.zywl.visuals.core.ClientClock
import xyz.zywl.visuals.gui.Theme
import xyz.zywl.visuals.gui.Ui
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.ItemListSetting
import xyz.zywl.visuals.setting.ItemRulesSetting
import xyz.zywl.visuals.setting.PresetSetting

class ItemRulesWidget(private val setting: ItemRulesSetting) : Widget() {
    private var expanded = false
    private var open = 0.0f
    private var turn = 0.0f
    private val addButton = Pill()
    private val pickers = IdentityHashMap<ItemRulesSetting.Rule, ColorWidget>()
    private var picking: ItemRulesSetting.Rule? = null
    private var active: ColorWidget? = null
    private var status: String? = null
    private var statusUntil = 0L
    private val rowY = FloatArray(MAX_ROWS)
    private val lookX = FloatArray(MAX_ROWS)
    private val lookW = FloatArray(MAX_ROWS)
    private val colorX = FloatArray(MAX_ROWS)
    private val colorW = FloatArray(MAX_ROWS)
    private var removeX = 0.0f
    private var rows = 0

    private fun bodyHeight(): Float {
        val rules = setting.get()
        var h = 6.0f
        h += if (rules.isEmpty()) 18.0f else rules.size.toFloat() * ROW
        val current = picking
        if (current != null && current in rules) {
            picker(current)?.let { h += it.height() + 6.0f }
        }
        return h + 20.0f + 6.0f
    }

    override fun height(): Float = HEAD + open * bodyHeight()

    override val isVisible: Boolean
        get() = setting.isVisible

    private fun picker(rule: ItemRulesSetting.Rule): ColorWidget? {
        pickers[rule]?.let { return it }
        val color = rule.color ?: return null
        val picker = ColorWidget(color)
        picker.setExpanded(true)
        pickers[rule] = picker
        return picker
    }

    override fun render(mx: Float, my: Float, dt: Float, accent: Int) {
        val rules = setting.get()
        val current = picking
        if (current != null && (current !in rules || current.color == null)) {
            picking = null
        }
        val overHead = mx >= x && mx < x + w && my >= y && my < y + HEAD
        animateHover(overHead, dt)
        open = Easing.approach(open, if (expanded) 1.0f else 0.0f, 14.0f, dt)
        turn = Easing.approach(turn, if (expanded) 1.0f else 0.0f, 16.0f, dt)
        if (hover > 0.01f) {
            Ui.roundRect(x - 6.0f, y + 1.0f, w + 12.0f, 24.0f, 6.0f, ColorUtil.mulAlpha(Theme.SURFACE_HOVER, hover))
        }
        Ui.textMiddle(setting.label, x, y + 13.0f, 10.0f, Theme.TEXT, false)
        val nameW = Ui.width(setting.label, 10.0f)
        Ui.textMiddle("advanced", x + nameW + 8.0f, y + 13.0f, 7.8f, Theme.TEXT_MUTED, false)
        val count = if (rules.isEmpty()) "none" else "${rules.size}${if (rules.size == 1) " rule" else " rules"}"
        val countW = Ui.width(count, 8.2f)
        Ui.textMiddle(count, x + w - 18.0f - countW, y + 13.0f, 8.2f, if (rules.isEmpty()) Theme.TEXT_MUTED else accent, false)
        chevron(x + w - 6.0f, y + 13.0f, turn, ColorUtil.lerp(Theme.TEXT_MUTED, accent, 0.4f + 0.6f * hover))
        if (open <= 0.01f) {
            return
        }
        Ui.pushScissor(x - 8.0f, y + HEAD, w + 16.0f, open * bodyHeight())
        Ui.pushAlpha(open)
        val presets = setting.presets
        var ry = y + HEAD + 6.0f
        rows = Math.min(MAX_ROWS, rules.size)
        if (rules.isEmpty()) {
            Ui.text("No overrides yet: hold an item and click Add item in hand.", x, ry + 2.0f, 8.4f, Theme.TEXT_MUTED)
            ry += 18.0f
        }
        for (i in 0 until rows) {
            val rule = rules[i]
            rowY[i] = ry
            val overRow = mx >= x - 6.0f && mx < x + w + 6.0f && my >= ry && my < ry + ROW - 2.0f
            Ui.surface(x, ry, w, 24.0f, 7.0f, if (overRow) Theme.SURFACE_HOVER else Theme.SURFACE)
            val stack = ItemListSetting.stackOf(rule.item)
            Ui.item(stack, x + 5.0f, ry + 4.0f, 16.0f)
            removeX = x + w - 20.0f
            Ui.textMiddle("×", removeX + 6.0f, ry + 12.0f - 0.5f, 9.4f, if (overRow && mx >= removeX) Theme.DANGER else Theme.TEXT_MUTED, false)
            val right = removeX - 6.0f
            val color = rule.color
            if (color != null) {
                colorW[i] = 34.0f
                colorX[i] = right - colorW[i]
                drawSwatch(color, colorX[i], ry + 5.0f, colorW[i], 14.0f, rule === picking, accent)
            } else {
                val keep = "Keep colors"
                colorW[i] = Ui.width(keep, 8.2f) + 14.0f
                colorX[i] = right - colorW[i]
                val over = mx >= colorX[i] && mx < colorX[i] + colorW[i] && my >= ry && my < ry + ROW - 4.0f
                Ui.roundRect(colorX[i], ry + 4.0f, colorW[i], 16.0f, 8.0f, if (over) Theme.SURFACE_HOVER else Theme.PILL)
                Ui.textMiddle(keep, colorX[i] + 7.0f, ry + 12.0f, 8.2f, if (over) Theme.TEXT else Theme.TEXT_DIM, false)
            }
            val preset = rule.preset
            val look = lookLabel(presets, preset)
            lookW[i] = Math.min(130.0f, Ui.width(look, 8.2f) + 22.0f)
            lookX[i] = colorX[i] - 6.0f - lookW[i]
            val overLook = mx >= lookX[i] && mx < lookX[i] + lookW[i] && my >= ry && my < ry + ROW - 4.0f
            val lookFill = if (preset != null) {
                if (overLook) Theme.ACCENT_SOFT_HOVER else Theme.ACCENT_SOFT
            } else {
                if (overLook) Theme.SURFACE_HOVER else Theme.PILL
            }
            Ui.roundRect(lookX[i], ry + 4.0f, lookW[i], 16.0f, 8.0f, lookFill)
            Ui.textMiddle(Ui.ellipsize(look, 8.2f, lookW[i] - 18.0f, false), lookX[i] + 7.0f, ry + 12.0f, 8.2f, if (preset != null) Theme.TEXT else Theme.TEXT_DIM, false)
            Ui.textMiddle("›", lookX[i] + lookW[i] - 10.0f, ry + 11.5f, 9.0f, Theme.TEXT_MUTED, false)
            val name = if (stack != null) stack.displayName else rule.item
            Ui.textMiddle(Ui.ellipsize(name, 9.0f, lookX[i] - x - 34.0f, false), x + 27.0f, ry + 12.0f, 9.0f, Theme.TEXT, false)
            ry += ROW
            if (rule !== picking) {
                continue
            }
            val picker = picker(rule) ?: continue
            picker.x = x + 8.0f
            picker.y = ry
            picker.w = w - 16.0f
            picker.render(mx, my, dt, accent)
            ry += picker.height() + 6.0f
        }
        val label = "Add item in hand"
        addButton.layout(x, ry, label)
        addButton.draw(label, mx, my, dt, accent, true, Minecraft.getMinecraft().thePlayer != null)
        val message = status
        if (message != null && ClientClock.millis() < statusUntil) {
            val sx = addButton.x + addButton.w + 10.0f
            Ui.textMiddleHeavy(Ui.ellipsizeHeavy(message, 8.2f, x + w - sx), sx, ry + 10.0f, 8.2f, accent or OPAQUE)
        }
        Ui.popAlpha()
        Ui.popScissor()
    }

    override fun mouseDown(mx: Float, my: Float, button: Int): Boolean {
        if (!contains(mx, my)) {
            return false
        }
        if (my < y + HEAD) {
            if (button == 0) {
                expanded = !expanded
            }
            return true
        }
        if (open < 0.95f) {
            return true
        }
        val rules = setting.get()
        val picker = picking?.let { picker(it) }
        if (picker != null && picker.contains(mx, my)) {
            active = picker
            picker.mouseDown(mx, my, button)
            return true
        }
        for (i in 0 until Math.min(rows, rules.size)) {
            if (my < rowY[i] || my >= rowY[i] + ROW - 4.0f) {
                continue
            }
            val rule = rules[i]
            when {
                mx >= removeX -> if (button == 0) {
                    setting.remove(rule)
                    pickers.remove(rule)
                }
                mx >= colorX[i] && mx < colorX[i] + colorW[i] -> {
                    if (button == 1 && rule.color != null) {
                        setting.setColor(rule, false, 0)
                        pickers.remove(rule)
                    } else if (button == 0) {
                        if (rule.color == null) {
                            setting.setColor(rule, true, NEW_RULE_COLOR)
                            picking = rule
                        } else {
                            picking = if (picking === rule) null else rule
                        }
                    }
                }
                mx >= lookX[i] && mx < lookX[i] + lookW[i] -> setting.cyclePreset(rule, if (button == 1) -1 else 1)
            }
            return true
        }
        if (button == 0 && addButton.contains(mx, my)) {
            val held = Minecraft.getMinecraft().thePlayer?.heldItem
            val id = ItemListSetting.idOf(held)
            when {
                held == null || id == null -> say("Hold an item first")
                setting.find(id) != null -> say("${held.displayName} already has a rule")
                else -> {
                    setting.add(id)
                    say("Added ${held.displayName}: pick its look and colors")
                }
            }
        }
        return true
    }

    private fun say(message: String) {
        status = message
        statusUntil = ClientClock.millis() + 3200L
    }

    override fun mouseDrag(mx: Float, my: Float) {
        active?.mouseDrag(mx, my)
    }

    override fun mouseUp(mx: Float, my: Float) {
        val widget = active ?: return
        widget.mouseUp(mx, my)
        if (!widget.isFocused) {
            active = null
        }
    }

    override val isDragging: Boolean
        get() = active?.isDragging == true

    override fun keyTyped(c: Char, key: Int): Boolean = active?.keyTyped(c, key) == true

    override val isFocused: Boolean
        get() = active?.isFocused == true

    override fun unfocus() {
        val widget = active ?: return
        widget.unfocus()
        active = null
    }

    override fun tooltip(mx: Float, my: Float): String? {
        if (!contains(mx, my)) {
            return null
        }
        if (my < y + HEAD) {
            return setting.description + (if (expanded) "" else "  (click to open)")
        }
        val rules = setting.get()
        for (i in 0 until Math.min(rows, rules.size)) {
            if (my < rowY[i] || my >= rowY[i] + ROW - 4.0f) {
                continue
            }
            if (mx >= removeX) {
                return "Remove this rule"
            }
            if (mx >= colorX[i] && mx < colorX[i] + colorW[i]) {
                return if (rules[i].color == null) {
                    "Give this item its own colors"
                } else {
                    "Edit this item's colors (right-click: back to the glow's colors)"
                }
            }
            if (mx >= lookX[i] && mx < lookX[i] + lookW[i]) {
                return "This item's look: a preset, or Keep look (click: next, right-click: previous)"
            }
        }
        return if (addButton.contains(mx, my)) "Makes a rule for the item you are holding" else null
    }

    private companion object {
        private const val HEAD = 26.0f
        private const val ROW = 28.0f
        private const val MAX_ROWS = 32
        private const val NEW_RULE_COLOR = 0xFF4DA6FF.toInt()
        private const val OPAQUE = 0xFF000000.toInt()

        private fun lookLabel(presets: PresetSetting, id: String?): String {
            if (id == null) {
                return "Keep look"
            }
            return presets.chips().firstOrNull { it.id == id }?.name ?: "Missing preset"
        }

        private fun drawSwatch(source: ColorSetting, sx: Float, sy: Float, sw: Float, sh: Float, picking: Boolean, accent: Int) {
            val start = source.getColor(0.0f)
            val end = source.getColor(1.0f)
            if (source.effectiveMode == ColorSetting.Mode.STATIC) {
                Ui.roundRect(sx, sy, sw, sh, 4.5f, start or OPAQUE)
            } else {
                Ui.gradientH(sx, sy, sw, sh, 4.5f, start or OPAQUE, end or OPAQUE)
            }
            Ui.outline(sx, sy, sw, sh, 4.5f, if (picking) 1.1f else 0.8f, if (picking) accent else Theme.OUTLINE_HOVER)
        }

        private fun chevron(cx: Float, cy: Float, t: Float, color: Int) {
            val angle = t.toDouble() * Math.PI / 2.0
            val dx = Math.cos(angle)
            val dy = Math.sin(angle)
            for (i in 0..6) {
                val k = i.toFloat() / 6.0f
                val side = k.toDouble() * 3.2 * 1.1 * 0.7071
                val along = 1.6 * 1.1 - side
                for (s in -1..1 step 2) {
                    val px = (cx.toDouble() + dx * along - dy * side * s.toDouble()).toFloat()
                    val py = (cy.toDouble() + dy * along + dx * side * s.toDouble()).toFloat()
                    Ui.circle(px, py, 0.75f, color)
                }
            }
        }
    }
}
