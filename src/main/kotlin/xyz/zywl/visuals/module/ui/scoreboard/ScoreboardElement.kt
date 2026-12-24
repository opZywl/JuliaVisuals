/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.ui.scoreboard

import java.util.Locale
import java.util.function.BooleanSupplier
import java.util.function.Supplier
import xyz.zywl.visuals.compat.RenderGameOverlayEvent
import xyz.zywl.visuals.core.ClientClock
import xyz.zywl.visuals.core.Core
import xyz.zywl.visuals.gui.Ui
import xyz.zywl.visuals.gui.widget.Widget
import xyz.zywl.visuals.hud.HudEditor
import xyz.zywl.visuals.hud.HudGl
import xyz.zywl.visuals.hud.HudLook
import xyz.zywl.visuals.hud.HudPosition
import xyz.zywl.visuals.module.MiniSection
import xyz.zywl.visuals.module.ui.LabyCompat
import xyz.zywl.visuals.module.ui.RowWidget
import xyz.zywl.visuals.module.ui.UiElement
import xyz.zywl.visuals.module.ui.UiHooks
import xyz.zywl.visuals.module.ui.UiModule
import xyz.zywl.visuals.module.watermark.WaterMarkModule
import xyz.zywl.visuals.setting.BooleanSetting
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.Displayable
import xyz.zywl.visuals.setting.ModeSetting
import xyz.zywl.visuals.setting.SliderSetting
import xyz.zywl.visuals.setting.TextSetting
import xyz.zywl.visuals.setting.WidgetSetting
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiIngame
import net.minecraft.client.gui.ScaledResolution
import net.minecraft.client.renderer.GlStateManager
import net.minecraft.scoreboard.ScoreObjective
import net.minecraft.scoreboard.ScorePlayerTeam

class ScoreboardElement(module: UiModule, section: MiniSection) : UiElement(module, section) {
    lateinit var kind: ModeSetting<Kind>
    lateinit var background: BooleanSetting
    lateinit var opacity: SliderSetting
    lateinit var look: ModeSetting<HudLook.Mode>
    lateinit var radius: SliderSetting
    lateinit var border: BooleanSetting
    lateinit var glass: ModeSetting<WaterMarkModule.GlassMode>
    lateinit var glint: ModeSetting<HudLook.Glint>
    lateinit var showTitle: BooleanSetting
    lateinit var titleStrip: BooleanSetting
    lateinit var titleUnderline: BooleanSetting
    lateinit var titleAlign: ModeSetting<TitleAlign>
    lateinit var font: ModeSetting<Font>
    lateinit var shadow: BooleanSetting
    lateinit var numbers: BooleanSetting
    lateinit var numberColor: ModeSetting<NumberColor>
    lateinit var customNumberColor: ColorSetting
    lateinit var allServers: BooleanSetting
    lateinit var hideBlank: BooleanSetting
    lateinit var hideAddress: BooleanSetting
    lateinit var hideContaining: TextSetting
    lateinit var animate: BooleanSetting
    lateinit var scale: SliderSetting
    lateinit var padding: SliderSetting
    lateinit var spacing: SliderSetting
    lateinit var align: ModeSetting<Align>
    lateinit var position: HudPosition
    lateinit var rules: ScoreboardRules
    private val renderer = ScoreboardRenderer()
    @JvmField val hudLook = HudLook()
    private val style = ScoreboardRenderer.Style()
    private var lastFrame = 0L
    private var drewThisFrame = false
    private var hookIn: Boolean? = null
    private var showingSample = false
    private var sample: List<ScoreboardRenderer.Entry>? = null
    private var costMs = -1.0f
    private var lastK = 1.0f
    @JvmField internal var lastPreview: ScoreboardPreviewWidget? = null

