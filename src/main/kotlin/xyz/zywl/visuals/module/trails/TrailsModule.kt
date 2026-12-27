/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.trails

import java.util.Locale
import java.util.function.Supplier
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan
import net.minecraft.block.material.Material
import net.minecraft.client.Minecraft
import net.minecraft.client.entity.AbstractClientPlayer
import net.minecraft.entity.player.EntityPlayer
import net.minecraft.util.BlockPos
import net.minecraft.util.MovingObjectPosition
import net.minecraft.util.Vec3
import net.minecraft.world.World
import xyz.zywl.visuals.core.ClientClock
import xyz.zywl.visuals.core.Combat
import xyz.zywl.visuals.core.Core
import xyz.zywl.visuals.core.GameClock
import xyz.zywl.visuals.core.PlayerFilter
import xyz.zywl.visuals.core.TestDummy
import xyz.zywl.visuals.fx.FxParticles
import xyz.zywl.visuals.fx.Rng
import xyz.zywl.visuals.fx.look.WorldLight
import xyz.zywl.visuals.fx.pass.FxPass
import xyz.zywl.visuals.fx.pass.FxPasses
import xyz.zywl.visuals.fx.pass.PassItem
import xyz.zywl.visuals.fx.style.Signature
import xyz.zywl.visuals.fx.trail.PathRecorder
import xyz.zywl.visuals.fx.trail.TrailShape
import xyz.zywl.visuals.gui.ZywlScreen
import xyz.zywl.visuals.gui.widget.SectionLinkWidget
import xyz.zywl.visuals.gui.widget.SignatureColorsWidget
import xyz.zywl.visuals.gui.widget.VisualStartingLooks
import xyz.zywl.visuals.gui.widget.Widget
import xyz.zywl.visuals.module.Module
import xyz.zywl.visuals.module.weapons.WeaponsModule
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.render.RenderState
import xyz.zywl.visuals.render.Textures
import xyz.zywl.visuals.render.Vfx
import xyz.zywl.visuals.setting.BooleanSetting
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.Displayable
import xyz.zywl.visuals.setting.EnumSetSetting
import xyz.zywl.visuals.setting.ModeSetting
import xyz.zywl.visuals.setting.SliderSetting
import xyz.zywl.visuals.setting.WidgetSetting

class TrailsModule : Module("trails", "Trails", "Effects that follow you as you move: glowing ribbons, comets and more.", false) {
    private val extraPieces = FxParticles(256)
    private val ringX = DoubleArray(RINGS)
    private val ringY = DoubleArray(RINGS)
    private val ringZ = DoubleArray(RINGS)
    private val ringAge = FloatArray(RINGS)
    private val ringColor = IntArray(RINGS)
    private var ringCount = 0
    private val extraRng = Rng()
    private var self: PlayerTrail? = null
    private val others = arrayOfNulls<PlayerTrail>(MAX_TRACKED)
    private var otherCount = 0
    private val picked = arrayOfNulls<EntityPlayer>(MAX_PICKED)
    private val pickedDistance = DoubleArray(MAX_PICKED)
    private var pickedCount = 0
    private var frames = 0L
    private var lastWorld: World? = null
    private var testAt = 0L
    private var testUntil = Double.NEGATIVE_INFINITY
    private val previews = TrailPreviews(this)
    private val throwPreviews = TrailPreviews(this, true)
    private val shape = TrailShape()
    private val frame = TrailFrame()
    private val point = DoubleArray(3)
    private val corner = DoubleArray(3)
    private val before = DoubleArray(3)
    private val ran = BooleanArray(TrailStyle.entries.size)
    private val running = arrayOfNulls<TrailStyleBase>(MAX_COMBINED)
    private var runningCount = 0
    private val shots = ProjectileTrails(this)
    private val shotStyles = arrayOfNulls<TrailStyleBase>(MAX_COMBINED)
    private var shotStyleCount = 0
    private val mine = arrayOfNulls<TrailStyleBase>(MAX_COMBINED)
    private val drawn = arrayOfNulls<TrailStyleBase>(MAX_COMBINED + 1)
    private var drawnCount = 0
    private var updates = 0L
    private var calmNow = 1.0f
    private var renderMillis = 0.0f
    private val geometryMetrics = TrailGeometryMetrics()
    private val looks: StartingLooks = VisualStartingLooks.trails { getSelectedStyle().lookTargets() }
    private var prepared = false
    private var selfHidden = false
    private var preparedNow = 0.0
    private var preparedMillis = 0.0f
    private val passClock = FxPasses.Clock()
    private var drawingPass: FxPass? = null
    private var passItems = arrayOfNulls<TrailPassItem>(8)
    private var passItemCount = 0
    private var shapeItem: TrailPassItem? = null
    private var frameNumber = 0L

    @JvmField
    val style: ModeSetting<TrailStyle>

    @JvmField
    val combine: BooleanSetting

    @JvmField
    val otherColor: ModeSetting<OtherColor>

    @JvmField
    val showFor: ModeSetting<ShowFor>

    @JvmField
    val maxDistance: SliderSetting

    @JvmField
    val skipTeammates: BooleanSetting

    @JvmField
    val fairPlay: BooleanSetting

    @JvmField
    val moveWalking: BooleanSetting

    @JvmField
    val moveSprinting: BooleanSetting

    @JvmField
    val moveAir: BooleanSetting

    @JvmField
    val moveFlying: BooleanSetting

    @JvmField
    val moveRiding: BooleanSetting

    @JvmField
    val moveSneaking: BooleanSetting

    @JvmField
    val moveSwimming: BooleanSetting

    internal val movement: Array<BooleanSetting>

    @JvmField
    val minSpeed: SliderSetting

    @JvmField
    val sneakDim: SliderSetting

    @JvmField
    val firstPerson: BooleanSetting

    @JvmField
    val calm: BooleanSetting

    @JvmField
    val calmOpacity: SliderSetting

    @JvmField
    val sprintBurst: BooleanSetting

    @JvmField
    val bubbles: BooleanSetting

    @JvmField
    val projectiles: BooleanSetting

    internal val shotStyle: ModeSetting<ShotStyle>

    @JvmField
    val shotColor: ModeSetting<ShotColor>

    @JvmField
    val shotSize: SliderSetting

    @JvmField
    val shotLength: SliderSetting

    @JvmField
    val shotKinds: EnumSetSetting<ShotKind>

    @JvmField
    val lighting: ModeSetting<Lighting>

    @JvmField
    val worldLight: WorldLight

    @JvmField
    val nearFade: SliderSetting

    @JvmField
    val sampleSpacing: SliderSetting

    @JvmField
    val curveDetail: ModeSetting<CurveDetail>

    @JvmField
    val maxPlayers: SliderSetting

    @JvmField
    val detailOthers: ModeSetting<Detail>

    @JvmField
    val pieceCap: SliderSetting

    private val styles: Array<TrailStyleBase>

