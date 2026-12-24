/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.glow

import java.io.File
import java.util.Locale
import java.util.function.BooleanSupplier
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import net.minecraft.client.Minecraft
import net.minecraft.entity.EntityLivingBase
import net.minecraft.item.ItemAxe
import net.minecraft.item.ItemBow
import net.minecraft.item.ItemFishingRod
import net.minecraft.item.ItemStack
import net.minecraft.item.ItemSword
import xyz.zywl.visuals.core.Core
import xyz.zywl.visuals.core.GameClock
import xyz.zywl.visuals.core.HitConfirmer
import xyz.zywl.visuals.module.Module
import xyz.zywl.visuals.module.targetaura.TargetAuraModule
import xyz.zywl.visuals.render.OptiFineCompat
import xyz.zywl.visuals.setting.BooleanSetting
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.Displayable
import xyz.zywl.visuals.setting.ItemListSetting
import xyz.zywl.visuals.setting.ItemRulesSetting
import xyz.zywl.visuals.setting.ModeSetting
import xyz.zywl.visuals.setting.Setting
import xyz.zywl.visuals.setting.SliderSetting

class GlowModule : Module("glow", "Glow", "Your held item or bare hand glows.", true) {
    private val presetBank = GlowPresetBank()
    private val renderer = GlowRenderer()
    private val params = GlowParams()
    private val motion = HeldGlowMotion()
    private val colorRamp = HeldGlowColors()
    private val noWorld = Notice("Join a world to see the glow live on your hand while you change it.", false)
    private val shaderPack = Notice(
        "Glow is paused while an OptiFine shader pack is on (shader packs draw the hand their own way). Turn the shader pack off to use it.",
        true,
    )
    private var unsupported: Notice? = null
    private var simulatedNotice: Notice? = null
    private var lookOverride: IntArray? = null
    private var lastFrameNanos = 0L
    private var frames = 0L
    private var lastFilledNanos = 0L
    private var lastActiveNanos = 0L
    private var echoClock = 0.0f
    private var boostLevel = 0.0f
    private var flashStart = 0L
    private var flashCount = 0
    private var infoRequested = 0L
    private var forceMeasuring = false
    private var targetAura: TargetAuraModule? = null

    internal val presets = add(GlowPresets(this))

    @JvmField
    val heldItems: BooleanSetting = add(BooleanSetting("heldItems", "Glow Held Items", "The item in your hand glows.", true).group("Target"))

    @JvmField
    val bareHand: BooleanSetting = add(BooleanSetting("bareHand", "Glow Bare Hand", "Your arm glows when you hold nothing.", true).group("Target"))

    @JvmField
    val onlyFor: ModeSetting<OnlyFor> = add(
        ModeSetting("onlyFor", "Only For", "Which held items glow.", OnlyFor::class.java, OnlyFor.ALL)
            .group<ModeSetting<OnlyFor>>("Target").visibleWhen { heldItems.get() },
    )

    @JvmField
    val customItems: ItemListSetting = add(
        ItemListSetting("customItems", "Items", "The items that glow with Custom list.")
            .group<ItemListSetting>("Target").visibleWhen { heldItems.get() && onlyFor.get() == OnlyFor.CUSTOM },
    )

    @JvmField
    val overrides: ItemRulesSetting = add(
        ItemRulesSetting("overrides", "Per-Item Overrides", "Give single items their own preset or colors (a bow blue, a sword red).", presets).group("Target"),
    )

    @JvmField
    val rimWidth: SliderSetting = preset(
        SliderSetting("rim.width", "Width", "How wide the bright line around the item is (0: no rim).", 0.0, 6.0, 2.5, 0.1).unit(" px").group("Rim"),
    )

    @JvmField
    val rimIntensity: SliderSetting = preset(SliderSetting("rim.intensity", "Intensity", "How bright the rim is.", 0.0, 2.0, 1.0, 0.05).group("Rim"))

    @JvmField
    val rimSoftness: SliderSetting = preset(
        SliderSetting("rim.softness", "Softness", "How softly the rim's outer edge fades.", 0.0, 1.0, 0.3, 0.05).group("Rim"),
    )

    @JvmField
    val hotCore: SliderSetting = preset(
        SliderSetting("rim.hotCore", "Hot Core", "Pushes the rim towards white right at the outline.", 0.0, 1.0, 0.5, 0.05).group("Rim"),
    )

    @JvmField
    val rimColorMode: ModeSetting<RimColor> = add(
        ModeSetting("rim.colorMode", "Rim Color", "The rim's color.", RimColor::class.java, RimColor.SAME).group("Rim"),
    )

