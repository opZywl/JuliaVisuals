/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.weapons

import java.util.Random
import net.minecraft.client.entity.EntityPlayerSP
import net.minecraft.util.MathHelper

internal class Motion {
    @JvmField val offset = FloatArray(3)
    @JvmField var pitch = 0.0f
    @JvmField var yaw = 0.0f
    @JvmField var roll = 0.0f
    @JvmField var sprint = 0.0f
    @JvmField var sprintHand = 0.0f

    private val lagYaw = Spring()
    private val lagPitch = Spring()
    private val strafe = Spring()
    private val bounce = Spring()
    private val crouch = Spring()
    private val jolt = Spring()
    private val joltRoll = Spring()
    private val hitBack = Spring()
    private val bobAmount = Spring()
    private val fidget = Spring()
    private var lastYaw = 0.0f
    private var lastPitch = 0.0f
    private var started = false
    private var wasOnGround = true
    private var lastMotionY = 0.0f
    private var lastHurt = 0
    private var idle = 0.0f
    private var nextFidget = 12.0f
    private var fidgetTime = -1.0f
    private var fidgetSign = 1.0f
    private var time = 0.0
    private val random = Random()

    fun hit() {
        hitBack.v += 1.6f
    }

    fun attacked() {
        sprint = 0.0f
        idle = 0.0f
    }

    fun reset() {
        lagYaw.reset()
        lagPitch.reset()
        strafe.reset()
        bounce.reset()
        crouch.reset()
        jolt.reset()
        joltRoll.reset()
        hitBack.reset()
        bobAmount.reset()
        fidget.reset()
        started = false
        sprint = 0.0f
        idle = 0.0f
    }

