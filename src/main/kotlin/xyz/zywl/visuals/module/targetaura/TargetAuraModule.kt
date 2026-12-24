/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.targetaura

import java.util.Locale
import java.util.function.Supplier
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import net.minecraft.client.Minecraft
import net.minecraft.client.entity.EntityOtherPlayerMP
import net.minecraft.entity.Entity
import net.minecraft.scoreboard.Team
import net.minecraft.world.World
import xyz.zywl.visuals.core.ClientClock
import xyz.zywl.visuals.core.GameClock
import xyz.zywl.visuals.fx.look.NightVisibility
import xyz.zywl.visuals.fx.look.WorldLight
import xyz.zywl.visuals.fx.pass.FxPass
import xyz.zywl.visuals.fx.pass.FxPasses
import xyz.zywl.visuals.fx.pass.PassItem
import xyz.zywl.visuals.fx.style.Signature
import xyz.zywl.visuals.fx.trail.LightCache
import xyz.zywl.visuals.gui.widget.SignatureColorsWidget
import xyz.zywl.visuals.gui.widget.VisualStartingLooks
import xyz.zywl.visuals.module.Module
import xyz.zywl.visuals.render.Camera
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.render.ParticleSystem
import xyz.zywl.visuals.render.RenderState
import xyz.zywl.visuals.render.Textures
import xyz.zywl.visuals.render.Vfx
import xyz.zywl.visuals.setting.BooleanSetting
import xyz.zywl.visuals.setting.ModeSetting
import xyz.zywl.visuals.setting.Setting
import xyz.zywl.visuals.setting.SliderSetting

class TargetAuraModule : Module("target_aura", "Target Aura", "A glowing effect around the player you are aiming at.", true) {
    private val auras = ArrayList<AuraState>()
    private val byEntity = HashMap<Int, AuraState>()
    private val finder = TargetFinder()
    private val particles = ParticleSystem(768)
    private val camera = Camera()
    private var contexts = Array(4) { EffectContext() }
    private val lights = LightCache()
    private var lastFrameNanos = 0L
    private var renderMillis = 0.0f
    private val passClock = FxPasses.Clock()
    private var preparedMillis = -1.0f
    private var items = arrayOfNulls<AuraItem>(4)
    private val particlesItem = ParticlesItem()
    private val previewParticles = ParticleSystem(256)
    private var previewState: AuraState? = null
    private val previewCtx = EffectContext()
    private val previews = AuraPreviews(this)
    private val looks: StartingLooks = VisualStartingLooks.aura(Supplier { selectedEffect.lookTargets() })
    private var offTick = Long.MIN_VALUE
    private var offLastAim = 0L

    @JvmField
    val effect: ModeSetting<EffectType>

    @JvmField
    val range: SliderSetting

    @JvmField
    val aimTolerance: SliderSetting

    @JvmField
    val ignoreTeammates: BooleanSetting

    @JvmField
    val ignoreNpcs: BooleanSetting

    @JvmField
    val linger: SliderSetting

    @JvmField
    val fadeIn: SliderSetting

    @JvmField
    val fadeOut: SliderSetting

    @JvmField
    val keepVisible: BooleanSetting

    @JvmField
    val inWayOpacity: SliderSetting

    @JvmField
    val darkCap: SliderSetting

    @JvmField
    val matchLighting: BooleanSetting

    @JvmField
    val minBrightness: SliderSetting

    @JvmField
    val nightVisibility: ModeSetting<NightVisibility>

    private val effects: Array<AuraEffect>

