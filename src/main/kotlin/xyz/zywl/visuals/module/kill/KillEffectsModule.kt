/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.kill

import java.util.Locale
import java.util.function.BooleanSupplier
import java.util.function.Supplier
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import net.minecraft.client.Minecraft
import net.minecraft.client.entity.AbstractClientPlayer
import net.minecraft.client.gui.ScaledResolution
import net.minecraft.client.renderer.GlStateManager
import net.minecraft.client.renderer.Tessellator
import net.minecraft.client.renderer.vertex.DefaultVertexFormats
import net.minecraft.entity.Entity
import net.minecraft.entity.EntityLivingBase
import net.minecraft.entity.player.EntityPlayer
import net.minecraft.util.ResourceLocation
import org.lwjgl.opengl.GL11
import xyz.zywl.visuals.core.ClientClock
import xyz.zywl.visuals.core.Core
import xyz.zywl.visuals.core.GameClock
import xyz.zywl.visuals.core.TestDummy
import xyz.zywl.visuals.fx.EffectEngine
import xyz.zywl.visuals.fx.FxFrame
import xyz.zywl.visuals.fx.FxParticles
import xyz.zywl.visuals.fx.Rng
import xyz.zywl.visuals.fx.Terrain
import xyz.zywl.visuals.fx.look.WorldLight
import xyz.zywl.visuals.fx.pass.FxPasses
import xyz.zywl.visuals.fx.style.Signature
import xyz.zywl.visuals.gui.widget.SignatureColorsWidget
import xyz.zywl.visuals.module.Module
import xyz.zywl.visuals.module.hit.HitContext
import xyz.zywl.visuals.module.hit.HitEffectModule
import xyz.zywl.visuals.module.misc.skins.SkinHooks
import xyz.zywl.visuals.module.particles.LibraryImageSetting
import xyz.zywl.visuals.render.BodyProxy
import xyz.zywl.visuals.render.Camera
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.render.RenderState
import xyz.zywl.visuals.render.SkinSampler
import xyz.zywl.visuals.render.Textures
import xyz.zywl.visuals.render.Vfx
import xyz.zywl.visuals.setting.BooleanSetting
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.Displayable
import xyz.zywl.visuals.setting.ModeSetting
import xyz.zywl.visuals.setting.Setting
import xyz.zywl.visuals.setting.SliderSetting

class KillEffectsModule : Module("kill_effects", "Kill Effects", "An effect when you kill a player, played on a copy of their body.", true) {
    private val engine = EffectEngine<KillFx>("Kill Effects")
    private val particles = FxParticles(6144)
    private val camera = Camera()
    private val previewCamera = Camera()
    private val frame = FxFrame()
    private val rng = Rng()
    private var seedCounter = 1
    private var lastFrameNanos = 0L
    private var renderMillis = 0.0f
    private val hidden = ArrayList<Hide>()
    private val markers = ArrayList<Marker>()
    private var pulseAge = -1.0f
    private var pulseColor = 0
    private var streak = 0
    private var lastKillNanos = 0L
    private val skinQueue = ArrayList<ResourceLocation>()
    private var testAt = 0L
    private var dummyKillAt = 0L
    private var dummyKillCrit = false
    private var kills = 0
    private var lastKill: KillContext? = null
    private var lastSetupMillis = 0.0f
    private var hiddenFrames = 0
    private val previewEngine = EffectEngine<KillFx>("Kill Effects preview")
    private val previewParticles = FxParticles(2048, true)
    private val previewFrame = FxFrame()
    private val previewBody = BodyProxy.Snapshot()
    private val previewParts = BodyProxy.newParts()
    private val previewLook = BodyProxy.Look()
    private var previewClock = 0.0f
    private var previewNext = 0.8f
    private var previewStand = 0.0f
    private var previewIndex = 0
    private val looks: StartingLooks = styleLooks(Supplier { getSelectedStyle().lookTargets() })
    private var frameDt = 0.0f
    private var frameNow = 0L
    private val passClock = FxPasses.Clock()
    private var costSum = 0.0
    private var costFrames = 0
    private var costPeak = 0.0f
    private var lastPulseNanos = 0L
    private var warmFrames = 0
    private var warmIndex = 0
    private val warmParticles = FxParticles(512)
    private var pulseFrames = 0
    private var focusX = 0.0
    private var focusZ = 0.0
    private val focus = DoubleArray(2)

    @JvmField
    val style: ModeSetting<KillStyle>

    @JvmField
    val randomStyle: BooleanSetting

    internal val randomSet: StyleSetSetting

    @JvmField
    val showFor: ModeSetting<ShowFor>

    @JvmField
    val credit: SliderSetting

    @JvmField
    val detectDeath: BooleanSetting

    @JvmField
    val detectChat: BooleanSetting

    internal val chatPatterns: KillPatternSetting

    @JvmField
    val detectVanish: BooleanSetting

    @JvmField
    val vanishHealth: SliderSetting

    @JvmField
    val size: SliderSetting

    @JvmField
    val speed: SliderSetting

    @JvmField
    val intensity: SliderSetting

    @JvmField
    val opacity: SliderSetting

    @JvmField
    val glow: BooleanSetting

    @JvmField
    val glowIntensity: SliderSetting

    @JvmField
    val critBoost: BooleanSetting

    @JvmField
    val particleStyle: ModeSetting<ParticleStyle>

    @JvmField
    val showArmor: BooleanSetting

    @JvmField
    val showItem: BooleanSetting

    @JvmField
    val showCape: BooleanSetting

