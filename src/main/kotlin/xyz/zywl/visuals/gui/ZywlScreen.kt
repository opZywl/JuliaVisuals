/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.gui

import com.google.gson.JsonElement
import java.io.IOException
import java.util.ArrayList
import java.util.Collections
import java.util.HashMap
import java.util.HashSet
import java.util.IdentityHashMap
import java.util.Locale
import java.util.function.BooleanSupplier
import java.util.function.Consumer
import java.util.function.Supplier
import xyz.zywl.visuals.compat.OpenLink
import xyz.zywl.visuals.core.ClientClock
import xyz.zywl.visuals.core.Core
import xyz.zywl.visuals.core.Keybinds
import xyz.zywl.visuals.core.ModuleManager
import xyz.zywl.visuals.gui.Density
import xyz.zywl.visuals.gui.GlassRenderer
import xyz.zywl.visuals.gui.GlobalSearch
import xyz.zywl.visuals.gui.GuiCheck
import xyz.zywl.visuals.gui.GuiColors
import xyz.zywl.visuals.gui.MenuClipboard
import xyz.zywl.visuals.gui.MenuIcons
import xyz.zywl.visuals.gui.MenuMemory
import xyz.zywl.visuals.gui.MenuNav
import xyz.zywl.visuals.gui.MenuPrefs
import xyz.zywl.visuals.gui.PresetsPage
import xyz.zywl.visuals.gui.PreviewRenderer
import xyz.zywl.visuals.gui.SectionCategories
import xyz.zywl.visuals.gui.SectionSearch
import xyz.zywl.visuals.gui.SectionsPopover
import xyz.zywl.visuals.gui.SoundsBlock
import xyz.zywl.visuals.gui.TabRow
import xyz.zywl.visuals.gui.Theme
import xyz.zywl.visuals.gui.Ui
import xyz.zywl.visuals.gui.UiProbe
import xyz.zywl.visuals.gui.WelcomeGuide
import xyz.zywl.visuals.hook.GlRecovery
import xyz.zywl.visuals.gui.layout.JumpChipLayout
import xyz.zywl.visuals.gui.layout.LayoutEntry
import xyz.zywl.visuals.gui.layout.LayoutGroup
import xyz.zywl.visuals.gui.layout.LayoutPage
import xyz.zywl.visuals.gui.layout.ScreenPanelGeometry
import xyz.zywl.visuals.gui.layout.ScreenScaleMath
import xyz.zywl.visuals.gui.layout.ScreenHeaderLayout
import xyz.zywl.visuals.gui.layout.ScreenRowLayout
import xyz.zywl.visuals.gui.layout.ScreenTooltip
import xyz.zywl.visuals.gui.layout.ScreenSidebarLayout
import xyz.zywl.visuals.gui.layout.SectionLayout
import xyz.zywl.visuals.gui.layout.SectionLayouts
import xyz.zywl.visuals.gui.layout.Slot
import xyz.zywl.visuals.gui.popup.ChoicePopover
import xyz.zywl.visuals.gui.popup.ColorPopover
import xyz.zywl.visuals.gui.popup.ContextMenu
import xyz.zywl.visuals.gui.popup.Popovers
import xyz.zywl.visuals.gui.search.SearchBar
import xyz.zywl.visuals.gui.search.SearchEntry
import xyz.zywl.visuals.gui.search.SearchIndex
import xyz.zywl.visuals.gui.search.SearchIndexes
import xyz.zywl.visuals.gui.search.SearchList
import xyz.zywl.visuals.gui.search.SearchResult
import xyz.zywl.visuals.gui.widget.CardsWidget
import xyz.zywl.visuals.gui.widget.ChipsWidget
import xyz.zywl.visuals.gui.widget.CollapsiblePreview
import xyz.zywl.visuals.gui.widget.ColorWidget
import xyz.zywl.visuals.gui.widget.HeaderWidget
import xyz.zywl.visuals.gui.widget.HintWidget
import xyz.zywl.visuals.gui.widget.ItemListWidget
import xyz.zywl.visuals.gui.widget.ItemRulesWidget
import xyz.zywl.visuals.gui.widget.NoteWidget
import xyz.zywl.visuals.gui.widget.NoticeWidget
import xyz.zywl.visuals.gui.widget.PageLinkWidget
import xyz.zywl.visuals.gui.widget.PresetsWidget
import xyz.zywl.visuals.gui.widget.ScrollBar
import xyz.zywl.visuals.gui.widget.Segmented
import xyz.zywl.visuals.gui.widget.SegmentedWidget
import xyz.zywl.visuals.gui.widget.SliderWidget
import xyz.zywl.visuals.gui.widget.StartingLookWidget
import xyz.zywl.visuals.gui.widget.TextFieldWidget
import xyz.zywl.visuals.gui.widget.ToggleWidget
import xyz.zywl.visuals.gui.widget.Widget
import xyz.zywl.visuals.module.MiniSection
import xyz.zywl.visuals.module.Module
import xyz.zywl.visuals.module.watermark.IslandIcons
import xyz.zywl.visuals.module.weapons.WeaponsModule
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.render.Textures
import xyz.zywl.visuals.setting.BooleanSetting
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.HasWidget
import xyz.zywl.visuals.setting.ItemListSetting
import xyz.zywl.visuals.setting.ItemRulesSetting
import xyz.zywl.visuals.setting.ModeSetting
import xyz.zywl.visuals.setting.PresetSetting
import xyz.zywl.visuals.setting.Setting
import xyz.zywl.visuals.setting.SettingDefaults
import xyz.zywl.visuals.setting.SettingStyle
import xyz.zywl.visuals.setting.SliderSetting
import xyz.zywl.visuals.setting.TextSetting
import xyz.zywl.visuals.sound.ModSounds
import xyz.zywl.visuals.sound.Sfx
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiScreen
import net.minecraft.client.gui.ScaledResolution
import net.minecraft.client.renderer.GlStateManager
import net.minecraft.client.resources.I18n
import net.minecraft.client.settings.GameSettings
import net.minecraft.client.settings.KeyBinding
import org.lwjgl.input.Keyboard
import org.lwjgl.input.Mouse

class ZywlScreen(parent: GuiScreen?) : GuiScreen() {
    private var sideW: Float = 164.0f
    private val sidebarLayout: ScreenSidebarLayout = ScreenSidebarLayout()
    private var sideMode: MenuPrefs.SidebarStyle = MenuPrefs.SidebarStyle.FULL
    private var headerH: Float = 64.0f
    private val globalBar: SearchBar = SearchBar()
    private val globalSearch: GlobalSearch
    private var globalPage: Boolean = false
    private var globalPressed: Boolean = false
    private var globalX: Float = -10000.0f
    private var globalY: Float = 0f
    private var globalW: Float = 0f
    private var globalH: Float = 0f
    private var magX: Float = -10000.0f
    private var magY: Float = 0f
    private var magS: Float = 0f
    private val wordmark: BrandMark.Art = BrandMark.nextWordmark()
    private var moveMode: Boolean = false
    private var movingPanel: Boolean = false
    private var moveWasOn: Boolean = false
    private var movePressedButton: Boolean = false
    private var moveDragged: Boolean = false
    private var moveStartX: Float = 0f
    private var moveStartY: Float = 0f
    private var moveFromX: Float = 0f
    private var moveFromY: Float = 0f
    private var moveOffX: Float = 0f
    private var moveOffY: Float = 0f
    private var moveBtnX: Float = -10000.0f
    private var moveBtnY: Float = 0f
    private var moveBtnS: Float = 14.0f
    private var moveBtnHover: Float = 0f
    private val panelGeometry: ScreenPanelGeometry = ScreenPanelGeometry()
    private var movable: Boolean = true
    private var hdrMoveX: Float = -10000.0f
    private var lastMoveClick: Long = 0L
    private var brandX: Float = -10000.0f
    private var brandY: Float = 0f
    private var brandW: Float = 0f
    private var brandH: Float = 0f
    private var brandButtonS: Float = 0f
    private var brandButtonY: Float = 0f
    private var brandDiscordX: Float = -10000.0f
    private var brandGithubX: Float = -10000.0f
    private var brandHover: Float = 0f
    private var discordHover: Float = 0f
    private var githubHover: Float = 0f
    private var magHover: Float = 0f
    private var hdrSectionsX: Float = -10000.0f
    private var hdrSearchX: Float = -10000.0f
    private var hdrSectionsHover: Float = 0f
    private var hdrSearchHover: Float = 0f
    private val dotAnim: MutableMap<Module, FloatArray> = IdentityHashMap()
    private val navEntries: MutableList<NavEntry> = ArrayList()
    private val navAnim: MutableMap<Any, FloatArray> = HashMap()
    private var navContent: Float = 0f
    private var backX: Float = 0f
    private var backY: Float = 0f
    private var backS: Float = 20.0f
    private var backShown: Boolean = false
    private var searchX: Float = 0f
    private var searchW: Float = 0f
    private var searchH: Float = 20.0f
    private var moveX: Float = -10000.0f
    private var moveY: Float = 0f
    private var moveW: Float = 0f
    private var moveHover: Float = 0f
    private var hdrSettingsX: Float = -10000.0f
    private var hdrPresetsX: Float = -10000.0f
    private var hdrIconY: Float = 0f
    private var hdrSettingsHover: Float = 0f
    private var hdrPresetsHover: Float = 0f
    private var buttonH: Float = 22.0f
    private var switchW: Float = 38.0f
    private var switchH: Float = 20.0f
    private var setH: Float = 30.0f
    private val tabRow: TabRow = TabRow()
    private var tabsShown: Boolean = false
    private var tabSlideX: Float = 0f
    private val actionBoxes: MutableList<FloatArray> = ArrayList()
    private val actionList: MutableList<Module.HeaderAction> = ArrayList()
    private val actionHover: MutableMap<Module.HeaderAction, FloatArray> = IdentityHashMap()
    private var actionsIconOnly: Boolean = false
    private var jumpY: Float = 0f
    private var jumpH: Float = 0f
    private var jumpWanted: Boolean = false
    private var jumpGroups: Int = 0
    private var jumpPage: LayoutPage? = null
    private val jumpChips: MutableList<FloatArray> = ArrayList()
    private val jumpHeaders: MutableList<HeaderWidget> = ArrayList()
    private var collapseX: Float = 0f
    private var collapseW: Float = 0f
    private var collapseHover: Float = 0f
    private val chipHover: MutableMap<HeaderWidget, Float> = IdentityHashMap()
    private var jumpPick: HeaderWidget? = null
    private var jumpTarget: HeaderWidget? = null
    private var jumpFrames: Int = 0
    private var splitAt: Int = -1
    private var splitFor: String? = null
    private val sticky: Array<HeaderWidget?> = arrayOfNulls<HeaderWidget>(2)
    private val stickyY: FloatArray = FloatArray(2)
    private val stickyClip: FloatArray = FloatArray(2)
    private val columnX: FloatArray = FloatArray(2)
    private var columnW: Float = 0f
    private var columns: Int = 1
    private var lastListTop: Float = Float.NaN
    private var rowClipX: Float = 0f
    private var rowClipW: Float = 0f
    private var rowClipTop: Float = 0f
    private var previewW: Float = 206.0f
    private val parent: GuiScreen?
    private val modules: ModuleManager
    private var module: Module? = null
    private val widgets: MutableList<Widget> = ArrayList()
    private val widgetHeaders: MutableList<HeaderWidget?> = ArrayList()
    private val widgetPages: MutableList<LayoutPage?> = ArrayList()
    private val headerGroups: MutableMap<HeaderWidget, LayoutGroup> = IdentityHashMap()
    private val widgetDepths: MutableList<Int> = ArrayList()
    private val settingsRows: ScreenRowLayout = ScreenRowLayout(this.widgets, this.widgetHeaders,
        this.widgetDepths, this::shows, this::packable, this::drawRow)
    private val widgetParents: MutableList<Int> = ArrayList()
    private var layout: SectionLayout? = null
    private var page: LayoutPage? = null
    private var pageFade: Float = 1.0f
    private var rowChildren: Array<IntArray> = emptyArray<IntArray>()
    private var rowOpen: BooleanArray = BooleanArray(0)
    private var arrowTurn: FloatArray = FloatArray(0)
    private var shownDensity: Density.Mode? = null
    private var anchorWidth: Float = -1.0f
    private var lastListWheel: Long = 0L
    private var rowMx: Float = 0f
    private var rowMy: Float = 0f
    private var rowMouseIn: Boolean = false
    private var rowTip: String? = null
    private var backHover: Float = 0f
    private val navHost: MenuNav.Host = object : MenuNav.Host {
        override fun openPage(module: Module?, key: String?): Boolean {
            if (module !== this@ZywlScreen.module) return false
            val target = layout?.page(key) ?: return false
            showPage(target, true)
            return true
        }

        override fun openStylePage(module: Module?, style: SettingStyle?): Boolean {
            if (module !== this@ZywlScreen.module) return false
            val target = layout?.stylePage(style) ?: return false
            showPage(target, true)
            return true
        }
    }


    private val preview: PreviewRenderer = PreviewRenderer()
    private var docked: Boolean = false
    private var dragFade: Float = 0f
    private var peekFade: Float = 0f
    private var lastNanos: Long = 0L
    private var open: Float = 0f
    private var openAlpha: Float = 1.0f
    private var closing: Boolean = false
    private var closeAsked: Long = 0L
    private val listBar: ScrollBar = ScrollBar()
    private var listRestore: Float = -1.0f
    private var settingsRestore: Float = -1.0f
    private var restoreFrames: Int = 0
    private var barDrag: ScrollBar? = null
    private var active: Widget? = null
    private var focused: Widget? = null
    private var previewDrag: Boolean = false
    private var mouseX: Float = -10000.0f
    private var mouseY: Float = -10000.0f
    private var accent: Int = -7635713
    private var accentSet: Boolean = false
    private val navBar: ScrollBar = ScrollBar()
    private var navShown: Module? = null
    private var navPlaced: Boolean = false
    private var navShownH: Float = 0f
    private var resetHover: Float = 0f
    private var switchHover: Float = 0f
    private var switchKnob: Float = -1.0f
    private var resetConfirmUntil: Long = 0L
    private val tooltip: ScreenTooltip = ScreenTooltip()
    private var frameTooltip: String? = null
    private var listeningForKey: Boolean = false
    private var keyHover: Float = 0f
    private var keyListen: Float = 0f
    private var settingsPage: Boolean = false
    private var settingsHover: Float = 0f
    private val settingsBar: ScrollBar = ScrollBar()
    private var presetsPage: Boolean = false
    private var presetsHover: Float = 0f
    private var presetsUi: PresetsPage? = null
    private var presetsX: Float = 0f
    private var presetsY: Float = 0f
    private val globalWidget: ColorWidget
    private val viewThemeControl: Segmented = Segmented()
    private var viewThemeX: Float = 0f
    private var viewThemeY: Float = -10000.0f
    private var viewThemeW: Float = 0f
    private val sidebarControl: Segmented = Segmented()
    private var sidebarX: Float = 0f
    private var sidebarY: Float = -10000.0f
    private var sidebarW: Float = 0f
    private val scaleControl: Segmented = Segmented()
    private var scaleX: Float = 0f
    private var scaleY: Float = -10000.0f
    private var scaleW: Float = 0f
    private val scaleDraft: SliderSetting = SliderSetting("guiScaleFine", "Fine Scale", "The GUI scale in 1 % steps (it applies when you let go).", 75.0, 200.0, 100.0, 1.0).unit("%")
    private val scaleWidget: SliderWidget = SliderWidget(this.scaleDraft)
    private var syncingDraft: Boolean = false
    private val fullScreenWidget: ToggleWidget = ToggleWidget(MenuPrefs.FULL_SCREEN)
    private var sizeResetX: Float = 0f
    private var sizeResetY: Float = -10000.0f
    private var sizeResetW: Float = 0f
    private var sizeResetHover: Float = 0f
    private var guide: WelcomeGuide? = null
    private var guideButtonX: Float = 0f
    private var guideButtonY: Float = -10000.0f
    private var guideButtonW: Float = 0f
    private var guideButtonHover: Float = 0f
    private var topRows: Int = 1
    private val groupOfSetting: MutableMap<Setting, LayoutGroup> = IdentityHashMap()
    private var resizing: Boolean = false
    private var resizeStartX: Float = 0f
    private var resizeStartY: Float = 0f
    private var resizeStartW: Float = 0f
    private var resizeStartH: Float = 0f
    private var resizeW: Float = 0f
    private var resizeH: Float = 0f
    private var gripHover: Float = 0f
    private var lastGripClick: Long = 0L
    private var panelHShown: Float = -1.0f
    private val flashWidget: ToggleWidget
    private val soundsBlock: SoundsBlock
    private var hoverTarget: Any? = null
    private var listHover: Widget? = null
    private var setAllX: Float = 0f
    private var setAllY: Float = 0f
    private var setAllW: Float = 0f
    private var setAllHover: Float = 0f
    private var setAllConfirmUntil: Long = 0L
    private var setAllDoneUntil: Long = 0L
    private var setAllCount: Int = 0
    private val cardHover: FloatArray = FloatArray(Theme.Style.values().size)
    private val cardPalette: Array<Theme.Palette?> = arrayOfNulls<Theme.Palette>(Theme.Style.values().size)
    private var lightX: Float = -0.35f
    private var lightY: Float = -0.9f
    private var settingsX: Float = 0f
    private var settingsY: Float = 0f
    private var settingsW: Float = 0f
    private var navTop: Float = 0f
    private var navH: Float = 0f
    private val cardX: FloatArray = FloatArray(Theme.Style.values().size)
    private val cardY: FloatArray = FloatArray(Theme.Style.values().size)
    private var cardW: Float = 0f
    private var cardH: Float = 0f
    private var vw: Float = 0f
    private var vh: Float = 0f
    private var panelX: Float = 0f
    private var panelY: Float = 0f
    private var panelW: Float = 0f
    private var panelH: Float = 0f
    private var panelXShown: Float = -1.0f
    private var panelWShown: Float = -1.0f
    private var listX: Float = 0f
    private var listY: Float = 0f
    private var listW: Float = 0f
    private var listH: Float = 0f
    private var previewX: Float = 0f
    private var previewY: Float = 0f
    private var previewH: Float = 0f
    private var switchX: Float = -10000.0f
    private var switchY: Float = -10000.0f
    private var resetX: Float = 0f
    private var resetY: Float = 0f
    private var resetW: Float = 0f
    private var bannerReason: String? = null
    private var bannerX: Float = 0f
    private var bannerY: Float = -10000.0f
    private var bannerW: Float = 0f
    private var bannerH: Float = 0f
    private var bannerBtnX: Float = -10000.0f
    private var bannerBtnW: Float = 0f
    private var bannerBtnHover: Float = 0f
    private var testX: Float = 0f
    private var testY: Float = 0f
    private var testW: Float = 0f
    private var testHover: Float = 0f
    private var keyX: Float = 0f
    private var keyY: Float = 0f
    private var keyW: Float = 0f
    private val searchBar: SearchBar = SearchBar()
    private val searchTexts: MutableMap<String?, String> = HashMap()
    private var searchFor: String? = null
    private var searchY: Float = 0f
    private var sectionSearch: SectionSearch? = null
    private var settingsSearch: SectionSearch? = null
    private val widgetOf: MutableMap<Setting, Widget> = IdentityHashMap()
    private val settingOf: MutableMap<Widget, Setting> = IdentityHashMap()
    private var searchPressed: Boolean = false
    private var highlightNext: SearchEntry? = null
    private val searchHost: SectionSearch.Host = object : SectionSearch.Host {
        override fun reveal(result: SearchResult, widget: Widget) = showInSection(result, widget)
        override fun openOther(page: String?, query: String, entry: SearchEntry) = openFromSearch(page, query, entry)
        override fun setQuery(text: String) {
            searchBar.setText(text)
            searchBar.focus()
        }

        override fun blocked(): Boolean = this@ZywlScreen.blocked()

        override fun otherIndexes(): List<SearchIndex> {
            val out = ArrayList<SearchIndex>()
            val here = pageKey()
            for (module in modules.modules) {
                if (module.id != here) out.add(SearchIndexes.of(module))
            }
            if (here != "#settings") out.add(settingsIndex())
            return out
        }
    }

    private var revealWidget: Widget? = null
    private var revealOffset: Float = 0f
    private var revealHeight: Float = 0f
    private var revealFrames: Int = 0
    private var revealStart: Long = 0L
    private var pulseWidget: Widget? = null
    private var pulseOffset: Float = 0f
    private var pulseHeight: Float = 0f
    private var pulseStart: Long = 0L
    private var settingsReveal: String? = null
    private var settingsRevealStart: Long = 0L
    private var settingsRevealY: Float = 0f
    private var settingsRevealH: Float = 0f
    private var scrollOwner: Module? = null
    private var sideways: Boolean = false
    private var warmNext: Int = 0
    private var shownPx: Float = -1.0f
    private var zoomToastUntil: Long = 0L
    private val headerLayout: ScreenHeaderLayout = ScreenHeaderLayout()
    private var headerIcons: Boolean = false
    private var accentModule: Module? = null
    private var accentFrom: Int = 0
    private var accentBlend: Float = 1.0f
    private var jumpMoreX: Float = -10000.0f
    private var jumpMoreW: Float = 0f
    private var jumpMoreHover: Float = 0f
    private val jumpOverflow: MutableList<HeaderWidget> = ArrayList()
    private val previewTests: Array<FloatArray?> = arrayOfNulls<FloatArray>(4)
    private var previewTestCount: Int = 0
    private val previewTestHover: FloatArray = FloatArray(4)
    private var staticForTest: ColorSetting? = null
    private var staticBeforeTest: JsonElement? = null
    private val typingKeys: MutableSet<Int> = HashSet()

    init {
        this.parent = parent
        modules = Core.instance!!.modules
        globalWidget = ColorWidget(Core.instance!!.globalColor).alwaysExpanded()
        flashWidget = ToggleWidget(Core.instance!!.reduceFlashing)
        soundsBlock = SoundsBlock(Core.instance!!.sounds)
        scaleDraft.addListener {
            if (!(syncingDraft || active === scaleWidget && scaleWidget.isDragging)) {
                applyScaleDraft()
            }
        }
        ColorWidget.globalEditor = Runnable {
            ModSounds.gui(Sfx.SECTION)
            openSettings(true)
        }
        ModSounds.gui(Sfx.GUI_OPEN)
        MenuNav.host = navHost
        globalSearch = GlobalSearch(object : GlobalSearch.Host {
            override fun reveal(page: String?, query: String, result: SearchResult?) {
                revealFromGlobal(page, query, result)
            }

            override fun settingsIndex(): SearchIndex = ZywlScreen.settingsIndex()
        }, modules.modules)
        val rememberedPage = MenuMemory.page()
        val remembered = if (rememberedPage != null && !rememberedPage.startsWith("#")) {
            modules.get(rememberedPage)
        } else {
            null
        }
        select(remembered ?: modules.modules[0])
        when (rememberedPage) {
            "#settings" -> openSettings(false)
            "#presets" -> openPresets()
        }
        if (!MenuMemory.guideDone() && firstTimeShown()) openGuide()
        GuiCheck.attach(this)
    }

    override fun initGui() {
        Keyboard.enableRepeatEvents(true)
    }

    override fun onGuiClosed() {
        GuiCheck.running?.abort(this)
        peekHeld = false
        Keyboard.enableRepeatEvents(false)
        if (MenuNav.host === navHost) MenuNav.host = null
        dropFocus()
        sectionSearch?.clearFilters()
        GlassRenderer.release()
        Ui.endMenuScale()
        rememberScroll()
        MenuMemory.page(pageKey())
        Core.instance!!.config!!.saveIfDirty()
    }

    override fun doesGuiPauseGame(): Boolean = false

    fun parentScreen(): GuiScreen? = parent

    private fun close() {
        if (!closing) {
            closing = true
            closeAsked = System.nanoTime()
            dropFocus()
            ModSounds.gui(Sfx.GUI_CLOSE)
        }
    }

    fun peekFadeForTest(): Float = peekFade

    private fun openGuide() {
        guide = WelcomeGuide(object : WelcomeGuide.Host {
            override fun sectionSwitches(): FloatArray? = dotsArea()
            override fun sidebarHidden(): Boolean = sideMode == MenuPrefs.SidebarStyle.HIDDEN

            override fun searchBox(): FloatArray? =
                if (globalPage) null else floatArrayOf(searchX, searchY, searchW, searchH)

            override fun globalSearch(): FloatArray = when (sideMode) {
                MenuPrefs.SidebarStyle.HIDDEN -> floatArrayOf(hdrSearchX, hdrIconY, buttonH, buttonH)
                MenuPrefs.SidebarStyle.ICONS -> floatArrayOf(magX, magY, magS, magS)
                else -> floatArrayOf(globalX, globalY, globalW, globalH)
            }

            override fun presetsButton(): FloatArray =
                if (sideMode == MenuPrefs.SidebarStyle.HIDDEN) floatArrayOf(hdrPresetsX, hdrIconY, buttonH, buttonH)
                else floatArrayOf(presetsX, presetsY, setH, setH)

            override fun closed(done: Boolean) {
                MenuMemory.guideDone(true)
                guide = null
            }
        })
    }

    fun checkShow(p: GuiCheck.Page) {
        dropFocus()
        val special = p.special
        if (special != null) {
            when (special) {
                "#settings" -> openSettings(true)
                "#presets" -> openPresets()
                else -> {
                    globalBar.setText("color")
                    openGlobal()
                    globalBar.unfocus()
                    updateSearch()
                }
            }
            return
        }
        if (p.module !== module || !modulePage()) showSection(p.module!!)
        val sub = p.sub
        if (sub != null) {
            val target = layout!!.page(sub)
            if (target != null && target !== page) showPage(target, false)
        } else if (page?.isSection() == false) {
            showPage(layout!!.firstPage(), false)
        }
        tabRow.forcedMode = p.tabMode
        val weaponTab = p.weaponTab
        val models = module as? WeaponsModule
        if (weaponTab != null && models != null) {
            val compare = weaponTab.endsWith("+compare")
            models.previewForTest(if (compare) weaponTab.removeSuffix("+compare") else weaponTab, null, 1f)
            models.compareForTest(compare, -1f)
        }
        for (i in widgets.indices) {
            val widget = widgets[i]
            if (widget is HeaderWidget) widget.isCollapsed = false
            else if (widget is CollapsiblePreview) widget.setOpenForCheck(!p.previewsFolded)
            if (i < rowChildren.size && rowChildren[i].isNotEmpty()) setOptionsOpen(i, true)
        }
    }

    private class NavEntry(val module: Module?, val category: String?, val y: Float, val h: Float)

    override fun drawScreen(unusedX: Int, unusedY: Int, partialTicks: Float) {
        val start = System.nanoTime()
        try {
            this.drawScreenInner()
        } catch (failure: Throwable) {
            this.menuFailed(failure)
        } finally {
            val took = System.nanoTime() - start
            drawNanosTotal += took
            drawNanosMax = Math.max(drawNanosMax, took)
            ++drawFrames
        }
    }

    private fun menuFailed(failure: Throwable) {
        GlRecovery.afterFailure()
        Core.LOG.error("The menu hit an error and closed", failure)
        Core.chat("The menu hit an error and closed. The details are in the game log.")
        this.mc.displayGuiScreen(null)
    }

    private fun warmSearch() {
        val all = this.modules.modules
        if (this.open < 1f || this.closing || this.warmNext >= all.size) return
        val m = all[this.warmNext++]
        if (!SearchIndexes.isBuilt(m)) SearchIndexes.of(m)
    }

