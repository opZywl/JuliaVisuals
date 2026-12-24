/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.misc

import net.minecraft.client.Minecraft
import net.minecraft.client.renderer.EntityRenderer
import net.minecraft.client.renderer.entity.layers.LayerArmorBase
import net.minecraft.client.renderer.entity.layers.LayerCustomHead
import net.minecraft.entity.EntityLivingBase
import net.minecraft.entity.player.EntityPlayer
import net.minecraft.util.BlockPos
import net.minecraft.world.World
import net.minecraft.world.biome.BiomeGenBase
import xyz.zywl.visuals.compat.ReflectionHelper
import xyz.zywl.visuals.core.Core
import xyz.zywl.visuals.core.GameClock
import xyz.zywl.visuals.mixin.AccessorEntityRenderer
import xyz.zywl.visuals.module.ui.UiHooks

/** Render-only bridge for the client's environment, armor layers and camera. */
object MiscHooks {
    @JvmField internal var module: MiscModule? = null
    @JvmField internal var lastTilt = Float.NaN
    @JvmField internal var fullbrightBroken = false
    @JvmField internal var timeBroken = false
    @JvmField internal var weatherBroken = false

    private var real = false
    private var lastFrame = 0L

    private fun broke(what: String, failure: Throwable) {
        Core.LOG.warn("Misc: {} failed and is off until the game restarts", *arrayOf<Any>(what, failure))
    }

    @JvmStatic
    fun frame(mc: Minecraft?, partialTicks: Float) {
        val m = module
        val now = GameClock.nanos()
        val dt = if (lastFrame == 0L) 0.0f else minOf(0.25f, (now - lastFrame).toFloat() / 1.0e9f)
        lastFrame = now
        if (m == null) return

        if (!fullbrightBroken) {
            try {
                m.fullbright.frame(dt)
            } catch (failure: RuntimeException) {
                fullbrightBroken = true
                broke("Fullbright", failure)
            }
        }

        val previous = real
        real = true
        try {
            if (!timeBroken) {
                try {
                    m.timeChanger.frame(mc!!, partialTicks)
                } catch (failure: RuntimeException) {
                    timeBroken = true
                    broke("The Time Changer", failure)
                }
            }
            if (!weatherBroken) {
                try {
                    m.weatherChanger.frame(mc!!, partialTicks, dt)
                } catch (failure: RuntimeException) {
                    weatherBroken = true
                    broke("The Weather Changer", failure)
                }
            }
        } finally {
            real = previous
        }
    }

    @JvmStatic
    fun real(read: Runnable?) {
        val previous = real
        real = true
        try {
            read!!.run()
        } finally {
            real = previous
        }
    }

    @JvmStatic
    fun lightmapStart(renderer: EntityRenderer?) {
        val m = module ?: return
        if (fullbrightBroken) return
        try {
            val accessor = AccessorEntityRenderer.of(renderer)
            if (m.fullbright.lightmapStart(accessor?.fvLightmapUpdateNeeded) && accessor != null) {
                accessor.fvLightmapUpdateNeeded = true
            }
        } catch (failure: LinkageError) {
            fullbrightBroken = true
            broke("Fullbright", failure)
        } catch (failure: RuntimeException) {
            fullbrightBroken = true
            broke("Fullbright", failure)
        }
    }

    @JvmStatic
    fun gamma(value: Float): Float {
        val m = module ?: return value
        if (fullbrightBroken) return value
        return try {
            m.fullbright.gammaRead(value)
        } catch (failure: RuntimeException) {
            fullbrightBroken = true
            broke("Fullbright", failure)
            value
        }
    }

    @JvmStatic
    fun lightmapEnd() {
        val m = module ?: return
        try {
            m.fullbright.lightmapEnd()
        } catch (failure: RuntimeException) {
            fullbrightBroken = true
            broke("Fullbright", failure)
        }
    }

    @JvmStatic
    fun celestialAngle(world: World?): Float {
        val m = module ?: return Float.NaN
        if (real || timeBroken) return Float.NaN
        real = true
        return try {
            m.timeChanger.angle(world)
        } catch (failure: RuntimeException) {
            timeBroken = true
            broke("The Time Changer", failure)
            Float.NaN
        } finally {
            real = false
        }
    }

    @JvmStatic
    fun rain(world: World?): Float {
        val m = module ?: return Float.NaN
        if (real || weatherBroken) return Float.NaN
        return try {
            m.weatherChanger.rain(world)
        } catch (failure: RuntimeException) {
            weatherBroken = true
            broke("The Weather Changer", failure)
            Float.NaN
        }
    }

    @JvmStatic
    fun thunder(world: World?): Float {
        val m = module ?: return Float.NaN
        if (real || weatherBroken) return Float.NaN
        return try {
            m.weatherChanger.thunder(world)
        } catch (failure: RuntimeException) {
            weatherBroken = true
            broke("The Weather Changer", failure)
            Float.NaN
        }
    }

    @JvmStatic
    fun temperature(biome: BiomeGenBase?, pos: BlockPos?): Float {
        val m = module
        if (m != null && !weatherBroken) {
            try {
                return m.weatherChanger.temperature(biome, pos)
            } catch (failure: RuntimeException) {
                weatherBroken = true
                broke("The Weather Changer", failure)
            }
        }
        return biome!!.getFloatTemperature(pos)
    }

    @JvmStatic
    fun hideArmor(entity: EntityLivingBase?, armorSlot: Int): Boolean {
        val m = module ?: return false
        if (!m.isEnabled || entity !is EntityPlayer || armorSlot !in 1..4) return false
        return m.hidden(4 - armorSlot, entity === Minecraft.getMinecraft().thePlayer)
    }

    @JvmStatic
    fun hideHead(entity: EntityLivingBase?): Boolean {
        val m = module ?: return false
        return m.heads.get() && hideArmor(entity, 4)
    }

    @JvmStatic
    fun hurtShake(tilt: Float): Float {
        val m = module
        val result = if (m == null || !m.hurtActive()) tilt else tilt * m.hurtShake.getFloat() / 100.0f
        lastTilt = result
        return result
    }

    @JvmStatic
    @JvmName("armorHooked")
    internal fun armorHooked(): Boolean =
        UiHooks.installed("hideArmor", LayerArmorBase::class.java) &&
            UiHooks.installed("hideHead", LayerCustomHead::class.java)

    @JvmStatic
    @JvmName("hurtHooked")
    internal fun hurtHooked(): Boolean =
        UiHooks.installed("hurtShake", EntityRenderer::class.java)

    @JvmStatic
    @JvmName("lightmapColor")
    internal fun lightmapColor(index: Int): Int {
        return try {
            val field = ReflectionHelper.findField(EntityRenderer::class.java, "lightmapColors", "field_78504_Q")
            (field.get(Minecraft.getMinecraft().entityRenderer) as IntArray)[index]
        } catch (_: Exception) {
            -1
        } catch (_: LinkageError) {
            -1
        }
    }
}
