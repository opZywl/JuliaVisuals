/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.particles

import java.io.File
import java.util.IdentityHashMap
import java.util.Locale
import java.util.function.BooleanSupplier
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import net.minecraft.client.Minecraft
import net.minecraft.enchantment.EnchantmentHelper
import net.minecraft.entity.Entity
import net.minecraft.entity.EntityLivingBase
import net.minecraft.entity.EnumCreatureAttribute
import net.minecraft.entity.SharedMonsterAttributes
import net.minecraft.entity.player.EntityPlayer
import net.minecraft.nbt.NBTTagCompound
import net.minecraft.potion.Potion
import net.minecraft.util.EnumParticleTypes
import net.minecraft.world.World
import xyz.zywl.visuals.core.ClientClock
import xyz.zywl.visuals.core.Core
import xyz.zywl.visuals.core.GameClock
import xyz.zywl.visuals.core.HitConfirmer
import xyz.zywl.visuals.core.TestDummy
import xyz.zywl.visuals.gui.widget.Widget
import xyz.zywl.visuals.module.Module
import xyz.zywl.visuals.render.OptiFineCompat
import xyz.zywl.visuals.setting.BooleanSetting
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.Displayable
import xyz.zywl.visuals.setting.ModeSetting
import xyz.zywl.visuals.setting.SliderSetting
import xyz.zywl.visuals.setting.WidgetSetting

class ParticlesModule : Module("particles", "Particles", "Your crit and sharpness particles: colors, how many, and how they look.", true) {
    internal val sprites = ParticleSprites()
    internal val renderer = ParticleRenderer(sprites)
    internal val library = ImageLibrary(File(Core.instance!!.dataDir, "particles"))
    private val recentAttacks = HashMap<Int, Long>()
    private val waiting = IdentityHashMap<HitConfirmer.Attack, Int>()
    private val imageSets = ParticleImageSets(library)
    private val notices = HashMap<String, Notice>()
    private val mixinOk = HookStatus.mixinActive()
    private var repeating = false
    private var pageSeenAt = 0L
    private var repeatTicks = 0
    private var burstCount = 0

    @JvmField
    val critColor: ModeSetting<ColorSource>

    @JvmField
    val critCustom: ColorSetting

    @JvmField
    val critRandomPoint: BooleanSetting

    @JvmField
    val sharpColor: ModeSetting<ColorSource>

    @JvmField
    val sharpCustom: ColorSetting

    @JvmField
    val sharpRandomPoint: BooleanSetting

    @JvmField
    val colorScope: ModeSetting<Scope>

    @JvmField
    val appearOn: ModeSetting<AppearOn>

    @JvmField
    val alwaysSharp: BooleanSetting

    @JvmField
    val alwaysCrit: BooleanSetting

    @JvmField
    val alwaysTargets: ModeSetting<Targets>

    @JvmField
    val critMultiplier: SliderSetting

    @JvmField
    val sharpMultiplier: SliderSetting

    @JvmField
    val multiplierScope: ModeSetting<MultiplierScope>

    @JvmField
    val replacement: ModeSetting<Replacement>

    @JvmField
    val ignoreParticleSetting: BooleanSetting

    @JvmField
    val scale: SliderSetting

    @JvmField
    val scaleApplies: ModeSetting<AppliesTo>

    @JvmField
    val pulseAmount: SliderSetting

    @JvmField
    val pulseSpeed: SliderSetting

    @JvmField
    val pulseRandom: BooleanSetting

    @JvmField
    val pulseApplies: ModeSetting<AppliesTo>

    @JvmField
    val spin: BooleanSetting

    @JvmField
    val spinSpeed: SliderSetting

    @JvmField
    val spinVariance: SliderSetting

    @JvmField
    val spinDirection: ModeSetting<SpinDirection>

    @JvmField
    val spinRandomStart: BooleanSetting

    @JvmField
    val spinApplies: ModeSetting<AppliesTo>

    @JvmField
    val flickerAmount: SliderSetting

    @JvmField
    val flickerSpeed: SliderSetting

    @JvmField
    val flickerStyle: ModeSetting<FlickerStyle>

    @JvmField
    val flickerAffects: ModeSetting<FlickerTarget>

    @JvmField
    val flickerRandom: BooleanSetting

    @JvmField
    val flickerApplies: ModeSetting<AppliesTo>

    @JvmField
    val fadeOut: SliderSetting

    @JvmField
    val fadeApplies: ModeSetting<AppliesTo>

    @JvmField
    val closeFade: SliderSetting

    @JvmField
    val closeApplies: ModeSetting<AppliesTo>

    @JvmField
    val fullbright: BooleanSetting

    @JvmField
    val fullbrightApplies: ModeSetting<AppliesTo>

    @JvmField
    val smoothFiltering: BooleanSetting

    @JvmField
    val smoothApplies: ModeSetting<AppliesTo>

    @JvmField
    val glow: BooleanSetting

    @JvmField
    val glowSize: SliderSetting

    @JvmField
    val glowIntensity: SliderSetting

    @JvmField
    val glowColorMode: ModeSetting<GlowColor>

    @JvmField
    val glowColor: ColorSetting

    @JvmField
    val glowApplies: ModeSetting<AppliesTo>

    @JvmField
    val showCrit: BooleanSetting

    @JvmField
    val critAmount: SliderSetting

    @JvmField
    val showSharp: BooleanSetting

    @JvmField
    val sharpAmount: SliderSetting

    internal val critImages: ImageAssignmentSetting

