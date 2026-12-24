/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.gui

import java.util.Locale
import org.lwjgl.input.Keyboard
import xyz.zywl.visuals.core.ClientClock
import xyz.zywl.visuals.core.Core
import xyz.zywl.visuals.gui.widget.Segmented
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.sound.ModSounds
import xyz.zywl.visuals.sound.Sfx

internal class WelcomeGuide(private val host: Host) {
    private var step = 0
    private var appear = 0.0f
    private var slide = 0.0f
    private var x = 0.0f
    private var y = 0.0f
    private var w = 0.0f
    private var h = 0.0f
    private val themeSeg = Segmented()
    private val viewSeg = Segmented()
    private val sizeSeg = Segmented()
    private var ctlX = 0.0f
    private var ctlW = 0.0f
    private var themeY = OFF
    private var viewY = OFF
    private var sizeY = OFF
    private var skipX = 0.0f
    private var skipW = 0.0f
    private var backX = 0.0f
    private var backW = 0.0f
    private var nextX = 0.0f
    private var nextW = 0.0f
    private var btnY = 0.0f
    private var btnH = 0.0f
    private var skipHover = 0.0f
    private var backHover = 0.0f
    private var nextHover = 0.0f
    private var tip: String? = null

    fun step(): Int = step

    fun contains(mx: Float, my: Float): Boolean = appear > 0.05f && inside(mx, my, x, y, w, h)

    fun tooltip(): String? = tip

    fun render(areaX: Float, areaW: Float, bottom: Float, mx: Float, my: Float, dt: Float, accent: Int) {
        appear = Easing.approach(appear, 1.0f, 10.0f, dt)
        slide = Easing.approach(slide, 1.0f, 12.0f, dt)
        tip = null
        w = Math.min(400.0f, areaW - 16.0f)
        x = areaX + (areaW - w) / 2.0f
        h = cardHeight()
        y = bottom - h - 8.0f + (1.0f - Easing.outCubic(appear)) * 14.0f
        val hovered = contains(mx, my)
        val hmx = if (hovered) mx else OFF
        val hmy = if (hovered) my else OFF
        Ui.pushAlpha(Easing.outCubic(appear))
        Ui.shadow(x, y + 4.0f, w, h, 12.0f, 18.0f, if (Theme.LIGHT) 0x40000000 else -1728053248)
        Ui.roundRect(x, y, w, h, 12.0f, Theme.TOOLTIP)
        Ui.outline(x, y, w, h, 12.0f, 1.0f, Theme.ACCENT_LINE)
        Ui.glow(x + 30.0f, y + 14.0f, 120.0f, ColorUtil.withAlpha(accent, 0.12f))
        val px = x + 16.0f
        val ty = y + 16.0f
        for (i in 0 until STEPS) {
            val dx = px + i * 9.0f
            val radius = if (i == step) 2.6f else 2.0f
            val color = if (i == step) accent else ColorUtil.withAlpha(Theme.TEXT_MUTED, if (i < step) 0.9f else 0.5f)
            Ui.circle(dx + 2.5f, ty, radius, color)
        }
        val cap = "${step + 1} of $STEPS  ·  ${CAPTIONS[step].uppercase(Locale.ROOT)}"
        Ui.textMiddle(cap, px + 36.0f + 6.0f, ty, 7.2f, Theme.TEXT_DIM, true)
        Ui.pushAlpha(Easing.outCubic(slide))
        drawStep(px, ty + 16.0f, w - 32.0f, hmx, hmy, dt, accent)
        Ui.popAlpha()
        drawButtons(hmx, hmy, dt)
        Ui.popAlpha()
        when (step) {
            2 -> pointAt(host.sectionSwitches(), accent)
            3 -> {
                pointAt(host.globalSearch(), accent)
                pointAt(host.searchBox(), accent)
                pointAt(host.presetsButton(), accent)
            }
        }
    }

