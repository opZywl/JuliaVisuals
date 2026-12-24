/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.ui.nametag

import java.util.WeakHashMap
import java.util.function.BooleanSupplier
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import net.minecraft.client.Minecraft
import net.minecraft.client.renderer.entity.Render
import net.minecraft.client.renderer.entity.RenderManager
import net.minecraft.client.renderer.entity.RendererLivingEntity
import net.minecraft.entity.Entity
import net.minecraft.entity.EntityLivingBase
import net.minecraft.entity.player.EntityPlayer
import net.minecraft.scoreboard.ScorePlayerTeam
import xyz.zywl.visuals.core.ClientClock
import xyz.zywl.visuals.core.Core
import xyz.zywl.visuals.hud.CostMeter
import xyz.zywl.visuals.hud.HudFont
import xyz.zywl.visuals.hud.HudLook
import xyz.zywl.visuals.module.MiniSection
import xyz.zywl.visuals.module.ui.UiElement
import xyz.zywl.visuals.module.ui.UiHooks
import xyz.zywl.visuals.module.ui.UiModule
import xyz.zywl.visuals.module.ui.scoreboard.ScoreboardElement
import xyz.zywl.visuals.module.watermark.WaterMarkModule
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.setting.BooleanSetting
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.Displayable
import xyz.zywl.visuals.setting.ModeSetting
import xyz.zywl.visuals.setting.SliderSetting

class NametagElement(module: UiModule, section: MiniSection) : UiElement(module, section) {
    internal lateinit var myBackground: BooleanSetting
    internal lateinit var othersBackground: BooleanSetting
    internal lateinit var outline: BooleanSetting
    internal lateinit var shadow: BooleanSetting
    internal lateinit var shimmer: BooleanSetting
    internal lateinit var alsoTabChat: BooleanSetting
    internal lateinit var showOwn: BooleanSetting
    internal lateinit var border: BooleanSetting
    internal lateinit var shape: ModeSetting<Shape>
    internal lateinit var look: ModeSetting<HudLook.Mode>
    internal lateinit var glint: ModeSetting<HudLook.Glint>
    internal lateinit var opacity: SliderSetting
    internal lateinit var radius: SliderSetting
    internal lateinit var font: ModeSetting<ScoreboardElement.Font>
    internal lateinit var size: SliderSetting
    internal lateinit var colorCount: SliderSetting
    internal lateinit var colorSpeed: SliderSetting
    internal lateinit var glowStrength: SliderSetting
    internal lateinit var nameColor: ModeSetting<NameColor>
    internal lateinit var colors: Array<ColorSetting>
    internal lateinit var direction: ModeSetting<Direction>
    internal lateinit var glow: ModeSetting<Glow>
    internal lateinit var holograms: ModeSetting<ScoreboardElement.Kind>
    internal val renderer = NametagRenderer(this)
    internal val hudLook = HudLook()
    internal val cost = CostMeter()
    private var hookIn: Boolean? = null
    private var sneakHookIn: Boolean? = null
    private var ownHookIn: Boolean? = null
    private var failed = false
    private var drawnThisFrame = 0
    private var frameNanos = 0L
    private val notNames = WeakHashMap<Entity, String>()
    private var lastFrame = -1
    private var frameNumber = 0
    private var frameSum = 0L
    private val frameCost = CostMeter()
    private var lookNanos = 0L
    internal var lastPreview: NametagPreviewWidget? = null