    @JvmField
    val rimColor: ColorSetting = add(
        ColorSetting("rim.color", "Rim Own Color", "The rim's own color.", ColorSetting.Mode.STATIC, RIM_COLOR, RIM_SECOND_COLOR, 1.0)
            .secondary().group<ColorSetting>("Rim").visibleWhen { rimColorMode.get() == RimColor.OWN },
    )

    @JvmField
    val haloRadius: SliderSetting = preset(
        SliderSetting("halo.radius", "Radius", "How far the soft glow reaches (0: no halo).", 0.0, 64.0, 14.0, 1.0).unit(" px").group("Halo"),
    )

    @JvmField
    val haloIntensity: SliderSetting = preset(SliderSetting("halo.intensity", "Intensity", "How bright the halo is.", 0.0, 2.0, 0.8, 0.05).group("Halo"))

    @JvmField
    val haloFalloff: ModeSetting<Falloff> = preset(
        ModeSetting("halo.falloff", "Falloff", "How the halo fades with distance.", Falloff::class.java, Falloff.SMOOTH).group("Halo"),
    )

    @JvmField
    val haloCurve: SliderSetting = preset(
        SliderSetting("halo.curve", "Curve", "Below 1 a fuller halo, above 1 a tighter one.", 0.3, 3.0, 1.0, 0.05).unit("x").group("Halo"),
    )

    @JvmField
    val innerGlow: SliderSetting = preset(
        SliderSetting("inner.glow", "Inner Glow", "The glow also covers the item itself.", 0.0, 1.0, 0.0, 0.05).group("Inside the item"),
    )

    @JvmField
    val itemTint: SliderSetting = preset(
        SliderSetting("inner.tint", "Item Tint", "Tints the item's own texture (0 keeps it as it is).", 0.0, 1.0, 0.0, 0.05).group("Inside the item"),
    )

    @JvmField
    val trailLength: SliderSetting = preset(
        SliderSetting("trail.length", "Length", "How long the trail takes to fade (0: no trail).", 0.0, 800.0, 200.0, 10.0).unit(" ms").group("Trail"),
    )

    @JvmField
    val trailIntensity: SliderSetting = preset(
        SliderSetting("trail.intensity", "Intensity", "How bright the trail is.", 0.0, 2.0, 0.8, 0.05)
            .group<SliderSetting>("Trail").visibleWhen(above(trailLength)),
    )

    @JvmField
    val trailSpread: SliderSetting = preset(
        SliderSetting("trail.spread", "Spread", "How much the smoke spreads and swells as it fades.", 0.0, 1.0, 0.4, 0.05)
            .group<SliderSetting>("Trail").visibleWhen(above(trailLength)),
    )

    @JvmField
    val trailStyle: ModeSetting<TrailStyle> = preset(
        ModeSetting("trail.style", "Style", "Smoke smears or crisp echoes.", TrailStyle::class.java, TrailStyle.SMOKE)
            .group<ModeSetting<TrailStyle>>("Trail").visibleWhen(above(trailLength)),
    )

    @JvmField
    val trailOnlySwings: BooleanSetting = add(
        BooleanSetting("trail.onlySwings", "Only During Swings And Switches", "No trail from walking or turning: only from swings and item switches.", false)
            .group<BooleanSetting>("Trail").visibleWhen(above(trailLength)),
    )

    @JvmField
    val trailColorByAge: BooleanSetting = add(
        BooleanSetting("trail.colorByAge", "Color By Age", "With a gradient: a fresh trail has color A and turns into color B as it fades.", false)
            .group<BooleanSetting>("Trail").visibleWhen(above(trailLength)),
    )

    @JvmField
    val pulseDepth: SliderSetting = preset(
        SliderSetting("pulse.depth", "Pulse", "How strongly the glow pulses (0: off).", 0.0, 1.0, 0.0, 0.05).group("Animation"),
    )

    @JvmField
    val pulseSpeed: SliderSetting = preset(
        SliderSetting("pulse.speed", "Pulse Speed", "Pulses per second.", 0.1, 4.0, 1.0, 0.05)
            .unit(" Hz").group<SliderSetting>("Animation").visibleWhen(above(pulseDepth)),
    )

    @JvmField
    val pulseShape: ModeSetting<PulseShape> = preset(
        ModeSetting("pulse.shape", "Pulse Shape", "Breathing or a heartbeat.", PulseShape::class.java, PulseShape.SINE)
            .group<ModeSetting<PulseShape>>("Animation").visibleWhen(above(pulseDepth)),
    )

