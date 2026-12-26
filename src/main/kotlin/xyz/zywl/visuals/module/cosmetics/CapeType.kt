/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.cosmetics

import java.util.function.Supplier
import xyz.zywl.visuals.module.cosmetics.capes.AuroraCape
import xyz.zywl.visuals.module.cosmetics.capes.CapybaraCape
import xyz.zywl.visuals.module.cosmetics.capes.CheckerCape
import xyz.zywl.visuals.module.cosmetics.capes.CircuitCape
import xyz.zywl.visuals.module.cosmetics.capes.FlameCape
import xyz.zywl.visuals.module.cosmetics.capes.GalaxyCape
import xyz.zywl.visuals.module.cosmetics.capes.JuliaCape
import xyz.zywl.visuals.module.cosmetics.capes.RoyalCape
import xyz.zywl.visuals.module.cosmetics.capes.SakuraCape
import xyz.zywl.visuals.module.cosmetics.capes.StarMapCape
import xyz.zywl.visuals.module.cosmetics.capes.SynthwaveCape
import xyz.zywl.visuals.module.cosmetics.capes.TornCape
import xyz.zywl.visuals.module.cosmetics.capes.WavesCape

internal enum class CapeType(
    private val title: String,
    private val about: String,
    private val maker: Supplier<CosmeticStyle>,
    private vararg val words: String,
) : CosmeticType {
    JULIA("Julia", "The mod's own J", Supplier(::JuliaCape), "julia", "logo", "pink", "purple", "letter"),
    CAPYBARA("Capybara", "The capybara in shades", Supplier(::CapybaraCape), "capybara", "capivara", "sunglasses", "orange", "pixel"),
    ROYAL("Royal", "Red velvet and ermine", Supplier(::RoyalCape), "royal", "king", "queen", "red", "velvet", "crown"),
    GALAXY("Galaxy", "A window into space", Supplier(::GalaxyCape), "galaxy", "space", "stars", "nebula", "purple"),
    SAKURA("Sakura", "A branch in bloom", Supplier(::SakuraCape), "sakura", "cherry blossom", "flowers", "pink", "japanese"),
    WAVES("Waves", "Red sun over the sea", Supplier(::WavesCape), "waves", "sea", "sun", "japanese", "ocean", "seigaiha"),
    CHECKER("Checker", "The finish line", Supplier(::CheckerCape), "checker", "racing", "race", "black white", "finish"),
    FLAMES("Flames", "Fire climbs the cloth", Supplier(::FlameCape), "flames", "fire", "burning", "hot"),
    TORN("Torn", "Ragged, dark and smoking", Supplier(::TornCape), "torn", "ragged", "dark", "black", "assassin", "smoke"),
    CIRCUIT("Circuit", "Light runs on the wires", Supplier(::CircuitCape), "circuit", "tech", "hacker", "green", "cyber", "chip"),
    STAR_MAP("Star Map", "Constellations at night", Supplier(::StarMapCape), "star map", "constellations", "night", "astronomy", "zodiac"),
    AURORA("Aurora", "Northern lights", Supplier(::AuroraCape), "aurora", "northern lights", "green", "sky", "mountains"),
    SYNTHWAVE("Synthwave", "Neon sun and grid", Supplier(::SynthwaveCape), "synthwave", "retrowave", "80s", "sun", "grid", "neon");

    override fun create(): CosmeticStyle = maker.get()

    override fun displayName(): String = title

    override fun description(): String = about

    override fun keywords(): Array<String> = arrayOf(*words)
}
