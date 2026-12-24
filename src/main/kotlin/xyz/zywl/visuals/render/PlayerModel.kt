/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.render

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

object PlayerModel {
    const val HEAD = 0
    const val BODY = 1
    const val RIGHT_ARM = 2
    const val LEFT_ARM = 3
    const val RIGHT_LEG = 4
    const val LEFT_LEG = 5
    const val PARTS = 6
    const val SCALE = 0.9375f
    const val PIXEL = 0.05859375
    private const val DEGREES = 57.295776f
    private const val FLOAT_PI = PI.toFloat()

    private val HEAD_BASE = Box(-4.0f, -8.0f, -4.0f, 8.0f, 8.0f, 8.0f, 0, 0, 64, 64, 0.0f, false)
    private val HEAD_WEAR = Box(-4.0f, -8.0f, -4.0f, 8.0f, 8.0f, 8.0f, 32, 0, 64, 64, 0.5f, false)
    private val BODY_BASE = Box(-4.0f, 0.0f, -2.0f, 8.0f, 12.0f, 4.0f, 16, 16, 64, 64, 0.0f, false)
    private val BODY_WEAR = Box(-4.0f, 0.0f, -2.0f, 8.0f, 12.0f, 4.0f, 16, 32, 64, 64, 0.25f, false)
    private val RIGHT_LEG_BASE = Box(-2.0f, 0.0f, -2.0f, 4.0f, 12.0f, 4.0f, 0, 16, 64, 64, 0.0f, false)
    private val RIGHT_LEG_WEAR = Box(-2.0f, 0.0f, -2.0f, 4.0f, 12.0f, 4.0f, 0, 32, 64, 64, 0.25f, false)
    private val LEFT_LEG_BASE = Box(-2.0f, 0.0f, -2.0f, 4.0f, 12.0f, 4.0f, 16, 48, 64, 64, 0.0f, false)
    private val LEFT_LEG_WEAR = Box(-2.0f, 0.0f, -2.0f, 4.0f, 12.0f, 4.0f, 0, 48, 64, 64, 0.25f, false)
    private val BASE_WIDE = arrayOf(
        HEAD_BASE,
        BODY_BASE,
        Box(-3.0f, -2.0f, -2.0f, 4.0f, 12.0f, 4.0f, 40, 16, 64, 64, 0.0f, false),
        Box(-1.0f, -2.0f, -2.0f, 4.0f, 12.0f, 4.0f, 32, 48, 64, 64, 0.0f, false),
        RIGHT_LEG_BASE,
        LEFT_LEG_BASE,
    )
    private val BASE_SLIM = arrayOf(
        HEAD_BASE,
        BODY_BASE,
        Box(-2.0f, -2.0f, -2.0f, 3.0f, 12.0f, 4.0f, 40, 16, 64, 64, 0.0f, false),
        Box(-1.0f, -2.0f, -2.0f, 3.0f, 12.0f, 4.0f, 32, 48, 64, 64, 0.0f, false),
        RIGHT_LEG_BASE,
        LEFT_LEG_BASE,
    )
    private val WEAR_WIDE = arrayOf(
        HEAD_WEAR,
        BODY_WEAR,
        Box(-3.0f, -2.0f, -2.0f, 4.0f, 12.0f, 4.0f, 40, 32, 64, 64, 0.25f, false),
        Box(-1.0f, -2.0f, -2.0f, 4.0f, 12.0f, 4.0f, 48, 48, 64, 64, 0.25f, false),
        RIGHT_LEG_WEAR,
        LEFT_LEG_WEAR,
    )
    private val WEAR_SLIM = arrayOf(
        HEAD_WEAR,
        BODY_WEAR,
        Box(-2.0f, -2.0f, -2.0f, 3.0f, 12.0f, 4.0f, 40, 32, 64, 64, 0.25f, false),
        Box(-1.0f, -2.0f, -2.0f, 3.0f, 12.0f, 4.0f, 48, 48, 64, 64, 0.25f, false),
        RIGHT_LEG_WEAR,
        LEFT_LEG_WEAR,
    )
    private val ARMOR = Array(2) { k ->
        val g = if (k == 0) 1.0f else 0.5f
        arrayOf(
            Box(-4.0f, -8.0f, -4.0f, 8.0f, 8.0f, 8.0f, 0, 0, 64, 32, g, false),
            Box(-4.0f, 0.0f, -2.0f, 8.0f, 12.0f, 4.0f, 16, 16, 64, 32, g, false),
            Box(-3.0f, -2.0f, -2.0f, 4.0f, 12.0f, 4.0f, 40, 16, 64, 32, g, false),
            Box(-1.0f, -2.0f, -2.0f, 4.0f, 12.0f, 4.0f, 40, 16, 64, 32, g, true),
            Box(-2.0f, 0.0f, -2.0f, 4.0f, 12.0f, 4.0f, 0, 16, 64, 32, g, false),
            Box(-2.0f, 0.0f, -2.0f, 4.0f, 12.0f, 4.0f, 0, 16, 64, 32, g, true),
        )
    }