    @JvmField
    val flickerAmount: SliderSetting = preset(
        SliderSetting("flicker.amount", "Flicker", "Random flicker, like a flame or a faulty neon (0: off).", 0.0, 1.0, 0.0, 0.05).group("Animation"),
    )

    @JvmField
    val flickerSpeed: SliderSetting = preset(
        SliderSetting("flicker.speed", "Flicker Speed", "How fast it flickers.", 1.0, 30.0, 12.0, 0.5)
            .unit(" Hz").group<SliderSetting>("Animation").visibleWhen(above(flickerAmount)),
    )

    @JvmField
    val flowAmount: SliderSetting = preset(
        SliderSetting("flow.amount", "Flow Noise", "The glow drifts through moving noise (0: off).", 0.0, 1.0, 0.0, 0.05).group("Animation"),
    )

    @JvmField
    val flowScale: SliderSetting = preset(
        SliderSetting("flow.scale", "Flow Scale", "Size of the noise.", 0.25, 4.0, 1.0, 0.05)
            .unit("x").group<SliderSetting>("Animation").visibleWhen(above(flowAmount)),
    )

    @JvmField
    val flowSpeed: SliderSetting = preset(
        SliderSetting("flow.speed", "Flow Speed", "How fast the noise moves.", 0.1, 3.0, 1.0, 0.05)
            .unit("x").group<SliderSetting>("Animation").visibleWhen(above(flowAmount)),
    )

    @JvmField
    val flowDirection: ModeSetting<FlowDirection> = preset(
        ModeSetting("flow.direction", "Flow Direction", "Where the noise moves.", FlowDirection::class.java, FlowDirection.UP)
            .group<ModeSetting<FlowDirection>>("Animation").visibleWhen(above(flowAmount)),
    )

    @JvmField
    val shimmer: BooleanSetting = preset(BooleanSetting("shimmer", "Shimmer", "A highlight sweeps along the rim now and then.", false).group("Animation"))

    @JvmField
    val shimmerSpeed: SliderSetting = preset(
        SliderSetting("shimmer.speed", "Shimmer Speed", "How fast the highlight sweeps.", 0.2, 3.0, 1.0, 0.05)
            .unit("x").group<SliderSetting>("Animation").visibleWhen { shimmer.get() },
    )

    @JvmField
    val shimmerWidth: SliderSetting = preset(
        SliderSetting("shimmer.width", "Shimmer Width", "How wide the highlight is.", 0.05, 0.5, 0.15, 0.01)
            .group<SliderSetting>("Animation").visibleWhen { shimmer.get() },
    )

    @JvmField
    val shimmerPause: SliderSetting = preset(
        SliderSetting("shimmer.pause", "Shimmer Pause", "Rest between sweeps.", 0.0, 3.0, 0.8, 0.05)
            .unit("s").group<SliderSetting>("Animation").visibleWhen { shimmer.get() },
    )

    @JvmField
    val hitFlash: BooleanSetting = preset(
        BooleanSetting("hitFlash", "Hit Flash", "Flashes brighter and whiter on every confirmed hit (works while Hit Effect is off too).", false)
            .group("Reactive"),
    )

    @JvmField
    val hitFlashAmount: SliderSetting = preset(
        SliderSetting("hitFlash.amount", "Flash Amount", "How strong the flash is.", 0.1, 2.0, 1.0, 0.05)
            .group<SliderSetting>("Reactive").visibleWhen { hitFlash.get() },
    )

    @JvmField
    val hitFlashDuration: SliderSetting = preset(
        SliderSetting("hitFlash.duration", "Flash Duration", "How long the flash takes to fade.", 50.0, 800.0, 250.0, 10.0)
            .unit(" ms").group<SliderSetting>("Reactive").visibleWhen { hitFlash.get() },
    )

    @JvmField
    val targetBoost: SliderSetting = preset(
        SliderSetting(
            "targetBoost",
            "Target Boost",
            "Brighter and bigger while Target Aura has a target (works while Target Aura is off too; 0: off).",
            0.0, 1.0, 0.0, 0.05,
        ).group("Reactive"),
    )

    @JvmField
    val color: ColorSetting = add(ColorSetting("color", "Glow Color", "The glow's color (Global follows the Global Color).", GLOW_COLOR).group("Color"))

