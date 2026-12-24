/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.landing

import java.util.Locale
import java.util.function.BooleanSupplier
import java.util.function.Supplier
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt
import net.minecraft.client.Minecraft
import net.minecraft.client.entity.EntityOtherPlayerMP
import net.minecraft.entity.Entity
import net.minecraft.entity.player.EntityPlayer
import net.minecraft.init.Blocks
import net.minecraft.util.BlockPos
import net.minecraft.world.World
import xyz.zywl.visuals.core.ClientClock
import xyz.zywl.visuals.core.GameClock
import xyz.zywl.visuals.core.TestDummy
import xyz.zywl.visuals.fx.Anchor
import xyz.zywl.visuals.fx.EffectEngine
import xyz.zywl.visuals.fx.FxFrame
import xyz.zywl.visuals.fx.FxParticles
import xyz.zywl.visuals.fx.Lifecycle
import xyz.zywl.visuals.fx.Rng
import xyz.zywl.visuals.fx.Terrain
import xyz.zywl.visuals.fx.look.WorldLight
import xyz.zywl.visuals.fx.pass.FxPasses
import xyz.zywl.visuals.fx.style.Signature
import xyz.zywl.visuals.gui.widget.SignatureColorsWidget
import xyz.zywl.visuals.module.Module
import xyz.zywl.visuals.render.Camera
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.render.PoseSnapshot
import xyz.zywl.visuals.render.RenderState
import xyz.zywl.visuals.render.Textures
import xyz.zywl.visuals.render.Vfx
import xyz.zywl.visuals.setting.BooleanSetting
import xyz.zywl.visuals.setting.Displayable
import xyz.zywl.visuals.setting.ModeSetting
import xyz.zywl.visuals.setting.Setting
import xyz.zywl.visuals.setting.SliderSetting

class LandingImpactModule : Module("landing_impact", "Landing Impact", "An effect on the ground where you (or others) land or jump.", true) {
    private val engine = EffectEngine<LandingFx>("Landing Impact")
    private val particles = FxParticles(2048)
    private val camera = Camera()
    private val frame = FxFrame()
    private var lastFrameNanos = 0L
    private var renderMillis = 0.0f
    private var seedCounter = 1
    private var tickCounter = 0L
    private var testAt = 0L
    private var spawnCount = 0
    private var otherSpawnCount = 0
    private var jumpCount = 0
    private var otherJumpCount = 0
    private var lastFall = 0.0f
    private var lastScale = 0.0f
    private var lastJumpScale = 0.0f
    private var lastModelGap = 0.0
    private val me = Tracker()
    private val others = HashMap<Int, Tracker>()
    private val pending = ArrayList<Pending>()
    private val previewEngine = EffectEngine<LandingFx>("Landing Impact preview")
    private val previewParticles = FxParticles(768, true)
    private val previewFrame = FxFrame()
    private var previewClock = 0.0f
    private var previewLanded = false
    private var previewJumped = false
    private var previewForce = 0
    private val looks: StartingLooks = styleLooks(Supplier { getSelectedStyle().lookTargets() })
    private var frameDt = 0.0f
    private var frameNow = 0L
    private val passClock = FxPasses.Clock()
    private var costSum = 0.0
    private var costFrames = 0
    private var costPeak = 0.0f
    private var lastSetupMillis = 0.0f

    @JvmField
    val style: ModeSetting<LandingStyle>

    @JvmField
    val trigger: ModeSetting<Trigger>

    @JvmField
    val edgeJumps: BooleanSetting

    @JvmField
    val ignoreKnockback: BooleanSetting

    @JvmField
    val jumpStrength: SliderSetting

    @JvmField
    val sprintBoost: BooleanSetting

    @JvmField
    val jumpCooldown: SliderSetting

    @JvmField
    val showFor: ModeSetting<ShowFor>

    @JvmField
    val maxDistance: SliderSetting

    @JvmField
    val firstPerson: BooleanSetting

    @JvmField
    val minAirTime: SliderSetting

    @JvmField
    val minFallHeight: SliderSetting

    @JvmField
    val scaleWithFall: BooleanSetting

    @JvmField
    val maxScale: SliderSetting

    @JvmField
    val size: SliderSetting

    @JvmField
    val duration: SliderSetting

    @JvmField
    val speed: SliderSetting

    @JvmField
    val opacity: SliderSetting

    @JvmField
    val density: SliderSetting

    @JvmField
    val conform: BooleanSetting

    @JvmField
    val maxEffects: SliderSetting

    @JvmField
    val lighting: WorldLight

    @JvmField
    val dummyJumps: BooleanSetting

    private val styles: Array<LandingStyleBase>

