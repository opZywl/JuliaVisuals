/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.ui

import java.util.Locale
import net.minecraft.client.gui.GuiScreen
import net.minecraft.client.gui.ScaledResolution
import net.minecraft.client.renderer.GlStateManager
import net.minecraft.entity.player.EntityPlayer
import org.lwjgl.input.Mouse
import xyz.zywl.visuals.core.ClientClock
import xyz.zywl.visuals.core.Core
import xyz.zywl.visuals.gui.Theme
import xyz.zywl.visuals.gui.Ui
import xyz.zywl.visuals.gui.ZywlScreen
import xyz.zywl.visuals.hook.GlRecovery
import xyz.zywl.visuals.hud.HudEditor
import xyz.zywl.visuals.module.ui.chat.ChatElement
import xyz.zywl.visuals.module.ui.itemhud.ItemHudElement
import xyz.zywl.visuals.module.ui.scoreboard.ScoreboardElement
import xyz.zywl.visuals.module.watermark.WaterMarkModule
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.SliderSetting
import xyz.zywl.visuals.sound.ModSounds
import xyz.zywl.visuals.sound.Sfx

class MoveHudScreen(private val ui: UiModule, private val fromMenu: Boolean, private val menuParent: GuiScreen?) : GuiScreen(), HudEditor {
    private val targets: List<Target> = listOf(
        ScoreboardTarget(ui.scoreboard()),
        ChatTarget(ui.chat()),
        ItemHudTarget(ui.itemHud()),
        BarsTarget(ui.itemHud()),
        IslandTarget(waterMark())
    )
    private var hover: Target? = null
    private var drag: Target? = null
    private var grabX = 0.0f
    private var grabY = 0.0f
    private var ghostX = 0.0f
    private var ghostY = 0.0f
    private var ghostW = 0.0f
    private var ghostH = 0.0f
    private var nearest: WaterMarkModule.Anchor? = null
    private var guideX = Float.NaN
    private var guideY = Float.NaN
    private var resizing: Target? = null
    private var resizeTop = false
    private var resizeRight = false
    private var fixLeft = 0.0f
    private var fixBottom = 0.0f
    private var hoverEdge = 0
    private var sf = 2.0f
    private var sw = 1.0f
    private var sh = 1.0f
    private var mp = 1.0f
    private var lastNanos = 0L
    private var appear = 0.0f
    private var panelA = 1.0f
    private var doneHover = 0.0f
    private var doneX = 0.0f
    private var doneY = 0.0f
    private var opened = false
    private var testMouse: FloatArray? = null
    private var bestD = 0.0f
    private var bestLine = 0.0f
    private var testFree = false

    override fun isDragging(element: Any?): Boolean {
        val t = drag ?: return false
        return t.element() === element
    }

    override fun initGui() {
        if (!opened) {
            opened = true
            ModSounds.gui(Sfx.GUI_OPEN)
        }
    }

    override fun doesGuiPauseGame(): Boolean = false

    override fun onGuiClosed() {
        drag = null
        Core.instance!!.config!!.saveIfDirty()
    }

    private fun done() {
        if (fromMenu) {
            mc.displayGuiScreen(ZywlScreen(menuParent))
        } else {
            ModSounds.gui(Sfx.GUI_CLOSE)
            mc.displayGuiScreen(null)
        }
    }

    protected override fun keyTyped(typedChar: Char, keyCode: Int) {
        if (keyCode == 1) done()
    }

    override fun handleMouseInput() {
        try {
            mouseInput()
        } catch (failure: Throwable) {
            screenFailed(failure)
        }
    }

    private fun mouseInput() {
        readScreen()
        val button = Mouse.getEventButton()
        val down = Mouse.getEventButtonState()
        val wheel = Mouse.getEventDWheel()
        val gx = Mouse.getEventX().toFloat() / sf
        val gy = (mc.displayHeight - Mouse.getEventY() - 1).toFloat() / sf
        if (wheel != 0) scroll(gx, gy, if (wheel > 0) 1 else -1)
        if (button == 0) {
            if (down) press(gx, gy) else release()
        } else if (button == 1 && down) {
            rightPress(gx, gy)
        }
    }

