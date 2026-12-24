/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.sky

import com.google.gson.JsonObject
import net.minecraft.block.material.Material
import net.minecraft.client.Minecraft
import net.minecraft.client.multiplayer.WorldClient
import net.minecraft.entity.Entity
import net.minecraft.entity.effect.EntityLightningBolt
import net.minecraft.util.Vec3
import net.minecraft.world.WorldProvider
import xyz.zywl.visuals.compat.EntityViewRenderEvent
import xyz.zywl.visuals.compat.IRenderHandler
import xyz.zywl.visuals.core.ClientClock
import xyz.zywl.visuals.core.Core
import xyz.zywl.visuals.core.GameClock
import xyz.zywl.visuals.gui.MenuMemory
import xyz.zywl.visuals.gui.widget.Widget
import xyz.zywl.visuals.module.Module
import xyz.zywl.visuals.module.targetaura.TargetAuraModule
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.GpuTimer
import xyz.zywl.visuals.render.OptiFineCompat
import xyz.zywl.visuals.setting.BooleanSetting
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.Displayable
import xyz.zywl.visuals.setting.ModeSetting
import xyz.zywl.visuals.setting.Setting
import xyz.zywl.visuals.setting.SettingStyle
import xyz.zywl.visuals.setting.SliderSetting
import xyz.zywl.visuals.setting.StringMapSetting
import xyz.zywl.visuals.setting.WidgetSetting
import java.io.File
import java.util.EnumMap
import java.util.Locale
import java.util.function.Supplier

class SkyModule : Module("dynamic_skies", "Dynamic Skies", "Living, animated skies, from liquid marble to code rain.", true) {
    @JvmField val style: SkyStyleSetting
    private val skies = EnumMap<SkyStyle, SkySettings>(SkyStyle::class.java)
    @JvmField val perServer: BooleanSetting
    private val serverStyles: StringMapSetting
    @JvmField val hoverPreview: BooleanSetting
    private val options = EnumMap<SkyStyle, Array<Setting>>(SkyStyle::class.java)
    private val optionValues = EnumMap<SkyStyle, FloatArray>(SkyStyle::class.java)
    @JvmField val kaleidoCenter: ModeSetting<Center>
    @JvmField val watcherInvert: BooleanSetting
    private val renderer = SkyRenderer()
    private val frame = SkyRenderer.Frame()
    private val meteors = Meteors()
    private val gpuTimer = GpuTimer()
    private val image = SkyImage(File(Core.instance!!.dataDir, "sky.png"))
    private val skyHandler = object : IRenderHandler() {
        override fun render(partialTicks: Float, world: WorldClient?, mc: Minecraft?) {
            renderSky(partialTicks, world, mc)
        }
    }
    private val noClouds = object : IRenderHandler() {
        override fun render(partialTicks: Float, world: WorldClient?, mc: Minecraft?) = Unit
    }
    private var skyProvider: WorldProvider? = null
    private var previousSky: IRenderHandler? = null
    private var cloudProvider: WorldProvider? = null
    private var previousClouds: IRenderHandler? = null
    private var broken = false
    private var status: String? = null
    private var movedFrame = -1L
    private var lastGameNanos = 0L
    private var lastMenuNanos = 0L
    private val skyTimes = DoubleArray(SkyStyle.entries.size)
    private val spinAngles = DoubleArray(SkyStyle.entries.size)
    private var shown: SkyStyle? = null
    private var fadingFrom: SkyStyle? = null
    private var fade = 1.0f
    private var fadeSeconds = 1.5f
    private var shownByHover = false
    private var hoverCandidate: SkyStyle? = null
    private var hoverSince = 0L
    private var hoverLastCall = 0L
    private var lastMenuFrame = 0L
    private var measuring = false
    private var measureRepeat = 1
    private var flash = 0.0f
    private var lastServer: String? = null
    private var applyingServerStyle = false
    private var night = 1.0f
    private var visibility = 1.0f
    private var worldRain = 0.0f
    private var inWorld = false
    private var viewX = 0.0
    private var viewY = 0.0
    private var viewZ = 0.0
    private var forCards = false
    private var bassAverage = 0.0f
    private var beat = 0.0f
    private var musicForTest = -1.0f
    private var thumbsDrawnNanos = 0L
    private val cardViews = FloatArray(SkyStyle.entries.size * 2)
    private val fogIn = FloatArray(3)
    private val fogOut = FloatArray(3)
    @JvmField internal var tools: SkyToolsWidget? = null
    private var pickStyle = false
    private var pickCustom = 0.0f
    private var pickA = 0
    private var pickB = 0

    init {
        val noMusic = Supplier<String> {
            val watermark = Core.instance!!.waterMark
            if (watermark == null) "Needs the WaterMark's Audio module" else watermark.musicUnavailableReason()
        }
        style = add(
            SkyStyleSetting(this).group<SkyStyleSetting>("Sky")
                .keywords<SkyStyleSetting>("animated sky", "sky", "skybox", "dynamic skies", "style", "background")
        )
        add(
            (object : WidgetSetting(
                "skyTools", "This Sky's Settings", "Copy another sky's settings, give every sky this one's, or put this sky back to its defaults."
            ) {
                override fun createWidget(): Widget = SkyToolsWidget(this@SkyModule)
            }).group<WidgetSetting>("Sky").keywords<WidgetSetting>("copy from", "apply to all skies", "reset this sky", "per sky")
        )
        registerOptions()
        for (s in SkyStyle.entries) {
            val owner = owner(s)
            val opts = options[s]
            if (opts != null) {
                for (setting in opts) add(setting.group<Setting>(s.displayName()).ownedBy<Setting>(owner))
            }
            val settings = SkySettings(s, owner, noMusic)
            for (setting in settings.common) add(setting)
            if (opts != null) settings.setOwn(opts)
            settings.recordDefaults()
            skies[s] = settings
        }
        kaleidoCenter = mode(SkyStyle.KALEIDOSCOPE, 5)
        watcherInvert = bool(SkyStyle.THE_WATCHER, 5)
        perServer = add(
            BooleanSetting("perServer", "Remember Per Server", "Each server (and singleplayer) keeps the sky you picked there.", false)
                .group<BooleanSetting>("Switching")
        )
        serverStyles = add(StringMapSetting("serverStyles"))
        hoverPreview = add(
            BooleanSetting("hoverPreview", "Preview On Hover", "Hovering a card shows its sky on the real sky behind this menu.", true)
                .group<BooleanSetting>("Switching")
        )
        style.addListener {
            rememberForServer()
            MenuMemory.markSeen(style.get().seenKey())
        }
        perServer.addListener { rememberForServer() }
        frame.options = SkyRenderer.Options { optionsOf(it) }
        frame.prepare = SkyRenderer.Prepare { sky, drawingFrame -> applySky(sky, drawingFrame) }
    }

    override val legacyIds: Array<String>
        get() = arrayOf("sky")

