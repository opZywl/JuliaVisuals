/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.weapons

import java.util.Collections
import java.util.function.BooleanSupplier
import xyz.zywl.visuals.core.Keybinds
import xyz.zywl.visuals.setting.BooleanSetting
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.KeyBindSetting
import xyz.zywl.visuals.setting.ModeSetting
import xyz.zywl.visuals.setting.Setting
import xyz.zywl.visuals.setting.SliderSetting

internal class WheelSettings(module: WeaponsModule) {
    @JvmField val key = KeyBindSetting(
        "wheel.key", "Weapon Wheel Key", "The key that opens the wheel (in Options › Controls too)."
    ) { Keybinds.weaponWheel }.wheel("keybind", "hotkey", "bind", "key", "wheel", "weapon wheel", "open")

    @JvmField val tryIt = PageRow(
        "wheel.try", "Try It",
        "Opens the wheel here in the menu: move the mouse or scroll to light a weapon, click to pick it, right-click or Esc to close."
    ) { WheelTryWidget(module) }.wheel("preview", "test", "try", "weapon wheel")

    @JvmField val slots = WheelSlotsSetting(module)
        .wheel("slots", "weapons", "finish", "add", "order", "reorder", "weapon wheel")

    @JvmField val perPage = SliderSetting(
        "wheel.perPage", "Slots Per Page",
        "With more slots than this, the wheel gets pages (dots under it); scrolling past the last slot turns the page.",
        2.0, 12.0, 8.0, 1.0
    ).wheel("pages", "page", "slots")

    @JvmField val mode = ModeSetting(
        "wheel.mode", "Opens With", "Hold the key, or press it once.",
        WeaponOptions.WheelMode::class.java, WeaponOptions.WheelMode.HOLD
    ).wheel("hold", "toggle", "press")

    @JvmField val quickSwap: BooleanSetting = BooleanSetting(
        "wheel.quickSwap", "Quick Swap",
        "A short tap of the key (under 200 ms) goes straight back to your previous weapon, without the wheel.", true
    ).wheel("tap", "previous", "last weapon", "swap back", "quick switch")
        .visibleWhen { mode.get() == WeaponOptions.WheelMode.HOLD }

    @JvmField val freezeCamera = BooleanSetting(
        "wheel.freezeCamera", "Freeze Camera While Open",
        "The mouse moves the wheel's selector instead of the camera. Off: the camera keeps turning and only the scroll wheel picks.", true
    ).wheel("camera", "mouse", "look", "freeze", "selector")

    @JvmField val closeOnDamage = BooleanSetting(
        "wheel.closeOnDamage", "Close When Hurt", "Taking damage closes the wheel without changing anything.", false
    ).wheel("damage", "hurt", "hit")

    @JvmField val theme = ModeSetting(
        "wheel.theme", "Look", "How the wheel looks.",
        WeaponOptions.WheelTheme::class.java, WeaponOptions.WheelTheme.MATCH
    ).wheel("theme", "style", "glass", "minimal", "custom")

    private val custom = BooleanSupplier { theme.get() == WeaponOptions.WheelTheme.CUSTOM }

    @JvmField val background: ColorSetting = ColorSetting(
        "wheel.background", "Background", "The wheel's middle and the ring behind its slots.",
        ColorSetting.Mode.STATIC, -15395300, -14408146, 1.0
    ).skipSetAll().wheel("background", "fill").visibleWhen(custom)

    @JvmField val backgroundOpacity: SliderSetting = SliderSetting(
        "wheel.backgroundOpacity", "Background Opacity", "How solid the background is.", 0.0, 100.0, 72.0, 1.0
    ).unit("%").wheel("transparency", "alpha").visibleWhen(custom)

    @JvmField val slotColor: ColorSetting = ColorSetting(
        "wheel.slotColor", "Slots", "Each slot's fill.", ColorSetting.Mode.STATIC, -14013128, -12960180, 1.0
    ).skipSetAll().wheel("slot color", "fill").visibleWhen(custom)

    @JvmField val highlight: ColorSetting = ColorSetting(
        "wheel.highlight", "Highlight", "The lit slot's glow and edge.", -45096
    ).wheel("highlight", "accent", "selected", "glow").visibleWhen(custom)

    @JvmField val border: BooleanSetting = BooleanSetting(
        "wheel.border", "Border", "A thin edge around the wheel and its slots.", true
    ).wheel("outline", "edge").visibleWhen(custom)

    @JvmField val glass: BooleanSetting = BooleanSetting(
        "wheel.glass", "Glass", "Frosted glass: the world shows through it, blurred (the island's glass).", false
    ).wheel("frosted", "blur", "transparent").visibleWhen(custom)

    @JvmField val size = SliderSetting(
        "wheel.size", "Size", "How tall the wheel is, against the screen's height (it shrinks to keep clear of the hotbar and the island).",
        20.0, 60.0, 36.0, 1.0
    ).unit("%").wheel("scale", "big", "small", "radius")

    @JvmField val hole = SliderSetting(
        "wheel.hole", "Inner Hole", "How big its middle is, against the whole wheel.", 25.0, 65.0, 44.0, 1.0
    ).unit("%").wheel("center", "middle", "inner")

    @JvmField val gap = SliderSetting(
        "wheel.gap", "Gap Between Slots", "The space between two slots (pixels at 1080p).", 0.0, 16.0, 5.0, 1.0
    ).unit(" px").wheel("spacing", "gap", "space")

    @JvmField val icons = ModeSetting(
        "wheel.icons", "Pictures", "How the wheel shows its weapons.",
        WeaponOptions.WheelIcons::class.java, WeaponOptions.WheelIcons.LIVE
    ).wheel("icons", "3d", "models", "static", "live")

    @JvmField val labels = ModeSetting(
        "wheel.labels", "Names", "Where the weapons' names show.",
        WeaponOptions.WheelLabels::class.java, WeaponOptions.WheelLabels.CENTER
    ).wheel("labels", "names", "text", "center")

    @JvmField val blur = BooleanSetting(
        "wheel.blur", "Blur Behind", "Blurs and dims the world behind the wheel (the island's glass blur).", true
    ).wheel("blur", "dim", "background", "darken")

    @JvmField val blurStrength: SliderSetting = SliderSetting(
        "wheel.blurStrength", "Blur Strength", "How much the world behind is blurred and dimmed.", 5.0, 100.0, 60.0, 5.0
    ).unit("%").wheel("blur", "dim", "strength").visibleWhen { blur.get() }

    @JvmField val all: List<Setting> = Collections.unmodifiableList(listOf(
        key, tryIt, slots, perPage, mode, quickSwap, freezeCamera, closeOnDamage, theme,
        background, backgroundOpacity, slotColor, highlight, border, glass, size,
        hole, gap, icons, labels, blur, blurStrength
    ))

    companion object {
        const val GROUP = "Weapon Wheel"

        private fun <S : Setting> S.wheel(vararg words: String): S {
            group<Setting>(GROUP)
            keywords<Setting>(*words)
            return this
        }
    }
}
