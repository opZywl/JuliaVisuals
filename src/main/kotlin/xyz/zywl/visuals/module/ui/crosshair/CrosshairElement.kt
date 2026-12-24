/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.ui.crosshair

import com.google.gson.JsonObject
import java.util.IdentityHashMap
import java.util.function.BooleanSupplier
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt
import net.minecraft.client.Minecraft
import net.minecraft.client.entity.EntityPlayerSP
import net.minecraft.client.gui.Gui
import net.minecraft.client.gui.ScaledResolution
import net.minecraft.client.renderer.GlStateManager
import net.minecraft.entity.Entity
import net.minecraft.entity.EntityLivingBase
import net.minecraft.entity.player.EntityPlayer
import net.minecraft.inventory.IInventory
import net.minecraft.item.ItemAxe
import net.minecraft.item.ItemBlock
import net.minecraft.item.ItemBow
import net.minecraft.item.ItemBucketMilk
import net.minecraft.item.ItemEgg
import net.minecraft.item.ItemEnderEye
import net.minecraft.item.ItemEnderPearl
import net.minecraft.item.ItemExpBottle
import net.minecraft.item.ItemFishingRod
import net.minecraft.item.ItemFood
import net.minecraft.item.ItemPotion
import net.minecraft.item.ItemSnowball
import net.minecraft.item.ItemStack
import net.minecraft.item.ItemSword
import net.minecraft.util.MovingObjectPosition
import org.lwjgl.input.Keyboard
import org.lwjgl.input.Mouse
import org.lwjgl.opengl.GL11
import xyz.zywl.visuals.compat.RenderGameOverlayEvent
import xyz.zywl.visuals.core.ClientClock
import xyz.zywl.visuals.core.Core
import xyz.zywl.visuals.core.GameClock
import xyz.zywl.visuals.core.HitConfirmer
import xyz.zywl.visuals.gui.Ui
import xyz.zywl.visuals.gui.ZywlScreen
import xyz.zywl.visuals.hud.HudGl
import xyz.zywl.visuals.hud.ScreenProjection
import xyz.zywl.visuals.module.MiniSection
import xyz.zywl.visuals.module.hit.HitMeasurer
import xyz.zywl.visuals.module.kill.KillEffectsModule
import xyz.zywl.visuals.module.ui.UiElement
import xyz.zywl.visuals.module.ui.UiModule
import xyz.zywl.visuals.module.watermark.IslandIcons
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.setting.BooleanSetting
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.Displayable
import xyz.zywl.visuals.setting.ModeSetting
import xyz.zywl.visuals.setting.Setting
import xyz.zywl.visuals.setting.SliderSetting

class CrosshairElement(module: UiModule, section: MiniSection) : UiElement(module, section) {
    internal val defs = Array(COUNT) { CrosshairDef.stored(definitionKind(it)) }
    internal lateinit var editor: CrosshairDef
    private val editorState = CrosshairEditorState(defs)
    private lateinit var store: CrosshairDefinitionStore
    internal lateinit var profiles: CrosshairProfiles
    internal val markers = HitMarkers()
    internal lateinit var show: BooleanSetting
    internal val uses = arrayOfNulls<ModeSetting<Use>>(ItemKind.values().size)
    internal lateinit var aiming: BooleanSetting
    internal lateinit var zoom: ModeSetting<ZoomUse>
    internal lateinit var hideSprinting: BooleanSetting
    internal lateinit var hitMarker: BooleanSetting
    internal lateinit var killMarker: BooleanSetting
    internal lateinit var hitStyle: ModeSetting<HitMarkers.HitStyle>
    internal lateinit var killStyle: ModeSetting<HitMarkers.KillStyle>
    internal lateinit var hitPosition: ModeSetting<HitMarkers.Position>
    internal lateinit var hitSize: SliderSetting
    internal lateinit var hitThickness: SliderSetting
    internal lateinit var hitDuration: SliderSetting
    internal lateinit var killSize: SliderSetting
    internal lateinit var killDuration: SliderSetting
    internal lateinit var hitColor: ColorSetting
    internal lateinit var critColor: ColorSetting
    internal lateinit var killColor: ColorSetting
    internal lateinit var rxTarget: BooleanSetting
    internal lateinit var rxClick: BooleanSetting
    internal lateinit var rxBow: BooleanSetting
    internal lateinit var rxMove: BooleanSetting
    internal lateinit var rxLow: BooleanSetting
    internal lateinit var rxBlock: BooleanSetting
    internal lateinit var rxTargetPlayer: ColorSetting
    internal lateinit var rxTargetMob: ColorSetting
    internal lateinit var rxClickColor: ColorSetting
    internal lateinit var rxBowColor: ColorSetting
    internal lateinit var rxMoveColor: ColorSetting
    internal lateinit var rxLowColor: ColorSetting
    internal lateinit var rxBlockColor: ColorSetting
    internal lateinit var rxTargetStrength: SliderSetting
    internal lateinit var rxClickStrength: SliderSetting
    internal lateinit var rxBowStrength: SliderSetting
    internal lateinit var rxMoveStrength: SliderSetting
    internal lateinit var rxLowStrength: SliderSetting
    internal lateinit var rxBlockStrength: SliderSetting
    internal lateinit var rxLowHearts: SliderSetting
    internal lateinit var thirdPerson: ModeSetting<ThirdPerson>
    internal lateinit var f3: ModeSetting<F3>
    private val state = CrosshairState()
    private val rx = CrosshairRenderer.Reactions()
    private var shown: CrosshairDef? = null
    private var leaving: CrosshairDef? = null
    private var shownSet = false
    private var morph = 1.0f
    private var lastFrame = 0L
    private var clickWasDown = false
    private var bowFullSince = 0L
    private var savedPx = 0.0f
    private var drewThisFrame = false
    private val crits = IdentityHashMap<HitConfirmer.Attack, Boolean>()
    private var lastHitTarget: Entity? = null
    private var lastHitNanos = 0L
    private var warning: String? = null
    internal var situationForTest = -1
    internal var zoomForTest = false
    private var moveForTest = -1.0f
    private var clickForTest = -1.0f
    private var targetForTest = -1.0f
    private var lowForTest = -1.0f
    private var blockForTest = -1.0f
    internal var lastPreview: CrosshairPreviewWidget? = null
    private var morphSlowForTest = 1.0f
    private var costMs = -1.0f

