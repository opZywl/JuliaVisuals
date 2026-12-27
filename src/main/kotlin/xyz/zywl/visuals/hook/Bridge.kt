/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.hook

import net.minecraft.client.Minecraft
import net.minecraft.client.renderer.EntityRenderer
import xyz.zywl.visuals.core.Core
import xyz.zywl.visuals.core.EventHandler
import xyz.zywl.visuals.mixin.AccessorMinecraft
import xyz.zywl.visuals.module.misc.MiscHooks
import xyz.zywl.visuals.module.outline.OutlineHooks
import xyz.zywl.visuals.render.post.PostChain

object Bridge {
    @Volatile
    private var events: EventHandler? = null

    @Volatile
    private var active = false
    private var partialTicks = 0.0f
    private var inWorld = false

    @JvmStatic
    fun attach(handler: EventHandler?) {
        events = handler
    }

    @JvmStatic
    fun events(): EventHandler? = events

    @JvmStatic
    fun active(): Boolean = active && events != null && Core.instance != null

    internal fun setActive(on: Boolean) {
        active = on
    }

    @JvmStatic
    fun partialTicks(): Float = partialTicks

    @JvmStatic
    fun inWorldRender(): Boolean = inWorld

    internal fun frameStart() {
        val t = AccessorMinecraft.getFvTimer(Minecraft.getMinecraft())
        if (t != null) {
            partialTicks = t.renderPartialTicks
        }
        inWorld = false
        Install.sync()
        if (active()) {
            events?.onRenderTickStart(partialTicks)
        }
    }

    internal fun frameEnd() {
        inWorld = false
        OutlineHooks.end()
        WorldHooks.frameEnd()
        HudHooks.frameEnd()
        val mc = Minecraft.getMinecraft()
        if (active() && mc.currentScreen != null) {
            events?.onDrawScreen(mc.currentScreen)
        }
    }

    internal fun levelStart() {
        inWorld = true
        if (active()) {
            MiscHooks.lightmapStart(Minecraft.getMinecraft().entityRenderer)
        }
    }

    internal fun lightmapDone() {
        if (active()) {
            MiscHooks.lightmapEnd()
        }
    }

    internal fun levelEnd() {
        inWorld = false
    }

    internal fun hand() {
        val handler = events
        if (!active() || handler == null) {
            return
        }
        val mc = Minecraft.getMinecraft()
        val pass = if (mc.gameSettings.anaglyph) EntityRenderer.anaglyphField else 2
        handler.onRenderWorldLast(partialTicks)
        handler.onRenderWorldLastFinal()
        PostChain.beforeHandHook(pass)
        handler.onRenderHand(partialTicks, pass)
        CameraHooks.hurtApply()
    }

    internal fun beforeHud() {
        if (!active()) {
            return
        }
        PostChain.beforeHudHook(partialTicks)
        HudHooks.guiStart(partialTicks)
    }

    internal fun afterHud() {
        if (active()) {
            HudHooks.guiEnd(partialTicks)
        }
    }
}
