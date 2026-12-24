/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.targetaura

import java.util.Collections
import xyz.zywl.visuals.fx.pass.FxPass
import xyz.zywl.visuals.fx.style.Signature
import xyz.zywl.visuals.fx.style.StyleMaterials
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.material.Finish
import xyz.zywl.visuals.render.material.Material
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.ModeSetting
import xyz.zywl.visuals.setting.Setting
import xyz.zywl.visuals.setting.SettingStyle
import xyz.zywl.visuals.setting.SliderSetting

abstract class AuraEffect protected constructor(
    @JvmField protected val module: TargetAuraModule,
    @JvmField protected val type: EffectType,
    key: String,
    @JvmField val color: ColorSetting,
    private val percent: Boolean,
) : SettingStyle {
    @JvmField val size: SliderSetting
    @JvmField val speed: SliderSetting
    @JvmField val intensity: SliderSetting
    private val settings = ArrayList<Setting>()
    private val signature = Signature()
    private val lookTargets = ArrayList<SliderSetting>()

    protected constructor(module: TargetAuraModule, type: EffectType, key: String, color: ColorSetting) :
        this(module, type, key, color, false)

    init {
        if (percent) {
            size = setting(SliderSetting(key + ".size", "Size", "Scales the whole effect.", 50.0, 150.0, 100.0, 5.0).unit("%"))
            speed = setting(SliderSetting(key + ".speed", "Speed", "How fast it moves.", 50.0, 200.0, 100.0, 5.0).unit("%"))
            intensity = setting(SliderSetting(key + ".intensity", "Intensity", "Brightness and opacity.", 10.0, 100.0, 100.0, 5.0).unit("%"))
        } else {
            size = setting(SliderSetting(key + ".size", "Size", "Scales the whole effect.", 0.5, 2.0, 1.0, 0.05).unit("x"))
            speed = setting(SliderSetting(key + ".speed", "Speed", "How fast the effect animates.", 0.25, 3.0, 1.0, 0.05).unit("x"))
            intensity = setting(SliderSetting(key + ".intensity", "Intensity", "Brightness and opacity.", 0.1, 1.0, 0.85, 0.05))
        }
        color.group<Setting>(type.displayName()).ownedBy<Setting>(this)
        signature(color, color.defaultColorA)
        lookTargets.add(size)
        lookTargets.add(intensity)
        lookTargets.add(speed)
    }

    // Retain the generic JVM signature used by the Java effect base.
    @Suppress("FINAL_UPPER_BOUND")
    protected fun <S : SliderSetting> look(slider: S): S {
        lookTargets.add(slider)
        return slider
    }

    fun lookTargets(): List<SliderSetting> = Collections.unmodifiableList(lookTargets)

    protected fun signature(slot: ColorSetting, signatureColor: Int) {
        signature.add(slot, signatureColor)
    }

    fun signature(): Signature = signature

    fun useSignatureColors() {
        signature.use()
    }

    fun hasSignatureColors(): Boolean = signature.inUse()

    fun signatureColors(): IntArray = signature.slotColors()

    protected fun materialSetting(key: String, defaultMaterial: Material, description: String): ModeSetting<Material> {
        val m = setting(StyleMaterials.material(key, defaultMaterial, description))
        signature.material(m, defaultMaterial)
        return m
    }

    protected fun finishSetting(key: String, defaultFinish: Finish, material: ModeSetting<Material>): ModeSetting<Finish> =
        setting(StyleMaterials.finish(key, defaultFinish, material))

    protected fun <S : Setting> setting(setting: S): S {
        setting.group<Setting>(type.displayName())
        setting.ownedBy<Setting>(this)
        settings.add(setting)
        return setting
    }

    final override fun styleName(): String = type.displayName()

    final override fun isShown(): Boolean = module.effect.get() === type

    final override fun isActive(): Boolean = isShown()

    final override fun isMultiple(): Boolean = false

    final override fun show() {
        module.effect.set(type)
    }

    fun getSettings(): List<Setting> {
        val all = ArrayList(settings)
        all.add(color)
        return Collections.unmodifiableList(all)
    }

    fun getType(): EffectType = type

    open fun render(c: EffectContext, pass: FxPass?) {
        if (pass == FxPass.GLOW) {
            render(c)
        }
    }

    open fun render(c: EffectContext) {
    }

    protected fun size(c: EffectContext): Float = if (percent) size.getFloat() / 100.0f else size.getFloat() * c.scale

    protected fun sizeNoShrink(): Float = if (percent) size.getFloat() / 100.0f else size.getFloat()

    protected fun speed(): Float = if (percent) speed.getFloat() / 100.0f else speed.getFloat()

    protected fun intensity(c: EffectContext): Float =
        (if (percent) intensity.getFloat() / 100.0f else intensity.getFloat()) * c.alpha

    protected fun color(c: EffectContext, position: Float): Int = color.getColor(position)

    companion object {
        protected const val TWO_PI = Math.PI * 2

        @JvmStatic
        protected fun loop(p: Float): Float {
            val fraction = p - Math.floor(p.toDouble()).toFloat()
            return 1.0f - Math.abs(2.0f * fraction - 1.0f)
        }

        @JvmStatic
        protected fun alpha(color: Int, alpha: Float): Int = ColorUtil.mulAlpha(color, alpha)

        @JvmStatic
        protected fun core(color: Int, alpha: Float): Int = ColorUtil.mulAlpha(ColorUtil.core(color), alpha)

        @JvmStatic
        protected fun hash(a: Int, b: Int): Float {
            var h = (a * 668265261) xor ((b + 374761393) * -1640531535)
            h = h xor (h ushr 15)
            h *= -2048144789
            h = h xor (h ushr 13)
            h *= -1028477387
            h = h xor (h ushr 16)
            return (h ushr 8).toFloat() / 1.6777216E7f
        }
    }
}