    init {
        add(TrailPreviewControls.row(this))
        style = add(TrailStyleSetting(this).group("Style"))
        val types = TrailStyle.entries
        styles = Array(types.size) { i ->
            types[i].create(this).also { s ->
                for (setting in s.getSettings()) {
                    add(setting)
                }
            }
        }
        combine = add(
            BooleanSetting(
                "combine",
                "Combine Styles",
                "Run up to 3 styles at once (e.g. Ribbon and Comet): each card gets its own on/off pill. Clicking a card still picks whose settings show below.",
                false,
            ).group("Style"),
        )
        combine.addListener {
            if (combine.get() && combinedOn() == 0) {
                getSelectedStyle().on.set(true)
            }
        }
        otherColor = add(
            ModeSetting(
                "otherColor",
                "Other Players' Color",
                "Same as mine, or each player's scoreboard team color (Bed Wars teams, say); yours when they have no team.",
                OtherColor::class.java,
                OtherColor.SAME,
            ).group<ModeSetting<OtherColor>>("Colors").keywords("team", "teams", "bed wars", "bedwars", "others"),
        )
        showFor = add(
            ModeSetting("showFor", "Show For", "Whose trails show: yours, everyone's, or only other players'.", ShowFor::class.java, ShowFor.ONLY_ME)
                .group<ModeSetting<ShowFor>>("When it shows").keywords("others", "other players", "everyone", "all players"),
        )
        val onlyMe = Supplier<String> { if (showFor.get() == ShowFor.ONLY_ME) "Show For is Only me" else null }
        maxDistance = add(
            SliderSetting("maxDistance", "Max Distance for Other Players", "Other players' trails show only this close to you.", 8.0, 64.0, 32.0, 1.0)
                .unit(" blocks").group<SliderSetting>("When it shows").unavailableWhen(onlyMe),
        )
        skipTeammates = add(
            BooleanSetting("skipTeammates", "Skip Teammates", "No trails for your teammates (the same team rule as Target Aura's).", false)
                .group<BooleanSetting>("When it shows").unavailableWhen(onlyMe),
        )
        fairPlay = add(
            BooleanSetting(
                "fairPlay",
                "Fair Play",
                "Other players' trails grow only while you can see them: half a second after one goes behind cover, their trail stops and fades, so it never shows where they went.",
                true,
            ).group<BooleanSetting>("When it shows").unavailableWhen<BooleanSetting>(onlyMe).keywords("cover", "walls", "line of sight", "fair"),
        )
        add(
            object : WidgetSetting(
                "movement",
                "Movement",
                "The ways of moving your trail follows: Walking, Sprinting, In the air, Flying, Riding (on), Sneaking and Swimming (off).",
            ) {
                override fun createWidget(): Widget = MovementWidget(this@TrailsModule)
            }.keywords<WidgetSetting>("walking", "sprinting", "jumping", "air", "flying", "riding", "horse", "sneaking", "swimming", "water")
                .group<WidgetSetting>("When it shows"),
        )
        moveWalking = add(move("walking", "Walking", "The trail grows while you walk.", true))
        moveSprinting = add(move("sprinting", "Sprinting", "The trail grows while you sprint.", true))
        moveAir = add(move("air", "In the Air", "The trail grows while you jump or fall (it draws each jump's arc).", true))
        moveFlying = add(move("flying", "Flying", "The trail grows while you fly (creative). Other players' flight counts as In the air.", true))
        moveRiding = add(move("riding", "Riding", "The trail grows while you ride (horses, minecarts, boats).", true))
        moveSneaking = add(move("sneaking", "Sneaking", "The trail grows while you sneak (dimmer, see Sneak Dim).", false))
        moveSwimming = add(move("swimming", "Swimming", "The trail grows while you swim.", false))
        movement = arrayOf(moveWalking, moveSprinting, moveAir, moveFlying, moveRiding, moveSneaking, moveSwimming)
        minSpeed = add(
            SliderSetting(
                "minSpeed",
                "Minimum Speed",
                "The trail grows only above this speed (walking is 4.3 blocks/s, sprinting 5.6).",
                0.0, 8.0, 1.0, 0.1,
            ).unit(" blocks/s").group("When it shows"),
        )
        sneakDim = add(
            SliderSetting("sneakDim", "Sneak Dim", "While you sneak, trails get this much dimmer and thinner.", 0.0, 100.0, 50.0, 1.0)
                .unit("%").group<SliderSetting>("When it shows")
                .unavailableWhen(Supplier<String> { if (moveSneaking.get()) null else "Turn on Sneaking under Movement first" }),
        )
        firstPerson = add(
            BooleanSetting("firstPerson", "My Trail in First Person", "Off: your own trail is hidden in first person (it still shows in F5).", true)
                .group("When it shows"),
        )
        calm = add(
            BooleanSetting(
                "calm",
                "Calm in Combat",
                "While you fight (Target Aura has a target, or you hit someone or were hit in the last 5 s), trails fade down, then come back afterwards.",
                false,
            ).group("When it shows"),
        )
        calmOpacity = add(
            SliderSetting("calmOpacity", "Opacity in Combat", "How much of the trails stays while you fight.", 0.0, 100.0, 25.0, 5.0)
                .unit("%").group<SliderSetting>("When it shows").visibleWhen { calm.get() },
        )
        sprintBurst = add(
            BooleanSetting("sprintBurst", "Sprint Burst", "A soft puff and a thin ring at the feet when sprinting starts (at most once a second).", false)
                .group<BooleanSetting>("Extras").keywords("sprint", "puff", "ring", "dash"),
        )
        bubbles = add(
            BooleanSetting("bubbles", "Bubbles Underwater", "Small bubbles rise from the trail's anchor while it is underwater.", false)
                .group<BooleanSetting>("Extras").keywords("water", "swim", "underwater", "bubble"),
        )
        add(
            object : WidgetSetting(
                "swingTrails",
                "Weapon Swing Trails",
                "Swing trails live in Weapons (Motion › Swing Trail), one home per setting: this goes there.",
            ) {
                override fun createWidget(): Widget = SectionLinkWidget(
                    "Weapon Swing Trails",
                    "in Weapons › Motion",
                    "Swing trails live in Weapons: opens Weapons with Swing Trail shown",
                ) { openSwingTrails() }
            }.group<WidgetSetting>("Extras").keywords<WidgetSetting>("weapon", "swing", "sword", "streak", "swing trail"),
        )
        projectiles = add(
            BooleanSetting(
                "projectiles",
                "Trails on Projectiles",
                "What you shoot and throw leaves a trail too: arrows, ender pearls, snowballs, potions and more. Only your own, whatever Show For says.",
                true,
            ).group<BooleanSetting>("Projectiles")
                .keywords("projectile", "arrow", "arrows", "bow", "pearl", "ender pearl", "snowball", "egg", "potion", "fireball", "fishing rod", "shoot", "throw"),
        )
        val noShots = Supplier<String> { if (projectiles.get()) null else "Turn on Trails on Projectiles first" }
        shotStyle = add(ShotStyleSetting(this).group<ModeSetting<ShotStyle>>("Projectiles").unavailableWhen(noShots))
        shotColor = add(
            ModeSetting(
                "projectiles.colors",
                "Projectile Colors",
                "The style's own colors, or a color for each thing: teal pearls, white snowballs, potions in the color of their effect.",
                ShotColor::class.java,
                ShotColor.STYLE,
            ).group<ModeSetting<ShotColor>>("Projectiles").unavailableWhen(noShots),
        )
        shotSize = add(
            SliderSetting("projectiles.size", "Projectile Trail Size", "How thick a projectile's trail is, next to your own.", 20.0, 200.0, 100.0, 5.0)
                .unit("%").group<SliderSetting>("Projectiles").unavailableWhen(noShots),
        )
        shotLength = add(
            SliderSetting("projectiles.length", "Projectile Trail Length", "How far behind a projectile its trail reaches (the styles that draw a line; pieces stay for their own Length).", 4.0, 60.0, 20.0, 1.0)
                .unit(" blocks").group<SliderSetting>("Projectiles").unavailableWhen(noShots),
        )
        shotKinds = add(
            EnumSetSetting("projectiles.kinds", "Which Projectiles", "What leaves a trail when you shoot or throw it.", ShotKind::class.java, true, *ShotKind.values())
                .group<EnumSetSetting<ShotKind>>("Projectiles").unavailableWhen(noShots),
        )
        lighting = add(
            ModeSetting(
                "lighting",
                "Lighting",
                "Emissive: trails glow the same everywhere. Lit by the world: darker in dark places, like the blocks around them.",
                Lighting::class.java,
                Lighting.EMISSIVE,
            ).group<ModeSetting<Lighting>>("Advanced").keywords("light", "dark", "emissive", "glow"),
        )
        worldLight = WorldLight(
            "Lighting (above) is for the glowing parts; this is for the solid ones: materials (gold, brass, chrome), paper, glass and drawn strokes take the light where the trail is (block light and daylight), so a gold chain doesn't glow in a dark cave.",
            "Rose Path, Brushstroke, Wraith, and Doodle Line with Pencil",
            true,
        )
        add(worldLight.match)
        add(worldLight.minimum)
        add(worldLight.night)
        add(
            SignatureColorsWidget.setting(object : SignatureColorsWidget.Source {
                override fun selectedSignature(): Signature = getSelectedStyle().signature()

                override fun selectedStyleName(): String = style.get().displayName()
            }),
        )
        nearFade = add(
            SliderSetting(
                "nearFade",
                "Near-Camera Fade",
                "Anything of a trail closer to the camera than this fades out, so trails never block your view.",
                0.5, 3.0, 1.2, 0.1,
            ).unit(" blocks").group("Advanced"),
        )
        sampleSpacing = add(
            SliderSetting(
                "sampleSpacing",
                "Sample Spacing",
                "How far apart the path's points are recorded: smaller follows every turn, larger is lighter.",
                0.05, 0.5, 0.15, 0.01,
            ).unit(" blocks").group("Advanced"),
        )
        curveDetail = add(
            ModeSetting(
                "curveDetail",
                "Curve Detail",
                "How finely curves are drawn (more near the camera and in sharp turns).",
                CurveDetail::class.java,
                CurveDetail.MEDIUM,
            ).group("Advanced"),
        )
        maxPlayers = add(
            SliderSetting(
                "maxPlayers",
                "Max Players with Trails",
                "The most players with trails at once, nearest first; you always count, and come first.",
                1.0, 32.0, 12.0, 1.0,
            ).group<SliderSetting>("Advanced").unavailableWhen(onlyMe),
        )
        detailOthers = add(
            ModeSetting(
                "detailOthers",
                "Detail for Others",
                "How much of other players' trails is drawn: far ones with fewer curve pieces, half the pieces and no distortion, without Afterimage and Speed Lines.",
                Detail::class.java,
                Detail.REDUCED_FAR,
            ).group<ModeSetting<Detail>>("Advanced").unavailableWhen(onlyMe),
        )
        pieceCap = add(
            SliderSetting("pieceCap", "Piece Cap", "The most pieces (sparkles, prints, puffs) alive at once, for the whole section.", 200.0, 4000.0, 1500.0, 50.0)
                .group("Advanced"),
        )
    }