    init {
        style = add(
            ModeSetting("style", "Style", "The look of the effect.", LandingStyle::class.java, LandingStyle.JUMP_CIRCLES)
                .style(ModeSetting.Style.CARDS).group("Style"),
        )
        trigger = add(
            ModeSetting(
                "trigger",
                "Trigger",
                "When the effect plays: where you land, where you jump (the moment your feet leave the ground), or both.",
                Trigger::class.java,
                Trigger.LANDING,
            ).group<ModeSetting<Trigger>>("Style").keywords("jump", "on jump", "takeoff", "when"),
        )
        styles = Array(LandingStyle.values().size) { LandingStyle.values()[it].create(this) }
        for (s in styles) {
            for (setting in s.settings) {
                add(setting)
            }
        }
        val fade = BooleanSupplier { style.get().lifecycle() == Lifecycle.FADE }
        val animation = BooleanSupplier { style.get().lifecycle() == Lifecycle.ANIMATION }
        val everyone = BooleanSupplier { showFor.get() == ShowFor.ALL_PLAYERS }
        val scaling = BooleanSupplier { scaleWithFall.get() }
        showFor = add(ModeSetting("showFor", "Show For", "Whose landings (and jumps) get an effect.", ShowFor::class.java, ShowFor.ONLY_ME).group("Who"))
        maxDistance = add(
            SliderSetting("maxDistance", "Max Distance", "Other players farther away than this get no effect.", 8.0, 64.0, 32.0, 1.0)
                .unit(" blocks").group<SliderSetting>("Who").visibleWhen(everyone),
        )
        firstPerson = add(BooleanSetting("firstPerson", "Show Mine In First Person", "Your own landings while you look through your own eyes.", true).group("Who"))
        val landings = BooleanSupplier { trigger.get().landing() }
        val jumps = BooleanSupplier { trigger.get().jump() }
        minAirTime = add(
            SliderSetting(
                "minAirTime",
                "Min Air Time",
                "Ticks in the air before a landing counts. 5 skips stairs and slabs but keeps jumps and 1-block drops.",
                1.0, 20.0, 5.0, 1.0,
            ).unit(" ticks").group<SliderSetting>("Detection").visibleWhen(landings),
        )
        minFallHeight = add(
            SliderSetting("minFallHeight", "Min Fall Height", "Only landings from at least this high.", 0.0, 10.0, 0.0, 0.25)
                .unit(" blocks").group<SliderSetting>("Detection").visibleWhen(landings),
        )
        edgeJumps = add(
            BooleanSetting(
                "edgeJumps",
                "Also When Walking Off Edges",
                "Walking off a ledge counts as a jump too (a step down a stair or slab never does). Off: only real jumps, leaving the ground moving up.",
                false,
            ).group<BooleanSetting>("Jump").visibleWhen<BooleanSetting>(jumps).keywords("ledge", "edge", "fall off"),
        )
        ignoreKnockback = add(
            BooleanSetting("ignoreKnockback", "Ignore Knockback", "No jump effect within about 150 ms of being hit (a hit can knock you into the air).", true)
                .group<BooleanSetting>("Jump").visibleWhen<BooleanSetting>(jumps).keywords("hit", "knocked", "kb"),
        )
        jumpStrength = add(
            SliderSetting("jumpStrength", "Jump Strength", "How big and strong a jump's effect is, compared with a landing's.", 10.0, 200.0, 70.0, 5.0)
                .unit("%").group<SliderSetting>("Jump").visibleWhen(jumps),
        )
        sprintBoost = add(
            BooleanSetting("sprintBoost", "Bigger When Sprint-Jumping", "A sprint-jump's effect is a quarter bigger.", true)
                .group<BooleanSetting>("Jump").visibleWhen<BooleanSetting>(jumps).keywords("sprint"),
        )
        jumpCooldown = add(
            SliderSetting(
                "jumpCooldown",
                "Cooldown",
                "The least time between two jump effects of the same player, so bunny hopping doesn't spam them.",
                0.0, 2.0, 0.3, 0.05,
            ).unit(" s").group<SliderSetting>("Jump").visibleWhen<SliderSetting>(jumps).keywords("bunny hop", "spam"),
        )
        scaleWithFall = add(
            BooleanSetting("scaleWithFall", "Scale With Fall Height", "Bigger and brighter the higher the fall (about x0.85 for a jump).", true).group("Detection"),
        )
        maxScale = add(
            SliderSetting("maxScale", "Max Scale", "The size a fall of 10 blocks or more reaches.", 1.0, 2.5, 1.6, 0.05)
                .unit("x").group<SliderSetting>("Detection").visibleWhen(scaling),
        )
        size = add(SliderSetting("size", "Size", "Scales the whole effect.", 0.5, 2.0, 1.0, 0.05).unit("x").group("Look"))
        duration = add(
            SliderSetting("duration", "Duration", "How long the effect lasts before it fades.", 0.5, 2.0, 1.0, 0.05)
                .unit("x").group<SliderSetting>("Look").visibleWhen(fade),
        )
        speed = add(
            SliderSetting("speed", "Speed", "How fast the animation plays. It always plays to the end.", 0.5, 2.0, 1.0, 0.05)
                .unit("x").group<SliderSetting>("Look").visibleWhen(animation),
        )
        opacity = add(SliderSetting("opacity", "Opacity", "How strong the effect is.", 0.1, 1.0, 1.0, 0.05).group("Look"))
        density = add(SliderSetting("density", "Density", "How many particles and pieces.", 0.25, 2.0, 1.0, 0.05).unit("x").group("Look"))
        conform = add(
            BooleanSetting("conform", "Conform To Terrain", "Ground effects bend over steps and slabs. Off: a flat plane at the landing height.", true).group("Look"),
        )
        maxEffects = add(SliderSetting("maxEffects", "Max Effects At Once", "Landing effects on screen at the same time.", 4.0, 64.0, 32.0, 1.0).group("Limits"))
        lighting = WorldLight("Solid materials, paper and drawn strokes", "Bramble Bloom, Ink Blot, Shadow Pool, and Sketch Rings with Pencil")
        add(lighting.match)
        add(lighting.minimum)
        add(lighting.night)
        add(
            SignatureColorsWidget.setting(object : SignatureColorsWidget.Source {
                override fun selectedSignature(): Signature = getSelectedStyle().signature()

                override fun selectedStyleName(): String = style.get().displayName()
            }),
        )
        dummyJumps = add(
            BooleanSetting(
                "dummyJumps",
                "Test Dummy Jumps",
                "Your test dummy (/zywl dummy) jumps every 2 seconds. Set Show For to All Players to see its effects.",
                false,
            ).group("Testing"),
        )
        dummyJumps.addListener { TestDummy.setJumping(dummyJumps.get()) }
        val restart = Runnable { restartPreview() }
        style.addListener(restart)
        trigger.addListener(restart)
    }

