/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.weapons

import java.util.Random

internal class EyeMotion {
    @JvmField var yaw = 0.0f
    @JvmField var pitch = 0.0f
    private var yawVel = 0.0f
    private var pitchVel = 0.0f
    @JvmField var lids = 1.0f
    private var open = 1.0f
    private var openTarget = 1.0f
    private var mode = FOLLOW
    private var modeT = 0.0f
    private var blinkIn = 2.5f
    private var blinkT = -1.0f
    private var again = false
    private var glanceIn = 3.0f
    private var glanceLeft = 0.0f
    private var glanceYaw = 0.0f
    private var glancePitch = 0.0f
    private var glanceHolder = false
    @JvmField val pixel = floatArrayOf(0.0f, 0.0f, 0.0f, 1.0f)
    private var pxStepT = 0.0f
    private var pxFrameT = 0.0f
    private var fresh = true
    private var snapFrame = false
    private val random = Random()

    fun reset() {
        fresh = true
        lids = 1.0f
        openTarget = 1.0f
        open = 1.0f
        mode = FOLLOW
        blinkT = -1.0f
        glanceLeft = 0.0f
        snapFrame = true
    }

    fun event(what: String?) {
        when (what) {
            "shut" -> {
                openTarget = 0.0f
                open = 0.0f
                blinkT = -1.0f
                snapFrame = true
            }
            "open" -> openTarget = 1.0f
            "blink" -> {
                blinkT = 0.0f
                again = false
            }
            "me" -> {
                mode = HOLDER
                glanceLeft = 0.0f
            }
            "around" -> {
                mode = AROUND
                modeT = 0.0f
                glanceLeft = 0.0f
            }
            "forward" -> mode = FOLLOW
        }
    }

    fun update(elapsed: Float, look: FloatArray, holder: FloatArray?, glances: Boolean, pixels: IntArray?) {
        val dt = Math.max(0.0f, Math.min(elapsed, 0.1f))
        val base = if (mode == FOLLOW || holder == null) look else holder
        var ty = yawOf(base)
        var tp = pitchOf(base)
        if (mode == AROUND) {
            modeT += dt
            val k = (modeT / AROUND_EACH).toInt()
            if (k >= AROUND_LOOKS.size) {
                mode = if (holder != null) HOLDER else FOLLOW
            } else {
                ty += AROUND_LOOKS[k][0]
                tp += AROUND_LOOKS[k][1]
            }
        }
        if (mode == FOLLOW && glances) {
            if (glanceLeft > 0.0f) {
                glanceLeft -= dt
            } else {
                glanceIn -= dt
                if (glanceIn <= 0.0f) {
                    glanceIn = 2.5f + random.nextFloat() * 4.5f
                    glanceLeft = 0.45f + random.nextFloat() * 0.6f
                    glanceHolder = holder != null && random.nextFloat() < 0.15f
                    glanceYaw = (25.0f + random.nextFloat() * 25.0f) * (if (random.nextBoolean()) 1.0f else -1.0f)
                    glancePitch = -6.0f + random.nextFloat() * 24.0f
                }
            }
            if (glanceLeft > 0.0f) {
                if (glanceHolder) {
                    ty = yawOf(holder!!)
                    tp = pitchOf(holder)
                } else {
                    ty += glanceYaw
                    tp += glancePitch
                }
            }
        } else {
            glanceLeft = 0.0f
        }
        tp = Math.max(-60.0f, Math.min(60.0f, tp))
        if (fresh) {
            yaw = ty
            pitch = tp
            pitchVel = 0.0f
            yawVel = 0.0f
        }
        ty += 360.0f * Math.round((yaw - ty) / 360.0f).toFloat()
        val n = Math.max(1, Math.ceil((dt / 0.008f).toDouble()).toInt())
        val h = dt / n.toFloat()
        for (i in 0 until n) {
            yawVel += (1156.0f * (ty - yaw) - 68.0f * yawVel) * h
            yaw += yawVel * h
            pitchVel += (1156.0f * (tp - pitch) - 68.0f * pitchVel) * h
            pitch += pitchVel * h
        }
        if (Math.abs(yaw) > 540.0f) {
            yaw -= 360.0f * Math.round(yaw / 360.0f).toFloat()
        }
        open = if (openTarget > open) Math.min(openTarget, open + dt / 0.3f) else openTarget
        var blink = 1.0f
        if (blinkT >= 0.0f) {
            blinkT += dt
            blink = when {
                blinkT < CLOSING -> 1.0f - blinkT / CLOSING
                blinkT < 0.1f -> 0.0f
                else -> Math.min(1.0f, (blinkT - CLOSING - SHUT) / OPENING)
            }
            if (blinkT >= 0.22f) {
                blinkT = if (again) 0.0f else -1.0f
                again = false
            }
        } else if (open > 0.99f) {
            blinkIn -= dt
            if (blinkIn <= 0.0f) {
                blinkIn = 2.5f + random.nextFloat() * 4.0f
                blinkT = 0.0f
                again = random.nextFloat() < 0.2f
            }
        }
        lids = Math.min(open, blink)
        if (pixels != null) {
            stepPixels(dt, pixels)
        }
        fresh = false
    }