    init {
        effect = add(AuraEffectSetting(this).group("Effect"))
        val types = EffectType.values()
        effects = Array(types.size) { i ->
            types[i].create(this).also { fx ->
                for (setting in fx.getSettings()) {
                    add(setting)
                }
            }
        }
        range = add(SliderSetting("range", "Range", "How far away a player can be. 3.0 is vanilla reach.", 3.0, 8.0, 3.0, 0.1).unit(" blocks").group("Targeting"))
        aimTolerance = add(
            SliderSetting("aimTolerance", "Aim Tolerance", "Expands hitboxes a little so fast flicks still count.", 0.0, 0.5, 0.1, 0.01)
                .unit(" blocks").group("Targeting"),
        )
        ignoreTeammates = add(BooleanSetting("ignoreTeammates", "Ignore Teammates", "No aura on players of your scoreboard team or name color.", false).group("Targeting"))
        ignoreNpcs = add(BooleanSetting("ignoreNpcs", "Ignore NPCs", "No aura on server NPCs and bots.", true).group("Targeting"))
        linger = add(SliderSetting("linger", "Linger", "How long the aura stays after you look away.", 0.0, 3.0, 1.0, 0.05).unit("s").group("Timing"))
        fadeIn = add(SliderSetting("fadeIn", "Fade In", "Fade-in duration.", 0.05, 1.0, 0.15, 0.01).unit("s").group("Timing"))
        fadeOut = add(SliderSetting("fadeOut", "Fade Out", "Fade-out duration.", 0.05, 1.5, 0.3, 0.01).unit("s").group("Timing"))
        add(
            SignatureColorsWidget.setting(object : SignatureColorsWidget.Source {
                override fun selectedSignature(): Signature = selectedEffect.signature()

                override fun selectedStyleName(): String = effect.get().displayName()
            }),
        )
        keepVisible = add(
            BooleanSetting(
                "keepVisible",
                "Keep the Target Visible",
                "The aura frames the player and never hides them: solid parts that pass between you and the target fade while they're in the way, " +
                    "and dark effects stay see-through in front of their body.",
                true,
            ).group<BooleanSetting>("Advanced").keywords("visible", "hide", "hidden", "see", "fade", "readability", "transparent", "block view"),
        )
        inWayOpacity = add(
            SliderSetting(
                "keepVisible.opacity",
                "Opacity in the Way",
                "How much of a solid part still shows while it is between you and the target.",
                0.0, 100.0, 30.0, 5.0,
            ).unit("%").group<SliderSetting>("Advanced").visibleWhen { keepVisible.get() },
        )
        darkCap = add(
            SliderSetting(
                "keepVisible.dark",
                "Dark Effects in Front",
                "The most a darkening effect (Shadow Veil's smoke) covers the target's body.",
                10.0, 100.0, 35.0, 5.0,
            ).unit("%").group<SliderSetting>("Advanced").visibleWhen { keepVisible.get() },
        )
        matchLighting = add(
            BooleanSetting(
                "matchLighting",
                "Match World Lighting",
                "Solid materials and drawn strokes take the light where the target stands (block light and daylight), so a gold aura doesn't glow in a dark cave. " +
                    "Glowing parts stay as bright as ever.",
                true,
            ).group<BooleanSetting>("Advanced").keywords("light", "lighting", "dark", "cave", "night", "brightness", "lit"),
        )
        minBrightness = add(
            SliderSetting(
                "minBrightness",
                "Minimum Brightness",
                "How dark materials and strokes may get in the dark, so they always stay visible.",
                0.0, 100.0, 25.0, 5.0,
            ).unit("%").group<SliderSetting>("Advanced").visibleWhen { matchLighting.get() },
        )
        nightVisibility = add(
            ModeSetting(
                "nightVisibility",
                "Night Visibility for Dark Styles",
                "Dark styles (Ink Enso, Thorn Crown, Shadow Veil, and Doodle with Pencil) get a faint light halo or rim so they read in the dark. " +
                    "Auto: only while the target stands in the dark.",
                NightVisibility::class.java,
                NightVisibility.AUTO,
            ).group<ModeSetting<NightVisibility>>("Advanced").keywords("night", "dark", "halo", "rim", "visible", "visibility"),
        )
        effect.addListener { restartPreview() }
    }

    val selectedEffect: AuraEffect
        get() = getEffect(effect.get())

    fun getEffect(type: EffectType): AuraEffect = effects[type.ordinal]

