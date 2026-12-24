/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.kill

import java.util.Locale
import xyz.zywl.visuals.module.kill.styles.BeamStyle
import xyz.zywl.visuals.module.kill.styles.BlackHoleStyle
import xyz.zywl.visuals.module.kill.styles.ChainedStyle
import xyz.zywl.visuals.module.kill.styles.ConsumedStyle
import xyz.zywl.visuals.module.kill.styles.DecapitationStyle
import xyz.zywl.visuals.module.kill.styles.DerezzStyle
import xyz.zywl.visuals.module.kill.styles.DisintegrateStyle
import xyz.zywl.visuals.module.kill.styles.ErasedStyle
import xyz.zywl.visuals.module.kill.styles.FateCardStyle
import xyz.zywl.visuals.module.kill.styles.FireworkStyle
import xyz.zywl.visuals.module.kill.styles.FoldAwayStyle
import xyz.zywl.visuals.module.kill.styles.InkWashStyle
import xyz.zywl.visuals.module.kill.styles.KnockoutStyle
import xyz.zywl.visuals.module.kill.styles.MeltdownStyle
import xyz.zywl.visuals.module.kill.styles.OvergrowthStyle
import xyz.zywl.visuals.module.kill.styles.RagdollStyle
import xyz.zywl.visuals.module.kill.styles.SanctifyStyle
import xyz.zywl.visuals.module.kill.styles.ShatterStyle
import xyz.zywl.visuals.module.kill.styles.ShockwaveStyle
import xyz.zywl.visuals.module.kill.styles.SignalLostStyle
import xyz.zywl.visuals.module.kill.styles.SliceStyle
import xyz.zywl.visuals.module.kill.styles.SoulAscendStyle
import xyz.zywl.visuals.module.kill.styles.TombstoneStyle
import xyz.zywl.visuals.module.kill.styles.WindDownStyle
import xyz.zywl.visuals.setting.Displayable

enum class KillStyle(
    private val label: String,
    private val details: String,
    private val seconds: Float,
    private val isNew: Boolean,
    private val factory: (KillEffectsModule) -> KillStyleBase,
    private vararg val keywords: String,
) : Displayable {
    RAGDOLL("Ragdoll", "Goes limp and flies with the killing blow", 2.4f, ::RagdollStyle),
    DECAPITATION("Decapitation", "The head pops off and rolls away", 2.6f, ::DecapitationStyle),
    BEAM("Beam", "Pillar of light, lightning or an orbital laser", 2.3f, ::BeamStyle),
    SHOCKWAVE("Shockwave", "A blast ring throws the body and the ground", 1.9f, ::ShockwaveStyle),
    DISINTEGRATE("Disintegrate", "Crumbles to dust from a burning edge", 3.0f, ::DisintegrateStyle),
    SLICE("Slice", "Blade slashes cut the body in two", 2.6f, ::SliceStyle),
    SHATTER("Shatter", "Freezes into ice, then bursts into shards", 2.5f, ::ShatterStyle),
    SOUL_ASCEND("Soul Ascend", "A glowing soul rises and fades away", 3.4f, ::SoulAscendStyle),
    BLACK_HOLE("Black Hole", "Swallowed by a tiny black hole", 2.8f, ::BlackHoleStyle),
    DEREZZ("Derezz", "Glitches, then breaks into floating voxels", 2.8f, ::DerezzStyle),
    FIREWORK("Firework", "Rockets up and bursts into a firework", 2.7f, ::FireworkStyle),
    TOMBSTONE("Tombstone", "Sinks away as a gravestone rises", 6.1f, ::TombstoneStyle),
    OVERGROWTH(
        "Overgrowth", "Brambles and roses wrap it, then wither away", 2.4f, true, ::OvergrowthStyle,
        "thorns", "vines", "roses", "overgrown", "bramble", "wither", "gothic",
    ),
    INK_WASH(
        "Ink Wash", "Repainted in ink, then diffuses away", 2.0f, true, ::InkWashStyle,
        "ink", "wash", "sumi-e", "brush", "painting", "japanese", "seal",
    ),
    FOLD_AWAY(
        "Fold Away", "Folds into a paper crane that flies off", 2.2f, true, ::FoldAwayStyle,
        "paper", "origami", "fold", "crane", "plane", "cute",
    ),
    SANCTIFY(
        "Sanctify", "Becomes a stained-glass window, then light", 2.4f, true, ::SanctifyStyle,
        "stained glass", "window", "cathedral", "saint", "holy", "light", "gothic",
    ),
    SIGNAL_LOST(
        "Signal Lost", "Glitches out, then switches off like an old TV", 1.4f, true, ::SignalLostStyle,
        "glitch", "crt", "signal", "error", "rgb", "digital", "cyber",
    ),
    MELTDOWN(
        "Meltdown", "Melts into a chrome puddle, then a sphere", 2.2f, true, ::MeltdownStyle,
        "chrome", "liquid", "metal", "melt", "mercury", "y2k",
    ),
    CONSUMED(
        "Consumed", "Charred by black smoke, then crumbles away", 2.0f, true, ::ConsumedStyle,
        "shadow", "smoke", "dark", "ash", "embers", "char", "consumed",
    ),
    WIND_DOWN(
        "Wind Down", "A brass automaton winds down and falls apart", 2.2f, true, ::WindDownStyle,
        "clockwork", "brass", "automaton", "gears", "wind-up", "steampunk",
    ),
    FATE_CARD(
        "Fate Card", "Drawn into a tarot card that burns away", 2.0f, true, ::FateCardStyle,
        "tarot", "card", "fate", "occult", "mystic", "arcana", "portrait",
    ),
    ERASED(
        "Erased", "Sketched in pencil, then rubbed out", 1.8f, true, ::ErasedStyle,
        "doodle", "sketch", "pencil", "eraser", "erased", "drawing", "cartoon",
    ),
    CHAINED(
        "Chained", "Golden chains drag the body under", 2.2f, true, ::ChainedStyle,
        "chains", "chained", "gold", "bound", "shackles", "drag",
    ),
    KNOCKOUT(
        "Knockout", "K.O.! Launched into the sky like a cartoon", 1.8f, true, ::KnockoutStyle,
        "comic", "ko", "knockout", "cartoon", "pop art", "halftone", "launch",
    ),
    ;

    constructor(label: String, details: String, seconds: Float, factory: (KillEffectsModule) -> KillStyleBase) :
        this(label, details, seconds, false, factory)

    override fun keywords(): Array<String>? = if (keywords.isEmpty()) null else arrayOf(*keywords)

    override fun isNew(): Boolean = isNew

    override fun displayName(): String = label

    override fun description(): String = details

    override fun tag(): String = String.format(Locale.ROOT, if (seconds < 10.0f) "%.1f s" else "%.0f s", seconds)

    internal fun create(module: KillEffectsModule): KillStyleBase = factory(module)
}
