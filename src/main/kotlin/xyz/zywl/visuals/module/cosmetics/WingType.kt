/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.cosmetics

import java.util.function.Supplier
import xyz.zywl.visuals.module.cosmetics.wings.AngelWings
import xyz.zywl.visuals.module.cosmetics.wings.BladeWings
import xyz.zywl.visuals.module.cosmetics.wings.BoneWings
import xyz.zywl.visuals.module.cosmetics.wings.ButterflyWings
import xyz.zywl.visuals.module.cosmetics.wings.ClockworkWings
import xyz.zywl.visuals.module.cosmetics.wings.DemonWings
import xyz.zywl.visuals.module.cosmetics.wings.DragonWings
import xyz.zywl.visuals.module.cosmetics.wings.DragonflyWings
import xyz.zywl.visuals.module.cosmetics.wings.FairyWings
import xyz.zywl.visuals.module.cosmetics.wings.FallenWings
import xyz.zywl.visuals.module.cosmetics.wings.FrostWings
import xyz.zywl.visuals.module.cosmetics.wings.GalaxyWings
import xyz.zywl.visuals.module.cosmetics.wings.HologramWings
import xyz.zywl.visuals.module.cosmetics.wings.InkWings
import xyz.zywl.visuals.module.cosmetics.wings.LittleBatWings
import xyz.zywl.visuals.module.cosmetics.wings.LunaMothWings
import xyz.zywl.visuals.module.cosmetics.wings.MacawWings
import xyz.zywl.visuals.module.cosmetics.wings.MechaWings
import xyz.zywl.visuals.module.cosmetics.wings.NeonWings
import xyz.zywl.visuals.module.cosmetics.wings.OrigamiWings
import xyz.zywl.visuals.module.cosmetics.wings.OwlWings
import xyz.zywl.visuals.module.cosmetics.wings.PeacockWings
import xyz.zywl.visuals.module.cosmetics.wings.PhoenixWings
import xyz.zywl.visuals.module.cosmetics.wings.PixelWings
import xyz.zywl.visuals.module.cosmetics.wings.SakuraWings
import xyz.zywl.visuals.module.cosmetics.wings.SeraphWings
import xyz.zywl.visuals.module.cosmetics.wings.SilkWings
import xyz.zywl.visuals.module.cosmetics.wings.StainedGlassWings
import xyz.zywl.visuals.module.cosmetics.wings.ThunderWings

