/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.cosmetics

import xyz.zywl.visuals.fx.pass.FxPass
import xyz.zywl.visuals.fx.style.OwnStyle
import xyz.zywl.visuals.fx.style.StyleMaterials
import xyz.zywl.visuals.module.cosmetics.art.Space
import xyz.zywl.visuals.render.material.Material
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.ModeSetting
import xyz.zywl.visuals.setting.SettingStyle

internal abstract class CosmeticStyle(key: String) : OwnStyle(key) {
    private var slot: CosmeticSlot<*>? = null

    fun settle(slot: CosmeticSlot<*>, title: String) {
        this.slot = slot
        entitle(title)
    }

    final override val tab: SettingStyle?
        get() = slot?.tab

    final override fun isShown(): Boolean = slot?.let { it.tab.isShown() && it.style === this } ?: true

    final override fun isActive(): Boolean = slot?.let { it.on && it.style === this } ?: true

    final override fun show() {
        slot?.show(this)
    }

    protected fun made(material: Material, description: String): ModeSetting<Material> {
        val setting = keep(StyleMaterials.material(key, material, description))
        signature.material(setting, material)
        return setting
    }

    protected fun metal(material: ModeSetting<Material>, custom: ColorSetting): Int = when (material.get()) {
        Material.CUSTOM -> rgb(custom)
        Material.GOLD -> 0xFFFFDC90.toInt()
        Material.BRASS -> 0xFFEFCB8C.toInt()
        Material.SILVER -> 0xFFBAC4D6.toInt()
        else -> -1
    }

    abstract fun draw(c: CosmeticContext, pass: FxPass)

    open fun shed(c: CosmeticContext) {
    }

    protected fun tinted(color: Int, alpha: Float): Int =
        (Math.round(255.0f * Math.max(0.0f, Math.min(1.0f, alpha))) shl 24) or (color and 0xFFFFFF)

    protected fun release(
        c: CosmeticContext, s: Space, x: Double, y: Double, z: Double, kind: Flakes.Kind,
        size: Double, life: Double, color: Int, rise: Double, pull: Double, drag: Double, swing: Double, spread: Double,
    ) {
        s.point(x, y, z)
        if (!c.toSpace(s.x, s.y, s.z)) return
        val k = c.rnd(0.75, 1.25)
        c.flakes.spawn(
            kind, c.spaceX, c.spaceY, c.spaceZ,
            c.rnd(-spread, spread), rise * k + c.rnd(-spread, spread) * 0.5, c.rnd(-spread, spread),
            life * c.rnd(0.75, 1.2), size * k * c.size, size * k * c.size * (if (kind.shines) 0.35 else 0.9), color, pull, drag, swing, c.rnd(),
        )
    }

    companion object {
        fun hash(a: Int, b: Int): Double {
            var h = (a * 668265261) xor ((b + 374761393) * -1640531535)
            h = h xor (h ushr 15)
            h *= -2048144789
            h = h xor (h ushr 13)
            h *= -1028477387
            h = h xor (h ushr 16)
            return (h ushr 8) / 16777216.0
        }
    }
}
