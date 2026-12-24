/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.setting

import com.google.gson.JsonElement
import com.google.gson.JsonObject
import xyz.zywl.visuals.core.ClientClock
import xyz.zywl.visuals.render.ColorUtil

class ColorSetting private constructor(
    id: String,
    name: String,
    description: String,
    mode: Mode,
    colorA: Int,
    colorB: Int,
    chromaSpeed: Double,
    private val allowGlobal: Boolean
) : Setting(id, name, description) {
    private var secondary = false
    private var skipSetAll = false
    private val defaultMode: Mode = if (!allowGlobal && mode == Mode.GLOBAL) Mode.STATIC else mode
    private val defaultA = colorA
    private val defaultB = colorB
    private val defaultSpeed = chromaSpeed
    private val defaultScroll = 0.0
    private val defaultSaturation = 0.85f
    private val defaultBrightness = 1.0f
    private val defaultSpread = 0.25f
    private var currentMode = defaultMode
    private var a = colorA
    private var b = colorB
    private var speed = chromaSpeed
    private var scroll = 0.0
    private var saturation = defaultSaturation
    private var brightness = defaultBrightness
    private var spread = defaultSpread
    private val gradientLut = IntArray(LUT_SIZE)
    private var lutDirty = true
    private val hsvA = FloatArray(3)

    init {
        ColorUtil.toHsv(colorA, hsvA)
    }

    constructor(id: String, name: String, description: String, defaultColor: Int) :
        this(id, name, description, Mode.GLOBAL, defaultColor, ColorUtil.core(defaultColor), 1.0)

    constructor(id: String, name: String, description: String, mode: Mode, colorA: Int, colorB: Int, chromaSpeed: Double) :
        this(id, name, description, mode, colorA, colorB, chromaSpeed, true)

    var mode: Mode
        get() = currentMode
        set(value) {
            if (value == currentMode || (value == Mode.GLOBAL && !allowGlobal)) {
                return
            }
            currentMode = value
            fireChanged()
        }

    var colorA: Int
        get() = a
        set(color) {
            if (color != a) {
                a = color
                ColorUtil.toHsv(a, hsvA)
                lutDirty = true
                fireChanged()
            }
        }

    val defaultColorA: Int
        get() = defaultA

    var colorB: Int
        get() = b
        set(color) {
            if (color != b) {
                b = color
                lutDirty = true
                fireChanged()
            }
        }

    var chromaSpeed: Double
        get() = speed
        set(value) {
            val clamped = Math.max(MIN_SPEED, Math.min(MAX_SPEED, Math.round(value * 20.0).toDouble() / 20.0))
            if (clamped != speed) {
                speed = clamped
                fireChanged()
            }
        }

    var scrollSpeed: Double
        get() = scroll
        set(value) {
            val clamped = Math.max(0.0, Math.min(MAX_SCROLL, Math.round(value * 20.0).toDouble() / 20.0))
            if (clamped != scroll) {
                scroll = clamped
                fireChanged()
            }
        }

    var chromaSaturation: Float
        get() = saturation
        set(value) {
            val clamped = clamp01(Math.round(value * 100.0f).toFloat() / 100.0f)
            if (clamped != saturation) {
                saturation = clamped
                fireChanged()
            }
        }

    var chromaBrightness: Float
        get() = brightness
        set(value) {
            val clamped = Math.max(0.1f, clamp01(Math.round(value * 100.0f).toFloat() / 100.0f))
            if (clamped != brightness) {
                brightness = clamped
                fireChanged()
            }
        }

    var chromaSpread: Float
        get() = spread
        set(value) {
            val clamped = clamp01(Math.round(value * 100.0f).toFloat() / 100.0f)
            if (clamped != spread) {
                spread = clamped
                fireChanged()
            }
        }

    val displayColor: Int
        get() = when (currentMode) {
            Mode.GLOBAL -> {
                val main = global
                if (main == null || main === this) a else main.displayColor
            }
            Mode.CHROMA -> chroma(0.0f, clock())
            Mode.GRADIENT -> gradient(scrolled(0.0f, clock()))
            Mode.STATIC -> a
        }

    val effectiveMode: Mode
        get() {
            val main = global
            return if (currentMode == Mode.GLOBAL && main != null && main !== this) main.mode else currentMode
        }

    fun secondary(): ColorSetting {
        secondary = true
        return this
    }

    fun allowsGlobal(): Boolean = allowGlobal

    fun skipSetAll(): ColorSetting {
        skipSetAll = true
        return this
    }

    fun followsSetAll(): Boolean = allowGlobal && !skipSetAll

    fun getColor(position: Float): Int = getColor(position, clock())

    fun getColor(position: Float, time: Double): Int {
        return when (currentMode) {
            Mode.GLOBAL -> {
                val main = global
                if (main == null || main === this) {
                    a
                } else {
                    val color = main.getColor(position, time)
                    if (secondary && main.mode == Mode.STATIC) ColorUtil.core(color) else color
                }
            }
            Mode.GRADIENT -> gradient(scrolled(position, time))
            Mode.CHROMA -> chroma(position, time)
            Mode.STATIC -> a
        }
    }

    internal fun setModeQuietly(mode: Mode) {
        currentMode = mode
    }

    private fun scrolled(position: Float, time: Double): Float {
        if (scroll <= 0.0) {
            return position
        }
        var p = position.toDouble() + time * scroll * 0.25
        p -= Math.floor(p / 2.0) * 2.0
        return (if (p > 1.0) 2.0 - p else p).toFloat()
    }

    private fun gradient(position: Float): Int {
        if (lutDirty) {
            for (i in 0 until LUT_SIZE) {
                gradientLut[i] = ColorUtil.lerpOklab(a, b, i.toFloat() / (LUT_SIZE - 1).toFloat())
            }
            lutDirty = false
        }
        val p = if (position < 0.0f) 0.0f else if (position > 1.0f) 1.0f else position
        val f = p * (LUT_SIZE - 1).toFloat()
        val i = f.toInt()
        if (i >= LUT_SIZE - 1) {
            return gradientLut[LUT_SIZE - 1]
        }
        return ColorUtil.lerp(gradientLut[i], gradientLut[i + 1], f - i.toFloat())
    }

    private fun chroma(position: Float, time: Double): Int {
        val hue = hsvA[0].toDouble() + time * speed * 0.2 + (position * spread).toDouble()
        return ColorUtil.withAlpha(ColorUtil.hsv((hue - Math.floor(hue)).toFloat(), saturation, brightness), ColorUtil.alpha(a))
    }

    override fun reset() {
        mode = defaultMode
        colorA = defaultA
        colorB = defaultB
        chromaSpeed = defaultSpeed
        scrollSpeed = defaultScroll
        chromaSaturation = defaultSaturation
        chromaBrightness = defaultBrightness
        chromaSpread = defaultSpread
    }

    override fun toJson(): JsonElement {
        val o = JsonObject()
        o.addProperty("mode", currentMode.name)
        o.addProperty("a", ColorUtil.toHexArgb(a))
        o.addProperty("b", ColorUtil.toHexArgb(b))
        o.addProperty("chromaSpeed", speed)
        o.addProperty("scrollSpeed", scroll)
        o.addProperty("chromaSaturation", saturation)
        o.addProperty("chromaBrightness", brightness)
        o.addProperty("chromaSpread", spread)
        return o
    }

    override fun fromJson(json: JsonElement?) {
        if (json == null || !json.isJsonObject) {
            return
        }
        val o = json.asJsonObject
        try {
            if (o.has("mode")) {
                val wanted = o.get("mode").asString
                for (candidate in Mode.values()) {
                    if (candidate.name.equals(wanted, ignoreCase = true)) {
                        mode = candidate
                    }
                }
            }
            if (o.has("a")) {
                colorA = ColorUtil.parseHex(o.get("a").asString, a)
            }
            if (o.has("b")) {
                colorB = ColorUtil.parseHex(o.get("b").asString, b)
            }
            if (o.has("chromaSpeed")) {
                chromaSpeed = o.get("chromaSpeed").asDouble
            }
            if (o.has("scrollSpeed")) {
                scrollSpeed = o.get("scrollSpeed").asDouble
            }
            if (o.has("chromaSaturation")) {
                chromaSaturation = o.get("chromaSaturation").asFloat
                chromaBrightness = if (o.has("chromaBrightness")) o.get("chromaBrightness").asFloat else brightness
            } else {
                chromaSaturation = Math.max(hsvA[1], 0.55f)
                chromaBrightness = Math.max(hsvA[2], 0.75f)
            }
            if (o.has("chromaSpread")) {
                chromaSpread = o.get("chromaSpread").asFloat
            }
        } catch (ignored: RuntimeException) {
        }
    }

    enum class Mode(private val displayName: String, private val description: String) : Displayable {
        GLOBAL("Global", "Follows the Global Color in Settings"),
        STATIC("Static", "One color"),
        GRADIENT("Gradient", "Blend two colors across the effect"),
        CHROMA("Chroma", "Hue cycles through the rainbow");

        override fun displayName(): String = displayName

        override fun description(): String = description
    }

    companion object {
        const val MIN_SPEED = 0.1
        const val MAX_SPEED = 3.0
        const val MAX_SCROLL = 3.0
        private const val LUT_SIZE = 64

        @JvmStatic
        var global: ColorSetting? = null

        @JvmStatic
        fun global(id: String, name: String, description: String, mode: Mode, colorA: Int, colorB: Int, chromaSpeed: Double): ColorSetting {
            return ColorSetting(id, name, description, mode, colorA, colorB, chromaSpeed, false)
        }

        @JvmStatic
        fun clock(): Double = ClientClock.seconds()

        private fun clamp01(v: Float): Float = if (v < 0.0f) 0.0f else if (v > 1.0f) 1.0f else v
    }
}
