/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.core

import net.minecraft.client.gui.GuiScreen
import net.minecraft.entity.Entity
import net.minecraft.entity.player.EntityPlayer
import xyz.zywl.visuals.compat.EntityViewRenderEvent
import xyz.zywl.visuals.compat.RenderGameOverlayEvent
import xyz.zywl.visuals.fx.pass.FxPasses
import xyz.zywl.visuals.hook.GlRecovery
import xyz.zywl.visuals.module.Module
import java.util.Collections

class ModuleManager {
    private val registered = ArrayList<Module>()
    private val reportedErrors = HashSet<String>()

    val modules: List<Module>
        get() = Collections.unmodifiableList(registered)

    fun register(module: Module?) {
        for (m in registered) {
            if (m.id == module!!.id) throw IllegalArgumentException("Duplicate module id ${module.id}")
        }
        registered.add(module!!)
    }

    fun get(id: String?): Module? {
        for (m in registered) {
            if (m.id == id) return m
        }
        for (m in registered) {
            for (old in m.legacyIds) {
                if (old == id) return m
            }
        }
        return null
    }

    fun tick() {
        var i = 0
        while (i < registered.size) {
            val m = registered[i++]
            if (!m.isEnabled) continue
            try {
                m.onTick()
            } catch (e: LinkageError) {
                report(m, "tick", e)
            } catch (e: RuntimeException) {
                report(m, "tick", e)
            }
        }
    }

    fun renderWorld(partialTicks: Float, hudHidden: Boolean) {
        FxPasses.beginFrame()
        var i = 0
        while (i < registered.size) {
            val m = registered[i++]
            if (!m.isEnabled || hudHidden && !m.drawsWithHudHidden()) continue
            try {
                m.onPrepareWorld(partialTicks)
            } catch (e: LinkageError) {
                report(m, "prepare", e)
            } catch (e: RuntimeException) {
                report(m, "prepare", e)
            }
        }
        try {
            FxPasses.solid()
        } catch (e: LinkageError) {
            reportPasses("solid pass", e)
        } catch (e: RuntimeException) {
            reportPasses("solid pass", e)
        }
        i = 0
        while (i < registered.size) {
            val m = registered[i++]
            if (!m.isEnabled || hudHidden && !m.drawsWithHudHidden()) continue
            try {
                m.onRenderWorld(partialTicks)
            } catch (e: LinkageError) {
                report(m, "render", e)
            } catch (e: RuntimeException) {
                report(m, "render", e)
            }
        }
        try {
            FxPasses.translucentAndGlow()
        } catch (e: LinkageError) {
            reportPasses("translucent and glow passes", e)
        } catch (e: RuntimeException) {
            reportPasses("translucent and glow passes", e)
        }
    }

    private fun reportPasses(what: String, e: Throwable) {
        GlRecovery.afterFailure()
        if (reportedErrors.add("passes:$what:${e.javaClass.name}")) {
            Core.LOG.error("The shared {} failed (further identical errors are not logged)", what, e)
        }
    }

    fun renderHand(partialTicks: Float, renderPass: Int) {
        var i = 0
        while (i < registered.size) {
            val m = registered[i++]
            if (!m.isEnabled) continue
            try {
                m.onRenderHand(partialTicks, renderPass)
            } catch (e: LinkageError) {
                report(m, "hand", e)
            } catch (e: RuntimeException) {
                report(m, "hand", e)
            }
        }
    }

    fun afterHand(partialTicks: Float) {
        var i = 0
        while (i < registered.size) {
            val m = registered[i++]
            if (!m.isEnabled) continue
            try {
                m.onAfterHand(partialTicks)
            } catch (e: LinkageError) {
                report(m, "after hand", e)
            } catch (e: RuntimeException) {
                report(m, "after hand", e)
            }
        }
    }

    fun renderOverlay(partialTicks: Float) {
        var i = 0
        while (i < registered.size) {
            val m = registered[i++]
            if (!m.isEnabled) continue
            try {
                m.onRenderOverlay(partialTicks)
            } catch (e: LinkageError) {
                report(m, "overlay", e)
            } catch (e: RuntimeException) {
                report(m, "overlay", e)
            }
        }
    }

    fun overlayElement(type: RenderGameOverlayEvent.ElementType?, partialTicks: Float): Boolean {
        var i = 0
        while (i < registered.size) {
            val m = registered[i++]
            if (!m.isEnabled) continue
            try {
                if (m.onOverlayElement(type, partialTicks)) return true
            } catch (e: LinkageError) {
                report(m, "overlay $type", e)
            } catch (e: RuntimeException) {
                report(m, "overlay $type", e)
            }
        }
        return false
    }

