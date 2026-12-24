/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.ui

import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.google.gson.JsonPrimitive
import java.util.Collections
import java.util.function.Supplier
import java.util.regex.Pattern
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiButton
import net.minecraft.client.gui.GuiChat
import net.minecraft.client.gui.GuiNewChat
import net.minecraft.client.gui.GuiScreen
import net.minecraft.client.gui.GuiTextField
import net.minecraft.client.gui.ScaledResolution
import net.minecraft.client.renderer.entity.Render
import net.minecraft.client.renderer.entity.RendererLivingEntity
import net.minecraft.entity.Entity
import net.minecraft.entity.EntityLivingBase
import net.minecraft.entity.player.EntityPlayer
import net.minecraft.scoreboard.ScoreObjective
import net.minecraft.util.IChatComponent
import xyz.zywl.visuals.compat.RenderGameOverlayEvent
import xyz.zywl.visuals.core.Core
import xyz.zywl.visuals.gui.MenuNav
import xyz.zywl.visuals.gui.ZywlScreen
import xyz.zywl.visuals.gui.widget.Widget
import xyz.zywl.visuals.hud.CostMeter
import xyz.zywl.visuals.hud.HudGlint
import xyz.zywl.visuals.module.MiniSection
import xyz.zywl.visuals.module.MiniSections
import xyz.zywl.visuals.module.Module
import xyz.zywl.visuals.module.ui.chat.ChatElement
import xyz.zywl.visuals.module.ui.crosshair.CrosshairElement
import xyz.zywl.visuals.module.ui.itemhud.ItemHudElement
import xyz.zywl.visuals.module.ui.nametag.NametagElement
import xyz.zywl.visuals.module.ui.scoreboard.ScoreboardElement
import xyz.zywl.visuals.module.ui.tab.TabElement
import xyz.zywl.visuals.module.watermark.IslandGlass
import xyz.zywl.visuals.module.watermark.IslandIcons
import xyz.zywl.visuals.setting.BooleanSetting
import xyz.zywl.visuals.setting.Displayable
import xyz.zywl.visuals.setting.ModeSetting
import xyz.zywl.visuals.setting.Setting
import xyz.zywl.visuals.setting.SliderSetting
import xyz.zywl.visuals.sound.ModSounds
import xyz.zywl.visuals.sound.Sfx

class UiModule : Module("ui", "UI", "Restyles Minecraft's own HUD: crosshair, scoreboard, tab list, chat, nametags and the hotbar.", true) {
    override val tabs = MiniSections(this)
    private val sections = ArrayList<MiniSection>()
    private val elements: List<UiElement>
    private val crosshairElement: CrosshairElement
    private val scoreboardElement: ScoreboardElement
    private val tabElement: TabElement
    private val chatElement: ChatElement
    private val nametagElement: NametagElement
    private val itemHudElement: ItemHudElement
    private val lookTab: MiniSection
    private val headerActions = ArrayList<HeaderAction>()
    @JvmField internal val animations: BooleanSetting
    @JvmField internal val animationSpeed: SliderSetting
    @JvmField internal val glintSync: ModeSetting<GlintSync>
    private var chatSpanStart = 0L
    private val chatSpan = CostMeter()
    private var vanillaListStart = 0L
    private val vanillaList = CostMeter()
    private var scoreboardFailed = false
    private var chatFailed = false
    private var nametagFailed = false
    private var itemNameFailed = false