    fun update(p: EntityPlayerSP?, pt: Float, elapsed: Float, s: WeaponSettings, mass: Float, twoHanded: Boolean) {
        val dt = Math.max(0.0f, Math.min(0.1f, elapsed))
        time += dt.toDouble()
        val heavy = Math.sqrt((Math.max(0.2f, mass) / 0.5f).toDouble()).toFloat()
        val omega = 16.0f / heavy
        val rng = if (p == null) random else p.getRNG()
        val yawNow = if (p == null) 0.0f else p.prevRotationYaw + (p.rotationYaw - p.prevRotationYaw) * pt
        val pitchNow = if (p == null) 0.0f else p.prevRotationPitch + (p.rotationPitch - p.prevRotationPitch) * pt
        if (!started) {
            lastYaw = yawNow
            lastPitch = pitchNow
            started = true
        }
        val yawRate = if (dt > 0.0f) MathHelper.wrapAngleTo180_float(yawNow - lastYaw) / dt else 0.0f
        val pitchRate = if (dt > 0.0f) (pitchNow - lastPitch) / dt else 0.0f
        lastYaw = yawNow
        lastPitch = pitchNow
        val sway = s.lookSway.getFloat()
        val maxLag = 5.0f * sway
        lagYaw.step(clamp(-yawRate * 0.012f * sway * heavy, maxLag), omega, 0.72f, dt)
        lagPitch.step(clamp(-pitchRate * 0.01f * sway * heavy, maxLag * 0.8f), omega, 0.72f, dt)
        val lateral = if (p == null) {
            0.0f
        } else {
            val yawRad = Math.toRadians(p.rotationYaw.toDouble())
            val rightX = -Math.cos(yawRad)
            val rightZ = -Math.sin(yawRad)
            (p.motionX * rightX + p.motionZ * rightZ).toFloat()
        }
        strafe.step(clamp(lateral * 38.0f * s.strafeTilt.getFloat(), 7.0f), omega * 0.8f, 0.8f, dt)
        val onGround = p == null || p.onGround
        val motionY = if (p == null) 0.0f else p.motionY.toFloat()
        if (wasOnGround && !onGround && motionY > 0.1f) {
            bounce.v -= 0.5f * s.jumpLand.getFloat()
        } else if (!wasOnGround && onGround) {
            val fall = Math.min(1.5f, Math.max(0.0f, -lastMotionY) * 1.6f)
            bounce.v -= (0.35f + fall) * s.jumpLand.getFloat()
        }
        wasOnGround = onGround
        lastMotionY = motionY
        bounce.step(0.0f, omega * 0.75f, 0.42f, dt)
        crouch.step(if (p != null && p.isSneaking()) s.crouch.getFloat() else 0.0f, omega * 0.7f, 1.0f, dt)
        val hurtTime = if (p == null) 0 else p.hurtTime
        if (hurtTime > lastHurt && hurtTime > 0) {
            val k = s.hurt.getFloat()
            jolt.v -= 1.2f * k
            joltRoll.v += (if (rng.nextBoolean()) 1.0f else -1.0f) * 60.0f * k
        }
        lastHurt = hurtTime
        jolt.step(0.0f, omega * 1.2f, 0.5f, dt)
        joltRoll.step(0.0f, omega * 1.2f, 0.5f, dt)
        hitBack.step(0.0f, omega * 1.3f, 0.55f, dt)
        val want = if (p != null && p.isSprinting()) 1.0f else 0.0f
        val rate = dt / 0.2f
        sprint = if (want > sprint) Math.min(want, sprint + rate) else Math.max(want, sprint - rate * 1.4f)
        sprintHand = sprint
        val bob = if (p == null) 0.0f else p.prevCameraYaw + (p.cameraYaw - p.prevCameraYaw) * pt
        bobAmount.step(Math.min(1.2f, bob * 10.0f), 10.0f / heavy, 1.0f, dt)
        val phase = if (p == null) {
            0.0f
        } else {
            val walked = p.distanceWalkedModified - p.prevDistanceWalkedModified
            -(p.distanceWalkedModified + walked * pt) * Math.PI.toFloat()
        }
        val a = bobAmount.x * s.walkBob.getFloat() * (0.8f + 0.2f * heavy)
        val still = Math.abs(yawRate) < 2.0f && Math.abs(pitchRate) < 2.0f && bob < 0.005f && (p == null || !p.isSwingInProgress)
        idle = if (still) idle + dt else 0.0f
        if (!s.fidgets.get()) {
            fidgetTime = -1.0f
        } else if (fidgetTime < 0.0f && idle > 10.0f && idle > nextFidget) {
            fidgetTime = 0.0f
            fidgetSign = if (rng.nextBoolean()) 1.0f else -1.0f
            nextFidget = idle + 6.0f + rng.nextFloat() * 6.0f
        }
        var fid = 0.0f
        if (fidgetTime >= 0.0f) {
            fidgetTime += dt
            val u = fidgetTime / 0.8f
            if (u >= 1.0f || !still) {
                fidgetTime = -1.0f
            } else {
                fid = Math.sin(u.toDouble() * Math.PI).toFloat() * fidgetSign
            }
        }
        fidget.step(fid, 12.0f, 1.0f, dt)
        val br = s.breathing.getFloat()
        val t = time * Math.PI * 2.0 / 3.6
        val sp = s.sprintPose.getFloat() * sprint
        val cosPhase = Math.abs(Math.cos(phase.toDouble())).toFloat()
        offset[0] = (Math.sin(phase.toDouble()) * 0.013f.toDouble() * a.toDouble()).toFloat() -
            lagYaw.x * 0.0035f - strafe.x * 0.0022f + (if (twoHanded) -0.1f else 0.05f) * sp
        offset[1] = (Math.sin(t) * 0.0045f.toDouble() * br.toDouble()).toFloat() - cosPhase * 0.016f * a +
            bounce.x * 0.03f - crouch.x * 0.04f + jolt.x * 0.012f + lagPitch.x * 0.003f - (if (twoHanded) 0.06f else 0.09f) * sp
        offset[2] = crouch.x * 0.03f + hitBack.x * 0.02f + 0.05f * sp
        pitch = (Math.sin(t + 0.9) * 0.7f.toDouble() * br.toDouble()).toFloat() +
            lagPitch.x * 0.9f + bounce.x * 1.6f + cosPhase * 1.2f * a +
            hitBack.x * 2.2f - (if (twoHanded) 12.0f else 24.0f) * sp + fidget.x * 4.0f
        yaw = (Math.sin(t * 0.5) * 0.5 * br.toDouble()).toFloat() + lagYaw.x * 0.9f + (if (twoHanded) -34.0f else 10.0f) * sp
        roll = (Math.sin(phase.toDouble()) * 1.6f.toDouble() * a.toDouble()).toFloat() -
            strafe.x + joltRoll.x * 0.06f + (if (twoHanded) -18.0f else 16.0f) * sp + fidget.x * 7.0f
    }

    class Spring {
        @JvmField var x = 0.0f
        @JvmField var v = 0.0f

        fun step(target: Float, omega: Float, zeta: Float, dt: Float) {
            val n = Math.max(1, Math.ceil((dt * 240.0f).toDouble()).toInt())
            val h = dt / n.toFloat()
            for (i in 0 until n) {
                val a = -2.0f * zeta * omega * v - omega * omega * (x - target)
                v += a * h
                x += v * h
            }
        }

        fun reset() {
            v = 0.0f
            x = 0.0f
        }
    }

    private companion object {
        fun clamp(v: Float, max: Float): Float = if (v < -max) -max else if (v > max) max else v
    }
}
