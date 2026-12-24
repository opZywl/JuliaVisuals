/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.weapons

import java.lang.reflect.Field
import net.minecraft.client.Minecraft
import net.minecraft.client.renderer.EntityRenderer
import net.minecraft.entity.Entity
import net.minecraft.util.BlockPos
import net.minecraft.util.MathHelper
import net.minecraft.world.EnumSkyBlock
import net.minecraft.world.World
import xyz.zywl.visuals.compat.ReflectionHelper
import xyz.zywl.visuals.core.Core
import xyz.zywl.visuals.fx.FxFrame
import xyz.zywl.visuals.module.ambience.FogCapture

internal class WeaponLight {
    @JvmField val light = floatArrayOf(1.0f, 1.0f, 1.0f)
    @JvmField val up = floatArrayOf(0.0f, 1.0f, 0.0f)
    @JvmField val sunDir = floatArrayOf(0.0f, 1.0f, 0.0f)
    @JvmField var sun = 0.0f
    @JvmField val sky = FloatArray(3)
    @JvmField val horizon = FloatArray(3)
    @JvmField val ground = FloatArray(3)
    private val target = FloatArray(3)
    private val skyColors = FloatArray(6)
    private var started = false
    private val view = Mat4()
    @JvmField val item0 = floatArrayOf(0.0f, 1.0f, 0.0f)
    @JvmField val item1 = floatArrayOf(0.0f, 1.0f, 0.0f)
    private val itemTurn = Mat4()
    private var envFrame = Long.MIN_VALUE
    private var envPt = 0.0f
    private var envPitch = 0.0f
    private var envYaw = 0.0f
    private var envWorld: World? = null
    private var sunOpen = 0.0f

    private fun itemLights() {
        itemTurn.direction(L0[0], L0[1], L0[2], item0)
        itemTurn.direction(L1[0], L1[1], L1[2], item1)
        Mat4.normalize(item0)
        Mat4.normalize(item1)
    }

    fun updateFirstPerson(mc: Minecraft, pt: Float, dt: Float) {
        val e = mc.renderViewEntity
        val world = mc.theWorld
        if (e == null || world == null) {
            defaults()
            return
        }
        val pos = BlockPos(e.posX, e.posY + e.eyeHeight.toDouble(), e.posZ)
        val combined = world.getCombinedLight(pos, 0)
        lightColor(mc, combined, target)
        smooth(dt)
        val pitch = e.prevRotationPitch + (e.rotationPitch - e.prevRotationPitch) * pt
        val yaw = e.prevRotationYaw + (e.rotationYaw - e.prevRotationYaw) * pt
        environment(mc, e, pt, pitch, yaw)
        itemTurn.identity().rotate(pitch, 1.0f, 0.0f, 0.0f).rotate(yaw, 0.0f, 1.0f, 0.0f)
        itemLights()
    }

    fun updateEntity(mc: Minecraft, holder: Entity, pt: Float, viewPitch: Float, viewYaw: Float) {
        val world = mc.theWorld
        if (world == null) {
            defaults()
            return
        }
        lightColor(mc, holder.getBrightnessForRender(pt), light)
        started = true
        val frame = FxFrame.currentFrame()
        if (frame != envFrame || pt != envPt || viewPitch != envPitch || viewYaw != envYaw || world !== envWorld) {
            val viewer = mc.renderViewEntity
            environment(mc, viewer ?: holder, pt, viewPitch, viewYaw)
            itemTurn.set(view)
            itemLights()
            envFrame = frame
            envPt = pt
            envPitch = viewPitch
            envYaw = viewYaw
            envWorld = world
        }
        sun = sunUnder(world, holder)
    }

    fun studio(pitch: Float, yaw: Float) {
        light[2] = 1.0f
        light[1] = 1.0f
        light[0] = 1.0f
        started = true
        envFrame = Long.MIN_VALUE
        view.identity().rotate(pitch, 1.0f, 0.0f, 0.0f).rotate(yaw + 180.0f, 0.0f, 1.0f, 0.0f)
        view.direction(0.0f, 1.0f, 0.0f, up)
        Mat4.set(sky, 0.62f, 0.66f, 0.78f)
        Mat4.set(horizon, 0.42f, 0.4f, 0.48f)
        Mat4.set(ground, 0.12f, 0.11f, 0.13f)
        view.direction(-0.4f, 0.8f, 0.45f, sunDir)
        Mat4.normalize(sunDir)
        sun = 0.35f
        itemTurn.identity().rotate(-30.0f, 0.0f, 1.0f, 0.0f).rotate(165.0f, 1.0f, 0.0f, 0.0f)
        itemLights()
    }

    private fun defaults() {
        envFrame = Long.MIN_VALUE
        light[2] = 1.0f
        light[1] = 1.0f
        light[0] = 1.0f
        Mat4.set(up, 0.0f, 1.0f, 0.0f)
        Mat4.set(sky, 0.55f, 0.65f, 0.85f)
        Mat4.set(horizon, 0.7f, 0.78f, 0.9f)
        Mat4.set(ground, 0.2f, 0.18f, 0.16f)
        sun = 0.0f
    }

    private fun smooth(dt: Float) {
        if (!started) {
            System.arraycopy(target, 0, light, 0, 3)
            started = true
            return
        }
        if (dt <= 0.0f) return
        val k = 1.0f - Math.exp((-dt / 0.12f).toDouble()).toFloat()
        for (i in 0 until 3) {
            light[i] += (target[i] - light[i]) * k
        }
    }

