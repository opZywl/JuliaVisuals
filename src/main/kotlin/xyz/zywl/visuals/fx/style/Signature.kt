/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.fx.style

import xyz.zywl.visuals.render.material.Material
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.ModeSetting

class Signature {
    private val slots = ArrayList<ColorSetting>()
    private val colors = ArrayList<Int>()
    private var material: ModeSetting<Material>? = null
    private var defaultMaterial: Material? = null

    fun add(slot: ColorSetting, color: Int) {
        val at = slots.indexOf(slot)
        if (at >= 0) {
            colors[at] = color
            return
        }
        slots.add(slot)
        colors.add(color)
    }

    fun material(setting: ModeSetting<Material>, made: Material) {
        material = setting
        defaultMaterial = made
    }

    fun hasMaterial(): Boolean = material != null

    fun isEmpty(): Boolean = slots.isEmpty() && material == null

    fun use() {
        for (i in slots.indices) {
            val slot = slots[i]
            slot.mode = ColorSetting.Mode.STATIC
            slot.colorA = colors[i]
        }
        material?.set(defaultMaterial)
    }

    fun inUse(): Boolean {
        for (i in slots.indices) {
            val slot = slots[i]
            if (slot.mode != ColorSetting.Mode.STATIC || slot.colorA != colors[i]) {
                return false
            }
        }
        val setting = material
        return setting == null || setting.get() == defaultMaterial
    }

    fun colors(): IntArray {
        val n = colors.size + if (material != null) 1 else 0
        val out = IntArray(n)
        for (i in colors.indices) {
            out[i] = colors[i]
        }
        if (material != null) {
            out[n - 1] = defaultMaterial!!.swatch()
        }
        return out
    }

    fun slotColors(): IntArray = colors.toIntArray()
}