    override val legacyNames: Array<String>
        get() = arrayOf("Animated Sky")

    fun of(s: SkyStyle): SkySettings = skies.getValue(s)

    fun current(): SkySettings = of(style.get())

    fun isModified(s: SkyStyle): Boolean = of(s).isModified()

    fun copyInto(from: SkyStyle, to: SkyStyle) {
        if (from != to) of(to).copyFrom(of(from))
    }

    fun applyToAll(from: SkyStyle) {
        for (s in SkyStyle.entries) copyInto(from, s)
    }

    fun resetSky(s: SkyStyle) {
        of(s).reset()
    }

    override fun afterLoad(json: JsonObject?): Boolean {
        MenuMemory.markSeen(style.get().seenKey())
        val config = json!!
        if (!SkySettings.hasSharedSettings(config, of(SkyStyle.entries[0]))) return false
        val perSky = config.get("whenPerSky")?.takeIf { it.isJsonObject }?.asJsonObject ?: JsonObject()
        for (s in SkyStyle.entries) {
            val whenValue = perSky.get(s.name)
            of(s).carryOver(config, whenValue?.takeIf { it.isJsonPrimitive }?.asString)
        }
        return true
    }

    private fun owner(s: SkyStyle): SettingStyle = object : SettingStyle {
        override fun styleName(): String = s.displayName()
        override fun isShown(): Boolean = style.get() == s
        override fun isActive(): Boolean = style.get() == s
        override fun isMultiple(): Boolean = false
        override fun show() = style.set(s)
        override fun kind(): String = "sky"
        override fun kinds(): String = "skies"
        override fun searchGroup(group: String?): String =
            if (group == null || group == s.displayName()) s.displayName() else s.displayName() + " \u203a " + group
        override fun foundElsewhereByNameOnly(): Boolean = true
    }

    private fun options(s: SkyStyle, vararg settings: Setting) {
        options[s] = arrayOf(*settings)
        optionValues[s] = FloatArray(8)
    }

