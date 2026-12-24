/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.hit

import java.util.IdentityHashMap
import java.util.Locale
import java.util.function.BooleanSupplier
import java.util.function.Supplier
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sqrt
import net.minecraft.client.Minecraft
import net.minecraft.client.entity.EntityPlayerSP
import net.minecraft.entity.Entity
import net.minecraft.entity.EntityLivingBase
import net.minecraft.entity.player.EntityPlayer
import net.minecraft.util.AxisAlignedBB
import net.minecraft.util.MathHelper
import net.minecraft.util.Vec3
import xyz.zywl.visuals.core.ClientClock
import xyz.zywl.visuals.core.Core
import xyz.zywl.visuals.core.GameClock
import xyz.zywl.visuals.core.HitConfirmer
import xyz.zywl.visuals.core.PlayerFilter
import xyz.zywl.visuals.core.TestDummy
import xyz.zywl.visuals.fx.Anchor
import xyz.zywl.visuals.fx.Basis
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
import xyz.zywl.visuals.render.Silhouette
import xyz.zywl.visuals.render.Textures
import xyz.zywl.visuals.render.Vfx
import xyz.zywl.visuals.setting.BooleanSetting
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.Displayable
import xyz.zywl.visuals.setting.ModeSetting
import xyz.zywl.visuals.setting.Setting
import xyz.zywl.visuals.setting.SliderSetting

class HitEffectModule : Module("hit_effect", "Hit Effect", "An effect on the players you hit, shaped by where and how you hit them.", true) {
    private val engine = EffectEngine<HitFx>("Hit Effect")
    private val particles = FxParticles(2048)
    private val camera = Camera()
    private val frame = FxFrame()
    private val scratchBasis = Basis()
    private val rng = Rng()
    private var seedCounter = 1
    private var spawnCount = 0
    private var lastFrameNanos = 0L
    private var renderMillis = 0.0f
    private val waiting = IdentityHashMap<HitConfirmer.Attack, HitContext>()
    private val lastSpawn = HashMap<Int, Long>()
    private val lookTime = LongArray(SWIPE_SAMPLES)
    private val lookYaw = FloatArray(SWIPE_SAMPLES)
    private val lookPitch = FloatArray(SWIPE_SAMPLES)
    private var lookHead = 0
    private val tints = ArrayList<Tint>()
    private val tintPose = PoseSnapshot()
    private val tintLook = Silhouette.Look()
    private var testAt = 0L
    private val previewEngine = EffectEngine<HitFx>("Hit Effect preview")
    private val previewParticles = FxParticles(768, true)
    private val previewFrame = FxFrame()
    private var previewClock = 0.0f
    private var nextPreviewHit = 0.0f
    private var previewIndex = 0
    private var previewTint = -1.0f
    private val looks: StartingLooks = styleLooks(Supplier { getSelectedStyle().lookTargets() })
    private var frameDt = 0.0f
    private var frameNow = 0L
    private val passClock = FxPasses.Clock()

    @JvmField
    val style: ModeSetting<HitStyle>

    @JvmField
    val trigger: ModeSetting<Trigger>

    @JvmField
    val critBoost: BooleanSetting

    @JvmField
    val ignoreTeammates: BooleanSetting

    @JvmField
    val alsoOnMobs: BooleanSetting

    @JvmField
    val bodyTint: BooleanSetting

    @JvmField
    val tintColor: ColorSetting

    @JvmField
    val tintIntensity: SliderSetting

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
    val closeRange: SliderSetting

    @JvmField
    val follow: BooleanSetting

    @JvmField
    val again: ModeSetting<Again>

    @JvmField
    val maxPerTarget: SliderSetting

    @JvmField
    val keepVisible: BooleanSetting

    @JvmField
    val inWayOpacity: SliderSetting

    @JvmField
    val lighting: WorldLight

    private val styles: Array<HitStyleBase>

