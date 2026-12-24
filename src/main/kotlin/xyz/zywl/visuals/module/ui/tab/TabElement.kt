/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.ui.tab

import java.lang.reflect.Field
import java.util.Comparator
import java.util.UUID
import java.util.function.BooleanSupplier
import java.util.function.Supplier
import kotlin.math.max
import kotlin.math.min
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiPlayerTabOverlay
import net.minecraft.client.gui.ScaledResolution
import net.minecraft.client.network.NetworkPlayerInfo
import net.minecraft.client.renderer.GlStateManager
import net.minecraft.entity.player.EntityPlayer
import net.minecraft.entity.player.EnumPlayerModelParts
import net.minecraft.scoreboard.IScoreObjectiveCriteria
import net.minecraft.util.IChatComponent
import net.minecraft.world.WorldSettings
import xyz.zywl.visuals.compat.ReflectionHelper
import xyz.zywl.visuals.compat.RenderGameOverlayEvent
import xyz.zywl.visuals.core.ClientClock
import xyz.zywl.visuals.core.Core
import xyz.zywl.visuals.gui.Ui
import xyz.zywl.visuals.gui.widget.Widget
import xyz.zywl.visuals.hud.CostMeter
import xyz.zywl.visuals.hud.HudGl
import xyz.zywl.visuals.hud.HudLook
import xyz.zywl.visuals.module.MiniSection
import xyz.zywl.visuals.module.ui.LabyCompat
import xyz.zywl.visuals.module.ui.RowWidget
import xyz.zywl.visuals.module.ui.UiElement
import xyz.zywl.visuals.module.ui.UiModule
import xyz.zywl.visuals.module.ui.scoreboard.ScoreboardElement
import xyz.zywl.visuals.module.watermark.WaterMarkModule
import xyz.zywl.visuals.setting.BooleanSetting
import xyz.zywl.visuals.setting.Displayable
import xyz.zywl.visuals.setting.ModeSetting
import xyz.zywl.visuals.setting.SliderSetting
import xyz.zywl.visuals.setting.WidgetSetting

class TabElement(module: UiModule, section: MiniSection) : UiElement(module, section) {
    lateinit var kind: ModeSetting<ScoreboardElement.Kind>
    lateinit var background: BooleanSetting
    lateinit var opacity: SliderSetting
    lateinit var look: ModeSetting<HudLook.Mode>
    lateinit var radius: SliderSetting
    lateinit var border: BooleanSetting
    lateinit var glass: ModeSetting<WaterMarkModule.GlassMode>
    lateinit var glint: ModeSetting<HudLook.Glint>
    lateinit var font: ModeSetting<ScoreboardElement.Font>
    lateinit var shadow: BooleanSetting
    lateinit var scores: BooleanSetting
    lateinit var headerFooter: BooleanSetting
    lateinit var heads: ModeSetting<Heads>
    lateinit var headShape: ModeSetting<HeadShape>
    lateinit var hat: BooleanSetting
    lateinit var ping: ModeSetting<Ping>
    lateinit var alternate: BooleanSetting
    lateinit var highlightMe: BooleanSetting
    lateinit var animate: BooleanSetting

    private val renderer = TabRenderer()
    @JvmField val hudLook = HudLook()
    private val style = TabRenderer.Style()
    private var lastFrame = 0L
    private var drewThisFrame = false
    private var current: TabRenderer.Frame? = null
    private var readAt = 0L
    private var readPlayers = 0
    private var readWidth = 0
    private val gatherCost = CostMeter()
    private val cost = CostMeter()

    @JvmField
    var lastPreview: TabPreviewWidget? = null

