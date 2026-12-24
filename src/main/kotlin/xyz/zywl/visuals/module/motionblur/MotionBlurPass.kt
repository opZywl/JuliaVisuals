/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.motionblur

import java.util.Locale
import kotlin.math.exp
import kotlin.math.sqrt
import net.minecraft.client.Minecraft
import net.minecraft.entity.Entity
import org.lwjgl.opengl.GL11
import xyz.zywl.visuals.core.GameClock
import xyz.zywl.visuals.gui.ZywlScreen
import xyz.zywl.visuals.render.GpuTimer
import xyz.zywl.visuals.render.OptiFineCompat
import xyz.zywl.visuals.render.post.PostChain
import xyz.zywl.visuals.render.post.PostFrame

internal class MotionBlurPass(private val module: MotionBlurModule) : PostChain.Pass {
    private val trails = TrailLayer()
    private val camera = CameraBlur()
    private var decidedFrame = -1L
    private var trailRuns = false
    private var cameraRuns = false
    private var trailPoint = PostChain.Point.BEFORE_HAND
    private var keep = 0.0f
    private var hold = false
    private var cameraScale = 0.0f
    private var lastView: Entity? = null
    private var lastPerspective = -1
    private var lastX = 0.0
    private var lastY = 0.0
    private var lastZ = 0.0
    private var haveOrigin = false
    private var lastRunNanos = 0L
    private var lastDecideNanos = 0L
    private var lastDecideGameNanos = 0L
    private var lastRunGameNanos = 0L
    private var trailReset = true
    private var cameraReset = true
    private var lastYaw = 0.0f
    private var lastPitch = 0.0f
    private var haveAngles = false
    private var turnAngle = 0.0f
    private var turnFactor = 0.0f
    private var lastDt = FRAME_60
    private var failure: String? = null
    private var lastKeep = 0.0f
    private val handTimer = GpuTimer()
    private val hudTimer = GpuTimer()
    private var cpuHand = 0.0f
    private var cpuHud = 0.0f
    private var frameMs = 16.666666f
    private var handUsedMs = 0L
    private var hudUsedMs = 0L
    private var lastGlError = 0
    private var resets = 0
    private var resetReason = "none"

    override fun name(): String = "motion_blur"

    override fun wants(at: PostChain.Point): Boolean {
        decide()
        return cameraRuns && at == PostChain.Point.BEFORE_HAND || trailRuns && at == trailPoint
    }

    private fun decide() {
        val frame = GameClock.frame()
        if (frame == decidedFrame) {
            return
        }
        decidedFrame = frame
        trailRuns = false
        cameraRuns = false
        val mc = Minecraft.getMinecraft()
        val view = mc.renderViewEntity
        val now = System.nanoTime()
        val realDt = if (lastDecideNanos == 0L) 0.0f else (now - lastDecideNanos).toFloat() / 1.0E9f
        lastDecideNanos = now
        val game = GameClock.nanos()
        val gameGap = if (lastDecideGameNanos == 0L) 0L else game - lastDecideGameNanos
        lastDecideGameNanos = game
        if (!module.isEnabled || mc.theWorld == null || view == null || !allowedHere(mc)) {
            trailReset = true
            cameraReset = true
            haveAngles = false
            return
        }
        if (gameGap > GAP_NANOS) {
            reset("a gap of " + gameGap / 1000000L + " ms")
        }
        val pt = GameClock.partialTicks()
        val x = view.lastTickPosX + (view.posX - view.lastTickPosX) * pt.toDouble()
        val y = view.lastTickPosY + (view.posY - view.lastTickPosY) * pt.toDouble()
        val z = view.lastTickPosZ + (view.posZ - view.lastTickPosZ) * pt.toDouble()
        val perspective = mc.gameSettings.thirdPersonView
        if (view !== lastView || perspective != lastPerspective) {
            reset(if (view !== lastView) "another camera entity" else "the F5 view changed")
            haveAngles = false
        } else if (haveOrigin && (x - lastX) * (x - lastX) + (y - lastY) * (y - lastY) + (z - lastZ) * (z - lastZ) > JUMP * JUMP) {
            reset("the camera jumped")
        }
        lastView = view
        lastPerspective = perspective
        lastX = x
        lastY = y
        lastZ = z
        haveOrigin = true
        val dt = GameClock.dt()
        val paused = GameClock.paused()
        if (dt > 0.0f) {
            lastDt = dt
        }
        if (realDt > 0.0f && realDt < 1.0f) {
            frameMs += (realDt * 1000.0f - frameMs) * 0.05f
        }
        val step = if (paused || dt <= 0.0f) lastDt else dt
        val turn = turnFactor(view, pt, dt, paused)
        val style = module.style.get()
        val independent = module.fpsIndependent.get()
        if (style.camera()) {
            val s = module.cameraStrength() / 100.0f
            val skip = cameraReset
            cameraReset = false
            val movement = if (view.ridingEntity != null) 0.0f else module.movement()
            val motion = camera.prepare(x, y, z, GameClock.seconds(), movement, skip, if (independent) CameraBlur.WINDOW else 0.0)
            if (s > 0.0f && motion) {
                cameraScale = if (independent) s * (1.0f / module.referenceHz()) / clamp(camera.span(), 5.0E-4f, 0.1f) else s
                cameraRuns = true
            }
        } else {
            camera.reset()
        }
        val s = module.trailStrength() / 100.0f
        if (style.trails() && s > 0.0f) {
            val tau = 0.3f * s * s * 60.0f / module.referenceHz()
            var k = if (independent) exp(-clamp(step, 5.0E-4f, 0.1f) / tau) else exp(-FRAME_60 / tau)
            if (module.onlyTurning.get()) {
                k *= turn
            }
            keep = k
            lastKeep = k
            if (k >= 0.004f) {
                hold = independent && !paused && dt <= 0.0f
                trailPoint = if (module.blurHand.get()) PostChain.Point.BEFORE_HUD else PostChain.Point.BEFORE_HAND
                trailRuns = true
            } else {
                trailReset = true
            }
        } else {
            trailReset = true
        }
    }