    fun getStyle(type: LandingStyle): LandingStyleBase = styles[type.ordinal]

    override fun startingLooks(): StartingLooks = looks

    fun getSelectedStyle(): LandingStyleBase = styles[style.get().ordinal]

    override fun onTick() {
        val mc = Minecraft.getMinecraft()
        val self = mc.thePlayer ?: return
        val world = mc.theWorld ?: return
        tickCounter++
        if (testAt != 0L && GameClock.millis() >= testAt && mc.currentScreen == null) {
            testAt = 0L
            if (trigger.get() == Trigger.JUMP) {
                playJumpTest(mc)
            } else {
                playTest(mc)
            }
        }
        track(world, self, me, true)
        if (showFor.get() == ShowFor.ALL_PLAYERS) {
            val max = maxDistance.get()
            for (i in 0 until world.playerEntities.size) {
                val p = world.playerEntities[i]
                if (p !is EntityOtherPlayerMP || p.getDistanceSqToEntity(self) > max * max) {
                    continue
                }
                val t = others.getOrPut(p.entityId) { Tracker() }
                t.seen = tickCounter
                track(world, p, t, false)
            }
            others.values.removeIf { it.seen != tickCounter }
        } else if (others.isNotEmpty()) {
            others.clear()
        }
    }

    private fun track(world: World, p: EntityPlayer, t: Tracker, self: Boolean) {
        var ground = p.onGround
        val y = if (self) p.posY else p.serverPosY.toDouble() / 32.0
        val x = if (self) p.posX else p.serverPosX.toDouble() / 32.0
        val z = if (self) p.posZ else p.serverPosZ.toDouble() / 32.0
        val spoil = p.isInWater || p.isInLava || p.isOnLadder || p.ridingEntity != null || p.isSpectator || p.capabilities.isFlying || inWeb(world, p)
        val teleported = !t.lastY.isNaN() &&
            (abs(x - t.lastX) > TELEPORT_XZ || abs(z - t.lastZ) > TELEPORT_XZ || y - t.lastY > TELEPORT_UP || t.lastY - y > TELEPORT_DOWN)
        if (t.lastY.isNaN() || teleported) {
            t.lastY = y
            t.lastX = x
            t.lastZ = z
            t.groundY = y
            t.peakY = y
            t.airTicks = 0
            t.falling = false
            t.spoiled = false
            t.takeoffWait = 0
            t.wasOnGround = ground && !teleported
            return
        }
        val moved = y - t.lastY
        if (!self) {
            if (ground) {
                t.sawGround = true
            } else if (!t.sawGround) {
                ground = resting(world, p, t, x, y, z, moved)
            }
        }
        val wasFalling = t.falling
        if (moved < -1.0E-4) {
            t.falling = true
        } else if (moved > 1.0E-4) {
            t.falling = false
        }
        trackTakeoff(world, p, t, self, ground, x, y, z, spoil)
        if (!ground) {
            if (t.wasOnGround) {
                t.airTicks = 0
                t.peakY = max(t.groundY, y)
                t.spoiled = false
            }
            t.airTicks++
            t.peakY = max(t.peakY, y)
            if (spoil) {
                t.spoiled = true
            }
            if (!self && wasFalling && abs(moved) < 1.0E-4 && t.airTicks >= 3) {
                val half = (p.width / 2.0f).toDouble()
                val surface = Terrain.standingSurface(world, x - half, z - half, x + half, z + half, y)
                if (!surface.isNaN() && abs(y - surface) < 0.05) {
                    landed(world, p, t, self, y, spoil)
                    ground = true
                }
            }
        } else if (!t.wasOnGround) {
            landed(world, p, t, self, y, spoil)
        }
        if (ground) {
            t.groundY = y
            t.falling = false
        }
        t.lastY = y
        t.lastX = x
        t.lastZ = z
        t.wasOnGround = ground
    }

