/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.watermark

import com.google.gson.JsonObject
import java.io.File
import java.io.IOException
import java.util.Collections
import java.util.function.BooleanSupplier
import javax.imageio.ImageIO
import xyz.zywl.visuals.core.ClientClock
import xyz.zywl.visuals.core.ConfigManager
import xyz.zywl.visuals.core.Core
import xyz.zywl.visuals.core.PresetManager
import xyz.zywl.visuals.gui.ZywlScreen
import xyz.zywl.visuals.gui.widget.Widget
import xyz.zywl.visuals.media.MusicPlayer
import xyz.zywl.visuals.media.Spectrum
import xyz.zywl.visuals.module.Module
import xyz.zywl.visuals.module.watermark.data.SystemStats
import xyz.zywl.visuals.module.watermark.music.MusicItem
import xyz.zywl.visuals.module.watermark.music.MusicLook
import xyz.zywl.visuals.setting.BooleanSetting
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.Displayable
import xyz.zywl.visuals.setting.ModeSetting
import xyz.zywl.visuals.setting.Setting
import xyz.zywl.visuals.setting.SliderSetting
import xyz.zywl.visuals.setting.StringListSetting
import xyz.zywl.visuals.setting.WidgetSetting
import xyz.zywl.visuals.sound.ModSounds
import xyz.zywl.visuals.sound.Sfx
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiScreen
import org.lwjgl.input.Keyboard

class WaterMarkModule : Module("watermark", "WaterMark", "A dynamic island at the top of your screen: FPS, ping, time, music and more.", true), PresetManager.Listener {
    @JvmField val previewRow: Setting
    @JvmField val anchor: ModeSetting<Anchor>
    @JvmField val positionRow: Setting
    @JvmField val offsetX: SliderSetting
    @JvmField val offsetY: SliderSetting
    @JvmField val scale: SliderSetting
    @JvmField val modulesRow: Setting
    @JvmField val order: StringListSetting
    @JvmField val panelColumns: ModeSetting<PanelColumns>
    @JvmField val panelLiveValues: BooleanSetting
    @JvmField val opacity: SliderSetting
    @JvmField val glassMode: ModeSetting<GlassMode>
    @JvmField val outline: BooleanSetting
    @JvmField val shadow: BooleanSetting
    @JvmField val icons: BooleanSetting
    @JvmField val separators: BooleanSetting
    @JvmField val fvColor: ModeSetting<FvColor>
    @JvmField val fontSize: SliderSetting
    @JvmField val accent: ColorSetting
    @JvmField val gradients: ModeSetting<GradientSpread>
    @JvmField val glint: BooleanSetting
    @JvmField val glintEvery: SliderSetting
    @JvmField val glintTime: SliderSetting
    @JvmField val glintAngle: SliderSetting
    @JvmField val glintWidth: SliderSetting
    @JvmField val glintStrength: SliderSetting
    @JvmField val glintDirection: ModeSetting<GlintDirection>
    @JvmField val glintColor: ModeSetting<GlintColor>
    @JvmField val speed: SliderSetting
    @JvmField val rollingDigits: BooleanSetting
    @JvmField val notifications: BooleanSetting
    @JvmField val notifySections: BooleanSetting
    @JvmField val notifyPresets: BooleanSetting
    @JvmField val notifySource: BooleanSetting
    @JvmField val notifyDuration: SliderSetting
    @JvmField val hideF3: BooleanSetting
    @JvmField val hideTab: BooleanSetting
    @JvmField val showInMenus: BooleanSetting
    @JvmField val weatherUnits: ModeSetting<Units>
    @JvmField val islandSounds: BooleanSetting
    @JvmField val islandVolume: SliderSetting
    @JvmField val soundKill: BooleanSetting
    @JvmField val soundStreak: BooleanSetting
    @JvmField val soundNowPlaying: BooleanSetting
    @JvmField val soundOther: BooleanSetting
    @JvmField val soundClicks: BooleanSetting
    @JvmField val soundWhoosh: BooleanSetting
    @JvmField internal val fv: FvItem
    @JvmField internal val user: UsernameItem
    @JvmField internal val server: ServerItem
    @JvmField internal val fps: FpsItem
    @JvmField internal val ping: PingItem
    @JvmField internal val bps: BpsItem
    @JvmField internal val xyz: XyzItem
    @JvmField internal val system: SystemItem
    @JvmField internal val time: TimeItem
    @JvmField internal val weatherItem: WeatherItem
    @JvmField internal val music: MusicItem
    @JvmField internal val text: TextItem
    @JvmField internal val gear: SettingsItem
    private val all: MutableList<IslandItem> = ArrayList<IslandItem>()
    private val ordered: MutableList<IslandItem> = ArrayList<IslandItem>()
    private val itemOrder: IslandItemOrder<IslandItem> = IslandItemOrder { it.id }
    private var orderVersion: Int = -1
    private val stats: SystemStats = SystemStats()
    private var lastTickMs: Long = 0
    @JvmField internal val island: IslandRenderer
    private val notices: IslandNoticeQueue<Notice> = IslandNoticeQueue(MAX_QUEUED, { it.key }, { it.startedMs }, { notice, time -> notice.startedMs = time })
    private var suppressSections: Boolean = false
    private var settingsView = false
    @JvmName("isSettingsViewOpen")
    internal fun isSettingsViewOpen(): Boolean = settingsView
    private var moduleRowOpen: Boolean = false
    private var playerOpen: Boolean = false
    private val skyLevels: FloatArray = FloatArray(Spectrum.BANDS)
    private var config: ConfigManager? = null
    private var presets: PresetManager? = null
    private var expandRequest: String? = null

    @JvmName("isModulesRowOpen")
    internal fun isModulesRowOpen(): Boolean = settingsView && moduleRowOpen

