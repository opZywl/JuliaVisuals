/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.ui

import net.minecraft.entity.Entity
import net.minecraft.entity.player.EntityPlayer
import xyz.zywl.visuals.compat.RenderGameOverlayEvent
import xyz.zywl.visuals.module.MiniSection
import xyz.zywl.visuals.setting.Setting

abstract class UiElement protected constructor(
    @JvmField protected val module: UiModule,
    @JvmField protected val section: MiniSection,
) {
    fun on(): Boolean = section.on()

    fun section(): MiniSection = section

    protected fun <S : Setting> own(setting: S, group: String?): S =
        module.addOwned(section, setting.group<S>(group))

    abstract fun addSettings()

    open fun applyTheme() {
    }

    open fun onRenderOverlay(partialTicks: Float) {
    }

    open fun onOverlayElement(type: RenderGameOverlayEvent.ElementType, partialTicks: Float): Boolean = false

    open fun onOverlayElementPost(type: RenderGameOverlayEvent.ElementType?, partialTicks: Float) {
    }

    open fun onAttack(attacker: EntityPlayer?, target: Entity?) {
    }

    open fun onRenderHud(partialTicks: Float) {
    }

    open fun onTick() {
    }

    open fun onClientTick() {
    }

    open fun onWorldChange() {
    }

    open fun wantsGlass(): Boolean = false

    open fun notice(): String? = null

    open fun loadWarning(): String? = null

    open fun afterLoad() {
    }

    open fun reshapedOnLoad(): Boolean = false
}