    private fun readScreen() {
        val res = ScaledResolution(mc)
        sf = res.scaleFactor.toFloat()
        sw = res.getScaledWidth_double().toFloat()
        sh = res.getScaledHeight_double().toFloat()
        mp = Math.max(0.75f, Math.min(mc.displayHeight.toFloat() / 580.0f, mc.displayWidth.toFloat() / 900.0f))
    }

    private fun targetAt(gx: Float, gy: Float): Target? {
        var best: Target? = null
        var bestArea = Float.MAX_VALUE
        for (t in targets) {
            val b = t.live() ?: continue
            val pad = 2.0f
            if (gx >= b[0] - pad && gx <= b[0] + b[2] + pad && gy >= b[1] - pad && gy <= b[1] + b[3] + pad) {
                val area = b[2] * b[3]
                if (area < bestArea) {
                    bestArea = area
                    best = t
                }
            }
        }
        return best
    }

    private fun overDone(gx: Float, gy: Float): Boolean {
        val x = gx * sf / mp
        val y = gy * sf / mp
        return panelA > 0.5f && x >= doneX && x <= doneX + DONE_W && y >= doneY && y <= doneY + DONE_H
    }

    private fun edgeAt(t: Target?, gx: Float, gy: Float): Int {
        val b = if (t == null || !t.resizable()) null else t.live()
        if (b == null) return 0
        val reach = EDGE_PIXELS / sf
        val inX = gx >= b[0] - reach && gx <= b[0] + b[2] + reach
        val inY = gy >= b[1] - reach && gy <= b[1] + b[3] + reach
        val top = inX && Math.abs(gy - b[1]) <= reach
        val right = inY && Math.abs(gx - (b[0] + b[2])) <= reach
        return (if (top) 1 else 0) or (if (right) 2 else 0)
    }

    private fun edgeTarget(gx: Float, gy: Float): Target? =
        targets.firstOrNull { edgeAt(it, gx, gy) != 0 }

    private fun press(gx: Float, gy: Float) {
        if (overDone(gx, gy)) {
            done()
            return
        }
        val edged = edgeTarget(gx, gy)
        if (edged != null) {
            val b = edged.bounds()
            val edge = edgeAt(edged, gx, gy)
            resizing = edged
            resizeTop = (edge and 1) != 0
            resizeRight = (edge and 2) != 0
            fixLeft = b!![0]
            fixBottom = b[1] + b[3]
            return
        }
        val t = targetAt(gx, gy) ?: return
        val b = t.bounds() ?: return
        drag = t
        grabX = gx - b[0]
        grabY = gy - b[1]
        ghostX = b[0]
        ghostY = b[1]
        ghostW = b[2]
        ghostH = b[3]
        nearest = if (t.island()) waterMark().islandAnchor() else null
    }

    private fun release() {
        if (resizing != null) {
            resizing = null
            ModSounds.gui(Sfx.SLIDER_RELEASE)
            return
        }
        val t = drag ?: return
        val anchor = nearest
        if (t.island() && anchor != null) {
            val wm = waterMark()
            if (wm.islandAnchor() != anchor) wm.setIslandAnchor(anchor)
        }
        drag = null
        nearest = null
        guideY = Float.NaN
        guideX = Float.NaN
        ModSounds.gui(Sfx.SLIDER_RELEASE)
    }

    private fun rightPress(gx: Float, gy: Float) {
        if (drag != null || resizing != null) return
        val t = targetAt(gx, gy) ?: return
        t.reset()
        ModSounds.gui(Sfx.CLICK)
    }

    private fun scroll(gx: Float, gy: Float, notches: Int) {
        val t = drag ?: targetAt(gx, gy) ?: return
        val s = t.size()
        val before = s.get()
        s.set(before + notches.toDouble() * s.step)
        if (s.get() != before) ModSounds.gui(Sfx.SLIDER_TICK)
    }