    @JvmField
    val bodyEnd: ModeSetting<BodyEnd>

    @JvmField
    val linger: SliderSetting

    @JvmField
    val replaceHit: BooleanSetting

    @JvmField
    val marker: BooleanSetting

    @JvmField
    val markerIcon: ModeSetting<MarkerIcon>

    @JvmField
    val markerImage: LibraryImageSetting

    @JvmField
    val markerColor: ColorSetting

    @JvmField
    val islandNotice: BooleanSetting

    @JvmField
    val slowmo: BooleanSetting

    @JvmField
    val pulse: BooleanSetting

    @JvmField
    val maxEffects: SliderSetting

    @JvmField
    val testCrit: BooleanSetting

    @JvmField
    val lighting: WorldLight

    private val styles: Array<KillStyleBase>
    private val detector: KillDetector

    init {
        style = add(ModeSetting("style", "Style", "The look of the effect.", KillStyle::class.java, KillStyle.RAGDOLL).style(ModeSetting.Style.CARDS).group("Style"))
        val types = KillStyle.values()
        styles = Array(types.size) { i ->
            types[i].create(this).also { s ->
                for (setting in s.settings) {
                    add(setting)
                }
            }
        }
        val random = BooleanSupplier { randomStyle.get() }
        val chatOn = BooleanSupplier { detectChat.get() }
        val vanishOn = BooleanSupplier { detectVanish.get() }
        val glowOn = BooleanSupplier { glow.get() }
        val markerOn = BooleanSupplier { marker.get() }
        val customMarker = BooleanSupplier { marker.get() && markerIcon.get() == MarkerIcon.CUSTOM }
        randomStyle = add(BooleanSetting("randomStyle", "Random Style Each Kill", "Every kill picks one of the styles below at random.", false).group("Random Style"))
        randomSet = add(
            StyleSetSetting("randomSet", "Pick From", "The styles a kill may pick. Click one to put it in or take it out.")
                .group<StyleSetSetting>("Random Style").visibleWhen(random),
        )
        showFor = add(ModeSetting("showFor", "Show For", "Whose deaths get an effect.", ShowFor::class.java, ShowFor.MY_KILLS).group("Detection"))
        credit = add(
            SliderSetting("credit", "Credit Window", "A death counts as your kill when you hit that player within this time before it.", 2.0, 20.0, 8.0, 1.0)
                .unit(" s").group("Detection"),
        )
        detectDeath = add(BooleanSetting("detectDeath", "Death Status", "The server marks the player dead (vanilla servers).", true).group("Detection"))
        detectChat = add(
            BooleanSetting("detectChat", "Chat Messages", "A kill message in chat names the victim and you (servers that respawn players at once).", true)
                .group("Detection"),
        )
        chatPatterns = add(
            KillPatternSetting(
                "chatPatterns",
                "Kill Messages",
                "Chat messages that mean you killed someone. {victim} is the player who died, {me} is you, * is any text.",
                *DEFAULT_PATTERNS,
            ).group<KillPatternSetting>("Detection").visibleWhen(chatOn),
        )
        detectVanish = add(
            BooleanSetting(
                "detectVanish",
                "Vanished At Low Health",
                "The player you were fighting disappears within a second of your hit while low on health.",
                true,
            ).group("Detection"),
        )
        vanishHealth = add(
            SliderSetting(
                "vanishHealth",
                "Low Health",
                "At or below this many hearts, vanishing counts as a kill. At full health it is only a teleport.",
                0.5, 10.0, 4.0, 0.5,
            ).unit(" hearts").group<SliderSetting>("Detection").visibleWhen(vanishOn),
        )
        size = add(SliderSetting("size", "Size", "Scales the whole effect.", 0.5, 2.0, 1.0, 0.05).unit("x").group("Look"))
        speed = add(SliderSetting("speed", "Speed", "How fast the animation plays. It always plays to the end.", 0.5, 2.0, 1.0, 0.05).unit("x").group("Look"))
        intensity = add(SliderSetting("intensity", "Intensity", "How many particles, pieces and specks.", 0.25, 2.0, 1.0, 0.05).unit("x").group("Look"))
        opacity = add(SliderSetting("opacity", "Opacity", "How strong the effect is.", 0.1, 1.0, 1.0, 0.05).group("Look"))
        glow = add(BooleanSetting("glow", "Glow", "Soft light around the bright parts.", true).group("Look"))
        glowIntensity = add(
            SliderSetting("glowIntensity", "Glow Strength", "How bright the glow is.", 0.1, 2.0, 1.0, 0.05)
                .unit("x").group<SliderSetting>("Look").visibleWhen(glowOn),
        )
        critBoost = add(
            BooleanSetting("critBoost", "Critical Boost", "A critical killing blow (while falling) plays a bigger, stronger version.", true).group("Look"),
        )
        val goreStyles = BooleanSupplier { randomStyle.get() || !style.get().isNew() }
        val leavesBody = BooleanSupplier { randomStyle.get() || !style.get().isNew() || getSelectedStyle().leavesBody() }
        particleStyle = add(
            ModeSetting(
                "particleStyle",
                "Particle Style",
                "For the gorier styles: sparks and cubes in the effect color, or classic red.",
                ParticleStyle::class.java,
                ParticleStyle.STYLIZED,
            ).group<ModeSetting<ParticleStyle>>("Look").visibleWhen(goreStyles),
        )
        showArmor = add(BooleanSetting("showArmor", "Armor", "The copy wears the victim's armor.", true).group("Body"))
        showItem = add(BooleanSetting("showItem", "Held Item", "The copy holds the victim's item.", true).group("Body"))
        showCape = add(BooleanSetting("showCape", "Cape", "The copy wears the victim's cape.", true).group("Body"))
        bodyEnd = add(
            ModeSetting("bodyEnd", "Body End", "For styles that leave a body: how it goes after Linger.", BodyEnd::class.java, BodyEnd.FADE)
                .group<ModeSetting<BodyEnd>>("Body").visibleWhen(leavesBody),
        )
        linger = add(
            SliderSetting("linger", "Linger", "How long a body stays before it goes.", 0.0, 10.0, 3.0, 0.5)
                .unit(" s").group<SliderSetting>("Body").visibleWhen(leavesBody),
        )
        replaceHit = add(
            BooleanSetting(
                "replaceHit",
                "Replace Hit Effect On The Killing Blow",
                "When the kill follows your hit at once, that hit's effect fades out quickly so the kill plays alone.",
                true,
            ).group("Body"),
        )
        marker = add(
            BooleanSetting("marker", "Kill Marker", "An icon pops up over the death spot, floats up and fades.", true)
                .group<BooleanSetting>("Add-ons").keywords("skull", "icon", "hitmarker"),
        )
        markerIcon = add(
            ModeSetting("markerIcon", "Marker Icon", "The marker's icon.", MarkerIcon::class.java, MarkerIcon.SKULL)
                .group<ModeSetting<MarkerIcon>>("Add-ons").visibleWhen(markerOn),
        )
        markerImage = add(
            LibraryImageSetting("markerImage", "Marker Image", "The image (from Particles › Custom Images).")
                .group<LibraryImageSetting>("Add-ons").visibleWhen(customMarker),
        )
        markerColor = add(ColorSetting("markerColor", "Marker Color", "Color of the marker.", MARKER_COLOR).group<ColorSetting>("Add-ons").visibleWhen(markerOn))
        islandNotice = add(
            BooleanSetting(
                "islandNotice",
                "Island Notification",
                "The WaterMark island shows the name of the player you killed, with a streak (×3) when kills chain within 10 s.",
                true,
            ).group<BooleanSetting>("Add-ons").keywords("watermark", "killstreak", "streak"),
        )
        slowmo = add(
            BooleanSetting(
                "slowmo",
                "Slow-Mo Start",
                "The effect's first 0.3 s plays slowed down, for impact. Only the effect slows, never the game.",
                true,
            ).group<BooleanSetting>("Add-ons").keywords("slow motion", "slowmotion"),
        )
        pulse = add(
            BooleanSetting(
                "pulse",
                "Screen Pulse",
                "A short, subtle flash at the screen's edges in the effect color. Off while Settings › Reduce Flashing is on.",
                false,
            ).group<BooleanSetting>("Add-ons").keywords("vignette", "flash"),
        )
        maxEffects = add(
            SliderSetting(
                "maxEffects",
                "Max Effects At Once",
                "Kill effects playing at the same time; more kills wait for none (they get no effect). Past 32 blocks a simpler version plays.",
                1.0, 8.0, 4.0, 1.0,
            ).group<SliderSetting>("Performance").keywords("limit", "fps"),
        )
        testCrit = add(BooleanSetting("testCrit", "Test As Critical Hit", "Test kill plays the critical-hit version.", false).group("Testing"))
        lighting = WorldLight("Solid materials, paper, drawn strokes and the body copies' looks", "Overgrowth, Ink Wash, Consumed, and Erased with Pencil")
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
        detector = KillDetector(this)
    }

