/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.watermark

import xyz.zywl.visuals.module.watermark.IslandIcons.Icon
import xyz.zywl.visuals.setting.BooleanSetting
import xyz.zywl.visuals.setting.Displayable
import xyz.zywl.visuals.setting.ModeSetting
import java.util.Calendar

internal class TimeItem(wm: WaterMarkModule) :
    IslandItem(wm, "time", "Local Time", "Your computer's clock.", Icon.CLOCK) {
    private val value = RollingText()
    private val calendar = Calendar.getInstance()
    private val sb = StringBuilder(12)
    private var ampm = ""
    private var ampmW = 0.0f
    private var measuredAmpm = ""
    private var measuredPx = 0

    init {
        icons(Icon.CLOCK, Icon.CLOCK, Icon.HOURGLASS)
    }

    @JvmField val label = ItemLabel(this, "time.label", "time", "Time", false, ItemLabel.Place.BEFORE)
    @JvmField val format = option(ModeSetting("time.format", "Format", "24 or 12 hours.", Format::class.java, Format.H24))
    @JvmField val ampmText = option(
        BooleanSetting("time.ampm", "AM/PM", "Writes AM or PM after a 12-hour time.", true)
            .visibleWhen<BooleanSetting> { format.get() == Format.H12 }
    )
    @JvmField val seconds = option(BooleanSetting("time.seconds", "Show Seconds", "Adds the seconds.", false))
    @JvmField val blink = option(BooleanSetting("time.blink", "Blinking Colon", "The colon blinks every second.", false))

    override fun tick() {
        calendar.timeInMillis = System.currentTimeMillis()
        val h = calendar.get(Calendar.HOUR_OF_DAY)
        val m = calendar.get(Calendar.MINUTE)
        val sec = calendar.get(Calendar.SECOND)

        sb.setLength(0)
        if (format.get() == Format.H12) {
            val h12 = if (h % 12 == 0) 12 else h % 12
            sb.append(h12)
            ampm = if (!ampmText.get()) "" else if (h < 12) " AM" else " PM"
        } else {
            if (h < 10) sb.append('0')
            sb.append(h)
            ampm = ""
        }
        sb.append(':')
        if (m < 10) sb.append('0')
        sb.append(m)
        if (seconds.get()) {
            sb.append(':')
            if (sec < 10) sb.append('0')
            sb.append(sec)
        }
        if (!value.get().contentEquals(sb)) {
            value.set(sb.toString(), (h * 3600 + m * 60 + sec).toDouble(), wm.rolling())
        }
    }

    override fun frame(dt: Float, d: IslandDraw, s: IslandStyle) {
        value.update(dt)
    }

    override fun panelValue(): String? = value.get().takeIf { it.isNotEmpty() }?.let { it + ampm }

    override fun panelDescription(): String = "Your clock"

    override fun measure(d: IslandDraw, s: IslandStyle): Float {
        val px = d.pixels(s.small)
        if (px != measuredPx || ampm != measuredAmpm) {
            measuredPx = px
            measuredAmpm = ampm
            ampmW = if (ampm.isEmpty()) 0.0f else d.width(false, s.small, ampm)
        }
        return iconSpace(s) + label.width(d, s) + value.width(d, false, s.font) + ampmW
    }

    override fun draw(d: IslandDraw, s: IslandStyle, x: Float, cy: Float) {
        var cursor = drawIcon(d, s, x, cy)
        if (label.before()) cursor = label.draw(d, s, cursor, cy)
        if (blink.get()) {
            val alpha = if (System.currentTimeMillis() % 1000L < 500L) 1.0f else 0.2f
            value.drawBlinking(d, false, s.font, cursor, cy, s.text, alpha)
        } else {
            value.draw(d, false, s.font, cursor, cy, s.text)
        }
        cursor += value.width(d, false, s.font)
        if (ampm.isNotEmpty()) {
            val baseline = d.sameBaseline(false, s.font, d.middleTop(false, s.font, cy), s.small)
            d.text(false, s.small, ampm, cursor, baseline, s.dim)
            cursor += ampmW
        }
        if (label.after()) label.draw(d, s, cursor, cy)
    }

    override fun hit(mx: Float, my: Float, x: Float, cy: Float, s: IslandStyle, hit: Hit): Boolean {
        hit.set(this, x - s.pad, cy - s.height / 2.0f, measure(wm.draw(), s) + s.pad * 2.0f, s.height, 0, "Local time", false)
        return true
    }

    enum class Format(private val label: String, private val details: String) : Displayable {
        H24("24h", "13:05"),
        H12("12h", "1:05 PM");

        override fun displayName(): String = label

        override fun description(): String = details
    }
}
