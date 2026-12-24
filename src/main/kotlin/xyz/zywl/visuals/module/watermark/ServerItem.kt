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

internal class ServerItem(wm: WaterMarkModule) : IslandItem(
    wm, "server", "Server IP", "The server you play on.", Icon.GLOBE,
) {
    private var text = ""
    private var textW = 0.0f
    private var measuredPx = 0
    private var measured: String? = null

    init {
        icons(Icon.GLOBE, Icon.GLOBE, Icon.SERVER, Icon.WIFI, Icon.PIN)
    }

    @JvmField val label = ItemLabel(this, "server.label", "server", "IP", false, ItemLabel.Place.BEFORE)
    @JvmField val streamer: BooleanSetting = option(
        BooleanSetting("server.streamer", "Streamer Mode", "Shows the server's name from your server list (or \"Hidden\") instead of its address.", false),
    )

    override fun tick() {
        text = Companion.label(Minecraft.getMinecraft(), streamer.get())
    }

    override fun panelValue(): String = text

    override fun panelDescription(): String = "The server's address"

    override fun measure(d: IslandDraw, s: IslandStyle): Float {
        val px = d.pixels(s.font)
        if (px != measuredPx || text != measured) {
            measuredPx = px
            measured = text
            textW = d.width(false, s.font, text)
        }
        return iconSpace(s) + label.width(d, s) + textW
    }

    override fun draw(d: IslandDraw, s: IslandStyle, x: Float, cy: Float) {
        var cursor = drawIcon(d, s, x, cy)
        if (label.before()) cursor = label.draw(d, s, cursor, cy)
        d.textMiddle(false, s.font, text, cursor, cy, s.text)
        if (label.after()) label.draw(d, s, cursor + textW, cy)
    }

    override fun hit(mx: Float, my: Float, x: Float, cy: Float, s: IslandStyle, hit: Hit): Boolean {
        hit.set(
            this, x - s.pad, cy - s.height / 2.0f, measure(wm.draw(), s) + s.pad * 2.0f, s.height, 0,
            if (streamer.get()) "Streamer mode: the address is hidden" else "Server address", false,
        )
        return true
    }

    companion object {
        @JvmStatic
        fun label(mc: Minecraft, streamer: Boolean): String {
            if (mc.theWorld == null) return "Menu"
            if (mc.isSingleplayer()) return "Singleplayer"
            val data = mc.getCurrentServerData() ?: return "Multiplayer"
            if (data.func_181041_d()) return "LAN"
            if (streamer) {
                val name = data.serverName
                val trimmed = name?.trim { it <= ' ' }
                return if (name == null || trimmed.isNullOrEmpty() || name.equals(data.serverIP, ignoreCase = true) || name == "Minecraft Server") {
                    "Hidden"
                } else {
                    trimmed
                }
            }
            return data.serverIP ?: "Multiplayer"
        }
    }
}