    private fun cardHeight(): Float = when (step) {
        0 -> 116.0f
        2 -> 104.0f
        else -> 120.0f
    }

    fun reserved(): Float = cardHeight() + 14.0f

    private fun drawStep(px: Float, top: Float, tw: Float, mx: Float, my: Float, dt: Float, accent: Int) {
        sizeY = OFF
        viewY = OFF
        themeY = OFF
        ctlX = px
        ctlW = tw
        when (step) {
            0 -> drawTheme(px, top, tw, mx, my, dt, accent)
            1 -> drawView(px, top, tw, mx, my, dt, accent)
            2 -> {
                val instruction = if (host.sidebarHidden()) {
                    "Open ☰ in the header: click a section's dot to switch it on,"
                } else {
                    "Click the dot at the end of a section in the sidebar to switch it on,"
                }
                Ui.text(Ui.ellipsize(instruction, BODY_TEXT, tw, false), px, top - 4.0f, BODY_TEXT, Theme.TEXT_DIM)
                Ui.text(
                    Ui.ellipsize("and its name to set it up: every section starts with a good style picked.", BODY_TEXT, tw, false),
                    px, top + 9.0f, BODY_TEXT, Theme.TEXT_DIM
                )
            }
            else -> {
                val search = if (host.sidebarHidden()) {
                    "the magnifier: every section; the box: this page"
                } else {
                    "top of the sidebar: everything; top right: this page"
                }
                val lines = arrayOf(
                    "Search" to search,
                    "Presets" to "the stacked layers at the bottom of the sidebar",
                    "Move HUD" to "in the UI and WaterMark headers",
                    "This guide" to "Settings › Interface"
                )
                var cy = top
                for ((name, help) in lines) {
                    Ui.textMiddle(name, px, cy, BODY_TEXT, Theme.TEXT, true)
                    Ui.textMiddle(Ui.ellipsize(help, BODY_TEXT, tw - 74.0f, false), px + 74.0f, cy, BODY_TEXT, Theme.TEXT_DIM, false)
                    cy += 14.0f
                }
            }
        }
    }

    private fun drawTheme(px: Float, top: Float, tw: Float, mx: Float, my: Float, dt: Float, accent: Int) {
        Ui.textBold("Welcome to Julia", px, top - 2.0f, 12.0f, Theme.TEXT)
        var cy = top + 18.0f
        Ui.text(
            Ui.ellipsize("Pick a look for this menu; it changes at once (Settings has it too).", BODY_TEXT, tw, false),
            px, cy, BODY_TEXT, Theme.TEXT_DIM
        )
        cy += 16.0f
        val styles = Theme.Style.entries
        val labels = Array(styles.size) { styles[it].displayName() }
        themeY = cy
        themeSeg.render(px, cy, tw, 20.0f, labels, Core.instance!!.theme.get().ordinal, mx, my, dt, accent)
        val hit = Segmented.hit(px, cy, tw, 20.0f, labels.size, mx, my)
        if (hit >= 0) tip = styles[hit].description()
    }

