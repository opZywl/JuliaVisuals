/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.landing

import java.util.Collections
import kotlin.math.abs
import kotlin.math.floor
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

abstract class LandingStyleBase protected constructor(
    @JvmField protected val module: LandingImpactModule,
    @JvmField protected val type: LandingStyle,
    private val baseSeconds: Float,
    private val reach: Float,
    @JvmField val color: ColorSetting,
) : SettingStyle {
    private val ownSettings = ArrayList<Setting>()
    private val signature = Signature()
    private val lookTargets = ArrayList<SliderSetting>()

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

    val settings: List<Setting>
        get() {
            val all = ArrayList<Setting>(ownSettings.size + 1)
            all.add(color)
            all.addAll(ownSettings)
            return Collections.unmodifiableList(all)
        }

    fun getType(): LandingStyle = type

    fun lifecycle(): Lifecycle = type.lifecycle()

    open fun baseSeconds(): Float = baseSeconds

    fun reach(): Float = reach

    open fun start(fx: LandingFx) {
    }

    open fun render(fx: LandingFx, f: FxFrame) {
    }

    open fun passes(fx: LandingFx): Int = 0

    open fun renderPass(fx: LandingFx, f: FxFrame, pass: FxPass) {
    }

    open fun stateForTest(fx: LandingFx): String? = null

    companion object {
        protected const val TWO_PI = Math.PI * 2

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