    private fun resizeTo(gx: Float, gy: Float) {
        val t = resizing ?: return
        val b = t.bounds()
        if (b == null || t.unavailable() != null) {
            resizing = null
            return
        }
        val w = if (resizeRight) Math.max(8.0f, gx - fixLeft) else b[2]
        val h = if (resizeTop) Math.max(8.0f, fixBottom - gy) else b[3]
        t.resize(fixLeft, fixBottom, w, h, resizeRight, resizeTop)
    }

    private fun dragTo(gx: Float, gy: Float) {
        val t = drag ?: return
        val b = t.bounds()
        if (b == null || t.unavailable() != null) {
            drag = null
            guideY = Float.NaN
            guideX = Float.NaN
            return
        }
        val w = b[2]
        val h = b[3]
        var x = if (t.vertical()) b[0] else gx - grabX
        var y = gy - grabY
        x = clamp(x, 0.0f, sw - w)
        y = clamp(y, 0.0f, sh - h)
        guideY = Float.NaN
        guideX = Float.NaN
        if (!GuiScreen.isShiftKeyDown() && !testFree) {
            if (!t.vertical()) x = snap(x, w, true)
            y = snap(y, h, false)
        }
        if (t.island()) {
            ghostX = x
            ghostY = y
            ghostW = w
            ghostH = h
            nearest = nearestPlace(x + w / 2.0f, y + h / 2.0f)
        } else {
            t.move(x, y, w, h)
        }
    }

    private fun consider(at: Float, line: Float) {
        val d = line - at
        if (Math.abs(d) < Math.abs(bestD)) {
            bestD = d
            bestLine = line
        }
    }

    private fun snap(pos: Float, size: Float, x: Boolean): Float {
        val screen = if (x) sw else sh
        bestD = Float.MAX_VALUE
        bestLine = Float.NaN
        consider(pos, 0.0f)
        consider(pos + size / 2.0f, screen / 2.0f)
        consider(pos + size, screen)
        for (t in targets) {
            if (t === drag) continue
            val b = t.live() ?: continue
            val start = if (x) b[0] else b[1]
            val length = if (x) b[2] else b[3]
            for (mine in 0 until 3) {
                val at = pos + size * mine.toFloat() / 2.0f
                consider(at, start)
                consider(at, start + length / 2.0f)
                consider(at, start + length)
            }
        }
        if (Math.abs(bestD) <= SNAP_PIXELS / sf) {
            if (x) guideX = bestLine else guideY = bestLine
            return clamp(pos + bestD, 0.0f, screen - size)
        }
        return pos
    }

    private fun nearestPlace(cx: Float, cy: Float): WaterMarkModule.Anchor? {
        val wm = waterMark()
        var best: WaterMarkModule.Anchor? = null
        var distance = Float.MAX_VALUE
        for (a in WaterMarkModule.Anchor.values()) {
            val r = wm.islandBoundsAt(a) ?: continue
            val dx = r[0] + r[2] / 2.0f - cx
            val dy = r[1] + r[3] / 2.0f - cy
            val d = dx * dx + dy * dy
            if (d < distance) {
                distance = d
                best = a
            }
        }
        return best
    }

    override fun drawScreen(mouseX: Int, mouseY: Int, partialTicks: Float) {
        try {
            drawContents()
        } catch (failure: Throwable) {
            screenFailed(failure)
        }
    }

    private fun screenFailed(failure: Throwable) {
        GlRecovery.afterFailure()
        Core.LOG.error("Move HUD hit an error and closed", failure)
        Core.chat("Move HUD hit an error and closed. The details are in the game log.")
        mc.displayGuiScreen(null)
    }