    init {
        val crosshair = section("crosshair", "Crosshair", IslandIcons.Icon.CROSSHAIR)
        val scoreboard = section("scoreboard", "Scoreboard", IslandIcons.Icon.SCOREBOARD)
        val tab = section("tab", "Tab", IslandIcons.Icon.TABLIST)
        val chat = section("chat", "Chat", IslandIcons.Icon.CHAT)
        val nametag = section("nametag", "Nametag", IslandIcons.Icon.NAMETAG)
        val itemHud = section("itemhud", "Item HUD", IslandIcons.Icon.HOTBAR)
        lookTab = tabs.add("look", "Shared look", IslandIcons.Icon.GEAR, true)
        val quickButtons = Supplier<Widget> { QuickButtonsWidget(this) }
        add(
            UiRow("tabs", "Mini Sections", "Crosshair · Scoreboard · Tab · Chat · Nametag · Item HUD · Shared look", quickButtons)
                .keywords<UiRow>("tabs", "mini sections").nested<UiRow>()
        )
        add(
            UiRow("quick", "Quick Buttons", "Apply mod theme to all · Back to vanilla · Move HUD", quickButtons)
                .keywords<UiRow>("apply mod theme to all", "back to vanilla", "reset", "theme everything", "move hud", "hud editor",
                    "layout", "position", "drag", "place").nested<UiRow>()
        )
        headerActions.add(HeaderAction("Apply mod theme to all", IslandIcons.Icon.STAR,
            "Turns every mini section on, in the mod's themed style (the island's look)", true, Runnable { applyThemeToAll() }))
        headerActions.add(HeaderAction("Back to vanilla", IslandIcons.Icon.BACK,
            "Turns every mini section off: the game looks exactly as vanilla (your settings stay)", false, Runnable { backToVanilla() }))
        crosshairElement = CrosshairElement(this, crosshair)
        scoreboardElement = ScoreboardElement(this, scoreboard)
        tabElement = TabElement(this, tab)
        chatElement = ChatElement(this, chat)
        nametagElement = NametagElement(this, nametag)
        itemHudElement = ItemHudElement(this, itemHud)
        elements = listOf(crosshairElement, scoreboardElement, tabElement, chatElement, nametagElement, itemHudElement)
        for (element in elements) {
            val s = element.section()
            tabs.attachSwitch(s, addOwned(s, BooleanSetting("${s.id}.enabled", "Enabled",
                "Restyles ${s.name}. Off: it looks and works exactly as vanilla.", false).group<BooleanSetting>(s.name)))
            element.addSettings()
        }
        animations = addOwned(lookTab,
            BooleanSetting("animations", "UI Animations", "Smooth springs for every element of the segment; off, changes show at once.", true)
                .group<BooleanSetting>("Whole Segment").keywords<BooleanSetting>("animation", "motion", "smooth"))
        animationSpeed = addOwned(lookTab,
            SliderSetting("animationSpeed", "Animation Speed", "How fast the segment's animations play.", 0.5, 2.0, 1.0, 0.05)
                .unit("×").group<SliderSetting>("Whole Segment").visibleWhen<SliderSetting> { animations.get() })
        glintSync = addOwned(lookTab,
            ModeSetting("glintSync", "Glint Sync", "How the themed elements' glint (the island's glint settings) lines up: all at once, or one wave across the screen.",
                GlintSync::class.java, GlintSync.TOGETHER)
                .group<ModeSetting<GlintSync>>("Whole Segment").keywords<ModeSetting<GlintSync>>("shine", "sweep", "wave", "together"))
        addOwned(lookTab, UiRow("lookPreview", "Look", "The shared themed look, Same as WaterMark: the island's panel, glass and glint, and the mod font.",
            Supplier { LookPreviewWidget(this) }).group<UiRow>("Whole Segment")
            .keywords<UiRow>("preview", "theme", "font", "same as watermark", "glass", "shared look"))
    }

    private fun section(id: String, name: String, icon: IslandIcons.Icon): MiniSection =
        tabs.add(id, name, icon).also { sections.add(it) }

    fun <S : Setting> addOwned(s: MiniSection?, setting: S): S = add(setting.ownedBy<S>(s))

    override fun headerActions(): List<HeaderAction> = headerActions

    @JvmName("sections")
    internal fun sections(): List<MiniSection> = Collections.unmodifiableList(sections)

    @JvmName("current")
    internal fun current(): MiniSection? = tabs.current()

