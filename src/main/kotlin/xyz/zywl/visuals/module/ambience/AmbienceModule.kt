/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.ambience

import java.util.Locale
import java.util.function.BooleanSupplier
import net.minecraft.block.material.Material
import net.minecraft.client.Minecraft
import net.minecraft.util.MathHelper
import net.minecraft.util.Vec3
import xyz.zywl.visuals.compat.EntityViewRenderEvent
import xyz.zywl.visuals.core.Combat
import xyz.zywl.visuals.core.GameClock
import xyz.zywl.visuals.gui.MenuNav
import xyz.zywl.visuals.gui.widget.Widget
import xyz.zywl.visuals.module.Module
import xyz.zywl.visuals.render.Camera
import xyz.zywl.visuals.render.RenderState
import xyz.zywl.visuals.render.Textures
import xyz.zywl.visuals.render.Vfx
import xyz.zywl.visuals.render.ViewFrustum
import xyz.zywl.visuals.setting.BooleanSetting
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.Displayable
import xyz.zywl.visuals.setting.ModeSetting
import xyz.zywl.visuals.setting.SliderSetting
import xyz.zywl.visuals.setting.WidgetSetting

class AmbienceModule : Module(
    "ambience", "Ambience", "Atmospheric effects that fill the air around you: wind, snow, crystals, fireflies and more.", true
) {
    @JvmField internal val env = AmbientEnv()
    @JvmField internal val previews = AmbiencePreviews(this)
    private val air = Atmosphere()
    private val camera = Camera()
    private val frustum = ViewFrustum()
    private var lastCamX = Double.NaN
    private var lastCamY = 0.0
    private var lastCamZ = 0.0
    private var reseed = false
    private var refillTicks = 0
    private var quality = 1.0f
    private var lastFrameNanos = 0L
    private var renderMillis = 0.0f
    private var tickMillis = 0.0f
    private var skyDrawnThisFrame = false
    private var lastDimension = Int.MIN_VALUE
    private val wakeX = DoubleArray(MAX_WAKE)
    private val wakeY = DoubleArray(MAX_WAKE)
    private val wakeZ = DoubleArray(MAX_WAKE)
    private val wakeVX = FloatArray(MAX_WAKE)
    private val wakeVZ = FloatArray(MAX_WAKE)
    private var wakeCount = 0
    private val fogTint = FloatArray(3)

    @JvmField val renderDistance = add(
        SliderSetting(
            "distance", "Render Distance", "Ambience only exists this far around you (never beyond Minecraft's own render distance). It fades out over the last fifth and into the fog, so there is never an edge.",
            8.0, 96.0, 32.0, 1.0
        ).unit(" blocks").group<SliderSetting>("Render Distance").keywords<SliderSetting>("radius", "view distance")
    ).info({ renderDistanceInfo() }, { renderDistanceWarning() })

    @JvmField val windMode = add(
        ModeSetting("windMode", "Direction", "Where the wind blows.", WindMode::class.java, WindMode.AUTO).group<ModeSetting<WindMode>>("Wind")
    )
    @JvmField val windDirection = add(
        SliderSetting(
            "windDirection", "Blows Toward", "The compass direction the wind blows toward: 0\u00b0 north, 90\u00b0 east, 180\u00b0 south, 270\u00b0 west.",
            0.0, 355.0, 90.0, 5.0
        ).unit("\u00b0").group<SliderSetting>("Wind").visibleWhen<SliderSetting> { windMode.get() == WindMode.FIXED }
    )
    @JvmField val windStrength = add(
        SliderSetting("windStrength", "Strength", "How hard the wind blows.", 0.0, 100.0, 40.0, 5.0).unit("%").group<SliderSetting>("Wind")
    )
    @JvmField val gustFrequency = add(
        SliderSetting("gustFrequency", "Gust Frequency", "How often gusts come.", 0.0, 100.0, 35.0, 5.0).unit("%").group<SliderSetting>("Wind")
    )
    @JvmField val gustStrength = add(
        SliderSetting(
            "gustStrength", "Gust Strength", "How much a gust speeds everything up (the Wind style sends a bunch of streaks with it).",
            0.0, 100.0, 50.0, 5.0
        ).unit("%").group<SliderSetting>("Wind")
    )
    @JvmField val turbulence = add(
        SliderSetting("turbulence", "Turbulence", "Small swirls, so nothing moves in straight lines.", 0.0, 100.0, 30.0, 5.0).unit("%").group<SliderSetting>("Wind")
    )
    @JvmField val overworld = add(
        BooleanSetting("overworld", "Overworld", "Shows in the overworld.", true).group<BooleanSetting>("Where & When")
    )
    @JvmField val nether = add(
        BooleanSetting("nether", "Nether", "Shows in the Nether (it has no sky: Outdoors Only is ignored there).", true).group<BooleanSetting>("Where & When")
    )
    @JvmField val end = add(
        BooleanSetting("end", "End", "Shows in the End.", true).group<BooleanSetting>("Where & When")
    )
    @JvmField val location = add(
        ModeSetting("location", "Location", "Where it may show.", Location::class.java, Location.OUTDOORS).group<ModeSetting<Location>>("Where & When")
    )
    @JvmField val hideUnderwater = add(
        BooleanSetting("hideUnderwater", "Hide Underwater", "Fades away while your head is under water.", true).group<BooleanSetting>("Where & When")
    )
    @JvmField val calmInCombat = add(
        BooleanSetting(
            "calm", "Calm in Combat",
            "While you fight (Target Aura has a target, or you hit someone or were hit in the last 5 s), Ambience fades down so it never gets in the way.", false
        ).group<BooleanSetting>("Where & When")
    )
    @JvmField val calmOpacity = add(
        SliderSetting("calmOpacity", "Opacity in Combat", "How much of it stays while you fight.", 0.0, 100.0, 25.0, 5.0)
            .unit("%").group<SliderSetting>("Where & When").visibleWhen<SliderSetting> { calmInCombat.get() }
    )
    @JvmField val atmosphere = add(
        BooleanSetting(
            "atmosphere", "Atmosphere", "Tints the fog, the sky and the clouds (like a red or a cyan world) and changes how far you see. Off: vanilla.", false
        ).group<BooleanSetting>("Atmosphere")
    )
    @JvmField val atmosphereEditing = add(
        ModeSetting(
            "atmosphereDimension", "Dimension", "Each dimension has its own tint and fog; pick the one to change.", Dimension::class.java, Dimension.OVERWORLD
        ).group<ModeSetting<Dimension>>("Atmosphere").visibleWhen<ModeSetting<Dimension>> { atmosphere.get() }
    )
    @JvmField internal val tintColor: Array<ColorSetting>
    @JvmField internal val tintStrength: Array<SliderSetting>
    @JvmField internal val fogDistance: Array<SliderSetting>

    init {
        val dimKeys = arrayOf("overworld", "nether", "end")
        val defaultTint = doubleArrayOf(45.0, 40.0, 40.0)
        val defaultColors = intArrayOf(-11544321, -50373, -5219073)
        val dimensions = Array(Dimension.entries.size) { d ->
            val dim = Dimension.entries[d]
            val shown = BooleanSupplier { atmosphere.get() && atmosphereEditing.get() == dim }
            val key = "atmo.${dimKeys[d]}"
            val tint = add(
                ColorSetting(
                    "$key.color", "Tint", "The color the air shifts toward.", ColorSetting.Mode.STATIC, defaultColors[d], defaultColors[d], 1.0
                ).group<ColorSetting>("Atmosphere").visibleWhen<ColorSetting>(shown)
            )
            val strength = add(
                SliderSetting(
                    "$key.strength", "Tint Strength", "How far fog, sky and clouds shift toward the tint (their brightness stays).",
                    0.0, 100.0, defaultTint[d], 5.0
                ).unit("%").group<SliderSetting>("Atmosphere").visibleWhen<SliderSetting>(shown)
            )
            val fog = add(
                SliderSetting(
                    "$key.fog", "Fog Distance", "Below 1\u00d7 the air is thicker (the fog comes closer); above, it is clearer.",
                    0.25, 3.0, 1.0, 0.05
                ).unit("\u00d7").group<SliderSetting>("Atmosphere").visibleWhen<SliderSetting>(shown)
            )
            Triple(tint, strength, fog)
        }
        tintColor = Array(dimensions.size) { dimensions[it].first }
        tintStrength = Array(dimensions.size) { dimensions[it].second }
        fogDistance = Array(dimensions.size) { dimensions[it].third }
    }

    @JvmField val wake = add(
        BooleanSetting(
            "wake", "Player Wake", "Light particles (snow, fireflies, petals, sparks, mist) are pushed aside and swirl behind you when you walk or sprint through them.", true
        ).group<BooleanSetting>("Player Wake")
    )
    @JvmField val wakeStrength = add(
        SliderSetting("wakeStrength", "Strength", "How hard they are pushed.", 0.0, 100.0, 60.0, 5.0)
            .unit("%").group<SliderSetting>("Player Wake").visibleWhen<SliderSetting> { wake.get() }
    )
    @JvmField val wakeOthers = add(
        BooleanSetting("wakeOthers", "Other Players Too", "Other players leave a wake as well.", false)
            .group<BooleanSetting>("Player Wake").visibleWhen<BooleanSetting> { wake.get() }
    )
    @JvmField val totalCap = add(
        SliderSetting("totalCap", "Total Cap", "The most particles all styles together ever show.", 1000.0, 12000.0, 6000.0, 250.0)
            .group<SliderSetting>("Performance").keywords<SliderSetting>("limit", "fps", "lag")
    )
    @JvmField val adaptive = add(
        BooleanSetting(
            "adaptive", "Adaptive Quality", "When your FPS drops below the value below, density goes down smoothly, and comes back later.", true
        ).group<BooleanSetting>("Performance")
    )
    @JvmField val adaptiveFps = add(
        SliderSetting("adaptiveFps", "Keep FPS Above", "The frame rate Adaptive Quality protects.", 20.0, 144.0, 50.0, 1.0)
            .group<SliderSetting>("Performance").visibleWhen<SliderSetting> { adaptive.get() }
    )
    @JvmField val editing = add(
        ModeSetting(
            "editing", "Open Style", "The style whose settings are shown.", AmbientStyle::class.java, AmbientStyle.WIND
        ).nested<ModeSetting<AmbientStyle>>()
    )
    private val styles: Array<AmbientStyleBase>
    private val drawOrder: Array<AmbientStyleBase>

    init {
        add(object : WidgetSetting(
            "styles", "Styles", "Click a card for its settings; its switch turns it on or off. Any number can be on at once."
        ) {
            override fun createWidget(): Widget = AmbienceCardsWidget(this@AmbienceModule)
        }.group<WidgetSetting>("Styles"))

        styles = Array(AmbientStyle.entries.size) { i ->
            val type = AmbientStyle.entries[i]
            val style = type.create(this)
            add(style.on)
            val changed = Runnable { previews.settingsChanged(type) }
            style.on.addListener(changed)
            for (setting in style.getSettings()) {
                add(setting)
                setting.addListener(changed)
            }
            style
        }
        val order = arrayOf(
            AmbientStyle.GROUND_MIST, AmbientStyle.BOKEH, AmbientStyle.PETALS, AmbientStyle.SNOWFALL, AmbientStyle.WIRE_CRYSTALS,
            AmbientStyle.PLEXUS, AmbientStyle.CIRCUIT_LINES, AmbientStyle.FIREFLIES, AmbientStyle.EMBERS, AmbientStyle.COMET_SPARKS, AmbientStyle.WIND
        )
        val ordered = ArrayList<AmbientStyleBase>()
        for (type in order) ordered.add(style(type))
        for (style in styles) {
            if (!ordered.contains(style) && style.spec.volume) ordered.add(style)
        }
        drawOrder = ordered.toTypedArray()
    }

    @Suppress("EXPOSED_FUNCTION_RETURN_TYPE") // Keep the existing public Java signature.
    fun style(type: AmbientStyle): AmbientStyleBase = styles[type.ordinal]

    @JvmName("styles")
    internal fun styles(): Array<AmbientStyleBase> = styles

    @JvmName("minecraftDistance")
    internal fun minecraftDistance(): Float = Math.max(32, Minecraft.getMinecraft().gameSettings.renderDistanceChunks * 16).toFloat()

    private fun particleEstimate(): Int {
        var sum = 0
        for (style in styles) {
            if (style.isOn() && style.spec.volume) sum += style.estimate(style.radius(env))
        }
        return sum
    }

    @JvmName("totalEstimate")
    internal fun totalEstimate(): Int = Math.min(particleEstimate(), totalCap.getInt())

    @JvmName("formatCount")
    internal fun formatCount(n: Int): String =
        if (n >= 1000) String.format(Locale.ROOT, "%.1fk", n.toFloat() / 1000.0f) else n.toString()

    private fun renderDistanceInfo(): String {
        val n = totalEstimate()
        return if (n == 0) "no style is on" else "\u2248 ${formatCount(n)} particles"
    }

    private fun renderDistanceWarning(): Boolean = totalEstimate() >= Math.min(4000, totalCap.getInt())

    override fun onTick() {
        val start = System.nanoTime()
        val mc = Minecraft.getMinecraft()
        val view = mc.renderViewEntity ?: mc.thePlayer ?: return
        val world = mc.theWorld ?: return
        env.world = world
        env.paused = mc.isGamePaused
        ++env.tickCount
        env.camX = view.posX
        env.camY = view.posY + view.eyeHeight.toDouble()
        env.camZ = view.posZ
        val dim = world.provider.getDimensionId()
        if (dim != lastDimension) {
            lastDimension = dim
            reseed = true
        }
        val dx = env.camX - lastCamX
        val dy = env.camY - lastCamY
        val dz = env.camZ - lastCamZ
        if (!lastCamX.isNaN() && dx * dx + dy * dy + dz * dz > Math.pow(Math.max(12.0, renderDistance.get() * 0.5), 2.0)) {
            reseed = true
            env.forgetGround()
        }
        lastCamX = env.camX
        lastCamY = env.camY
        lastCamZ = env.camZ
        env.radius = Math.min(renderDistance.getFloat(), minecraftDistance())
        val sky = !world.provider.getHasNoSky()
        env.dayCycle = dim == 0 || sky && dim != 1 && dim != -1
        env.outdoorsOnly = location.get() == Location.OUTDOORS && sky && dim != -1
        val sun = MathHelper.cos(world.getCelestialAngle(1.0f) * Math.PI.toFloat() * 2.0f)
        env.daylight = smooth(-0.18f, 0.18f, sun)
        env.light = if (env.dayCycle) {
            (0.36f + 0.64f * env.daylight) * (1.0f - 0.3f * world.getRainStrength(1.0f))
        } else if (dim == -1) 0.75f else 0.6f
        env.tickCache()
        val allowed = dimensionAllowed(dim)
        val underwater = hideUnderwater.get() && view.isInsideOfMaterial(Material.water)
        var target = if (allowed && !underwater) 1.0f else 0.0f
        if (calmInCombat.get() && Combat.fighting()) {
            target = Math.min(target, calmOpacity.getFloat() / 100.0f)
        }
        val alphaRate = if (target < env.globalAlpha) 0.14f else 0.07f
        env.globalAlpha += (target - env.globalAlpha) * alphaRate
        if (Math.abs(target - env.globalAlpha) < 0.003f) env.globalAlpha = target

        if (!env.paused) {
            env.wind.tick(
                0.05f, if (windMode.get() == WindMode.FIXED) windDirection.getFloat() else Float.NaN,
                windStrength.getFloat() / 100.0f, gustFrequency.getFloat() / 100.0f, gustStrength.getFloat() / 100.0f, turbulence.getFloat() / 100.0f
            )
            collectWake(mc)
            updateQuality()
            val scale = quality * capScale()
            val again = reseed
            reseed = false
            refillTicks = if (again) 10 else Math.max(0, refillTicks - 1)
            for (style in styles) style.tick(env, scale, again, refillTicks > 0)
        }
        val ms = (System.nanoTime() - start).toFloat() / 1000000.0f
        tickMillis = if (tickMillis == 0.0f) ms else tickMillis + (ms - tickMillis) * 0.05f
    }

    private fun dimensionAllowed(dim: Int): Boolean = when (dim) {
        -1 -> nether.get()
        1 -> end.get()
        else -> overworld.get()
    }

    private fun capScale(): Float {
        val sum = particleEstimate()
        return if (sum <= totalCap.getInt()) 1.0f else totalCap.getInt().toFloat() / sum.toFloat()
    }

    private fun updateQuality() {
        if (!adaptive.get()) {
            quality = 1.0f
            return
        }
        val fps = Minecraft.getDebugFPS()
        val want = adaptiveFps.getFloat()
        if (fps > 0 && fps.toFloat() < want) {
            quality = Math.max(0.3f, quality - 0.015f)
        } else if (fps.toFloat() > want * 1.15f) {
            quality = Math.min(1.0f, quality + 0.004f)
        }
    }

    private fun collectWake(mc: Minecraft) {
        wakeCount = 0
        if (!wake.get()) return
        val players = mc.theWorld?.playerEntities ?: return
        val r = env.radius + 2.0f
        var i = 0
        while (i < players.size && wakeCount < MAX_WAKE) {
            val p = players[i++]
            if ((p !== mc.thePlayer && !wakeOthers.get()) || p.isSpectator || p.isInvisible) continue
            val vx = (p.posX - p.prevPosX) * 20.0
            val vz = (p.posZ - p.prevPosZ) * 20.0
            if (vx * vx + vz * vz < 1.2) continue
            val dx = p.posX - env.camX
            val dz = p.posZ - env.camZ
            if (dx * dx + dz * dz > (r * r).toDouble()) continue
            wakeX[wakeCount] = p.posX
            wakeY[wakeCount] = p.posY + 0.9
            wakeZ[wakeCount] = p.posZ
            wakeVX[wakeCount] = vx.toFloat()
            wakeVZ[wakeCount] = vz.toFloat()
            ++wakeCount
        }
    }

    @JvmName("wakeActive")
    internal fun wakeActive(): Boolean = wakeCount > 0

    @JvmName("wake")
    internal fun wake(p: AmbientPool, i: Int, dt: Float) {
        val strength = wakeStrength.getFloat() / 100.0f
        for (s in 0 until wakeCount) {
            val dy = p.y!![i] - wakeY[s]
            if (dy < -1.4 || dy > 1.4) continue
            val dx = p.x!![i] - wakeX[s]
            val dz = p.z!![i] - wakeZ[s]
            val d2 = dx * dx + dz * dz
            if (d2 > 3.2 || d2 < 1.0E-6) continue
            val d = Math.sqrt(d2)
            val speed = Math.sqrt((wakeVX[s] * wakeVX[s] + wakeVZ[s] * wakeVZ[s]).toDouble()).toFloat()
            val fall = (1.0 - d / 1.8).toFloat()
            val push = strength * fall * Math.min(1.0f, speed / 5.6f) * 9.0f
            val nx = dx / d
            val nz = dz / d
            val side = if (nx * wakeVZ[s].toDouble() - nz * wakeVX[s].toDouble() >= 0.0) 1.0 else -1.0
            val mx = wakeVX[s] / Math.max(0.1f, speed)
            val mz = wakeVZ[s] / Math.max(0.1f, speed)
            p.kx!![i] += ((nx * 0.8 + mx.toDouble() * 0.5 - nz * side * 0.5) * push.toDouble() * dt.toDouble() * 4.0).toFloat()
            p.kz!![i] += ((nz * 0.8 + mz.toDouble() * 0.5 + nx * side * 0.5) * push.toDouble() * dt.toDouble() * 4.0).toFloat()
            p.ky!![i] += ((push * dt).toDouble() * (0.8 - dy * 0.3)).toFloat()
        }
    }

    private fun anyParticles(): Boolean = styles.any { it.count() > 0 || it.presence > 0.0f && !it.spec.volume }

    override fun onRenderWorld(partialTicks: Float) {
        val now = GameClock.nanos()
        val dt = if (lastFrameNanos == 0L) 0.0f else Math.min(0.1f, (now - lastFrameNanos).toFloat() / 1.0E9f)
        lastFrameNanos = now
        val mc = Minecraft.getMinecraft()
        updateAtmosphere(dt, mc)
        if (!anyParticles()) return

        val start = System.nanoTime()
        Textures.ensureAmbienceLoaded()
        RenderState.begin()
        try {
            frame(mc, partialTicks, dt)
            if (!skyDrawnThisFrame) {
                env.skyPass = false
                drawSkyStyles()
            }
            skyDrawnThisFrame = false
            for (style in drawOrder) {
                if (style.count() <= 0) continue
                style.draw(env)
                Vfx.flush()
                RenderState.additive()
            }
        } finally {
            RenderState.end()
        }
        val ms = (System.nanoTime() - start).toFloat() / 1000000.0f
        renderMillis = if (renderMillis == 0.0f) ms else renderMillis + (ms - renderMillis) * 0.05f
    }

    private fun frame(mc: Minecraft, partialTicks: Float, dt: Float) {
        camera.captureModelView()
        Vfx.setCamera(camera)
        frustum.capture()
        env.cam = camera
        env.frustum = frustum
        env.partialTicks = partialTicks
        env.viewX = mc.renderManager.viewerPosX
        env.viewY = mc.renderManager.viewerPosY
        env.viewZ = mc.renderManager.viewerPosZ
        val view = mc.renderViewEntity ?: mc.thePlayer
        if (view != null) {
            val ticks = partialTicks.toDouble()
            env.eyeX = view.lastTickPosX + (view.posX - view.lastTickPosX) * ticks
            env.eyeY = view.lastTickPosY + (view.posY - view.lastTickPosY) * ticks + view.eyeHeight.toDouble()
            env.eyeZ = view.lastTickPosZ + (view.posZ - view.lastTickPosZ) * ticks
        }
        env.frameDt = if (env.paused) 0.0f else dt
        env.time += env.frameDt.toDouble()
        FogCapture.apply(env, minecraftDistance())
    }

    private fun drawSkyStyles() {
        for (style in styles) {
            if (style.spec.volume || !(style.presence > 0.0f)) continue
            style.drawSky(env)
            Vfx.flush()
        }
    }

    fun renderSkyPass(partialTicks: Float) {
        if (!isEnabled || styles.none { !it.spec.volume && it.presence > 0.0f }) return
        Minecraft.getMinecraft()
        Textures.ensureAmbienceLoaded()
        RenderState.begin()
        try {
            camera.captureModelView()
            Vfx.setCamera(camera)
            env.cam = camera
            env.partialTicks = partialTicks
            env.skyPass = true
            drawSkyStyles()
        } finally {
            RenderState.end()
        }
        skyDrawnThisFrame = true
    }

    private fun dimensionIndex(dim: Int): Int = when (dim) {
        -1 -> 1
        1 -> 2
        else -> 0
    }

    private fun updateAtmosphere(dt: Float, mc: Minecraft) {
        val world = mc.theWorld ?: return
        val d = dimensionIndex(world.provider.dimensionId)
        val on = atmosphere.get()
        val tint = tintColor[d]
        air.update(
            dt, tint.getColor(0.0f) or OPAQUE, tint.getColor(0.5f) or OPAQUE, tint.getColor(1.0f) or OPAQUE,
            if (on) tintStrength[d].getFloat() / 100.0f else 0.0f, if (on) fogDistance[d].getFloat() else 1.0f
        )
    }

    fun tintSky(sky: Vec3?): Vec3? = if (isEnabled) air.tint(Atmosphere.SKY, sky, 1.0f) else sky

    fun tintClouds(clouds: Vec3?): Vec3? = if (isEnabled) air.tint(Atmosphere.CLOUDS, clouds, 0.85f) else clouds

    fun tintsFog(): Boolean = isEnabled && air.active()

    override fun onFogColors(event: EntityViewRenderEvent.FogColors?) {
        if (!air.active()) return
        val fog = event!!
        val material = fog.block?.material
        if (material === Material.water || material === Material.lava) return
        air.tint(Atmosphere.FOG, fog.red, fog.green, fog.blue, fogTint, 1.0f)
        fog.red = fogTint[0]
        fog.green = fogTint[1]
        fog.blue = fogTint[2]
    }

    override fun onRenderFog(event: EntityViewRenderEvent.RenderFogEvent?) {
        if (air.fogChanged()) FogCapture.scaleFog(event!!, air.fogFactor())
    }

    fun fogFactor(): Float = if (isEnabled && air.fogChanged()) air.fogFactor() else 1.0f

    override fun onWorldChange() {
        for (style in styles) style.clear()
        lastCamX = Double.NaN
        env.world = null
        env.forgetGround()
        wakeCount = 0
        reseed = true
    }

    override fun onDisable() {
        onWorldChange()
        air.reset()
        lastFrameNanos = 0L
    }

    override fun getAccentColor(time: Double): Int = style(editing.get()).color.displayColor

    override fun previewsInWorld(): Boolean = true

    override fun drawsWithHudHidden(): Boolean = true

    override fun isGroupCollapsible(group: String?): Boolean = when (group) {
        "Wind", "Where & When", "Atmosphere", "Player Wake", "Performance" -> true
        else -> false
    }

    override fun isGroupCollapsedByDefault(group: String?): Boolean = group == "Player Wake" || group == "Performance"

    override fun summary(): String {
        val text = StringBuilder()
        var n = 0
        for (style in styles) {
            if (!style.isOn() || n++ >= 2) continue
            if (text.isNotEmpty()) text.append(", ")
            text.append(style.styleName())
        }
        return when {
            n == 0 -> "No style on"
            n > 2 -> "$text +${n - 2}"
            else -> text.toString()
        }
    }

    override val previewInfo: String?
        get() {
            val n = totalCountForTest()
            if (n == 0 && renderMillis <= 0.0f) return null
            return String.format(Locale.ROOT, "Ambience: %s particles, %.2f ms / frame", formatCount(n), renderMillis + tickMillis / 3.0f)
        }

    fun openStylePageForTest(type: AmbientStyle): Boolean {
        editing.set(type)
        return MenuNav.openStylePage(this, style(type))
    }

    fun cardPreviewCountForTest(type: AmbientStyle): Int = previews.cardCountForTest(type)

    fun bigPreviewCountForTest(): Int = previews.bigCountForTest()

    fun bigPreviewPresenceForTest(): Float = previews.bigPresenceForTest()

    fun previewSettingForTest(type: AmbientStyle, big: Boolean, id: String?): String? = previews.twinSettingForTest(type, big, id)

    fun previewWindForTest(): Float = previews.windSpeedForTest()

    fun previewPressForTest(button: Int) {
        AmbiencePreviewWidget.lastShown?.press(button)
    }

    fun previewDayForTest(): Boolean? = AmbiencePreviewWidget.lastShown?.dayForTest()

    fun previewDrawsForTest(): FloatArray = floatArrayOf(previews.drawsForTest().toFloat(), previews.drawMillisForTest())

    fun countsForTest(): String {
        val text = StringBuilder()
        for (style in styles) {
            if (style.count() <= 0) continue
            if (text.isNotEmpty()) text.append(", ")
            text.append(style.describe())
        }
        return if (text.isEmpty()) "none" else text.toString()
    }

    fun countForTest(type: AmbientStyle): Int = style(type).count()

    fun renderMillisForTest(): Float = renderMillis

    fun tickMillisForTest(): Float = tickMillis

    fun globalAlphaForTest(): Float = env.globalAlpha

    fun windDegreesForTest(): Float = env.wind.compassDegrees()

    fun windAt(x: Double, y: Double, z: Double, out: FloatArray?): Boolean {
        if (!isEnabled) return false
        env.wind.velocity(x, y, z, 1.0f, out)
        return true
    }

    fun windSpeedForTest(): Float = env.wind.speed

    fun farthestForTest(type: AmbientStyle): Double {
        val style = style(type)
        if (style.count() == 0) return 0.0
        val pool = style.pool
        var far = 0.0
        for (i in 0 until pool.count) {
            val dx = pool.x!![i] - env.camX
            val dz = pool.z!![i] - env.camZ
            far = Math.max(far, Math.sqrt(dx * dx + dz * dz))
        }
        return far
    }

    fun coveredForTest(type: AmbientStyle): Int {
        val style = style(type)
        if (style.count() == 0) return 0
        val pool = style.pool
        var n = 0
        for (i in 0 until pool.count) {
            val ground = env.groundAt(pool.x!![i], pool.z!![i])
            if (!ground.isNaN() && pool.y!![i] < ground - 0.05) ++n
        }
        return n
    }

    fun insideBlocksForTest(type: AmbientStyle): Int {
        val style = style(type)
        if (style.count() == 0) return 0
        val pool = style.pool
        var n = 0
        for (i in 0 until pool.count) {
            if (env.solidAt(pool.x!![i], pool.y!![i], pool.z!![i])) ++n
        }
        return n
    }

    fun atmosphereActiveForTest(): Boolean = air.active()

    fun estimateForTest(): Int = totalEstimate()

    fun windBlockedForTest(): Int = (style(AmbientStyle.WIND) as WindStyle).blockedForTest()

    fun checksumForTest(): Double {
        var sum = env.time
        for (style in styles) {
            if (style.count() == 0) continue
            val pool = style.pool
            for (i in 0 until pool.count) {
                sum += pool.x!![i] * 3.0 + pool.y!![i] * 5.0 + pool.z!![i] * 7.0
            }
        }
        return sum
    }

    fun presenceForTest(type: AmbientStyle): Float = style(type).presence

    fun fogForTest(): FloatArray = floatArrayOf(env.fogStart, env.fogEnd)

    fun balanceForTest(type: AmbientStyle, dirX: Double, dirZ: Double): IntArray {
        var ahead = 0
        var behind = 0
        var kicked = 0
        var near = 0
        val style = style(type)
        if (style.count() > 0) {
            val pool = style.pool
            for (i in 0 until pool.count) {
                val dx = pool.x!![i] - env.camX
                val dz = pool.z!![i] - env.camZ
                if (dx * dirX + dz * dirZ >= 0.0) ++ahead else ++behind
                if (dx * dx + dz * dz < 100.0) ++near
                if (pool.kx!![i] != 0.0f || pool.ky!![i] != 0.0f || pool.kz!![i] != 0.0f) ++kicked
            }
        }
        return intArrayOf(ahead, behind, kicked, near)
    }

    fun totalCountForTest(): Int = styles.sumOf { it.count() }

    enum class WindMode(private val title: String, private val blurb: String) : Displayable {
        AUTO("Auto", "Turns slowly by itself"),
        FIXED("Fixed", "Always blows the same way");

        override fun displayName(): String = title
        override fun description(): String = blurb
    }

    enum class Location(private val title: String, private val blurb: String) : Displayable {
        OUTDOORS("Outdoors Only", "Only where the sky is visible: nothing under roofs or in caves"),
        EVERYWHERE("Everywhere", "Indoors and in caves too");

        override fun displayName(): String = title
        override fun description(): String = blurb
    }

    enum class Dimension(private val title: String, private val blurb: String) : Displayable {
        OVERWORLD("Overworld", "The overworld's air"),
        NETHER("Nether", "The Nether's air"),
        END("End", "The End's air");

        override fun displayName(): String = title
        override fun description(): String = blurb
    }

    private companion object {
        const val MAX_WAKE = 16
        const val OPAQUE = -0x1000000

        fun smooth(e0: Float, e1: Float, x: Float): Float {
            val t = Math.max(0.0f, Math.min(1.0f, (x - e0) / (e1 - e0)))
            return t * t * (3.0f - 2.0f * t)
        }
    }
}