    @JvmField
    val direction: ModeSetting<Direction> = add(
        ModeSetting("color.direction", "Gradient Direction", "Where a gradient's colors run (chroma's spread uses it too).", Direction::class.java, Direction.EDGE)
            .group<ModeSetting<Direction>>("Color").visibleWhen {
                color.effectiveMode != ColorSetting.Mode.STATIC ||
                    rimColorMode.get() == RimColor.OWN && rimColor.effectiveMode != ColorSetting.Mode.STATIC
            },
    )

    @JvmField
    val blend: ModeSetting<Blend> = add(
        ModeSetting("render.blend", "Blend Mode", "How the glow mixes with the scene.", Blend::class.java, Blend.ADDITIVE).group("Rendering"),
    )

    @JvmField
    val opacity: SliderSetting = add(SliderSetting("render.opacity", "Opacity", "Fades the whole glow.", 0.0, 1.0, 1.0, 0.05).group("Rendering"))

    @JvmField
    val quality: ModeSetting<Quality> = add(
        ModeSetting("render.quality", "Quality", "Resolution of the blur (and of the mask on High).", Quality::class.java, Quality.MEDIUM).group("Rendering"),
    )

    @JvmField
    val alphaCutoff: SliderSetting = add(
        SliderSetting(
            "render.alphaCutoff",
            "Alpha Cutoff (Advanced)",
            "How opaque a pixel of the item's texture must be to count as part of it.",
            0.01, 0.9, 0.1, 0.01,
        ).group("Rendering"),
    )

    private val rimWidthIndex = presetBank.indexOf(rimWidth)
    private val rimIntensityIndex = presetBank.indexOf(rimIntensity)
    private val rimSoftnessIndex = presetBank.indexOf(rimSoftness)
    private val hotCoreIndex = presetBank.indexOf(hotCore)
    private val haloRadiusIndex = presetBank.indexOf(haloRadius)
    private val haloIntensityIndex = presetBank.indexOf(haloIntensity)
    private val haloFalloffIndex = presetBank.indexOf(haloFalloff)
    private val haloCurveIndex = presetBank.indexOf(haloCurve)
    private val innerGlowIndex = presetBank.indexOf(innerGlow)
    private val itemTintIndex = presetBank.indexOf(itemTint)
    private val trailLengthIndex = presetBank.indexOf(trailLength)
    private val trailIntensityIndex = presetBank.indexOf(trailIntensity)
    private val trailSpreadIndex = presetBank.indexOf(trailSpread)
    private val trailStyleIndex = presetBank.indexOf(trailStyle)
    private val pulseDepthIndex = presetBank.indexOf(pulseDepth)
    private val pulseSpeedIndex = presetBank.indexOf(pulseSpeed)
    private val pulseShapeIndex = presetBank.indexOf(pulseShape)
    private val flickerAmountIndex = presetBank.indexOf(flickerAmount)
    private val flickerSpeedIndex = presetBank.indexOf(flickerSpeed)
    private val flowAmountIndex = presetBank.indexOf(flowAmount)
    private val flowScaleIndex = presetBank.indexOf(flowScale)
    private val flowSpeedIndex = presetBank.indexOf(flowSpeed)
    private val flowDirectionIndex = presetBank.indexOf(flowDirection)
    private val shimmerIndex = presetBank.indexOf(shimmer)
    private val shimmerSpeedIndex = presetBank.indexOf(shimmerSpeed)
    private val shimmerWidthIndex = presetBank.indexOf(shimmerWidth)
    private val shimmerPauseIndex = presetBank.indexOf(shimmerPause)
    private val hitFlashIndex = presetBank.indexOf(hitFlash)
    private val hitFlashAmountIndex = presetBank.indexOf(hitFlashAmount)
    private val hitFlashDurationIndex = presetBank.indexOf(hitFlashDuration)
    private val targetBoostIndex = presetBank.indexOf(targetBoost)

    init {
        presetBank.initialize(BUILT_IN)
        Core.instance!!.hitConfirmer.addListener(object : HitConfirmer.Listener {
            override fun onConfirmedHit(attack: HitConfirmer.Attack) {
                if (isEnabled && look(hitFlashIndex) > 0.5) {
                    flashStart = GameClock.nanos()
                    flashCount++
                }
            }
        })
        quality.addListener { renderer.clearTrail() }
    }

    private fun <S : Setting> preset(setting: S): S {
        presetBank.register(setting)
        return add(setting)
    }

    internal fun currentSteps(): IntArray = presetBank.currentSteps()

    internal fun completeSteps(code: IntArray): IntArray = presetBank.completeSteps(code)

    internal fun applySteps(values: IntArray) {
        presetBank.applySteps(values)
    }

