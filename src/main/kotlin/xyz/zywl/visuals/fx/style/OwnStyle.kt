/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.fx.style

import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.setting.BooleanSetting
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.ModeSetting
import xyz.zywl.visuals.setting.Setting
import xyz.zywl.visuals.setting.SettingStyle
import xyz.zywl.visuals.setting.SliderSetting

internal abstract class OwnStyle(@JvmField val key: String) : SettingStyle {
    private val own = ArrayList<Setting>()
    private var title = key

    @JvmField val signature = Signature()

    val settings: List<Setting>
        get() = own

    protected fun entitle(title: String) {
        this.title = title
        for (setting in own) setting.group<Setting>(title).ownedBy<Setting>(this)
    }

    final override fun styleName(): String = title

    final override fun isMultiple(): Boolean = false

    final override fun foundElsewhereByNameOnly(): Boolean = true

    fun swatch(): Int {
        var first = 0
        for (setting in own) {
            val shown = (setting as? ColorSetting ?: continue).displayColor or OPAQUE
            if (ColorUtil.luminance(shown) >= SWATCH_LEAST) return shown
            if (first == 0) first = shown
        }
        return if (first == 0) -1 else first
    }

    fun accent(): Int {
        var best = NEUTRAL_ACCENT
        var most = ACCENT_LEAST
        for (setting in own) {
            val shown = (setting as? ColorSetting ?: continue).displayColor or OPAQUE
            val v = vivid(shown)
            if (v <= most) continue
            most = v
            best = shown
        }
        return best
    }

    protected fun <S : Setting> keep(setting: S): S {
        own.add(setting)
        return setting
    }

    protected fun color(id: String, name: String, description: String, rgb: Int): ColorSetting {
        val argb = OPAQUE or rgb
        val setting = ColorSetting("$key.$id", name, description, ColorSetting.Mode.STATIC, argb, argb, 1.0)
        signature.add(setting, argb)
        return keep(setting)
    }

    protected fun percent(id: String, name: String, description: String, min: Double, max: Double, value: Double): SliderSetting =
        keep(SliderSetting("$key.$id", name, description, min, max, value, 5.0).unit("%"))

    protected fun count(id: String, name: String, description: String, min: Int, max: Int, value: Int): SliderSetting =
        keep(SliderSetting("$key.$id", name, description, min.toDouble(), max.toDouble(), value.toDouble(), 1.0))

    protected fun toggle(id: String, name: String, description: String, value: Boolean): BooleanSetting =
        keep(BooleanSetting("$key.$id", name, description, value))

    protected fun <E : Enum<E>> choice(id: String, name: String, description: String, type: Class<E>, value: E): ModeSetting<E> =
        keep(ModeSetting("$key.$id", name, description, type, value).style(ModeSetting.Style.CHIPS))

    protected fun rgb(setting: ColorSetting, position: Float = 0.5f): Int = setting.getColor(position) or OPAQUE

    protected fun share(setting: SliderSetting): Float = setting.getFloat() / 100.0f

    companion object {
        const val OPAQUE = 0xFF000000.toInt()
        private const val NEUTRAL_ACCENT = 0xFFA58BFF.toInt()
        private const val ACCENT_LEAST = 0.42f
        private const val SWATCH_LEAST = 0.16f
        private val HSV = FloatArray(3)

        fun vivid(color: Int): Float {
            ColorUtil.toHsv(color, HSV)
            return HSV[1] * HSV[2]
        }
    }
}