    @JvmField
    val critImageScale: SliderSetting

    internal val sharpImages: ImageAssignmentSetting

    @JvmField
    val sharpImageScale: SliderSetting

    @JvmField
    val squareMode: ModeSetting<SquareMode>

    @JvmField
    val maxSize: SliderSetting

    @JvmField
    val filtering: ModeSetting<Filtering>

    @JvmField
    val maxGlowing: SliderSetting

    init {
        val critCustomOn = BooleanSupplier { critColor.get() == ColorSource.CUSTOM }
        val sharpCustomOn = BooleanSupplier { sharpColor.get() == ColorSource.CUSTOM }
        val pulsing = BooleanSupplier { pulseAmount.get() > 0.0 }
        val spinning = BooleanSupplier { spin.get() }
        val flickering = BooleanSupplier { flickerAmount.get() > 0.0 }
        val glowing = BooleanSupplier { glow.get() }
        add(
            object : WidgetSetting("burstTest", "Burst Test", "A crit and a sharpness burst on your screen only.") {
                override fun createWidget(): Widget = BurstTestWidget(this@ParticlesModule)
            },
        )
        add(
            object : WidgetSetting("swatches", "Colors", "How each color source looks with your pack's sprites.") {
                override fun createWidget(): Widget = SwatchWidget(this@ParticlesModule)
            }.group<WidgetSetting>(GROUP_HIT),
        )
        critColor = add(
            ModeSetting("crit.color", "Crit Color", "Where crit particles get their color.", ColorSource::class.java, ColorSource.NATIVE).group(GROUP_HIT),
        )
        critCustom = add(
            ColorSetting(
                "crit.custom",
                "Crit Custom Color",
                "The color of crit particles with Custom (gradients and chroma run over each particle's life).",
                CRIT_COLOR,
            ).group<ColorSetting>(GROUP_HIT).visibleWhen(critCustomOn),
        )
        critRandomPoint = add(
            BooleanSetting(
                "crit.randomPoint",
                "Random Point on Gradient",
                "Each crit particle takes one random point of the gradient (or chroma) for its whole life.",
                false,
            ).group<BooleanSetting>(GROUP_HIT).visibleWhen(critCustomOn),
        )
        sharpColor = add(
            ModeSetting("sharp.color", "Sharpness Color", "Where sharpness particles get their color.", ColorSource::class.java, ColorSource.NATIVE)
                .group(GROUP_HIT),
        )
        sharpCustom = add(
            ColorSetting(
                "sharp.custom",
                "Sharpness Custom Color",
                "The color of sharpness particles with Custom (gradients and chroma run over each particle's life).",
                SHARP_COLOR,
            ).group<ColorSetting>(GROUP_HIT).visibleWhen(sharpCustomOn),
        )
        sharpRandomPoint = add(
            BooleanSetting(
                "sharp.randomPoint",
                "Random Point on Gradient",
                "Each sharpness particle takes one random point of the gradient (or chroma) for its whole life.",
                false,
            ).group<BooleanSetting>(GROUP_HIT).visibleWhen(sharpCustomOn),
        )
        colorScope = add(
            ModeSetting(
                "colorScope",
                "Colors Apply To",
                "Recolor every crit and sharpness particle you see, or only those of your own hits.",
                Scope::class.java,
                Scope.ALL,
            ).group(GROUP_HIT),
        )
        appearOn = add(
            ModeSetting(
                "appearOn",
                "Hit Particles Appear On",
                "Every attack (vanilla timing) or only hits the server confirmed.",
                AppearOn::class.java,
                AppearOn.EVERY_ATTACK,
            ).group(GROUP_SPAWN),
        )
        alwaysSharp = add(
            BooleanSetting(
                "alwaysSharp",
                "Always Show Sharpness",
                "Sharpness particles on your hits even without a Sharpness weapon (a fist or a plain sword too).",
                false,
            ).group(GROUP_SPAWN),
        )
        alwaysCrit = add(
            BooleanSetting(
                "alwaysCrit",
                "Always Show Criticals",
                "Crit particles on your hits even when they are not critical (standing still too). Only the particles: nothing counts as a crit.",
                false,
            ).group(GROUP_SPAWN),
        )
        alwaysTargets = add(
            ModeSetting("alwaysTargets", "Always Show On", "Which targets get the always-shown particles.", Targets::class.java, Targets.PLAYERS)
                .group<ModeSetting<Targets>>(GROUP_SPAWN).visibleWhen(BooleanSupplier { alwaysCrit.get() || alwaysSharp.get() }),
        )
        critMultiplier = add(
            SliderSetting("critMultiplier", "Crit Multiplier", "Extra crit bursts per burst (x1 = vanilla).", 1.0, 10.0, 1.0, 1.0)
                .unit("×").group(GROUP_SPAWN),
        )
        sharpMultiplier = add(
            SliderSetting("sharpMultiplier", "Sharpness Multiplier", "Extra sharpness bursts per burst (x1 = vanilla).", 1.0, 10.0, 1.0, 1.0)
                .unit("×").group(GROUP_SPAWN),
        )
        multiplierScope = add(
            ModeSetting("multiplierScope", "Multipliers Apply To", "Your hits only, or every burst you see.", MultiplierScope::class.java, MultiplierScope.MINE)
                .group<ModeSetting<MultiplierScope>>(GROUP_SPAWN)
                .visibleWhen(BooleanSupplier { critMultiplier.getInt() > 1 || sharpMultiplier.getInt() > 1 }),
        )
        replacement = add(
            ModeSetting(
                "replaceWith",
                "Replace With",
                "Another vanilla particle in place of every crit and sharpness particle.",
                Replacement::class.java,
                Replacement.NONE,
            ).style(ModeSetting.Style.CHIPS).group(GROUP_SPAWN),
        )
        ignoreParticleSetting = add(
            BooleanSetting(
                "ignoreParticleSetting",
                "Ignore Minecraft's Particles Setting",
                "Crit and sharpness particles show even with Particles set to Decreased or Minimal.",
                false,
            ).group(GROUP_SPAWN),
        )
        scale = add(
            SliderSetting("scale", "Scale", "Draw size of the particles (their motion stays vanilla).", 0.25, 4.0, 1.0, 0.05).unit("×").group(GROUP_LOOK),
        )
        scaleApplies = applies("scale.applies", "Scale", BooleanSupplier { scale.get() != 1.0 })
        pulseAmount = add(SliderSetting("pulse.amount", "Pulse", "How much the size breathes (0: off).", 0.0, 100.0, 0.0, 1.0).unit("%").group(GROUP_LOOK))
        pulseSpeed = add(
            SliderSetting("pulse.speed", "Pulse Speed", "Pulses per second.", 0.2, 8.0, 2.0, 0.1)
                .unit(" Hz").group<SliderSetting>(GROUP_LOOK).visibleWhen(pulsing),
        )
        pulseRandom = add(
            BooleanSetting("pulse.random", "Random Pulse Phase", "Each particle pulses at its own moment instead of all together.", true)
                .group<BooleanSetting>(GROUP_LOOK).visibleWhen(pulsing),
        )
        pulseApplies = applies("pulse.applies", "Pulse", pulsing)
        spin = add(BooleanSetting("spin", "Spin", "The particles turn in place, still facing you.", false).group(GROUP_LOOK))
        spinSpeed = add(
            SliderSetting("spin.speed", "Spin Speed", "Degrees per second (0: a fixed random tilt).", 0.0, 1080.0, 180.0, 5.0)
                .unit("°/s").group<SliderSetting>(GROUP_LOOK).visibleWhen(spinning),
        )
        spinVariance = add(
            SliderSetting("spin.variance", "Spin Speed Variance", "How much each particle's speed differs.", 0.0, 100.0, 30.0, 1.0)
                .unit("%").group<SliderSetting>(GROUP_LOOK).visibleWhen(spinning),
        )
        spinDirection = add(
            ModeSetting("spin.direction", "Spin Direction", "Which way they turn.", SpinDirection::class.java, SpinDirection.RANDOM)
                .group<ModeSetting<SpinDirection>>(GROUP_LOOK).visibleWhen(spinning),
        )
        spinRandomStart = add(
            BooleanSetting("spin.randomStart", "Random Start Angle", "Each particle starts at its own angle.", true)
                .group<BooleanSetting>(GROUP_LOOK).visibleWhen(spinning),
        )
        spinApplies = applies("spin.applies", "Spin", spinning)
        flickerAmount = add(
            SliderSetting("flicker.amount", "Flicker", "How strongly they flicker (0: off).", 0.0, 100.0, 0.0, 1.0).unit("%").group(GROUP_LOOK),
        )
        flickerSpeed = add(
            SliderSetting("flicker.speed", "Flicker Speed", "Flickers per second.", 1.0, 20.0, 8.0, 0.5)
                .unit(" Hz").group<SliderSetting>(GROUP_LOOK).visibleWhen(flickering),
        )
        flickerStyle = add(
            ModeSetting("flicker.style", "Flicker Style", "Smooth twinkling or a hard blink.", FlickerStyle::class.java, FlickerStyle.TWINKLE)
                .group<ModeSetting<FlickerStyle>>(GROUP_LOOK).visibleWhen(flickering),
        )
        flickerAffects = add(
            ModeSetting("flicker.affects", "Flicker Affects", "What flickers.", FlickerTarget::class.java, FlickerTarget.OPACITY)
                .group<ModeSetting<FlickerTarget>>(GROUP_LOOK).visibleWhen(flickering),
        )
        flickerRandom = add(
            BooleanSetting("flicker.random", "Random Per Particle", "Each particle flickers on its own instead of all together.", true)
                .group<BooleanSetting>(GROUP_LOOK).visibleWhen(flickering),
        )
        flickerApplies = applies("flicker.applies", "Flicker", flickering)
        fadeOut = add(
            SliderSetting(
                "fadeOut",
                "Smooth Fade-Out",
                "The last part of each particle's life fades out instead of vanishing (0: off).",
                0.0, 100.0, 0.0, 1.0,
            ).unit("% of life").group(GROUP_LOOK),
        )
        fadeApplies = applies("fadeOut.applies", "Fade-Out", BooleanSupplier { fadeOut.get() > 0.0 })
        closeFade = add(
            SliderSetting(
                "closeFade",
                "Close-Range Fade",
                "Particles this close to your camera fade out, so they never cover the screen (0: off).",
                0.0, 3.0, 0.0, 0.1,
            ).unit(" blocks").group(GROUP_LOOK),
        )
        closeApplies = applies("closeFade.applies", "Close-Range Fade", BooleanSupplier { closeFade.get() > 0.0 })
        fullbright = add(BooleanSetting("fullbright", "Fullbright", "Full brightness in the dark too (no world lighting).", false).group(GROUP_LOOK))
        fullbrightApplies = applies("fullbright.applies", "Fullbright", BooleanSupplier { fullbright.get() })
        smoothFiltering = add(
            BooleanSetting(
                "smoothFiltering",
                "Smooth Texture Filtering",
                "Soft, filtered sprites instead of hard pixels (a mipmapped copy of particles.png).",
                false,
            ).group(GROUP_LOOK),
        )
        smoothApplies = applies("smoothFiltering.applies", "Smooth Filtering", BooleanSupplier { smoothFiltering.get() })
        glow = add(
            BooleanSetting(
                "glow",
                "Particle Glow",
                "A soft, round glow behind each particle (following its size, pulse, flicker and fade). " +
                    "Glowing particles give light: the night does not darken them.",
                false,
            ).group(GROUP_GLOW),
        )
        glowSize = add(
            SliderSetting("glow.size", "Glow Size", "Size of the glow, times the particle's size.", 1.0, 6.0, 2.5, 0.1)
                .unit("×").group<SliderSetting>(GROUP_GLOW).visibleWhen(glowing),
        )
        glowIntensity = add(
            SliderSetting("glow.intensity", "Glow Intensity", "How bright the glow is.", 0.0, 2.0, 0.8, 0.05)
                .group<SliderSetting>(GROUP_GLOW).visibleWhen(glowing),
        )
        glowColorMode = add(
            ModeSetting("glow.colorMode", "Glow Color", "Where the glow gets its color.", GlowColor::class.java, GlowColor.PARTICLE)
                .group<ModeSetting<GlowColor>>(GROUP_GLOW).visibleWhen(glowing),
        )
        glowColor = add(
            ColorSetting("glow.color", "Glow Custom Color", "The glow's own color.", GLOW_COLOR)
                .group<ColorSetting>(GROUP_GLOW).visibleWhen(BooleanSupplier { glow.get() && glowColorMode.get() == GlowColor.CUSTOM }),
        )
        glowApplies = applies("glow.applies", "Glow", glowing, GROUP_GLOW)
        showCrit = add(BooleanSetting("showCrit", "Show Crits", "Crit particles appear at all.", true).group(GROUP_VISIBILITY))
        critAmount = add(
            SliderSetting("critAmount", "Crit Amount", "How many of them spawn.", 0.0, 100.0, 100.0, 1.0)
                .unit("%").group<SliderSetting>(GROUP_VISIBILITY).visibleWhen(BooleanSupplier { showCrit.get() }),
        )
        showSharp = add(BooleanSetting("showSharp", "Show Sharpness", "Sharpness particles appear at all.", true).group(GROUP_VISIBILITY))
        sharpAmount = add(
            SliderSetting("sharpAmount", "Sharpness Amount", "How many of them spawn.", 0.0, 100.0, 100.0, 1.0)
                .unit("%").group<SliderSetting>(GROUP_VISIBILITY).visibleWhen(BooleanSupplier { showSharp.get() }),
        )
        val imageSettings = ParticleLibrarySettings(this, GROUP_IMAGES) { add(it) }
        critImages = imageSettings.critImages
        critImageScale = imageSettings.critImageScale
        sharpImages = imageSettings.sharpImages
        sharpImageScale = imageSettings.sharpImageScale
        squareMode = imageSettings.squareMode
        maxSize = imageSettings.maxSize
        filtering = imageSettings.filtering
        maxGlowing = add(
            SliderSetting(
                "maxGlowing",
                "Max Glowing Per Frame",
                "More glowing particles than this: the farthest skip their glow.",
                100.0, 4000.0, 1000.0, 100.0,
            ).group(GROUP_PERFORMANCE),
        )
        imageSettings.attach(library)
        Core.instance!!.hitConfirmer.addListener(object : HitConfirmer.Listener {
            override fun onConfirmedHit(attack: HitConfirmer.Attack) {
                confirmed(attack)
            }
        })
        sprites.register()
        ParticleHooks.module = this
    }