    private fun drawScreenInner() {
        val now = ClientClock.nanos()
        val dt = if (this.lastNanos == 0L) 0f else Math.min(0.1f, (now - this.lastNanos).toFloat() / 1.0e9f)
        this.lastNanos = now
        if (this.closing) {
            this.open -= dt / 0.14f
            if (this.open <= 0f || (dt <= 0f && System.nanoTime() - this.closeAsked > 1_000_000_000L)) {
                this.mc.displayGuiScreen(this.parent)
                return
            }
        } else {
            this.open = Math.min(1f, this.open + dt / 0.22f)
        }
        val anim = Easing.outCubic(Easing.clamp01(this.open))
        val measure = this.open >= 1f && !this.closing && GuiCheck.running?.beforeFrame(this) == true
        Ui.ensureFonts()
        Textures.ensureLoaded()
        this.updateAccent(dt)
        Theme.apply(Core.instance!!.theme.get(), this.accent)
        this.updateScale(dt)
        Ui.offsetY = (1f - anim) * 10f
        this.mouseX = Mouse.getX().toFloat() / Ui.px
        this.mouseY = (this.mc.displayHeight - Mouse.getY() - 1).toFloat() / Ui.px - Ui.offsetY
        if (GuiCheck.running != null) {
            this.mouseX = -10000f
            this.mouseY = -10000f
        }
        this.layout(dt)
        if (this.open >= 1f && !this.closing) GuiColors.attach(this.vw, this.vh)
        if (this.modulePage()) {
            MenuMemory.markOpened(this.module!!.id)
            this.scrollOwner = this.module
        }
        val reveal = pendingReveal
        if (reveal != null && this.open >= 1f) {
            pendingReveal = if (++pendingRevealTries < 10) reveal else null
            if (pendingReveal == null) pendingRevealTries = 0
            if (this.revealSettingForTest(reveal)) {
                pendingReveal = null
                pendingRevealTries = 0
                this.pulseWidget = this.revealWidget
                this.pulseOffset = 0f
                this.pulseHeight = -1f
                this.pulseStart = ClientClock.nanos()
            }
        }
        this.warmSearch()
        val sr = ScaledResolution(this.mc)
        val k = Ui.px / sr.scaleFactor.toFloat()
        GlStateManager.pushMatrix()
        GlStateManager.scale(k, k, 1f)
        setupState()
        Ui.beginFrame()
        try {
            if (this.mc.theWorld == null) Ui.gradientV(0f, 0f, this.vw, this.vh, 0f, -15723749, -16447990)
            if (Theme.GLASS || this.settingsPage) {
                GlassRenderer.capture(Ui.px)
                this.updateLight(dt)
            } else GlassRenderer.skip()
            val dragging = this.docked && this.active?.isDragging == true
            this.dragFade = Easing.approach(this.dragFade, if (dragging) 1f else 0f, 12f, dt)
            this.peekFade = Easing.approach(this.peekFade, if (peekHeld) 1f else 0f, 10f, dt)
            this.openAlpha = anim
            Ui.pushAlpha(anim)
            Ui.pushAlpha((1f - 0.8f * this.dragFade) * (1f - this.peekFade))
            if (this.docked) {
                Ui.gradientH(0f, 0f, this.vw * 0.74f, this.vh, 0f, Theme.BACKDROP_BOTTOM, Theme.BACKDROP_TOP and 0xFFFFFF)
            } else {
                Ui.gradientV(0f, 0f, this.vw, this.vh, 0f, Theme.BACKDROP_TOP, Theme.BACKDROP_BOTTOM)
            }
            GlStateManager.translate(0f, Ui.offsetY, 0f)
            this.frameTooltip = null
            this.listHover = null
            val realX = this.mouseX
            val realY = this.mouseY
            if (Popovers.covers(this.mouseX, this.mouseY) || this.guide?.contains(this.mouseX, this.mouseY) == true) {
                this.mouseX = -10000f
                this.mouseY = -10000f
            }
            if (measure || UiProbe.overlay) UiProbe.begin()
            this.drawPanel()
            this.drawGrip(dt)
            this.drawSidebar(dt)
            this.drawHeader(dt)
            this.updateSearch()
            this.drawSearchBar(dt)
            when {
                this.globalPage -> this.drawGlobalPage(dt)
                this.settingsPage -> this.drawSettingsPage(dt)
                this.presetsPage -> this.drawPresetsPage(dt)
                else -> {
                    this.drawTabs(dt)
                    if (this.searching()) this.drawSearchList(dt)
                    else {
                        this.drawList(dt)
                        this.drawJumpBar(dt)
                    }
                    this.drawPreview(dt)
                    this.drawInfo()
                }
            }
            this.mouseX = realX
            this.mouseY = realY
            this.guide?.let { guide ->
                val free = !Popovers.covers(this.mouseX, this.mouseY)
                guide.render(this.panelX + this.sideW + 18f, this.panelW - this.sideW - 36f, this.panelY + this.panelH,
                    if (free) this.mouseX else -10000f, if (free) this.mouseY else -10000f, dt, this.accent)
                if (free && guide.contains(this.mouseX, this.mouseY)) this.frameTooltip = guide.tooltip()
            }
            Popovers.render(this.mouseX, this.mouseY, dt, this.accent)
            if (Popovers.covers(this.mouseX, this.mouseY)) this.frameTooltip = Popovers.tooltip(this.mouseX, this.mouseY)
            if (UiProbe.recording()) {
                UiProbe.end()
                if (measure) GuiCheck.running?.measured(this, UiProbe.items())
                if (UiProbe.overlay) UiProbe.drawOverlay()
            }
            Ui.popAlpha()
            this.drawMoveOverlay()
            this.tooltip.update(if (this.peekFade > 0.01f) null else this.frameTooltip, dt)
            this.tooltip.draw(this.mouseX, this.mouseY, this.vw, this.vh)
            this.drawZoomToast()
            Ui.popAlpha()
            val hovered = if (this.closing || this.open < 0.6f) null else this.hoverTargetNow()
            if (hovered !== this.hoverTarget) {
                this.hoverTarget = hovered
                if (hovered != null) ModSounds.hover()
            }
        } finally {
            Ui.endFrame()
            restoreState()
            GlStateManager.popMatrix()
        }
    }

    private fun hoverTargetNow(): Any? {
        val x = this.mouseX
        val y = this.mouseY
        if (this.guide?.contains(x, y) == true) return "guide"
        if (inside(x, y, this.settingsX, this.settingsY, this.settingsW, this.setH) ||
            inside(x, y, this.hdrSettingsX, this.hdrIconY, this.buttonH, this.buttonH)) return "#settings"
        if (inside(x, y, this.presetsX, this.presetsY, this.setH, this.setH) ||
            inside(x, y, this.hdrPresetsX, this.hdrIconY, this.buttonH, this.buttonH)) return "#presets"
        if (inside(x, y, this.moveBtnX, this.moveBtnY, this.moveBtnS, this.moveBtnS)) return "move"
        if (inside(x, y, this.magX, this.magY, this.magS, this.magS) ||
            inside(x, y, this.hdrSearchX, this.hdrIconY, this.buttonH, this.buttonH)) return "global"
        if (inside(x, y, this.hdrSectionsX, this.hdrIconY, this.buttonH, this.buttonH)) return "sections"
        if (this.onGrip(x, y)) return "grip"
        val nav = this.navAt(x, y)
        if (nav != null) {
            val m = nav.module
            if (m != null && this.onNavDot(nav, x, y)) return this.dotAnim(m)
            return m ?: nav.category
        }
        if (this.backShown && inside(x, y, this.backX - 2f, this.backY - 2f, this.backS + 4f, this.backS + 4f)) return "back"
        if (this.globalPage) return this.globalSearch.hoverTarget()
        if (!this.modulePage()) return null
        if (inside(x, y, this.switchX - 4f, this.switchY - 4f, this.switchW + 8f, this.switchH + 8f)) return "switch"
        if (inside(x, y, this.resetX, this.resetY, this.resetW, this.buttonH)) return "reset"
        if (this.module!!.hasTestAction() && inside(x, y, this.testX, this.testY, this.testW, this.buttonH)) return "test"
        if (inside(x, y, this.moveX, this.moveY, this.moveW, this.buttonH)) return "move"
        for (i in 0 until minOf(this.actionBoxes.size, this.actionList.size)) {
            val b = this.actionBoxes[i]
            if (inside(x, y, b[0], b[1], b[2], b[3])) return this.actionList[i]
        }
        if (this.tabsShown && this.tabRow.contains(x, y)) return this.tabRow.hoverTarget(x, y)
        if (inside(x, y, this.collapseX, this.jumpY, this.collapseW, this.jumpH)) return "collapse"
        for (i in this.jumpChips.indices) {
            val c = this.jumpChips[i]
            if (inside(x, y, c[0], c[1], c[2], c[3])) return this.jumpHeaders[i]
        }
        return this.listHover
    }

    private fun drawHeader(dt: Float) {
        val cx = this.panelX + this.sideW + 18f
        val right = this.panelX + this.panelW - 18f
        val row1 = this.headerRow1()
        val row2 = this.headerRow2()
        val ts = titleSize()
        val ds = descSize()
        val section = this.modulePage()
        val page = this.page
        val sub = section && page != null && !page.isSection() && !page.isTab()
        val title: String
        val desc: String
        when {
            this.globalPage -> {
                title = "Search"
                val n = this.globalSearch.resultCount()
                desc = when {
                    !this.globalSearch.searching() -> "Every section and Settings at once: pick a match to open it there."
                    n == 0 -> "No matches in any section."
                    else -> (if (n == 1) "1 match" else "$n matches") + " in " + this.globalSearch.where() + ": pick one to open it there (Esc goes back)."
                }
            }
            this.settingsPage -> {
                title = "Settings"
                desc = "Global color, menu key, view theme and the look of this menu."
            }
            this.presetsPage -> {
                title = "Presets"
                desc = "Save everything under a name, and switch between setups in one click."
            }
            sub -> {
                title = page!!.title
                desc = page.parent!!.title + "  ›  " + (page.description ?: page.title)
            }
            else -> {
                val m = this.module!!
                title = m.name
                desc = m.description
            }
        }
        var x = cx
        if (this.hdrSectionsX > -5000f) {
            val over = this.barDrag == null && inside(this.mouseX, this.mouseY, this.hdrSectionsX, this.hdrIconY, this.buttonH, this.buttonH)
            val open = Popovers.current() is SectionsPopover
            this.hdrSectionsHover = Easing.approach(this.hdrSectionsHover, if (over) 1f else 0f, 16f, dt)
            Ui.registerControl(this.hdrSectionsX, this.hdrIconY, this.buttonH, this.buttonH, "☰")
            Ui.surface(this.hdrSectionsX, this.hdrIconY, this.buttonH, this.buttonH, this.buttonH / 2f,
                if (open) Theme.ACCENT_SOFT else ColorUtil.lerp(Theme.SURFACE, Theme.SURFACE_HOVER, this.hdrSectionsHover))
            MenuIcons.sections(this.hdrSectionsX + this.buttonH / 2f, this.hdrIconY + this.buttonH / 2f, this.buttonH * 0.46f,
                if (open) this.accent else ColorUtil.lerp(Theme.TEXT_DIM, Theme.TEXT, this.hdrSectionsHover))
            if (over) this.frameTooltip = "Sections: open one, or switch it on or off with its dot"
            x = this.hdrSectionsX + this.buttonH + 8f
        }
        if (this.backShown) {
            val overBack = this.barDrag == null && inside(this.mouseX, this.mouseY, this.backX - 2f, this.backY - 2f, this.backS + 4f, this.backS + 4f)
            this.backHover = Easing.approach(this.backHover, if (overBack) 1f else 0f, 16f, dt)
            Ui.registerControl(this.backX, this.backY, this.backS, this.backS, "←")
            Ui.surface(this.backX, this.backY, this.backS, this.backS, this.backS / 2f, ColorUtil.lerp(Theme.SURFACE, Theme.SURFACE_HOVER, this.backHover))
            MenuIcons.back(this.backX + this.backS / 2f - this.backHover * 1.2f, this.backY + this.backS / 2f, this.backS * 0.42f, ColorUtil.lerp(Theme.TEXT_DIM, this.accent, this.backHover))
            if (overBack) this.frameTooltip = "Back to ${this.page!!.parent!!.title} (Esc, or the mouse's back button)"
            x = this.backX + this.backS + 8f
        }
        var buttonsLeft = right
        for (bx in floatArrayOf(this.testX, this.resetX, this.moveX, this.hdrSettingsX, this.hdrSearchX, this.hdrMoveX)) {
            if (bx > -5000f) buttonsLeft = Math.min(buttonsLeft, bx)
        }
        for (b in this.actionBoxes) buttonsLeft = Math.min(buttonsLeft, b[0])
        val textEnd = buttonsLeft - 10f
        val room = Math.max(20f, textEnd - x - if (section) this.switchW + 10f else 0f)
        val shownTitle = Ui.ellipsize(title, ts, room, true)
        Ui.textMiddle(shownTitle, x, row1, ts, Theme.TEXT, true)
        if (section) {
            this.switchX = x + Ui.widthBold(shownTitle, ts) + 10f
            this.switchY = row1 - this.switchH / 2f
            val overSwitch = this.barDrag == null && inside(this.mouseX, this.mouseY, this.switchX - 4f, this.switchY - 4f, this.switchW + 8f, this.switchH + 8f)
            this.switchHover = Easing.approach(this.switchHover, if (overSwitch) 1f else 0f, 16f, dt)
            val on = this.headerSwitch().get()
            val target = if (on) 1f else 0f
            this.switchKnob = if (this.switchKnob < 0f) target else Easing.approach(this.switchKnob, target, 18f, dt)
            ToggleWidget.drawSwitch(this.switchX, this.switchY, this.switchW, this.switchH, this.switchKnob, this.accent)
            if (overSwitch) {
                val name = this.page?.takeIf { it.styleSwitch != null }?.title ?: this.module!!.name
                this.frameTooltip = "Turns $name " + if (on) "off" else "on"
            }
        }
        Ui.textMiddle(Ui.ellipsize(desc, ds, this.searchX - 12f - x, false), x, row2, ds, Theme.TEXT_DIM, false)
        if (section) this.drawHeaderButtons(dt)
        if (this.sideMode == MenuPrefs.SidebarStyle.HIDDEN) this.drawHeaderIcons(dt)
        Ui.rect(cx, this.panelY + this.headerH, right - cx, 0.8f, Theme.DIVIDER)
    }

    private fun drawHeaderButtons(dt: Float) {
        val h = this.buttonH
        val r = h / 2f
        val bs = buttonText()
        val dense = Density.dense() || this.headerIcons
        for (i in 0 until minOf(this.actionBoxes.size, this.actionList.size)) {
            val a = this.actionList[i]
            val b = this.actionBoxes[i]
            val hv = this.actionHover.getOrPut(a) { FloatArray(1) }
            val over = this.barDrag == null && inside(this.mouseX, this.mouseY, b[0], b[1], b[2], b[3])
            hv[0] = Easing.approach(hv[0], if (over) 1f else 0f, 16f, dt)
            Ui.registerControl(b[0], b[1], b[2], b[3], a.label)
            if (a.primary) {
                Ui.roundRect(b[0], b[1], b[2], b[3], r, ColorUtil.lerp(Theme.ACCENT_SOFT, Theme.ACCENT_SOFT_HOVER, hv[0]))
                Ui.accentOutline(b[0], b[1], b[2], b[3], r, 1f, if (hv[0] > 0.5f) Theme.ACCENT_HOVER else this.accent)
            } else {
                Ui.surface(b[0], b[1], b[2], b[3], r, ColorUtil.lerp(Theme.SURFACE, Theme.SURFACE_HOVER, hv[0]))
            }
            val c = if (a.primary) this.accent else ColorUtil.lerp(Theme.TEXT_DIM, Theme.TEXT, hv[0])
            val icon = h * 0.52f
            val ix = if (this.actionsIconOnly) b[0] + (b[2] - icon) / 2f else b[0] + 5f + (h * 0.55f - icon) / 2f
            IslandIcons.draw(a.icon, ix, b[1] + (h - icon) / 2f, icon, c)
            if (!this.actionsIconOnly) {
                Ui.textMiddle(a.label, b[0] + h * 0.55f + 6f, b[1] + h / 2f, bs,
                    if (a.primary) Theme.TEXT else ColorUtil.lerp(Theme.TEXT_DIM, Theme.TEXT, hv[0]), false)
            }
            if (over) this.frameTooltip = if (this.actionsIconOnly) "${a.label}: ${a.tooltip}" else a.tooltip
        }
        if (this.testW > 0f) {
            val m = this.module!!
            val over = this.barDrag == null && inside(this.mouseX, this.mouseY, this.testX, this.testY, this.testW, h)
            val usable = m.testUnavailable() == null
            this.testHover = Easing.approach(this.testHover, if (over && usable) 1f else 0f, 16f, dt)
            Ui.registerControl(this.testX, this.testY, this.testW, h, "Test")
            val icon = h * 0.36f
            val iconX = if (dense) this.testX + this.testW / 2f + 0.5f else this.testX + 5f + icon * 0.6f
            if (usable) {
                Ui.roundRect(this.testX, this.testY, this.testW, h, r, ColorUtil.lerp(Theme.ACCENT_SOFT, Theme.ACCENT_SOFT_HOVER, this.testHover))
                Ui.accentOutline(this.testX, this.testY, this.testW, h, r, 1f, if (this.testHover > 0.5f) Theme.ACCENT_HOVER else this.accent)
                MenuIcons.play(iconX, this.testY + h / 2f, icon, this.accent)
            } else {
                Ui.surface(this.testX, this.testY, this.testW, h, r, Theme.SURFACE)
                MenuIcons.play(iconX, this.testY + h / 2f, icon, Theme.TEXT_MUTED)
            }
            if (!dense) {
                Ui.textMiddle(m.testLabel, this.testX + h * 0.55f + 6f, this.testY + h / 2f, bs,
                    if (usable) ColorUtil.lerp(Theme.TEXT_DIM, Theme.TEXT, 0.5f + 0.5f * this.testHover) else Theme.TEXT_MUTED, false)
            }
            if (over) {
                val tip = m.testTooltip
                this.frameTooltip = if (dense) m.testLabel + (tip?.let { ": $it" } ?: "") else tip
            }
        }
        val confirming = System.currentTimeMillis() < this.resetConfirmUntil
        val overReset = this.barDrag == null && inside(this.mouseX, this.mouseY, this.resetX, this.resetY, this.resetW, h)
        this.resetHover = Easing.approach(this.resetHover, if (overReset) 1f else 0f, 16f, dt)
        Ui.registerControl(this.resetX, this.resetY, this.resetW, h, "Reset section")
        if (confirming) {
            Ui.roundRect(this.resetX, this.resetY, this.resetW, h, r, ColorUtil.withAlpha(Theme.DANGER, 0.16f + 0.1f * this.resetHover))
            Ui.outline(this.resetX, this.resetY, this.resetW, h, r, 0.9f, ColorUtil.withAlpha(Theme.DANGER, 0.8f))
        } else {
            Ui.surface(this.resetX, this.resetY, this.resetW, h, r, ColorUtil.lerp(Theme.SURFACE, Theme.SURFACE_HOVER, this.resetHover))
        }
        val label = this.resetLabel()
        val resetColor = if (confirming) Theme.DANGER else ColorUtil.lerp(Theme.TEXT_DIM, Theme.TEXT, this.resetHover)
        MenuIcons.reset(if (dense) this.resetX + this.resetW / 2f else this.resetX + 5f + h * 0.27f, this.resetY + h / 2f, h * 0.2f, resetColor)
        if (!dense) Ui.textMiddle(label, this.resetX + h * 0.55f + 6f, this.resetY + h / 2f, bs, resetColor, false)
        if (overReset) this.frameTooltip = when {
            confirming -> "Click again to reset"
            this.onSubPage() -> "Every setting of this page back to its default (asks for a second click)"
            else -> "Every setting of ${this.module!!.name} back to its default (asks for a second click)"
        }
        if (this.moveW > 0f) {
            val inWorld = this.mc.theWorld != null
            val over = this.barDrag == null && inside(this.mouseX, this.mouseY, this.moveX, this.moveY, this.moveW, h)
            this.moveHover = Easing.approach(this.moveHover, if (over && inWorld) 1f else 0f, 16f, dt)
            Ui.registerControl(this.moveX, this.moveY, this.moveW, h, "Move HUD")
            Ui.pushAlpha(if (inWorld) 1f else 0.45f)
            Ui.surface(this.moveX, this.moveY, this.moveW, h, r, ColorUtil.lerp(Theme.SURFACE, Theme.SURFACE_HOVER, this.moveHover))
            Ui.outline(this.moveX, this.moveY, this.moveW, h, r, 0.9f, ColorUtil.lerp(Theme.ACCENT_LINE, Theme.ACCENT, this.moveHover))
            val c = ColorUtil.lerp(Theme.TEXT_DIM, Theme.TEXT, this.moveHover)
            MenuIcons.move(if (dense) this.moveX + this.moveW / 2f else this.moveX + 5f + h * 0.27f, this.moveY + h / 2f, h * 0.5f, c)
            if (!dense) Ui.textMiddle("Move HUD", this.moveX + h * 0.55f + 6f, this.moveY + h / 2f, bs, c, false)
            Ui.popAlpha()
            if (over) {
                this.frameTooltip = if (inWorld) "Move HUD: place the scoreboard, chat, hotbar and island (drag; scroll to resize)"
                else "Join a world first: Move HUD places the HUD over the game"
            }
        }
    }

    private fun drawHeaderIcons(dt: Float) {
        val s = this.buttonH
        val y = this.hdrIconY
        val overF = this.barDrag == null && inside(this.mouseX, this.mouseY, this.hdrSearchX, y, s, s)
        val overS = this.barDrag == null && inside(this.mouseX, this.mouseY, this.hdrSettingsX, y, s, s)
        val overP = this.barDrag == null && inside(this.mouseX, this.mouseY, this.hdrPresetsX, y, s, s)
        this.hdrSearchHover = Easing.approach(this.hdrSearchHover, if (overF) 1f else 0f, 16f, dt)
        this.hdrSettingsHover = Easing.approach(this.hdrSettingsHover, if (overS) 1f else 0f, 16f, dt)
        this.hdrPresetsHover = Easing.approach(this.hdrPresetsHover, if (overP) 1f else 0f, 16f, dt)
        val settingsLit = this.settingsPage && !this.globalPage
        val presetsLit = this.presetsPage && !this.globalPage
        Ui.registerControl(this.hdrSearchX, y, s, s, "header magnifier")
        Ui.registerControl(this.hdrSettingsX, y, s, s, "header Settings")
        Ui.registerControl(this.hdrPresetsX, y, s, s, "header Presets")
        Ui.surface(this.hdrSearchX, y, s, s, s / 2f, if (this.globalPage) Theme.ACCENT_SOFT else ColorUtil.lerp(Theme.SURFACE, Theme.SURFACE_HOVER, this.hdrSearchHover))
        MenuIcons.search(this.hdrSearchX + s / 2f, y + s / 2f, s * 0.5f, if (this.globalPage) this.accent else ColorUtil.lerp(Theme.TEXT_DIM, Theme.TEXT, this.hdrSearchHover))
        Ui.surface(this.hdrSettingsX, y, s, s, s / 2f, if (settingsLit) Theme.ACCENT_SOFT else ColorUtil.lerp(Theme.SURFACE, Theme.SURFACE_HOVER, this.hdrSettingsHover))
        gear(this.hdrSettingsX + s / 2f, y + s / 2f, s * 0.17f, if (settingsLit) this.accent else ColorUtil.lerp(Theme.TEXT_DIM, Theme.TEXT, this.hdrSettingsHover),
            (ClientClock.seconds() * 0.6 * this.hdrSettingsHover.toDouble()).toFloat())
        Ui.surface(this.hdrPresetsX, y, s, s, s / 2f, if (presetsLit) Theme.ACCENT_SOFT else ColorUtil.lerp(Theme.SURFACE, Theme.SURFACE_HOVER, this.hdrPresetsHover))
        GlStateManager.pushMatrix()
        GlStateManager.translate(this.hdrPresetsX + s / 2f, y + s / 2f, 0f)
        GlStateManager.scale(s / 26f, s / 26f, 1f)
        layers(0f, 0f, if (presetsLit) this.accent else ColorUtil.lerp(Theme.TEXT_DIM, Theme.TEXT, this.hdrPresetsHover), this.hdrPresetsHover)
        GlStateManager.popMatrix()
        if (overF) this.frameTooltip = "Search every section (Ctrl+Shift+F)"
        else if (overS) this.frameTooltip = "Settings: global color, menu key (${menuKeyName()}) and theme"
        else if (overP) this.frameTooltip = "Presets: save and load all your settings"
        this.drawMoveButton(dt, this.hdrMoveX, y, s, s * 0.5f, true)
    }

    private fun headerSwitch(): BooleanSetting = this.page?.styleSwitch ?: this.module!!.enabledSetting

    override fun handleMouseInput() {
        try {
            mouseInput()
        } catch (failure: Throwable) {
            menuFailed(failure)
        }
    }

    private fun mouseInput() {
        val mx = Mouse.getEventX().toFloat() / Ui.px
        val my = (mc.displayHeight - Mouse.getEventY() - 1).toFloat() / Ui.px - Ui.offsetY
        val button = Mouse.getEventButton()
        if (button >= 0 && Mouse.getEventButtonState() || Mouse.getEventDWheel() != 0) {
            cancelRestore()
        }
        if (button < 0 && Mouse.getEventDWheel() != 0 && (GuiScreen.isCtrlKeyDown() || testCtrl)) {
            zoomStep(if (Mouse.getEventDWheel() > 0) 1 else -1)
            return
        }
        if (button >= 0 && Mouse.getEventButtonState() && Popovers.isOpen()) {
            if (focused != null && !Popovers.covers(mx, my)) {
                focused!!.unfocus()
                focused = null
            }
            Popovers.mouseDown(mx, my, button)
            return
        }
        if (button >= 0 && Mouse.getEventButtonState() && !closing && guide?.mouseDown(mx, my, button) == true) {
            return
        }
        if (button >= 0 && !Mouse.getEventButtonState() && Popovers.mouseUp(mx, my)) return
        if (button < 0 && Popovers.mouseDrag(mx, my)) return
        if (Mouse.getEventDWheel() != 0 && Popovers.wheel(mx, my, Mouse.getEventDWheel())) return

        when {
            button >= 0 -> if (Mouse.getEventButtonState()) mousePressed(mx, my, button) else mouseReleased(mx, my)
            movingPanel -> moveDrag(mx, my)
            resizing -> resizeDrag(mx, my)
            searchPressed -> searchBar.mouseDrag(mx, my)
            globalPressed -> globalBar.mouseDrag(mx, my)
            barDrag != null -> barDrag!!.mouseDrag(mx, my)
            active != null -> active!!.mouseDrag(mx, my)
            previewDrag -> preview.drag(mx, my)
            presetsPage && !globalPage -> presetsUi!!.mouseDrag(mx, my)
        }
        val wheel = Mouse.getEventDWheel()
        if (wheel != 0) wheelAt(mx, my, wheel)
    }

    private fun wheelAt(mx: Float, my: Float, wheel: Int) {
        if (sideMode != MenuPrefs.SidebarStyle.HIDDEN && inside(mx, my, panelX, panelY, sideW, panelH)) {
            navBar.wheel(wheel)
        } else if (globalPage) {
            if (inside(mx, my, listX - 10f, listY, settingsAreaW() + 20f, listH)) globalSearch.wheel(wheel)
        } else if (settingsPage && inside(mx, my, listX - 10f, listY, settingsAreaW() + 20f, listH)) {
            if (!globalWidget.mouseWheel(mx, my, wheel)) settingsBar.wheel(wheel)
        } else if (presetsPage) {
            presetsUi!!.wheel(mx, my, wheel)
        } else if (modulePage() && tabsShown && tabRow.contains(mx, my)) {
            lastListWheel = System.nanoTime()
            (if (searching()) sectionSearch!!.bar else listBar).wheel(wheel)
        } else if (modulePage() && inside(mx, my, listX - 10f, listY, listW + 20f, listH)) {
            val now = System.nanoTime()
            if (!searching() && now - lastListWheel > 300000000L) {
                for (i in widgets.indices) {
                    val widget = widgets[i]
                    if (shows(i) && widget.appear > 0.9f && widget.contains(mx, my) && widget.mouseWheel(mx, my, wheel)) return
                }
            }
            lastListWheel = now
            (if (searching()) sectionSearch!!.bar else listBar).wheel(wheel)
        }
    }

    private fun mousePressed(mx: Float, my: Float, button: Int) {
        val changes = Core.instance!!.config!!.changeCount()
        val sounds = ModSounds.requestCount()
        val before = active
        mousePressedInner(mx, my, button)
        if (ModSounds.requestCount() != sounds) return
        val after = active
        val took = after != null && after !== before && !after.isDragging
        if (took || Core.instance!!.config!!.changeCount() != changes) ModSounds.gui(Sfx.CLICK)
    }

    private fun mouseReleased(mx: Float, my: Float) {
        if (movingPanel) {
            moveReleased()
            return
        }
        if (resizing) {
            resizing = false
            if (Math.abs(resizeW - resizeStartW) >= 1f || Math.abs(resizeH - resizeStartH) >= 1f) {
                MenuPrefs.PANEL_W.set(Math.round(resizeW).toDouble())
                MenuPrefs.PANEL_H.set(Math.round(resizeH).toDouble())
                MenuPrefs.FULL_SCREEN.set(false)
            }
        }
        searchBar.mouseUp()
        searchPressed = false
        globalBar.mouseUp()
        globalPressed = false
        if (barDrag != null) {
            barDrag!!.mouseUp()
            barDrag = null
        }
        presetsUi?.mouseUp()
        val was = active
        if (was != null) {
            was.mouseUp(mx, my)
            if (active!!.isFocused) focused = active
            active = null
            if (was === scaleWidget) applyScaleDraft()
        }
        if (previewDrag) {
            previewDrag = false
            if (preview.endDrag()) module!!.restartPreview()
        }
    }

    private fun typingSomewhere(): Boolean =
        searchBar.isFocused() || globalBar.isFocused() || focused?.isFocused == true ||
            presetsPage && presetsUi!!.isFocused()

    @Throws(IOException::class)
    override fun handleKeyboardInput() {
        try {
            keyboardInput()
        } catch (failure: RuntimeException) {
            menuFailed(failure)
        } catch (failure: LinkageError) {
            menuFailed(failure)
        }
    }

    @Throws(IOException::class)
    private fun keyboardInput() {
        if (!Keyboard.getEventKeyState() && typingKeys.remove(Keyboard.getEventKey())) {
            ModSounds.keyUp(Keyboard.getEventKey())
        }
        super.handleKeyboardInput()
    }