    private fun environment(mc: Minecraft, e: Entity, pt: Float, pitch: Float, yaw: Float) {
        val w = mc.theWorld
        view.identity().rotate(pitch, 1.0f, 0.0f, 0.0f).rotate(yaw + 180.0f, 0.0f, 1.0f, 0.0f)
        view.direction(0.0f, 1.0f, 0.0f, up)
        FogCapture.color(horizon)
        val hasSky = !w.provider.getHasNoSky()
        if (hasSky) {
            skyColor(w, e, pt, sky)
        } else {
            System.arraycopy(horizon, 0, sky, 0, 3)
        }
        val skies = Core.instance!!.sky
        val k = skies?.reflectionColors(skyColors) ?: 0.0f
        if (k > 0.0f) {
            for (i in 0 until 3) {
                sky[i] += (skyColors[i] - sky[i]) * k
                horizon[i] += (skyColors[3 + i] - horizon[i]) * k * 0.6f
            }
        }
        for (i in 0 until 3) {
            ground[i] = horizon[i] * 0.28f + 0.035f
        }
        val angle = w.getCelestialAngle(pt) * Math.PI.toFloat() * 2.0f
        val sx = -MathHelper.sin(angle)
        val sy = MathHelper.cos(angle)
        view.direction(sx, sy, 0.0f, sunDir)
        Mat4.normalize(sunDir)
        val day = if (hasSky) MathHelper.clamp_float(sy * 2.5f + 0.25f, 0.0f, 1.0f) else 0.0f
        val rain = w.getRainStrength(pt)
        sunOpen = day * (1.0f - rain * 0.9f)
        sun = sunUnder(w, e)
    }

    private fun sunUnder(w: World, e: Entity): Float {
        if (sunOpen <= 0.0f) return 0.0f
        val skyLight = w.getLightFor(EnumSkyBlock.SKY, BlockPos(e.posX, e.posY + e.eyeHeight.toDouble(), e.posZ))
        return sunOpen * (skyLight.toFloat() / 15.0f)
    }

    fun apply(p: WeaponShader.Program) {
        p.set3f("uLight", light[0], light[1], light[2])
        p.set3f("uUp", up[0], up[1], up[2])
        p.set3f("uSunDir", sunDir[0], sunDir[1], sunDir[2])
        p.set1f("uSun", sun)
        p.set3f("uSky", sky[0], sky[1], sky[2])
        p.set3f("uHorizon", horizon[0], horizon[1], horizon[2])
        p.set3f("uGround", ground[0], ground[1], ground[2])
    }

    fun applyPixel(p: WeaponShader.Program) {
        p.set3f("uLight", light[0], light[1], light[2])
        p.set3f("uL0", item0[0], item0[1], item0[2])
        p.set3f("uL1", item1[0], item1[1], item1[2])
    }

    fun brightness(): Float = (light[0] + light[1] + light[2]) / 3.0f

    private companion object {
        var lightmapField: Field? = null
        var looked = false
        val L0 = unit(0.2f, 1.0f, -0.7f)
        val L1 = unit(-0.2f, 1.0f, 0.7f)
        const val SKY_MS = 500L
        val SKY_COLOR = FloatArray(3)
        var skyAt = 0L
        var skyWorld: World? = null
        var skyFlash = false

        fun unit(x: Float, y: Float, z: Float): FloatArray {
            val l = Math.sqrt((x * x + y * y + z * z).toDouble()).toFloat()
            return floatArrayOf(x / l, y / l, z / l)
        }

        fun lightColor(mc: Minecraft, combined: Int, out: FloatArray) {
            val sky = (combined shr 20) and 0xF
            val block = (combined shr 4) and 0xF
            val map = lightmap(mc.entityRenderer)
            if (map != null && map.size >= 256) {
                val c = map[sky * 16 + block]
                out[0] = ((c shr 16) and 0xFF).toFloat() / 255.0f
                out[1] = ((c shr 8) and 0xFF).toFloat() / 255.0f
                out[2] = (c and 0xFF).toFloat() / 255.0f
            } else {
                val v = Math.max(sky, block).toFloat() / 15.0f
                out[2] = 0.05f + 0.95f * v * v
                out[1] = out[2]
                out[0] = out[2]
            }
        }

        fun lightmap(r: EntityRenderer?): IntArray? {
            if (!looked) {
                looked = true
                try {
                    lightmapField = ReflectionHelper.findField(EntityRenderer::class.java, "lightmapColors", "field_78504_Q")
                } catch (_: RuntimeException) {
                    lightmapField = null
                    Core.LOG.warn("The lightmap could not be read; weapons are lit by the light level instead")
                }
            }
            val field = lightmapField ?: return null
            return try {
                field.get(r) as IntArray?
            } catch (_: IllegalAccessException) {
                null
            } catch (_: RuntimeException) {
                null
            }
        }

        fun skyColor(w: World, e: Entity, pt: Float, out: FloatArray) {
            val now = System.currentTimeMillis()
            val flash = w.getLastLightningBolt() > 0
            if (w !== skyWorld || now - skyAt >= SKY_MS || flash || skyFlash) {
                val s = w.getSkyColor(e, pt)
                SKY_COLOR[0] = s.xCoord.toFloat()
                SKY_COLOR[1] = s.yCoord.toFloat()
                SKY_COLOR[2] = s.zCoord.toFloat()
                skyAt = now
                skyWorld = w
                skyFlash = flash
            }
            System.arraycopy(SKY_COLOR, 0, out, 0, 3)
        }
    }
}