    override fun addSettings() {
        own(NametagPreviewSetting(this).keywords<NametagPreviewSetting>("nametag", "name tag", "preview"), section.name)
        val bg = "Background"
        myBackground = own(
            BooleanSetting("nametag.myBackground", "My Background", "The background behind your own name.", true).keywords("nametag", "name tag"),
            bg,
        )
        othersBackground = own(
            BooleanSetting("nametag.othersBackground", "Others' Backgrounds", "The background behind other players' names (and holograms', when themed).", true)
                .keywords("nametag", "name tag"),
            bg,
        )
        shape = own(
            ModeSetting("nametag.shape", "Shape", "Vanilla's square or a rounded, themed one.", Shape::class.java, Shape.ROUNDED).keywords("rounded", "square"),
            bg,
        )
        val roundedShape = BooleanSupplier { shape.get() == Shape.ROUNDED }
        look = own(
            ModeSetting(
                "nametag.look",
                "Look",
                "The island's own look (its pill shape, opacity and outline, in the theme's colors), or the names' own opacity, corner radius and border.",
                HudLook.Mode::class.java,
                HudLook.Mode.SAME,
            ).visibleWhen<ModeSetting<HudLook.Mode>>(roundedShape).keywords("sync", "gui", "theme", "watermark"),
            bg,
        )
        val customLook = BooleanSupplier { roundedShape.asBoolean && look.get() == HudLook.Mode.CUSTOM }
        opacity = own(
            SliderSetting("nametag.opacity", "Background Opacity", "How solid the background is (through walls never more than vanilla's).", 0.1, 1.0, 0.8, 0.05)
                .visibleWhen(customLook),
            bg,
        )
        radius = own(
            SliderSetting("nametag.radius", "Corner Radius", "How round its corners are (5: a pill).", 0.0, 5.0, 3.5, 0.5).visibleWhen(customLook),
            bg,
        )
        border = own(BooleanSetting("nametag.border", "Border", "A thin outline in the theme's color.", false).visibleWhen(customLook), bg)
        glint = own(
            ModeSetting("nametag.glint", "Glint", "The island's glint, in time with it (never through walls).", HudLook.Glint::class.java, HudLook.Glint.SAME)
                .visibleWhen<ModeSetting<HudLook.Glint>>(roundedShape).keywords("shine"),
            bg,
        )
        outline = own(BooleanSetting("nametag.outline", "Accent Outline", "A thin outline in the accent color.", false).visibleWhen(roundedShape), bg)
        val tx = "Text"
        font = own(
            ModeSetting("nametag.font", "Font", "Minecraft's font or the mod's.", ScoreboardElement.Font::class.java, ScoreboardElement.Font.MOD)
                .keywords("mod font"),
            tx,
        )
        shadow = own(BooleanSetting("nametag.shadow", "Drop Shadow", "A shadow under the letters (vanilla's names have none).", false), tx)
        size = own(
            SliderSetting(
                "nametag.size",
                "Size",
                "How big names are (from their bottom edge, so the score under a name stays clear).",
                50.0, 200.0, 100.0, 5.0,
            ).unit("%"),
            tx,
        )
        val nc = "My Name Color"
        nameColor = own(
            ModeSetting("nametag.nameColor", "My Name Color", "Your own name's color, only on your screen.", NameColor::class.java, NameColor.VANILLA)
                .keywords("gradient", "chroma", "rainbow", "color"),
            nc,
        )
        val custom = BooleanSupplier { nameColor.get() != NameColor.VANILLA && nameColor.get() != NameColor.CHROMA }
        val several = BooleanSupplier { nameColor.get() == NameColor.GRADIENT || nameColor.get() == NameColor.ANIMATED }
        colorCount = own(SliderSetting("nametag.colorCount", "Colors", "How many colors the gradient has.", 2.0, 4.0, 2.0, 1.0).visibleWhen(several), nc)
        colors = Array(DEFAULT_COLORS.size) { i ->
            own(
                ColorSetting(
                    "nametag.color${i + 1}",
                    if (i == 0) "Color" else "Color ${i + 1}",
                    "One of your name's colors.",
                    ColorSetting.Mode.STATIC,
                    DEFAULT_COLORS[i],
                    DEFAULT_COLORS[(i + 1) % DEFAULT_COLORS.size],
                    1.0,
                ).skipSetAll().visibleWhen<ColorSetting>(if (i == 0) custom else BooleanSupplier { several.asBoolean && i < colorCount.getInt() }),
                nc,
            )
        }
        colorSpeed = own(
            SliderSetting("nametag.colorSpeed", "Speed", "How fast the colors move.", 0.1, 3.0, 1.0, 0.05)
                .unit("\u00d7").visibleWhen { nameColor.get() == NameColor.ANIMATED || nameColor.get() == NameColor.CHROMA },
            nc,
        )
        direction = own(
            ModeSetting("nametag.direction", "Direction", "Which way the colors flow.", Direction::class.java, Direction.RIGHT)
                .visibleWhen { nameColor.get() == NameColor.ANIMATED },
            nc,
        )
        shimmer = own(
            BooleanSetting("nametag.shimmer", "Shimmer", "Now and then, a soft shine runs across your name's letters.", false).keywords("shine", "sparkle"),
            nc,
        )
        alsoTabChat = own(
            BooleanSetting(
                "nametag.alsoTabChat",
                "Also in Tab and Chat",
                "Your name in the same colors in the tab list and the chat (while their mini sections are on).",
                false,
            ).keywords("tab", "chat"),
            nc,
        )
        val gl = "Glow"
        glow = own(
            ModeSetting("nametag.glow", "Glow", "A soft glow behind the letters, in the name's colors (never through walls).", Glow::class.java, Glow.OFF)
                .keywords("glow", "halo"),
            gl,
        )
        glowStrength = own(
            SliderSetting("nametag.glowStrength", "Glow Strength", "How strong the glow is.", 0.1, 1.0, 0.6, 0.05).visibleWhen { glow.get() != Glow.OFF },
            gl,
        )
        val more = "More"
        showOwn = own(
            BooleanSetting("nametag.showOwn", "My Nametag in Third Person", "Your own name above your head in third person (vanilla never shows it).", false)
                .keywords("own name", "f5", "third person"),
            more,
        )
        holograms = own(
            ModeSetting(
                "nametag.holograms",
                "Holograms and Named Mobs",
                "Floating text (armor stands) and mobs with names: vanilla, or themed like players' names.",
                ScoreboardElement.Kind::class.java,
                ScoreboardElement.Kind.VANILLA,
            ).keywords("hologram", "armor stand", "mob", "npc"),
            more,
        )
    }

