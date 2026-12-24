/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.motionblur

import java.util.IdentityHashMap
import java.util.Locale
import java.util.function.BooleanSupplier
import java.util.function.Supplier
import kotlin.math.max
import kotlin.math.min
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.ScaledResolution
import net.minecraft.client.renderer.GlStateManager
import org.lwjgl.opengl.Display
import xyz.zywl.visuals.core.Keybinds
import xyz.zywl.visuals.module.Module
import xyz.zywl.visuals.render.OptiFineCompat
import xyz.zywl.visuals.render.post.PostChain
import xyz.zywl.visuals.setting.BooleanSetting
import xyz.zywl.visuals.setting.Displayable
import xyz.zywl.visuals.setting.KeyBindSetting
import xyz.zywl.visuals.setting.ModeSetting
import xyz.zywl.visuals.setting.Setting
import xyz.zywl.visuals.setting.SettingStyle
import xyz.zywl.visuals.setting.SliderSetting

class MotionBlurModule : Module("motion_blur", "Motion Blur", "Smooth camera motion: Lunar-style trails or shader-pack camera blur.", false) {
    private val owners = Array(BlurStyle.values().size) { Owner(BlurStyle.values()[it]) }
    private val looks = IdentityHashMap<SliderSetting, DoubleArray>()
    private var debugText = ""
    private var debugScale = 1.0f
    private var debugNextMs = 0L

    private val startingLooks: StartingLooks = object : StartingLooks {
        override fun targets(): List<SliderSetting> {
            val out = ArrayList<SliderSetting>()
            for (s in looks.keys) {
                if (s.isVisible) {
                    out.add(s)
                }
            }
            if (out.size > 1) {
                out.sortWith { a, b -> settings.indexOf(a) - settings.indexOf(b) }
            }
            return out
        }

        override fun value(slider: SliderSetting, look: Int): Double {
            val v = looks[slider] ?: return slider.default
            return v[max(0, min(2, look))]
        }

        override fun tooltip(look: Int): String {
            val sb = StringBuilder(
                when (look) {
                    0 -> "A lighter blur"
                    1 -> "The default blur"
                    else -> "A stronger blur"
                },
            )
            var sep = " ("
            for (s in targets()) {
                sb.append(sep).append(s.label).append(' ').append(format(value(s, look))).append(s.unit)
                sep = ", "
            }
            return sb.append(if (sep == ", ") ")" else "").toString()
        }

        override fun after(): String = "style"

        override fun rowTooltip(): String = "A starting point for this style's strength and blur; you can fine-tune it after"
    }

    @JvmField
    val style: ModeSetting<BlurStyle>

    @JvmField
    val classicStrength: SliderSetting

    @JvmField
    val realisticStrength: SliderSetting

    @JvmField
    val realisticMovement: SliderSetting

    @JvmField
    val realisticMaxLength: SliderSetting

    @JvmField
    val realisticQuality: ModeSetting<Quality>

    @JvmField
    val hybridStrength: SliderSetting

    @JvmField
    val hybridTrails: SliderSetting

    @JvmField
    val hybridMovement: SliderSetting

    @JvmField
    val hybridMaxLength: SliderSetting

    @JvmField
    val hybridQuality: ModeSetting<Quality>

    @JvmField
    val debug: BooleanSetting

    @JvmField
    val fpsIndependent: BooleanSetting

    @JvmField
    val onlyTurning: BooleanSetting

    @JvmField
    val turnSpeed: SliderSetting

    @JvmField
    val firstPerson: BooleanSetting

    @JvmField
    val thirdPerson: BooleanSetting

    @JvmField
    val inMenus: BooleanSetting

    @JvmField
    val blurHand: BooleanSetting

    @JvmField
    val toggleKey: KeyBindSetting

    @JvmField
    val trailLook: ModeSetting<TrailLook>

    @JvmField
    val naturalLight: BooleanSetting

    @JvmField
    val matchRefresh: BooleanSetting

    @JvmField
    val precision: ModeSetting<Precision>

    private val pass: MotionBlurPass

