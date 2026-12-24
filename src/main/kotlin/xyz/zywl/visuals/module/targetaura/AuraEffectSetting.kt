/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.targetaura

import xyz.zywl.visuals.gui.widget.Widget
import xyz.zywl.visuals.setting.HasWidget
import xyz.zywl.visuals.setting.ModeSetting

internal class AuraEffectSetting(private val module: TargetAuraModule) : ModeSetting<EffectType>(
    "effect", "Effect", "The look of the aura.", EffectType::class.java, EffectType.ORBIT_RINGS,
), HasWidget {
    init {
        style(ModeSetting.Style.CARDS)
    }

    override fun createWidget(): Widget = AuraCardsWidget(module)
}