    private fun drawContents() {
        val now = ClientClock.nanos()
        val dt = if (lastNanos == 0L) 0.0f else Math.min(0.1f, (now - lastNanos).toFloat() / 1.0E9f)
        lastNanos = now
        readScreen()
        val pointer = testMouse
        val gx = pointer?.get(0) ?: (Mouse.getX().toFloat() / sf)
        val gy = pointer?.get(1) ?: ((mc.displayHeight - Mouse.getY() - 1).toFloat() / sf)
        if (resizing != null) {
            resizeTo(gx, gy)
        } else if (drag != null) {
            dragTo(gx, gy)
        }
        val edged = if (resizing != null || drag != null) null else edgeTarget(gx, gy)
        hoverEdge = if (resizing != null) {
            (if (resizeTop) 1 else 0) or (if (resizeRight) 2 else 0)
        } else {
            if (edged != null) edgeAt(edged, gx, gy) else 0
        }
        hover = resizing ?: drag ?: edged ?: targetAt(gx, gy)
        appear = Easing.approach(appear, 1.0f, 7.0f, dt)
        Ui.ensureFonts()
        val accent = waterMark().lookAccent(ColorSetting.clock()) or OPAQUE
        Theme.apply(Core.instance!!.theme.get(), accent)
        val savedPx = Ui.px
        val savedOffset = Ui.offsetY
        val k = mp / sf
        GlStateManager.pushMatrix()
        GlStateManager.scale(k, k, 1.0f)
        GlStateManager.disableLighting()
        GlStateManager.disableDepth()
        GlStateManager.disableAlpha()
        GlStateManager.enableBlend()
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 771)
        GlStateManager.enableTexture2D()
        GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f)
        Ui.px = mp
        Ui.offsetY = 0.0f
        Ui.beginFrame()
        Ui.pushAlpha(Easing.outCubic(appear))
        try {
            draw(dt, accent, gx, gy)
        } finally {
            Ui.popAlpha()
            Ui.endFrame()
            Ui.px = savedPx
            Ui.offsetY = savedOffset
            GlStateManager.popMatrix()
            GlStateManager.enableAlpha()
            GlStateManager.enableDepth()
            GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0)
            GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f)
        }
    }

    private fun draw(dt: Float, accent: Int, gx: Float, gy: Float) {
        val u = sf / mp
        val vw = mc.displayWidth.toFloat() / mp
        val vh = mc.displayHeight.toFloat() / mp
        val line = 1.0f / mp
        if (drag != null) {
            val faint = ColorUtil.withAlpha(0xFFFFFF, 0.12f)
            Ui.rect(sw / 2.0f * u - line / 2.0f, 0.0f, line, vh, faint)
            Ui.rect(0.0f, sh / 2.0f * u - line / 2.0f, vw, line, faint)
        }
        if (!guideX.isNaN()) Ui.rect(clamp(guideX * u - line / 2.0f, 0.0f, vw - line), 0.0f, line, vh, accent or OPAQUE)
        if (!guideY.isNaN()) Ui.rect(0.0f, clamp(guideY * u - line / 2.0f, 0.0f, vh - line), vw, line, accent or OPAQUE)
        if (drag?.island() == true) {
            val wm = waterMark()
            for (a in WaterMarkModule.Anchor.values()) {
                val r = wm.islandBoundsAt(a) ?: continue
                val near = a == nearest
                val rr = r[3] * u / 2.0f
                Ui.roundRect(r[0] * u, r[1] * u, r[2] * u, r[3] * u, rr, ColorUtil.withAlpha(accent, if (near) 0.22f else 0.05f))
                Ui.outline(
                    r[0] * u, r[1] * u, r[2] * u, r[3] * u, rr, line,
                    if (near) accent or OPAQUE else ColorUtil.withAlpha(0xFFFFFF, 0.35f)
                )
            }
        }
        for (t in targets) {
            if (t !== hover) element(t, dt, accent, u)
        }
        hover?.let { element(it, dt, accent, u) }
        panel(dt, accent, gx * u, gy * u, vw, vh)
    }

    private fun element(t: Target, dt: Float, accent: Int, u: Float) {
        val lit = t === hover
        t.hoverT = Easing.approach(t.hoverT, if (lit) 1.0f else 0.0f, 14.0f, dt)
        var b = t.live() ?: return
        if (t === drag && t.island()) b = floatArrayOf(ghostX, ghostY, ghostW, ghostH)
        val pad = 2.0f
        val x = b[0] * u - pad
        val y = b[1] * u - pad
        val w = b[2] * u + pad * 2.0f
        val h = b[3] * u + pad * 2.0f
        val r = if (t.island()) h / 2.0f else 4.0f
        val e = t.hoverT
        Ui.roundRect(x, y, w, h, r, ColorUtil.withAlpha(accent, 0.07f + 0.11f * e))
        Ui.outline(x, y, w, h, r, 1.0f / mp, ColorUtil.lerp(ColorUtil.withAlpha(0xFFFFFF, 0.55f), accent or OPAQUE, e))
        if (t.resizable() && e > 0.01f) handles(x, y, w, h, accent, e, if (lit) hoverEdge else 0)
        val note = t.note()
        val sizing = t === resizing || lit && hoverEdge != 0
        val size = if (sizing && t.sizeNote() != null) t.sizeNote() else "${Math.round(t.size().get() * 100.0)}%"
        val text = t.name + (if (note != null) " ($note)" else "") + " · " + size +
            (if (t.vertical() && lit) " · up and down" else "")
        val vw = mc.displayWidth.toFloat() / mp
        val vh = mc.displayHeight.toFloat() / mp
        val lw = Ui.width(text, LABEL_SIZE) + 12.0f
        val lx = clamp(x, 2.0f, vw - lw - 2.0f)
        var ly = y - LABEL_H - 3.0f
        if (ly < 2.0f) {
            ly = y + h + 3.0f
            if (ly + LABEL_H > vh - 2.0f) ly = y + 3.0f
        }
        val bg = ColorUtil.lerp(-804121056, ColorUtil.withAlpha(ColorUtil.lerp(-15591904, accent, 0.35f), 0.92f), e)
        Ui.roundRect(lx, ly, lw, LABEL_H, 6.5f, bg)
        Ui.textMiddle(text, lx + 6.0f, ly + 6.5f, LABEL_SIZE, -1, false)
    }

    private fun handles(x: Float, y: Float, w: Float, h: Float, accent: Int, e: Float, edges: Int) {
        val len = Math.min(18.0f, Math.min(w, h) * 0.4f)
        val th = 3.0f
        val arm = Math.min(9.0f, Math.min(w, h) * 0.25f)
        val on = accent or OPAQUE
        val off = ColorUtil.withAlpha(0xFFFFFF, 0.85f)
        Ui.roundRect(x + w / 2.0f - len / 2.0f, y - th / 2.0f, len, th, th / 2.0f, ColorUtil.mulAlpha(if (edges == 1) on else off, e))
        Ui.roundRect(x + w - th / 2.0f, y + h / 2.0f - len / 2.0f, th, len, th / 2.0f, ColorUtil.mulAlpha(if (edges == 2) on else off, e))
        val c = ColorUtil.mulAlpha(if (edges == 3) on else off, e)
        Ui.roundRect(x + w - arm, y - th / 2.0f, arm + th / 2.0f, th, th / 2.0f, c)
        Ui.roundRect(x + w - th / 2.0f, y - th / 2.0f, th, arm + th / 2.0f, th / 2.0f, c)
    }

    private fun panel(dt: Float, accent: Int, mx: Float, my: Float, vw: Float, vh: Float) {
        val off = ArrayList<String>()
        for (t in targets) {
            val why = t.unavailable()
            if (why != null) {
                off.add("${t.name} ($why)")
            } else if (t.bounds() == null) {
                off.add("${t.name} (not showing)")
            }
        }
        val hint1 = "Drag to move · Scroll to resize · Right-click to reset"
        val hint2 = "Shift: move freely · Drag the chat's top or right edge to size it"
        val offLine = if (off.isEmpty()) null else "Not here: " + off.joinToString(" · ")
        val ph = 92.0f + (if (offLine != null) 13.0f else 0.0f)
        val px0 = (vw - PANEL_W) / 2.0f
        val py0 = (vh - ph) / 2.0f
        panelA = Easing.approach(panelA, if (drag != null) 0.18f else 1.0f, 10.0f, dt)
        Ui.pushAlpha(panelA)
        try {
            val light = Theme.LIGHT
            val fill = if (light) -185075461 else -300673249
            val text = if (light) -15065820 else -854792
            val dim = if (light) -10854288 else -5656643
            Ui.shadow(px0, py0 + 6.0f, PANEL_W, ph, 12.0f, 22.0f, if (light) 0x30000000 else 0x70000000)
            Ui.roundRect(px0, py0, PANEL_W, ph, 12.0f, fill)
            Ui.outline(px0, py0, PANEL_W, ph, 12.0f, 1.0f / mp, if (light) 0x22000000 else 0x26FFFFFF)
            val cx = px0 + 150.0f
            val title = "Move HUD"
            Ui.textMiddle(title, cx - Ui.widthBold(title, 11.0f) / 2.0f, py0 + 16.0f, 11.0f, text, true)
            Ui.textMiddle(hint1, cx - Ui.width(hint1, 7.6f) / 2.0f, py0 + 34.0f, 7.6f, dim, false)
            Ui.textMiddle(hint2, cx - Ui.width(hint2, 7.2f) / 2.0f, py0 + 46.0f, 7.2f, ColorUtil.withAlpha(dim, 0.8f), false)
            if (offLine != null) {
                val shown = Ui.ellipsize(offLine, 7.2f, 276.0f, false)
                Ui.textMiddle(shown, cx - Ui.width(shown, 7.2f) / 2.0f, py0 + 59.0f, 7.2f, ColorUtil.withAlpha(dim, 0.8f), false)
            }
            doneX = cx - 37.0f
            doneY = py0 + ph - DONE_H - 12.0f
            val over = panelA > 0.5f && mx >= doneX && mx <= doneX + DONE_W && my >= doneY && my <= doneY + DONE_H
            doneHover = Easing.approach(doneHover, if (over) 1.0f else 0.0f, 16.0f, dt)
            Ui.roundRect(doneX, doneY, DONE_W, DONE_H, 10.0f, ColorUtil.lerp(accent or OPAQUE, Theme.hover(accent), doneHover))
            val done = "Done"
            Ui.textMiddle(done, cx - Ui.widthBold(done, 8.6f) / 2.0f, doneY + 10.0f, 8.6f, -1, true)
        } finally {
            Ui.popAlpha()
        }
    }

    private fun target(id: String): Target {
        for (t in targets) {
            if (t.key == id || (id == "island" && t.island())) return t
        }
        throw IllegalArgumentException("no Move HUD element $id")
    }

    fun pressForTest(id: String, fx: Float, fy: Float): String {
        readScreen()
        val t = target(id)
        val b = t.live() ?: return "$id: not shown (${t.unavailable()})"
        val gx = b[0] + b[2] * fx
        val gy = b[1] + b[3] * fy
        testMouse = floatArrayOf(gx, gy)
        press(gx, gy)
        return "$id: pressed at ${fmt(gx)}, ${fmt(gy)}" + if (drag === t) " (dragging)" else " (NOT dragging)"
    }

    fun moveToForTest(xs: String, ys: String, free: Boolean) {
        val mouse = testMouse ?: return
        val t = drag ?: return
        readScreen()
        val b = t.bounds() ?: return
        val x = place(xs, sw, b[2])
        val y = place(ys, sh, b[3])
        mouse[0] = x + grabX
        mouse[1] = y + grabY
        testFree = free
    }

    fun releaseForTest() {
        release()
        parkForTest()
        testFree = false
    }

    fun parkForTest() {
        testMouse = floatArrayOf(1.0f, 1.0f)
    }

    fun resizeForTest(id: String, edge: String, dx: Float, dy: Float): String {
        readScreen()
        val t = target(id)
        val b = t.live() ?: return "$id: not shown (${t.unavailable()})"
        val gx = if (edge == "top") b[0] + b[2] / 2.0f else b[0] + b[2]
        val gy = if (edge == "right") b[1] + b[3] / 2.0f else b[1]
        val before = "${fmt(b[2])} x ${fmt(b[3])} (${t.sizeNote()})"
        testMouse = floatArrayOf(gx, gy)
        press(gx, gy)
        if (resizing !== t) {
            parkForTest()
            return "$id: its $edge edge didn't take the press (FAIL)"
        }
        val grabbed = (if (resizeTop) "top" else "") + (if (resizeTop && resizeRight) "+" else "") + (if (resizeRight) "right" else "")
        val w = if (resizeRight) Math.max(8.0f, gx + dx - fixLeft) else b[2]
        val h = if (resizeTop) Math.max(8.0f, fixBottom - (gy + dy)) else b[3]
        val a = t.resize(fixLeft, fixBottom, w, h, resizeRight, resizeTop)
        release()
        parkForTest()
        return "$id $edge (grabbed $grabbed) by ${fmt(dx)}, ${fmt(dy)}: $before -> ${fmt(a!![2])} x ${fmt(a[3])} (${t.sizeNote()}), " +
            "bottom-left ${fmt(b[0])}, ${fmt(b[1] + b[3])} -> ${fmt(a[0])}, ${fmt(a[1] + a[3])}"
    }

    fun scrollForTest(id: String, notches: Int) {
        val b = target(id).live() ?: return
        scroll(b[0] + b[2] / 2.0f, b[1] + b[3] / 2.0f, notches)
    }

    fun resetForTest(id: String) {
        target(id).reset()
    }

    fun doneForTest() {
        done()
    }

    fun stateForTest(): String {
        readScreen()
        val sb = StringBuilder("screen ${fmt(sw)} x ${fmt(sh)} (scale ${sf.toInt()})")
        for (t in targets) {
            sb.append("; ").append(t.name).append(": ")
            val why = t.unavailable()
            val b = t.bounds()
            if (why != null) {
                sb.append("not here (").append(why).append(")")
                continue
            }
            if (b == null) {
                sb.append("not showing")
                continue
            }
            sb.append(fmt(b[0])).append(", ").append(fmt(b[1])).append(" ").append(fmt(b[2])).append(" x ").append(fmt(b[3]))
                .append(" at ").append(Math.round(t.size().get() * 100.0)).append("%")
        }
        sb.append("; island at ").append(waterMark().islandAnchor())
        sb.append("; guides ").append(if (guideX.isNaN()) "-" else fmt(guideX)).append(" / ")
            .append(if (guideY.isNaN()) "-" else fmt(guideY))
        return sb.toString()
    }

    private abstract class Target(val name: String, val key: String = name.lowercase(Locale.ROOT).replace(" ", "")) {
        var hoverT = 0.0f

        abstract fun element(): Any
        abstract fun unavailable(): String?
        abstract fun bounds(): FloatArray?
        abstract fun size(): SliderSetting
        abstract fun move(x: Float, y: Float, w: Float, h: Float)
        abstract fun reset()

        open fun vertical(): Boolean = false
        open fun island(): Boolean = false
        open fun note(): String? = null
        open fun resizable(): Boolean = false
        open fun resize(left: Float, bottom: Float, w: Float, h: Float, changeW: Boolean, changeH: Boolean): FloatArray? = bounds()
        open fun sizeNote(): String? = null

        fun live(): FloatArray? = if (unavailable() == null) bounds() else null
    }

    private inner class ScoreboardTarget(private val e: ScoreboardElement) : Target("Scoreboard") {
        override fun element(): Any = e

        override fun unavailable(): String? {
            if (!e.on()) return "off"
            if (ScoreboardElement.labyModDraws()) return "LabyMod's Scoreboard widget draws it"
            return if (e.notice() != null) "vanilla here" else null
        }

        override fun bounds(): FloatArray? = e.boundsGui()

        override fun size(): SliderSetting = e.scaleSetting()

        override fun move(x: Float, y: Float, w: Float, h: Float) {
            e.placeGui(x, y, w, h, sw, sh)
        }

        override fun reset() {
            e.resetPlace()
        }

        override fun note(): String? = if (e.showingSample()) "sample" else null
    }

    private inner class ChatTarget(private val e: ChatElement) : Target("Chat") {
        override fun element(): Any = e

        override fun unavailable(): String? {
            if (!e.on()) return "off"
            if (!ui.chatMovable()) return if (LabyCompat.advancedChat()) "LabyMod's Advanced Chat draws it" else "vanilla here"
            if (mc.gameSettings.chatVisibility == EntityPlayer.EnumChatVisibility.HIDDEN) return "hidden in Chat Settings"
            return null
        }

        override fun bounds(): FloatArray? = e.boundsGui()

        override fun size(): SliderSetting = e.scaleSetting()

        override fun move(x: Float, y: Float, w: Float, h: Float) {
            e.placeGui(x, y, w, h, sw, sh)
        }

        override fun reset() {
            e.resetPlace()
        }

        override fun resizable(): Boolean = true

        override fun resize(left: Float, bottom: Float, w: Float, h: Float, changeW: Boolean, changeH: Boolean): FloatArray? =
            e.resizeGui(left, bottom, w, h, changeW, changeH, sw, sh)

        override fun sizeNote(): String? = e.sizeLabel()
    }

    private inner class ItemHudTarget(private val e: ItemHudElement) : Target("Hotbar", "itemhud") {
        override fun element(): Any = e

        override fun unavailable(): String? {
            if (!e.on()) return "off"
            return if (mc.thePlayer?.isSpectator() == true) "vanilla while spectating" else null
        }

        override fun bounds(): FloatArray? = e.boundsGui()

        override fun size(): SliderSetting = e.scaleSetting()

        override fun move(x: Float, y: Float, w: Float, h: Float) {
            e.placeGui(y, h, sw, sh)
        }

        override fun reset() {
            e.resetPlace()
        }

        override fun vertical(): Boolean = true
    }

    private inner class BarsTarget(private val e: ItemHudElement) : Target("Hearts & Hunger", "bars") {
        private val handle = Any()

        override fun element(): Any = handle

        override fun unavailable(): String? = if (e.on()) e.barsMissing() else "off"

        override fun bounds(): FloatArray? = e.barsBoundsGui()

        override fun size(): SliderSetting = e.barsScaleSetting()

        override fun move(x: Float, y: Float, w: Float, h: Float) {
            e.placeBarsGui(x, y, w, h, sw, sh)
        }

        override fun reset() {
            e.resetBarsPlace()
        }

        override fun note(): String? = if (e.barsOnHotbar()) "on the hotbar" else null
    }

    private class IslandTarget(private val wm: WaterMarkModule) : Target("WaterMark") {
        override fun element(): Any = wm

        override fun unavailable(): String? = if (wm.isEnabled) null else "off"

        override fun bounds(): FloatArray? = wm.islandBounds()

        override fun size(): SliderSetting = wm.islandScale()

        override fun move(x: Float, y: Float, w: Float, h: Float) = Unit

        override fun reset() {
            wm.resetIslandPlace()
        }

        override fun island(): Boolean = true
    }

    private companion object {
        const val SNAP_PIXELS = 8.0f
        const val LABEL_SIZE = 7.5f
        const val LABEL_H = 13.0f
        const val PANEL_W = 300.0f
        const val DONE_W = 74.0f
        const val DONE_H = 20.0f
        const val EDGE_PIXELS = 6.0f
        const val OPAQUE = -0x1000000

        fun waterMark(): WaterMarkModule = Core.instance!!.waterMark!!

        fun clamp(v: Float, lo: Float, hi: Float): Float = if (hi < lo) lo else Math.max(lo, Math.min(hi, v))

        fun place(v: String, screen: Float, size: Float): Float {
            if (v == "c") return (screen - size) / 2.0f
            val f = java.lang.Float.parseFloat(v)
            return if (f < 0.0f || v.startsWith("-")) screen + f - size else f
        }

        fun fmt(v: Float): String = String.format(Locale.ROOT, "%.1f", v)
    }
}
