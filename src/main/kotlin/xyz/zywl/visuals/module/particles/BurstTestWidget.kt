/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.particles

import net.minecraft.client.Minecraft
import xyz.zywl.visuals.core.TestDummy
import xyz.zywl.visuals.gui.Theme
import xyz.zywl.visuals.gui.Ui
import xyz.zywl.visuals.gui.widget.Pill
import xyz.zywl.visuals.gui.widget.ToggleWidget
import xyz.zywl.visuals.gui.widget.Widget
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing

internal class BurstTestWidget(private val module: ParticlesModule) : Widget() {
    private val burst = Pill()
    private var knob = -1.0f
    private var repeatHover = 0.0f

    override fun height(): Float = 36.0f

    private fun switchX(): Float = x + w - 28.0f

    private fun overRepeat(mx: Float, my: Float): Boolean {
        val lx = switchX() - 8.0f - Ui.width("Repeat", 8.8f)
        return mx >= lx && mx < x + w && my >= y + 6.0f && my < y + 26.0f
    }

    override fun render(mx: Float, my: Float, dt: Float, accent: Int) {
        module.pageShown()
        val world = Minecraft.getMinecraft().theWorld != null
        Ui.textMiddle("Burst Test", x, y + 10.0f, 10.0f, Theme.TEXT, false)
        val where = when {
            !world -> "Join a world to try it"
            TestDummy.get() != null -> "On the test dummy"
            else -> "Next to you (or on /zywl dummy)"
        }
        Ui.text(where, x, y + 20.0f, 8.2f, Theme.TEXT_DIM)
        val target = if (module.isRepeating()) 1.0f else 0.0f
        knob = if (knob < 0.0f) target else Easing.approach(knob, target, 18.0f, dt)
        repeatHover = Easing.approach(repeatHover, if (overRepeat(mx, my)) 1.0f else 0.0f, 16.0f, dt)
        ToggleWidget.drawSwitch(switchX(), y + 8.5f, 28.0f, 15.0f, knob, accent)
        val label = "Repeat"
        Ui.textMiddle(
            label, switchX() - 8.0f - Ui.width(label, 8.8f), y + 16.0f, 8.8f,
            ColorUtil.lerp(Theme.TEXT_DIM, Theme.TEXT, repeatHover), false
        )
        val b = "Burst"
        burst.layout(switchX() - 18.0f - Ui.width(label, 8.8f) - (Ui.width(b, 8.8f) + 20.0f), y + 6.0f, b)
        burst.draw(b, mx, my, dt, accent, true, world)
    }

    override fun mouseDown(mx: Float, my: Float, button: Int): Boolean {
        if (!contains(mx, my) || button != 0) return false
        if (burst.contains(mx, my)) {
            module.burst()
        } else if (overRepeat(mx, my)) {
            module.setRepeating(!module.isRepeating())
        }
        return true
    }

    override fun tooltip(mx: Float, my: Float): String? = when {
        burst.contains(mx, my) -> "A crit and a sharpness burst, on your screen only (hidden types stay hidden)"
        overRepeat(mx, my) -> "A burst every second while this page is open"
        else -> null
    }
}