    override fun addSettings() {
        val top = section.name
        own(CrosshairEditorRows.preview(this), top)
        show = own(
            BooleanSetting("crosshair.show", "Show Crosshair", "Off: no crosshair at all, vanilla's included (hit markers still show).", true)
                .keywords("crosshair", "hide crosshair"),
            top,
        )
        editor = CrosshairDef(CrosshairDef.Kind.MAIN, "crosshair.", CrosshairStyleSetting(this))
        CrosshairEditorRows.registerDefinitions(this, module, section, editor, ::editorChanged) {
            editor.style.get() != CrosshairStyle.VANILLA
        }
        addSituationalSettings()
        addMarkerSettings()
        addReactionSettings()
        profiles = CrosshairProfiles(this)
        own(profiles.nameSetting(), PROFILES)
        own(CrosshairEditorRows.profiles(this), PROFILES)
        thirdPerson = own(
            ModeSetting("crosshair.thirdPerson", "Third Person", "The crosshair in third person.", ThirdPerson::class.java, ThirdPerson.SHOW)
                .keywords("f5", "third person"),
            MORE,
        )
        f3 = own(
            ModeSetting("crosshair.f3", "With F3", "With the debug screen open.", F3::class.java, F3.VANILLA)
                .keywords("f3", "debug", "axes"),
            MORE,
        )
        store = own(
            CrosshairDefinitionStore(defs, ::key, ::loadEditor) {
                imageRemoved()
                editorState.definitionImageRemoved()
            },
            top,
        )
        own(profiles.store(), top)
        profiles.captureDefaults()
        Core.instance!!.hitConfirmer.addListener(object : HitConfirmer.Listener {
            override fun onConfirmedHit(attack: HitConfirmer.Attack) {
                confirmedHit(attack)
            }
        })
        KillEffectsModule.addKillListener {
            if (on()) {
                markers.kill(ClientClock.nanos())
            }
        }
    }

    private fun addSituationalSettings() {
        for (kind in ItemKind.values()) {
            val use = own(
                ModeSetting(
                    "crosshair.use.${kind.id}",
                    kind.title,
                    "${kind.description}: the main crosshair, one of its own, or none.",
                    Use::class.java,
                    Use.MAIN,
                ).keywords<ModeSetting<Use>>("situational", "per item", "held item"),
                SITUATIONAL,
            )
            uses[kind.ordinal] = use
            use.addListener { useChanged(1 + kind.ordinal) }
        }
        aiming = own(
            BooleanSetting(
                "crosshair.aiming",
                "Aiming Crosshair",
                "While you draw a bow: a crosshair of its own (a reticle with the charge ring at first).",
                true,
            ).keywords("bow", "aim", "ads", "aim down sights"),
            SITUATIONAL,
        )
        aiming.addListener { useChanged(AIMING) }
        zoom = own(
            ModeSetting(
                "crosshair.zoom",
                "While Zoomed",
                "With OptiFine's zoom or any zoom mod (the view narrower than half of normal).",
                ZoomUse::class.java,
                ZoomUse.OWN,
            ).keywords("zoom", "optifine", "sniper", "scope"),
            SITUATIONAL,
        )
        zoom.addListener { useChanged(ZOOMED) }
        hideSprinting = own(
            BooleanSetting("crosshair.hideSprinting", "Hide While Sprinting", "No crosshair while you sprint, like many shooters.", false)
                .keywords("sprint", "run"),
            SITUATIONAL,
        )
    }

