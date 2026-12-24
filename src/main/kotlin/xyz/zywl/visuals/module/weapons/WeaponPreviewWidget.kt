/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.weapons

import xyz.zywl.visuals.gui.Density
import xyz.zywl.visuals.gui.Theme
import xyz.zywl.visuals.gui.Ui
import xyz.zywl.visuals.gui.widget.ChipSlot
import xyz.zywl.visuals.gui.widget.Widget
import xyz.zywl.visuals.module.weapons.WeaponViews.Stage
import xyz.zywl.visuals.module.weapons.WeaponViews.Stance
import xyz.zywl.visuals.module.weapons.WeaponViews.Tab
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.sound.ModSounds
import xyz.zywl.visuals.sound.Sfx

internal class WeaponPreviewWidget(private val module: WeaponsModule) : Widget(), ChipSlot {
    private var reservedRight = 0.0f
    private var tabIcons = false
    private var shownName = ""
    private var fullName = ""
    private val tabs = ChipRow()
    private val buttons = ChipRow()
    private val tabLabels = arrayOf(Tab.FIRST_PERSON.label, Tab.THIRD_PERSON.label, Tab.MODEL.label)
    private val tabSelected = BooleanArray(3)
    private val actions = ArrayList<String>()
    private var buttonLabels = emptyArray<String>()
    private var buttonLit = BooleanArray(0)
    private var buttonOn = BooleanArray(0)
    private var dragButton = -1
    private var lastX = 0.0f
    private var lastY = 0.0f
    private var lastClick = 0L
    private var draggingSplit = false

    private fun stage(): Stage = module.stage

    private fun stageH(): Float = Math.round(Math.min(MAX_STAGE_H, w * 0.5625f)).toFloat()

    private fun stageY(): Float = y + HEAD

    private fun buildButtons(def: WeaponDef) {
        actions.clear()
        val labels = ArrayList<String>()
        val st = stage()
        val canDual = !def.twoHanded || def.dualHold != null
        when (st.tab) {
            Tab.FIRST_PERSON -> {
                actions.add("swing")
                labels.add("Swing")
                actions.add("block")
                labels.add(if (def.isBow) "Draw" else "Block")
                actions.add("draw")
                labels.add(if (def.isBow) "Equip" else "Draw")
                for (inspect in def.inspects) {
                    actions.add("inspect:$inspect")
                    labels.add(Inspects.displayName(inspect))
                }
                if (canDual) {
                    actions.add("dual")
                    labels.add("Dual Wield")
                }
            }
            Tab.THIRD_PERSON -> {
                for (stance in Stance.values()) {
                    actions.add("stance:${stance.name}")
                    labels.add(if (stance == Stance.BLOCK && def.isBow) "Draw" else stance.label)
                }
                if (!def.twoHanded) {
                    actions.add("dual")
                    labels.add("Dual Wield")
                }
            }
            else -> {
                actions.add("reset")
                labels.add("See It Whole")
            }
        }
        actions.add("compare")
        labels.add("Compare")
        buttonLabels = labels.toTypedArray()
        if (buttonLit.size != buttonLabels.size) {
            buttonLit = BooleanArray(buttonLabels.size)
            buttonOn = BooleanArray(buttonLabels.size)
        }
        for ((i, a) in actions.withIndex()) {
            buttonOn[i] = a != "compare" || !def.isVanilla
            buttonLit[i] = a == "block" && st.blocking || a == "dual" && st.dual ||
                a == "stance:${st.stance.name}" || a == "compare" && comparing(def)
        }
    }

    private fun comparing(def: WeaponDef): Boolean = stage().compare && !def.isVanilla

    private fun splitX(): Float = x + w * stage().split()

    private fun onSplit(mx: Float, my: Float): Boolean =
        comparing(module.selectedDef()) && onStage(mx, my) && Math.abs(mx - splitX()) <= Math.max(handleR(), 5.0f)