    init {
        style = add(
            ModeSetting(
                "style",
                "Style",
                "Classic blends each frame with the ones before it, so motion leaves trails, also on moving players. Realistic blurs the camera's motion like a shader pack: turning and moving blur the world, standing still is sharp. Hybrid is Realistic with a light Classic trail on top, so moving players leave a faint trail too.",
                BlurStyle::class.java,
                BlurStyle.CLASSIC,
            ).style(ModeSetting.Style.CARDS).keywords(
                "motion blur", "blur", "lunar", "badlion", "frame blending", "trails", "smear", "ghosting", "shader", "camera blur", "realistic",
            ),
        )
        classicStrength = slider(
            BlurStyle.CLASSIC,
            SliderSetting("classic.strength", "Strength", "How long the trails last: 0% turns the blur off (it then costs nothing).", 0.0, 100.0, 40.0, 1.0)
                .unit("%").keywords("blur amount", "intensity", "trail length"),
            25.0, 40.0, 65.0,
        )
        realisticStrength = slider(
            BlurStyle.REALISTIC,
            SliderSetting(
                "realistic.strength",
                "Strength",
                "How long the camera's shutter stays open: 50% is a 180° shutter, like film; 0% turns the blur off (it then costs nothing). Realistic blurs only the camera's motion: players who move while you stand still stay sharp (Hybrid adds trails for them), see-through blocks and particles take the blur of what is behind them, and in third person your own model blurs as you turn.",
                0.0, 100.0, 50.0, 1.0,
            ).unit("%").keywords("blur amount", "intensity", "shutter"),
            30.0, 50.0, 80.0,
        )
        realisticMovement = slider(
            BlurStyle.REALISTIC,
            SliderSetting("realistic.movement", "Movement Blur", "How much walking, strafing and falling blur the world; 0%: only turning does.", 0.0, 100.0, 50.0, 1.0)
                .unit("%").keywords("walking", "strafing", "moving", "falling"),
            25.0, 50.0, 75.0,
        )
        realisticMaxLength = slider(
            BlurStyle.REALISTIC,
            SliderSetting("realistic.maxLength", "Max Blur Length", "The longest a streak gets, in % of the screen's height: caps the blur of a fast flick.", 1.0, 15.0, 5.0, 0.5)
                .unit("%").keywords("flick", "streak", "length", "cap"),
            3.0, 5.0, 8.0,
        )
        realisticQuality = add(
            own(
                BlurStyle.REALISTIC,
                ModeSetting("realistic.quality", "Quality", "How many samples each pixel's streak takes: more are smoother and cost more.", Quality::class.java, Quality.MEDIUM)
                    .keywords("samples", "performance"),
            ),
        )
        hybridStrength = slider(
            BlurStyle.HYBRID,
            SliderSetting("hybrid.strength", "Strength", "How long the camera's shutter stays open (Realistic's blur): 50% is a 180° shutter; 0% leaves only the trails.", 0.0, 100.0, 45.0, 1.0)
                .unit("%").keywords("blur amount", "intensity", "shutter"),
            30.0, 45.0, 70.0,
        )
        hybridTrails = slider(
            BlurStyle.HYBRID,
            SliderSetting(
                "hybrid.trails",
                "Trails",
                "How strong the light Classic trail on top is, so moving players leave a faint trail too; 0% leaves only the camera blur.",
                0.0, 100.0, 25.0, 1.0,
            ).unit("%").keywords("trail", "ghosting", "players"),
            15.0, 25.0, 40.0,
        )
        hybridMovement = slider(
            BlurStyle.HYBRID,
            SliderSetting("hybrid.movement", "Movement Blur", "How much walking, strafing and falling blur the world; 0%: only turning does.", 0.0, 100.0, 50.0, 1.0)
                .unit("%").keywords("walking", "strafing", "moving", "falling"),
            25.0, 50.0, 75.0,
        )
        hybridMaxLength = slider(
            BlurStyle.HYBRID,
            SliderSetting("hybrid.maxLength", "Max Blur Length", "The longest a streak gets, in % of the screen's height: caps the blur of a fast flick.", 1.0, 15.0, 5.0, 0.5)
                .unit("%").keywords("flick", "streak", "length", "cap"),
            3.0, 5.0, 8.0,
        )
        hybridQuality = add(
            own(
                BlurStyle.HYBRID,
                ModeSetting("hybrid.quality", "Quality", "How many samples each pixel's streak takes: more are smoother and cost more.", Quality::class.java, Quality.MEDIUM)
                    .keywords("samples", "performance"),
            ),
        )
        val trails = BooleanSupplier { style.get().trails() }
        fpsIndependent = add(
            BooleanSetting("fpsIndependent", "FPS-Independent", "The same blur at 60 or 600 FPS. Off: the old behaviour, where more FPS means less blur.", true)
                .keywords("fps", "frame rate", "framerate"),
        )
        onlyTurning = add(
            BooleanSetting("onlyTurning", "Only While Turning", "Trails appear only while the camera turns, so standing still and walking stay sharp.", false)
                .visibleWhen<BooleanSetting>(trails).keywords("turning", "camera", "flick"),
        )
        val turningOn = BooleanSupplier { onlyTurning.get() }
        turnSpeed = add(
            SliderSetting("turnSpeed", "Turn Speed for Full Blur", "How fast the camera has to turn for the full blur; slower turns blur less.", 30.0, 720.0, 180.0, 10.0)
                .unit("°/s").visibleWhen<SliderSetting>(trails).visibleWhen<SliderSetting>(turningOn).keywords("turn speed", "sensitivity"),
        )
        firstPerson = add(BooleanSetting("firstPerson", "First Person", "Blur in first person.", true))
        thirdPerson = add(BooleanSetting("thirdPerson", "Third Person", "Blur in both third-person views (F5).", true).keywords("f5", "third person"))
        inMenus = add(
            BooleanSetting(
                "inMenus",
                "While a Menu Is Open",
                "Keep blurring the world behind chat and inventories. This mod's menu always keeps it running, so changes show live.",
                true,
            ).keywords("chat", "inventory", "gui", "menu"),
        )
        blurHand = add(
            BooleanSetting(
                "blurHand",
                "Blur Hand & Held Item",
                "Your hand and the item you hold (Weapons' models and Glow's halo too) trail with the world. Off: they stay sharp.",
                false,
            ).visibleWhen<BooleanSetting>(trails).keywords("hand", "held item", "sword", "item"),
        )
        toggleKey = add(
            KeyBindSetting(
                "toggleKey",
                "Toggle Key",
                "A key that turns Motion Blur on and off, with the island's notice (also in Options › Controls).",
                Supplier { Keybinds.toggleOf(this) },
            ).keywords("keybind", "hotkey", "toggle"),
        )
        trailLook = add(
            ModeSetting(
                "trailLook",
                "Trail Look",
                "Smooth fades old frames evenly; Phosphor keeps only their bright parts, like the old Super Secret Settings shader.",
                TrailLook::class.java,
                TrailLook.SMOOTH,
            ).visibleWhen<ModeSetting<TrailLook>>(trails).keywords("phosphor", "super secret settings"),
        )
        naturalLight = add(
            BooleanSetting(
                "naturalLight",
                "Natural Light Blending",
                "Blends in linear light, like a real camera, for cleaner, brighter trails. Trails need High precision for it.",
                true,
            ).keywords("linear", "gamma", "camera"),
        )
        matchRefresh = add(
            BooleanSetting(
                "matchRefresh",
                "Match Monitor Refresh Rate",
                "Uses your monitor's refresh rate instead of 60 FPS as the reference, so high-refresh monitors get proportionally less blur.",
                false,
            ).keywords("hz", "refresh rate", "144hz", "240hz"),
        )
        precision = add(
            ModeSetting(
                "precision",
                "Buffer Precision",
                "Auto picks High where the graphics card supports it. Standard uses less memory; faint trails then fade in small steps.",
                Precision::class.java,
                Precision.AUTO,
            ).keywords("hdr", "float", "16-bit", "banding"),
        )
        debug = add(
            BooleanSetting(
                "debug",
                "Debug Overlay",
                "One small line on the HUD: the style, FPS, frame time, the trails' keep factor, the precision, where it hooks in, and what it costs (GPU time where the graphics card can measure it).",
                false,
            ).keywords("debug", "performance", "cost", "fps"),
        )
        group("Main", style, classicStrength, realisticStrength, hybridStrength, hybridTrails)
        group("Motion", fpsIndependent, realisticMovement, realisticMaxLength, hybridMovement, hybridMaxLength, onlyTurning, turnSpeed)
        group("When it shows", firstPerson, thirdPerson, inMenus, blurHand, toggleKey)
        group("Advanced", realisticQuality, hybridQuality, trailLook, naturalLight, matchRefresh, precision, debug)
        pass = MotionBlurPass(this)
        PostChain.register(pass)
        val restart = Runnable { pass.reset() }
        style.addListener(restart)
        blurHand.addListener(restart)
    }