    fun getStyle(type: KillStyle): KillStyleBase = styles[type.ordinal]

    override fun startingLooks(): StartingLooks = looks

    fun getSelectedStyle(): KillStyleBase = styles[style.get().ordinal]

    override fun onAttack(attacker: EntityPlayer?, target: Entity?) {
        val mc = Minecraft.getMinecraft()
        val me = mc.thePlayer
        if (attacker === me && me != null && target != null) {
            detector.onAttack(mc, me, target)
        }
    }

    override fun onChat(text: String?) {
        detector.onChat(Minecraft.getMinecraft(), text)
    }

    override fun onTick() {
        val mc = Minecraft.getMinecraft()
        val nowMs = GameClock.millis()
        if (testAt != 0L && nowMs >= testAt && mc.currentScreen == null) {
            testAt = 0L
            testKill(mc, testCrit.get())
        }
        if (dummyKillAt != 0L && nowMs >= dummyKillAt) {
            dummyKillAt = 0L
            killDummy(mc, dummyKillCrit)
        }
        detector.tick(mc)
        val now = GameClock.nanos()
        hidden.removeAll { now > it.until }
    }

    internal fun onKill(ctx: KillContext, victim: EntityPlayer?) {
        if (ctx.mine) {
            var i = 0
            while (i < KILL_LISTENERS.size) {
                try {
                    KILL_LISTENERS[i].onMyKill(ctx)
                } catch (e: LinkageError) {
                    Core.LOG.error("A kill listener failed", e)
                } catch (e: RuntimeException) {
                    Core.LOG.error("A kill listener failed", e)
                }
                i++
            }
        }
        val start = System.nanoTime()
        val mc = Minecraft.getMinecraft()
        val fx = startEffect(ctx, false) ?: return
        kills++
        lastKill = ctx
        if (victim != null && victim.health <= 0.0f) {
            hide(victim, fx)
        }
        if (replaceHit.get() && ctx.hitTime != 0L && ctx.time - ctx.hitTime <= REPLACE_HIT_NANOS) {
            val hit = Core.instance!!.modules.get("hit_effect")
            if (hit is HitEffectModule && hit.isEnabled) {
                hit.cutShort(ctx.body.entityId)
            }
        }
        val color = fx.style.color.getColor(0.5f) or OPAQUE
        if (marker.get()) {
            addMarker(ctx)
        }
        if (ctx.mine) {
            streak = if (ctx.time - lastKillNanos <= STREAK_NANOS && lastKillNanos != 0L) streak + 1 else 1
            lastKillNanos = ctx.time
            if (islandNotice.get()) {
                val wm = Core.instance!!.waterMark
                wm?.postKill(ctx.victimName + (if (streak > 1) "  ×$streak" else ""), streak)
            }
            if (pulse.get() && !Core.instance!!.isReduceFlashing && !fx.lod) {
                pulseAge = 0.0f
                pulseColor = color
            }
        }
        lastSetupMillis = (System.nanoTime() - start).toFloat() / 1000000.0f
        if (mc.gameSettings.showDebugInfo && lastSetupMillis > 2.0f) {
            Core.LOG.debug("Kill effect setup took {} ms", lastSetupMillis)
        }
    }