    private fun applies(id: String, what: String, on: BooleanSupplier, group: String = GROUP_LOOK): ModeSetting<AppliesTo> = add(
        ModeSetting(id, "$what Applies To", "Which hit particles get ${what.lowercase(Locale.ROOT)}.", AppliesTo::class.java, AppliesTo.BOTH)
            .group<ModeSetting<AppliesTo>>(group).visibleWhen(on),
    )

    internal fun isActive(): Boolean = mixinOk && isEnabled

    internal fun colorSource(kind: Int): ModeSetting<ColorSource> = if (kind == ParticleTag.SHARP) sharpColor else critColor

    internal fun customColor(kind: Int): ColorSetting = if (kind == ParticleTag.SHARP) sharpCustom else critCustom

    internal fun randomPoint(kind: Int): BooleanSetting = if (kind == ParticleTag.SHARP) sharpRandomPoint else critRandomPoint

    internal fun images(kind: Int): ImageAssignmentSetting = if (kind == ParticleTag.SHARP) sharpImages else critImages

    internal fun shows(kind: Int): Boolean = (if (kind == ParticleTag.SHARP) showSharp else showCrit).get()

    internal fun amount(kind: Int): Float = (if (kind == ParticleTag.SHARP) sharpAmount else critAmount).getFloat() / 100.0f