    private fun registerOptions() {
        options(
            SkyStyle.CIRCUIT_MAZE,
            slider("circuit.density", "Trace Density", "How tightly packed the traces are.", 0.5, 2.0, 1.0, 0.05, "x"),
            slider("circuit.pulses", "Pulses", "Bright pulses running along the traces.", 0.0, 1.0, 0.6, 0.05, null),
            slider("circuit.flicker", "Flicker", "How much the traces flicker.", 0.0, 1.0, 0.5, 0.05, null)
        )
        val center = ModeSetting("kaleido.center", "Center", "Where the tunnel opens.", Center::class.java, Center.ZENITH)
        options(
            SkyStyle.KALEIDOSCOPE,
            slider("kaleido.petals", "Petals", "Points of each star.", 4.0, 12.0, 8.0, 1.0, null),
            slider("kaleido.spacing", "Ring Spacing", "Room between the nested rings.", 0.5, 2.0, 1.0, 0.05, "x"),
            slider("kaleido.zoom", "Zoom Speed", "How fast the rings flow outwards.", 0.0, 2.0, 1.0, 0.05, "x"),
            slider("kaleido.spin", "Rotation", "How fast the stars turn (below 0: the other way).", -1.0, 1.0, 0.2, 0.05, null),
            slider("kaleido.blur", "Outer Blur", "How soft the big outer rings get.", 0.0, 1.0, 0.6, 0.05, null),
            center,
            slider("kaleido.direction", "Direction", "Where on the horizon (0 north, 90 east).", 0.0, 359.0, 0.0, 1.0, "\u00b0").visibleWhen<Setting> { center.get() == Center.HORIZON }
        )
        options(
            SkyStyle.THE_WATCHER,
            slider("watcher.direction", "Direction", "Where the eye is (0 north, 90 east).", 0.0, 359.0, 0.0, 1.0, "\u00b0"),
            slider("watcher.height", "Height", "How high above the horizon.", 5.0, 80.0, 28.0, 1.0, "\u00b0"),
            slider("watcher.size", "Size", "How big the eye is.", 0.5, 2.0, 1.0, 0.05, "x"),
            slider("watcher.blink", "Blink Rate", "How often it blinks.", 0.0, 1.0, 0.5, 0.05, null),
            BooleanSetting("watcher.follow", "Follow Me", "The pupil follows where you look.", true),
            BooleanSetting("watcher.invert", "Invert", "A black sky with white dots.", false),
            slider("watcher.dots", "Dot Size", "Size of the halftone dots.", 0.5, 2.0, 1.0, 0.05, "x")
        )
        options(
            SkyStyle.MEGASTRUCTURE,
            slider("mega.lights", "Light Density", "How many lights there are.", 0.0, 1.0, 0.6, 0.05, null),
            slider("mega.drift", "Drift Speed", "How fast you drift through it.", 0.0, 2.0, 1.0, 0.05, "x"),
            slider("mega.direction", "Drift Direction", "Which way you drift (0 north, 90 east).", 0.0, 359.0, 90.0, 1.0, "\u00b0"),
            slider("mega.dark", "Panel Darkness", "How dark the metal is.", 0.0, 1.0, 0.6, 0.05, null),
            slider("mega.twinkle", "Twinkle", "How much the lights twinkle.", 0.0, 1.0, 0.5, 0.05, null)
        )
        options(
            SkyStyle.CODE_RAIN,
            slider("rain.columns", "Column Density", "How many columns fall.", 0.5, 2.0, 1.0, 0.05, "x"),
            slider("rain.speed", "Fall Speed", "How fast they fall.", 0.2, 3.0, 1.0, 0.05, "x"),
            slider("rain.tail", "Tail Length", "How long each trail is.", 0.2, 2.0, 1.0, 0.05, "x"),
            slider("rain.glyph", "Glyph Size", "How big the characters are.", 0.5, 2.0, 1.0, 0.05, "x")
        )
        options(
            SkyStyle.PLASMA_VEINS,
            slider("plasma.density", "Vein Density", "How many veins there are.", 0.5, 2.0, 1.0, 0.05, "x"),
            slider("plasma.thickness", "Thickness", "How thick the veins are.", 0.5, 2.0, 1.0, 0.05, "x"),
            slider("plasma.flow", "Flow Speed", "How fast they move.", 0.0, 2.0, 1.0, 0.05, "x"),
            slider("plasma.sparks", "Sparks", "Sparks running along the veins.", 0.0, 1.0, 0.5, 0.05, null)
        )
        options(
            SkyStyle.NEON_FRACTURE,
            slider("fracture.density", "Crack Density", "How many cracks there are.", 0.5, 2.0, 1.0, 0.05, "x"),
            slider("fracture.flashes", "Flash Rate", "How often flashes run along the cracks.", 0.0, 1.0, 0.5, 0.05, null),
            slider("fracture.band", "Band Height", "Where the brightest band is, above the horizon.", 0.0, 60.0, 12.0, 1.0, "\u00b0"),
            slider("fracture.bandBright", "Band Brightness", "How bright that band is.", 0.0, 2.0, 1.0, 0.05, "x")
        )
        options(
            SkyStyle.VIOLET_STORM,
            slider("storm.turbulence", "Turbulence", "How wildly the clouds churn.", 0.0, 2.0, 1.0, 0.05, "x"),
            slider("storm.flow", "Flow Speed", "How fast they move.", 0.0, 2.0, 1.0, 0.05, "x"),
            slider("storm.direction", "Flow Direction", "Which way they flow (0 north, 90 east).", 0.0, 359.0, 90.0, 1.0, "\u00b0"),
            slider("storm.contrast", "Cloud Contrast", "Darker streaks and brighter hearts.", 0.0, 2.0, 1.0, 0.05, "x")
        )
        options(
            SkyStyle.SKY_BEAMS,
            slider("beams.count", "Beams", "How many searchlights.", 2.0, 12.0, 8.0, 1.0, null),
            slider("beams.sway", "Sway Speed", "How fast they sweep.", 0.0, 2.0, 1.0, 0.05, "x"),
            slider("beams.width", "Width", "How wide each beam is.", 0.5, 2.0, 1.0, 0.05, "x"),
            slider("beams.height", "Height", "How high they reach.", 0.2, 1.0, 0.7, 0.05, null),
            slider("beams.haze", "Haze", "The glow along the horizon.", 0.0, 1.0, 0.6, 0.05, null)
        )
        options(
            SkyStyle.AMETHYST_CELLS,
            slider("cells.size", "Cell Size", "How big the cells are.", 0.5, 2.0, 1.0, 0.05, "x"),
            slider("cells.border", "Border Width", "How thick the walls are.", 0.5, 2.0, 1.0, 0.05, "x"),
            slider("cells.glow", "Border Glow", "How brightly the walls glow.", 0.0, 2.0, 1.0, 0.05, "x"),
            slider("cells.drift", "Drift Speed", "How fast the cells shift.", 0.0, 2.0, 1.0, 0.05, "x"),
            slider("cells.ripple", "Ripple", "Light rippling across the walls.", 0.0, 1.0, 0.5, 0.05, null)
        )
        val placement = ModeSetting("rift.placement", "Placement", "Where the rift hangs.", RiftPlacement::class.java, RiftPlacement.NORTH)
        options(
            SkyStyle.VOID_RIFT,
            slider("rift.size", "Rift Size", "How big the rift is.", 0.5, 2.0, 1.0, 0.05, "x"),
            slider("rift.energy", "Energy", "The violet energy boiling round it.", 0.0, 1.0, 0.7, 0.05, null),
            slider("rift.streaks", "Streaks", "Arcs of light curving round it and drifting outward.", 0.0, 1.0, 0.6, 0.05, null),
            slider("rift.sparks", "Sparks", "Sparks flying off its edge.", 0.0, 1.0, 0.5, 0.05, null),
            slider("rift.breathing", "Breathing", "How much it slowly swells and shrinks.", 0.0, 1.0, 0.5, 0.05, null),
            placement,
            slider("rift.direction", "Direction", "Which way it hangs (0 north, 90 east).", 0.0, 359.0, 0.0, 1.0, "\u00b0").visibleWhen<Setting> { placement.get() == RiftPlacement.DIRECTION }
        )
        options(
            SkyStyle.FROZEN_TIDE,
            slider("tide.size", "Wave Size", "How broad the wave is.", 0.5, 2.0, 1.0, 0.05, "x"),
            slider("tide.speed", "Wave Speed", "How fast it rolls along its length.", 0.0, 2.0, 1.0, 0.05, "x"),
            slider("tide.spires", "Spires", "Needles of ice round the horizon.", 0.0, 24.0, 12.0, 1.0, null),
            slider("tide.height", "Spire Height", "How tall the needles are.", 0.5, 1.5, 1.0, 0.05, "x"),
            slider("tide.sparkles", "Sparkles", "Sparkles drifting off the needles' tips.", 0.0, 1.0, 0.6, 0.05, null),
            BooleanSetting("tide.stars", "Starfield", "Faint stars above the wave.", true)
        )
        val greatBlade = BooleanSetting("firefall.greatBlade", "Great Blade", "One colossal burning blade towering into the smoke.", true)
        options(
            SkyStyle.FIREFALL,
            slider("firefall.rate", "Streak Rate", "How often streaks of fire fall.", 0.0, 1.0, 0.5, 0.05, null),
            slider("firefall.angle", "Fall Angle", "How slanted they fall (0: straight down).", 0.0, 60.0, 25.0, 1.0, "\u00b0"),
            slider("firefall.blades", "Horizon Blades", "Blades of fire standing along the horizon.", 0.0, 16.0, 8.0, 1.0, null),
            greatBlade,
            slider("firefall.direction", "Great Blade Direction", "Where it stands (0 north, 90 east).", 0.0, 359.0, 20.0, 1.0, "\u00b0").visibleWhen<Setting> { greatBlade.get() },
            slider("firefall.embers", "Embers", "Embers drifting upward.", 0.0, 1.0, 0.6, 0.05, null),
            slider("firefall.smoke", "Smoke", "How thick the smoke is.", 0.0, 1.0, 0.8, 0.05, null)
        )
        options(
            SkyStyle.GILDED_STORM,
            slider("gilded.cover", "Cloud Cover", "How much of the sky the storm clouds cover.", 0.0, 1.0, 0.6, 0.05, null),
            slider("gilded.rays", "Ray Strength", "How bright the rays of light through the gaps are.", 0.0, 1.0, 0.7, 0.05, null),
            BooleanSetting("gilded.sigil", "Sigil", "A radiant golden star in a ring of light, standing on the horizon.", true),
            slider("gilded.direction", "Direction", "Where the sigil stands and the light comes from (0 north, 90 east).", 0.0, 359.0, 60.0, 1.0, "\u00b0"),
            slider("gilded.motes", "Motes", "Golden motes drifting in the light.", 0.0, 1.0, 0.5, 0.05, null),
            slider("gilded.haze", "Haze", "The warm golden haze along the horizon.", 0.0, 1.0, 0.6, 0.05, null)
        )
    }

    @Suppress("UNCHECKED_CAST")
    private fun mode(s: SkyStyle, slot: Int): ModeSetting<Center> = options.getValue(s)[slot] as ModeSetting<Center>

    private fun bool(s: SkyStyle, slot: Int): BooleanSetting = options.getValue(s)[slot] as BooleanSetting

    fun optionsOf(s: SkyStyle): FloatArray {
        val out = optionValues[s] ?: return NO_OPTIONS
        val settings = options.getValue(s)
        for (i in 0 until minOf(settings.size, 8)) {
            when (val value = settings[i]) {
                is SliderSetting -> out[i] = value.getFloat()
                is BooleanSetting -> out[i] = if (value.get()) 1.0f else 0.0f
                is ModeSetting<*> -> out[i] = value.index.toFloat()
            }
        }
        return out
    }