    private fun startEffect(ctx: KillContext, preview: Boolean): KillFx? {
        val target = if (preview) previewEngine else engine
        target.setLimits(if (preview) 1 else maxEffects.getInt(), 2)
        if (!target.hasRoom(ctx.body.entityId)) {
            detector.lastSkip = ctx.victimName + ": max effects at once reached"
            return null
        }
        var type = style.get()
        if (randomStyle.get() && !preview) {
            type = pickRandom(type)
        }
        val s = styles[type.ordinal]
        val seed = Rng.mix((seedCounter++ * -1640531535) xor ctx.time.toInt())
        val fx = KillFx(s, ctx, seed, if (preview) previewParticles else particles, this, preview)
        if (!preview) {
            val viewer = Minecraft.getMinecraft().renderViewEntity
            fx.lod = viewer != null && viewer.getDistanceSq(ctx.feetX, ctx.feetY, ctx.feetZ) > LOD_DISTANCE * LOD_DISTANCE
        }
        return if (target.add(fx)) fx else null
    }

    private fun pickRandom(fallback: KillStyle): KillStyle {
        val all = KillStyle.values()
        val n = all.count { randomSet.includes(it) }
        if (n == 0) {
            return fallback
        }
        rng.seed(seedCounter * 31, System.nanoTime().toInt())
        var pick = min(n - 1, (rng.next() * n).toInt())
        for (s in all) {
            if (!randomSet.includes(s) || pick-- != 0) {
                continue
            }
            return s
        }
        return fallback
    }

    private fun hide(victim: EntityPlayer, fx: KillFx) {
        val until = GameClock.nanos() + ((fx.realSeconds() + 0.5f) * 1.0E9).toLong()
        hidden.removeAll { it.entityId == victim.entityId }
        hidden.add(Hide(victim.entityId, victim.posX, victim.posY, victim.posZ, until))
    }

    private fun hideOf(entityId: Int): Hide? = hidden.firstOrNull { it.entityId == entityId }

    override fun hidesPlayer(player: EntityPlayer?): Boolean {
        if (hidden.isEmpty() || Minecraft.getMinecraft().gameSettings.hideGUI) {
            return false
        }
        val p = player ?: return false
        val h = hideOf(p.entityId) ?: return false
        val dx = p.posX - h.x
        val dy = p.posY - h.y
        val dz = p.posZ - h.z
        val alive = p.health > 0.0f && p.deathTime == 0
        if (alive || dx * dx + dy * dy + dz * dz > HIDE_RADIUS * HIDE_RADIUS || GameClock.nanos() > h.until) {
            hidden.remove(h)
            return false
        }
        hiddenFrames++
        return true
    }

    fun skipsPoof(e: EntityLivingBase?): Boolean {
        if (!isEnabled || hidden.isEmpty() || e !is EntityPlayer || Minecraft.getMinecraft().gameSettings.hideGUI) {
            return false
        }
        return hideOf(e.entityId) != null && e.health <= 0.0f
    }

    override fun onPrepareWorld(partialTicks: Float) {
        val mc = Minecraft.getMinecraft()
        val now = GameClock.nanos()
        val dt = if (lastFrameNanos == 0L) 0.0f else min(0.1f, (now - lastFrameNanos).toFloat() / 1.0E9f)
        lastFrameNanos = now
        frameDt = dt
        frameNow = now
        prefetchOne()
        warmUp(mc)
        engine.update(dt, partialTicks, mc.theWorld)
        particles.update(dt)
        for (i in markers.size - 1 downTo 0) {
            val m = markers[i]
            m.age += dt
            if (m.age >= MARKER_SECONDS) {
                markers.removeAt(i)
            }
        }
        if (engine.list().none { it.passes() != 0 }) {
            return
        }
        val start = System.nanoTime()
        camera.captureWorld()
        fillFrame(mc, partialTicks, dt, now)
        lighting.frame(mc.theWorld, partialTicks)
        for (i in 0 until engine.size()) {
            val fx = engine.list()[i]
            if (fx.passes() == 0) {
                continue
            }
            fx.passFrame = frame
            val level = lighting.level(mc.theWorld, fx.ctx.feetX, fx.ctx.feetY + 1.0, fx.ctx.feetZ)
            fx.light = lighting.light(level)
            fx.night = lighting.night(level)
            FxPasses.submit(fx, passClock)
        }
        passClock.nanos += System.nanoTime() - start
    }

