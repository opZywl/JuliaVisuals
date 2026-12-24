/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.ambience

import net.minecraft.util.Vec3
import xyz.zywl.visuals.core.Core

object AmbienceHooks {
    private var failed = false

    private fun module(): AmbienceModule? = Core.instance?.ambience

    @JvmStatic
    fun skyColor(sky: Vec3?): Vec3? {
        if (failed) {
            return sky
        }
        return try {
            val m = module()
            if (m == null) sky else m.tintSky(sky)
        } catch (t: Throwable) {
            fail(t)
            sky
        }
    }

    @JvmStatic
    fun cloudColor(clouds: Vec3?): Vec3? {
        if (failed) {
            return clouds
        }
        return try {
            val sky = Core.instance?.sky
            val c = if (sky == null) clouds else sky.tintClouds(clouds)
            val m = module()
            if (m == null) c else m.tintClouds(c)
        } catch (t: Throwable) {
            fail(t)
            clouds
        }
    }

    @JvmStatic
    fun afterSky(partialTicks: Float) {
        if (failed) {
            return
        }
        try {
            module()?.renderSkyPass(partialTicks)
        } catch (t: Throwable) {
            fail(t)
        }
    }

    private fun fail(t: Throwable) {
        if (!failed) {
            failed = true
            Core.LOG.error("Ambience's sky hooks failed and are switched off for this session", t)
        }
    }
}
