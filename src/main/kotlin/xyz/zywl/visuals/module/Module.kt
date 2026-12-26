/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module

import com.google.gson.JsonObject
import java.util.Collections
import java.util.function.Supplier
import net.minecraft.client.gui.GuiScreen
import net.minecraft.entity.Entity
import net.minecraft.entity.player.EntityPlayer
import xyz.zywl.visuals.compat.EntityViewRenderEvent
import xyz.zywl.visuals.compat.RenderGameOverlayEvent
import xyz.zywl.visuals.gui.widget.StartingLookWidget
import xyz.zywl.visuals.module.watermark.IslandIcons
import xyz.zywl.visuals.setting.BooleanSetting
import xyz.zywl.visuals.setting.HasWidget
import xyz.zywl.visuals.setting.ModeSetting
import xyz.zywl.visuals.setting.PresetSetting
import xyz.zywl.visuals.setting.Setting
import xyz.zywl.visuals.setting.SliderSetting

abstract class Module protected constructor(val id: String, val name: String, val description: String, enabledByDefault: Boolean) {
    private val ownSettings = ArrayList<Setting>()

    @JvmField
    protected val enabled: BooleanSetting = add(BooleanSetting("enabled", "Enabled", "Turns $name on or off.", enabledByDefault).sectionSwitch())

    init {
        enabled.addListener {
            if (enabled.get()) {
                onEnable()
            } else {
                onDisable()
            }
        }
    }

    protected fun <S : Setting> add(setting: S): S {
        if (ownSettings.any { it.id == setting.id }) {
            throw IllegalArgumentException("Duplicate setting id '${setting.id}' in module $id")
        }
        ownSettings.add(setting)
        return setting
    }

    open val legacyIds: Array<String>
        get() = NONE

    open val legacyNames: Array<String>
        get() = NONE

    val settings: List<Setting>
        get() = Collections.unmodifiableList(ownSettings)

    val enabledSetting: BooleanSetting
        get() = enabled

    var isEnabled: Boolean
        get() = enabled.get()
        set(on) {
            enabled.set(on)
        }

    val isSwitchedOn: Boolean
        get() = enabled.get()

    open fun resetToDefaults() {
        for (setting in ownSettings) {
            if (setting !== enabled) {
                setting.reset()
            }
        }
    }

    open fun onTick() {
    }

    open fun onPrepareWorld(partialTicks: Float) {
    }

    open fun onRenderWorld(partialTicks: Float) {
    }

    open fun onWorldChange() {
    }

    open fun onFogColors(event: EntityViewRenderEvent.FogColors?) {
    }

    open fun onRenderFog(event: EntityViewRenderEvent.RenderFogEvent?) {
    }

    open fun onRenderHand(partialTicks: Float, renderPass: Int) {
    }

    open fun onAfterHand(partialTicks: Float) {
    }

    open fun onRenderOverlay(partialTicks: Float) {
    }

    open fun onAttack(attacker: EntityPlayer?, target: Entity?) {
    }

    open fun onChat(text: String?) {
    }

    open fun hidesPlayer(player: EntityPlayer?): Boolean = false

    open fun onClientTick() {
    }

    open fun onRenderHud(partialTicks: Float) {
    }

    open fun onOverlayElement(type: RenderGameOverlayEvent.ElementType?, partialTicks: Float): Boolean = false

    open fun onOverlayElementPost(type: RenderGameOverlayEvent.ElementType?, partialTicks: Float) {
    }

    open fun onScreenDrawn(screen: GuiScreen?) {
    }

    open fun onScreenMouse(screen: GuiScreen?): Boolean = false

    open fun onScreenKey(screen: GuiScreen?): Boolean = false

    protected open fun onEnable() {
    }

    protected open fun onDisable() {
    }

    open fun getAccentColor(time: Double): Int = DEFAULT_ACCENT

    open fun getOptionColor(setting: Setting?, option: Enum<*>?, time: Double): Int = 0

