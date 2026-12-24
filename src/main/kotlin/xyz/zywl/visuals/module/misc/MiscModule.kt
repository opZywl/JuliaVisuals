/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.misc

import com.google.gson.JsonObject
import java.util.ArrayList
import java.util.Locale
import java.util.function.BooleanSupplier
import java.util.function.Supplier
import xyz.zywl.visuals.compat.RenderGameOverlayEvent
import xyz.zywl.visuals.core.Core
import xyz.zywl.visuals.core.Keybinds
import xyz.zywl.visuals.gui.ZywlScreen
import xyz.zywl.visuals.gui.widget.Widget
import xyz.zywl.visuals.module.MiniSection
import xyz.zywl.visuals.module.MiniSections
import xyz.zywl.visuals.module.Module
import xyz.zywl.visuals.module.misc.skins.SkinLibrary
import xyz.zywl.visuals.module.misc.skins.Skins
import xyz.zywl.visuals.module.watermark.IslandIcons
import xyz.zywl.visuals.render.OptiFineCompat
import xyz.zywl.visuals.render.post.PostChain
import xyz.zywl.visuals.setting.BooleanSetting
import xyz.zywl.visuals.setting.Displayable
import xyz.zywl.visuals.setting.KeyBindSetting
import xyz.zywl.visuals.setting.ModeSetting
import xyz.zywl.visuals.setting.Setting
import xyz.zywl.visuals.setting.SliderSetting
import xyz.zywl.visuals.setting.TextSetting
import xyz.zywl.visuals.setting.WidgetSetting
import net.minecraft.client.Minecraft
import net.minecraft.client.renderer.OpenGlHelper
import net.minecraft.client.settings.KeyBinding
import net.minecraft.util.BlockPos
import net.minecraft.world.biome.BiomeGenBase

class MiscModule : Module("misc", "Misc", "Small options that don't belong anywhere else: skins, saturation, fullbright, the time and weather you see, hide armor, the hurt camera.", true) {
    override val tabs = MiniSections(this)
    private val skinTab: MiniSection
    private val satTab: MiniSection
    private val fullbrightTab: MiniSection
    private val timeTab: MiniSection
    private val weatherTab: MiniSection
    private val armorTab: MiniSection
    private val hurtTab: MiniSection
    @JvmField val skins: Skins
    @JvmField internal val hide: Array<Array<BooleanSetting>>
    @JvmField val armorOn: BooleanSetting
    @JvmField val hurtOn: BooleanSetting
    @JvmField val heads: BooleanSetting
    @JvmField val hurtShake: SliderSetting
    @JvmField val satOn: BooleanSetting
    @JvmField val satDimension: ModeSetting<Dimension>
    @JvmField internal val satValues: Array<Array<SliderSetting>>
    @JvmField val satApplyTo: ModeSetting<ApplyTo>
    @JvmField val satPerDimension: ModeSetting<PerDimension>
    @JvmField val satToggleKey: KeyBindSetting
    @JvmField val satTransition: SliderSetting
    @JvmField internal val saturation: Saturation
    @JvmField val fullbrightOn: BooleanSetting
    @JvmField val timeOn: BooleanSetting
    @JvmField val timeSmooth: BooleanSetting
    @JvmField val weatherOn: BooleanSetting
    @JvmField val weatherSmooth: BooleanSetting
    @JvmField val fullbrightStrength: SliderSetting
    @JvmField val timeClock: SliderSetting
    @JvmField val weatherStrength: SliderSetting
    @JvmField val fullbrightToggleKey: KeyBindSetting
    @JvmField val weather: ModeSetting<Weather>
    @JvmField internal val fullbright: Fullbright
    @JvmField internal val timeChanger: TimeChanger
    @JvmField internal val weatherChanger: WeatherChanger
    private var dimensionForTest = -1