    internal fun multiplier(kind: Int, mine: Boolean): Int {
        if (!mine && multiplierScope.get() == MultiplierScope.MINE) {
            return 1
        }
        return (if (kind == ParticleTag.SHARP) sharpMultiplier else critMultiplier).getInt()
    }

    internal fun realHitsOnly(): Boolean = appearOn.get() == AppearOn.REAL_HITS && realHitsHooked()

    internal fun attackedRecently(entity: Entity): Boolean {
        val at = recentAttacks[entity.entityId]
        return at != null && GameClock.nanos() - at < RECENT_NANOS
    }

    internal fun pickImage(kind: Int, seed: Int): Int {
        val n = images(kind).activeCount()
        if (n == 0) {
            return 0
        }
        val slot = if (n == 1) 0 else (seed ushr 1) % n
        return ParticleTag.HAS_IMAGE or (min(255, slot) shl ParticleTag.IMAGE_SHIFT)
    }

    internal fun imageSet(kind: Int): ParticleRenderer.ImageSet {
        val imageScale = if (kind == ParticleTag.SHARP) sharpImageScale else critImageScale
        return imageSets.resolve(kind, images(kind), imageScale.getFloat())
    }

    override fun onAttack(attacker: EntityPlayer?, target: Entity?) {
        val me = Minecraft.getMinecraft().thePlayer
        if (attacker !== me || target == null || !mixinOk) {
            return
        }
        recentAttacks[target.entityId] = GameClock.nanos()
        val living = target is EntityLivingBase
        val damage = me.getEntityAttribute(SharedMonsterAttributes.attackDamage).attributeValue.toFloat()
        val attribute = if (target is EntityLivingBase) target.creatureAttribute else EnumCreatureAttribute.UNDEFINED
        val bonus = EnchantmentHelper.func_152377_a(me.heldItem, attribute)
        val hurts = damage > 0.0f || bonus > 0.0f
        val vanillaCrit = hurts && me.fallDistance > 0.0f && !me.onGround && !me.isOnLadder && !me.isInWater &&
            !me.isPotionActive(Potion.blindness) && me.ridingEntity == null && living
        val vanillaSharp = hurts && bonus > 0.0f
        val eligible = if (alwaysTargets.get() == Targets.PLAYERS) target is EntityPlayer else living
        val forceCrit = alwaysCrit.get() && eligible
        val forceSharp = alwaysSharp.get() && eligible
        val crit = vanillaCrit || forceCrit
        val sharp = vanillaSharp || forceSharp
        if (realHitsOnly()) {
            val attack = Core.instance!!.hitConfirmer.lastAttack()
            if (attack != null && attack.target === target && (crit || sharp)) {
                waiting[attack] = (if (crit) ParticleTag.CRIT else 0) or (if (sharp) ParticleTag.SHARP else 0)
            }
            return
        }
        if (target === TestDummy.get()) {
            emit(target, crit, sharp)
        } else {
            emit(target, forceCrit && !vanillaCrit, forceSharp && !vanillaSharp)
        }
    }

