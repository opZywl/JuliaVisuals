/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.watermark

import java.util.Locale
import xyz.zywl.visuals.core.ClientClock
import xyz.zywl.visuals.core.Core
import xyz.zywl.visuals.core.GameClock
import xyz.zywl.visuals.gui.ZywlScreen
import xyz.zywl.visuals.gui.Ui
import xyz.zywl.visuals.gui.UiProbe
import xyz.zywl.visuals.hud.HudEditor
import xyz.zywl.visuals.hud.HudGlint
import xyz.zywl.visuals.hud.HudPanel
import xyz.zywl.visuals.module.ui.UiHooks
import xyz.zywl.visuals.module.watermark.music.MusicCard
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.sound.ModSounds
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiScreen
import net.minecraft.client.renderer.GlStateManager
import net.minecraft.entity.boss.BossStatus
import org.lwjgl.input.Mouse
import org.lwjgl.opengl.GL11

internal class IslandRenderer(private val wm: WaterMarkModule) {
    private val d = IslandDraw()
    private val s = IslandStyle()
    private val settings: SettingsView
    private val modules: ModulesPanel
    private val card: MusicCard
    private var panel: IslandPanel
    private val hover = IslandItem.Hit()
    private var lastNanos = 0L
    private var idleFrame = -1L
    private var idleNanos = 0L
    private var dt = 0.0f
    private var p = 1.0f
    private var cachedSf = 0
    private var sfWidth = 0
    private var sfHeight = 0
    private var sfScale = 0
    private var sfUnicode = false
    private var vis = 0.0f
    private var shownAnchor: WaterMarkModule.Anchor? = null
    private var fromAnchor: WaterMarkModule.Anchor? = null
    private var align = WaterMarkModule.Anchor.TOP_CENTER
    private var moveT = 1.0f
    private val avoidTop = Spring()
    private val avoidBottom = Spring()
    private var layer: Any = NORMAL
    private var oldLayer: Any? = null
    private var mix = 1.0f
    private val middle = Spring()
    private var locked = true
    private var narrow = false
    private var capsule: WaterMarkModule.Notice? = null
    private var capsuleA = 0.0f
    private val grow = Spring()
    private var panelWanted = false
    private var rowsStarted = false
    private var barFade = 1.0f
    private var panelHeaderA = 0.0f
    private var panelRowsA = 0.0f
    private var panelRowsT = -1.0f
    private var grownFrom = 0.0f
    private var barPillW = 0.0f
    private var pillX = 0.0f
    private var barX = 0.0f
    private var pillY = 0.0f
    private var pillW = 0.0f
    private var pillH = 0.0f
    private var cy = 0.0f
    private var fvBlock = 0.0f
    private var middleX = 0.0f
    private var middleW = 0.0f
    private var gearX = 0.0f
    private var normalW = 0.0f
    private var settingsW = 0.0f
    private var layerX = 0.0f
    private var capX = 0.0f
    private var capY = 0.0f
    private var capW = 0.0f
    private var capH = 0.0f
    private var laidOut = false
    private var screenX = 0.0f
    private var screenY = 0.0f
    private var screenW = 0.0f
    private var screenH = 0.0f
    private var screenPillW = 0.0f
    private var screenPillH = 0.0f
    private var screenAtMs = 0L
    private var interactiveUntilMs = 0L
    private var interactiveNow = false
    private var hoverA = 0.0f
    private var hx = 0.0f
    private var hy = 0.0f
    private var hw = 0.0f
    private var hh = 0.0f
    private var lastMx = Float.NaN
    private var lastMy = Float.NaN
    private var lastProbeMs = 0L
    private var tooltip: String? = null
    private var tooltipTime = 0.0f
    private var pressedOnIsland = false
    private var glDepth = false
    private var glCull = false
    private var glBlend = false
    private var glAlpha = false
    private var glLighting = false
    private var glShade = 0
    private var glSrcRgb = 0
    private var glDstRgb = 0
    private var glSrcA = 0
    private var glDstA = 0
    private var costMs = -1.0f
    private var costShownMs = 0L
    private var costText: String? = null
    private var previewX = 0.0f
    private var previewY = 0.0f
    private var previewU = 0.0f
    @JvmField
    var roomForTest = Float.NaN
    @JvmField
    var panelSwitchColor = 0

    init {
        settings = SettingsView(wm)
        modules = ModulesPanel(wm)
        card = MusicCard(wm.music, wm.music.view)
        panel = modules
        grow.snap(0.0f)
    }

    fun draw(): IslandDraw {
        return d
    }

    fun settingsView(): SettingsView {
        return settings
    }

    fun modulesPanel(): ModulesPanel {
        return modules
    }

    private fun cardOpen(): Boolean {
        return panel === card && (panelWanted || grow.value > 0.02f)
    }

    private fun panelShowing(): Boolean {
        return panelWanted && grow.value >= 0.98f && panelHeaderA >= 0.5f
    }

    fun isInteractive(): Boolean {
        return ClientClock.millis() < interactiveUntilMs
    }

    fun renderHud() {
        val mc = Minecraft.getMinecraft()
        val screen = mc.currentScreen
        val chat = ChatDetect.isChat(screen)
        val editor = HudEditor.`is`(screen)
        if (screen != null && !chat && !editor && wm.showInMenus.get()) return
        val want = when {
            chat || editor -> true
            screen != null -> false
            else -> !(wm.hideF3.get() && mc.gameSettings.showDebugInfo || wm.hideTab.get() && tabListShown(mc))
        }
        if (!want && vis <= 0.002f) {
            idle(ClientClock.nanos())
            return
        }
        render(true, chat, want)
    }

    fun renderOverScreen(screen: GuiScreen?) {
        if (screen == null || screen is ZywlScreen || HudEditor.`is`(screen)) {
            return
        }
        if (ChatDetect.isChat(screen)) {
            if (tooltip != null && tooltipTime >= TOOLTIP_DELAY && laidOut) {
                drawTooltipPass()
            }
            return
        }
        if (wm.showInMenus.get()) {
            render(false, false, true)
        }
    }

