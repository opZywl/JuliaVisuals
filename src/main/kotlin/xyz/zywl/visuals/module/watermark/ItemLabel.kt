/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.watermark

import xyz.zywl.visuals.setting.BooleanSetting
import xyz.zywl.visuals.setting.Displayable
import xyz.zywl.visuals.setting.ModeSetting
import xyz.zywl.visuals.setting.TextSetting
import java.util.function.BooleanSupplier

internal class ItemLabel(
    item: IslandItem,
    showId: String,
    prefix: String,
    defaultText: String,
    on: Boolean,
    defaultPlace: Place
) {
    private var shownText = ""
    private var measuredText: String? = null
    private var measuredPlace: Place? = null
    private var measuredPx = 0
    private var width = 0.0f

    @JvmField val show: BooleanSetting = item.option(
        BooleanSetting(showId, "Show Label", "Writes \"$defaultText\" (or your own text) next to the value.", on)
    )
    private val shown = BooleanSupplier { show.get() }

    @JvmField val text: TextSetting = item.option(
        TextSetting("$prefix.labelText", "Label", "What the label says (at most 16 characters).", defaultText, MAX_LENGTH)
            .visibleWhen<TextSetting>(shown)
    )
    @JvmField val place: ModeSetting<Place> = item.option(
        ModeSetting("$prefix.labelPlace", "Label Side", "Before or after the value.", Place::class.java, defaultPlace)
            .visibleWhen<ModeSetting<Place>>(shown)
    )

    fun visible(): Boolean = show.get() && text.get().trim { it <= ' ' }.isNotEmpty()

    fun before(): Boolean = visible() && place.get() == Place.BEFORE

    fun after(): Boolean = visible() && place.get() == Place.AFTER

    fun width(d: IslandDraw, s: IslandStyle): Float {
        if (!visible()) return 0.0f
        val t = text.get()
        val p = place.get()
        val px = d.pixels(s.small)
        if (px != measuredPx || t != measuredText || p != measuredPlace) {
            measuredPx = px
            measuredText = t
            measuredPlace = p
            val trimmed = t.trim { it <= ' ' }
            shownText = if (p == Place.BEFORE) "$trimmed " else " $trimmed"
            width = d.width(false, s.small, shownText)
        }
        return width
    }

    fun draw(d: IslandDraw, s: IslandStyle, x: Float, cy: Float): Float {
        val w = width(d, s)
        if (w <= 0.0f) return x
        val y = if (measuredPlace == Place.BEFORE) d.middleTop(false, s.small, cy) else {
            d.sameBaseline(false, s.font, d.middleTop(false, s.font, cy), s.small)
        }
        d.text(false, s.small, shownText, x, y, s.dim)
        return x + w
    }

    enum class Place(private val label: String, private val details: String) : Displayable {
        BEFORE("Before", "Before the value: \"fps 144\""),
        AFTER("After", "After the value: \"144 fps\"");

        override fun displayName(): String = label

        override fun description(): String = details
    }

    companion object {
        const val MAX_LENGTH = 16
    }
}