    override val previewInfo: String?
        get() = island.costInfo()
    init {
        val wm: WaterMarkModule = this
        this.previewRow = object : WidgetSetting("preview", "Preview", "How the island looks right now.") {
            override fun createWidget(): Widget {
                return IslandPreviewWidget(wm)
            }
        }
        this.anchor = ModeSetting<Anchor>("position", "Position", "Where the island sits.", Anchor::class.java, Anchor.TOP_CENTER).nested<ModeSetting<Anchor>>()
        this.positionRow = object : WidgetSetting("positionPicker", "Position", "Where the island sits: click a dot.") {
            override fun createWidget(): Widget {
                return PositionPickerWidget(wm)
            }
        }
        this.offsetX = SliderSetting("offsetX", "Offset X", "Moves the island away from its corner, sideways (at 1080p; scales with the screen).", -400.0, 400.0, 0.0, 1.0).unit(" px")
        this.offsetY = SliderSetting("offsetY", "Offset Y", "Moves the island away from its edge, towards the middle (at 1080p; scales with the screen).", -40.0, 400.0, 0.0, 1.0).unit(" px")
        this.scale = SliderSetting("scale", "Scale", "Size of the island (its own scale; Minecraft's GUI scale does not change it).", 0.5, 2.0, 1.0, 0.05).unit("\u00d7")
        this.modulesRow = object : WidgetSetting("modules", "Modules", "What the island shows. Drag the handles to reorder; click a row for its options.") {
            override fun createWidget(): Widget {
                return ModuleListWidget(wm)
            }
        }
        this.order = StringListSetting("order", "Order", "The order of the island's modules.", "user", "server", "fps", "ping", "bps", "xyz", "system", "time", "weather", "music", "text").nested<StringListSetting>()
        this.panelColumns = ModeSetting<PanelColumns>("panelColumns", "Quick Settings Panel: Columns", "With chat open, \u2699 \u203a Modules lists every module in a panel: in how many columns.", PanelColumns::class.java, PanelColumns.AUTO).keywords<ModeSetting<PanelColumns>>("modules panel", "quick settings panel", "columns")
        this.panelLiveValues = BooleanSetting("panelLiveValues", "Quick Settings Panel: Live Values", "The panel's rows show each module's value now (144 fps, 23 ms); off: a short description of each.", true).keywords<BooleanSetting>("modules panel", "quick settings panel", "values")
        this.opacity = SliderSetting("opacity", "Opacity", "How solid the island's background is.", 0.0, 1.0, 0.85, 0.05)
        this.glassMode = ModeSetting<GlassMode>("glass", "Glass", "Frosted glass: the world shows through the island, softly blurred.", GlassMode::class.java, GlassMode.AUTO).keywords<ModeSetting<GlassMode>>("blur", "frosted", "transparent")
        this.outline = BooleanSetting("outline", "Outline", "A thin line around the island.", true)
        this.shadow = BooleanSetting("shadow", "Shadow", "A soft shadow under the island.", true)
        this.icons = BooleanSetting("icons", "Icons", "Small icons before the values (each module can pick its own, or none).", true)
        this.separators = BooleanSetting("separators", "Separators", "Thin lines between the modules.", true)
        this.fvColor = ModeSetting<FvColor>("logoColor", "Icon Color", "The colors of the Julia icon.", FvColor::class.java, FvColor.JULIA)
        this.fontSize = SliderSetting("fontSize", "Font Size", "Text size (at 1080p and scale 1\u00d7; the island grows with it).", 10.0, 18.0, 13.0, 0.5)
        this.accent = ColorSetting("accent", "Accent", "The island's accent: icons and highlights.", ColorSetting.Mode.STATIC, -7635713, -45096, 1.0).skipSetAll()
        this.gradients = ModeSetting<GradientSpread>("gradients", "Gradient Colors", "How a gradient or chroma accent or Global Color spreads over the island.", GradientSpread::class.java, GradientSpread.SAME)
        this.glint = BooleanSetting("glint", "Glint", "A tilted shine sweeps across the island every few seconds.", false)
        this.glintEvery = SliderSetting("glintEvery", "Every", "Seconds from one glint to the next.", 1.5, 30.0, 6.0, 0.5).unit(" s")
        this.glintTime = SliderSetting("glintTime", "Sweep Time", "How long one glint takes to cross the island.", 0.3, 3.0, 0.9, 0.05).unit(" s")
        this.glintDirection = ModeSetting<GlintDirection>("glintDirection", "Direction", "Which way the glint crosses the island.", GlintDirection::class.java, GlintDirection.LEFT_TO_RIGHT)
        this.glintAngle = SliderSetting("glintAngle", "Tilt", "How far the glint leans (0 is upright).", -60.0, 60.0, 25.0, 1.0).unit("\u00b0")
        this.glintWidth = SliderSetting("glintWidth", "Width", "How wide the glint is (at 1080p; scales with the island).", 6.0, 80.0, 22.0, 1.0).unit(" px")
        this.glintStrength = SliderSetting("glintStrength", "Strength", "How bright the glint is.", 0.05, 1.0, 0.45, 0.05)
        this.glintColor = ModeSetting<GlintColor>("glintColor", "Color", "The glint's color.", GlintColor::class.java, GlintColor.AUTO)
        this.speed = SliderSetting("speed", "Animation Speed", "How fast the island moves and changes shape.", 0.5, 2.0, 1.0, 0.05).unit("\u00d7")
        this.rollingDigits = BooleanSetting("rolling", "Rolling Digits", "Changing numbers roll into place like a counter.", true).keywords<BooleanSetting>("odometer", "counter")
        this.notifications = BooleanSetting("notifications", "Notifications", "Short messages in the island (a section switched, a preset loaded).", true).keywords<BooleanSetting>("toast", "popup", "alert")
        this.notifySections = BooleanSetting("notifySections", "Section Switched", "\"Hit Effect enabled\", \"Glow disabled\".", true)
        this.notifyPresets = BooleanSetting("notifyPresets", "Preset Loaded", "\"Preset 'Tournament' loaded\".", true)
        this.notifySource = BooleanSetting("notifySource", "Player Changed", "\"Player: Chrome\" when the music now comes from another app (not when the Music module opens its card).", true)
        this.notifyDuration = SliderSetting("notifyDuration", "Notification Time", "How long each message stays.", 1.0, 6.0, 2.5, 0.1).unit(" s")
        this.hideF3 = BooleanSetting("hideF3", "Hide with F3", "The island steps aside while the debug screen is open.", true)
        this.hideTab = BooleanSetting("hideTab", "Hide with Tab List", "The island steps aside while you hold the player list key.", true)
        this.showInMenus = BooleanSetting("showInMenus", "Show in Menus", "Also show the island in inventories and menus (always shown in chat).", false)
        this.weatherUnits = ModeSetting<Units>("weatherUnits", "Units", "Temperature units.", Units::class.java, Units.CELSIUS)
        this.islandSounds = BooleanSetting("islandSounds", "Island Sounds", "Sounds for the island's notifications and buttons.", true).keywords<BooleanSetting>(*SOUND_WORDS).preview(this.sample(Notice.Kind.SOURCE))
        this.islandVolume = SliderSetting("islandVolume", "Island Volume", "How loud the island's sounds are.", 0.0, 100.0, 100.0, 1.0).unit("%").keywords<SliderSetting>(*SOUND_WORDS).preview(this.sample(Notice.Kind.SOURCE))
        this.soundKill = BooleanSetting("soundKill", "Kill Notification", "A crisp ping over a soft thump the moment you kill a player (with Kill Effects > Island Notification).", true).keywords<BooleanSetting>(*SOUND_WORDS).preview(this.sample(Notice.Kind.KILL))
        this.soundStreak = BooleanSetting("soundStreak", "Streak Pitch Rise", "Each kill of a streak pings a note higher, up to \u00d75.", true).keywords<BooleanSetting>(*SOUND_WORDS).preview(object : Runnable {
            override fun run() {
                this@WaterMarkModule.showSample(Notice.Kind.KILL, 3)
            }
        })
        this.soundNowPlaying = BooleanSetting("soundNowPlaying", "Now Playing", "A soft pop when the island shows a new song.", false).keywords<BooleanSetting>(*SOUND_WORDS).preview(this.sample(Notice.Kind.TRACK))
        this.soundOther = BooleanSetting("soundOther", "Other Notifications", "A soft pop for the island's other messages, like \"Player: Chrome\" when the music comes from another app. Notices of changes you make yourself (a section, a preset) stay silent.", true).keywords<BooleanSetting>(*SOUND_WORDS).preview(this.sample(Notice.Kind.SOURCE))
        this.soundClicks = BooleanSetting("soundClicks", "Island Clicks", "Clicks and switch blips for the island's buttons (with chat open).", true).keywords<BooleanSetting>(*SOUND_WORDS).preview(object : Runnable {
            override fun run() {
                ModSounds.preview(Sfx.CLICK, this@WaterMarkModule.islandVolume.getFloat() / 100.0f)
            }
        })
        this.soundWhoosh = BooleanSetting("soundWhoosh", "Expand Whoosh", "A very quiet whoosh when the island opens or closes its quick settings.", true).keywords<BooleanSetting>(*SOUND_WORDS).preview(object : Runnable {
            override fun run() {
                ModSounds.preview(Sfx.WHOOSH, this@WaterMarkModule.islandVolume.getFloat() / 100.0f)
            }
        })
        this.fv = this.register(FvItem(this), true)
        this.user = this.register(UsernameItem(this), true)
        this.server = this.register(ServerItem(this), true)
        this.fps = this.register(FpsItem(this), true)
        this.ping = this.register(PingItem(this), true)
        this.bps = this.register(BpsItem(this), false)
        this.xyz = this.register(XyzItem(this), false)
        this.system = this.register(SystemItem(this), false)
        this.time = this.register(TimeItem(this), true)
        this.weatherItem = this.register(WeatherItem(this), false)
        this.music = this.register(MusicItem(this), true)
        this.text = this.register(TextItem(this), false)
        this.gear = this.register(SettingsItem(this), true)
        this.add(this.previewRow)
        this.add(this.positionRow.group<Setting>("Position"))
        this.add(this.anchor.group<Setting>("Position"))
        this.add(this.offsetX.group<Setting>("Position"))
        this.add(this.offsetY.group<Setting>("Position"))
        this.add(this.scale.group<Setting>("Position"))
        this.add(this.modulesRow.group<Setting>("Modules"))
        this.add(this.order.group<Setting>("Modules"))
        this.add(this.panelColumns.group<Setting>("Modules"))
        this.add(this.panelLiveValues.group<Setting>("Modules"))
        this.add(this.opacity.group<Setting>("Style"))
        this.add(this.glassMode.group<Setting>("Style"))
        this.add(this.outline.group<Setting>("Style"))
        this.add(this.shadow.group<Setting>("Style"))
        this.add(this.icons.group<Setting>("Style"))
        this.add(this.separators.group<Setting>("Style"))
        this.add(this.fvColor.group<Setting>("Style"))
        this.add(this.fontSize.group<Setting>("Style"))
        this.add(this.accent.group<Setting>("Style"))
        this.add(this.gradients.group<Setting>("Style"))
        this.add(this.glint.group<Setting>("Glint"))
        val glintOn: BooleanSupplier = BooleanSupplier { this@WaterMarkModule.glint.get() }
        this.add(this.glintEvery.group<Setting>("Glint").visibleWhen<Setting>(glintOn))
        this.add(this.glintTime.group<Setting>("Glint").visibleWhen<Setting>(glintOn))
        this.add(this.glintDirection.group<Setting>("Glint").visibleWhen<Setting>(glintOn))
        this.add(this.glintAngle.group<Setting>("Glint").visibleWhen<Setting>(glintOn))
        this.add(this.glintWidth.group<Setting>("Glint").visibleWhen<Setting>(glintOn))
        this.add(this.glintStrength.group<Setting>("Glint").visibleWhen<Setting>(glintOn))
        this.add(this.glintColor.group<Setting>("Glint").visibleWhen<Setting>(glintOn))
        this.add(this.speed.group<Setting>("Motion"))
        this.add(this.rollingDigits.group<Setting>("Motion"))
        this.add(this.notifications.group<Setting>("Motion"))
        val notifyOn: BooleanSupplier = BooleanSupplier { this@WaterMarkModule.notifications.get() }
        this.add(this.notifySections.group<Setting>("Motion").visibleWhen<Setting>(notifyOn))
        this.add(this.notifyPresets.group<Setting>("Motion").visibleWhen<Setting>(notifyOn))
        this.add(this.notifySource.group<Setting>("Motion").visibleWhen<Setting>(notifyOn))
        this.add(this.notifyDuration.group<Setting>("Motion").visibleWhen<Setting>(notifyOn))
        this.add(this.hideF3.group<Setting>("Visibility"))
        this.add(this.hideTab.group<Setting>("Visibility"))
        this.add(this.showInMenus.group<Setting>("Visibility"))
        this.add(this.weatherUnits.group<Setting>("Weather"))
        this.add(this.islandSounds.group<Setting>("Sounds"))
        val soundsOn: BooleanSupplier = BooleanSupplier { this@WaterMarkModule.islandSounds.get() }
        this.add(this.islandVolume.group<Setting>("Sounds").visibleWhen<Setting>(soundsOn))
        this.add(this.soundKill.group<Setting>("Sounds").visibleWhen<Setting>(soundsOn))
        this.add(this.soundStreak.group<Setting>("Sounds").visibleWhen<Setting>(BooleanSupplier { this@WaterMarkModule.islandSounds.get() && this@WaterMarkModule.soundKill.get() }))
        this.add(this.soundNowPlaying.group<Setting>("Sounds").visibleWhen<Setting>(soundsOn))
        this.add(this.soundOther.group<Setting>("Sounds").visibleWhen<Setting>(soundsOn))
        this.add(this.soundClicks.group<Setting>("Sounds").visibleWhen<Setting>(soundsOn))
        this.add(this.soundWhoosh.group<Setting>("Sounds").visibleWhen<Setting>(soundsOn))
        this.island = IslandRenderer(this)
    }

