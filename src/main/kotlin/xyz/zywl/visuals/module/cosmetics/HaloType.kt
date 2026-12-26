/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.cosmetics

import java.util.function.Supplier
import xyz.zywl.visuals.module.cosmetics.halos.AngelHalo
import xyz.zywl.visuals.module.cosmetics.halos.BrokenHalo
import xyz.zywl.visuals.module.cosmetics.halos.CatEars
import xyz.zywl.visuals.module.cosmetics.halos.CloudHalo
import xyz.zywl.visuals.module.cosmetics.halos.CrownHalo
import xyz.zywl.visuals.module.cosmetics.halos.FlameHalo
import xyz.zywl.visuals.module.cosmetics.halos.FlowersHalo
import xyz.zywl.visuals.module.cosmetics.halos.HornsHalo
import xyz.zywl.visuals.module.cosmetics.halos.NeonHalo
import xyz.zywl.visuals.module.cosmetics.halos.OrbitHalo
import xyz.zywl.visuals.module.cosmetics.halos.PixelHalo
import xyz.zywl.visuals.module.cosmetics.halos.PlanetsHalo
import xyz.zywl.visuals.module.cosmetics.halos.SeraphicHalo

internal enum class HaloType(
    private val title: String,
    private val about: String,
    private val maker: Supplier<CosmeticStyle>,
    private vararg val words: String,
) : CosmeticType {
    ANGEL("Angel Ring", "A ring of golden light", Supplier(::AngelHalo), "angel", "ring", "halo", "gold", "holy"),
    SUNBURST("Sunburst", "Golden rays behind you", Supplier(::SeraphicHalo), "sunburst", "rays", "sun", "gold", "saint", "holy"),
    BROKEN("Broken", "Floating purple shards", Supplier(::BrokenHalo), "broken", "shards", "purple", "fallen", "dark"),
    NEON("Neon Sign", "Ring, heart or star", Supplier(::NeonHalo), "neon", "sign", "heart", "star", "light"),
    BLOCKS("Blocks", "Small spinning blocks", Supplier(::PixelHalo), "blocks", "pixel", "retro", "voxel", "gold"),
    HEARTS("Hearts", "Hearts going round", Supplier { OrbitHalo("heartRing", true, 0xFF4F8E, 0xFFB3CF, 8) }, "hearts", "love", "pink", "cute", "orbit"),
    STARS("Stars", "Stars going round", Supplier { OrbitHalo("starRing", false, 0xFFD24A, 0x9FC4FF, 7) }, "stars", "dizzy", "gold", "orbit"),
    CROWN("Crown", "Gold, gems and velvet", Supplier(::CrownHalo), "crown", "king", "queen", "royal", "gold", "gems"),
    HORNS("Horns", "Demon, ram or oni", Supplier(::HornsHalo), "horns", "demon", "devil", "ram", "oni", "bull"),
    FLAME("Flame", "A ring on fire", Supplier(::FlameHalo), "flame", "fire", "burning", "crown"),
    FLOWERS("Flower Crown", "Roses, daisies and leaves", Supplier(::FlowersHalo), "flowers", "crown", "roses", "daisies", "spring", "petals"),
    CLOUD("Little Cloud", "Storm, rain, snow or sun", Supplier(::CloudHalo), "cloud", "rain", "storm", "snow", "sun", "weather", "sad"),
    CAT_EARS("Cat Ears", "They twitch now and then", Supplier(::CatEars), "cat", "ears", "neko", "cute", "kitty"),
    PLANETS("Planets", "A tiny solar system", Supplier(::PlanetsHalo), "planets", "space", "saturn", "orbit", "solar system");

    override fun create(): CosmeticStyle = maker.get()

    override fun displayName(): String = title

    override fun description(): String = about

    override fun keywords(): Array<String> = arrayOf(*words)
}
