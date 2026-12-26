/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.cosmetics

import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt
import net.minecraft.client.Minecraft
import net.minecraft.client.entity.AbstractClientPlayer
import net.minecraft.client.model.ModelBiped
import net.minecraft.client.renderer.GlStateManager
import net.minecraft.entity.player.EntityPlayer
import net.minecraft.util.MathHelper
import xyz.zywl.visuals.core.ClientClock
import xyz.zywl.visuals.core.GameClock
import xyz.zywl.visuals.fx.look.WorldLight
import xyz.zywl.visuals.fx.pass.FxPass
import xyz.zywl.visuals.fx.pass.FxPasses
import xyz.zywl.visuals.fx.pass.PassItem
import xyz.zywl.visuals.hook.Bridge
import xyz.zywl.visuals.module.MiniSection
import xyz.zywl.visuals.module.MiniSections
import xyz.zywl.visuals.module.Module
import xyz.zywl.visuals.module.PreviewStage
import xyz.zywl.visuals.module.cosmetics.art.ArtTexture
import xyz.zywl.visuals.module.misc.MiscHooks
import xyz.zywl.visuals.module.watermark.IslandIcons
import xyz.zywl.visuals.render.Camera
import xyz.zywl.visuals.render.OptiFineCompat
import xyz.zywl.visuals.render.RenderState
import xyz.zywl.visuals.render.Vfx
import xyz.zywl.visuals.setting.BooleanSetting
import xyz.zywl.visuals.setting.Setting
import xyz.zywl.visuals.setting.SliderSetting