    @JvmName("applyThemeToAll")
    internal fun applyThemeToAll() {
        for (element in elements) {
            element.applyTheme()
            element.section().switch!!.set(true)
        }
        if (!isEnabled) isEnabled = true
        ModSounds.gui(Sfx.SUCCESS)
    }

    fun openMoveHud() {
        val mc = Minecraft.getMinecraft()
        if (mc.theWorld == null) return
        val current = mc.currentScreen
        val fromMenu = current is ZywlScreen
        val menuParent = (current as? ZywlScreen)?.parentScreen()
        mc.displayGuiScreen(MoveHudScreen(this, fromMenu, menuParent))
    }

    @JvmName("backToVanilla")
    internal fun backToVanilla() {
        for (element in elements) element.section().switch!!.set(false)
        ModSounds.gui(Sfx.TOGGLE_OFF)
    }

    override fun summary(): String = "${onCount()} of ${sections.size} restyled"

    override fun hasMoveHud(): Boolean = true

    @JvmName("onCount")
    internal fun onCount(): Int = tabs.onCount()[0]

    fun speed(): Float = if (animations.get()) animationSpeed.getFloat() else 0.0f

    override fun onRenderOverlay(partialTicks: Float) {
        HudGlint.sync = if (glintSync.get() == GlintSync.WAVE) HudGlint.Sync.WAVE else HudGlint.Sync.TOGETHER
        if (elements.any { it.on() && it.wantsGlass() }) IslandGlass.captureScreen()
        for (element in elements) if (element.on()) element.onRenderOverlay(partialTicks)
    }

    override fun onOverlayElement(type: RenderGameOverlayEvent.ElementType?, partialTicks: Float): Boolean {
        for (element in elements) if (element.on() && element.onOverlayElement(type!!, partialTicks)) return true
        if (type == RenderGameOverlayEvent.ElementType.PLAYER_LIST) {
            vanillaListStart = System.nanoTime()
        } else if (type == RenderGameOverlayEvent.ElementType.CHAT) {
            chatSpanStart = System.nanoTime()
        }
        return false
    }

    fun chatCostForTest(): String = chatSpan.describe().also { chatSpan.reset() }

    fun vanillaListCostForTest(): String = vanillaList.describe().also { vanillaList.reset() }

    override fun onOverlayElementPost(type: RenderGameOverlayEvent.ElementType?, partialTicks: Float) {
        if (type == RenderGameOverlayEvent.ElementType.PLAYER_LIST && vanillaListStart != 0L) {
            vanillaList.add(System.nanoTime() - vanillaListStart)
            vanillaListStart = 0L
        } else if (type == RenderGameOverlayEvent.ElementType.CHAT && chatSpanStart != 0L) {
            chatSpan.add(System.nanoTime() - chatSpanStart)
            chatSpanStart = 0L
        }
        for (element in elements) if (element.on()) element.onOverlayElementPost(type, partialTicks)
    }

    override fun onAttack(attacker: EntityPlayer?, target: Entity?) {
        for (element in elements) if (element.on()) element.onAttack(attacker, target)
    }

    override fun onRenderHud(partialTicks: Float) {
        for (element in elements) if (element.on()) element.onRenderHud(partialTicks)
    }

    override fun onTick() {
        for (element in elements) if (element.on()) element.onTick()
    }

    override fun onWorldChange() {
        for (element in elements) element.onWorldChange()
    }

    override fun onClientTick() {
        for (element in elements) element.onClientTick()
    }

    override fun afterLoad(json: JsonObject?): Boolean {
        var reshaped = false
        for (element in elements) {
            element.afterLoad()
            reshaped = reshaped or element.reshapedOnLoad()
        }
        return reshaped
    }

    override fun onDisable() {
        HudGlint.sync = HudGlint.Sync.TOGETHER
    }

    override val loadWarning: String?
        get() {
            var text: StringBuilder? = null
            for (element in elements) {
                val warning = element.loadWarning() ?: continue
                text = text?.append(' ')?.append(warning) ?: StringBuilder(warning)
            }
            return text?.toString()
        }

