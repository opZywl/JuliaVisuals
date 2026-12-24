/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.misc

import java.util.Locale
import net.minecraft.client.Minecraft
import net.minecraft.client.renderer.GlStateManager
import net.minecraft.client.renderer.OpenGlHelper
import org.lwjgl.opengl.GL11
import xyz.zywl.visuals.core.ClientClock
import xyz.zywl.visuals.core.GameClock
import xyz.zywl.visuals.gui.GuiColors
import xyz.zywl.visuals.render.GlSave
import xyz.zywl.visuals.render.GlTarget
import xyz.zywl.visuals.render.GpuTimer
import xyz.zywl.visuals.render.post.PostChain
import xyz.zywl.visuals.render.post.PostFrame

internal class Saturation(private val misc: MiscModule) : PostChain.Pass {
    private var sat = 1.0f
    private var con = 1.0f
    private var vib = 0.0f
    private var amount = 0.0f
    private var updatedFrame = -1L
    private var lastUpdateNanos = 0L
    private var dimension = Int.MIN_VALUE
    private var dimensionBlendUntilMs = 0L
    private var active = false
    private var point = PostChain.Point.BEFORE_HUD
    private var before: GlTarget? = null
    private var after: GlTarget? = null
    private var previewWantedUntil = 0L
    private var lastCaptureMs = 0L
    private var captureDue = false
    private var captured = false
    private var captures = 0
    private var failure: String? = null
    private val copyTimer = GpuTimer()
    private val gradeTimer = GpuTimer()

    override fun name(): String = "saturation"

    private fun update() {
        val frame = GameClock.frame()
        if (frame == updatedFrame) {
            return
        }
        updatedFrame = frame
        val mc = Minecraft.getMinecraft()
        val now = ClientClock.nanos()
        val clientDt = if (lastUpdateNanos == 0L) 0.0f else Math.min(0.5f, (now - lastUpdateNanos).toFloat() / 1.0E9f)
        lastUpdateNanos = now
        val dt = if (GameClock.paused()) clientDt else GameClock.dt()
        val nowMs = ClientClock.millis()
        val dim = misc.dimensionIndex(mc)
        if (dim != dimension) {
            if (dimension != Int.MIN_VALUE) {
                dimensionBlendUntilMs = nowMs + 1200L
            }
            dimension = dim
        }
        misc.followDimension(mc, dim)
        val on = misc.isEnabled && misc.satOn.get() && allowedHere(mc)
        val target = misc.satValues(dim)
        val tau = if (nowMs < dimensionBlendUntilMs) 0.33333334f else misc.satTransition.getFloat() / 3.0f
        val k = if (tau <= 1.0E-4f) 1.0f else 1.0f - Math.exp((-dt / tau).toDouble()).toFloat()
        sat += (target[0] - sat) * k
        con += (target[1] - con) * k
        vib += (target[2] - vib) * k
        val f = if (on) 1.0f else 0.0f
        amount += (f - amount) * k
        if (Math.abs(target[0] - sat) < 5.0E-4f) {
            sat = target[0]
        }
        if (Math.abs(target[1] - con) < 5.0E-4f) {
            con = target[1]
        }
        if (Math.abs(target[2] - vib) < 5.0E-4f) {
            vib = target[2]
        }
        if (Math.abs(f - amount) < 0.001f) {
            amount = f
        }
        val neutral = sat == 1.0f && con == 1.0f && vib == 0.0f
        active = amount > 0.0f && !neutral && allowedHere(mc) && failure == null
        val hud = misc.satApplyTo.get() == MiscModule.ApplyTo.WORLD_AND_HUD
        val hudDrawn = !mc.gameSettings.hideGUI || mc.currentScreen != null
        point = if (hud && hudDrawn) PostChain.Point.AFTER_HUD else PostChain.Point.BEFORE_HUD
        pointForTest?.let { point = it }
        captureDue = nowMs < previewWantedUntil && nowMs - lastCaptureMs >= CAPTURE_MS && allowedHere(mc)
    }

    override fun wants(at: PostChain.Point): Boolean {
        update()
        return active && at == point || captureDue && at == PostChain.Point.BEFORE_HUD
    }