    override fun addSettings() {
        val top = section.name
        own(
            Row("tab.preview", "Preview", "The player list as it looks in game; the buttons try its animations.", Supplier { TabPreviewWidget(this) })
                .keywords("tab", "player list", "tablist", "preview"),
            top,
        )
        val st = "Style"
        val styleSetting: ModeSetting<ScoreboardElement.Kind> = ModeSetting(
            "tab.style",
            "Style",
            "Vanilla's boxes, or the island's themed look.",
            ScoreboardElement.Kind::class.java,
            ScoreboardElement.Kind.THEMED,
        ).keywords("tab", "player list", "themed")
        kind = own(styleSetting, st)
        val themed = BooleanSupplier { kind.get() == ScoreboardElement.Kind.THEMED }
        background = own(BooleanSetting("tab.background", "Background", "The panels behind the list (off: text only).", true), st)
        val bgOn = on(background)
        val opacitySetting: SliderSetting = SliderSetting("tab.opacity", "Background Opacity", "How solid the background is (100%: as the style has it).", 0.1, 1.0, 1.0, 0.05)
            .visibleWhen(bgOn)
        opacity = own(opacitySetting, st)
        val lookSetting: ModeSetting<HudLook.Mode> = ModeSetting(
            "tab.look",
            "Look",
            "The island's own look, or the list's own corner radius, border and glass.",
            HudLook.Mode::class.java,
            HudLook.Mode.SAME,
        ).visibleWhen(and(themed, bgOn))
        look = own(lookSetting, st)
        val custom = and(and(themed, bgOn), BooleanSupplier { look.get() == HudLook.Mode.CUSTOM })
        val radiusSetting: SliderSetting = SliderSetting("tab.radius", "Corner Radius", "How round its corners are.", 0.0, 10.0, 4.0, 0.5).visibleWhen(custom)
        radius = own(radiusSetting, st)
        val borderSetting: BooleanSetting = BooleanSetting("tab.border", "Border", "A thin outline.", true).visibleWhen(custom)
        border = own(borderSetting, st)
        val glassSetting: ModeSetting<WaterMarkModule.GlassMode> = ModeSetting(
            "tab.glass",
            "Glass",
            "Frosted glass behind it (from the frame's one shared blur).",
            WaterMarkModule.GlassMode::class.java,
            WaterMarkModule.GlassMode.AUTO,
        ).visibleWhen(custom)
        glass = own(glassSetting, st)
        val glintSetting: ModeSetting<HudLook.Glint> = ModeSetting(
            "tab.glint",
            "Glint",
            "The island's glint, in sync with it.",
            HudLook.Glint::class.java,
            HudLook.Glint.SAME,
        )
        glintSetting.visibleWhen<ModeSetting<HudLook.Glint>>(and(themed, bgOn))
        glintSetting.keywords<ModeSetting<HudLook.Glint>>("shine")
        glint = own(glintSetting, st)
        val tx = "Text"
        val fontSetting: ModeSetting<ScoreboardElement.Font> = ModeSetting(
            "tab.font",
            "Font",
            "Minecraft's font or the mod's.",
            ScoreboardElement.Font::class.java,
            ScoreboardElement.Font.MOD,
        ).keywords("mod font")
        font = own(fontSetting, tx)
        shadow = own(BooleanSetting("tab.shadow", "Text Shadow", "A drop shadow under the names (vanilla has one).", true), tx)
        val scoresSetting: BooleanSetting = BooleanSetting("tab.scores", "Scores", "The list's numbers or hearts (a server's tab-list objective).", true)
            .keywords("hearts", "health", "numbers")
        scores = own(scoresSetting, tx)
        val headerSetting: BooleanSetting = BooleanSetting("tab.headerFooter", "Header and Footer", "The server's text above and below the list (Themed: strips of their own).", true)
            .keywords("header", "footer")
        headerFooter = own(headerSetting, tx)
        val he = "Player Heads"
        val headsSetting: ModeSetting<Heads> = ModeSetting("tab.heads", "Player Heads", "Faces before the names.", Heads::class.java, Heads.AUTO)
            .keywords("faces", "skins", "player heads")
        heads = own(headsSetting, he)
        val headsOn = BooleanSupplier { heads.get() != Heads.OFF }
        val shapeSetting: ModeSetting<HeadShape> = ModeSetting("tab.headShape", "Head Corners", "Square or rounded.", HeadShape::class.java, HeadShape.ROUNDED)
            .visibleWhen(headsOn)
        headShape = own(shapeSetting, he)
        val hatSetting: BooleanSetting = BooleanSetting("tab.hat", "Hat Layer", "The skin's hat layer over the face.", true).visibleWhen(headsOn)
        hat = own(hatSetting, he)
        val pingSetting: ModeSetting<Ping> = ModeSetting("tab.ping", "Ping", "How each player's ping shows.", Ping::class.java, Ping.BARS)
            .keywords("latency", "ms", "connection")
        ping = own(pingSetting, "Ping")
        val ro = "Rows"
        val alternateSetting: BooleanSetting = BooleanSetting("tab.alternate", "Alternating Shading", "Every other row a little lighter.", true).visibleWhen(themed)
        alternate = own(alternateSetting, ro)
        val highlightSetting = BooleanSetting("tab.highlightMe", "Highlight Me", "Your own row with an accent bar.", true)
        highlightSetting.visibleWhen<BooleanSetting>(themed)
        highlightSetting.keywords<BooleanSetting>("my row", "own row")
        highlightMe = own(highlightSetting, ro)
        val animateSetting: BooleanSetting = BooleanSetting("tab.animate", "Animations", "Opening and closing, joins and leaves, ping and score changes.", true)
            .keywords("animation", "open", "close")
        animate = own(animateSetting, "Animations")
    }