    private fun visibilityOf(s: SkyStyle): Float =
        if (inWorld && of(s).show.get() == Show.NIGHT) night else 1.0f

    private fun alphaOf(s: SkyStyle): Float {
        val settings = of(s)
        return (if (settings.blend.get() == Blend.OVERLAY) settings.opacity.getFloat() else 1.0f) * visibilityOf(s)
    }

    private fun brightnessOf(s: SkyStyle): Float {
        val settings = of(s)
        if (forCards || settings.show.get() != Show.ALWAYS) return settings.brightness.getFloat()
        val day = settings.dayBrightness.getFloat()
        return settings.brightness.getFloat() * (day + (1.0f - day) * night)
    }

    override fun onTick() {
        val mc = Minecraft.getMinecraft()
        val world = mc.theWorld
        Core.instance!!.waterMark?.wantLevelsForSky(of(activeStyle()).reactMusic.get())
        if (world == null) return
        applyServerStyle()
        val provider = world.provider
        val draw = shouldDraw(world)
        if (draw) {
            if (IRenderHandler.getSkyRenderer(provider) !== skyHandler) {
                previousSky = IRenderHandler.getSkyRenderer(provider)
                IRenderHandler.setSkyRenderer(provider, skyHandler)
                skyProvider = provider
            }
        } else {
            uninstallSky()
        }
        val cloudStyle = of(activeStyle()).clouds.get()
        val hide = draw && (cloudStyle == Clouds.HIDDEN || cloudStyle == Clouds.STYLE) && visibility > 0.5f
        if (hide) {
            if (IRenderHandler.getCloudRenderer(provider) !== noClouds) {
                previousClouds = IRenderHandler.getCloudRenderer(provider)
                IRenderHandler.setCloudRenderer(provider, noClouds)
                cloudProvider = provider
            }
        } else {
            uninstallClouds()
        }
    }

    private fun shouldDraw(world: WorldClient): Boolean {
        if (broken) {
            status = "Switched off after a graphics error"
            return false
        }
        val selected = activeStyle()
        val settings = of(selected)
        val here = when (world.provider.getDimensionId()) {
            -1 -> settings.nether.get()
            1 -> settings.end.get()
            else -> settings.overworld.get()
        }
        if (!here) {
            status = "Off in this dimension"
            return false
        }
        if (!renderer.shaders().supported()) {
            status = "No OpenGL 2.0 shaders here"
            return false
        }
        if (selected.isDynamic() && OptiFineCompat.shadersActive()) {
            status = "Skies with their own options need the shader pack off"
            return false
        }
        if (settings.offWithShaders.get() && OptiFineCompat.shadersActive()) {
            status = "Off while a shader pack is on"
            return false
        }
        if (settings.optifineSkies.get() == OptiFineSkies.STEP_ASIDE && OptiFineCompat.customSkyActive(world)) {
            status = "Showing the resource pack's sky"
            return false
        }
        if (!renderer.shaders().isAvailable(selected)) {
            status = "This sky could not load"
            return false
        }
        status = null
        return true
    }

    private fun uninstallSky() {
        if (skyProvider != null && IRenderHandler.getSkyRenderer(skyProvider) === skyHandler) {
            IRenderHandler.setSkyRenderer(skyProvider, previousSky)
        }
        skyProvider = null
        previousSky = null
    }

    private fun uninstallClouds() {
        if (cloudProvider != null && IRenderHandler.getCloudRenderer(cloudProvider) === noClouds) {
            IRenderHandler.setCloudRenderer(cloudProvider, previousClouds)
        }
        cloudProvider = null
        previousClouds = null
    }

    private fun isDrawing(): Boolean {
        val world = Minecraft.getMinecraft().theWorld ?: return false
        return IRenderHandler.getSkyRenderer(world.provider) === skyHandler
    }

    override fun onWorldChange() {
        skyProvider = null
        previousSky = null
        cloudProvider = null
        previousClouds = null
        meteors.clear()
        flash = 0.0f
    }

    protected override fun onDisable() {
        uninstallSky()
        uninstallClouds()
        meteors.clear()
        Core.instance!!.waterMark?.wantLevelsForSky(false)
    }

    private fun activeStyle(): SkyStyle {
        val now = ClientClock.millis()
        val candidate = hoverCandidate
        if (hoverPreview.get() && candidate != null && now - hoverLastCall < HOVER_TIMEOUT_MS &&
            now - hoverSince >= HOVER_DELAY_MS && renderer.shaders().isAvailable(candidate) &&
            (!candidate.isDynamic() || !OptiFineCompat.shadersActive())
        ) return candidate
        return style.get()
    }

    private fun prepareFrame(partialTicks: Float, world: WorldClient?, menu: Boolean) {
        val gameNow = GameClock.nanos()
        val menuNow = ClientClock.nanos()
        var dt = 0.0f
        val frameNumber = GameClock.frame()
        if (frameNumber != movedFrame) {
            movedFrame = frameNumber
            val now = if (menu) menuNow else gameNow
            val last = if (menu) lastMenuNanos else lastGameNanos
            dt = if (last == 0L) 0.0f else Math.min(0.1f, (now - last).toFloat() / 1.0E9f)
        }
        lastGameNanos = gameNow
        lastMenuNanos = menuNow
        val target = activeStyle()
        if (shown != target) {
            val hovering = target != style.get() || shownByHover
            fadingFrom = shown
            shown = target
            shownByHover = target != style.get()
            fadeSeconds = if (hovering) HOVER_FADE_SECONDS else of(target).fadeIn.getFloat()
            fade = if (fadingFrom == null || fadeSeconds <= 0.0f) 1.0f else 0.0f
            if (fade >= 1.0f) fadingFrom = null
        }
        if (fade < 1.0f) {
            fade = Math.min(1.0f, fade + dt / fadeSeconds)
            if (fade >= 1.0f) fadingFrom = null
        }
        val settings = of(target)
        val outgoing = fadingFrom
        val react = settings.reactMusic.get() || (outgoing != null && of(outgoing).reactMusic.get())
        var bass = if (musicForTest >= 0.0f) musicForTest else -1.0f
        if (bass < 0.0f && react) bass = Core.instance!!.waterMark?.musicBass() ?: -1.0f
        updateBeat(dt, react, bass)
        for (s in SkyStyle.entries) {
            val i = s.ordinal
            val k = of(s)
            val pulse = pulseOf(k)
            skyTimes[i] += dt.toDouble() * k.speed.get() * (1.0 + pulse.toDouble() * 1.5)
            spinAngles[i] = (spinAngles[i] + dt.toDouble() * Math.toRadians(k.rotation.get())) % (Math.PI * 2)
        }
        inWorld = world != null
        night = SkyModule.night(world, partialTicks)
        visibility = visibilityOf(target)
        meteors.update(dt, settings.shootingStars.getFloat())
        frame.meteorHeads = meteors.heads()
        frame.meteorTails = meteors.tails()
        val imageShown = target == SkyStyle.CUSTOM_IMAGE || fadingFrom == SkyStyle.CUSTOM_IMAGE
        frame.image = if (imageShown) image.texture() else -1
        val viewer = Minecraft.getMinecraft().renderViewEntity
        if (viewer != null) {
            viewX = viewer.lastTickPosX + (viewer.posX - viewer.lastTickPosX) * partialTicks.toDouble()
            viewY = viewer.lastTickPosY + (viewer.posY - viewer.lastTickPosY) * partialTicks.toDouble()
            viewZ = viewer.lastTickPosZ + (viewer.posZ - viewer.lastTickPosZ) * partialTicks.toDouble()
            val look = viewer.getLook(partialTicks)
            frame.lookX = look.xCoord.toFloat()
            frame.lookY = look.yCoord.toFloat()
            frame.lookZ = look.zCoord.toFloat()
        }
        if (world != null) {
            worldRain = world.getRainStrength(partialTicks)
            val bolt = world.getLastLightningBolt()
            if (bolt > 0) {
                flash = Math.max(flash, Math.min(1.0f, bolt.toFloat() - partialTicks) * 0.55f)
                aimFlash(world, viewer)
            }
        } else {
            worldRain = 0.0f
        }
        flash = Math.max(0.0f, flash - dt * 3.0f)
    }