    fun mouseInput(screen: GuiScreen?): Boolean {
        val button = Mouse.getEventButton()
        if (button < 0) {
            val wheel = Mouse.getEventDWheel()
            if (wheel != 0 && panelWanted && ChatDetect.isChat(screen) && laidOut) {
                val mc = Minecraft.getMinecraft()
                val mx = Mouse.getEventX() / p
                val my = (mc.displayHeight - Mouse.getEventY() - 1) / p
                if (onIsland(mx, my)) {
                    panel.wheel(wheel)
                    lastProbeMs = 0L
                    return true
                }
            }
            return false
        }
        if (!Mouse.getEventButtonState()) {
            if (pressedOnIsland) {
                pressedOnIsland = false
                return true
            }
            return false
        }
        if (!ChatDetect.isChat(screen) || !laidOut || vis < 0.5f || moveT < 1.0f) return false

        val mc = Minecraft.getMinecraft()
        val mx = Mouse.getEventX() / p
        val my = (mc.displayHeight - Mouse.getEventY() - 1) / p
        if (!onIsland(mx, my)) {
            if (wm.isModulesRowOpen()) {
                wm.openModulesRow(false)
                pressedOnIsland = true
                return true
            }
            wm.openPlayer(false)
            return false
        }
        pressedOnIsland = true
        if (button == 0) {
            val h = IslandItem.Hit()
            if (hitTest(mx, my, h) && h.clickable) {
                click(h, mx, my)
                lastProbeMs = 0L
            }
        }
        return true
    }

    fun renderPreview(x: Float, y: Float, w: Float, h: Float, mx: Float, my: Float) {
        val mc = Minecraft.getMinecraft()
        if (minimized(mc)) {
            idle(ClientClock.nanos())
            return
        }
        wm.ensureTicked()
        tick(ClientClock.nanos())
        p = mc.displayHeight / 1080.0f * wm.scale.getFloat()
        val u = p / Ui.px
        val over = mx >= x && mx < x + w && my >= y && my < y + h

        if (over) {
            interactiveUntilMs = ClientClock.millis() + 400L
        }
        interactiveNow = over
        d.place(x, y, u, u)
        update(0.0f, 0.0f)
        val fit = Math.min(1.0f, Math.min((w - 28.0f) / Math.max(1.0f, pillW * u), (h - 8.0f) / Math.max(1.0f, pillH * u)))
        val uu = u * fit
        val boxW = w / uu
        val boxH = h / uu
        val a = wm.anchor.get()
        val px0 = if (a.isLeft()) 14.0f / uu else if (a.isRight()) boxW - 14.0f / uu - pillW else (boxW - pillW) / 2.0f
        val py0 = (boxH - pillH) / 2.0f
        previewX = x
        previewY = y
        previewU = uu
        d.place(x, y, uu, u)
        d.setOuterAlpha(Ui.alpha())
        align = a
        place(px0, py0)
        probeHover(if (over) (mx - x) / uu else Float.NaN, if (over) (my - y) / uu else Float.NaN, mix >= 1.0f)
        paint(1.0f, 0.0f)
    }

    fun previewClick(mx: Float, my: Float): Boolean {
        if (!laidOut || previewU <= 0.0f) {
            return false
        }
        val ix = (mx - previewX) / previewU
        val iy = (my - previewY) / previewU
        if (!onIsland(ix, iy)) {
            return false
        }
        val h = IslandItem.Hit()
        if (hitTest(ix, iy, h) && h.clickable) {
            click(h, ix, iy)
            lastProbeMs = 0L
        }
        return true
    }

    fun previewTooltip(): String? {
        return tooltip
    }

    private fun minimized(mc: Minecraft): Boolean {
        return mc.displayWidth < 160 || mc.displayHeight < 120
    }

    private fun render(hud: Boolean, chat: Boolean, want: Boolean) {
        val start = System.nanoTime()
        val now = ClientClock.nanos()
        val mc = Minecraft.getMinecraft()
        if (minimized(mc)) {
            idle(now)
            return
        }
        tick(now)
        p = mc.displayHeight / 1080.0f * wm.scale.getFloat()
        if (p <= 0.0f) {
            return
        }
        if (chat) {
            interactiveUntilMs = ClientClock.millis() + 400L
        }
        interactiveNow = chat
        vis = Easing.approach(vis, if (want) 1.0f else 0.0f, 16.666666f, dt)
        if (!want && vis < 0.002f) {
            vis = 0.0f
            return
        }
        val sf = scaleFactor(mc)
        val savedPx = Ui.px
        val savedOffset = Ui.offsetY
        Ui.ensureFonts()
        GlStateManager.pushMatrix()
        GlStateManager.scale((p / sf), (p / sf), 1.0f)
        saveGl()
        setupGl()
        Ui.px = p
        Ui.offsetY = 0.0f
        Ui.beginFrame()
        try {
            var slide: Float
            val moveA: Float
            val sw = mc.displayWidth / p
            val sh = mc.displayHeight / p
            d.place(0.0f, 0.0f, 1.0f)
            update(sw, sh)
            positionOnScreen(mc, sw, sh, hud && mc.theWorld != null, chat, sf)
            val ready = vis >= 0.5f && moveT >= 1.0f && mix >= 1.0f

            if (chat) {
                probeHover(Mouse.getX() / p, (mc.displayHeight - Mouse.getY() - 1) / p, ready)
            } else {
                probeHover(Float.NaN, Float.NaN, false)
            }
            if (moveT < 0.5f) {
                moveA = 1.0f - Easing.outCubic(moveT * 2.0f)
                slide = -10.0f * Easing.inCubic(moveT * 2.0f)
            } else {
                moveA = Easing.outCubic((moveT - 0.5f) * 2.0f)
                slide = -10.0f * (1.0f - moveA)
            }
            if (align.isBottom()) {
                slide = -slide
            }
            val probe = chat && IslandCheck.measuring() && ready

            if (probe) {
                UiProbe.begin()
            }
            paint(vis * moveA, slide)
            if (probe) {
                UiProbe.end()
                IslandCheck.measured(UiProbe.items())
            }
        } finally {
            Ui.endFrame()
            restoreGl()
            GlStateManager.popMatrix()
            Ui.px = savedPx
            Ui.offsetY = savedOffset
        }
        val ms = (System.nanoTime() - start).toFloat() / 1000000.0f
        costMs = if (costMs < 0.0f) ms else costMs + (ms - costMs) * 0.05f
    }