    private fun <S : Setting> own(s: BlurStyle, setting: S): S = setting.ownedBy(owners[s.ordinal])

    private fun slider(s: BlurStyle, setting: SliderSetting, lighter: Double, default: Double, stronger: Double): SliderSetting {
        val slider = add(own(s, setting))
        looks[slider] = doubleArrayOf(lighter, default, stronger)
        return slider
    }

    internal fun strength(): Float = when (style.get()) {
        BlurStyle.REALISTIC -> realisticStrength.getFloat()
        BlurStyle.HYBRID -> hybridStrength.getFloat()
        else -> classicStrength.getFloat()
    }

    internal fun cameraStrength(): Float = when (style.get()) {
        BlurStyle.REALISTIC -> realisticStrength.getFloat()
        BlurStyle.HYBRID -> hybridStrength.getFloat()
        else -> 0.0f
    }

    internal fun trailStrength(): Float = when (style.get()) {
        BlurStyle.CLASSIC -> classicStrength.getFloat()
        BlurStyle.HYBRID -> hybridTrails.getFloat()
        else -> 0.0f
    }

    private fun hybrid(): Boolean = style.get() == BlurStyle.HYBRID

    internal fun movement(): Float = (if (hybrid()) hybridMovement else realisticMovement).getFloat() / 100.0f