    private fun updateBeat(dt: Float, react: Boolean, bass: Float) {
        if (!(dt > 0.0f)) return
        if (react && bass >= 0.0f) {
            bassAverage += (bass - bassAverage) * (1.0f - Math.exp((-dt / 0.6f).toDouble()).toFloat())
            val hit = Math.max(0.0f, Math.min(1.0f, (bass - bassAverage * 1.08f) * 3.5f + bass * 0.25f))
            beat = Math.max(beat * Math.exp((-dt / 0.18f).toDouble()).toFloat(), hit)
        } else {
            beat *= Math.exp((-dt / 0.18f).toDouble()).toFloat()
        }
    }

    private fun pulseOf(settings: SkySettings): Float =
        if (settings.reactMusic.get()) beat * settings.musicAmount.getFloat() else 0.0f

    private fun applySky(s: SkyStyle, f: SkyRenderer.Frame) {
        val settings = of(s)
        val i = s.ordinal
        f.time = (skyTimes[i] % 100000.0).toFloat()
        f.detail = settings.quality.get().detail
        f.scale = settings.scale.getFloat()
        pickColors(settings, s)
        f.useStyleColors = pickStyle
        f.custom = pickCustom
        f.colA = pickA
        f.colB = pickB
        f.brightness = brightnessOf(s)
        f.saturation = settings.saturation.getFloat()
        f.contrast = settings.contrast.getFloat()
        f.beat = pulseOf(settings)
        f.spin = spinAngles[i].toFloat()
        f.clouds = if (settings.clouds.get() == Clouds.STYLE) 1.0f else 0.0f
        f.sunOwn = if (settings.sunMoon.get() == Element.STYLE) 1.0f else 0.0f
        f.stars = if (settings.stars.get()) settings.starDensity.getFloat() else 0.0f
        f.twinkle = settings.twinkle.getFloat()
        f.starColor = settings.starColor.getColor(0.0f)
        val parallax = 0.01 * settings.parallax.get()
        f.parallaxX = (viewX * parallax).toFloat()
        f.parallaxY = (viewY * parallax).toFloat()
        f.parallaxZ = (viewZ * parallax).toFloat()
        val weather = settings.weather.get() && !forCards
        f.rain = if (weather) worldRain else 0.0f
        f.flash = if (weather) flash else 0.0f
    }

    private fun aimFlash(world: WorldClient, viewer: Entity?) {
        if (viewer == null) return
        for (i in world.weatherEffects.lastIndex downTo 0) {
            val bolt = world.weatherEffects[i] as Entity?
            if (bolt !is EntityLightningBolt) continue
            val dx = bolt.posX - viewer.posX
            val dy = bolt.posY + 60.0 - viewer.posY
            val dz = bolt.posZ - viewer.posZ
            val length = Math.sqrt(dx * dx + dy * dy + dz * dz)
            if (length > 0.001) {
                frame.flashX = (dx / length).toFloat()
                frame.flashY = (dy / length).toFloat()
                frame.flashZ = (dz / length).toFloat()
            }
            return
        }
    }

    private fun pickColors(settings: SkySettings, s: SkyStyle) {
        pickStyle = false
        when (settings.colorSource.get()) {
            ColorSource.CUSTOM -> {
                fromSetting(settings.color)
                return
            }
            ColorSource.GLOBAL -> {
                val global = ColorSetting.global
                if (global != null) {
                    fromSetting(global)
                    return
                }
            }
            ColorSource.AURA -> {
                val aura = Core.instance!!.modules.get("target_aura") as? TargetAuraModule
                if (aura != null) {
                    fromSetting(aura.selectedEffect.color)
                    return
                }
            }
            ColorSource.STYLE -> Unit
        }
        pickStyle = true
        pickCustom = 0.0f
        pickA = s.colorA
        pickB = s.colorB
    }

    private fun fromSetting(color: ColorSetting) {
        pickCustom = 1.0f
        pickA = color.getColor(0.0f) or OPAQUE
        pickB = if (color.effectiveMode == ColorSetting.Mode.STATIC) ColorUtil.shade(pickA, 0.5f) else color.getColor(1.0f) or OPAQUE
    }

    private fun renderSky(partialTicks: Float, world: WorldClient?, mc: Minecraft?) {
        if (broken) {
            drawOriginalSky(partialTicks, world, mc)
            return
        }
        prepareFrame(partialTicks, world, false)
        val alphaTo = alphaOf(shown!!)
        var a2 = 0.0f
        var a3 = alphaTo
        val outgoing = fadingFrom
        if (outgoing != null) {
            val alphaFrom = alphaOf(outgoing)
            a3 = fade * alphaTo
            a2 = if (a3 >= 0.9999f) 0.0f else Math.min(1.0f, (1.0f - fade) * alphaFrom / (1.0f - a3))
        }
        val total = a2 * (1.0f - a3) + a3
        if (total <= 0.002f) {
            drawOriginalSky(partialTicks, world, mc)
            return
        }
        val overlay = total < 0.998f
        if (overlay) drawOriginalSky(partialTicks, world, mc)
        var drawn = false
        try {
            drawn = drawSky(mc, world, partialTicks, a2, a3, total)
        } catch (error: LinkageError) {
            fail(error)
        } catch (error: RuntimeException) {
            fail(error)
        }
        if (!drawn && !overlay) drawOriginalSky(partialTicks, world, mc)
    }