    init {
        skinTab = tabs.add("skins", "Skins", IslandIcons.Icon.SKIN)
        satTab = tabs.add("saturation", "Saturation", IslandIcons.Icon.PALETTE)
        fullbrightTab = tabs.add("fullbright", "Fullbright", IslandIcons.Icon.SUN)
        timeTab = tabs.add("time", "Time Changer", IslandIcons.Icon.CLOCK)
        weatherTab = tabs.add("weather", "Weather Changer", IslandIcons.Icon.CLOUD)
        armorTab = tabs.add("armor", "Hide armor", IslandIcons.Icon.ARMOR)
        hurtTab = tabs.add("hurt", "Hurtcam", IslandIcons.Icon.SHAKE)
        val skinOn = tabs.attachSwitch(skinTab, own(skinTab, BooleanSetting("skin.enabled", "Use a Custom Skin", "Wears the skin you picked, on your screen only: other players keep seeing your account's skin. Picking a skin turns this on.", false).keywords<BooleanSetting>("skin", "skins", "custom skin", "change skin", "enabled")))
        own(skinTab, object : WidgetSetting("skin.current", "Current Skin", "The skin you wear now, on a figure: drag it to turn it; Idle or Walk, Front or Back.") {
            override fun createWidget(): Widget = skinController().currentWidget()
        }.keywords<WidgetSetting>("preview", "current skin", "model", "slim", "classic", "alex", "steve", "hd skin"))
        own(skinTab, (object : WidgetSetting("skin.back", "Back to My Account Skin", "Turns Use a Custom Skin off: your account's skin shows again (the skin you picked stays in the library).") {
            override fun createWidget(): Widget = skinController().backWidget()
        }.visibleWhen<WidgetSetting>(BooleanSupplier { skinController().active() })).keywords<WidgetSetting>("account skin", "default skin", "reset skin", "real skin"))
        own(skinTab, object : WidgetSetting("skin.add", "Add Skins", "Upload your own PNG skins (HD too), or drop them into the skins folder and press Reload.") {
            override fun createWidget(): Widget = skinController().addWidget()
        }.keywords<WidgetSetting>("upload", "png", "import", "folder", "reload", "hd skin", "file"))
        own(skinTab, object : WidgetSetting("skin.library", "Your Skins", "Your skins: click one to wear it; \u22ef or right-click for Rename, Model, Favorite, Show in folder and Delete.") {
            override fun createWidget(): Widget = skinController().libraryWidget()
        }.keywords<WidgetSetting>("library", "skins", "wear", "favorite", "rename", "delete", "slim", "classic", "hd skin"))
        val skinWorn = own(skinTab, TextSetting("skin.worn", "Skin Picked", "The skin picked in the library (its hash and name).", "", 80).nested<TextSetting>())
        val skinSort = own(skinTab, ModeSetting<SkinLibrary.Sort>("skin.sort", "Sort", "The library's order.", SkinLibrary.Sort::class.java, SkinLibrary.Sort.RECENT).nested<ModeSetting<SkinLibrary.Sort>>())
        val skinFavorites = own(skinTab, BooleanSetting("skin.favoritesFirst", "Favorites First", "Your favorite skins come first in the library.", true).nested<BooleanSetting>())
        val skinAutoModel = own(skinTab, (BooleanSetting("skin.autoModel", "Auto-Detect Model for Uploads", "New skins get the Slim model (3-pixel arms) when the outer strip of the right arm is see-through, else Classic. Off: Classic (change it on the skin's card).", true).group<BooleanSetting>("Advanced")).keywords<BooleanSetting>("slim", "classic", "alex", "steve", "model", "arms"))
        val skinRemember = BooleanSetting("skin.rememberSearches", "Remember Recent Searches", "", true)
        own(skinTab, (KeyBindSetting("skin.wheelKey", "Skin Wheel", "Hold (or tap, with the weapon wheel's Toggle) to pick one of your favorite skins on a wheel: the weapon wheel's, with its look and controls. Unbound at first (also in Options \u203a Controls).", Supplier<KeyBinding> { Keybinds.skinWheel }).group<KeyBindSetting>("Quick switch")).keywords<KeyBindSetting>("wheel", "keybind", "hotkey", "favorite", "quick"))
        own(skinTab, (KeyBindSetting("skin.nextKey", "Next Favorite", "Wears your next favorite skin (by name, the skin wheel's order). Unbound at first.", Supplier<KeyBinding> { Keybinds.nextSkin }).group<KeyBindSetting>("Quick switch")).keywords<KeyBindSetting>("keybind", "hotkey", "cycle", "favorite"))
        own(skinTab, (KeyBindSetting("skin.prevKey", "Previous Favorite", "Wears your previous favorite skin. Unbound at first.", Supplier<KeyBinding> { Keybinds.previousSkin }).group<KeyBindSetting>("Quick switch")).keywords<KeyBindSetting>("keybind", "hotkey", "cycle", "favorite"))
        val skinNotify = own(skinTab, (BooleanSetting("skin.notify", "Notification", "The island shows \"Skin: Notch\" when a key or the wheel changes your skin.", true).group<BooleanSetting>("Quick switch")).keywords<BooleanSetting>("island", "notice", "toast"))
        val skinAsk = BooleanSetting("skin.askAccount", "Ask Before Changing My Account Skin", "", true)
        skins = Skins(this, skinOn, skinWorn, skinSort, skinFavorites, skinAutoModel, skinRemember, skinNotify, skinAsk)
        satOn = tabs.attachSwitch(satTab, own(satTab, BooleanSetting("sat.enabled", "Enabled", "Changes how colorful the world looks. Off: vanilla's colors.", false).keywords<BooleanSetting>("saturation", "colors", "colours", "color grading", "filter")))
        own(satTab, object : WidgetSetting("sat.preview", "Before / After", "Your view as it is (left) and with these values (right): drag the line between them. Hold Peek to see the whole screen.") {
            override fun createWidget(): Widget = SaturationPreviewWidget(this@MiscModule)
        }.keywords<WidgetSetting>("preview", "before", "after", "peek"))
        own(satTab, object : WidgetSetting("sat.looks", "Looks", "One-click starting points: they set Saturation, Contrast and Vibrance (with Per dimension, the dimension's shown), and turn Saturation on.") {
            override fun createWidget(): Widget = SaturationLooksWidget(this@MiscModule)
        }.keywords<WidgetSetting>("vivid", "punchy", "soft", "cinematic", "black and white", "grayscale", "greyscale", "look", "preset"))
        val perDim = BooleanSupplier { usesPerDimension() }
        satDimension = own(satTab, ((ModeSetting<Dimension>("sat.dimension", "Dimension", "Whose values the sliders below show: it follows the dimension you are in.", Dimension::class.java, Dimension.OVERWORLD).notSaved<ModeSetting<Dimension>>()).visibleWhen<ModeSetting<Dimension>>(perDim)).keywords<ModeSetting<Dimension>>("overworld", "nether", "end", "dimension"))
        satValues = Array(4) { set ->
            val shows = BooleanSupplier { shownDimensionSet(set) }
            val suffix = SET_NAMES[set]?.let { " " + it }.orEmpty()
            arrayOf(
                own(satTab, SliderSetting(SET_IDS[set] + ".saturation", "Saturation", "How colorful the world is" + suffix + ": 0% is black and white, 100% unchanged, 200% very vivid.", 0.0, 200.0, 100.0, 1.0).unit("%").visibleWhen<SliderSetting>(shows).keywords<SliderSetting>("saturation", "colors", "grayscale", "black and white")),
                own(satTab, SliderSetting(SET_IDS[set] + ".contrast", "Contrast", "Darks darker and lights lighter" + suffix + ", around mid-grey: 100% unchanged.", 50.0, 200.0, 100.0, 1.0).unit("%").visibleWhen<SliderSetting>(shows).keywords<SliderSetting>("contrast")),
                own(satTab, SliderSetting(SET_IDS[set] + ".vibrance", "Vibrance", "Like Saturation" + suffix + ", but muted colors move more than strong ones, so the sky, wool and skins don't turn garish; below 0% it mutes them.", -100.0, 100.0, 0.0, 1.0).unit("%").visibleWhen<SliderSetting>(shows).keywords<SliderSetting>("vibrance", "vibrancy"))
            )
        }
        satApplyTo = own(satTab, ModeSetting<ApplyTo>("sat.applyTo", "Apply To", "World only: the world, your hand and the held item, the HUD and menus keep their colors. World and HUD: the HUD too (never this mod's menu).", ApplyTo::class.java, ApplyTo.WORLD).keywords<ModeSetting<ApplyTo>>("hud"))
        satPerDimension = own(satTab, ModeSetting<PerDimension>("sat.perDimension", "Per Dimension", "Same everywhere, or the Overworld, the Nether and the End each with their own values (a dimension change blends in about a second).", PerDimension::class.java, PerDimension.SAME).keywords<ModeSetting<PerDimension>>("nether", "end", "overworld", "dimension"))
        satToggleKey = own(satTab, KeyBindSetting("sat.toggleKey", "Toggle Key", "A key that turns Saturation on and off, with the island's notice (also in Options \u203a Controls).", Supplier<KeyBinding> { Keybinds.toggleSaturation }).keywords<KeyBindSetting>("keybind", "hotkey"))
        satTransition = own(satTab, SliderSetting("sat.transition", "Transition", "How long changes and switching on and off take to blend in; 0 s snaps.", 0.0, 1.0, 0.25, 0.05).unit("s").keywords<SliderSetting>("fade", "smooth"))
        saturation = Saturation(this)
        PostChain.register(saturation)
        fullbrightOn = tabs.attachSwitch(fullbrightTab, own(fullbrightTab, BooleanSetting("fullbright.enabled", "Enabled", "Lights up everything, at night and in caves, only on your screen. Off: vanilla's light. Your Brightness setting is never changed.", false).keywords<BooleanSetting>("fullbright", "full bright", "brightness", "gamma", "night vision", "light", "dark", "caves")))
        fullbrightStrength = own(fullbrightTab, SliderSetting("fullbright.strength", "Strength", "100% lights everything fully; lower values brighten the world but keep some shading.", 10.0, 100.0, 100.0, 5.0).unit("%").keywords<SliderSetting>("brightness", "gamma", "night vision", "light"))
        fullbrightToggleKey = own(fullbrightTab, KeyBindSetting("fullbright.toggleKey", "Toggle Key", "A key that turns Fullbright on and off, with the island's notice (also in Options \u203a Controls).", Supplier<KeyBinding> { Keybinds.toggleFullbright }).keywords<KeyBindSetting>("keybind", "hotkey", "brightness", "gamma"))
        fullbright = Fullbright(this)
        timeOn = tabs.attachSwitch(timeTab, own(timeTab, BooleanSetting("time.enabled", "Enabled", "Sets the time of day you see, only on your screen: the server's time keeps going underneath. Overworld only.", false).keywords<BooleanSetting>("time", "time changer", "day", "night", "clock", "daytime", "nighttime")))
        timeClock = own(timeTab, SliderSetting("time.clock", "Time", "The time of day you see, on Minecraft's clock: sunrise is 06:00, noon 12:00, sunset 18:00 and midnight 00:00. The sky, the sun, the moon, the stars and the light follow it.", 0.0, 1439.0, 720.0, 1.0).clock().keywords<SliderSetting>("time", "clock", "hour", "day", "night"))
        own(timeTab, object : WidgetSetting("time.presets", "Presets", "One click sets the Time: Sunrise 06:00, Noon 12:00, Sunset 18:00 or Midnight 00:00 (and turns the Time Changer on).") {
            override fun createWidget(): Widget = TimePresetsWidget(this@MiscModule)
        }.keywords<WidgetSetting>("sunrise", "noon", "sunset", "midnight", "dawn", "dusk", "day", "night"))
        timeSmooth = own(timeTab, BooleanSetting("time.smooth", "Smooth", "A change glides to the new time over about a second instead of jumping; turning the Time Changer off glides back to the real time.", true).keywords<BooleanSetting>("glide", "fade", "transition"))
        timeChanger = TimeChanger(this)
        weatherOn = tabs.attachSwitch(weatherTab, own(weatherTab, BooleanSetting("weather.enabled", "Enabled", "Sets the weather you see, only on your screen: the server's weather is unchanged. Overworld only.", false).keywords<BooleanSetting>("weather", "weather changer", "rain", "snow", "thunder", "storm", "clear")))
        weather = own(weatherTab, ModeSetting<Weather>("weather.type", "Weather", "Clear hides the server's rain and snow; Rain falls where vanilla rain would; Thunderstorm darkens the sky like a vanilla storm; Snow turns all of it into snow, without a sound.", Weather::class.java, Weather.CLEAR).keywords<ModeSetting<Weather>>("clear", "rain", "thunder", "thunderstorm", "storm", "snow", "sunny"))
        weatherStrength = own(weatherTab, (SliderSetting("weather.strength", "Strength", "How heavy the rain or snow is.", 10.0, 100.0, 100.0, 5.0).unit("%").visibleWhen<SliderSetting>(BooleanSupplier { weather.get() != Weather.CLEAR })).keywords<SliderSetting>("rain", "snow", "heavy", "intensity"))
        weatherSmooth = own(weatherTab, BooleanSetting("weather.smooth", "Smooth", "Changes fade over about two seconds, like vanilla weather (rain and snow trade places through nothing).", true).keywords<BooleanSetting>("fade", "transition"))
        weatherChanger = WeatherChanger(this)
        armorOn = tabs.attachSwitch(armorTab, own(armorTab, BooleanSetting("armor.enabled", "Enabled", "Hides the pieces of armor picked below. Off: every piece shows, as in vanilla.", false)))
        own(armorTab, object : WidgetSetting("armor", "Hide Armor", "Hide pieces of armor: yours (in third person and the inventory) and other players' (on your screen only). Only the look: the armor still counts.") {
            override fun createWidget(): Widget = ArmorGridWidget(this@MiscModule)
        }.keywords<WidgetSetting>("armor", "armour", "helmet", "chestplate", "leggings", "boots", "hide armor", "invisible armor"))
        hide = Array(PIECES.size) { i ->
            val piece = PIECES[i].lowercase(Locale.ROOT)
            arrayOf(
                own(armorTab, BooleanSetting("armor.me." + KEYS[i], "Hide My " + PIECES[i], "Your " + piece + " is not drawn (in third person and the inventory).", false).nested<BooleanSetting>()),
                own(armorTab, BooleanSetting("armor.others." + KEYS[i], "Hide Others' " + PIECES[i], "Other players' " + piece + " is not drawn, on your screen only.", false).nested<BooleanSetting>())
            )
        }
        heads = own(armorTab, BooleanSetting("armor.heads", "Heads and Pumpkins", "Where the helmet is hidden, heads and pumpkins worn on the head are hidden too.", true).keywords<BooleanSetting>("skull", "pumpkin", "head"))
        hurtOn = tabs.attachSwitch(hurtTab, own(hurtTab, BooleanSetting("hurt.enabled", "Enabled", "Changes how much the camera shakes when you take damage. Off: vanilla's shake.", false).keywords<BooleanSetting>("hurtcam", "hurt cam")))
        hurtShake = own(hurtTab, SliderSetting("hurtShake", "Hurt Shake", "How much the camera shakes and tilts when you take damage: 100% is vanilla, 0% turns it off. Only the camera: the hearts' flash, the sounds and the Weapons' hurt jolt stay.", 0.0, 100.0, 100.0, 5.0).unit("%").keywords<SliderSetting>("hurtcam", "hurt cam", "camera shake", "damage tilt", "screen shake"))
        hurtShake.info(Supplier<String> { if (MiscHooks.hurtHooked()) null else "its game hook could not be installed here" }, BooleanSupplier { !MiscHooks.hurtHooked() })
        MiscHooks.module = this
    }