    override fun height(): Float {
        buildButtons(module.selectedDef())
        buttons.layout(x, stageY() + stageH() + 8.0f, w, buttonLabels, null)
        return HEAD + stageH() + 8.0f + buttons.height + 8.0f
    }

    override val isVisible: Boolean
        get() = !module.editing()

    override fun render(mx: Float, my: Float, dt: Float, accent: Int) {
        val def = module.selectedDef()
        val s = module.settingsOf(def)
        val st = stage()
        val modes = Tab.values()
        for (i in 0 until 3) tabSelected[i] = modes[i] == st.tab
        val reserve = if (reservedRight > 0.0f) reservedRight + 8.0f else 0.0f
        var labelsW = 0.0f
        for (label in tabLabels) labelsW += Ui.width(label, 8.8f) + 18.0f + 5.0f
        tabIcons = w - reserve - labelsW < MIN_NAME
        val tabsW = if (tabIcons) 93.0f else labelsW
        val tx = x + w - reserve - tabsW + 5.0f
        if (tabIcons) {
            tabs.layoutFixed(tx, y, 3, ICON_PILL)
        } else {
            tabs.layout(tx, y, tabsW, tabLabels, null)
        }
        tabs.draw(if (tabIcons) NO_LABELS else tabLabels, tabSelected, null, null, mx, my, dt, accent)
        if (tabIcons) {
            for (i in 0 until 3) {
                val over = mx >= tabs.cx[i] && mx < tabs.cx[i] + tabs.cw[i] && my >= tabs.cy[i] && my < tabs.cy[i] + 20.0f
                val c = if (tabSelected[i]) Theme.TEXT else ColorUtil.lerp(Theme.TEXT_DIM, Theme.TEXT, if (over) 1.0f else 0.0f)
                tabIcon(modes[i], tabs.cx[i] + 13.0f, tabs.cy[i] + 10.0f, c)
            }
        }
        val nameRoom = tx - 5.0f - 6.0f - x
        fullName = def.name
        shownName = Ui.ellipsize(def.name, 11.0f, nameRoom, true)
        Ui.textBold(shownName, x, y + 1.0f, 11.0f, Theme.TEXT)
        val what = def.categoryName() + " \u00b7 " + (if (def.twoHanded) "two-handed" else "one-handed") +
            if (def.isVanilla) " \u00b7 as your resource pack draws it" else ""
        Ui.text(Ui.ellipsize(what, 7.4f, nameRoom, false), x, y + 14.0f, 7.4f, Theme.TEXT_DIM)
        val sy = stageY()
        val sh = stageH()
        val tex = if (!Ui.clippedOut(x, sy, w, sh)) {
            module.views().drawPreview(st, def, s, Math.round(w * Ui.px), Math.round(sh * Ui.px), dt)
        } else -1
        if (tex > 0) {
            Ui.roundedImage(tex, x, sy, w, sh, RADIUS, 0.0f, 1.0f, 1.0f, 0.0f, -1)
            if (comparing(def)) drawSplit(sy, sh, accent)
        } else {
            Ui.gradientV(x, sy, w, sh, RADIUS, -13618113, -15592680)
            val msg = if (st.loading) "Loading ${def.name}\u2026" else module.previewProblem(def)
            if (msg != null) {
                Ui.textMiddle(msg, x + w / 2.0f - Ui.width(msg, 8.4f) / 2.0f, sy + sh / 2.0f, 8.4f, -855638017, false)
            }
        }
        Ui.outline(x, sy, w, sh, RADIUS, 0.8f, 0x24FFFFFF)
        val hint = when (st.tab) {
            Tab.THIRD_PERSON -> "Drag to orbit \u00b7 scroll to zoom"
            Tab.MODEL -> "Drag to turn \u00b7 scroll to zoom \u00b7 right-drag to move \u00b7 double-click: whole"
            else -> null
        }
        if (hint != null) {
            val hw = Ui.width(hint, 6.6f) + 12.0f
            Ui.roundRect(x + w - hw - 6.0f, sy + sh - 17.0f, hw, 12.0f, 6.0f, -1879048192)
            Ui.textMiddle(hint, x + w - hw, sy + sh - 11.0f, 6.6f, -855638017, false)
        }
        buildButtons(def)
        buttons.layout(x, sy + sh + 8.0f, w, buttonLabels, null)
        buttons.draw(buttonLabels, buttonLit, buttonOn, null, mx, my, dt, accent)
    }

