/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.render.post

import kotlin.math.min
import net.minecraft.client.Minecraft
import net.minecraft.client.renderer.EntityRenderer
import org.lwjgl.opengl.GL11
import xyz.zywl.visuals.asset.AssetSource
import xyz.zywl.visuals.core.Core
import xyz.zywl.visuals.module.ui.UiHooks

object PostChain {
    private const val ERROR_CHECKS = 3
    private const val DRAIN_ERRORS = 16
    private const val IDLE_RELEASE_MS = 3000L
    private val PASSES = ArrayList<Pass>()
    private val BROKEN = ArrayList<Pass>()
    private val FRAME = PostFrame()
    private var brokenFiles = -1
    private var lastRunMs = 0L
    private var errorChecks = 0
    private var partialTicks = 0.0f
    private var handHook: Boolean? = null
    private var hudHook: Boolean? = null
    private var afterHudHook: Boolean? = null

    @JvmStatic
    fun register(pass: Pass) {
        if (!PASSES.contains(pass)) {
            PASSES.add(pass)
        }
    }

    @JvmStatic
    fun handHooked(): Boolean =
        handHook ?: UiHooks.installed("beforeHand", EntityRenderer::class.java).also { handHook = it }

    @JvmStatic
    fun hudHooked(): Boolean =
        hudHook ?: UiHooks.installed("beforeHud", EntityRenderer::class.java).also { hudHook = it }

    @JvmStatic
    fun afterHudHooked(): Boolean =
        afterHudHook ?: UiHooks.installed("afterHud", EntityRenderer::class.java).also { afterHudHook = it }

    @JvmStatic
    fun beforeHandHook(pass: Int) {
        if (pass == 2) {
            run(Point.BEFORE_HAND)
        }
    }

    @JvmStatic
    fun beforeHandEvent() {
        if (!handHooked() && !Minecraft.getMinecraft().gameSettings.anaglyph) {
            run(Point.BEFORE_HAND)
        }
    }

    @JvmStatic
    fun beforeHudHook(partialTicks: Float) {
        afterHand(partialTicks)
        run(Point.BEFORE_HUD)
    }

    @JvmStatic
    fun beforeHudEvent(partialTicks: Float) {
        if (!hudHooked()) {
            afterHand(partialTicks)
            run(Point.BEFORE_HUD)
        }
    }

    @JvmStatic
    fun afterHudHook() {
        run(Point.AFTER_HUD)
    }

    @JvmStatic
    fun afterHudEvent() {
        if (!afterHudHooked()) {
            run(Point.AFTER_HUD)
        }
    }

    private fun afterHand(pt: Float) {
        val core = Core.instance
        if (Minecraft.getMinecraft().theWorld != null && core != null) {
            partialTicks = pt
            core.modules.afterHand(pt)
        }
    }

    @JvmStatic
    fun partialTicks(): Float = partialTicks

    private fun run(point: Point) {
        val mc = Minecraft.getMinecraft()
        if (mc.theWorld == null || PASSES.isEmpty()) {
            return
        }
        if (!AssetSource.ready()) {
            return
        }
        if (brokenFiles != AssetSource.generation()) {
            brokenFiles = AssetSource.generation()
            BROKEN.clear()
        }
        if (!wanted(point)) {
            return
        }
        lastRunMs = System.currentTimeMillis()
        mc.mcProfiler.startSection("julia_post")
        var begun = false
        val checkErrors = errorChecks < ERROR_CHECKS
        try {
            if (checkErrors) {
                var drained = 0
                while (drained < DRAIN_ERRORS && GL11.glGetError() != 0) {
                    drained++
                }
            }
            begun = FRAME.begin(mc, point)
            if (!begun) {
                return
            }
            var i = 0
            while (i < PASSES.size) {
                val p = PASSES[i++]
                if (BROKEN.contains(p) || !p.wants(point)) {
                    continue
                }
                mc.mcProfiler.startSection(p.name())
                try {
                    p.run(point, FRAME)
                    if (checkErrors) {
                        val error = GL11.glGetError()
                        if (error != 0) {
                            fail(p, point, "OpenGL error $error", null)
                        }
                    }
                } catch (e: LinkageError) {
                    fail(p, point, describe(e), e)
                } catch (e: RuntimeException) {
                    fail(p, point, describe(e), e)
                } finally {
                    FRAME.passDone()
                    mc.mcProfiler.endSection()
                }
            }
        } finally {
            if (begun) {
                FRAME.end()
                if (checkErrors) {
                    errorChecks++
                }
            }
            mc.mcProfiler.endSection()
        }
    }

    private fun wanted(point: Point): Boolean {
        var i = 0
        while (i < PASSES.size) {
            val p = PASSES[i++]
            if (!BROKEN.contains(p) && p.wants(point)) {
                return true
            }
        }
        return false
    }

    private fun describe(e: Throwable): String = e.javaClass.simpleName + (e.message?.let { ": $it" } ?: "")

    private fun fail(p: Pass, point: Point, why: String, e: Throwable?) {
        if (BROKEN.contains(p)) {
            return
        }
        BROKEN.add(p)
        if (e != null) {
            Core.LOG.error("{} failed at {} ({}) and is off until the game restarts", p.name(), point, why, e)
        } else {
            Core.LOG.error("{} failed at {} ({}) and is off until the game restarts", p.name(), point, why)
        }
        try {
            p.failed(why)
        } catch (ignored: RuntimeException) {
        }
        try {
            p.release()
        } catch (ignored: LinkageError) {
        } catch (ignored: RuntimeException) {
        }
    }

    @JvmStatic
    fun broken(pass: Pass): Boolean = BROKEN.contains(pass)

    @JvmStatic
    fun repairForTest(pass: Pass) {
        BROKEN.remove(pass)
    }

    @JvmStatic
    fun placeForTest(pass: Pass, index: Int) {
        PASSES.remove(pass)
        if (index >= 0) {
            PASSES.add(min(index, PASSES.size), pass)
        }
    }

    @JvmStatic
    fun tick() {
        if (FRAME.allocated() && System.currentTimeMillis() - lastRunMs > IDLE_RELEASE_MS) {
            FRAME.release()
        }
    }

    @JvmStatic
    fun releaseShared() {
        FRAME.release()
    }

    @JvmStatic
    fun frame(): PostFrame = FRAME

    @JvmStatic
    fun lastRunMs(): Long = lastRunMs

    @JvmStatic
    fun hooksSummary(): String {
        val hand = if (handHooked()) "hand hook" else "hand event"
        val hud = if (hudHooked()) "HUD hook" else "HUD event"
        val afterHud = if (afterHudHooked()) "after-HUD hook" else "after-HUD event"
        return "$hand, $hud, $afterHud"
    }

    enum class Point {
        BEFORE_HAND,
        BEFORE_HUD,
        AFTER_HUD,
    }

    interface Pass {
        fun name(): String

        fun wants(at: Point): Boolean

        fun run(at: Point, frame: PostFrame)

        fun failed(why: String)

        fun release()
    }
}