    internal fun previews(): AuraPreviews = previews

    override fun startingLooks(): StartingLooks = looks

    internal fun drawCard(
        type: EffectType,
        list: Array<EffectContext>,
        s: AuraState,
        cardParticles: ParticleSystem,
        cardCamera: Camera,
        dt: Float,
        now: Long,
    ) {
        val c = list[0]
        c.preview = true
        fill(c, s, now, dt, ClientClock.seconds())
        prepareMannequin(c, cardCamera, cardParticles)
        Textures.ensureLoaded()
        RenderState.begin()
        try {
            Vfx.setCamera(cardCamera)
            drawPasses(getEffect(type), c)
            cardParticles.render(0.0, 0.0, 0.0)
        } finally {
            RenderState.end()
            c.preview = false
        }
    }

    override fun onTick() {
        val mc = Minecraft.getMinecraft()
        val world = mc.theWorld
        if (world == null || mc.thePlayer == null) {
            return
        }
        val now = GameClock.nanos()
        val target = findTarget(mc)
        for (s in auras) {
            s.aimed = false
        }
        if (target != null) {
            var s = byEntity[target.entityId]
            if (s == null || s.entity !== target || s.released) {
                s?.released = true
                s = AuraState(target, now)
                byEntity[target.entityId] = s
                auras.add(s)
            }
            s.aimed = true
            s.lastAimNanos = now
        }
        for (s in auras) {
            val e = s.entity!!
            val gone = e.isDead || e.worldObj !== world || world.getEntityByID(e.entityId) !== e
            val hidden = e.isInvisible || e.isSpectator
            if ((gone || hidden) && !s.released) {
                s.released = true
                s.aimed = false
            }
            if (!s.released) {
                s.updateGround(world)
            }
        }
    }

    override fun onPrepareWorld(partialTicks: Float) {
        val now = GameClock.nanos()
        val dt = if (lastFrameNanos == 0L) 0.0f else min(0.1f, (now - lastFrameNanos).toFloat() / 1.0E9f)
        lastFrameNanos = now
        val passMillis = passClock.takeMillis()
        if (preparedMillis >= 0.0f) {
            val ms = preparedMillis + passMillis
            renderMillis = if (renderMillis == 0.0f) ms else renderMillis + (ms - renderMillis) * 0.05f
            preparedMillis = -1.0f
        }
        updateFades(now, dt)
        particles.update(dt)
        if (auras.isEmpty() && particles.isEmpty()) {
            return
        }
        val start = System.nanoTime()
        val mc = Minecraft.getMinecraft()
        val rm = mc.renderManager
        val viewX = rm.viewerPosX
        val viewY = rm.viewerPosY
        val viewZ = rm.viewerPosZ
        camera.captureWorld()
        lights.frame(mc.theWorld, partialTicks)
        val fx = selectedEffect
        val globalTime = GameClock.seconds()
        ensureContexts(auras.size)
        val inWay = inWayOpacity.getFloat() / 100.0f
        val dark = darkCap.getFloat() / 100.0f
        for (i in auras.indices) {
            val s = auras[i]
            val c = contexts[i]
            val e = s.entity!!
            if (!s.released || !s.hasLastPosition) {
                s.lastX = e.lastTickPosX + (e.posX - e.lastTickPosX) * partialTicks
                s.lastY = e.lastTickPosY + (e.posY - e.lastTickPosY) * partialTicks
                s.lastZ = e.lastTickPosZ + (e.posZ - e.lastTickPosZ) * partialTicks
                s.hasLastPosition = true
            }
            val wx = s.lastX
            val wy = s.lastY
            val wz = s.lastZ
            if (s.groundSmooth.isNaN()) {
                s.groundSmooth = if (s.groundTarget.isNaN()) wy else s.groundTarget
            } else if (!s.groundTarget.isNaN()) {
                s.groundSmooth += (s.groundTarget - s.groundSmooth) * (1.0 - exp(-14.0 * dt))
            }
            val ground = min(s.groundSmooth, wy)
            fill(c, s, now, dt, globalTime)
            c.x = wx - viewX
            c.y = wy - viewY
            c.z = wz - viewZ
            c.groundY = ground - viewY
            c.groundAlpha = 1.0f - Easing.smoothstep(0.6f, 3.0f, (wy - ground).toFloat())
            c.worldX = wx
            c.worldY = wy
            c.worldZ = wz
            c.worldGroundY = ground
            c.width = e.width
            c.height = e.height
            c.bodyYaw = e.prevRenderYawOffset + (e.renderYawOffset - e.prevRenderYawOffset) * partialTicks
            heads(c, s, mc, e, dt)
            c.particles = particles
            c.preview = false
            light(c, s, mc.theWorld, wx, wy, wz, e.height, dt)
            c.keep.set(camera, c.x, c.y, c.z, c.width, c.height, keepVisible.get(), inWay, dark)
            c.distanceSq = camera.distanceSq(c.x, c.y + c.height * 0.5, c.z)
            FxPasses.submit(item(i, fx, c), passClock)
        }
        particlesItem.set(viewX, viewY, viewZ)
        FxPasses.submit(particlesItem, passClock)
        preparedMillis = (System.nanoTime() - start).toFloat() / 1000000.0f
    }

