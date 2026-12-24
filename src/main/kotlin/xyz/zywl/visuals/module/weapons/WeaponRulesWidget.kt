/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.weapons

import java.util.Locale
import xyz.zywl.visuals.core.ClientClock
import xyz.zywl.visuals.gui.Theme
import xyz.zywl.visuals.gui.Ui
import xyz.zywl.visuals.gui.widget.Pill
import xyz.zywl.visuals.gui.widget.Widget
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.sound.ModSounds
import xyz.zywl.visuals.sound.Sfx
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiScreen
import net.minecraft.init.Items
import net.minecraft.item.Item
import net.minecraft.item.ItemStack
import net.minecraft.util.EnumChatFormatting

internal class WeaponRulesWidget(
    private val module: WeaponsModule,
    private val setting: WeaponRulesSetting
) : Widget() {
    private val add = Pill()
    private val rowY = FloatArray(MAX)
    private val rowHover = FloatArray(MAX)
    private var rows = 0
    private var editing: WeaponRule? = null
    private var editorY = 0.0f
    private var editorH = 0.0f
    private var dragging = -1
    private var status: String? = null
    private var statusUntil = 0L
    private val kinds = ChipRow()
    private val groups = ChipRow()
    private val damage = ChipRow()
    private val finishes = ChipRow()

    private val kindLit = BooleanArray(3)
    private val groupLit = BooleanArray(GROUP_LABELS.size)
    private var damageLabels = emptyArray<String>()
    private var finishLabels = emptyArray<String>()
    private var damageLit = BooleanArray(0)
    private var finishLit = BooleanArray(0)
    private val finishIds = ArrayList<String?>()
    private val search = Field(40)
    private val name = Field(48)
    private var focused: Field? = null
    private var everything: MutableList<ItemStack>? = null
    private val found = ArrayList<ItemStack>()
    private var foundFor: String? = null
    private var gridX = 0.0f
    private var gridY = 0.0f
    private var gridW = 0.0f
    private var gridCols = 0
    private var gridScroll = 0.0f
    private var gridHover: ItemStack? = null

    override fun height(): Float {
        val rules = setting.get()
        val edited = editing
        if (edited != null && !rules.contains(edited)) {
            editing = null
            focused = null
        }
        var h = 26.0f + (if (rules.isEmpty()) 20.0f else Math.min(MAX, rules.size).toFloat() * 30.0f)
        if (editing != null) {
            h += editorHeight() + 6.0f
        }
        return h + 4.0f
    }

    private fun editorHeight(): Float {
        val edited = editing!!
        var h = 36.0f
        when (edited.kind) {
            WeaponRule.Kind.GROUP -> {
                h += groups.height + 8.0f
            }
            WeaponRule.Kind.ITEM -> {
                h += Math.max(18.0f, damage.height - 1.0f) + 8.0f + 84.0f + 8.0f
            }
            else -> {
                h += 26.0f
            }
        }
        val d = module.library.get(edited.weapon)
        if (d != null && !d.isVanilla()) {
            h += 16.0f + finishes.height + 8.0f
        }
        return h
    }

    override val isVisible: Boolean
        get() = setting.isVisible && !module.editing()

    private fun removeX(): Float {
        return x + w - 20.0f
    }

    private fun weaponW(): Float {
        return Math.min(180.0f, w * 0.38f)
    }

    private fun weaponX(): Float {
        return removeX() - 6.0f - weaponW()
    }

    private fun targetX(): Float {
        return x + 42.0f
    }

    private fun targetEnd(): Float {
        return weaponX() - 18.0f
    }

    private fun applyTestEditor() {
        val kind = testEditor!!
        testEditor = null
        val r = setting.selectedRule()
        if (kind.equals("close") || r == null) {
            editing = null
            unfocus()
            return
        }
        if (kind.equals("item")) {
            setting.setItem(r, "minecraft:diamond_sword", -1)
            search.text = "sword"
            foundFor = null
        } else if (kind.equals("name")) {
            setting.setName(r, "katana")
        } else if (r.kind != WeaponRule.Kind.GROUP) {
            setting.setGroup(r, WeaponRule.Group.SWORDS)
        }
        editing = r
    }

    override fun render(mx: Float, my: Float, dt: Float, accent: Int) {
        if (testEditor != null) {
            applyTestEditor()
        }
        WeaponsModule.itemsAsThemselves = true
        try {
            draw(mx, my, dt, accent)
        } finally {
            WeaponsModule.itemsAsThemselves = false
        }
    }

    private fun draw(mx: Float, my: Float, dt: Float, accent: Int) {
        val rules = setting.get()
        Ui.textMiddle(setting.name, x, y + 11.0f, 10.0f, Theme.TEXT, false)
        val nw = Ui.width(setting.name, 10.0f)
        Ui.textMiddle("the first rule that matches wins \u00b7 drag to reorder", x + nw + 8.0f, y + 11.0f, 7.4f, Theme.TEXT_MUTED, false)
        val label = "Add Rule"
        add.layout(x + w - (Ui.width(label, 8.8f) + 20.0f), y + 1.0f, label)
        add.draw(label, mx, my, dt, accent, true, rules.size < MAX)
        val message = status
        if (message != null && ClientClock.millis() < statusUntil) {
            val sw = Ui.widthHeavy(message, 7.8f)
            Ui.textMiddleHeavy(message, add.x - 10.0f - sw, y + 11.0f, 7.8f, accent or -0x1000000)
        }
        var ry = y + 26.0f
        rows = Math.min(MAX, rules.size)
        if (rules.isEmpty()) {
            Ui.text("No rules: every item looks as your resource pack draws it. Add Rule to replace some.", x, ry + 3.0f, 8.2f, Theme.TEXT_MUTED)
        }
        val selected = setting.selected()
        for (i in 0 until rows) {
            val r = rules[i]
            rowY[i] = ry
            drawRow(r, i, i == selected, ry, mx, my, dt, accent)
            ry += 30.0f
            if (r !== editing) continue
            editorY = ry
            drawEditor(r, ry, mx, my, dt, accent)
            ry += editorHeight() + 6.0f
        }
    }

    private fun drawRow(r: WeaponRule, i: Int, selected: Boolean, ry: Float, mx: Float, my: Float, dt: Float, accent: Int) {
        val rh = 26.0f
        val over = mx >= x && mx < x + w && my >= ry && my < ry + rh
        rowHover[i] = Easing.approach(rowHover[i], if (over) 1.0f else 0.0f, 16.0f, dt)
        if (selected) {
            Ui.roundRect(x, ry, w, rh, 7.0f, ColorUtil.lerp(Theme.ACCENT_FAINT, Theme.ACCENT_SOFT, rowHover[i]))
            Ui.accentOutline(x, ry, w, rh, 7.0f, if (dragging == i) 1.4f else 0.9f, accent)
        } else {
            Ui.surface(x, ry, w, rh, 7.0f, ColorUtil.lerp(Theme.SURFACE, Theme.SURFACE_HOVER, rowHover[i]))
        }
        val cy = ry + rh / 2.0f
        val dots = ColorUtil.lerp(Theme.TEXT_MUTED, Theme.TEXT_DIM, rowHover[i])
        for (k in 0 until 6) {
            Ui.circle(x + 8.0f + (k % 2).toFloat() * 3.6f, cy - 3.6f + (k / 2).toFloat() * 3.6f, 0.9f, dots)
        }
        Ui.item(targetIcon(r), x + 20.0f, cy - 8.0f, 16.0f)
        val overTarget = over && mx >= targetX() && mx < targetEnd()
        var target = r.targetLabel()
        if (r.kind == WeaponRule.Kind.NAME && r.text.orEmpty().trim { it <= ' ' }.isEmpty()) {
            target = "Name contains\u2026 (type the text)"
        }
        Ui.textMiddle(Ui.ellipsize(target, 8.8f, targetEnd() - targetX() - 14.0f, false), targetX(), cy, 8.8f, if (overTarget || r === editing) Theme.TEXT else ColorUtil.lerp(Theme.TEXT_DIM, Theme.TEXT, 0.6f), false)
        Ui.textMiddle(if (r === editing) "\u2193" else "\u203a", targetEnd() - 8.0f, cy - 0.5f, 9.0f, if (r === editing || overTarget) accent else Theme.TEXT_MUTED, false)
        Ui.textMiddle("\u2192", weaponX() - 13.0f, cy, 8.8f, Theme.TEXT_MUTED, false)
        val d = module.library.get(r.weapon)
        val wx = weaponX()
        if (d == null) {
            Ui.textMiddle(Ui.ellipsize("Missing: " + r.weapon + " (Vanilla)", 8.4f, weaponW(), false), wx, cy, 8.4f, Theme.DANGER, false)
        } else {
            if (d.isVanilla()) {
                Ui.item(targetIcon(r), wx, cy - 8.0f, 16.0f)
            } else {
                val icon = module.iconOf(d)
                if (icon != null) {
                    Ui.image(icon[0].toInt(), wx - 1.0f, cy - 9.0f, 18.0f, 18.0f, icon[1], icon[2], icon[3], icon[4], -1)
                } else {
                    Ui.circle(wx + 8.0f, cy, 6.0f, Theme.PILL)
                }
            }
            var wn = d.name
            val finish = if (r.finish != null) WeaponOptions.Finish.of(r.finish) else null
            if (finish != null) {
                wn = wn + " \u00b7 " + finish.displayName
            }
            Ui.textMiddle(Ui.ellipsize(wn, 8.8f, weaponW() - 22.0f, true), wx + 21.0f, cy, 8.8f, Theme.TEXT, true)
        }
        val overRemove = over && mx >= removeX()
        Ui.textMiddle("\u00d7", removeX() + 6.0f, cy - 0.5f, 9.4f, if (overRemove) Theme.DANGER else Theme.TEXT_MUTED, false)
    }

    private fun targetIcon(r: WeaponRule): ItemStack = when (r.kind) {
        WeaponRule.Kind.GROUP -> when (r.group) {
            WeaponRule.Group.SWORDS -> SWORD
            WeaponRule.Group.AXES -> AXE
            WeaponRule.Group.BOWS -> BOW
            else -> PICKAXE
        }
        WeaponRule.Kind.ITEM -> r.stack() ?: NAME_TAG
        else -> NAME_TAG
    }

    private fun drawEditor(r: WeaponRule, ey: Float, mx: Float, my: Float, dt: Float, accent: Int) {
        val ex = x + 10.0f
        val ew = w - 20.0f
        Ui.roundRect(x + 4.0f, ey - 2.0f, w - 8.0f, editorHeight(), 7.0f, ColorUtil.mulAlpha(Theme.SURFACE, 0.7f))
        Ui.outline(x + 4.0f, ey - 2.0f, w - 8.0f, editorHeight(), 7.0f, 0.8f, Theme.OUTLINE)
        var cy = ey + 8.0f
        kindLit[0] = r.kind == WeaponRule.Kind.GROUP
        kindLit[1] = r.kind == WeaponRule.Kind.ITEM
        kindLit[2] = r.kind == WeaponRule.Kind.NAME
        kinds.layout(ex, cy, ew, KIND_LABELS, null)
        kinds.draw(KIND_LABELS, kindLit, null, null, mx, my, dt, accent)
        cy += kinds.height + 8.0f
        when (r.kind) {
            WeaponRule.Kind.GROUP -> {
                for (i in 0 until GROUP_LABELS.size) {
                    groupLit[i] = r.group == WeaponRule.Group.values()[i]
                }
                groups.layout(ex, cy, ew, GROUP_LABELS, null)
                groups.draw(GROUP_LABELS, groupLit, null, null, mx, my, dt, accent)
                cy += groups.height + 8.0f
            }
            WeaponRule.Kind.ITEM -> {
                val fieldW = Math.min(220.0f, ew * 0.45f)
                search.layout(ex, cy, fieldW)
                search.draw("Search items\u2026", mx, my, dt, accent)
                layoutDamage(r, ex + fieldW + 8.0f, cy - 1.0f, ew - fieldW - 8.0f)
                damage.draw(damageLabels, damageLit, null, null, mx, my, dt, accent)
                cy += Math.max(18.0f, damage.height - 1.0f) + 8.0f
                drawGrid(r, ex, cy, ew, mx, my, accent)
                cy += 92.0f
            }
            else -> {
                name.layout(ex, cy, Math.min(300.0f, ew))
                if (!name.focused) {
                    name.text = r.text.orEmpty()
                }
                name.draw("Text in the item's name (e.g. katana)", mx, my, dt, accent)
                Ui.textMiddle("case and color codes don't matter", ex + Math.min(300.0f, ew) + 8.0f, cy + 9.0f, 7.2f, Theme.TEXT_MUTED, false)
                cy += 26.0f
            }
        }
        val d = module.library.get(r.weapon)
        if (d != null && !d.isVanilla()) {
            Ui.text("Finish for this rule", ex, cy + 2.0f, 7.8f, Theme.TEXT_DIM)
            cy += 16.0f
            finishIds.clear()
            val labels = ArrayList<String>()
            finishIds.add(null)
            labels.add("The Weapon's Own")
            for (f in d.finishes) {
                val fin = WeaponOptions.Finish.of(f)
                if (fin == null || fin == WeaponOptions.Finish.CUSTOM) continue
                finishIds.add(fin.name.lowercase(Locale.ROOT))
                labels.add(fin.displayName)
            }
            finishLabels = labels.toTypedArray()
            finishLit = BooleanArray(finishLabels.size)
            for (i in 0 until finishIds.size) {
                val id = finishIds[i]
                finishLit[i] = id.equals(r.finish, ignoreCase = true)
            }
            finishes.layout(ex, cy, ew, finishLabels, null)
            finishes.draw(finishLabels, finishLit, null, null, mx, my, dt, accent)
        }
    }

    private fun layoutDamage(r: WeaponRule, dx: Float, dy: Float, dw: Float) {
        if (r.damage >= 0) {
            damageLabels = arrayOf("Any Damage", "Only Damage " + r.damage, "\u2212", "+")
            damageLit = booleanArrayOf(false, true, false, false)
        } else {
            damageLabels = arrayOf("Any Damage", "Only One Damage")
            damageLit = booleanArrayOf(true, false)
        }
        damage.layout(dx, dy, dw, damageLabels, null)
    }

    private fun everything(): List<ItemStack> {
        val cached = everything
        if (cached != null) return cached
        val items = ArrayList<ItemStack>()
        everything = items
        for (item in Item.itemRegistry) {
            val subs = ArrayList<ItemStack>()
            try {
                item.getSubItems(item, null, subs)
            } catch (_: RuntimeException) {
                subs.clear()
            }
            if (subs.isEmpty()) {
                subs.add(ItemStack(item))
            }
            items.addAll(subs)
        }
        return items
    }

    private fun filter() {
        val q = search.text.trim { it <= ' ' }.lowercase(Locale.ROOT)
        if (q.equals(foundFor)) {
            return
        }
        foundFor = q
        found.clear()
        gridScroll = 0.0f
        for (s in everything()) {
            if (q.isEmpty()) {
                found.add(s)
                continue
            }
            val n = try {
                EnumChatFormatting.getTextWithoutFormattingCodes(s.getDisplayName())
            } catch (_: RuntimeException) {
                null
            }
            val id = Item.itemRegistry.getNameForObject(s.getItem())
            if (!(n != null && n.lowercase(Locale.ROOT).contains(q) || id != null && id.toString().contains(q))) continue
            found.add(s)
        }
    }

    private fun drawGrid(r: WeaponRule, gx: Float, gy: Float, gw: Float, mx: Float, my: Float, accent: Int) {
        filter()
        gridX = gx
        gridY = gy
        gridW = gw
        gridCols = Math.max(4, (gw / 21.0f).toInt())
        val total = (found.size + gridCols - 1) / gridCols
        gridScroll = Math.max(0.0f, Math.min(gridScroll, Math.max(0, total - 4).toFloat()))
        val first = gridScroll.toInt()
        val gh = 84.0f
        Ui.roundRect(gx - 2.0f, gy - 2.0f, gridCols.toFloat() * 21.0f + 4.0f, gh + 4.0f, 5.0f, Theme.SURFACE)
        gridHover = null
        if (found.isEmpty()) {
            Ui.text("No item matches.", gx + 4.0f, gy + 4.0f, 8.2f, Theme.TEXT_MUTED)
            return
        }
        val current = if (r.kind == WeaponRule.Kind.ITEM) r.stack() else null
        for (row in 0 until 4) {
            for (col in 0 until gridCols) {
                val i = (first + row) * gridCols + col
                if (i >= found.size) break
                val s = found[i]
                val cx = gx + col.toFloat() * 21.0f
                val cy = gy + row.toFloat() * 21.0f
                val over = mx >= cx && mx < cx + 21.0f && my >= cy && my < cy + 21.0f
                val isCurrent = current != null && current.getItem() === s.getItem() && (r.damage < 0 || r.damage == s.getItemDamage())

                if (isCurrent) {
                    Ui.roundRect(cx, cy, 20.0f, 20.0f, 4.0f, Theme.ACCENT_SOFT)
                    Ui.accentOutline(cx, cy, 20.0f, 20.0f, 4.0f, 0.9f, accent)
                } else if (over) {
                    Ui.roundRect(cx, cy, 20.0f, 20.0f, 4.0f, Theme.SURFACE_HOVER)
                }
                if (over) {
                    gridHover = s
                }
                Ui.item(s, cx + 2.0f, cy + 2.0f, 16.0f)
            }
        }
        if (total > 4) {
            val bx = gx + gridCols.toFloat() * 21.0f + 5.0f
            val frac = 4.0f / total.toFloat()
            val by = gy + gh * (gridScroll / total.toFloat())
            Ui.roundRect(bx, gy, 2.5f, gh, 1.25f, Theme.TRACK)
            Ui.roundRect(bx, by, 2.5f, Math.max(8.0f, gh * frac), 1.25f, Theme.ACCENT_LINE)
        }
    }

    override fun mouseDown(mx: Float, my: Float, button: Int): Boolean {
        if (!contains(mx, my)) {
            if (focused != null) {
                unfocus()
            }
            return false
        }
        val rules = setting.get()
        if (button == 0 && add.contains(mx, my)) {
            addRule()
            return true
        }
        for (i in 0 until Math.min(rows, rules.size)) {
            if (my < rowY[i] || my >= rowY[i] + 30.0f - 4.0f) continue
            val r = rules[i]
            unfocus()
            if (button == 1) {
                return true
            }
            if (mx >= removeX()) {
                setting.remove(i)
                if (r === editing) {
                    editing = null
                }
                ModSounds.gui(Sfx.CLICK)
                return true
            }
            setting.select(i)
            if (mx < x + 18.0f) {
                dragging = i
                ModSounds.gui(Sfx.SELECT)
                return true
            }
            if (mx >= targetX() && mx < targetEnd()) {
                editing = if (editing === r) null else r
                search.text = ""
                foundFor = null
                ModSounds.gui(Sfx.DROPDOWN)
                return true
            }
            if (mx >= weaponX() - 18.0f && module.library.get(r.weapon) != null) {
                module.select(r.weapon)
            }
            if (editing != null && editing !== r) {
                editing = null
            }
            ModSounds.gui(Sfx.SELECT)
            return true
        }
        val edited = editing
        if (edited != null && my >= editorY && my < editorY + editorHeight()) {
            editorDown(edited, mx, my, button)
            return true
        }
        unfocus()
        return true
    }

    private fun editorDown(r: WeaponRule, mx: Float, my: Float, button: Int) {
        if (button != 0) {
            return
        }
        val k = kinds.at(mx, my)
        if (k >= 0) {
            unfocus()
            if (k == 0 && r.kind != WeaponRule.Kind.GROUP) {
                if (setting.setGroup(r, r.group)) {
                    say(BOW_DROPPED)
                }
            } else if (k == 1 && r.kind != WeaponRule.Kind.ITEM) {
                val held = Minecraft.getMinecraft().thePlayer?.getHeldItem()
                val pick = held ?: SWORD
                val id = Item.itemRegistry.getNameForObject(pick.getItem())
                if (setting.setItem(r, id?.toString() ?: "minecraft:diamond_sword", -1)) {
                    say(BOW_DROPPED)
                }
            } else if (k == 2 && r.kind != WeaponRule.Kind.NAME) {
                setting.setName(r, r.text ?: "")
                focus(name)
                name.text = r.text.orEmpty()
            }
            ModSounds.gui(Sfx.SELECT)
            return
        }
        val f = finishes.at(mx, my)
        if (f >= 0 && f < finishIds.size && module.library.get(r.weapon)?.isVanilla() == false) {
            setting.setFinish(r, finishIds[f])
            ModSounds.gui(Sfx.SELECT)
            return
        }
        when (r.kind) {
            WeaponRule.Kind.GROUP -> {
                val g = groups.at(mx, my)
                if (g >= 0) {
                    if (setting.setGroup(r, WeaponRule.Group.values()[g])) {
                        say(BOW_DROPPED)
                    }
                    ModSounds.gui(Sfx.SELECT)
                }
                return
            }
            WeaponRule.Kind.ITEM -> {
                if (search.contains(mx, my)) {
                    focus(search)
                    return
                }
                val d = damage.at(mx, my)
                if (d >= 0) {
                    val s = r.stack()
                    var value = r.damage
                    if (d == 0) {
                        value = -1
                    } else if (d == 1) {
                        value = if (r.damage >= 0) r.damage else s?.getItemDamage() ?: 0
                    } else if (d == 2 && r.damage > 0) {
                        value = r.damage - 1
                    } else if (d == 3 && r.damage >= 0) {
                        value = Math.min(Short.MAX_VALUE.toInt(), r.damage + 1)
                    }
                    setting.setItem(r, r.item, value)
                    ModSounds.gui(Sfx.CLICK)
                    return
                }
                val hovered = gridHover
                if (hovered != null && mx >= gridX && mx < gridX + gridCols.toFloat() * 21.0f && my >= gridY && my < gridY + 84.0f) {
                    val id = Item.itemRegistry.getNameForObject(hovered.getItem())
                    if (id != null) {
                        val value = if (hovered.getHasSubtypes()) hovered.getItemDamage() else -1
                        if (setting.setItem(r, id.toString(), value)) {
                            say(BOW_DROPPED)
                        }
                        ModSounds.gui(Sfx.SELECT)
                    }
                    return
                }
                unfocus()
                return
            }
            else -> Unit
        }
        if (name.contains(mx, my)) {
            focus(name)
            name.text = r.text.orEmpty()
        } else {
            unfocus()
        }
    }

    private fun focus(f: Field) {
        if (focused !== f) {
            ModSounds.gui(Sfx.CLICK)
        }
        focused = f
        search.focused = f === search
        name.focused = f === name
        f.caret = 0.0f
        f.all = false
    }

    private fun addRule() {
        val r: WeaponRule
        if (setting.get().size >= MAX) {
            ModSounds.gui(Sfx.ERROR)
            return
        }
        val mc = Minecraft.getMinecraft()
        val held = mc.thePlayer?.getHeldItem()
        if (held != null && setting.match(held) == null) {
            val id = Item.itemRegistry.getNameForObject(held.getItem())
            r = WeaponRule.item(id?.toString() ?: "minecraft:diamond_sword", if (held.getHasSubtypes()) held.getItemDamage() else -1, "vanilla")
            say("Added " + EnumChatFormatting.getTextWithoutFormattingCodes(held.getDisplayName()) + ": now Equip a weapon for it")
        } else {
            r = WeaponRule.name("", "vanilla")
            say("Added a rule: pick what it matches, then Equip a weapon")
        }
        setting.add(r)
        editing = r
        search.text = ""
        foundFor = null
        if (r.kind == WeaponRule.Kind.NAME) {
            name.text = ""
            focus(name)
        }
        ModSounds.gui(Sfx.CONFIRM)
    }

    private fun say(message: String) {
        status = message
        statusUntil = ClientClock.millis() + 3500L
    }

    override fun mouseDrag(mx: Float, my: Float) {
        if (dragging < 0) {
            return
        }
        val rules = setting.get()
        var to = dragging
        for (i in 0 until Math.min(rows, rules.size)) {
            if (!(my >= rowY[i]) || !(my < rowY[i] + 30.0f)) continue
            to = i
        }
        if (my < y + 26.0f) {
            to = 0
        }
        if (to != dragging) {
            setting.move(dragging, to)
            dragging = to
            ModSounds.gui(Sfx.SLIDER_TICK)
        }
    }

    override fun mouseUp(mx: Float, my: Float) {
        dragging = -1
    }

    override fun mouseWheel(mx: Float, my: Float, wheel: Int): Boolean {
        if (!(editing?.kind == WeaponRule.Kind.ITEM && mx >= gridX && mx < gridX + gridW && my >= gridY && my < gridY + 84.0f)) {
            return false
        }
        gridScroll -= wheel.toFloat() / 120.0f
        return true
    }

    override fun keyTyped(c: Char, key: Int): Boolean {
        val field = focused ?: return false
        val edited = editing ?: return false
        if (key == 1 || key == 28 || key == 156) {
            unfocus()
            return true
        }
        if (field.key(c, key) && focused === name && editing?.kind == WeaponRule.Kind.NAME) {
            setting.setText(edited, name.text)
        }
        return true
    }

    override val isFocused: Boolean
        get() = focused != null

    override fun unfocus() {
        focused = null
        search.focused = false
        name.focused = false
    }

    override fun tooltip(mx: Float, my: Float): String? {
        if (!contains(mx, my)) {
            return null
        }
        if (add.contains(mx, my)) {
            return "A new rule: for the item you hold if no rule covers it, else one to fill in"
        }
        val rules = setting.get()
        for (i in 0 until Math.min(rows, rules.size)) {
            if (my < rowY[i] || my >= rowY[i] + 30.0f - 4.0f) continue
            if (mx >= removeX()) {
                return "Remove this rule"
            }
            if (mx < x + 18.0f) {
                return "Drag to reorder: the first rule that matches wins"
            }
            if (mx >= targetX() && mx < targetEnd()) {
                return "What it matches: click to change it"
            }
            if (mx >= weaponX() - 18.0f) {
                return "The weapon it turns into: select a rule, then Equip a weapon card (click here to see this one's card)"
            }
            return if (i == setting.selected()) "The selected rule: a card's Equip changes its weapon" else "Select this rule"
        }
        val hovered = gridHover
        if (editing != null && hovered != null) {
            val id = Item.itemRegistry.getNameForObject(hovered.getItem())
            return EnumChatFormatting.getTextWithoutFormattingCodes(hovered.getDisplayName()) + "  (" + id + (if (hovered.getHasSubtypes()) ", damage " + hovered.getItemDamage() else "") + ")"
        }
        if (editing?.kind == WeaponRule.Kind.ITEM && damage.at(mx, my) >= 0) {
            return "Any damage value, or only one (colors of wool, potion kinds, custom items)"
        }
        return null
    }

    private class Field(val max: Int) {
        var text = ""
        var focused = false
        var all = false
        var caret = 0.0f
        var fx = 0.0f
        var fy = 0.0f
        var fw = 0.0f
        var focus = 0.0f

        fun layout(x: Float, y: Float, w: Float) {
            fx = x
            fy = y
            fw = w
        }

        fun contains(mx: Float, my: Float): Boolean {
            return mx >= fx && mx < fx + fw && my >= fy && my < fy + 18.0f
        }

        fun draw(placeholder: String, mx: Float, my: Float, dt: Float, accent: Int) {
            caret += dt
            focus = Easing.approach(focus, if (focused) 1.0f else 0.0f, 16.0f, dt)
            Ui.surface(fx, fy, fw, 18.0f, 6.0f, ColorUtil.lerp(Theme.SURFACE, Theme.SURFACE_HOVER, Math.max(focus, if (contains(mx, my)) 0.6f else 0.0f)))
            if (focus > 0.99f) {
                Ui.accentOutline(fx, fy, fw, 18.0f, 6.0f, 0.9f, accent)
            } else {
                Ui.outline(fx, fy, fw, 18.0f, 6.0f, 0.9f, ColorUtil.lerp(Theme.OUTLINE, accent or -0x1000000, focus))
            }
            if (text.isEmpty() && !focused) {
                Ui.textMiddle(Ui.ellipsize(placeholder, 8.4f, fw - 14.0f, false), fx + 7.0f, fy + 9.0f, 8.4f, Theme.TEXT_MUTED, false)
                return
            }
            var shown = text
            while (!shown.isEmpty() && Ui.width(shown, 8.8f) > fw - 16.0f) {
                shown = shown.substring(1)
            }
            if (all && focused && !text.isEmpty()) {
                Ui.roundRect(fx + 6.0f, fy + 3.5f, Ui.width(shown, 8.8f) + 2.0f, 11.0f, 2.0f, Theme.ACCENT_SELECTION)
            }
            Ui.textMiddle(shown, fx + 7.0f, fy + 9.0f, 8.8f, Theme.TEXT, false)
            if (focused && !all && caret % 1.0f < 0.55f) {
                Ui.rect(fx + 7.0f + Ui.width(shown, 8.8f) + 1.0f, fy + 4.0f, 0.8f, 10.0f, Theme.TEXT)
            }
        }

        fun key(c: Char, key: Int): Boolean {
            var add: String
            caret = 0.0f
            if (GuiScreen.isKeyComboCtrlA(key)) {
                all = !text.isEmpty()
                return false
            }
            if (key == 14) {
                text = if (all || text.isEmpty()) "" else text.substring(0, text.length - 1)
                all = false
                ModSounds.key()
                return true
            }
            if (GuiScreen.isKeyComboCtrlV(key)) {
                add = GuiScreen.getClipboardString()
            } else if (c >= ' ' && c != '\u007f' && c != '\u00a7') {
                add = c.toString()
            } else {
                return false
            }
            add = add.replace("\n", " ").replace("\r", "").replace("\u00a7", "")
            val next = (if (all) "" else text) + add
            text = if (next.length > max) next.substring(0, max) else next
            all = false
            ModSounds.key()
            return true
        }
    }

    companion object {
        private const val TITLE = 26.0f
        private const val ROW = 30.0f
        private const val CELL = 21.0f
        private const val GRID_ROWS = 4
        private const val MAX = 32
        private val SWORD = ItemStack(Items.diamond_sword)
        private val AXE = ItemStack(Items.diamond_axe)
        private val PICKAXE = ItemStack(Items.diamond_pickaxe)
        private val BOW = ItemStack(Items.bow)
        private val NAME_TAG = ItemStack(Items.name_tag)
        private val KIND_LABELS = arrayOf("Item Group", "Specific Item", "Name Contains")
        private val GROUP_LABELS = arrayOf(WeaponRule.Group.SWORDS.displayName, WeaponRule.Group.AXES.displayName, WeaponRule.Group.TOOLS.displayName, WeaponRule.Group.BOWS.displayName)
        private const val BOW_DROPPED = "Bows only replace bows: this rule is back to Vanilla"
        @JvmField var testEditor: String? = null
    }
}
