/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.weapons

import java.util.Locale
import xyz.zywl.visuals.setting.Displayable

class WeaponOptions private constructor() {
    enum class Finish(
        @JvmField val displayName: String,
        @JvmField val description: String,
        @JvmField val code: Int,
        @JvmField val swatch: Int,
    ) : Displayable {
        STEEL_POLISHED("Polished Steel", "Mirror-bright steel", 1, -3551789),
        STEEL_BRUSHED("Brushed Steel", "Satin steel with fine lines along the blade", 2, -6380630),
        DAMASCUS("Damascus", "Wavy layers of light and dark folded steel", 3, -9539467),
        BLACKENED("Blackened", "Matte black, with steel showing on the worn edges", 4, -14934752),
        GOLD("Gold", "Polished gold", 5, -1525682),
        NEBULA("Nebula", "Indigo to violet to magenta, with nebula clouds and a shifting sheen", 6, -6605600),
        PRISM("Prism", "A holographic rainbow that moves as it turns", 7, -10299672),
        OBSIDIAN("Obsidian", "Glossy black glass with a purple sheen", 8, -14018752),
        PAINTED("Painted", "Your color, under a satin coat", 9, -45096),
        VOID("Void", "Dark energy with a glowing edge and drifting motes", 10, -12971936),
        HARD_LIGHT("Hard Light", "A blade of light: a white-hot core in its energy color", 11, -1),
        ICE("Ice", "Translucent ice with inner cracks and facets", 12, -4200705),
        YEW("Yew", "Honey-brown wood with a fine grain, waxed (bows)", 13, -4158902),
        INFERNAL("Infernal", "Molten red-orange under a cracked crust, with slowly flowing heat lines", 14, -42470),
        BONE("Bone", "Ivory with fine cracks and darker grooves, a soft waxy sheen", 15, -1647420),
        CRIMSON("Crimson", "Deep red lacquered steel, darker toward the spine, bright red at the edges", 16, -5236702),
        SAPPHIRE("Sapphire", "Deep blue steel with a frosty pale-blue edge", 17, -14399320),
        DRAGONSCALE("Dragonscale", "Overlapping deep red scales with gold trim", 18, -6677988),
        MOONSILVER("Moonsilver", "Pale silver with fine star engravings and a soft glow in the accent color", 19, -3615514),
        LIVING_WOOD("Living Wood", "Dark bark with moss and small leaves, a faint glow of the accent in its cracks", 26, -11912670),
        CUSTOM("Custom", "Your own blade material, handle and colors", 0, -8355712);

        override fun displayName(): String = displayName

        override fun description(): String = description

        companion object {
            @JvmStatic
            @JvmName("of")
            internal fun of(s: String?): Finish? {
                if (s == null) return null
                return entries.firstOrNull { it.name.equals(s, ignoreCase = true) }
            }
        }
    }

    enum class WeaponStyle(
        @JvmField val displayName: String,
        @JvmField val description: String,
    ) : Displayable {
        HD("HD", "Smooth, detailed models"),
        PIXELATED("Pixelated", "3D pixel art that fits Minecraft");

        override fun displayName(): String = displayName

        override fun description(): String = description
    }

    enum class StyleChoice(
        @JvmField val displayName: String,
        @JvmField val description: String,
    ) : Displayable {
        SECTION("Section Style", "Follows Weapon Style at the top of the section"),
        HD("HD", "Always its smooth, detailed model"),
        PIXELATED("Pixelated", "Always its 3D pixel art");

        override fun displayName(): String = displayName

        override fun description(): String = description

        @JvmName("json")
        internal fun json(): String? = if (this == SECTION) null else name.lowercase(Locale.ROOT)

        companion object {
            @JvmStatic
            @JvmName("of")
            internal fun of(s: String?): StyleChoice = when {
                "hd".equals(s, ignoreCase = true) -> HD
                "pixelated".equals(s, ignoreCase = true) -> PIXELATED
                else -> SECTION
            }
        }
    }

    enum class GlowStyle(
        @JvmField val displayName: String,
        @JvmField val description: String,
    ) : Displayable {
        PIXEL_HALO("Pixel Halo", "A blocky halo one pixel wide round glowing pixels, at half strength"),
        SOFT("Soft", "The HD weapons' soft glow"),
        OFF("Off", "No glow round them");

        override fun displayName(): String = displayName

        override fun description(): String = description
    }