    override fun addSettings() {
        val top = section.name
        own(Row("scoreboard.preview", "Preview", "The scoreboard as it looks in game; the buttons try its animations.", Supplier<Widget> { ScoreboardPreviewWidget(this) }).keywords<Row>("scoreboard", "sidebar", "preview"), top)
        val st = "Style"
        kind = own(ModeSetting<Kind>("scoreboard.style", "Style", "Vanilla's boxes, or the island's themed look.", Kind::class.java, Kind.THEMED).keywords<ModeSetting<Kind>>("scoreboard", "sidebar", "themed"), st)
        val themed = selected(kind, Kind.THEMED)
        background = own(BooleanSetting("scoreboard.background", "Background", "The panel behind the lines (off: text only).", true).keywords<BooleanSetting>("scoreboard", "panel"), st)
        val bgOn = on(background)
        opacity = own(SliderSetting("scoreboard.opacity", "Background Opacity", "How solid the background is (100%: as the style has it).", 0.1, 1.0, 1.0, 0.05).visibleWhen<SliderSetting>(bgOn).keywords<SliderSetting>("scoreboard", "transparency"), st)
        look = own(ModeSetting<HudLook.Mode>("scoreboard.look", "Look", "The island's own look, or the scoreboard's own corner radius, border and glass.", HudLook.Mode::class.java, HudLook.Mode.SAME).visibleWhen<ModeSetting<HudLook.Mode>>(and(themed, bgOn)), st)
        val custom = and(and(themed, bgOn), selected(look, HudLook.Mode.CUSTOM))
        radius = own(SliderSetting("scoreboard.radius", "Corner Radius", "How round its corners are.", 0.0, 10.0, 4.0, 0.5).visibleWhen<SliderSetting>(custom), st)
        border = own(BooleanSetting("scoreboard.border", "Border", "A thin outline.", true).visibleWhen<BooleanSetting>(custom), st)
        glass = own(ModeSetting<WaterMarkModule.GlassMode>("scoreboard.glass", "Glass", "Frosted glass behind it (from the frame's one shared blur).", WaterMarkModule.GlassMode::class.java, WaterMarkModule.GlassMode.AUTO).visibleWhen<ModeSetting<WaterMarkModule.GlassMode>>(custom), st)
        glint = own(ModeSetting<HudLook.Glint>("scoreboard.glint", "Glint", "The island's glint, in sync with it (Whole Segment: Together or Wave).", HudLook.Glint::class.java, HudLook.Glint.SAME).visibleWhen<ModeSetting<HudLook.Glint>>(and(themed, bgOn)).keywords<ModeSetting<HudLook.Glint>>("shine", "sweep"), st)
        val ti = "Title"
        showTitle = own(BooleanSetting("scoreboard.title", "Show Title", "The scoreboard's title above its lines.", true), ti)
        val titleOn = on(showTitle)
        titleStrip = own(BooleanSetting("scoreboard.titleStrip", "Header Strip", "The title on a strip of its own.", true).visibleWhen<BooleanSetting>(and(themed, titleOn)), ti)
        titleUnderline = own(BooleanSetting("scoreboard.titleUnderline", "Accent Underline", "A thin accent line under the title.", true).visibleWhen<BooleanSetting>(and(themed, titleOn)), ti)
        titleAlign = own(ModeSetting<TitleAlign>("scoreboard.titleAlign", "Title Alignment", "Where the title sits.", TitleAlign::class.java, TitleAlign.CENTER).visibleWhen<ModeSetting<TitleAlign>>(and(themed, titleOn)), ti)
        val tx = "Text"
        font = own(ModeSetting<Font>("scoreboard.font", "Font", "Minecraft's font or the mod's.", Font::class.java, Font.MOD).keywords<ModeSetting<Font>>("mod font", "font"), tx)
        shadow = own(BooleanSetting("scoreboard.shadow", "Text Shadow", "A drop shadow under the text.", false), tx)
        numbers = own(BooleanSetting("scoreboard.numbers", "Red Numbers", "The scores at the right.", true).keywords<BooleanSetting>("scores", "numbers", "red numbers"), tx)
        val numbersOn = on(numbers)
        numberColor = own(ModeSetting<NumberColor>("scoreboard.numberColor", "Number Color", "The numbers' color.", NumberColor::class.java, NumberColor.RED).visibleWhen<ModeSetting<NumberColor>>(numbersOn), tx)
        customNumberColor = own(ColorSetting("scoreboard.customNumberColor", "Custom Number Color", "The numbers' own color.", ColorSetting.Mode.STATIC, -43691, -43691, 1.0).skipSetAll().visibleWhen<ColorSetting>(and(numbersOn, selected(numberColor, NumberColor.CUSTOM))), tx)
        val hl = "Hide Lines"
        own(Row("scoreboard.lines", "Lines", "The scoreboard now: click a line's eye to hide it (or show it again).", Supplier<Widget> { ScoreboardLinesWidget(this) }).keywords<Row>("hide lines", "hide", "lines", "eye", "rules"), hl)
        allServers = own(BooleanSetting("scoreboard.allServers", "Hide on All Servers", "Lines you hide from now on are hidden on every server (off: only on this server, for this scoreboard's title).", false).keywords<BooleanSetting>("per server", "global"), hl)
        hideBlank = own(BooleanSetting("scoreboard.hideBlank", "Hide Blank Lines", "The empty spacer lines between groups.", false).keywords<BooleanSetting>("spacer", "empty"), hl)
        hideAddress = own(BooleanSetting("scoreboard.hideAddress", "Hide Server Address", "The line that is only the server's address (www.server.net).", false).keywords<BooleanSetting>("ip", "website", "domain"), hl)
        hideContaining = own(TextSetting("scoreboard.hideContaining", "Hide Lines Containing", "Any of these words or bits of text, separated by commas (case doesn't matter).", "", 120).keywords<TextSetting>("filter", "contains"), hl)
        animate = own(BooleanSetting("scoreboard.animate", "Animations", "Numbers roll, changed text crossfades, lines slide in and out, the panel resizes smoothly.", true).keywords<BooleanSetting>("animation", "roll"), "Animations")
        val la = "Layout"
        scale = own(SliderSetting("scoreboard.scale", "Scale", "How big it is.", 0.5, 2.0, 1.0, 0.05).unit("\u00d7").keywords<SliderSetting>("size"), la)
        padding = own(SliderSetting("scoreboard.padding", "Padding", "Room around the lines.", 0.0, 8.0, 3.0, 0.5).visibleWhen<SliderSetting>(themed), la)
        spacing = own(SliderSetting("scoreboard.spacing", "Line Spacing", "Extra room between lines.", 0.0, 6.0, 0.0, 0.5), la)
        align = own(ModeSetting<Align>("scoreboard.align", "Text Alignment", "Where the lines' text sits.", Align::class.java, Align.LEFT), la)
        position = own(HudPosition("scoreboard.position", "Scoreboard Position"), la)
        rules = own(ScoreboardRules("scoreboard.rules"), hl)
    }