    override fun run(at: PostChain.Point, frame: PostFrame) {
        if (captureDue && at == PostChain.Point.BEFORE_HUD) {
            capture(frame)
        }
        if (active && at == point) {
            if (timingForTest) {
                GL11.glFinish()
                copyTimer.begin()
            }
            val source = frame.color()
            if (timingForTest) {
                copyTimer.end()
                gradeTimer.begin()
            }
            frame.bindTarget()
            SaturationShader.grade(source, frame.width(), frame.height(), sat, con, vib, amount, true)
            if (timingForTest) {
                gradeTimer.end()
            }
        }
    }

    fun timesForTest(): String =
        String.format(Locale.ROOT, "copy %.3f ms, grade %.3f ms", copyTimer.millis(), gradeTimer.millis())

    fun resetTimesForTest() {
        copyTimer.reset()
        gradeTimer.reset()
    }

    private fun capture(frame: PostFrame) {
        val w = PREVIEW_W
        val h = Math.max(1, Math.round((PREVIEW_W * frame.height()).toFloat() / Math.max(1, frame.width()).toFloat()))
        val saved = before
        if (saved == null || saved.width != w || saved.height != h) {
            GlTarget.delete(before)
            before = GlTarget.create(w, h, 32856, 6408, true, false)
            if (before == null) {
                throw IllegalStateException("the preview's framebuffer is incomplete")
            }
        }
        val source = frame.color()
        before!!.bind()
        SaturationShader.downscale(source, frame.width(), frame.height(), w, h)
        frame.bindTarget()
        captureDue = false
        captured = true
        ++captures
        lastCaptureMs = ClientClock.millis()
    }

    fun previewShown() {
        previewWantedUntil = ClientClock.millis() + 300L
    }

    fun beforeTexture(): Int = if (captured) before?.texture ?: 0 else 0

    fun beforeWidth(): Int = before?.width ?: PREVIEW_W

    fun beforeHeight(): Int = before?.height ?: 270

    fun renderAfter(source: Int, w: Int, h: Int, saturation: Float, contrast: Float, vibrance: Float): Int {
        if (source <= 0 || failure != null) {
            return 0
        }
        val save = GlSave().save()
        try {
            val saved = after
            if (saved == null || saved.width != w || saved.height != h) {
                GlTarget.delete(after)
                after = GlTarget.create(w, h, 32856, 6408, true, false)
                if (after == null) {
                    return 0
                }
            }
            after!!.bind()
            GlStateManager.disableBlend()
            GlStateManager.disableDepth()
            GlStateManager.disableAlpha()
            GlStateManager.disableCull()
            GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit)
            SaturationShader.grade(source, w, h, saturation, contrast, vibrance, 1.0f, false)
            return after!!.texture
        } catch (e: LinkageError) {
            recordPreviewFailure(e)
            return 0
        } catch (e: RuntimeException) {
            recordPreviewFailure(e)
            return 0
        } finally {
            save.restore()
        }
    }

    private fun recordPreviewFailure(e: Throwable) {
        val message = e.message
        failed(e.javaClass.simpleName + if (message == null) "" else ": " + message)
    }

    override fun failed(why: String) {
        failure = why
    }

    fun failure(): String? = failure

    override fun release() {
        GlTarget.delete(before)
        GlTarget.delete(after)
        before = null
        after = null
        captured = false
    }

    fun stateForTest(): String {
        val status = when {
            !active -> "off"
            point == PostChain.Point.AFTER_HUD -> "grades after the HUD"
            else -> "grades before the HUD"
        }
        val failureSuffix = failure?.let { ", failed: " + it } ?: ""
        return String.format(
            Locale.ROOT, "%s: saturation %.2f contrast %.2f vibrance %.2f, amount %.2f, %d pictures%s",
            status, sat, con, vib, amount, captures, failureSuffix
        )
    }

    fun blendedForTest(): FloatArray = floatArrayOf(sat, con, vib, amount)

    companion object {
        const val PREVIEW_W = 480
        private const val CAPTURE_MS = 100L
        @JvmField var timingForTest = false
        @JvmField var pointForTest: PostChain.Point? = null

        @JvmStatic
        fun allowedHere(mc: Minecraft): Boolean =
            !mc.gameSettings.anaglyph && OpenGlHelper.shadersSupported && !GuiColors.isOpen()
    }
}