    private fun <I : IslandItem> register(item: I, on: Boolean): I {
        this.all.add(item)
        if (item !is FvItem) {
            val b:BooleanSetting = BooleanSetting("item." + item.id, item.name, item.description!!, on).nested<BooleanSetting>()
            item.shown = this.add(b)
        }
        return item
    }

    @JvmName("registerNested")
    internal fun <S : Setting> registerNested(setting: S): S {
        setting.nested<S>()
        return this.add(setting)
    }

    fun connect(config: ConfigManager, presets: PresetManager) {
        this.config = config
        this.presets = presets
        presets.setListener(this)
        for (m: Module in Core.instance!!.modules.modules) {
            if (m === this) continue
            m.enabledSetting.addListener(object :  Runnable {
                override fun run() {
                    this@WaterMarkModule.sectionSwitched(m)
                }
            })
        }
    }

    @JvmName("draw")
    internal fun draw(): IslandDraw {
        return this.island.draw()
    }

    @JvmName("rolling")
    internal fun rolling(): Boolean {
        return this.rollingDigits.get()
    }

    @JvmName("tint")
    internal fun tint(tint: IconTint, s: IslandStyle, x: Float): Int {
        return s.paint(tint.paint, x)
    }

    @JvmName("gradientsAcross")
    internal fun gradientsAcross(): Boolean {
        return this.gradients.get() === GradientSpread.ACROSS
    }