    internal fun applyColor(mode: ColorSetting.Mode, a: Int, b: Int, dir: Int) {
        presetBank.applyColor(color, direction, mode, a, b, dir)
    }

    internal fun capture(name: String): String = presetBank.capture(name, color, direction)

    internal fun encodeBuiltIn(b: BuiltIn): String = presetBank.encodeBuiltIn(b)

    private fun look(index: Int): Double = presetBank.look(index, lookOverride)

    private fun lookF(index: Int): Float = look(index).toFloat()

    private fun shouldGlow(mc: Minecraft, stack: ItemStack?): Boolean {
        if (stack == null) {
            return bareHand.get() && !mc.thePlayer.isInvisible
        }
        if (!heldItems.get()) {
            return false
        }
        return when (onlyFor.get()) {
            OnlyFor.ALL -> true
            OnlyFor.WEAPONS -> {
                val item = stack.item
                item is ItemSword || item is ItemAxe || item is ItemBow || item is ItemFishingRod
            }
            OnlyFor.CUSTOM -> customItems.contains(idOf(stack))
        }
    }

    private fun available(): Boolean = renderer.unavailableReason() == null && !OptiFineCompat.shadersActive()

    override fun onRenderHand(partialTicks: Float, renderPass: Int) {
        val mc = Minecraft.getMinecraft()
        if (mc.thePlayer == null || mc.gameSettings.anaglyph || mc.gameSettings.thirdPersonView != 0 || mc.gameSettings.hideGUI ||
            mc.playerController == null || mc.playerController.isSpectator || !available() || !ViewModel.handEnabled(mc)
        ) {
            return
        }
        val view = mc.renderViewEntity
        if (view is EntityLivingBase && view.isPlayerSleeping) {
            return
        }
        renderer.renderMask(mc, partialTicks, shouldGlow(mc, ViewModel.stack(mc)), alphaCutoff.getFloat(), quality.get().ordinal)
    }

    override fun onAfterHand(partialTicks: Float) {
        val mc = Minecraft.getMinecraft()
        val now = GameClock.nanos()
        frames++
        val dt = if (lastFrameNanos == 0L) 0.0f else min(0.1f, (now - lastFrameNanos).toFloat() / 1.0E9f)
        lastFrameNanos = now
        if (!renderer.takeMask()) {
            renderer.clearTrail()
            return
        }
        val filled = renderer.maskFilled()
        if (filled) {
            lastFilledNanos = now
        } else {
            if (renderer.isTrailClean()) {
                return
            }
            val trailSeconds = trailLength.getFloat() / 1000.0f
            if (trailSeconds <= 0.0f || now - lastFilledNanos > ((trailSeconds * 1.3f + 0.1f) * 1.0E9f).toLong()) {
                renderer.clearTrail()
                return
            }
        }
        renderer.setMeasuring(forceMeasuring || System.nanoTime() - infoRequested < INFO_SHOWN_NANOS)
        fillParams(mc, dt, now, filled)
        renderer.renderGlow(params, dt, quality.get().ordinal)
    }