    private fun trackTakeoff(world: World, p: EntityPlayer, t: Tracker, self: Boolean, ground: Boolean, x: Double, y: Double, z: Double, spoil: Boolean) {
        if (t.wasOnGround && !ground) {
            t.takeoffX = t.lastX
            t.takeoffZ = t.lastZ
            t.takeoffY = t.groundY
            t.takeoffSprint = p.isSprinting
            t.takeoffKnocked = knocked(p)
            t.takeoffSpoiled = spoil
            t.takeoffWait = KNOCKBACK_TICKS
        }
        if (t.takeoffWait <= 0) {
            return
        }
        t.takeoffSpoiled = t.takeoffSpoiled or spoil
        t.takeoffKnocked = t.takeoffKnocked or knocked(p)
        val rise = y - t.takeoffY
        if (rise > 0.05) {
            t.takeoffWait = 0
            jumped(world, p, t, self)
        } else if (rise < -0.05) {
            t.takeoffWait = 0
            if (edgeJumps.get() && !stepDown(world, p, t, x, z)) {
                jumped(world, p, t, self)
            }
        } else {
            t.takeoffWait--
        }
    }

    private fun jumped(world: World, p: EntityPlayer, t: Tracker, self: Boolean) {
        val tr = trigger.get()
        if (!tr.jump() || t.takeoffSpoiled || ignoreKnockback.get() && t.takeoffKnocked || p.isInvisible || p.isSpectator) {
            return
        }
        val now = GameClock.nanos()
        if (t.lastJumpEffect != 0L && now - t.lastJumpEffect < (jumpCooldown.get() * 1.0E9).toLong()) {
            return
        }
        if (tr == Trigger.BOTH && t.lastLandingEffect != 0L && now - t.lastLandingEffect < BUNNY_HOP_NANOS) {
            return
        }
        t.lastJumpEffect = now
        val half = (p.width / 2.0f).toDouble()
        var surface = Terrain.standingSurface(world, t.takeoffX - half, t.takeoffZ - half, t.takeoffX + half, t.takeoffZ + half, t.takeoffY)
        if (surface.isNaN()) {
            surface = t.takeoffY
        }
        val strength = jumpStrength.getFloat() / 100.0f * (if (sprintBoost.get() && t.takeoffSprint) SPRINT_BOOST else 1.0f)
        pending.add(Pending(p, self, surface, NORMAL_JUMP, now, true, strength, t.takeoffX, t.takeoffZ))
    }

    private fun landed(world: World, p: EntityPlayer, t: Tracker, self: Boolean, y: Double, spoilNow: Boolean) {
        val airTime = t.airTicks + 1
        val fall = t.peakY - y
        val rose = t.peakY > t.groundY + 0.2
        if (t.spoiled || spoilNow || p.isInvisible || p.isSpectator) {
            return
        }
        if (airTime < minAirTime.getInt() || fall < minFallHeight.get() || !rose && fall < 0.6) {
            return
        }
        val x = if (self) p.posX else p.serverPosX.toDouble() / 32.0
        val half = (p.width / 2.0f).toDouble()
        val z = if (self) p.posZ else p.serverPosZ.toDouble() / 32.0
        var surface = Terrain.standingSurface(world, x - half, z - half, x + half, z + half, y)
        if (surface.isNaN()) {
            surface = y
        }
        if (!trigger.get().landing()) {
            return
        }
        t.lastLandingEffect = GameClock.nanos()
        pending.add(Pending(p, self, surface, max(0.0, fall).toFloat(), GameClock.nanos()))
    }

    private fun fallScale(fall: Float): Float {
        if (!scaleWithFall.get()) {
            return 1.0f
        }
        val t = Easing.clamp01((fall - NORMAL_JUMP) / 8.75f)
        return 0.85f + (maxScale.getFloat() - 0.85f) * sqrt(t)
    }

