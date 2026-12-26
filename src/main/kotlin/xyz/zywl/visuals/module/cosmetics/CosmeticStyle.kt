/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.cosmetics

import xyz.zywl.visuals.fx.pass.FxPass
import xyz.zywl.visuals.fx.style.Signature
import xyz.zywl.visuals.fx.style.StyleMaterials
import xyz.zywl.visuals.module.cosmetics.art.Space
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.material.Material
import xyz.zywl.visuals.setting.BooleanSetting
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.ModeSetting
import xyz.zywl.visuals.setting.Setting
import xyz.zywl.visuals.setting.SettingStyle
import xyz.zywl.visuals.setting.SliderSetting

internal abstract class CosmeticStyle(@JvmField val key: String) : SettingStyle {
    private val own = ArrayList<Setting>()
    private var slot: CosmeticSlot<*>? = null
    private var title = key

    @JvmField val signature = Signature()

    val settings: List<Setting>
        get() = own

    fun settle(slot: CosmeticSlot<*>, title: String) {
        this.slot = slot
        this.title = title
        for (setting in own) setting.group<Setting>(title).ownedBy<Setting>(this)
    }

    final override val tab: SettingStyle?
        get() = slot?.tab

    final override fun styleName(): String = title

    final override fun isShown(): Boolean = slot?.let { it.tab.isShown() && it.style === this } ?: true

    final override fun isActive(): Boolean = slot?.let { it.on && it.style === this } ?: true

    final override fun isMultiple(): Boolean = false

    final override fun foundElsewhereByNameOnly(): Boolean = true

    final override fun show() {
        slot?.show(this)
    }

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

    protected fun rgb(setting: ColorSetting, position: Float = 0.5f): Int = setting.getColor(position) or OPAQUE

    protected fun share(setting: SliderSetting): Float = setting.getFloat() / 100.0f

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
        const val OPAQUE = 0xFF000000.toInt()
        private const val NEUTRAL_ACCENT = 0xFFA58BFF.toInt()
        private const val ACCENT_LEAST = 0.42f
        private const val SWATCH_LEAST = 0.16f
        private val HSV = FloatArray(3)

        fun vivid(color: Int): Float {
            ColorUtil.toHsv(color, HSV)
            return HSV[1] * HSV[2]
        }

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
