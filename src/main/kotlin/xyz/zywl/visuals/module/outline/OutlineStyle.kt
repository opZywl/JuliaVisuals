/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.outline

import java.util.function.BooleanSupplier
import xyz.zywl.visuals.fx.style.OwnStyle
import xyz.zywl.visuals.setting.SliderSetting

internal abstract class OutlineStyle(key: String, private val body: Body) : OwnStyle(key) {
    class Body(val line: Double, val reach: Double, val power: Double, val fill: Double, val moves: Boolean = true, val light: Double = 100.0)

    private var shown = BooleanSupplier { true }
    private var active = BooleanSupplier { true }
    private var pick = Runnable { }

    val thickness: SliderSetting = percent("thickness", "Thickness", "How thick the line is.", 25.0, 400.0, 100.0)
    val glow: SliderSetting = percent("glow", "Glow", "How strong the light around the line is, and how far it reaches.", 0.0, 200.0, body.light)
    val fill: SliderSetting = percent("fill", "Fill", "How much color lies on the faces of the block.", 0.0, 100.0, body.fill)
    val speed: SliderSetting? =
        if (body.moves) percent("speed", "Speed", "How fast it moves. At zero it stands still.", 0.0, 200.0, 100.0) else null

    protected abstract fun paint(look: OutlineLook)

    protected open fun beyond(look: OutlineLook): Float = 0.0f

    fun settle(title: String, shown: BooleanSupplier, active: BooleanSupplier, pick: Runnable) {
        this.shown = shown
        this.active = active
        this.pick = pick
        entitle(title)
    }

    fun startingSliders(): List<SliderSetting> = listOfNotNull(thickness, glow, speed)

    fun pace(): Double = (speed?.get() ?: 100.0) / 100.0

    fun apply(look: OutlineLook) {
        val slim = look.slimness()
        val light = share(glow)
        look.line = (body.line * thickness.get() / 100.0).toFloat()
        look.reach = (body.reach * (0.55 + 0.45 * light)).toFloat() * slim
        look.power = (body.power * light).toFloat()
        look.fill = share(fill)
        paint(look)
        look.extent = Math.max(Math.max(look.reach, beyond(look)), look.line * 2.0f) + MARGIN
        if (look.breaking == Breaking.HEAT && look.broken > 0.0f) look.extent = Math.max(look.extent, HEAT + HEAT_GROWS * look.broken)
        if (look.burst > 0.0f) look.extent = Math.max(look.extent, BURST)
    }

    final override fun isShown(): Boolean = shown.asBoolean

    final override fun isActive(): Boolean = active.asBoolean

    final override fun show() {
        pick.run()
    }

    private companion object {
        const val MARGIN = 0.03f
        const val HEAT = 0.12f
        const val HEAT_GROWS = 0.55f
        const val BURST = 0.30f
    }
}