    @JvmField
    val HELMET_OVERLAY = Box(-4.0f, -8.0f, -4.0f, 8.0f, 8.0f, 8.0f, 32, 0, 64, 32, 1.5f, false)

    @JvmField
    val CAPE = Box(-5.0f, 0.0f, -1.0f, 10.0f, 16.0f, 1.0f, 0, 0, 64, 32, 0.0f, false)

    @JvmField
    val FACE_CORNERS = arrayOf(
        intArrayOf(5, 1, 2, 6),
        intArrayOf(0, 4, 7, 3),
        intArrayOf(5, 4, 0, 1),
        intArrayOf(2, 3, 7, 6),
        intArrayOf(1, 0, 3, 2),
        intArrayOf(4, 5, 6, 7),
    )

    private val ANG_X = FloatArray(PARTS)
    private val ANG_Y = FloatArray(PARTS)
    private val ANG_Z = FloatArray(PARTS)
    private val RP_X = FloatArray(PARTS)
    private val RP_Y = FloatArray(PARTS)
    private val RP_Z = FloatArray(PARTS)
    private val E = DoubleArray(9)
    private val P = DoubleArray(9)
    private val R1 = DoubleArray(9)
    private val T = DoubleArray(9)

    @JvmStatic
    fun base(part: Int, slim: Boolean): Box = (if (slim) BASE_SLIM else BASE_WIDE)[part]

    @JvmStatic
    fun wear(part: Int, slim: Boolean): Box = (if (slim) WEAR_SLIM else WEAR_WIDE)[part]

    @JvmStatic
    fun armor(part: Int, leggings: Boolean): Box = ARMOR[if (leggings) 1 else 0][part]

    @JvmStatic
    fun armorOffsetX(part: Int, slim: Boolean): Float {
        if (!slim) {
            return 0.0f
        }
        return if (part == RIGHT_ARM) -0.5f else if (part == LEFT_ARM) 0.5f else 0.0f
    }

    @JvmStatic
    fun armorOffsetY(part: Int, slim: Boolean): Float =
        if (slim && (part == RIGHT_ARM || part == LEFT_ARM)) -0.5f else 0.0f

    @JvmStatic
    fun armorCovers(slot: Int, part: Int): Boolean = when (slot) {
        0 -> part == RIGHT_LEG || part == LEFT_LEG
        1 -> part == BODY || part == RIGHT_LEG || part == LEFT_LEG
        2 -> part == BODY || part == RIGHT_ARM || part == LEFT_ARM
        else -> part == HEAD
    }