    private fun drawView(px: Float, top: Float, tw: Float, mx: Float, my: Float, dt: Float, accent: Int) {
        Ui.text(
            Ui.ellipsize("Thin rows fit the most; Auto sizes the menu to your window. Both change live.", BODY_TEXT, tw, false),
            px, top - 4.0f, BODY_TEXT, Theme.TEXT_DIM
        )
        val lw = 70.0f
        val cw = tw - lw
        var cy = top + 12.0f
        Ui.textMiddle("View theme", px, cy + 10.0f, BODY_TEXT, Theme.TEXT, false)
        val modes = Density.Mode.entries
        val views = Array(modes.size) { modes[it].displayName() }
        ctlX = px + lw
        ctlW = cw
        viewY = cy
        viewSeg.render(ctlX, cy, cw, 20.0f, views, MenuPrefs.VIEW_THEME.get().ordinal, mx, my, dt, accent)
        val hit = Segmented.hit(ctlX, cy, cw, 20.0f, views.size, mx, my)
        if (hit >= 0) tip = modes[hit].description()
        cy += 26.0f
        Ui.textMiddle("GUI size", px, cy + 10.0f, BODY_TEXT, Theme.TEXT, false)
        val sizes = Array(SIZE_STEPS.size) { if (SIZE_STEPS[it] == 0) "Auto" else "${SIZE_STEPS[it]}%" }
        val selected = if (MenuPrefs.GUI_SCALE_AUTO.get()) 0 else {
            val current = MenuPrefs.GUI_SCALE.getInt()
            SIZE_STEPS.indexOfFirst { it != 0 && it == current }
        }
        sizeY = cy
        sizeSeg.render(ctlX, cy, cw, 20.0f, sizes, selected, mx, my, dt, accent)
        if (Segmented.hit(ctlX, cy, cw, 20.0f, sizes.size, mx, my) >= 0) {
            tip = "The menu's size (Ctrl+scroll in the menu too; Ctrl+0 for Auto)"
        }
    }

    private fun drawButtons(mx: Float, my: Float, dt: Float) {
        btnH = 18.0f
        btnY = y + h - btnH - 12.0f
        val bs = 8.4f
        val next = if (step == STEPS - 1) "Done" else "Next"
        nextW = Ui.width(next, bs) + 26.0f
        nextX = x + w - 16.0f - nextW
        backW = if (step > 0) Ui.width("Back", bs) + 22.0f else 0.0f
        backX = nextX - 6.0f - backW
        skipW = if (step < STEPS - 1) Ui.width("Skip the guide", bs) + 4.0f else 0.0f
        skipX = x + 16.0f
        val overNext = inside(mx, my, nextX, btnY, nextW, btnH)
        val overBack = backW > 0.0f && inside(mx, my, backX, btnY, backW, btnH)
        val overSkip = skipW > 0.0f && inside(mx, my, skipX, btnY, skipW, btnH)
        nextHover = Easing.approach(nextHover, if (overNext) 1.0f else 0.0f, 16.0f, dt)
        backHover = Easing.approach(backHover, if (overBack) 1.0f else 0.0f, 16.0f, dt)
        skipHover = Easing.approach(skipHover, if (overSkip) 1.0f else 0.0f, 16.0f, dt)
        Ui.roundRect(nextX, btnY, nextW, btnH, btnH / 2.0f, if (nextHover > 0.5f) Theme.ACCENT_HOVER else Theme.ACCENT)
        Ui.textMiddle(next, nextX + (nextW - Ui.width(next, bs)) / 2.0f, btnY + btnH / 2.0f, bs, -1, false)
        if (backW > 0.0f) {
            Ui.surface(backX, btnY, backW, btnH, btnH / 2.0f, ColorUtil.lerp(Theme.SURFACE, Theme.SURFACE_HOVER, backHover))
            Ui.textMiddle("Back", backX + 11.0f, btnY + btnH / 2.0f, bs, ColorUtil.lerp(Theme.TEXT_DIM, Theme.TEXT, backHover), false)
        }
        if (skipW > 0.0f) {
            Ui.textMiddle("Skip the guide", skipX, btnY + btnH / 2.0f, bs, ColorUtil.lerp(Theme.TEXT_MUTED, Theme.TEXT, skipHover), false)
            if (overSkip) tip = "Close the guide (Settings › Interface shows it again)"
        }
    }

