/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.watermark

import net.minecraft.client.Minecraft
import xyz.zywl.visuals.module.watermark.IslandIcons.Icon
import xyz.zywl.visuals.setting.BooleanSetting
import xyz.zywl.visuals.setting.SliderSetting
import java.util.Locale

internal class BpsItem(wm: WaterMarkModule) : IslandItem(wm, "bps", "BPS", "Your speed in blocks per second.", Icon.SPEED) {
    private val value = RollingText()
    private val samples = DoubleArray(10)
    private var count = 0
    private var next = 0
    private var lastShown = Double.NaN

    init {
        icons(Icon.SPEED, Icon.SPEED, Icon.ARROWS, Icon.BOLT)
    }

    @JvmField val label = ItemLabel(this, "bps.label", "bps", "b/s", true, ItemLabel.Place.AFTER)
    @JvmField val vertical = option(
        BooleanSetting("bps.vertical", "Include Vertical Movement", "Counts jumping and falling too (off: only horizontal speed).", false)
    )
    @JvmField val decimals = option(SliderSetting("bps.decimals", "Decimals", "Digits after the point.", 0.0, 2.0, 1.0, 1.0))

    override fun tick() {
        val player = Minecraft.getMinecraft().thePlayer
        var speed = 0.0
        if (player != null) {
            val dx = player.posX - player.lastTickPosX
            val dz = player.posZ - player.lastTickPosZ
            val dy = if (vertical.get()) player.posY - player.lastTickPosY else 0.0
            speed = Math.sqrt(dx * dx + dy * dy + dz * dz) * 20.0
            if (speed > 200.0) speed = 0.0
        }
        samples[next] = speed
        next = (next + 1) % samples.size
        count = Math.min(count + 1, samples.size)
        val average = sampleAverage()
        val dec = decimals.getInt()
        val factor = Math.pow(10.0, dec.toDouble())
        val rounded = Math.round(average * factor).toDouble() / factor
        if (rounded != lastShown || value.get().isEmpty()) {
            lastShown = rounded
            value.set(String.format(Locale.ROOT, "%.${dec}f", rounded), rounded, wm.rolling())
        }
    }

    override fun panelValue(): String? = value.get().takeIf { it.isNotEmpty() }?.let { "$it b/s" }

    override fun panelDescription(): String = "Your speed"

    fun reset() {
        count = 0
        next = 0
    }

    fun speedForTest(): Double = sampleAverage()

    private fun sampleAverage(): Double {
        var sum = 0.0
        for (i in 0 until count) sum += samples[i]
        return if (count == 0) 0.0 else sum / count
    }

    override fun frame(dt: Float, d: IslandDraw, s: IslandStyle) {
        value.update(dt)
    }

    override fun measure(d: IslandDraw, s: IslandStyle): Float =
        iconSpace(s) + label.width(d, s) + value.width(d, false, s.font)

    override fun draw(d: IslandDraw, s: IslandStyle, x: Float, cy: Float) {
        var cursor = drawIcon(d, s, x, cy)
        if (label.before()) cursor = label.draw(d, s, cursor, cy)
        value.draw(d, false, s.font, cursor, cy, s.text)
        if (label.after()) label.draw(d, s, cursor + value.width(d, false, s.font), cy)
    }

    override fun hit(mx: Float, my: Float, x: Float, cy: Float, s: IslandStyle, hit: Hit): Boolean {
        hit.set(
            this, x - s.pad, cy - s.height / 2.0f, measure(wm.draw(), s) + s.pad * 2.0f, s.height, 0,
            if (vertical.get()) "Blocks per second (all directions)" else "Blocks per second (horizontal)", false
        )
        return true
    }
}