    override fun getAccentColor(time: Double): Int = Core.instance!!.waterMark!!.lookAccent(time)

    fun nextCrosshairProfile() {
        crosshairElement.nextProfile()
    }

    @JvmName("scoreboardHook")
    internal fun scoreboardHook(objective: ScoreObjective?, res: ScaledResolution?): Boolean {
        if (!isEnabled || !scoreboardElement.on() || scoreboardFailed) return false
        return guarded(false, {
            Core.LOG.error("UI: the scoreboard failed; it is vanilla until the game restarts", it)
            scoreboardFailed = true
        }) { scoreboardElement.drawGame(objective!!, res!!) }
    }

    private fun chatLive(): Boolean = isEnabled && !chatFailed && chatElement.active()

    private fun chatFailed(what: String, error: Throwable) {
        Core.LOG.error("UI: the chat failed ({}); it is vanilla until the game restarts", *arrayOf(what, error))
        chatFailed = true
        chatElement.fail()
    }

    @JvmName("chatDrawHook")
    internal fun chatDrawHook(chat: GuiNewChat?, updateCounter: Int): Boolean {
        if (!chatLive()) return false
        return guarded(false, { chatFailed("drawing", it) }) { chatElement.draw(chat!!, updateCounter) }
    }

    @JvmName("chatAnswersHits")
    internal fun chatAnswersHits(): Boolean = chatLive() && chatElement.answersHits()

    @JvmName("chatHitHook")
    internal fun chatHitHook(chat: GuiNewChat?, mouseX: Int, mouseY: Int): IChatComponent? =
        guarded(null, { chatFailed("finding what is under the mouse", it) }) { chatElement.hit(chat!!, mouseX, mouseY) }

    @JvmName("chatScrollHook")
    internal fun chatScrollHook(amount: Int, reset: Boolean) {
        if (!chatLive()) return
        guarded(Unit, { chatFailed("scrolling", it) }) {
            if (reset) chatElement.resetScroll() else chatElement.scroll(amount)
        }
    }

    @JvmName("chatInitHook")
    internal fun chatInitHook(screen: GuiChat?, field: GuiTextField?, width: Int, height: Int): GuiTextField? {
        if (!chatLive()) return null
        return guarded(null, { chatFailed("putting the typing bar in the chat box", it) }) { chatElement.initInput(screen!!, field, width, height) }
    }

    @JvmName("chatInputHook")
    internal fun chatInputHook(screen: GuiChat?, field: GuiTextField?, width: Int, height: Int,
                               buttons: List<@JvmSuppressWildcards GuiButton?>?): GuiTextField? {
        if (!chatLive()) return null
        return guarded(null, { chatFailed("drawing the typing bar", it) }) { chatElement.inputStart(screen!!, field, width, height, buttons) }
    }

    @JvmName("chatInputBackgroundHook")
    internal fun chatInputBackgroundHook(screen: GuiChat?, field: GuiTextField?, color: Int): Int {
        if (!chatLive()) return color
        return guarded(color, { chatFailed("drawing the input line", it) }) { chatElement.inputBackground(screen!!, field, color) }
    }

    @JvmName("chatTextHook")
    internal fun chatTextHook(screen: GuiChat?, field: GuiTextField?, before: Boolean) {
        if (!chatLive()) {
            if (!before) chatElement.abortInput()
            return
        }
        guarded(Unit, { chatFailed("drawing the caret", it) }) { chatElement.inputText(screen!!, field, before) }
    }

    override fun onScreenMouse(screen: GuiScreen?): Boolean {
        if (!chatLive()) return false
        return guarded(false, { chatFailed("the scrollbar", it) }) { chatElement.screenMouse(screen!!) }
    }

    fun chat(): ChatElement = chatElement

    private fun nametagLive(): Boolean = isEnabled && !nametagFailed && nametagElement.active()

    private fun nametagFailed(error: Throwable) {
        Core.LOG.error("UI: nametags failed; they are vanilla until the game restarts", error)
        nametagFailed = true
        nametagElement.fail()
    }