    private fun drawSky(mc: Minecraft?, world: WorldClient?, partialTicks: Float, alphaFrom: Float, alphaTo: Float, total: Float): Boolean {
        val outgoing = fadingFrom?.takeIf { alphaFrom > 0.001f }
        val fading = outgoing != null
        val measure = measuring || System.currentTimeMillis() - lastMenuFrame < 500L
        if (measure) gpuTimer.begin()
        var drawn = false
        renderer.begin(total < 1.0f || fading)
        try {
            val target = shown!!
            val resolution = resolution(target, outgoing)
            if (resolution < 1.0f) {
                drawn = renderer.drawLowRes(outgoing, target, if (fading) alphaTo / total else 1.0f, frame, total, resolution)
                var i = 1
                while (i < measureRepeat && measuring && drawn && !fading && total >= 1.0f) {
                    renderer.drawLowRes(null, target, 1.0f, frame, total, resolution)
                    i++
                }
            }
            if (!drawn) {
                if (outgoing != null) {
                    SkyRenderer.blend(alphaFrom < 1.0f)
                    drawn = renderer.draw(outgoing, frame, alphaFrom)
                    SkyRenderer.blend(true)
                    val targetDrawn = renderer.draw(target, frame, alphaTo)
                    drawn = drawn || targetDrawn
                } else {
                    SkyRenderer.blend(alphaTo < 1.0f)
                    drawn = renderer.draw(target, frame, alphaTo)
                    var i = 1
                    while (i < measureRepeat && measuring && drawn && alphaTo >= 1.0f) {
                        renderer.draw(target, frame, alphaTo)
                        i++
                    }
                }
            }
            if (drawn && of(target).sunMoon.get() == Element.VANILLA) {
                renderer.restoreProgram()
                renderer.drawVanillaSunMoon(mc!!, world!!, partialTicks)
            }
        } finally {
            renderer.end()
            if (measure) gpuTimer.end()
        }
        return drawn
    }

    private fun resolution(a: SkyStyle, b: SkyStyle?): Float =
        Math.max(resolutionOf(a), if (b == null) 0.0f else resolutionOf(b))

    private fun resolutionOf(s: SkyStyle): Float {
        val quality = of(s).quality.get()
        if (s.kind == SkyStyle.Kind.SOFT && quality != Quality.ULTRA) return Math.min(quality.resolution, 0.5f)
        return quality.resolution
    }

    private fun drawOriginalSky(partialTicks: Float, world: WorldClient?, mc: Minecraft?) {
        val provider = world!!.provider
        val ours = IRenderHandler.getSkyRenderer(provider)
        IRenderHandler.setSkyRenderer(provider, previousSky)
        try {
            mc!!.renderGlobal.renderSky(partialTicks, 2)
        } finally {
            IRenderHandler.setSkyRenderer(provider, ours)
        }
    }

    private fun fail(error: Throwable) {
        if (!broken) {
            broken = true
            Core.LOG.error("Dynamic Skies failed while drawing and is switched off for this session", error)
        }
    }

    private fun horizonNow(): Int {
        val sky = shown!!
        pickColors(of(sky), sky)
        var a = if (pickStyle) sky.colorA else pickA
        var b = if (pickStyle) sky.colorB else pickB
        if (sky == SkyStyle.THE_WATCHER && watcherInvert.get()) {
            val previousA = a
            a = b
            b = previousA
        }
        return if (sky == SkyStyle.CUSTOM_IMAGE) image.horizonColor() else sky.horizonColor(a, b, pickCustom > 0.5f)
    }

    override fun onFogColors(event: EntityViewRenderEvent.FogColors?) {
        val colors = event!!
        fogIn[0] = colors.red
        fogIn[1] = colors.green
        fogIn[2] = colors.blue
        matchFog(colors)
        fogOut[0] = colors.red
        fogOut[1] = colors.green
        fogOut[2] = colors.blue
    }

    private fun matchFog(event: EntityViewRenderEvent.FogColors) {
        if (!isDrawing()) return
        val sky = shown ?: return
        val settings = of(sky)
        if (!settings.matchFog.get() || settings.fogBlend.get() <= 0.0) return
        if (Core.instance!!.ambience?.tintsFog() == true) return
        val material = event.block?.material
        if (material === Material.water || material === Material.lava) return
        val horizon = horizonNow()
        val blend = (if (settings.blend.get() == Blend.OVERLAY) settings.opacity.getFloat() else 1.0f)
        val k = settings.fogBlend.getFloat() * blend * visibility
        val brightness = brightnessOf(sky)
        event.red += (ColorUtil.red(horizon).toFloat() / 255.0f * brightness - event.red) * k
        event.green += (ColorUtil.green(horizon).toFloat() / 255.0f * brightness - event.green) * k
        event.blue += (ColorUtil.blue(horizon).toFloat() / 255.0f * brightness - event.blue) * k
    }

    fun reflectionColors(out: FloatArray?): Float {
        if (!isEnabled) return 0.0f
        val sky = shown ?: return 0.0f
        if (!isDrawing()) return 0.0f
        pickColors(of(sky), sky)
        val a = if (pickStyle) sky.colorA else pickA
        val horizon = horizonNow()
        val brightness = brightnessOf(sky)
        val colors = out!!
        colors[0] = ColorUtil.red(a).toFloat() / 255.0f * brightness
        colors[1] = ColorUtil.green(a).toFloat() / 255.0f * brightness
        colors[2] = ColorUtil.blue(a).toFloat() / 255.0f * brightness
        colors[3] = ColorUtil.red(horizon).toFloat() / 255.0f * brightness
        colors[4] = ColorUtil.green(horizon).toFloat() / 255.0f * brightness
        colors[5] = ColorUtil.blue(horizon).toFloat() / 255.0f * brightness
        val settings = of(sky)
        return visibility * (if (settings.blend.get() == Blend.OVERLAY) settings.opacity.getFloat() else 1.0f)
    }

    fun tintClouds(c: Vec3?): Vec3? {
        if (!isEnabled) return c
        val sky = shown ?: return c
        if (of(sky).clouds.get() != Clouds.TINTED || !isDrawing()) return c
        val horizon = horizonNow()
        val brightness = Math.max(0.35f, brightnessOf(sky))
        val k = 0.65f * visibility
        var r = ColorUtil.red(horizon).toDouble() / 255.0 * brightness.toDouble()
        var g = ColorUtil.green(horizon).toDouble() / 255.0 * brightness.toDouble()
        var b = ColorUtil.blue(horizon).toDouble() / 255.0 * brightness.toDouble()
        r = r * 0.6 + 0.4 * Math.max(r, 0.5)
        g = g * 0.6 + 0.4 * Math.max(g, 0.5)
        b = b * 0.6 + 0.4 * Math.max(b, 0.5)
        val clouds = c!!
        return Vec3(
            clouds.xCoord + (r - clouds.xCoord) * k.toDouble(),
            clouds.yCoord + (g - clouds.yCoord) * k.toDouble(),
            clouds.zCoord + (b - clouds.zCoord) * k.toDouble()
        )
    }