    override fun applyTheme() {
        shape.set(Shape.ROUNDED)
        look.set(HudLook.Mode.SAME)
        font.set(ScoreboardElement.Font.MOD)
    }

    internal fun hookIn(): Boolean = hookIn ?: UiHooks.installed("nametag", Render::class.java).also {
        hookIn = it
        if (!it) {
            Core.LOG.warn("UI: the nametag hook is missing (another mod changed Render.renderLivingLabel); nametags stay vanilla")
        }
    }

    private fun sneakHookIn(): Boolean =
        sneakHookIn ?: UiHooks.installed("nametagSneak", RendererLivingEntity::class.java).also { sneakHookIn = it }

    private fun ownHookIn(): Boolean =
        ownHookIn ?: UiHooks.installed("nametagOwn", RendererLivingEntity::class.java).also { ownHookIn = it }

    fun fail() {
        failed = true
    }

    fun active(): Boolean = on() && !failed && hookIn()

    override fun notice(): String? = when {
        failed -> "Nametags ran into a problem and are vanilla until the game restarts (the log says more)."
        !hookIn() -> "Nametags can't be restyled here: another mod changed how Minecraft draws them, so they stay vanilla."
        isLabyMod() -> "With LabyMod, restyled names take the place of LabyMod's own nametags (its badges beside names then don't show)."
        else -> null
    }

    internal fun who(entity: Entity?, str: String?): Who? {
        if (entity == null || str == null || !isName(entity, str)) return null
        val mc = Minecraft.getMinecraft()
        if (entity === mc.thePlayer || entity === mc.renderManager.livingPlayer) return Who.ME
        if (entity is EntityPlayer) return Who.OTHER
        return if (holograms.get() == ScoreboardElement.Kind.THEMED) Who.THING else null
    }

    private fun isName(entity: Entity, str: String): Boolean {
        val quick = if (entity is EntityPlayer) ScorePlayerTeam.formatPlayerName(entity.team, entity.name) else entity.name
        if (str.length == quick.length + 2 && str.startsWith(quick) && str.endsWith("\u00a7r")) return true
        if (str == notNames[entity]) return false
        val name = str == entity.displayName.formattedText
        if (!name) notNames[entity] = str
        return name
    }

    fun label(render: Render<*>?, entity: Entity?, str: String?, x: Double, y: Double, z: Double, maxDistance: Int): Boolean {
        val rm = render!!.renderManager ?: return false
        if (rm.livingPlayer == null || entity!!.getDistanceSqToEntity(rm.livingPlayer) > (maxDistance * maxDistance).toDouble()) return false
        val who = who(entity, str) ?: return false
        draw(entity, str!!, x, y, z, who, entity.isSneaking, rm)
        return true
    }