    private fun addMarkerSettings() {
        hitMarker = own(
            BooleanSetting("crosshair.hit", "Hit Marker", "A short mark on each hit the server confirms.", true)
                .keywords("hitmarker", "hit marker", "hit confirm"),
            HIT_MARKERS,
        )
        val hitOn = BooleanSupplier { hitMarker.get() }
        hitStyle = own(
            ModeSetting(
                "crosshair.hitStyle",
                "Hit Style",
                "What a hit marker looks like.",
                HitMarkers.HitStyle::class.java,
                HitMarkers.HitStyle.CLASSIC_X,
            ).visibleWhen(hitOn),
            HIT_MARKERS,
        )
        hitSize = own(
            SliderSetting("crosshair.hitSize", "Hit Size", "How big a hit marker is (pixels at 1080p).", 2.0, 20.0, 6.0, 0.5)
                .unit(" px").visibleWhen(hitOn),
            HIT_MARKERS,
        )
        hitThickness = own(
            SliderSetting("crosshair.hitThickness", "Hit Thickness", "How thick its lines are.", 0.5, 5.0, 1.5, 0.5)
                .unit(" px").visibleWhen(hitOn),
            HIT_MARKERS,
        )
        hitColor = own(
            ColorSetting("crosshair.hitColor", "Hit Color", "A normal hit's color.", ColorSetting.Mode.STATIC, WHITE, WHITE, 1.0)
                .visibleWhen(hitOn),
            HIT_MARKERS,
        )
        critColor = own(
            fixedColor("crosshair.critColor", "Crit Color", "A critical hit's color (crits are a bit bigger too).", CRIT_COLOR, hitOn)
                .keywords("critical", "gold"),
            HIT_MARKERS,
        )
        hitDuration = own(
            SliderSetting(
                "crosshair.hitDuration",
                "Hit Duration",
                "How long a hit marker shows; rapid hits refresh it and grow it a little (a combo).",
                80.0, 400.0, 150.0, 10.0,
            ).unit(" ms").visibleWhen<SliderSetting>(hitOn).keywords("combo"),
            HIT_MARKERS,
        )
        hitPosition = own(
            ModeSetting(
                "crosshair.hitPosition",
                "Hit Position",
                "Round the crosshair, or where the hit landed on the target.",
                HitMarkers.Position::class.java,
                HitMarkers.Position.ON_CROSSHAIR,
            ).visibleWhen(hitOn),
            HIT_MARKERS,
        )
        killMarker = own(
            BooleanSetting("crosshair.kill", "Kill Marker", "A bigger mark on your kills.", true)
                .keywords("kill marker", "kill confirm", "skull"),
            HIT_MARKERS,
        )
        val killOn = BooleanSupplier { killMarker.get() }
        killStyle = own(
            ModeSetting(
                "crosshair.killStyle",
                "Kill Style",
                "What a kill marker looks like.",
                HitMarkers.KillStyle::class.java,
                HitMarkers.KillStyle.RED_X,
            ).visibleWhen(killOn),
            HIT_MARKERS,
        )
        killSize = own(
            SliderSetting("crosshair.killSize", "Kill Size", "How big a kill marker is (pixels at 1080p).", 3.0, 24.0, 9.0, 0.5)
                .unit(" px").visibleWhen(killOn),
            HIT_MARKERS,
        )
        killColor = own(fixedColor("crosshair.killColor", "Kill Color", "A kill marker's color.", KILL_COLOR, killOn), HIT_MARKERS)
        killDuration = own(
            SliderSetting("crosshair.killDuration", "Kill Duration", "How long a kill marker shows.", 150.0, 900.0, 450.0, 10.0)
                .unit(" ms").visibleWhen(killOn),
            HIT_MARKERS,
        )
    }

    private fun addReactionSettings() {
        rxTarget = own(
            BooleanSetting(
                "crosshair.rx.target",
                "On Target",
                "With a player or mob under it, within reach: its color changes and its shape reacts " +
                    "(the gap closes, brackets snap in, spinners speed up).",
                true,
            ).keywords("target", "enemy", "aim"),
            REACTIONS,
        )
        val targetOn = BooleanSupplier { rxTarget.get() }
        rxTargetPlayer = own(fixedColor("crosshair.rx.targetPlayer", "Player Color", "On a player.", PLAYER_COLOR, targetOn), REACTIONS)
        rxTargetMob = own(fixedColor("crosshair.rx.targetMob", "Mob Color", "On a mob.", MOB_COLOR, targetOn), REACTIONS)
        rxTargetStrength = own(strength("crosshair.rx.targetStrength", targetOn), REACTIONS)
        rxClick = own(
            BooleanSetting(
                "crosshair.rx.click",
                "Click Pulse",
                "A small pulse on every attack click (Classic uses its Click Error instead).",
                true,
            ).keywords("click", "fire", "attack"),
            REACTIONS,
        )
        val clickOn = BooleanSupplier { rxClick.get() }
        rxClickColor = own(fixedColor("crosshair.rx.clickColor", "Click Color", "The pulse's color.", WHITE, clickOn), REACTIONS)
        rxClickStrength = own(strength("crosshair.rx.clickStrength", clickOn), REACTIONS)
        rxBow = own(
            BooleanSetting(
                "crosshair.rx.bow",
                "Bow Charge",
                "While you draw a bow, a ring fills with the real draw power and flashes when it is full.",
                true,
            ).keywords("bow", "charge", "draw"),
            REACTIONS,
        )
        val bowOn = BooleanSupplier { rxBow.get() }
        rxBowColor = own(fixedColor("crosshair.rx.bowColor", "Charge Color", "The ring's color.", WHITE, bowOn), REACTIONS)
        rxBowStrength = own(strength("crosshair.rx.bowStrength", bowOn), REACTIONS)
        rxMove = own(
            BooleanSetting(
                "crosshair.rx.move",
                "Movement Spread",
                "The gap grows while you move, sprint or jump (Classic uses its Movement Error instead).",
                false,
            ).keywords("dynamic", "spread", "movement"),
            REACTIONS,
        )
        val moveOn = BooleanSupplier { rxMove.get() }
        rxMoveColor = own(fixedColor("crosshair.rx.moveColor", "Spread Color", "A tint while it spreads.", WHITE, moveOn), REACTIONS)
        rxMoveStrength = own(strength("crosshair.rx.moveStrength", moveOn), REACTIONS)
        rxLow = own(
            BooleanSetting("crosshair.rx.low", "Low Health", "Tints red and pulses at low health.", false)
                .keywords("health", "hearts", "danger"),
            REACTIONS,
        )
        val lowOn = BooleanSupplier { rxLow.get() }
        rxLowHearts = own(
            SliderSetting("crosshair.rx.lowHearts", "At Hearts", "At this many hearts or fewer.", 1.0, 5.0, 3.0, 0.5)
                .unit(" ♥").visibleWhen(lowOn),
            REACTIONS,
        )
        rxLowColor = own(fixedColor("crosshair.rx.lowColor", "Low Health Color", "The tint.", LOW_HEALTH_COLOR, lowOn), REACTIONS)
        rxLowStrength = own(strength("crosshair.rx.lowStrength", lowOn), REACTIONS)
        rxBlock = own(
            BooleanSetting("crosshair.rx.block", "Blocking", "A small shield while you block with a sword.", false)
                .keywords("block", "shield", "sword block"),
            REACTIONS,
        )
        val blockOn = BooleanSupplier { rxBlock.get() }
        rxBlockColor = own(fixedColor("crosshair.rx.blockColor", "Shield Color", "The shield's color.", SHIELD_COLOR, blockOn), REACTIONS)
        rxBlockStrength = own(strength("crosshair.rx.blockStrength", blockOn), REACTIONS)
    }