    fun gather(mc: Minecraft, screenW: Float): TabRenderer.Frame {
        val f = TabRenderer.Frame()
        val player = mc.thePlayer
        val infos = ArrayList(player.sendQueue.playerInfoMap)
        infos.sortWith(ORDER)
        val sb = mc.theWorld.scoreboard
        val obj = sb.getObjectiveInDisplaySlot(0)
        f.scores = if (obj == null) 0 else if (obj.renderType == IScoreObjectiveCriteria.EnumRenderType.HEARTS) 2 else 1
        val online = mc.isIntegratedServerRunning || mc.netHandler.networkManager.isencrypted
        f.heads = heads.get() == Heads.ALWAYS || heads.get() == Heads.AUTO && online
        val tab = mc.ingameGUI.tabList
        val loaded = HashMap<UUID, EntityPlayer>()
        for (p in mc.theWorld.playerEntities) {
            loaded[p.uniqueID] = p
        }
        for (info in infos) {
            val gp = info.gameProfile
            val e = TabRenderer.Entry(if (gp.id == null) gp.name else gp.id.toString())
            e.name = tab.getPlayerName(info)
            e.skin = info.locationSkin
            e.ping = info.responseTime
            e.spectator = info.gameType == WorldSettings.GameType.SPECTATOR
            e.score = if (obj != null) sb.getValueFromObjective(gp.name, obj).scorePoints else 0
            val body = if (gp.id == null) null else loaded[gp.id]
            e.hat = body == null || body.isWearing(EnumPlayerModelParts.HAT)
            e.upsideDown = body != null && body.isWearing(EnumPlayerModelParts.CAPE) && (gp.name == "Dinnerbone" || gp.name == "Grumm")
            e.me = gp.id != null && gp.id == player.uniqueID
            f.entries.add(e)
        }
        f.header = lines(mc, field(tab, true), screenW)
        f.footer = lines(mc, field(tab, false), screenW)
        return f
    }

    fun style(l: HudLook): TabRenderer.Style {
        val s = style
        s.themed = kind.get() == ScoreboardElement.Kind.THEMED
        s.modFont = font.get() == ScoreboardElement.Font.MOD
        s.shadow = shadow.get()
        s.roundedHeads = headShape.get() == HeadShape.ROUNDED
        s.hat = hat.get()
        s.alternate = alternate.get()
        s.highlightMe = highlightMe.get()
        s.headerFooter = headerFooter.get()
        s.showScores = scores.get()
        s.ping = ping.get().ordinal
        s.bgOpacity = opacity.getFloat()
        val tags = module.nametag()
        s.names = if (tags != null && tags.colorsTabAndChat()) tags else null
        return s
    }