    @JvmStatic
    fun corner(b: Box, c: Int, out: FloatArray) {
        var x1 = b.x - b.inflate
        var x2 = b.x + b.w + b.inflate
        if (b.mirror) {
            val t = x1
            x1 = x2
            x2 = t
        }
        val y1 = b.y - b.inflate
        val y2 = b.y + b.h + b.inflate
        val z1 = b.z - b.inflate
        val z2 = b.z + b.d + b.inflate
        out[0] = if (c == 1 || c == 2 || c == 5 || c == 6) x2 else x1
        out[1] = if (c == 2 || c == 3 || c == 6 || c == 7) y2 else y1
        out[2] = if (c >= 4) z2 else z1
    }

    @JvmStatic
    fun faceUV(b: Box, face: Int, out: FloatArray) {
        val u = b.u.toFloat()
        val v = b.v.toFloat()
        val w = b.w
        val h = b.h
        val d = b.d
        when (face) {
            0 -> setUV(out, u + d + w, v + d, u + d + w + d, v + d + h)
            1 -> setUV(out, u, v + d, u + d, v + d + h)
            2 -> setUV(out, u + d, v, u + d + w, v + d)
            3 -> setUV(out, u + d + w, v + d, u + d + w + w, v)
            4 -> setUV(out, u + d, v + d, u + d + w, v + d + h)
            else -> setUV(out, u + d + w + d, v + d, u + d + w + d + w, v + d + h)
        }
    }

    private fun setUV(o: FloatArray, a: Float, b: Float, c: Float, d: Float) {
        o[0] = a
        o[1] = b
        o[2] = c
        o[3] = d
    }

    private fun angles(p: PoseSnapshot) {
        val headY = p.netHeadYaw / DEGREES
        val headX = p.headPitch / DEGREES
        val ls = p.limbSwing
        val la = p.limbSwingAmount
        var rArmX = cos((ls * 0.6662f + FLOAT_PI).toDouble()).toFloat() * 2.0f * la * 0.5f
        var lArmX = cos((ls * 0.6662f).toDouble()).toFloat() * 2.0f * la * 0.5f
        var rArmZ = 0.0f
        var lArmZ = 0.0f
        val rLegX = cos((ls * 0.6662f).toDouble()).toFloat() * 1.4f * la
        val lLegX = cos((ls * 0.6662f + FLOAT_PI).toDouble()).toFloat() * 1.4f * la
        if (p.heldItemRight == 1) {
            rArmX = rArmX * 0.5f - 0.31415927f
        }
        var rArmY = 0.0f
        if (p.heldItemRight == 3) {
            rArmX = rArmX * 0.5f - 0.9424778f
            rArmY = -0.5235988f
        }
        var lArmY = 0.0f
        val swing = p.swingProgress
        val bodyY = sin(sqrt(swing.toDouble()) * 3.1415927410125732 * 2.0).toFloat() * 0.2f
        val rArmRpX = (-cos(bodyY.toDouble())).toFloat() * 5.0f
        val rArmRpZ = sin(bodyY.toDouble()).toFloat() * 5.0f
        val lArmRpX = cos(bodyY.toDouble()).toFloat() * 5.0f
        val lArmRpZ = (-sin(bodyY.toDouble())).toFloat() * 5.0f
        rArmY += bodyY
        lArmY += bodyY
        lArmX += bodyY
        var f = 1.0f - swing
        f *= f
        f *= f
        f = 1.0f - f
        val f1 = sin((f * FLOAT_PI).toDouble()).toFloat()
        val f2 = sin((swing * FLOAT_PI).toDouble()).toFloat() * -(headX - 0.7f) * 0.75f
        rArmX -= f1 * 1.2f + f2
        rArmY += bodyY * 2.0f
        rArmZ += sin((swing * FLOAT_PI).toDouble()).toFloat() * -0.4f
        val bodyX: Float
        val legRpZ: Float
        val legRpY: Float
        val headRpY: Float
        if (p.sneaking) {
            bodyX = 0.5f
            rArmX += 0.4f
            lArmX += 0.4f
            legRpZ = 4.0f
            legRpY = 9.0f
            headRpY = 1.0f
        } else {
            bodyX = 0.0f
            legRpZ = 0.1f
            legRpY = 12.0f
            headRpY = 0.0f
        }
        val age = p.ageInTicks
        rArmZ += cos((age * 0.09f).toDouble()).toFloat() * 0.05f + 0.05f
        lArmZ -= cos((age * 0.09f).toDouble()).toFloat() * 0.05f + 0.05f
        rArmX += sin((age * 0.067f).toDouble()).toFloat() * 0.05f
        lArmX -= sin((age * 0.067f).toDouble()).toFloat() * 0.05f
        if (p.aimedBow) {
            rArmZ = 0.0f
            lArmZ = 0.0f
            rArmY = -0.1f + headY
            lArmY = 0.1f + headY + 0.4f
            rArmX = -1.5707964f + headX
            lArmX = -1.5707964f + headX
            rArmZ += cos((age * 0.09f).toDouble()).toFloat() * 0.05f + 0.05f
            lArmZ -= cos((age * 0.09f).toDouble()).toFloat() * 0.05f + 0.05f
            rArmX += sin((age * 0.067f).toDouble()).toFloat() * 0.05f
            lArmX -= sin((age * 0.067f).toDouble()).toFloat() * 0.05f
        }
        val armRpY = if (p.slim) 2.5f else 2.0f
        setPart(HEAD, headX, headY, 0.0f, 0.0f, headRpY, 0.0f)
        setPart(BODY, bodyX, bodyY, 0.0f, 0.0f, 0.0f, 0.0f)
        setPart(RIGHT_ARM, rArmX, rArmY, rArmZ, rArmRpX, armRpY, rArmRpZ)
        setPart(LEFT_ARM, lArmX, lArmY, lArmZ, lArmRpX, armRpY, lArmRpZ)
        setPart(RIGHT_LEG, rLegX, 0.0f, 0.0f, -1.9f, legRpY, legRpZ)
        setPart(LEFT_LEG, lLegX, 0.0f, 0.0f, 1.9f, legRpY, legRpZ)
    }