    init {
        style = add(ModeSetting("style", "Style", "The look of the effect.", HitStyle::class.java, HitStyle.VORTEX).style(ModeSetting.Style.CARDS).group("Style"))
        styles = Array(HitStyle.values().size) { HitStyle.values()[it].create(this) }
        for (s in styles) {
            for (setting in s.settings) {
                add(setting)
            }
        }
        val fade = BooleanSupplier { style.get().lifecycle() == Lifecycle.FADE }
        val animation = BooleanSupplier { style.get().lifecycle() == Lifecycle.ANIMATION }
        val tintOn = BooleanSupplier { bodyTint.get() }
        trigger = add(
            ModeSetting(
                "trigger",
                "Trigger",
                "Confirmed shows exactly one effect per real hit; Every Attack reacts to each click.",
                Trigger::class.java,
                Trigger.CONFIRMED,
            ).group("Trigger"),
        )
        critBoost = add(BooleanSetting("critBoost", "Critical Boost", "Critical hits (while falling) get a bigger, brighter version.", true).group("Trigger"))
        ignoreTeammates = add(BooleanSetting("ignoreTeammates", "Ignore Teammates", "No effect on players of your team or name color.", false).group("Trigger"))
        alsoOnMobs = add(BooleanSetting("alsoOnMobs", "Also On Mobs", "Mobs and armor stands too (for testing).", false).group("Trigger"))
        bodyTint = add(
            BooleanSetting("bodyTint", "Body Tint", "Flashes the target's whole body with a color for a moment. Works with every style.", false).group("Body Tint"),
        )
        tintColor = add(ColorSetting("tintColor", "Tint Color", "Color of the flash.", TINT).group<ColorSetting>("Body Tint").visibleWhen(tintOn))
        tintIntensity = add(
            SliderSetting("tintIntensity", "Tint Intensity", "How strong the flash is.", 0.1, 1.0, 0.6, 0.05).group<SliderSetting>("Body Tint").visibleWhen(tintOn),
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
        density = add(SliderSetting("density", "Density", "How many particles, pieces and sparks.", 0.25, 2.0, 1.0, 0.05).unit("x").group("Look"))
        closeRange = add(
            SliderSetting(
                "closeRange",
                "Close-Range Opacity",
                "When the target is within 1.5 blocks, effects fade to this, so they never block your view in combos.",
                0.1, 1.0, 0.6, 0.05,
            ).group("Look"),
        )
        follow = add(BooleanSetting("follow", "Follow Target", "The effect moves with the target; off, it stays where the hit happened.", true).group("Behavior"))
        again = add(
            ModeSetting("again", "When Hit Again", "A new hit while an animation still plays: another one on top, or none.", Again::class.java, Again.STACK)
                .group("Behavior"),
        )
        maxPerTarget = add(SliderSetting("maxPerTarget", "Max Per Target", "Effects at once on one target.", 1.0, 6.0, 3.0, 1.0).group("Behavior"))
        keepVisible = add(
            BooleanSetting(
                "keepVisible",
                "Keep the Target Visible",
                "The effect never hides the player you hit: solid, glass and dark parts fade while they cover their body, and dark smoke stays see-through there. " +
                    "Close-Range Opacity still applies on top.",
                true,
            ).group<BooleanSetting>("Advanced").keywords("visible", "hide", "hidden", "see", "fade", "readability", "transparent", "block view"),
        )
        inWayOpacity = add(
            SliderSetting(
                "keepVisible.opacity",
                "In-the-Way Opacity",
                "How much of a solid, glass or dark part still shows where it covers the target's body.",
                20.0, 100.0, 50.0, 5.0,
            ).unit("%").group<SliderSetting>("Advanced").visibleWhen(BooleanSupplier { keepVisible.get() }),
        )
        lighting = WorldLight("Solid materials, paper and drawn strokes", "Thorn Lash, Ink Slash, Shadow Burst, and Scribble with Pencil")
        add(lighting.match)
        add(lighting.minimum)
        add(lighting.night)
        add(
            SignatureColorsWidget.setting(object : SignatureColorsWidget.Source {
                override fun selectedSignature(): Signature = getSelectedStyle().signature()

                override fun selectedStyleName(): String = style.get().displayName()
            }),
        )
        style.addListener { restartPreview() }
        Core.instance!!.hitConfirmer.addListener(object : HitConfirmer.Listener {
            override fun onConfirmedHit(attack: HitConfirmer.Attack) {
                confirmed(attack)
            }
        })
    }

    fun getStyle(type: HitStyle): HitStyleBase = styles[type.ordinal]

    override fun startingLooks(): StartingLooks = looks

    fun getSelectedStyle(): HitStyleBase = styles[style.get().ordinal]

    override fun onAttack(attacker: EntityPlayer?, target: Entity?) {
        val mc = Minecraft.getMinecraft()
        val me = mc.thePlayer
        if (attacker !== me || me == null || target == null || target === me || !isValidTarget(mc, target)) {
            return
        }
        val now = GameClock.nanos()
        recordLook(me, now)
        val hit = measure(mc, me, target, now)
        if (trigger.get() == Trigger.EVERY_ATTACK) {
            val id = target.entityId
            val last = lastSpawn[id]
            if (last != null && now - last < EVERY_ATTACK_GAP_NANOS) {
                return
            }
            lastSpawn[id] = now
            spawn(hit, false)
            return
        }
        val attack = Core.instance!!.hitConfirmer.lastAttack()
        if (attack != null && attack.target === target) {
            waiting[attack] = hit
        }
    }

    private fun confirmed(attack: HitConfirmer.Attack) {
        if (!isEnabled || trigger.get() != Trigger.CONFIRMED) {
            return
        }
        val hit = waiting.remove(attack)
        waiting.keys.removeIf { it.targetId == attack.targetId }
        if (hit != null) {
            spawn(hit, false)
        }
    }

    private fun isValidTarget(mc: Minecraft, target: Entity): Boolean {
        if (target !is EntityLivingBase || target.isDead || target.isInvisible) {
            return false
        }
        if (target is EntityPlayer) {
            if (target.isSpectator) {
                return false
            }
            return !ignoreTeammates.get() || !PlayerFilter.isTeammate(mc, target)
        }
        return alsoOnMobs.get()
    }

    private fun measure(mc: Minecraft, me: EntityPlayerSP, target: Entity, now: Long): HitContext {
        val hit = HitContext()
        hit.target = target
        hit.targetId = target.entityId
        hit.time = now
        hit.feetX = target.posX
        hit.feetY = target.posY
        hit.feetZ = target.posZ
        hit.width = target.width
        hit.height = target.height
        val eye = me.getPositionEyes(1.0f)
        val look = me.getLook(1.0f)
        val border = target.collisionBorderSize.toDouble()
        val box = target.entityBoundingBox.expand(border, border, border)
        val over = mc.objectMouseOver
        val impact = if (over != null && over.entityHit === target && over.hitVec != null && !box.isVecInside(eye)) {
            over.hitVec
        } else {
            val m = box.calculateIntercept(eye, eye.addVector(look.xCoord * 8.0, look.yCoord * 8.0, look.zCoord * 8.0))
            if (m != null && m.hitVec != null) m.hitVec else closestPointOnBox(box, eye, look)
        }
        hit.offX = impact.xCoord - hit.feetX
        hit.offY = impact.yCoord - hit.feetY
        hit.offZ = impact.zCoord - hit.feetZ
        direction(hit, eye.xCoord, eye.yCoord, eye.zCoord, look.xCoord, look.yCoord, look.zCoord)
        swipe(hit, now, me.ticksExisted)
        hit.crit = HitMeasurer.isCrit(me, target)
        val ground = Terrain.surfaceAt(mc.theWorld, target.posX, target.posZ, target.posY, 0.3, 6.0)
        hit.groundY = if (ground.isNaN()) target.posY - 6.0 else ground
        return hit
    }

    private fun direction(hit: HitContext, ex: Double, ey: Double, ez: Double, lookX: Double, lookY: Double, lookZ: Double) {
        var dx = hit.impactX() - ex
        var dy = hit.impactY() - ey
        var dz = hit.impactZ() - ez
        var len = sqrt(dx * dx + dy * dy + dz * dz)
        if (len < 1.0E-4) {
            dx = lookX
            dy = lookY
            dz = lookZ
            len = sqrt(dx * dx + dy * dy + dz * dz)
        }
        hit.dirX = dx / len
        hit.dirY = dy / len
        hit.dirZ = dz / len
        val b = scratchBasis.set(hit.dirX, hit.dirY, hit.dirZ)
        hit.side = if (hit.offX * b.rx + hit.offZ * b.rz >= 0.0) 1 else -1
    }

    private fun recordLook(me: EntityPlayerSP, now: Long) {
        if (now - lookTime[lookHead] < SAME_SAMPLE_NANOS) {
            lookYaw[lookHead] = me.rotationYaw
            lookPitch[lookHead] = me.rotationPitch
            return
        }
        lookHead = (lookHead + 1) % SWIPE_SAMPLES
        lookTime[lookHead] = now
        lookYaw[lookHead] = me.rotationYaw
        lookPitch[lookHead] = me.rotationPitch
    }

    private fun swipe(hit: HitContext, now: Long, tick: Int) {
        val yawNow = lookYaw[lookHead]
        val pitchNow = lookPitch[lookHead]
        var dYaw = 0.0f
        var dPitch = 0.0f
        for (k in 1 until SWIPE_SAMPLES) {
            val j = (lookHead - k + SWIPE_SAMPLES) % SWIPE_SAMPLES
            if (lookTime[j] == 0L) {
                break
            }
            dYaw = MathHelper.wrapAngleTo180_float(yawNow - lookYaw[j])
            dPitch = pitchNow - lookPitch[j]
            if (now - lookTime[j] >= SWIPE_NANOS) {
                break
            }
        }
        var sx = dYaw.toDouble()
        var sy = (-dPitch).toDouble()
        var len = sqrt(sx * sx + sy * sy)
        if (len < HitMeasurer.MIN_SWIPE) {
            rng.seed(tick, hit.targetId)
            sx = if (rng.next() < 0.5f) 1.0 else -1.0
            sy = if (rng.next() < 0.5f) 0.75 else -0.75
            len = sqrt(sx * sx + sy * sy)
        }
        sx /= len
        sy /= len
        hit.screenSwipeX = sx.toFloat()
        hit.screenSwipeY = sy.toFloat()
        val b = scratchBasis.set(hit.dirX, hit.dirY, hit.dirZ)
        hit.swipeX = b.rx * sx + b.ux * sy
        hit.swipeY = b.ry * sx + b.uy * sy
        hit.swipeZ = b.rz * sx + b.uz * sy
    }

    override fun onTick() {
        val mc = Minecraft.getMinecraft()
        val now = GameClock.nanos()
        val me = mc.thePlayer
        if (me != null) {
            recordLook(me, now)
        }
        if (testAt != 0L && GameClock.millis() >= testAt && mc.currentScreen == null) {
            testAt = 0L
            playTest(mc)
        }
        if (waiting.isNotEmpty()) {
            val confirmer = Core.instance!!.hitConfirmer
            waiting.keys.removeIf { !confirmer.isPending(it) }
        }
        if (lastSpawn.size > 64) {
            lastSpawn.clear()
        }
    }

    private fun spawn(hit: HitContext, preview: Boolean) {
        val into = if (preview) previewEngine else engine
        val pool = if (preview) previewParticles else particles
        val s = getSelectedStyle()
        val lifecycle = s.lifecycle()
        if (!preview && again.get() == Again.IGNORE && into.isRunning(hit.targetId, Lifecycle.ANIMATION)) {
            return
        }
        into.setLimits(32, maxPerTarget.getInt())
        val timeScale = if (lifecycle == Lifecycle.FADE) duration.getFloat() else 1.0f / speed.getFloat()
        val crit = hit.crit && critBoost.get()
        val victim = hit.target
        val anchor = if (!preview && follow.get() && victim != null) {
            Anchor.entity(victim, hit.offX, hit.offY, hit.offZ, true, 1.0f)
        } else {
            Anchor.fixed(hit.feetX, hit.feetY, hit.feetZ, hit.offX, hit.offY, hit.offZ)
        }
        if (victim is EntityLivingBase) {
            hit.pose.capture(victim, 1.0f)
        } else if (preview) {
            hit.pose.copy(PoseSnapshot.PREVIEW_MANNEQUIN)
        }
        val seed = Rng.mix((seedCounter++ * -1640531535) xor System.nanoTime().toInt())
        val fx = HitFx(
            s, hit, anchor, s.baseSeconds() * timeScale, timeScale, seed, pool,
            size.getFloat(), opacity.getFloat(), density.getFloat(), crit, preview,
        )
        if (!preview) {
            val viewer = Minecraft.getMinecraft().renderViewEntity
            if (viewer != null && viewer.getDistanceSq(hit.impactX(), hit.impactY(), hit.impactZ()) > LOD_DISTANCE * LOD_DISTANCE) {
                fx.lod = true
            }
        }
        if (!into.add(fx)) {
            return
        }
        if (!preview) {
            spawnCount++
        }
        if (bodyTint.get()) {
            if (preview) {
                previewTint = 0.0f
            } else if (victim is EntityPlayer) {
                startTint(victim)
            }
        }
    }

    private fun startTint(e: EntityLivingBase) {
        val now = GameClock.nanos()
        val running = tints.firstOrNull { it.entity === e }
        if (running != null) {
            running.start = now
            return
        }
        tints.add(Tint(e, now))
    }

    override fun onPrepareWorld(partialTicks: Float) {
        val mc = Minecraft.getMinecraft()
        val now = GameClock.nanos()
        val dt = if (lastFrameNanos == 0L) 0.0f else min(0.1f, (now - lastFrameNanos).toFloat() / 1.0E9f)
        lastFrameNanos = now
        frameDt = dt
        frameNow = now
        val me = mc.thePlayer
        if (me != null) {
            recordLook(me, now)
        }
        val world = mc.theWorld
        engine.update(dt, partialTicks, world)
        particles.update(dt)
        for (i in tints.indices.reversed()) {
            val t = tints[i]
            if ((now - t.start).toFloat() / 1.0E9f > TINT_SECONDS || t.entity.isDead) {
                tints.removeAt(i)
            }
        }
        if (engine.list().none { it.passes() != 0 }) {
            return
        }
        val start = System.nanoTime()
        camera.captureWorld()
        fillFrame(mc, partialTicks, dt, now)
        fades()
        lighting.frame(world, partialTicks)
        val inWay = inWayOpacity.getFloat() / 100.0f
        for (i in 0 until engine.size()) {
            val fx = engine.list()[i]
            if (fx.passes() == 0) {
                continue
            }
            fx.passFrame = frame
            val level = lighting.level(world, fx.cx(), fx.cy(), fx.cz())
            fx.light = lighting.light(level)
            fx.night = lighting.night(level)
            fx.keep.set(
                camera, fx.anchor.feetX() - frame.viewX, fx.anchor.feetY() - frame.viewY, fx.anchor.feetZ() - frame.viewZ,
                fx.hit.width, fx.hit.height, keepVisible.get(), inWay, DARK_CAP,
            )
            FxPasses.submit(fx, passClock)
        }
        passClock.nanos += System.nanoTime() - start
    }

    private fun fades() {
        for (i in 0 until engine.size()) {
            val fx = engine.list()[i]
            val d = sqrt(frame.distanceSqToEye(fx.cx(), fx.cy(), fx.cz())).toFloat()
            fx.fade = Easing.lerp(closeRange.getFloat(), 1.0f, Easing.smoothstep(1.5f, 2.3f, d))
        }
    }

    override fun onRenderWorld(partialTicks: Float) {
        val mc = Minecraft.getMinecraft()
        val now = frameNow
        val passMillis = passClock.takeMillis()
        if (engine.isEmpty() && particles.isEmpty() && tints.isEmpty()) {
            return
        }
        val start = System.nanoTime()
        Textures.ensureLoaded()
        RenderState.begin()
        try {
            camera.captureModelView()
            Vfx.setCamera(camera)
            fillFrame(mc, partialTicks, frameDt, now)
            fades()
            for (i in tints.indices) {
                val t = tints[i]
                val e = t.entity
                if (e.isInvisible || e is EntityPlayer && Core.instance!!.modules.hidesPlayer(e)) {
                    continue
                }
                drawTint(tintPose.capture(e, partialTicks), (now - t.start).toFloat() / 1.0E9f, frame.viewX, frame.viewY, frame.viewZ)
            }
            engine.render(frame)
            particles.render(frame.viewX, frame.viewY, frame.viewZ)
        } finally {
            RenderState.end()
        }
        val ms = (System.nanoTime() - start).toFloat() / 1000000.0f + passMillis
        renderMillis = if (renderMillis == 0.0f) ms else renderMillis + (ms - renderMillis) * 0.05f
    }

    private fun fillFrame(mc: Minecraft, partialTicks: Float, dt: Float, now: Long) {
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
        f.world = mc.theWorld
        f.firstPerson = mc.gameSettings.thirdPersonView == 0
    }

    private fun drawTint(pose: PoseSnapshot, t: Float, offX: Double, offY: Double, offZ: Double) {
        val k = if (t < TINT_IN) t / TINT_IN else max(0.0f, 1.0f - (t - TINT_IN) / (TINT_SECONDS - TINT_IN)).toDouble().pow(1.6).toFloat()
        val strength = tintIntensity.getFloat() * k
        if (strength <= 0.003f) {
            return
        }
        tintLook.reset()
        tintLook.color = tintColor
        tintLook.fill = 0.85f * strength
        tintLook.rim = 0.7f * strength
        tintLook.inflate = 1.1f
        tintLook.rimWidth = 0.6f
        Silhouette.draw(pose, offX, offY, offZ, tintLook)
    }

    override fun onWorldChange() {
        engine.clear()
        particles.clear()
        waiting.clear()
        lastSpawn.clear()
        tints.clear()
        lastFrameNanos = 0L
    }

    override fun onDisable() {
        onWorldChange()
    }

    fun getRenderMillis(): Float = renderMillis

    fun getActiveEffectCount(): Int = engine.size()

    fun newestForTest(): HitFx? = if (engine.isEmpty()) null else engine.list()[engine.size() - 1]

    fun runningForTest(): Int = engine.size()

    fun cutShort(targetId: Int): Int {
        var n = 0
        for (i in 0 until engine.size()) {
            val fx = engine.list()[i]
            if (fx.entityId == targetId && fx.cut < 0.0f && fx.age < 0.6f) {
                fx.cut = 0.0f
                n++
            }
        }
        tints.removeIf { it.entity.entityId == targetId }
        return n
    }

    override fun hasTestAction(): Boolean = true

    override val testTooltip: String
        get() = "Closes the menu, then plays the style on the player you look at, or on your test dummy"

    override fun runTest() {
        testAt = GameClock.millis() + 250L
    }

    fun playTest(mc: Minecraft) {
        playTest(mc, false)
    }

    fun playTest(mc: Minecraft, forceCrit: Boolean) {
        val me = mc.thePlayer ?: return
        if (mc.theWorld == null) {
            return
        }
        val over = mc.objectMouseOver
        val looked = over?.entityHit
        val target = (if (looked is EntityLivingBase && !looked.isInvisible) looked else null) ?: TestDummy.get()
        if (target == null) {
            Core.chat("Look at a player, or spawn a test dummy with /zywl dummy.")
            return
        }
        val now = GameClock.nanos()
        recordLook(me, now)
        val hit = measure(mc, me, target, now)
        hit.crit = hit.crit || forceCrit
        spawn(hit, false)
    }

    fun getSpawnCount(): Int = spawnCount

    override fun getAccentColor(time: Double): Int = getSelectedStyle().color.displayColor

    override fun getOptionColor(setting: Setting?, option: Enum<*>?, time: Double): Int =
        if (setting === style && option is HitStyle) getStyle(option).color.displayColor else 0

    override fun hasPreview(): Boolean = true

    override val previewLabel: String
        get() = style.get().displayName()

    override val previewInfo: String
        get() = if (renderMillis <= 0.0f) "Hits come from changing sides" else String.format(Locale.ROOT, "%.2f ms / frame", renderMillis)

    override fun restartPreview() {
        previewEngine.clear()
        previewParticles.clear()
        previewClock = 0.0f
        nextPreviewHit = 0.25f
        previewTint = -1.0f
    }

    private fun spawnPreviewHit() {
        val k = previewIndex++ % PREVIEW_EYES.size
        val ex = PREVIEW_EYES[k][0]
        val ey = PREVIEW_EYES[k][1]
        val ez = PREVIEW_EYES[k][2]
        rng.seed(previewIndex, 77)
        val ax = rng.signed() * 0.12
        val ay = 1.2 + rng.signed() * 0.2
        val box = AxisAlignedBB(-0.4, -0.1, -0.4, 0.4, 1.9, 0.4)
        val eye = Vec3(ex, ey, ez)
        val lx = ax - ex
        val ly = ay - ey
        val lz = -ez
        val ll = sqrt(lx * lx + ly * ly + lz * lz)
        val look = Vec3(lx / ll, ly / ll, lz / ll)
        val m = box.calculateIntercept(eye, eye.addVector(look.xCoord * 8.0, look.yCoord * 8.0, look.zCoord * 8.0))
        val impact = if (m != null && m.hitVec != null) m.hitVec else closestPointOnBox(box, eye, look)
        val hit = HitContext()
        hit.targetId = -2
        hit.time = ClientClock.nanos()
        hit.offX = impact.xCoord
        hit.offY = impact.yCoord
        hit.offZ = impact.zCoord
        direction(hit, ex, ey, ez, look.xCoord, look.yCoord, look.zCoord)
        val b = scratchBasis.set(hit.dirX, hit.dirY, hit.dirZ)
        val sx = PREVIEW_SWIPES[k][0]
        val sy = PREVIEW_SWIPES[k][1]
        val sl = sqrt(sx * sx + sy * sy)
        hit.swipeX = (b.rx * sx + b.ux * sy) / sl
        hit.swipeY = (b.ry * sx + b.uy * sy) / sl
        hit.swipeZ = (b.rz * sx + b.uz * sy) / sl
        hit.crit = k == 3
        hit.groundY = 0.0
        spawn(hit, true)
    }

    override fun renderPreview(dt: Float) {
        previewClock += dt
        if (previewClock >= nextPreviewHit) {
            spawnPreviewHit()
            val s = getSelectedStyle()
            val scale = if (s.lifecycle() == Lifecycle.FADE) duration.getFloat() else 1.0f / speed.getFloat()
            nextPreviewHit = previewClock + max(1.0f, s.baseSeconds() * scale + 0.35f)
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
            if (previewTint >= 0.0f) {
                previewTint += dt
                if (previewTint > TINT_SECONDS) {
                    previewTint = -1.0f
                } else {
                    drawTint(PoseSnapshot.PREVIEW_MANNEQUIN, previewTint, 0.0, 0.0, 0.0)
                }
            }
            previewEngine.render(f)
            val inWay = inWayOpacity.getFloat() / 100.0f
            for (i in 0 until previewEngine.size()) {
                val fx = previewEngine.list()[i]
                fx.passFrame = f
                fx.light = 1.0f
                fx.night = lighting.previewNight()
                fx.keep.set(camera, 0.0, 0.0, 0.0, fx.hit.width, fx.hit.height, keepVisible.get(), inWay, DARK_CAP)
            }
            FxPasses.drawNow(previewEngine.list())
            previewParticles.render(0.0, 0.0, 0.0)
        } finally {
            RenderState.end()
        }
    }

    enum class Trigger(private val label: String, private val details: String) : Displayable {
        CONFIRMED("Confirmed Hit", "When the server confirms the damage"),
        EVERY_ATTACK("Every Attack", "On every attack that connects"),
        ;

        override fun displayName(): String = label

        override fun description(): String = details
    }

    enum class Again(private val label: String, private val details: String) : Displayable {
        STACK("Stack", "Play another one on top, up to the limit"),
        IGNORE("Ignore", "Skip hits until the animation has finished"),
        ;

        override fun displayName(): String = label

        override fun description(): String = details
    }

    private class Tint(val entity: EntityLivingBase, var start: Long)

    companion object {
        const val DARK_CAP = 0.35f
        private const val EVERY_ATTACK_GAP_NANOS = 100_000_000L
        private const val SWIPE_NANOS = 60_000_000L
        private const val SAME_SAMPLE_NANOS = 4_000_000L
        private const val SWIPE_SAMPLES = 32
        private const val TINT_SECONDS = 0.25f
        private const val TINT_IN = 0.04f
        private const val LOD_DISTANCE = 16.0
        private const val TINT = 0xFFFF3C6E.toInt()
        private val PREVIEW_EYES = arrayOf(
            doubleArrayOf(0.0, 1.62, 3.0),
            doubleArrayOf(-2.5, 1.6, 1.8),
            doubleArrayOf(2.5, 1.6, 1.8),
            doubleArrayOf(0.25, 3.3, 2.1),
            doubleArrayOf(-0.5, 0.35, 2.6),
            doubleArrayOf(1.8, 2.3, 2.3),
        )
        private val PREVIEW_SWIPES = arrayOf(
            doubleArrayOf(1.0, 0.25),
            doubleArrayOf(-1.0, 0.35),
            doubleArrayOf(0.8, -0.6),
            doubleArrayOf(0.2, -1.0),
            doubleArrayOf(-0.6, 0.8),
            doubleArrayOf(1.0, -0.4),
        )

        private fun closestPointOnBox(box: AxisAlignedBB, eye: Vec3, look: Vec3): Vec3 {
            val cx = (box.minX + box.maxX) / 2.0
            val cy = (box.minY + box.maxY) / 2.0
            val cz = (box.minZ + box.maxZ) / 2.0
            val t = max(0.0, (cx - eye.xCoord) * look.xCoord + (cy - eye.yCoord) * look.yCoord + (cz - eye.zCoord) * look.zCoord)
            val px = eye.xCoord + look.xCoord * t
            val py = eye.yCoord + look.yCoord * t
            val pz = eye.zCoord + look.zCoord * t
            return Vec3(clamp(px, box.minX, box.maxX), clamp(py, box.minY, box.maxY), clamp(pz, box.minZ, box.maxZ))
        }

        private fun clamp(v: Double, min: Double, max: Double): Double = if (v < min) min else if (v > max) max else v
    }
}