internal class CosmeticsModule : Module(
    "cosmetics", "Cosmetics", "Animated wings, glasses, halos and capes on your own player. Only you see them.", false,
) {
    override val tabs = MiniSections(this)
    private val wings = WingsSlot(this, tabs.add("wings", "Wings", IslandIcons.Icon.WINGS))
    private val glasses = GlassesSlot(this, tabs.add("glasses", "Glasses", IslandIcons.Icon.GLASSES))
    private val halos = HalosSlot(this, tabs.add("halos", "Halos", IslandIcons.Icon.HALO))
    private val capes = CapesSlot(this, tabs.add("capes", "Capes", IslandIcons.Icon.CAPE))
    private val shared = tabs.add("shared", "Shared", IslandIcons.Icon.GEAR, true)
    private val inTabs = listOf(wings, glasses, halos, capes)
    private val inOrder = listOf(capes, wings, halos, glasses)
    private val reacts = own(
        shared,
        BooleanSetting(
            "reacts", "React to Movement",
            "Wings beat when you jump or fly, open when you fall and fold when you sneak; capes lift as you run. Off: a calm, steady motion.", true,
        ).group<BooleanSetting>("Shared"),
    )
    private val loose = own(
        shared,
        SliderSetting("loose", "Loose Pieces", "How many feathers, petals, sparks and snowflakes come off; 0 turns them off.", 0.0, 200.0, 100.0, 5.0)
            .unit("%").group<SliderSetting>("Shared"),
    )
    private val inventory = own(
        shared,
        BooleanSetting("inventory", "Show in the Inventory", "The player in your inventory wears them too.", true).group<BooleanSetting>("Shared"),
    )
    private val hideCape = own(
        shared,
        BooleanSetting("hideCape", "Hide My Own Cape", "Hides your account's cape while you wear wings or one of these capes.", true).group<BooleanSetting>("Shared"),
    )
    private val lighting = WorldLight(
        "Feathers, cloth and metal get darker where you stand in the dark, like your player does. Glowing parts stay as bright as ever.", "", true,
    )
    private val lit = own(shared, lighting.match)

    init {
        own(shared, lighting.minimum)
    }

    private val space = Camera()
    private val menuSpace = Camera()
    private val cards = CosmeticPreviews(this)
    private val clock = FxPasses.Clock()
    private val pieces = LoosePieces()
    private var level = -1.0f
    private var menuTime = 0.0
    private var act = Act.NONE
    private var actLeft = 0.0f
    private var drawnMillis = 0.0f
    private var spent = 0L

    fun <S : Setting> own(tab: MiniSection, setting: S): S = add(setting.ownedBy<S>(tab))

    fun keep(setting: Setting) {
        add(setting)
    }

    fun previews(): CosmeticPreviews = cards

    fun slots(): List<CosmeticSlot<*>> = inTabs

    fun slotOf(tab: MiniSection?): CosmeticSlot<*>? = inTabs.firstOrNull { it.tab === tab }

    fun looseness(): Double = loose.get() / 100.0

    fun hidesOwnCape(): Boolean = isEnabled && hideCape.get() && (wings.enabled.get() || capes.enabled.get())

    override fun drawsWithHudHidden(): Boolean = true

    override fun onPrepareWorld(partialTicks: Float) {
        val mc = Minecraft.getMinecraft()
        val player = mc.thePlayer ?: return
        val world = mc.theWorld ?: return
        val dt = GameClock.dt()
        val x = player.lastTickPosX + (player.posX - player.lastTickPosX) * partialTicks
        val y = player.lastTickPosY + (player.posY - player.lastTickPosY) * partialTicks
        val z = player.lastTickPosZ + (player.posZ - player.lastTickPosZ) * partialTicks
        lighting.frame(world, partialTicks)
        val around = lighting.level(world, x, y + 1.2, z)
        level = if (level < 0.0f) around else around + (level - around) * exp(-7.0f * dt)
        val light = lighting.light(level)
        var any = false
        for (slot in inOrder) {
            val c = slot.worn
            if (!slot.enabled.get()) {
                c.flakes.clear()
                continue
            }
            slot.fit(c)
            c.time = GameClock.seconds()
            c.dt = dt
            c.light = light
            c.loose = looseness()
            c.shedding = !OptiFineCompat.shadersActive()
            follow(c, player, dt)
            slot.move(c)
            c.flakes.update(dt)
            any = any || !c.flakes.isEmpty()
        }
        drawnMillis += (spent / 1.0E6f - drawnMillis) * 0.05f
        spent = 0L
        ArtTexture.tidy()
        if (!any) return
        val rm = mc.renderManager
        pieces.x = rm.viewerPosX
        pieces.y = rm.viewerPosY
        pieces.z = rm.viewerPosZ
        FxPasses.submit(pieces, clock)
    }

    private fun follow(c: CosmeticContext, player: EntityPlayer, dt: Float) {
        val dx = player.posX - player.prevPosX
        val dy = player.posY - player.prevPosY
        val dz = player.posZ - player.prevPosZ
        val rides = player.isRiding
        val stands = player.onGround || rides || player.isInWater || player.isInLava || player.isOnLadder
        val turned = MathHelper.wrapAngleTo180_float(player.renderYawOffset - player.prevRenderYawOffset) * 20.0
        c.move.step(
            dt.toDouble(), min(12.0, sqrt(dx * dx + dz * dz) * 20.0), if (rides) 0.0 else dy * 20.0, stands,
            player.capabilities.isFlying, player.isSneaking, turned, reacts.get(),
        )
    }

    fun drawOn(player: AbstractClientPlayer, model: ModelBiped) {
        if (!isEnabled || !Bridge.active()) return
        val inWorld = Bridge.inWorldRender()
        if (!inWorld && !inventory.get()) return
        val rm = Minecraft.getMinecraft().renderManager
        val started = System.nanoTime()
        if (inWorld) space.captureWorld()
        for (slot in inOrder) {
            if (!slot.enabled.get()) continue
            val c = slot.worn
            val light = c.light
            val dt = c.dt
            if (inWorld) {
                c.space(space, rm.viewerPosX, rm.viewerPosY, rm.viewerPosZ)
            } else {
                c.space(null, 0.0, 0.0, 0.0)
                c.light = 1.0f
                c.dt = 0.0f
            }
            c.worn = covered(player, if (slot.onHead) HELMET else CHEST)
            GlStateManager.pushMatrix()
            try {
                if (player.isSneaking) GlStateManager.translate(0.0f, 0.2f, 0.0f)
                (if (slot.onHead) model.bipedHead else model.bipedBody).postRender(0.0625f)
                CosmeticRenderer.draw(c, slot.style, slot.onHead)
            } finally {
                GlStateManager.popMatrix()
                c.light = light
                c.dt = if (inWorld) 0.0f else dt
            }
        }
        if (inWorld) spent += System.nanoTime() - started
    }

    private fun covered(player: EntityPlayer, slot: Int): Boolean =
        player.inventory.armorInventory[slot - 1] != null && !MiscHooks.hideArmor(player, slot)

    override fun onWorldChange() {
        forget()
    }

    override fun onDisable() {
        forget()
    }

    private fun forget() {
        level = -1.0f
        for (slot in inTabs) slot.worn.flakes.clear()
    }

    override fun getAccentColor(time: Double): Int = stageSlot().style.accent()

    override fun summary(): String {
        val on = inTabs.filter { it.enabled.get() }
        return if (on.isEmpty()) "Nothing worn" else on.joinToString(" \u00b7 ") { it.style.styleName() }
    }

    override fun hasPreview(): Boolean = true

    private fun stageSlot(): CosmeticSlot<*> = slotOf(tabs.current()) ?: inTabs.firstOrNull { it.enabled.get() } ?: wings

    override val previewStage: PreviewStage
        get() = slotOf(tabs.current())?.stage ?: EVERYTHING

    override val previewLabel: String
        get() = slotOf(tabs.current())?.style?.styleName() ?: "Everything you wear"

    override val previewInfo: String?
        get() {
            val here = slotOf(tabs.current()) ?: return null
            val others = inTabs.filter { it !== here && staged(it, here) }
            return if (others.isEmpty()) null else others.joinToString(", ", "with ") { it.style.styleName() }
        }

    override val previewTests: Array<String>?
        get() = acts()?.let { list -> Array(list.size) { list[it].title } }

    override fun getPreviewTestTooltip(index: Int): String? = acts()?.getOrNull(index)?.about

    override fun runPreviewTest(index: Int) {
        act = acts()?.getOrNull(index) ?: return
        actLeft = ACT_SECONDS
    }

    private fun acts(): Array<Act>? = when (slotOf(tabs.current())) {
        wings, capes -> MOVES
        glasses -> SNEAKS
        else -> null
    }

    override fun restartPreview() {
        menuTime = REPLAY_AT
        act = Act.NONE
        actLeft = 0.0f
        for (slot in inTabs) slot.shown.flakes.clear()
    }

    override fun renderPreview(dt: Float) {
        menuTime += dt
        actLeft = max(0.0f, actLeft - dt)
        if (actLeft <= 0.0f) act = Act.NONE
        val here = slotOf(tabs.current())
        menuSpace.captureModelView()
        for (slot in inOrder) {
            if (!staged(slot, here)) continue
            val c = slot.shown
            pose(slot, c, dt, menuTime, act)
            c.loose = looseness()
            c.space(menuSpace, 0.0, 0.0, 0.0)
            CosmeticRenderer.onMannequin(c, slot.style, slot.onHead)
        }
        RenderState.begin()
        try {
            Vfx.setCamera(menuSpace)
            for (slot in inOrder) if (staged(slot, here)) slot.shown.flakes.draw(0.0, 0.0, 0.0, 1.0f, false)
            for (slot in inOrder) if (staged(slot, here)) slot.shown.flakes.draw(0.0, 0.0, 0.0, 1.0f, true)
        } finally {
            RenderState.end()
        }
    }

    private fun staged(slot: CosmeticSlot<*>, here: CosmeticSlot<*>?): Boolean =
        slot === here || slot.enabled.get() && !(slot === wings && here === capes)

    fun pose(slot: CosmeticSlot<*>, c: CosmeticContext, dt: Float, at: Double, act: Act) {
        slot.fit(c)
        c.preview = true
        c.time = ClientClock.seconds()
        c.dt = dt
        if (act == Act.NONE) {
            c.move.demo(dt.toDouble(), at)
        } else {
            c.move.step(dt.toDouble(), act.speed, act.climb, act.ground, act.flies, act.sneaks, 0.0, true)
        }
        slot.move(c)
        c.flakes.update(dt)
    }

    fun drawMillisForTest(): Float = drawnMillis

    enum class Act(
        val title: String, val about: String,
        val speed: Double, val climb: Double, val ground: Boolean, val flies: Boolean, val sneaks: Boolean,
    ) {
        NONE("", "", 0.0, 0.0, true, false, false),
        RUN("Run", "How it looks while you sprint", 5.6, 0.0, true, false, false),
        FALL("Fall", "How it looks while you fall", 1.0, -14.0, false, false, false),
        FLY("Fly", "How it looks while you fly in Creative", 6.0, 0.0, false, true, false),
        SNEAK("Sneak", "How it looks while you sneak", 0.0, 0.0, true, false, true),
    }

    private inner class LoosePieces : PassItem {
        @JvmField var x = 0.0
        @JvmField var y = 0.0
        @JvmField var z = 0.0

        override fun passes(): Int = FxPass.TRANSLUCENT.bit() or FxPass.GLOW.bit()

        override fun drawPass(pass: FxPass) {
            for (slot in inOrder) slot.worn.flakes.draw(x, y, z, slot.worn.light, pass == FxPass.GLOW)
        }

        override fun passDistanceSq(): Double = 0.0
    }

    private companion object {
        const val HELMET = 4
        const val CHEST = 3
        const val ACT_SECONDS = 3.0f
        const val REPLAY_AT = 3.1
        val MOVES = arrayOf(Act.RUN, Act.FALL, Act.FLY, Act.SNEAK)
        val SNEAKS = arrayOf(Act.SNEAK)
        val EVERYTHING = PreviewStage(150.0f, 60.0f, 10.0f, 9.4f, 1.22f)
    }
}