    internal fun maxLength(): Float = (if (hybrid()) hybridMaxLength else realisticMaxLength).getFloat() / 100.0f

    internal fun quality(): Int = (if (hybrid()) hybridQuality else realisticQuality).get().ordinal

    internal fun referenceHz(): Float = if (matchRefresh.get()) refreshRate() else 60.0f

    override fun onEnable() {
        pass.reset()
    }

    override fun onDisable() {
        pass.release()
    }

    override fun onWorldChange() {
        pass.reset()
    }

    override fun onClientTick() {
        pass.releaseIfIdle()
    }

    override fun optionArtHeight(setting: Setting?): Float = if (setting === style) 22.0f else 0.0f

    override fun drawOptionArt(
        setting: Setting?,
        option: Enum<*>?,
        x: Float,
        y: Float,
        w: Float,
        h: Float,
        time: Double,
        selected: Boolean,
        accent: Int,
    ) {
        if (setting === style && option is BlurStyle) {
            CardArt.draw(option, x, y, w, h, time, selected, accent)
        }
    }

    override fun startingLooks(): StartingLooks = startingLooks

    override val notice: Notice?
        get() {
            val failure = pass.failure()
            if (failure != null) {
                return Notice("Motion Blur stopped working on this graphics driver ($failure) and is off until the game restarts. The log has the details.", true)
            }
            val mc = Minecraft.getMinecraft()
            if (mc.gameSettings != null && mc.gameSettings.anaglyph) {
                return Notice("Motion Blur is off while 3D Anaglyph is on (Options › Video Settings).", false)
            }
            if (OptiFineCompat.shadersActive()) {
                return Notice("Paused while a shader pack is active. Shader packs have their own motion blur.", false)
            }
            if (precision.get() == Precision.HIGH && pass.highRefused()) {
                return Notice(
                    "This graphics driver can't keep the trails in High precision, so Standard is used: faint trails fade in small steps, and Natural Light Blending is off.",
                    false,
                )
            }
            return null
        }

    override fun summary(): String = style.get().displayName() + " " + Math.round(strength()) + "%"