    private fun <S : Setting> own(tab: MiniSection, setting: S): S = add(setting.ownedBy<S>(tab))

    private fun skinController(): Skins = skins

    private fun usesPerDimension(): Boolean = satPerDimension.get() == PerDimension.PER_DIMENSION

    private fun shownDimensionSet(set: Int): Boolean =
        if (set == 0) !usesPerDimension() else usesPerDimension() && satDimension.get().ordinal == set - 1

    override fun onClientTick() {
        skins.update()
        skins.wheel()
    }

    override fun onTick() {
        skins.wheel()?.tick()
    }

    override fun onRenderOverlay(partialTicks: Float) {
        skins.wheel()?.drawBackdrop()
    }

    override fun onOverlayElement(type: RenderGameOverlayEvent.ElementType?, partialTicks: Float): Boolean {
        val wheel = skins.wheel()
        return type == RenderGameOverlayEvent.ElementType.CROSSHAIRS && wheel != null && wheel.showing()
    }

    override fun onRenderHud(partialTicks: Float) {
        skins.wheel()?.drawHud()
    }

    override fun onDisable() {
        skins.stop()
    }

    @JvmName("hidden")
    internal fun hidden(piece: Int, me: Boolean): Boolean =
        armorTab.on() && hide[piece][if (me) 0 else 1].get()