    private fun emit(target: Entity, crit: Boolean, sharp: Boolean) {
        if (crit) {
            ParticleHooks.emitMine(target, EnumParticleTypes.CRIT)
        }
        if (sharp) {
            ParticleHooks.emitMine(target, EnumParticleTypes.CRIT_MAGIC)
        }
    }

    private fun confirmed(attack: HitConfirmer.Attack) {
        val bursts = waiting.remove(attack)
        if (bursts == null || !isEnabled || !realHitsOnly()) {
            return
        }
        val target = attack.target
        if (target.isDead || target.worldObj !== Minecraft.getMinecraft().theWorld) {
            return
        }
        emit(target, (bursts and ParticleTag.CRIT) != 0, (bursts and ParticleTag.SHARP) != 0)
    }

    override fun onTick() {
        ensureLibrary()
        val now = GameClock.nanos()
        recentAttacks.values.removeIf { now - it > FORGET_NANOS }
        if (waiting.isNotEmpty()) {
            val confirmer = Core.instance!!.hitConfirmer
            waiting.keys.removeIf { !confirmer.isPending(it) }
        }
        if (repeating) {
            if (ClientClock.millis() - pageSeenAt > PAGE_TIMEOUT_MILLIS) {
                repeating = false
            } else if (++repeatTicks >= REPEAT_TICKS) {
                repeatTicks = 0
                burst()
            }
        }
    }

    override fun onWorldChange() {
        recentAttacks.clear()
        waiting.clear()
        ParticleHooks.reset()
    }

    override fun onDisable() {
        recentAttacks.clear()
        waiting.clear()
        repeating = false
    }

    fun burst() {
        val mc = Minecraft.getMinecraft()
        val p = mc.thePlayer
        if (p == null || mc.theWorld == null || !isActive()) {
            return
        }
        val dummy = TestDummy.get()
        if (dummy != null) {
            emit(dummy, true, true)
        } else {
            val yaw = Math.toRadians((p.rotationYaw + 26.0f).toDouble())
            burstAt(mc.theWorld, p.posX - sin(yaw) * 2.4, p.posY + p.getEyeHeight().toDouble() - 0.25, p.posZ + cos(yaw) * 2.4)
        }
        burstCount++
    }

    private fun burstAt(world: World, x: Double, y: Double, z: Double) {
        val marker = BurstMarker(world)
        marker.setPosition(x, y - 0.9, z)
        emit(marker, true, true)
    }

    internal fun isRepeating(): Boolean = repeating

    internal fun setRepeating(on: Boolean) {
        repeating = on
        repeatTicks = 0
        pageSeenAt = ClientClock.millis()
    }

    internal fun pageShown() {
        pageSeenAt = ClientClock.millis()
        library.update()
    }