    override fun onRenderWorld(partialTicks: Float) {
        val mc = Minecraft.getMinecraft()
        val now = frameNow
        val dt = frameDt
        val passMillis = passClock.takeMillis()
        if (engine.isEmpty() && particles.isEmpty() && markers.isEmpty()) {
            return
        }
        val start = System.nanoTime()
        Textures.ensureKillLoaded()
        RenderState.begin()
        try {
            camera.captureModelView()
            Vfx.setCamera(camera)
            fillFrame(mc, partialTicks, dt, now)
            engine.render(frame)
            particles.render(frame.viewX, frame.viewY, frame.viewZ)
            drawMarkers(frame)
        } finally {
            RenderState.end()
        }
        val ms = (System.nanoTime() - start).toFloat() / 1000000.0f + passMillis
        renderMillis = if (renderMillis == 0.0f) ms else renderMillis + (ms - renderMillis) * 0.05f
        if (!engine.isEmpty()) {
            costSum += ms.toDouble()
            costFrames++
            costPeak = max(costPeak, renderMillis)
        }
    }

    fun resetCostForTest() {
        costSum = 0.0
        costFrames = 0
        costPeak = 0.0f
    }

    fun averageCostForTest(): Float = if (costFrames == 0) 0.0f else (costSum / costFrames).toFloat()

    fun peakCostForTest(): Float = costPeak

    private fun fillFrame(mc: Minecraft, pt: Float, dt: Float, now: Long) {
        val f = frame
        f.cam = camera
        f.viewX = mc.renderManager.viewerPosX
        f.viewY = mc.renderManager.viewerPosY
        f.viewZ = mc.renderManager.viewerPosZ
        val v: Entity? = mc.renderViewEntity ?: mc.thePlayer
        if (v != null) {
            f.eyeX = v.lastTickPosX + (v.posX - v.lastTickPosX) * pt
            f.eyeY = v.lastTickPosY + (v.posY - v.lastTickPosY) * pt + v.eyeHeight
            f.eyeZ = v.lastTickPosZ + (v.posZ - v.lastTickPosZ) * pt
        }
        f.partialTicks = pt
        f.dt = dt
        f.now = now
        f.frameId = FxFrame.currentFrame()
        f.preview = false
        f.world = mc.theWorld
        f.firstPerson = mc.gameSettings.thirdPersonView == 0 && v === mc.thePlayer
    }

    private fun addMarker(ctx: KillContext) {
        if (markers.size >= MAX_MARKERS) {
            markers.removeAt(0)
        }
        markers.add(Marker(ctx.feetX, ctx.feetY + 2.35, ctx.feetZ, markerColor.getColor(0.5f), markerIcon.get()))
    }

    private fun markerTexture(icon: MarkerIcon): Int = when (icon) {
        MarkerIcon.SKULL -> Textures.SKULL
        MarkerIcon.X -> Textures.KILL_X
        MarkerIcon.CROWN -> Textures.KILL_CROWN
        MarkerIcon.CUSTOM -> markerImage.texture().let { if (it > 0) it else Textures.SKULL }
    }

    private fun markerAlpha(t: Float): Float = Easing.smoothstep(0.0f, 0.06f, t) * (1.0f - Easing.smoothstep(0.62f, 1.0f, t)) * opacity.getFloat()

    private fun drawMarkers(f: FxFrame) {
        if (markers.isEmpty()) {
            return
        }
        RenderState.additive()
        for (m in markers) {
            val t = m.age / MARKER_SECONDS
            val a = markerAlpha(t)
            val y = m.y + 0.55 * Easing.outCubic(t)
            Vfx.sprite(Textures.GLOW, f.rx(m.x), f.ry(y), f.rz(m.z), 1.25 * size.getFloat(), 0.0f, ColorUtil.mulAlpha(m.color, a * 0.45f))
        }
        RenderState.translucent(false)
        for (m in markers) {
            val t = m.age / MARKER_SECONDS
            val a = markerAlpha(t)
            val y = m.y + 0.55 * Easing.outCubic(t)
            val pop = Easing.outBack(Easing.clamp01(m.age / 0.28f))
            val tex = markerTexture(m.icon)
            val custom = m.icon == MarkerIcon.CUSTOM && tex != Textures.SKULL
            val c = if (custom) ColorUtil.mulAlpha(WHITE, a) else ColorUtil.mulAlpha(ColorUtil.lerp(m.color, WHITE, 0.25f), a)
            Vfx.sprite(tex, f.rx(m.x), f.ry(y), f.rz(m.z), 0.62 * size.getFloat() * pop, 0.0f, c)
        }
        Vfx.flush()
        RenderState.additive()
    }