    internal fun openSwingTrails() {
        val weapons = Core.instance!!.modules.get("weapons")
        ZywlScreen.goTo("weapons", (weapons as? WeaponsModule)?.swingTrailSettingId())
    }

    fun getStyle(type: TrailStyle): TrailStyleBase = styles[type.ordinal]

    fun getSelectedStyle(): TrailStyleBase = styles[style.get().ordinal]

    internal fun previews(): TrailPreviews = previews

    internal fun throwPreviews(): TrailPreviews = throwPreviews

    internal fun drawsDark(s: TrailStyleBase?): Boolean = TrailPreviewControls.drawsDark(s)

    fun combinedOn(): Int = styles.count { it.on.get() }

    fun togglePill(type: TrailStyle): Boolean {
        val on = getStyle(type).on
        val allowed = if (on.get()) combinedOn() > 1 else combinedOn() < MAX_COMBINED
        if (allowed) {
            on.toggle()
        }
        return allowed
    }

    override fun getAccentColor(time: Double): Int = getSelectedStyle().color.displayColor or OPAQUE

    override fun startingLooks(): StartingLooks = looks

    override fun onTick() {
        shots.tick(Minecraft.getMinecraft())
    }

    override fun onPrepareWorld(partialTicks: Float) {
        frameNumber++
        prepared = false
        val mc = Minecraft.getMinecraft()
        val me = mc.thePlayer ?: return
        val world = mc.theWorld ?: return
        val start = System.nanoTime()
        val now = GameClock.seconds()
        val dt = min(0.1f, GameClock.dt())
        collectRunning()
        val calmTarget = if (calm.get() && Combat.fighting()) calmOpacity.getFloat() / 100.0f else 1.0f
        calmNow = approach(calmNow, calmTarget, dt / 0.5f)
        if (world !== lastWorld) {
            lastWorld = world
            otherCount = 0
            shots.clear()
        }
        frames++
        if (dt > 0.0f) {
            updates++
        }
        setUpFrame(mc, partialTicks, now, dt)
        startTestRun(mc, now)
        val showing = showFor.get()
        val own = ownTrail(me.entityId)
        if (dt > 0.0f) {
            update(own, me, partialTicks, now, dt, showing != ShowFor.OTHERS, HIDE_TIME)
        } else {
            own.pose.from(me, partialTicks, false)
        }
        pickOthers(mc, me, showing, now)
        followPicked(world, partialTicks, now, dt)
        fadeUnpicked(now, dt)
        shots.follow(partialTicks, now, dt, updates, shotStyles, shotStyleCount)
        worldLight.frame(world, partialTicks)
        lightOf(world, own)
        for (i in 0 until otherCount) {
            lightOf(world, others[i]!!)
        }
        for (i in 0 until shots.size) {
            lightOf(world, shots.trail(i))
        }
        val hidden = !firstPerson.get() && firstPersonView()
        geometryMetrics.resetFrame()
        if (!hasSomething()) {
            return
        }
        selfHidden = hidden
        preparedNow = now
        prepared = true
        passItemCount = 0
        for (k in 0 until drawnCount) {
            val st = drawn[k]!!
            if (st.passes() == 0 || st.passFailed) {
                continue
            }
            st.update(frame)
            if (k < runningCount) {
                if (!hidden) {
                    submitPass(own, st)
                }
                for (i in 0 until otherCount) {
                    submitPass(others[i], st)
                }
            }
            if (onShots(st)) {
                for (i in 0 until shots.size) {
                    if (shots.drawn(i)) submitPass(shots.trail(i), st)
                }
            }
            submitPass(null, st)
        }
        preparedMillis = (System.nanoTime() - start).toFloat() / 1000000.0f
    }

    override fun onRenderWorld(partialTicks: Float) {
        val passMillis = passClock.takeMillis()
        if (!prepared) {
            return
        }
        prepared = false
        val start = System.nanoTime()
        Textures.ensureLoaded()
        RenderState.begin()
        try {
            for (k in 0 until drawnCount) {
                val st = drawn[k]!!
                if (st.passes() != 0) {
                    continue
                }
                st.update(frame)
                if (k < runningCount) {
                    if (!selfHidden) {
                        draw(frame, self!!, st, preparedNow, calmNow)
                    }
                    for (i in 0 until otherCount) {
                        draw(frame, others[i]!!, st, preparedNow, calmNow)
                    }
                }
                if (onShots(st)) {
                    for (i in 0 until shots.size) {
                        if (shots.drawn(i)) draw(frame, shots.trail(i), st, preparedNow, calmNow)
                    }
                }
                st.renderPieces(frame)
                RenderState.additive()
            }
            extraPieces.update(frame.dt)
            renderExtras(frame)
        } finally {
            RenderState.end()
        }
        val ms = preparedMillis + (System.nanoTime() - start).toFloat() / 1000000.0f + passMillis
        renderMillis = if (renderMillis == 0.0f) ms else renderMillis + (ms - renderMillis) * 0.05f
    }

    private fun submitPass(trail: PlayerTrail?, style: TrailStyleBase) {
        if (passItemCount == passItems.size) {
            passItems = passItems.copyOf(passItemCount * 2)
        }
        val item = passItems[passItemCount] ?: TrailPassItem().also { passItems[passItemCount] = it }
        passItemCount++
        item.trail = trail
        item.style = style
        FxPasses.submit(item, passClock)
    }

    private fun ownTrail(entityId: Int): PlayerTrail {
        val current = self
        if (current != null && current.entityId == entityId) {
            return current
        }
        return PlayerTrail(entityId, true).also { self = it }
    }

    private fun lightOf(world: World, t: PlayerTrail) {
        val pose = t.pose
        val y = middleOf(t)
        t.light = frame.lightAt(pose.x, y, pose.z)
        val level = worldLight.level(world, pose.x, y, pose.z)
        t.matLight = worldLight.light(level)
        t.night = worldLight.night(level)
    }

    private fun followed(entityId: Int): PlayerTrail? {
        for (i in 0 until otherCount) {
            val o = others[i]!!
            if (o.entityId == entityId) {
                return o
            }
        }
        return null
    }

    private fun other(entityId: Int, now: Double): PlayerTrail {
        followed(entityId)?.let { return it }
        if (otherCount == others.size) {
            var weakest = 0
            for (i in 1 until otherCount) {
                if (others[i]!!.shown < others[weakest]!!.shown) {
                    weakest = i
                }
            }
            others[weakest] = others[--otherCount]
        }
        val o = PlayerTrail(entityId, false)
        o.lastSeen = now
        others[otherCount++] = o
        return o
    }