    @JvmName("cell")
    internal fun cell(piece: Int, me: Boolean): Boolean = hide[piece][if (me) 0 else 1].get()

    @JvmName("hurtActive")
    internal fun hurtActive(): Boolean = hurtTab.on()

    fun dimensionForTest(dim: Int) {
        dimensionForTest = dim
    }

    @JvmName("dimensionIndex")
    internal fun dimensionIndex(mc: Minecraft): Int {
        if (dimensionForTest >= 0) return dimensionForTest
        return when (mc.theWorld?.provider?.dimensionId) {
            -1 -> 1
            1 -> 2
            else -> 0
        }
    }

    @JvmName("followDimension")
    internal fun followDimension(mc: Minecraft, dim: Int) {
        if (mc.currentScreen !is ZywlScreen && satDimension.get().ordinal != dim) {
            satDimension.set(Dimension.values()[dim])
        }
    }

    @JvmName("satValues")
    internal fun satValues(dim: Int): FloatArray {
        val set = satValues[if (usesPerDimension()) 1 + dim else 0]
        return floatArrayOf(set[0].getFloat() / 100.0f, set[1].getFloat() / 100.0f, set[2].getFloat() / 100.0f)
    }

    @JvmName("shownSet")
    internal fun shownSet(): Array<SliderSetting> =
        satValues[if (usesPerDimension()) 1 + satDimension.get().ordinal else 0]

