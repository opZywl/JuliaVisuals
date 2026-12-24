/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.setting

object SettingProbe {
    private const val MAX_CHOICES = 16

    @JvmStatic
    fun trials(setting: Setting): Array<Any>? {
        return when (setting) {
            is HasWidget -> null
            is BooleanSetting -> arrayOf<Any>(!setting.get())
            is ModeSetting<*> -> {
                if (setting.style == ModeSetting.Style.CARDS || setting.values.size > MAX_CHOICES) {
                    return null
                }
                val current = setting.get()
                val out = ArrayList<Any>()
                for (value in setting.values) {
                    if (value !== current) {
                        out.add(value)
                    }
                }
                out.toTypedArray()
            }
            is SliderSetting -> {
                val out = ArrayList<Any>()
                if (setting.get() != setting.min) {
                    out.add(setting.min)
                }
                if (setting.get() != setting.max) {
                    out.add(setting.max)
                }
                out.toTypedArray()
            }
            is ColorSetting -> {
                val out = ArrayList<Any>()
                for (mode in ColorSetting.Mode.values()) {
                    if (mode == setting.mode || (mode == ColorSetting.Mode.GLOBAL && !setting.allowsGlobal())) {
                        continue
                    }
                    out.add(mode)
                }
                out.toTypedArray()
            }
            else -> null
        }
    }

    @JvmStatic
    fun current(setting: Setting): Any? {
        return when (setting) {
            is BooleanSetting -> setting.get()
            is ModeSetting<*> -> setting.get()
            is SliderSetting -> setting.get()
            is ColorSetting -> setting.mode
            else -> null
        }
    }

    @JvmStatic
    fun set(setting: Setting, value: Any?) {
        when (setting) {
            is BooleanSetting -> setting.setQuietly(value as Boolean)
            is ModeSetting<*> -> setting.setQuietly(value)
            is SliderSetting -> setting.setQuietly(value as Double)
            is ColorSetting -> setting.setModeQuietly(value as ColorSetting.Mode)
        }
    }
}