    fun hookIn(): Boolean {
        val known = hookIn
        if (known != null) return known
        val installed = UiHooks.installed("scoreboard", GuiIngame::class.java)
        hookIn = installed
        if (!installed) Core.LOG.warn("UI: the scoreboard hook is missing (another mod changed GuiIngame.renderScoreboard); the scoreboard stays vanilla")
        return installed
    }

    override fun notice(): String? {
        if (!hookIn()) {
            return "The scoreboard can't be restyled here: another mod changed how Minecraft draws it, so it stays vanilla."
        }
        if (labyModDraws()) {
            return "LabyMod's Scoreboard widget is on, so LabyMod draws the scoreboard and this one stays out of the way (two at once would overlap). To use this one, turn off the Scoreboard widget in LabyMod's widget editor."
        }
        return null
    }

    fun hidden(scope: String?, text: String?): Boolean {
        val n = ScoreboardRules.normalize(text)
        return hiddenNormalized(n) || rules.hidden(scope, n)
    }

    fun hiddenByQuickRule(text: String?): Boolean = hiddenNormalized(ScoreboardRules.normalize(text))

    private fun hiddenNormalized(n: String): Boolean {
        if (hideBlank.get() && n.isEmpty()) return true
        if (hideAddress.get() && ScoreboardRules.isAddress(n)) return true
        val words = hideContaining.get().trim { it <= ' ' }
        if (words.isNotEmpty()) {
            val lower = n.lowercase(Locale.ROOT)
            for (w in words.split(',')) {
                val t = w.trim { it <= ' ' }.lowercase(Locale.ROOT)
                if (t.isNotEmpty() && lower.contains(t)) return true
            }
        }
        return false
    }

