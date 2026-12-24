/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.gui.layout

import xyz.zywl.visuals.gui.MenuPrefs.SidebarStyle
import xyz.zywl.visuals.render.Easing

/** Responsive sidebar geometry. Entry values are opaque; this class never opens or activates them. */
internal class ScreenSidebarLayout {
    private var mode = SidebarStyle.FULL
    private var placed = false
    var width = 164f
        private set
    var searchX = HIDDEN_X
        private set
    var searchY = 0f
        private set
    var searchWidth = 0f
        private set
    var searchHeight = 0f
        private set
    var navTop = 0f
        private set
    var navHeight = 0f
        private set
    var settingsX = HIDDEN_X
        private set
    var settingsY = 0f
        private set
    var settingsWidth = 0f
        private set
    var settingsHeight = 0f
        private set
    var presetsX = HIDDEN_X
        private set
    var presetsY = 0f
        private set

    fun chrome(requested: SidebarStyle, x: Float, y: Float, panelWidth: Float, panelHeight: Float,
               dense: Boolean, compact: Boolean, dt: Float): SidebarStyle {
        mode = if (requested == SidebarStyle.FULL && panelWidth < 520f) SidebarStyle.ICONS else requested
        val target = when (mode) {
            SidebarStyle.FULL -> 164f
            SidebarStyle.ICONS -> 46f
            SidebarStyle.HIDDEN -> 0f
        }
        width = if (placed) Easing.approach(width, target, 16f, dt) else target
        placed = true
        when (mode) {
            SidebarStyle.HIDDEN -> {
                searchX = HIDDEN_X
                settingsX = HIDDEN_X
                presetsX = HIDDEN_X
                navHeight = 0f
            }
            SidebarStyle.ICONS -> {
                val size = iconSize(dense, compact)
                searchX = x + (width - size) / 2f
                searchY = y + 50f
                searchWidth = size
                searchHeight = size
                navTop = searchY + size + 9f
                settingsHeight = size
                settingsWidth = size
                settingsX = x + (width - size) / 2f
                settingsY = y + panelHeight - 14f - size
                presetsX = settingsX
                presetsY = settingsY - size - 3f
                navHeight = Math.max(0f, presetsY - size - 13f - navTop)
            }
            SidebarStyle.FULL -> {
                searchX = x + 10f
                searchWidth = width - 20f
                searchHeight = density(dense, compact, 18f, 20f, 24f)
                searchY = y + if (compact) 52f else 54f
                navTop = searchY + searchHeight + if (compact) 7f else 10f
                settingsHeight = density(dense, compact, 22f, 24f, 30f)
                settingsX = x + 10f
                settingsWidth = width - 20f - settingsHeight - 4f
                settingsY = y + panelHeight - settingsHeight - 32f
                presetsX = settingsX + settingsWidth + 4f
                presetsY = settingsY
                navHeight = Math.max(0f, settingsY - (if (compact) 10f else 12f) - navTop)
            }
        }
        return mode
    }

    /** A category remains present even if its visible entries are all folded away. */
    class Group<T : Any>(val category: String, val visibleEntries: List<T>)

    fun interface RowSink<T : Any> {
        fun add(entry: T?, category: String, y: Float, height: Float)
    }

    fun <T : Any> rows(groups: List<Group<T>>, dense: Boolean, compact: Boolean, sink: RowSink<T>): Float {
        if (mode == SidebarStyle.HIDDEN) return 0f
        val icons = mode == SidebarStyle.ICONS
        var rowHeight = if (icons) iconSize(dense, compact) else density(dense, compact, 20f, 22f, 28f)
        var step = rowHeight + if (compact) 1f else if (icons) 2f else 4f
        var categoryHeight = if (icons) 6f else density(dense, compact, 12f, 13f, 18f)
        if (!icons && compact && listHeight(groups, categoryHeight, rowHeight, step) > navHeight) {
            step = rowHeight
            categoryHeight = if (dense) 9f else 10f
            if (listHeight(groups, categoryHeight, rowHeight, step) > navHeight) {
                rowHeight -= 1f
                step = rowHeight
            }
        }
        var y = 0f
        var first = true
        for (group in groups) {
            val headerHeight = if (icons && first) 0f else categoryHeight
            sink.add(null, group.category, y, headerHeight)
            first = false
            y += headerHeight
            for (entry in group.visibleEntries) {
                sink.add(entry, group.category, y, rowHeight)
                y += step
            }
        }
        return withoutTrailingGap(y, rowHeight, step)
    }

    private fun <T : Any> listHeight(groups: List<Group<T>>, categoryHeight: Float, rowHeight: Float, step: Float): Float {
        var y = 0f
        for (group in groups) {
            y += categoryHeight
            repeat(group.visibleEntries.size) { y += step }
        }
        return withoutTrailingGap(y, rowHeight, step)
    }

    private fun iconSize(dense: Boolean, compact: Boolean): Float = density(dense, compact, 20f, 22f, 26f)

    private fun density(dense: Boolean, compact: Boolean, denseSize: Float, compactSize: Float, comfortableSize: Float): Float =
        if (dense) denseSize else if (compact) compactSize else comfortableSize

    private fun withoutTrailingGap(height: Float, rowHeight: Float, step: Float): Float =
        if (height > 0f) height - (step - rowHeight) else 0f

    private companion object {
        const val HIDDEN_X = -10000f
    }
}