    private fun allowedHere(mc: Minecraft): Boolean {
        if (mc.gameSettings.anaglyph || OptiFineCompat.shadersActive() || PostChain.broken(this)) {
            return false
        }
        val third = mc.gameSettings.thirdPersonView != 0
        if (if (third) !module.thirdPerson.get() else !module.firstPerson.get()) {
            return false
        }
        val screen = mc.currentScreen
        return screen == null || screen is ZywlScreen || module.inMenus.get()
    }

    private fun turnFactor(view: Entity, pt: Float, dt: Float, paused: Boolean): Float {
        val yaw = view.prevRotationYaw + (view.rotationYaw - view.prevRotationYaw) * pt
        val pitch = view.prevRotationPitch + (view.rotationPitch - view.prevRotationPitch) * pt
        if (haveAngles) {
            val dy = wrap(yaw - lastYaw)
            val dp = pitch - lastPitch
            turnAngle += sqrt(dy * dy + dp * dp)
        } else {
            turnAngle = 0.0f
        }
        lastYaw = yaw
        lastPitch = pitch
        haveAngles = true
        if (dt > 0.0f && !paused) {
            val speed = turnAngle / dt
            turnAngle = 0.0f
            val target = clamp(speed / module.turnSpeed.getFloat(), 0.0f, 1.0f)
            turnFactor += (target - turnFactor) * (1.0f - exp(-dt / TURN_SMOOTH))
        }
        return turnFactor
    }

    override fun run(at: PostChain.Point, frame: PostFrame) {
        if (!module.debug.get()) {
            draw(at, frame)
            return
        }
        val hand = at == PostChain.Point.BEFORE_HAND
        val timer = if (hand) handTimer else hudTimer
        val start = System.nanoTime()
        timer.begin()
        draw(at, frame)
        timer.end()
        val ms = (System.nanoTime() - start).toFloat() / 1000000.0f
        if (hand) {
            cpuHand += (ms - cpuHand) * 0.1f
            handUsedMs = System.currentTimeMillis()
        } else {
            cpuHud += (ms - cpuHud) * 0.1f
            hudUsedMs = System.currentTimeMillis()
        }
        val error = GL11.glGetError()
        if (error != 0) {
            lastGlError = error
        }
    }

