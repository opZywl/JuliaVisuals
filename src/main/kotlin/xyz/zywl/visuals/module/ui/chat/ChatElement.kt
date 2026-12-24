/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.ui.chat

import java.util.Locale
import java.util.function.BooleanSupplier
import java.util.function.DoubleSupplier
import java.util.function.Supplier
import xyz.zywl.visuals.core.ClientClock
import xyz.zywl.visuals.core.Core
import xyz.zywl.visuals.gui.Ui
import xyz.zywl.visuals.gui.widget.Widget
import xyz.zywl.visuals.hud.CostMeter
import xyz.zywl.visuals.hud.HudEditor
import xyz.zywl.visuals.hud.HudGl
import xyz.zywl.visuals.hud.HudLook
import xyz.zywl.visuals.hud.HudPosition
import xyz.zywl.visuals.mixin.AccessorGuiNewChat
import xyz.zywl.visuals.mixin.AccessorGuiTextField
import xyz.zywl.visuals.module.MiniSection
import xyz.zywl.visuals.module.ui.LabyCompat
import xyz.zywl.visuals.module.ui.RowWidget
import xyz.zywl.visuals.module.ui.UiElement
import xyz.zywl.visuals.module.ui.UiHooks
import xyz.zywl.visuals.module.ui.UiModule
import xyz.zywl.visuals.module.ui.scoreboard.ScoreboardElement
import xyz.zywl.visuals.module.watermark.Spring
import xyz.zywl.visuals.module.watermark.WaterMarkModule
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.setting.BooleanSetting
import xyz.zywl.visuals.setting.Displayable
import xyz.zywl.visuals.setting.ModeSetting
import xyz.zywl.visuals.setting.SliderSetting
import xyz.zywl.visuals.setting.WidgetSetting
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiButton
import net.minecraft.client.gui.GuiChat
import net.minecraft.client.gui.GuiNewChat
import net.minecraft.client.gui.GuiScreen
import net.minecraft.client.gui.GuiTextField
import net.minecraft.client.gui.ScaledResolution
import net.minecraft.client.renderer.GlStateManager
import net.minecraft.entity.player.EntityPlayer
import net.minecraft.util.IChatComponent
import org.lwjgl.input.Mouse