    @JvmName("stats")
    internal fun stats(): SystemStats {
        return this.stats
    }

    @JvmName("toggleSettingsView")
    internal fun toggleSettingsView() {
        this.settingsView = !this.settingsView
        if (this.settingsView) {
            this.moduleRowOpen = false
            this.playerOpen = false
        }
        this.islandWhoosh()
    }

    @JvmName("closeSettingsView")
    internal fun closeSettingsView() {
        this.settingsView = false
    }

    @JvmName("openModulesRow")
    internal fun openModulesRow(open: Boolean) {
        if (open && !this.moduleRowOpen) {
            this.island.modulesPanel().reset()
        }
        if (open != this.moduleRowOpen) {
            this.islandWhoosh()
        }
        this.moduleRowOpen = open
    }

    @JvmName("openPlayer")
    internal fun openPlayer(open: Boolean) {
        val shown = this.playerOpen || this.music.wantsCard(ClientClock.millis())
        this.playerOpen = open
        if (!open) this.music.closeCard()
        if (open != shown) this.islandWhoosh()
    }

    @JvmName("pinPlayer")
    internal fun pinPlayer() {
        this.playerOpen = true
    }

    @JvmName("wantsPlayer")
    internal fun wantsPlayer(nowMs: Long): Boolean =
        this.isShown(this.music) && (this.playerOpen && this.music.song() != null || this.music.wantsCard(nowMs))

    @JvmName("songCard")
    internal fun songCard() {
        if (this.islandSounds.get() && this.soundNowPlaying.get()) {
            ModSounds.island(Sfx.NOTIFY, 1.0f, this.islandVolume.getFloat() / 100.0f)
        }
    }

    @JvmName("songMessage")
    internal fun songMessage(text: String) {
        val n = Notice(Notice.Kind.TRACK, "track", text, 0, IslandIcons.Icon.NOTE, null).sound(Sfx.NOTIFY)
        if (this.notices.current()?.key == n.key && this.notifications.get() && this.isEnabled) {
            this.notices.replace(n, ClientClock.millis())
        } else {
            this.post(n)
        }
    }

    @JvmName("playerChanged")
    internal fun playerChanged(player: String) {
        this.post(Notice(Notice.Kind.SOURCE, "source", "Player: " + player, 0, IslandIcons.Icon.APP, null).sound(Sfx.NOTIFY))
    }

    @JvmName("openMenuAtModules")
    internal fun openMenuAtModules(item: IslandItem?) {
        this.settingsView = false
        this.moduleRowOpen = false
        this.playerOpen = false
        ZywlScreen.openAt(this.id, if (item == null) null else "module:" + item.id, if (item == null) "modules" else null)
    }

    override fun onScreenKey(screen: GuiScreen?): Boolean {
        if (!Keyboard.getEventKeyState() || Keyboard.getEventKey() != Keyboard.KEY_ESCAPE || !ChatDetect.isChat(screen)) return false
        if (this.isModulesRowOpen()) {
            this.openModulesRow(false)
            return true
        }
        if (this.playerOpen && this.wantsPlayer(ClientClock.millis())) {
            this.openPlayer(false)
            return true
        }
        return false
    }

    fun setAllSections(on: Boolean) {
        this.suppressSections = true
        try {
            for (m: Module in this.island.settingsView().sections()) {
                m.isEnabled = on
            }
        } finally {
            this.suppressSections = false
        }
        this.post(Notice(Notice.Kind.SECTION, "section:*", if (on) "All sections enabled" else "All sections disabled", if (on) -12723068 else -43674, null, null))
    }

    @JvmName("allItems")
    internal fun allItems(): List<IslandItem> {
        return this.all
    }

    override fun afterLoad(json: JsonObject?): Boolean {
        if (json == null || json.has(this.fvColor.id) || !json.has(OLD_LOGO_COLOR)) return false
        val old = json[OLD_LOGO_COLOR]
        val kept = if (old.isJsonPrimitive) FvColor.values().firstOrNull { it.name == old.asString } else null
        if (kept == null || kept === FvColor.ACCENT) return false
        this.fvColor.set(kept)
        return true
    }

    override fun summary(): String {
        var n: Int = 0
        for (item: IslandItem in this.middleItems()) {
            if (!this.isShown(item)) continue
            ++n
        }
        return n.toString() + (if (n == 1) " module" else " modules")
    }

    override fun hasMoveHud(): Boolean {
        return true
    }

    @JvmName("middleItems")
    internal fun middleItems(): List<IslandItem> {
        if (this.order.version() != this.orderVersion) {
            this.orderVersion = this.order.version()
            this.itemOrder.rebuild(this.all, this.order.get(), this.fv, this.gear, this.ordered)
        }
        return this.ordered
    }

    @JvmName("find")
    internal fun find(id: String): IslandItem? {
        return this.itemOrder.find(this.all, id)
    }

    @JvmName("moveItem")
    internal fun moveItem(from: Int, to: Int) {
        val ids: List<String>? = this.itemOrder.movedIds(this.middleItems(), from, to)
        if (ids != null) this.order.set(ids)
    }

    @JvmName("isShown")
    internal fun isShown(item: IslandItem): Boolean {
        return item.shown?.get() != false
    }