    private fun pickOthers(mc: Minecraft, me: EntityPlayer, showing: ShowFor, now: Double) {
        pickedCount = 0
        val dummy = if (now < testUntil) TestDummy.get() else null
        if (showing == ShowFor.ONLY_ME && dummy == null) {
            return
        }
        var slots = min(picked.size, maxPlayers.getInt() - (if (showing != ShowFor.OTHERS) 1 else 0))
        if (dummy != null) {
            picked[0] = dummy
            pickedDistance[0] = dummy.getDistanceSqToEntity(me)
            pickedCount = 1
            slots = max(1, slots)
            if (showing == ShowFor.ONLY_ME) {
                return
            }
        }
        val reach = maxDistance.getFloat().toDouble()
        val skip = skipTeammates.get()
        val players = mc.theWorld.playerEntities
        for (i in 0 until players.size) {
            val e = players[i]
            if (e === me || e === dummy || PlayerFilter.isNpc(e)) {
                continue
            }
            val d = e.getDistanceSqToEntity(me)
            if (d > reach * reach || skip && PlayerFilter.isTeammate(mc, e)) {
                continue
            }
            var at = pickedCount
            while (at > 0 && pickedDistance[at - 1] > d && picked[at - 1] !== dummy) {
                at--
            }
            if (at >= slots) {
                continue
            }
            for (j in min(pickedCount, slots - 1) downTo at + 1) {
                picked[j] = picked[j - 1]
                pickedDistance[j] = pickedDistance[j - 1]
            }
            picked[at] = e
            pickedDistance[at] = d
            pickedCount = min(slots, pickedCount + 1)
        }
    }

    private fun followPicked(world: World, partialTicks: Float, now: Double, dt: Float) {
        for (i in 0 until pickedCount) {
            val e = picked[i]!!
            val o = other(e.entityId, now)
            o.pickedFrame = frames
            val detail = detailOthers.get()
            o.reduced = detail == Detail.ALWAYS || detail == Detail.REDUCED_FAR && pickedDistance[i] > REDUCED_BEYOND * REDUCED_BEYOND
            o.teamColor = if (otherColor.get() == OtherColor.TEAM) PlayerFilter.teamColor(e) else 0
            val seen = inSight(world, e, o, now)
            if (dt > 0.0f) {
                update(o, e, partialTicks, now, dt, seen, if (seen) HIDE_TIME else LOST_SIGHT_TIME)
            } else {
                o.pose.from(e, partialTicks, true)
            }
        }
    }

    private fun fadeUnpicked(now: Double, dt: Float) {
        var i = 0
        while (i < otherCount) {
            val o = others[i]!!
            if (o.pickedFrame != frames) {
                if (dt > 0.0f) {
                    o.fadeTime = HIDE_TIME
                    advance(o, false, 0.0, false, o.state, now, dt, running, runningCount, updates)
                }
                if (o.shown <= 0.0f) {
                    others[i] = others[--otherCount]
                    others[otherCount] = null
                    continue
                }
            }
            i++
        }
    }

    private fun inSight(world: World, e: EntityPlayer, o: PlayerTrail, now: Double): Boolean {
        if (!fairPlay.get()) {
            o.lastSeen = now
            return true
        }
        if (o.lastSeen.isNaN()) {
            o.lastSeen = now
        }
        if (now >= o.lookAgain) {
            o.lookAgain = now + 0.25 + (o.entityId and 7) * 0.003
            val eye = Vec3(frame.eyeX, frame.eyeY, frame.eyeZ)
            if (clear(world, eye, e.posX, e.posY + e.eyeHeight, e.posZ) || clear(world, eye, e.posX, e.posY + 0.1, e.posZ)) {
                o.lastSeen = now
            }
        }
        return now - o.lastSeen <= 0.5
    }

    private fun collectRunning() {
        runningCount = runningStyles(running)
        running.copyInto(drawn, 0, 0, runningCount)
        drawnCount = runningCount
        shotStyleCount = if (projectiles.get() || shots.size > 0) shotStyles(shotStyles) else 0
        for (k in 0 until shotStyleCount) {
            if (!isDrawn(shotStyles[k]!!)) drawn[drawnCount++] = shotStyles[k]
        }
        for (i in styles.indices) {
            val runs = isDrawn(styles[i])
            if (ran[i] && !runs) {
                frame.clearPieces(styles[i].getType())
            }
            ran[i] = runs
        }
    }

    private fun isDrawn(s: TrailStyleBase): Boolean {
        for (k in 0 until drawnCount) {
            if (drawn[k] === s) {
                return true
            }
        }
        return false
    }

    private fun onShots(s: TrailStyleBase): Boolean {
        for (k in 0 until shotStyleCount) {
            if (shotStyles[k] === s) {
                return true
            }
        }
        return false
    }

    internal fun shotStyles(out: Array<TrailStyleBase?>): Int {
        val picked = shotStyle.get().trail
        if (picked != null) {
            out[0] = getStyle(picked)
            return 1
        }
        return sameStyles(out)
    }

    private fun sameStyles(out: Array<TrailStyleBase?>): Int {
        val n = runningStyles(out)
        var kept = 0
        for (k in 0 until n) {
            val s = out[k]!!
            if (s.worksOnShots()) out[kept++] = s
        }
        if (kept == 0) {
            out[kept++] = getStyle(TrailStyle.RIBBON)
        }
        return kept
    }

    internal fun sameStyle(): TrailStyleBase? {
        val n = runningStyles(mine)
        for (k in 0 until n) if (mine[k]!!.worksOnShots()) return mine[k]
        return null
    }

    internal fun firstStyle(): TrailStyleBase {
        runningStyles(mine)
        return mine[0]!!
    }

    internal fun shotTint(own: Int): Int = when {
        shotColor.get() == ShotColor.ITEM -> own
        standsIn() -> firstStyle().color.getColor(0.0f, ColorSetting.clock()) or OPAQUE
        else -> 0
    }

    private fun standsIn(): Boolean {
        if (shotStyle.get() != ShotStyle.SAME) {
            return false
        }
        for (k in 0 until runningCount) {
            if (running[k]!!.worksOnShots()) {
                return false
            }
        }
        return runningCount > 0
    }

    fun runningStyles(out: Array<TrailStyleBase?>): Int {
        var n = 0
        if (combine.get()) {
            for (s in styles) {
                if (s.on.get() && n < MAX_COMBINED) {
                    out[n++] = s
                }
            }
        }
        if (n == 0) {
            out[n++] = getSelectedStyle()
        }
        return n
    }

    fun runningCount(): Int = runningCount

    fun running(k: Int): TrailStyleBase? = running[k]

    private fun hasSomething(): Boolean {
        if (extraPieces.size() > 0 || ringCount > 0) {
            return true
        }
        for (i in 0 until shots.size) {
            if (shots.drawn(i)) {
                return true
            }
        }
        for (k in runningCount until drawnCount) {
            if (drawn[k]!!.pieceCount(frame) > 0) {
                return true
            }
        }
        for (k in 0 until runningCount) {
            val st = running[k]!!
            if (st.pieceCount(frame) > 0 || hasPath(self, st)) {
                return true
            }
            for (i in 0 until otherCount) {
                if (hasPath(others[i], st)) {
                    return true
                }
            }
        }
        return false
    }

    private fun setUpFrame(mc: Minecraft, partialTicks: Float, now: Double, dt: Float) {
        val f = frame
        f.cam.captureWorld()
        Vfx.setCamera(f.cam)
        f.viewX = mc.renderManager.viewerPosX
        f.viewY = mc.renderManager.viewerPosY
        f.viewZ = mc.renderManager.viewerPosZ
        f.eyeX = f.viewX + f.cam.posX
        f.eyeY = f.viewY + f.cam.posY
        f.eyeZ = f.viewZ + f.cam.posZ
        f.partialTicks = partialTicks
        f.dt = dt
        f.now = now
        f.colorTime = ColorSetting.clock()
        f.preview = false
        f.world = mc.theWorld
        f.nearOuter = nearFade.getFloat()
        f.nearInner = f.nearOuter * 0.4f
        f.fog = true
        f.lit = lighting.get() == Lighting.LIT
        f.updateLight()
        val scale = if (f.cam.projectionScaleY > 0.0) f.cam.projectionScaleY else 1.0 / tan(Math.toRadians(35.0))
        f.pixelsPerBlock = (mc.displayHeight * scale * 0.5).toFloat()
    }