    private fun item(i: Int, fx: AuraEffect, ctx: EffectContext): AuraItem {
        if (items.size <= i) {
            items = items.copyOf(max(i + 1, items.size * 2))
        }
        val pooled = items[i] ?: return AuraItem(fx, ctx).also { items[i] = it }
        pooled.fx = fx
        pooled.ctx = ctx
        return pooled
    }

    private fun drawPasses(fx: AuraEffect, c: EffectContext) {
        for (pass in FxPass.values()) {
            FxPasses.state(pass)
            fx.render(c, pass)
            Vfx.flush()
        }
        RenderState.decal(false)
        RenderState.additive()
    }

    private fun ensureContexts(n: Int) {
        val old = contexts
        if (old.size < n) {
            contexts = Array(max(n, old.size * 2)) { i -> if (i < old.size) old[i] else EffectContext() }
        }
    }

    private fun light(c: EffectContext, s: AuraState, world: World?, wx: Double, wy: Double, wz: Double, height: Float, dt: Float) {
        val level = WorldLight.levelOf(lights.at(world, wx, wy + height * 0.6, wz))
        val first = s.lightLevel.isNaN()
        val k = if (first) 1.0f else if (dt <= 0.0f) 0.0f else 1.0f - exp((-dt / 0.25f).toDouble()).toFloat()
        s.lightLevel = if (first) level else s.lightLevel + (level - s.lightLevel) * k
        c.lightLevel = s.lightLevel
        c.light = WorldLight.light(s.lightLevel, matchLighting.get(), minBrightness.getFloat() / 100.0f)
        val night = WorldLight.night(s.lightLevel, nightVisibility.get())
        s.night += (night - s.night) * k
        c.night = s.night
    }

    private fun fill(c: EffectContext, s: AuraState, now: Long, dt: Float, globalTime: Double) {
        c.state = s
        c.cam = camera
        c.alpha = s.alpha
        c.scale = 0.55f + 0.45f * s.alpha
        c.time = s.age(now)
        c.intro = Easing.clamp01(c.time / INTRO_SECONDS)
        c.globalTime = globalTime
        c.dt = dt
        c.seed = s.seed
        c.spawnParticles = !s.isFadingOut() || c.preview
        c.fadingOut = s.isFadingOut()
        c.outro = s.outro()
    }

    private fun prepareMannequin(c: EffectContext, cam: Camera, pool: ParticleSystem) {
        AuraPreviewFrame.prepareMannequin(c)
        c.cam = cam
        c.particles = pool
        c.night = if (nightVisibility.get() == NightVisibility.ON) 1.0f else 0.0f
        c.keep.set(cam, c.x, c.y, c.z, c.width, c.height, keepVisible.get(), inWayOpacity.getFloat() / 100.0f, darkCap.getFloat() / 100.0f)
        c.distanceSq = 0.0
    }