    private fun spawn(land: LandingContext, preview: Boolean): Boolean {
        val started = System.nanoTime()
        val added = spawnNow(land, preview)
        if (added && !preview) {
            lastSetupMillis = (System.nanoTime() - started).toFloat() / 1000000.0f
        }
        return added
    }

    private fun spawnNow(land: LandingContext, preview: Boolean): Boolean {
        val target = if (preview) previewEngine else engine
        val pool = if (preview) previewParticles else particles
        val s = getSelectedStyle()
        target.setLimits(maxEffects.getInt(), 4)
        if (!target.hasRoom(land.playerId)) {
            return false
        }
        val timeScale = if (s.lifecycle() == Lifecycle.FADE) duration.getFloat() else 1.0f / speed.getFloat()
        land.fallScale = if (land.jump) fallScale(NORMAL_JUMP) * land.strength else fallScale(land.fallHeight)
        val k = land.fallScale
        val opacityK = min(1.0f, 0.75f + 0.18f * k)
        val seed = Rng.mix((seedCounter++ * -1640531535) xor System.nanoTime().toInt())
        val fx = LandingFx(
            s,
            land,
            Anchor.world(land.x, land.y, land.z),
            s.baseSeconds() * timeScale,
            timeScale,
            seed,
            pool,
            size.getFloat() * k,
            opacity.getFloat() * opacityK,
            density.getFloat() * max(1.0f, k),
            preview,
        )
        val mc = Minecraft.getMinecraft()
        val world = if (preview) null else mc.theWorld
        val reach = (s.reach() * fx.size).toDouble() + 0.6
        fx.ground = if (conform.get() && world != null) Terrain.HeightField.sample(world, land.x, land.y, land.z, reach, 2) else Terrain.HeightField.flat(land.y)
        if (!preview) {
            val viewer = mc.renderViewEntity
            if (farForTest || viewer != null && viewer.getDistanceSq(land.x, land.y, land.z) > LOD_DISTANCE * LOD_DISTANCE) {
                fx.lod = true
            }
        }
        return target.add(fx)
    }

    private fun context(
        world: World?,
        p: EntityPlayer,
        self: Boolean,
        surface: Double,
        fall: Float,
        pt: Float,
        atX: Double = Double.NaN,
        atZ: Double = Double.NaN,
    ): LandingContext {
        val land = LandingContext()
        land.player = p
        land.playerId = p.entityId
        land.self = self
        land.x = if (atX.isNaN()) p.lastTickPosX + (p.posX - p.lastTickPosX) * pt.toDouble() else atX
        land.z = if (atZ.isNaN()) p.lastTickPosZ + (p.posZ - p.lastTickPosZ) * pt.toDouble() else atZ
        land.y = surface
        land.fallHeight = fall
        land.pose.capture(p, pt)
        land.pose.y = surface
        land.yaw = land.pose.bodyYaw
        land.blockColor = Terrain.mapColor(world, land.x, surface, land.z, LandingContext.DEFAULT_BLOCK_COLOR)
        return land
    }

    override fun onPrepareWorld(partialTicks: Float) {
        val mc = Minecraft.getMinecraft()
        val now = GameClock.nanos()
        val dt = if (lastFrameNanos == 0L) 0.0f else min(0.1f, (now - lastFrameNanos).toFloat() / 1.0E9f)
        lastFrameNanos = now
        frameDt = dt
        frameNow = now
        val world = mc.theWorld
        for (i in pending.indices.reversed()) {
            val p = pending[i]
            val pl = p.player
            if (pl.isDead || pl.worldObj !== world) {
                pending.removeAt(i)
                continue
            }
            val drawnY = pl.lastTickPosY + (pl.posY - pl.lastTickPosY) * partialTicks.toDouble()
            val ready = if (p.jump) drawnY >= p.surface + 0.05 else drawnY <= p.surface + 0.03
            if (!ready && now - p.since <= WAIT_FOR_MODEL_NANOS) {
                continue
            }
            pending.removeAt(i)
            if (p.self && mc.gameSettings.thirdPersonView == 0 && mc.renderViewEntity === pl && !firstPerson.get()) {
                continue
            }
            val land = context(world, pl, p.self, p.surface, p.fall, partialTicks, p.x, p.z)
            land.jump = p.jump
            land.strength = p.strength
            if (!spawn(land, false)) {
                continue
            }
            if (p.jump) {
                jumpCount++
                lastJumpScale = land.fallScale
                if (!p.self) {
                    otherJumpCount++
                }
                continue
            }
            spawnCount++
            lastFall = p.fall
            lastScale = fallScale(p.fall)
            if (!p.self) {
                otherSpawnCount++
                lastModelGap = drawnY - p.surface
            }
        }
        engine.update(dt, partialTicks, world)
        particles.update(dt)
        if (engine.list().none { it.passes() != 0 }) {
            return
        }
        val start = System.nanoTime()
        camera.captureWorld()
        fillFrame(mc, partialTicks, dt, now, world)
        lighting.frame(world, partialTicks)
        for (i in 0 until engine.size()) {
            val fx = engine.list()[i]
            if (fx.passes() == 0) {
                continue
            }
            fx.passFrame = frame
            val level = lighting.level(world, fx.x(), fx.y() + 0.5, fx.z())
            fx.light = lighting.light(level)
            fx.night = lighting.night(level)
            FxPasses.submit(fx, passClock)
        }
        passClock.nanos += System.nanoTime() - start
    }