    private fun setPart(i: Int, ax: Float, ay: Float, az: Float, rpx: Float, rpy: Float, rpz: Float) {
        ANG_X[i] = ax
        ANG_Y[i] = ay
        ANG_Z[i] = az
        RP_X[i] = rpx
        RP_Y[i] = rpy
        RP_Z[i] = rpz
    }

    @JvmStatic
    fun frames(pose: PoseSnapshot, cx: DoubleArray, cy: DoubleArray, cz: DoubleArray, rot: DoubleArray) {
        angles(pose)
        rotY(Math.toRadians((180.0f - pose.bodyYaw).toDouble()), E)
        rotZ(Math.toRadians(pose.deathAngle.toDouble()), R1)
        mul(E, R1, E)
        set9(R1, -1.0, 0.0, 0.0, 0.0, -1.0, 0.0, 0.0, 0.0, 1.0)
        mul(E, R1, E)
        val s = pose.scale.toDouble()
        val baseY = -1.5078125 + (if (pose.sneaking) 0.2 else 0.0)
        for (part in 0 until PARTS) {
            rotZ(ANG_Z[part].toDouble(), P)
            rotY(ANG_Y[part].toDouble(), R1)
            mul(P, R1, P)
            rotX(ANG_X[part].toDouble(), R1)
            mul(P, R1, P)
            mul(E, P, R1)
            System.arraycopy(R1, 0, rot, part * 9, 9)
            val ox = RP_X[part].toDouble() / 16.0
            val oy = baseY + RP_Y[part].toDouble() / 16.0
            val oz = RP_Z[part].toDouble() / 16.0
            val px = pose.x + (E[0] * ox + E[1] * oy + E[2] * oz) * s
            val py = pose.y + (E[3] * ox + E[4] * oy + E[5] * oz) * s
            val pz = pose.z + (E[6] * ox + E[7] * oy + E[8] * oz) * s
            val b = base(part, pose.slim)
            val lx = b.cx().toDouble() / 16.0 * s
            val ly = b.cy().toDouble() / 16.0 * s
            val lz = b.cz().toDouble() / 16.0 * s
            cx[part] = px + R1[0] * lx + R1[1] * ly + R1[2] * lz
            cy[part] = py + R1[3] * lx + R1[4] * ly + R1[5] * lz
            cz[part] = pz + R1[6] * lx + R1[7] * ly + R1[8] * lz
        }
    }

