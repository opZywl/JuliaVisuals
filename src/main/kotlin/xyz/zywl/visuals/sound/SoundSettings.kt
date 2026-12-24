/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.sound

import xyz.zywl.visuals.setting.BooleanSetting
import xyz.zywl.visuals.setting.ModeSetting
import xyz.zywl.visuals.setting.NoteSetting
import xyz.zywl.visuals.setting.Setting
import xyz.zywl.visuals.setting.SliderSetting
import java.util.function.BooleanSupplier

class SoundSettings {
    @JvmField
    val mute: BooleanSetting = BooleanSetting("soundMute", "Mute Mod Sounds", "Silences every sound of this mod, the menu's and the island's (Minecraft's own sounds stay). Also on a key (Options > Controls) and on the island's quick settings.", false).keywords(*KEYWORDS)

    @JvmField
    val volume: SliderSetting = SliderSetting("soundVolume", "Volume", "How loud all of the mod's sounds are (Minecraft's Master volume applies on top).", 0.0, 100.0, 60.0, 1.0).unit("%").keywords(*KEYWORDS)

    @JvmField
    val theme: ModeSetting<SoundTheme> = ModeSetting("soundTheme", "Sound Theme", "The same sounds in four voices: Soft (warm plops and chimes), Glass (bright pings and bells), Minimal (tiny dry clicks) or Creamy (deep, soft keystrokes, like creamy mechanical keyboard switches).", SoundTheme::class.java, SoundTheme.SOFT).keywords(*KEYWORDS)

    @JvmField
    val creamyTip: NoteSetting = NoteSetting("soundCreamyTip", "Tip: try Typing sounds with this theme.")

    @JvmField
    val gui: BooleanSetting = BooleanSetting("guiSounds", "Menu Sounds", "Sounds for this menu: opening it, pages, switches, sliders, picks, saving and errors.", true).keywords(*KEYWORDS)

    @JvmField
    val guiVolume: SliderSetting = SliderSetting("guiVolume", "Menu Volume", "How loud the menu's sounds are.", 0.0, 100.0, 100.0, 1.0).unit("%").keywords(*KEYWORDS)

    @JvmField
    val sliderTicks: BooleanSetting = BooleanSetting("sliderTicks", "Slider Ticks", "Soft ticks while a slider or color moves, higher as its value rises.", true).keywords(*KEYWORDS)

    @JvmField
    val noResults: BooleanSetting = BooleanSetting("noResultsSound", "No-Results Sound", "A soft low tone when a search stops finding anything.", true).keywords(*KEYWORDS)

    @JvmField
    val hover: BooleanSetting = BooleanSetting("hoverSounds", "Hover Sounds", "A very faint tick when the mouse comes onto something you can click.", false).keywords(*KEYWORDS)

    @JvmField
    val typing: BooleanSetting = BooleanSetting("typingSounds", "Typing Sounds", "A soft tick for each key typed into a text field or the search (Creamy: a keystroke, never the same twice, Space, Enter and Backspace their own, and the key coming back up).", false).keywords("sound", "sounds", "audio", "keyboard", "keystroke", "typing")

    init {
        val menuOn = BooleanSupplier { gui.get() }
        creamyTip.visibleWhen<Setting> { theme.get() == SoundTheme.CREAMY }
        guiVolume.visibleWhen<Setting>(menuOn)
        sliderTicks.visibleWhen<Setting>(menuOn)
        noResults.visibleWhen<Setting>(menuOn)
        hover.visibleWhen<Setting>(menuOn)
        typing.visibleWhen<Setting>(menuOn)
        volume.preview<Setting>(previewOf(Sfx.SELECT))
        theme.preview<Setting> { ModSounds.previewTheme() }
        gui.preview<Setting>(previewOf(Sfx.CLICK))
        guiVolume.preview<Setting>(previewOf(Sfx.CLICK))
        sliderTicks.preview<Setting>(previewOf(Sfx.SLIDER_TICK))
        noResults.preview<Setting>(previewOf(Sfx.EMPTY))
        hover.preview<Setting>(previewOf(Sfx.HOVER))
        typing.preview<Setting>(previewOf(Sfx.KEY))
    }

    fun all(): Array<Setting> = arrayOf(mute, volume, theme, creamyTip, gui, guiVolume, sliderTicks, noResults, hover, typing)

    private companion object {
        private val KEYWORDS = arrayOf("sound", "sounds", "audio", "volume", "mute", "sfx")

        private fun previewOf(sfx: Sfx): Runnable = Runnable { ModSounds.previewGui(sfx) }
    }
}