    private fun rememberForServer() {
        if (!perServer.get() || applyingServerStyle) return
        val key = serverKey()
        if (key != null && Minecraft.getMinecraft().theWorld != null) serverStyles.put(key, style.get().name)
    }

    private fun applyServerStyle() {
        val key = serverKey() ?: return
        if (key == lastServer) return
        lastServer = key
        if (!perServer.get()) return
        val saved = serverStyles.get(key)
        if (saved == null) {
            rememberForServer()
            return
        }
        for (s in SkyStyle.entries) {
            if (s.name != saved) continue
            applyingServerStyle = true
            try {
                style.set(s)
            } finally {
                applyingServerStyle = false
            }
            return
        }
    }

    override val notice: Notice?
        get() {
            if (!renderer.shaders().supported()) {
                return Notice("This graphics driver has no OpenGL 2.0 shaders, which the skies are drawn with, so Minecraft's own sky stays.", true)
            }
            if (OptiFineCompat.shadersActive()) {
                if (style.get().isDynamic()) {
                    return Notice(
                        "The skies with their own options need OptiFine's shader pack off (it draws its own sky); the classic skies still work. Turn the pack off, or pick a classic sky.",
                        false
                    )
                }
                val suffix = if (current().offWithShaders.get()) {
                    ", and this sky steps aside for the pack's own (Off With Shader Packs)."
                } else {
                    "."
                }
                return Notice("An OptiFine shader pack is on: the skies with their own options are unavailable until it is off" + suffix, false)
            }
            return null
        }

    fun isUsable(s: SkyStyle): Boolean = unusableReason(s) == null

    fun unusableReason(s: SkyStyle): String? {
        if (broken) return "Dynamic Skies was switched off after a graphics error"
        if (!renderer.shaders().supported()) return "Needs OpenGL 2.0 shaders"
        if (s.isDynamic() && OptiFineCompat.shadersActive()) return "Needs OptiFine's shader pack off"
        return null
    }

    fun drawCardViews(w: Int, h: Int): Int {
        lastMenuFrame = System.currentTimeMillis()
        if (broken) return -1
        val now = ClientClock.nanos()
        val tex = renderer.thumbTexture()
        if (tex >= 0 && now - thumbsDrawnNanos < 33000000L) return tex
        thumbsDrawnNanos = now
        try {
            prepareFrame(1.0f, Minecraft.getMinecraft().theWorld, true)
            val all = SkyStyle.values()
            prepareCardViews(all)
            forCards = true
            if (!renderer.drawThumbnails(all, cardViews, w, h, frame)) return -1
        } catch (error: LinkageError) {
            fail(error)
            return -1
        } catch (error: RuntimeException) {
            fail(error)
            return -1
        } finally {
            forCards = false
        }
        return renderer.thumbTexture()
    }

    private fun prepareCardViews(all: Array<SkyStyle>) {
        for (i in all.indices) {
            cardViews[i * 2] = all[i].previewYaw
            cardViews[i * 2 + 1] = all[i].previewPitch
        }
        if (kaleidoCenter.get() == Center.HORIZON) {
            cardViews[SkyStyle.KALEIDOSCOPE.ordinal * 2] = optionsOf(SkyStyle.KALEIDOSCOPE)[6]
            cardViews[SkyStyle.KALEIDOSCOPE.ordinal * 2 + 1] = 12.0f
        }
        val watcher = optionsOf(SkyStyle.THE_WATCHER)
        cardViews[SkyStyle.THE_WATCHER.ordinal * 2] = watcher[0]
        cardViews[SkyStyle.THE_WATCHER.ordinal * 2 + 1] = Math.max(8.0f, watcher[1] - 2.0f)
        val riftOptions = optionsOf(SkyStyle.VOID_RIFT)
        val rift = SkyStyle.VOID_RIFT.ordinal * 2
        cardViews[rift] = if (riftOptions[5] > 1.5f) riftOptions[6] else 0.0f
        cardViews[rift + 1] = if (riftOptions[5] > 0.5f && riftOptions[5] < 1.5f) 75.0f else 40.0f
        val firefall = optionsOf(SkyStyle.FIREFALL)
        if (firefall[3] > 0.5f) cardViews[SkyStyle.FIREFALL.ordinal * 2] = firefall[4]
        cardViews[SkyStyle.GILDED_STORM.ordinal * 2] = optionsOf(SkyStyle.GILDED_STORM)[3]
    }

    fun cardViewUv(s: SkyStyle): FloatArray = renderer.thumbUv(s.ordinal)

    override fun getAccentColor(time: Double): Int {
        val settings = of(activeStyle())
        when (settings.colorSource.get()) {
            ColorSource.CUSTOM -> return settings.color.displayColor
            ColorSource.GLOBAL -> return ColorSetting.global?.displayColor ?: activeStyle().colorA
            ColorSource.AURA -> return Core.instance!!.modules.get("target_aura")?.getAccentColor(time) ?: activeStyle().colorA
            ColorSource.STYLE -> Unit
        }
        val s = activeStyle()
        val lum = ColorUtil.luminance(s.colorA)
        return if (lum > 0.85f || lum < 0.08f) s.colorB else s.colorA
    }

    override fun getOptionColor(setting: Setting?, option: Enum<*>?, time: Double): Int =
        if (setting === style && option is SkyStyle) option.colorA else 0

    override fun onOptionHover(setting: Setting?, option: Enum<*>?) {
        if (setting !== style) return
        lastMenuFrame = System.currentTimeMillis()
        val now = ClientClock.millis()
        val s = option as? SkyStyle
        if (s != hoverCandidate) {
            hoverCandidate = s
            hoverSince = now
        }
        if (s != null) hoverLastCall = now
    }

    override fun hasPreview(): Boolean = true

    override val previewLabel: String
        get() = activeStyle().displayName()

    override val previewInfo: String
        get() {
            if (!isEnabled) return "Off"
            val mc = Minecraft.getMinecraft()
            val info = status
            if (mc.theWorld != null && info != null) return info
            val quality = of(activeStyle()).quality.get()
            val millis = gpuTimer.millis()
            if (millis > 0.0f && mc.theWorld != null) {
                return String.format(Locale.ROOT, "%.2f ms GPU  \u00b7  %s", millis, quality.displayName())
            }
            return quality.displayName() + " quality"
        }