    private fun tick(now: Long) {
        if (idleFrame >= 0L && idleFrame != GameClock.frame() && idleNanos > lastNanos) {
            lastNanos = idleNanos
        }
        dt = if (lastNanos == 0L) 0.0f else Math.min(0.1f, Math.max(0.0f, (now - lastNanos).toFloat() / 1.0E9f))
        lastNanos = now
    }

    private fun idle(now: Long) {
        idleFrame = GameClock.frame()
        idleNanos = now
    }

    private fun scaleFactor(mc: Minecraft): Float {
        val unicode = mc.isUnicode()
        if (mc.displayWidth != sfWidth || mc.displayHeight != sfHeight || mc.gameSettings.guiScale != sfScale || unicode != sfUnicode || cachedSf == 0) {
            sfWidth = mc.displayWidth
            sfHeight = mc.displayHeight
            sfScale = mc.gameSettings.guiScale
            sfUnicode = unicode
            val limit = if (sfScale == 0) 1000 else sfScale
            var f = 1
            while (f < limit && sfWidth / (f + 1) >= 320 && sfHeight / (f + 1) >= 240) f++
            if (unicode && f % 2 != 0 && f != 1) f--
            cachedSf = f
        }
        return cachedSf.toFloat()
    }

    private fun tabListShown(mc: Minecraft): Boolean {
        if (!mc.gameSettings.keyBindPlayerList.isKeyDown() || mc.thePlayer == null || mc.theWorld == null) {
            return false
        }
        return !mc.isIntegratedServerRunning() || mc.thePlayer.sendQueue.getPlayerInfoMap().size > 1 || mc.theWorld.getScoreboard().getObjectiveInDisplaySlot(0) != null
    }

    private fun saveGl() {
        glDepth = GL11.glIsEnabled(GL11.GL_DEPTH_TEST)
        glCull = GL11.glIsEnabled(GL11.GL_CULL_FACE)
        glBlend = GL11.glIsEnabled(GL11.GL_BLEND)
        glAlpha = GL11.glIsEnabled(GL11.GL_ALPHA_TEST)
        glLighting = GL11.glIsEnabled(GL11.GL_LIGHTING)
        glShade = GL11.glGetInteger(GL11.GL_SHADE_MODEL)
        glSrcRgb = GL11.glGetInteger(32969)
        glDstRgb = GL11.glGetInteger(32968)
        glSrcA = GL11.glGetInteger(32971)
        glDstA = GL11.glGetInteger(32970)
    }

