/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.outline

import java.lang.reflect.Field
import java.util.Locale
import java.util.function.BooleanSupplier
import java.util.function.Supplier
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import net.minecraft.block.material.Material
import net.minecraft.client.Minecraft
import net.minecraft.client.multiplayer.PlayerControllerMP
import net.minecraft.util.MovingObjectPosition
import net.minecraft.world.World
import xyz.zywl.visuals.core.GameClock
import xyz.zywl.visuals.fx.pass.FxPass
import xyz.zywl.visuals.fx.pass.FxPasses
import xyz.zywl.visuals.fx.pass.PassItem
import xyz.zywl.visuals.fx.style.Signature
import xyz.zywl.visuals.gui.widget.SignatureColorsWidget
import xyz.zywl.visuals.hook.Hooks
import xyz.zywl.visuals.module.Module
import xyz.zywl.visuals.module.PreviewStage
import xyz.zywl.visuals.render.Camera
import xyz.zywl.visuals.render.OptiFineCompat
import xyz.zywl.visuals.render.RenderState
import xyz.zywl.visuals.render.Vfx
import xyz.zywl.visuals.setting.BooleanSetting
import xyz.zywl.visuals.setting.ModeSetting
import xyz.zywl.visuals.setting.Setting
import xyz.zywl.visuals.setting.SliderSetting

