/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.weapons

import net.minecraft.client.Minecraft
import org.lwjgl.input.Mouse
import xyz.zywl.visuals.gui.Density
import xyz.zywl.visuals.gui.Theme
import xyz.zywl.visuals.gui.Ui
import xyz.zywl.visuals.gui.popup.Popover
import xyz.zywl.visuals.gui.popup.Popovers
import xyz.zywl.visuals.gui.widget.Pill
import xyz.zywl.visuals.gui.widget.Widget

internal class WheelTryWidget(private val module: WeaponsModule) : Widget() {
    private val button = Pill()

    override fun height(): Float = if (Density.compact()) Density.row() + 6.0f else 28.0f

    override val isVisible: Boolean
        get() = module.wheelSettings.tryIt.isVisible

    override fun render(mx: Float, my: Float, dt: Float, accent: Int) {
        val cy = y + height() / 2.0f
        val label = "Open the Wheel"
        button.layout(x + w - (Ui.width(label, 8.8f) + 20.0f), cy - 10.0f, label)
        animateHover(button.contains(mx, my), dt)
        val ts = Density.text()
        val name = Ui.ellipsize(module.wheelSettings.tryIt.label, ts, button.x - x - 10.0f, false)
        Ui.textMiddle(name, x, cy, ts, Theme.TEXT, false)
        val nw = Ui.width(name, ts) + 8.0f
        val hint = "as in game: mouse, scroll, click"
        if (nw + Ui.width(hint, Density.small()) < button.x - x - 10.0f) {
            Ui.textMiddle(hint, x + nw, cy, Density.small(), Theme.TEXT_MUTED, false)
        }
        button.draw(label, mx, my, dt, accent, true, true)
    }

    override fun mouseDown(mx: Float, my: Float, button: Int): Boolean {
        if (button == 0 && this.button.contains(mx, my)) {
            module.wheel.openInMenu()
            Popovers.open(TryPopover(module), x, y, w, height())
            return true
        }
        return false
    }

    override fun tooltip(mx: Float, my: Float): String? =
        if (contains(mx, my)) module.wheelSettings.tryIt.description else null

    internal class TryPopover(private val module: WeaponsModule) : Popover() {
        private var closing = false
        private var lastMx = Float.NaN
        private var lastMy = Float.NaN

        override fun preferredW(): Float = 10.0f

        override fun preferredH(): Float = 10.0f

        override fun renderContent(mx: Float, my: Float, dt: Float, accent: Int) {
        }

        override fun render(mx: Float, my: Float, dt: Float, accent: Int) {
            val wheel = module.wheel
            val mc = Minecraft.getMinecraft()
            val menuPx = Ui.px
            val px = mc.displayHeight.toFloat() / 1080.0f
            val renderer = wheel.renderer
            val moved = !lastMx.isNaN() && (mx != lastMx || my != lastMy)
            lastMx = mx
            lastMy = my
            if (moved && wheel.state == WeaponWheel.State.OPEN && renderer.radius > 0.0f && Mouse.isInsideWindow()) {
                val wx = mx * menuPx / px
                val wy = my * menuPx / px
                wheel.pointSelector((wx - renderer.cx) / renderer.radius, (wy - renderer.cy) / renderer.radius)
            }
            renderer.drawInMenu(menuPx)
            if (wheel.state == WeaponWheel.State.CLOSED && !closing) {
                closing = true
                Popovers.close(this)
            }
        }

        override fun contains(mx: Float, my: Float): Boolean = true

        override fun mouseDown(mx: Float, my: Float, button: Int): Boolean {
            val wheel = module.wheel
            if (wheel.state != WeaponWheel.State.OPEN) return true
            if (button == 0) {
                wheel.pickOrCancel()
            } else {
                wheel.cancel(true)
            }
            return true
        }

        override fun wheel(mx: Float, my: Float, wheel: Int): Boolean {
            if (module.wheel.state == WeaponWheel.State.OPEN && wheel != 0) {
                module.wheel.scroll(if (wheel < 0) 1 else -1)
            }
            return true
        }

        override fun wantsKeys(): Boolean = true

        override fun keyTyped(c: Char, key: Int): Boolean {
            val binding = module.wheelSettings.key.binding()
            if (binding != null && key == binding.keyCode && module.wheel.state == WeaponWheel.State.OPEN) {
                module.wheel.pickOrCancel()
            }
            return true
        }

        override fun closed() {
            module.wheel.closeInMenu()
        }
    }
}