    protected override fun keyTyped(typedChar: Char, keyCode: Int) {
        ModSounds.keyEvent(keyCode)
        val typing = typingSomewhere() || typedChar > ' ' && typedChar != '\u007f' &&
            !searchBar.isFocused() && !globalBar.isFocused()
        val requested = ModSounds.requestCount()
        try {
            keyTypedInner(typedChar, keyCode)
        } finally {
            if (typing && isEnter(keyCode) && ModSounds.requestCount() == requested) ModSounds.key()
            if (typing && ModSounds.requestCount() != requested) typingKeys.add(keyCode)
            ModSounds.keyEvent(0)
        }
    }

    private fun drawJumpBar(dt: Float) {
        jumpChips.clear()
        jumpHeaders.clear()
        if (!jumpWanted) {
            collapseX = -10000.0f
            return
        }
        val y = jumpY
        val h = jumpH
        val x = listX
        val right = panelX + panelW - 18.0f
        val plain = tabsShown
        val ts = if (plain) {
            if (Density.dense()) 6.6f else if (Density.compact()) 7.0f else 7.6f
        } else {
            if (Density.dense()) 6.8f else if (Density.compact()) 7.4f else 8.2f
        }
        var pad = if (Density.dense()) 6.0f else if (Density.compact()) 7.0f else 9.0f
        val gap = 4.0f
        val free = barDrag == null && active == null
        val heads = shownGroups()
        val anyOpen = heads.any { !it.isCollapsed }
        val ca = if (anyOpen) "Collapse all" else "Expand all"
        collapseW = Ui.width(ca, ts) + pad * 2.0f + 8.0f
        collapseX = right - collapseW
        val overC = free && inside(mouseX, mouseY, collapseX, y, collapseW, h)
        collapseHover = Easing.approach(collapseHover, if (overC) 1.0f else 0.0f, 16.0f, dt)
        Ui.registerControl(collapseX, y, collapseW, h, ca)
        if (!plain || collapseHover > 0.01f) {
            Ui.surface(collapseX, y, collapseW, h, h / 2.0f, ColorUtil.lerp(if (plain) ColorUtil.withAlpha(Theme.SURFACE, 0.0f) else Theme.SURFACE, Theme.SURFACE_HOVER, collapseHover))
        }
        val cc = ColorUtil.lerp(Theme.TEXT_DIM, Theme.TEXT, collapseHover)
        MenuIcons.chevron(collapseX + pad + 1.5f, y + h / 2.0f, 2.2f, if (anyOpen) 1.0f else 0.0f, ColorUtil.lerp(Theme.TEXT_MUTED, accent, 0.4f + 0.6f * collapseHover))
        Ui.textMiddle(ca, collapseX + pad + 8.0f, y + h / 2.0f, ts, cc, false)
        if (overC) frameTooltip = if (anyOpen) "Fold every group of this page" else "Unfold every group of this page"
        if (heads.isEmpty()) return
        val labels = ArrayList<String>(heads.size)
        val labelWidths = FloatArray(heads.size)
        for (k in heads.indices) {
            val label = chipLabel(heads[k])
            labels.add(label)
            labelWidths[k] = Ui.width(label, ts)
        }
        val packing = JumpChipLayout.measure(labelWidths, pad, x, collapseX, h)
        pad = packing.padding
        val maxChip = packing.widthCap
        val fit = packing.visibleCount
        jumpMoreX = packing.overflowX
        jumpOverflow.clear()
        if (packing.hasOverflow) {
            jumpMoreW = packing.overflowWidth
            for (k in fit until labels.size) jumpOverflow.add(heads[k])
        }
        val lit = currentGroups(heads)
        var cx = x
        for (k in 0 until fit) {
            val hw = heads[k]
            var label = labels[k]
            var cw = labelWidths[k] + pad * 2.0f
            if (cw > maxChip) {
                label = Ui.ellipsize(label, ts, maxChip - pad * 2.0f, false)
                cw = maxChip
            }
            Ui.registerControl(cx, y, cw, h, "jump " + labels[k])
            val over = free && inside(mouseX, mouseY, cx, y, cw, h)
            val hv = Easing.approach(chipHover[hw] ?: 0.0f, if (over) 1.0f else 0.0f, 16.0f, dt)
            chipHover[hw] = hv
            val on = lit.contains(hw)
            if (plain) {
                if (on) {
                    Ui.rect(cx + pad * 0.6f, y + h - 1.4f, cw - pad * 1.2f, 1.2f, accent)
                } else if (hv > 0.01f) {
                    Ui.rect(cx + pad * 0.6f, y + h - 1.2f, cw - pad * 1.2f, 0.8f, ColorUtil.withAlpha(Theme.TEXT_DIM, hv))
                }
            } else if (on) {
                Ui.roundRect(cx, y, cw, h, h / 2.0f, ColorUtil.lerp(Theme.ACCENT_SOFT, Theme.ACCENT_SOFT_HOVER, hv))
                Ui.accentOutline(cx, y, cw, h, h / 2.0f, 1.0f, accent)
            } else {
                Ui.surface(cx, y, cw, h, h / 2.0f, ColorUtil.lerp(Theme.SURFACE, Theme.SURFACE_HOVER, hv))
            }
            val tc = if (on) Theme.TEXT else if (hw.isCollapsed) ColorUtil.lerp(Theme.TEXT_MUTED, Theme.TEXT, hv) else ColorUtil.lerp(Theme.TEXT_DIM, Theme.TEXT, hv)
            Ui.textMiddle(label, cx + (cw - Ui.width(label, ts)) / 2.0f, y + h / 2.0f, ts, tc, false)
            jumpChips.add(floatArrayOf(cx, y, cw, h))
            jumpHeaders.add(hw)
            if (over) {
                val g = headerGroups[hw]
                frameTooltip = "Go to " + (g?.title ?: "Pinned") +
                    (if (hw.isCollapsed) " (it unfolds)" else "") +
                    (if (label == labels[k]) "" else "  (" + labels[k] + ")")
            }
            cx += cw + gap
        }
        if (jumpMoreX > -5000.0f) {
            val over = free && inside(mouseX, mouseY, jumpMoreX, y, jumpMoreW, h)
            jumpMoreHover = Easing.approach(jumpMoreHover, if (over) 1.0f else 0.0f, 16.0f, dt)
            val anyLit = jumpOverflow.any { lit.contains(it) }
            Ui.registerControl(jumpMoreX, y, jumpMoreW, h, "jump \u22ef")
            if (plain) {
                if (anyLit) Ui.rect(jumpMoreX + 3.0f, y + h - 1.4f, jumpMoreW - 6.0f, 1.2f, accent)
            } else if (anyLit) {
                Ui.roundRect(jumpMoreX, y, jumpMoreW, h, h / 2.0f, ColorUtil.lerp(Theme.ACCENT_SOFT, Theme.ACCENT_SOFT_HOVER, jumpMoreHover))
                Ui.accentOutline(jumpMoreX, y, jumpMoreW, h, h / 2.0f, 1.0f, accent)
            } else {
                Ui.surface(jumpMoreX, y, jumpMoreW, h, h / 2.0f, ColorUtil.lerp(Theme.SURFACE, Theme.SURFACE_HOVER, jumpMoreHover))
            }
            val moreColor = ColorUtil.lerp(Theme.TEXT_DIM, Theme.TEXT, jumpMoreHover)
            for (i in -1..1) Ui.circle(jumpMoreX + jumpMoreW / 2.0f + i.toFloat() * 3.4f, y + h / 2.0f, 1.1f, moreColor)
            if (over) frameTooltip = jumpOverflow.size.toString() + " more " + if (jumpOverflow.size == 1) "group" else "groups"
        }
    }

    private fun jumpTo(hw: HeaderWidget) {
        val unfold = hw.isCollapsed
        if (unfold) hw.isCollapsed = false
        jumpPick = hw
        jumpTarget = hw
        jumpFrames = 0
        ModSounds.gui(if (unfold) Sfx.DROPDOWN else Sfx.CLICK)
    }

    private fun jumpBarPressed(mx: Float, my: Float): Boolean {
        if (!jumpWanted || my < jumpY || my >= jumpY + jumpH) return false
        if (inside(mx, my, collapseX, jumpY, collapseW, jumpH)) {
            val heads = shownGroups()
            val anyOpen = heads.any { !it.isCollapsed }
            for (hw in heads) hw.isCollapsed = anyOpen
            ModSounds.gui(if (anyOpen) Sfx.CLICK else Sfx.DROPDOWN)
            if (anyOpen) listBar.target = 0.0f
            return true
        }
        for (k in jumpChips.indices) {
            val c = jumpChips[k]
            if (!inside(mx, my, c[0], c[1], c[2], c[3])) continue
            jumpTo(jumpHeaders[k])
            return true
        }
        if (jumpMoreX > -5000.0f && inside(mx, my, jumpMoreX, jumpY, jumpMoreW, jumpH)) {
            val menu = ContextMenu(null)
            for (hw in ArrayList(jumpOverflow)) {
                val g = headerGroups[hw]
                menu.add(g?.title ?: "Pinned", if (hw.isCollapsed) "folded" else null, true, Runnable { jumpTo(hw) })
            }
            ModSounds.gui(Sfx.DROPDOWN)
            Popovers.open(menu, jumpMoreX, jumpY, jumpMoreW, jumpH)
        }
        return true
    }

    private fun keyTypedInner(typedChar: Char, keyCode: Int) {
        if (moveMode && keyCode == 1) {
            moveMode = false
            movingPanel = false
            return
        }
        if (listeningForKey) {
            listeningForKey = false
            if (keyCode != 1 && keyCode != 0) {
                setMenuKey(keyCode)
                ModSounds.gui(Sfx.SUCCESS)
            }
            return
        }
        if (GuiScreen.isCtrlKeyDown() || testCtrl) {
            when (keyCode) {
                11, 82 -> { zoomReset(); return }
                13, 78 -> { zoomStep(1); return }
                12, 74 -> { zoomStep(-1); return }
            }
        }
        if (Popovers.isOpen()) {
            if (keyCode == 1) {
                Popovers.close()
                return
            }
            if (Popovers.current()!!.wantsKeys()) {
                Popovers.current()!!.keyTyped(typedChar, keyCode)
                return
            }
            Popovers.close()
        }
        val currentGuide = guide
        if (currentGuide != null && !typingSomewhere() && currentGuide.key(keyCode)) return

        val ctrl = GuiScreen.isCtrlKeyDown() || testCtrl
        val ctrlF = ctrl && keyCode == 33
        if (ctrlF && (GuiScreen.isShiftKeyDown() || testShift)) {
            if (!globalPage) ModSounds.gui(Sfx.SECTION)
            openGlobal()
            globalBar.focusAll()
            return
        }
        if (globalBar.isFocused()) {
            if (keyCode == 1) {
                if (globalBar.text().isNotEmpty()) {
                    globalBar.setText("")
                    if (sideMode == MenuPrefs.SidebarStyle.FULL) closeGlobal()
                } else {
                    closeGlobal()
                }
                return
            }
            if (ctrlF) {
                globalBar.focusAll()
                return
            }
            if (!globalPage || !globalSearch.key(keyCode)) {
                globalBar.key(typedChar, keyCode)
                if (typedChar >= ' ' && typedChar != '\u007f' || keyCode == 14) ModSounds.key()
                updateSearch()
                if (globalBar.text().trim { it <= ' ' }.isEmpty() && sideMode == MenuPrefs.SidebarStyle.FULL && globalPage) {
                    closeGlobal()
                    globalBar.focus()
                }
            }
            return
        }
        if (searchBar.isFocused()) {
            if (keyCode == 1) {
                searchBar.setText("")
                searchBar.unfocus()
                return
            }
            if (ctrlF) {
                searchBar.focusAll()
                return
            }
            if (!searchKeys(keyCode)) {
                searchBar.key(typedChar, keyCode)
                if (typedChar >= ' ' && typedChar != '\u007f' || keyCode == 14) ModSounds.key()
            }
            return
        }
        if (focused?.isFocused == true) {
            focused!!.keyTyped(typedChar, keyCode)
            if (!focused!!.isFocused) focused = null
            return
        }
        if (presetsPage && presetsUi!!.isFocused()) {
            presetsUi!!.keyTyped(typedChar, keyCode)
            return
        }
        if (ctrl && keyCode == 15 && modulePage() && tabsShown) {
            Popovers.close()
            cycleTab(if (GuiScreen.isShiftKeyDown() || testShift) -1 else 1)
            return
        }
        if (ctrlF) {
            dropFocus()
            if (globalPage) globalBar.focusAll() else searchBar.focusAll()
            return
        }
        if (keyCode == 1) {
            if (globalPage) {
                closeGlobal()
            } else if (searchBar.text().isNotEmpty()) {
                searchBar.setText("")
            } else if (!back()) {
                close()
            }
            return
        }
        if (Keybinds.openMenu?.keyCode == keyCode) {
            close()
            return
        }
        if (searchKeys(keyCode)) return
        if (typedChar > ' ' && typedChar != '\u007f' && !ctrl) {
            dropFocus()
            val bar = if (globalPage) globalBar else searchBar
            bar.focus()
            bar.type(typedChar.toString())
            ModSounds.key()
        }
    }

    private fun searchKeys(keyCode: Int): Boolean {
        if (keyCode != 200 && keyCode != 208 && keyCode != 28 && keyCode != 156) return false
        if (globalPage) return globalSearch.key(keyCode)
        val search = if (searching()) sectionSearch else if (settingsPage) settingsSearch else null
        return search != null && search.isActive() && search.key(keyCode)
    }

    private fun autoPx(): Float {
        val height = mc.displayHeight
        return ScreenScaleMath.autoPx(mc.displayWidth, height)
    }

    private fun targetPx(): Float {
        val want = if (MenuPrefs.GUI_SCALE_AUTO.get()) autoPx() else ScreenScaleMath.manualPx(MenuPrefs.GUI_SCALE.getFloat())
        return ScreenScaleMath.clampPx(mc.displayWidth, mc.displayHeight, want)
    }

    private fun scalePercent(): Int = ScreenScaleMath.scalePercent(targetPx())

    private fun updateScale(dt: Float) {
        val target = targetPx()
        shownPx = if (shownPx < 0f) target else Easing.approach(shownPx, target, 14f, dt)
        if (Math.abs(shownPx - target) < 0.002f) shownPx = target
        Ui.setScale(shownPx, target)
        vw = mc.displayWidth.toFloat() / Ui.px
        vh = mc.displayHeight.toFloat() / Ui.px
        Popovers.view(vw, vh)
    }

    private fun zoomStep(dir: Int) {
        val now = scalePercent()
        val next = ScreenPanelGeometry.nextZoomStep(now, dir, MenuPrefs.SCALE_STEPS)
        if (next != now || MenuPrefs.GUI_SCALE_AUTO.get()) {
            MenuPrefs.GUI_SCALE.set(next.toDouble())
            MenuPrefs.GUI_SCALE_AUTO.set(false)
            ModSounds.gui(Sfx.CLICK)
        }
        zoomToastUntil = ClientClock.millis() + 1300L
    }

    private fun applyScaleDraft() {
        if (scaleDraft.getInt() != scalePercent()) {
            MenuPrefs.GUI_SCALE.set(scaleDraft.getInt().toDouble())
            MenuPrefs.GUI_SCALE_AUTO.set(false)
            zoomToastUntil = ClientClock.millis() + 1300L
        }
    }

    private fun syncScaleDraft() {
        if (active === scaleWidget && scaleWidget.isDragging) return
        syncingDraft = true
        try {
            scaleDraft.set(scalePercent().toDouble())
        } finally {
            syncingDraft = false
        }
    }

    private fun zoomReset() {
        if (!MenuPrefs.GUI_SCALE_AUTO.get()) {
            MenuPrefs.GUI_SCALE_AUTO.set(true)
            ModSounds.gui(Sfx.CLICK)
        }
        zoomToastUntil = ClientClock.millis() + 1300L
    }

    private fun drawZoomToast() {
        val left = zoomToastUntil - ClientClock.millis()
        if (left <= 0L) return
        val a = Math.min(1f, left.toFloat() / 250f) * Math.min(1f, (1300L - left).toFloat() / 120f)
        val text = "GUI scale " + if (MenuPrefs.GUI_SCALE_AUTO.get()) "Auto (${scalePercent()} %)" else "${scalePercent()} %"
        val ts = 9f
        val w = Ui.width(text, ts) + 24f
        val h = 20f
        val x = (vw - w) / 2f
        val y = 10f - Ui.offsetY
        Ui.pushAlpha(a)
        Ui.shadow(x, y + 2f, w, h, h / 2f, 8f, if (Theme.LIGHT) 0x40000000 else -2013265920)
        Ui.roundRect(x, y, w, h, h / 2f, Theme.TOOLTIP)
        Ui.outline(x, y, w, h, h / 2f, 0.8f, Theme.ACCENT_LINE)
        Ui.textMiddle(text, x + 12f, y + h / 2f, ts, Theme.TEXT, false)
        Ui.popAlpha()
    }

    private fun layout(dt: Float) {
        docked = modulePage() && module!!.previewsInWorld()
        val full = MenuPrefs.FULL_SCREEN.get() && !resizing
        var wantW = 0f
        var wantH = 0f
        if (resizing) {
            wantW = resizeW
            wantH = resizeH
        } else if (!full) {
            wantW = if (MenuPrefs.PANEL_W.getInt() > 0) MenuPrefs.PANEL_W.getFloat() else 720f
            wantH = if (MenuPrefs.PANEL_H.getInt() > 0) MenuPrefs.PANEL_H.getFloat() else 450f
        }
        movable = !full && !docked
        var offX = 0f
        var offY = 0f
        if (movable) {
            offX = if (movingPanel) moveOffX else MenuPrefs.PANEL_X.getFloat()
            offY = if (movingPanel) moveOffY else MenuPrefs.PANEL_Y.getFloat()
        } else {
            moveMode = false
            movingPanel = false
        }
        panelGeometry.update(vw, vh, wantW, wantH, full, docked, offX, offY)
        val targetW = panelGeometry.width
        val targetH = panelGeometry.height
        val targetX = panelGeometry.targetX
        val shiftY = panelGeometry.shiftY
        val rate = if (resizing) 60f else 16f
        panelW = if (panelWShown < 0f) targetW else Easing.approach(panelWShown, targetW, rate, dt)
        panelX = if (panelXShown < 0f || movingPanel) targetX else Easing.approach(panelXShown, targetX, rate, dt)
        panelH = if (panelHShown < 0f) targetH else Easing.approach(panelHShown, targetH, rate, dt)
        panelWShown = panelW
        panelXShown = panelX
        panelHShown = panelH
        panelY = (vh - panelH) / 2f + shiftY
        layoutSidebar(dt)

        val mainX = panelX + sideW
        val contentX = mainX + 18f
        val contentR = panelX + panelW - 18f
        val dense = Density.dense()
        val compact = Density.compact()
        headerH = if (dense) 44f else if (compact) 50f else 64f
        buttonH = if (dense) 16f else if (compact) 18f else 22f
        switchW = if (dense) 26f else if (compact) 30f else 38f
        switchH = if (dense) 14f else if (compact) 16f else 20f
        searchH = if (dense) 15f else if (compact) 17f else 22f
        val row1 = headerRow1()
        val row2 = headerRow2()
        searchW = Math.max(130f, Math.min(240f, (contentR - contentX) * 0.36f))
        searchX = contentR - searchW
        searchY = row2 - searchH / 2f
        val by = row1 - buttonH / 2f
        var bx = contentR
        hdrIconY = by
        val hidden = sideMode == MenuPrefs.SidebarStyle.HIDDEN
        if (hidden) {
            hdrPresetsX = bx - buttonH
            hdrSettingsX = hdrPresetsX - 4f - buttonH
            hdrSearchX = hdrSettingsX - 4f - buttonH
            hdrMoveX = hdrSearchX - 4f - buttonH
            bx = hdrMoveX - 10f
            hdrSectionsX = contentX
        } else {
            hdrPresetsX = -10000f
            hdrSettingsX = -10000f
            hdrSearchX = -10000f
            hdrMoveX = -10000f
            hdrSectionsX = -10000f
        }
        val section = modulePage()
        val currentPage = page
        backShown = section && currentPage != null && !currentPage.isSection() && !currentPage.isTab()
        val rightEnd = bx
        actionList.clear()
        if (section) actionList.addAll(module!!.headerActions())
        val title = if (!section) "" else if (backShown) currentPage!!.title else module!!.name
        val leftNeeds = contentX + (if (hidden) buttonH + 8f else 0f) +
            (if (backShown) buttonH + 8f else 0f) +
            Math.min(Ui.widthBold(title, titleSize()), 70f) + 10f +
            (if (section) switchW + 10f else 0f)
        val labelSize = buttonText()
        val moveLabel = if (section && module!!.hasMoveHud()) {
            if (dense) 0f else Ui.width("Move HUD", labelSize)
        } else -1f
        val resetLabel = if (section) {
            if (dense) 0f else Ui.width(resetLabel(), labelSize)
        } else -1f
        val testLabel = if (section && module!!.hasTestAction()) {
            if (dense) 0f else Ui.width(module!!.testLabel, labelSize)
        } else -1f
        val labels = FloatArray(actionList.size)
        if (!dense) {
            for (i in labels.indices) labels[i] = Ui.width(actionList[i].label, labelSize)
        }
        val header = headerLayout
        header.place(rightEnd, leftNeeds, by, buttonH, dense, moveLabel, resetLabel, testLabel, labels, actionBoxes)
        headerIcons = header.headerIcons
        actionsIconOnly = header.actionsIconOnly
        moveW = header.moveW
        moveX = header.moveX
        moveY = by
        resetW = header.resetW
        resetX = header.resetX
        resetY = by
        testW = header.testW
        testX = header.testX
        testY = by
        backS = buttonH
        backX = if (hidden) hdrSectionsX + buttonH + 6f else contentX
        backY = row1 - backS / 2f
        if (globalPage && sideMode != MenuPrefs.SidebarStyle.FULL) {
            globalX = searchX
            globalY = searchY
            globalW = searchW
            globalH = searchH
        }
        if (!section) {
            switchX = -10000f
            switchY = -10000f
        }
        val currentLayout = this.layout
        tabsShown = section && currentLayout != null && currentLayout.tabbed()
        var below = panelY + headerH
        bannerReason = null
        if (bannerReason != null) {
            bannerX = contentX
            bannerW = contentR - contentX
            bannerH = if (dense) 20f else if (compact) 22f else 26f
            bannerY = below + (if (compact) 5f else 7f)
            below = bannerY + bannerH
        } else {
            bannerY = -10000f
        }
        if (tabsShown) {
            val tabs = currentLayout!!.tabPages()
            val ty = below + (if (compact) 6f else 8f)
            tabRow.layout(tabs, page?.tabPage(), tabCounts(tabs), contentX, ty, contentR - contentX, TabRow.height())
            below = ty + tabRow.h
        }
        jumpWanted = section && !searching() && jumpGroups() >= 3
        jumpH = if (!jumpWanted) 0f else if (tabsShown) {
            if (dense) 12f else if (compact) 13f else 15f
        } else {
            if (dense) 14f else if (compact) 16f else 20f
        }
        jumpY = below + (if (compact) 6f else if (tabsShown) 7f else 9f)
        listY = if (jumpWanted) jumpY + jumpH + (if (compact) 6f else 8f) else below + (if (compact) 8f else 12f)
        var bottom = panelY + panelH - (if (compact) 12f else 16f)
        val openGuide = guide
        if (openGuide != null) {
            bottom = Math.max(listY + 60f, Math.min(bottom, panelY + panelH - openGuide.reserved()))
        }
        previewW = Math.min(206f, Math.max(120f, (contentR - contentX) * 0.4f))
        previewX = contentR - previewW
        previewY = listY
        previewH = bottom - listY
        listX = contentX
        listW = if (section && module!!.hasPreview()) previewX - 18f - listX else settingsAreaW()
        listH = bottom - listY
        keyW = 180f
        cardW = (settingsAreaW() - 10f) / 2f
        cardH = 112f
    }

    private fun headerRow1(): Float = panelY + headerH * 0.4f

    private fun headerRow2(): Float = panelY + headerH * 0.76f

    private fun jumpGroups(): Int {
        if (jumpPage !== page) {
            jumpPage = page
            jumpGroups = 0
            for (i in widgets.indices) {
                if (widgets[i] !is HeaderWidget || widgetPages[i] !== page) continue
                ++jumpGroups
            }
        }
        return jumpGroups
    }

    private fun layoutSidebar(dt: Float) {
        val dense = Density.dense()
        val compact = Density.compact()
        val sidebar = sidebarLayout
        sideMode = sidebar.chrome(MenuPrefs.SIDEBAR.get(), panelX, panelY, panelW, panelH, dense, compact, dt)
        sideW = sidebar.width
        navEntries.clear()
        globalX = -10000f
        magX = -10000f
        moveBtnX = -10000f
        brandX = -10000f
        brandDiscordX = -10000f
        brandGithubX = -10000f
        settingsX = sidebar.settingsX
        presetsX = sidebar.presetsX
        navH = sidebar.navHeight
        if (sideMode == MenuPrefs.SidebarStyle.HIDDEN) {
            navContent = 0f
            return
        }
        val icons = sideMode == MenuPrefs.SidebarStyle.ICONS
        navTop = sidebar.navTop
        settingsW = sidebar.settingsWidth
        settingsY = sidebar.settingsY
        setH = sidebar.settingsHeight
        presetsY = sidebar.presetsY
        if (icons) {
            magX = sidebar.searchX
            magY = sidebar.searchY
            magS = sidebar.searchWidth
        } else {
            globalX = sidebar.searchX
            globalY = sidebar.searchY
            globalW = sidebar.searchWidth
            globalH = sidebar.searchHeight
        }
        val all = modules.modules
        val groups = ArrayList<ScreenSidebarLayout.Group<Module>>(SectionCategories.NAMES.size)
        for (category in SectionCategories.NAMES) {
            var list = SectionCategories.`in`(category, all)
            if (list.isEmpty()) continue
            if (!icons && categoryFolded(category)) {
                val visible = ArrayList<Module>()
                for (m in list) {
                    if (m === module && modulePage()) visible.add(m)
                }
                list = visible
            }
            groups.add(ScreenSidebarLayout.Group(category, list))
        }
        navContent = sidebar.rows(groups, dense, compact) { m, category, y, h ->
            navEntries.add(NavEntry(m, category, y, h))
        }
    }

    private fun settingsAreaW(): Float = panelX + panelW - 18f - listX - 12f

    private fun resetLabel(): String {
        if (System.currentTimeMillis() < resetConfirmUntil) return "Click again to reset"
        return if (onSubPage()) "Reset page" else "Reset section"
    }

    private fun onSubPage(): Boolean {
        val p = page ?: return false
        return !p.isSection() && !p.isTab()
    }

    private fun drawList(dt: Float) {
        val mouseInList = inside(mouseX, mouseY, listX - 8.0f, listY, listW + 16.0f, listH) && barDrag == null
        rowMouseIn = mouseInList
        rowMx = if (mouseInList || active != null) mouseX else -10000.0f
        rowMy = if (mouseInList || active != null) mouseY else -10000.0f
        rowTip = null
        val compact = Density.compact()
        var anchor = -1
        var anchorOffset = 0.0f
        val themeSwitched = shownDensity !== Density.get()
        val reflow = anchorWidth > 0.0f && Math.abs(listW - anchorWidth) > 0.25f
        if (themeSwitched || reflow) {
            if (shownDensity != null) {
                for (i in widgets.indices) {
                    val w = widgets[i]
                    if (!(w.appear > 0.5f) || !shows(i) || !(w.y + w.height() > listY)) continue
                    anchor = i
                    anchorOffset = w.y - listY
                    break
                }
                if (themeSwitched) pageFade = Math.min(pageFade, 0.3f)
            }
            shownDensity = Density.get()
        }
        anchorWidth = listW
        pageFade = Easing.approach(pageFade, 1.0f, if (sideways) 18.0f else 9.0f, dt)
        val fade = Easing.outCubic(pageFade)
        val slideX = if (sideways) (1.0f - fade) * tabSlideX else 0.0f
        val slideY = if (sideways) 0.0f else (1.0f - fade) * 8.0f
        val n = widgets.size
        for (i in 0 until n) {
            val widget = widgets[i]
            val visible = if (shows(i)) 1.0f else 0.0f
            widget.appear = if (widget.appear < 0.0f) visible else Easing.approach(widget.appear, visible, 14.0f, dt)
            if (i < arrowTurn.size) arrowTurn[i] = Easing.approach(arrowTurn[i], if (rowOpen[i]) 1.0f else 0.0f, 16.0f, dt)
        }
        columns = if (compact && listW >= 540.0f) 2 else 1
        columnW = if (columns == 1) listW else (listW - 18.0f) / 2.0f
        columnX[0] = listX + slideX
        columnX[1] = listX + columnW + 18.0f + slideX
        val split = if (columns == 2) columnSplit() else n
        if (split >= n) {
            columns = 1
            columnW = listW
        }
        val top = listY - listBar.scroll + slideY
        lastListTop = top
        Ui.pushScissor(listX - 10.0f, listY, listW + 20.0f, listH)
        Ui.pushAlpha(fade)
        rowClipX = listX - 10.0f
        rowClipW = listW + 20.0f
        rowClipTop = listY
        val afterTop = layoutRows(0, topRows, listX + slideX, top, listW, dt)
        var end = afterTop
        for (c in 0 until columns) {
            rowClipX = columnX[c] - slideX - 10.0f
            rowClipW = columnW + 20.0f
            rowClipTop = stickyClip[c]
            Ui.pushScissor(rowClipX, rowClipTop, rowClipW, listY + listH - rowClipTop)
            end = Math.max(end, layoutRows(if (c == 0) topRows else split, if (c == 0) split else n, columnX[c], afterTop, columnW, dt))
            Ui.popScissor()
        }
        rowClipTop = listY
        for (c in 0 until columns) drawSticky(c, dt)
        drawPulse()
        Ui.popAlpha()
        Ui.popScissor()
        val y = end - slideY
        listBar.update(y + listBar.scroll - listY + 10.0f, listH, dt)
        if (anchor >= 0) {
            val delta = widgets[anchor].y - listY - anchorOffset
            listBar.jumpTo(Math.max(0.0f, Math.min(listBar.max(), listBar.scroll + delta)))
        }
        glideToReveal()
        jumpTarget?.let { target ->
            listBar.target = Math.max(0.0f, Math.min(listBar.max(), target.y - lastListTop))
            if (++jumpFrames > 40) jumpTarget = null
        }
        if (listRestore >= 0.0f) {
            listBar.jumpTo(listRestore)
            if (listBar.max() + 0.5f >= listRestore || ++restoreFrames > 20) listRestore = -1.0f
        }
        listBar.draw(listX + listW + 8.0f, listY, listH, if (active == null) mouseX else -10000.0f, mouseY, dt, accent)
        if (frameTooltip == null) frameTooltip = rowTip
    }