    override fun getAccentColor(time: Double): Int = if (critColor.get() == ColorSource.CUSTOM) critCustom.displayColor else ACCENT

    override fun hasTestAction(): Boolean = true

    override val testLabel: String
        get() = "Burst"

    override fun testClosesMenu(): Boolean = false

    override val testTooltip: String
        get() = "A crit and a sharpness burst on the test dummy, or next to you (your screen only)"

    override fun runTest() {
        burst()
    }

    override fun previewsInWorld(): Boolean = true

    override fun summary(): String {
        val chosen = replacement.get()
        return if (chosen == Replacement.NONE) "Crits & sharpness" else chosen.displayName()
    }

    override fun isGroupCollapsible(group: String?): Boolean = true

    override fun isGroupCollapsedByDefault(group: String?): Boolean = group == GROUP_PERFORMANCE

    override val previewInfo: String?
        get() {
            renderer.requestMeasuring()
            val n = renderer.getParticleCount()
            if (n == 0) {
                return null
            }
            return String.format(Locale.ROOT, "%d hit particles  ·  %d glowing  ·  %.2f ms", n, renderer.getGlowCount(), renderer.getMillis())
        }

    override val notice: Notice?
        get() {
            if (!mixinOk) {
                return cachedNotice(
                    "Particles needs Mixin, which did not load here, so this section is off. " +
                        "(Keep the mod's jar in the mods folder as it is: its manifest starts Mixin.)",
                    true,
                )
            }
            val sb = StringBuilder()
            val error = renderError
            if (error != null) {
                sb.append("Drawing the particles failed, so the section's look is off until the game restarts (").append(error).append("). ")
            }
            val off = missingParts()
            if (off.isNotEmpty()) {
                sb.append("Off here, because another mod or OptiFine changed that part of Minecraft: ")
                for (i in off.indices) {
                    sb.append(if (i == 0) "" else if (i == off.lastIndex) " and " else ", ").append(off[i])
                }
                sb.append(". ")
            }
            val missing = missingImages()
            if (missing != null) {
                sb.append(missing).append(' ')
            }
            if (OptiFineCompat.shadersActive()) {
                sb.append("A shader pack is on: it draws particles its own way, so glow and images may look different. ")
            }
            val text = sb.toString().trim { it <= ' ' }
            return if (text.isEmpty()) null else cachedNotice(text, false)
        }

    private fun missingParts(): List<String> {
        val off = ArrayList<String>()
        if (!hooked(HookStatus.SPAWN_TAIL, HookStatus.DRAW_PARTICLE, HookStatus.DRAW_START)) {
            off.add("colors and look")
        }
        if (!hooked(HookStatus.SPAWN_HEAD)) {
            off.add("Show, Amount and Replace with")
        }
        if (!hooked(HookStatus.EMIT_HEAD, HookStatus.EMITTER_SPAWN)) {
            off.add("multipliers and \"my hits\"")
        }
        if (!hooked(HookStatus.BYPASS_SETTING)) {
            off.add("ignoring the Particles setting")
        }
        if (!realHitsHooked()) {
            off.add("Real hits only")
        }
        if (!renderer.canUseBatches()) {
            off.add("custom images, smooth filtering and glow")
        }
        return off
    }

    override val loadWarning: String?
        get() {
            library.refresh()
            return missingImages()
        }

    private fun missingImages(): String? {
        if (!library.hasScanned()) {
            return null
        }
        val lines = ArrayList<String>()
        for (kind in ParticleTag.CRIT..ParticleTag.SHARP) {
            val users = if (kind == ParticleTag.CRIT) "crits" else "sharpness"
            for (name in images(kind).active()) {
                val entry = library.find(name)
                if (entry != null && entry.state != ImageLibrary.State.ERROR) {
                    continue
                }
                val problem = if (entry == null) "Missing image" else "Unusable image"
                lines.add("$problem: $name ($users use the vanilla sprite instead).")
            }
        }
        return if (lines.isEmpty()) null else lines.joinToString(" ")
    }

    fun ensureLibrary() {
        if (!library.hasScanned()) {
            library.refresh()
        }
        library.update()
    }

    fun imageTexture(name: String?): Int = if (name.isNullOrEmpty()) -1 else ParticleImageSets.readyTexture(library.find(name))

    fun imageNames(): List<String> = library.entries().filter { it.state != ImageLibrary.State.ERROR }.map { it.name }

    fun libraryVersion(): Int = library.version()

    fun libraryFolder(): File = library.getDir()

    private fun cachedNotice(text: String, blocking: Boolean): Notice = notices.getOrPut((if (blocking) "!" else "") + text) {
        if (notices.size > MAX_NOTICES) {
            notices.clear()
        }
        Notice(text, blocking)
    }

    fun getBurstCountForTest(): Int = burstCount

    fun countsForTest(): IntArray = intArrayOf(
        ParticleHooks.BURSTS[ParticleTag.CRIT],
        ParticleHooks.BURSTS[ParticleTag.SHARP],
        ParticleHooks.SPAWNED[ParticleTag.CRIT],
        ParticleHooks.SPAWNED[ParticleTag.SHARP],
        ParticleHooks.MINE_SPAWNED[ParticleTag.CRIT] + ParticleHooks.MINE_SPAWNED[ParticleTag.SHARP],
    )

    fun foreignBurstForTest(target: Entity?, sharp: Boolean) {
        Minecraft.getMinecraft().effectRenderer?.emitParticleAtEntity(target, if (sharp) EnumParticleTypes.CRIT_MAGIC else EnumParticleTypes.CRIT)
    }