    private fun drawSplit(sy: Float, sh: Float, accent: Int) {
        val st = stage()
        val sx = splitX()
        Ui.pushScissor(sx, sy, x + w - sx, sh)
        if (st.compareTexture > 0) {
            Ui.roundedImage(st.compareTexture, x, sy, w, sh, RADIUS, 0.0f, 1.0f, 1.0f, 0.0f, -1)
        } else {
            Ui.gradientV(x, sy, w, sh, RADIUS, -13618113, -15592680)
        }
        Ui.popScissor()
        val ts = Density.small()
        val loading = "Loading\u2026"
        if (st.compareTexture <= 0 && st.compareLoading && x + w - sx > Ui.width(loading, ts) + 16.0f) {
            Ui.textMiddle(loading, sx + (x + w - sx - Ui.width(loading, ts)) / 2.0f, sy + sh / 2.0f, ts, -6050627, false)
        }
        drawHandle(sx, sy, sh, if (draggingSplit) accent else -920584)
        val hr = handleR()
        Ui.registerControl(sx - hr, sy + sh / 2.0f - hr, hr * 2.0f, hr * 2.0f, "split")
        label("HD", x + 6.0f, sy + 6.0f)
        label("Pixelated", x + w - 6.0f - labelW("Pixelated"), sy + 6.0f)
    }

    private fun onStage(mx: Float, my: Float): Boolean =
        mx >= x && mx < x + w && my >= stageY() && my < stageY() + stageH()

    override fun reserveRight(width: Float) {
        reservedRight = width
    }

    override fun topRow(): FloatArray = floatArrayOf(y, 20.0f)

    override fun mouseDown(mx: Float, my: Float, button: Int): Boolean {
        if (!contains(mx, my)) return false
        val st = stage()
        if (button == 0) {
            val t = tabs.at(mx, my)
            if (t >= 0) {
                val tab = Tab.values()[t]
                if (st.tab != tab) {
                    st.tab = tab
                    ModSounds.gui(Sfx.SELECT)
                }
                return true
            }
            val b = buttons.at(mx, my)
            if (b in actions.indices) {
                if (buttonOn[b]) press(actions[b])
                return true
            }
            if (onSplit(mx, my)) {
                draggingSplit = true
                mouseDrag(mx, my)
                return true
            }
        }
        if (onStage(mx, my) && st.tab != Tab.FIRST_PERSON) {
            val now = System.currentTimeMillis()
            if (button == 0 && st.tab == Tab.MODEL && now - lastClick < DOUBLE_CLICK_MS) resetModelView(st)
            if (button == 0) lastClick = now
            dragButton = button
            lastX = mx
            lastY = my
            return true
        }
        if (onStage(mx, my) && button == 0) press("swing")
        return true
    }

    private fun press(action: String) {
        val st = stage()
        val def = module.selectedDef()
        val views = module.views()
        when {
            action == "swing" -> views.previewSwing(st, def)
            action == "block" -> st.blocking = !st.blocking
            action == "draw" -> views.previewDraw(st, def)
            action == "dual" -> st.dual = !st.dual
            action == "compare" -> st.compare = !st.compare
            action == "reset" -> resetModelView(st)
            action.startsWith("stance:") -> st.stance = Stance.valueOf(action.substring(7))
            action.startsWith("inspect:") && !views.previewInspect(st, def, action.substring(8)) -> {
                ModSounds.gui(Sfx.ERROR)
                return
            }
        }
        ModSounds.gui(Sfx.CLICK)
    }