    override fun onRenderHud(partialTicks: Float) {
        if (pulseAge < 0.0f) {
            return
        }
        val now = ClientClock.nanos()
        pulseAge += min(0.1f, if (lastPulseNanos == 0L) 0.0f else (now - lastPulseNanos).toFloat() / 1.0E9f)
        lastPulseNanos = now
        if (pulseAge >= PULSE_SECONDS || Core.instance!!.isReduceFlashing || !pulse.get()) {
            pulseAge = -1.0f
            lastPulseNanos = 0L
            return
        }
        val t = pulseAge / PULSE_SECONDS
        val rise = if (t < 0.15f) t / 0.15f else (1.0f - (t - 0.15f) / 0.85f).toDouble().pow(2.2).toFloat()
        val a = rise * 0.42f * opacity.getFloat()
        val mc = Minecraft.getMinecraft()
        val sr = ScaledResolution(mc)
        val w = sr.scaledWidth_double
        val h = sr.scaledHeight_double
        Textures.ensureKillLoaded()
        GlStateManager.enableBlend()
        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA)
        GlStateManager.disableAlpha()
        GlStateManager.depthMask(false)
        GlStateManager.enableTexture2D()
        GlStateManager.bindTexture(Textures.VIGNETTE)
        Vfx.resetTextureBinding()
        val c = ColorUtil.mulAlpha(pulseColor, a)
        val r = (c shr 16 and 0xFF) / 255.0f
        val g = (c shr 8 and 0xFF) / 255.0f
        val b = (c and 0xFF) / 255.0f
        val al = (c ushr 24) / 255.0f
        val tes = Tessellator.getInstance()
        val wr = tes.worldRenderer
        wr.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX_COLOR)
        wr.pos(0.0, h, 0.0).tex(0.0, 1.0).color(r, g, b, al).endVertex()
        wr.pos(w, h, 0.0).tex(1.0, 1.0).color(r, g, b, al).endVertex()
        wr.pos(w, 0.0, 0.0).tex(1.0, 0.0).color(r, g, b, al).endVertex()
        wr.pos(0.0, 0.0, 0.0).tex(0.0, 0.0).color(r, g, b, al).endVertex()
        tes.draw()
        pulseFrames++
        GlStateManager.depthMask(true)
        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO)
        GlStateManager.enableAlpha()
        GlStateManager.resetColor()
        GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f)
    }

    private fun warmUp(mc: Minecraft) {
        if (warmIndex > styles.size || mc.thePlayer == null || !engine.isEmpty() || ++warmFrames < WARM_DELAY_FRAMES) {
            return
        }
        if (warmIndex == 0) {
            if (Textures.warmKill()) {
                warmIndex = 1
            }
            return
        }
        val s = styles[warmIndex - 1]
        warmIndex++
        try {
            val me = mc.thePlayer
            val ctx = KillContext()
            ctx.body.capture(me, 1.0f)
            ctx.body.entityId = -7
            ctx.feetX = me.posX
            ctx.feetY = me.posY
            ctx.feetZ = me.posZ
            ctx.groundY = me.posY
            ctx.time = GameClock.nanos()
            KillDetector.fromViewer(ctx, me.posX, me.posY + 1.6, me.posZ + 2.0)
            val fx = KillFx(s, ctx, 1, warmParticles, this, false)
            fx.lod = true
            fx.start()
            fx.update(0.05f)
        } catch (ignored: LinkageError) {
        } catch (ignored: RuntimeException) {
        }
        warmParticles.clear()
    }

    internal fun prefetchSkin(p: EntityPlayer) {
        if (p !is AbstractClientPlayer) {
            return
        }
        val skin = p.locationSkin
        if (skin != null && !skinQueue.contains(skin) && skinQueue.size < MAX_SKIN_QUEUE) {
            skinQueue.add(skin)
        }
    }

    private fun prefetchOne() {
        if (skinQueue.isEmpty()) {
            return
        }
        val skin = skinQueue.removeAt(0)
        if (Minecraft.getMinecraft().textureManager.getTexture(skin) != null) {
            SkinSampler.image(skin)
        }
    }

    override fun hasTestAction(): Boolean = true

    override val testLabel: String
        get() = "Test kill"

    override val testTooltip: String
        get() = "Closes the menu, then kills your test dummy from where you look (singleplayer; it comes back after 3 s). On a server: a copy of you in front of you."

    override fun runTest() {
        testAt = GameClock.millis() + 250L
    }

    fun testKill(mc: Minecraft, crit: Boolean) {
        if (mc.thePlayer == null || mc.theWorld == null) {
            return
        }
        if (!mc.isSingleplayer) {
            playOnCopyOfYou(mc, crit)
            return
        }
        if (TestDummy.get() != null) {
            killDummy(mc, crit)
            return
        }
        if (TestDummy.spawnQuietly(mc)) {
            dummyKillAt = GameClock.millis() + 700L
            dummyKillCrit = crit
        }
    }

    private fun killDummy(mc: Minecraft, crit: Boolean) {
        val d = TestDummy.get()
        val me = mc.thePlayer
        if (d == null || me == null) {
            return
        }
        val now = GameClock.nanos()
        val hit = detector.measurer().measure(mc, me, d, now)
        hit.crit = crit
        detector.credit(d, hit, now)
        TestDummy.kill(mc)
    }

    private fun playOnCopyOfYou(mc: Minecraft, crit: Boolean) {
        val me = mc.thePlayer
        val yaw = Math.toRadians(me.rotationYaw.toDouble())
        val x = me.posX - sin(yaw) * 3.0
        val z = me.posZ + cos(yaw) * 3.0
        val ground = Terrain.surfaceAt(mc.theWorld, x, z, me.posY + 1.0, 1.5, 6.0)
        val y = if (ground.isNaN()) me.posY else ground
        playOnCopyOfYou(mc, x, y, z, me.rotationYaw + 180.0f, -5, crit)
    }

    fun copyKillForTest(x: Double, y: Double, z: Double, facing: Float, id: Int, crit: Boolean) {
        playOnCopyOfYou(Minecraft.getMinecraft(), x, y, z, facing, id, crit)
    }

    private fun playOnCopyOfYou(mc: Minecraft, x: Double, y: Double, z: Double, facing: Float, id: Int, crit: Boolean) {
        val me = mc.thePlayer
        val ctx = KillContext()
        ctx.body.capture(me, 1.0f)
        ctx.body.entityId = id
        val pose = ctx.body.pose
        pose.x = x
        pose.y = y
        pose.z = z
        pose.bodyYaw = facing
        pose.netHeadYaw = 0.0f
        pose.headPitch = 0.0f
        pose.limbSwingAmount = 0.0f
        pose.swingProgress = 0.0f
        pose.sneaking = false
        pose.deathAngle = 0.0f
        ctx.body.vx = 0.0
        ctx.body.vy = 0.0
        ctx.body.vz = 0.0
        ctx.feetX = x
        ctx.feetY = y
        ctx.feetZ = z
        ctx.groundY = y
        ctx.victimName = me.name
        ctx.method = "test"
        ctx.mine = true
        ctx.time = GameClock.nanos()
        KillDetector.fromViewer(ctx, me.posX, me.posY + me.eyeHeight, me.posZ)
        ctx.crit = crit
        onKill(ctx, null)
    }

    override fun onWorldChange() {
        engine.clear()
        particles.clear()
        detector.clear()
        hidden.clear()
        markers.clear()
        skinQueue.clear()
        pulseAge = -1.0f
        lastPulseNanos = 0L
        streak = 0
        lastKillNanos = 0L
        lastFrameNanos = 0L
        dummyKillAt = 0L
    }

    override fun onDisable() {
        onWorldChange()
    }

    fun getRenderMillis(): Float = renderMillis

    fun getActiveEffectCount(): Int = engine.size()

    fun getKillCount(): Int = kills

    fun getLastKill(): KillContext? = lastKill

    fun getLastSetupMillis(): Float = lastSetupMillis

    fun getLastSkip(): String = detector.lastSkip

    fun getLastChatMatch(): String = detector.lastChatMatch

    fun getStreak(): Int = streak

    fun getHiddenFrames(): Int = hiddenFrames

    fun getMarkerCount(): Int = markers.size

    fun isPulsing(): Boolean = pulseAge >= 0.0f

    fun getPulseFrames(): Int = pulseFrames

    fun getEffectsForTest(): List<KillFx> = engine.list()

    fun creditForTest(victim: EntityPlayer, hit: HitContext) {
        detector.credit(victim, hit, GameClock.nanos())
    }

    fun chatForTest(line: String?) {
        detector.onChat(Minecraft.getMinecraft(), line)
    }

    override fun getAccentColor(time: Double): Int = getSelectedStyle().color.displayColor

    override fun getOptionColor(setting: Setting?, option: Enum<*>?, time: Double): Int =
        if (setting === style && option is KillStyle) getStyle(option).color.displayColor else 0

    override fun isGroupCollapsible(group: String?): Boolean = group == "Detection" || group == "Performance" || group == "Testing"

    override fun isGroupCollapsedByDefault(group: String?): Boolean = group == "Detection"

    override fun hasPreview(): Boolean = true

    override fun showsPreviewMannequin(): Boolean = false

    override val previewLabel: String
        get() = style.get().displayName()

    override val previewInfo: String
        get() = if (renderMillis <= 0.0f) "Kills come from changing sides" else String.format(Locale.ROOT, "%.2f ms / frame", renderMillis)

    override fun restartPreview() {
        previewEngine.clear()
        previewParticles.clear()
        previewClock = 0.0f
        previewNext = 0.8f
        previewStand = 1.0f
        focusX = 0.0
        focusZ = 0.0
    }

    private fun buildPreviewBody(ageTicks: Float) {
        val mc = Minecraft.getMinecraft()
        val id = if (mc.thePlayer != null) mc.thePlayer.uniqueID else mc.session.profile.id
        val skin = SkinHooks.ownSkin()
        val slim = SkinHooks.ownSlim()
        val b = previewBody
        b.pose.mannequin(ageTicks, slim, 0.0)
        b.skin = skin
        b.cape = null
        b.slim = slim
        b.armor.fill(null)
        b.held = null
        b.entity = null
        b.name = mc.session.username
        b.id = id
        b.entityId = -2
        b.vx = 0.0
        b.vy = 0.0
        b.vz = 0.0
        b.light = FULL_BRIGHT
        b.valid = true
    }

    private fun spawnPreviewKill() {
        val k = previewIndex++ % PREVIEW_EYES.size
        buildPreviewBody(previewClock * 20.0f)
        val ctx = KillContext()
        ctx.body.copy(previewBody)
        ctx.feetX = 0.0
        ctx.feetY = 0.0
        ctx.feetZ = 0.0
        ctx.groundY = 0.0
        ctx.victimName = previewBody.name
        ctx.method = "preview"
        ctx.mine = true
        ctx.time = ClientClock.nanos()
        var cx = previewCamera.posX
        var cz = previewCamera.posZ
        var cl = sqrt(cx * cx + cz * cz)
        if (cl < 0.001) {
            cx = 0.0
            cz = 1.0
            cl = 1.0
        }
        val eye = PREVIEW_EYES[k]
        val a = Math.toRadians(eye[0])
        val co = cos(a)
        val si = sin(a)
        val ux = cx / cl
        val uz = cz / cl
        KillDetector.fromViewer(ctx, (ux * co - uz * si) * eye[2], eye[1], (ux * si + uz * co) * eye[2])
        ctx.crit = k == 2
        startEffect(ctx, true)
    }

    override val previewFocusX: Double
        get() = focusX

    override val previewFocusZ: Double
        get() = focusZ

    override fun renderPreview(dt: Float) {
        previewClock += dt
        val wasRunning = !previewEngine.isEmpty()
        if (!wasRunning && previewClock >= previewNext) {
            spawnPreviewKill()
        }
        previewEngine.update(dt, 1.0f, null)
        previewParticles.update(dt)
        var tx = 0.0
        var tz = 0.0
        val running = previewEngine.list()
        if (running.isNotEmpty() && running[running.size - 1].focus(focus)) {
            tx = focus[0] * 0.9
            tz = focus[1] * 0.9
        }
        val k = 1.0 - exp(-dt * 3.0)
        focusX += (tx - focusX) * k
        focusZ += (tz - focusZ) * k
        if (wasRunning && previewEngine.isEmpty()) {
            previewNext = previewClock + 1.1f
            previewStand = 0.0f
        }
        Textures.ensureKillLoaded()
        RenderState.begin()
        try {
            previewCamera.captureModelView()
            Vfx.setCamera(previewCamera)
            val f = previewFrame
            f.cam = previewCamera
            f.viewX = 0.0
            f.viewY = 0.0
            f.viewZ = 0.0
            f.eyeX = previewCamera.posX
            f.eyeY = previewCamera.posY
            f.eyeZ = previewCamera.posZ
            f.partialTicks = 1.0f
            f.dt = dt
            f.now = ClientClock.nanos()
            f.frameId = FxFrame.currentFrame()
            f.preview = true
            f.world = null
            f.firstPerson = false
            if (previewEngine.isEmpty()) {
                previewStand = min(1.0f, previewStand + dt / 0.35f)
                buildPreviewBody(previewClock * 20.0f)
                BodyProxy.rest(previewBody, previewParts)
                previewLook.reset()
                previewLook.lightmap = false
                previewLook.alpha = Easing.smoothstep(0.0f, 1.0f, previewStand)
                BodyProxy.draw(previewBody, previewParts, previewLook, 0.0, 0.0, 0.0)
                RenderState.additive()
            }
            previewEngine.render(f)
            for (fx in previewEngine.list()) {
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

    enum class ShowFor(private val label: String, private val details: String) : Displayable {
        MY_KILLS("My Kills", "Only players you hit before they died"),
        EVERY_DEATH("Every Death", "Every player death you can see"),
        ;

        override fun displayName(): String = label

        override fun description(): String = details
    }

    enum class ParticleStyle(private val label: String, private val details: String) : Displayable {
        STYLIZED("Stylized", "Sparks and cubes in the effect color"),
        CLASSIC_RED("Classic Red", "Shades of red, for the gorier styles"),
        ;

        override fun displayName(): String = label

        override fun description(): String = details
    }

    enum class BodyEnd(private val label: String, private val details: String) : Displayable {
        FADE("Fade", "The body fades away"),
        SINK("Sink", "The body sinks into the ground"),
        DUST("Dust", "The body crumbles to dust"),
        ;

        override fun displayName(): String = label

        override fun description(): String = details
    }

    enum class MarkerIcon(private val label: String, private val details: String) : Displayable {
        SKULL("Skull", "A skull"),
        X("X", "A bold X"),
        CROWN("Crown", "A crown"),
        CUSTOM("Custom", "An image from Particles › Custom Images"),
        ;

        override fun displayName(): String = label

        override fun description(): String = details
    }

    private class Hide(val entityId: Int, val x: Double, val y: Double, val z: Double, val until: Long)

    private class Marker(val x: Double, val y: Double, val z: Double, val color: Int, val icon: MarkerIcon) {
        var age = 0.0f
    }

    fun interface KillListener {
        fun onMyKill(ctx: KillContext)
    }

    companion object {
        private val DEFAULT_PATTERNS = arrayOf(
            "{victim} was slain by {me}",
            "{victim} was shot by {me}",
            "{victim} was killed by {me}",
            "{victim} was knocked into the void by {me}",
            "{victim} was thrown into the void by {me}",
            "{victim} was blown up by {me}",
            "{victim} was doomed to fall by {me}",
            "{victim} * by {me}. FINAL KILL!",
            "{victim} has been killed by {me}",
            "{me} killed {victim}",
        )
        private const val LOD_DISTANCE = 32.0
        private const val STREAK_NANOS = 10_000_000_000L
        private const val REPLACE_HIT_NANOS = 150_000_000L
        private const val HIDE_RADIUS = 3.0
        private const val MARKER_SECONDS = 1.6f
        private const val PULSE_SECONDS = 0.38f
        private const val MAX_MARKERS = 8
        private const val MAX_SKIN_QUEUE = 16
        private const val WARM_DELAY_FRAMES = 40
        private const val FULL_BRIGHT = 0xF000F0
        private const val MARKER_COLOR = 0xFFFF4F6A.toInt()
        private const val WHITE = 0xFFFFFFFF.toInt()
        private const val OPAQUE = 0xFF000000.toInt()
        private val KILL_LISTENERS = ArrayList<KillListener>()
        private val PREVIEW_EYES = arrayOf(
            doubleArrayOf(0.0, 1.62, 3.0),
            doubleArrayOf(-35.0, 1.6, 2.8),
            doubleArrayOf(8.0, 3.4, 2.2),
            doubleArrayOf(35.0, 1.6, 2.8),
        )

        @JvmStatic
        fun addKillListener(listener: KillListener) {
            KILL_LISTENERS.add(listener)
        }
    }
}