    override fun onRenderWorld(partialTicks: Float) {
        val mc = Minecraft.getMinecraft()
        val passMillis = passClock.takeMillis()
        if (engine.isEmpty() && particles.isEmpty()) {
            return
        }
        val start = System.nanoTime()
        Textures.ensureLoaded()
        RenderState.begin()
        try {
            camera.captureModelView()
            Vfx.setCamera(camera)
            val f = frame
            fillFrame(mc, partialTicks, frameDt, frameNow, mc.theWorld)
            engine.render(f)
            particles.render(f.viewX, f.viewY, f.viewZ)
        } finally {
            RenderState.end()
        }
        val ms = (System.nanoTime() - start).toFloat() / 1000000.0f + passMillis
        renderMillis = if (renderMillis == 0.0f) ms else renderMillis + (ms - renderMillis) * 0.05f
        if (!engine.isEmpty()) {
            costSum += ms.toDouble()
            costFrames++
            costPeak = max(costPeak, ms)
        }
    }

    fun resetCostForTest() {
        costSum = 0.0
        costFrames = 0
        costPeak = 0.0f
    }

    fun averageCostForTest(): Float = if (costFrames == 0) 0.0f else (costSum / costFrames.toDouble()).toFloat()

    fun peakCostForTest(): Float = costPeak

    fun getLastSetupMillis(): Float = lastSetupMillis

    fun getEffectsForTest(): List<LandingFx> = engine.list()

    fun landForTest(x: Double, y: Double, z: Double, fall: Float, jump: Boolean, strength: Float, id: Int, self: Boolean): Boolean {
        val mc = Minecraft.getMinecraft()
        val p = mc.thePlayer
        val world = mc.theWorld
        if (p == null || world == null) {
            return false
        }
        var surface = Terrain.standingSurface(world, x - 0.3, z - 0.3, x + 0.3, z + 0.3, y)
        if (surface.isNaN()) {
            surface = y
        }
        val land = context(world, p, self, surface, fall, 1.0f, x, z)
        land.playerId = id
        land.jump = jump
        land.strength = if (jump) strength else 1.0f
        return spawn(land, false)
    }

    private fun fillFrame(mc: Minecraft, partialTicks: Float, dt: Float, now: Long, world: World?) {
        val f = frame
        f.cam = camera
        val rm = mc.renderManager
        f.viewX = rm.viewerPosX
        f.viewY = rm.viewerPosY
        f.viewZ = rm.viewerPosZ
        val v: Entity? = mc.renderViewEntity ?: mc.thePlayer
        if (v != null) {
            f.eyeX = v.lastTickPosX + (v.posX - v.lastTickPosX) * partialTicks.toDouble()
            f.eyeY = v.lastTickPosY + (v.posY - v.lastTickPosY) * partialTicks.toDouble() + v.getEyeHeight().toDouble()
            f.eyeZ = v.lastTickPosZ + (v.posZ - v.lastTickPosZ) * partialTicks.toDouble()
        }
        f.partialTicks = partialTicks
        f.dt = dt
        f.now = now
        f.frameId = FxFrame.currentFrame()
        f.preview = false
        f.world = world
        f.firstPerson = mc.gameSettings.thirdPersonView == 0 && v === mc.thePlayer
    }

    override fun onWorldChange() {
        engine.clear()
        particles.clear()
        pending.clear()
        others.clear()
        me.lastY = Double.NaN
        me.wasOnGround = true
        lastFrameNanos = 0L
    }

    override fun onDisable() {
        onWorldChange()
    }

    fun getRenderMillis(): Float = renderMillis

    fun getActiveEffectCount(): Int = engine.size()

    fun getSpawnCount(): Int = spawnCount

    fun getOtherSpawnCount(): Int = otherSpawnCount

    fun getLastFall(): Float = lastFall

    fun getLastScale(): Float = lastScale

    fun getLastModelGap(): Double = lastModelGap

    fun getJumpCount(): Int = jumpCount

    fun getOtherJumpCount(): Int = otherJumpCount

