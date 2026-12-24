/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.landing

import xyz.zywl.visuals.fx.Lifecycle
import xyz.zywl.visuals.module.landing.styles.BadSectorStyle
import xyz.zywl.visuals.module.landing.styles.BrambleBloomStyle
import xyz.zywl.visuals.module.landing.styles.CardSpreadStyle
import xyz.zywl.visuals.module.landing.styles.CathedralLightStyle
import xyz.zywl.visuals.module.landing.styles.ChainSlamStyle
import xyz.zywl.visuals.module.landing.styles.ChromeSplashStyle
import xyz.zywl.visuals.module.landing.styles.ClockfaceStyle
import xyz.zywl.visuals.module.landing.styles.DustRingStyle
import xyz.zywl.visuals.module.landing.styles.EnergyFissuresStyle
import xyz.zywl.visuals.module.landing.styles.FeatherFallStyle
import xyz.zywl.visuals.module.landing.styles.HexPulseStyle
import xyz.zywl.visuals.module.landing.styles.InkBlotStyle
import xyz.zywl.visuals.module.landing.styles.JumpCirclesStyle
import xyz.zywl.visuals.module.landing.styles.LightPillarStyle
import xyz.zywl.visuals.module.landing.styles.LiquidRippleStyle
import xyz.zywl.visuals.module.landing.styles.NeuralNetStyle
import xyz.zywl.visuals.module.landing.styles.PopUpStyle
import xyz.zywl.visuals.module.landing.styles.SealStampStyle
import xyz.zywl.visuals.module.landing.styles.ShadowPoolStyle
import xyz.zywl.visuals.module.landing.styles.SketchRingsStyle
import xyz.zywl.visuals.module.landing.styles.SparkleBurstStyle
import xyz.zywl.visuals.module.landing.styles.ThudStyle
import xyz.zywl.visuals.module.landing.styles.WarpDomeStyle
import xyz.zywl.visuals.module.landing.styles.XRayScanStyle
import xyz.zywl.visuals.setting.Displayable

enum class LandingStyle(
    private val label: String,
    private val details: String,
    private val lifecycle: Lifecycle,
    private val isNew: Boolean,
    private val factory: (LandingImpactModule) -> LandingStyleBase,
    private vararg val keywords: String,
) : Displayable {
    JUMP_CIRCLES("Jump Circles", "Glowing rings glide out", Lifecycle.FADE, ::JumpCirclesStyle),
    NEURAL_NET("Neural Net", "Tendrils crawl out, then spark", Lifecycle.ANIMATION, ::NeuralNetStyle),
    XRAY_SCAN("X-Ray Scan", "A neon afterimage and a scan wave", Lifecycle.ANIMATION, ::XRayScanStyle),
    HEX_PULSE("Hex Pulse", "A hexagon pops and turns", Lifecycle.FADE, ::HexPulseStyle),
    WARP_DOME("Warp Dome", "A jelly dome rises and pops", Lifecycle.ANIMATION, ::WarpDomeStyle),
    DUST_RING("Dust Ring", "Soft dust rolls outwards", Lifecycle.FADE, ::DustRingStyle),
    ENERGY_FISSURES("Energy Fissures", "Glowing cracks split the ground", Lifecycle.ANIMATION, ::EnergyFissuresStyle),
    SEAL_STAMP("Seal Stamp", "A magic seal slams down", Lifecycle.ANIMATION, ::SealStampStyle),
    LIGHT_PILLAR("Light Pillar", "A beam bursts upwards", Lifecycle.ANIMATION, ::LightPillarStyle),
    FEATHER_FALL("Feather Fall", "Feathers flutter down", Lifecycle.FADE, ::FeatherFallStyle),
    LIQUID_RIPPLE("Liquid Ripple", "Ripples, as if you landed on water", Lifecycle.ANIMATION, ::LiquidRippleStyle),
    SPARKLE_BURST("Sparkle Burst", "A lens flash and shooting sparkles", Lifecycle.FADE, ::SparkleBurstStyle),
    BRAMBLE_BLOOM(
        "Bramble Bloom", "Thorny vines burst out and bloom roses", Lifecycle.ANIMATION, true, ::BrambleBloomStyle,
        "thorns", "vines", "roses", "bloom", "bramble", "gothic",
    ),
    INK_BLOT(
        "Ink Blot", "A splash of ink that soaks in", Lifecycle.ANIMATION, true, ::InkBlotStyle,
        "ink", "splash", "splatter", "blot", "sumi-e", "japanese", "seal",
    ),
    POP_UP(
        "Pop-Up", "Paper cutouts spring up in a ring", Lifecycle.ANIMATION, true, ::PopUpStyle,
        "paper", "pop-up", "origami", "craft", "cute", "pastel",
    ),
    CATHEDRAL_LIGHT(
        "Cathedral Light", "Colored light falls as through a rose window", Lifecycle.FADE, true, ::CathedralLightStyle,
        "stained glass", "cathedral", "light", "window", "church", "gothic", "holy",
    ),
    BAD_SECTOR(
        "Bad Sector", "The ground glitches, then switches off", Lifecycle.FADE, true, ::BadSectorStyle,
        "glitch", "data", "error", "rgb", "pixel", "digital", "cyber",
    ),
    CHROME_SPLASH(
        "Chrome Splash", "A crown of liquid chrome splashes up", Lifecycle.ANIMATION, true, ::ChromeSplashStyle,
        "chrome", "liquid", "metal", "mercury", "splash", "crown", "y2k",
    ),
    SHADOW_POOL(
        "Shadow Pool", "A ring of black smoke and a dark pool", Lifecycle.FADE, true, ::ShadowPoolStyle,
        "shadow", "smoke", "dark", "mist", "embers", "pool",
    ),
    CLOCKFACE(
        "Clockface", "A brass dial slams down and ticks round", Lifecycle.ANIMATION, true, ::ClockfaceStyle,
        "clockwork", "brass", "gears", "clock", "steampunk",
    ),
    CARD_SPREAD(
        "Card Spread", "Tarot cards dealt in a circle, then flipped", Lifecycle.ANIMATION, true, ::CardSpreadStyle,
        "tarot", "cards", "spread", "occult", "mystic", "arcana",
    ),
    SKETCH_RINGS(
        "Sketch Rings", "Hand-drawn rings, doodles and an eraser", Lifecycle.FADE, true, ::SketchRingsStyle,
        "doodle", "sketch", "rings", "pencil", "chalk", "drawing", "cartoon",
    ),
    CHAIN_SLAM(
        "Chain Slam", "Golden chains whip out and snap back", Lifecycle.ANIMATION, true, ::ChainSlamStyle,
        "chains", "gold", "slam", "shackle", "links",
    ),
    THUD(
        "Thud", "A comic splat and a bold word", Lifecycle.ANIMATION, true, ::ThudStyle,
        "comic", "thud", "boom", "cartoon", "pop art", "halftone",
    ),
    ;

    constructor(label: String, details: String, lifecycle: Lifecycle, factory: (LandingImpactModule) -> LandingStyleBase) :
        this(label, details, lifecycle, false, factory)

    override fun keywords(): Array<String>? = if (keywords.isEmpty()) null else arrayOf(*keywords)

    override fun isNew(): Boolean = isNew

    override fun displayName(): String = label

    override fun description(): String = details

    override fun tag(): String? = lifecycle.tag()

    fun lifecycle(): Lifecycle = lifecycle

    internal fun create(module: LandingImpactModule): LandingStyleBase = factory(module)
}
