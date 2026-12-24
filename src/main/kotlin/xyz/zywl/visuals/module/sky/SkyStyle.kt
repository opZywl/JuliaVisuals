/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.sky

import xyz.zywl.visuals.gui.MenuMemory
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.setting.Displayable
import java.util.Locale

enum class SkyStyle(
    private val displayName: String,
    private val description: String,
    @JvmField val colorA: Int,
    @JvmField val colorB: Int,
    @JvmField val kind: Kind = Kind.CLASSIC,
    @JvmField val previewYaw: Float = 0.0f,
    @JvmField val previewPitch: Float = 20.0f
) : Displayable {
    CIRCUIT_MAZE("Circuit Maze", "A maze of tiny glowing circuits", -54314, -14293, Kind.CRISP, 0.0f, 30.0f),
    KALEIDOSCOPE("Kaleidoscope", "Neon stars blooming out of the sky", -4174849, -42279, Kind.CRISP, 0.0f, 62.0f),
    THE_WATCHER("The Watcher", "A giant halftone eye that watches you", -15461356, -856348, Kind.CRISP, 0.0f, 26.0f),
    MEGASTRUCTURE("Megastructure", "Drifting through a vast lit structure", -49736, -1, Kind.CRISP, 90.0f, 25.0f),
    CODE_RAIN("Code Rain", "Glowing glyphs raining down", -12714130, -3604520, Kind.CRISP, 0.0f, 22.0f),
    PLASMA_VEINS("Plasma Veins", "A living web of plasma", -13703425, -8758017, Kind.SOFT, 0.0f, 35.0f),
    NEON_FRACTURE("Neon Fracture", "Lightning cracks webbing the sky", -45128, -1, Kind.CRISP, 0.0f, 16.0f),
    VIOLET_STORM("Violet Storm", "Bright clouds churning like liquid", -2867969, -1, Kind.SOFT, 90.0f, 22.0f),
    SKY_BEAMS("Sky Beams", "Searchlights sweeping up from the horizon", -5878273, -38187, Kind.SOFT, 0.0f, 20.0f),
    AMETHYST_CELLS("Amethyst Cells", "Glowing cell walls, slowly shifting", -6464257, -2047233, Kind.SOFT, 0.0f, 35.0f),
    VOID_RIFT("Void Rift", "A black rift in boiling violet energy", -10805295, -2080517, Kind.CRISP, 0.0f, 40.0f),
    FROZEN_TIDE("Frozen Tide", "A wave of frost frozen mid-crash", -8402689, -853249, Kind.CRISP, 0.0f, 32.0f),
    FIREFALL("Firefall", "Fire raining from a smoldering sky", -5038066, -34278, Kind.CRISP, 0.0f, 18.0f),
    GILDED_STORM("Gilded Storm", "Golden light breaking through a storm", -3566037, -3656, Kind.CRISP, 0.0f, 16.0f),
    MOLTEN_MARBLE("Molten Marble", "Red liquid marble flowing in waves", -60396, -7733248),
    CHROME_INK("Chrome Ink", "Silver liquid curling through black", -854276, -10720382),
    CRIMSON_VEINS("Crimson Veins", "Glowing threads of red liquid", -56284, -10747896),
    NEON_LOTUS("Neon Lotus", "A bloom of neon light on the horizon", -4043777, -12755969),
    SILK("Silk", "Glossy silk folding into the horizon", -6140427, -8787894),
    ACRYLIC_POUR("Acrylic Pour", "Pearl cells and pink lace on black", -2079362, -792084),
    LIQUID_VORTEX("Liquid Vortex", "Glossy bands twisting overhead", -44316, -9148673),
    AURORA_NIGHT("Aurora Night", "Northern lights over a starry night", -13041764, -5222913),
    NEBULA("Nebula", "Glowing gas clouds of deep space", -2999156, -13987888),
    BLACK_HOLE("Black Hole", "A black hole bending the light", -26052, -5699),
    SYNTHWAVE("Synthwave", "A neon sunset over a racing grid", -50004, -14494721),
    GOLDEN_HOUR("Golden Hour", "A sunset that never ends", -30147, -2072433),
    ANIME_SKY("Anime Sky", "Vivid blue with cel-shaded clouds", -12743681, -5916438),
    STORM_FRONT("Storm Front", "Churning clouds and lightning", -12298118, -3483393),
    BLOOD_MOON("Blood Moon", "A giant red moon in crimson haze", -5238758, -46546),
    ECLIPSE("Eclipse", "A black sun with a blazing corona", -6472, -14998718),
    SEA_OF_CLOUDS("Sea of Clouds", "High above an ocean of clouds", -11563521, -11352),
    CHERRY_BLOSSOM("Cherry Blossom", "Pink sky with drifting petals", -19503, -3950849),
    SWIRLING_NIGHT("Swirling Night", "A painted night of swirling strokes", -14729319, -864434),
    CHROMA_SKY("Chroma Sky", "Colors flowing through the rainbow", -42406, -10813480),
    VOID("Void", "Almost black, nothing to distract", -7562300, -13752768),
    CUSTOM_IMAGE("Custom Image", "Your own panorama: .zywl/visuals/sky.png", -1, -3616026);

    override fun displayName(): String = displayName

    override fun description(): String = description

    override fun tag(): String? = if (isDynamic() && !MenuMemory.seen(seenKey())) "NEW" else null

    fun seenKey(): String = "sky." + shaderName()

    override fun keywords(): Array<String>? = when (this) {
        VOID_RIFT -> arrayOf("void", "rift", "purple", "violet", "magenta", "portal", "energy", "black", "space")
        FROZEN_TIDE -> arrayOf("frost", "ice", "frozen", "wave", "tide", "winter", "cold", "snow", "spires", "blue")
        FIREFALL -> arrayOf("fire", "swords", "blades", "embers", "flames", "burning", "red", "smoke")
        GILDED_STORM -> arrayOf("gold", "golden", "holy", "rays", "light", "sunbeams", "sigil", "star", "divine", "clouds")
        else -> null
    }

    fun isDynamic(): Boolean = kind != Kind.CLASSIC

    fun shaderName(): String = name.lowercase(Locale.ROOT)

    fun horizonColor(a: Int, b: Int, custom: Boolean): Int = when (this) {
        MOLTEN_MARBLE -> ColorUtil.lerp(-16777216, a, 0.3f)
        CHROME_INK -> ColorUtil.lerp(-16777216, b, 0.15f)
        CRIMSON_VEINS -> ColorUtil.lerp(-16252928, a, 0.12f)
        NEON_LOTUS -> ColorUtil.lerp(-16448756, ColorUtil.lerp(a, b, 0.5f), 0.12f)
        SILK -> ColorUtil.lerp(-16443105, ColorUtil.lerp(a, b, 0.5f), 0.35f)
        ACRYLIC_POUR -> ColorUtil.lerp(-16580350, a, 0.08f)
        LIQUID_VORTEX -> ColorUtil.lerp(-16580348, ColorUtil.lerp(a, b, 0.5f), 0.15f)
        AURORA_NIGHT -> ColorUtil.lerp(-16445412, a, 0.06f)
        NEBULA -> ColorUtil.lerp(-16645627, ColorUtil.lerp(a, b, 0.5f), 0.12f)
        BLACK_HOLE -> -16580092
        SYNTHWAVE -> ColorUtil.shade(ColorUtil.lerp(-32688, a, 0.5f), 0.7f)
        GOLDEN_HOUR -> ColorUtil.lerp(-24999, a, 0.4f)
        ANIME_SKY -> -6236929
        STORM_FRONT -> ColorUtil.lerp(-16447734, a, 0.45f)
        BLOOD_MOON -> ColorUtil.lerp(-16777216, a, 0.5f)
        ECLIPSE -> -11717825
        SEA_OF_CLOUDS -> -4006923
        CHERRY_BLOSSOM -> -10552
        SWIRLING_NIGHT -> ColorUtil.lerp(-14596801, a, 0.4f)
        CHROMA_SKY -> if (custom) ColorUtil.shade(ColorUtil.lerp(a, b, 0.5f), 0.7f) else -7701878
        VOID -> -16250868
        CIRCUIT_MAZE -> ColorUtil.lerp(-16514554, a, 0.1f)
        KALEIDOSCOPE -> ColorUtil.lerp(-16383216, ColorUtil.lerp(a, b, 0.5f), 0.16f)
        THE_WATCHER -> ColorUtil.shade(b or 0xFF000000.toInt(), 0.86f)
        MEGASTRUCTURE -> ColorUtil.lerp(-16317172, a, 0.14f)
        CODE_RAIN -> ColorUtil.lerp(-16710654, a, 0.1f)
        PLASMA_VEINS -> ColorUtil.lerp(-16710648, a, 0.1f)
        NEON_FRACTURE -> ColorUtil.lerp(-16252144, a, 0.22f)
        VIOLET_STORM -> ColorUtil.lerp(-15071706, a, 0.45f)
        SKY_BEAMS -> ColorUtil.lerp(-16055018, a, 0.3f)
        AMETHYST_CELLS -> ColorUtil.lerp(-15923431, a, 0.25f)
        VOID_RIFT -> ColorUtil.lerp(-16252145, a, 0.2f)
        FROZEN_TIDE -> ColorUtil.lerp(-15064791, a, 0.3f)
        FIREFALL -> ColorUtil.lerp(-15727870, a, 0.25f)
        GILDED_STORM -> ColorUtil.lerp(-15068407, a, 0.35f)
        CUSTOM_IMAGE -> -13420476
    }

    enum class Kind {
        CLASSIC,
        CRISP,
        SOFT
    }
}