    enum class PixelShading(
        @JvmField val displayName: String,
        @JvmField val description: String,
    ) : Displayable {
        VANILLA("Vanilla Item Lighting", "Lit like vanilla's held items: two fixed lights, so the faces turned away are darker"),
        FLAT("Flat", "Every face as bright as the light where you are: only the pixels' own shading");

        override fun displayName(): String = displayName

        override fun description(): String = description
    }

    enum class BladeMaterial(
        @JvmField internal val finish: Finish,
    ) : Displayable {
        STEEL_POLISHED(Finish.STEEL_POLISHED),
        STEEL_BRUSHED(Finish.STEEL_BRUSHED),
        DAMASCUS(Finish.DAMASCUS),
        BLACKENED(Finish.BLACKENED),
        GOLD(Finish.GOLD),
        NEBULA(Finish.NEBULA),
        PRISM(Finish.PRISM),
        OBSIDIAN(Finish.OBSIDIAN),
        PAINTED(Finish.PAINTED),
        BONE(Finish.BONE),
        CRIMSON(Finish.CRIMSON),
        SAPPHIRE(Finish.SAPPHIRE);

        override fun displayName(): String = finish.displayName

        override fun description(): String = finish.description
    }

    enum class HandleMaterial(
        @JvmField val displayName: String,
        @JvmField val description: String,
        @JvmField val code: Int,
    ) : Displayable {
        LEATHER("Leather Wrap", "Overlapping leather bands", 1),
        WOOD("Wood", "Oiled wood with a fine grain", 2),
        RUBBER("Rubber Grip", "Grippy textured rubber", 3),
        CORD("Cord Wrap", "Two crossing cords", 4),
        METAL("Metal", "Knurled metal", 5);

        override fun displayName(): String = displayName

        override fun description(): String = description

        companion object {
            @JvmStatic
            @JvmName("of")
            internal fun of(s: String?): HandleMaterial {
                val key = s?.lowercase(Locale.ROOT) ?: return RUBBER
                return when {
                    key.startsWith("leather") -> LEATHER
                    key.startsWith("wood") -> WOOD
                    key.startsWith("cord") -> CORD
                    key.startsWith("metal") -> METAL
                    else -> RUBBER
                }
            }
        }
    }

    enum class SwingPattern(
        private val label: String,
        private val description: String,
    ) : Displayable {
        ALTERNATE("Alternate", "Takes turns through the weapon's swings"),
        RANDOM("Random", "Any of the weapon's swings"),
        DIRECTIONAL("Directional", "Swings the way your mouse moves (like Hit Effect's slash)");

        override fun displayName(): String = label

        override fun description(): String = description
    }

    enum class Trail(
        private val label: String,
        private val description: String,
    ) : Displayable {
        DEFAULT("Weapon Default", "Energy and magic weapons leave a trail, the others don't"),
        OFF("Off", "No trail"),
        SUBTLE("Subtle", "A faint ribbon from the tip"),
        STRONG("Strong", "A bright ribbon from the tip");

        override fun displayName(): String = label

        override fun description(): String = description
    }

    enum class InspectOrder(
        private val label: String,
        private val description: String,
    ) : Displayable {
        RANDOM("Random", "Any, never the same twice in a row"),
        IN_ORDER("In Order", "One after the other"),
        ALWAYS_SAME("Always the Same", "Always the first one checked");

        override fun displayName(): String = label

        override fun description(): String = description
    }

    enum class Placement(
        private val label: String,
        private val description: String,
    ) : Displayable {
        DEFAULT("Default", "Hand-tuned for each weapon"),
        MINIMAL("Minimal", "Smaller and lower"),
        CENTERED("Centered", "Closer to the middle of the screen"),
        CUSTOM("Custom", "Your own position, turn and size");

        override fun displayName(): String = label

        override fun description(): String = description
    }

    enum class AutoInspect(
        private val label: String,
        private val description: String,
    ) : Displayable {
        OFF("Off", "Only with the key"),
        EVERY("Every", "At a fixed interval"),
        RANDOM("Random", "At random times between a minimum and a maximum");

        override fun displayName(): String = label

        override fun description(): String = description
    }