    private fun update(p: PlayerTrail, e: EntityPlayer, partialTicks: Float, now: Double, dt: Float, allowed: Boolean, fadeTime: Float) {
        p.pose.from(e, partialTicks, !p.self)
        p.entity = e
        if (e is AbstractClientPlayer) {
            p.skin = e.locationSkin
            p.slim = e.skinType == "slim"
        }
        val canShow = allowed && !e.isDead && e.health > 0.0f && !e.isInvisible && !e.isSpectator
        p.fadeTime = fadeTime
        val tx = e.posX - e.lastTickPosX
        val ty = e.posY - e.lastTickPosY
        val tz = e.posZ - e.lastTickPosZ
        val horizontal = sqrt(tx * tx + tz * tz)
        val perTick = sqrt(horizontal * horizontal + ty * ty)
        val teleport = perTick > 4.0 || !p.self && horizontal > 2.0
        val state = flag(e.onGround, PathRecorder.ON_GROUND) or
            flag(e.isSprinting, PathRecorder.SPRINTING) or
            flag(e.isSneaking, PathRecorder.SNEAKING) or
            flag(e.isInWater, PathRecorder.IN_WATER) or
            flag(p.self && e.capabilities.isFlying, PathRecorder.FLYING) or
            flag(e.isRiding, PathRecorder.RIDING)
        advance(p, canShow, perTick, teleport, state, now, dt, running, runningCount, updates)
        extras(p, canShow, now, dt)
    }

    private fun extras(p: PlayerTrail, canShow: Boolean, now: Double, dt: Float) {
        val sprinting = (p.state and PathRecorder.SPRINTING) != 0
        val may = canShow && (!p.self || firstPerson.get() || !firstPersonView()) && !piecesFull(frame)
        if (sprintBurst.get() && may && sprinting && !p.wasSprinting && now - p.burstAt >= 1.0) {
            p.burstAt = now
            burst(p)
        }
        p.wasSprinting = sprinting
        if (bubbles.get() && may && (p.state and PathRecorder.IN_WATER) != 0) {
            blowBubbles(p, dt)
        } else {
            p.bubblesDue = 0.0f
        }
    }

    private fun firstPersonView(): Boolean {
        val mc = Minecraft.getMinecraft()
        return mc.gameSettings.thirdPersonView == 0 && mc.renderViewEntity === mc.thePlayer
    }

    private fun extrasColor(p: PlayerTrail): Int {
        val st = running[0]!!
        st.tint = p.teamColor
        st.light = if (frame.lit) p.light else 1.0f
        val c = st.colorAt(0.0f, 0.0f, p.speed, frame.colorTime, 0.0f)
        st.tint = 0
        st.light = 1.0f
        return c
    }

    private fun burst(p: PlayerTrail) {
        val c = extrasColor(p)
        val x = p.pose.x
        val y = p.pose.y
        val z = p.pose.z
        val rng = extraRng
        rng.seed(p.entityId * 31 + (frame.now * 997.0).toInt())
        for (i in 0 until 9) {
            val a = i * PI * 2.0 / 9.0 + rng.next() * 0.5
            val sp = 0.9f + rng.next() * 0.6f
            val co = cos(a).toFloat()
            val si = sin(a).toFloat()
            extraPieces.spawn(
                FxParticles.DUST,
                x + co * 0.2, y + 0.08, z + si * 0.2,
                co * sp, 0.2f + rng.next() * 0.3f, si * sp,
                0.5f + rng.next() * 0.25f, 0.26f + rng.next() * 0.14f,
            ).drag(3.0f).end(0.55f).color(ColorUtil.lerp(c, WHITE, 0.5f)).alpha(0.55f * p.shown * calmNow)
        }
        val ring = if (ringCount < RINGS) ringCount++ else oldestRing()
        ringX[ring] = x
        ringY[ring] = y + 0.03
        ringZ[ring] = z
        ringAge[ring] = 0.0f
        ringColor[ring] = c
    }

    private fun oldestRing(): Int {
        var oldest = 0
        for (i in 1 until ringCount) {
            if (ringAge[i] > ringAge[oldest]) {
                oldest = i
            }
        }
        return oldest
    }

    private fun blowBubbles(p: PlayerTrail, dt: Float) {
        val w = frame.world
        if (w == null || runningCount == 0) {
            return
        }
        running[0]!!.anchor().place(p.pose, 0, point)
        if (!water(w, point[0], point[1], point[2])) {
            p.bubblesDue = 0.0f
            return
        }
        p.bubblesDue += dt * (if (p.moveSpeed > 0.5f) 9.0f else 3.5f)
        if (p.bubblesDue < 1.0f) {
            return
        }
        val c = ColorUtil.lerp(extrasColor(p), WHITE, 0.65f)
        var top = floor(point[1]) + 1.0
        var k = 0
        while (k < 8 && water(w, point[0], top + 0.5, point[2])) {
            top += 1.0
            k++
        }
        if (p.self && firstPersonView()) {
            top = min(top, frame.eyeY - 0.4)
        }
        val height = top - 0.1 - point[1]
        if (height < 0.2) {
            p.bubblesDue = 0.0f
            return
        }
        val rng = extraRng
        while (p.bubblesDue >= 1.0f) {
            p.bubblesDue -= 1.0f
            rng.seed(p.entityId * 17 + (frame.now * 3001.0).toInt() + (p.bubblesDue * 1000.0f).toInt())
            val rise = 0.9f + rng.next() * 0.4f
            extraPieces.spawn(
                FxParticles.DROPLET,
                point[0] + rng.signed() * 0.15, point[1], point[2] + rng.signed() * 0.15,
                rng.signed() * 0.15f, rise, rng.signed() * 0.15f,
                min(2.0, height / rise).toFloat(), 0.05f + rng.next() * 0.05f,
            ).color(c).alpha(0.8f * p.shown * calmNow)
        }
    }

    private fun renderExtras(f: TrailFrame) {
        if (ringCount > 0) {
            RenderState.additive()
            var i = 0
            while (i < ringCount) {
                ringAge[i] += f.dt
                val t = ringAge[i] / 0.45f
                if (t >= 1.0f) {
                    removeRing(i)
                    continue
                }
                val r = 0.15 + Easing.outCubic(t)
                val a = (1.0f - t) * (1.0f - t) * f.fog(ringX[i], ringY[i], ringZ[i]) * calmNow
                val x = ringX[i] - f.viewX
                val y = ringY[i] - f.viewY
                val z = ringZ[i] - f.viewZ
                Vfx.flatRing(Textures.LINE_GLOW, x, y, z, r, 0.08 + 0.06 * (1.0 - t), 40, ColorUtil.mulAlpha(ringColor[i], a * 0.8f))
                Vfx.flatRing(Textures.LINE_CORE, x, y + 0.002, z, r, 0.025, 40, ColorUtil.mulAlpha(ColorUtil.core(ringColor[i]), a * 0.6f))
                i++
            }
        }
        if (extraPieces.size() > 0) {
            extraPieces.render(f.viewX, f.viewY, f.viewZ)
        }
    }

    private fun removeRing(i: Int) {
        val last = --ringCount
        ringX[i] = ringX[last]
        ringY[i] = ringY[last]
        ringZ[i] = ringZ[last]
        ringAge[i] = ringAge[last]
        ringColor[i] = ringColor[last]
    }