    open fun onOptionHover(setting: Setting?, option: Enum<*>?) {
    }

    open fun optionArtHeight(setting: Setting?): Float = 0.0f

    open fun drawOptionArt(
        setting: Setting?,
        option: Enum<*>?,
        x: Float,
        y: Float,
        w: Float,
        h: Float,
        time: Double,
        selected: Boolean,
        accent: Int,
    ) {
    }

    open fun startingLooks(): StartingLooks? = null

    open fun hasPreview(): Boolean = false

    open fun renderPreviewBackdrop(dt: Float, yaw: Float, pitch: Float) {
    }

    open fun renderPreview(dt: Float) {
    }

    open fun restartPreview() {
    }

    open val previewTests: Array<String>?
        get() = null

    open fun getPreviewTestTooltip(index: Int): String? = null

    open fun runPreviewTest(index: Int) {
    }

    open val previewLabel: String?
        get() = name

    open val previewInfo: String?
        get() = null

    open val previewModelOffsetY: Double
        get() = 0.0

    open val previewFocusX: Double
        get() = 0.0

    open val previewFocusZ: Double
        get() = 0.0

    open val previewStage: PreviewStage?
        get() = null

    open fun showsPreviewMannequin(): Boolean = true

    open fun hasTestAction(): Boolean = false

    open val testTooltip: String?
        get() = null

    open fun testUnavailable(): String? = null

    open val testLabel: String
        get() = "Test"

    open fun testClosesMenu(): Boolean = true

    open fun runTest() {
    }

    open fun previewsInWorld(): Boolean = false

    open fun drawsWithHudHidden(): Boolean = false

    open fun summary(): String? {
        for (s in ownSettings) {
            if (s is ModeSetting<*> && (s.style == ModeSetting.Style.CARDS || s is HasWidget)) {
                return ModeSetting.displayName(s.get())
            }
            if (s !is PresetSetting) {
                continue
            }
            val current = s.current()
            return s.chips().firstOrNull { it.id == current }?.name ?: "Custom"
        }
        return null
    }

    open fun hasMoveHud(): Boolean = false

    open val tabs: MiniSections?
        get() = null

    open fun headerActions(): List<HeaderAction> = NO_ACTIONS

    open fun isGroupCollapsible(group: String?): Boolean = false

    open fun isGroupCollapsedByDefault(group: String?): Boolean = false

    open val notice: Notice?
        get() = null

    open val loadWarning: String?
        get() = null

    open fun afterLoad(json: JsonObject?): Boolean = false

    interface StartingLooks {
        fun targets(): List<SliderSetting>

        fun value(slider: SliderSetting, look: Int): Double

        fun tooltip(look: Int): String

        fun after(): String?

        fun rowTooltip(): String = "A starting point for this style's values; you can fine-tune them after"

        fun withPage(): Boolean = false
    }

    class HeaderAction(
        @JvmField val label: String,
        @JvmField val icon: IslandIcons.Icon,
        @JvmField val tooltip: String?,
        @JvmField val primary: Boolean,
        @JvmField val action: Runnable,
    )

    class Notice(@JvmField val text: String?, @JvmField val blocking: Boolean)

    companion object {
        private const val DEFAULT_ACCENT = 0xFF8B7CFF.toInt()
        private val NONE = arrayOf<String>()
        private val NO_ACTIONS = emptyList<HeaderAction>()

        @JvmStatic
        fun styleLooks(styleTargets: Supplier<out List<SliderSetting>>): StartingLooks = object : StartingLooks {
            override fun targets(): List<SliderSetting> = styleTargets.get()

            override fun value(slider: SliderSetting, look: Int): Double = StartingLookWidget.value(slider, look)

            override fun tooltip(look: Int): String = StartingLookWidget.tip(look)

            override fun after(): String? = null

            override fun rowTooltip(): String =
                "A starting point for sizes, strengths and motion, the picked style's own included; colors stay as they are"

            override fun withPage(): Boolean = true
        }
    }
}