    internal fun profileSettings(): List<Setting> = editorState.profileSettings(module.settings, section, store, profiles.store())

    internal fun editing(): Int = editorState.editing

    internal fun inUse(index: Int): Boolean = when (index) {
        MAIN -> true
        AIMING -> aiming.get()
        ZOOMED -> zoom.get() == ZoomUse.OWN
        else -> uses[index - 1]!!.get() == Use.OWN
    }

    internal fun edit(index: Int) {
        editorState.edit(index, ::inUse, editor)
    }

    internal fun loadEditor() {
        editorState.loadEditor(editor)
    }

    private fun editorChanged(index: Int) {
        if (::store.isInitialized) {
            editorState.editorChanged(index, editor, store::changed)
        }
    }

    private fun useChanged(index: Int) {
        if (::store.isInitialized) {
            val copyMainWhenNew = index != MAIN && index != AIMING && index != ZOOMED
            editorState.useChanged(index, copyMainWhenNew, ::inUse, editor, store::changed)
        }
    }

    internal fun imageRemoved() {
        editorState.imageRemoved()
        Core.LOG.info("UI: a crosshair used the removed Custom Image style; it loads as Classic now")
    }

    override fun notice(): String? = editorState.notice(IMAGE_REMOVED)

    internal fun defsReplaced() {
        editorState.reloadSelection(::inUse, editor)
        store.changed()
    }

    internal fun situational(kind: ItemKind, aimingNow: Boolean, zoomed: Boolean, sprinting: Boolean): CrosshairDef? {
        if (sprinting && hideSprinting.get()) {
            return null
        }
        if (zoomed) {
            when (zoom.get()) {
                ZoomUse.OWN -> return defs[ZOOMED]
                ZoomUse.HIDDEN -> return null
                ZoomUse.KEEP -> Unit
            }
        }
        if (aimingNow && aiming.get()) {
            return defs[AIMING]
        }
        return when (uses[kind.ordinal]!!.get()) {
            Use.OWN -> defs[1 + kind.ordinal]
            Use.HIDDEN -> null
            Use.MAIN -> defs[MAIN]
        }
    }

    internal fun reactions(): CrosshairRenderer.Reactions {
        val t = ColorSetting.clock()
        rx.target = rxTarget.get()
        rx.targetPlayerColor = rxTargetPlayer.getColor(0.5f, t)
        rx.targetMobColor = rxTargetMob.getColor(0.5f, t)
        rx.targetStrength = rxTargetStrength.getFloat()
        rx.clickPulse = rxClick.get()
        rx.clickColor = rxClickColor.getColor(0.5f, t)
        rx.clickStrength = rxClickStrength.getFloat()
        rx.bowCharge = rxBow.get()
        rx.bowColor = rxBowColor.getColor(0.5f, t)
        rx.bowStrength = rxBowStrength.getFloat()
        rx.moveSpread = rxMove.get()
        rx.moveColor = rxMoveColor.getColor(0.5f, t)
        rx.moveStrength = rxMoveStrength.getFloat()
        rx.lowHealth = rxLow.get()
        rx.lowHealthColor = rxLowColor.getColor(0.5f, t)
        rx.lowHealthStrength = rxLowStrength.getFloat()
        rx.blocking = rxBlock.get()
        rx.blockColor = rxBlockColor.getColor(0.5f, t)
        rx.blockStrength = rxBlockStrength.getFloat()
        return rx
    }

