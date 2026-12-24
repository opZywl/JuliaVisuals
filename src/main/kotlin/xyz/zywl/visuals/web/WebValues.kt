/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.web

import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.google.gson.JsonPrimitive
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.setting.BooleanSetting
import xyz.zywl.visuals.setting.Choices
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.EnumChoices
import xyz.zywl.visuals.setting.ModeSetting
import xyz.zywl.visuals.setting.PresetSetting
import xyz.zywl.visuals.setting.Setting
import xyz.zywl.visuals.setting.SliderSetting
import xyz.zywl.visuals.setting.TextSetting
import java.math.BigDecimal
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

object WebValues {
    const val TOGGLE = "toggle"
    const val SLIDER = "slider"
    const val CHOICE = "choice"
    const val MULTI_CHOICE = "multiChoice"
    const val COLOR = "color"
    const val TEXT = "text"
    private const val WHITE = "#FFFFFFFF"
    private const val CUSTOM = "custom"
    private const val SELECTED = "selected"

    @JvmStatic
    fun type(s: Setting): String = when (s) {
        is BooleanSetting -> TOGGLE
        is SliderSetting -> SLIDER
        is ModeSetting<*> -> CHOICE
        is ColorSetting -> COLOR
        is EnumChoices -> MULTI_CHOICE
        is TextSetting -> TEXT
        is PresetSetting, is Choices -> CHOICE
        else -> {
            var name = s.javaClass.simpleName
            if (name.isEmpty()) {
                name = s.javaClass.superclass.simpleName
            }
            if (name.endsWith("Setting") && name.length > 7) {
                name = name.substring(0, name.length - 7)
            }
            name[0].lowercaseChar().toString() + name.substring(1)
        }
    }

    @JvmStatic
    fun id(name: String): String = name.trim { it <= ' ' }.lowercase(Locale.ROOT).replace('_', '-').replace(' ', '-')

    @JvmStatic
    fun toWeb(s: Setting, mod: JsonElement?): JsonElement? {
        if (mod == null || mod.isJsonNull) {
            return null
        }
        try {
            when (s) {
                is BooleanSetting -> return JsonPrimitive(mod.asBoolean)
                is SliderSetting -> return JsonPrimitive(number(mod.asDouble))
                is ModeSetting<*> -> {
                    val c = constant(s.values, mod.asString)
                    return if (c == null) null else JsonPrimitive(id(c.name))
                }
                is ColorSetting -> return color(mod.asJsonObject)
                is EnumChoices -> {
                    val out = JsonArray()
                    for (e in mod.asJsonArray) {
                        val c = constant(s.choices(), e.asString) ?: continue
                        out.add(JsonPrimitive(id(c.name)))
                    }
                    return out
                }
                is TextSetting -> return JsonPrimitive(mod.asString)
                is PresetSetting -> {
                    val o = mod.asJsonObject
                    val selected = if (o.has(SELECTED)) o.get(SELECTED).asString else ""
                    for (chip in builtIn(s)) {
                        if (chip.id == selected) {
                            return JsonPrimitive(id(chip.id))
                        }
                    }
                    return JsonPrimitive(CUSTOM)
                }
            }
        } catch (e: RuntimeException) {
            return null
        }
        return copy(mod)
    }

    @JvmStatic
    fun builtIn(s: PresetSetting): List<PresetSetting.Chip> = s.chips().filter { !it.removable && CUSTOM != it.id }

    private fun color(o: JsonObject): JsonObject {
        val mode = if (o.has("mode")) o.get("mode").asString.lowercase(Locale.ROOT) else "static"
        val a = rgba(if (o.has("a")) o.get("a").asString else WHITE)
        val b = rgba(if (o.has("b")) o.get("b").asString else WHITE)
        val chroma = doubleOr(o, "chromaSpeed", 1.0)
        val scroll = doubleOr(o, "scrollSpeed", 0.0)
        val web = JsonObject()
        web.addProperty("mode", mode)
        web.addProperty(COLOR, a)
        val stops = JsonArray()
        stops.add(JsonPrimitive(a))
        stops.add(JsonPrimitive(b))
        web.add("stops", stops)
        web.addProperty("speed", number(if ("gradient" == mode) scroll else chroma))
        val extra = JsonObject()
        extra.addProperty("chromaSpeed", number(chroma))
        extra.addProperty("scrollSpeed", number(scroll))
        extra.addProperty("saturation", number(doubleOr(o, "chromaSaturation", 0.85)))
        extra.addProperty("brightness", number(doubleOr(o, "chromaBrightness", 1.0)))
        extra.addProperty("spread", number(doubleOr(o, "chromaSpread", 0.25)))
        web.add("extra", extra)
        return web
    }

    private fun doubleOr(o: JsonObject, key: String, fallback: Double): Double = if (o.has(key)) o.get(key).asDouble else fallback