    private fun stepPixels(dt: Float, pixels: IntArray) {
        val yr = Math.toRadians(yaw.toDouble()).toFloat().toDouble()
        val pr = Math.toRadians(pitch.toDouble()).toFloat().toDouble()
        val dx = (Math.sin(yr) * Math.cos(pr)).toFloat()
        val dy = Math.sin(pr).toFloat()
        val dz = (Math.cos(yr) * Math.cos(pr)).toFloat()
        val tx = Math.round(Math.max((-pixels[0]).toFloat(), Math.min(pixels[0].toFloat(), dx * 2.2f))).toFloat()
        val ty = Math.round(Math.max((-pixels[1]).toFloat(), Math.min(pixels[1].toFloat(), dy * 2.2f))).toFloat()
        val frame = Math.round((1.0f - lids) * pixels[2].toFloat()).toFloat()
        if (fresh || (if (pixel[3] > 0.0f) dz < -0.88f else dz > -0.82f)) {
            pixel[3] = if (dz < -0.85f) -1.0f else 1.0f
        }
        if (fresh) {
            pixel[0] = tx
            pixel[1] = ty
            pixel[2] = frame
            snapFrame = false
            return
        }
        if (snapFrame) {
            pixel[2] = frame
            snapFrame = false
        }
        pxStepT = Math.min(PX_STEP, pxStepT + dt)
        if (pxStepT >= PX_STEP && (pixel[0] != tx || pixel[1] != ty)) {
            if (pixel[0] != tx) {
                pixel[0] += Math.signum(tx - pixel[0])
            } else {
                pixel[1] += Math.signum(ty - pixel[1])
            }
            pxStepT = 0.0f
        }
        pxFrameT = Math.min(PX_FRAME, pxFrameT + dt)
        if (pxFrameT >= PX_FRAME && pixel[2] != frame) {
            pixel[2] += Math.signum(frame - pixel[2])
            pxFrameT = 0.0f
        }
    }

    fun poses(e: WeaponDef.Eye, parts: MutableMap<String, FloatArray>) {
        poses(e, yaw, pitch, lids, parts)
    }

    companion object {
        private const val FOLLOW = 0
        private const val HOLDER = 1
        private const val AROUND = 2
        private const val SPRING = 34.0f
        private const val CLOSING = 0.07f
        private const val SHUT = 0.03f
        private const val OPENING = 0.12f
        private const val PX_STEP = 0.045f
        private const val PX_FRAME = 0.05f
        private val AROUND_LOOKS = arrayOf(floatArrayOf(-42.0f, 6.0f), floatArrayOf(42.0f, 0.0f), floatArrayOf(0.0f, 26.0f))
        private const val AROUND_EACH = 0.42f

        @JvmStatic
        fun poses(e: WeaponDef.Eye, yaw: Float, pitch: Float, lids: Float, parts: MutableMap<String, FloatArray>) {
            put(parts, e.gem, yaw)
            put(parts, e.iris, -pitch)
            put(parts, e.pupil, -pitch)
            put(parts, e.upper, -pitch + e.close * (1.0f - lids))
            put(parts, e.lower, -pitch - e.close * (1.0f - lids))
        }

        private fun put(parts: MutableMap<String, FloatArray>, name: String?, angle: Float) {
            if (name == null) return
            val clip = parts[name]
            parts[name] = if (clip == null) floatArrayOf(angle, 0.0f, 1.0f, 1.0f)
            else floatArrayOf(clip[0] + angle, clip[1], clip[2], clip[3])
        }

        @JvmStatic
        fun still(e: WeaponDef.Eye, look: FloatArray, time: Double, seed: Int, parts: MutableMap<String, FloatArray>, px: FloatArray) {
            var yaw = yawOf(look)
            var pitch = pitchOf(look)
            val w = time / 3.5 + (seed and 0x3FF).toDouble() / 97.0
            val win = Math.floor(w).toLong()
            val f = w - win.toDouble()
            if (hash(win, seed) < 0.5f && f > 0.3 && f < 0.5) {
                yaw += (hash(win, seed + 7) - 0.5f) * 80.0f
                pitch += (hash(win, seed + 13) - 0.5f) * 30.0f
            }
            pitch = Math.max(-60.0f, Math.min(60.0f, pitch))
            val b = (time + (seed and 0xFF).toDouble() / 61.0) % 4.1
            val lids = when {
                b < CLOSING.toDouble() -> 1.0f - (b / CLOSING.toDouble()).toFloat()
                b < 0.1f.toDouble() -> 0.0f
                b < 0.22f.toDouble() -> ((b - CLOSING.toDouble() - SHUT.toDouble()) / OPENING.toDouble()).toFloat()
                else -> 1.0f
            }
            poses(e, yaw, pitch, lids, parts)
            val yr = Math.toRadians(yaw.toDouble()).toFloat().toDouble()
            val pr = Math.toRadians(pitch.toDouble()).toFloat().toDouble()
            val dx = (Math.sin(yr) * Math.cos(pr)).toFloat()
            val dy = Math.sin(pr).toFloat()
            val dz = (Math.cos(yr) * Math.cos(pr)).toFloat()
            px[0] = Math.round(Math.max((-e.pixels[0]).toFloat(), Math.min(e.pixels[0].toFloat(), dx * 2.2f))).toFloat()
            px[1] = Math.round(Math.max((-e.pixels[1]).toFloat(), Math.min(e.pixels[1].toFloat(), dy * 2.2f))).toFloat()
            px[2] = Math.round((1.0f - lids) * e.pixels[2].toFloat()).toFloat()
            px[3] = if (dz < -0.85f) -1.0f else 1.0f
        }

        @JvmStatic
        fun yawOf(d: FloatArray): Float = Math.toDegrees(Math.atan2(d[0].toDouble(), d[2].toDouble())).toFloat()

        @JvmStatic
        fun pitchOf(d: FloatArray): Float = Math.toDegrees(Math.asin(Math.max(-1.0f, Math.min(1.0f, d[1])).toDouble())).toFloat()

        private fun hash(a: Long, b: Int): Float {
            var h = a * 374761393L + b.toLong() * 668265263L
            h = (h xor (h ushr 13)) * 1274126177L
            h = h xor (h ushr 16)
            return (h and 0xFFFFFFL).toFloat() / 1.6777215E7f
        }
    }
}
