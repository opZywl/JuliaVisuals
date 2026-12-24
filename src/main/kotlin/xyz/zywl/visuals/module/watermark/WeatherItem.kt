/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.watermark

import java.util.function.BooleanSupplier
import net.minecraft.client.Minecraft
import net.minecraft.util.BlockPos
import xyz.zywl.visuals.module.misc.MiscHooks
import xyz.zywl.visuals.module.watermark.IslandIcons.Icon
import xyz.zywl.visuals.module.watermark.IslandStyle.Paint
import xyz.zywl.visuals.module.watermark.data.WeatherService.Kind
import xyz.zywl.visuals.setting.Displayable
import xyz.zywl.visuals.setting.ModeSetting

internal class WeatherItem(wm: WaterMarkModule) : IslandItem(
    wm, "weather", "Local Weather",
    "The weather: your city's real weather, or the world's. (This offline build shows the world's.)",
    Icon.PARTLY
) {
    @JvmField val tint: ModeSetting<WeatherTint>
    @JvmField val unitText: ModeSetting<UnitText>
    private val temp = RollingText()
    private var icon = Icon.CLOUD
    private var kind = Kind.CLOUDS
    private var celsius = 0.0f
    private var shownTemp = Int.MIN_VALUE
    private var hasValue = false
    private var condition = ""
    private var unitW = 0.0f
    private var measuredPx = 0
    private var unitShown = ""
    private var measuredUnit = ""

    init {
        iconChoice(Icon.PARTLY, Icon.PARTLY, Icon.THERMO)
            .tip(Icon.PARTLY, "The weather's own icon: sun or moon, clouds, rain, snow or storm")
            .tip(Icon.THERMO, "A thermometer")
        tint = option(
            ModeSetting("weather.iconColor", "Icon Color", "The icon's color.", WeatherTint::class.java, WeatherTint.ACCENT)
                .visibleWhen<ModeSetting<WeatherTint>>(BooleanSupplier { iconChoice!!.get() != null })
        )
        unitText = option(ModeSetting("weather.unitText", "Unit Text", "What follows the temperature.", UnitText::class.java, UnitText.FULL))
        shared(wm.weatherUnits)
    }

    override fun tick() {
        val mc = Minecraft.getMinecraft()
        val world = mc.theWorld
        val player = mc.thePlayer
        if (world == null || player == null) {
            hasValue = false
            setTemp(Int.MIN_VALUE)
            return
        }
        val pos = BlockPos(player)
        val biome = world.getBiomeGenForCoords(pos)
        val t = biome.getFloatTemperature(pos)
        celsius = t * 25.0f - 5.0f
        val cold = t < 0.15f
        MiscHooks.real {
            val angle = world.getCelestialAngle(1.0f)
            val day = angle < 0.26f || angle > 0.74f
            kind = when {
                world.isThundering() -> Kind.STORM
                world.isRaining() -> if (cold) Kind.SNOW else Kind.RAIN
                day -> Kind.SUN
                else -> Kind.MOON
            }
        }
        condition = describe(kind) + " in this world (" + biome.biomeName + ")"
        hasValue = true
        icon = iconOf(kind)
        val shown = Math.round(if (wm.weatherUnits.get() == WaterMarkModule.Units.FAHRENHEIT) celsius * 9.0f / 5.0f + 32.0f else celsius)
        setTemp(shown)
    }

    override fun panelValue(): String {
        if (!hasValue) return "No weather yet"
        val unit = if (wm.weatherUnits.get() == WaterMarkModule.Units.FAHRENHEIT) "\u00b0F " else "\u00b0C "
        return shownTemp.toString() + unit + describe(kind)
    }

    override fun panelDescription(): String = "Local weather"

    private fun setTemp(t: Int) {
        if (t != shownTemp || temp.get().isEmpty()) {
            shownTemp = t
            temp.set(if (t == Int.MIN_VALUE) "\u2014" else t.toString(), t.toDouble(), wm.rolling())
        }
    }

    private fun weatherColor(s: IslandStyle): Int {
        val c = if (iconChoice!!.get() == Icon.THERMO) {
            when {
                !hasValue -> -3550240
                celsius < 0.0f -> -8402689
                celsius < 15.0f -> -7347264
                celsius < 26.0f -> -15043
                else -> -38070
            }
        } else {
            when (kind) {
                Kind.SUN -> -15043
                Kind.MOON -> -2695425
                Kind.RAIN -> -10833665
                Kind.SNOW -> -1838337
                Kind.STORM -> -5010177
                Kind.CLOUDS -> -3550240
            }
        }
        return IslandStyle.readable(c, s.light, s.glass)
    }

    private fun color(s: IslandStyle, x: Float): Int = when (tint.get()) {
        WeatherTint.WEATHER -> weatherColor(s)
        WeatherTint.SOFT -> s.paint(Paint.SOFT, x)
        WeatherTint.TEXT -> s.paint(Paint.TEXT, x)
        WeatherTint.GLOBAL -> s.paint(Paint.GLOBAL, x)
        WeatherTint.ACCENT -> s.paint(Paint.ACCENT, x)
    }

    override fun frame(dt: Float, d: IslandDraw, s: IslandStyle) {
        temp.update(dt)
    }

    private fun iconSize(s: IslandStyle): Float = s.icon * 1.15f

    override fun iconSpace(s: IslandStyle): Float = if (showsIcon()) iconSize(s) + s.gap else 0.0f

    override fun measure(d: IslandDraw, s: IslandStyle): Float {
        val fahrenheit = wm.weatherUnits.get() == WaterMarkModule.Units.FAHRENHEIT
        val unit = when (unitText.get()) {
            UnitText.OFF -> ""
            UnitText.DEGREE -> "\u00b0"
            UnitText.FULL -> if (fahrenheit) "\u00b0F" else "\u00b0C"
        }
        val px = d.pixels(s.small)
        if (px != measuredPx || unit != measuredUnit) {
            measuredPx = px
            measuredUnit = unit
            unitShown = unit
            unitW = if (unit.isEmpty()) 0.0f else d.width(false, s.small, unit)
        }
        return iconSpace(s) + temp.width(d, false, s.font) + (if (hasValue) unitW else 0.0f)
    }

    override fun draw(d: IslandDraw, s: IslandStyle, x: Float, cy: Float) {
        var cursor = x
        if (showsIcon()) {
            val size = iconSize(s)
            val shown = if (iconChoice!!.get() == Icon.PARTLY) icon else iconChoice!!.get()
            lastIconColor = color(s, cursor + size / 2.0f)
            d.icon(shown, cursor, cy - size / 2.0f, size, lastIconColor)
            cursor += size + s.gap
        }
        temp.draw(d, false, s.font, cursor, cy, if (hasValue) s.text else s.muted)
        if (hasValue && unitW > 0.0f) {
            d.text(false, s.small, unitShown, cursor + temp.width(d, false, s.font), d.middleTop(false, s.font, cy) + 1.0f, s.dim)
        }
    }

    override fun hit(mx: Float, my: Float, x: Float, cy: Float, s: IslandStyle, hit: Hit): Boolean {
        hit.set(this, x - s.pad, cy - s.height / 2.0f, measure(wm.draw(), s) + s.pad * 2.0f, s.height, 0, condition, false)
        return true
    }

    enum class WeatherTint(private val label: String, private val details: String) : Displayable {
        WEATHER("Weather", "Sun yellow, rain blue, snow white... (a thermometer shows how warm it is)"),
        ACCENT("Accent", "The island's accent"),
        SOFT("Soft", "The text color with a touch of the accent"),
        TEXT("Text", "The text color"),
        GLOBAL("Global", "The Global Color");

        override fun displayName(): String = label

        override fun description(): String = details
    }

    enum class UnitText(private val label: String, private val details: String) : Displayable {
        FULL("\u00b0C / \u00b0F", "The degree sign and the unit: 21\u00b0C"),
        DEGREE("\u00b0 only", "Only the degree sign: 21\u00b0"),
        OFF("Off", "Only the number: 21");

        override fun displayName(): String = label

        override fun description(): String = details
    }

    companion object {
        @JvmStatic
        @JvmName("iconOf")
        internal fun iconOf(kind: Kind): Icon = when (kind) {
            Kind.SUN -> Icon.SUN
            Kind.MOON -> Icon.MOON
            Kind.RAIN -> Icon.RAIN
            Kind.SNOW -> Icon.SNOW
            Kind.STORM -> Icon.STORM
            Kind.CLOUDS -> Icon.CLOUD
        }

        private fun describe(kind: Kind): String = when (kind) {
            Kind.SUN -> "Clear"
            Kind.MOON -> "Clear night"
            Kind.RAIN -> "Rain"
            Kind.SNOW -> "Snow"
            Kind.STORM -> "Thunderstorm"
            Kind.CLOUDS -> "Clouds"
        }
    }
}
