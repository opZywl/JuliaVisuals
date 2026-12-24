package xyz.zywl.visuals.gui.layout

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import xyz.zywl.visuals.gui.MenuPrefs.SidebarStyle

class ScreenSidebarLayoutTest {
    @Test fun fullSidebarFallsBackToIconsOnlyBelowTheMinWidth() {
        val full = ScreenSidebarLayout()
        assertEquals(SidebarStyle.FULL, full.chrome(SidebarStyle.FULL, 10f, 20f, 520f, 500f, false, true, 0f))
        assertEquals(164f, full.width, 0f)
        assertEquals(20f, full.searchX, 0f)
        assertEquals(144f, full.searchWidth, 0f)
        assertEquals(140f, full.presetsX, 0f)
        assertEquals(99f, full.navTop, 0f)
        assertEquals(355f, full.navHeight, 0f)

        val narrow = ScreenSidebarLayout()
        assertEquals(SidebarStyle.ICONS, narrow.chrome(SidebarStyle.FULL, 10f, 20f, 519.9f, 500f, false, true, 0f))
        assertEquals(46f, narrow.width, 0f)
        assertEquals(22f, narrow.searchX, 0f)
        assertEquals(22f, narrow.searchWidth, 0f)
        assertEquals(101f, narrow.navTop, 0f)
    }

    @Test fun compactSidebarTightensCategoryAndThenRowsBeforeScrolling() {
        val sidebar = ScreenSidebarLayout()
        sidebar.chrome(SidebarStyle.FULL, 0f, 0f, 720f, 210f, false, true, 0f)
        val rows = ArrayList<Pair<String?, Float>>()
        val layoutHeight = sidebar.rows(listOf(
            ScreenSidebarLayout.Group("World", listOf("sky", "ambience", "light")),
            ScreenSidebarLayout.Group("HUD", emptyList()),
        ), false, true) { entry, _, _, height -> rows.add(entry to height) }
        assertEquals(65f, sidebar.navHeight, 0f)
        assertEquals(listOf(null to 10f, "sky" to 21f, "ambience" to 21f, "light" to 21f, null to 10f), rows)
        assertEquals(83f, layoutHeight, 0f)
    }

    @Test fun iconSidebarSkipsFirstCategoryGapAndTrimsTrailingGap() {
        val sidebar = ScreenSidebarLayout()
        sidebar.chrome(SidebarStyle.ICONS, 0f, 0f, 600f, 450f, false, true, 0f)
        val ys = ArrayList<Float>()
        val h = sidebar.rows(listOf(
            ScreenSidebarLayout.Group("HUD", listOf("ui")),
            ScreenSidebarLayout.Group("World", listOf("sky")),
        ), false, true) { entry, group, y, height ->
            ys.add(y)
            if (group == "HUD" && height == 0f) assertNull(entry)
        }
        assertEquals(listOf(0f, 0f, 23f, 29f), ys)
        assertEquals(51f, h, 0f)
    }

    @Test fun hiddenSidebarHasNoHitAreaOrRows() {
        val sidebar = ScreenSidebarLayout()
        sidebar.chrome(SidebarStyle.HIDDEN, 15f, 20f, 800f, 650f, false, false, 0f)
        assertEquals(0f, sidebar.width, 0f)
        assertEquals(0f, sidebar.navHeight, 0f)
        assertEquals(-10000f, sidebar.settingsX, 0f)
        assertEquals(-10000f, sidebar.presetsX, 0f)
        val h = sidebar.rows(listOf(ScreenSidebarLayout.Group("HUD", listOf("ui"))), false, false) { _, _, _, _ ->
            throw AssertionError("Hidden layout produced a navigable row")
        }
        assertEquals(0f, h, 0f)
    }
}