    fun getLastJumpScale(): Float = lastJumpScale

    fun normalJumpScaleForTest(): Float = fallScale(NORMAL_JUMP)

    fun previewEffectsForTest(): Int = previewEngine.size()

    override fun hasTestAction(): Boolean = true

    override val testTooltip: String
        get() = "Closes the menu, then plays the style at your feet"

    override fun runTest() {
        testAt = GameClock.millis() + 250L
    }

    fun playTest(mc: Minecraft) {
        val p = mc.thePlayer
        val world = mc.theWorld
        if (p == null || world == null) {
            return
        }
        val half = (p.width / 2.0f).toDouble()
        var surface = Terrain.standingSurface(world, p.posX - half, p.posZ - half, p.posX + half, p.posZ + half, p.posY)
        if (surface.isNaN()) {
            surface = p.posY
        }
        spawn(context(world, p, true, surface, NORMAL_JUMP, 1.0f), false)
    }

    fun playJumpTest(mc: Minecraft) {
        val p = mc.thePlayer
        val world = mc.theWorld
        if (p == null || world == null) {
            return
        }
        val half = (p.width / 2.0f).toDouble()
        var surface = Terrain.standingSurface(world, p.posX - half, p.posZ - half, p.posX + half, p.posZ + half, p.posY)
        if (surface.isNaN()) {
            surface = p.posY
        }
        val land = context(world, p, true, surface, NORMAL_JUMP, 1.0f)
        land.jump = true
        land.strength = jumpStrength.getFloat() / 100.0f
        spawn(land, false)
    }

    override fun getAccentColor(time: Double): Int = getSelectedStyle().color.displayColor

    override fun getOptionColor(setting: Setting?, option: Enum<*>?, time: Double): Int =
        if (setting === style && option is LandingStyle) getStyle(option).color.displayColor else 0

    override fun hasPreview(): Boolean = true

    override val previewLabel: String
        get() = style.get().displayName()

    override val previewInfo: String?
        get() = if (renderMillis <= 0.0f) null else String.format(Locale.ROOT, "%.2f ms / frame", renderMillis)

    override fun restartPreview() {
        previewEngine.clear()
        previewParticles.clear()
        previewClock = 0.0f
        previewLanded = false
        previewJumped = false
        previewForce = 0
    }

    override val previewTests: Array<String>
        get() = arrayOf("Test landing", "Test jump")

    override fun getPreviewTestTooltip(index: Int): String =
        if (index == 0) {
            "The mannequin jumps, and the style plays where it lands"
        } else {
            "The mannequin jumps, and the style plays where it leaves the ground (at Jump Strength)"
        }

    override fun runPreviewTest(index: Int) {
        restartPreview()
        previewForce = if (index == 0) 1 else 2
        previewClock = 0.29999998f
    }

    private fun previewContext(jump: Boolean): LandingContext {
        val land = LandingContext()
        land.playerId = -2
        land.fallHeight = NORMAL_JUMP
        land.pose.copy(PoseSnapshot.PREVIEW_MANNEQUIN)
        land.pose.y = 0.0
        land.blockColor = PREVIEW_GROUND
        land.jump = jump
        land.strength = if (jump) jumpStrength.getFloat() / 100.0f else 1.0f
        return land
    }

    private fun previewCycle(): Float {
        val s = getSelectedStyle()
        val timeScale = if (s.lifecycle() == Lifecycle.FADE) duration.getFloat() else 1.0f / speed.getFloat()
        return PREVIEW_JUMP_AT + PREVIEW_AIR + max(1.0f, s.baseSeconds() * timeScale + 0.45f)
    }

    override val previewModelOffsetY: Double
        get() {
            val u = (previewClock - PREVIEW_JUMP_AT) / PREVIEW_AIR
            if (u <= 0.0f || u >= 1.0f) {
                return 0.0
            }
            return (4.0f * PREVIEW_HEIGHT).toDouble() * u.toDouble() * (1.0 - u.toDouble())
        }

