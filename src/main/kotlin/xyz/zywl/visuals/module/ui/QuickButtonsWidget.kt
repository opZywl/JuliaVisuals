/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.ui

import net.minecraft.client.Minecraft
import xyz.zywl.visuals.gui.Theme
import xyz.zywl.visuals.gui.Ui
import xyz.zywl.visuals.gui.widget.Widget
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.sound.ModSounds
import xyz.zywl.visuals.sound.Sfx

internal class QuickButtonsWidget(private val module: UiModule) : Widget() {
    private var hoverApply = 0.0f
    private var hoverBack = 0.0f
    private var hoverMove = 0.0f
    private var applyX = 0.0f
    private var applyW = 0.0f
    private var backX = 0.0f
    private var backW = 0.0f
    private var moveX = 0.0f
    private var moveW = 0.0f

    override fun height(): Float = 32.0f

    private fun layout() {
        applyX = x
        applyW = Ui.width(APPLY, TEXT) + 26.0f
        backX = applyX + applyW + 6.0f
        backW = Ui.width(BACK, TEXT) + 26.0f
        moveW = Ui.width(MOVE, TEXT) + 26.0f
        moveX = x + w - moveW
    }

    override fun render(mx: Float, my: Float, dt: Float, accent: Int) {
        layout()
        val by = y + 3.0f
        val overApply = over(mx, my, applyX, by, applyW)
        val overBack = over(mx, my, backX, by, backW)
        val overMove = over(mx, my, moveX, by, moveW)
        hoverApply = Easing.approach(hoverApply, if (overApply) 1.0f else 0.0f, 16.0f, dt)
        hoverBack = Easing.approach(hoverBack, if (overBack) 1.0f else 0.0f, 16.0f, dt)
        hoverMove = Easing.approach(hoverMove, if (overMove && inWorld()) 1.0f else 0.0f, 16.0f, dt)
        Ui.roundRect(applyX, by, applyW, H, 11.0f, ColorUtil.lerp(Theme.ACCENT_SOFT, Theme.ACCENT_SOFT_HOVER, hoverApply))
        Ui.accentOutline(applyX, by, applyW, H, 11.0f, 0.9f, accent)
        Ui.textMiddle(APPLY, applyX + 13.0f, by + 11.0f, TEXT, Theme.TEXT, true)
        Ui.surface(backX, by, backW, H, 11.0f, ColorUtil.lerp(Theme.SURFACE, Theme.SURFACE_HOVER, hoverBack))
        Ui.textMiddle(BACK, backX + 13.0f, by + 11.0f, TEXT, ColorUtil.lerp(Theme.TEXT_DIM, Theme.TEXT, hoverBack), false)
        val moveA = if (inWorld()) 1.0f else 0.45f
        Ui.pushAlpha(moveA)
        Ui.surface(moveX, by, moveW, H, 11.0f, ColorUtil.lerp(Theme.SURFACE, Theme.SURFACE_HOVER, hoverMove))
        Ui.outline(moveX, by, moveW, H, 11.0f, 0.9f, ColorUtil.lerp(Theme.ACCENT_LINE, Theme.ACCENT, hoverMove))
        Ui.textMiddle(MOVE, moveX + 13.0f, by + 11.0f, TEXT, ColorUtil.lerp(Theme.TEXT_DIM, Theme.TEXT, hoverMove), false)
        Ui.popAlpha()
        val on = module.onCount()
        val all = module.sections().size
        val state = when (on) {
            0 -> "All vanilla"
            all -> "All $all restyled"
            else -> "$on of $all restyled"
        }
        val stateX = backX + backW + 10.0f
        if (stateX + Ui.width(state, 8.5f) < moveX - 8.0f) {
            Ui.textMiddle(state, stateX, by + 11.0f, 8.5f, Theme.TEXT_MUTED, false)
        }
    }

    override fun mouseDown(mx: Float, my: Float, button: Int): Boolean {
        if (button != 0 || !contains(mx, my)) return false
        layout()
        val by = y + 3.0f
        when {
            over(mx, my, applyX, by, applyW) -> module.applyThemeToAll()
            over(mx, my, backX, by, backW) -> module.backToVanilla()
            over(mx, my, moveX, by, moveW) -> if (inWorld()) module.openMoveHud() else ModSounds.gui(Sfx.ERROR)
        }
        return true
    }

    override fun tooltip(mx: Float, my: Float): String? {
        layout()
        val by = y + 3.0f
        if (my < by || my >= by + H) return null
        return when {
            overX(mx, applyX, applyW) -> "Turns every mini section on, in the mod's themed style (the island's look)"
            overX(mx, backX, backW) -> "Turns every mini section off: the game looks exactly as vanilla (your settings stay)"
            overX(mx, moveX, moveW) -> if (inWorld()) {
                "Place the scoreboard, chat, hotbar and island: drag, scroll to resize, right-click to reset"
            } else "Join a world first: Move HUD places the HUD over the game"
            else -> null
        }
    }

    private companion object {
        const val H = 22.0f
        const val TEXT = 9.0f
        const val APPLY = "Apply mod theme to all"
        const val BACK = "Back to vanilla"
        const val MOVE = "Move HUD"

        fun inWorld(): Boolean = Minecraft.getMinecraft().theWorld != null

        fun over(mx: Float, my: Float, bx: Float, by: Float, bw: Float): Boolean =
            overX(mx, bx, bw) && my >= by && my < by + H

        fun overX(mx: Float, bx: Float, bw: Float): Boolean = mx >= bx && mx < bx + bw
    }
}
