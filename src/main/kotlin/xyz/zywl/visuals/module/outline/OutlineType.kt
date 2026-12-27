/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.outline

import java.util.function.Supplier
import xyz.zywl.visuals.module.outline.styles.AuroraOutline
import xyz.zywl.visuals.module.outline.styles.BeadsOutline
import xyz.zywl.visuals.module.outline.styles.BlossomOutline
import xyz.zywl.visuals.module.outline.styles.BlueprintOutline
import xyz.zywl.visuals.module.outline.styles.BubbleOutline
import xyz.zywl.visuals.module.outline.styles.CometOutline
import xyz.zywl.visuals.module.outline.styles.ConstellationOutline
import xyz.zywl.visuals.module.outline.styles.CornersOutline
import xyz.zywl.visuals.module.outline.styles.DashesOutline
import xyz.zywl.visuals.module.outline.styles.ElectricOutline
import xyz.zywl.visuals.module.outline.styles.FlameOutline
import xyz.zywl.visuals.module.outline.styles.FlowOutline
import xyz.zywl.visuals.module.outline.styles.FrostOutline
import xyz.zywl.visuals.module.outline.styles.GlassOutline
import xyz.zywl.visuals.module.outline.styles.GlowOutline
import xyz.zywl.visuals.module.outline.styles.HologramOutline
import xyz.zywl.visuals.module.outline.styles.HoneyOutline
import xyz.zywl.visuals.module.outline.styles.LineOutline
import xyz.zywl.visuals.module.outline.styles.NeonOutline
import xyz.zywl.visuals.module.outline.styles.PixelOutline
import xyz.zywl.visuals.module.outline.styles.RevealOutline
import xyz.zywl.visuals.module.outline.styles.RippleOutline
import xyz.zywl.visuals.module.outline.styles.SilkOutline
import xyz.zywl.visuals.module.outline.styles.StardustOutline
import xyz.zywl.visuals.setting.Displayable

internal enum class OutlineType(
    private val title: String,
    private val about: String,
    private val maker: Supplier<OutlineStyle>,
    private vararg val words: String,
) : Displayable {
    NEON("Neon", "Glowing tubes of light", Supplier(::NeonOutline), "neon", "tube", "sign", "light", "pink"),
    GLOW("Soft Glow", "Light that breathes", Supplier(::GlowOutline), "glow", "soft", "light", "aura", "breathing"),
    FLOW("Flow", "A gradient on the move", Supplier(::FlowOutline), "flow", "gradient", "rainbow", "rgb", "colors"),
    LINE("Clean Line", "Just one sharp line", Supplier(::LineOutline), "line", "clean", "simple", "white", "vanilla", "minimal"),
    CORNERS("Corners", "Only the corners", Supplier(::CornersOutline), "corners", "brackets", "focus", "camera"),
    DASHES("Dashes", "Dashes walking around", Supplier(::DashesOutline), "dashes", "dotted", "marching", "selection"),
    COMET("Comet", "Comets chase the edges", Supplier(::CometOutline), "comet", "snake", "trail", "chase", "running"),
    SPOTLIGHT("Spotlight", "Lights up where you look", Supplier(::RevealOutline), "spotlight", "reveal", "fluent", "crosshair", "flashlight"),
    RIPPLE("Ripple", "Waves from your crosshair", Supplier(::RippleOutline), "ripple", "water", "waves", "rings", "sonar"),
    SILK("Silk", "Braided threads of light", Supplier(::SilkOutline), "silk", "threads", "braid", "ribbon", "elegant"),
    BEADS("Beads", "Hearts, stars or paws", Supplier(::BeadsOutline), "beads", "hearts", "stars", "paws", "flowers", "pearls", "cute"),
    STARDUST("Stardust", "Twinkling little stars", Supplier(::StardustOutline), "stardust", "stars", "sparkle", "glitter", "magic"),
    CONSTELLATION("Constellation", "Stars joined by lines", Supplier(::ConstellationOutline), "constellation", "stars", "night", "space", "zodiac"),
    BLOSSOM("Blossom", "A vine with flowers", Supplier(::BlossomOutline), "blossom", "flowers", "vine", "cherry", "spring", "petals"),
    AURORA("Aurora", "Northern lights on top", Supplier(::AuroraOutline), "aurora", "northern lights", "curtain", "sky"),
    FROST("Frost", "Ice crystals creep in", Supplier(::FrostOutline), "frost", "ice", "snow", "crystals", "winter", "cold"),
    FLAME("Flame", "The block is on fire", Supplier(::FlameOutline), "flame", "fire", "burning", "hot", "embers"),
    ELECTRIC("Electric", "Lightning on the edges", Supplier(::ElectricOutline), "electric", "lightning", "bolt", "energy", "storm"),
    GLASS("Glass", "A pane of clear glass", Supplier(::GlassOutline), "glass", "pane", "crystal", "reflection", "clear"),
    BUBBLE("Bubble", "A film of soap", Supplier(::BubbleOutline), "bubble", "soap", "iridescent", "rainbow", "round"),
    HONEY("Honey", "Honey runs down the sides", Supplier(::HoneyOutline), "honey", "drip", "slime", "melting", "sweet"),
    HOLOGRAM("Hologram", "A projection with glitches", Supplier(::HologramOutline), "hologram", "scan", "glitch", "sci-fi", "future"),
    BLUEPRINT("Blueprint", "A technical drawing", Supplier(::BlueprintOutline), "blueprint", "drawing", "architect", "plan", "grid"),
    PIXEL("Pixel", "Blocky pixels that blink", Supplier(::PixelOutline), "pixel", "retro", "8-bit", "arcade", "blocky");

    fun create(): OutlineStyle = maker.get()

    override fun displayName(): String = title

    override fun description(): String = about

    override fun keywords(): Array<String> = arrayOf(*words)
}