    @JvmName("nametagHook")
    internal fun nametagHook(render: Render<*>?, entity: Entity?, str: String?, x: Double, y: Double, z: Double, maxDistance: Int): Boolean {
        if (!nametagLive()) return false
        return guarded(false, ::nametagFailed) { nametagElement.label(render, entity, str, x, y, z, maxDistance) }
    }

    @JvmName("nametagSneakingHook")
    internal fun nametagSneakingHook(render: RendererLivingEntity<*>?, entity: EntityLivingBase?, x: Double, y: Double, z: Double): Boolean {
        if (!nametagLive()) return false
        return guarded(false, ::nametagFailed) { nametagElement.sneakingLabel(render, entity, x, y, z) }
    }

    @JvmName("nametagOwnHook")
    internal fun nametagOwnHook(entity: EntityLivingBase?): Boolean? {
        if (!nametagLive()) return null
        return guarded(null, ::nametagFailed) { nametagElement.canRenderName(entity) }
    }

    fun nametag(): NametagElement = nametagElement

    @JvmName("itemNameHook")
    internal fun itemNameHook(res: ScaledResolution?): Boolean {
        if (!isEnabled || itemNameFailed || !itemHudElement.on()) return false
        return guarded(false, {
            Core.LOG.error("UI: the item name failed; it is vanilla's until the game restarts", it)
            itemNameFailed = true
        }) { itemHudElement.itemName(res!!) }
    }

    @JvmName("itemHudLift")
    internal fun itemHudLift(): Float {
        if (!isEnabled || !itemHudElement.on()) return 0.0f
        return try {
            itemHudElement.extraHeight()
        } catch (_: RuntimeException) {
            0.0f
        }
    }

    fun chatMovable(): Boolean = chatLive()

    fun itemHud(): ItemHudElement = itemHudElement

    fun scoreboard(): ScoreboardElement = scoreboardElement

    fun tab(): TabElement = tabElement

    override val notice: Notice?
        get() {
            for (element in elements) {
                if (element.section() !== tabs.current()) continue
                val text = element.notice() ?: continue
                return Notice(text, false)
            }
            return null
        }

    fun crosshair(): CrosshairElement = crosshairElement

    fun currentTabId(): String? = tabs.current()?.id

    fun selectForTest(id: String?) {
        val s = tabs.byId(id) ?: throw IllegalArgumentException("no mini section $id")
        tabs.select(s)
        MenuNav.openPage(this, id)
    }

    fun setForTest(id: String?, value: String) {
        val v: JsonElement = when {
            value.startsWith("{") -> JsonParser().parse(value)
            value == "true" || value == "false" -> JsonPrimitive(value.toBoolean())
            Pattern.matches("-?[0-9.]+", value) -> JsonPrimitive(value.toDouble())
            else -> JsonPrimitive(value)
        }
        for (s in settings) {
            if (s.id != id) continue
            s.fromJson(v)
            return
        }
        throw IllegalArgumentException("no setting $id")
    }

    fun quickForTest(apply: Boolean) {
        if (apply) applyThemeToAll() else backToVanilla()
    }

    fun stateForTest(): String = buildString {
        append("tab ").append(currentTabId()).append(", on:")
        for (s in sections) if (s.isActive()) append(' ').append(s.id)
        if (!isEnabled) append(" (segment off)")
    }

    private inline fun <T> guarded(fallback: T, onFailure: (Throwable) -> Unit, action: () -> T): T =
        try {
            action()
        } catch (error: LinkageError) {
            onFailure(error)
            fallback
        } catch (error: RuntimeException) {
            onFailure(error)
            fallback
        }

    enum class GlintSync(private val label: String, private val detail: String) : Displayable {
        TOGETHER("Together", "Everything shines at the same moment, in time with the island"),
        WAVE("Wave", "One sweep crosses the whole screen, over the island and each element in turn");

        override fun displayName(): String = label
        override fun description(): String = detail
    }
}