    @JvmStatic
    fun capeFrame(
        bodyRot: DoubleArray,
        bcx: Double,
        bcy: Double,
        bcz: Double,
        tiltDegrees: Float,
        sneaking: Boolean,
        outCenter: DoubleArray,
        outRot: DoubleArray,
    ) {
        rotX(Math.toRadians(tiltDegrees.toDouble()), P)
        rotY(PI, R1)
        mul(P, R1, P)
        mul9(bodyRot, P, outRot)
        val hx = 0.0
        val hy = (if (sneaking) 2 else 0).toDouble() - 6.0
        val hz = 2.125
        val lx = 0.0
        val ly = 8.0
        val lz = -0.5
        val wx = bodyRot[0] * hx + bodyRot[1] * hy + bodyRot[2] * hz
        val wy = bodyRot[3] * hx + bodyRot[4] * hy + bodyRot[5] * hz
        val wz = bodyRot[6] * hx + bodyRot[7] * hy + bodyRot[8] * hz
        outCenter[0] = bcx + (wx + outRot[0] * lx + outRot[1] * ly + outRot[2] * lz) * PIXEL
        outCenter[1] = bcy + (wy + outRot[3] * lx + outRot[4] * ly + outRot[5] * lz) * PIXEL
        outCenter[2] = bcz + (wz + outRot[6] * lx + outRot[7] * ly + outRot[8] * lz) * PIXEL
    }

    private fun mul(a: DoubleArray, b: DoubleArray, out: DoubleArray) {
        for (r in 0 until 3) {
            for (c in 0 until 3) {
                T[r * 3 + c] = a[r * 3] * b[c] + a[r * 3 + 1] * b[3 + c] + a[r * 3 + 2] * b[6 + c]
            }
        }
        System.arraycopy(T, 0, out, 0, 9)
    }

    @JvmStatic
    fun mul9(a: DoubleArray, b: DoubleArray, out: DoubleArray) {
        mul(a, b, out)
    }

    private fun rotX(a: Double, out: DoubleArray) {
        val c = cos(a)
        val s = sin(a)
        set9(out, 1.0, 0.0, 0.0, 0.0, c, -s, 0.0, s, c)
    }

    private fun rotY(a: Double, out: DoubleArray) {
        val c = cos(a)
        val s = sin(a)
        set9(out, c, 0.0, s, 0.0, 1.0, 0.0, -s, 0.0, c)
    }

    private fun rotZ(a: Double, out: DoubleArray) {
        val c = cos(a)
        val s = sin(a)
        set9(out, c, -s, 0.0, s, c, 0.0, 0.0, 0.0, 1.0)
    }

    private fun set9(m: DoubleArray, a: Double, b: Double, c: Double, d: Double, e: Double, f: Double, g: Double, h: Double, i: Double) {
        m[0] = a
        m[1] = b
        m[2] = c
        m[3] = d
        m[4] = e
        m[5] = f
        m[6] = g
        m[7] = h
        m[8] = i
    }

    class Box internal constructor(
        @JvmField val x: Float,
        @JvmField val y: Float,
        @JvmField val z: Float,
        @JvmField val w: Float,
        @JvmField val h: Float,
        @JvmField val d: Float,
        @JvmField val u: Int,
        @JvmField val v: Int,
        @JvmField val texW: Int,
        @JvmField val texH: Int,
        @JvmField val inflate: Float,
        @JvmField val mirror: Boolean,
    ) {
        fun cx(): Float = x + w / 2.0f

        fun cy(): Float = y + h / 2.0f

        fun cz(): Float = z + d / 2.0f
    }
}