    fun sneakingLabel(render: RendererLivingEntity<*>?, entity: EntityLivingBase?, x: Double, y: Double, z: Double): Boolean {
        if (!sneakHookIn()) return false
        val str = entity!!.displayName.formattedText
        val who = who(entity, str) ?: return false
        val labelY = y - (if (entity.isChild) entity.height / 2.0 else 0.0)
        draw(entity, str, x, labelY, z, who, true, render!!.renderManager)
        return true
    }

    fun canRenderName(entity: EntityLivingBase?): Boolean? {
        if (!showOwn.get() || !ownHookIn()) return null
        val mc = Minecraft.getMinecraft()
        val me = mc.thePlayer
        if (entity !== me || mc.gameSettings.thirdPersonView == 0) return null
        return Minecraft.isGuiEnabled() && !me.isInvisibleToPlayer(me) && me.riddenByEntity == null
    }

    private fun draw(entity: Entity, str: String, x: Double, y: Double, z: Double, who: Who, sneaking: Boolean, rm: RenderManager) {
        val start = System.nanoTime()
        val now = ClientClock.nanos()
        if (frameNumber != lastFrame || now - frameNanos > STALE_FRAME_NANOS) {
            if (frameSum > 0L) frameCost.add(frameSum)
            frameSum = 0L
            lastFrame = frameNumber
            frameNanos = now
            drawnThisFrame = 0
            renderer.newFrame()
        }
        drawnThisFrame++
        try {
            renderer.drawWorld(entity, str, x, y, z, who, sneaking, rm)
        } finally {
            val spent = System.nanoTime() - start
            cost.add(spent)
            frameSum += spent
        }
    }

    override fun onRenderOverlay(partialTicks: Float) {
        frameNumber++
    }

    internal fun look(px: Float): HudLook {
        val now = ClientClock.nanos()
        val dt = if (lookNanos == 0L) 0.0f else min(0.1f, (now - lookNanos).toFloat() / 1.0E9f)
        lookNanos = now
        val mode = look.get()
        val l = hudLook
        l.update(mode, true, opacity.getFloat(), radius.getFloat(), border.get(), WaterMarkModule.GlassMode.OFF, glint.get(), px, dt)
        l.glass = false
        l.shadow = false
        l.background = true
        if (mode == HudLook.Mode.SAME) l.radius = LABEL_H / 2.0f
        return l
    }

    internal fun nameColorAt(t: Float, time: Double): Int = when (nameColor.get()) {
        NameColor.VANILLA -> 0
        NameColor.STATIC -> colors[0].getColor(0.0f, time)
        NameColor.GRADIENT -> stops(t, time)
        NameColor.ANIMATED -> {
            val sign = if (direction.get() == Direction.RIGHT) -1.0 else 1.0
            val s = (t + sign * time * colorSpeed.getFloat() * 0.35).toFloat()
            loop(s - floor(s.toDouble()).toFloat(), time)
        }
        NameColor.CHROMA -> {
            val hue = t * 0.35 - time * colorSpeed.getFloat() * 0.2
            ColorUtil.hsv((hue - floor(hue)).toFloat(), 0.8f, 1.0f) or OPAQUE
        }
    }

    internal fun shimmerAt(t: Float, time: Double): Float {
        if (!shimmer.get()) return 0.0f
        val phase = time % 4.0 / 0.9
        if (phase > 1.0) return 0.0f
        val center = (phase * 1.5 - 0.25).toFloat()
        val d = abs(t - center)
        if (d >= 0.2f) return 0.0f
        val k = 1.0f - d / 0.2f
        return 0.6f * k * k
    }

    internal fun customName(): Boolean = nameColor.get() != NameColor.VANILLA || shimmer.get()

    private fun stops(t: Float, time: Double): Int {
        val n = colorCount.getInt().coerceIn(2, 4)
        val f = max(0.0f, min(1.0f, t)) * (n - 1)
        val i = min(n - 2, f.toInt())
        return ColorUtil.lerpOklab(colors[i].getColor(0.0f, time), colors[i + 1].getColor(0.0f, time), f - i)
    }

