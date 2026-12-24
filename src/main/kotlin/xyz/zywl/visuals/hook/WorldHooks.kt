/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.hook

import java.lang.reflect.Field
import kotlin.math.min
import net.minecraft.client.Minecraft
import net.minecraft.client.multiplayer.WorldClient
import net.minecraft.client.renderer.ActiveRenderInfo
import net.minecraft.client.renderer.EntityRenderer
import net.minecraft.client.renderer.GlStateManager
import net.minecraft.entity.Entity
import net.minecraft.util.Vec3
import net.minecraft.world.World
import net.minecraft.world.WorldProvider
import net.minecraft.world.WorldProviderEnd
import net.minecraft.world.WorldProviderHell
import net.minecraft.world.WorldProviderSurface
import net.minecraft.world.biome.BiomeGenBase
import org.lwjgl.opengl.GL11
import xyz.zywl.visuals.compat.EntityViewRenderEvent
import xyz.zywl.visuals.compat.IRenderHandler
import xyz.zywl.visuals.core.Core
import xyz.zywl.visuals.module.ambience.AmbienceHooks
import xyz.zywl.visuals.module.misc.MiscHooks

object WorldHooks {
    internal val HOOKS = arrayOf("celestialAngle", "rainStrength", "thunderStrength", "skyLast", "snowFall", "snowSplash")
    private val FOG_RED: Field? = Hooks.field(EntityRenderer::class.java, "fogColorRed", "field_175080_Q")
    private val FOG_GREEN: Field? = Hooks.field(EntityRenderer::class.java, "fogColorGreen", "field_175082_R")
    private val FOG_BLUE: Field? = Hooks.field(EntityRenderer::class.java, "fogColorBlue", "field_175081_S")
    private val FAR_PLANE: Field? = Hooks.field(EntityRenderer::class.java, "farPlaneDistance", "field_78530_s")
    private val PROVIDER: Field? = Hooks.field(World::class.java, "provider", "field_73011_w")
    private val PREV_RAIN: Field? = Hooks.field(World::class.java, "prevRainingStrength", "field_73003_n")
    private val RAIN: Field? = Hooks.field(World::class.java, "rainingStrength", "field_73004_o")
    private val PREV_THUNDER: Field? = Hooks.field(World::class.java, "prevThunderingStrength", "field_73018_p")
    private val THUNDER: Field? = Hooks.field(World::class.java, "thunderingStrength", "field_73017_q")
    private val TEMPERATURE: Field? = Hooks.field(BiomeGenBase::class.java, "temperature", "field_76750_F")
    private var upgraded: WorldClient? = null
    private var skySection = false
    private var skyPending = false
    private var skySuppressed = false
    private var afterSkyPending = false
    private var skyFogCalls = 0
    private var cloudsSuppressed = false
    private var inFog = false
    private var weatherApplied = false
    private val realWeather = FloatArray(4)
    private var savedTemps: FloatArray? = null
    private var failed = false

    internal fun sync(on: Boolean) {
        val w = Minecraft.getMinecraft().theWorld
        if (!on) {
            if (w != null) {
                downgrade(w)
            }
            upgraded = null
            Hooks.off(*HOOKS)
            return
        }
        if (w == null || w === upgraded || PROVIDER == null) {
            return
        }
        upgraded = w
        val p = w.provider
        val q: WorldProvider? = when {
            p is FvProvider -> p
            Swap.ours(p, FvProviderSurface::class.java) || p.javaClass == WorldProviderSurface::class.java ->
                Swap.upgrade(p, WorldProviderSurface::class.java, FvProviderSurface::class.java)
            Swap.ours(p, FvProviderHell::class.java) || p.javaClass == WorldProviderHell::class.java ->
                Swap.upgrade(p, WorldProviderHell::class.java, FvProviderHell::class.java)
            Swap.ours(p, FvProviderEnd::class.java) || p.javaClass == WorldProviderEnd::class.java ->
                Swap.upgrade(p, WorldProviderEnd::class.java, FvProviderEnd::class.java)
            else -> {
                Core.LOG.warn("Hooks: this world's provider is a {}; sky, fog and time hooks stay off here", p.javaClass.name)
                null
            }
        }
        if (q == null) {
            Hooks.off(*HOOKS)
            return
        }
        if (q !== p) {
            IRenderHandler.migrate(p, q)
            Swap.set(PROVIDER, w, q)
        }
        Hooks.on(*HOOKS)
    }