    override fun onRenderOverlay(partialTicks: Float) {
        val mc = Minecraft.getMinecraft()
        val now = ClientClock.nanos()
        val dt = if (lastFrame == 0L) 0.0f else min(0.1f, (now - lastFrame).toFloat() / 1.0E9f)
        lastFrame = now
        drewThisFrame = false
        val me = mc.thePlayer ?: return
        state.time = ColorSetting.clock().toFloat()
        val dx = me.posX - me.lastTickPosX
        val dz = me.posZ - me.lastTickPosZ
        val speed = sqrt(dx * dx + dz * dz).toFloat() / 0.216f
        val moveTarget = min(1.4f, speed + (if (me.onGround) 0.0f else 0.35f))
        state.move = Easing.approach(state.move, moveTarget, if (moveTarget > state.move) 10.0f else 6.0f, dt)
        val down = mc.currentScreen == null && mc.inGameHasFocus && attackDown(mc)
        if (down && !clickWasDown) {
            state.click = 1.0f
        }
        clickWasDown = down
        state.click = max(0.0f, state.click - dt / 0.15f)
        val over = mc.objectMouseOver
        val looked = if (over != null && over.typeOfHit == MovingObjectPosition.MovingObjectType.ENTITY) over.entityHit else null
        val onTarget = looked is EntityLivingBase && !looked.isInvisibleToPlayer(me)
        if (onTarget) {
            state.targetPlayer = looked is EntityPlayer
        }
        state.target = Easing.approach(state.target, if (onTarget) 1.0f else 0.0f, 12.0f, dt)
        if (aimingNow(me)) {
            val drawn = (me.itemInUseDuration.toFloat() + partialTicks) / 20.0f
            val power = min(1.0f, (drawn * drawn + drawn * 2.0f) / 3.0f)
            state.bow = power
            if (power >= 1.0f) {
                if (bowFullSince == 0L) {
                    bowFullSince = now
                }
                state.bowFull = (now - bowFullSince).toFloat() / 1.0E9f
            } else {
                bowFullSince = 0L
                state.bowFull = 0.0f
            }
        } else {
            state.bow = -1.0f
            bowFullSince = 0L
        }
        val low = me.health > 0.0f && me.health <= rxLowHearts.getFloat() * 2.0f
        state.lowHealth = Easing.approach(state.lowHealth, if (low) 1.0f else 0.0f, 5.0f, dt)
        state.blocking = Easing.approach(state.blocking, if (me.isBlocking) 1.0f else 0.0f, 14.0f, dt)
        if (moveForTest >= 0.0f) {
            state.move = moveForTest
        }
        if (clickForTest >= 0.0f) {
            state.click = clickForTest
        }
        if (targetForTest >= 0.0f) {
            state.target = targetForTest
            state.targetPlayer = true
        }
        if (lowForTest >= 0.0f) {
            state.lowHealth = lowForTest
        }
        if (blockForTest >= 0.0f) {
            state.blocking = blockForTest
        }
        val next = if (visible(mc)) situational(kind(mc), aimingNow(me), zoomed(mc), me.isSprinting) else null
        if (!shownSet) {
            shownSet = true
            shown = next
            morph = 1.0f
        } else if (next !== shown) {
            if (morph >= 0.5f) {
                leaving = shown
            }
            shown = next
            morph = 0.0f
        }
        val speedK = module.speed()
        morph = if (speedK <= 0.0f) 1.0f else min(1.0f, morph + dt * speedK / (MORPH_SECONDS * morphSlowForTest))
        if (morph >= 1.0f) {
            leaving = null
        }
    }

    private fun kind(mc: Minecraft): ItemKind =
        if (situationForTest >= 0) ItemKind.values()[situationForTest] else kindOf(mc.thePlayer.heldItem)

    private fun zoomed(mc: Minecraft): Boolean {
        if (zoomForTest) {
            return true
        }
        val fov = ScreenProjection.fieldOfView()
        return !fov.isNaN() && fov < mc.gameSettings.fovSetting * 0.5f
    }

    private fun visible(mc: Minecraft): Boolean = when {
        !show.get() -> false
        debugAxes(mc) && f3.get() == F3.VANILLA -> false
        mc.gameSettings.thirdPersonView != 0 && thirdPerson.get() == ThirdPerson.HIDE -> false
        else -> spectatorAllows(mc)
    }

    override fun onOverlayElement(type: RenderGameOverlayEvent.ElementType, partialTicks: Float): Boolean {
        if (type != RenderGameOverlayEvent.ElementType.CROSSHAIRS) {
            return false
        }
        val mc = Minecraft.getMinecraft()
        if (mc.thePlayer == null) {
            return false
        }
        if (shown?.style?.get() == CrosshairStyle.VANILLA && morph >= 1.0f && vanillaShows(mc)) {
            return false
        }
        drewThisFrame = true
        if (shown != null || leaving != null || markers.showing(this, ClientClock.nanos())) {
            try {
                draw(mc, partialTicks)
            } catch (e: RuntimeException) {
                Core.LOG.error("UI: the crosshair failed to draw", e)
            }
        }
        return true
    }

    override fun onOverlayElementPost(type: RenderGameOverlayEvent.ElementType?, partialTicks: Float) {
        if (type != RenderGameOverlayEvent.ElementType.CROSSHAIRS || drewThisFrame) {
            return
        }
        val mc = Minecraft.getMinecraft()
        if (mc.thePlayer == null) {
            return
        }
        try {
            drawExtrasOnly(mc, partialTicks)
        } catch (e: RuntimeException) {
            Core.LOG.error("UI: the crosshair's extras failed to draw", e)
        }
    }

    private fun beginPixels(mc: Minecraft): Float {
        val sf = ScaledResolution(mc).scaleFactor.toFloat()
        GlStateManager.pushMatrix()
        GlStateManager.translate(0.0f, 0.0f, -90.0f)
        GlStateManager.scale(1.0f / sf, 1.0f / sf, 1.0f)
        savedPx = Ui.px
        Ui.px = 1.0f
        Ui.beginFrameQuick(HudGl.program())
        GlStateManager.disableAlpha()
        GlStateManager.enableBlend()
        return sf
    }

