/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.ui.crosshair

import java.util.function.BooleanSupplier
import java.util.function.IntConsumer
import java.util.function.Supplier
import xyz.zywl.visuals.gui.widget.Widget
import xyz.zywl.visuals.module.MiniSection
import xyz.zywl.visuals.module.ui.UiModule
import xyz.zywl.visuals.module.ui.UiRow
import xyz.zywl.visuals.setting.Setting

internal object CrosshairEditorRows {
    @JvmStatic
    fun preview(element: CrosshairElement): UiRow = preview { CrosshairPreviewWidget(element) }

    fun preview(widget: Supplier<Widget>): UiRow =
        UiRow(
            "crosshair.preview", "Preview",
            "The crosshair live, over a background; the buttons try its reactions and markers.", widget,
        ).keywords("crosshair", "reticle", "preview", "test", "situation", "editing")

    @JvmStatic
    fun profiles(element: CrosshairElement): UiRow =
        UiRow(
            "crosshair.profilesView", "Profiles",
            "Whole crosshair setups (situational ones included) by name, and share codes.",
        ) { CrosshairProfilesWidget(element) }.keywords(
            "profile", "profiles", "share code", "code", "copy", "paste", "import", "export", "next crosshair profile",
        )

    @JvmStatic
    fun registerDefinitions(
        element: CrosshairElement,
        module: UiModule,
        section: MiniSection,
        editor: CrosshairDef,
        changed: IntConsumer,
        notVanilla: BooleanSupplier,
    ) {
        for ((index, setting) in editor.all().withIndex()) {
            prepareDefinition(setting, index, changed)
            module.addOwned(section, setting)
            if (setting === editor.color) {
                module.addOwned(section, shooterColors(element, notVanilla).group<UiRow>("Color"))
            }
        }
    }

    private fun shooterColors(element: CrosshairElement, notVanilla: BooleanSupplier): UiRow =
        UiRow("crosshair.shooterColors", "Shooter Colors", "One click for a classic shooter color.") {
            ShooterColorsWidget(element)
        }.keywords<UiRow>("green", "yellow", "cyan", "magenta", "red", "white", "hex").visibleWhen(notVanilla)

    fun prepareDefinition(setting: Setting, index: Int, changed: IntConsumer) {
        setting.notSaved<Setting>().keywords<Setting>(*setting.keywords, "crosshair")
        setting.addListener { changed.accept(index) }
    }
}