    private fun fillParams(mc: Minecraft, dt: Float, now: Long, filled: Boolean) {
        val rule = overrides.find(idOf(ViewModel.stack(mc)))
        lookOverride = presets.stepsOf(rule?.preset)
        val p = params
        val px = mc.displayHeight.toFloat() / 1080.0f
        val depth = lookF(pulseDepthIndex)
        motion.updatePulse(dt, depth, lookF(pulseSpeedIndex), depth > 0.0f && look(pulseShapeIndex) >= PulseShape.HEARTBEAT.ordinal)
        val pulseGain = motion.pulseGain
        val pulseSize = motion.pulseSize
        val flickerGain = motion.updateFlicker(dt, lookF(flickerAmountIndex), lookF(flickerSpeedIndex))
        val flash = flashLevel(now)
        val target = lookF(targetBoostIndex) > 0.0f && hasTarget()
        boostLevel += ((if (target) 1.0f else 0.0f) - boostLevel) * (1.0f - exp((-7.0f * dt).toDouble()).toFloat())
        val boost = boostLevel * lookF(targetBoostIndex)
        p.rimWidth = lookF(rimWidthIndex) * px * (1.0f + 0.25f * boost + 0.15f * min(1.0f, flash))
        p.rimSoftness = lookF(rimSoftnessIndex)
        p.rimIntensity = lookF(rimIntensityIndex)
        p.hotCore = lookF(hotCoreIndex)
        p.haloRadius = lookF(haloRadiusIndex) * px * pulseSize * (1.0f + 0.5f * boost + 0.2f * min(1.0f, flash))
        p.haloIntensity = lookF(haloIntensityIndex)
        p.haloFalloff = look(haloFalloffIndex).toInt()
        p.haloCurve = lookF(haloCurveIndex)
        p.innerGlow = lookF(innerGlowIndex)
        p.itemTint = lookF(itemTintIndex)
        p.trailSeconds = lookF(trailLengthIndex) / 1000.0f
        p.trailIntensity = lookF(trailIntensityIndex)
        p.trailSpread = lookF(trailSpreadIndex)
        p.trailEcho = look(trailStyleIndex) >= TrailStyle.ECHO.ordinal
        p.trailColorByAge = trailColorByAge.get()
        val me = mc.thePlayer
        if (me != null && (me.isSwingInProgress || ViewModel.switching(mc))) {
            lastActiveNanos = now
        }
        val allowed = filled && (!trailOnlySwings.get() || now - lastActiveNanos < SWING_TRAIL_TAIL_NANOS)
        if (p.trailEcho) {
            echoClock += dt
            val due = echoClock >= ECHO_INTERVAL
            if (due) {
                echoClock = min(ECHO_INTERVAL, echoClock - ECHO_INTERVAL)
            }
            p.trailCapture = allowed && due
        } else {
            p.trailCapture = allowed
        }
        p.flowAmount = lookF(flowAmountIndex)
        p.flowCell = 38.0f * px * lookF(flowScaleIndex)
        p.flowTravel = motion.updateFlow(dt, lookF(flowSpeedIndex))
        p.flowDirection = look(flowDirectionIndex).toInt()
        p.shimmerStrength = 0.0f
        if (look(shimmerIndex) > 0.5) {
            if (motion.updateShimmer(dt, lookF(shimmerSpeedIndex), lookF(shimmerPauseIndex))) {
                p.shimmerPos = motion.shimmerPosition
                p.shimmerStrength = 1.0f
            }
            p.shimmerWidth = lookF(shimmerWidthIndex)
        }
        p.gain = pulseGain * flickerGain * (1.0f + 0.8f * boost) * (1.0f + 0.9f * flash)
        p.flash = min(1.0f, 0.6f * flash)
        p.opacity = opacity.getFloat()
        p.blend = blend.get().ordinal
        val glow = rule?.color ?: color
        val rim = if (rimColorMode.get() == RimColor.OWN) rimColor else glow
        val dir = direction.get()
        val around = dir == Direction.AROUND
        colorRamp.sample(glow, around, p.glowColors)
        colorRamp.sample(rim, around, p.rimColors)
        p.direction = dir.ordinal
        p.mirror = colorRamp.mirrors(glow, around)
        p.gradientReach = p.rimWidth * (1.0f + p.rimSoftness) + 1.0f
    }

    private fun flashLevel(now: Long): Float {
        if (flashStart == 0L || look(hitFlashIndex) < 0.5) {
            return 0.0f
        }
        val t = (now - flashStart).toFloat() / 1.0E9f
        val duration = max(0.05f, lookF(hitFlashDurationIndex) / 1000.0f)
        if (t >= duration) {
            flashStart = 0L
            return 0.0f
        }
        val attack = min(1.0f, t / 0.03f)
        val decay = 1.0f - t / duration
        return lookF(hitFlashAmountIndex) * attack * decay * decay
    }

    private fun hasTarget(): Boolean {
        val aura = targetAura ?: (Core.instance!!.modules.get("target_aura") as? TargetAuraModule)?.also { targetAura = it }
        return aura != null && aura.hasTarget()
    }

    override fun onWorldChange() {
        renderer.clearTrail()
        flashStart = 0L
        boostLevel = 0.0f
        lastFrameNanos = 0L
    }

    override fun onDisable() {
        renderer.release()
        flashStart = 0L
        boostLevel = 0.0f
        lastFrameNanos = 0L
    }

    override fun getAccentColor(time: Double): Int = color.displayColor

    override fun previewsInWorld(): Boolean = true

    override fun isGroupCollapsible(group: String?): Boolean = true

    override fun isGroupCollapsedByDefault(group: String?): Boolean =
        group == "Inside the item" || group == "Animation" || group == "Reactive" || group == "Rendering"