    @JvmName("applyLook")
    internal fun applyLook(look: Int) {
        val set = shownSet()
        for (index in 0 until 3) set[index].set(LOOKS[look][index].toDouble())
        satOn.set(true)
    }

    @JvmName("currentLook")
    internal fun currentLook(): Int {
        val set = shownSet()
        return LOOKS.indexOfFirst { look ->
            set[0].getInt() == look[0] && set[1].getInt() == look[1] && set[2].getInt() == look[2]
        }
    }

    fun toggleSaturation(): Boolean {
        val on = !isEnabled || !satOn.get()
        if (on && !isEnabled) isEnabled = true
        satOn.set(on)
        return on
    }

    override val notice: Module.Notice?
        get() {
            return when (tabs.current()) {
                fullbrightTab -> fullbrightNotice()
                timeTab -> timeNotice()
                weatherTab -> weatherNotice()
                satTab -> saturationNotice()
                else -> null
            }
        }

    private fun saturationNotice(): Module.Notice? {
        val failure = saturation.failure()
        if (failure != null) {
            return Module.Notice("Saturation stopped working on this graphics driver (" + failure + ") and is off until the game restarts. The log has the details.", true)
        }
        if (!OpenGlHelper.shadersSupported) {
            return Module.Notice("Saturation needs OpenGL shaders, which this graphics driver doesn't offer, so its options are off.", true)
        }
        if (Minecraft.getMinecraft().gameSettings?.anaglyph == true) {
            return Module.Notice("Saturation is off while 3D Anaglyph is on (Options \u203a Video Settings).", false)
        }
        return null
    }