    @JvmName("accentNow")
    internal fun accentNow(time: Double): Int {
        return this.accent.getColor(0.0f, time) or -0x1000000
    }

    fun drawPanelSwitchForColorCheck(x: Float, y: Float, w: Float, h: Float): FloatArray {
        return this.island.panelSwitchForCheck(x, y, w, h)
    }

    fun panelSwitchColorForCheck(): Int {
        return this.island.panelSwitchColor or -0x1000000
    }

    fun drawIslandForColorCheck(x: Float, y: Float, w: Float, h: Float): FloatArray {
        FvItem.colorCheck = true
        try {
            this.island.renderPreview(x, y, w, h, -10000.0f, -10000.0f)
        } finally {
            FvItem.colorCheck = false
        }
        return this.island.fvBoxForCheck()
    }

    fun fvColorForCheck(): IntArray {
        return intArrayOf(this.fv.lastColor or -0x1000000, if (this.fvColor.get().paint === IslandStyle.Paint.ACCENT) 1 else 0)
    }

    fun lookAccent(time: Double): Int {
        return this.accentNow(time)
    }

    fun lookOpacity(): Float {
        return this.opacity.getFloat()
    }

    fun lookGlass(): GlassMode {
        return this.glassMode.get()
    }

    fun lookOutline(): Boolean {
        return this.outline.get()
    }

    fun lookShadow(): Boolean {
        return this.shadow.get()
    }

    fun glintOn(): Boolean {
        return this.glint.get()
    }

    fun glintEvery(): Float {
        return this.glintEvery.getFloat()
    }

    fun glintSweep(): Float {
        return this.glintTime.getFloat()
    }

    fun glintDirection(): GlintDirection {
        return this.glintDirection.get()
    }

    fun glintTilt(): Float {
        return this.glintAngle.getFloat()
    }

    fun glintWidth(): Float {
        return this.glintWidth.getFloat()
    }

    fun glintStrength(): Float {
        return this.glintStrength.getFloat()
    }

    fun glintColor(): GlintColor {
        return this.glintColor.get()
    }

    @JvmName("mc")
    internal fun mc(): Minecraft {
        return Minecraft.getMinecraft()
    }

    fun islandBounds(): FloatArray? {
        return if (this.isEnabled) this.island.boundsGui() else null
    }

    fun islandBoundsAt(a: Anchor): FloatArray? {
        return this.island.boundsAtGui(a)
    }

    fun islandAnchor(): Anchor {
        return this.anchor.get()
    }

    fun setIslandAnchor(a: Anchor) {
        this.anchor.set(a)
    }

    fun islandScale(): SliderSetting {
        return this.scale
    }

    fun resetIslandPlace() {
        this.anchor.reset()
        this.offsetX.reset()
        this.offsetY.reset()
        this.scale.reset()
    }

    @JvmName("post")
    internal fun post(n: Notice) {
        if (!this.notifications.get() || !this.isEnabled) {
            return
        }
        when (n.kind) {
            Notice.Kind.SECTION -> {
                if (!this.notifySections.get()) return
            }
            Notice.Kind.PRESET -> {
                if (!this.notifyPresets.get()) return
            }
            Notice.Kind.SOURCE -> {
                if (!this.notifySource.get()) return
            } else -> Unit
        }
        this.notices.enqueue(n)
    }

    fun postKill(text: String, streak: Int) {
        if (!this.notifications.get() || !this.isEnabled) {
            return
        }
        val n:Notice = Notice(Notice.Kind.KILL, "kill", text, 0, IslandIcons.Icon.SKULL, null)
        this.notices.dropQueued({ queued-> queued.kind === Notice.Kind.KILL })
        this.notices.replace(n, ClientClock.millis())
        if (this.islandSounds.get() && this.soundKill.get()) {
            ModSounds.island(Sfx.KILL, WaterMarkModule.streakPitch(if (this.soundStreak.get()) streak else 1), this.islandVolume.getFloat() / 100.0f)
        }
    }

    @JvmName("notice")
    internal fun notice(nowMs: Long): Notice? {
        if (this.isModulesRowOpen()) {
            this.notices.pause()
            return null
        }
        val duration: Long = Math.round(this.notifyDuration.get() * 1000.0)
        return this.notices.advance(nowMs, duration, this::playShown)
    }

    private fun playShown(n: Notice) {
        val sound = n.sound ?: return
        if (n.silent) {
            return
        }
        val volume: Float = this.islandVolume.getFloat() / 100.0f
        if (n.preview) {
            ModSounds.preview(sound, n.pitch, volume)
        } else if (this.islandSounds.get() && this.soundOn(n.kind)) {
            ModSounds.island(sound, n.pitch, volume)
        }
    }

    private fun soundOn(kind: Notice.Kind): Boolean {
        when (kind) {
            Notice.Kind.KILL -> {
                return this.soundKill.get()
            }
            Notice.Kind.TRACK -> {
                return this.soundNowPlaying.get()
            } else -> return this.soundOther.get()
        }
    }

    @JvmName("islandClick")
    internal fun islandClick() {
        if (this.islandSounds.get() && this.soundClicks.get()) {
            ModSounds.island(Sfx.CLICK, 1.0f, this.islandVolume.getFloat() / 100.0f)
        }
    }

    @JvmName("islandToggle")
    internal fun islandToggle(on: Boolean) {
        if (this.islandSounds.get() && this.soundClicks.get()) {
            ModSounds.island(if (on) Sfx.TOGGLE_ON else Sfx.TOGGLE_OFF, 1.0f, this.islandVolume.getFloat() / 100.0f)
        }
    }

    @JvmName("islandConfirm")
    internal fun islandConfirm() {
        if (this.islandSounds.get() && this.soundClicks.get()) {
            ModSounds.island(Sfx.CONFIRM, 1.0f, this.islandVolume.getFloat() / 100.0f)
        }
    }

    @JvmName("islandWhoosh")
    internal fun islandWhoosh() {
        if (this.islandSounds.get() && this.soundWhoosh.get()) {
            ModSounds.island(Sfx.WHOOSH, 1.0f, this.islandVolume.getFloat() / 100.0f)
        }
    }

    fun accountSkinUpdated() {
        this.post(Notice(Notice.Kind.SECTION, "account-skin", "Account skin updated", -12723068, null, null))
    }

    fun soundMuteChanged(muted: Boolean) {
        this.post(Notice(Notice.Kind.INFO, "sound-mute", if (muted) "Mod sounds off" else "Mod sounds on", 0, if (muted) IslandIcons.Icon.SPEAKER_OFF else IslandIcons.Icon.SPEAKER, null))
    }