    override fun mouseDrag(mx: Float, my: Float) {
        if (draggingSplit) {
            if (w > 0.0f) stage().split((mx - x) / w)
            return
        }
        if (dragButton < 0) return
        val st = stage()
        val dx = mx - lastX
        val dy = my - lastY
        lastX = mx
        lastY = my
        if (st.tab == Tab.THIRD_PERSON) {
            st.orbitYaw += dx * 0.8f
            st.orbitPitch = Math.max(-10.0f, Math.min(60.0f, st.orbitPitch + dy * 0.5f))
        } else if (st.tab == Tab.MODEL) {
            if (dragButton == 1) {
                val d = st.baseDistance / Math.max(0.5f, st.zoom)
                st.panX += dx / w * 2.0f * st.tanY * st.aspect * d
                st.panY -= dy / stageH() * 2.0f * st.tanY * d
            } else {
                st.yaw += dx * 0.7f
                st.pitch = Math.max(-89.0f, Math.min(89.0f, st.pitch + dy * 0.7f))
            }
        }
    }

    override fun mouseUp(mx: Float, my: Float) {
        dragButton = -1
        draggingSplit = false
    }

    override val isDragging: Boolean
        get() = draggingSplit

    override fun mouseWheel(mx: Float, my: Float, wheel: Int): Boolean {
        val st = stage()
        if (!onStage(mx, my) || st.tab == Tab.FIRST_PERSON) return false
        val steps = wheel / 120.0f
        if (st.tab == Tab.THIRD_PERSON) {
            st.distance = Math.max(1.6f, Math.min(7.0f, st.distance * Math.pow(0.88, steps.toDouble()).toFloat()))
            return true
        }
        val zoom = Math.max(0.6f, Math.min(10.0f, st.zoom * Math.pow(1.18, steps.toDouble()).toFloat()))
        val ndcX = (mx - x) / w * 2.0f - 1.0f
        val ndcY = 1.0f - (my - stageY()) / stageH() * 2.0f
        val d1 = st.baseDistance / st.zoom
        val d2 = st.baseDistance / zoom
        st.panX += ndcX * st.tanY * st.aspect * (d2 - d1)
        st.panY += ndcY * st.tanY * (d2 - d1)
        if (zoom <= 1.001f) {
            st.panX = 0.0f
            st.panY = 0.0f
        }
        st.zoom = zoom
        return true
    }

    override fun tooltip(mx: Float, my: Float): String? {
        if (!contains(mx, my)) return null
        val t = tabs.at(mx, my)
        if (t >= 0) {
            val name = if (tabIcons) tabLabels[t] + ": " else ""
            return name + when (Tab.values()[t]) {
                Tab.FIRST_PERSON -> "Your view model as the game draws it, idling (the buttons below play its moves)"
                Tab.THIRD_PERSON -> "Your skin holding it, as others see you"
                else -> "The weapon alone, to look at up close"
            }
        }
        if (shownName != fullName && my >= y && my < y + 13.0f && mx >= x && mx < x + Ui.widthBold(shownName, 11.0f)) {
            return fullName
        }
        val b = buttons.at(mx, my)
        if (b in actions.indices) {
            val a = actions[b]
            if (a == "swing") return "Plays a swing (the preview's: nothing is sent to the game)"
            val bow = module.selectedDef().isBow
            when {
                a == "block" -> return if (bow) {
                    "Draws the string as vanilla times it, and holds it (click again to loose)"
                } else "Holds the guard up (click again to lower it)"
                a == "draw" -> return if (bow) "Plays the equip: the bow swings up into the hold" else "Plays the draw"
                a == "stance:BLOCK" && bow -> return "Draws and looses, again and again"
                a == "dual" -> return "Shows it dual-wielded in the preview (the section's Dual Wield setting is under Hands)"
                a == "compare" -> return if (module.selectedDef().isVanilla) {
                    "Vanilla is your pack's item: it has no styles to compare"
                } else "Splits the preview: the weapon HD left of a line you can drag, Pixelated right of it"
                a.startsWith("inspect:") -> return "Plays this inspect"
            }
        }
        if (onSplit(mx, my)) return "Drag the line: HD on its left, Pixelated on its right"
        if (onStage(mx, my) && stage().tab == Tab.FIRST_PERSON) return "Click to swing"
        return null
    }