internal class BlockOutlineModule :
    Module("block_outline", "Block Outline", "Light around the block you are aiming at, instead of the thin black line.", false) {
    val style: ModeSetting<OutlineType> = add(OutlinePicker(this).group("Style"))

    private val styles: Array<OutlineStyle> = Array(OutlineType.values().size) { i ->
        val type = OutlineType.values()[i]
        type.create().also { made ->
            val mine = BooleanSupplier { style.get() == type }
            made.settle(type.displayName(), mine, mine) { style.set(type) }
            for (setting in made.settings) add(setting)
        }
    }

    val opacity: SliderSetting = add(
        SliderSetting("opacity", "Opacity", "How visible the whole outline is.", 10.0, 100.0, 100.0, 5.0).unit("%").group("Look"),
    )
    val faces: ModeSetting<Faces> = add(
        ModeSetting("faces", "Fill Goes On", "Which faces of the block take the color.", Faces::class.java, Faces.ALL)
            .style(ModeSetting.Style.CHIPS).group("Look"),
    )
    val between: ModeSetting<BoxMotion.Between> = add(
        ModeSetting("between", "Next Block", "What the outline does when you aim at another block.", BoxMotion.Between::class.java, BoxMotion.Between.SLIDE)
            .style(ModeSetting.Style.CHIPS).group("Motion"),
    )
    val slide: SliderSetting = add(
        SliderSetting("slide", "Slide Time", "How long the outline takes to get to the next block.", 0.04, 0.40, 0.12, 0.01)
            .unit("s").group<SliderSetting>("Motion").visibleWhen { between.get() == BoxMotion.Between.SLIDE },
    )
    val breaking: ModeSetting<Breaking> = add(
        ModeSetting("breaking", "While Breaking", "Shows how far you are when you break a block.", Breaking::class.java, Breaking.CLOSE_IN)
            .style(ModeSetting.Style.CHIPS).group("Breaking"),
    )
    val burst: BooleanSetting = add(
        BooleanSetting("burst", "Burst", "When the block breaks, its outline jumps outward and fades.", true).group("Breaking"),
    )
    val join: BooleanSetting = add(
        BooleanSetting("join", "Join Halves", "Doors, beds, big chests and tall plants get one outline for both halves.", true).group("Blocks"),
    )

    private val target = BlockTarget()
    private val motion = BoxMotion()
    private val bursts = ArrayList<Burst>()
    private val camera = Camera()
    private val item = Item()
    private val passClock = FxPasses.Clock()
    private val aimed = DoubleArray(3)
    private var aimedSide = OutlineLook.UP
    private var clock = 0.0
    private var lastNanos = 0L
    private var damage = 0.0f
    private var lastDamage = 0.0f
    private var shownDamage = 0.0f
    private var sinceDamage = 1.0f
    private var stood = false
    private var mined = 0L
    private var millis = 0.0f
    private val cards = OutlinePreviews(this)
    private val looks: StartingLooks = styleLooks(Supplier { selected.startingSliders() })
    private val stage = OutlineStage(this)

    val selected: OutlineStyle
        get() = styles[style.get().ordinal]

    init {
        add(
            SignatureColorsWidget.setting(object : SignatureColorsWidget.Source {
                override fun selectedSignature(): Signature = selected.signature

                override fun selectedStyleName(): String = style.get().displayName()
            }),
        )
        style.addListener { restartPreview() }
    }

    fun styleOf(type: OutlineType): OutlineStyle = styles[type.ordinal]

    fun previews(): OutlinePreviews = cards

    fun dress(look: OutlineLook) {
        look.opacity = opacity.getFloat() / 100.0f
        look.onlySide = faces.get() == Faces.AIMED
        look.breaking = breaking.get()
    }

    override fun startingLooks(): StartingLooks = looks

    override fun onTick() {
        val mc = Minecraft.getMinecraft()
        if (mc.gameSettings.hideGUI) {
            forget()
            return
        }
        val controller = mc.playerController
        lastDamage = damage
        damage = if (controller == null) 0.0f else try {
            DAMAGE?.getFloat(controller) ?: 0.0f
        } catch (e: IllegalAccessException) {
            0.0f
        }
    }

    override fun onPrepareWorld(partialTicks: Float) {
        val now = GameClock.nanos()
        val dt = if (lastNanos == 0L) 0.0f else min(0.1f, (now - lastNanos) / 1.0E9f)
        lastNanos = now
        millis += (passClock.takeMillis() - millis) * 0.05f
        val mc = Minecraft.getMinecraft()
        val world = mc.theWorld ?: return
        follow(mc, world, dt, partialTicks)
        clock += dt * selected.pace()
        for (i in bursts.indices.reversed()) if (!bursts[i].step(dt)) bursts.removeAt(i)
        if (!motion.isVisible && bursts.isEmpty()) return
        camera.captureWorld()
        FxPasses.submit(item, passClock)
    }

    private fun follow(mc: Minecraft, world: World, dt: Float, partialTicks: Float) {
        val hit = OutlineHooks.take()
        if (stood) broke(mc, world)
        val found = hit != null && target.read(world, hit.blockPos, join.get())
        stood = found
        if (hit != null && found) aim(hit)
        if (found && target.key != mined) change()
        motion.step(dt, if (found) target.box else null, target.key, between.get(), slide.getFloat())
        val goal = if (!found || damage <= 0.0f) 0.0f else if (damage >= lastDamage) lastDamage + (damage - lastDamage) * partialTicks else damage
        shownDamage = if (goal >= shownDamage) goal else max(goal, shownDamage - dt * DAMAGE_FADES)
        sinceDamage = if (damage > 0.0f) 0.0f else sinceDamage + dt
    }

    private fun change() {
        mined = target.key
        motion.broken = shownDamage
        if (between.get() == BoxMotion.Between.SLIDE) return
        damage = 0.0f
        lastDamage = 0.0f
        shownDamage = 0.0f
    }

    private fun aim(hit: MovingObjectPosition) {
        aimed[0] = hit.hitVec.xCoord
        aimed[1] = hit.hitVec.yCoord
        aimed[2] = hit.hitVec.zCoord
        aimedSide = hit.sideHit.index
    }

    private fun broke(mc: Minecraft, world: World) {
        if (world.getBlockState(target.pos).block.material !== Material.air) return
        val mine = sinceDamage < JUST_NOW || mc.gameSettings.keyBindAttack.isKeyDown
        if (!mine || motion.alpha <= 0.0f) return
        if (burst.get()) {
            if (bursts.size >= BURSTS) bursts.removeAt(0)
            bursts.add(Burst(target.box, motion.seed))
        }
        shownDamage = 0.0f
        motion.drop()
    }

    override fun onWorldChange() {
        forget()
        OutlineHooks.broken = false
    }

    override fun onDisable() {
        forget()
        OutlineHooks.broken = false
    }

    private fun forget() {
        motion.clear()
        bursts.clear()
        target.forget()
        stood = false
        damage = 0.0f
        lastDamage = 0.0f
        shownDamage = 0.0f
        sinceDamage = 1.0f
        lastNanos = 0L
    }

    override fun getAccentColor(time: Double): Int = selected.accent()

    override fun getOptionColor(setting: Setting?, option: Enum<*>?, time: Double): Int =
        if (setting === style && option is OutlineType) styleOf(option).swatch() else 0

    override val previewInfo: String?
        get() = if (millis <= 0.0f || !isEnabled) null else String.format(Locale.ROOT, "%.2f ms / frame", millis)

    override val notice: Notice?
        get() = if (OptiFineCompat.shadersActive()) SHADER_PACK else null

    override fun hasPreview(): Boolean = true

    override fun showsPreviewMannequin(): Boolean = false

    override val previewLabel: String
        get() = style.get().displayName()

    override val previewStage: PreviewStage
        get() = stage.view

    override val previewTests: Array<String>
        get() = OutlineStage.CHIPS

    override fun getPreviewTestTooltip(index: Int): String? = OutlineStage.tip(index)

    override fun runPreviewTest(index: Int) {
        stage.run(index)
    }

    override fun restartPreview() {
        stage.restart()
    }

    override fun renderPreview(dt: Float) {
        stage.draw(dt)
    }

    private inner class Item : PassItem {
        private val look = OutlineLook()

        override fun passes(): Int = FxPass.TRANSLUCENT.bit()

        override fun passDistanceSq(): Double {
            val rm = Minecraft.getMinecraft().renderManager
            val b = motion.box
            return camera.distanceSq((b[0] + b[3]) * 0.5 - rm.viewerPosX, (b[1] + b[4]) * 0.5 - rm.viewerPosY, (b[2] + b[5]) * 0.5 - rm.viewerPosZ)
        }

        override fun drawPass(pass: FxPass) {
            val rm = Minecraft.getMinecraft().renderManager
            val x = rm.viewerPosX
            val y = rm.viewerPosY
            val z = rm.viewerPosZ
            for (ghost in motion.leaving) {
                start()
                box(ghost.box, x, y, z)
                look.opacity *= ghost.alpha
                look.seed = ghost.seed
                look.broken = ghost.broken
                paint(x, y, z)
            }
            for (one in bursts) {
                start()
                one.place(look, x, y, z)
                paint(x, y, z)
            }
            if (motion.alpha <= 0.0f) return
            start()
            box(motion.box, x, y, z)
            look.opacity *= motion.alpha
            look.grown = motion.grown
            look.broken = shownDamage
            look.seed = motion.seed
            if (settled()) {
                System.arraycopy(target.laid, 0, look.laid, 0, look.laid.size)
                System.arraycopy(target.buried, 0, look.buried, 0, look.buried.size)
            }
            paint(x, y, z)
        }

        private fun start() {
            look.reset()
            dress(look)
        }

        private fun box(b: DoubleArray, x: Double, y: Double, z: Double) {
            look.place(b[0] - x, b[1] - y, b[2] - z, b[3] - x, b[4] - y, b[5] - z)
        }

        private fun settled(): Boolean {
            for (i in 0 until BoxMotion.SIDES) if (abs(motion.box[i] - target.box[i]) > NEARLY) return false
            return true
        }

        private fun paint(x: Double, y: Double, z: Double) {
            look.seenFrom(camera.posX, camera.posY, camera.posZ)
            look.aimX = (aimed[0] - x - look.x).toFloat()
            look.aimY = (aimed[1] - y - look.y).toFloat()
            look.aimZ = (aimed[2] - z - look.z).toFloat()
            look.side = aimedSide
            OutlineBrush.draw(selected, look, clock)
        }

        override fun passFailed() {
            OutlineHooks.broken = true
        }
    }

    fun stateForTest(): String = String.format(
        Locale.ROOT, "alpha %.2f grown %.2f box %.2f %.2f %.2f damage %.2f bursts %d ghosts %d ms %.3f broken %s",
        motion.alpha, motion.grown, motion.box[0], motion.box[1], motion.box[2], shownDamage, bursts.size, motion.leaving.size, millis, OutlineHooks.broken,
    )

    private companion object {
        val DAMAGE: Field? = Hooks.field(PlayerControllerMP::class.java, "curBlockDamageMP", "field_78770_f")
        const val DAMAGE_FADES = 5.0f
        const val JUST_NOW = 0.3f
        const val BURSTS = 4
        const val NEARLY = 0.03
        val SHADER_PACK = Notice("A shader pack is on, so every look is drawn as a simple glowing line.", false)
    }
}