    private fun endPixels(mc: Minecraft) {
        Ui.endFrame()
        Ui.px = savedPx
        Ui.premultiplied(false)
        GlStateManager.popMatrix()
        GlStateManager.enableTexture2D()
        GlStateManager.enableAlpha()
        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO)
        GlStateManager.disableBlend()
        GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f)
        mc.textureManager.bindTexture(Gui.icons)
    }

    private fun draw(mc: Minecraft, partialTicks: Float) {
        val start = System.nanoTime()
        val sf = beginPixels(mc)
        try {
            val cx = (mc.displayWidth / 2).toFloat()
            val cy = (mc.displayHeight / 2).toFloat()
            val r = reactions()
            val e = Easing.outCubic(morph)
            val keep = 1.0f - markers.skullCover(this, ClientClock.nanos())
            val morphing = morph < 1.0f
            val old = leaving
            if (old != null && morphing) {
                drawOne(mc, old, r, cx, cy, sf, (1.0f - e) * keep, 1.0f - 0.25f * e)
            }
            val current = shown
            if (current != null) {
                drawOne(mc, current, r, cx, cy, sf, (if (morphing) e else 1.0f) * keep, if (morphing) 0.75f + 0.25f * e else 1.0f)
            }
            drawMarkers(cx, cy, partialTicks)
        } finally {
            endPixels(mc)
        }
        val ms = (System.nanoTime() - start).toFloat() / 1000000.0f
        costMs = if (costMs < 0.0f) ms else costMs + (ms - costMs) * 0.05f
    }

    private fun drawOne(mc: Minecraft, def: CrosshairDef, r: CrosshairRenderer.Reactions, cx: Float, cy: Float, sf: Float, opacity: Float, size: Float) {
        state.scale = scaleOf(def)
        if (def.style.get() == CrosshairStyle.VANILLA) {
            val sr = ScaledResolution(mc)
            val vx = (sr.scaledWidth / 2).toFloat() * sf
            val vy = (sr.scaledHeight / 2).toFloat() * sf
            CrosshairRenderer.drawVanilla(vx, vy, sf * size, opacity)
        } else {
            CrosshairRenderer.draw(def, state, r, cx, cy, opacity, size)
        }
        CrosshairRenderer.drawExtras(def, state, r, cx, cy, opacity)
    }

    private fun drawMarkers(cx: Float, cy: Float, partialTicks: Float) {
        val def = shown ?: defs[MAIN]
        markers.draw(this, cx, cy, scaleOf(def), CrosshairRenderer.reachWithExtras(def, state, reactions()), partialTicks, ClientClock.nanos())
    }

    private fun drawExtrasOnly(mc: Minecraft, partialTicks: Float) {
        val def = shown
        val ring = rxBow.get() && state.bow >= 0.0f
        val shield = rxBlock.get() && state.blocking > 0.01f
        if (def == null || !ring && !shield && !markers.showing(this, ClientClock.nanos())) {
            return
        }
        beginPixels(mc)
        try {
            val cx = (mc.displayWidth / 2).toFloat()
            val cy = (mc.displayHeight / 2).toFloat()
            state.scale = scaleOf(def)
            CrosshairRenderer.drawExtras(def, state, reactions(), cx, cy, 1.0f)
            drawMarkers(cx, cy, partialTicks)
        } finally {
            endPixels(mc)
        }
    }

    override fun onAttack(attacker: EntityPlayer?, target: Entity?) {
        val attack = Core.instance!!.hitConfirmer.lastAttack() ?: return
        val now = GameClock.nanos()
        crits.keys.removeIf { now - it.nanos > HIT_MEMORY_NANOS }
        crits[attack] = attacker is EntityPlayerSP && HitMeasurer.isCrit(attacker, target)
    }

    private fun confirmedHit(attack: HitConfirmer.Attack) {
        if (!on()) {
            return
        }
        val crit = crits.remove(attack) == true
        markers.hit(attack.target, crit, ClientClock.nanos())
        lastHitTarget = attack.target
        lastHitNanos = GameClock.nanos()
    }

    override fun onTick() {
        val target = lastHitTarget ?: return
        if (GameClock.nanos() - lastHitNanos > HIT_MEMORY_NANOS) {
            lastHitTarget = null
            return
        }
        if (target is EntityLivingBase && (target.health <= 0.0f || target.isDead)) {
            val killEffects = Core.instance!!.modules.get("kill_effects")
            if (target !is EntityPlayer || killEffects == null || !killEffects.isEnabled) {
                markers.kill(ClientClock.nanos())
            }
            lastHitTarget = null
        }
    }

    override fun onWorldChange() {
        markers.clear()
        crits.clear()
        lastHitTarget = null
        shownSet = false
        leaving = null
        state.blocking = 0.0f
        state.lowHealth = 0.0f
        state.target = 0.0f
        state.click = 0.0f
        state.move = 0.0f
        state.bow = -1.0f
    }

    override fun applyTheme() {
        editorState.applyTheme(editor) { store.changed() }
    }

    override fun afterLoad() {
        editorState.reloadSelection(::inUse, editor)
        warning = editorState.consumeLoadWarning("Crosshair: $IMAGE_REMOVED")
    }

    override fun loadWarning(): String? = warning

    override fun reshapedOnLoad(): Boolean = warning != null

    override fun onClientTick() {
        profiles.tick()
        if (editorState.isImageNoticeShown && Minecraft.getMinecraft().currentScreen !is ZywlScreen) {
            editorState.dismissViewedNotice()
        }
    }

    fun nextProfile() {
        if (!on()) {
            return
        }
        val name = profiles.next()
        Core.instance!!.waterMark!!.uiNotice(
            "crosshair-profile",
            if (name == null) "No crosshair profiles yet" else "Crosshair: $name",
            IslandIcons.Icon.CROSSHAIR,
        )
    }

    fun legacyImageForTest(): String = buildString {
        val main = defs[MAIN]
        val old = JsonObject().apply {
            addProperty("style", "IMAGE")
            addProperty("image", "fv_test_cross.png")
            addProperty("imageSize", 32)
            addProperty("imageColors", "TINT")
            addProperty("imageSmoothing", "PIXEL")
            addProperty("imageX", 2)
            addProperty("size", 9)
        }
        val saved = store.toJson()
        saved.add("main", old)
        editorState.clearImageNoticeDue()
        store.fromJson(saved)
        afterLoad()
        append("config: main ${main.style.get()} (size ${main.size.get()}), editor ${editor.style.get()}")
        append(", saved again at once ${reshapedOnLoad()}, notice ${noticeDue()}, warning '${loadWarning()}'")
        val setup = JsonObject().apply {
            add("s", JsonObject())
            add("d", JsonObject().apply { add("main", old) })
        }
        main.style.set(CrosshairStyle.HEX)
        editorState.clearImageNoticeDue()
        val loaded = profiles.loadOldForTest("Old image", setup)
        append("; profile: main ${main.style.get()}, notice ${noticeDue()}, '$loaded'")
        main.style.set(CrosshairStyle.HEX)
        loadEditor()
        editorState.clearImageNoticeDue()
        val imported = profiles.importCode(CrosshairProfiles.encode(setup), false)
        append("; code: main ${main.style.get()}, notice ${noticeDue()}, '$imported'")
        val now = "${store.toJson()}${profiles.store().toJson()}${profiles.snapshot()}"
        val left = Regex("\"image[A-Za-z]*\":|\"IMAGE\"").containsMatchIn(now)
        append("; image settings left: ${if (left) "SOME (FAIL)" else "none (OK)"}")
        profiles.delete(profiles.names().indexOf("Old image"))
    }

    private fun noticeDue(): String = if (editorState.isImageNoticeDue) "due" else "NOT due"

    fun morphSlowForTest(times: Float) {
        morphSlowForTest = max(1.0f, times)
    }

    fun situationForTest(id: String?) {
        situationForTest = ItemKind.values().indexOfFirst { it.id == id }
    }

    fun zoomForTest(on: Boolean) {
        zoomForTest = on
    }

    fun colorForTest(rgb: Int) {
        editor.color.mode = ColorSetting.Mode.STATIC
        editor.color.colorA = OPAQUE or rgb
    }

    fun forceForTest(what: String?, value: Float) {
        when (what) {
            "move" -> moveForTest = value
            "click" -> clickForTest = value
            "target" -> targetForTest = value
            "low" -> lowForTest = value
            "block" -> blockForTest = value
            else -> throw IllegalArgumentException("no reaction $what")
        }
    }

    fun previewTestForTest(button: Int) {
        lastPreview?.test(button, ClientClock.nanos())
    }

    fun previewBackgroundForTest(which: Int) {
        CrosshairPreviewWidget.backgroundForTest(which)
    }

    fun editForTest(key: String?) {
        val index = indexOf(key)
        if (index < 0) {
            throw IllegalArgumentException("no crosshair $key")
        }
        edit(index)
    }

    fun markerForTest(what: String?) {
        val now = ClientClock.nanos()
        if (what == "kill") {
            markers.kill(now)
        } else {
            markers.hit(null, what == "crit", now)
        }
    }

    fun stateForTest(): String {
        val def = shown
        val name = if (def == null) "none" else "${key(defs.indexOf(def))} (${def.style.get().displayName()})"
        return "shown $name, editing ${key(editing())}, target ${String.format("%.2f", state.target)}" +
            ", bow ${String.format("%.2f", state.bow)}, move ${String.format("%.2f", state.move)}" +
            ", draw ${if (costMs < 0.0f) "-" else String.format("%.3f ms", costMs)}" +
            ", view ${String.format("%.1f", ScreenProjection.fieldOfView())}° (setting ${Minecraft.getMinecraft().gameSettings.fovSetting})"
    }

    fun codeForTest(): String = profiles.exportCode()

    fun importCodeForTest(code: String?): String? = profiles.importCode(code, false)

    fun saveProfileForTest(name: String?): String? = profiles.save(name)

    fun nextProfileForTest(): String? = profiles.next()

    fun profilesForTest(): String = profiles.describe()

    fun defValueForTest(key: String?, id: String?): String? {
        val index = indexOf(key)
        if (index < 0) {
            return null
        }
        return defs[index].all().firstOrNull { it.id == id }?.toJson()?.toString()
    }

    enum class Use(private val label: String, private val details: String) : Displayable {
        MAIN("Main", "The main crosshair"),
        OWN("Own", "A crosshair of its own (pick it above to edit it)"),
        HIDDEN("Hidden", "No crosshair"),
        ;

        override fun displayName(): String = label

        override fun description(): String = details
    }

    enum class ZoomUse(private val label: String, private val details: String) : Displayable {
        OWN("Zoom Crosshair", "A crosshair of its own while zoomed (a thin reticle at first)"),
        HIDDEN("Hidden", "No crosshair while zoomed"),
        KEEP("Keep", "The same crosshair as without zoom"),
        ;

        override fun displayName(): String = label

        override fun description(): String = details
    }

    enum class ThirdPerson(private val label: String, private val details: String) : Displayable {
        SHOW("Show", "As vanilla 1.8.9: the crosshair stays in third person"),
        HIDE("Hide", "No crosshair in third person"),
        ;

        override fun displayName(): String = label

        override fun description(): String = details
    }

    enum class F3(private val label: String, private val details: String) : Displayable {
        VANILLA("Vanilla Axes", "With the debug screen (F3) open, vanilla's axes show instead, as in vanilla"),
        KEEP("Keep My Crosshair", "Your crosshair stays on screen with F3 open"),
        ;

        override fun displayName(): String = label

        override fun description(): String = details
    }

    internal enum class ItemKind(val id: String, val title: String, val description: String) {
        SWORD_AXE("sword", "Sword or Axe", "Swords and axes"),
        BOW("bow", "Bow", "A bow (while not drawing it: see Aiming)"),
        ROD("rod", "Fishing Rod", "A fishing rod"),
        THROWABLE("throwable", "Throwables", "Ender pearls, snowballs, eggs, eyes of ender, bottles o' enchanting"),
        BLOCK("blocks", "Blocks", "Any block"),
        FOOD("food", "Food & Potions", "Food, potions and milk"),
        EMPTY("empty", "Empty Hand", "Nothing in your hand"),
        OTHER("other", "Everything Else", "Any other item"),
    }

    companion object {
        internal const val MAIN = 0
        internal val AIMING = 1 + ItemKind.values().size
        internal val ZOOMED = AIMING + 1
        internal val COUNT = ZOOMED + 1
        internal const val IMAGE_REMOVED =
            "Custom image crosshairs were removed, so yours is the Classic crosshair now. Your images are still in .zywl/visuals/crosshairs."
        private const val MORPH_SECONDS = 0.12f
        private const val HIT_MEMORY_NANOS = 2_000_000_000L
        private const val SITUATIONAL = "Situational Crosshairs"
        private const val HIT_MARKERS = "Hit Markers"
        private const val REACTIONS = "Reactions"
        private const val PROFILES = "Profiles"
        private const val MORE = "More"
        private const val OPAQUE = 0xFF000000.toInt()
        private const val WHITE = 0xFFFFFFFF.toInt()
        private const val CRIT_COLOR = 0xFFFFC83D.toInt()
        private const val KILL_COLOR = 0xFFFF3030.toInt()
        private const val PLAYER_COLOR = 0xFFFF3B3B.toInt()
        private const val MOB_COLOR = 0xFFFFB13B.toInt()
        private const val LOW_HEALTH_COLOR = 0xFFFF2020.toInt()
        private const val SHIELD_COLOR = 0xFF8FD3FF.toInt()

        @JvmStatic
        internal fun title(index: Int): String = when (index) {
            MAIN -> "Main"
            AIMING -> "Aiming"
            ZOOMED -> "Zoomed"
            else -> ItemKind.values()[index - 1].title
        }

        @JvmStatic
        internal fun key(index: Int): String = when (index) {
            MAIN -> "main"
            AIMING -> "aiming"
            ZOOMED -> "zoomed"
            else -> ItemKind.values()[index - 1].id
        }

        @JvmStatic
        internal fun scaleOf(def: CrosshairDef): Float =
            if (def.sizeMode.get() == CrosshairDef.SizeMode.FIXED) 1.0f else Minecraft.getMinecraft().displayHeight.toFloat() / 1080.0f

        @JvmStatic
        internal fun kindOf(stack: ItemStack?): ItemKind {
            if (stack == null) {
                return ItemKind.EMPTY
            }
            return when (stack.item) {
                is ItemSword, is ItemAxe -> ItemKind.SWORD_AXE
                is ItemBow -> ItemKind.BOW
                is ItemFishingRod -> ItemKind.ROD
                is ItemEnderPearl, is ItemSnowball, is ItemEgg, is ItemEnderEye, is ItemExpBottle -> ItemKind.THROWABLE
                is ItemBlock -> ItemKind.BLOCK
                is ItemFood, is ItemPotion, is ItemBucketMilk -> ItemKind.FOOD
                else -> ItemKind.OTHER
            }
        }

        private fun indexOf(key: String?): Int = (0 until COUNT).indexOfFirst { key(it) == key }

        private fun definitionKind(index: Int): CrosshairDef.Kind = when (index) {
            MAIN -> CrosshairDef.Kind.MAIN
            AIMING -> CrosshairDef.Kind.AIMING
            ZOOMED -> CrosshairDef.Kind.ZOOMED
            else -> CrosshairDef.Kind.ITEM
        }

        private fun fixedColor(id: String, name: String, description: String, color: Int, visible: BooleanSupplier): ColorSetting =
            ColorSetting(id, name, description, ColorSetting.Mode.STATIC, color, color, 1.0).skipSetAll().visibleWhen(visible)

        private fun strength(id: String, visible: BooleanSupplier): SliderSetting =
            SliderSetting(id, "Strength", "How strong the reaction is.", 0.1, 1.0, 1.0, 0.05).visibleWhen(visible)

        private fun attackDown(mc: Minecraft): Boolean {
            val attack = mc.gameSettings.keyBindAttack
            val code = attack.keyCode
            return try {
                if (code < 0) Mouse.isButtonDown(code + 100) else code > 0 && Keyboard.isKeyDown(code)
            } catch (_: RuntimeException) {
                attack.isKeyDown
            }
        }

        private fun aimingNow(me: EntityPlayerSP): Boolean {
            val using = me.itemInUse
            return using != null && using.item is ItemBow && me.isUsingItem
        }

        private fun debugAxes(mc: Minecraft): Boolean =
            mc.gameSettings.showDebugInfo && !mc.thePlayer.hasReducedDebug() && !mc.gameSettings.reducedDebugInfo

        private fun vanillaShows(mc: Minecraft): Boolean = !debugAxes(mc) && spectatorAllows(mc)

        private fun spectatorAllows(mc: Minecraft): Boolean {
            if (mc.playerController == null || !mc.playerController.isSpectator || mc.pointedEntity != null) {
                return true
            }
            val over = mc.objectMouseOver
            return over != null && over.typeOfHit == MovingObjectPosition.MovingObjectType.BLOCK && mc.theWorld != null &&
                mc.theWorld.getTileEntity(over.blockPos) is IInventory
        }
    }
}