    private fun layoutRows(from: Int, to: Int, x0: Float, y: Float, width: Float, dt: Float): Float =
        settingsRows.draw(from, to, x0, y, width, dt)

    private fun columnSplit(): Int {
        val n = widgets.size
        val sig = StringBuilder()
        sig.append(page?.key ?: "").append('|').append(Density.get()).append('|').append(Math.round(columnW))
        val heads = ArrayList<Int>()
        for (i in topRows until n) {
            if (widgets[i] !is HeaderWidget || !shows(i)) continue
            heads.add(i)
            sig.append(',').append(i)
        }
        val key = sig.toString()
        if (key == splitFor) return splitAt
        splitFor = key
        if (heads.size < 2) {
            splitAt = n
            return n
        }
        val heights = FloatArray(heads.size) { k ->
            settingsRows.measure(heads[k], if (k + 1 < heads.size) heads[k + 1] else n, columnW)
        }
        splitAt = heads[ScreenRowLayout.balancedIndex(heights)]
        return splitAt
    }

    private fun findSticky(split: Int, shift: Float) {
        val n = widgets.size
        for (c in 0 until 2) {
            sticky[c] = null
            stickyY[c] = listY
            stickyClip[c] = listY
        }
        for (c in 0 until columns) {
            val from = if (c == 0) topRows else split
            val to = if (c == 0) split else n
            var cur: HeaderWidget? = null
            var curIndex = -1
            var nextY = Float.MAX_VALUE
            for (i in from until to) {
                val w = widgets[i]
                if (w !is HeaderWidget || w.appear < 0.5f || !shows(i)) continue
                val wy = w.y + shift
                if (wy < listY - 0.5f) {
                    cur = w
                    curIndex = i
                    continue
                }
                if (cur == null) break
                nextY = wy
                break
            }
            if (cur == null || cur.isCollapsed) continue
            val hh = cur.height()
            var bottom = cur.y + shift + hh
            var i = curIndex + 1
            while (i < to && widgetHeaders[i] === cur) {
                val w = widgets[i]
                if (w.appear > 0.01f && shows(i)) bottom = Math.max(bottom, w.y + shift + w.height() * w.appear)
                ++i
            }
            if (bottom <= listY + hh) continue
            val sy = Math.min(listY, Math.min(nextY, bottom) - hh)
            if (sy + hh <= listY + 0.5f) continue
            sticky[c] = cur
            stickyY[c] = sy
            stickyClip[c] = sy + hh
        }
    }

    private fun drawSticky(c: Int, dt: Float) {
        val h = sticky[c] ?: return
        if (c >= columns) return
        val ox = h.x
        val oy = h.y
        val ow = h.w
        h.x = columnX[c]
        h.w = columnW
        h.y = stickyY[c]
        val free = rowMouseIn && active == null
        Ui.pushScissor(columnX[c] - 10.0f, listY, columnW + 20.0f, stickyClip[c] - listY)
        h.render(if (free) mouseX else -10000.0f, if (free) mouseY else -10000.0f, dt, accent)
        Ui.popScissor()
        if (free && h.contains(mouseX, mouseY) && mouseY >= listY) {
            listHover = h
            if (rowTip == null) rowTip = "Click to fold this group (its title stays here while you scroll through it)"
        }
        h.x = ox
        h.y = oy
        h.w = ow
    }

    private fun columnAt(mx: Float): Int = if (columns == 2 && mx >= columnX[1] - 9.0f) 1 else 0

    private fun chipLabel(h: HeaderWidget): String {
        val g = headerGroups[h] ?: return "Pinned"
        return when (g.slot) {
            Slot.MAIN -> {
                if (g.entries.any { val s = it.setting; s is HasWidget || (s is ModeSetting<*> && s.style == ModeSetting.Style.CARDS) }) "Style" else "Main"
            }
            Slot.SIZE -> "Size"
            Slot.WHEN -> "When"
            Slot.OPTIONS -> "Options"
            else -> g.title
        }
    }

    private fun shownGroups(): List<HeaderWidget> {
        val out = ArrayList<HeaderWidget>()
        for (i in widgets.indices) {
            val h = widgets[i] as? HeaderWidget ?: continue
            if (shows(i)) out.add(h)
        }
        return out
    }

    private fun currentGroups(heads: List<HeaderWidget>): Set<HeaderWidget> {
        val out = HashSet<HeaderWidget>()
        val pick = jumpPick
        if (pick != null && heads.contains(pick)) {
            out.add(pick)
            return out
        }
        for (c in 0 until columns) {
            var cur: HeaderWidget? = null
            for (h in heads) {
                if (h.appear < 0.5f || columnAt(h.x + 1.0f) != c) continue
                if (cur == null || h.y <= listY + 2.0f) cur = h
            }
            if (cur != null) out.add(cur)
        }
        return out
    }

    private fun mousePressedInner(mx: Float, my: Float, button: Int) {
        if (closing || open < 0.6f) return
        if (listeningForKey) {
            listeningForKey = false
            return
        }
        if (button == 3 && goBack()) return
        if (focused != null && !focused!!.contains(mx, my)) {
            focused!!.unfocus()
            focused = null
        }
        if (movePressed(mx, my, button)) return
        if (button == 0 && onGrip(mx, my)) {
            val now = System.currentTimeMillis()
            if (now - lastGripClick < 350L) {
                lastGripClick = 0L
                resetPanelSize()
                return
            }
            lastGripClick = now
            resizing = true
            resizeStartX = mx
            resizeStartY = my
            resizeStartW = panelW
            resizeStartH = panelH
            resizeW = panelW
            resizeH = panelH
            return
        }
        if (button == 0 && (inside(mx, my, settingsX, settingsY, settingsW, setH) ||
            inside(mx, my, hdrSettingsX, hdrIconY, buttonH, buttonH))) {
            if (!settingsPage || globalPage) ModSounds.gui(Sfx.SECTION)
            openSettings(false)
            return
        }
        if (button == 0 && (inside(mx, my, presetsX, presetsY, setH, setH) ||
            inside(mx, my, hdrPresetsX, hdrIconY, buttonH, buttonH))) {
            if (!presetsPage || globalPage) ModSounds.gui(Sfx.SECTION)
            openPresets()
            return
        }
        if (globalX > -5000f && globalBar.mouseDown(mx, my, button) != 0) {
            if (focused != null) {
                focused!!.unfocus()
                focused = null
            }
            presetsUi?.unfocus()
            searchBar.unfocus()
            globalPressed = true
            if (globalBar.text().trim { it <= ' ' }.isNotEmpty() || sideMode != MenuPrefs.SidebarStyle.FULL) {
                openGlobal()
            } else if (globalPage) {
                closeGlobal()
                globalBar.focus()
            }
            return
        }
        globalBar.unfocus()
        if (button == 0 && brandPressed(mx, my)) return
        if (button == 0 && (inside(mx, my, magX, magY, magS, magS) ||
            inside(mx, my, hdrSearchX, hdrIconY, buttonH, buttonH))) {
            ModSounds.gui(Sfx.SECTION)
            if (globalPage) closeGlobal() else openGlobal()
            return
        }
        if (button == 0 && inside(mx, my, hdrSectionsX, hdrIconY, buttonH, buttonH)) {
            openSectionsList()
            return
        }
        if (button == 0 && lockBannerPressed(mx, my)) return
        if (button == 0 && navBar.mouseDown(mx, my)) {
            barDrag = navBar
            return
        }
        val nav = navAt(mx, my)
        if (nav != null) {
            if (button != 0) return
            val navModule = nav.module
            if (navModule == null) {
                val fold = !categoryFolded(nav.category)
                MenuMemory.folded("nav:" + nav.category, fold)
                ModSounds.gui(if (fold) Sfx.CLICK else Sfx.DROPDOWN)
                return
            }
            if (onNavDot(nav, mx, my)) {
                navModule.isEnabled = !navModule.isEnabled
                ModSounds.toggle(navModule.isEnabled)
                return
            }
            if (navModule !== module || !modulePage()) ModSounds.gui(Sfx.SECTION)
            showSection(navModule)
            return
        }
        if (backShown && button == 0 && inside(mx, my, backX - 2f, backY - 2f, backS + 4f, backS + 4f)) {
            goBack()
            return
        }
        if (!globalPage && searchBar.mouseDown(mx, my, button) != 0) {
            if (focused != null) {
                focused!!.unfocus()
                focused = null
            }
            presetsUi?.unfocus()
            searchPressed = true
            return
        }
        searchBar.unfocus()
        if (globalPage) {
            if (button == 0 && globalSearch.bar().mouseDown(mx, my)) {
                barDrag = globalSearch.bar()
                return
            }
            globalSearch.mouseDown(mx, my, button)
            return
        }
        if (presetsPage) {
            presetsUi!!.mouseDown(mx, my, button)
            return
        }
        if (settingsPage) {
            if (settingsBar.mouseDown(mx, my)) {
                barDrag = settingsBar
                return
            }
            if (!inside(mx, my, listX - 10f, listY, settingsAreaW() + 20f, listH)) return
            if (settingsSearch?.let { it.isActive() && it.mouseDown(mx, my, button) } == true) return
            if (globalWidget.mouseDown(mx, my, button)) {
                active = globalWidget
                if (globalWidget.isFocused) focused = globalWidget
                return
            }
            if (scaleWidget.mouseDown(mx, my, button)) {
                active = scaleWidget
                if (scaleWidget.isFocused) focused = scaleWidget
                return
            }
            if (button != 0) return
            if (inside(mx, my, setAllX, setAllY, setAllW, 22f)) {
                if (System.currentTimeMillis() < setAllConfirmUntil) {
                    setAllCount = Core.instance!!.setAllEffectsToGlobal()
                    setAllConfirmUntil = 0L
                    setAllDoneUntil = ClientClock.millis() + 3500L
                    accentSet = false
                    ModSounds.gui(Sfx.SUCCESS)
                } else {
                    setAllConfirmUntil = System.currentTimeMillis() + 3000L
                    ModSounds.gui(Sfx.CONFIRM)
                }
                return
            }
            if (inside(mx, my, keyX, keyY, keyW, 22f)) {
                listeningForKey = true
                ModSounds.gui(Sfx.CLICK)
                return
            }
            val densities = Density.Mode.values()
            val vt = Segmented.hit(viewThemeX, viewThemeY, viewThemeW, 20f, densities.size, mx, my)
            if (vt >= 0) {
                if (vt != MenuPrefs.VIEW_THEME.get().ordinal) {
                    MenuPrefs.VIEW_THEME.set(densities[vt])
                    ModSounds.gui(Sfx.CLICK)
                }
                return
            }
            val sidebars = MenuPrefs.SidebarStyle.values()
            val sb = Segmented.hit(sidebarX, sidebarY, sidebarW, 20f, sidebars.size, mx, my)
            if (sb >= 0) {
                if (sb != MenuPrefs.SIDEBAR.get().ordinal) {
                    MenuPrefs.SIDEBAR.set(sidebars[sb])
                    ModSounds.gui(Sfx.CLICK)
                }
                return
            }
            val gs = Segmented.hit(scaleX, scaleY, scaleW, 20f, MenuPrefs.SCALE_STEPS.size + 1, mx, my)
            if (gs >= 0) {
                if (gs == 0) {
                    zoomReset()
                } else {
                    val pct = MenuPrefs.SCALE_STEPS[gs - 1]
                    if (MenuPrefs.GUI_SCALE_AUTO.get() || MenuPrefs.GUI_SCALE.getInt() != pct) {
                        MenuPrefs.GUI_SCALE.set(pct.toDouble())
                        MenuPrefs.GUI_SCALE_AUTO.set(false)
                        ModSounds.gui(Sfx.CLICK)
                    }
                    zoomToastUntil = ClientClock.millis() + 1300L
                }
                return
            }
            if (fullScreenWidget.mouseDown(mx, my, button)) return
            if (inside(mx, my, sizeResetX, sizeResetY, sizeResetW, 18f)) {
                resetPanelSize()
                return
            }
            if (guide == null && inside(mx, my, guideButtonX, guideButtonY, guideButtonW, 20f)) {
                ModSounds.gui(Sfx.CLICK)
                openGuide()
                return
            }
            if (soundsBlock.mouseDown(mx, my, button)) {
                active = soundsBlock.pressed()
                return
            }
            if (flashWidget.mouseDown(mx, my, button)) return
            val styles = Theme.Style.values()
            for (i in styles.indices) {
                if (!inside(mx, my, cardX[i], cardY[i], cardW, cardH)) continue
                Core.instance!!.theme.set(styles[i])
                accentSet = false
                ModSounds.gui(Sfx.SELECT)
                return
            }
            return
        }
        for (i in 0 until minOf(actionBoxes.size, actionList.size)) {
            val box = actionBoxes[i]
            if (button != 0 || !inside(mx, my, box[0], box[1], box[2], box[3])) continue
            actionList[i].action.run()
            return
        }
        if (tabsShown && tabRow.contains(mx, my)) {
            tabPressed(mx, my, button)
            return
        }
        if (inside(mx, my, switchX - 4f, switchY - 4f, switchW + 8f, switchH + 8f) && button == 0) {
            val sw = headerSwitch()
            sw.set(!sw.get())
            ModSounds.toggle(sw.get())
            return
        }
        if (moveW > 0f && inside(mx, my, moveX, moveY, moveW, buttonH) && button == 0) {
            if (mc.theWorld != null) {
                ModSounds.gui(Sfx.CLICK)
                Core.instance!!.ui!!.openMoveHud()
            } else {
                ModSounds.gui(Sfx.ERROR)
            }
            return
        }
        if (button == 0 && jumpBarPressed(mx, my)) return
        if (module!!.hasTestAction() && inside(mx, my, testX, testY, testW, buttonH) && button == 0) {
            if (mc.theWorld != null && !blocked() && module!!.testUnavailable() == null) {
                ModSounds.gui(Sfx.CLICK)
                module!!.runTest()
                if (module!!.testClosesMenu()) close()
            } else {
                ModSounds.gui(Sfx.ERROR)
            }
            return
        }
        if (inside(mx, my, resetX, resetY, resetW, buttonH) && button == 0) {
            if (System.currentTimeMillis() < resetConfirmUntil) {
                if (onSubPage()) {
                    for (setting in page!!.settings()) setting.reset()
                } else {
                    module!!.resetToDefaults()
                }
                module!!.restartPreview()
                resetConfirmUntil = 0L
                ModSounds.gui(Sfx.CLICK)
            } else {
                resetConfirmUntil = System.currentTimeMillis() + 3000L
                ModSounds.gui(Sfx.CONFIRM)
            }
            return
        }
        if (module!!.hasPreview() && inside(mx, my, previewX, previewY, previewW, previewH) && button == 0) {
            for (i in 0 until previewTestCount) {
                val box = previewTests[i]!!
                if (!inside(mx, my, box[0], box[1], box[2], box[3])) continue
                module!!.runPreviewTest(box[4].toInt())
                ModSounds.gui(Sfx.CLICK)
                return
            }
            previewDrag = true
            preview.startDrag(mx, my)
            return
        }
        if (searching()) {
            val search = sectionSearch!!
            if (search.bar.mouseDown(mx, my)) {
                barDrag = search.bar
                return
            }
            if (inside(mx, my, listX - 10f, listY, listW + 20f, listH) && search.mouseDown(mx, my, button)) {
                val pressed = search.pressed
                if (pressed != null) {
                    active = pressed
                    if (pressed.isFocused) focused = pressed
                }
            }
            return
        }
        if (listBar.mouseDown(mx, my)) {
            barDrag = listBar
            return
        }
        if (inside(mx, my, listX - 10f, listY, listW + 20f, listH)) {
            val col = columnAt(mx)
            if (my < stickyClip[col]) {
                val header = sticky[col]
                if (header != null && button == 0) {
                    val natural = header.y - lastListTop
                    header.isCollapsed = true
                    ModSounds.gui(Sfx.CLICK)
                    listBar.target = Math.max(0f, natural)
                }
                return
            }
            val blocked = blocked()
            val compact = Density.compact()
            var i = 0
            while (i < widgets.size) {
                val index = i++
                val widget = widgets[index]
                if (widget.appear < 0.5f || !shows(index) || my < widget.y || my >= widget.y + widget.height() * widget.appear) continue
                if (blocked && widget !is HeaderWidget || unavailable(widget) != null) {
                    if (button != 0 || !widget.contains(mx, my)) continue
                    ModSounds.gui(Sfx.ERROR)
                    return
                }
                val arrow = compact && index < rowChildren.size && rowChildren[index].isNotEmpty() && hasShowableOptions(index)
                val rowW = widget.w + if (arrow) 12f else 0f
                val cy = widget.y + lineH(widget) / 2f
                val inRow = mx >= widget.x - 11f && mx < widget.x + rowW && my >= widget.y && my < widget.y + widget.height()
                val setting = settingOf[widget]
                if (inRow && button == 0 && mx < widget.x - 1f && Math.abs(my - cy) < 8f &&
                    setting != null && setting.isSaved && SettingDefaults.known(setting) && !SettingDefaults.isDefault(setting)) {
                    setting.reset()
                    ModSounds.gui(Sfx.CLICK)
                    return
                }
                if (inRow && arrow && button == 0 && mx >= widget.x + widget.w) {
                    setOptionsOpen(index, !rowOpen[index])
                    ModSounds.gui(if (rowOpen[index]) Sfx.DROPDOWN else Sfx.CLICK)
                    return
                }
                if (inRow && button == 1 && setting != null && hasContextMenu(widget)) {
                    openContextMenu(setting, widget, mx, my)
                    return
                }
                val couldBefore = arrow || compact && index < rowChildren.size && rowChildren[index].isNotEmpty() && hasShowableOptions(index)
                if (!widget.mouseDown(mx, my, button)) continue
                active = widget
                if (widget.isFocused) focused = widget
                if (compact && !couldBefore && index < rowChildren.size && rowChildren[index].isNotEmpty() && hasShowableOptions(index)) {
                    setOptionsOpen(index, true)
                }
                return
            }
        }
    }

    private fun pageKey(): String = when {
        settingsPage -> "#settings"
        presetsPage -> "#presets"
        else -> module!!.id
    }

    private fun rememberScroll() {
        if (module == null || (modulePage() && scrollOwner !== module)) return
        when {
            settingsPage -> MenuMemory.scroll("#settings", if (settingsRestore >= 0.0f) settingsRestore else settingsBar.target)
            presetsPage -> presetsUi?.let { MenuMemory.scroll("#presets", it.scrollTarget()) }
            else -> MenuMemory.scroll(scrollKey(), if (listRestore >= 0.0f) listRestore else listBar.target)
        }
    }

    private fun scrollKey(): String {
        val current = page
        val id = module!!.id
        return if (current == null || current.isSection()) id else id + "/" + current.key
    }

    private fun cancelRestore() {
        listRestore = -1.0f
        settingsRestore = -1.0f
        revealWidget = null
        jumpPick = null
        jumpTarget = null
    }

    private fun openSettings(toTop: Boolean) {
        dropFocus()
        if (!settingsPage) {
            rememberScroll()
            val remembered = MenuMemory.scroll("#settings")
            settingsRestore = if (toTop) -1.0f else remembered
            restoreFrames = 0
        }
        settingsPage = true
        presetsPage = false
        globalPage = false
        accentSet = false
        if (toTop) settingsBar.target = 0.0f
    }

    private fun openPresets() {
        dropFocus()
        if (presetsUi == null) presetsUi = PresetsPage()
        if (!presetsPage) {
            rememberScroll()
            presetsUi!!.opened()
            val remembered = MenuMemory.scroll("#presets")
            if (remembered >= 0.0f) presetsUi!!.restoreScroll(remembered)
        }
        presetsPage = true
        settingsPage = false
        globalPage = false
        accentSet = false
    }

    private fun openGlobal() {
        if (!globalPage) {
            Popovers.close()
            if (focused != null) {
                focused!!.unfocus()
                focused = null
            }
            presetsUi?.unfocus()
            searchBar.unfocus()
            globalPage = true
        }
        globalBar.focus()
    }

    private fun openSectionsList() {
        ModSounds.gui(Sfx.DROPDOWN)
        Popovers.open(
            SectionsPopover(object : SectionsPopover.Host {
                override fun open(module: Module) = showSection(module)

                override fun shown(): Module? = if (modulePage()) module else null
            }, modules.modules),
            hdrSectionsX, hdrIconY, 0.0f, buttonH
        )
    }

    private fun closeGlobal() {
        if (globalPage) {
            globalPage = false
            accentSet = false
        }
        globalBar.unfocus()
    }

    private fun showSection(m: Module) {
        presetsUi?.unfocus()
        if (settingsPage || presetsPage) rememberScroll()
        val wasOther = settingsPage || presetsPage || globalPage
        settingsPage = false
        presetsPage = false
        globalPage = false
        if (m !== module) {
            select(m)
        } else if (wasOther) {
            dropFocus()
            accentSet = false
        }
    }

    private fun revealFromGlobal(key: String?, query: String, result: SearchResult?) {
        globalBar.unfocus()
        val m = modules.get(key)
        if (result == null || m == null) {
            openFromSearch(key, query, result?.entry)
            return
        }
        ModSounds.gui(Sfx.SECTION)
        showSection(m)
        updateSearch()
        val widget = result.entry.row?.let { widgetOf[it] }
        if (widget == null) {
            openFromSearch(key, query, result.entry)
            return
        }
        showInSection(result, widget)
    }

    private fun dropFocus() {
        Popovers.close()
        if (focused != null) {
            focused!!.unfocus()
            focused = null
        }
        presetsUi?.unfocus()
        searchBar.unfocus()
        globalBar.unfocus()
    }

    private fun modulePage(): Boolean = !settingsPage && !presetsPage && !globalPage

    private fun updateAccent(dt: Float) {
        val target = Theme.readableAccent(module!!.getAccentColor(ColorSetting.clock()))
        if (!accentSet) {
            accent = target
            accentSet = true
            accentModule = module
            accentBlend = 1.0f
            return
        }
        if (module !== accentModule) {
            accentModule = module
            accentFrom = accent
            accentBlend = 0.0f
        }
        accentBlend = Math.min(1.0f, accentBlend + dt / 0.25f)
        accent = if (accentBlend >= 1.0f) target else ColorUtil.lerp(accentFrom, target, Easing.outCubic(accentBlend))
    }

    private fun updateLight(dt: Float) {
        val rx = Math.max(-1.2f, Math.min(1.2f, (mouseX - (panelX + panelW / 2.0f)) / (panelW / 2.0f)))
        val ry = Math.max(-1.2f, Math.min(1.2f, (mouseY - (panelY + panelH / 2.0f)) / (panelH / 2.0f)))
        val k = 1.0f - Math.exp((-6.0f * dt).toDouble()).toFloat()
        lightX += (-0.35f + 0.75f * rx - lightX) * k
        lightY += (-0.9f + 0.3f * ry - lightY) * k
        GlassRenderer.setLight(lightX, lightY)
    }

    private fun drawPanel() {
        val r = Theme.PANEL_RADIUS
        if (Theme.GLASS && GlassRenderer.isReady()) {
            Ui.shadow(panelX, panelY + 10.0f, panelW, panelH, r, 30.0f, Theme.SHADOW)
            GlassRenderer.drawGlass(panelX, panelY, panelW, panelH, r, Theme.GLASS_TINT, Theme.GLASS_RIM, Theme.GLASS_BEVEL, Theme.GLASS_REFRACT, Ui.alpha())
            Ui.glow(panelX + Math.max(60.0f, sideW) * 0.4f, panelY + 20.0f, 300.0f, ColorUtil.withAlpha(accent, 0.1f))
            return
        }
        Ui.shadow(panelX, panelY + 4.0f, panelW, panelH, r, 22.0f, Theme.SHADOW)
        Ui.roundRect(panelX, panelY, panelW, panelH, r, Theme.PANEL)
        if (Theme.GLASS) {
            Ui.gradientV(panelX, panelY, panelW, panelH * 0.55f, r, Theme.PANEL_SHEEN, Theme.PANEL_SHEEN and 0xFFFFFF)
            Ui.glow(panelX + panelW * 0.28f, panelY + 8.0f, 520.0f, 0x12FFFFFF)
            Ui.outline(panelX + 1.5f, panelY + 1.5f, panelW - 3.0f, panelH - 3.0f, r - 1.5f, 1.0f, Theme.PANEL_RIM)
        } else {
            Ui.gradientV(panelX, panelY, panelW, 90.0f, r, Theme.PANEL_SHEEN, Theme.PANEL_SHEEN and 0xFFFFFF)
        }
        Ui.glow(panelX + Math.max(60.0f, sideW) * 0.4f, panelY + 20.0f, 300.0f, ColorUtil.withAlpha(accent, if (Theme.LIGHT) 0.05f else 0.09f))
        Ui.outline(panelX, panelY, panelW, panelH, r, 1.0f, Theme.PANEL_BORDER)
    }

    private fun drawGrip(dt: Float) {
        val over = barDrag == null && active == null && onGrip(mouseX, mouseY)
        gripHover = Easing.approach(gripHover, if (over || resizing) 1.0f else 0.0f, 16.0f, dt)
        val ex = panelX + panelW - 7.0f
        val ey = panelY + panelH - 7.0f
        Ui.registerControl(panelX + panelW - 16.0f, panelY + panelH - 16.0f, 16.0f, 16.0f, "resize grip")
        val c = ColorUtil.lerp(ColorUtil.withAlpha(Theme.TEXT_MUTED, 0.5f), accent, gripHover)
        for (i in 1..3) {
            val d = i.toFloat() * 3.0f
            Ui.line(ex - d, ey, ex, ey - d, 0.9f, true, c)
        }
        if (over && !resizing) frameTooltip = "Drag to resize the menu; double-click for its usual size"
    }

    private fun onGrip(mx: Float, my: Float): Boolean =
        mx >= panelX + panelW - 16.0f && mx < panelX + panelW + 2.0f &&
            my >= panelY + panelH - 16.0f && my < panelY + panelH + 2.0f

    private fun resizeDrag(mx: Float, my: Float) {
        val kx = if (docked) 1.0f else 2.0f
        resizeW = Math.max(400.0f, Math.min(Math.max(400.0f, vw - 40.0f), resizeStartW + (mx - resizeStartX) * kx))
        resizeH = Math.max(240.0f, Math.min(Math.max(240.0f, vh - 40.0f), resizeStartH + (my - resizeStartY) * 2.0f))
    }

    private fun resetPanelSize() {
        MenuPrefs.PANEL_W.set(0.0)
        MenuPrefs.PANEL_H.set(0.0)
        MenuPrefs.FULL_SCREEN.set(false)
        ModSounds.gui(Sfx.CLICK)
    }

    private fun movePressed(mx: Float, my: Float, button: Int): Boolean {
        if (button != 0) return false
        val onButton = inside(mx, my, moveBtnX, moveBtnY, moveBtnS, moveBtnS)
        if (onButton && !movable) return true
        if (onButton) {
            val now = System.currentTimeMillis()
            if (now - lastMoveClick < 350L) {
                lastMoveClick = 0L
                moveMode = false
                MenuPrefs.PANEL_X.set(0.0)
                MenuPrefs.PANEL_Y.set(0.0)
                ModSounds.gui(Sfx.CLICK)
                return true
            }
            lastMoveClick = now
            ModSounds.gui(Sfx.CLICK)
        } else if (!moveMode) {
            return false
        } else if (!inside(mx, my, panelX, panelY, panelW, panelH)) {
            moveMode = false
            return true
        }
        moveWasOn = moveMode
        movePressedButton = onButton
        moveDragged = false
        moveMode = true
        movingPanel = true
        moveStartX = mx
        moveStartY = my
        moveFromX = MenuPrefs.PANEL_X.getFloat()
        moveFromY = MenuPrefs.PANEL_Y.getFloat()
        moveOffX = moveFromX
        moveOffY = moveFromY
        return true
    }

