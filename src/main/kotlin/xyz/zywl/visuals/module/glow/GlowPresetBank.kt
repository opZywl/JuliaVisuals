/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.glow

import xyz.zywl.visuals.module.glow.GlowModule.BuiltIn
import xyz.zywl.visuals.module.glow.GlowModule.Direction
import xyz.zywl.visuals.setting.BooleanSetting
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.ModeSetting
import xyz.zywl.visuals.setting.Setting
import xyz.zywl.visuals.setting.SliderSetting

/** Ordered first-person appearance settings and their existing preset encoding. */
internal class GlowPresetBank {
    private val settings = ArrayList<Setting>()
    private var steps = IntArray(0)

    fun register(setting: Setting) {
        settings.add(setting)
    }

    fun indexOf(setting: Setting): Int = settings.indexOf(setting)

    fun initialize(builtIns: Array<BuiltIn>) {
        steps = IntArray(settings.size)
        for (builtIn in builtIns) {
            builtIn.steps = IntArray(settings.size) { i ->
                val setting = settings[i]
                val value = builtIn.values[setting.id]
                if (value == null) PresetCodec.defaultStepOf(setting) else valueToStep(setting, value)
            }
        }
    }

    fun currentSteps(): IntArray {
        for (i in steps.indices) steps[i] = PresetCodec.stepOf(settings[i])
        return steps
    }

    fun completeSteps(code: IntArray): IntArray = IntArray(settings.size) { i ->
        if (i < code.size) code[i] else PresetCodec.defaultStepOf(settings[i])
    }

    fun applySteps(values: IntArray) {
        for (i in 0 until minOf(settings.size, values.size)) PresetCodec.apply(settings[i], values[i])
    }

    fun look(index: Int, override: IntArray?): Double {
        val setting = settings[index]
        if (override != null) return PresetCodec.valueOf(setting, override[index])
        return when (setting) {
            is SliderSetting -> setting.get()
            is ModeSetting<*> -> setting.index.toDouble()
            else -> if ((setting as BooleanSetting).get()) 1.0 else 0.0
        }
    }

    fun applyColor(color: ColorSetting, direction: ModeSetting<Direction>, mode: ColorSetting.Mode, a: Int, b: Int, dir: Int) {
        color.mode = mode
        if (mode != ColorSetting.Mode.GLOBAL) {
            color.colorA = a or 0xFF000000.toInt()
            color.colorB = b or 0xFF000000.toInt()
        }
        direction.index = dir.coerceIn(0, Direction.values().size - 1)
    }

    fun capture(name: String, color: ColorSetting, direction: ModeSetting<Direction>): String =
        encode(name, currentSteps().clone(), color.mode, color.colorA, color.colorB, direction.index)

    fun encodeBuiltIn(builtIn: BuiltIn): String =
        encode(builtIn.name, builtIn.steps, builtIn.mode, builtIn.colorA, builtIn.colorB, builtIn.direction.ordinal)

    private fun encode(name: String, values: IntArray, mode: ColorSetting.Mode, a: Int, b: Int, dir: Int): String =
        PresetCodec.encode(PresetCodec.Preset().apply {
            this.name = name
            steps = values
            hasColor = true
            this.mode = mode
            colorA = a
            colorB = b
            direction = dir
        })

    private fun valueToStep(setting: Setting, value: Double): Int =
        if (setting is SliderSetting) Math.round((value - setting.min) / setting.step).toInt() else Math.round(value).toInt()
}