class ChatElement(module: UiModule, section: MiniSection) : UiElement(module, section) {
    lateinit var kind: ModeSetting<ScoreboardElement.Kind>
    lateinit var background: ModeSetting<Background>
    lateinit var opacity: SliderSetting
    lateinit var look: ModeSetting<HudLook.Mode>
    lateinit var radius: SliderSetting
    lateinit var border: BooleanSetting
    lateinit var glass: ModeSetting<WaterMarkModule.GlassMode>
    lateinit var glint: ModeSetting<HudLook.Glint>
    lateinit var font: ModeSetting<ScoreboardElement.Font>
    lateinit var shadow: BooleanSetting
    lateinit var spacing: SliderSetting
    lateinit var typingBar: ModeSetting<TypingBar>
    lateinit var scrollbar: BooleanSetting
    lateinit var animate: BooleanSetting
    lateinit var input: BooleanSetting
    lateinit var timestamps: BooleanSetting
    lateinit var stack: BooleanSetting
    lateinit var mentions: BooleanSetting
    lateinit var newPill: BooleanSetting
    lateinit var clock: ModeSetting<Clock>
    lateinit var width: SliderSetting
    lateinit var heightClosed: SliderSetting
    lateinit var heightOpen: SliderSetting
    lateinit var sizeTaken: BooleanSetting
    lateinit var scale: SliderSetting
    lateinit var position: HudPosition
    private val renderer = ChatRenderer()
    @JvmField val hudLook = HudLook()
    private val style = ChatRenderer.Style()
    private val frame = ChatRenderer.Frame()
    private val cost = CostMeter()
    private var lastDraw = 0L
    private var partialTicks = 0.0f
    private var lastSf = 2.0f
    private var lastScale = 1.0f
    private var lastLeft = 2.0f
    private var lastBottom = 0.0f
    private var hooksIn: Boolean? = null
    private var inputHooksIn: Boolean? = null
    private var inSetChatLine = false
    private var eventX = 0.0f
    private var eventY = 0.0f
    private var eventFresh = false
    private var dragging = false
    private var grab = 0.0f
    private var inputScreen: GuiChat? = null
    private var inputT = 0.0f
    private var inputSince = 0L
    private var rowT = 0.0f
    private var rowX = 0.0f
    private var rowY = 0.0f
    private var rowW = 0.0f
    private var ourField: GuiTextField? = null
    private var fieldSeen: GuiTextField? = null
    private var fieldScreen: GuiChat? = null
    private val screenButtons = arrayOfNulls<FloatArray>(8)
    private var screenButtonCount = 0
    private var ghostText = ""
    private var ghostX = 0
    private var ghostY = 0
    private var savedCounter = 0
    private var savedColor = 0
    private var textMoved = false
    private var edgeFade = false
    private var lastText = ""
    private var lastCursor = -1
    private var caretMoved = 0L
    private var reshaped = false
    private var failed = false
    private var movedField: GuiTextField? = null
    private val lift = Spring()
    private val lastBox = FloatArray(4)
    @JvmField internal var lastPreview: ChatPreviewWidget? = null
    override fun addSettings() {
        own(Row("chat.preview", "Preview", "The chat as it looks in game; the buttons try its animations and extras.",
            Supplier { ChatPreviewWidget(this) }).keywords<Row>("chat", "preview", "messages"), section.name)
        val st = "Style"
        kind = own(ModeSetting("chat.style", "Style", "Vanilla's dark strips, or the island's themed look.",
            ScoreboardElement.Kind::class.java, ScoreboardElement.Kind.THEMED).keywords("chat", "themed"), st)
        val themed = BooleanSupplier { kind.get() == ScoreboardElement.Kind.THEMED }
        background = own(ModeSetting("chat.background", "Background", "What sits behind the messages.",
            Background::class.java, Background.PANEL).keywords("bubbles", "panel"), st)
        val bgOn = BooleanSupplier { background.get() != Background.NONE }
        val styledBackground = BooleanSupplier { themed.asBoolean && bgOn.asBoolean }
        opacity = own(SliderSetting("chat.opacity", "Background Opacity", "How solid the background is (100%: as the style has it; Minecraft's own chat opacity applies too).",
            0.1, 1.0, 1.0, 0.05).visibleWhen(bgOn), st)
        look = own(ModeSetting("chat.look", "Look", "The island's own look, or the chat's own corner radius, border and glass.",
            HudLook.Mode::class.java, HudLook.Mode.SAME).visibleWhen(styledBackground), st)
        val custom = BooleanSupplier { styledBackground.asBoolean && look.get() == HudLook.Mode.CUSTOM }
        radius = own(SliderSetting("chat.radius", "Corner Radius", "How round its corners are.", 0.0, 6.0, 4.0, 0.5).visibleWhen(custom), st)
        border = own(BooleanSetting("chat.border", "Border", "A thin outline.", true).visibleWhen(custom), st)
        glass = own(ModeSetting("chat.glass", "Glass", "Frosted glass behind it (from the frame's one shared blur).",
            WaterMarkModule.GlassMode::class.java, WaterMarkModule.GlassMode.AUTO).visibleWhen(custom), st)
        glint = own(ModeSetting("chat.glint", "Glint", "The island's glint, in sync with it (off by default: the chat is read a lot).",
            HudLook.Glint::class.java, HudLook.Glint.OFF).visibleWhen<ModeSetting<HudLook.Glint>>(styledBackground).keywords("shine"), st)
        val tx = "Text"
        font = own(ModeSetting("chat.font", "Font", "Minecraft's font or the mod's (the input line keeps Minecraft's, so the cursor lands where you click).",
            ScoreboardElement.Font::class.java, ScoreboardElement.Font.MOD).keywords("mod font"), tx)
        shadow = own(BooleanSetting("chat.shadow", "Text Shadow", "A drop shadow under the text (vanilla has one; always on without a background).", true), tx)
        spacing = own(SliderSetting("chat.spacing", "Line Spacing", "Extra room between lines (the chat's height setting still decides how tall it is).",
            0.0, 4.0, 1.0, 0.5).unit(" px"), tx)
        val io = "Input and Scrollbar"
        typingBar = own(ModeSetting("chat.typingBar", "Typing Bar", "Where the line you type in goes: the chat box's own bottom row (as wide as the chat, with an accent caret; no dark bar across the screen), or Minecraft's full-width bar.",
            TypingBar::class.java, TypingBar.IN_BOX).visibleWhen<ModeSetting<TypingBar>>(themed)
            .keywords("input", "input box", "input line", "typing", "text box", "caret", "black bar"), io)
        input = own(BooleanSetting("chat.input", "Themed Input Line", "Replaced by Typing Bar.", true).nested(), io)
        scrollbar = own(BooleanSetting("chat.scrollbar", "Themed Scrollbar", "A thin scrollbar you can drag (off: vanilla's).", true)
            .visibleWhen<BooleanSetting>(themed).keywords("scroll"), io)
        val sz = "Size"
        width = own(SliderSetting("chat.width", "Width", "How wide the chat box is, in GUI pixels: from 100 to the screen's width (Minecraft's own setting stops at 320). Messages wrap to it at once, old ones too.",
            100.0, 4000.0, 320.0, 1.0).unit(" px").trackMax(DoubleSupplier { maxWidth() })
            .keywords("chat width", "wide", "wider", "narrow"), sz)
        heightClosed = own(heightSetting("chat.heightClosed", "Height When Closed", "How tall the chat is while you aren't typing, in GUI pixels (Minecraft's own setting stops at 180).", 90.0), sz)
        heightOpen = own(heightSetting("chat.heightOpen", "Height When Open", "How tall the chat is while you type, in GUI pixels, up to the screen's height.", 180.0), sz)
        sizeTaken = own(BooleanSetting("chat.sizeTaken", "Size Taken Over", "Whether Width and the heights started from Minecraft's chat settings.", false).nested(), sz)
        animate = own(BooleanSetting("chat.animate", "Animations", "Opening and closing, new messages sliding in, fading, smooth scrolling and replaced messages crossfading.", true)
            .keywords("animation", "open", "close", "slide"), "Animations")
        val ex = "Extras"
        timestamps = own(BooleanSetting("chat.timestamps", "Timestamps", "A dim time before each message.", false).keywords("time", "clock"), ex)
        clock = own(ModeSetting("chat.clock", "Clock", "How the time is written.", Clock::class.java, Clock.H24).visibleWhen(BooleanSupplier { timestamps.get() }), ex)
        stack = own(BooleanSetting("chat.stack", "Stack Repeats", "The same message several times in a row shows once, with \"\u00d73\".", false)
            .keywords("spam", "repeat", "duplicate", "compact"), ex)
        mentions = own(BooleanSetting("chat.mentions", "Mention Highlight", "Messages with your name get an accent bar and a soft tint.", false)
            .keywords("ping", "name", "highlight"), ex)
        newPill = own(BooleanSetting("chat.newPill", "New Messages Pill", "Scrolled up when new messages come: a pill says so; click it to jump down.", false)
            .keywords("unread", "jump"), ex)
        val la = "Layout"
        scale = own(SliderSetting("chat.scale", "Size", "How big the chat is, on top of Minecraft's own Chat Text Size and Width (Move HUD's scroll wheel sets it too).",
            0.5, 2.0, 1.0, 0.05).unit("\u00d7").keywords("scale", "size", "bigger", "smaller"), la)
        position = own(HudPosition("chat.position", "Chat Position"), la)
    }