    @JvmName("uiNotice")
    internal fun uiNotice(key: String, text: String, icon: IslandIcons.Icon?) {
        val n:Notice = Notice(Notice.Kind.INFO, "ui:" + key, text, 0, icon, null)
        val current: Notice? = this.notices.current()
        if (current != null && current.key == n.key && this.notifications.get() && this.isEnabled) {
            this.notices.replace(n, ClientClock.millis())
            return
        }
        this.post(n)
    }

    private fun sample(kind: Notice.Kind): Runnable {
        return object :  Runnable {
            override fun run() {
                this@WaterMarkModule.showSample(kind, 1)
            }
        }
    }

    @JvmName("showSample")
    internal fun showSample(kind: Notice.Kind, streak: Int) {
        val n: Notice
        when (kind) {
            Notice.Kind.KILL -> {
                n = Notice(kind, "sample", "Steve" + (if (streak > 1) "  \u00d7" + streak else ""), 0, IslandIcons.Icon.SKULL, null).sound(Sfx.KILL)
                n.pitch = WaterMarkModule.streakPitch(streak)
            }
            Notice.Kind.TRACK -> {
                n = Notice(kind, "sample", "A new song  \u2014  An artist", 0, IslandIcons.Icon.NOTE, null).sound(Sfx.NOTIFY)
            } else -> {
                n = Notice(Notice.Kind.SOURCE, "sample", "Player: Chrome", 0, IslandIcons.Icon.APP, null).sound(Sfx.NOTIFY)
            }
        }
        n.preview = true
        this.notices.replace(n, ClientClock.millis())
        this.playShown(n)
    }

    private fun clearNotices() {
        this.notices.clear()
    }

    @JvmName("currentNotice")
    internal fun currentNotice(): Notice? {
        return this.notices.current()
    }

    fun partSwitched(id: String, name: String, on: Boolean) {
        if (Minecraft.getMinecraft().currentScreen is ZywlScreen) {
            return
        }
        this.post(Notice(Notice.Kind.SECTION, "section:" + id, name + (if (on) " enabled" else " disabled"), if (on) -12723068 else -43674, null, null))
    }

    fun partOnOff(id: String, name: String, on: Boolean) {
        if (Minecraft.getMinecraft().currentScreen is ZywlScreen) {
            return
        }
        this.post(Notice(Notice.Kind.SECTION, "section:" + id, name + (if (on) " on" else " off"), if (on) -12723068 else -43674, null, null))
    }

    fun settingNotice(id: String, text: String) {
        if (Minecraft.getMinecraft().currentScreen is ZywlScreen) {
            return
        }
        this.post(Notice(Notice.Kind.SECTION, "section:" + id, text, -12723068, null, null))
    }

    private fun sectionSwitched(m: Module) {
        if (this.suppressSections || this.config != null && this.config!!.isLoading || this.presets != null && this.presets!!.isApplying) {
            return
        }
        val screen: GuiScreen? = Minecraft.getMinecraft().currentScreen
        if (screen is ZywlScreen) {
            return
        }
        val on: Boolean = m.isEnabled
        this.post(Notice(Notice.Kind.SECTION, "section:" + m.id, m.name + (if (on) " enabled" else " disabled"), if (on) -12723068 else -43674, null, null))
    }

    override fun presetLoaded(name: String, warning: String?) {
        this.post(Notice(Notice.Kind.PRESET, "preset", "Preset '" + name + "' loaded", 0, IslandIcons.Icon.LAYERS, null))
        if (warning != null) {
            this.post(Notice(Notice.Kind.INFO, "preset-warning", warning, -43674, null, warning))
        }
    }

    override fun onClientTick() {
        this.tickItems()
        val sys: Boolean = this.isShown(this.system)
        this.stats.want(sys && this.system.wantsCpu(), sys && this.system.wantsGpu())
        IslandCheck.tick()
        if (!this.island.isInteractive() && !IslandCheck.isRunning()) {
            this.settingsView = false
            this.playerOpen = false
        }
    }

    private fun tickItems() {
        this.lastTickMs = System.currentTimeMillis()
        val items: List<IslandItem> = this.all
        for (i: Int in items.indices) {
            val item: IslandItem = items.get(i)
            if (!this.isShown(item)) continue
            item.tick()
        }
    }

    @JvmName("ensureTicked")
    internal fun ensureTicked() {
        if (System.currentTimeMillis() - this.lastTickMs > 100L) {
            this.tickItems()
        }
    }

    fun wantLevelsForSky(on: Boolean) {
        if (on) MusicPlayer.want(this.music.source.get(), true)
    }

    fun musicUnavailableReason(): String? = when {
        !MusicPlayer.isSupported() || MusicPlayer.state() == MusicPlayer.State.UNAVAILABLE -> "Needs Windows 10 or 11, whose media controls tell which app plays"
        !MusicPlayer.canHear() -> "Needs Windows 10 version 2004 or newer to hear the player"
        else -> null
    }

    fun musicBass(): Float {
        return if (MusicPlayer.hears()) MusicPlayer.levels(this.skyLevels, 0.0) else -1.0f
    }

    override fun optionArtHeight(setting: Setting?): Float = if (setting === this.music.look) 26.0f else 0.0f

    override fun drawOptionArt(
        setting: Setting?, option: Enum<*>?, x: Float, y: Float, w: Float, h: Float,
        time: Double, selected: Boolean, accent: Int
    ) {
        if (option is MusicLook) this.music.menu.drawLook(option, x, y, w, h)
    }

    override fun onRenderHud(partialTicks: Float) {
        this.island.renderHud()
    }

    override fun onScreenDrawn(screen: GuiScreen?) {
        this.island.renderOverScreen(screen)
    }

    override fun onScreenMouse(screen: GuiScreen?): Boolean {
        return this.island.mouseInput(screen)
    }

    override fun onWorldChange() {
        this.bps.reset()
    }

    protected override fun onEnable() {}

    protected override fun onDisable() {
        this.stats.stop()
        MusicPlayer.stop()
        this.music.forget()
        this.clearNotices()
        this.settingsView = false
        this.playerOpen = false
    }

    fun shutdown() {
        this.stats.stop()
        MusicPlayer.stop()
    }

    override fun getAccentColor(time: Double): Int {
        return this.accentNow(time)
    }

    override fun isGroupCollapsible(group: String?): Boolean {
        return "Weather" == group || "Motion" == group || "Visibility" == group || "Glint" == group
    }

    override fun isGroupCollapsedByDefault(group: String?): Boolean {
        if ("Weather" == group) {
            return !this.isShown(this.weatherItem)
        }
        return false
    }

