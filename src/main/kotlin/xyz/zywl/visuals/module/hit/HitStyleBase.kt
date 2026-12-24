/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.hit

import java.util.Collections
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import xyz.zywl.visuals.fx.FxFrame
import xyz.zywl.visuals.fx.Lifecycle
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

abstract class HitStyleBase protected constructor(
    @JvmField protected val module: HitEffectModule,
    @JvmField protected val type: HitStyle,
    private val baseSeconds: Float,
    @JvmField val color: ColorSetting,
) : SettingStyle {
    private val ownSettings = ArrayList<Setting>()
    private val signature = Signature()
    private val lookTargets = ArrayList<SliderSetting>()
    private var colorLast = false

    init {
        color.group<Setting>(type.displayName()).ownedBy<Setting>(this)
    }

    protected fun <S : Setting> setting(setting: S): S {
        setting.group<Setting>(type.displayName())
        setting.ownedBy<Setting>(this)
        ownSettings.add(setting)
        return setting
    }

    fun signature(): Signature = signature

    protected fun signature(slot: ColorSetting, color: Int) {
        signature.add(slot, color)
    }

    protected fun look(slider: SliderSetting): SliderSetting {
        lookTargets.add(slider)
        return slider
    }

    fun lookTargets(): List<SliderSetting> = Collections.unmodifiableList(lookTargets)

    protected fun materialSetting(key: String, made: Material, description: String): ModeSetting<Material> {
        val m = setting(StyleMaterials.material(key, made, description))
        signature.material(m, made)
        return m
    }

    protected fun finishSetting(key: String, finish: Finish, material: ModeSetting<Material>): ModeSetting<Finish> =
        setting(StyleMaterials.finish(key, finish, material))

    final override fun styleName(): String = type.displayName()

    final override fun isShown(): Boolean = module.style.get() == type

    final override fun isActive(): Boolean = isShown()

    final override fun isMultiple(): Boolean = false

    final override fun show() {
        module.style.set(type)
    }

    protected fun colorLast() {
        colorLast = true
    }

    val settings: List<Setting>
        get() {
            val all = ArrayList<Setting>(ownSettings.size + 1)
            if (!colorLast) {
                all.add(color)
            }
            all.addAll(ownSettings)
            if (colorLast) {
                all.add(color)
            }
            return Collections.unmodifiableList(all)
        }

    fun getType(): HitStyle = type

    fun lifecycle(): Lifecycle = type.lifecycle()

    fun baseSeconds(): Float = baseSeconds

    open fun start(fx: HitFx) {
    }

    open fun finish(fx: HitFx) {
    }

    open fun render(fx: HitFx, f: FxFrame) {
    }

    open fun passes(fx: HitFx): Int = 0

    open fun renderPass(fx: HitFx, f: FxFrame, pass: FxPass) {
    }

    open fun stateForTest(fx: HitFx): String? = null

    companion object {
        protected const val TWO_PI = Math.PI * 2

        @JvmStatic
        protected fun scale(fx: HitFx): Double = fx.size * max(0.5, min(2.5, fx.hit.height / 1.8))

        @JvmStatic
        protected fun alpha(color: Int, alpha: Float): Int = ColorUtil.mulAlpha(color, alpha)

        @JvmStatic
        protected fun core(color: Int, alpha: Float): Int = ColorUtil.mulAlpha(ColorUtil.core(color), alpha)

        @JvmStatic
        protected fun loop(p: Float): Float {
            val q = p - floor(p)
            return 1.0f - abs(2.0f * q - 1.0f)
        }
    }
}