    private fun heightSetting(id: String, name: String, description: String, def: Double): SliderSetting {
        val s = SliderSetting(id, name, description, 20.0, 4000.0, def, 1.0).unit(" px")
        s.info(Supplier { "\u2248 " + linesIn(s.getFloat()) + " lines" }, null).trackMax(DoubleSupplier { maxHeight() })
        return s.keywords("chat height", "tall", "taller", "lines")
    }

    fun linesIn(height: Float): Int {
        return Math.max(1, (height / (9.0f + spacing.getFloat())).toInt())
    }

    private fun maxWidth(): Double {
        val mc = Minecraft.getMinecraft()
        if (mc.displayWidth <= 0 || mc.displayHeight <= 0) {
            return Double.NaN
        }
        val res = ScaledResolution(mc)
        return Math.max(100.0, Math.floor((res.scaledWidth.toDouble() - 4.0) / Math.max(0.05, scale.get())))
    }

    private fun maxHeight(): Double {
        val mc = Minecraft.getMinecraft()
        if (mc.displayWidth <= 0 || mc.displayHeight <= 0) {
            return Double.NaN
        }
        val res = ScaledResolution(mc)
        val s = Math.max(0.05, mc.gameSettings.chatScale.toDouble()) * Math.max(0.05, scale.get())
        return Math.max(20.0, Math.floor((res.scaledHeight.toFloat() - SCREEN_ROOM).toDouble() / s))
    }

    override fun afterLoad() {
        reshaped = false
        if (!input.get()) {
            typingBar.set(TypingBar.FULL_WIDTH)
            input.set(true)
            reshaped = true
        }
        if (!sizeTaken.get()) {
            val gs = Minecraft.getMinecraft().gameSettings
            if (gs != null) {
                width.set(GuiNewChat.calculateChatboxWidth(gs.chatWidth).toDouble())
                heightClosed.set(GuiNewChat.calculateChatboxHeight(gs.chatHeightUnfocused).toDouble())
                heightOpen.set(GuiNewChat.calculateChatboxHeight(gs.chatHeightFocused).toDouble())
            }
            sizeTaken.set(true)
        }
    }

    override fun reshapedOnLoad(): Boolean {
        return reshaped
    }

    fun hooksIn(): Boolean {
        if (hooksIn == null) {
            hooksIn = UiHooks.installed("chatDraw", GuiNewChat::class.java) && UiHooks.installed("chatHit", GuiNewChat::class.java) && UiHooks.installed("chatScroll", GuiNewChat::class.java)
            if (hooksIn == false) {
                Core.LOG.warn("UI: the chat hooks are missing (another mod changed GuiNewChat); the chat stays vanilla")
            }
        }
        return hooksIn == true
    }

    private fun inputHooksIn(): Boolean {
        if (inputHooksIn == null) {
            inputHooksIn = UiHooks.installed("chatInput", GuiChat::class.java) && UiHooks.installed("chatInputBg", GuiChat::class.java) && UiHooks.installed("chatTextBefore", GuiChat::class.java) && UiHooks.installed("chatTextAfter", GuiChat::class.java) && UiHooks.installed("chatInit", GuiChat::class.java)
        }
        return inputHooksIn == true
    }

    fun active(): Boolean {
        return on() && hooksIn() && !LabyCompat.advancedChat()
    }

    fun fail() {
        failed = true
        abortInput()
    }

    fun abortInput() {
        if (edgeFade) {
            Ui.endFadeX()
            edgeFade = false
        }
        if (movedField != null) {
            val acc = AccessorGuiTextField.of(movedField)
            acc.fvCursorCounter = savedCounter
            acc.fvEnabledColor = savedColor
            movedField = null
        }
        if (textMoved) {
            GlStateManager.popMatrix()
            textMoved = false
        }
    }

    override fun notice(): String? {
        if (failed) {
            return "The chat ran into a problem and is vanilla until the game restarts (the log says more)."
        }
        if (!hooksIn()) {
            return "The chat can't be restyled here: another mod changed how Minecraft draws it, so it stays vanilla."
        }
        if (LabyCompat.advancedChat()) {
            return "LabyMod's Advanced Chat draws the chat here, so this stays off. To use it, turn Advanced Chat off in LabyMod's settings."
        }
        if (LabyCompat.present()) {
            return "With LabyMod, the messages are restyled; where LabyMod shows its own chat screen, its typing bar stays LabyMod's."
        }
        return null
    }

    @JvmName("style")
    internal fun style(): ChatRenderer.Style {
        val s = style
        s.themed = kind.get() == ScoreboardElement.Kind.THEMED
        s.modFont = font.get() == ScoreboardElement.Font.MOD
        s.shadow = shadow.get()
        s.background = background.get().ordinal
        s.spacing = spacing.getFloat()
        s.bgOpacity = opacity.getFloat()
        s.themedScrollbar = scrollbar.get()
        s.timestamps = timestamps.get()
        s.twelveHour = clock.get() == Clock.H12
        s.stack = stack.get()
        s.mentions = mentions.get()
        s.newPill = newPill.get()
        val mc = Minecraft.getMinecraft()
        val player = mc.thePlayer
        s.myName = if (player != null) player.name else mc.session.username
        s.names = module.nametag()?.takeIf { it.colorsTabAndChat() }
        return s
    }

    fun updateLook(l: HudLook, px: Float, dt: Float): HudLook {
        val wm = Core.instance!!.waterMark!!
        l.update(look.get(), true, wm.lookOpacity(), radius.getFloat(), border.get(), glass.get(), glint.get(), px, dt)
        l.background = true
        return l
    }

    fun speed(): Float {
        return if (animate.get()) module.speed() else 0.0f
    }

    override fun wantsGlass(): Boolean {
        return kind.get() == ScoreboardElement.Kind.THEMED && background.get() != Background.NONE && hudLook.glass && renderer.visible() && active()
    }