    override fun resetToDefaults() {
        for (s: Setting in this.settings) {
            if (s === this.enabled || s.isPersonal) continue
            s.reset()
        }
    }

    fun pillForTest(): FloatArray {
        return this.island.pillForTest()
    }

    fun costForTest(): Float {
        return this.island.costForTest()
    }

    fun visibilityForTest(): Float {
        return this.island.visibilityForTest()
    }

    fun layerForTest(): Int {
        return this.island.layerForTest()
    }

    fun clickForTest(x: Float, y: Float): Boolean {
        return this.island.clickForTest(x, y)
    }

    fun tooltipForTest(x: Float, y: Float): String? {
        val h: IslandItem.Hit? = this.island.hitForTest(x, y)
        return h?.tooltip
    }

    fun blockForTest(id: String): FloatArray? {
        val item: IslandItem? = this.find(id)
        return if (item == null) null else this.island.blockForTest(item)
    }

    fun chipForTest(n: Int): FloatArray? {
        return this.island.chipForTest(n)
    }

    fun glassForTest(): Boolean {
        return IslandGlass.isAvailable()
    }

    fun orderForTest(): List<String> {
        val ids: ArrayList<String> = ArrayList<String>()
        ids.add(this.fv.id)
        for (item: IslandItem in this.middleItems()) {
            ids.add(item.id)
        }
        ids.add(this.gear.id)
        return ids
    }

    fun showItemForTest(id: String, on: Boolean) {
        val item: IslandItem? = this.find(id)
        if (item != null && item.shown != null) {
            item.shown?.set(on)
        }
    }

    fun moveItemForTest(from: Int, to: Int) {
        this.moveItem(from, to)
    }

    fun noticeForTest(text: String, on: Boolean) {
        this.post(Notice(Notice.Kind.SECTION, "test:" + text, text, if (on) -12723068 else -43674, null, null))
    }

    fun currentNoticeForTest(): String? {
        val current: Notice? = this.notices.current()
        return current?.text
    }

    fun lastQueuedNoticeForTest(): String? {
        val last: Notice? = this.notices.lastQueued()
        return last?.text
    }

    fun weatherForTest(): String? {
        this.weatherItem.tick()
        return this.weatherItem.panelValue()
    }

    fun queuedNoticesForTest(): Int {
        return this.notices.queuedCount()
    }

    fun clearNoticesForTest() {
        this.clearNotices()
    }

    fun sampleForTest(kind: String, streak: Int) {
        val k:Notice.Kind = if ("dm" == kind) Notice.Kind.DISCORD_DM else (if ("mention" == kind) Notice.Kind.DISCORD_MENTION else (if ("voice" == kind) Notice.Kind.DISCORD_VOICE else (if ("kill" == kind) Notice.Kind.KILL else (if ("track" == kind) Notice.Kind.TRACK else Notice.Kind.SOURCE))))
        this.showSample(k, streak)
    }

    fun chipIndexForTest(id: String): Int {
        val s: List<Module> = this.island.settingsView().sections()
        for (i: Int in s.indices) {
            if (s[i].id != id) continue
            return i
        }
        return -1
    }

    fun quickSettingsClickForTest(chip: Int) {
        this.island.settingsView().sections()
        this.island.settingsView().click(if (chip < 0) 450 else 200 + chip)
    }

    fun statsForTest(): SystemStats {
        return this.stats
    }

    fun settingsViewForTest(open: Boolean) {
        this.settingsView = open
        this.moduleRowOpen = false
    }

    fun panelForTest(): FloatArray {
        return this.island.panelForTest()
    }

    fun panelRowForTest(id: String?): FloatArray? {
        return this.island.panelRowForTest(id)
    }

    fun panelButtonsForTest(): FloatArray? {
        return this.island.panelButtonsForTest()
    }

    fun panelDetailsForTest(): List<String> {
        return this.island.modulesPanel().detailsForTest()
    }

    fun panelWheelForTest(dwheel: Int): Boolean {
        return this.island.modulesPanel().wheel(dwheel)
    }

    fun modulesRowOpenForTest(): Boolean {
        return this.isModulesRowOpen()
    }

    fun escapeForTest(): Boolean {
        if (this.isModulesRowOpen()) {
            this.openModulesRow(false)
            return true
        }
        return false
    }

    fun roomForTest(units: Float) {
        this.island.roomForTest = units
    }

    fun fvOffsetForTest(): FloatArray {
        return this.island.fvOffsetForTest()
    }

    fun glintForTest(progress: Float) {
        this.island.glintForTest(progress)
    }

    fun fvEffectTimeForTest(seconds: Double) {
        this.fv.effectTimeForTest(seconds)
    }

    fun colorsForTest(): IntArray {
        val s: IslandStyle = this.island.styleForTest()
        val p: FloatArray = this.island.pillForTest()
        val mid: Float = p[0] + p[2] / 2.0f
        return intArrayOf(this.fv.lastColor, this.fps.lastIconColor, this.weatherItem.lastIconColor, this.text.lastColor, this.xyz.lastLetterColor, s.globalAt(mid), s.accentAt(mid))
    }

    fun expandRowForTest(id: String) {
        this.expandRequest = id
    }

    @JvmName("takeExpandRequest")
    internal fun takeExpandRequest(): String? {
        val id: String? = this.expandRequest
        this.expandRequest = null
        return id
    }

    fun currentNoticeSilentForTest(): Boolean? {
        return this.notices.current()?.silent
    }

    fun currentNoticeActionForTest(): String? {
        val current: Notice? = this.notices.current()
        return current?.actionTip
    }

    fun personalIdsForTest(): List<String> {
        val ids: ArrayList<String> = ArrayList<String>()
        for (s: Setting in this.settings) {
            if (!s.isPersonal) continue
            ids.add(s.id)
        }
        return Collections.unmodifiableList<String>(ids)
    }

    enum class Anchor private constructor(private val displayName: String): Displayable {
        TOP_LEFT("Top Left"),
        TOP_CENTER("Top Center"),
        TOP_RIGHT("Top Right"),
        BOTTOM_LEFT("Bottom Left"),
        BOTTOM_RIGHT("Bottom Right");

        @JvmName("isLeft")
        internal fun isLeft(): Boolean = this == TOP_LEFT || this == BOTTOM_LEFT

        @JvmName("isRight")
        internal fun isRight(): Boolean = this == TOP_RIGHT || this == BOTTOM_RIGHT

        @JvmName("isBottom")
        internal fun isBottom(): Boolean = this == BOTTOM_LEFT || this == BOTTOM_RIGHT

        override fun displayName(): String {
            return this.displayName
        }