    internal fun advance(
        p: PlayerTrail,
        canShow: Boolean,
        perTick: Double,
        teleport: Boolean,
        state: Int,
        now: Double,
        dt: Float,
        styles: Array<TrailStyleBase?>,
        count: Int,
        update: Long,
    ) {
        if (canShow && !p.canShow) {
            for (s in p.styles) {
                if (s != null) {
                    s.since = now
                    s.frozenAt = Double.NaN
                    s.ghostUntil = Double.NaN
                }
            }
            p.shown = 1.0f
        }
        p.canShow = canShow
        if (!canShow) {
            p.shown = max(0.0f, p.shown - dt / max(0.05f, p.fadeTime))
        }
        val tickSpeed = perTick.toFloat() * 20.0f
        val teleported = teleport || p.hasLast && !p.isShot && jumped(p, tickSpeed, dt)
        p.lastX = p.pose.x
        p.lastY = p.pose.y
        p.lastZ = p.pose.z
        p.hasLast = true
        if (!teleported) {
            p.speed += (tickSpeed - p.speed) * (1.0f - exp((-dt / 0.25f).toDouble()).toFloat())
            p.moveSpeed += (tickSpeed - p.moveSpeed) * (1.0f - exp((-dt / 0.06f).toDouble()).toFloat())
        }
        p.state = state
        val on = max(0.25f, minSpeed.getFloat())
        val off = on - min(0.25f, on * 0.1f)
        val fastEnough = p.moveSpeed >= (if (p.growing) off else on)
        p.growing = canShow && !teleported && (if (p.isShot) p.flying else follows(state) && fastEnough)
        val sneaking = (state and PathRecorder.SNEAKING) != 0
        p.sneak = approach(p.sneak, if (sneaking && moveSneaking.get()) 1.0f else 0.0f, dt / 0.15f)
        feedPaths(p, teleported, now, styles, count, update)
        for (k in 0 until count) {
            val st = styles[k]!!
            whenStopped(p, p.style(st.getType()), st, now, dt)
        }
    }

    private fun jumped(p: PlayerTrail, tickSpeed: Float, dt: Float): Boolean {
        val dx = p.pose.x - p.lastX
        val dy = p.pose.y - p.lastY
        val dz = p.pose.z - p.lastZ
        return sqrt(dx * dx + dy * dy + dz * dz) > max(4.0, max(p.speed, tickSpeed) * dt * 3.0 + 1.0)
    }

    private fun follows(state: Int): Boolean = when {
        (state and PathRecorder.RIDING) != 0 -> moveRiding.get()
        (state and PathRecorder.FLYING) != 0 -> moveFlying.get()
        (state and PathRecorder.IN_WATER) != 0 -> moveSwimming.get()
        (state and PathRecorder.SNEAKING) != 0 -> moveSneaking.get()
        (state and PathRecorder.ON_GROUND) == 0 -> moveAir.get()
        (state and PathRecorder.SPRINTING) != 0 -> moveSprinting.get()
        else -> moveWalking.get()
    }

    private fun feedPaths(p: PlayerTrail, teleported: Boolean, now: Double, styles: Array<TrailStyleBase?>, count: Int, update: Long) {
        val spacing = sampleSpacing.getFloat().toDouble()
        var fedNow = 0
        for (k in 0 until count) {
            val a = styles[k]!!.anchor()
            val bit = 1 shl a.ordinal
            if ((fedNow and bit) != 0) {
                continue
            }
            fedNow = fedNow or bit
            var maxAge = 0.0f
            var maxLength = 0.0f
            for (j in 0 until count) {
                val st = styles[j]!!
                if (st.anchor() != a) {
                    continue
                }
                maxAge = max(maxAge, st.length.getFloat() * (if (st.whenStop?.get() == TrailStyleBase.WhenStop.FREEZE) 3.6f else 2.6f) + 0.5f)
                maxLength = max(maxLength, min(64.0f, st.cap(p)) + 1.0f)
            }
            for (side in 0 until a.sides(p.pose)) {
                a.place(p.pose, side, point)
                val r = p.path(a, side)
                if (p.fed[a.ordinal] != update - 1L) {
                    r.breakRun()
                }
                if (p.isShot && r.attached()) {
                    fillFlight(r, p, now, max(spacing, SHOT_SPACING))
                }
                if (teleported) {
                    r.breakRun()
                } else if (p.growing) {
                    r.feed(point[0], point[1], point[2], now, p.speed, p.pose.bodyYaw, p.state, spacing, true)
                } else if (r.attached()) {
                    r.finish(point[0], point[1], point[2], now, p.speed, p.pose.bodyYaw, p.state)
                }
                r.expire(now, maxAge.toDouble(), maxLength.toDouble(), r.sinceLast(point[0], point[1], point[2]))
            }
            p.fed[a.ordinal] = update
        }
    }

    private fun fillFlight(r: PathRecorder, p: PlayerTrail, now: Double, gap: Double) {
        val last = r.count() - 1
        val since = r.time(last)
        val corners = if (p.via == null) 0 else p.viaCount
        var whole = 0.0
        for (leg in 0..corners) {
            legTo(p, leg, corners)
            whole += if (leg == 0) r.sinceLast(corner[0], corner[1], corner[2]) else length(before, corner)
            corner.copyInto(before)
        }
        if (whole < 1.0E-6) return
        before[0] = r.x(last)
        before[1] = r.y(last)
        before[2] = r.z(last)
        var far = 0.0
        for (leg in 0..corners) {
            legTo(p, leg, corners)
            val long = length(before, corner)
            val n = min(MOST_BETWEEN, (long / gap).toInt())
            for (k in 1..n) {
                val u = k * gap / long
                val t = since + (now - since) * min(1.0, (far + long * u) / whole)
                r.feed(
                    before[0] + (corner[0] - before[0]) * u, before[1] + (corner[1] - before[1]) * u, before[2] + (corner[2] - before[2]) * u,
                    t, p.speed, p.pose.bodyYaw, p.state, 0.0, true,
                )
            }
            far += long
            if (leg < corners) {
                val t = since + (now - since) * min(1.0, far / whole)
                r.feed(corner[0], corner[1], corner[2], t, p.speed, p.pose.bodyYaw, p.state, gap * 0.5, true)
            }
            corner.copyInto(before)
        }
    }

    private fun legTo(p: PlayerTrail, leg: Int, corners: Int) {
        if (leg == corners) point.copyInto(corner) else p.via!!.copyInto(corner, 0, leg * 3, leg * 3 + 3)
    }

    private fun length(a: DoubleArray, b: DoubleArray): Double {
        val dx = b[0] - a[0]
        val dy = b[1] - a[1]
        val dz = b[2] - a[2]
        return sqrt(dx * dx + dy * dy + dz * dz)
    }

    private fun whenStopped(p: PlayerTrail, s: PlayerTrail.StyleState, st: TrailStyleBase, now: Double, dt: Float) {
        val grow = p.growing
        s.head = if (grow) min(1.0f, s.head + dt / HEAD_IN) else max(0.0f, s.head - dt / HEAD_OUT)
        if (st.whenStop == null) {
            s.grew = grow
            s.alpha = 1.0f
            if (grow) {
                s.maxAge = st.lengthNow(p.speed)
            }
            return
        }
        val mode = st.whenStop.get()
        if (s.hasGhost()) {
            s.ghostAlpha = if (s.ghostFrozenAt.isNaN()) s.ghostAlpha - dt / FADE_OUT_TIME else frozenAlpha(st, s.ghostFrozenAt, now)
            if (s.ghostAlpha <= 0.0f) {
                s.ghostUntil = Double.NaN
            }
        }
        val grew = s.grew
        s.grew = grow
        if (grow) {
            if (!grew) {
                startAgain(s, mode, now)
            }
            s.maxAge = st.lengthNow(p.speed)
        } else {
            when (mode) {
                TrailStyleBase.WhenStop.FADE -> s.alpha = max(0.0f, s.alpha - dt / FADE_OUT_TIME)
                TrailStyleBase.WhenStop.RETRACT -> {
                    if (s.retract <= 0.0f) {
                        s.retractFrom = max(s.length[0], s.length[1])
                    }
                    s.retract = min(1.0f, s.retract + dt / RETRACT_TIME)
                    if (s.retract >= 1.0f) {
                        s.alpha = 0.0f
                    }
                }
                TrailStyleBase.WhenStop.FREEZE -> {
                    if (s.frozenAt.isNaN()) {
                        s.frozenAt = now
                    }
                    s.alpha = frozenAlpha(st, s.frozenAt, now)
                }
            }
            if (s.alpha <= 0.0f) {
                s.since = now
            }
        }
        if (p.shown <= 0.0f) {
            s.since = now
            s.ghostUntil = Double.NaN
        }
    }

    private fun startAgain(s: PlayerTrail.StyleState, mode: TrailStyleBase.WhenStop, now: Double) {
        val left = s.alpha > 0.01f && s.retract <= 0.0f && s.since < now
        if (left && mode != TrailStyleBase.WhenStop.RETRACT) {
            s.ghostSince = s.since
            s.ghostUntil = now
            s.ghostAlpha = s.alpha
            s.ghostFrozenAt = if (mode == TrailStyleBase.WhenStop.FREEZE) s.frozenAt else Double.NaN
            s.ghostMaxAge = s.maxAge
        }
        s.since = now
        s.alpha = 1.0f
        s.retract = 0.0f
        s.frozenAt = Double.NaN
    }