    fun scopeFor(title: String?): String = if (allServers.get()) "*" else ScoreboardRules.scope(title)

    @JvmName("style")
    internal fun style(l: HudLook): ScoreboardRenderer.Style {
        val s = style
        s.themed = kind.get() == Kind.THEMED
        s.modFont = font.get() == Font.MOD
        s.shadow = shadow.get()
        s.showTitle = showTitle.get()
        s.strip = titleStrip.get()
        s.underline = titleUnderline.get()
        s.titleCentered = titleAlign.get() == TitleAlign.CENTER
        s.showScores = numbers.get()
        s.scoreColor = when (numberColor.get()) {
            NumberColor.ACCENT -> l.colors.accent or OPAQUE
            NumberColor.CUSTOM -> customNumberColor.getColor(0.5f) or OPAQUE
            NumberColor.RED -> -43691
        }
        s.pad = padding.getFloat()
        s.spacing = spacing.getFloat()
        s.scale = scale.getFloat()
        s.align = align.get().ordinal
        s.animate = animate.get()
        s.bgOpacity = opacity.getFloat()
        return s
    }

    fun updateLook(px: Float, dt: Float): HudLook = updateLook(hudLook, px, dt)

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

    override fun wantsGlass(): Boolean = kind.get() == Kind.THEMED && background.get() && hudLook.glass && renderer.visible()

    override fun onRenderOverlay(partialTicks: Float) {
        drewThisFrame = false
    }

    fun drawGame(objective: ScoreObjective, res: ScaledResolution): Boolean {
        if (!hookIn() || labyModDraws()) return false
        val title = objective.getDisplayName()
        val scope = ScoreboardRules.scope(title)
        val entries = ArrayList<ScoreboardRenderer.Entry>()
        for (line in linesOf(objective)) {
            if (hidden(scope, line[0])) continue
            entries.add(ScoreboardRenderer.Entry(line[2], line[0], Integer.parseInt(line[1])))
        }
        draw(title, entries, res)
        drewThisFrame = true
        return true
    }

    override fun onOverlayElement(type: RenderGameOverlayEvent.ElementType, partialTicks: Float): Boolean {
        if (type == RenderGameOverlayEvent.ElementType.CHAT && !drewThisFrame && hookIn() && !labyModDraws()) {
            showingSample = HudEditor.isOpen()
            if (showingSample) {
                draw(SAMPLE_TITLE, sampleEntries(), ScaledResolution(Minecraft.getMinecraft()))
            } else if (renderer.visible()) {
                draw(null, null, ScaledResolution(Minecraft.getMinecraft()))
            }
        } else if (type == RenderGameOverlayEvent.ElementType.CHAT) {
            showingSample = false
        }
        return false
    }

    private fun sampleEntries(): List<ScoreboardRenderer.Entry> {
        val cached = sample
        if (cached != null) return cached
        val entries = ArrayList<ScoreboardRenderer.Entry>()
        for (i in SAMPLE.indices) {
            entries.add(ScoreboardRenderer.Entry("\u0000sample" + i, SAMPLE[i][0], Integer.parseInt(SAMPLE[i][1])))
        }
        sample = entries
        return entries
    }

    private fun draw(title: String?, entries: List<ScoreboardRenderer.Entry>?, res: ScaledResolution) {
        val t0 = System.nanoTime()
        try {
            drawTimed(title, entries, res, ClientClock.nanos())
        } finally {
            val ms = (System.nanoTime() - t0).toFloat() / 1000000.0f
            costMs = if (costMs < 0.0f) ms else costMs + (ms - costMs) * 0.05f
        }
    }