    fun realHitsActiveForTest(): Boolean = realHitsOnly()

    fun burstAtForTest(x: Double, y: Double, z: Double) {
        val world = Minecraft.getMinecraft().theWorld
        if (world == null || !isActive()) {
            return
        }
        burstAt(world, x, y, z)
    }

    fun getDrawnForTest(): Int = renderer.getParticleCount()

    fun getGlowsForTest(): Int = renderer.getGlowCount()

    fun getBatchesForTest(): Int = renderer.getBatchCount()

    fun getMillisForTest(): Float = renderer.getMillis()

    fun getFrameMillisForTest(): Float = renderer.getFrameMillis()

    fun setMeasuringForTest(on: Boolean) {
        renderer.setMeasuring(on)
    }

    fun setProfilingForTest(on: Boolean) {
        renderer.setProfiling(on)
    }

    fun profileForTest(): String = renderer.profileReport() + String.format(Locale.ROOT, "; GPU %.3f ms", renderer.getGpuMillis())

    fun hooksForTest(): String = HookStatus.describe()

    fun isPlainSpriteForTest(sharp: Boolean): Boolean = sprites.isPlain(sharp)

    fun assignImagesForTest(sharp: Boolean, vararg names: String) {
        val assignment = images(if (sharp) ParticleTag.SHARP else ParticleTag.CRIT)
        assignment.reset()
        if (names.isEmpty() || names.size == 1 && names[0].isEmpty()) {
            return
        }
        assignment.setMode(if (names.size == 1) ImageAssignmentSetting.Mode.IMAGE else ImageAssignmentSetting.Mode.RANDOM)
        for (name in names) {
            assignment.click(name)
        }
    }

    fun getLibraryDirForTest(): File = library.getDir()

    fun refreshLibraryForTest() {
        library.refresh()
    }

    fun describeLibraryForTest(): String {
        library.update()
        val sb = StringBuilder()
        for (entry in library.entries()) {
            val state = when (entry.state) {
                ImageLibrary.State.READY -> entry.sizes()
                ImageLibrary.State.ERROR -> "ERROR ${entry.error}"
                ImageLibrary.State.WAITING -> "waiting"
            }
            sb.append(entry.name).append(": ").append(state).append("; ")
        }
        return sb.toString()
    }

    fun libraryReadyForTest(): Boolean {
        library.update()
        return library.entries().none { it.state == ImageLibrary.State.WAITING }
    }

    fun pickForTest() {
        ImageImport.pick(library)
    }

    fun pickingForTest(): Boolean = ImageImport.isPicking()

    fun libraryMessageForTest(): String? {
        library.update()
        return library.message()
    }

    fun deleteImageForTest(name: String?) {
        if (library.delete(name)) {
            critImages.remove(name)
            sharpImages.remove(name)
        }
    }

    enum class ColorSource(private val label: String, private val details: String) : Displayable {
        VANILLA("Vanilla", "Minecraft's tint: grey drifting to orange (sharpness: cyan)"),
        NATIVE("Native", "The sprite exactly as drawn in the texture, for its whole life"),
        CUSTOM("Custom", "A color of your own"),
        ;

        override fun displayName(): String = label

        override fun description(): String = details
    }

    enum class Scope(private val label: String, private val details: String) : Displayable {
        ALL("All I see", "Every crit and sharpness particle on your screen"),
        MINE("My hits only", "Only the particles of your own hits"),
        ;

        override fun displayName(): String = label

        override fun description(): String = details
    }

    enum class AppliesTo(private val label: String, private val details: String, internal val mask: Int) : Displayable {
        BOTH("Crits & sharpness", "Both kinds of hit particles", 6),
        CRITS("Crits", "Only critical hit particles", 2),
        SHARPNESS("Sharpness", "Only sharpness particles", 4),
        ;

        override fun displayName(): String = label

        override fun description(): String = details
    }

    enum class AppearOn(private val label: String, private val details: String) : Displayable {
        EVERY_ATTACK("Every attack", "Vanilla timing: whenever you attack"),
        REAL_HITS("Real hits only", "One burst per hit the server confirmed; none while the target cannot take damage"),
        ;

        override fun displayName(): String = label

        override fun description(): String = details
    }

    enum class Targets(private val label: String, private val details: String) : Displayable {
        PLAYERS("Players", "Only when you hit players"),
        PLAYERS_AND_MOBS("Players + mobs", "Players and every other living target"),
        ;

        override fun displayName(): String = label

        override fun description(): String = details
    }

    enum class MultiplierScope(private val label: String, private val details: String) : Displayable {
        MINE("My hits", "Only your own hits get more particles"),
        ALL("All hits I see", "Every crit and sharpness burst you see"),
        ;

        override fun displayName(): String = label

        override fun description(): String = details
    }