        override fun description(): String {
            return "The island sits in the " + this.displayName.lowercase(java.util.Locale.getDefault()) + " of the screen."
        }
    }

    enum class PanelColumns private constructor(private val displayName: String, private val description: String,  @JvmField val count: Int): Displayable {
        AUTO("Auto", "Two; one on narrow screens or a big island, three on very wide screens", 0),
        ONE("1", "One column", 1),
        TWO("2", "Two columns", 2),
        THREE("3", "Three columns", 3);

        override fun displayName(): String {
            return this.displayName
        }

        override fun description(): String {
            return this.description
        }
    }

    enum class GlassMode private constructor(private val displayName: String, private val description: String): Displayable {
        AUTO("Auto", "Glass on the glass themes, solid on the others"),
        ON("On", "Always frosted glass"),
        OFF("Off", "Always solid");

        override fun displayName(): String {
            return this.displayName
        }

        override fun description(): String {
            return this.description
        }
    }

    enum class FvColor private constructor(private val displayName: String, private val description: String,  @JvmField internal val paint: IslandStyle.Paint): Displayable {
        JULIA("Julia", "Its own peach, pink and violet", IslandStyle.Paint.ACCENT),
        ACCENT("Accent", "The island's accent color", IslandStyle.Paint.ACCENT),
        GLOBAL("Global Color", "The Global Color (static, gradient or chroma)", IslandStyle.Paint.GLOBAL),
        TEXT("Text", "The text color", IslandStyle.Paint.TEXT);

        override fun displayName(): String {
            return this.displayName
        }

        override fun description(): String {
            return this.description
        }
    }

    enum class IconTint private constructor(private val displayName: String, private val description: String,  @JvmField internal val paint: IslandStyle.Paint): Displayable {
        SOFT("Soft", "The text color with a touch of the accent", IslandStyle.Paint.SOFT),
        ACCENT("Accent", "The island's accent", IslandStyle.Paint.ACCENT),
        TEXT("Text", "The text color", IslandStyle.Paint.TEXT),
        GLOBAL("Global", "The Global Color (static, gradient or chroma)", IslandStyle.Paint.GLOBAL);

        override fun displayName(): String {
            return this.displayName
        }

        override fun description(): String {
            return this.description
        }
    }

    enum class GradientSpread private constructor(private val displayName: String, private val description: String): Displayable {
        SAME("Same Everywhere", "Every part set to the same color shows exactly the same color"),
        ACROSS("Across the Island", "Gradients and chroma run from one end of the island to the other");

        override fun displayName(): String {
            return this.displayName
        }

        override fun description(): String {
            return this.description
        }
    }

    enum class GlintDirection private constructor(private val displayName: String, private val description: String): Displayable {
        LEFT_TO_RIGHT("Left to Right", "Every glint starts at the left end"),
        RIGHT_TO_LEFT("Right to Left", "Every glint starts at the right end"),
        BACK_AND_FORTH("Back and Forth", "Left to right, then right to left");

        override fun displayName(): String {
            return this.displayName
        }

        override fun description(): String {
            return this.description
        }
    }

    enum class GlintColor private constructor(private val displayName: String, private val description: String): Displayable {
        AUTO("Auto", "White, or the accent on Light Mode (white does not show on a white island)"),
        WHITE("White", "A white shine"),
        ACCENT("Accent", "The island's accent"),
        GLOBAL("Global", "The Global Color");

        override fun displayName(): String {
            return this.displayName
        }

        override fun description(): String {
            return this.description
        }
    }

    enum class WeatherSource private constructor(private val displayName: String, private val description: String): Displayable {
        INGAME("In-game", "The world's own weather (no internet)"),
        REAL("Real", "Your city's weather from Open-Meteo");

        override fun displayName(): String {
            return this.displayName
        }

        override fun description(): String {
            return this.description
        }
    }

    enum class Units private constructor(private val displayName: String, private val description: String): Displayable {
        CELSIUS("\u00b0C", "Degrees Celsius"),
        FAHRENHEIT("\u00b0F", "Degrees Fahrenheit");

        override fun displayName(): String {
            return this.displayName
        }

        override fun description(): String {
            return this.description
        }
    }

    internal class Notice(@JvmField val kind: Kind, @JvmField val key: String, @JvmField val text: String, @JvmField val dot: Int,
    @JvmField val icon: IslandIcons.Icon?, @JvmField val tooltip: String?) {
        @JvmField var action: Runnable? = null
        @JvmField var actionTip: String? = null
        @JvmField var sound: Sfx? = null
        @JvmField var pitch: Float = 1.0f
        @JvmField var silent: Boolean = false
        @JvmField var preview: Boolean = false
        @JvmField var startedMs: Long = 0
        @JvmField var textW: Float = -1.0f
        @JvmField var measuredPx: Int = 0
        @JvmField var shown: String? = null

        @JvmName("isDiscord")
        internal fun isDiscord(): Boolean = this.kind == Kind.DISCORD_DM || this.kind == Kind.DISCORD_MENTION || this.kind == Kind.DISCORD_VOICE

        fun onClick(action: Runnable?, tip: String?): Notice {
            this.action = action
            this.actionTip = tip
            return this
        }

        fun sound(sfx: Sfx?): Notice {
            this.sound = sfx
            return this
        }

        enum class Kind {
            SECTION,
            PRESET,
            TRACK,
            SOURCE,
            INFO,
            KILL,
            DISCORD_DM,
            DISCORD_MENTION,
            DISCORD_VOICE

        }
    }

    companion object {
        internal const val GREEN: Int = -12723068
        internal const val RED: Int = -43674
        private const val MAX_QUEUED: Int = 6
        private const val OLD_LOGO_COLOR: String = "fvColor"
        private val SOUND_WORDS:Array<String> = arrayOf<String>("sound", "sounds", "audio", "volume", "mute", "sfx")

        @JvmStatic
        @JvmName("streakPitch")
        internal fun streakPitch(streak: Int): Float {
            val steps: FloatArray = floatArrayOf(1.0f, 1.1892f, 1.3348f, 1.4983f, 1.7818f)
            return steps[Math.max(0, Math.min(steps.size, streak) - 1)]
        }

        @JvmStatic
        @JvmName("preview")
        internal fun preview(text: String): String {
            val t:String = text.replace('\n', ' ').replace('\r', ' ').replace(("\\s+").toRegex(), " ").trim({ it <= ' ' })
            return if (t.length > 90) t.substring(0, 89).trim({ it <= ' ' }) + "\u2026" else t
        }

        @JvmStatic
        @Throws(IOException::class)
        fun saveIconsForTest(file: File) {
            ImageIO.write(IslandIcons.paint(), "png", file)
        }
    }
}