    override val notice: Notice?
        get() {
            simulatedNotice?.let { return it }
            val reason = renderer.unavailableReason()
            if (reason != null) {
                return unsupported?.takeIf { it.text == reason } ?: Notice(reason, true).also { unsupported = it }
            }
            if (OptiFineCompat.shadersActive()) {
                return shaderPack
            }
            return if (Minecraft.getMinecraft().theWorld == null) noWorld else null
        }

    override fun hasTestAction(): Boolean = true

    override val testLabel: String
        get() = "Swing"

    override fun testClosesMenu(): Boolean = false

    override val testTooltip: String
        get() = "Swings your arm to show the trail (on your screen only: nothing is sent)"

    override fun runTest() {
        val p = Minecraft.getMinecraft().thePlayer ?: return
        if (!p.isSwingInProgress || p.swingProgressInt >= 3 || p.swingProgressInt < 0) {
            p.swingProgressInt = -1
            p.isSwingInProgress = true
        }
    }

    override val previewInfo: String?
        get() {
            infoRequested = System.nanoTime()
            val gpu = renderer.gpuMillis()
            val cpu = renderer.cpuMillis()
            return when {
                gpu > 0.0f -> String.format(Locale.ROOT, "%.2f ms GPU  ·  %.2f ms CPU", gpu, cpu)
                cpu > 0.0f -> String.format(Locale.ROOT, "%.2f ms CPU", cpu)
                else -> null
            }
        }

    fun setMeasuring(on: Boolean) {
        forceMeasuring = on
    }

    fun setProfiling(on: Boolean) {
        renderer.setProfiling(on)
    }

    fun getPartReport(): String = renderer.partReport()

    fun getGpuMillis(): Float = renderer.gpuMillis()

    fun getCpuMillis(): Float = renderer.cpuMillis()

    fun getCenter(): FloatArray = floatArrayOf(renderer.centerX(), renderer.centerY())

    fun getMaskScale(): Int = renderer.maskScale()

    fun dumpForTest(dir: File?): String = renderer.dump(dir)

    fun simulateNoticeForTest(text: String?) {
        simulatedNotice = if (text == null) null else Notice(text, true)
    }

    fun getFramesForTest(): Long = frames

    fun getFlashCountForTest(): Int = flashCount

    fun getBoostForTest(): Float = boostLevel

    fun getRenderSize(): String = "${renderer.screenWidth()}x${renderer.screenHeight()}"

    fun applyPresetForTest(id: String?) {
        presets.apply(id)
        presets.applySuggestedColor(id)
    }

    fun checkPresetRow(): String {
        val sb = StringBuilder()
        presets.apply("ghost_echo")
        sb.append("after Ghost Echo the row shows ").append(presets.current())
        rimWidth.set(rimWidth.get() + 0.5)
        sb.append(", after a change ").append(presets.current())
        val id = presets.saveCurrent()
        sb.append(", saved as ").append(id).append(" (shows ").append(presets.current()).append(")")
        val saved = currentSteps().clone()
        val code = presets.exportCode()
        presets.apply("emerald_edge")
        val message = presets.importCode(code)
        sb.append(", pasting its code: \"").append(message).append("\", same settings ").append(saved.contentEquals(currentSteps()))
        presets.remove(id)
        presets.remove(presets.selected)
        presets.apply("emerald_edge")
        sb.append(", own presets left ").append(presets.userPresets().size)
        return sb.toString()
    }

    fun checkPresetCodes(): String {
        val sb = StringBuilder()
        for (b in BUILT_IN) {
            val code = encodeBuiltIn(b)
            val p = PresetCodec.decode(code)
            val same = p != null && completeSteps(p.steps).contentEquals(b.steps) && p.name == b.name && p.mode == b.mode &&
                (p.colorA and 0xFFFFFF) == (b.colorA and 0xFFFFFF)
            sb.append(b.name).append(if (same) " ok" else " MISMATCH").append(" (").append(code.length).append(" chars)  ")
        }
        val broken = PresetCodec.encode(PresetCodec.Preset()).replace('A', 'B')
        sb.append("| a damaged code is ").append(if (PresetCodec.decode(broken) == null) "rejected" else "ACCEPTED")
        return sb.toString()
    }

    enum class OnlyFor(private val label: String, private val details: String) : Displayable {
        ALL("All items", "Every item you hold"),
        WEAPONS("Weapons", "Swords, axes, bows and fishing rods"),
        CUSTOM("Custom list", "Only the items in the list"),
        ;

        override fun displayName(): String = label

        override fun description(): String = details
    }

    enum class RimColor(private val label: String, private val details: String) : Displayable {
        SAME("Same as glow", "The rim uses the glow color"),
        OWN("Own color", "The rim has a color of its own"),
        ;