    override fun renderPreviewBackdrop(dt: Float, yaw: Float, pitch: Float) {
        lastMenuFrame = System.currentTimeMillis()
        if (broken) return
        try {
            prepareFrame(1.0f, Minecraft.getMinecraft().theWorld, true)
            val y = Math.toRadians(yaw.toDouble()).toFloat()
            val p = Math.toRadians((22.0f - pitch).toDouble()).toFloat()
            frame.lookX = (Math.sin(y.toDouble()) * Math.cos(p.toDouble())).toFloat()
            frame.lookY = Math.sin(p.toDouble()).toFloat()
            frame.lookZ = (-Math.cos(y.toDouble()) * Math.cos(p.toDouble())).toFloat()
            renderer.drawPreview(shown!!, frame, yaw, pitch)
        } catch (error: LinkageError) {
            fail(error)
        } catch (error: RuntimeException) {
            fail(error)
        }
    }

    fun setMeasuring(on: Boolean) {
        measuring = on
        if (on) gpuTimer.reset()
    }

    fun getGpuMillis(): Float = gpuTimer.millis() / (if (measuring) measureRepeat else 1).toFloat()

    fun getGpuLeastMillis(): Float = gpuTimer.least() / (if (measuring) measureRepeat else 1).toFloat()

    fun setMeasureRepeatForTest(n: Int) {
        measureRepeat = Math.max(1, n)
    }

    fun setSkyTimeForTest(seconds: Double) {
        val s = shown
        if (s != null) skyTimes[s.ordinal] = seconds
    }

    fun musicForTest(bass: Float) {
        musicForTest = bass
    }

    fun stateForTest(): FloatArray {
        val s = shown ?: style.get()
        val settings = of(s)
        return floatArrayOf(
            visibility, beat, fade, if (fadingFrom != null) 1.0f else 0.0f,
            brightnessOf(s), if (settings.weather.get()) worldRain else 0.0f, skyTimes[s.ordinal].toFloat()
        )
    }

    fun fogForTest(): FloatArray = floatArrayOf(fogIn[0], fogIn[1], fogIn[2], fogOut[0], fogOut[1], fogOut[2])

    fun shownForTest(): SkyStyle? = shown

    fun fadingFromForTest(): SkyStyle? = fadingFrom

    fun cardViewsForTest(): Boolean = renderer.thumbTexture() >= 0

    fun horizonForTest(): Int = if (shown == null) 0 else horizonNow()

    fun statusForTest(): String? = status

    fun modifiedForTest(s: SkyStyle): Boolean = isModified(s)

    fun toolsForTest(copyList: Boolean, armApply: Boolean) {
        tools?.showForTest(copyList, armApply)
    }

    fun copyForTest(from: SkyStyle, to: SkyStyle) = copyInto(from, to)

    fun applyToAllForTest(from: SkyStyle) = applyToAll(from)

    fun resetSkyForTest(s: SkyStyle) = resetSky(s)

    enum class ColorSource(private val title: String, private val help: String) : Displayable {
        STYLE("Sky", "The sky's own colors"),
        GLOBAL("Global", "The Global Color from Settings"),
        CUSTOM("Custom", "Your colors, below (one, a gradient of two, or chroma)"),
        AURA("Target Aura", "The color of your Target Aura effect");

        override fun displayName(): String = title
        override fun description(): String = help
    }

    enum class Element(private val title: String, private val help: String) : Displayable {
        VANILLA("Vanilla", "Minecraft's own"),
        HIDDEN("Hidden", "None at all"),
        STYLE("Sky's Own", "The sky's own, if it has one");

        override fun displayName(): String = title
        override fun description(): String = help
    }

    enum class Clouds(private val title: String, private val help: String) : Displayable {
        VANILLA("Vanilla", "Minecraft's own clouds, as they are"),
        TINTED("Tinted", "Minecraft's clouds, tinted to the sky"),
        HIDDEN("Hidden", "No clouds at all"),
        STYLE("Sky's Own", "The sky's own clouds, if it has some");

        override fun displayName(): String = title
        override fun description(): String = help
    }

    enum class Blend(private val title: String, private val help: String) : Displayable {
        REPLACE("Replace", "Only this sky"),
        OVERLAY("Overlay", "Over the normal sky, see-through");

        override fun displayName(): String = title
        override fun description(): String = help
    }

    enum class Quality(private val title: String, private val help: String, @JvmField val detail: Float, @JvmField val resolution: Float) : Displayable {
        LOW("Low", "Half resolution, least detail", 3.0f, 0.5f),
        MEDIUM("Medium", "Three-quarter resolution", 4.0f, 0.75f),
        HIGH("High", "Full resolution (soft skies at half, smoothly scaled)", 5.0f, 1.0f),
        ULTRA("Ultra", "Full resolution for every sky, finest detail", 6.0f, 1.0f);

        override fun displayName(): String = title
        override fun description(): String = help
    }

    enum class OptiFineSkies(private val title: String, private val help: String) : Displayable {
        OVERRIDE("Override", "Draw this sky anyway"),
        STEP_ASIDE("Step Aside", "Show the resource pack's sky");

        override fun displayName(): String = title
        override fun description(): String = help
    }

    enum class Show(private val title: String, private val help: String) : Displayable {
        ALWAYS("Always", "Day and night (Day Brightness sets how bright it is by day)"),
        NIGHT("Night Only", "Minecraft's sky by day; this one fades in at dusk and out at dawn");

        override fun displayName(): String = title
        override fun description(): String = help
    }

    enum class Center(private val title: String, private val help: String) : Displayable {
        ZENITH("Overhead", "Straight up"),
        HORIZON("Horizon", "On the horizon, in a compass direction");

        override fun displayName(): String = title
        override fun description(): String = help
    }

    enum class RiftPlacement(private val title: String, private val help: String) : Displayable {
        NORTH("High in the North", "High in the northern sky"),
        ZENITH("Zenith", "Straight overhead"),
        DIRECTION("Direction", "As high, in a compass direction");

        override fun displayName(): String = title
        override fun description(): String = help
    }

    private companion object {
        const val HOVER_FADE_SECONDS = 0.6f
        const val HOVER_DELAY_MS = 300L
        const val HOVER_TIMEOUT_MS = 150L
        const val OPAQUE = 0xFF000000.toInt()
        val NO_OPTIONS = FloatArray(8)

        fun slider(id: String, name: String, description: String, min: Double, max: Double, default: Double, step: Double, unit: String?): SliderSetting {
            val slider = SliderSetting(id, name, description, min, max, default, step)
            if (unit != null) slider.unit(unit)
            return slider
        }

        fun night(world: WorldClient?, partialTicks: Float): Float {
            if (world == null || !world.provider.isSurfaceWorld) return 1.0f
            val sun = Math.cos(world.getCelestialAngle(partialTicks).toDouble() * Math.PI * 2.0)
            val k = Math.max(0.0, Math.min(1.0, (sun - -0.06) / 0.28))
            return (1.0 - k * k * (3.0 - 2.0 * k)).toFloat()
        }

        fun serverKey(): String? {
            val mc = Minecraft.getMinecraft()
            val ip = mc.currentServerData?.serverIP
            if (!ip.isNullOrEmpty()) return ip.lowercase(Locale.ROOT)
            return if (mc.isSingleplayer) "singleplayer" else null
        }
    }
}
