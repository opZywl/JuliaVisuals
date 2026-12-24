/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.weapons

import java.util.Locale
import net.minecraft.init.Items
import net.minecraft.item.ItemStack
import xyz.zywl.visuals.gui.Density
import xyz.zywl.visuals.gui.Theme
import xyz.zywl.visuals.gui.Ui
import xyz.zywl.visuals.gui.widget.Pill
import xyz.zywl.visuals.gui.widget.Widget
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.sound.ModSounds
import xyz.zywl.visuals.sound.Sfx

internal class WheelSlotsWidget(
    private val module: WeaponsModule,
    private val setting: WheelSlotsSetting,
) : Widget() {
    private val add = Pill()
    private val rowY = FloatArray(MAX)
    private val rowHover = FloatArray(MAX)
    private var rows = 0
    private var editing = -1
    private var editorY = 0.0f
    private var dragging = -1
    private val weapons = ChipRow()
    private val finishes = ChipRow()
    private val weaponIds = ArrayList<String>()
    private val finishIds = ArrayList<String?>()
    private var weaponLabels = emptyArray<String>()
    private var finishLabels = emptyArray<String>()
    private var weaponLit = BooleanArray(0)
    private var finishLit = BooleanArray(0)

    private fun pageStarts(index: Int): Boolean {
        val per = module.wheel.perPage()
        return index > 0 && index % per == 0
    }

    override fun height(): Float {
        val slots = setting.get()
        if (editing >= slots.size) editing = -1
        var h = TITLE + (if (slots.isEmpty()) 20.0f else 0.0f)
        for (i in 0 until Math.min(MAX, slots.size)) {
            h += row() + (if (pageStarts(i)) pageLine() else 0.0f)
            if (i == editing) h += editorHeight() + 6.0f
        }
        return h + 4.0f
    }

    private fun editorHeight(): Float {
        layoutEditor(x + 10.0f, 0.0f, w - 20.0f)
        return 22.0f + weapons.height + 8.0f + (if (finishLabels.isNotEmpty()) 14.0f + finishes.height + 8.0f else 0.0f)
    }

    override val isVisible: Boolean
        get() = setting.isVisible

    private fun removeX(): Float = x + w - 18.0f

    override fun render(mx: Float, my: Float, dt: Float, accent: Int) {
        WeaponsModule.itemsAsThemselves = true
        try {
            draw(mx, my, dt, accent)
        } finally {
            WeaponsModule.itemsAsThemselves = false
        }
    }

    private fun draw(mx: Float, my: Float, dt: Float, accent: Int) {
        val slots = setting.get()
        val ts = Density.text()
        Ui.textMiddle(setting.label, x, y + 10.0f, ts, Theme.TEXT, false)
        val nw = Ui.width(setting.label, ts)
        val label = "Add"
        add.layout(x + w - (Ui.width(label, 8.8f) + 20.0f), y, label)
        add.draw(label, mx, my, dt, accent, true, slots.size < MAX)
        val hint = slots.size.toString() + " \u00b7 clockwise from the top \u00b7 drag to reorder"
        val room = add.x - x - nw - 18.0f
        if (room > 40.0f) {
            Ui.textMiddle(Ui.ellipsize(hint, Density.small(), room, false), x + nw + 8.0f, y + 10.0f, Density.small(), Theme.TEXT_MUTED, false)
        }
        var ry = y + TITLE
        rows = Math.min(MAX, slots.size)
        if (slots.isEmpty()) {
            Ui.text("No slots: Add puts weapons on the wheel.", x, ry + 3.0f, 8.2f, Theme.TEXT_MUTED)
        }
        for (i in 0 until rows) {
            if (pageStarts(i)) {
                val page = i / module.wheel.perPage() + 1
                val p = "Page " + page
                val pw = Ui.width(p, 7.2f)
                Ui.rect(x, ry + pageLine() / 2.0f, w / 2.0f - pw / 2.0f - 6.0f, 0.8f, Theme.OUTLINE)
                Ui.textMiddle(p, x + w / 2.0f - pw / 2.0f, ry + pageLine() / 2.0f, 7.2f, Theme.TEXT_MUTED, false)
                Ui.rect(x + w / 2.0f + pw / 2.0f + 6.0f, ry + pageLine() / 2.0f, w / 2.0f - pw / 2.0f - 6.0f, 0.8f, Theme.OUTLINE)
                ry += pageLine()
            }
            rowY[i] = ry
            drawRow(slots[i], i, ry, mx, my, dt, accent)
            ry += row()
            if (i == editing) {
                editorY = ry
                drawEditor(ry, mx, my, dt, accent)
                ry += editorHeight() + 6.0f
            }
        }
    }

    private fun drawRow(slot: WheelSlotsSetting.Slot, i: Int, ry: Float, mx: Float, my: Float, dt: Float, accent: Int) {
        val rh = row() - 4.0f
        val over = mx >= x && mx < x + w && my >= ry && my < ry + rh
        rowHover[i] = Easing.approach(rowHover[i], if (over) 1.0f else 0.0f, 16.0f, dt)
        val open = i == editing
        if (open || dragging == i) {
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
        val per = module.wheel.perPage()
        val num = (i % per + 1).toString()
        Ui.textMiddle(num, x + 22.0f, cy, 7.4f, Theme.TEXT_MUTED, false)
        val ix = x + 34.0f
        val d = module.library.get(slot.weapon)
        val icon = Math.min(18.0f, rh - 2.0f)
        if (d == null) {
            Ui.circle(ix + icon / 2.0f, cy, icon * 0.35f, Theme.PILL)
        } else if (d.isVanilla()) {
            Ui.item(SWORD, ix + (icon - 16.0f) / 2.0f, cy - 8.0f, 16.0f)
        } else {
            val uv = module.iconOf(d, slot.finishOrNull())
            if (uv != null) {
                Ui.image(uv[0].toInt(), ix, cy - icon / 2.0f, icon, icon, uv[1], uv[2], uv[3], uv[4], -1)
            } else {
                Ui.circle(ix + icon / 2.0f, cy, icon * 0.35f, Theme.PILL)
            }
        }
        val name = if (d == null) "Missing: " + slot.weapon else d.name
        val f = slot.finishOrNull()
        val finish = if (d == null || d.isVanilla()) null else (f?.displayName ?: "its own finish")
        val tx = ix + icon + 8.0f
        val end = removeX() - 10.0f
        val size = if (Density.compact()) 8.6f else 9.0f
        val shown = Ui.ellipsize(name, size, end - tx, true)
        Ui.textMiddle(shown, tx, cy, size, if (d == null) Theme.DANGER else Theme.TEXT, true)
        if (finish != null) {
            val fx = tx + Ui.widthBold(shown, size) + 7.0f
            if (end - fx > 30.0f) {
                Ui.textMiddle(
                    Ui.ellipsize("\u00b7 " + finish, Density.small(), end - fx, false),
                    fx, cy, Density.small(), if (f != null) Theme.TEXT_DIM else Theme.TEXT_MUTED, false,
                )
            }
        }
        val overRemove = over && mx >= removeX()
        Ui.textMiddle("\u00d7", removeX() + 5.0f, cy - 0.5f, 9.4f, if (overRemove) Theme.DANGER else Theme.TEXT_MUTED, false)
    }

    private fun layoutEditor(ex: Float, ey: Float, ew: Float) {
        val slots = setting.get()
        if (editing !in slots.indices) {
            weaponLabels = emptyArray()
            finishLabels = emptyArray()
            return
        }
        val slot = slots[editing]
        weaponIds.clear()
        val labels = ArrayList<String>()
        for (d in module.library.all()) {
            if (weaponIds.size >= 47) break
            weaponIds.add(d.id)
            labels.add(d.name)
        }
        weaponLabels = labels.toTypedArray()
        weaponLit = BooleanArray(weaponLabels.size)
        for (i in weaponIds.indices) {
            weaponLit[i] = weaponIds[i] == slot.weapon
        }
        weapons.layout(ex, ey + 8.0f + 14.0f, ew, weaponLabels, null)
        finishIds.clear()
        val d = module.library.get(slot.weapon)
        if (d == null || d.isVanilla()) {
            finishLabels = emptyArray()
            finishLit = BooleanArray(0)
            return
        }
        val fl = ArrayList<String>()
        finishIds.add(null)
        fl.add("The Weapon's Own")
        for (s in d.finishes) {
            val fin = WeaponOptions.Finish.of(s)
            if (fin == null || fin == WeaponOptions.Finish.CUSTOM) continue
            val id = fin.name.lowercase(Locale.ROOT)
            if (finishIds.contains(id)) continue
            finishIds.add(id)
            fl.add(fin.displayName)
        }
        finishLabels = fl.toTypedArray()
        finishLit = BooleanArray(finishLabels.size)
        for (i in finishIds.indices) {
            val id = finishIds[i]
            finishLit[i] = if (id == null) slot.finish == null else id.equals(slot.finish, ignoreCase = true)
        }
        finishes.layout(ex, ey + 8.0f + 14.0f + weapons.height + 8.0f + 14.0f, ew, finishLabels, null)
    }

    private fun drawEditor(ey: Float, mx: Float, my: Float, dt: Float, accent: Int) {
        val ex = x + 10.0f
        val ew = w - 20.0f
        layoutEditor(ex, ey, ew)
        val eh = editorHeight()
        layoutEditor(ex, ey, ew)
        Ui.roundRect(x + 4.0f, ey - 2.0f, w - 8.0f, eh, 7.0f, ColorUtil.mulAlpha(Theme.SURFACE, 0.7f))
        Ui.outline(x + 4.0f, ey - 2.0f, w - 8.0f, eh, 7.0f, 0.8f, Theme.OUTLINE)
        Ui.text("Weapon", ex, ey + 8.0f, 7.8f, Theme.TEXT_DIM)
        weapons.draw(weaponLabels, weaponLit, null, null, mx, my, dt, accent)
        if (finishLabels.isNotEmpty()) {
            Ui.text("Finish", ex, ey + 8.0f + 14.0f + weapons.height + 8.0f, 7.8f, Theme.TEXT_DIM)
            finishes.draw(finishLabels, finishLit, null, null, mx, my, dt, accent)
        }
    }

    override fun mouseDown(mx: Float, my: Float, button: Int): Boolean {
        if (!contains(mx, my)) return false
        val slots = setting.get()
        if (button == 0 && add.contains(mx, my)) {
            if (slots.size >= MAX) {
                ModSounds.gui(Sfx.ERROR)
                return true
            }
            setting.add(WheelSlotsSetting.Slot(module.selected(), null))
            editing = setting.size() - 1
            ModSounds.gui(Sfx.CONFIRM)
            return true
        }
        for (i in 0 until Math.min(rows, slots.size)) {
            if (my < rowY[i] || my >= rowY[i] + row() - 4.0f) continue
            if (button != 0) return true
            if (mx >= removeX()) {
                setting.remove(i)
                if (editing == i) {
                    editing = -1
                } else if (editing > i) {
                    --editing
                }
                ModSounds.gui(Sfx.CLICK)
                return true
            }
            if (mx < x + 18.0f) {
                dragging = i
                ModSounds.gui(Sfx.SELECT)
                return true
            }
            editing = if (editing == i) -1 else i
            ModSounds.gui(if (editing >= 0) Sfx.DROPDOWN else Sfx.CLICK)
            return true
        }
        if (editing in slots.indices && my >= editorY && my < editorY + editorHeight() && button == 0) {
            layoutEditor(x + 10.0f, editorY, w - 20.0f)
            val slot = slots[editing]
            val k = weapons.at(mx, my)
            if (k in weaponIds.indices) {
                val weapon = weaponIds[k]
                var finish = slot.finish
                val d = module.library.get(weapon)
                if (finish != null && (d == null || d.isVanilla() || !d.finishes.contains(finish.lowercase(Locale.ROOT)))) {
                    finish = null
                }
                setting.set(editing, WheelSlotsSetting.Slot(weapon, finish))
                ModSounds.gui(Sfx.SELECT)
                return true
            }
            val f = finishes.at(mx, my)
            if (f in finishIds.indices) {
                setting.set(editing, WheelSlotsSetting.Slot(slot.weapon, finishIds[f]))
                ModSounds.gui(Sfx.SELECT)
                return true
            }
        }
        return true
    }

    override fun mouseDrag(mx: Float, my: Float) {
        if (dragging < 0) return
        val slots = setting.get()
        var to = dragging
        for (i in 0 until Math.min(rows, slots.size)) {
            if (my >= rowY[i] && my < rowY[i] + row()) to = i
        }
        if (my < y + TITLE) to = 0
        if (to != dragging) {
            if (editing == dragging) editing = to
            setting.move(dragging, to)
            dragging = to
            ModSounds.gui(Sfx.SLIDER_TICK)
        }
    }

    override fun mouseUp(mx: Float, my: Float) {
        dragging = -1
    }

    override fun tooltip(mx: Float, my: Float): String? {
        if (!contains(mx, my)) return null
        if (add.contains(mx, my)) {
            return "A new slot at the end: the weapon whose card is selected (click it to change its weapon and finish)"
        }
        for (i in 0 until Math.min(rows, setting.size())) {
            if (my < rowY[i] || my >= rowY[i] + row() - 4.0f) continue
            if (mx >= removeX()) return "Remove this slot"
            if (mx < x + 18.0f) return "Drag to move it round the wheel"
            return if (i == editing) "Close its weapon and finish" else "Change its weapon and finish"
        }
        return null
    }

    @JvmName("editForTest")
    internal fun editForTest(index: Int) {
        editing = index
    }

    private companion object {
        const val TITLE = 24.0f
        const val MAX = 48
        val SWORD = ItemStack(Items.diamond_sword)

        fun row(): Float = if (Density.compact()) 22.0f else 28.0f

        fun pageLine(): Float = 14.0f
    }
}