    private fun loop(s: Float, time: Double): Int {
        val n = colorCount.getInt().coerceIn(2, 4)
        val f = s * n
        val i = min(n - 1, f.toInt())
        return ColorUtil.lerpOklab(colors[i].getColor(0.0f, time), colors[(i + 1) % n].getColor(0.0f, time), f - i)
    }

    fun tintFor(formatted: String, base: Int): IntArray? {
        if (!active() || !customName()) return null
        val name = myName()
        if (name == null || !formatted.contains(name)) return null
        return MyName.tintFormatted(this, formatted, name, ColorSetting.clock(), base)
    }

    fun colorsTabAndChat(): Boolean = active() && alsoTabChat.get() && customName()

    override fun onWorldChange() {
        renderer.forget()
    }

    fun previewTestForTest(button: Int) {
        lastPreview?.test(button)
    }

    fun stateForTest(): String {
        val state = "hook ${inOrMissing(hookIn())}, sneaking hook ${inOrMissing(sneakHookIn())}, own-name hook ${inOrMissing(ownHookIn())}, " +
            "$drawnThisFrame names last frame, ${renderer.describeForTest()}, cost per name ${cost.describe()}"
        cost.reset()
        return state
    }

    fun frameCostForTest(): String {
        val state = "${frameCost.describe()} a frame ($drawnThisFrame names)"
        frameCost.reset()
        return state
    }

    enum class Shape(private val label: String, private val details: String) : Displayable {
        VANILLA("Vanilla", "Vanilla's square, dark background"),
        ROUNDED("Rounded", "Rounded, in the theme's background color and opacity"),
        ;

        override fun displayName(): String = label

        override fun description(): String = details
    }

    enum class NameColor(private val label: String, private val details: String) : Displayable {
        VANILLA("Vanilla", "Your team's color, as the server sets it"),
        STATIC("Static", "One color"),
        GRADIENT("Gradient", "Two to four colors across your name"),
        ANIMATED("Animated Gradient", "Two to four colors flowing across your name"),
        CHROMA("Chroma", "The rainbow, moving across your name"),
        ;

        override fun displayName(): String = label

        override fun description(): String = details
    }

    enum class Direction(private val label: String, private val details: String) : Displayable {
        RIGHT("Left to Right", "The colors flow to the right"),
        LEFT("Right to Left", "The colors flow to the left"),
        ;

        override fun displayName(): String = label

        override fun description(): String = details
    }

    enum class Glow(private val label: String, private val details: String) : Displayable {
        OFF("Off", "No glow"),
        MINE("Mine", "A soft glow behind your own name"),
        EVERYONE("Everyone", "A soft glow behind every player's name, in its colors"),
        ;

        override fun displayName(): String = label

        override fun description(): String = details
    }

    internal enum class Who {
        ME,
        OTHER,
        THING,
    }

    companion object {
        internal const val LABEL_H = 10.0f
        private const val STALE_FRAME_NANOS = 50_000_000L
        private const val OPAQUE = 0xFF000000.toInt()
        private val DEFAULT_COLORS = intArrayOf(0xFFFF4FD8.toInt(), 0xFF6A5CFF.toInt(), 0xFF4FD8FF.toInt(), 0xFFFFC84F.toInt())
        private var labyMod: Boolean? = null

        private fun isLabyMod(): Boolean = labyMod ?: findLabyMod().also { labyMod = it }

        private fun findLabyMod(): Boolean =
            try {
                Class.forName("net.labymod.api.Laby", false, NametagElement::class.java.classLoader)
                true
            } catch (_: Throwable) {
                false
            }

        private fun inOrMissing(installed: Boolean): String = if (installed) "in" else "MISSING"

        @JvmStatic
        internal fun myName(): String? {
            val mc = Minecraft.getMinecraft()
            val me = mc.thePlayer
            return if (me != null) me.name else mc.session.username
        }

        @JvmStatic
        fun drawLine(names: NametagElement?, modFont: Boolean, formatted: String, x: Float, y: Float, color: Int, shadow: Boolean) {
            val tint = names?.tintFor(formatted, color)
            if (modFont) {
                HudFont.setTint(tint)
                HudFont.draw(formatted, x, y, color, shadow)
                HudFont.setTint(null)
            } else {
                MyName.drawVanilla(Minecraft.getMinecraft().fontRendererObj, formatted, x, y, color, shadow, tint)
            }
        }
    }
}