    fun debugLine(): String {
        val style = module.style.get()
        val sb = StringBuilder("Motion Blur · ").append(style.displayName()).append(" · ").append(Minecraft.getDebugFPS())
            .append(" FPS · ").append(String.format(Locale.ROOT, "%.2f ms", frameMs))
        if (style.trails()) {
            sb.append(String.format(Locale.ROOT, " · keep %.2f · %s", lastKeep, historyName("16-bit", "no history")))
        }
        val hand = if (PostChain.handHooked()) "hand hook" else "hand event"
        if (cameraRuns || trailRuns) {
            sb.append(" · ")
            if (cameraRuns) {
                sb.append("camera ").append(hand)
            }
            if (trailRuns) {
                sb.append(if (cameraRuns) ", trails " else "trails ")
                    .append(if (trailPoint == PostChain.Point.BEFORE_HUD) (if (PostChain.hudHooked()) "HUD hook" else "HUD event") else hand)
            }
        } else {
            sb.append(" · idle")
        }
        val now = System.currentTimeMillis()
        val handNow = now - handUsedMs < RECENT_MS
        val hudNow = now - hudUsedMs < RECENT_MS
        val gpu = (if (handNow) handTimer.millis() else 0.0f) + (if (hudNow) hudTimer.millis() else 0.0f)
        if (gpu > 0.0f) {
            sb.append(String.format(Locale.ROOT, " · %.3f ms GPU", gpu))
        } else {
            sb.append(String.format(Locale.ROOT, " · %.3f ms CPU", (if (handNow) cpuHand else 0.0f) + (if (hudNow) cpuHud else 0.0f)))
        }
        if (lastGlError != 0) {
            sb.append(" · GL error ").append(lastGlError)
        }
        if (failure != null) {
            sb.append(" · off: ").append(failure)
        }
        return sb.toString()
    }

    private fun historyName(high: String, none: String): String =
        if (trails.allocated()) (if (trails.high()) high else "8-bit") else none

    private fun draw(at: PostChain.Point, frame: PostFrame) {
        if (cameraRuns && at == PostChain.Point.BEFORE_HAND) {
            camera.run(frame, cameraScale, module.maxLength(), module.quality(), module.naturalLight.get())
            frame.frameWritten()
        }
        if (trailRuns && at == trailPoint) {
            val game = GameClock.nanos()
            if (lastRunGameNanos != 0L && game - lastRunGameNanos > GAP_NANOS) {
                reset("a gap of " + (game - lastRunGameNanos) / 1000000L + " ms without trails")
            }
            lastRunGameNanos = game
            lastRunNanos = System.nanoTime()
            if (trailReset) {
                trailReset = false
                resets++
                trails.reset()
            }
            trails.run(
                frame,
                keep,
                module.trailLook.get() == MotionBlurModule.TrailLook.PHOSPHOR,
                module.naturalLight.get(),
                module.precision.get() != MotionBlurModule.Precision.STANDARD,
                hold,
            )
        }
    }

    fun reset() {
        reset("asked")
    }

    private fun reset(why: String) {
        trailReset = true
        cameraReset = true
        resetReason = why
    }

    fun resetsForTest(): String = "$resets resets, last: $resetReason"

    override fun failed(why: String) {
        failure = why
    }

    override fun release() {
        trails.release()
        trailReset = true
        cameraReset = true
    }

    fun releaseIfIdle() {
        if (trails.allocated() && System.nanoTime() - lastRunNanos > IDLE_RELEASE_NANOS) {
            trails.release()
            trailReset = true
        }
    }

    fun failure(): String? = failure

    fun highRefused(): Boolean = trails.highRefused()

    fun high(): Boolean = trails.high()

    fun stateForTest(): String {
        val what = when {
            cameraRuns && trailRuns -> "camera + trails"
            cameraRuns -> "camera"
            trailRuns -> "trails"
            else -> null
        }
        val state = if (what == null) {
            "off"
        } else {
            "runs ($what) " + if (trailRuns && trailPoint == PostChain.Point.BEFORE_HUD) "before the HUD" else "before the hand"
        }
        return state + String.format(
            Locale.ROOT,
            ", keep %.3f, hold %s, turn %.2f, camera scale %.2f over %.1f ms, history %s%s",
            lastKeep,
            hold,
            turnFactor,
            cameraScale,
            camera.span() * 1000.0f,
            historyName("16-bit float", "none"),
            if (failure == null) "" else ", failed: $failure",
        )
    }

    fun allocatedForTest(): Boolean = trails.allocated()

    fun cameraForTest(): CameraBlur = camera

    private companion object {
        private const val TURN_SMOOTH = 0.06f
        private const val GAP_NANOS = 250000000L
        private const val JUMP = 4.0
        private const val FRAME_60 = 0.016666668f
        private const val RECENT_MS = 500L
        private const val IDLE_RELEASE_NANOS = 3000000000L

        private fun wrap(degrees: Float): Float {
            var d = degrees % 360.0f
            if (d >= 180.0f) {
                d -= 360.0f
            } else if (d < -180.0f) {
                d += 360.0f
            }
            return d
        }

        private fun clamp(v: Float, lo: Float, hi: Float): Float = if (v < lo) lo else if (v > hi) hi else v
    }
}
