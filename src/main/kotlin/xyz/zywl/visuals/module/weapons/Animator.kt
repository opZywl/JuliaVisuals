/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.weapons

internal class Animator {
    private val tmp = Pose()
    private val from = Pose()
    private val holdPos = FloatArray(3)
    private val holdRot = floatArrayOf(0.0f, 0.0f, 0.0f, 1.0f)
    private var draw: Clip? = null
    private var drawTime = 0.0f
    private var drawLength = 0.0f
    private var swing: Clip? = null
    private var swingTime = 0.0f
    private var swingLength = 0.0f
    private var swingFade = 0.0f
    private var fromFade = 0.0f
    private var hasFrom = false
    private var guard: Clip? = null
    private var guardWeight = 0.0f
    private var inspect: Clip? = null
    private var inspectTime = 0.0f
    private var inspectSpeed = 1.0f
    private var inspectWeight = 0.0f
    private var inspectCancelled = false
    private var leaving = -1.0f

    @JvmField
    var events: Events? = null

    fun drawing(): Boolean = draw != null

    fun swinging(): Boolean = swing != null && swingTime < swingLength

    fun inspecting(): Boolean = inspect != null && !inspectCancelled

    fun inspectClip(): Clip? = inspect

    fun inspectWeight(): Float = if (inspect == null) 0.0f else inspectWeight

    fun inspectProgress(): Float = inspect?.let { Math.min(1.0f, inspectTime / it.length) } ?: 0.0f

    fun setHold(pos: FloatArray, rot: FloatArray) {
        System.arraycopy(pos, 0, holdPos, 0, 3)
        System.arraycopy(rot, 0, holdRot, 0, 4)
    }

    fun startDraw(clip: Clip?, speed: Float) {
        draw = clip
        drawTime = 0.0f
        drawLength = if (clip == null) 0.0f else clip.length / Math.max(0.1f, speed)
        leaving = -1.0f
    }

    @Suppress("UNUSED_PARAMETER")
    fun startSwing(clip: Clip?, seconds: Float, current: Pose?) {
        if (swing != null && swingTime < swingLength + SWING_BLEND) {
            sampleSwing(from)
            hasFrom = true
            fromFade = 1.0f - Math.min(1.0f, Math.max(0.0f, swingTime - swingLength) / SWING_BLEND)
        } else {
            hasFrom = false
        }
        swing = clip
        swingTime = 0.0f
        swingLength = Math.max(0.05f, seconds)
        swingFade = 1.0f
    }

    fun setGuard(clip: Clip?) {
        guard = clip
    }

    fun startInspect(clip: Clip?, speed: Float) {
        inspect = clip
        inspectTime = 0.0f
        inspectSpeed = Math.max(0.1f, speed)
        inspectCancelled = false
        if (inspectWeight <= 0.0f) {
            inspectWeight = 0.001f
        }
    }

    fun cancelInspect() {
        if (inspect != null) {
            inspectCancelled = true
        }
    }

    fun leave() {
        if (leaving < 0.0f) {
            leaving = 0.0f
        }
    }

    fun left(): Boolean = leaving >= 1.0f

    fun leaveProgress(): Float = leaving

    fun reset() {
        draw = null
        swing = null
        inspect = null
        inspectWeight = 0.0f
        guardWeight = 0.0f
        hasFrom = false
        leaving = -1.0f
    }

    fun update(dt: Float, blocking: Boolean, swingsOverGuard: Boolean, out: Pose) {
        out.identity()
        val drawClip = draw
        if (drawClip != null) {
            val before = drawTime
            drawTime += dt
            val u = if (drawLength <= 0.0f) 1.0f else drawTime / drawLength
            fire(drawClip, before / Math.max(1.0E-4f, drawLength), u)
            if (u >= 1.0f) {
                draw = null
            } else {
                draw!!.sample(u, tmp, holdPos, holdRot)
                out.add(tmp, 1.0f)
            }
        }
        val target = if (blocking && guard != null) 1.0f else 0.0f
        guardWeight = if (target > guardWeight) {
            Math.min(1.0f, guardWeight + dt / GUARD_SECONDS)
        } else {
            Math.max(0.0f, guardWeight - dt / 0.12f)
        }
        val guardClip = guard
        if (guardWeight > 0.0f && guardClip != null) {
            guardClip.sample(1.0f, tmp, holdPos, holdRot)
            out.add(tmp, Clip.Ease.apply(6, guardWeight))
        }
        val swingClip = swing
        if (swingClip != null) {
            val before = swingTime
            swingTime += dt
            fire(swingClip, before / swingLength, swingTime / swingLength)
            val over = swingTime - swingLength
            swingFade = if (over <= 0.0f) 1.0f else Math.max(0.0f, 1.0f - over / SWING_BLEND)
            val w = swingFade * (if (guardWeight > 0.5f && !swingsOverGuard) 0.0f else 1.0f)
            if (w > 0.0f) {
                sampleSwing(tmp)
                out.add(tmp, w)
            }
            if (swingFade <= 0.0f) {
                swing = null
            }
        }
        if (hasFrom) {
            fromFade -= dt / SWING_BLEND
            if (fromFade <= 0.0f) {
                hasFrom = false
            } else {
                out.add(from, fromFade)
            }
        }
        val inspectClip = inspect
        if (inspectClip != null) {
            val before = inspectTime
            inspectTime += dt * inspectSpeed
            val u = inspectTime / inspectClip.length
            if (!inspectCancelled) {
                fire(inspectClip, before / inspectClip.length, u)
                inspectWeight = Math.min(1.0f, inspectWeight + dt / 0.15f)
            } else {
                inspectWeight -= dt / CANCEL_SECONDS
            }
            if (u >= 1.0f || inspectWeight <= 0.0f) {
                inspect = null
                inspectWeight = 0.0f
            } else {
                inspect!!.sample(u, tmp, holdPos, holdRot)
                out.add(tmp, Clip.Ease.apply(3, inspectWeight))
            }
        }
        if (leaving >= 0.0f) {
            leaving = Math.min(1.0f, leaving + dt / 0.1f)
            val k = leaving * leaving
            out.rPos[1] -= 0.55f * k
            out.rPos[0] += 0.08f * k
            val q = FloatArray(4)
            Mat4.axisAngle(-25.0f * k, 1.0f, 0.0f, 0.0f, q)
            Mat4.qmul(q, out.rRot, out.rRot)
        }
    }

    private fun sampleSwing(into: Pose) {
        val u = Math.min(1.0f, swingTime / swingLength)
        swing!!.sample(u, into, holdPos, holdRot)
    }

    private fun fire(c: Clip, from: Float, to: Float) {
        if (events == null || c.events.isEmpty()) return
        for (event in c.events) {
            if (!(event.t > from) || !(event.t <= to)) continue
            events!!.event(c, event)
        }
    }

    fun interface Events {
        fun event(clip: Clip, event: Clip.Event)
    }

    companion object {
        const val GUARD_SECONDS = 0.06f
        const val SWING_BLEND = 0.06f
        const val CANCEL_SECONDS = 0.09f
    }
}