    internal fun draw(f: TrailFrame, p: PlayerTrail, st: TrailStyleBase, now: Double, strength: Float) {
        if (!p.isShot || f.nearOuter <= 0.0f) {
            drawTrail(f, p, st, now, strength)
            return
        }
        val inner = f.nearInner
        val outer = f.nearOuter
        f.nearOuter = max(outer, SHOT_NEAR)
        f.nearInner = f.nearOuter * 0.3f
        try {
            drawTrail(f, p, st, now, strength)
        } finally {
            f.nearInner = inner
            f.nearOuter = outer
        }
    }

    private fun drawTrail(f: TrailFrame, p: PlayerTrail, st: TrailStyleBase, now: Double, strength: Float) {
        val a = st.anchor()
        val s = p.style(st.getType())
        val common = p.shown * strength * (1.0f - sneakDim.getFloat() / 100.0f * p.sneak)
        if (common <= 0.002f) {
            return
        }
        val smoothing = if (st.smoothing != null) st.smoothing.getFloat() / 100.0f else 0.0f
        val detail = max(0, curveDetail.get().ordinal - (if (p.reduced) 1 else 0))
        val cap = st.cap(p)
        val maxAlong = if (s.retract > 0.0f) min(cap, s.retractFrom * (1.0f - Easing.inOutSine(s.retract))) else cap
        val alpha = s.alpha * common
        val kept = shapeItem
        kept?.startShapes(p, st)
        for (side in 0 until a.sides(p.pose)) {
            val r = p.paths[a.ordinal][side]
            if (r == null || r.count() == 0) {
                continue
            }
            a.place(p.pose, side, point)
            val attached = r.attached() && p.growing
            if (st.whenStop == null) {
                if (alpha > 0.002f && (attached || s.head > 0.004f)) {
                    shape.runs = 0
                    shape.length = 0.0f
                    drawSide(f, p, st, s, r, side, attached, false, alpha, s.maxAge)
                }
                continue
            }
            if (s.hasGhost() && s.ghostAlpha * common > 0.002f) {
                val slot = side * 2 + 1
                if (kept == null || !kept.restoreShape(slot)) {
                    shape.build(
                        r, point[0], point[1], point[2], false, p.speed,
                        if (s.ghostFrozenAt.isNaN()) now else s.ghostFrozenAt, s.ghostSince, s.ghostUntil, s.ghostMaxAge,
                        cap, smoothing, detail, f.eyeX, f.eyeY, f.eyeZ,
                    )
                    kept?.keepShape(slot)
                }
                if (shape.runs > 0) {
                    drawSide(f, p, st, s, r, side, false, true, s.ghostAlpha * common, s.ghostMaxAge)
                }
            }
            if (alpha <= 0.002f && s.head <= 0.004f) {
                continue
            }
            val slot = side * 2
            if (kept == null || !kept.restoreShape(slot)) {
                shape.build(
                    r, point[0], point[1], point[2], attached, p.speed,
                    if (s.frozenAt.isNaN()) now else s.frozenAt, s.since, Double.POSITIVE_INFINITY, s.maxAge,
                    maxAlong, smoothing, detail, f.eyeX, f.eyeY, f.eyeZ,
                )
                kept?.keepShape(slot)
            }
            s.length[side] = shape.length
            if (shape.runs > 0 || s.head > 0.004f) {
                drawSide(f, p, st, s, r, side, attached, false, alpha, s.maxAge)
            }
        }
    }

    internal fun drawInPass(f: TrailFrame, trail: PlayerTrail?, st: TrailStyleBase, clock: Double, pass: FxPass) {
        val before = drawingPass
        drawingPass = pass
        try {
            drawTrailOrPieces(f, trail, st, clock, 1.0f, pass)
        } finally {
            drawingPass = before
        }
    }

    private fun drawTrailOrPieces(f: TrailFrame, trail: PlayerTrail?, st: TrailStyleBase, clock: Double, strength: Float, pass: FxPass) {
        if (trail == null) {
            st.piecesState()
            st.renderPiecesPass(f, pass)
        } else {
            draw(f, trail, st, clock, strength)
        }
    }

    private fun drawSide(
        f: TrailFrame,
        p: PlayerTrail,
        st: TrailStyleBase,
        s: PlayerTrail.StyleState,
        r: PathRecorder,
        side: Int,
        attached: Boolean,
        ghost: Boolean,
        alpha: Float,
        maxAge: Float,
    ) {
        p.shape = shape
        p.path = r
        p.side = side
        p.headX = point[0]
        p.headY = point[1]
        p.headZ = point[2]
        p.attached = attached
        p.ghost = ghost
        p.alpha = alpha
        p.widthScale = (1.0f - 0.5f * sneakDim.getFloat() / 100.0f * p.sneak) * p.scale
        p.maxAge = maxAge
        p.style = s
        st.tint = p.teamColor
        st.light = if (f.lit) p.light else 1.0f
        st.matLight = if (f.preview) 1.0f else p.matLight
        st.night = if (f.preview) worldLight.previewNight() else p.night
        val pass = drawingPass
        val firstDraw = pass == null || (st.passes() and (pass.bit() - 1)) == 0
        if (!f.preview && p.self && !p.isShot && firstDraw) {
            geometryMetrics.measure(shape)
            if (attached && shape.runs > 0) {
                val last = shape.runEnd[shape.runs - 1] - 1
                geometryMetrics.measureHeadGap(shape.x[last] - point[0], shape.y[last] - point[1], shape.z[last] - point[2])
            }
        }
        if (pass != null) {
            st.renderPass(p, f, pass)
        } else {
            st.render(p, f)
        }
    }

    fun piecesFull(f: TrailFrame): Boolean =
        if (f.preview) f.allPieces() >= max(60, pieceCap.getInt() / 10) else f.allPieces() + extraPieces.size() >= pieceCap.getInt()

    override fun onWorldChange() {
        clearAll()
        for (st in styles) {
            st.passFailed = false
        }
    }

    override fun onDisable() {
        clearAll()
    }

    private fun clearAll() {
        self = null
        others.fill(null)
        otherCount = 0
        shots.clear()
        frame.clearPieces(null)
        extraPieces.clear()
        ringCount = 0
        calmNow = 1.0f
        testUntil = Double.NEGATIVE_INFINITY
    }

    override fun hasTestAction(): Boolean = true

    override val testTooltip: String
        get() = testUnavailable()
            ?: "Closes the menu, then your test dummy runs a circle around you for 5 seconds with the styles that run (shown whatever Show For says)"

    override fun testUnavailable(): String? {
        val mc = Minecraft.getMinecraft()
        return if (mc.theWorld != null && !mc.isSingleplayer) "Singleplayer only: the test dummy exists only on your screen" else null
    }

    override fun runTest() {
        testAt = ClientClock.millis() + 250L
    }

    private fun startTestRun(mc: Minecraft, now: Double) {
        if (testAt == 0L || ClientClock.millis() < testAt || mc.currentScreen != null) {
            return
        }
        testAt = 0L
        if (TestDummy.runAround(mc, (TEST_SECONDS * 1000.0).toLong(), false)) {
            testUntil = now + TEST_SECONDS + 1.5
        }
    }

    fun piecesForTest(type: TrailStyle): Int = getStyle(type).pieceCount(frame)

    fun worldFrameForTest(): TrailFrame = frame

    fun selfForTest(): PlayerTrail? = self

    fun selfShownForTest(): Float = self?.shown ?: 0.0f

    fun selfLightForTest(): Float = self?.light ?: 1.0f

    fun extrasForTest(): String = "${extraPieces.size()} pieces, $ringCount ring(s)"

    fun openSwingTrailsForTest() {
        openSwingTrails()
    }

    fun otherForTest(entityId: Int): PlayerTrail? = followed(entityId)

    fun othersForTest(): String = "$otherCount followed, $pickedCount picked"