    override fun renderPreview(dt: Float) {
        previewClock += dt
        if (previewClock >= previewCycle()) {
            previewClock = 0.0f
            previewLanded = false
            previewJumped = false
            previewForce = 0
        }
        val tr = trigger.get()
        val jumpFx = previewForce == 2 || previewForce == 0 && tr.jump()
        val landFx = previewForce == 1 || previewForce == 0 && tr.landing()
        if (!previewJumped && previewClock >= PREVIEW_JUMP_AT) {
            previewJumped = true
            if (jumpFx) {
                spawn(previewContext(true), true)
            }
        }
        if (!previewLanded && previewClock >= PREVIEW_JUMP_AT + PREVIEW_AIR) {
            previewLanded = true
            if (landFx) {
                spawn(previewContext(false), true)
            }
        }
        previewEngine.update(dt, 1.0f, null)
        previewParticles.update(dt)
        Textures.ensureLoaded()
        RenderState.begin()
        try {
            camera.captureModelView()
            Vfx.setCamera(camera)
            val f = previewFrame
            f.cam = camera
            f.viewZ = 0.0
            f.viewY = 0.0
            f.viewX = 0.0
            f.eyeX = camera.posX
            f.eyeY = camera.posY
            f.eyeZ = camera.posZ
            f.partialTicks = 1.0f
            f.dt = dt
            f.now = ClientClock.nanos()
            f.frameId = FxFrame.currentFrame()
            f.preview = true
            f.world = null
            f.firstPerson = false
            previewEngine.render(f)
            for (i in 0 until previewEngine.size()) {
                val fx = previewEngine.list()[i]
                fx.passFrame = f
                fx.light = 1.0f
                fx.night = lighting.previewNight()
            }
            FxPasses.drawNow(previewEngine.list())
            previewParticles.render(0.0, 0.0, 0.0)
        } finally {
            RenderState.end()
        }
    }

    enum class Trigger(private val label: String, private val details: String) : Displayable {
        LANDING("On landing", "Where you land"),
        JUMP("On jump", "Where you jump, the moment your feet leave the ground"),
        BOTH("Both", "Where you jump and where you land"),
        ;

        override fun displayName(): String = label

        override fun description(): String = details

        fun landing(): Boolean = this != JUMP

        fun jump(): Boolean = this != LANDING
    }

    enum class ShowFor(private val label: String, private val details: String) : Displayable {
        ONLY_ME("Only Me", "Just your own landings"),
        ALL_PLAYERS("All Players", "Everyone around you"),
        ;

        override fun displayName(): String = label

        override fun description(): String = details
    }

    private class Tracker {
        var wasOnGround = true
        var airTicks = 0
        var groundY = 0.0
        var peakY = 0.0
        var lastY = Double.NaN
        var lastX = 0.0
        var lastZ = 0.0
        var falling = false
        var spoiled = false
        var seen = 0L
        var takeoffWait = 0
        var takeoffX = 0.0
        var takeoffY = 0.0
        var takeoffZ = 0.0
        var takeoffSprint = false
        var takeoffKnocked = false
        var takeoffSpoiled = false
        var lastJumpEffect = 0L
        var lastLandingEffect = 0L
        var sawGround = false
    }

    private class Pending(
        val player: EntityPlayer,
        val self: Boolean,
        val surface: Double,
        val fall: Float,
        val since: Long,
        val jump: Boolean = false,
        val strength: Float = 1.0f,
        val x: Double = Double.NaN,
        val z: Double = Double.NaN,
    )

    companion object {
        private const val WAIT_FOR_MODEL_NANOS = 200000000L
        private const val LOD_DISTANCE = 16.0
        private const val NORMAL_JUMP = 1.25f
        private const val KNOCKBACK_TICKS = 3
        private const val BUNNY_HOP_NANOS = 150000000L
        private const val SPRINT_BOOST = 1.25f
        private const val TELEPORT_XZ = 4.0
        private const val TELEPORT_UP = 2.5
        private const val TELEPORT_DOWN = 8.0
        private const val PREVIEW_JUMP_AT = 0.35f
        private const val PREVIEW_AIR = 0.62f
        private const val PREVIEW_HEIGHT = 1.1f
        private const val PREVIEW_GROUND = 0xFF7FB238.toInt()

        @JvmField
        var farForTest = false

        private fun inWeb(world: World, p: EntityPlayer): Boolean {
            val feet = BlockPos(p.posX, p.posY + 0.1, p.posZ)
            return world.getBlockState(feet).block === Blocks.web || world.getBlockState(feet.up()).block === Blocks.web
        }

        private fun stepDown(world: World, p: EntityPlayer, t: Tracker, x: Double, z: Double): Boolean {
            val half = (p.width / 2.0f).toDouble()
            val below = Terrain.standingSurface(world, x - half, z - half, x + half, z + half, t.takeoffY - 0.1)
            return !below.isNaN() && below >= t.takeoffY - 0.6
        }

        private fun resting(world: World, p: EntityPlayer, t: Tracker, x: Double, y: Double, z: Double, moved: Double): Boolean {
            if (moved > 1.0E-4 && !(t.wasOnGround && moved <= 0.6)) {
                return false
            }
            val half = (p.width / 2.0f).toDouble()
            val surface = Terrain.standingSurface(world, x - half, z - half, x + half, z + half, y)
            return !surface.isNaN() && abs(y - surface) < 0.05
        }

        private fun knocked(p: EntityPlayer): Boolean = p.hurtTime > 0 && p.maxHurtTime > 0 && p.maxHurtTime - p.hurtTime <= KNOCKBACK_TICKS
    }
}