    private fun lingerNanos(): Long = (linger.get() * 1.0E9).toLong()

    private fun updateFades(now: Long, dt: Float) {
        val lingerNanos = lingerNanos()
        val inStep = dt / max(0.01f, fadeIn.getFloat())
        val outStep = dt / max(0.01f, fadeOut.getFloat())
        for (i in auras.indices.reversed()) {
            val s = auras[i]
            s.visible = !s.released && (s.aimed || now - s.lastAimNanos <= lingerNanos)
            if (s.visible) {
                s.fade = min(1.0f, s.fade + inStep)
                if (s.fade >= 1.0f) {
                    s.outroActive = false
                }
            } else {
                s.outroActive = true
                s.fade = max(0.0f, s.fade - outStep)
                if (s.fade <= 0.0f) {
                    auras.removeAt(i)
                    val id = s.entity!!.entityId
                    if (byEntity[id] === s) {
                        byEntity.remove(id)
                    }
                    continue
                }
            }
            s.alpha = Easing.outCubic(s.fade)
        }
    }

    override fun onWorldChange() {
        auras.clear()
        byEntity.clear()
        particles.clear()
        lastFrameNanos = 0L
        offLastAim = 0L
        offTick = Long.MIN_VALUE
    }

    override fun onDisable() {
        onWorldChange()
    }

    fun hasTarget(): Boolean {
        if (isEnabled) {
            return auras.any { it.visible && !it.released }
        }
        val mc = Minecraft.getMinecraft()
        val world = mc.theWorld
        if (world == null || mc.thePlayer == null) {
            return false
        }
        val now = GameClock.nanos()
        val tick = world.totalWorldTime
        if (tick != offTick) {
            offTick = tick
            if (findTarget(mc) != null) {
                offLastAim = now
            }
        }
        return offLastAim != 0L && now - offLastAim <= lingerNanos() + AIM_GRACE_NANOS
    }

    private fun findTarget(mc: Minecraft): EntityOtherPlayerMP? =
        finder.find(mc, range.get(), aimTolerance.get(), ignoreTeammates.get(), ignoreNpcs.get())

    fun getRenderMillis(): Float = renderMillis

    fun getActiveAuraCount(): Int = auras.size

    fun cardDrawMillisForTest(): Float = previews.drawMillisForTest()

    fun lightForTest(): String {
        if (auras.isEmpty()) {
            return "no aura"
        }
        val c = contexts[0]
        return String.format(Locale.ROOT, "level %.2f, light %.2f, night %.2f", c.lightLevel, c.light, c.night)
    }

    fun outroForTest(): String {
        if (auras.isEmpty()) {
            return "no aura"
        }
        val s = auras[0]
        return String.format(Locale.ROOT, "fade %.2f, fading out %s, outro %.2f", s.fade, s.isFadingOut(), s.outro())
    }

    fun contextForTest(): EffectContext? = if (auras.isEmpty()) null else contexts[0]

    override fun getAccentColor(time: Double): Int = selectedEffect.color.displayColor

    override fun getOptionColor(setting: Setting?, option: Enum<*>?, time: Double): Int =
        if (setting === effect && option is EffectType) getEffect(option).color.displayColor else 0

    override fun hasPreview(): Boolean = true

    override val previewLabel: String
        get() = effect.get().displayName()

    override val previewInfo: String?
        get() = if (renderMillis <= 0.0f) null else String.format(Locale.ROOT, "%.2f ms / frame", renderMillis)

    override fun restartPreview() {
        val s = AuraState(null, ClientClock.nanos())
        s.aimed = true
        previewState = s
        previewParticles.clear()
    }

