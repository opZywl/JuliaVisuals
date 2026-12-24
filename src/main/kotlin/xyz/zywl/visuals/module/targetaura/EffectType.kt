/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.targetaura

import java.util.function.Function
import xyz.zywl.visuals.module.targetaura.effects.ArmillaryEffect
import xyz.zywl.visuals.module.targetaura.effects.AscensionEffect
import xyz.zywl.visuals.module.targetaura.effects.ChainBindEffect
import xyz.zywl.visuals.module.targetaura.effects.CrystalHaloEffect
import xyz.zywl.visuals.module.targetaura.effects.DoodleEffect
import xyz.zywl.visuals.module.targetaura.effects.GlitchFrameEffect
import xyz.zywl.visuals.module.targetaura.effects.GroundSigilEffect
import xyz.zywl.visuals.module.targetaura.effects.InkEnsoEffect
import xyz.zywl.visuals.module.targetaura.effects.LiquidChromeEffect
import xyz.zywl.visuals.module.targetaura.effects.LockOnEffect
import xyz.zywl.visuals.module.targetaura.effects.NeonIconEffect
import xyz.zywl.visuals.module.targetaura.effects.OrbitRingsEffect
import xyz.zywl.visuals.module.targetaura.effects.PaperCranesEffect
import xyz.zywl.visuals.module.targetaura.effects.PulseWaveEffect
import xyz.zywl.visuals.module.targetaura.effects.RoseWindowEffect
import xyz.zywl.visuals.module.targetaura.effects.ShadowVeilEffect
import xyz.zywl.visuals.module.targetaura.effects.SoulOrbsEffect
import xyz.zywl.visuals.module.targetaura.effects.SpiritSpiralEffect
import xyz.zywl.visuals.module.targetaura.effects.TarotEffect
import xyz.zywl.visuals.module.targetaura.effects.ThornCrownEffect
import xyz.zywl.visuals.setting.Displayable

enum class EffectType(
    private val displayName: String,
    private val description: String,
    private val isNew: Boolean,
    private val factory: Function<TargetAuraModule, AuraEffect>,
    private vararg val keywords: String,
) : Displayable {
    CRYSTAL_HALO("Crystal Halo", "Floating crystal, orbiting shards", false, Function(::CrystalHaloEffect), "crystal", "gem", "diamond", "halo", "shards"),
    ORBIT_RINGS("Orbit Rings", "Bright rings on tilted axes", false, Function(::OrbitRingsEffect), "rings", "orbit", "atom", "gyroscope"),
    SPIRIT_SPIRAL("Spirit Spiral", "Comet trails spiral around", false, Function(::SpiritSpiralEffect), "spiral", "comet", "swirl", "spirit"),
    SOUL_ORBS("Soul Orbs", "Glowing orbs with trails", false, Function(::SoulOrbsEffect), "orbs", "souls", "wisps", "spheres"),
    CHAIN_BIND("Chain Bind", "Chains wrap the body", false, Function(::ChainBindEffect), "chains", "metal", "bound", "gold", "silver", "iron"),
    NEON_ICON("Neon Icon", "Flickering neon sign", false, Function(::NeonIconEffect), "neon", "sign", "icon", "dollar", "heart", "skull"),
    GROUND_SIGIL("Ground Sigil", "Rotating magic circle", false, Function(::GroundSigilEffect), "sigil", "magic circle", "runes", "summoning"),
    LOCK_ON("Lock-On", "HUD corner brackets", false, Function(::LockOnEffect), "lock on", "target", "brackets", "hud"),
    ASCENSION("Ascension", "Light column and embers", false, Function(::AscensionEffect), "column", "beam", "pillar", "holy", "embers"),
    PULSE_WAVE("Pulse Wave", "Sonar ping on the ground", false, Function(::PulseWaveEffect), "pulse", "wave", "sonar", "shockwave", "ripple"),
    THORN_CROWN("Thorn Crown", "Thorny vines and a crown of roses", true, Function(::ThornCrownEffect), "thorns", "vines", "roses", "brambles", "gothic", "crown"),
    INK_ENSO("Ink Enso", "One brush stroke paints a circle", true, Function(::InkEnsoEffect), "ink", "brush", "enso", "sumi-e", "calligraphy", "japanese", "seal"),
    PAPER_CRANES("Paper Cranes", "Origami cranes circling round", true, Function(::PaperCranesEffect), "paper", "origami", "cranes", "birds", "pastel", "cute"),
    ROSE_WINDOW("Rose Window", "Stained glass casting colored light", true, Function(::RoseWindowEffect), "stained glass", "window", "cathedral", "church", "gothic", "halo"),
    GLITCH_FRAME("Glitch Frame", "Digital corruption round the target", true, Function(::GlitchFrameEffect), "glitch", "error", "rgb", "datamosh", "digital", "vaporwave", "cyber"),
    LIQUID_CHROME("Liquid Chrome", "Mercury drops that merge and split", true, Function(::LiquidChromeEffect), "chrome", "liquid", "metal", "mercury", "y2k", "blobs"),
    SHADOW_VEIL("Shadow Veil", "Dark smoke curling round the body", true, Function(::ShadowVeilEffect), "shadow", "smoke", "dark", "umbra", "void", "demon"),
    ARMILLARY("Armillary", "Brass rings ticking like clockwork", true, Function(::ArmillaryEffect), "armillary", "brass", "clockwork", "steampunk", "astronomy", "rings", "gears"),
    TAROT("Tarot", "Ornate cards that flip and float", true, Function(::TarotEffect), "tarot", "cards", "occult", "mystic", "fortune", "arcana"),
    DOODLE("Doodle", "Hand-drawn circle, arrows and sketches", true, Function(::DoodleEffect), "doodle", "sketch", "pencil", "marker", "chalk", "drawing", "cartoon");

    override fun displayName(): String = displayName

    override fun description(): String = description

    override fun keywords(): Array<String> = arrayOf(*keywords)

    override fun isNew(): Boolean = isNew

    @JvmName("create")
    internal fun create(module: TargetAuraModule): AuraEffect = factory.apply(module)
}