    private fun moveDrag(mx: Float, my: Float) {
        if (Math.abs(mx - moveStartX) >= 2.0f || Math.abs(my - moveStartY) >= 2.0f) moveDragged = true
        moveOffX = moveFromX + mx - moveStartX
        moveOffY = moveFromY + my - moveStartY
    }

    private fun moveReleased() {
        movingPanel = false
        if (moveDragged) {
            val roomX = Math.max(0.0f, vw - panelW) / 2.0f
            val roomY = Math.max(0.0f, vh - panelH) / 2.0f
            MenuPrefs.PANEL_X.set(Math.round(Math.max(-roomX, Math.min(roomX, moveOffX))).toDouble())
            MenuPrefs.PANEL_Y.set(Math.round(Math.max(-roomY, Math.min(roomY, moveOffY))).toDouble())
            moveMode = false
        } else if (movePressedButton && moveWasOn) {
            moveMode = false
        }
    }

    fun sliderWheelForTest(): String {
        this.cancelRestore()
        for (i in this.widgets.indices) {
            val w = this.widgets[i]
            if (w !is SliderWidget || !this.shows(i) || w.appear < .99f || w.y < this.listY || w.y + w.height() > this.listY + this.listH) continue
            val s = w.setting
            val before = s.get()
            val from = this.listBar.target
            val c = w.fillMiddleForCheck()
            this.lastListWheel = 0L
            this.wheelAt(c[0], c[1], -120)
            return "${s.id}: $before -> ${s.get()}, list ${Math.round(from)} -> ${Math.round(this.listBar.target)} (max ${Math.round(this.listBar.max())})"
        }
        return "no slider in view"
    }

    fun colorWheelForTest(): String {
        this.cancelRestore()
        for (i in this.widgets.indices) {
            val w = this.widgets[i]
            if (w !is ColorWidget || !this.shows(i)) continue
            val h = w.hueStripForTest() ?: continue
            this.lastListWheel = 0L
            this.wheelAt(h[0], h[1], 120)
            val after = w.hueStripForTest()!![2]
            val from = this.listBar.target
            this.lastListWheel = 0L
            this.wheelAt(w.x + 12f, h[1], -120)
            return String.format(Locale.ROOT, "hue %.4f -> %.4f, square: list %d -> %d (max %d)", h[2], after,
                Math.round(from), Math.round(this.listBar.target), Math.round(this.listBar.max()))
        }
        return "no open color picker"
    }

    fun previewTestsForTest(): String {
        val tests = this.module!!.previewTests ?: return "none"
        val sb = StringBuilder()
        for (i in 0 until this.previewTestCount) {
            val b = this.previewTests[i]!!
            if (sb.isNotEmpty()) sb.append(", ")
            sb.append(tests[b[4].toInt()]).append(String.format(Locale.ROOT, " at %.0f, %.0f", b[0], b[1]))
        }
        return if (sb.isEmpty()) "not drawn" else sb.toString()
    }

    fun previewTestForTest(index: Int) {
        for (i in 0 until this.previewTestCount) {
            val b = this.previewTests[i]!!
            if (b[4].toInt() != index) continue
            this.clickForTest(b[0] + b[2] / 2f, b[1] + b[3] / 2f)
            return
        }
    }

    fun revealSliderForTest() {
        this.cancelRestore()
        for (i in this.widgets.indices) {
            val w = this.widgets[i]
            if (w !is SliderWidget || !this.shows(i)) continue
            this.listBar.target = this.listBar.scroll + (w.y - this.listY) - 30f
            return
        }
    }

    fun colorStaticForTest(restore: Boolean) {
        if (restore) {
            val current = this.staticForTest
            if (current != null) {
                current.fromJson(this.staticBeforeTest)
                this.staticForTest = null
            }
            return
        }
        for (w in this.widgets) {
            if (w !is ColorWidget || !w.isVisible) continue
            val s = w.setting
            if (s.mode == ColorSetting.Mode.GLOBAL) {
                this.staticForTest = s
                this.staticBeforeTest = s.toJson()
                s.mode = ColorSetting.Mode.STATIC
            }
            return
        }
    }

    fun expandColorPickerForTest() {
        this.cancelRestore()
        for (w in this.widgets) {
            if (w !is ColorWidget || !w.isVisible || w.setting.mode == ColorSetting.Mode.GLOBAL) continue
            w.setExpanded(true)
            this.listBar.target = this.listBar.scroll + (w.y - this.listY) - 30f
            return
        }
    }

    fun clickNearPreviewForTest(): String {
        val sb = StringBuilder()
        for (i in this.widgets.indices) {
            val preview = this.widgets[i]
            if (preview !is CollapsiblePreview || !this.shows(i)) continue
            val inner = preview.inner()
            val reachTop = inner.y
            val reachBottom = inner.y + inner.height()
            for (k in this.widgets.indices) {
                val w = this.widgets[k]
                if (k == i || w !is ToggleWidget || !this.shows(k) || w.appear < .99f) continue
                val cy = w.y + w.height() / 2f
                if (cy < reachTop || cy >= reachBottom || w.y < this.listY || w.y + w.height() > this.listY + this.listH) continue
                val s = w.setting
                val before = s.get()
                this.clickForTest(w.x + w.w / 2f, cy)
                val took = s.get() != before
                if (took) this.clickForTest(w.x + w.w / 2f, cy)
                if (sb.isNotEmpty()) sb.append(", ")
                sb.append(s.id).append(if (took) " toggled" else " DID NOT TOGGLE")
            }
        }
        return if (sb.isEmpty()) "no toggle within a folded preview's reach" else sb.toString()
    }

    fun scrollToTopForTest() {
        this.cancelRestore()
        this.listBar.target = 0f
    }

    fun pageForTest(): String = if (this.globalPage) "#search" else this.pageKey()

    fun openSettingsForTest() = this.openSettings(false)

    fun listenForMenuKeyForTest() {
        this.settingsPage = true
        this.presetsPage = false
        this.globalPage = false
        this.listeningForKey = true
    }

    fun showSettingsForTest(settings: Boolean) {
        this.settingsPage = settings
        this.presetsPage = false
        this.globalPage = false
        this.accentSet = false
    }

    fun clickHeaderSwitchForTest(): Boolean {
        val before = this.headerSwitch()!!.get()
        this.mousePressed(this.switchX + this.switchW / 2f, this.switchY + this.switchH / 2f, 0)
        val after = this.headerSwitch()!!.get()
        if (after != before) this.headerSwitch()!!.set(before)
        return after != before
    }

    private fun lockBannerPressed(mx: Float, my: Float): Boolean =
        this.bannerReason != null && inside(mx, my, this.bannerX, this.bannerY, this.bannerW, this.bannerH)

    fun lockBannerForTest(): String? = this.bannerReason?.let { "Julia locked: $it" }

    fun showPresetsForTest() = this.openPresets()

    fun createPresetForTest(name: String): String? {
        this.openPresets()
        this.presetsUi!!.typeNameForTest(name)
        this.presetsUi!!.createForTest()
        return this.presetsUi!!.messageForTest()
    }

    fun clickForTest(x: Float, y: Float) {
        if (Popovers.isOpen()) {
            Popovers.mouseDown(x, y, 0)
            Popovers.mouseUp(x, y)
            return
        }
        if (this.guide?.mouseDown(x, y, 0) == true) return
        this.mousePressed(x, y, 0)
        this.mouseReleased(x, y)
    }

    fun listBarForTest(): ScrollBar = this.listBar

    fun dragListBarForTest(fromX: Float, fromY: Float, toX: Float, toY: Float) {
        if (this.listBar.mouseDown(fromX, fromY)) {
            this.barDrag = this.listBar
            this.listBar.mouseDrag(toX, toY)
            this.listBar.mouseUp()
            this.barDrag = null
        }
    }

    fun listGeometryForTest(): FloatArray =
        floatArrayOf(this.listX + this.listW + 8f, this.listY, this.listH, this.vw, this.vh)

    fun navBarForTest(): ScrollBar = this.navBar

    fun navGeometryForTest(): FloatArray {
        val fadeTop = Math.min(22f, this.navBar.scroll)
        val fadeBottom = Math.min(22f, this.navBar.max() - this.navBar.scroll)
        val pinnedTop = if (this.sideMode == MenuPrefs.SidebarStyle.ICONS) this.presetsY else this.settingsY
        return floatArrayOf(this.navBarX(), this.navTop, this.navH, this.navContent, fadeTop, fadeBottom, pinnedTop, this.panelH)
    }

    fun navRowForTest(id: String?): FloatArray? {
        val e = this.navEntryOf(this.modules.get(id)) ?: return null
        val y = this.navTop - this.navBar.scroll + e.y + e.h / 2f
        return if (this.sideMode == MenuPrefs.SidebarStyle.ICONS) floatArrayOf(this.navIconX(e.h) + e.h / 2f, y)
        else floatArrayOf(this.panelX + 10f + this.navRowW() / 2f, y)
    }

    fun navCategoryForTest(category: String?): FloatArray? {
        for (e in this.navEntries) {
            if (e.module != null || e.category != category) continue
            return floatArrayOf(this.panelX + 10f + this.navRowW() / 2f, this.navTop - this.navBar.scroll + e.y + e.h / 2f)
        }
        return null
    }

    fun navAtForTest(x: Float, y: Float): String? {
        val e = this.navAt(x, y) ?: return null
        return e.module?.id ?: "cat:${e.category}"
    }

    fun sidebarForTest(): String {
        val sb = StringBuilder(this.sideMode.name).append(String.format(Locale.ROOT, " %.0f wide:", this.sideW))
        for (e in this.navEntries) {
            sb.append(' ').append(e.module?.id ?: ("[${e.category}" + if (categoryFolded(e.category!!)) " folded]" else "]"))
        }
        return sb.toString()
    }

    fun globalButtonForTest(): FloatArray? = when (this.sideMode) {
        MenuPrefs.SidebarStyle.FULL -> if (this.globalX < -5000f) null
            else floatArrayOf(this.globalX + this.globalW * .4f, this.globalY + this.globalH / 2f)
        MenuPrefs.SidebarStyle.ICONS -> if (this.magX < -5000f) null
            else floatArrayOf(this.magX + this.magS / 2f, this.magY + this.magS / 2f)
        else -> if (this.hdrSearchX < -5000f) null
            else floatArrayOf(this.hdrSearchX + this.buttonH / 2f, this.hdrIconY + this.buttonH / 2f)
    }

    fun sectionsButtonForTest(): FloatArray? =
        if (this.hdrSectionsX < -5000f) null
        else floatArrayOf(this.hdrSectionsX + this.buttonH / 2f, this.hdrIconY + this.buttonH / 2f)

    fun sectionsRowForTest(id: String?, dot: Boolean): FloatArray? =
        (Popovers.current() as? SectionsPopover)?.rowForTest(id!!, dot)

    fun navDotForTest(id: String?): FloatArray? {
        val e = this.navEntryOf(this.modules.get(id)) ?: return null
        return this.navDotAt(e, this.navTop - this.navBar.scroll + e.y)
    }

    fun globalBoxForTest(): FloatArray? =
        if (globalX < -5000.0f) null else floatArrayOf(globalX, globalY, globalW, globalH)

    fun globalTextForTest(): String = globalBar.text()

    fun globalSearchForTest(text: String) {
        if (globalX < -5000.0f) openGlobal() else globalBar.focus()
        globalBar.setText("")
        for (c in text) keyTyped(c, 0)
        updateSearch()
    }

    fun globalResultsForTest(): List<String> = globalSearch!!.describeForTest()
    fun globalResultForTest(page: String?): FloatArray? = globalSearch!!.resultForTest(page)

    fun checkScroll(): FloatArray {
        val b = checkBar()
        return if (b == null) floatArrayOf(0.0f, listH, 0.0f) else floatArrayOf(b.max(), listH, b.scroll)
    }

    fun checkScrollTo(units: Float) {
        cancelRestore()
        checkBar()?.let { it.target = units; it.jumpTo(units) }
    }

    private fun checkBar(): ScrollBar? {
        if (globalPage) return globalSearch!!.bar()
        if (settingsPage) return settingsBar
        if (presetsPage) return null
        return if (searching()) sectionSearch!!.bar else listBar
    }

    fun closeForCheck() { close() }

    fun checkDone() {
        tabRow.forcedMode = -1
        if (closing) return
        globalBar.setText("")
        closeGlobal()
        showSection(modules.modules[0])
        listBar.jumpTo(0.0f)
    }

    fun headerForTest(): FloatArray = floatArrayOf(
        if (backShown) backX + backS / 2.0f else -10000.0f,
        backY + backS / 2.0f,
        switchX + switchW / 2.0f, switchY + switchH / 2.0f,
        resetX + resetW / 2.0f, resetY + buttonH / 2.0f,
        if (moveW > 0.0f) moveX + moveW / 2.0f else -10000.0f,
        moveY + buttonH / 2.0f,
        if (hdrSettingsX > -5000.0f) hdrSettingsX + buttonH / 2.0f else -10000.0f,
        hdrIconY + buttonH / 2.0f,
        headerH, searchX, searchY, searchW, searchH,
    )

    fun jumpBarForTest(): List<String> {
        val out = ArrayList<String>()
        if (!jumpWanted) return out
        val lit = currentGroups(shownGroups())
        for (h in jumpHeaders) out.add(chipLabel(h) + (if (lit.contains(h)) "*" else ""))
        out.add("[" + (if (collapseX > -5000.0f) "collapse/expand" else "-") + "]")
        return out
    }

    fun jumpChipForTest(label: String?): FloatArray? {
        if (label == "*all") return floatArrayOf(collapseX + collapseW / 2.0f, jumpY + jumpH / 2.0f)
        for (k in jumpHeaders.indices) {
            if (!chipLabel(jumpHeaders[k]).equals(label, ignoreCase = true)) continue
            val c = jumpChips[k]
            return floatArrayOf(c[0] + c[2] / 2.0f, c[1] + c[3] / 2.0f)
        }
        return null
    }

    fun scaleForTest(): String = String.format(
        Locale.ROOT,
        "scale %d %%%s (px %.3f, drawn at %.3f), window %.0f x %.0f units, panel %.0f x %.0f%s, sidebar %s, %d column%s",
        scalePercent(), if (MenuPrefs.GUI_SCALE_AUTO.get()) " Auto" else "",
        targetPx(), Ui.px, vw, vh, panelW, panelH,
        if (MenuPrefs.FULL_SCREEN.get()) " (full screen)" else if (MenuPrefs.PANEL_W.getInt() > 0) " (own size)" else "",
        sideMode, columns, if (columns == 1) "" else "s",
    )

    fun ctrlWheelForTest(dir: Int) { zoomStep(dir) }

    fun resizeForTest(dx: Float, dy: Float) {
        val gx = panelX + panelW - 6.0f
        val gy = panelY + panelH - 6.0f
        lastGripClick = 0L
        mousePressed(gx, gy, 0)
        resizeDrag(gx + dx, gy + dy)
        mouseReleased(gx + dx, gy + dy)
        lastGripClick = 0L
    }

    fun gripDoubleClickForTest() {
        val gx = panelX + panelW - 6.0f
        val gy = panelY + panelH - 6.0f
        lastGripClick = 0L
        mousePressed(gx, gy, 0)
        mouseReleased(gx, gy)
        mousePressed(gx, gy, 0)
        mouseReleased(gx, gy)
    }

    fun scrollExtentForTest(): FloatArray = floatArrayOf(listBar.max(), listH)

    fun groupsInViewForTest(): List<String> {
        val out = ArrayList<String>()
        for (i in widgets.indices) {
            val h = widgets[i] as? HeaderWidget ?: continue
            if (!shows(i)) continue
            val top = h.y
            var bottom = h.y + h.height()
            var k = i + 1
            while (k < widgets.size && widgetHeaders[k] === h) {
                if (shows(k)) bottom = Math.max(bottom, widgets[k].y + widgets[k].height())
                ++k
            }
            if (!(top >= listY - 0.5f) || !(bottom <= listY + listH + 0.5f)) continue
            out.add(h.titleForTest())
        }
        return out
    }

    fun guideStepForTest(): Int = guide?.step() ?: -1

    fun openGuideForTest() { openGuide() }

    fun hintShownForTest(): Boolean {
        for (i in widgets.indices) {
            if (widgets[i] is HintWidget && shows(i)) return true
        }
        return false
    }

    fun lookForTest(look: Int): String {
        for (i in widgets.indices) {
            val widget = widgets[i] as? StartingLookWidget ?: continue
            if (!shows(i)) continue
            if (look >= 0) widget.apply(look)
            val targets = widget.targetsNow()
            val out = StringBuilder("look ").append(widget.current()).append(" of ").append(targets.size).append(':')
            for (setting in targets) out.append(' ').append(setting.id).append('=').append(setting.format())
            return out.toString()
        }
        return "no starting look on this page"
    }

    fun colorsForTest(): String = buildString {
        for (setting in module!!.settings) {
            if (setting !is ColorSetting) continue
            append(setting.id).append('=').append(setting.toJson()).append(';')
        }
    }

    fun stickyForTest(): String = buildString {
        append(columns).append(if (columns == 1) " column" else " columns")
        for (column in 0 until columns) {
            append(", sticky ").append(sticky[column]?.titleForTest() ?: "-")
            append(String.format(Locale.ROOT, " (%.1f)", stickyY[column] - listY))
        }
    }

    fun wheelForTest(x: Float, y: Float, wheel: Int) {
        cancelRestore()
        wheelAt(x, y, wheel)
    }

    fun dragForTest(fromX: Float, fromY: Float, toX: Float, toY: Float) {
        mousePressed(fromX, fromY, 0)
        barDrag?.mouseDrag(toX, toY)
        mouseReleased(toX, toY)
    }

    fun pinnedForTest(): FloatArray = floatArrayOf(settingsX, settingsY, settingsW, setH, presetsX, presetsY, setH, setH)

    fun selectModuleForTest(id: String?) {
        val candidate = modules.get(id) ?: return
        settingsPage = false
        presetsPage = false
        globalPage = false
        select(candidate)
        accentSet = false
    }

    fun pressKeyForTest(keyCode: Int) {
        keyTyped('\u0000', keyCode)
    }

    fun dragSliderForTest(hold: Boolean) {
        if (!hold) {
            val held = active ?: return
            held.mouseUp(0f, 0f)
            active = null
            return
        }
        for (i in widgets.indices) {
            val widget = widgets[i] as? SliderWidget ?: continue
            if (!(shows(i) && widget.appear > 0.9f && widget.y > listY && widget.y < listY + listH - 40f)) continue
            widget.holdForTest()
            active = widget
            return
        }
    }

    fun expandGroupsForTest(expand: Boolean) {
        for (widget in widgets) if (widget is HeaderWidget) widget.isCollapsed = !expand
    }

    fun scrollForTest(units: Float) {
        cancelRestore()
        listBar.target = units
    }

    fun pressResultForTest(setting: Setting?, fraction: Float): Boolean {
        val widget = pageSearch()?.widgetForTest(setting) ?: return false
        val mx = widget.x + fraction * widget.w
        val my = widget.y + Math.min(widget.height() - 2f, 26f)
        val took = widget.mouseDown(mx, my, 0)
        widget.mouseUp(mx, my)
        return took
    }

    fun revealSettingForTest(id: String?): Boolean {
        for ((setting, widget) in widgetOf) {
            if (setting.id != id) continue
            val owner = pageOf(widget)
            if (owner != null && owner !== page) showPage(owner, false)
            cancelRestore()
            revealWidget = widget
            revealOffset = 0f
            revealHeight = -1f
            revealFrames = 0
            revealStart = ClientClock.nanos()
            return true
        }
        return false
    }

    fun scrollSettingsForTest(units: Float) {
        settingsRestore = -1f
        settingsBar.target = units
    }

    private fun pageSearch(): SectionSearch? {
        updateSearch()
        return if (modulePage()) sectionSearch else if (settingsPage) settingsSearch else null
    }

    fun searchForTest(text: String?) {
        updateSearch()
        searchBar.setText(text)
        updateSearch()
    }

    fun searchTextForTest(): String = searchBar.text()
    fun searchFocusedForTest(): Boolean = searchBar.isFocused()
    fun searchResultsForTest(): List<SearchResult> = pageSearch()?.results() ?: ArrayList()
    fun searchRowsForTest(): List<String> = pageSearch()?.rowsForTest() ?: ArrayList()
    fun searchMicrosForTest(): Float = pageSearch()?.lastSearchMicrosForTest() ?: 0f
    fun searchOtherCountForTest(): Int = pageSearch()?.otherCountForTest() ?: 0
    fun didYouMeanForTest(): String? = pageSearch()?.didYouMeanForTest()

    fun presetMatchesForTest(): Int {
        updateSearch()
        return presetsUi?.matchCount() ?: -1
    }

    fun keyForTest(c: Char, key: Int, ctrl: Boolean) = keyForTest(c, key, ctrl, false)

    fun keyForTest(c: Char, key: Int, ctrl: Boolean, shift: Boolean) {
        testCtrl = ctrl
        testShift = shift
        try {
            keyTyped(c, key)
        } finally {
            testCtrl = false
            testShift = false
        }
    }

    fun closingForTest(): Boolean = closing

    fun clickResultForTest(label: String?): Boolean {
        val widget = pageSearch()?.widgetForTest(label) ?: return false
        val cx = widget.x + widget.w - 14f
        val cy = widget.y + Math.min(widget.height() / 2f, 12f)
        mousePressed(cx, cy, 0)
        mouseReleased(cx, cy)
        return true
    }

    fun jumpResultForTest(label: String?): Boolean {
        val widget = pageSearch()?.widgetForTest(label) ?: return false
        val cx = widget.x + widget.w + 10f
        val cy = widget.y + Math.min(14f, widget.height() / 2f)
        mousePressed(cx, cy, 0)
        mouseReleased(cx, cy)
        return true
    }

    fun useStyleForTest(style: String?): Boolean = pageSearch()?.useStyleForTest(style) ?: false
    fun openOtherForTest(index: Int): Boolean = pageSearch()?.openOtherForTest(index) ?: false
    fun openOtherForTest(page: String?): Boolean = pageSearch()?.openOtherForTest(page) ?: false

    fun pulseForTest(): String? {
        val pulse = pulseWidget ?: return null
        for ((setting, widget) in widgetOf) if (widget === pulse) return setting.name
        return "?"
    }

    fun densityForTest(mode: Density.Mode) {
        MenuPrefs.VIEW_THEME.set(mode)
    }

    fun onScreenForTest(): IntArray {
        var settings = 0
        val rows = HashSet<Float>()
        for (i in widgets.indices) {
            val widget = widgets[i]
            val top = Math.max(listY, stickyClip[columnAt(widget.x + 1f)])
            if (!shows(i) || widget.appear < 0.99f || widget.y < top - 0.5f ||
                widget.y + widget.height() > listY + listH + 0.5f || !settingOf.containsKey(widget)
            ) continue
            settings++
            rows.add(widget.y)
        }
        return intArrayOf(settings, rows.size)
    }

    fun popoverForTest(id: String?, menu: Boolean): Boolean {
        for ((setting, widget) in widgetOf) {
            if (setting.id != id) continue
            when {
                menu -> openContextMenu(setting, widget, widget.x + 40f, widget.y + 10f)
                setting is ColorSetting -> Popovers.open(ColorPopover(setting, 0), widget.x, widget.y, widget.w, lineH(widget))
                setting is ModeSetting<*> -> Popovers.open(ChoicePopover(setting, 120f), widget.x + widget.w - 120f, widget.y, 120f, lineH(widget))
                else -> continue
            }
            return true
        }
        return false
    }

    fun closePopoverForTest() {
        Popovers.close()
    }

    fun optionsForTest(id: String?, open: Boolean): Boolean {
        for (i in widgets.indices) {
            val setting = settingOf[widgets[i]] ?: continue
            if (setting.id != id) continue
            setOptionsOpen(i, open)
            return i < rowChildren.size && rowChildren[i].isNotEmpty()
        }
        return false
    }

    fun typeSliderForTest(id: String?, text: String): String? {
        for ((setting, widget) in widgetOf) {
            if (setting.id != id || widget !is SliderWidget) continue
            widget.typeForTest(text)
            return (setting as SliderSetting).format()
        }
        return null
    }

    fun pinForTest(id: String?) {
        for (setting in module!!.settings) {
            if (setting.id != id) continue
            togglePin(setting)
            return
        }
    }

    fun openPageForTest(key: String?): Boolean {
        val target = layout?.page(key) ?: return false
        settingsPage = false
        presetsPage = false
        globalPage = false
        showPage(target, true)
        return true
    }

    fun backForTest(): Boolean = back()

    fun previewsOpenForTest(open: Boolean) {
        for (widget in widgets) if (widget is CollapsiblePreview) widget.setOpenForCheck(open)
    }

    fun goBackForTest(): Boolean = goBack()
    fun backShownForTest(): Boolean = backShown
    fun subPageForTest(): String? = page?.key

    fun tabsForTest(): String {
        if (!tabsShown) return ""
        return buildString {
            append("mode ").append(tabRow.mode).append(", open ").append(page?.tabPage()?.key ?: "-").append(':')
            for (box in tabRow.boxes) {
                val label = box.label
                val dot = if (box.dotX.isNaN()) "" else " dot"
                val suffix = if (label == null) " icon" else if (label == box.page.tab!!.name) "" else " \"$label\""
                append(' ').append(box.page.key)
                append(String.format(Locale.ROOT, "[%.0f %.0f %.0f %.0f%s%s]", box.x, tabRow.y, box.w, tabRow.h, dot, suffix))
            }
            if (tabRow.overflow.isNotEmpty()) {
                append(" | \u22ef")
                for (overflow in tabRow.overflow) append(' ').append(overflow.key)
            }
        }
    }

    fun tabForTest(id: String?): FloatArray? {
        for (box in tabRow.boxes) {
            if (box.page.key != id) continue
            return floatArrayOf(box.x, tabRow.y, box.w, tabRow.h, box.dotX, tabRow.y + tabRow.h / 2f)
        }
        return null
    }

    fun tabCountsForTest(): String {
        if (!tabsShown) return ""
        val tabs = layout!!.tabPages()
        val counts = tabCounts(tabs) ?: return ""
        return buildString {
            for (i in tabs.indices) append(if (i == 0) "" else ", ").append(tabs[i].key).append(' ').append(counts[i])
        }
    }

    fun searchScrollForTest(): Float = sectionSearch?.bar?.target ?: 0f

    fun tabMoreForTest(): FloatArray? =
        if (tabRow.moreX > -5000f) floatArrayOf(tabRow.moreX, tabRow.y, tabRow.moreW, tabRow.h) else null

    fun tabModeForTest(mode: Int) {
        tabRow.forcedMode = mode
    }

    fun pressForTest(x: Float, y: Float, button: Int) {
        if (Popovers.isOpen()) {
            Popovers.mouseDown(x, y, button)
            Popovers.mouseUp(x, y)
            return
        }
        mousePressed(x, y, button)
        mouseReleased(x, y)
    }

    fun shownSettingsForTest(): List<String> {
        val out = ArrayList<String>()
        for (i in widgets.indices) {
            val setting = settingOf[widgets[i]] ?: continue
            if (shows(i)) out.add(setting.id)
        }
        return out
    }

    fun headerActionsForTest(): String = buildString {
        append(if (actionsIconOnly) "icons:" else "labels:")
        for (i in 0 until minOf(actionBoxes.size, actionList.size)) {
            val box = actionBoxes[i]
            append(' ').append(actionList[i].label).append(String.format(Locale.ROOT, "[%.0f %.0f]", box[0], box[2]))
        }
        val right = Math.min(if (testX > -5000f) testX else resetX, if (actionBoxes.isEmpty()) resetX else actionBoxes[0][0])
        append(String.format(Locale.ROOT, " | title ends before %.0f", right))
    }

    fun switchForTest(): FloatArray = floatArrayOf(switchX, switchY, switchW, switchH)

    fun groupsForTest(): List<String> {
        val out = ArrayList<String>()
        for (i in widgets.indices) {
            val widget = widgets[i] as? HeaderWidget ?: continue
            if (shows(i)) out.add(widget.titleForTest())
        }
        return out
    }

    fun listScrollForTest(): Float = listBar.target

    fun groupFoldedForTest(group: String?): Boolean? {
        for (widget in widgets) {
            if (widget is HeaderWidget && widget.titleForTest().equals(group, ignoreCase = true)) {
                return widget.isCollapsed
            }
        }
        return null
    }

    private fun startingLook(p: LayoutPage): StartingLookWidget =
        StartingLookWidget({ lookTargets(p) }, if (p === layout!!.sectionPage()) module!!.startingLooks() else null)

    private fun lookTargets(p: LayoutPage): List<SliderSetting> {
        val out = ArrayList<SliderSetting>()
        for ((s, g) in groupOfSetting) {
            if (s !is SliderSetting || g.page() !== p || !s.isSaved || !s.isVisible ||
                s.owner?.isShown() == false || (g.slot !== Slot.SIZE && g.slot !== Slot.MOTION) ||
                StartingLookWidget.notAStrength(s)) continue
            out.add(s)
        }
        return out
    }