    fun saturationStateForTest(): String = saturation.stateForTest()

    fun saturationBlendedForTest(): FloatArray = saturation.blendedForTest()

    fun saturationForTest(sat: Int, con: Int, vib: Int) {
        val set = shownSet()
        set[0].set(sat.toDouble())
        set[1].set(con.toDouble())
        set[2].set(vib.toDouble())
    }

    fun saturationSetForTest(which: Int, sat: Int, con: Int, vib: Int) {
        satValues[which][0].set(sat.toDouble())
        satValues[which][1].set(con.toDouble())
        satValues[which][2].set(vib.toDouble())
    }

    fun resetSaturationForTest() {
        for (setting in settings) {
            if (setting.id.startsWith("sat.") && setting !is KeyBindSetting) setting.reset()
        }
        dimensionForTest = -1
    }

    fun lookForTest(look: Int): Int {
        applyLook(look)
        return currentLook()
    }

    fun saturationTimesForTest(on: Boolean): String {
        Saturation.timingForTest = on
        return saturation.timesForTest()
    }

    fun saturationPointForTest(at: PostChain.Point?) {
        Saturation.pointForTest = at
        saturation.resetTimesForTest()
    }

    fun saturationPassForTest(): PostChain.Pass = saturation

    @JvmName("fullbrightActive")
    internal fun fullbrightActive(): Boolean =
        fullbrightTab.on() && fullbright.hooked() && !MiscHooks.fullbrightBroken

    @JvmName("fullbrightStrength")
    internal fun fullbrightStrength(): Float = fullbrightStrength.getFloat() / 100.0f

    @JvmName("timeActive")
    internal fun timeActive(): Boolean = timeTab.on() && timeChanger.hooked() && !MiscHooks.timeBroken

    @JvmName("timeMinute")
    internal fun timeMinute(): Int = timeClock.getInt()

    @JvmName("timeSmooth")
    internal fun timeSmooth(): Boolean = timeSmooth.get()

    @JvmName("weatherActive")
    internal fun weatherActive(): Boolean = weatherTab.on() && weatherChanger.hooked() && !MiscHooks.weatherBroken

    @JvmName("weatherKind")
    internal fun weatherKind(): Weather = weather.get()

    @JvmName("weatherStrength")
    internal fun weatherStrength(): Float = weatherStrength.getFloat() / 100.0f

    @JvmName("weatherSmooth")
    internal fun weatherSmooth(): Boolean = weatherSmooth.get()