    fun updateLook(l: HudLook, px: Float, dt: Float): HudLook {
        val wm = Core.instance!!.waterMark!!
        l.update(look.get(), true, wm.lookOpacity(), radius.getFloat(), border.get(), glass.get(), glint.get(), px, dt)
        l.background = background.get()
        if (!l.background) {
            l.glass = false
            l.shadow = false
        }
        return l
    }

    fun speed(): Float = if (animate.get()) module.speed() else 0.0f

    override fun wantsGlass(): Boolean {
        return kind.get() == ScoreboardElement.Kind.THEMED && background.get() && hudLook.glass && renderer.visible()
    }

    override fun onRenderOverlay(partialTicks: Float) {
        drewThisFrame = false
    }

    override fun notice(): String? {
        if (labyModDraws()) {
            return "LabyMod's own tab list is on, so LabyMod draws the player list and this one stays out of the way (two at once would overlap). To use this one, turn off Tab List in LabyMod's settings (Multiplayer)."
        }
        return null
    }

    override fun onOverlayElement(type: RenderGameOverlayEvent.ElementType, partialTicks: Float): Boolean {
        if (type != RenderGameOverlayEvent.ElementType.PLAYER_LIST) {
            return false
        }
        val mc = Minecraft.getMinecraft()
        if (mc.thePlayer == null || mc.theWorld == null || labyModDraws()) {
            return false
        }
        val res = ScaledResolution(mc)
        val t0 = System.nanoTime()
        val now = ClientClock.nanos()
        val players = mc.thePlayer.sendQueue.playerInfoMap.size
        if (current == null || now - readAt > 100000000L || players != readPlayers || res.scaledWidth != readWidth) {
            current = gather(mc, res.scaledWidth.toFloat())
            readAt = now
            readPlayers = players
            readWidth = res.scaledWidth
        }
        gatherCost.add(System.nanoTime() - t0)
        draw(current, res)
        drewThisFrame = true
        return true
    }

    override fun onRenderHud(partialTicks: Float) {
        if (!drewThisFrame && renderer.visible() && !labyModDraws()) {
            draw(null, ScaledResolution(Minecraft.getMinecraft()))
        }
    }

