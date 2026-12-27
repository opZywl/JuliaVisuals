/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.hook

import xyz.zywl.visuals.core.Core
import xyz.zywl.visuals.module.outline.OutlineHooks

internal object Sections {
    private var failed = false
    private var tickOpen = false

    fun start(name: String?, parent: String?, grand: String?) {
        try {
            if ("gui" == name && "tick" == parent) {
                tickOpen = true
            }
            when {
                "gui" == parent && "gameRenderer" == grand -> HudHooks.sectionStart(name)
                "level" == parent -> when (name) {
                    "camera" -> {
                        WorldHooks.fogColors()
                        CameraHooks.hurtApply()
                    }
                    "sky" -> WorldHooks.skyStart()
                    "clouds" -> WorldHooks.cloudsStart()
                    "weather" -> WorldHooks.applyTemperature()
                    "outline" -> OutlineHooks.start()
                    "hand" -> Bridge.hand()
                    "center" -> Bridge.lightmapDone()
                }
                "gameRenderer" == parent -> when {
                    "level" == name -> {
                        WorldHooks.applyWeather()
                        Bridge.levelStart()
                    }
                    "gui" == name && "root" == grand -> Bridge.beforeHud()
                }
                "mouse" == name && "tick" == parent -> InputHooks.mouse()
                "gameRenderer" == name -> when (parent) {
                    "root" -> Bridge.frameStart()
                    "tick" -> {
                        if (!Host.forge()) {
                            Install.onKey()
                        }
                        WorldHooks.applyWeather()
                        WorldHooks.applyTemperature()
                    }
                }
            }
        } catch (t: Throwable) {
            fail(t)
        }
    }

    fun tickSectionClosed(name: String?) {
        if (Host.forge() || !tickOpen || "gui" == name) {
            return
        }
        tickOpen = false
        Install.onTick()
    }

    fun end(name: String?, parent: String?, grand: String?) {
        try {
            when {
                "gui" == parent && "gameRenderer" == grand -> HudHooks.sectionEnd(name)
                "level" == parent -> when (name) {
                    "camera", "hand" -> CameraHooks.hurtRestore()
                    "sky" -> WorldHooks.skyEnd()
                    "clouds" -> WorldHooks.cloudsEnd()
                    "weather" -> WorldHooks.restoreTemperature()
                    "outline" -> OutlineHooks.end()
                }
                "gameRenderer" == parent -> when {
                    "level" == name -> {
                        WorldHooks.restoreWeather()
                        Bridge.levelEnd()
                    }
                    "gui" == name && "root" == grand -> Bridge.afterHud()
                }
                "gameRenderer" == name -> when (parent) {
                    "root" -> Bridge.frameEnd()
                    "tick" -> {
                        WorldHooks.restoreWeather()
                        WorldHooks.restoreTemperature()
                    }
                }
            }
        } catch (t: Throwable) {
            fail(t)
        }
    }

    private fun fail(t: Throwable) {
        GlRecovery.afterFailure()
        if (!failed) {
            failed = true
            Core.LOG.error("Hooks: a frame hook threw; it is logged once and the frame goes on", t)
        }
    }
}
