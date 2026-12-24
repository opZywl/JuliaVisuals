/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.kill

import java.util.Collections
import xyz.zywl.visuals.fx.FxFrame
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

abstract class KillStyleBase protected constructor(
    @JvmField protected val module: KillEffectsModule,
    @JvmField protected val type: KillStyle,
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

    fun getType(): KillStyle = type

    abstract fun seconds(fx: KillFx): Float

    open fun leavesBody(): Boolean = false

    open fun start(fx: KillFx) {
    }

    open fun update(fx: KillFx, dt: Float) {
    }

    open fun render(fx: KillFx, f: FxFrame) {
    }

    open fun passes(fx: KillFx): Int = 0

    open fun renderPass(fx: KillFx, f: FxFrame, pass: FxPass) {
    }

    open fun focus(fx: KillFx, out: DoubleArray): Boolean = false

    open fun stateForTest(fx: KillFx): String? = null

    companion object {
        protected const val TWO_PI = Math.PI * 2

        @JvmStatic
        protected fun alpha(color: Int, alpha: Float): Int = ColorUtil.mulAlpha(color, alpha)

        @JvmStatic
        protected fun core(color: Int, alpha: Float): Int = ColorUtil.mulAlpha(ColorUtil.core(color), alpha)
    }
}