    fun fullbrightKey(): Boolean {
        val on = !isEnabled || !fullbrightOn.get()
        if (on && !isEnabled) isEnabled = true
        fullbrightOn.set(on)
        val status = if (on) "\u00a7aON" else "\u00a7cOFF"
        Minecraft.getMinecraft().ingameGUI?.setRecordPlaying("\u00a7dVisuals \u00a78\u00bb \u00a7fFullbright " + status, false)
        Core.instance!!.waterMark?.partOnOff("fullbright", "Fullbright", on)
        return on
    }

    @JvmName("applyTimePreset")
    internal fun applyTimePreset(i: Int) {
        timeClock.set(TIME_PRESETS[i].toDouble())
        timeOn.set(true)
    }

    @JvmName("currentTimePreset")
    internal fun currentTimePreset(): Int = TIME_PRESETS.indexOfFirst { timeClock.getInt() == it }

    private fun fullbrightNotice(): Module.Notice? {
        if (!fullbright.hooked() || MiscHooks.fullbrightBroken) {
            return Module.Notice("Fullbright couldn't hook into the game's lighting here, so it stays off.", true)
        }
        if (OptiFineCompat.shadersActive()) {
            return Module.Notice("A shader pack's own lighting may limit Fullbright.", false)
        }
        return null
    }

    private fun timeNotice(): Module.Notice? {
        if (!timeChanger.hooked() || MiscHooks.timeBroken) {
            return Module.Notice("The Time Changer couldn't hook into the game here, so it stays off.", true)
        }
        return if (elsewhere()) Module.Notice("The Time Changer works in the Overworld only: the Nether and the End have no day cycle.", false) else null
    }

    private fun weatherNotice(): Module.Notice? {
        if (!weatherChanger.hooked() || MiscHooks.weatherBroken) {
            return Module.Notice("The Weather Changer couldn't hook into the game here, so it stays off.", true)
        }
        if (weather.get() == Weather.SNOW && !weatherChanger.snowHooked()) {
            return Module.Notice("Snow couldn't hook into the game's rain here, so it shows as rain.", false)
        }
        return if (elsewhere()) Module.Notice("The Weather Changer works in the Overworld only.", false) else null
    }

    fun worldViewOffForTest() {
        for (setting in settings) {
            val id = setting.id
            if ((id.startsWith("fullbright.") || id.startsWith("time.") || id.startsWith("weather.")) &&
                setting !is KeyBindSetting
            ) setting.reset()
        }
        fullbright.aroundForTest(false)
    }

    fun worldHooksForTest(): BooleanArray = booleanArrayOf(
        fullbright.hooked(), timeChanger.hooked(), weatherChanger.hooked(), weatherChanger.snowHooked()
    )

    fun fullbrightForTest(on: Boolean, strength: Int) {
        fullbrightStrength.set(strength.toDouble())
        fullbrightOn.set(on)
    }

    fun fullbrightStateForTest(): FloatArray = fullbright.stateForTest()

    fun fullbrightAroundForTest(on: Boolean) {
        fullbright.aroundForTest(on)
    }

    fun lightmapForTest(index: Int): Int = MiscHooks.lightmapColor(index)

    fun timeForTest(on: Boolean, minute: Int, smooth: Boolean) {
        timeClock.set(minute.toDouble())
        timeSmooth.set(smooth)
        timeOn.set(on)
    }

    fun timeShownForTest(): Double = timeChanger.shownForTest()

    fun currentTimePresetForTest(): Int = currentTimePreset()

    fun applyTimePresetForTest(i: Int) {
        applyTimePreset(i)
    }

    fun weatherForTest(on: Boolean, kind: Weather?, strength: Int, smooth: Boolean) {
        weather.set(kind)
        weatherStrength.set(strength.toDouble())
        weatherSmooth.set(smooth)
        weatherOn.set(on)
    }

    fun weatherStateForTest(): FloatArray = weatherChanger.stateForTest()

    fun realRainForTest(): Float {
        var out = 0.0f
        MiscHooks.real { out = Minecraft.getMinecraft().theWorld?.getRainStrength(1.0f) ?: 0.0f }
        return out
    }

    fun temperatureForTest(biome: BiomeGenBase?, pos: BlockPos?): Float = MiscHooks.temperature(biome, pos)

    override fun afterLoad(json: JsonObject?): Boolean {
        var changed = false
        if (json != null && !json.has("armor.enabled")) {
            var any = false
            for (row in hide) for (cell in row) any = any or cell.get()
            if (any != armorOn.get()) armorOn.set(any)
            changed = changed or any
        }
        if (json != null && !json.has("hurt.enabled")) {
            val shaken = hurtShake.getInt() != 100
            if (shaken != hurtOn.get()) hurtOn.set(shaken)
            changed = changed or shaken
        }
        return changed
    }

