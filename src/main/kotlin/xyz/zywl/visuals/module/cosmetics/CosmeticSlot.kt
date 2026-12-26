/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.cosmetics

import java.util.function.BooleanSupplier
import xyz.zywl.visuals.fx.style.Signature
import xyz.zywl.visuals.gui.widget.SignatureColorsWidget
import xyz.zywl.visuals.gui.widget.Widget
import xyz.zywl.visuals.module.MiniSection
import xyz.zywl.visuals.module.PreviewStage
import xyz.zywl.visuals.setting.BooleanSetting
import xyz.zywl.visuals.setting.ModeSetting
import xyz.zywl.visuals.setting.Setting
import xyz.zywl.visuals.setting.SliderSetting
import xyz.zywl.visuals.setting.WidgetSetting

internal abstract class CosmeticSlot<E : Enum<E>>(
    @JvmField val module: CosmeticsModule,
    @JvmField val tab: MiniSection,
    @JvmField val onHead: Boolean,
    private val one: String,
    type: Class<E>,
    first: E,
    wornAtFirst: Boolean,
) {
    @JvmField val enabled: BooleanSetting = module.own(
        tab,
        BooleanSetting("${tab.id}.enabled", "Enabled", "Wears the $one picked below.", wornAtFirst).group(tab.name),
    )
    @JvmField val picker = CosmeticPicker(this, "${tab.id}.style", tab.name, "The $one you wear.", type, first)
    @JvmField val worn = CosmeticContext(384)
    @JvmField val shown = CosmeticContext(192)
    abstract val card: PreviewStage
    abstract val stage: PreviewStage
    private val styles: Array<CosmeticStyle>

    init {
        module.tabs.attachSwitch(tab, enabled)
        module.own(tab, picker.group(tab.name))
        styles = Array(picker.values.size) { i ->
            val value = picker.values[i]
            (value as CosmeticType).create().also { style ->
                style.settle(this, ModeSetting.displayName(value))
                for (setting in style.settings) module.keep(setting)
            }
        }
        picker.addListener { module.restartPreview() }
    }

    val style: CosmeticStyle
        get() = styles[picker.index]

    val on: Boolean
        get() = module.isEnabled && enabled.get()

    fun styleAt(index: Int): CosmeticStyle = styles[index]

    fun styles(): List<CosmeticStyle> = styles.asList()

    fun title(index: Int): String = ModeSetting.displayName(picker.values[index])

    fun about(index: Int): String = ModeSetting.description(picker.values[index])

    fun show(wanted: CosmeticStyle) {
        module.tabs.select(tab)
        val index = styles.indexOf(wanted)
        if (index >= 0) picker.index = index
    }

    fun wear(index: Int) {
        picker.index = index
        if (!enabled.get()) enabled.set(true)
        if (!module.isEnabled) module.isEnabled = true
    }

    abstract fun fit(c: CosmeticContext)

    open fun move(c: CosmeticContext) {
    }

    protected fun percent(id: String, name: String, description: String, min: Double, max: Double, value: Double): SliderSetting =
        module.own(tab, SliderSetting("${tab.id}.$id", name, description, min, max, value, 5.0).unit("%").group(tab.name))

    protected fun number(id: String, name: String, description: String, min: Double, max: Double, step: Double, unit: String): SliderSetting =
        module.own(tab, SliderSetting("${tab.id}.$id", name, description, min, max, 0.0, step).unit(unit).group(tab.name))

    protected fun signatureColors() {
        val source = object : SignatureColorsWidget.Source {
            override fun selectedSignature(): Signature = style.signature

            override fun selectedStyleName(): String = style.styleName()
        }
        val setting = object : WidgetSetting(
            "${tab.id}.signatureColors",
            "Use Signature Colors",
            "Sets the picked style's colors back to its own (as Static colors), and its material back to the one it is made of; its other settings stay as they are.",
        ) {
            override fun createWidget(): Widget = SignatureColorsWidget(source)
        }
        module.own(
            tab,
            setting.group<Setting>("Colors")
                .keywords<Setting>("signature", "default colors", "reset colors", "original colors")
                .visibleWhen<Setting>(BooleanSupplier { !style.signature.isEmpty() }),
        )
    }

    protected companion object {
        const val PIXEL = 1.0 / 16.0

        fun share(setting: SliderSetting): Double = setting.get() / 100.0
    }
}