    fun overlayElementPost(type: RenderGameOverlayEvent.ElementType?, partialTicks: Float) {
        var i = 0
        while (i < registered.size) {
            val m = registered[i++]
            if (!m.isEnabled) continue
            try {
                m.onOverlayElementPost(type, partialTicks)
            } catch (e: LinkageError) {
                report(m, "overlay post $type", e)
            } catch (e: RuntimeException) {
                report(m, "overlay post $type", e)
            }
        }
    }

    fun fogColors(event: EntityViewRenderEvent.FogColors?) {
        var i = 0
        while (i < registered.size) {
            val m = registered[i++]
            if (!m.isEnabled) continue
            try {
                m.onFogColors(event)
            } catch (e: LinkageError) {
                report(m, "fog", e)
            } catch (e: RuntimeException) {
                report(m, "fog", e)
            }
        }
    }

    fun renderFog(event: EntityViewRenderEvent.RenderFogEvent?) {
        var i = 0
        while (i < registered.size) {
            val m = registered[i++]
            if (!m.isEnabled) continue
            try {
                m.onRenderFog(event)
            } catch (e: LinkageError) {
                report(m, "fog distance", e)
            } catch (e: RuntimeException) {
                report(m, "fog distance", e)
            }
        }
    }

    fun attack(attacker: EntityPlayer?, target: Entity?) {
        var i = 0
        while (i < registered.size) {
            val m = registered[i++]
            if (!m.isEnabled) continue
            try {
                m.onAttack(attacker, target)
            } catch (e: LinkageError) {
                report(m, "attack", e)
            } catch (e: RuntimeException) {
                report(m, "attack", e)
            }
        }
    }

    fun chat(text: String?) {
        var i = 0
        while (i < registered.size) {
            val m = registered[i++]
            if (!m.isEnabled) continue
            try {
                m.onChat(text)
            } catch (e: LinkageError) {
                report(m, "chat", e)
            } catch (e: RuntimeException) {
                report(m, "chat", e)
            }
        }
    }

    fun hidesPlayer(player: EntityPlayer?): Boolean {
        var i = 0
        while (i < registered.size) {
            val m = registered[i++]
            if (!m.isEnabled) continue
            try {
                if (m.hidesPlayer(player)) return true
            } catch (e: LinkageError) {
                report(m, "hide player", e)
            } catch (e: RuntimeException) {
                report(m, "hide player", e)
            }
        }
        return false
    }

    fun clientTick() {
        var i = 0
        while (i < registered.size) {
            val m = registered[i++]
            if (!m.isEnabled) continue
            try {
                m.onClientTick()
            } catch (e: LinkageError) {
                report(m, "client tick", e)
            } catch (e: RuntimeException) {
                report(m, "client tick", e)
            }
        }
    }

    fun renderHud(partialTicks: Float) {
        var i = 0
        while (i < registered.size) {
            val m = registered[i++]
            if (!m.isEnabled) continue
            try {
                m.onRenderHud(partialTicks)
            } catch (e: LinkageError) {
                report(m, "hud", e)
            } catch (e: RuntimeException) {
                report(m, "hud", e)
            }
        }
    }

    fun screenDrawn(screen: GuiScreen?) {
        var i = 0
        while (i < registered.size) {
            val m = registered[i++]
            if (!m.isEnabled) continue
            try {
                m.onScreenDrawn(screen)
            } catch (e: LinkageError) {
                report(m, "screen", e)
            } catch (e: RuntimeException) {
                report(m, "screen", e)
            }
        }
    }

    fun screenMouse(screen: GuiScreen?): Boolean {
        var i = 0
        while (i < registered.size) {
            val m = registered[i++]
            if (!m.isEnabled) continue
            try {
                if (m.onScreenMouse(screen)) return true
            } catch (e: LinkageError) {
                report(m, "mouse", e)
            } catch (e: RuntimeException) {
                report(m, "mouse", e)
            }
        }
        return false
    }

    fun screenKey(screen: GuiScreen?): Boolean {
        var i = 0
        while (i < registered.size) {
            val m = registered[i++]
            if (!m.isEnabled) continue
            try {
                if (m.onScreenKey(screen)) return true
            } catch (e: LinkageError) {
                report(m, "key", e)
            } catch (e: RuntimeException) {
                report(m, "key", e)
            }
        }
        return false
    }

    fun worldChanged() {
        var i = 0
        while (i < registered.size) {
            val m = registered[i++]
            try {
                m.onWorldChange()
            } catch (e: LinkageError) {
                report(m, "world change", e)
            } catch (e: RuntimeException) {
                report(m, "world change", e)
            }
        }
    }

    private fun report(m: Module, hook: String, e: Throwable) {
        GlRecovery.afterFailure()
        if (reportedErrors.add("${m.id}:$hook:${e.javaClass.name}")) {
            Core.LOG.error("Module '{}' failed during {} (further identical errors are not logged)", m.name, hook, e)
        }
    }
}