        override fun displayName(): String = label

        override fun description(): String = details
    }

    enum class Falloff(private val label: String, private val details: String) : Displayable {
        LINEAR("Linear", "Fades evenly"),
        SMOOTH("Smooth", "Full near the item, soft at the end"),
        EXPONENTIAL("Exponential", "A long, faint tail"),
        ;

        override fun displayName(): String = label

        override fun description(): String = details
    }

    enum class TrailStyle(private val label: String, private val details: String) : Displayable {
        SMOKE("Smoke", "Soft smears that spread as they fade"),
        ECHO("Echo", "Crisp ghost copies"),
        ;

        override fun displayName(): String = label

        override fun description(): String = details
    }

    enum class PulseShape(private val label: String, private val details: String) : Displayable {
        SINE("Sine", "Breathes in and out"),
        HEARTBEAT("Heartbeat", "Two quick beats, then rest"),
        ;

        override fun displayName(): String = label

        override fun description(): String = details
    }

    enum class FlowDirection(private val label: String, private val details: String) : Displayable {
        UP("Up", "Rises like flames"),
        OUTWARD("Outward", "Streams away from the item"),
        ;

        override fun displayName(): String = label

        override fun description(): String = details
    }

    enum class Direction(private val label: String, private val details: String) : Displayable {
        EDGE("Edge", "From the outline outwards"),
        VERTICAL("Vertical", "Bottom to top"),
        HORIZONTAL("Horizontal", "Left to right"),
        DIAGONAL("Diagonal", "Bottom left to top right"),
        RADIAL("Radial", "From the item's center"),
        AROUND("Around", "Around the item (a chroma rainbow circles it)"),
        ;

        override fun displayName(): String = label

        override fun description(): String = details
    }

    enum class Blend(private val label: String, private val details: String) : Displayable {
        ADDITIVE("Additive", "Light added to the scene"),
        SCREEN("Screen", "Softer light, never harsh white"),
        ALPHA("Alpha", "Painted over: dark colors work too"),
        ;

        override fun displayName(): String = label

        override fun description(): String = details
    }

    enum class Quality(private val label: String, private val details: String) : Displayable {
        LOW("Low", "Quarter-resolution blur"),
        MEDIUM("Medium", "Half-resolution blur"),
        HIGH("High", "Full-resolution blur, 2x mask"),
        ;

        override fun displayName(): String = label

        override fun description(): String = details
    }

    internal class BuiltIn(
        val id: String,
        val name: String,
        val description: String,
        val mode: ColorSetting.Mode,
        val colorA: Int,
        val colorB: Int,
        val direction: Direction,
    ) {
        val values = HashMap<String, Double>()
        lateinit var steps: IntArray

        fun set(setting: String, value: Double): BuiltIn {
            values[setting] = value
            return this
        }
    }

    companion object {
        private const val SWING_TRAIL_TAIL_NANOS = 150_000_000L
        private const val INFO_SHOWN_NANOS = 500_000_000L
        private const val ECHO_INTERVAL = 1.0f / 45.0f
        private const val GLOW_COLOR = 0xFF7DFF9A.toInt()
        private const val RIM_COLOR = 0xFFFFFFFF.toInt()
        private const val RIM_SECOND_COLOR = 0xFFBFFFD6.toInt()
        private const val HEARTBEAT_COLOR = 0xFFFF2D4B.toInt()
        private const val HEARTBEAT_SECOND_COLOR = 0xFFFF7A8C.toInt()

        internal val BUILT_IN = GlowPresetCatalog.definitions(
            BuiltIn(
                "heartbeat", "Heartbeat", "Beats like a heart, flashes on every hit",
                ColorSetting.Mode.STATIC, HEARTBEAT_COLOR, HEARTBEAT_SECOND_COLOR, Direction.EDGE,
            ).set("rim.width", 2.5)
                .set("halo.radius", 16.0)
                .set("pulse.depth", 0.6)
                .set("pulse.speed", 1.1)
                .set("pulse.shape", PulseShape.HEARTBEAT.ordinal.toDouble())
                .set("hitFlash", 1.0),
        )

        @JvmStatic
        internal fun builtIn(id: String?): BuiltIn? = BUILT_IN.firstOrNull { it.id == id }

        @JvmStatic
        fun idOf(stack: ItemStack?): String? = ItemListSetting.idOf(stack)

        private fun above(setting: SliderSetting): BooleanSupplier = BooleanSupplier { setting.get() > setting.min }
    }
}