    enum class Replacement(
        private val label: String,
        private val details: String,
        private val type: EnumParticleTypes?,
        private val speed: Double,
    ) : Displayable {
        NONE("None", "Crits and sharpness stay themselves", null, 0.0),
        HEARTS("Hearts", "Hearts float up", EnumParticleTypes.HEART, 0.0),
        FLAMES("Flames", "Small flames drift out", EnumParticleTypes.FLAME, 0.05),
        REDSTONE("Redstone dust", "Red dust", EnumParticleTypes.REDSTONE, 0.0),
        NOTES("Notes", "Music notes in every color", EnumParticleTypes.NOTE, 0.0),
        HAPPY_VILLAGER("Happy villager", "Green sparkles", EnumParticleTypes.VILLAGER_HAPPY, 1.0),
        ANGRY_VILLAGER("Angry villager", "Angry clouds", EnumParticleTypes.VILLAGER_ANGRY, 0.0),
        WITCH_MAGIC("Witch magic", "Purple swirls", EnumParticleTypes.SPELL_WITCH, 1.0),
        SPELL("Spell", "White swirls", EnumParticleTypes.SPELL, 1.0),
        LAVA("Lava", "Popping lava drops", EnumParticleTypes.LAVA, 0.0),
        SNOWBALL("Snowball poof", "Bits of snowball", EnumParticleTypes.SNOWBALL, 0.0),
        CLOUD("Cloud", "Puffs of cloud", EnumParticleTypes.CLOUD, 0.1),
        FIREWORK_SPARK("Firework spark", "Firework sparks fly out", EnumParticleTypes.FIREWORKS_SPARK, 0.15),
        PORTAL("Portal", "Portal specks pulled into the hit", EnumParticleTypes.PORTAL, 0.8),
        ;

        internal fun particleId(): Int = type!!.particleID

        internal fun speedX(v: Double): Double = if (this == NOTES) ParticleHooks.nextFloat().toDouble() else v * speed

        internal fun speedY(v: Double): Double = if (this == NOTES) 0.0 else v * speed

        internal fun speedZ(v: Double): Double = if (this == NOTES) 0.0 else v * speed

        override fun displayName(): String = label

        override fun description(): String = details
    }

    enum class SpinDirection(private val label: String, private val details: String) : Displayable {
        RANDOM("Random", "Each particle picks a direction"),
        CLOCKWISE("Clockwise", "All turn clockwise"),
        COUNTER_CLOCKWISE("Counter-clockwise", "All turn counter-clockwise"),
        ;

        override fun displayName(): String = label

        override fun description(): String = details
    }

    enum class FlickerStyle(private val label: String, private val details: String) : Displayable {
        TWINKLE("Twinkle", "Smooth, random wavering"),
        STROBE("Strobe", "Hard on / off blinking"),
        ;

        override fun displayName(): String = label

        override fun description(): String = details
    }

    enum class FlickerTarget(private val label: String, private val details: String) : Displayable {
        OPACITY("Opacity", "The particles fade in and out"),
        BRIGHTNESS("Brightness", "The particles dim and brighten"),
        ;

        override fun displayName(): String = label

        override fun description(): String = details
    }

    enum class GlowColor(private val label: String, private val details: String) : Displayable {
        PARTICLE("Particle color", "The sprite's average color times its tint"),
        CUSTOM("Custom", "A color of your own"),
        ;

        override fun displayName(): String = label

        override fun description(): String = details
    }

    enum class SquareMode(private val label: String, private val details: String) : Displayable {
        STRETCH("Stretch", "To a square as wide as the longer side (300×200 becomes 300×300, nothing cut)"),
        FIT("Fit", "The whole image, padded with transparency"),
        CROP("Crop center", "The middle square of the image"),
        ;

        override fun displayName(): String = label

        override fun description(): String = details
    }

    enum class Filtering(private val label: String, private val details: String) : Displayable {
        AUTO("Auto", "Pixel for images of 64 px or less, Smooth for bigger ones"),
        SMOOTH("Smooth", "Linear filtering with mipmaps"),
        PIXEL("Pixel", "Nearest: crisp pixels"),
        ;

        override fun displayName(): String = label

        override fun description(): String = details
    }

    private class BurstMarker(world: World) : Entity(world) {
        init {
            setSize(0.6f, 1.8f)
        }

        override fun entityInit() {
        }

        override fun readEntityFromNBT(tag: NBTTagCompound?) {
        }

        override fun writeEntityToNBT(tag: NBTTagCompound?) {
        }
    }

    companion object {
        private const val GROUP_HIT = "Hit Particles"
        private const val GROUP_SPAWN = "Always Show & Multipliers"
        private const val GROUP_LOOK = "Look"
        private const val GROUP_GLOW = "Glow"
        private const val GROUP_VISIBILITY = "Visibility"
        private const val GROUP_IMAGES = "Custom Images"
        private const val GROUP_PERFORMANCE = "Performance"
        private const val RECENT_NANOS = 500_000_000L
        private const val FORGET_NANOS = 2_000_000_000L
        private const val PAGE_TIMEOUT_MILLIS = 500L
        private const val REPEAT_TICKS = 20
        private const val MAX_NOTICES = 32
        private const val CRIT_COLOR = 0xFFFFB347.toInt()
        private const val SHARP_COLOR = 0xFF4DE8FF.toInt()
        private const val GLOW_COLOR = 0xFFFFD27A.toInt()
        private const val ACCENT = 0xFFFFB84D.toInt()

        @Volatile
        private var renderError: String? = null

        internal fun reportRenderError(e: Throwable) {
            if (renderError == null) {
                renderError = e.toString()
                Core.LOG.error("Particles: drawing failed and is off until the game restarts", e)
            }
        }

        private fun hooked(vararg hooks: String): Boolean = hooks.all { HookStatus.has(it) }

        private fun realHitsHooked(): Boolean =
            hooked(HookStatus.CRIT_PREDICTION, HookStatus.SHARP_PREDICTION, HookStatus.CRIT_PACKET, HookStatus.EMIT_HEAD)
    }
}
