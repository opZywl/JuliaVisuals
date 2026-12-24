/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.watermark

import java.util.function.BooleanSupplier
import net.minecraft.client.Minecraft
import xyz.zywl.visuals.setting.BooleanSetting
import xyz.zywl.visuals.setting.ModeSetting

internal class PingItem(wm: WaterMarkModule) : IslandItem(
    wm, "ping", "Ping", "Your ping, from the server's tab list (nothing is sent to measure it).", IslandIcons.Icon.SIGNAL
) {
    private val value = RollingText()
    private var ping = -1

    init {
        icons(IslandIcons.Icon.SIGNAL, IslandIcons.Icon.SIGNAL, IslandIcons.Icon.WIFI, IslandIcons.Icon.CHART, IslandIcons.Icon.BOLT)
            .tip(IslandIcons.Icon.SIGNAL, "Signal bars: as many lit as your connection is good")
    }

    @JvmField val qualityColors = option(
        BooleanSetting("ping.qualityColors", "Quality Colors", "The icon turns green, yellow, orange or red with your ping.", true)
            .visibleWhen<BooleanSetting>(BooleanSupplier { iconChoice!!.get() != null })
    )

    init {
        iconTint!!.visibleWhen<ModeSetting<WaterMarkModule.IconTint>>(BooleanSupplier { !qualityColors.get() })
    }

    @JvmField val label = ItemLabel(this, "ping.label", "ping", "ms", true, ItemLabel.Place.AFTER)

    override fun available(): Boolean {
        val mc = Minecraft.getMinecraft()
        return mc.theWorld != null && !mc.isSingleplayer()
    }

    override fun tick() {
        val mc = Minecraft.getMinecraft()
        var p = -1
        if (mc.thePlayer != null && mc.getNetHandler() != null) {
            val info = mc.getNetHandler().getPlayerInfo(mc.thePlayer.getUniqueID())
            if (info != null) {
                p = info.getResponseTime()
            }
        }
        if (p != ping || value.get().isEmpty()) {
            ping = p
            value.set(if (p <= 0) "\u2014" else p.toString(), p.toDouble(), wm.rolling())
        }
    }

    override fun frame(dt: Float, d: IslandDraw, s: IslandStyle) {
        value.update(dt)
    }

    override fun panelValue(): String {
        val mc = Minecraft.getMinecraft()
        if (mc.theWorld == null) {
            return "Shows on a server"
        }
        if (mc.isSingleplayer()) {
            return "Hidden in singleplayer"
        }
        return if (ping <= 0) "Not reported yet" else "$ping ms"
    }

    override fun panelDescription(): String = "Your ping"

    private fun iconWidth(s: IslandStyle): Float =
        if (iconChoice!!.get() == IslandIcons.Icon.SIGNAL) s.icon * 0.95f else s.icon

    override fun iconSpace(s: IslandStyle): Float = if (showsIcon()) iconWidth(s) + s.gap else 0.0f

    override fun measure(d: IslandDraw, s: IslandStyle): Float =
        iconSpace(s) + label.width(d, s) + value.width(d, false, s.font)

    private fun quality(): Int = when {
        ping <= 0 -> 0
        ping < 80 -> 4
        ping < 150 -> 3
        ping < 250 -> 2
        else -> 1
    }

    private fun color(): Int = when (quality()) {
        4 -> GOOD
        3 -> OK
        2 -> SLOW
        1 -> BAD
        else -> 0
    }

    override fun draw(d: IslandDraw, s: IslandStyle, x: Float, cy: Float) {
        var cursor = x
        if (showsIcon()) {
            val q = quality()
            val w = iconWidth(s)
            val lit = if (q == 0) s.muted else if (qualityColors.get()) color() else iconColor(s, cursor + w / 2.0f)
            if (iconChoice!!.get() == IslandIcons.Icon.SIGNAL) {
                val bw = w / 4.0f * 0.62f
                val step = w / 4.0f
                val h = s.icon
                for (i in 0 until 4) {
                    val bh = h * (0.34f + 0.22f * i.toFloat())
                    d.rect(cursor + i.toFloat() * step, cy + h / 2.0f - bh, bw, bh, if (i < q) lit else (s.muted and 0xFFFFFF) or 0x66000000)
                }
            } else {
                d.icon(iconChoice!!.get(), cursor, cy - s.icon / 2.0f, s.icon, lit)
            }
            cursor += w + s.gap
        }
        if (label.before()) {
            cursor = label.draw(d, s, cursor, cy)
        }
        value.draw(d, false, s.font, cursor, cy, s.text)
        if (label.after()) {
            label.draw(d, s, cursor + value.width(d, false, s.font), cy)
        }
    }

    override fun hit(mx: Float, my: Float, x: Float, cy: Float, s: IslandStyle, hit: Hit): Boolean {
        val tip = when {
            ping <= 0 -> "Ping: not reported yet"
            ping < 80 -> "Ping: good"
            ping < 150 -> "Ping: fine"
            ping < 250 -> "Ping: slow"
            else -> "Ping: bad"
        }
        hit.set(this, x - s.pad, cy - s.height / 2.0f, measure(wm.draw(), s) + s.pad * 2.0f, s.height, 0, tip, false)
        return true
    }

    private companion object {
        const val GOOD = -10755203
        const val OK = -3611813
        const val SLOW = -19129
        const val BAD = -42406
    }
}