    fun otherStateForTest(entityId: Int): String {
        val o = followed(entityId) ?: return "no trail"
        val pick = if (o.pickedFrame == frames) "picked" else "not picked"
        val show = if (o.canShow) "may show" else "may not show"
        val strength = String.format(Locale.ROOT, "%.2f", o.shown)
        val team = if (o.teamColor == 0) "none" else ColorUtil.toHex(o.teamColor)
        return "$pick, $show, strength $strength, growing ${o.growing}, reduced ${o.reduced}, team color $team"
    }

    fun shotsForTest(): String {
        val out = StringBuilder("${shots.size} shot(s)")
        for (i in 0 until shots.size) {
            val t = shots.trail(i)
            val points = t.paths.sumOf { row -> row.sumOf { it?.count() ?: 0 } }
            out.append(String.format(Locale.ROOT, "; %s %.1f blocks/s, %d points at %.1f %.1f %.1f", if (t.flying) "flying" else "fading", t.speed, points, t.pose.x, t.pose.y, t.pose.z))
        }
        return out.toString()
    }

    fun previewButtonForTest(move: Boolean, i: Int) {
        TrailPreviewControls.pressForTest(previews, id, move, i)
    }

    fun previewDayForTest(): Boolean = previews.day

    fun drawsDarkForTest(type: TrailStyle): Boolean = drawsDark(getStyle(type))

    fun previewMillisForTest(): Float = previews.drawMillisForTest()

    fun cardSamplesForTest(type: TrailStyle): Int {
        val card = previews.cardForTest(type) ?: return 0
        return card.trail.paths[getStyle(type).anchor().ordinal][0]?.count() ?: 0
    }

    fun renderMillisForTest(): Float = renderMillis

    fun drawnPointsForTest(): Int = geometryMetrics.drawnPoints

    fun longestSegmentForTest(): Float = geometryMetrics.longestSegment

    fun longestWhereForTest(): String = geometryMetrics.longestWhere()

    fun headGapForTest(): Float = geometryMetrics.headGap

    fun heightForTest(): Float = geometryMetrics.height()

    fun calmForTest(): Float = calmNow

    fun colorForTest(): Int = ColorUtil.withAlpha(getSelectedStyle().color.displayColor, 255)

    enum class CurveDetail(private val label: String, private val details: String) : Displayable {
        LOW("Low", "Fewest pieces per curve"),
        MEDIUM("Medium", "Smooth curves"),
        HIGH("High", "The smoothest curves, up close"),
        ;

        override fun displayName(): String = label

        override fun description(): String = details
    }

    enum class ShowFor(private val label: String, private val details: String) : Displayable {
        ONLY_ME("Only me", "Only your own trail"),
        ALL("All players", "Yours and the players' around you"),
        OTHERS("Only others", "The players' around you, not yours"),
        ;

        override fun displayName(): String = label

        override fun description(): String = details
    }

    enum class OtherColor(private val label: String, private val details: String) : Displayable {
        SAME("Same as mine", "Other players' trails look like yours"),
        TEAM("Team color", "Each player's trail takes their scoreboard team's color (yours when they have none)"),
        ;

        override fun displayName(): String = label

        override fun description(): String = details
    }

    enum class ShotColor(private val label: String, private val details: String) : Displayable {
        STYLE("As the style", "The colors of the trail's style"),
        ITEM("One for each", "Teal pearls, white snowballs, potions in the color of their effect"),
        ;

        override fun displayName(): String = label

        override fun description(): String = details
    }

    enum class Detail(private val label: String, private val details: String) : Displayable {
        FULL("Full", "Every trail in full detail"),
        REDUCED_FAR(
            "Reduced beyond 16 blocks",
            "Far trails get fewer curve pieces, half the pieces and no distortion; Afterimage and Speed Lines are off there",
        ),
        ALWAYS("Always reduced", "Other players' trails are always drawn with less"),
        ;

        override fun displayName(): String = label

        override fun description(): String = details
    }

    enum class Lighting(private val label: String, private val details: String) : Displayable {
        EMISSIVE("Emissive", "Trails glow the same everywhere"),
        LIT("Lit by the world", "Trails are darker in dark places, like the blocks around them"),
        ;

        override fun displayName(): String = label

        override fun description(): String = details
    }

    private inner class TrailPassItem : PassItem {
        lateinit var style: TrailStyleBase
        var trail: PlayerTrail? = null
        private val shapes = arrayOfNulls<TrailShape.Saved>(SHAPE_SLOTS)
        private val shapeKept = BooleanArray(SHAPE_SLOTS)
        private var shapesTrail: PlayerTrail? = null
        private var shapesStyle: TrailStyleBase? = null
        private var shapesFrame = -1L

        fun startShapes(p: PlayerTrail, st: TrailStyleBase) {
            if (shapesFrame == frameNumber && shapesTrail === p && shapesStyle === st) {
                return
            }
            shapesFrame = frameNumber
            shapesTrail = p
            shapesStyle = st
            shapeKept.fill(false)
        }

        fun restoreShape(slot: Int): Boolean {
            if (!shapeKept[slot]) {
                return false
            }
            shape.restore(shapes[slot]!!)
            return true
        }

        fun keepShape(slot: Int) {
            shape.save(shapes[slot] ?: TrailShape.Saved().also { shapes[slot] = it })
            shapeKept[slot] = true
        }

        override fun passes(): Int = style.passes()

        override fun drawPass(pass: FxPass) {
            drawingPass = pass
            shapeItem = if (style.passes().countOneBits() > 1) this else null
            try {
                drawTrailOrPieces(frame, trail, style, preparedNow, calmNow, pass)
            } finally {
                drawingPass = null
                shapeItem = null
            }
        }

        override fun passFailed() {
            style.passFailed = true
        }

        override fun passDistanceSq(): Double {
            val pose = trail?.pose ?: return 0.0
            val dx = pose.x - frame.eyeX
            val dy = middleOf(trail!!) - frame.eyeY
            val dz = pose.z - frame.eyeZ
            return dx * dx + dy * dy + dz * dz
        }
    }

    companion object {
        const val MAX_COMBINED = 3
        private const val REDUCED_BEYOND = 16.0
        private const val MAX_TRACKED = 48
        private const val MAX_PICKED = 32
        private const val TEST_SECONDS = 5.0
        private const val HEAD_IN = 0.15f
        private const val HEAD_OUT = 0.4f
        private const val FADE_OUT_TIME = 0.4f
        private const val RETRACT_TIME = 0.5f
        private const val HIDE_TIME = 0.3f
        private const val LOST_SIGHT_TIME = 0.5f
        private const val RINGS = 32
        private const val SHAPE_SLOTS = 4
        private const val SHOT_SPACING = 0.3
        private const val MOST_BETWEEN = 64
        private const val SHOT_NEAR = 5.0f
        private const val OPAQUE = 0xFF000000.toInt()
        private const val WHITE = 0xFFFFFFFF.toInt()

        private fun move(key: String, name: String, description: String, on: Boolean): BooleanSetting =
            BooleanSetting("move.$key", name, description, on).group<BooleanSetting>("When it shows").nested()

        private fun flag(on: Boolean, bit: Int): Int = if (on) bit else 0

        private fun middleOf(t: PlayerTrail): Double = t.pose.y + (if (t.isShot) 0.0 else 0.9)

        private fun approach(v: Float, target: Float, step: Float): Float = if (v < target) min(target, v + step) else max(target, v - step)

        private fun frozenAlpha(st: TrailStyleBase, since: Double, now: Double): Float =
            st.fade(((now - since) / max(0.05f, st.length.getFloat())).toFloat())

        private fun clear(w: World, from: Vec3, x: Double, y: Double, z: Double): Boolean {
            val hit = w.rayTraceBlocks(from, Vec3(x, y, z), false, true, false)
            return hit == null || hit.typeOfHit != MovingObjectPosition.MovingObjectType.BLOCK
        }

        private fun water(w: World, x: Double, y: Double, z: Double): Boolean = w.getBlockState(BlockPos(x, y, z)).block.material === Material.water

        private fun hasPath(p: PlayerTrail?, st: TrailStyleBase): Boolean {
            if (p == null) {
                return false
            }
            val a = st.anchor()
            for (side in 0 until a.sides(p.pose)) {
                val r = p.paths[a.ordinal][side]
                if (r != null && r.count() > 0) {
                    return true
                }
            }
            return false
        }
    }
}