    private fun rowWidget(m: Module, s: Setting): Widget? {
        val w = createWidget(m, s)
        val id = s.id
        if (!s.isSaved && (id == "preview" || id.endsWith(".preview"))) {
            val key = m.id + ":preview:" + id
            return CollapsiblePreview(w!!, { MenuMemory.optionsOpen(key) }, { open -> MenuMemory.optionsOpen(key, open) })
        }
        return w
    }

    private fun pinnedTrees(m: Module): List<List<LayoutEntry>> {
        val out = ArrayList<List<LayoutEntry>>()
        val taken = IdentityHashMap<Setting, Boolean>()
        pins@ for (id in MenuMemory.pins(m.id)) {
            for (e in layout!!.allEntries()) {
                val setting = e.setting ?: continue
                if (setting.id != id || taken.containsKey(setting)) continue
                val tree = ArrayList<LayoutEntry>()
                val entries = e.group()!!.entries
                val at = entries.indexOf(e)
                tree.add(e)
                var k = at + 1
                while (k < entries.size && entries[k].depth > e.depth) {
                    val child = entries[k]
                    val childSetting = child.setting
                    if (childSetting != null && !taken.containsKey(childSetting)) tree.add(child)
                    ++k
                }
                for (t in tree) taken[t.setting!!] = true
                out.add(tree)
                continue@pins
            }
        }
        return out
    }

    private fun togglePin(s: Setting) {
        val pins = MenuMemory.pins(module!!.id)
        if (pins.contains(s.id)) pins.remove(s.id) else pins.add(s.id)
        MenuMemory.pins(module!!.id, pins)
        val was = page
        select(module!!, false)
        if (was != null && was !== page) showPage(was, false)
    }

    private fun isPinned(s: Setting): Boolean = MenuMemory.pins(module!!.id).contains(s.id)

    private fun addRow(widget: Widget, header: HeaderWidget?, p: LayoutPage?, depth: Int, parent: Int) {
        widgets.add(widget)
        widgetHeaders.add(header)
        widgetPages.add(p)
        widgetDepths.add(depth)
        widgetParents.add(parent)
    }

    private fun showPage(target: LayoutPage?, sound: Boolean) {
        if (target == null) return
        target.style?.let { if (!it.isShown()) it.show() }
        val toTab = target.tabPage()
        if (toTab != null) { val tab = toTab.tab!!; if (!tab.isShown()) tab.show() }
        if (target === page) return
        dropFocus()
        rememberScroll()
        val fromTab = page?.tabPage()
        val tabs = layout!!.tabPages()
        sideways = fromTab != null && toTab != null && fromTab !== toTab
        tabSlideX = if (sideways) {
            if (tabs.indexOf(toTab) > tabs.indexOf(fromTab)) 22.0f else -22.0f
        } else 0.0f
        page = target
        MenuMemory.subPage(module!!.id, target.key)
        revealWidget = null
        pulseWidget = null
        jumpPick = null
        jumpTarget = null
        lastListTop = Float.NaN
        anchorWidth = -1.0f
        active = null
        listBar.jumpTo(0.0f)
        listRestore = MenuMemory.scroll(scrollKey())
        restoreFrames = 0
        for (w in widgets) w.appear = -1.0f
        pageFade = if (sideways) 0.1f else 0.0f
        if (sound) ModSounds.gui(if (sideways) Sfx.CLICK else Sfx.SECTION)
    }

    private fun openTab(tab: LayoutPage?) {
        if (tab != null && page !== tab) showPage(tab, true)
    }

    private fun cycleTab(dir: Int) {
        val tabs = layout!!.tabPages()
        if (tabs.isEmpty() || page == null) return
        val i = tabs.indexOf(page!!.tabPage())
        openTab(tabs[((if (i < 0) 0 else i) + dir + tabs.size) % tabs.size])
    }

    private fun back(): Boolean {
        if (!modulePage()) return false
        val current = page ?: return false
        val parent = current.parent ?: return false
        if (current.isTab()) return false
        showPage(parent, true)
        return true
    }

    private fun goBack(): Boolean {
        if (globalPage) { closeGlobal(); return true }
        return back()
    }

    private fun pageOf(widget: Widget): LayoutPage? {
        val i = widgets.indexOf(widget)
        return if (i < 0) null else widgetPages[i]
    }

    private fun unavailable(widget: Widget): String? = settingOf[widget]?.unavailableReason()

    private fun shows(i: Int): Boolean {
        val widget = widgets[i]
        val p = widgetPages[i]
        if (p != null && p !== page) return false
        val header = widgetHeaders[i]
        val s = settingOf[widget]
        if (!widget.isVisible || s?.isVisible == false || header?.isCollapsed == true) return false
        val parent = widgetParents[i]
        if (parent >= 0 && Density.compact() && parent < rowOpen.size && !rowOpen[parent]) return false
        return parent < 0 || shows(parent)
    }

    private fun hasShowableOptions(i: Int): Boolean {
        if (i >= rowChildren.size) return false
        for (c in rowChildren[i]) {
            val s = settingOf[widgets[c]]
            if (s != null && s.isVisible && widgets[c].isVisible) return true
        }
        return false
    }

    private fun setOptionsOpen(i: Int, open: Boolean) {
        if (i < 0 || i >= rowOpen.size || rowOpen[i] == open) return
        rowOpen[i] = open
        val s = settingOf[widgets[i]]
        if (s != null) MenuMemory.optionsOpen(module!!.id + ":" + s.id, open)
    }

    private fun slideOf(i: Int, widget: Widget, visible: Boolean): Float {
        if (widget.appear >= 0.999f) return 0.0f
        var s = settingOf[widget]
        if (s == null && widget is HeaderWidget && i + 1 < widgets.size) s = settingOf[widgets[i + 1]]
        return s?.owner?.slideOffset(visible, widget.appear) ?: 0.0f
    }

    private fun blocked(): Boolean = modulePage() && module!!.notice?.blocking == true

    private fun searching(): Boolean = modulePage() && sectionSearch?.isActive() == true

    private fun updateSearch() {
        val key = pageKey()
        val previous = searchFor
        if (key != previous) {
            if (previous != null) searchTexts[previous] = searchBar.text()
            searchFor = key
            searchBar.setText(searchTexts[key].orEmpty())
        }
        val text = searchBar.text()
        val typed = text.trim { it <= ' ' }.isNotEmpty()
        if (modulePage()) {
            if (typed || sectionSearch != null) {
                val currentModule = module!!
                val index = SearchIndexes.of(currentModule)
                val search = sectionSearch ?: SectionSearch(searchHost, currentModule.id, currentModule.name, index, widgetOf)
                    .also { sectionSearch = it }
                val was = search.isActive()
                search.update(text, index)
                if (was && !search.isActive()) search.clearFilters()
                highlightNext?.let { search.highlight(it) }
            }
        } else if (settingsPage) {
            if (typed || settingsSearch != null) {
                val search = settingsSearch ?: SectionSearch(searchHost, "#settings", "Settings", settingsIndex(), null)
                    .also { settingsSearch = it }
                search.update(text, settingsIndex())
                (highlightNext?.key as? String)?.let { settingsPulse(it) }
            }
        } else if (presetsPage) {
            presetsUi?.filter(text)
        }
        highlightNext = null
        globalSearch.search(globalBar.text())
        if (globalBar.isFocused() && !globalPage && globalBar.text().trim { it <= ' ' }.isNotEmpty()) openGlobal()
    }

    private fun drawSearchBar(dt: Float) {
        val free = barDrag == null && (active == null || searchPressed || globalPressed)
        val mx = if (free) mouseX else -10000f
        val my = if (free) mouseY else -10000f
        if (globalX > -5000f) {
            val inSidebar = sideMode == MenuPrefs.SidebarStyle.FULL
            val count = if (globalPage && globalSearch.searching() && !inSidebar) results(globalSearch.resultCount()) else null
            globalBar.render(globalX, globalY, globalW, globalH, mx, my, dt, accent,
                if (inSidebar) "Search everything\u2026" else "Search every section\u2026", count)
            if (free && !globalBar.isFocused() && globalBar.contains(mouseX, mouseY)) {
                frameTooltip = "Search every section and Settings at once (Ctrl+Shift+F)"
            }
        }
        if (globalPage) return
        val name = if (settingsPage) "Settings" else if (presetsPage) "Presets" else module!!.name
        val settings = settingsSearch
        val presets = presetsUi
        val count = when {
            searching() -> results(sectionSearch!!.resultCount())
            settingsPage && settings != null && settings.isActive() -> results(settings.resultCount())
            presetsPage && presets != null && presets.isFiltering() -> results(presets.matchCount())
            else -> null
        }
        searchBar.render(searchX, searchY, searchW, searchH, mx, my, dt, accent, "Search $name\u2026", count)
        if (free && !searchBar.isFocused() && searchBar.contains(mouseX, mouseY)) {
            frameTooltip = "Search this page (Ctrl+F, or just start typing)"
        }
    }

    private fun drawSearchList(dt: Float) {
        val search = sectionSearch!!
        search.drawPage(listX, listY, listW, listH, mouseX, mouseY, barDrag == null, active, dt, accent)
        if (frameTooltip == null && active == null && inside(mouseX, mouseY, listX - 8f, listY, listW + 16f, listH)) {
            frameTooltip = search.tooltip(mouseX, mouseY)
        }
    }

    private fun showInSection(result: SearchResult, originalWidget: Widget) {
        val entry = result.entry
        var widget = originalWidget
        searchBar.setText("")
        searchBar.unfocus()
        sectionSearch?.let {
            it.update("", SearchIndexes.of(module!!))
            it.clearFilters()
        }
        entry.owner?.let { if (!it.isShown()) it.show() }
        val on = pageOf(widget)
        if (on != null && on !== page) showPage(on, false)
        val index = widgets.indexOf(widget)
        val header = if (index >= 0) widgetHeaders[index] else null
        if (header?.isCollapsed == true) header.isCollapsed = false
        if (index >= 0 && !shows(index)) {
            var k = widgetParents[index]
            while (k >= 0 && !shows(k)) k = widgetParents[k]
            if (k >= 0) {
                widget = widgets[k]
            } else {
                k = index - 1
                while (k >= 0) {
                    val before = widgets[k]
                    if (before is HeaderWidget || widgetHeaders[k] !== header) break
                    if (shows(k)) {
                        widget = before
                        break
                    }
                    k--
                }
            }
        }
        var offset = 0f
        var height = -1f
        if (widget is SearchList && entry.kind != SearchEntry.Kind.SETTING && entry.key != null) {
            val at = widget.reveal(entry.key)
            if (at >= 0f) {
                offset = at
                height = widget.revealHeight(entry.key)
            }
        }
        cancelRestore()
        revealWidget = widget
        revealOffset = offset
        revealHeight = height
        revealFrames = 0
        revealStart = ClientClock.nanos()
        pulseWidget = widget
        pulseOffset = offset
        pulseHeight = height
        pulseStart = ClientClock.nanos()
    }

    private fun openFromSearch(page: String?, query: String, entry: SearchEntry?) {
        searchTexts[page] = query
        when (page) {
            "#settings" -> openSettings(false)
            "#presets" -> openPresets()
            else -> showSection(modules.get(page) ?: return)
        }
        searchBar.unfocus()
        highlightNext = entry
    }

    private fun glideToReveal() {
        val widget = revealWidget ?: return
        val height = if (revealHeight > 0f) revealHeight else widget.height()
        val top = widget.y + revealOffset - listY + listBar.scroll
        listBar.target = Math.max(0f, Math.min(listBar.max(), top - Math.max(12f, (listH - height) * 0.3f)))
        revealFrames++
        if (revealFrames > 45 && ClientClock.nanos() - revealStart > 800000000L) revealWidget = null
    }

    private fun drawPulse() {
        val widget = pulseWidget ?: return
        val t = (ClientClock.nanos() - pulseStart).toFloat() / 1.0E9f
        if (t > 1.6f) {
            pulseWidget = null
        } else if (widget.appear > 0.05f) {
            val h = if (pulseHeight > 0f) pulseHeight else widget.height()
            val a = (0.6f + 0.4f * Math.sin(t.toDouble() * 8.0).toFloat()) * (1.0f - Easing.smoothstep(1.0f, 1.6f, t))
            val px = widget.x - 6f
            val py = widget.y + pulseOffset - 3f
            val pw = widget.w + 12f
            val ph = h + 6f
            Ui.roundRect(px, py, pw, ph, 8f, ColorUtil.withAlpha(Theme.ACCENT_FAINT, a))
            Ui.outline(px, py, pw, ph, 8f, 1.3f, ColorUtil.withAlpha(accent, a))
        }
    }

    private fun settingsMatches(): Map<String, SearchResult>? {
        val search = settingsSearch ?: return null
        if (!settingsPage || !search.isActive()) return null
        val matches = HashMap<String, SearchResult>()
        for (result in search.results()) {
            val key = result.entry.key as? String ?: continue
            if (!matches.containsKey(key)) matches[key] = result
        }
        return matches
    }

    private fun settingsPulse(block: String) {
        settingsReveal = block
        settingsRevealStart = ClientClock.nanos()
        settingsRevealY = -1f
    }

    private fun drawInfo() {
        val currentModule = module!!
        if (currentModule.hasPreview()) return
        val info = currentModule.previewInfo ?: return
        val w = Ui.width(info, 7.4f)
        Ui.text(info, panelX + panelW - 18f - w, panelY + panelH - 13f, 7.4f, Theme.TEXT_MUTED)
    }

    private fun drawPreview(dt: Float) {
        val currentModule = module!!
        if (!currentModule.hasPreview()) return
        val bx = previewX
        val by = previewY
        val bw = previewW
        val bh = previewH
        val r = if (Theme.GLASS) 14f else 11f
        val glassStage = Theme.GLASS && GlassRenderer.drawGlass(bx, by, bw, bh, r,
            ColorUtil.withAlpha(ColorUtil.lerp(-16447733, Theme.GLASS_TINT or 0xFF000000.toInt(), 0.35f), 0.68f),
            ColorUtil.withAlpha(Theme.GLASS_RIM, 0.6f), 12f, 5f, Ui.alpha())
        if (!glassStage) Ui.roundRect(bx, by, bw, bh, r, Theme.PREVIEW_STAGE)
        Ui.gradientV(bx, by, bw, bh, r, ColorUtil.withAlpha(accent, 0.08f), 0)
        if (!glassStage) Ui.outline(bx, by, bw, bh, r, 0.8f, Theme.DIVIDER)
        Ui.pushScissor(bx + 1f, by + 1f, bw - 2f, bh - 2f)
        preview.render(currentModule, bx + 1f, by + 1f, bw - 2f, bh - 2f, dt)
        Ui.popScissor()
        setupState()
        val testLeft = drawPreviewTests(bx, by, bw, dt)
        val info = currentModule.previewInfo
        if (info != null && bx + 10f + Ui.width(info, 7.6f) < testLeft - 6f) {
            Ui.text(info, bx + 10f, by + 9f, 7.6f, -6050627)
        }
        val label = currentModule.previewLabel
        Ui.gradientV(bx, by + bh - 50f, bw, 50f, r, 0, 0x66000000)
        Ui.textBold(Ui.ellipsize(label, 12f, bw - 24f, true), bx + 12f, by + bh - 38f, 12f, -920584)
        Ui.text("Drag to rotate \u00b7 click to replay", bx + 12f, by + bh - 20f, 7.8f, -6050627)
    }

    private fun drawPreviewTests(bx: Float, by: Float, bw: Float, dt: Float): Float {
        val currentModule = module!!
        val tests = currentModule.previewTests
        previewTestCount = 0
        val right = bx + bw - 8f
        if (tests == null) return right
        val h = 16f
        val size = 7.6f
        val count = minOf(tests.size, previewTests.size)
        var letters = 0f
        for (i in 0 until count) letters += Ui.width(tests[i], size)
        val tight = letters + count * 16f + (count - 1) * 5f > bw - 16f
        val pad = if (tight) 5f else 8f
        val gap = if (tight) 3f else 5f
        var x = right
        for (i in count - 1 downTo 0) {
            val w = Ui.width(tests[i], size) + pad * 2f
            val y = by + 7f
            x -= w
            val over = inside(mouseX, mouseY, x, y, w, h)
            previewTestHover[i] = Easing.approach(previewTestHover[i], if (over) 1f else 0f, 16f, dt)
            val e = previewTestHover[i]
            Ui.registerControl(x, y, w, h, "preview test " + tests[i])
            Ui.roundRect(x, y, w, h, h / 2f, ColorUtil.lerp(-1945498606, Theme.ACCENT_SOFT_HOVER, e))
            if (e > 0.5f) {
                Ui.accentOutline(x, y, w, h, h / 2f, 1f, accent)
            } else {
                Ui.outline(x, y, w, h, h / 2f, 0.8f, 0x33FFFFFF)
            }
            Ui.textMiddle(tests[i], x + pad, y + h / 2f, size, -920584, false)
            if (over) currentModule.getPreviewTestTooltip(i)?.let { frameTooltip = it }
            previewTests[previewTestCount++] = floatArrayOf(x, y, w, h, i.toFloat())
            x -= gap
        }
        return x + gap
    }

    private fun select(m: Module) {
        select(m, true)
    }

    private fun select(m: Module, restart: Boolean) {
        dropFocus()
        if (module != null && modulePage()) rememberScroll()
        module = m
        if (sectionSearch != null) {
            sectionSearch!!.clearFilters()
            sectionSearch = null
        }

        widgets.clear()
        widgetHeaders.clear()
        widgetPages.clear()
        widgetDepths.clear()
        widgetParents.clear()
        widgetOf.clear()
        settingOf.clear()
        headerGroups.clear()
        chipHover.clear()
        revealWidget = null
        pulseWidget = null
        jumpPick = null
        jumpTarget = null
        jumpPage = null
        splitFor = null
        lastListTop = Float.NaN
        anchorWidth = -1.0f
        active = null
        listBar.jumpTo(0.0f)
        tabRow.reset()
        tabSlideX = 0.0f
        sideways = false
        addRow(NoticeWidget(m), null, null, 0, -1)
        val selectedLayout = SectionLayouts.of(m)
        layout = selectedLayout
        groupOfSetting.clear()
        for (entry in selectedLayout.allEntries()) {
            val setting = entry.setting ?: continue
            groupOfSetting[setting] = entry.group()!!
        }
        val id = m.id
        if (firstTimeShown() && MenuMemory.hintDue(id)) {
            val hint = HintWidget(HINT, { MenuMemory.hintDue(id) }, {
                MenuMemory.hintDone(id)
                ModSounds.gui(Sfx.CLICK)
            })
            addRow(hint, null, if (selectedLayout.tabbed()) null else selectedLayout.sectionPage(), 0, -1)
        }
        topRows = widgets.size

        val rowOf = IdentityHashMap<Setting, Int>()
        val pinnedOn = IdentityHashMap<LayoutPage, MutableList<List<LayoutEntry>>>()
        val moved = IdentityHashMap<Setting, Boolean>()
        for (tree in pinnedTrees(m)) {
            val home = tree[0].page()!!.tabPage() ?: selectedLayout.sectionPage()
            val onPage = pinnedOn.getOrPut(home) { ArrayList() }
            onPage.add(tree)
            for (entry in tree) moved[entry.setting!!] = true
        }
        for (p in selectedLayout.pages) {
            val pinned = pinnedOn[p]
            if (pinned != null) {
                val members = ArrayList<Setting>()
                for (tree in pinned) {
                    for (entry in tree) members.add(entry.setting!!)
                }
                val header = HeaderWidget("Pinned", members, id + ":pinned" + if (p.isSection()) "" else ":" + p.key, true, false)
                addRow(header, null, p, 0, -1)
                for (tree in pinned) {
                    val root = tree[0]
                    val base = root.depth
                    for (entry in tree) {
                        val setting = entry.setting!!
                        val widget = rowWidget(m, setting)!!
                        widgetOf[setting] = widget
                        settingOf[widget] = setting
                        val parent = if (entry === root) null else entry.parent?.let { rowOf[it] }
                        rowOf[setting] = widgets.size
                        addRow(widget, header, p, entry.depth - base, parent ?: -1)
                    }
                }
            }
            if (p.style != null) addRow(startingLook(p), null, p, 0, -1)
            val ownLooks = if (p === selectedLayout.sectionPage()) m.startingLooks() else null
            val lookAfter = ownLooks?.after()
            var lookPlaced = false
            for (group in p.groups) {
                val header = if (group.hasHeader()) {
                    val members = group.members().toMutableList()
                    for (k in members.indices.reversed()) {
                        if (moved.containsKey(members[k])) members.removeAt(k)
                    }
                    HeaderWidget(group.title, members, group.foldKey(id), true, group.collapsedByDefault()).also {
                        if (group.showsCount()) it.countInTitle()
                        if (group.slot == Slot.OPTIONS) it.styleInTitle()
                        headerGroups[it] = group
                        addRow(it, null, p, 0, -1)
                    }
                } else null
                for (entry in group.entries) {
                    val setting = entry.setting
                    if (setting != null && moved.containsKey(setting)) continue
                    val target = entry.link
                    val widget = if (target != null) {
                        PageLinkWidget(target) { showPage(target, true) }
                    } else {
                        val rowSetting = setting!!
                        val made = rowWidget(m, rowSetting)!!
                        widgetOf[rowSetting] = made
                        settingOf[made] = rowSetting
                        rowOf[rowSetting] = widgets.size
                        made
                    }
                    val parent = entry.parent?.let { rowOf[it] }
                    addRow(widget, header, p, entry.depth, parent ?: -1)
                    if (group.slot == Slot.MAIN && lookAfter != null && !lookPlaced && setting != null && lookAfter == setting.id) {
                        addRow(startingLook(p), header, p, 0, -1)
                        lookPlaced = true
                    }
                }
                if (group.slot == Slot.MAIN && p === selectedLayout.sectionPage() && !lookPlaced) {
                    addRow(startingLook(p), header, p, 0, -1)
                    lookPlaced = true
                }
            }
        }

        val n = widgets.size
        rowOpen = BooleanArray(n)
        arrowTurn = FloatArray(n)
        val counts = IntArray(n)
        for (i in 0 until n) {
            val parent = widgetParents[i]
            if (parent >= 0) counts[parent]++
        }
        rowChildren = Array(n) { i ->
            IntArray(counts[i]).also { counts[i] = 0 }
        }
        for (i in 0 until n) {
            val parent = widgetParents[i]
            if (parent >= 0) {
                val pos = counts[parent]++
                rowChildren[parent][pos] = i
            }
        }
        for (i in 0 until n) {
            val setting = settingOf[widgets[i]]
            rowOpen[i] = rowChildren[i].isNotEmpty() && setting != null && MenuMemory.optionsOpen(id + ":" + setting.id)
            arrowTurn[i] = if (rowOpen[i]) 1.0f else 0.0f
        }
        val key = MenuMemory.subPage(id)
        val remembered = if (key == null) null else selectedLayout.page(key)
        var current = remembered ?: selectedLayout.sectionPage()
        page = current
        if (selectedLayout.tabbed() && current.isSection()) {
            val open = m.tabs?.let { selectedLayout.stylePage(it.current()) }
            current = open ?: selectedLayout.firstPage()
            page = current
        }
        val style = current.style
        if (style != null && !style.isShown()) style.show()
        val tabOf = page!!.tabPage()
        if (tabOf != null && !tabOf.tab!!.isShown()) tabOf.tab!!.show()
        listRestore = MenuMemory.scroll(scrollKey())
        restoreFrames = 0
        if (restart) m.restartPreview()
    }

    private fun drawSettingsButton(dt: Float, icons: Boolean) {
        val x = settingsX
        val y = settingsY
        val w = settingsW
        val h = setH
        val over = barDrag == null && inside(mouseX, mouseY, x, y, w, h)
        settingsHover = Easing.approach(settingsHover, if (over) 1.0f else 0.0f, 16.0f, dt)
        Ui.registerControl(x, y, w, h, "Settings")
        if (icons) {
            Ui.rect(panelX + sideW * 0.25f, presetsY - h - 10.0f, sideW * 0.5f, 0.8f, Theme.DIVIDER)
        } else {
            Ui.rect(x + 4.0f, y - (if (Density.compact()) 6.0f else 10.0f), sideW - 28.0f, 0.8f, Theme.DIVIDER)
        }
        val rr = if (icons) h / 2.6f else 8.0f
        val lit = settingsPage && !globalPage
        if (lit) {
            Ui.roundRect(x, y, w, h, rr, Theme.ACCENT_SOFT)
            Ui.roundRect(if (icons) x - 6.0f else x, y + h * 0.28f, if (icons) 2.5f else 3.0f, h * 0.44f, 1.5f, accent)
        } else if (settingsHover > 0.01f) {
            Ui.roundRect(x, y, w, h, rr, ColorUtil.mulAlpha(Theme.SURFACE_HOVER, settingsHover))
        }
        val iconColor = if (lit) accent else ColorUtil.lerp(Theme.TEXT_DIM, Theme.TEXT, settingsHover)
        val angle = (ClientClock.seconds() * 0.6 * settingsHover.toDouble()).toFloat()
        if (icons) {
            gear(x + w / 2.0f, y + h / 2.0f, h * 0.16f, iconColor, angle)
            if (over && !lit) frameTooltip = "Settings: global color, menu key (" + menuKeyName() + ") and theme"
            drawMoveButton(dt, presetsX, presetsY - h - 3.0f, h, Math.min(12.0f, h * 0.5f), false)
            return
        }
        gear(x + 17.0f, y + h / 2.0f, Math.min(4.6f, h * 0.16f), iconColor, angle)
        val ts = navText()
        Ui.textMiddle("Settings", x + 29.0f, y + h / 2.0f, ts, if (lit) Theme.TEXT else Theme.TEXT_DIM, lit)
        val key = Ui.ellipsize(menuKeyName(), 7.6f, w - 84.0f, true)
        Ui.textMiddle(key, x + w - 8.0f - Ui.widthBold(key, 7.6f), y + h / 2.0f, 7.6f, Theme.TEXT_MUTED, true)
        Ui.text("/zywl  \u00b7  " + Core.VERSION, panelX + 20.0f, y + h + 8.0f, if (Density.compact()) 7.6f else 8.0f, Theme.TEXT_MUTED)
        drawMoveButton(dt, presetsX + (h - 14.0f) / 2.0f, y + h + 5.0f, 14.0f, 9.24f, false)
        if (over && !lit) frameTooltip = "Global color, menu key and theme"
    }

    private fun drawPresetsButton(dt: Float, icons: Boolean) {
        val x = presetsX
        val y = presetsY
        val s = setH
        val over = barDrag == null && inside(mouseX, mouseY, x, y, s, s)
        presetsHover = Easing.approach(presetsHover, if (over) 1.0f else 0.0f, 16.0f, dt)
        Ui.registerControl(x, y, s, s, "Presets")
        val rr = if (icons) s / 2.6f else 8.0f
        val lit = presetsPage && !globalPage
        if (lit) {
            Ui.roundRect(x, y, s, s, rr, Theme.ACCENT_SOFT)
            if (icons) Ui.roundRect(x - 6.0f, y + s * 0.28f, 2.5f, s * 0.44f, 1.5f, accent)
        } else if (presetsHover > 0.01f) {
            Ui.roundRect(x, y, s, s, rr, ColorUtil.mulAlpha(Theme.SURFACE_HOVER, presetsHover))
        }
        val color = if (lit) accent else ColorUtil.lerp(Theme.TEXT_DIM, Theme.TEXT, presetsHover)
        layers(x + s / 2.0f, y + s / 2.0f, color, presetsHover)
        if (over && !lit) frameTooltip = "Presets: save and load all your settings"
    }

    private fun drawGlobalPage(dt: Float) {
        val areaW = settingsAreaW()
        val free = barDrag == null || barDrag === globalSearch.bar()
        globalSearch.render(listX, listY, areaW, listH, if (free) mouseX else -10000.0f, if (free) mouseY else -10000.0f, dt, accent)
        if (frameTooltip == null && inside(mouseX, mouseY, listX - 10.0f, listY, areaW + 20.0f, listH)) {
            frameTooltip = globalSearch.tooltip()
        }
    }

    private fun drawPresetsPage(dt: Float) {
        val areaW = settingsAreaW()
        presetsUi!!.render(listX, listY, areaW, listH, mouseX, mouseY, dt, accent)
        if (frameTooltip == null && inside(mouseX, mouseY, listX - 10.0f, listY, areaW + 20.0f, listH)) {
            frameTooltip = presetsUi!!.tooltip(mouseX, mouseY)
        }
    }