    private fun downgrade(w: WorldClient) {
        val p = w.provider
        val plain: WorldProvider? = when {
            Swap.ours(p, FvProviderSurface::class.java) -> Swap.downgrade(p, WorldProviderSurface::class.java)
            Swap.ours(p, FvProviderHell::class.java) -> Swap.downgrade(p, WorldProviderHell::class.java)
            Swap.ours(p, FvProviderEnd::class.java) -> Swap.downgrade(p, WorldProviderEnd::class.java)
            else -> null
        }
        if (plain != null && plain !== p) {
            IRenderHandler.migrate(p, plain)
            Swap.set(PROVIDER, w, plain)
        }
    }

    internal fun dimensionId(self: WorldProvider, real: Int): Int {
        if (!skyPending || inFog) {
            return real
        }
        skyPending = false
        val sky = IRenderHandler.getSkyRenderer(self) ?: return real
        val mc = Minecraft.getMinecraft()
        try {
            sky.render(Bridge.partialTicks(), mc.theWorld, mc)
        } catch (t: Throwable) {
            fail(t)
        }
        skySuppressed = true
        afterSky()
        return if (real == 1) 0 else real
    }

    internal fun surfaceWorld(real: Boolean): Boolean {
        if (skySuppressed) {
            skySuppressed = false
            return false
        }
        if (cloudsSuppressed) {
            cloudsSuppressed = false
            return false
        }
        return real
    }

    internal fun skyColored() {
        if (afterSkyPending) {
            afterSky()
        }
    }

    internal fun fogShows(real: Boolean): Boolean {
        if (inFog || !skySection && !Bridge.inWorldRender()) {
            return real
        }
        val mc = Minecraft.getMinecraft()
        val fogMode = if (skySection && skyFogCalls++ == 0) -1 else 0
        val far = getFloat(FAR_PLANE, mc.entityRenderer, 0.0f)
        if (real) {
            GlStateManager.setFogStart(far * 0.05f)
            GlStateManager.setFogEnd(min(far, 192.0f) * 0.5f)
        }
        inFog = true
        try {
            val partialTicks = Bridge.partialTicks()
            val e = mc.renderViewEntity
            val b = if (e == null) null else ActiveRenderInfo.getBlockAtEntityViewpoint(mc.theWorld, e, partialTicks)
            val event = EntityViewRenderEvent.RenderFogEvent(mc.entityRenderer, e, b, partialTicks.toDouble(), fogMode, far)
            if (Bridge.active()) {
                Bridge.events()?.onRenderFog(event)
                Bridge.events()?.onRenderFogFinal(event)
            }
        } catch (t: Throwable) {
            fail(t)
        } finally {
            inFog = false
        }
        return false
    }

    internal fun celestialAngle(w: World?, real: Float): Float {
        if (w == null || !w.isRemote || !Bridge.active()) {
            return real
        }
        val a = MiscHooks.celestialAngle(w)
        return if (a.isNaN()) real else a
    }

    internal fun fogColors() {
        val mc = Minecraft.getMinecraft()
        if (FOG_RED == null || FOG_GREEN == null || FOG_BLUE == null || mc.theWorld == null || !Bridge.active()) {
            return
        }
        val r = mc.entityRenderer
        val red = getFloat(FOG_RED, r, 0.0f)
        val green = getFloat(FOG_GREEN, r, 0.0f)
        val blue = getFloat(FOG_BLUE, r, 0.0f)
        val partialTicks = Bridge.partialTicks()
        val e = mc.renderViewEntity
        val b = if (e == null) null else ActiveRenderInfo.getBlockAtEntityViewpoint(mc.theWorld, e, partialTicks)
        val event = EntityViewRenderEvent.FogColors(r, e, b, partialTicks.toDouble(), red, green, blue)
        try {
            Bridge.events()?.onFogColors(event)
            Bridge.events()?.onFogColorsFinal(event)
        } catch (t: Throwable) {
            fail(t)
            return
        }
        if (event.red == red && event.green == green && event.blue == blue) {
            return
        }
        setFloat(FOG_RED, r, event.red)
        setFloat(FOG_GREEN, r, event.green)
        setFloat(FOG_BLUE, r, event.blue)
        GlStateManager.clearColor(event.red, event.green, event.blue, 0.0f)
        GL11.glClear(GL11.GL_COLOR_BUFFER_BIT)
    }