    private fun drawTimed(title: String?, entries: List<ScoreboardRenderer.Entry>?, res: ScaledResolution, now: Long) {
        val dt = if (lastFrame == 0L) 0.0f else Math.min(0.1f, (now - lastFrame).toFloat() / 1.0E9f)
        lastFrame = now
        val k = scale.getFloat()
        val sf = res.getScaleFactor().toFloat()
        val savedPx = Ui.px
        val savedOffset = Ui.offsetY
        val overItems = position.moved()
        if (overItems) GlStateManager.disableDepth()
        GlStateManager.pushMatrix()
        GlStateManager.scale(k, k, 1.0f)
        Ui.px = sf * k
        Ui.offsetY = 0.0f
        Ui.beginFrameQuick(HudGl.program())
        GlStateManager.disableAlpha()
        GlStateManager.enableBlend()
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 771)
        GlStateManager.enableTexture2D()
        GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f)
        try {
            val l = updateLook(Ui.px, dt)
            val s = style(l)
            renderer.update(title ?: "", entries, dt, speed())
            renderer.avoid(if (HudEditor.dragging(this)) null else Core.instance!!.waterMark!!.islandBounds(), k)
            renderer.draw(s, l, res.getScaledWidth().toFloat() / k, res.getScaledHeight().toFloat() / k, position, k, opacityFor(s), dt, speed())
            lastK = k
        } catch (e: RuntimeException) {
            Core.LOG.error("UI: the scoreboard failed to draw", e as Throwable)
        } finally {
            Ui.endFrame()
            Ui.px = savedPx
            Ui.offsetY = savedOffset
            GlStateManager.popMatrix()
            GlStateManager.enableAlpha()
            GlStateManager.disableBlend()
            GlStateManager.enableTexture2D()
            GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f)
            if (overItems) GlStateManager.enableDepth()
        }
    }

    @JvmName("opacityFor")
    internal fun opacityFor(s: ScoreboardRenderer.Style): Float = 1.0f

    fun boundsGui(): FloatArray? {
        if (!renderer.visible() || renderer.lastW <= 0.0f) return null
        return floatArrayOf(renderer.lastX * lastK, renderer.lastY * lastK, renderer.lastW * lastK, renderer.lastH * lastK)
    }

    fun placeGui(left: Float, top: Float, w: Float, h: Float, sw: Float, sh: Float) {
        position.place(left, top, w, h, sw, sh)
    }

    fun showingSample(): Boolean = showingSample
    fun scaleSetting(): SliderSetting = scale
    fun positionSetting(): HudPosition = position

    fun resetPlace() {
        position.reset()
        scale.reset()
    }

    override fun onWorldChange() {
        renderer.clear()
    }

    override fun applyTheme() {
        kind.set(Kind.THEMED)
        font.set(Font.MOD)
    }

    fun stateForTest(): String =
        "hook " + (if (hookIn()) "in" else "MISSING") + ", drawn " +
            String.format("%.1f \u00d7 %.1f at %.1f, %.1f", renderer.lastW, renderer.lastH, renderer.lastX, renderer.lastY) +
            ", cost " + (if (costMs < 0.0f) "-" else String.format("%.3f ms", costMs)) + ", rules " + rules.toJson()

    fun hideForTest(title: String?, text: String?, hide: Boolean) {
        rules.set(scopeFor(title), ScoreboardRules.normalize(text), hide)
    }

    fun previewTestForTest(button: Int) {
        lastPreview?.test(button)
    }

    enum class Kind(private val label: String, private val details: String) : Displayable {
        VANILLA("Vanilla", "Vanilla's dark boxes (with this tab's options)"),
        THEMED("Themed", "The island's look: background, border, corner radius, shadow, glass and glint");

        override fun displayName(): String = label
        override fun description(): String = details
    }

    enum class Font(private val label: String, private val details: String) : Displayable {
        VANILLA("Vanilla", "Minecraft's font (your resource pack's)"),
        MOD("Mod Font", "The mod's font, crisp at every GUI scale");

        override fun displayName(): String = label
        override fun description(): String = details
    }

    enum class Align(private val label: String, private val details: String) : Displayable {
        LEFT("Left", "Lines start at the left edge"),
        CENTER("Center", "Lines centered"),
        RIGHT("Right", "Lines end before the numbers");

        override fun displayName(): String = label
        override fun description(): String = details
    }

    enum class TitleAlign(private val label: String, private val details: String) : Displayable {
        CENTER("Centered", "The title in the middle, like vanilla"),
        LEFT("Left", "The title at the left edge");

        override fun displayName(): String = label
        override fun description(): String = details
    }

    enum class NumberColor(private val label: String, private val details: String) : Displayable {
        RED("Vanilla Red", "Red, like vanilla"),
        ACCENT("Accent", "The island's accent color"),
        CUSTOM("Custom", "A color of your own");

        override fun displayName(): String = label
        override fun description(): String = details
    }

    internal class Row(id: String, name: String, description: String, private val widget: Supplier<Widget>) : WidgetSetting(id, name, description) {
        override fun createWidget(): Widget {
            val w = widget.get()
            if (w is RowWidget) w.row = this
            return w
        }
    }

    companion object {
        const val SAMPLE_TITLE = "\u00a7e\u00a7lZYWL GAMES"
        @JvmField val SAMPLE: Array<Array<String>> = arrayOf(
            arrayOf("\u00a7701/10/26 \u00a78m12A", "9"),
            arrayOf(" ", "8"),
            arrayOf("Kills: \u00a7a12", "7"),
            arrayOf("Deaths: \u00a7c3", "6"),
            arrayOf("  ", "5"),
            arrayOf("Coins: \u00a76340", "4"),
            arrayOf("Map: \u00a7bGlacier", "3"),
            arrayOf("   ", "2"),
            arrayOf("\u00a7ewww.server.net", "1"),
        )
        private const val OPAQUE = -16777216

        private fun on(b: BooleanSetting) = BooleanSupplier { b.get() }

        private fun <E : Enum<E>> selected(m: ModeSetting<E>, value: E) = BooleanSupplier { m.get() == value }

        private fun and(a: BooleanSupplier, b: BooleanSupplier) = BooleanSupplier { a.getAsBoolean() && b.getAsBoolean() }

        @JvmStatic
        fun labyModDraws(): Boolean = LabyCompat.scoreboardWidget()

        @JvmStatic
        fun currentObjective(): ScoreObjective? {
            val mc = Minecraft.getMinecraft()
            if (mc.theWorld == null || mc.thePlayer == null) return null
            val sb = mc.theWorld.getScoreboard()
            val team = sb.getPlayersTeam(mc.thePlayer.getName())
            if (team != null) {
                val slot = team.getChatFormat().getColorIndex()
                if (slot >= 0) {
                    val objective = sb.getObjectiveInDisplaySlot(3 + slot)
                    if (objective != null) return objective
                }
            }
            return sb.getObjectiveInDisplaySlot(1)
        }

        @JvmStatic
        fun linesOf(objective: ScoreObjective): List<Array<String>> {
            val scoreboard = objective.getScoreboard()
            val collection = scoreboard.getSortedScores(objective)
            val list = ArrayList<net.minecraft.scoreboard.Score>()
            for (s in collection) {
                val name = s.getPlayerName()
                if (name == null || name.startsWith("#")) continue
                list.add(s)
            }
            val shown = if (list.size > 15) {
                val skip = Math.max(0, collection.size - 15)
                ArrayList(list.subList(Math.min(skip, list.size), list.size))
            } else {
                list
            }
            val out = ArrayList<Array<String>>()
            for (i in shown.indices.reversed()) {
                val s = shown[i]
                val name = s.getPlayerName()
                val team = scoreboard.getPlayersTeam(name)
                out.add(arrayOf(ScorePlayerTeam.formatPlayerName(team, name), Integer.toString(s.getScorePoints()), name))
            }
            return out
        }
    }
}