    override fun renderPreview(dt: Float) {
        if (previewState == null) {
            restartPreview()
        }
        val s = previewState!!
        val now = ClientClock.nanos()
        s.fade = AuraPreviewFrame.advanceFade(s.fade, dt, fadeIn.getFloat())
        s.alpha = Easing.outCubic(s.fade)
        previewParticles.update(dt)
        Textures.ensureLoaded()
        RenderState.begin()
        val c = previewCtx
        try {
            camera.captureModelView()
            Vfx.setCamera(camera)
            c.preview = true
            fill(c, s, now, dt, ClientClock.seconds())
            prepareMannequin(c, camera, previewParticles)
            drawPasses(selectedEffect, c)
            previewParticles.render(0.0, 0.0, 0.0)
        } finally {
            RenderState.end()
            c.preview = false
        }
    }

    private class AuraItem(var fx: AuraEffect, var ctx: EffectContext) : PassItem {
        override fun passes(): Int = FxPass.ALL

        override fun drawPass(pass: FxPass) {
            fx.render(ctx, pass)
        }

        override fun passDistanceSq(): Double = ctx.distanceSq
    }

    private inner class ParticlesItem : PassItem {
        private var viewX = 0.0
        private var viewY = 0.0
        private var viewZ = 0.0

        fun set(x: Double, y: Double, z: Double) {
            viewX = x
            viewY = y
            viewZ = z
        }

        override fun passes(): Int = FxPass.GLOW.bit()

        override fun drawPass(pass: FxPass) {
            particles.render(viewX, viewY, viewZ)
        }

        override fun passDistanceSq(): Double = 0.0
    }

    companion object {
        const val INTRO_SECONDS = 0.6f
        private const val AIM_GRACE_NANOS = 60_000_000L
        private const val HEAD_RATIO = EffectContext.HEAD_TOP / 1.8f

        private fun heads(c: EffectContext, s: AuraState, mc: Minecraft, e: EntityOtherPlayerMP, dt: Float) {
            if (!s.released || s.headTop.isNaN()) {
                val sneaking = e.isSneaking
                val head = e.height * HEAD_RATIO - (if (sneaking) 0.18f else 0.0f)
                var bottom = head
                var top = head
                val viewer = mc.renderViewEntity
                if (viewer != null && nameTagShows(mc, e, viewer)) {
                    val d = e.getDistanceSqToEntity(viewer)
                    val range = if (sneaking) 32.0 else 64.0
                    if (d < range * range) {
                        bottom = e.height + 0.287f - (if (sneaking) 0.25f else 0.0f)
                        top = bottom + 0.24f
                        if (!sneaking && d < 100.0 && e.worldScoreboard.getObjectiveInDisplaySlot(2) != null) {
                            top += 0.276f
                        }
                    }
                }
                if (s.headTop.isNaN()) {
                    s.headTop = head
                    s.nameBottom = bottom
                    s.nameTop = top
                } else {
                    val k = if (dt <= 0.0f) 0.0f else 1.0f - exp(-12.0 * dt).toFloat()
                    s.headTop += (head - s.headTop) * k
                    s.nameBottom += (bottom - s.nameBottom) * k
                    s.nameTop += (top - s.nameTop) * k
                }
            }
            c.headTop = s.headTop
            c.nameBottom = s.nameBottom
            c.nameTop = s.nameTop
        }

        private fun nameTagShows(mc: Minecraft, e: EntityOtherPlayerMP, viewer: Entity): Boolean {
            val me = mc.thePlayer
            val team = e.team
            if (team != null && me != null) {
                val mine = me.team
                return when (team.nameTagVisibility) {
                    Team.EnumVisible.NEVER -> false
                    Team.EnumVisible.HIDE_FOR_OTHER_TEAMS -> mine == null || team.isSameTeam(mine)
                    Team.EnumVisible.HIDE_FOR_OWN_TEAM -> mine == null || !team.isSameTeam(mine)
                    else -> true
                }
            }
            return Minecraft.isGuiEnabled() && e !== viewer && (me == null || !e.isInvisibleToPlayer(me)) && e.riddenByEntity == null
        }
    }
}