    enum class KeyAgain(
        private val label: String,
        private val description: String,
    ) : Displayable {
        RESTART("Restart", "Starts it again"),
        NEXT("Next Inspect", "Goes on to another one"),
        CANCEL("Cancel", "Stops it");

        override fun displayName(): String = label

        override fun description(): String = description
    }

    enum class DualSwings(
        private val label: String,
        private val description: String,
    ) : Displayable {
        ALTERNATE("Alternate Hands", "Right, left, right\u2026"),
        RIGHT_ONLY("Right Only", "Only the right hand swings"),
        BOTH("Both", "Both hands at once");

        override fun displayName(): String = label

        override fun description(): String = description
    }

    enum class Draw(
        private val label: String,
        private val description: String,
    ) : Displayable {
        FULL("Full", "Each weapon's own draw"),
        QUICK("Quick", "Twice as fast"),
        OFF("Off", "Straight into the hand");

        override fun displayName(): String = label

        override fun description(): String = description
    }

    enum class EmptyHand(
        private val label: String,
        private val description: String,
    ) : Displayable {
        OFF("Off", "Never shown"),
        SPRINT_INSPECT("Sprinting & Inspecting", "Shows while you sprint and during inspects"),
        ALWAYS("Always", "Always in the lower-left corner");

        override fun displayName(): String = label

        override fun description(): String = description
    }

    enum class AntiAliasing(
        private val label: String,
        private val description: String,
    ) : Displayable {
        OFF("Off", "Drawn straight onto the screen"),
        X2("2x", "Drawn at twice the resolution, then smoothed down"),
        X4("4x", "Four times the resolution: the smoothest, the most work");

        override fun displayName(): String = label

        override fun description(): String = description

        @JvmName("factor")
        internal fun factor(): Int = when (this) {
            OFF -> 1
            X2 -> 2
            X4 -> 4
        }
    }

    enum class TextureSize(
        private val label: String,
        private val description: String,
    ) : Displayable {
        K1("1K", "1024 pixels: sharp, light on memory"),
        K2("2K", "2048 pixels: sharpest up close, four times the memory");

        override fun displayName(): String = label

        override fun description(): String = description

        @JvmName("pixels")
        internal fun pixels(): Int = if (this == K1) 1024 else 2048
    }

    enum class WheelMode(
        private val label: String,
        private val description: String,
    ) : Displayable {
        HOLD("Hold", "Hold the key to open it; let go to pick the weapon lit up"),
        TOGGLE("Toggle", "Press to open it; click (or press again) to pick");

        override fun displayName(): String = label

        override fun description(): String = description
    }

    enum class WheelTheme(
        private val label: String,
        private val description: String,
    ) : Displayable {
        MATCH("Match Mod Theme", "The menu's and the island's look: background, border, accent, glass and the glint"),
        CUSTOM("Custom", "Your own background, slot and highlight colors, border and glass"),
        MINIMAL("Minimal", "Thin rings and dividers, no fill");

        override fun displayName(): String = label

        override fun description(): String = description
    }

    enum class WheelIcons(
        private val label: String,
        private val description: String,
    ) : Displayable {
        LIVE("Live 3D Models", "Each weapon turns slowly in its finish; the one lit up turns faster and grows"),
        STATIC("Static Icons", "Drawn once, so they cost less");

        override fun displayName(): String = label

        override fun description(): String = description
    }

    enum class WheelLabels(
        private val label: String,
        private val description: String,
    ) : Displayable {
        CENTER("Center", "The lit weapon's name, kind and finish in the middle, with a bigger live picture of it"),
        UNDER("Under Every Slot", "Each weapon's name under its picture"),
        NONE("None", "Only the pictures");

        override fun displayName(): String = label

        override fun description(): String = description
    }

    enum class Enchant(
        private val label: String,
        private val description: String,
    ) : Displayable {
        SHEEN("Sheen", "A smooth animated sheen sweeping over the model"),
        VANILLA("Vanilla-Style", "Minecraft's glint stripes, on the model"),
        OFF("Off", "No glint");

        override fun displayName(): String = label

        override fun description(): String = description
    }
}