    private fun draw(frame: TabRenderer.Frame?, res: ScaledResolution) {
        val t0 = System.nanoTime()
        val now = ClientClock.nanos()
        val dt = if (lastFrame == 0L) 0.0f else min(0.1f, (now - lastFrame).toFloat() / 1.0E9f)
        lastFrame = now
        val savedPx = Ui.px
        val savedOffset = Ui.offsetY
        Ui.px = res.scaleFactor.toFloat()
        Ui.offsetY = 0.0f
        Ui.beginFrameQuick(HudGl.program())
        GlStateManager.disableAlpha()
        GlStateManager.enableBlend()
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 771)
        GlStateManager.enableTexture2D()
        GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f)
        try {
            val l = updateLook(hudLook, Ui.px, dt)
            val speed = speed()
            renderer.update(frame, dt, speed)
            renderer.draw(style(l), l, res.scaledWidth.toFloat(), 1.0f, dt, speed)
        } catch (e: RuntimeException) {
            Core.LOG.error("UI: the player list failed to draw", e)
        } finally {
            Ui.endFrame()
            Ui.px = savedPx
            Ui.offsetY = savedOffset
            GlStateManager.enableAlpha()
            GlStateManager.enableBlend()
            GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0)
            GlStateManager.enableTexture2D()
            GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f)
            cost.add(System.nanoTime() - t0)
        }
    }

    override fun onWorldChange() {
        renderer.clear()
        current = null
    }

    override fun applyTheme() {
        kind.set(ScoreboardElement.Kind.THEMED)
        font.set(ScoreboardElement.Font.MOD)
    }

    fun previewTestForTest(button: Int) {
        lastPreview?.test(button)
    }

    fun stateForTest(): String {
        val s = String.format(
            "open %.2f, drawn %.1f \u00d7 %.1f at %.1f, %.1f, cost %s (reading the list: %s)",
            renderer.openAmount(),
            renderer.lastW,
            renderer.lastH,
            renderer.lastX,
            renderer.lastY,
            cost.describe(),
            gatherCost.describe(),
        )
        cost.reset()
        gatherCost.reset()
        return s
    }

    enum class Heads(private val label: String, private val details: String) : Displayable {
        AUTO("Auto", "As vanilla: heads only on online-mode servers"),
        ALWAYS("Always", "Heads everywhere (players without a skin get Steve's or Alex's)"),
        OFF("Off", "No heads"),
        ;

        override fun displayName(): String = label

        override fun description(): String = details
    }

    enum class HeadShape(private val label: String, private val details: String) : Displayable {
        SQUARE("Square", "Square, like vanilla"),
        ROUNDED("Rounded", "Softly rounded corners"),
        ;

        override fun displayName(): String = label

        override fun description(): String = details
    }

    enum class Ping(private val label: String, private val details: String) : Displayable {
        BARS("Vanilla Bars", "Signal bars (the resource pack's with the Vanilla style)"),
        NUMBER("Number", "The ping in ms: green below 80, yellow below 150, orange below 250, red above"),
        BOTH("Bars + Number", "Both"),
        HIDDEN("Hidden", "No ping"),
        ;

        override fun displayName(): String = label

        override fun description(): String = details
    }

    class Row(id: String, name: String, description: String, private val widget: Supplier<Widget>) : WidgetSetting(id, name, description) {
        override fun createWidget(): Widget {
            val w = widget.get()
            if (w is RowWidget) {
                w.row = this
            }
            return w
        }
    }

    companion object {
        @JvmField val ORDER: Comparator<NetworkPlayerInfo> = Comparator { a, b ->
            val sa = a.gameType == WorldSettings.GameType.SPECTATOR
            val sb = b.gameType == WorldSettings.GameType.SPECTATOR
            if (sa != sb) {
                return@Comparator if (sa) 1 else -1
            }
            val ta = a.playerTeam
            val tb = b.playerTeam
            val c = (if (ta != null) ta.registeredName else "").compareTo(if (tb != null) tb.registeredName else "")
            if (c != 0) c else a.gameProfile.name.compareTo(b.gameProfile.name)
        }

        private var headerField: Field? = null
        private var footerField: Field? = null
        private var lookedUp = false

        private fun on(b: BooleanSetting): BooleanSupplier = BooleanSupplier { b.get() }

        private fun and(a: BooleanSupplier, b: BooleanSupplier): BooleanSupplier = BooleanSupplier { a.asBoolean && b.asBoolean }

        private fun labyModDraws(): Boolean = LabyCompat.customTabList()

        private fun field(tab: GuiPlayerTabOverlay, header: Boolean): IChatComponent? {
            if (!lookedUp) {
                lookedUp = true
                try {
                    headerField = ReflectionHelper.findField(GuiPlayerTabOverlay::class.java, "header", "field_175256_i")
                    footerField = ReflectionHelper.findField(GuiPlayerTabOverlay::class.java, "footer", "field_175255_h")
                } catch (e: RuntimeException) {
                    Core.LOG.warn("UI: the tab list's header and footer can't be read here", e)
                }
            }
            val f = if (header) headerField else footerField
            if (f == null) {
                return null
            }
            return try {
                f.get(tab) as IChatComponent?
            } catch (e: IllegalAccessException) {
                null
            } catch (e: RuntimeException) {
                null
            }
        }

        private fun lines(mc: Minecraft, c: IChatComponent?, screenW: Float): List<String>? {
            if (c == null) {
                return null
            }
            return mc.fontRendererObj.listFormattedStringToWidth(c.formattedText, max(50, screenW.toInt() - 50))
        }
    }
}
