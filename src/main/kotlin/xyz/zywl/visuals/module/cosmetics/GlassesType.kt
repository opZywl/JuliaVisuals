/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.cosmetics

import java.util.function.Supplier
import xyz.zywl.visuals.module.cosmetics.glasses.AviatorGlasses
import xyz.zywl.visuals.module.cosmetics.glasses.CapybaraGlasses
import xyz.zywl.visuals.module.cosmetics.glasses.CatEyeGlasses
import xyz.zywl.visuals.module.cosmetics.glasses.CinemaGlasses
import xyz.zywl.visuals.module.cosmetics.glasses.ClassicGlasses
import xyz.zywl.visuals.module.cosmetics.glasses.LedGlasses
import xyz.zywl.visuals.module.cosmetics.glasses.Monocle
import xyz.zywl.visuals.module.cosmetics.glasses.RoundGlasses
import xyz.zywl.visuals.module.cosmetics.glasses.ShapedGlasses
import xyz.zywl.visuals.module.cosmetics.glasses.ShutterGlasses
import xyz.zywl.visuals.module.cosmetics.glasses.SkiGoggles
import xyz.zywl.visuals.module.cosmetics.glasses.SteampunkGoggles
import xyz.zywl.visuals.module.cosmetics.glasses.SwirlGlasses
import xyz.zywl.visuals.module.cosmetics.glasses.VisorGlasses

internal enum class GlassesType(
    private val title: String,
    private val about: String,
    private val maker: Supplier<CosmeticStyle>,
    private vararg val words: String,
) : CosmeticType {
    CAPYBARA("Capybara", "The capybara's own shades", Supplier(::CapybaraGlasses), "capybara", "capivara", "pixel", "deal with it", "sunglasses", "shades"),
    AVIATOR("Aviator", "Thin gold frame", Supplier(::AviatorGlasses), "aviator", "pilot", "gold", "sunglasses"),
    CLASSIC("Classic", "Thick black frame", Supplier(::ClassicGlasses), "classic", "black", "square", "sunglasses"),
    ROUND("Round", "Small round lenses", Supplier(::RoundGlasses), "round", "retro", "hippie", "small", "circle"),
    CAT_EYE("Cat Eye", "Pointed, with small gems", Supplier(::CatEyeGlasses), "cat eye", "retro", "pointed", "diva"),
    HEARTS("Hearts", "Two big hearts", Supplier { ShapedGlasses("hearts", ShapedGlasses.heart(), 0.0, 0.112, 0xFF3F86, 0xFFA3C6, 0xFF2F76) }, "hearts", "love", "pink", "cute"),
    STARS("Stars", "Two big stars", Supplier { ShapedGlasses("stars", ShapedGlasses.star(), 0.0, 0.124, 0xFFC22E, 0xFFF0A0, 0xFF8A2A) }, "stars", "party", "gold", "rock star"),
    SHUTTER("Shutter", "Party slats", Supplier(::ShutterGlasses), "shutter", "shades", "party", "slats", "2000s"),
    CINEMA("3D Cinema", "Paper, red and blue", Supplier(::CinemaGlasses), "3d", "cinema", "movie", "red blue", "paper"),
    SWIRLS("Swirls", "Spirals that keep turning", Supplier(::SwirlGlasses), "swirls", "spiral", "dizzy", "nerd", "anime"),
    MONOCLE("Monocle", "One lens on a chain", Supplier(::Monocle), "monocle", "gentleman", "rich", "fancy", "chain"),
    SKI("Ski Goggles", "One big mirror lens", Supplier(::SkiGoggles), "ski", "snowboard", "goggles", "mirror", "winter"),
    STEAMPUNK("Steampunk", "Brass goggles, one gear", Supplier(::SteampunkGoggles), "steampunk", "goggles", "brass", "gear", "inventor"),
    VISOR("Visor", "A moving line of light", Supplier(::VisorGlasses), "visor", "cyber", "cyclops", "robot", "equalizer", "heartbeat"),
    LED("LED", "A small screen with moods", Supplier(::LedGlasses), "led", "screen", "emoji", "eyes", "robot", "moods", "digital");

    override fun create(): CosmeticStyle = maker.get()

    override fun displayName(): String = title

    override fun description(): String = about

    override fun keywords(): Array<String> = arrayOf(*words)
}