    override fun applyTheme() {
        kind.set(ScoreboardElement.Kind.THEMED)
        font.set(ScoreboardElement.Font.MOD)
    }

    override fun onRenderOverlay(partialTicks: Float) {
        this.partialTicks = partialTicks
    }

    fun eventPosition(x: Int, y: Int) {
        eventX = x.toFloat()
        eventY = y.toFloat()
        eventFresh = true
    }

    fun draw(chat: GuiNewChat, updateCounter: Int): Boolean {
        val mc = Minecraft.getMinecraft()
        if (mc.gameSettings.chatVisibility == EntityPlayer.EnumChatVisibility.HIDDEN) {
            lastDraw = 0L
            return false
        }
        val t0 = System.nanoTime()
        val now = ClientClock.nanos()
        var dt = if (lastDraw == 0L) 0.0f else Math.min(0.1f, (now - lastDraw).toFloat() / 1.0E9f)
        if (lastDraw == 0L || now - lastDraw > 1000000000L) {
            renderer.clear()
            dt = 0.0f
        }
        lastDraw = now
        val res = ScaledResolution(mc)
        val sf = res.scaleFactor.toFloat()
        val ex = if (eventFresh) eventX else 0.0f
        val ey = if (eventFresh) eventY else res.scaledHeight.toFloat() - 48.0f
        eventFresh = false
        val f2 = frame
        measure(f2, res)
        f2.open = chat.getChatOpen() || HudEditor.isOpen()
        f2.ticks = updateCounter.toFloat() + partialTicks
        f2.opacity = mc.gameSettings.chatOpacity * 0.9f + 0.1f
        f2.colors = mc.gameSettings.chatColours
        val rowWanted = f2.rowFull > 0.0f && (typingHere(mc) || HudEditor.isOpen())
        val speed = speed()
        rowT = if (speed <= 0.0f) {
            if (rowWanted) 1.0f else 0.0f
        } else {
            Easing.clamp01(rowT + (if (rowWanted) dt * speed / 0.18f else -dt * speed / 0.15f))
        }
        f2.rowIn = rowT
        f2.row = f2.rowFull * Easing.outCubic(rowT)
        val st = style()
        place(f2, st, ex, ey, res, chat.getChatOpen(), dt, false)
        rowX = f2.left
        rowY = f2.bottom + ChatRenderer.rowTop() * f2.scale
        rowW = ChatRenderer.openBox(st, f2)[0] * f2.scale
        lastSf = sf
        lastScale = f2.scale
        lastLeft = f2.left
        lastBottom = f2.bottom
        val lines = AccessorGuiNewChat.of(chat).fvChatLines
        renderer.sync(lines, st, updateCounter, System.currentTimeMillis(), ClientClock.millis())
        val savedPx = Ui.px
        val savedOffset = Ui.offsetY
        val overItems = position.moved()
        if (overItems) {
            GlStateManager.disableDepth()
        }
        GlStateManager.pushMatrix()
        try {
            GlStateManager.translate(-ex, -ey + f2.bottom, 0.0f)
            GlStateManager.scale(f2.scale, f2.scale, 1.0f)
            Ui.px = sf * f2.scale
            Ui.offsetY = f2.bottom / f2.scale
            val clip = renderer.wantsClip()
            if (clip) {
                Ui.beginFrame()
            } else {
                Ui.beginFrameQuick(HudGl.program())
            }
            GlStateManager.disableAlpha()
            GlStateManager.enableBlend()
            GlStateManager.tryBlendFuncSeparate(770, 771, 1, 771)
            GlStateManager.enableTexture2D()
            GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f)
            try {
                if (chat.getChatOpen()) {
                    hover(mc)
                }
                val l = updateLook(hudLook, Ui.px, dt)
                renderer.draw(st, f2, l, dt, speed(), l.colors.accent, clip)
                drawGhost(mc)
            } finally {
                Ui.endFrame()
            }
        } finally {
            Ui.px = savedPx
            Ui.offsetY = savedOffset
            GlStateManager.popMatrix()
            GlStateManager.enableTexture2D()
            GlStateManager.enableBlend()
            GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0)
            GlStateManager.disableAlpha()
            GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f)
            if (overItems) {
                GlStateManager.enableDepth()
            }
            cost.add(System.nanoTime() - t0)
        }
        return true
    }

    private fun measure(f: ChatRenderer.Frame, res: ScaledResolution) {
        val mc = Minecraft.getMinecraft()
        val size = scale.getFloat()
        f.scale = Math.max(0.05f, mc.gameSettings.chatScale) * size
        f.chatWidth = Math.max(20.0f, Math.min(width.getFloat() * size, res.scaledWidth.toFloat() - 4.0f))
        val maxH = Math.max(20.0f, (res.scaledHeight.toFloat() - SCREEN_ROOM) / f.scale)
        f.heightOpen = Math.min(heightOpen.getFloat(), maxH)
        f.heightClosed = Math.min(heightClosed.getFloat(), maxH)
        f.rowFull = if (rowInBox()) ROW_GUI / f.scale else 0.0f
    }

    private fun place(f: ChatRenderer.Frame, st: ChatRenderer.Style, ex: Float, ey: Float, res: ScaledResolution, typing: Boolean, dt: Float, dry: Boolean) {
        var target: Float
        val sw = res.scaledWidth.toFloat()
        val sh = res.scaledHeight.toFloat()
        val box = ChatRenderer.openBox(st, f)
        val bw = box[0] * f.scale
        val above = box[1] * f.scale
        val bh = (box[1] + box[2]) * f.scale
        val moved = position.moved()
        if (moved) {
            f.left = position.x(sw, bw)
            f.bottom = position.y(sh, bh) + above
        } else {
            f.left = ex + 2.0f
            f.bottom = ey + 20.0f
        }
        if (dry) {
            return
        }
        if (f.rowFull > 0.0f) {
            target = 0.0f
            if (typing) {
                val rowTop = f.bottom + ChatRenderer.rowTop() * f.scale
                val rowBottom = rowTop + f.rowFull * f.scale
                val hb = hotbarRect(sw, sh)
                val buttons = typingHere(Minecraft.getMinecraft())
                for (pass in 0 until 4) {
                    var more = false
                    for (i in -1 until (if (buttons) screenButtonCount else 0)) {
                        val o = if (i < 0) hb else screenButtons[i]!!
                        val t = rowTop - target
                        val b = rowBottom - target
                        if (!(f.left < o[0] + o[2] && f.left + bw > o[0] && b > o[1] - 2.0f && t < o[1] + o[3])) continue
                        target += b - (o[1] - 2.0f)
                        more = true
                    }
                    if (more) {
                        continue
                    }
                    break
                }
            }
        } else {
            target = if (typing && moved) Math.max(0.0f, f.bottom - (sh - 28.0f)) else 0.0f
        }
        val speed = speed()
        if (speed <= 0.0f || !lift.isStarted()) {
            lift.snap(target)
        } else {
            lift.update(target, 26.0f * speed, dt)
        }
        f.bottom -= lift.value
        lastBox[0] = f.left
        lastBox[1] = f.bottom - above
        lastBox[2] = bw
        lastBox[3] = bh
    }

    private fun hotbarRect(sw: Float, sh: Float): FloatArray {
        val b = module.itemHud()?.takeIf { it.on() }?.boundsGui()
        if (b != null) {
            return b
        }
        val mc = Minecraft.getMinecraft()
        val tall = if (mc.playerController != null && mc.playerController.shouldDrawHUD()) 29.0f else 22.0f
        return floatArrayOf((sw.toInt() / 2).toFloat() - 91.0f, sh - tall, 182.0f, tall)
    }

    fun rowInBox(): Boolean {
        return typingBar.get() == TypingBar.IN_BOX && kind.get() == ScoreboardElement.Kind.THEMED && inputHooksIn()
    }

    private fun typingHere(mc: Minecraft): Boolean {
        return ourField != null && fieldScreen != null && mc.currentScreen === fieldScreen && fieldSeen === ourField
    }

    fun typingRow(): FloatArray? {
        val mc = Minecraft.getMinecraft()
        val open = rowInBox() && typingHere(mc)
        if ((!open && rowT <= 0.01f) || lastDraw == 0L || ClientClock.nanos() - lastDraw > 250000000L) {
            return null
        }
        return floatArrayOf(rowX, rowY, rowX + rowW, rowY + ROW_GUI)
    }

    fun boundsGui(): FloatArray? {
        if (lastDraw == 0L || ClientClock.nanos() - lastDraw > 250000000L) {
            return null
        }
        return lastBox.clone()
    }

    fun placeGui(left: Float, top: Float, w: Float, h: Float, sw: Float, sh: Float) {
        position.place(left, top, w, h, sw, sh)
    }

    fun scaleSetting(): SliderSetting {
        return scale
    }

    fun positionSetting(): HudPosition {
        return position
    }

    fun resetPlace() {
        position.reset()
        scale.reset()
        width.reset()
        heightOpen.reset()
    }

    fun resizeGui(left: Float, bottom: Float, w: Float, h: Float, changeW: Boolean, changeH: Boolean, sw: Float, sh: Float): FloatArray {
        val mc = Minecraft.getMinecraft()
        val res = ScaledResolution(mc)
        val f = ChatRenderer.Frame()
        measure(f, res)
        val size = Math.max(0.05f, scale.getFloat())
        if (changeW) {
            width.set(Math.round(Math.min(w, sw - left - 1.0f) / size - 4.0f * f.scale / size).toDouble())
        }
        if (changeH) {
            height(f, Math.min(h, bottom - 1.0f))
        }
        measure(f, res)
        val st = style()
        val box = ChatRenderer.openBox(st, f)
        val bw = box[0] * f.scale
        val bh = (box[1] + box[2]) * f.scale
        position.place(left, bottom - bh, bw, bh, sw, sh)
        return floatArrayOf(left, bottom - bh, bw, bh)
    }

    private fun height(f: ChatRenderer.Frame, h: Float) {
        heightOpen.set(Math.round(h / f.scale - ChatRenderer.boxExtra(f)).toDouble())
    }

    fun sizeLabel(): String {
        return width.getInt().toString() + " \u00d7 " + heightOpen.getInt() + " px"
    }

    fun answersHits(): Boolean {
        return active() && lastDraw != 0L && ClientClock.nanos() - lastDraw < 250000000L
    }

    fun hit(chat: GuiNewChat, mouseX: Int, mouseY: Int): IChatComponent? {
        val mc = Minecraft.getMinecraft()
        if (!chat.getChatOpen() || mc.gameSettings.chatVisibility == EntityPlayer.EnumChatVisibility.HIDDEN) {
            return null
        }
        val gx = mouseX.toFloat() / lastSf
        val gy = (mc.displayHeight - mouseY - 1).toFloat() / lastSf
        return renderer.partAt(gx / lastScale, (gy - lastBottom) / lastScale)
    }

    fun scroll(amount: Int) {
        if (!inSetChatLine) {
            renderer.scrollBy(amount)
        }
    }

    fun resetScroll() {
        renderer.scrollToBottom()
    }

    fun settingChatLine(inside: Boolean) {
        inSetChatLine = inside
    }

    private fun chatX(windowX: Float): Float {
        return windowX / lastSf / lastScale
    }

    private fun chatY(windowYFromTop: Float): Float {
        return (windowYFromTop / lastSf - lastBottom) / lastScale
    }

    private fun hover(mc: Minecraft) {
        val x = chatX(Mouse.getX().toFloat())
        val y = chatY((mc.displayHeight - Mouse.getY() - 1).toFloat())
        val themedBar = kind.get() == ScoreboardElement.Kind.THEMED && scrollbar.get()
        renderer.barState(themedBar && renderer.overBar(x, y) != 0, dragging)
        if (dragging && !Mouse.isButtonDown(0)) {
            dragging = false
        }
        if (dragging) {
            renderer.scrollToFraction(renderer.fractionForThumbTop(y - grab))
        }
    }

    fun screenMouse(screen: GuiScreen): Boolean {
        if (!answersHits()) {
            return false
        }
        val mc = Minecraft.getMinecraft()
        val chat = mc.ingameGUI.getChatGUI()
        if (!chat.getChatOpen()) {
            dragging = false
            return false
        }
        val button = Mouse.getEventButton()
        val down = Mouse.getEventButtonState()
        val x = chatX(Mouse.getEventX().toFloat())
        val y = chatY((mc.displayHeight - Mouse.getEventY() - 1).toFloat())
        if (dragging && button == 0 && !down) {
            dragging = false
            return true
        }
        if (button != 0 || !down) {
            return false
        }
        if (renderer.overPill(x, y)) {
            renderer.scrollToBottom()
            chat.resetScroll()
            return true
        }
        val themedBar = kind.get() == ScoreboardElement.Kind.THEMED && scrollbar.get()
        val bar = if (themedBar) renderer.overBar(x, y) else 0
        if (bar == 1) {
            dragging = true
            grab = y - renderer.barY
            return true
        }
        if (bar == 2) {
            grab = renderer.barH / 2.0f
            renderer.scrollToFraction(renderer.fractionForThumbTop(y - grab))
            dragging = true
            return true
        }
        return false
    }

    fun initInput(screen: GuiChat, old: GuiTextField?, width: Int, height: Int): GuiTextField? {
        ourField = null
        fieldScreen = null
        if (old == null || !active() || !rowInBox() || old.getEnableBackgroundDrawing() || Minecraft.getMinecraft().currentScreen !== screen) {
            return null
        }
        val r = rowNow()
        val mc = Minecraft.getMinecraft()
        val fw = Math.max(24, Math.round(r[2]) - 8 - COUNTER_W)
        val f = GuiTextField(0, mc.fontRendererObj, Math.round(r[0]) + TEXT_PAD, Math.round(r[1] + TEXT_TOP), fw, 12)
        f.setMaxStringLength(old.getMaxStringLength())
        f.setEnableBackgroundDrawing(false)
        f.setCanLoseFocus(false)
        f.setFocused(old.isFocused())
        f.setText(old.getText())
        ourField = f
        fieldSeen = f
        fieldScreen = screen
        return f
    }

    private fun rowNow(): FloatArray {
        if (lastDraw != 0L && ClientClock.nanos() - lastDraw < 1000000000L && rowW > 0.0f) {
            return floatArrayOf(rowX, rowY, rowW)
        }
        val mc = Minecraft.getMinecraft()
        val res = ScaledResolution(mc)
        val f = ChatRenderer.Frame()
        measure(f, res)
        val st = style()
        place(f, st, 0.0f, res.scaledHeight.toFloat() - 48.0f, res, true, 0.0f, true)
        return floatArrayOf(f.left, f.bottom + ChatRenderer.rowTop() * f.scale, ChatRenderer.openBox(st, f)[0] * f.scale)
    }

    private fun inBox(screen: GuiChat, field: GuiTextField?): Boolean =
        field != null && field === ourField && screen === fieldScreen && active() && rowInBox() &&
            Minecraft.getMinecraft().currentScreen === screen && field.getVisible()

    fun inputBackground(screen: GuiChat, field: GuiTextField?, color: Int): Int =
        if (inBox(screen, field)) color and 0xFFFFFF else color

    fun inputStart(screen: GuiChat, field: GuiTextField?, width: Int, height: Int, buttons: List<@JvmSuppressWildcards GuiButton?>?): GuiTextField? {
        fieldSeen = field
        if (field == null || !inBox(screen, field)) {
            inputScreen = null
            return null
        }
        var n = 0
        if (buttons != null) {
            for (b in buttons) {
                if (b == null || !b.visible || n >= screenButtons.size) continue
                screenButtons[n++] = floatArrayOf(b.xPosition.toFloat(), b.yPosition.toFloat(), b.getButtonWidth().toFloat(), 20.0f)
            }
        }
        screenButtonCount = n
        var swapped: GuiTextField? = null
        var visibleField: GuiTextField = field
        val fw = Math.max(24, Math.round(rowW) - 8 - COUNTER_W)
        if (fw != field.getWidth()) {
            val f2 = GuiTextField(0, Minecraft.getMinecraft().fontRendererObj, field.xPosition, field.yPosition, fw, 12)
            f2.setMaxStringLength(field.getMaxStringLength())
            f2.setEnableBackgroundDrawing(false)
            f2.setCanLoseFocus(false)
            f2.setFocused(field.isFocused())
            f2.setText(field.getText())
            f2.setCursorPosition(field.getCursorPosition())
            f2.setSelectionPos(field.getSelectionEnd())
            ourField = f2
            fieldSeen = f2
            visibleField = f2
            swapped = f2
        }
        val now = ClientClock.nanos()
        if (screen !== inputScreen) {
            inputScreen = screen
            inputSince = now
        }
        val speed = speed()
        inputT = if (speed <= 0.0f) 1.0f else Easing.clamp01((now - inputSince).toFloat() / 1.0E9f * speed / 0.18f)
        visibleField.xPosition = Math.round(rowX) + TEXT_PAD
        visibleField.yPosition = Math.round(rowY + TEXT_TOP)
        val acc = AccessorGuiTextField.of(visibleField)
        val text = visibleField.getText()
        val from = Math.max(0, Math.min(text.length, acc.fvLineScrollOffset))
        ghostText = Minecraft.getMinecraft().fontRendererObj.trimStringToWidth(text.substring(from), visibleField.getWidth())
        ghostX = visibleField.xPosition
        ghostY = visibleField.yPosition
        return swapped
    }

    private fun restoreScreenState() {
        GlStateManager.enableTexture2D()
        GlStateManager.enableBlend()
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0)
        GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f)
    }

    fun inputText(screen: GuiChat, field: GuiTextField?, before: Boolean) {
        if (before) {
            abortInput()
            if (field == null || !inBox(screen, field)) return
            val acc = AccessorGuiTextField.of(field)
            savedCounter = acc.fvCursorCounter
            savedColor = acc.fvEnabledColor
            movedField = field
            acc.fvCursorCounter = 6
            val e = Easing.outCubic(inputT)
            if (e < 1.0f) {
                val savedAlpha = savedColor ushr 24
                val alpha = Math.max(4, Math.round((if (savedAlpha == 0) 255 else savedAlpha).toFloat() * e))
                acc.fvEnabledColor = (alpha shl 24) or (savedColor and 0xFFFFFF)
                GlStateManager.pushMatrix()
                GlStateManager.translate(0.0f, (1.0f - e) * 5.0f, 0.0f)
                textMoved = true
            }
            if (field.getSelectedText().isEmpty()) {
                val text = field.getText()
                val from = acc.fvLineScrollOffset
                if (from >= 0 && from <= text.length) {
                    val shown = Minecraft.getMinecraft().fontRendererObj.trimStringToWidth(text.substring(from), field.getWidth())
                    val cutLeft = from > 0
                    val cutRight = from + shown.length < text.length
                    if (cutLeft || cutRight) {
                        val sf = ScaledResolution(Minecraft.getMinecraft()).scaleFactor.toFloat()
                        val l = field.xPosition.toFloat() * sf
                        val r = (field.xPosition + field.getWidth()).toFloat() * sf
                        edgeFade = Ui.beginFadeX(l, if (cutLeft) EDGE_FADE * sf else 0.0f, r, if (cutRight) EDGE_FADE * sf else 0.0f)
                    }
                }
            }
            return
        }
        val themed = field != null && movedField === field && inBox(screen, field)
        val slide = if (textMoved) (1.0f - Easing.outCubic(inputT)) * 5.0f else 0.0f
        abortInput()
        if (themed && field != null) {
            drawCaret(field, AccessorGuiTextField.of(field), slide)
            drawCounter(field)
        }
    }

    private fun drawCounter(field: GuiTextField) {
        val n = field.getText().length
        val max = field.getMaxStringLength()
        if (n < max - COUNTER_FROM) {
            return
        }
        val mc = Minecraft.getMinecraft()
        val sf = ScaledResolution(mc).scaleFactor.toFloat()
        val savedPx = Ui.px
        val savedOffset = Ui.offsetY
        Ui.px = sf
        Ui.offsetY = 0.0f
        Ui.beginFrameQuick(HudGl.program())
        try {
            val l = updateLook(hudLook, sf, 0.0f)
            val s = n.toString() + "/" + max
            val size = 6.6f
            val x = rowX + rowW - 4.0f - Ui.width(s, size)
            val color = if (n >= max) l.colors.accent or -0x1000000 else ColorUtil.withAlpha(l.colors.text, 0.55f)
            Ui.textMiddle(s, x, rowY + 6.5f, size, ColorUtil.mulAlpha(color, Easing.outCubic(inputT)), false)
        } finally {
            Ui.endFrame()
            Ui.px = savedPx
            Ui.offsetY = savedOffset
            restoreScreenState()
        }
    }

    private fun drawCaret(field: GuiTextField, acc: AccessorGuiTextField, slide: Float) {
        if (!field.isFocused()) {
            return
        }
        val mc = Minecraft.getMinecraft()
        val fr = mc.fontRendererObj
        val text = field.getText()
        val from = acc.fvLineScrollOffset
        val cursor = field.getCursorPosition()
        if (from < 0 || from > text.length) {
            return
        }
        val shown = fr.trimStringToWidth(text.substring(from), field.getWidth())
        val j = cursor - from
        if (j < 0 || j > shown.length) {
            return
        }
        val now = ClientClock.nanos()
        if (!text.equals(lastText) || cursor != lastCursor) {
            lastText = text
            lastCursor = cursor
            caretMoved = now
        }
        val t = (now - caretMoved).toFloat() / 1.0E9f
        val blink = if (t < 0.5f) 1.0f else Easing.smoothstep(0.2f, 0.8f,
            0.5f + 0.5f * Math.cos((t - 0.5f).toDouble() * Math.PI * 2.0 / 1.06f.toDouble()).toFloat())
        val sf = ScaledResolution(mc).scaleFactor.toFloat()
        val savedPx = Ui.px
        val savedOffset = Ui.offsetY
        Ui.px = sf
        Ui.offsetY = 0.0f
        Ui.beginFrameQuick(HudGl.program())
        try {
            val l = updateLook(hudLook, sf, 0.0f)
            val w = Math.max(1.0f, Math.round(sf * 0.5f).toFloat()) / sf
            val x = (field.xPosition + fr.getStringWidth(shown.substring(0, j))).toFloat() - (if (j > 0) 0.25f else 0.0f)
            val y = field.yPosition.toFloat() - 1.0f + slide
            val color = ColorUtil.mulAlpha(l.colors.accent or -0x1000000, blink * Easing.outCubic(inputT))
            Ui.roundRect(x, y, w, 10.0f, w / 2.0f, color)
        } finally {
            Ui.endFrame()
            Ui.px = savedPx
            Ui.offsetY = savedOffset
            restoreScreenState()
        }
    }

    private fun drawGhost(mc: Minecraft) {
        val screenUp = inputScreen != null && mc.currentScreen === inputScreen
        if (screenUp) {
            return
        }
        inputScreen = null
        if (rowT <= 0.01f || ghostText.isEmpty() || typingHere(mc)) {
            return
        }
        GlStateManager.pushMatrix()
        GlStateManager.scale(1.0f / frame.scale, 1.0f / frame.scale, 1.0f)
        GlStateManager.translate(0.0f, -frame.bottom, 0.0f)
        try {
            val alpha = Math.round(255.0f * rowT * rowT * rowT)
            if (alpha >= 4) {
                mc.fontRendererObj.drawStringWithShadow(ghostText, ghostX.toFloat(), ghostY.toFloat(), (alpha shl 24) or 0xE0E0E0)
                GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f)
                GlStateManager.enableBlend()
                GlStateManager.tryBlendFuncSeparate(770, 771, 1, 771)
            }
        } finally {
            GlStateManager.popMatrix()
        }
    }

    fun inputClearance(): Float {
        return 17.0f
    }

    override fun onWorldChange() {
        dragging = false
    }

    fun previewTestForTest(button: Int) {
        lastPreview?.test(button)
    }

    fun typingForTest(): String {
        val mc = Minecraft.getMinecraft()
        val sb = StringBuilder("typing bar ").append(typingBar.get().name)
        val res = ScaledResolution(mc)
        sb.append(", screen ").append(res.scaledWidth).append(" x ").append(res.scaledHeight)
        sb.append(String.format(Locale.ROOT, ", chat %.0f wide, view %.0f open / %.0f closed (chat units, scale %.2f)", frame.chatWidth, frame.heightOpen, frame.heightClosed, frame.scale))
        val screen = mc.currentScreen
        if (screen !is GuiChat) {
            return sb.append(", chat closed, row in ").append(String.format(Locale.ROOT, "%.2f", rowT)).toString()
        }
        val f = fieldSeen
        val ours = f != null && f === ourField
        sb.append(if (ours) ", the field is in the row" else ", vanilla's field")
        if (f != null) {
            sb.append(" at ").append(f.xPosition).append(", ").append(f.yPosition).append(", ").append(f.getWidth()).append(" wide")
            sb.append(", dark bar ").append(if ((inputBackground(screen, f, Int.MIN_VALUE) ushr 24) == 0) "never drawn" else "drawn")
        }
        val r = typingRow()
        if (r != null) {
            sb.append(String.format(Locale.ROOT, ", row %.1f, %.1f to %.1f, %.1f (in %.2f)", r[0], r[1], r[2], r[3], rowT))
            if (f != null) {
                val inside = f.xPosition.toFloat() >= r[0] && (f.xPosition + f.getWidth()).toFloat() <= r[2] && f.yPosition.toFloat() >= r[1] && (f.yPosition + 8).toFloat() <= r[3]
                sb.append(if (inside) ", field inside the row (OK)" else ", field outside the row (FAIL)")
            }
        }
        if (f != null) {
            val n = f.getText().length
            sb.append(", ").append(n).append(" characters, scrolled by ").append(AccessorGuiTextField.of(f).fvLineScrollOffset)
            sb.append(if (ours && n >= f.getMaxStringLength() - COUNTER_FROM) ", counter shown" else ", no counter")
        }
        return sb.toString()
    }

    fun stateForTest(): String {
        val s = "hooks " + (if (hooksIn()) "in" else "MISSING") + ", input hooks " + (if (inputHooksIn()) "in" else "MISSING") +
            ", " + renderer.describeForTest() + ", cost " + cost.describe()
        cost.reset()
        return s
    }

    fun windowPointForTest(clickValue: String): IntArray? {
        val p = renderer.findForTest(clickValue)
        if (p == null) {
            return null
        }
        val mc = Minecraft.getMinecraft()
        val gx = p[0] * lastScale
        val gy = p[1] * lastScale + lastBottom
        val wx = Math.round(gx * lastSf)
        val wy = mc.displayHeight - 1 - Math.round(gy * lastSf)
        return intArrayOf(wx, wy)
    }

    fun pillPointForTest(): IntArray? {
        if (renderer.pillW <= 0.0f) {
            return null
        }
        val mc = Minecraft.getMinecraft()
        val gx = (renderer.pillX + renderer.pillW / 2.0f) * lastScale
        val gy = (renderer.pillY + renderer.pillH / 2.0f) * lastScale + lastBottom
        return intArrayOf(Math.round(gx * lastSf), mc.displayHeight - 1 - Math.round(gy * lastSf))
    }

    fun clickPillForTest() {
        renderer.scrollToBottom()
        Minecraft.getMinecraft().ingameGUI.getChatGUI().resetScroll()
    }

    enum class Background(private val label: String, private val detail: String) : Displayable {
        PANEL("Panel", "One rounded panel behind the lines"),
        BUBBLES("Bubbles", "Each message in its own rounded bubble"),
        NONE("None", "Text only, with a shadow");

        override fun displayName(): String = label
        override fun description(): String = detail
    }

    enum class TypingBar(private val label: String, private val detail: String) : Displayable {
        IN_BOX("Part of the chat box", "The chat box's bottom row: as wide as the chat, wherever it is"),
        FULL_WIDTH("Full width (vanilla)", "Minecraft's own dark bar across the bottom of the screen");

        override fun displayName(): String = label
        override fun description(): String = detail
    }

    enum class Clock(private val label: String, private val detail: String) : Displayable {
        H24("24-hour", "13:04"),
        H12("12-hour", "1:04");

        override fun displayName(): String = label
        override fun description(): String = detail
    }

    internal class Row(id: String, name: String, description: String, private val widget: Supplier<Widget>) :
        WidgetSetting(id, name, description) {
        override fun createWidget(): Widget {
            val w = widget.get()
            if (w is RowWidget) w.row = this
            return w
        }
    }

    companion object {
        const val ROW_GUI = 13.0f
        const val TEXT_TOP = 3.0f
        const val TEXT_PAD = 4
        private const val COUNTER_W = 26
        private const val COUNTER_FROM = 20
        private const val EDGE_FADE = 8.0f
        private const val SCREEN_ROOM = 34.0f
    }
}
