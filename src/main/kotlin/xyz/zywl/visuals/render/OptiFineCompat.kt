/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.render

import java.lang.reflect.Field
import java.lang.reflect.Method
import net.minecraft.world.World

object OptiFineCompat {
    private const val CACHE_MS = 1000L
    private val SHADER_CLASSES = arrayOf("net.optifine.shaders.Shaders", "shadersmod.client.Shaders")
    private val SKY_CLASSES = arrayOf("net.optifine.CustomSky", "CustomSky")
    private var looked = false
    private var shaderPackLoaded: Field? = null
    private var hasSkyLayers: Method? = null
    private var shadersCheckedAt = 0L
    private var shadersOn = false
    private var skyCheckedAt = 0L
    private var customSkyOn = false
    private var forcedShaders: Boolean? = null

    @JvmStatic
    fun shadersForTest(on: Boolean?) {
        forcedShaders = on
    }

    private fun lookUp() {
        if (looked) {
            return
        }
        looked = true
        for (name in SHADER_CLASSES) {
            try {
                val f = Class.forName(name).getDeclaredField("shaderPackLoaded")
                f.isAccessible = true
                shaderPackLoaded = f
                break
            } catch (ignored: Throwable) {
            }
        }
        for (name in SKY_CLASSES) {
            try {
                val m = Class.forName(name).getDeclaredMethod("hasSkyLayers", World::class.java)
                m.isAccessible = true
                hasSkyLayers = m
                break
            } catch (ignored: Throwable) {
            }
        }
    }

    @JvmStatic
    fun shadersActive(): Boolean {
        forcedShaders?.let { return it }
        val now = System.currentTimeMillis()
        if (now - shadersCheckedAt < CACHE_MS) {
            return shadersOn
        }
        shadersCheckedAt = now
        lookUp()
        shadersOn = try {
            shaderPackLoaded?.getBoolean(null) == true
        } catch (e: Throwable) {
            false
        }
        return shadersOn
    }

    @JvmStatic
    fun customSkyActive(world: World?): Boolean {
        val now = System.currentTimeMillis()
        if (now - skyCheckedAt < CACHE_MS) {
            return customSkyOn
        }
        skyCheckedAt = now
        lookUp()
        customSkyOn = try {
            val m = hasSkyLayers
            m != null && world != null && m.invoke(null, world) == true
        } catch (e: Throwable) {
            false
        }
        return customSkyOn
    }
}