    companion object {
        private const val HEAD = 24.0f
        private const val MAX_STAGE_H = 250.0f
        private const val RADIUS = 8.0f
        private const val DOUBLE_CLICK_MS = 350L
        private const val ICON_PILL = 26.0f
        private const val MIN_NAME = 70.0f
        private val NO_LABELS = arrayOf("", "", "")

        private fun resetModelView(st: Stage) {
            st.yaw = 0.0f
            st.pitch = 0.0f
            st.zoom = 1.0f
            st.panX = 0.0f
            st.panY = 0.0f
        }

        private fun handleR(): Float = if (Density.compact()) 6.0f else 7.0f

        private fun drawHandle(sx: Float, sy: Float, sh: Float, color: Int) {
            Ui.rect(sx - 0.75f, sy, 1.5f, sh, -920584)
            val hr = handleR()
            Ui.circle(sx, sy + sh / 2.0f, hr + 1.0f, ColorUtil.withAlpha(Theme.PREVIEW_STAGE, 0.6f))
            Ui.circle(sx, sy + sh / 2.0f, hr, color)
        }

        @JvmStatic
        fun handleForColorCheck(cx: Float, cy: Float, h: Float, accent: Int): FloatArray {
            drawHandle(cx, cy - h / 2.0f, h, accent)
            return floatArrayOf(cx - 1.0f, cy - 1.0f, 2.0f, 2.0f)
        }

        private fun labelW(s: String): Float = Ui.width(s, Density.small()) + 12.0f

        private fun label(s: String, lx: Float, ly: Float) {
            val h = if (Density.compact()) 14.0f else 16.0f
            Ui.roundRect(lx, ly, labelW(s), h, h / 2.0f, ColorUtil.withAlpha(Theme.PREVIEW_STAGE, 0.7f))
            Ui.textMiddle(s, lx + 6.0f, ly + h / 2.0f, Density.small(), -920584, false)
        }

        private fun tabIcon(tab: Tab, cx: Float, cy: Float, c: Int) {
            val t = 1.0f
            when (tab) {
                Tab.FIRST_PERSON -> {
                    Ui.arc(cx, cy + 4.0f, 6.0f, t, 310.0f, 100.0f, true, c)
                    Ui.arc(cx, cy - 4.0f, 6.0f, t, 130.0f, 100.0f, true, c)
                    Ui.circle(cx, cy, 1.7f, c)
                }
                Tab.THIRD_PERSON -> {
                    Ui.circle(cx, cy - 2.6f, 2.1f, c)
                    Ui.arc(cx, cy + 5.2f, 4.6f, t, 270.0f, 180.0f, true, c)
                }
                Tab.MODEL -> {
                    val r = 4.6f
                    val hx = r * 0.866f
                    val hy = r * 0.5f
                    Ui.line(cx, cy - r, cx + hx, cy - hy, t, true, c)
                    Ui.line(cx + hx, cy - hy, cx + hx, cy + hy, t, true, c)
                    Ui.line(cx + hx, cy + hy, cx, cy + r, t, true, c)
                    Ui.line(cx, cy + r, cx - hx, cy + hy, t, true, c)
                    Ui.line(cx - hx, cy + hy, cx - hx, cy - hy, t, true, c)
                    Ui.line(cx - hx, cy - hy, cx, cy - r, t, true, c)
                    Ui.line(cx, cy, cx, cy + r, t, true, c)
                    Ui.line(cx, cy, cx - hx, cy - hy, t, true, c)
                    Ui.line(cx, cy, cx + hx, cy - hy, t, true, c)
                }
            }
        }
    }
}