    private fun pointAt(bounds: FloatArray?, accent: Int) {
        if (bounds == null || bounds[0] < -5000.0f) return
        val t = ClientClock.nanos().toFloat() / 1.0E9f % 1.4f / 1.4f
        val grow = 2.0f + 4.0f * t
        val a = 0.85f * (1.0f - t)
        val w1 = bounds[2] + grow * 2.0f
        val h1 = bounds[3] + grow * 2.0f
        val w2 = bounds[2] + 4.0f
        val h2 = bounds[3] + 4.0f
        Ui.outline(bounds[0] - grow, bounds[1] - grow, w1, h1, Math.min(w1, h1) / 2.0f, 1.4f, ColorUtil.withAlpha(accent, a * appear))
        Ui.outline(bounds[0] - 2.0f, bounds[1] - 2.0f, w2, h2, Math.min(w2, h2) / 2.0f, 1.0f, ColorUtil.withAlpha(accent, 0.8f * appear))
    }

    fun mouseDown(mx: Float, my: Float, button: Int): Boolean {
        if (!contains(mx, my)) return false
        if (button != 0) return true
        when {
            inside(mx, my, nextX, btnY, nextW, btnH) -> {
                next()
                return true
            }
            backW > 0.0f && inside(mx, my, backX, btnY, backW, btnH) -> {
                back()
                return true
            }
            skipW > 0.0f && inside(mx, my, skipX, btnY, skipW, btnH) -> {
                ModSounds.gui(Sfx.CLICK)
                host.closed(false)
                return true
            }
        }
        when (step) {
            0 -> {
                val styles = Theme.Style.entries
                val hit = Segmented.hit(ctlX, themeY, ctlW, 20.0f, styles.size, mx, my)
                if (hit >= 0) {
                    Core.instance!!.theme.set(styles[hit])
                    ModSounds.gui(Sfx.SELECT)
                }
            }
            1 -> {
                val modes = Density.Mode.entries
                val view = Segmented.hit(ctlX, viewY, ctlW, 20.0f, modes.size, mx, my)
                if (view >= 0) {
                    MenuPrefs.VIEW_THEME.set(modes[view])
                    ModSounds.gui(Sfx.CLICK)
                }
                val size = Segmented.hit(ctlX, sizeY, ctlW, 20.0f, SIZE_STEPS.size, mx, my)
                if (size >= 0) {
                    if (SIZE_STEPS[size] == 0) {
                        MenuPrefs.GUI_SCALE_AUTO.set(true)
                    } else {
                        MenuPrefs.GUI_SCALE.set(SIZE_STEPS[size].toDouble())
                        MenuPrefs.GUI_SCALE_AUTO.set(false)
                    }
                    ModSounds.gui(Sfx.CLICK)
                }
            }
        }
        return true
    }

    fun next() {
        if (step == STEPS - 1) {
            ModSounds.gui(Sfx.SUCCESS)
            host.closed(true)
            return
        }
        step++
        slide = 0.0f
        ModSounds.gui(Sfx.CLICK)
    }

    fun back() {
        if (step > 0) {
            step--
            slide = 0.0f
            ModSounds.gui(Sfx.CLICK)
        }
    }

    fun key(keyCode: Int): Boolean = when (keyCode) {
        Keyboard.KEY_ESCAPE -> {
            host.closed(false)
            true
        }
        Keyboard.KEY_RETURN, Keyboard.KEY_NUMPADENTER, Keyboard.KEY_RIGHT -> {
            next()
            true
        }
        Keyboard.KEY_LEFT -> {
            back()
            true
        }
        else -> false
    }

    interface Host {
        fun sectionSwitches(): FloatArray?

        fun sidebarHidden(): Boolean

        fun searchBox(): FloatArray?

        fun globalSearch(): FloatArray?

        fun presetsButton(): FloatArray?

        fun closed(done: Boolean)
    }

    companion object {
        const val STEPS = 4
        private const val OFF = -10000.0f
        private const val BODY_TEXT = 8.8f
        private val CAPTIONS = arrayOf("The look of this menu", "How much fits", "Your effects", "Finding your way")
        private val SIZE_STEPS = intArrayOf(0, 90, 100, 110, 125)

        private fun inside(mx: Float, my: Float, x: Float, y: Float, w: Float, h: Float): Boolean =
            mx >= x && mx < x + w && my >= y && my < y + h
    }
}