    internal fun skyStart() {
        skySection = true
        skyFogCalls = 0
        skyPending = Bridge.active()
        skySuppressed = false
        afterSkyPending = true
    }

    internal fun skyEnd() {
        if (afterSkyPending) {
            afterSky()
        }
        skySection = false
        skyPending = false
        skySuppressed = false
    }

    private fun afterSky() {
        afterSkyPending = false
        if (Bridge.active()) {
            AmbienceHooks.afterSky(Bridge.partialTicks())
        }
    }

    internal fun cloudsStart() {
        val mc = Minecraft.getMinecraft()
        val w = mc.theWorld
        val clouds = (if (w == null || !Bridge.active()) null else IRenderHandler.getCloudRenderer(w.provider)) ?: return
        try {
            clouds.render(Bridge.partialTicks(), w, mc)
        } catch (t: Throwable) {
            fail(t)
        }
        cloudsSuppressed = true
    }

    internal fun cloudsEnd() {
        cloudsSuppressed = false
    }

    internal fun applyWeather() {
        val w = Minecraft.getMinecraft().theWorld
        if (weatherApplied || w == null || !Bridge.active() || RAIN == null || THUNDER == null || PREV_RAIN == null || PREV_THUNDER == null) {
            return
        }
        val rain = MiscHooks.rain(w)
        val thunder = MiscHooks.thunder(w)
        if (rain.isNaN() && thunder.isNaN()) {
            return
        }
        realWeather[0] = getFloat(PREV_RAIN, w, 0.0f)
        realWeather[1] = getFloat(RAIN, w, 0.0f)
        realWeather[2] = getFloat(PREV_THUNDER, w, 0.0f)
        realWeather[3] = getFloat(THUNDER, w, 0.0f)
        weatherApplied = true
        val pt = Bridge.partialTicks()
        val realRain = realWeather[0] + (realWeather[1] - realWeather[0]) * pt
        val r = if (rain.isNaN()) realRain else rain
        setFloat(PREV_RAIN, w, r)
        setFloat(RAIN, w, r)
        if (!thunder.isNaN()) {
            val t = if (r > 0.0f) min(1.0f, thunder / r) else 0.0f
            setFloat(PREV_THUNDER, w, t)
            setFloat(THUNDER, w, t)
        }
    }

    internal fun restoreWeather() {
        val w = Minecraft.getMinecraft().theWorld
        if (!weatherApplied) {
            return
        }
        weatherApplied = false
        if (w == null) {
            return
        }
        setFloat(PREV_RAIN, w, realWeather[0])
        setFloat(RAIN, w, realWeather[1])
        setFloat(PREV_THUNDER, w, realWeather[2])
        setFloat(THUNDER, w, realWeather[3])
    }

    internal fun applyTemperature() {
        val w = Minecraft.getMinecraft().theWorld
        if (savedTemps != null || w == null || TEMPERATURE == null || !Bridge.active()) {
            return
        }
        val biomes = BiomeGenBase.getBiomeGenArray()
        val probe = biomes.firstOrNull { it != null } ?: return
        if (MiscHooks.temperature(probe, w.spawnPoint) != 0.0f || probe.temperature == 0.0f) {
            return
        }
        val saved = FloatArray(biomes.size)
        savedTemps = saved
        for (i in biomes.indices) {
            val b = biomes[i] ?: continue
            saved[i] = b.temperature
            b.temperature = 0.0f
        }
    }

    internal fun restoreTemperature() {
        val saved = savedTemps ?: return
        val biomes = BiomeGenBase.getBiomeGenArray()
        for (i in 0 until min(biomes.size, saved.size)) {
            biomes[i]?.temperature = saved[i]
        }
        savedTemps = null
    }

