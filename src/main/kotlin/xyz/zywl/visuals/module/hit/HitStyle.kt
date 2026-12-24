/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.hit

import xyz.zywl.visuals.fx.Lifecycle
import xyz.zywl.visuals.module.hit.styles.ArcLightningStyle
import xyz.zywl.visuals.module.hit.styles.BlockBurstStyle
import xyz.zywl.visuals.module.hit.styles.CardFlurryStyle
import xyz.zywl.visuals.module.hit.styles.CorruptStyle
import xyz.zywl.visuals.module.hit.styles.CrescentSlashStyle
import xyz.zywl.visuals.module.hit.styles.GearBurstStyle
import xyz.zywl.visuals.module.hit.styles.GlassShatterStyle
import xyz.zywl.visuals.module.hit.styles.HexShieldStyle
import xyz.zywl.visuals.module.hit.styles.IconBurstStyle
import xyz.zywl.visuals.module.hit.styles.InkSlashStyle
import xyz.zywl.visuals.module.hit.styles.MosaicStyle
import xyz.zywl.visuals.module.hit.styles.PaperBurstStyle
import xyz.zywl.visuals.module.hit.styles.PierceStyle
import xyz.zywl.visuals.module.hit.styles.PowStyle
import xyz.zywl.visuals.module.hit.styles.QuicksilverStyle
import xyz.zywl.visuals.module.hit.styles.ScribbleStyle
import xyz.zywl.visuals.module.hit.styles.ShackleStyle
import xyz.zywl.visuals.module.hit.styles.ShadowBurstStyle
import xyz.zywl.visuals.module.hit.styles.ShockwaveConeStyle
import xyz.zywl.visuals.module.hit.styles.SoulKnockStyle
import xyz.zywl.visuals.module.hit.styles.SparkSprayStyle
import xyz.zywl.visuals.module.hit.styles.ThornLashStyle
import xyz.zywl.visuals.module.hit.styles.VortexStyle
import xyz.zywl.visuals.module.hit.styles.WarpBubbleStyle
import xyz.zywl.visuals.setting.Displayable

enum class HitStyle(
    private val label: String,
    private val details: String,
    private val lifecycle: Lifecycle,
    private val isNew: Boolean,
    private val factory: (HitEffectModule) -> HitStyleBase,
    private vararg val keywords: String,
) : Displayable {
    VORTEX("Vortex", "A spinning whirlpool of light", Lifecycle.ANIMATION, ::VortexStyle),
    BLOCK_BURST("Block Burst", "Glowing cubes burst and tumble", Lifecycle.FADE, ::BlockBurstStyle),
    WARP_BUBBLE("Warp Bubble", "A jelly bubble wobbles and pops", Lifecycle.ANIMATION, ::WarpBubbleStyle),
    CRESCENT_SLASH("Crescent Slash", "A blade arc follows your swipe", Lifecycle.FADE, ::CrescentSlashStyle),
    SHOCKWAVE_CONE("Shockwave Cone", "Sonic rings punch through", Lifecycle.FADE, ::ShockwaveConeStyle),
    SPARK_SPRAY("Spark Spray", "Grinder sparks bounce off the floor", Lifecycle.FADE, ::SparkSprayStyle),
    GLASS_SHATTER("Glass Shatter", "A pane cracks, then shatters", Lifecycle.ANIMATION, ::GlassShatterStyle),
    HEX_SHIELD("Hex Shield", "A honeycomb shield ripples", Lifecycle.ANIMATION, ::HexShieldStyle),
    ARC_LIGHTNING("Arc Lightning", "Crackling arcs crawl over the body", Lifecycle.FADE, ::ArcLightningStyle),
    ICON_BURST("Icon Burst", "Hearts, stars or skulls pop out", Lifecycle.FADE, ::IconBurstStyle),
    SOUL_KNOCK("Soul Knock", "A ghost is knocked out of the body", Lifecycle.ANIMATION, ::SoulKnockStyle),
    PIERCE("Pierce", "A lance of light stabs through", Lifecycle.FADE, ::PierceStyle),
    THORN_LASH(
        "Thorn Lash", "Thorny vines coil, snap and shed petals", Lifecycle.ANIMATION, true, ::ThornLashStyle,
        "thorns", "vines", "roses", "petals", "bramble", "gothic",
    ),
    INK_SLASH(
        "Ink Slash", "A bold brush stroke slashes across", Lifecycle.FADE, true, ::InkSlashStyle,
        "ink", "brush", "slash", "sumi-e", "calligraphy", "japanese", "seal",
    ),
    PAPER_BURST(
        "Paper Burst", "Paper squares fold into cranes as they fly", Lifecycle.ANIMATION, true, ::PaperBurstStyle,
        "paper", "origami", "cranes", "folded", "confetti", "pastel", "cute",
    ),
    MOSAIC(
        "Mosaic", "A stained-glass medallion drops its cells", Lifecycle.ANIMATION, true, ::MosaicStyle,
        "stained glass", "mosaic", "medallion", "cathedral", "church", "gothic",
    ),
    CORRUPT(
        "Corrupt", "The target glitches, then snaps back", Lifecycle.FADE, true, ::CorruptStyle,
        "glitch", "corrupt", "error", "rgb", "datamosh", "digital", "cyber",
    ),
    QUICKSILVER(
        "Quicksilver", "Liquid chrome splashes, then scatters", Lifecycle.ANIMATION, true, ::QuicksilverStyle,
        "chrome", "liquid", "metal", "mercury", "quicksilver", "splash", "y2k",
    ),
    SHADOW_BURST(
        "Shadow Burst", "Black smoke bursts out of their back", Lifecycle.FADE, true, ::ShadowBurstStyle,
        "shadow", "smoke", "dark", "burst", "embers", "demon",
    ),
    GEAR_BURST(
        "Gear Burst", "A clock ticks round, then bursts into gears", Lifecycle.ANIMATION, true, ::GearBurstStyle,
        "clockwork", "gears", "cogs", "brass", "clock", "steampunk",
    ),
    CARD_FLURRY(
        "Card Flurry", "Tarot cards fan out, flip and burn", Lifecycle.ANIMATION, true, ::CardFlurryStyle,
        "tarot", "cards", "occult", "mystic", "arcana", "fortune",
    ),
    SCRIBBLE(
        "Scribble", "A pencil scribble and doodles, then an eraser", Lifecycle.FADE, true, ::ScribbleStyle,
        "doodle", "scribble", "sketch", "pencil", "marker", "chalk", "cartoon",
    ),
    SHACKLE(
        "Shackle", "A golden chain locks, then bursts", Lifecycle.ANIMATION, true, ::ShackleStyle,
        "chain", "chains", "gold", "shackle", "padlock", "bind",
    ),
    POW(
        "Pow", "A comic-book POW! pops out", Lifecycle.ANIMATION, true, ::PowStyle,
        "comic", "pow", "bam", "pop art", "halftone", "cartoon", "onomatopoeia",
    ),
    ;

    constructor(label: String, details: String, lifecycle: Lifecycle, factory: (HitEffectModule) -> HitStyleBase) :
        this(label, details, lifecycle, false, factory)

    override fun keywords(): Array<String>? = if (keywords.isEmpty()) null else arrayOf(*keywords)

    override fun isNew(): Boolean = isNew

    override fun displayName(): String = label

    override fun description(): String = details

    override fun tag(): String? = lifecycle.tag()

    fun lifecycle(): Lifecycle = lifecycle

    internal fun create(module: HitEffectModule): HitStyleBase = factory(module)
}