    private fun drawSetAllButton(dt: Float, areaW: Float, y: Float, mx: Float, my: Float) {
        val confirming = System.currentTimeMillis() < setAllConfirmUntil
        val done = ClientClock.millis() < setAllDoneUntil
        val label = if (confirming) "Click again to confirm" else "Set all effects to Global"
        setAllW = Ui.width(label, 9.0f) + 24.0f
        setAllX = listX + areaW - setAllW
        setAllY = y
        val over = inside(mx, my, setAllX, setAllY, setAllW, 22.0f)
        setAllHover = Easing.approach(setAllHover, if (over) 1.0f else 0.0f, 16.0f, dt)
        if (confirming) {
            Ui.roundRect(setAllX, y, setAllW, 22.0f, 11.0f, ColorUtil.lerp(Theme.ACCENT_SOFT, Theme.ACCENT_SOFT_HOVER, setAllHover))
            Ui.accentOutline(setAllX, y, setAllW, 22.0f, 11.0f, 1.0f, accent)
        } else {
            Ui.surface(setAllX, y, setAllW, 22.0f, 11.0f, ColorUtil.lerp(Theme.SURFACE, Theme.SURFACE_HOVER, setAllHover))
        }
        Ui.textMiddle(label, setAllX + 12.0f, y + 11.0f, 9.0f, if (confirming) accent else ColorUtil.lerp(Theme.TEXT_DIM, Theme.TEXT, setAllHover), false)
        val note = when {
            !done -> "Switches every effect color in every section to Global."
            setAllCount == 0 -> "Everything already follows the Global Color."
            else -> setAllCount.toString() + (if (setAllCount == 1) " color now follows" else " colors now follow") + " the Global Color."
        }
        Ui.textMiddle(Ui.ellipsize(note, 8.0f, areaW - setAllW - 16.0f, false), listX, y + 11.0f, 8.0f, if (done) accent else Theme.TEXT_MUTED, false)
        if (over && !confirming) frameTooltip = "Target Aura, Hit Effect, Landing Impact and every future section"
    }

    private fun searchTitle(title: String, x: Float, y: Float, w: Float, r: SearchResult?) {
        sectionHeader(title, x, y, w)
    }

    private fun sectionHeader(title: String, x: Float, y: Float, w: Float) {
        MenuThemeCards.sectionHeader(title, x, y, w, accent)
    }

    private fun drawThemeCard(index: Int, style: Theme.Style, x: Float, y: Float, w: Float, h: Float, selected: Boolean, hover: Float) {
        MenuThemeCards.draw(style, x, y, w, h, selected, hover, accent, mc.theWorld != null, cardPalette, index) { paneTint(it) }
    }

    private fun drawMenuKey(dt: Float) {
        val over = inside(mouseX, mouseY, keyX, keyY, keyW, 22.0f)
        keyHover = Easing.approach(keyHover, if (over) 1.0f else 0.0f, 16.0f, dt)
        keyListen = Easing.approach(keyListen, if (listeningForKey) 1.0f else 0.0f, 14.0f, dt)
        val bg = ColorUtil.lerp(ColorUtil.lerp(Theme.SURFACE, Theme.SURFACE_HOVER, keyHover), Theme.ACCENT_SOFT, keyListen)
        Ui.surface(keyX, keyY, keyW, 22.0f, 8.0f, bg)
        if (listeningForKey) {
            val pulse = 0.5f + 0.5f * Math.sin(ClientClock.seconds() * 6.0).toFloat()
            Ui.outline(keyX, keyY, keyW, 22.0f, 8.0f, 1.0f, ColorUtil.withAlpha(accent, 0.45f + 0.5f * pulse))
            val wait = "Press a key\u2026"
            Ui.textMiddleHeavy(wait, keyX + (keyW - Ui.widthHeavy(wait, 9.2f)) / 2.0f, keyY + 11.0f, 9.2f, accent or 0xFF000000.toInt())
        } else {
            if (!Theme.GLASS) {
                Ui.outline(keyX, keyY, keyW, 22.0f, 8.0f, 0.9f, ColorUtil.lerp(Theme.OUTLINE, Theme.OUTLINE_HOVER, keyHover))
            }
            Ui.textMiddle(Ui.ellipsize(menuKeyName(), 10.0f, keyW - 64.0f, true), keyX + 11.0f, keyY + 11.0f, 10.0f, Theme.TEXT, true)
            val change = "Change"
            Ui.textMiddle(change, keyX + keyW - 11.0f - Ui.width(change, 8.0f), keyY + 11.0f, 8.0f, ColorUtil.lerp(Theme.TEXT_MUTED, accent, keyHover), false)
            if (over) frameTooltip = "Click, then press the key that should open this menu"
        }
        val ly = keyY + 22.0f + 6.0f
        val conflict = if (listeningForKey) null else menuKeyConflict()
        var noteColor = Theme.TEXT_MUTED
        val note = when {
            listeningForKey -> "Esc to cancel"
            conflict != null -> {
                noteColor = Theme.DANGER
                Ui.ellipsize("Also used by " + conflict, 8.0f, keyW, false)
            }
            else -> "or type /zywl"
        }
        Ui.text(note, keyX + keyW - Ui.width(note, 8.0f), ly, 8.0f, noteColor)
    }

    private fun menuKeyConflict(): String? {
        val menu = Keybinds.openMenu ?: return null
        if (menu.keyCode == 0) return null
        val code = menu.keyCode
        for (binding in mc.gameSettings.keyBindings) {
            if (binding === menu || binding.keyCode != code) continue
            return I18n.format(binding.keyDescription)
        }
        return null
    }

    private fun setMenuKey(keyCode: Int) {
        val menu = Keybinds.openMenu ?: return
        mc.gameSettings.setOptionKeyBinding(menu, keyCode)
        KeyBinding.resetKeyBindingArrayAndHash()
    }

    private fun drawSettingsPage(dt: Float) {
        val areaW = settingsAreaW()
        val mouseIn = inside(mouseX, mouseY, listX - 10f, listY, areaW + 20f, listH) && barDrag == null
        val mx = if (mouseIn || active != null) mouseX else -10000f
        val my = if (mouseIn || active != null) mouseY else -10000f
        val match = settingsMatches()
        fun show(key: String): Boolean = match == null || match.containsKey(key)
        Ui.pushScissor(listX - 10f, listY, areaW + 20f, listH)
        val top = listY - settingsBar.scroll
        var y = top
        var pulseY = -1f
        var pulseH = 0f
        val global = show("global")
        val setAll = show("setall")
        globalWidget.y = -10000f
        setAllY = -10000f
        if (global || setAll) {
            searchTitle("GLOBAL COLOR", listX, y, areaW, match?.let { first(it, "global", "setall") })
            y += 24f
            if (global) {
                Ui.text("Every color set to Global follows this one, live, in every section.", listX, y, 8.4f, Theme.TEXT_DIM)
                globalWidget.x = listX
                y += 14f
                globalWidget.y = y
                globalWidget.w = areaW
                globalWidget.render(mx, my, dt, accent)
                if (settingsReveal == "global") {
                    pulseY = y
                    pulseH = globalWidget.height()
                }
                y += globalWidget.height() + 8f
            }
            if (setAll) {
                drawSetAllButton(dt, areaW, y, mx, my)
                if (settingsReveal == "setall") {
                    pulseY = y
                    pulseH = 22f
                }
                y += 22f
            }
            y += 22f
        }
        keyY = -10000f
        if (show("key")) {
            searchTitle("MENU KEY", listX, y, areaW, match?.get("key"))
            keyX = listX + areaW - keyW
            keyY = y + 34f
            Ui.textMiddle("Open this menu", listX, keyY + 11f - 6f, 10f, Theme.TEXT, false)
            Ui.textMiddle("Click the key, then press the new one.", listX, keyY + 11f + 7f, 8f, Theme.TEXT_DIM, false)
            drawMenuKey(dt)
            if (settingsReveal == "key") {
                pulseY = keyY
                pulseH = 22f
            }
            y += 84f
        }
        viewThemeY = -10000f
        sidebarY = -10000f
        scaleY = -10000f
        scaleWidget.y = -10000f
        fullScreenWidget.y = -10000f
        sizeResetY = -10000f
        val showTheme = show("viewTheme")
        val showSidebar = show("sidebar")
        val showScale = show("guiScale")
        val showPanel = show("panel")
        val showGuide = show("guide")
        guideButtonY = -10000f
        if (showTheme || showSidebar || showScale || showPanel || showGuide) {
            searchTitle("INTERFACE", listX, y, areaW, match?.let { first(it, "viewTheme", "sidebar", "guiScale", "panel", "guide") })
            y += 30f
            val cw = Math.min(300f, areaW * 0.62f)
            if (showTheme) {
                viewThemeX = listX + areaW - cw
                viewThemeW = cw
                viewThemeY = y
                Ui.textMiddle("View theme", listX, y + 10f - 6f, 10f, Theme.TEXT, false)
                Ui.textMiddle(Ui.ellipsize(MenuPrefs.VIEW_THEME.get().description(), 8f, viewThemeX - listX - 12f, false),
                    listX, y + 10f + 7f, 8f, Theme.TEXT_DIM, false)
                val modes = Density.Mode.values()
                val labels = Array(modes.size) { modes[it].displayName() }
                viewThemeControl.render(viewThemeX, y, cw, 20f, labels, MenuPrefs.VIEW_THEME.get().ordinal, mx, my, dt, accent)
                if (settingsReveal == "viewTheme") {
                    pulseY = y
                    pulseH = 22f
                }
                if (inside(mx, my, viewThemeX, y, cw, 20f)) {
                    val k = Segmented.hit(viewThemeX, y, cw, 20f, labels.size, mx, my)
                    if (k >= 0 && frameTooltip == null) frameTooltip = modes[k].description()
                }
                y += 34f
            }
            if (showSidebar) {
                sidebarX = listX + areaW - cw
                sidebarW = cw
                sidebarY = y
                val style = MenuPrefs.SIDEBAR.get()
                Ui.textMiddle("Sidebar", listX, y + 10f - 6f, 10f, Theme.TEXT, false)
                val note = if (style == MenuPrefs.SidebarStyle.FULL && sideMode == MenuPrefs.SidebarStyle.ICONS)
                    "Icons only for now: the menu is narrow" else style.description()
                Ui.textMiddle(Ui.ellipsize(note, 8f, sidebarX - listX - 12f, false),
                    listX, y + 10f + 7f, 8f, Theme.TEXT_DIM, false)
                val styles = MenuPrefs.SidebarStyle.values()
                val labels = Array(styles.size) { styles[it].displayName() }
                sidebarControl.render(sidebarX, y, cw, 20f, labels, style.ordinal, mx, my, dt, accent)
                if (settingsReveal == "sidebar") {
                    pulseY = y
                    pulseH = 22f
                }
                if (inside(mx, my, sidebarX, y, cw, 20f)) {
                    val k = Segmented.hit(sidebarX, y, cw, 20f, labels.size, mx, my)
                    if (k >= 0 && frameTooltip == null) frameTooltip = styles[k].description()
                }
                y += 34f
            }
            if (showScale) {
                val sw = Math.min(380f, areaW * 0.72f)
                scaleX = listX + areaW - sw
                scaleW = sw
                scaleY = y
                val auto = MenuPrefs.GUI_SCALE_AUTO.get()
                val pct = MenuPrefs.GUI_SCALE.getInt()
                val steps = MenuPrefs.SCALE_STEPS
                val labels = Array(steps.size + 1) { if (it == 0) "Auto" else "${steps[it - 1]}%" }
                var sel = if (auto) 0 else -1
                for (i in steps.indices) if (!auto && steps[i] == pct) sel = i + 1
                Ui.textMiddle("GUI scale", listX, y + 10f - 6f, 10f, Theme.TEXT, false)
                val eff = scalePercent()
                val note = when {
                    auto -> "Auto: $eff % in this window"
                    eff != pct -> "$eff % (the most this window fits)"
                    else -> "Ctrl+scroll zooms, Ctrl+0: Auto"
                }
                Ui.textMiddle(Ui.ellipsize(note, 8f, scaleX - listX - 12f, false),
                    listX, y + 10f + 7f, 8f, Theme.TEXT_DIM, false)
                scaleControl.render(scaleX, y, sw, 20f, labels, sel, mx, my, dt, accent)
                if (settingsReveal == "guiScale") {
                    pulseY = y
                    pulseH = 28f + scaleWidget.height()
                }
                if (inside(mx, my, scaleX, y, sw, 20f) && frameTooltip == null) {
                    val k = Segmented.hit(scaleX, y, sw, 20f, labels.size, mx, my)
                    frameTooltip = when {
                        k == 0 -> "A size that fits the window (Ctrl+0)"
                        k > 0 -> "The menu at ${labels[k]} of its size in a 1080p window"
                        else -> null
                    }
                }
                syncScaleDraft()
                scaleWidget.x = listX
                y += 28f
                scaleWidget.y = y
                scaleWidget.w = areaW
                scaleWidget.render(mx, my, dt, accent)
                y += scaleWidget.height() + 10f
            }
            if (showPanel) {
                fullScreenWidget.x = listX
                fullScreenWidget.y = y
                fullScreenWidget.w = areaW
                fullScreenWidget.render(mx, my, dt, accent)
                if (settingsReveal == "panel") {
                    pulseY = y
                    pulseH = fullScreenWidget.height()
                }
                val custom = MenuPrefs.PANEL_W.getInt() > 0 || MenuPrefs.PANEL_H.getInt() > 0
                val hint = when {
                    MenuPrefs.FULL_SCREEN.get() -> "The menu fills the window. Drag its bottom-right corner to give it a size of its own."
                    custom -> "Its own size: ${Math.round(panelW)} \u00d7 ${Math.round(panelH)}. Drag its bottom-right corner, double-click it for the usual size."
                    MenuPrefs.PANEL_X.getInt() != 0 || MenuPrefs.PANEL_Y.getInt() != 0 ->
                        "Drag its bottom-right corner to resize it. Double-click the four-arrow button to center it again."
                    else -> "Drag its bottom-right corner to resize it, or move it anywhere with the four-arrow button."
                }
                val hintRoom = areaW - if (custom) 90f else 0f
                y += fullScreenWidget.height() + 2f
                Ui.textMiddle(Ui.ellipsize(hint, 8f, hintRoom, false), listX, y + 9f, 8f, Theme.TEXT_DIM, false)
                if (custom) {
                    val label = "Usual size"
                    sizeResetW = Ui.width(label, 8.4f) + 20f
                    sizeResetX = listX + areaW - sizeResetW
                    sizeResetY = y
                    val over = inside(mx, my, sizeResetX, y, sizeResetW, 18f)
                    sizeResetHover = Easing.approach(sizeResetHover, if (over) 1f else 0f, 16f, dt)
                    Ui.surface(sizeResetX, y, sizeResetW, 18f, 9f, ColorUtil.lerp(Theme.SURFACE, Theme.SURFACE_HOVER, sizeResetHover))
                    Ui.textMiddle(label, sizeResetX + 10f, y + 9f, 8.4f, ColorUtil.lerp(Theme.TEXT_DIM, Theme.TEXT, sizeResetHover), false)
                    if (over) frameTooltip = "Back to the menu's usual size (or double-click its corner)"
                }
                y += 24f
            }
            if (showGuide) {
                Ui.textMiddle("Welcome guide", listX, y + 10f - 6f, 10f, Theme.TEXT, false)
                Ui.textMiddle("Four short steps: the look, the size, your effects, where things are.", listX, y + 10f + 7f, 8f, Theme.TEXT_DIM, false)
                val label = if (guide != null) "Showing" else "Show again"
                guideButtonW = Ui.width(label, 8.6f) + 22f
                guideButtonX = listX + areaW - guideButtonW
                guideButtonY = y + 1f
                val over = guide == null && inside(mx, my, guideButtonX, guideButtonY, guideButtonW, 20f)
                guideButtonHover = Easing.approach(guideButtonHover, if (over) 1f else 0f, 16f, dt)
                Ui.surface(guideButtonX, guideButtonY, guideButtonW, 20f, 10f, ColorUtil.lerp(Theme.SURFACE, Theme.SURFACE_HOVER, guideButtonHover))
                Ui.outline(guideButtonX, guideButtonY, guideButtonW, 20f, 10f, 0.9f, ColorUtil.lerp(Theme.ACCENT_LINE, Theme.ACCENT, guideButtonHover))
                Ui.textMiddle(label, guideButtonX + 11f, guideButtonY + 10f, 8.6f,
                    if (guide != null) Theme.TEXT_MUTED else ColorUtil.lerp(Theme.TEXT_DIM, Theme.TEXT, guideButtonHover), false)
                if (settingsReveal == "guide") {
                    pulseY = y
                    pulseH = 22f
                }
                y += 34f
            }
            y += 16f
        }
        flashWidget.y = -10000f
        if (show("flash")) {
            searchTitle("ACCESSIBILITY", listX, y, areaW, match?.get("flash"))
            flashWidget.x = listX
            y += 30f
            flashWidget.y = y
            flashWidget.w = areaW
            flashWidget.render(mx, my, dt, accent)
            Ui.text("No effect flashes the screen (Kill Effects' screen pulse stays off).", listX, y + flashWidget.height() + 1f, 8f, Theme.TEXT_MUTED)
            if (settingsReveal == "flash") {
                pulseY = y
                pulseH = flashWidget.height()
            }
            y += flashWidget.height() + 26f
        }
        val soundKeys = match?.keys?.filterTo(HashSet()) { it.startsWith("sound:") }
        if (soundKeys == null || soundKeys.isNotEmpty()) {
            searchTitle("SOUNDS", listX, y, areaW, null)
            y += 30f
            val h = soundsBlock.render(listX, y, areaW, soundKeys, mx, my, dt, accent)
            if (settingsReveal?.startsWith("sound:") == true) {
                pulseY = y
                pulseH = h
            }
            y += h + 20f
        }
        val current = Core.instance!!.theme.get()
        val styles = Theme.Style.values()
        var shown = 0
        for (i in styles.indices) {
            cardX[i] = -10000f
            cardY[i] = -10000f
            if (show("theme:" + styles[i].name)) ++shown
        }
        if (shown > 0) {
            searchTitle("THEME", listX, y, areaW, null)
            var slot = 0
            for (i in styles.indices) {
                val style = styles[i]
                val filter = "theme:" + style.name
                if (match != null && match[filter] == null) continue
                cardX[i] = listX + (slot % 2) * (cardW + 10f)
                cardY[i] = y + 28f + (slot / 2) * (cardH + 10f)
                ++slot
                val over = inside(mx, my, cardX[i], cardY[i], cardW, cardH)
                cardHover[i] = Easing.approach(cardHover[i], if (over) 1f else 0f, 16f, dt)
                drawThemeCard(i, style, cardX[i], cardY[i], cardW, cardH, style == current, cardHover[i])
                if (filter == settingsReveal) {
                    pulseY = cardY[i]
                    pulseH = cardH
                }
            }
            y += 28f + ((shown + 1) / 2) * (cardH + 10f)
        }
        val search = settingsSearch
        if (search?.isActive() == true) {
            y += search.drawRows(listX, y, areaW, listY, listY + listH, mx, my, active, dt, accent)
        }
        if (settingsReveal != null) {
            val t = (ClientClock.nanos() - settingsRevealStart).toFloat() / 1.0E9f
            if (t > 1.6f) {
                settingsReveal = null
            } else if (pulseH > 0f) {
                val a = (0.6f + 0.4f * Math.sin(t.toDouble() * 8.0).toFloat()) * (1f - Easing.smoothstep(1f, 1.6f, t))
                Ui.roundRect(listX - 6f, pulseY - 3f, areaW + 12f, pulseH + 6f, 8f, ColorUtil.withAlpha(Theme.ACCENT_FAINT, a))
                Ui.outline(listX - 6f, pulseY - 3f, areaW + 12f, pulseH + 6f, 8f, 1.3f, ColorUtil.withAlpha(accent, a))
                if (t < 0.5f) settingsBar.reveal(pulseY - top - 12f, pulseH + 24f)
            }
        }
        Ui.popScissor()
        settingsBar.update(y + settingsBar.scroll - listY, listH, dt)
        if (settingsRestore >= 0f) {
            settingsBar.jumpTo(settingsRestore)
            if (settingsBar.max() + 0.5f >= settingsRestore || ++restoreFrames > 20) settingsRestore = -1f
        }
        settingsBar.draw(listX + areaW + 8f, listY, listH, mouseX, mouseY, dt, accent)
        if (frameTooltip == null && mouseIn && active == null) {
            frameTooltip = globalWidget.tooltip(mouseX, mouseY)
                ?: flashWidget.tooltip(mouseX, mouseY)
                ?: scaleWidget.tooltip(mouseX, mouseY)
                ?: fullScreenWidget.tooltip(mouseX, mouseY)
                ?: soundsBlock.tooltip(mouseX, mouseY)
        }
    }

    private fun drawSidebar(dt: Float) {
        if (sideW < 1f) return
        val r = Theme.PANEL_RADIUS
        if (Theme.GLASS && GlassRenderer.isReady()) {
            val gw = sideW - 10f
            if (gw > 4f) {
                GlassRenderer.drawGlass(panelX + 5f, panelY + 5f, gw, panelH - 10f,
                    Math.min(r - 5f, gw / 2f), paneTint(Theme.GLASS_TINT),
                    ColorUtil.withAlpha(Theme.GLASS_RIM, 0.75f), 14f, 6f, Ui.alpha())
            }
        } else {
            Ui.pushScissor(panelX, panelY, sideW, panelH)
            Ui.roundRect(panelX, panelY, sideW + r * 2f, panelH, r, Theme.SIDEBAR)
            Ui.popScissor()
            Ui.rect(panelX + sideW, panelY + 14f, 0.8f, panelH - 28f, Theme.DIVIDER)
        }
        if (sideMode == MenuPrefs.SidebarStyle.HIDDEN) return
        val icons = sideMode == MenuPrefs.SidebarStyle.ICONS
        Ui.pushScissor(panelX, panelY, sideW, panelH)
        if (icons) {
            val lx = panelX + sideW / 2f - 7f
            val ly = panelY + 24f
            Ui.glow(lx + 7f, ly + 10f, 54f, ColorUtil.withAlpha(accent, 0.6f))
            Ui.circle(lx + 7f, ly + 10f, 5.5f, accent)
            Ui.circle(lx + 7f, ly + 10f, 2.4f, -1)
            brandX = lx
            brandY = ly + 3f
            brandW = 14f
            brandH = 14f
            if (inside(mouseX, mouseY, brandX, brandY, brandW, brandH)) {
                frameTooltip = "Open lucas-lima.xyz"
            }
            drawMagnifier(dt)
        } else {
            drawBrand(dt)
        }
        drawNav(dt, icons)
        drawSettingsButton(dt, icons)
        drawPresetsButton(dt, icons)
        Ui.popScissor()
    }

    private fun drawMoveButton(dt: Float, x: Float, y: Float, s: Float, glyph: Float, header: Boolean) {
        moveBtnX = x
        moveBtnY = y
        moveBtnS = s
        val over = barDrag == null && inside(mouseX, mouseY, x, y, s, s)
        moveBtnHover = Easing.approach(moveBtnHover, if (over && movable) 1f else 0f, 16f, dt)
        Ui.registerControl(x, y, s, s, "Move the menu")
        if (moveMode) {
            Ui.roundRect(x, y, s, s, if (header) s / 2f else s / 2.6f, Theme.ACCENT_SOFT)
        } else if (header) {
            Ui.surface(x, y, s, s, s / 2f, ColorUtil.lerp(Theme.SURFACE, Theme.SURFACE_HOVER, moveBtnHover))
        } else if (moveBtnHover > 0.01f) {
            Ui.roundRect(x, y, s, s, s / 2.6f, ColorUtil.mulAlpha(Theme.SURFACE_HOVER, moveBtnHover))
        }
        val ink = if (moveMode) accent else if (movable) {
            ColorUtil.lerp(Theme.TEXT_DIM, Theme.TEXT, moveBtnHover)
        } else {
            ColorUtil.mulAlpha(Theme.TEXT_DIM, 0.45f)
        }
        MenuIcons.move(x + s / 2f, y + s / 2f, glyph, ink)
        if (over && !moveMode) {
            frameTooltip = when {
                movable -> "Move the menu anywhere (double-click to center it)"
                docked -> "This page keeps the menu at the side so the preview stays in view"
                else -> "Turn off Full Screen in Settings to move the menu"
            }
        }
    }

    private fun drawMoveOverlay() {
        if (!moveMode) return
        Ui.outline(panelX, panelY, panelW, panelH, Theme.PANEL_RADIUS, 1.4f, accent)
        val hint = "Drag the menu anywhere  \u00b7  Esc to finish"
        val size = 8.5f
        val w = Ui.width(hint, size) + 20f
        val h = 17f
        val x = panelX + (panelW - w) / 2f
        val y = panelY + 8f
        Ui.roundRect(x, y, w, h, h / 2f, Theme.SIDEBAR)
        Ui.outline(x, y, w, h, h / 2f, 1f, accent)
        Ui.textMiddle(hint, x + 10f, y + h / 2f, size, Theme.TEXT, false)
    }

    private fun drawBrand(dt: Float) {
        val s = 14f
        val githubX = panelX + sideW - 12f - s
        val discordX = githubX - 3f - s
        val left = panelX + 10f
        val buttons = discordX - 4f - left >= 44f
        val right = if (buttons) discordX - 4f else panelX + sideW - 10f
        val w = Math.min(72f, right - left)
        val h = w / BrandMark.WORD_RATIO
        val center = (left + right) / 2f
        val x = center - w / 2f
        val y = panelY + 23f - h / 2f
        brandX = x
        brandY = y
        brandW = w
        brandH = h
        val over = barDrag == null && inside(mouseX, mouseY, x, y, w, h)
        brandHover = Easing.approach(brandHover, if (over) 1f else 0f, 16f, dt)
        Ui.registerControl(x, y, w, h, "brand")
        Ui.glow(center, y + h / 2f, 86f + 14f * brandHover, ColorUtil.withAlpha(accent, 0.5f + 0.25f * brandHover))
        val color = ColorUtil.lerp(accent, -1, brandHover * 0.35f)
        if (!BrandMark.draw(wordmark, x, y, w, h, color)) {
            Ui.textBold("Julia", x, y + h / 2f - 7f, 14f, color)
        }
        val creditH = 6f
        val creditW = creditH * BrandMark.CREDIT_RATIO
        val creditY = y + h - 1f
        val creditX = center - creditW * BrandMark.CREDIT_INK / 2f
        if (!BrandMark.draw(BrandMark.CREDIT, creditX, creditY, creditW, creditH, Theme.TEXT_DIM)) {
            Ui.text("made by zywl", creditX, creditY, creditH, Theme.TEXT_DIM)
        }
        if (over) frameTooltip = "Open lucas-lima.xyz"
        if (!buttons) return
        brandButtonS = s
        brandButtonY = y + (h - s) / 2f
        brandDiscordX = discordX
        brandGithubX = githubX
        discordHover = brandButton(BrandMark.DISCORD, discordX, discordHover, "Join the Discord", dt)
        githubHover = brandButton(BrandMark.GITHUB, githubX, githubHover, "Open the project on GitHub", dt)
    }

    private fun brandButton(art: BrandMark.Art, x: Float, hover: Float, tip: String, dt: Float): Float {
        val s = brandButtonS
        val y = brandButtonY
        val over = barDrag == null && inside(mouseX, mouseY, x, y, s, s)
        val next = Easing.approach(hover, if (over) 1f else 0f, 16f, dt)
        Ui.registerControl(x, y, s, s, tip)
        Ui.roundRect(x, y, s, s, s / 2.6f, ColorUtil.mulAlpha(Theme.SURFACE_HOVER, 0.55f + 0.45f * next))
        BrandMark.draw(art, x + 2.5f, y + 2.5f, s - 5f, s - 5f, ColorUtil.lerp(Theme.TEXT_DIM, accent, next))
        if (over) frameTooltip = tip
        return next
    }

    private fun brandPressed(mx: Float, my: Float): Boolean {
        val url = when {
            inside(mx, my, brandX, brandY, brandW, brandH) -> BrandMark.SITE_URL
            inside(mx, my, brandDiscordX, brandButtonY, brandButtonS, brandButtonS) -> BrandMark.DISCORD_URL
            inside(mx, my, brandGithubX, brandButtonY, brandButtonS, brandButtonS) -> BrandMark.GITHUB_URL
            else -> return false
        }
        ModSounds.gui(Sfx.CLICK)
        OpenLink.open(url)
        return true
    }

    private fun drawMagnifier(dt: Float) {
        val x = magX
        val y = magY
        val s = magS
        val over = barDrag == null && inside(mouseX, mouseY, x, y, s, s)
        magHover = Easing.approach(magHover, if (over) 1f else 0f, 16f, dt)
        Ui.registerControl(x, y, s, s, "magnifier")
        val rr = s / 2.6f
        if (globalPage) {
            Ui.roundRect(x, y, s, s, rr, Theme.ACCENT_SOFT)
            Ui.roundRect(x - 6f, y + s * 0.28f, 2.5f, s * 0.44f, 1.5f, accent)
        } else if (magHover > 0.01f) {
            Ui.roundRect(x, y, s, s, rr, ColorUtil.mulAlpha(Theme.SURFACE_HOVER, magHover))
        }
        MenuIcons.search(x + s / 2f, y + s / 2f, s * 0.46f,
            if (globalPage) accent else ColorUtil.lerp(Theme.TEXT_DIM, Theme.TEXT, magHover))
        if (over && !globalPage) frameTooltip = "Search every section (Ctrl+Shift+F)"
    }

    private fun dotAnim(m: Module): FloatArray {
        var a = dotAnim[m]
        if (a == null) {
            a = FloatArray(1)
            dotAnim[m] = a
        }
        return a
    }

    private fun navDotAt(e: NavEntry, y: Float): FloatArray {
        if (sideMode == MenuPrefs.SidebarStyle.ICONS) {
            val x = navIconX(e.h)
            return floatArrayOf(x + e.h - 4f, y + 4f)
        }
        return floatArrayOf(panelX + 10f + navRowW() - 12f, y + e.h / 2f)
    }