internal enum class WingType(
    private val title: String,
    private val about: String,
    private val maker: Supplier<CosmeticStyle>,
    private vararg val words: String,
) : CosmeticType {
    ANGEL("Angel", "Soft white feathers", Supplier(::AngelWings), "angel", "feathers", "white", "heaven", "holy"),
    SERAPH("Seraph", "Six golden wings", Supplier(::SeraphWings), "seraph", "seraphim", "gold", "six", "holy", "angel"),
    FALLEN("Fallen", "Black feathers, burning tips", Supplier(::FallenWings), "fallen", "black", "dark", "angel", "feathers", "lucifer"),
    OWL("Owl", "Round and barred", Supplier(::OwlWings), "owl", "brown", "bird", "feathers"),
    MACAW("Macaw", "Red, yellow and blue", Supplier(::MacawWings), "macaw", "parrot", "arara", "bird", "colorful", "brazil"),
    PEACOCK("Peacock", "A fan of a hundred eyes", Supplier(::PeacockWings), "peacock", "tail", "fan", "green", "eyes", "bird"),
    PHOENIX("Phoenix", "Feathers of living fire", Supplier(::PhoenixWings), "phoenix", "fire", "flames", "burning", "bird"),
    GALAXY("Galaxy", "Stars drift inside", Supplier(::GalaxyWings), "galaxy", "space", "stars", "nebula", "cosmic"),
    HOLOGRAM("Hologram", "Projected light", Supplier(::HologramWings), "hologram", "digital", "cyber", "blue", "scan lines"),
    INK("Ink", "Brush strokes and smoke", Supplier(::InkWings), "ink", "brush", "smoke", "shadow", "black"),
    DEMON("Demon", "Torn skin, glowing veins", Supplier(::DemonWings), "demon", "devil", "red", "hell", "torn"),
    DRAGON("Dragon", "Scales, horns and skin", Supplier(::DragonWings), "dragon", "scales", "green", "ender", "beast"),
    LITTLE_BAT("Little Bat", "Small, quick and cute", Supplier(::LittleBatWings), "bat", "small", "cute", "purple", "halloween"),
    BONE("Bone", "Bones and ghostly light", Supplier(::BoneWings), "bone", "skeleton", "ghost", "soul", "halloween"),
    MONARCH("Monarch", "The orange butterfly", Supplier { ButterflyWings("monarch", ButterflyWings.Pattern.MONARCH, 0xF58A1C, 0x17110F, 0xFFF4E2) }, "monarch", "butterfly", "orange", "insect"),
    MORPHO("Morpho", "Metallic blue butterfly", Supplier { ButterflyWings("morpho", ButterflyWings.Pattern.MORPHO, 0x1C7DFF, 0x0A0F2B, 0xD6F4FF) }, "morpho", "butterfly", "blue", "shiny", "insect"),
    SWALLOWTAIL("Swallowtail", "Yellow with black stripes", Supplier { ButterflyWings("swallowtail", ButterflyWings.Pattern.SWALLOWTAIL, 0xFFDC4A, 0x14110D, 0x3C7BFF) }, "swallowtail", "butterfly", "yellow", "stripes", "insect"),
    LUNA_MOTH("Luna Moth", "Pale green, long tails", Supplier(::LunaMothWings), "luna", "moth", "green", "pastel", "moon", "insect"),
    FAIRY("Fairy", "Clear as a soap bubble", Supplier(::FairyWings), "fairy", "pixie", "clear", "shimmer", "glitter", "magic"),
    DRAGONFLY("Dragonfly", "Four wings of thin glass", Supplier(::DragonflyWings), "dragonfly", "clear", "thin", "insect"),
    STAINED_GLASS("Stained Glass", "Colored panes in lead", Supplier(::StainedGlassWings), "stained glass", "cathedral", "mosaic", "colorful"),
    FROST("Frost", "Ice crystals and snow", Supplier(::FrostWings), "frost", "ice", "snow", "crystal", "cold", "winter"),
    BLADES("Blades", "Swords with a lit edge", Supplier(::BladeWings), "blades", "swords", "steel", "metal", "knives"),
    MECHA("Mecha", "Armor plates, thrusters", Supplier(::MechaWings), "mecha", "robot", "jet", "thrusters", "sci-fi"),
    CLOCKWORK("Clockwork", "Brass gears that turn", Supplier(::ClockworkWings), "clockwork", "gears", "brass", "steampunk", "mechanical"),
    ORIGAMI("Origami", "Folded paper", Supplier(::OrigamiWings), "origami", "paper", "folded", "crane", "japanese"),
    NEON("Neon", "Glass tubes full of light", Supplier(::NeonWings), "neon", "sign", "light", "cyberpunk", "tubes"),
    THUNDER("Thunder", "Lightning that never stops", Supplier(::ThunderWings), "thunder", "lightning", "electric", "storm", "bolt"),
    PIXEL("Pixel", "Tiny blocks", Supplier(::PixelWings), "pixel", "blocks", "retro", "8-bit", "voxel", "cute"),
    SAKURA("Sakura", "Branches in bloom", Supplier(::SakuraWings), "sakura", "cherry blossom", "flowers", "pink", "petals", "tree"),
    SILK("Silk", "Long ribbons that float", Supplier(::SilkWings), "silk", "ribbons", "cloth", "scarf", "pink", "soft");

    override fun create(): CosmeticStyle = maker.get()

    override fun displayName(): String = title

    override fun description(): String = about

    override fun keywords(): Array<String> = arrayOf(*words)
}
