/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.gui

import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.setting.BooleanSetting
import xyz.zywl.visuals.setting.Displayable
import xyz.zywl.visuals.setting.ModeSetting
import xyz.zywl.visuals.setting.Setting
import xyz.zywl.visuals.setting.SliderSetting
import xyz.zywl.visuals.setting.StringListSetting
import java.util.Arrays

object MenuPrefs {
    private const val RECENTS = 10
    const val FAVORITES = 16

    @JvmField
    val VIEW_THEME = ModeSetting(
        "viewTheme", "View Theme", "How much fits on a page: Comfortable (roomy), Compact or Dense.",
        Density.Mode::class.java, Density.Mode.COMPACT
    ).keywords<ModeSetting<Density.Mode>>("density", "compact", "comfortable", "dense", "size", "rows")

    @JvmField
    val SIDEBAR = ModeSetting(
        "sidebarStyle", "Sidebar", "The sidebar: Full, icons only, or hidden (narrow menus show icons only by themselves).",
        SidebarStyle::class.java, SidebarStyle.FULL
    ).keywords<ModeSetting<SidebarStyle>>("sidebar", "navigation", "icons", "sections list")

    @JvmField
    val GUI_SCALE_AUTO = BooleanSetting("guiScaleAuto", "GUI Scale: Auto", "The menu picks a size that fits the window.", true)

    @JvmField
    val GUI_SCALE = SliderSetting(
        "guiScale", "GUI Scale", "The menu's size (100 %: its size in a 1080p window). Separate from Minecraft's own GUI scale; Ctrl+scroll zooms, Ctrl+0 goes back to Auto.",
        75.0, 200.0, 100.0, 1.0
    ).unit("%").keywords<SliderSetting>("gui scale", "zoom", "size", "bigger", "smaller", "menu size")

    @JvmField
    val FULL_SCREEN = BooleanSetting("guiFullScreen", "Full Screen", "The menu fills the window, minus a small margin.", false)
        .keywords<BooleanSetting>("full screen", "fullscreen", "maximize", "panel size")

    @JvmField
    val PANEL_W = SliderSetting("guiPanelWidth", "Panel Width", "The menu's width, dragged at its corner (0: the usual size).", 0.0, 5000.0, 0.0, 1.0)

    @JvmField
    val PANEL_H = SliderSetting("guiPanelHeight", "Panel Height", "The menu's height, dragged at its corner (0: the usual size).", 0.0, 5000.0, 0.0, 1.0)

    @JvmField
    val PANEL_X = SliderSetting("guiPanelX", "Panel Position X", "How far the menu sits from the center of the window, sideways.", -5000.0, 5000.0, 0.0, 1.0)

    @JvmField
    val PANEL_Y = SliderSetting("guiPanelY", "Panel Position Y", "How far the menu sits from the center of the window, up or down.", -5000.0, 5000.0, 0.0, 1.0)

    @JvmField
    val SCALE_STEPS = intArrayOf(75, 90, 100, 110, 125, 150, 175, 200)

    @JvmField
    val FAVORITE_COLORS = StringListSetting("favoriteColors", "Favorite Colors", "The colors you starred, at the top of every color picker.")

    @JvmField
    val RECENT_COLORS = StringListSetting("recentColors", "Recent Colors", "The colors you picked last.")

    init {
        Density.attach(VIEW_THEME)
    }

    @JvmStatic
    fun all(): List<Setting> = Arrays.asList(
        VIEW_THEME, SIDEBAR, GUI_SCALE_AUTO, GUI_SCALE, FULL_SCREEN, PANEL_W, PANEL_H, PANEL_X, PANEL_Y, FAVORITE_COLORS, RECENT_COLORS
    )

    @JvmStatic
    fun favorites(): List<Int> = parse(FAVORITE_COLORS.get())

    @JvmStatic
    fun recents(): List<Int> = parse(RECENT_COLORS.get())

    @JvmStatic
    fun isFavorite(color: Int): Boolean = FAVORITE_COLORS.contains(hex(color))

    @JvmStatic
    fun toggleFavorite(color: Int): Boolean {
        val hex = hex(color)
        if (FAVORITE_COLORS.contains(hex)) {
            FAVORITE_COLORS.remove(hex)
            return false
        }
        val list = ArrayList(FAVORITE_COLORS.get())
        list.add(0, hex)
        while (list.size > FAVORITES) list.removeAt(list.lastIndex)
        FAVORITE_COLORS.set(list)
        return true
    }

    @JvmStatic
    fun used(color: Int) {
        val hex = hex(color)
        val list = ArrayList(RECENT_COLORS.get())
        for (i in list.indices.reversed()) {
            if (list[i].equals(hex, ignoreCase = true)) list.removeAt(i)
        }
        list.add(0, hex)
        while (list.size > RECENTS) list.removeAt(list.lastIndex)
        RECENT_COLORS.set(list)
    }

    private fun hex(color: Int): String =
        if ((color ushr 24) == 255) ColorUtil.toHex(color) else String.format("#%08X", color)

    private fun parse(list: List<String>): List<Int> = list.mapNotNullTo(ArrayList()) { value ->
        val hex = value.removePrefix("#")
        try {
            val parsed = java.lang.Long.parseLong(hex, 16)
            (if (hex.length > 6) parsed else parsed or 0xFF000000L).toInt()
        } catch (_: NumberFormatException) {
            null
        }
    }

    enum class SidebarStyle(private val title: String, private val detail: String) : Displayable {
        FULL("Full", "Every section's name and icon, in categories"),
        ICONS("Icons", "Only the icons (names in tooltips): more room for the settings"),
        HIDDEN("Hidden", "No sidebar: the header's \u2630 lists the sections, its magnifier searches them all");

        override fun displayName(): String = title

        override fun description(): String = detail
    }
}