    @JvmStatic
    fun toMod(s: Setting, web: JsonElement?): JsonElement? {
        if (web == null || web.isJsonNull) {
            return null
        }
        try {
            when (s) {
                is BooleanSetting -> return if (web.isJsonPrimitive && web.asJsonPrimitive.isBoolean) JsonPrimitive(web.asBoolean) else null
                is SliderSetting -> {
                    if (!web.isJsonPrimitive || !web.asJsonPrimitive.isNumber) {
                        return null
                    }
                    return JsonPrimitive(max(s.min, min(s.max, web.asDouble)))
                }
                is ModeSetting<*> -> {
                    val c = constant(s.values, web.asString)
                    return if (c == null) null else JsonPrimitive(c.name)
                }
                is ColorSetting -> return if (web.isJsonObject) modColor(s, web.asJsonObject) else null
                is EnumChoices -> {
                    val out = JsonArray()
                    for (e in web.asJsonArray) {
                        val c = constant(s.choices(), e.asString) ?: continue
                        out.add(JsonPrimitive(c.name))
                    }
                    return out
                }
                is TextSetting -> return if (web.isJsonPrimitive) JsonPrimitive(web.asString) else null
                is Choices -> {
                    val value = web.asString
                    return if (s.choices().any { it[0] == value }) JsonPrimitive(value) else null
                }
                is PresetSetting -> {
                    val value = web.asString
                    val o = JsonObject()
                    o.addProperty(SELECTED, CUSTOM)
                    for (chip in builtIn(s)) {
                        if (id(chip.id) == value || chip.id == value) {
                            o.addProperty(SELECTED, chip.id)
                        }
                    }
                    return o
                }
            }
        } catch (e: RuntimeException) {
            return null
        }
        return copy(web)
    }

    private fun modColor(s: ColorSetting, web: JsonObject): JsonObject? {
        val modeName = if (web.has("mode")) web.get("mode").asString.uppercase(Locale.ROOT) else "STATIC"
        val m = ColorSetting.Mode.values().firstOrNull { it.name == modeName }
        if (m == null || (m == ColorSetting.Mode.GLOBAL && !s.allowsGlobal())) {
            return null
        }
        val stops = if (web.has("stops") && web.get("stops").isJsonArray) web.getAsJsonArray("stops") else JsonArray()
        var a = if (web.has(COLOR)) web.get(COLOR).asString else null
        val b = if (stops.size() >= 2) stops.get(stops.size() - 1).asString else null
        if (m == ColorSetting.Mode.GRADIENT && stops.size() >= 2) {
            a = stops.get(0).asString
        }
        val extra = if (web.has("extra") && web.get("extra").isJsonObject) web.getAsJsonObject("extra") else JsonObject()
        val o = JsonObject()
        o.addProperty("mode", m.name)
        if (a != null) {
            o.addProperty("a", argb(a))
        }
        if (b != null) {
            o.addProperty("b", argb(b))
        }
        val speed = if (web.has("speed") && web.get("speed").isJsonPrimitive) web.get("speed").asDouble else null
        val chroma = if (m == ColorSetting.Mode.CHROMA && speed != null) speed else num(extra, "chromaSpeed")
        val scroll = if (m == ColorSetting.Mode.GRADIENT && speed != null) speed else num(extra, "scrollSpeed")
        if (chroma != null) {
            o.addProperty("chromaSpeed", chroma)
        }
        if (scroll != null) {
            o.addProperty("scrollSpeed", scroll)
        }
        val saturation = num(extra, "saturation")
        if (saturation != null) {
            o.addProperty("chromaSaturation", saturation)
            o.addProperty("chromaBrightness", num(extra, "brightness") ?: 1.0)
        }
        val spread = num(extra, "spread")
        if (spread != null) {
            o.addProperty("chromaSpread", spread)
        }
        return o
    }

    private fun constant(constants: Array<out Enum<*>>, value: String): Enum<*>? =
        constants.firstOrNull { it.name == value }
            ?: constants.firstOrNull { id(it.name) == value || it.name.equals(value, ignoreCase = true) }

    private fun num(o: JsonObject, key: String): Double? {
        val e = o.get(key) ?: return null
        return if (e.isJsonPrimitive && e.asJsonPrimitive.isNumber) e.asDouble else null
    }

    @JvmStatic
    fun rgba(argb: String): String = rgba(ColorUtil.parseHex(argb, -1))

    @JvmStatic
    fun rgba(c: Int): String = String.format(Locale.ROOT, "#%06X%02X", c and 0xFFFFFF, (c ushr 24) and 0xFF)

    private fun argb(rgba: String): String {
        val trimmed = rgba.trim { it <= ' ' }
        var s = if (trimmed.startsWith("#")) trimmed.substring(1) else trimmed
        if (s.length == 6) {
            s += "FF"
        }
        if (s.length != 8) {
            throw IllegalArgumentException(rgba)
        }
        val v = s.toLong(16)
        return ColorUtil.toHexArgb((((v and 0xFFL) shl 24) or (v ushr 8)).toInt())
    }

    @JvmStatic
    fun number(v: Double): Double {
        if (v.isNaN() || v.isInfinite()) {
            return 0.0
        }
        val f = v.toFloat()
        if (f.toDouble() == v) {
            return f.toString().toDouble()
        }
        return BigDecimal(v.toString()).toDouble()
    }

    private fun copy(e: JsonElement): JsonElement = JsonParser().parse(e.toString())
}