    override fun onRenderHud(partialTicks: Float) {
        val mc = Minecraft.getMinecraft()
        if (!debug.get() || mc.gameSettings.showDebugInfo) {
            return
        }
        val now = System.currentTimeMillis()
        if (now >= debugNextMs) {
            debugNextMs = now + DEBUG_REFRESH_MS
            debugText = pass.debugLine()
            val res = ScaledResolution(mc)
            var s = min(1.0f, 2.0f / res.scaleFactor.toFloat())
            val w = mc.fontRendererObj.getStringWidth(debugText)
            if (w.toFloat() * s > (res.scaledWidth - 4).toFloat()) {
                s = (res.scaledWidth - 4).toFloat() / max(1, w).toFloat()
            }
            debugScale = s
        }
        GlStateManager.pushMatrix()
        GlStateManager.translate(2.0f, 2.0f, 0.0f)
        GlStateManager.scale(debugScale, debugScale, 1.0f)
        mc.fontRendererObj.drawStringWithShadow(debugText, 0.0f, 0.0f, DEBUG_COLOR)
        GlStateManager.popMatrix()
    }

    fun debugLineForTest(): String = pass.debugLine()

    fun stateForTest(): String = pass.stateForTest()

    fun allocatedForTest(): Boolean = pass.allocatedForTest()

    fun resetsForTest(): String = pass.resetsForTest()

    fun farMotionForTest(): Float {
        val mc = Minecraft.getMinecraft()
        return pass.cameraForTest().farMotionForTest(mc.displayWidth.toFloat() / max(1, mc.displayHeight).toFloat())
    }

    fun passForTest(): PostChain.Pass = pass

    enum class TrailLook(private val label: String, private val details: String) : Displayable {
        SMOOTH("Smooth", "Old frames fade evenly"),
        PHOSPHOR("Phosphor", "Only the bright parts of old frames linger, like the old Super Secret Settings shader"),
        ;

        override fun displayName(): String = label

        override fun description(): String = details
    }

    enum class Quality(private val label: String, private val details: String) : Displayable {
        LOW("Low", "6 samples: the fastest"),
        MEDIUM("Medium", "10 samples"),
        HIGH("High", "16 samples: smooth streaks"),
        ULTRA("Ultra", "24 samples: the smoothest, for screenshots and recordings"),
        ;

        override fun displayName(): String = label

        override fun description(): String = details
    }

    enum class Precision(private val label: String, private val details: String) : Displayable {
        AUTO("Auto", "High where the graphics card supports it, else Standard"),
        HIGH("High", "16-bit float history: faint trails fade smoothly, Natural Light Blending works"),
        STANDARD("Standard", "8-bit history: less memory; faint trails fade in small steps"),
        ;

        override fun displayName(): String = label

        override fun description(): String = details
    }

    private inner class Owner(private val s: BlurStyle) : SettingStyle {
        override fun styleName(): String = s.displayName()

        override fun isShown(): Boolean = style.get() == s

        override fun isActive(): Boolean = isShown()

        override fun isMultiple(): Boolean = false

        override fun show() {
            style.set(s)
        }
    }

    companion object {
        private const val DEBUG_REFRESH_MS = 250L
        private const val DEBUG_COLOR = 0xFFF1F3F8.toInt()
        private const val REFRESH_RECHECK_MS = 5000L
        private var refresh = -1.0f
        private var refreshCheckedMs = 0L

        @JvmStatic
        internal fun refreshRate(): Float {
            val now = System.currentTimeMillis()
            if (refresh < 0.0f || now - refreshCheckedMs > REFRESH_RECHECK_MS) {
                refreshCheckedMs = now
                var hz = 60.0f
                try {
                    val mode = Display.getDesktopDisplayMode()
                    if (mode != null && mode.frequency >= 24) {
                        hz = min(500.0f, mode.frequency.toFloat())
                    }
                } catch (e: LinkageError) {
                    hz = 60.0f
                } catch (e: RuntimeException) {
                    hz = 60.0f
                }
                refresh = hz
            }
            return refresh
        }

        private fun group(group: String, vararg settings: Setting) {
            for (s in settings) {
                s.group<Setting>(group)
            }
        }

        private fun format(v: Double): String = if (v == Math.rint(v)) v.toLong().toString() else String.format(Locale.ROOT, "%.1f", v)
    }
}