    private fun onNavDot(e: NavEntry, mx: Float, my: Float): Boolean {
        if (e.module == null) return false
        val y = navTop - navBar.scroll + e.y
        val d = navDotAt(e, y)
        if (sideMode == MenuPrefs.SidebarStyle.ICONS) {
            return Math.abs(mx - d[0]) <= 4.5f && Math.abs(my - d[1]) <= 4.5f
        }
        return Math.abs(mx - d[0]) <= 8f && my >= y && my < y + e.h
    }

    private fun dotsArea(): FloatArray? {
        if (sideMode == MenuPrefs.SidebarStyle.HIDDEN) {
            return floatArrayOf(hdrSectionsX, hdrIconY, buttonH, buttonH)
        }
        var top = Float.MAX_VALUE
        var bottom = -Float.MAX_VALUE
        var x = 0f
        for (e in navEntries) {
            if (e.module == null) continue
            val y = navTop - navBar.scroll + e.y
            if (y + e.h < navTop || y > navTop + navH) continue
            val d = navDotAt(e, y)
            x = d[0]
            top = Math.min(top, d[1])
            bottom = Math.max(bottom, d[1])
        }
        if (top > bottom) return null
        return floatArrayOf(x - 6f, top - 6f, 12f, bottom - top + 12f)
    }

    private fun drawNav(dt: Float, icons: Boolean) {
        navBar.update(navContent, navH, dt)
        val shown = if (modulePage()) module else null
        val resized = Math.abs(navH - navShownH) > 0.5f
        if (shown !== navShown || !navPlaced || resized) {
            navShown = shown
            navShownH = navH
            val e = navEntryOf(shown)
            if (e != null) {
                val room = Math.min(22f, Math.max(0f, (navH - e.h) / 2f))
                navBar.reveal(e.y - room, e.h + room * 2f)
                if (!navPlaced || resized) navBar.jumpTo(navBar.target)
            }
            navPlaced = true
        }
        val fadeTop = Math.min(22f, navBar.scroll)
        val fadeBottom = Math.min(22f, navBar.max() - navBar.scroll)
        val mouseIn = barDrag == null && inside(mouseX, mouseY, panelX, navTop, sideW, navH)
        Ui.pushScissor(panelX, navTop, sideW, navH)
        Ui.pushFadeV(navTop, fadeTop, navTop + navH, fadeBottom)
        for (e in navEntries) {
            val y = navTop - navBar.scroll + e.y
            val a = navAnim(e)
            val over = mouseIn && navHit(e, y, mouseX, mouseY)
            val overDot = over && onNavDot(e, mouseX, mouseY)
            a[0] = Easing.approach(a[0], if (over && !overDot) 1f else 0f, 16f, dt)
            val m = e.module
            if (m != null) {
                val d = dotAnim(m)
                d[0] = Easing.approach(d[0], if (overDot) 1f else 0f, 18f, dt)
            }
            if (y + e.h < navTop - 10f || y > navTop + navH + 10f) continue
            if (m == null) {
                drawNavCategory(e, y, icons, a, over, dt)
            } else if (icons) {
                drawNavIcon(e, y, a[0], over && !overDot)
            } else {
                drawNavRow(e, y, a[0])
            }
            if (!overDot) continue
            frameTooltip = "Turn " + m!!.name + if (m.isEnabled) " off" else " on"
        }
        Ui.popFadeV()
        Ui.popScissor()
        val barMouse = barDrag == null || barDrag === navBar
        navBar.draw(navBarX(), navTop, navH, if (barMouse) mouseX else -10000f, mouseY, dt, accent)
    }

    private fun navAnim(e: NavEntry): FloatArray {
        val key: Any = e.module ?: ("cat:" + e.category)
        var a = navAnim[key]
        if (a == null) {
            a = floatArrayOf(0f, -1f)
            navAnim[key] = a
        }
        return a
    }

    private fun drawNavRow(e: NavEntry, y: Float, hover: Float) {
        val m = e.module!!
        val eh = e.h
        val ex = panelX + 10f
        val ew = navRowW()
        val sel = m === module && modulePage()
        if (sel) {
            Ui.roundRect(ex, y, ew, eh, 8f, Theme.ACCENT_SOFT)
            Ui.roundRect(ex, y + eh * 0.28f, 3f, eh * 0.44f, 1.5f, accent)
        } else if (hover > 0.01f) {
            Ui.roundRect(ex, y, ew, eh, 8f, ColorUtil.mulAlpha(Theme.SURFACE_HOVER, hover))
        }
        val ts = navText()
        MenuIcons.section(m.id, ex + 15f, y + eh / 2f, Math.min(11f, eh * 0.42f),
            if (sel) accent else ColorUtil.lerp(Theme.TEXT_MUTED, Theme.TEXT_DIM, 0.4f + 0.6f * hover))
        val isNew = !MenuMemory.opened(m.id)
        val pillW = if (isNew) Ui.widthBold("NEW", 5.6f) + 7f else 0f
        val name = Ui.ellipsize(m.name, ts, ew - 50f - (if (isNew) pillW + 5f else 0f), sel)
        Ui.textMiddle(name, ex + 28f, y + eh / 2f, ts, if (sel) Theme.TEXT else Theme.TEXT_DIM, sel)
        if (isNew) {
            val px = ex + 28f + (if (sel) Ui.widthBold(name, ts) else Ui.width(name, ts)) + 5f
            Ui.roundRect(px, y + eh / 2f - 4.5f, pillW, 9f, 4.5f, accent or 0xFF000000.toInt())
            Ui.textMiddle("NEW", px + 3.5f, y + eh / 2f, 5.6f, -1, true)
        }
        val d = navDotAt(e, y)
        navDot(d[0], d[1], m.isEnabled, dotAnim(m)[0], accent, if (Density.compact()) 2.4f else 2.8f)
        Ui.registerControl(ex, y, d[0] - 8f - ex, eh, "sidebar " + m.name)
        Ui.registerControl(d[0] - 8f, y, 16f, eh, "dot " + m.name)
    }

    private fun drawNavIcon(e: NavEntry, y: Float, hover: Float, over: Boolean) {
        val m = e.module!!
        val s = e.h
        val x = navIconX(s)
        val sel = m === module && modulePage()
        val rr = s / 2.6f
        if (sel) {
            Ui.roundRect(x, y, s, s, rr, Theme.ACCENT_SOFT)
            Ui.roundRect(x - 6f, y + s * 0.3f, 2.5f, s * 0.4f, 1.25f, accent)
        } else if (hover > 0.01f) {
            Ui.roundRect(x, y, s, s, rr, ColorUtil.mulAlpha(Theme.SURFACE_HOVER, hover))
        }
        MenuIcons.section(m.id, x + s / 2f, y + s / 2f, s * 0.44f,
            if (sel) accent else ColorUtil.lerp(Theme.TEXT_DIM, Theme.TEXT, hover))
        val d = navDotAt(e, y)
        val dh = dotAnim(m)[0]
        Ui.registerControl(x, y, s, s, "sidebar icon " + m.name)
        if (m.isEnabled || dh > 0.01f) {
            navDot(d[0], d[1], m.isEnabled, dh, accent, 1.9f)
        } else {
            Ui.outline(d[0] - 1.9f, d[1] - 1.9f, 3.8f, 3.8f, 1.9f, 0.7f, ColorUtil.withAlpha(Theme.TEXT_MUTED, 0.8f))
        }
        if (over) {
            val summary = m.summary()
            frameTooltip = m.name + (if (summary != null) "  \u00b7  " + summary else "") +
                (if (m.isEnabled) "" else "  (off)")
        }
    }

    private fun navIconX(s: Float): Float = panelX + (sideW - s) / 2f - (if (navBar.isNeeded) 2f else 0f)

    private fun drawNavCategory(e: NavEntry, y: Float, icons: Boolean, a: FloatArray, over: Boolean, dt: Float) {
        if (icons) {
            if (e.y > 0f) Ui.rect(panelX + sideW * 0.3f, y + e.h / 2f, sideW * 0.4f, 0.8f, Theme.DIVIDER)
            return
        }
        val category = e.category!!
        val folded = categoryFolded(category)
        a[1] = if (a[1] < 0f) {
            if (folded) 0f else 1f
        } else {
            Easing.approach(a[1], if (folded) 0f else 1f, 16f, dt)
        }
        val ex = panelX + 10f
        val ew = navRowW()
        val cy = y + e.h / 2f + 1f
        Ui.registerControl(ex, y, ew, e.h, "category " + category)
        val ts = if (Density.dense()) 6.6f else 7f
        Ui.textMiddle(category.uppercase(Locale.ROOT), ex + 6f, cy, ts, ColorUtil.lerp(Theme.TEXT_MUTED, Theme.TEXT_DIM, a[0]), true)
        MenuIcons.chevron(ex + ew - 8f, cy, 2.6f, a[1], ColorUtil.lerp(Theme.TEXT_MUTED, accent, 0.3f + 0.7f * a[0]))
        if (folded) {
            var on = 0
            var n = 0
            for (m in SectionCategories.`in`(category, modules.modules)) {
                ++n
                if (!m.isEnabled) continue
                ++on
            }
            val s = "$on of $n on"
            Ui.textMiddle(s, ex + ew - 17f - Ui.width(s, 6.8f), cy, 6.8f, Theme.TEXT_MUTED, false)
        }
        if (over) {
            frameTooltip = if (folded) "Show the " + category + " sections" else "Fold the " + category + " sections away"
        }
    }

    private fun navEntryOf(m: Module?): NavEntry? {
        if (m == null) return null
        for (e in navEntries) {
            if (e.module === m) return e
        }
        return null
    }

    private fun navHit(e: NavEntry, y: Float, mx: Float, my: Float): Boolean {
        if (sideMode == MenuPrefs.SidebarStyle.ICONS) {
            return e.module != null && inside(mx, my, navIconX(e.h), y, e.h, e.h)
        }
        return inside(mx, my, panelX + 10f, y, navRowW(), e.h)
    }

    private fun navRowW(): Float = sideW - 20f - (if (navBar.isNeeded) 6f else 0f)

    private fun navBarX(): Float = panelX + sideW - (if (sideMode == MenuPrefs.SidebarStyle.ICONS) 4f else 10f)

    private fun navAt(mx: Float, my: Float): NavEntry? {
        if (sideMode == MenuPrefs.SidebarStyle.HIDDEN || !inside(mx, my, panelX, navTop, sideW, navH)) return null
        for (e in navEntries) {
            if (navHit(e, navTop - navBar.scroll + e.y, mx, my)) return e
        }
        return null
    }

    private fun tabCounts(tabs: List<LayoutPage>): IntArray? {
        if (!this.searching()) return null
        val counts = IntArray(tabs.size)
        val seen = Collections.newSetFromMap(IdentityHashMap<Setting, Boolean>())
        for (r in this.sectionSearch!!.results()) {
            val setting = r.entry.row ?: continue
            if (!seen.add(setting)) continue
            val tab = SectionLayouts.entryOf(setting)?.page()?.tabPage() ?: continue
            val i = tabs.indexOf(tab)
            if (i >= 0) ++counts[i]
        }
        return counts
    }

    private fun drawTabs(dt: Float) {
        if (!this.tabsShown) return
        val tabs = this.layout!!.tabPages()
        val counts = this.tabCounts(tabs)
        val free = this.barDrag == null && this.active == null
        this.tabRow.draw(this.page?.tabPage(), counts, tabs, this.module!!.isEnabled, this.mouseX, this.mouseY, free, dt, this.accent)
        if (free && this.tabRow.contains(this.mouseX, this.mouseY)) {
            val tip = this.tabRow.tooltip(this.mouseX, this.mouseY, counts, tabs)
            if (tip != null) this.frameTooltip = tip
        }
    }

    private fun tabPressed(mx: Float, my: Float, button: Int) {
        if (this.tabRow.onMore(mx, my)) {
            if (button != 0) return
            val menu = ContextMenu(null)
            for (p in ArrayList(this.tabRow.overflow)) {
                val tab = p.tab!!
                val sw = tab.switch
                menu.add(tab.name, sw?.let { if (it.get()) "on" else "off" }, true, Runnable {
                    if (this.searching()) this.sectionSearch!!.revealTab(tab.name)
                    else this.openTab(p)
                })
            }
            ModSounds.gui(Sfx.DROPDOWN)
            Popovers.open(menu, this.tabRow.moreX, this.tabRow.y, this.tabRow.moreW, this.tabRow.h)
            return
        }
        val b = this.tabRow.at(mx, my) ?: return
        if (button == 1) {
            this.openTabMenu(b.page, mx, my)
            return
        }
        if (button != 0) return
        val tab = b.page.tab!!
        val sw = tab.switch
        if (sw != null && this.tabRow.onDot(b, mx, my)) {
            sw.set(!sw.get())
            ModSounds.toggle(sw.get())
            return
        }
        if (this.searching()) {
            ModSounds.gui(if (this.sectionSearch!!.revealTab(tab.name)) Sfx.CLICK else Sfx.ERROR)
            return
        }
        this.openTab(b.page)
    }

    private fun openTabMenu(tab: LayoutPage, mx: Float, my: Float) {
        val t = tab.tab!!
        val sw = t.switch
        val menu = ContextMenu(t.name)
        if (sw != null) {
            menu.add(if (sw.get()) "Turn off" else "Turn on", null, true, Runnable {
                sw.set(!sw.get())
                ModSounds.toggle(sw.get())
            }, null)
        }
        menu.add("Reset this tab…", null, true, Runnable {
            val confirm = ContextMenu("Reset every setting of ${t.name}?")
            confirm.add("Reset ${t.name}", null, true, Runnable {
                this.resetTab(tab)
                ModSounds.gui(Sfx.CLICK)
            })
            confirm.add("Cancel", null, true, Runnable { ModSounds.gui(Sfx.CLICK) })
            ModSounds.gui(Sfx.CONFIRM)
            Popovers.open(confirm, mx, my, 0f, 0f)
        })
        ModSounds.gui(Sfx.DROPDOWN)
        Popovers.open(menu, mx, my, 0f, 0f)
    }

    private fun resetTab(tab: LayoutPage) {
        for (s in this.module!!.settings) {
            if (!s.livesIn(tab.tab) || s === tab.tab!!.switch || !s.isSaved || s.isPersonal) continue
            s.reset()
        }
        this.module!!.restartPreview()
    }

    private fun openContextMenu(s: Setting, widget: Widget, mx: Float, my: Float) {
        val changed = SettingDefaults.known(s) && !SettingDefaults.isDefault(s)
        val canPaste = MenuClipboard.canPaste(s)
        val menu = ContextMenu(s.label)
        menu.add(if (this.isPinned(s)) "Unpin" else "Pin to the top", null, true, Runnable {
            ModSounds.gui(Sfx.CLICK)
            this.togglePin(s)
        })
        menu.add("Reset", null, changed, Runnable {
            s.reset()
            ModSounds.gui(Sfx.CLICK)
        })
        menu.add("Copy value", null, true, Runnable {
            MenuClipboard.copy(s)
            ModSounds.gui(Sfx.CLICK)
        })
        val from = MenuClipboard.describe()
        menu.add("Paste value", if (canPaste && from != null) Ui.ellipsize(from, 7.4f, 90f, false) else null, canPaste, Runnable {
            MenuClipboard.paste(s)
            ModSounds.gui(Sfx.CLICK)
        })
        ModSounds.gui(Sfx.DROPDOWN)
        Popovers.open(menu, mx, my, 0f, 0f)
    }

    private fun packable(i: Int): Boolean {
        if (this.widgets[i] !is ToggleWidget) return false
        return i >= this.rowOpen.size || !this.rowOpen[i] || !this.hasShowableOptions(i)
    }

    private fun drawRow(i: Int, x: Float, y: Float, w: Float, dt: Float) {
        val widget = this.widgets[i]
        val visible = this.shows(i)
        val h = widget.height() * widget.appear
        val depth = this.widgetDepths[i]
        val arrow = Density.compact() && i < this.rowChildren.size && this.rowChildren[i].isNotEmpty() && this.hasShowableOptions(i)
        widget.x = x + this.slideOf(i, widget, visible)
        widget.y = y
        widget.w = w - if (arrow) 12f else 0f
        if (y + h <= this.listY - 2f || y >= this.listY + this.listH + 2f) return
        if (depth > 0) {
            Ui.rect(x - 14f + 4f, y + 2f, 0.8f, Math.max(0f, h - 4f), ColorUtil.withAlpha(Theme.ACCENT_LINE, widget.appear))
        }
        val unavailable = this.unavailable(widget)
        val disabled = (this.blocked() && widget !is NoticeWidget && widget !is HeaderWidget) || unavailable != null
        val underTitle = this.mouseY < this.rowClipTop && widget !== this.active
        val mouseHere = this.rowMouseIn && !underTitle
        val over = mouseHere && inside(this.mouseX, this.mouseY, x - 11f, y, w + 11f, h)
        if (unavailable != null && this.rowTip == null && visible && this.active == null && over) this.rowTip = unavailable
        Ui.pushScissor(this.rowClipX, y, this.rowClipW, h)
        if (widget === this.active && this.dragFade > 0.001f) {
            Ui.pushAlphaAbsolute(this.openAlpha * widget.appear * widget.appear)
        } else {
            Ui.pushAlpha(widget.appear * widget.appear * if (disabled) 0.4f else 1f)
        }
        widget.render(if (disabled || underTitle) -10000f else this.rowMx, if (disabled || underTitle) -10000f else this.rowMy, dt, this.accent)
        val cy = y + lineH(widget) / 2f
        if (arrow) {
            val overArrow = !disabled && over && this.mouseX >= widget.x + widget.w
            optionsArrow(widget.x + widget.w + 6f + 1f, cy, this.arrowTurn[i],
                ColorUtil.lerp(Theme.TEXT_MUTED, this.accent, if (overArrow) 1f else 0.25f + 0.5f * this.arrowTurn[i]))
            if (overArrow && this.rowTip == null) this.rowTip = if (this.rowOpen[i]) "Hide its options" else "Show its options"
        }
        val setting = this.settingOf[widget]
        if (setting != null && setting.isSaved && SettingDefaults.known(setting) && !SettingDefaults.isDefault(setting)) {
            val overReset = !disabled && over && this.mouseX < widget.x - 1f && Math.abs(this.mouseY - cy) < 8f
            if (over && !disabled) {
                ColorWidget.resetGlyph(widget.x - 6f, cy, 3f, ColorUtil.lerp(Theme.TEXT_MUTED, this.accent, if (overReset) 1f else 0.55f))
                if (overReset && this.rowTip == null) this.rowTip = "Back to the default"
            } else {
                Ui.circle(widget.x - 6f, cy, 1.5f, this.accent or 0xFF000000.toInt())
            }
        }
        Ui.popAlpha()
        Ui.popScissor()
        if (this.rowTip == null && visible && this.active == null && over && !disabled) this.rowTip = widget.tooltip(this.mouseX, this.mouseY)
        if (visible && !disabled && mouseHere && widget !is NoticeWidget && widget !is NoteWidget &&
            inside(this.mouseX, this.mouseY, widget.x, y, widget.w + if (arrow) 12f else 0f, h)) {
            this.listHover = widget
        }
    }

    companion object {
        private const val HEADER_H: Float = 64.0f
        private const val COLUMN_GAP: Float = 18.0f
        private const val PREVIEW_W: Float = 206.0f
        private const val PAD: Float = 18.0f
        private const val SIDE_INSET: Float = 5.0f
        private const val OPEN_SECONDS: Float = 0.22f
        private const val CLOSE_SECONDS: Float = 0.14f
        private const val OFFSCREEN: Float = -10000.0f
        private const val SUB_INDENT: Float = 14.0f
        private const val ARROW_W: Float = 12.0f
        private const val COL_GAP: Float = 14.0f
        private var peekHeld: Boolean = false
        @JvmField var firstTimeForTest: Boolean = false
        private const val HINT: String = "Pick a style, a color and a strength \u2014 everything else is optional."
        private const val KEY_H: Float = 22.0f
        private const val SETTINGS_H: Float = 30.0f
        private const val CARD_GAP: Float = 10.0f
        private const val NAV_ROW: Float = 28.0f
        private const val NAV_FADE: Float = 22.0f
        private var pendingReveal: String? = null
        private var pendingRevealTries: Int = 0
        private var drawNanosTotal: Long = 0L
        private var drawNanosMax: Long = 0L
        private var drawFrames: Int = 0
        private const val BASE_PX: Float = 1.862069f
        private const val MIN_PANEL_W: Float = 400.0f
        private const val MIN_PANEL_H: Float = 240.0f
        private const val PANEL_MARGIN: Float = 20.0f
        private const val TWO_COLUMNS_FROM: Float = 540.0f
        private var settingsIndexCache: SearchIndex? = null
        private var testCtrl: Boolean = false
        private var testShift: Boolean = false

        @JvmStatic
        fun createWidget(m: Module?, s: Setting): Widget = when (s) {
            is HasWidget -> s.createWidget()
            is BooleanSetting -> ToggleWidget(s)
            is SliderSetting -> SliderWidget(s)
            is TextSetting -> TextFieldWidget(s)
            is ColorSetting -> ColorWidget(s)
            is ModeSetting<*> -> when (s.style) {
                ModeSetting.Style.CARDS -> CardsWidget(requireNotNull(m), s)
                ModeSetting.Style.CHIPS -> ChipsWidget(s)
                else -> SegmentedWidget(s)
            }
            is PresetSetting -> PresetsWidget(s)
            is ItemListSetting -> ItemListWidget(s)
            is ItemRulesSetting -> ItemRulesWidget(s)
            else -> throw IllegalArgumentException("No widget for setting type " + s.javaClass.name)
        }

        @JvmStatic
        fun layers(cx: Float, cy: Float, color: Int, hover: Float) = MenuGlyphs.layers(cx, cy, color, hover)

        @JvmStatic
        fun gear(cx: Float, cy: Float, r: Float, color: Int, angle: Float) = MenuGlyphs.gear(cx, cy, r, color, angle)

        @JvmStatic
        fun drawTimeForTest(reset: Boolean): String {
            val text = if (drawFrames == 0) "no frames" else String.format(Locale.ROOT,
                "avg %.2f ms, max %.2f ms over %d frames",
                drawNanosTotal.toDouble() / 1_000_000.0 / drawFrames.toDouble(), drawNanosMax.toDouble() / 1_000_000.0, drawFrames)
            if (reset) {
                drawNanosTotal = 0L
                drawNanosMax = 0L
                drawFrames = 0
            }
            return text
        }

        @JvmStatic
        fun inside(mx: Float, my: Float, x: Float, y: Float, w: Float, h: Float): Boolean =
            mx >= x && mx < x + w && my >= y && my < y + h

        private fun isEnter(keyCode: Int): Boolean = keyCode == 28 || keyCode == 156

        private fun titleSize(): Float =
            if (Density.dense()) 12.5f else if (Density.compact()) 14f else 17f

        private fun descSize(): Float =
            if (Density.dense()) 7.8f else if (Density.compact()) 8.4f else 9f

        private fun buttonText(): Float = if (Density.compact()) 8f else 9f

        private fun categoryFolded(category: String?): Boolean = MenuMemory.folded("nav:" + category) == true

        @JvmStatic
        fun peek(held: Boolean) {
            peekHeld = held
        }

        @JvmStatic
        fun openAt(moduleId: String, subPage: String?, revealSettingId: String?) {
            MenuMemory.page(moduleId)
            if (subPage != null) MenuMemory.subPage(moduleId, subPage)
            pendingReveal = revealSettingId
            Minecraft.getMinecraft().displayGuiScreen(ZywlScreen(null))
        }

        @JvmStatic
        fun goTo(moduleId: String?, settingId: String?) {
            val mc = Minecraft.getMinecraft()
            val screen = mc.currentScreen
            if (screen is ZywlScreen) {
                val module = screen.modules.get(moduleId)
                if (module != null) {
                    screen.showSection(module)
                    pendingReveal = settingId
                    pendingRevealTries = 0
                }
                return
            }
            pendingRevealTries = 0
            openAt(moduleId!!, null, settingId)
        }

        private fun firstTimeShown(): Boolean =
            firstTimeForTest || !java.lang.Boolean.getBoolean("julia.selftest")

        private fun paneTint(tint: Int): Int =
            ColorUtil.withAlpha(ColorUtil.lerp(tint or 0xFF000000.toInt(), -1, 0.14f), ColorUtil.alpha(tint).toFloat() / 255.0f * 0.85f)

        private fun setupState() {
            GlStateManager.disableLighting()
            GlStateManager.disableDepth()
            GlStateManager.disableCull()
            GlStateManager.disableAlpha()
            GlStateManager.enableBlend()
            GlStateManager.tryBlendFuncSeparate(770, 771, 1, 771)
            GlStateManager.enableTexture2D()
            GlStateManager.shadeModel(7425)
            GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f)
        }

        private fun restoreState() {
            GlStateManager.shadeModel(7424)
            GlStateManager.enableAlpha()
            GlStateManager.enableDepth()
            GlStateManager.enableCull()
            GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0)
            GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f)
        }

        private fun results(n: Int): String = n.toString() + if (n == 1) " result" else " results"

        private fun settingsIndex(): SearchIndex {
            settingsIndexCache?.let { return it }
            val idx = SearchIndex("#settings", "Settings")
            val modeNames = ColorSetting.Mode.values().map { it.displayName() }.toTypedArray()
            idx.add(SearchEntry.Kind.BLOCK, null, "global", "Global Color", "Global Color", "Every color set to Global follows this one, live, in every section.", null, modeNames, arrayOf("accent", "main color"))
            idx.add(SearchEntry.Kind.BLOCK, null, "setall", "Set all effects to Global", "Global Color", "Switches every effect color in every section to Global.", null, null, arrayOf("reset colors"))
            idx.add(SearchEntry.Kind.BLOCK, null, "key", "Menu Key", "Menu Key", "Open this menu: click the key, then press the new one.", null, null, arrayOf("keybind", "hotkey", "shortcut", "open menu"))
            idx.add(SearchEntry.Kind.BLOCK, null, "viewTheme", MenuPrefs.VIEW_THEME.label, "Interface", MenuPrefs.VIEW_THEME.description, null, arrayOf("Comfortable", "Compact", "Dense"), MenuPrefs.VIEW_THEME.keywords)
            idx.add(SearchEntry.Kind.BLOCK, null, "sidebar", MenuPrefs.SIDEBAR.label, "Interface", MenuPrefs.SIDEBAR.description, null, arrayOf("Full", "Icons", "Hidden"), MenuPrefs.SIDEBAR.keywords)
            idx.add(SearchEntry.Kind.BLOCK, null, "guiScale", MenuPrefs.GUI_SCALE.label, "Interface", MenuPrefs.GUI_SCALE.description, null, arrayOf("Auto", "75%", "90%", "100%", "110%", "125%", "150%", "175%", "200%"), MenuPrefs.GUI_SCALE.keywords)
            idx.add(SearchEntry.Kind.BLOCK, null, "panel", "Panel Size", "Interface", "Full screen, or drag the menu's bottom-right corner to resize it.", null, null, arrayOf("full screen", "fullscreen", "resize", "panel", "window", "maximize", "menu size"))
            idx.add(SearchEntry.Kind.BLOCK, null, "guide", "Welcome Guide", "Interface", "Four short steps: the look, the size, your effects, where things are.", null, null, arrayOf("welcome", "tutorial", "help", "getting started", "tour", "first time"))
            val core = Core.instance!!
            val flash = core.reduceFlashing
            idx.add(SearchEntry.Kind.BLOCK, null, "flash", flash.name, "Accessibility", flash.description, null, null, arrayOf("epilepsy", "photosensitive", "flashes", "screen pulse"))
            for (setting in core.sounds.all()) {
                if (!setting.isSaved) continue
                idx.add(SearchEntry.Kind.BLOCK, null, SoundsBlock.key(setting), setting.name, "Sounds",
                    setting.description, null, null, setting.keywords)
            }
            for (style in Theme.Style.values()) {
                idx.add(SearchEntry.Kind.BLOCK, null, "theme:" + style.name, style.displayName(), "Theme",
                    style.description(), null, null, arrayOf("look", "appearance"))
            }
            settingsIndexCache = idx
            return idx
        }

        private fun first(match: Map<String, SearchResult>, vararg keys: String): SearchResult? {
            for (key in keys) {
                val hit = match[key]
                if (hit != null) return hit
            }
            return null
        }

        private fun menuKeyName(): String =
            Keybinds.openMenu?.let { GameSettings.getKeyDisplayString(it.keyCode) } ?: "None"

        private fun navText(): Float = if (Density.dense()) 8.6f else if (Density.compact()) 9.2f else 10f

        @JvmStatic
        fun navDot(cx: Float, cy: Float, on: Boolean, hover: Float, accent: Int, r: Float) {
            MenuGlyphs.navDot(cx, cy, on, hover, accent, r)
        }

        private fun hasContextMenu(w: Widget?): Boolean =
            w is ToggleWidget || w is SliderWidget || w is SegmentedWidget || w is ChipsWidget ||
                w is ColorWidget || w is TextFieldWidget || w is CardsWidget

        private fun lineH(w: Widget): Float =
            Math.min(w.height(), if (Density.compact()) Density.row() else 26f)

        private fun optionsArrow(cx: Float, cy: Float, t: Float, color: Int) =
            MenuGlyphs.optionsArrow(cx, cy, t, color)
    }
}