    override fun summary(): String {
        val hidden = if (armorOn.get()) hide.sumOf { row -> row.count { it.get() } } else 0
        val parts = ArrayList<String>()
        if (skins.active() && skins.wornEntry() != null) parts.add("Skin " + skins.wornEntry()!!.name)
        if (satOn.get()) {
            val look = currentLook()
            parts.add(if (look > 0) LOOK_NAMES[look] else "Saturation " + shownSet()[0].getInt() + "%")
        }
        if (fullbrightOn.get()) {
            parts.add(if (fullbrightStrength.getInt() < 100) "Fullbright " + fullbrightStrength.getInt() + "%" else "Fullbright")
        }
        if (timeOn.get()) parts.add("Time " + TimePresetsWidget.clock(timeClock.getInt()))
        if (weatherOn.get()) parts.add(weather.get().displayName())
        if (hidden > 0) parts.add("Hides " + hidden + if (hidden == 1) " piece" else " pieces")
        if (hurtOn.get() && hurtShake.getInt() != 100) parts.add("Hurt shake " + hurtShake.getInt() + "%")
        return if (parts.isEmpty()) "Vanilla" else parts.take(2).joinToString(", ")
    }

    fun lastTiltForTest(): Float = MiscHooks.lastTilt

    fun hideForTest(piece: Int, me: Boolean, on: Boolean) {
        hide[piece][if (me) 0 else 1].set(on)
        if (on) armorOn.set(true)
    }

    fun hooksForTest(): BooleanArray = booleanArrayOf(MiscHooks.armorHooked(), MiscHooks.hurtHooked())

    enum class ApplyTo(private val label: String, private val detail: String) : Displayable {
        WORLD("World only", "The world, your hand and the held item; the HUD, chat, the island and every menu keep their colors"),
        WORLD_AND_HUD("World and HUD", "The HUD too: hotbar, chat, scoreboard, tab list, the island (never this mod's menu)");

        override fun displayName(): String = label
        override fun description(): String = detail
    }

    enum class PerDimension(private val label: String, private val detail: String) : Displayable {
        SAME("Same everywhere", "One set of values in every dimension"),
        PER_DIMENSION("Per dimension", "The Overworld, the Nether and the End each keep their own values");

        override fun displayName(): String = label
        override fun description(): String = detail
    }

    enum class Dimension(private val label: String) : Displayable {
        OVERWORLD("Overworld"),
        NETHER("Nether"),
        END("End");

        override fun displayName(): String = label
        override fun description(): String = "Its own Saturation, Contrast and Vibrance"
    }

    enum class Weather(private val label: String, private val detail: String) : Displayable {
        CLEAR("Clear", "No rain or snow, even while the server's weather has some"),
        RAIN("Rain", "Rain where vanilla rain falls (snow in cold biomes; deserts and other dry biomes stay dry)"),
        THUNDERSTORM("Thunderstorm", "Rain under a dark stormy sky, like a vanilla storm; lightning only when the server sends it"),
        SNOW("Snow", "Snow everywhere rain would fall, even in warm biomes (dry biomes stay dry); silent");

        override fun displayName(): String = label
        override fun description(): String = detail
    }

    companion object {
        @JvmField internal val PIECES = arrayOf("Helmet", "Chestplate", "Leggings", "Boots")
        private val KEYS = arrayOf("helmet", "chestplate", "leggings", "boots")
        @JvmField internal val TIME_PRESET_NAMES = arrayOf("Sunrise", "Noon", "Sunset", "Midnight")
        @JvmField internal val TIME_PRESETS = intArrayOf(360, 720, 1080, 0)
        @JvmField internal val LOOK_NAMES = arrayOf("Vanilla", "Vivid", "Punchy", "Soft", "Cinematic", "Black & white")
        @JvmField internal val LOOKS = arrayOf(
            intArrayOf(100, 100, 0), intArrayOf(135, 105, 20), intArrayOf(115, 125, 10),
            intArrayOf(90, 90, 0), intArrayOf(85, 115, -10), intArrayOf(0, 115, 0)
        )
        private val SET_IDS = arrayOf("sat", "sat.overworld", "sat.nether", "sat.end")
        private val SET_NAMES = arrayOf(null, "in the Overworld", "in the Nether", "in the End")

        private fun elsewhere(): Boolean =
            Minecraft.getMinecraft().theWorld?.provider?.let { it.dimensionId != 0 } ?: false
    }
}