    internal fun frameEnd() {
        restoreWeather()
        restoreTemperature()
        skySection = false
        skyPending = false
        skySuppressed = false
        cloudsSuppressed = false
        afterSkyPending = false
    }

    private fun getFloat(f: Field?, o: Any?, fallback: Float): Float = try {
        f?.getFloat(o) ?: fallback
    } catch (e: IllegalAccessException) {
        fallback
    }

    private fun setFloat(f: Field?, o: Any?, v: Float) {
        try {
            f?.setFloat(o, v)
        } catch (ignored: IllegalAccessException) {
        }
    }

    private fun fail(t: Throwable) {
        GlRecovery.afterFailure()
        if (!failed) {
            failed = true
            Core.LOG.error("Hooks: a world hook failed", t)
        }
    }

    class FvProviderEnd : WorldProviderEnd(), FvProvider {
        override fun getSkyColor(entity: Entity?, partialTicks: Float): Vec3? = AmbienceHooks.skyColor(super.getSkyColor(entity, partialTicks))

        override fun drawClouds(partialTicks: Float): Vec3? = AmbienceHooks.cloudColor(super.drawClouds(partialTicks))

        override fun getDimensionId(): Int = WorldHooks.dimensionId(this, super.getDimensionId())

        override fun isSurfaceWorld(): Boolean = WorldHooks.surfaceWorld(super.isSurfaceWorld())

        override fun isSkyColored(): Boolean {
            WorldHooks.skyColored()
            return super.isSkyColored()
        }

        override fun doesXZShowFog(x: Int, z: Int): Boolean = WorldHooks.fogShows(super.doesXZShowFog(x, z))

        override fun calculateCelestialAngle(worldTime: Long, partialTicks: Float): Float =
            WorldHooks.celestialAngle(worldObj, super.calculateCelestialAngle(worldTime, partialTicks))
    }

    class FvProviderHell : WorldProviderHell(), FvProvider {
        override fun getSkyColor(entity: Entity?, partialTicks: Float): Vec3? = AmbienceHooks.skyColor(super.getSkyColor(entity, partialTicks))

        override fun drawClouds(partialTicks: Float): Vec3? = AmbienceHooks.cloudColor(super.drawClouds(partialTicks))

        override fun getDimensionId(): Int = WorldHooks.dimensionId(this, super.getDimensionId())

        override fun isSurfaceWorld(): Boolean = WorldHooks.surfaceWorld(super.isSurfaceWorld())

        override fun isSkyColored(): Boolean {
            WorldHooks.skyColored()
            return super.isSkyColored()
        }

        override fun doesXZShowFog(x: Int, z: Int): Boolean = WorldHooks.fogShows(super.doesXZShowFog(x, z))

        override fun calculateCelestialAngle(worldTime: Long, partialTicks: Float): Float =
            WorldHooks.celestialAngle(worldObj, super.calculateCelestialAngle(worldTime, partialTicks))
    }

    class FvProviderSurface : WorldProviderSurface(), FvProvider {
        override fun getSkyColor(entity: Entity?, partialTicks: Float): Vec3? = AmbienceHooks.skyColor(super.getSkyColor(entity, partialTicks))

        override fun drawClouds(partialTicks: Float): Vec3? = AmbienceHooks.cloudColor(super.drawClouds(partialTicks))

        override fun getDimensionId(): Int = WorldHooks.dimensionId(this, super.getDimensionId())

        override fun isSurfaceWorld(): Boolean = WorldHooks.surfaceWorld(super.isSurfaceWorld())

        override fun isSkyColored(): Boolean {
            WorldHooks.skyColored()
            return super.isSkyColored()
        }

        override fun doesXZShowFog(x: Int, z: Int): Boolean = WorldHooks.fogShows(super.doesXZShowFog(x, z))

        override fun calculateCelestialAngle(worldTime: Long, partialTicks: Float): Float =
            WorldHooks.celestialAngle(worldObj, super.calculateCelestialAngle(worldTime, partialTicks))
    }

    interface FvProvider
}