    private fun setupGl() {
        GlStateManager.disableLighting()
        GlStateManager.disableDepth()
        GlStateManager.disableCull()
        GlStateManager.disableAlpha()
        GlStateManager.enableBlend()
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 771)
        GlStateManager.enableTexture2D()
        GlStateManager.shadeModel(GL11.GL_SMOOTH)
        GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f)
    }

    private fun restoreGl() {
        GlStateManager.shadeModel(glShade)
        GlStateManager.tryBlendFuncSeparate(glSrcRgb, glDstRgb, glSrcA, glDstA)
        if (glBlend) {
            GlStateManager.enableBlend()
        } else {
            GlStateManager.disableBlend()
        }
        if (glAlpha) {
            GlStateManager.enableAlpha()
        } else {
            GlStateManager.disableAlpha()
        }
        if (glDepth) {
            GlStateManager.enableDepth()
        } else {
            GlStateManager.disableDepth()
        }
        if (glCull) {
            GlStateManager.enableCull()
        } else {
            GlStateManager.disableCull()
        }
        if (glLighting) {
            GlStateManager.enableLighting()
        }
        GlStateManager.enableTexture2D()
        GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f)
    }

    private fun update(sw: Float, sh: Float) {
        val nowMs = ClientClock.millis()
        val speed = wm.speed.getFloat()
        val omega = OMEGA * speed
        s.size(wm.fontSize.getFloat())
        val time = ColorSetting.clock()
        s.colors(Core.instance!!.theme.get(), wm.accentNow(time), wm.opacity.getFloat(), dt)
        s.palette(wm.accent, wm.gradientsAcross(), time)
        val presenceRate = 3.0f / (0.22f / speed)
        val fv = wm.fv
        fv.frame(dt, d, s)
        fvBlock = fv.lead(s) + fv.measure(d, s) + s.pad
        val gear: IslandItem = wm.gear
        val gearWanted = wm.isShown(gear)
        gear.frame(dt, d, s)
        gear.width.update(if (gearWanted) s.pad + gear.measure(d, s) + s.pad else 0.0f, omega, dt)
        gear.presence = Easing.approach(gear.presence, if (gearWanted) 1.0f else 0.0f, presenceRate, dt)
        if (!gearWanted && wm.isSettingsViewOpen()) {
            wm.closeSettingsView()
        }
        val items = wm.middleItems()
        val quick = wm.isSettingsViewOpen()
        var sum = 0.0f
        for (i in items.indices) {
            val item = items[i]
            if (!quick || !item.inBarKnown) {
                item.inBar = wm.isShown(item)
                item.inBarKnown = true
            }
            val visible = item.inBar && item.available()
            if (!visible && item.presence <= 0.001f && item.width.value <= 0.01f) {
                item.presence = 0.0f
                item.width.snap(0.0f)
                item.resetHeld()
                continue
            }
            item.frame(dt, d, s)
            val full = s.pad + item.measure(d, s) + s.pad
            item.full = full
            val target = if (visible) item.settle(full, nowMs) else 0.0f
            if (!item.width.isStarted()) {
                item.width.snap(0.0f)
            }
            item.width.update(target, omega, dt)
            if (item.width.value < 0.0f) item.width.value = 0.0f
            item.presence = Easing.approach(item.presence, if (visible) 1.0f else 0.0f, presenceRate, dt)
            sum += item.width.value
        }
        normalW = sum
        val notice = wm.notice(nowMs)
        val settingsOpen = wm.isSettingsViewOpen()
        val busy = settingsOpen || cardOpen()
        val want = if (settingsOpen) SETTINGS else if (busy) NORMAL else notice ?: NORMAL
        if (busy && notice != null) capsule = notice
        capsuleA = Easing.approach(capsuleA, if (busy && notice != null) 1.0f else 0.0f, 14.0f, dt)
        if (capsuleA < 0.01f && (!busy || notice == null)) capsule = null
        if (want !== layer) {
            oldLayer = layer
            layer = want
            mix = 0.0f
            locked = false
        }
        mix = Math.min(1.0f, mix + dt / (CROSSFADE / speed))
        if (mix >= 1.0f) oldLayer = null
        var room = if (sw > 0.0f) sw - 2.0f * MARGIN - 2.0f * s.endPad - fvBlock - gear.width.value else Float.MAX_VALUE
        if (!roomForTest.isNaN()) room = Math.min(room, roomForTest)
        if (layer === SETTINGS || oldLayer === SETTINGS) {
            val full = settings.measure(d, s, false)
            narrow = full > room
            settings.setNarrow(narrow)
            settingsW = if (narrow) settings.measure(d, s, true) else full
        }
        val target = layerWidth(layer)
        if (layer === NORMAL && oldLayer == null && !locked && Math.abs(middle.value - normalW) < 0.5f) locked = true
        if (locked) middle.snap(normalW) else middle.update(target, omega, dt)
        middleW = Math.max(0.0f, middle.value)
        pillW = s.endPad + fvBlock + middleW + gear.width.value + s.endPad
        pillH = s.height
        barPillW = pillW
        updatePanel(settingsOpen, nowMs, sw, sh, omega, speed)
        val a = wm.anchor.get()
        if (shownAnchor == null) {
            shownAnchor = a
        } else if (a !== shownAnchor && moveT >= 1.0f) {
            fromAnchor = shownAnchor
            moveT = 0.0f
        }
        if (moveT < 1.0f) {
            moveT = Math.min(1.0f, moveT + dt / (MOVE / speed))
            if (moveT >= 0.5f) shownAnchor = a
        }
    }

    private fun updatePanel(settingsOpen: Boolean, nowMs: Long, sw: Float, sh: Float, omega: Float, speed: Float) {
        val wanted: IslandPanel? = if (settingsOpen) modules.takeIf { wm.isModulesRowOpen() } else card.takeIf { wm.wantsPlayer(nowMs) }
        if (wanted != null && wanted !== panel && !panelWanted && grow.value <= 0.02f) panel = wanted
        val open = wanted != null && wanted === panel
        val song = panel === card
        if (song) {
            if (open && !panelWanted) card.start(interactiveNow) else card.buttons(interactiveNow)
            if (interactiveNow && !lastMx.isNaN() && onIsland(lastMx, lastMy)) wm.music.holdCard(nowMs)
        }

        if (open && !panelWanted) {
            panelWanted = true
            rowsStarted = false
            grownFrom = barPillW
        } else if (!open && panelWanted) {
            panelWanted = false
            rowsStarted = false
            panelRowsT = -1.0f
        }
        if (panelWanted) {
            barFade = Math.max(0.0f, barFade - dt / (0.1f / speed))
            if (barFade <= 0.0f) {
                grow.update(1.0f, omega, dt)
            }
            val g = Easing.clamp01(grow.value)
            panelHeaderA = if (song) Easing.clamp01((g - 0.35f) / 0.4f) else Easing.clamp01((g - 0.6f) / 0.3f)
            if (g >= 0.6f) {
                panelRowsT = if (rowsStarted) panelRowsT + dt * speed else 0.0f
                rowsStarted = true
                panelRowsA = 1.0f
            } else {
                panelRowsA = 0.0f
            }
        } else {
            val rate = if (song) 0.16f else if (settingsOpen) 0.08f else 0.04f
            panelHeaderA = Math.max(0.0f, panelHeaderA - dt / (rate / speed))
            panelRowsA = Math.min(panelRowsA, panelHeaderA)
            if (panelHeaderA <= 0.0f || !settingsOpen) {
                grow.update(0.0f, omega, dt)
            }
            if (grow.value <= 0.02f) grow.snap(0.0f)
            if (grow.value <= if (song) 0.28f else 0.0f) barFade = Math.min(1.0f, barFade + dt / (if (song) 0.16f else 0.1f) * speed)
        }
        val g = Easing.clamp01(grow.value)
        if (g <= 5.0E-4f && !panelWanted) {
            return
        }
        val screenW = if (sw > 0.0f) sw else 1920.0f / wm.scale.getFloat()
        val screenH = if (sh > 0.0f) sh else 1080.0f / wm.scale.getFloat()
        val maxH = Math.min(screenH * 0.6f, screenH - 20.0f - 8.0f)
        val size = panel.measure(d, s, screenW, screenH, grownFrom, maxH)
        pillW = barPillW + (size[0] - barPillW) * g
        pillH = s.height + (size[1] - s.height) * g
    }

    private fun layerWidth(l: Any): Float {
        if (l === NORMAL) {
            return normalW
        }
        if (l === SETTINGS) {
            return settingsW
        }
        return noticeWidth(l as WaterMarkModule.Notice)
    }

    private fun noticeWidth(n: WaterMarkModule.Notice): Float {
        val px = d.pixels(s.font)
        if (n.textW < 0.0f || n.measuredPx != px) {
            n.measuredPx = px
            n.shown = n.text
            n.textW = d.width(false, s.font, n.text)
            if (n.textW > MAX_NOTICE) {
                for (end in n.text.length - 1 downTo 2) {
                    val t = n.text.substring(0, end).trim { it <= ' ' } + "\u2026"
                    val w = d.width(false, s.font, t)
                    if (!(w <= MAX_NOTICE)) continue
                    n.shown = t
                    n.textW = w
                    break
                }
            }
        }
        val lead = if (n.dot != 0) 6.0f * s.font / 13.0f + s.gap else if (n.icon != null) s.icon + s.gap else 0.0f
        return s.pad + lead + n.textW + s.pad
    }

    private fun positionOnScreen(mc: Minecraft, sw: Float, sh: Float, inWorld: Boolean, chat: Boolean, sf: Float) {
        val a = (if (moveT < 0.5f) fromAnchor else null) ?: shownAnchor!!
        align = a
        val scale = wm.scale.getFloat()
        val offX = wm.offsetX.getFloat() / scale
        val offY = wm.offsetY.getFloat() / scale
        val omega = OMEGA * wm.speed.getFloat()
        var x = when (a) {
            WaterMarkModule.Anchor.TOP_LEFT, WaterMarkModule.Anchor.BOTTOM_LEFT -> MARGIN + offX
            WaterMarkModule.Anchor.TOP_RIGHT, WaterMarkModule.Anchor.BOTTOM_RIGHT -> sw - MARGIN - offX - pillW
            else -> (sw - pillW) / 2.0f + offX
        }
        val grown = grow.value > 0.001f
        val edge = if (grown) 4.0f else 2.0f
        if (pillW < sw - 2.0f * edge) x = Math.max(edge, Math.min(sw - pillW - edge, x))
        var y: Float
        if (!a.isBottom()) {
            val top = MARGIN + offY
            var need = 0.0f
            if (inWorld && a === WaterMarkModule.Anchor.TOP_CENTER && BossStatus.bossName != null && BossStatus.statusBarTime > 0) {
                val bossBottom = 20.0f * sf / p
                need = Math.max(0.0f, bossBottom + 2.0f - top)
            }
            avoidTop.update(need, omega, dt)
            avoidBottom.snap(0.0f)
            y = top + avoidTop.value
        } else {
            val bottom = sh - MARGIN - offY
            var need = 0.0f
            if (inWorld) {
                if (chat) {
                    val row = UiHooks.chatTypingRow()
                    if (row == null) {
                        need = Math.max(need, bottom - (sh - UiHooks.chatInputClearance() * sf / p))
                    } else {
                        val g = sf / p
                        val top = (row[1] - 3.0f) * g
                        if (x < row[2] * g && x + pillW > row[0] * g && bottom > top && bottom - pillH < row[3] * g) {
                            need = Math.max(need, bottom - top)
                        }
                    }
                }
                val half = 91.0f * sf / p + 4.0f
                val overHotbar = x < sw / 2.0f + half && x + pillW > sw / 2.0f - half
                if (overHotbar) {
                    val rows = (if (mc.playerController != null && mc.playerController.shouldDrawHUD()) 52.0f else 25.0f) + UiHooks.itemHudLift()
                    need = Math.max(need, bottom - (sh - rows * sf / p))
                }
            }
            avoidBottom.update(Math.max(0.0f, need), omega, dt)
            avoidTop.snap(0.0f)
            y = bottom - avoidBottom.value - pillH
        }
        if (grown) y = Math.max(4.0f, Math.min(sh - pillH - 4.0f, y))
        place(x, y)
        val g = p / sf
        screenX = pillX * g
        screenY = pillY * g
        screenW = pillW * g
        screenH = pillH * g
        screenPillW = pillW
        screenPillH = pillH
        screenAtMs = ClientClock.millis()
    }

    fun boundsGui(): FloatArray? {
        if (ClientClock.millis() - screenAtMs > 500L || vis < 0.05f || screenW <= 0.0f) {
            return null
        }
        return floatArrayOf(screenX, screenY, screenW, screenH)
    }

    fun boundsAtGui(a: WaterMarkModule.Anchor): FloatArray? {
        if (screenPillW <= 0.0f) {
            return null
        }
        val mc = Minecraft.getMinecraft()
        val sf = scaleFactor(mc)
        val scale = wm.scale.getFloat()
        val pp = mc.displayHeight / 1080.0f * scale
        val sw = mc.displayWidth / pp
        val sh = mc.displayHeight / pp
        val offX = wm.offsetX.getFloat() / scale
        val offY = wm.offsetY.getFloat() / scale
        val w = screenPillW
        val h = screenPillH
        var x = if (a.isLeft()) 10.0f + offX else if (a.isRight()) sw - 10.0f - offX - w else (sw - w) / 2.0f + offX
        if (w < sw - 4.0f) {
            x = Math.max(2.0f, Math.min(sw - w - 2.0f, x))
        }
        val y = if (a.isBottom()) sh - 10.0f - offY - h else 10.0f + offY
        val g = pp / sf
        return floatArrayOf(x * g, y * g, w * g, h * g)
    }

    private fun place(x: Float, y: Float) {
        val pu = d.u * Ui.px
        val left = Math.round((d.ox + x * d.u) * Ui.px)
        val top = Math.round((d.oy + y * d.u) * Ui.px)
        pillX = (left / Ui.px - d.ox) / d.u
        pillY = (top / Ui.px - d.oy) / d.u
        pillW = Math.round(pillW * pu) / pu
        pillH = Math.round(pillH * pu) / pu
        cy = if (align.isBottom()) pillY + pillH - s.height / 2.0f else pillY + s.height / 2.0f
        val spare = if (grow.value > 0.001f) pillW - barPillW else 0.0f
        barX = pillX + (if (align.isLeft()) 0.0f else if (align.isRight()) spare else spare / 2.0f)
        middleX = barX + s.endPad + fvBlock
        gearX = middleX + middleW
        s.span(pillX, pillW)
        laidOut = true
    }

    private fun glassOn(): Boolean {
        val mode = wm.glassMode.get()
        return mode == WaterMarkModule.GlassMode.ON || mode == WaterMarkModule.GlassMode.AUTO && s.glass
    }

    private fun paint(alpha: Float, slide: Float) {
        if (alpha <= 0.002f) {
            return
        }
        val x = pillX
        val y = pillY + slide
        val w = pillW
        val h = pillH
        val r = s.height / 2.0f
        val barY = if (align.isBottom()) y + h - s.height else y
        val c = barY + s.height / 2.0f
        cy = c
        val onePx = 1.0f / p
        d.setAlpha(alpha)
        val glass = glassOn() && IslandGlass.capture(d.X(x), d.Y(y), d.L(w), d.L(h))

        if (wm.shadow.get()) {
            d.shadow(x, y + 2.5f, w, h, r, 9.0f, ColorUtil.mulAlpha(s.shadow, if (s.light) 0.35f else 0.6f))
        }
        if (!glass || !IslandGlass.draw(d.X(x), d.Y(y), d.L(w), d.L(h), d.L(r), s.glassTint, s.glassRim, alpha)) {
            d.roundRectUnclipped(x, y, w, h, r, s.bg)
        }
        hoverA = Easing.approach(hoverA, if (hover.tooltip != null || hover.clickable) 1.0f else 0.0f, 18.0f, dt)
        if (hover.tooltip != null || hover.clickable) {
            hx = hover.x
            hy = hover.y
            hw = hover.w
            hh = hover.h
        }
        val rowHover = hover.action >= 610 && hover.action < MusicCard.ACT_END

        if (hoverA > 0.01f && hw > 0.0f && !rowHover) {
            val hr = Math.min(hh / 2.0f, r - 2.0f)
            val col = ColorUtil.mulAlpha(s.hover, hoverA * (if (hover.clickable) 1.0f else 0.45f))
            d.roundRect(hx, hy + slide, hw, hh, hr, col)
        }
        val bar = alpha * barFade
        val tight = bar > 0.002f && grow.value > 0.001f
        if (tight) {
            d.flush()
            Ui.pushScissor(d.X(x), d.Y(y), d.L(w), d.L(h))
        }
        try {
            drawBar(bar, c)
            if (tight) d.flush()
        } finally {
            if (tight) Ui.popScissor()
        }
        d.setAlpha(alpha)
        if (grow.value > 0.001f && (panelHeaderA > 0.002f || panelRowsA > 0.002f)) {
            d.flush()
            Ui.pushScissor(d.X(x), d.Y(y), d.L(w), d.L(h))
            try {
                card.upward = align.isBottom()
                card.aside = if (align.isLeft()) 0.0f else if (align.isRight()) 1.0f else 0.5f
                panel.draw(d, s, x, y, w, h, panelHeaderA, panelRowsT, panelRowsA, hover, dt)
                d.flush()
            } finally {
                Ui.popScissor()
            }
            d.setAlpha(alpha)
        }
        if (wm.outline.get()) {
            d.outlineUnclipped(x, y, w, h, r, onePx, s.outline)
        }
        d.flush()
        drawGlint(x, y, w, h, r, alpha)
        drawCapsule(alpha, slide)
    }

    private fun drawBar(bar: Float, c: Float) {
        val bh = s.height
        val mX = barX + s.endPad + fvBlock
        if (bar > 0.002f) {
            d.setAlpha(bar * uncovered(pillX - barX))
            wm.fv.draw(d, s, barX + s.endPad + wm.fv.lead(s), c)
            d.pushWindow(mX, mX + middleW, 6.0f)
            val e = Easing.inOutSine(mix)
            oldLayer?.let { drawLayer(it, mX, c, bar * (1.0f - e), 1.0f - 0.08f * e, false) }
            val inA = Easing.clamp01((mix - 0.12f) / 0.88f)
            drawLayer(layer, mX, c, bar * Easing.outCubic(inA), 0.94f + 0.06f * Easing.outCubic(mix), true)
            d.popWindow()
            d.scaleAround(1.0f, 0.0f, 0.0f)
            d.setAlpha(bar)
            if (wm.separators.get() && middleW > 0.05f) {
                d.hairline(mX, c - bh * 0.25f, bh * 0.5f, ColorUtil.mulAlpha(s.separator, Math.min(1.0f, middleW / 8.0f)))
            }
        }
        val gear: IslandItem = wm.gear
        val gw = gear.width.value
        if (gw > 0.05f) {
            val gX = mX + middleW
            gear.blockX = gX
            gear.blockW = gw
            if (bar > 0.002f) {
                d.setAlpha(bar)
                if (wm.separators.get()) {
                    d.hairline(gX, c - bh * 0.25f, bh * 0.5f, ColorUtil.mulAlpha(s.separator, gear.presence))
                }
                val full = s.pad + gear.measure(d, s) + s.pad
                d.setAlpha(bar * gear.presence * uncovered(barX + barPillW - pillX - pillW))
                if (gw < full - 0.5f) {
                    d.pushWindow(gX, gX + gw, 3.0f)
                    gear.draw(d, s, gX + (gw - full) / 2.0f + s.pad, c)
                    d.popWindow()
                } else {
                    gear.draw(d, s, gX + s.pad, c)
                }
            }
        }
    }

    private fun uncovered(outside: Float): Float = Easing.clamp01(1.0f - (outside - 1.0f) / (s.endPad * 1.3f))

    fun glintForTest(progress: Float) {
        HudGlint.progressOverride = progress
    }

    private fun drawGlint(x: Float, y: Float, w: Float, h: Float, r: Float, alpha: Float) {
        if (!wm.glint.get() || alpha <= 0.01f || FvItem.colorCheck) {
            return
        }
        val mid = x + w / 2.0f
        HudPanel.glint(d.X(x), d.Y(y), d.L(w), d.L(h), d.L(r), s.accentAt(mid), s.globalAt(mid), s.light, alpha, wm.scale.getFloat())
    }

    private fun drawLayer(l: Any, mX: Float, c: Float, alpha: Float, scale: Float, current: Boolean) {
        if (alpha <= 0.003f) {
            return
        }
        val lw = layerWidth(l)
        val slack = middleW - lw
        val a = align
        val lx = mX + (if (a.isLeft()) 0.0f else if (a.isRight()) slack else slack / 2.0f)
        if (current) {
            layerX = lx
        }
        d.scaleAround(scale, lx + lw / 2.0f, c)
        d.setAlpha(alpha)
        if (l === NORMAL) {
            drawItems(lx, c, alpha)
        } else if (l === SETTINGS) {
            settings.draw(d, s, lx, c, dt)
        } else {
            drawNotice(l as WaterMarkModule.Notice, lx, c)
        }
    }

    private fun drawItems(x: Float, c: Float, alpha: Float) {
        var cursor = x
        val items = wm.middleItems()
        val lines = wm.separators.get()
        var first = true
        for (i in items.indices) {
            val item = items[i]
            val bw = item.width.value
            if (bw <= 0.05f) {
                item.blockW = 0.0f
                continue
            }
            val a = alpha * item.presence
            d.setAlpha(a)
            if (lines && !first) {
                d.hairline(cursor, c - s.height * 0.25f, s.height * 0.5f, s.separator)
            }
            first = false
            item.blockX = cursor
            item.blockW = bw
            val full = item.full
            if (bw < full - 0.5f) {
                d.pushWindow(cursor, cursor + bw, 3.0f)
                item.draw(d, s, cursor + (bw - full) / 2.0f + s.pad, c)
                d.popWindow()
            } else {
                item.draw(d, s, cursor + (bw - full) / 2.0f + s.pad, c)
            }
            cursor += bw
        }
        d.setAlpha(alpha)
    }

    private fun drawNotice(n: WaterMarkModule.Notice, x: Float, c: Float) {
        noticeWidth(n)
        var tx = x + s.pad
        if (n.dot != 0) {
            val r = 3.0f * s.font / 13.0f
            d.glow(tx + r, c, r * 5.0f, ColorUtil.withAlpha(n.dot, 0.45f))
            d.circle(tx + r, c, r, n.dot)
            tx += r * 2.0f + s.gap
        } else if (n.icon != null) {
            d.icon(n.icon, tx, c - s.icon / 2.0f, s.icon, s.accentAt(tx + s.icon / 2.0f))
            tx += s.icon + s.gap
        }
        d.textMiddle(false, s.font, n.shown ?: n.text, tx, c, s.text)
    }

    private fun drawCapsule(alpha: Float, slide: Float) {
        val n = capsule
        if (n == null || capsuleA <= 0.01f) {
            capW = 0.0f
            return
        }
        val a = alpha * capsuleA
        val w = noticeWidth(n)
        val h = s.height * 0.84f
        val x = pillX + (pillW - w) / 2.0f
        val below = !align.isBottom()
        val y = if (below) pillY + pillH + 6.0f + slide - 4.0f * (1.0f - capsuleA) else pillY - 6.0f - h + slide + 4.0f * (1.0f - capsuleA)
        capX = x
        capY = y
        capW = w
        capH = h
        d.setAlpha(a)
        if (wm.shadow.get()) {
            d.shadow(x, y + 2.0f, w, h, h / 2.0f, 7.0f, ColorUtil.mulAlpha(s.shadow, if (s.light) 0.3f else 0.5f))
        }
        d.roundRectUnclipped(x, y, w, h, h / 2.0f, if (glassOn()) ColorUtil.mulAlpha(s.glassTint, 1.6f) else s.bg)
        if (wm.outline.get()) {
            d.outlineUnclipped(x, y, w, h, h / 2.0f, 1.0f / p, s.outline)
        }
        drawNotice(n, x, y + h / 2.0f)
        d.flush()
        d.setAlpha(alpha)
    }

    private fun onIsland(mx: Float, my: Float): Boolean {
        if (mx >= pillX - 2.0f && mx <= pillX + pillW + 2.0f && my >= pillY - 2.0f && my <= pillY + pillH + 2.0f) {
            return true
        }
        return capW > 0.0f && mx >= capX && mx <= capX + capW && my >= capY && my <= capY + capH
    }

    private fun probeHover(mx: Float, my: Float, ready: Boolean) {
        if (mx.isNaN() || !interactiveNow || !ready) {
            hover.clear()
            tooltip = null
            tooltipTime = 0.0f
            lastMx = Float.NaN
            return
        }
        val now = System.currentTimeMillis()
        if (mx != lastMx || my != lastMy || now - lastProbeMs > 250L) {
            lastMx = mx
            lastMy = my
            lastProbeMs = now
            val before = tooltip
            if (!onIsland(mx, my) || !hitTest(mx, my, hover)) {
                hover.clear()
            }
            tooltip = hover.tooltip
            if (tooltip == null || tooltip != before) {
                tooltipTime = if (before != null && tooltip != null && tooltipTime >= TOOLTIP_DELAY) TOOLTIP_DELAY else 0.0f

            }
        }
        if (tooltip != null) {
            tooltipTime += dt
        }
    }

    private fun hitTest(mx: Float, my: Float, h: IslandItem.Hit): Boolean {
        h.clear()
        val currentCapsule = capsule
        if (capW > 0.0f && mx >= capX && mx <= capX + capW && my >= capY && my <= capY + capH && currentCapsule != null) {
            if (currentCapsule.action != null) {
                h.set(null, capX, capY, capW, capH, ACT_NOTICE, currentCapsule.actionTip, true)
            } else {
                h.set(null, capX, capY, capW, capH, 0, currentCapsule.tooltip ?: currentCapsule.text, false)
            }
            return true
        }
        if (panelShowing()) return panel.hit(mx, my, s, h)
        if (grow.value > 0.02f || barFade < 0.98f) return false
        if (mx < middleX) return wm.fv.hit(mx, my, barX + s.endPad + wm.fv.lead(s), cy, s, h)
        val gear: IslandItem = wm.gear
        if (mx >= gearX && gear.blockW > 0.0f) return gear.hit(mx, my, gearX + s.pad, cy, s, h)
        if (layer === SETTINGS) return settings.hit(mx, my, layerX, cy, s, h)
        val n = layer as? WaterMarkModule.Notice
        if (n != null) {
            if (n.action != null) {
                h.set(null, layerX, pillY, noticeWidth(n), pillH, ACT_NOTICE, n.actionTip, true)
                return true
            }
            h.set(null, layerX, pillY, noticeWidth(n), pillH, 0, n.tooltip, false)
            return n.tooltip != null
        }
        val items = wm.middleItems()
        for (i in items.indices) {
            val item = items[i]
            if (!(item.blockW > 0.0f && item.presence > 0.9f && mx >= item.blockX && mx < item.blockX + item.blockW)) continue
            return item.hit(mx, my, item.blockX + (item.blockW - item.full) / 2.0f + s.pad, cy, s, h)
        }
        return false
    }

    private fun click(h: IslandItem.Hit, mx: Float, my: Float) {
        val sounds = ModSounds.requestCount()
        clickInner(h, mx, my)
        if (ModSounds.requestCount() == sounds) {
            wm.islandClick()
        }
    }

    private fun clickInner(h: IslandItem.Hit, mx: Float, my: Float) {
        val item = h.item
        if (item != null) {
            item.click(h, mx, my)
        } else if (h.action == ACT_NOTICE) {
            val currentCapsule = capsule
            val notice = if (currentCapsule != null && capW > 0.0f && my >= capY && my <= capY + capH) currentCapsule else layer as? WaterMarkModule.Notice
            notice?.action?.run()
        } else if (h.action >= ModulesPanel.ACT_BACK && h.action < ModulesPanel.ACT_END) {
            modules.click(h.action)
        } else if (h.action >= MusicCard.ACT_TOGGLE && h.action < MusicCard.ACT_END) {
            wm.pinPlayer()
            card.click(h.action, mx)
        } else if (h.action >= 100) {
            settings.click(h.action)
        }
    }

    private fun drawTooltipPass() {
        val mc = Minecraft.getMinecraft()
        val sf = scaleFactor(mc)
        val savedPx = Ui.px
        val savedOffset = Ui.offsetY
        GlStateManager.pushMatrix()
        GlStateManager.scale((p / sf), (p / sf), 1.0f)
        saveGl()
        setupGl()
        Ui.px = p
        Ui.offsetY = 0.0f
        Ui.beginFrame()
        try {
            d.place(0.0f, 0.0f, 1.0f)
            val mx = Mouse.getX() / p
            val my = (mc.displayHeight - Mouse.getY() - 1) / p
            drawTooltip(tooltip, mx, my, mc.displayWidth / p, mc.displayHeight / p)
        } finally {
            Ui.endFrame()
            restoreGl()
            GlStateManager.popMatrix()
            Ui.px = savedPx
            Ui.offsetY = savedOffset
        }
    }

    private fun drawTooltip(text: String?, mx: Float, my: Float, sw: Float, sh: Float) {
        val a = Easing.clamp01((tooltipTime - TOOLTIP_DELAY) / 0.12f)
        if (a <= 0.0f || text == null) {
            return
        }
        val size = s.small
        val shown = d.fit(false, size, text, sw - 24.0f)
        val w = d.width(false, size, shown) + 16.0f
        val h = d.lineHeight(false, size) + 10.0f
        val below = !align.isBottom()
        val x = Math.max(4.0f, Math.min(sw - w - 4.0f, mx + 10.0f))
        var y = if (below) Math.max(my + 16.0f, pillY + pillH + 6.0f) else Math.min(my - h - 10.0f, pillY - h - 6.0f)
        y = Math.max(4.0f, Math.min(sh - h - 4.0f, y))
        d.setAlpha(a)
        d.shadow(x, y + 2.0f, w, h, 6.0f, 8.0f, if (s.light) 0x40000000 else -2013265920)
        d.roundRectUnclipped(x, y, w, h, 6.0f, if (s.light) -117440513 else -233301212)
        d.outlineUnclipped(x, y, w, h, 6.0f, 1.0f / p, s.outline)
        d.textMiddle(false, size, shown, x + 8.0f, y + h / 2.0f, s.text)
        d.flush()
        d.setAlpha(1.0f)
    }

    fun costInfo(): String? {
        if (costMs < 0.0f) {
            return null
        }
        val now = System.currentTimeMillis()
        if (costText == null || now - costShownMs > 500L) {
            costShownMs = now
            costText = String.format(Locale.ROOT, "WaterMark: %.3f ms per frame", costMs)
        }
        return costText
    }

    fun costForTest(): Float {
        return costMs
    }

    fun pillForTest(): FloatArray {
        return floatArrayOf(pillX, pillY, pillW, pillH, p, middleW, normalW)
    }

    fun hitForTest(x: Float, y: Float): IslandItem.Hit? {
        val h = IslandItem.Hit()
        return if (onIsland(x, y) && hitTest(x, y, h)) h else null
    }

    fun clickForTest(x: Float, y: Float): Boolean {
        val h = IslandItem.Hit()
        if (onIsland(x, y) && hitTest(x, y, h) && h.clickable) {
            click(h, x, y)
            return true
        }
        return false
    }

    fun visibilityForTest(): Float {
        return vis
    }

    fun styleForTest(): IslandStyle {
        return s
    }

    fun fvOffsetForTest(): FloatArray {
        return d.capsOffsetForTest(s.font, cy)
    }

    fun layerForTest(): Int {
        return when {
            layer === NORMAL -> 0
            layer === SETTINGS -> if (wm.isModulesRowOpen()) 4 else 1
            layer === DISCORD -> 3
            else -> 2
        }
    }

    fun panelForTest(): FloatArray {
        val l = modules.layoutForTest()
        return floatArrayOf(l[0], l[1], l[2], l[3], l[4], l[5], grow.value, panelHeaderA, panelRowsA, pillX, pillY, pillW, pillH)
    }

    fun panelRowForTest(id: String?): FloatArray? {
        return modules.rowForTest(id, s)
    }

    fun panelButtonsForTest(): FloatArray? {
        return modules.buttonsForTest(s)
    }

    fun blockForTest(item: IslandItem): FloatArray {
        return floatArrayOf(item.blockX, item.blockW, item.presence)
    }

    fun fvBoxForCheck(): FloatArray {
        val fx = pillX + s.endPad + wm.fv.lead(s)
        val fw = wm.fv.measure(d, s)
        val half = s.font * 0.42f
        return floatArrayOf(d.X(fx), d.Y(cy - half), d.L(fw), d.L(half * 2.0f))
    }

    fun panelSwitchForCheck(x: Float, y: Float, w: Float, h: Float): FloatArray {
        d.place(x, y, 1.0f)
        d.setOuterAlpha(Ui.alpha())
        val sw = s.icon * 3.0f
        val sh = s.icon * 1.65f
        val sx = (w - sw) / 2.0f
        val sy = (h - sh) / 2.0f
        panelSwitchColor = s.accentAt(sx + sw / 2.0f)
        ModulesPanel.drawSwitch(d, s, sx, sy, sw, sh, 1.0f, panelSwitchColor)
        d.flush()
        return floatArrayOf(d.X(sx + sh * 0.55f), d.Y(sy + sh / 2.0f - 1.0f), 2.0f, 2.0f)
    }

    fun chipForTest(n: Int): FloatArray? {
        val c = settings.chipCenterForTest(n) ?: return null
        return floatArrayOf(layerX + c[0], cy)
    }

    private companion object {
        const val MARGIN = 10.0f
        const val OMEGA = 17.0f
        const val CROSSFADE = 0.3f
        const val MOVE = 0.3f
        const val TOOLTIP_DELAY = 0.35f
        const val MAX_NOTICE = 420.0f
        val NORMAL = Any()
        val SETTINGS = Any()
        val DISCORD = Any()
        const val ACT_NOTICE = 900
    }
}
