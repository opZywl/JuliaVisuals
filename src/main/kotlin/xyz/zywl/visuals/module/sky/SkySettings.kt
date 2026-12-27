/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.sky

import com.google.gson.JsonElement
import com.google.gson.JsonObject
import xyz.zywl.visuals.setting.BooleanSetting
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.ModeSetting
import xyz.zywl.visuals.setting.Setting
import xyz.zywl.visuals.setting.SettingStyle
import xyz.zywl.visuals.setting.SliderSetting
import java.util.IdentityHashMap
import java.util.Locale
import java.util.function.Supplier

class SkySettings(
    @JvmField val sky: SkyStyle,
    private val owner: SettingStyle?,
    noMusic: Supplier<String>?
) {
    @JvmField
    val common: MutableList<Setting> = ArrayList()

    private var own = emptyArray<Setting>()
    private val defaults = IdentityHashMap<Setting, JsonElement?>()
    private var modifiedKnown = false
    private var modified = false

    @JvmField
    val speed = add(SliderSetting(id("speed"), "Animation Speed", "How fast the sky moves. 0 freezes it.", 0.0, 3.0, 1.0, 0.05).unit("x"), "Motion")

    @JvmField
    val scale = add(SliderSetting(id("scale"), "Pattern Size", "Size of the shapes in the sky.", 0.5, 2.0, 1.0, 0.05).unit("x"), "Motion")

    @JvmField
    val rotation = add(SliderSetting(id("rotation"), "Rotation", "Slowly turns the whole sky; below 0 it turns the other way.", -6.0, 6.0, 0.0, 0.1).unit("\u00b0/s"), "Motion")

    @JvmField
    val parallax = add(SliderSetting(id("parallax"), "Parallax", "The sky shifts a little as you move around, for depth.", 0.0, 1.0, 0.3, 0.05), "Motion")

    @JvmField
    val fadeIn = add(
        SliderSetting(id("fadeIn"), "Fade-In", "How long this sky takes to crossfade in when you switch to it. 0 switches at once.", 0.0, 5.0, SMOOTH_SECONDS, 0.1).unit("s"),
        "Motion"
    ) {
        keywords<Setting>("crossfade", "fade", "transition", "smooth switching")
    }

    @JvmField
    val colorSource = add(
        ModeSetting(id("colorSource"), "Colors", "Where the sky's colors come from.", SkyModule.ColorSource::class.java, SkyModule.ColorSource.STYLE), "Color"
    )

    @JvmField
    val color = add(
        ColorSetting(id("color"), "Sky Color", "Your colors for the sky: one, a gradient of two, or chroma.", ColorSetting.Mode.GRADIENT, -50291, -9806593, 1.0), "Color"
    ) {
        visibleWhen<Setting> { colorSource.get() == SkyModule.ColorSource.CUSTOM }
    }

    @JvmField
    val brightness = add(SliderSetting(id("brightness"), "Brightness", "How bright the sky is.", 0.2, 1.5, 1.0, 0.05), "Color")

    @JvmField
    val saturation = add(SliderSetting(id("saturation"), "Saturation", "How vivid its colors are. 0 is black and white.", 0.0, 1.5, 1.0, 0.05), "Color")

    @JvmField
    val contrast = add(SliderSetting(id("contrast"), "Contrast", "Deeper darks and brighter lights (below 1: softer).", 0.5, 1.5, 1.0, 0.05), "Color")

    @JvmField
    val matchFog = add(
        BooleanSetting(id("matchFog"), "Match Fog", "The fog takes the sky's horizon color, so the world melts into the sky (Ambience's Atmosphere tint wins where it is on).", true),
        "Color"
    ) {
        keywords<Setting>("fog", "horizon", "tint")
    }

    @JvmField
    val fogBlend = add(SliderSetting(id("fogBlend"), "Fog Blend", "How far the fog's color goes towards the sky's.", 0.0, 1.0, 0.6, 0.05), "Color") {
        visibleWhen<Setting> { matchFog.get() }
    }

    @JvmField
    val show = add(
        ModeSetting(id("show"), "Show", "When this sky shows.", SkyModule.Show::class.java, SkyModule.Show.ALWAYS), "When"
    ) {
        keywords<Setting>("night", "day", "dusk")
    }

    @JvmField
    val dayBrightness = add(
        SliderSetting(id("dayBrightness"), "Day Brightness", "How bright this sky is in the daytime (1: as at night).", 0.2, 1.5, 1.0, 0.05), "When"
    ) {
        visibleWhen<Setting> { show.get() == SkyModule.Show.ALWAYS }
    }

    @JvmField
    val reactMusic = add(
        BooleanSetting(id("reactMusic"), "React to Music", "The sky pulses brighter and moves faster on the bass of the song you play (Spotify or another player; the game's own sounds never count). With Reduce Flashing on, it only moves faster.", false),
        "Music"
    ) {
        keywords<Setting>("audio", "beat", "bass", "pulse", "visualizer")
        unavailableWhen<Setting>(noMusic)
    }

    @JvmField
    val musicAmount = add(SliderSetting(id("musicAmount"), "Music Amount", "How strongly it reacts.", 0.0, 1.0, 0.6, 0.05), "Music") {
        visibleWhen<Setting> { reactMusic.get() }
        unavailableWhen<Setting>(noMusic)
    }

    @JvmField
    val sunMoon = add(
        ModeSetting(id("sunMoon"), "Sun & Moon", "Minecraft's sun and moon, none, or the sky's own.", SkyModule.Element::class.java, SkyModule.Element.STYLE), "Sky Elements"
    )

    @JvmField
    val clouds = add(
        ModeSetting(id("clouds"), "Clouds", "Minecraft's clouds (as they are, or tinted to the sky), none, or the sky's own.", SkyModule.Clouds::class.java, SkyModule.Clouds.STYLE),
        "Sky Elements"
    ) {
        keywords<Setting>("vanilla clouds")
    }

    @JvmField
    val stars = add(BooleanSetting(id("stars"), "Stars", "Stars wherever the sky is dark.", true), "Sky Elements")

    @JvmField
    val starDensity = add(SliderSetting(id("starDensity"), "Star Density", "How many stars there are.", 0.05, 1.0, 0.5, 0.05), "Sky Elements") {
        visibleWhen<Setting> { stars.get() }
    }

    @JvmField
    val twinkle = add(SliderSetting(id("twinkle"), "Twinkle", "How much the stars flicker.", 0.0, 1.0, 0.5, 0.05), "Sky Elements") {
        visibleWhen<Setting> { stars.get() }
    }

    @JvmField
    val starColor = add(
        ColorSetting(id("starColor"), "Star Color", "Color of the stars and shooting stars.", ColorSetting.Mode.STATIC, -1, -2562817, 1.0).skipSetAll(), "Sky Elements"
    ) {
        visibleWhen<Setting> { stars.get() }
    }

    @JvmField
    val shootingStars = add(
        SliderSetting(id("shootingStars"), "Shooting Stars", "How often they fall; now and then there is a meteor shower. 0 = never.", 0.0, 1.0, 0.3, 0.05), "Sky Elements"
    )

    @JvmField
    val weather = add(BooleanSetting(id("weather"), "Dim During Rain", "Rain greys and dims the sky; lightning lights it up.", true), "Sky Elements") {
        keywords<Setting>("weather", "react to weather", "lightning", "storm")
    }

    @JvmField
    val overworld = add(BooleanSetting(id("overworld"), "Overworld", "Show it in the Overworld (and other normal worlds).", true), "Where") {
        keywords<Setting>("dimension", "dimensions")
    }

    @JvmField
    val nether = add(BooleanSetting(id("nether"), "Nether", "Show it in the Nether, where there is normally no sky.", false), "Where") {
        keywords<Setting>("dimension", "dimensions")
    }

    @JvmField
    val end = add(BooleanSetting(id("end"), "The End", "Show it in the End instead of its dark sky.", false), "Where") {
        keywords<Setting>("dimension", "dimensions")
    }

    @JvmField
    val blend = add(
        ModeSetting(id("blend"), "Blend", "Replace the normal sky, or lay this one over it.", SkyModule.Blend::class.java, SkyModule.Blend.REPLACE), "Where"
    )

    @JvmField
    val opacity = add(SliderSetting(id("opacity"), "Opacity", "How much of this sky shows over the normal one.", 0.1, 1.0, 0.6, 0.05), "Where") {
        visibleWhen<Setting> { blend.get() == SkyModule.Blend.OVERLAY }
    }

    @JvmField
    val quality = add(
        ModeSetting(id("quality"), "Quality", "Lower is faster: fewer details, and Low and Medium draw at a lower resolution. Soft skies (clouds, plasma, cells) draw at half resolution below Ultra, smoothly scaled.",
            SkyModule.Quality::class.java, SkyModule.Quality.HIGH),
        "Performance"
    )

    @JvmField
    val offWithShaders = add(
        BooleanSetting(id("offWithShaders"), "Off With Shader Packs", "Steps aside while an OptiFine shader pack is on (it draws its own sky). The skies with their own options always do.", true),
        "Performance"
    )

    @JvmField
    val optifineSkies = add(
        ModeSetting(id("optifineSkies"), "OptiFine Skies", "When a resource pack has its own OptiFine sky: draw this one anyway, or show the pack's.",
            SkyModule.OptiFineSkies::class.java, SkyModule.OptiFineSkies.OVERRIDE),
        "Performance"
    )

    private fun id(name: String): String = sky.name.lowercase(Locale.ROOT) + "." + name

    private fun <S : Setting> add(setting: S, section: String, configure: S.() -> Unit = {}): S {
        setting.group<Setting>(section)
        setting.configure()
        setting.ownedBy<Setting>(owner)
        common.add(setting)
        return setting
    }

    fun setOwn(settings: Array<Setting>) {
        own = settings.copyOf()
    }

    fun all(): List<Setting> = ArrayList<Setting>(common.size + own.size).apply {
        addAll(common)
        addAll(own.asList())
    }

    fun recordDefaults() {
        val changed = Runnable { modifiedKnown = false }
        for (setting in all()) {
            defaults[setting] = setting.toJson()
            setting.addListener(changed)
        }
    }

    fun isModified(): Boolean {
        if (!modifiedKnown) {
            modified = all().any { setting ->
                val default = defaults[setting]
                default != null && default != setting.toJson()
            }
            modifiedKnown = true
        }
        return modified
    }

    fun copyFrom(other: SkySettings) {
        for (i in common.indices) {
            common[i].fromJson(other.common[i].toJson())
        }
    }

    fun reset() {
        all().forEach(Setting::reset)
    }

    fun carryOver(json: JsonObject, legacyWhen: String?) {
        for (setting in common) {
            when {
                setting === fadeIn -> {
                    val smooth = json.get("smooth")
                    if (smooth != null && smooth.isJsonPrimitive) fadeIn.set(if (smooth.asBoolean) SMOOTH_SECONDS else 0.0)
                }
                setting !== show && setting !== dayBrightness -> {
                    json.get(sharedId(setting))?.let(setting::fromJson)
                }
            }
        }

        var showValue = SkyModule.Show.ALWAYS
        var day = 1.0
        // Java's split(":") discarded trailing empty fields in the legacy schema.
        val parts = legacyWhen?.split(':')?.dropLastWhile(String::isEmpty)
        if (parts?.size == 2) {
            if (parts[0] == "NIGHT") showValue = SkyModule.Show.NIGHT
            day = try {
                java.lang.Double.parseDouble(parts[1])
            } catch (_: NumberFormatException) {
                1.0
            }
        }
        show.set(showValue)
        dayBrightness.set(day)
    }

    companion object {
        const val SMOOTH_SECONDS = 1.5

        @JvmStatic
        fun sharedId(setting: Setting): String = setting.id.substringAfter('.')

        @JvmStatic
        fun hasSharedSettings(json: JsonObject, first: SkySettings): Boolean {
            if (json.has(first.speed.id)) return false
            return first.common.any { json.has(if (it === first.fadeIn) "smooth" else sharedId(it)) } || json.has("whenPerSky")
        }
    }
}
