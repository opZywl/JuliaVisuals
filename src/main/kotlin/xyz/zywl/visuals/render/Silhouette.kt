/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.render

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import net.minecraft.client.Minecraft
import net.minecraft.client.renderer.GlStateManager
import org.lwjgl.opengl.GL11
import xyz.zywl.visuals.setting.ColorSetting

object Silhouette {
    const val FILL = 1
    const val RIM = 2
    private const val PARTS = 6
    private const val HEAD = 0
    private const val BODY = 1
    private const val RIGHT_ARM = 2
    private const val LEFT_ARM = 3
    private const val RIGHT_LEG = 4
    private const val LEFT_LEG = 5
    private const val LEVELS = 4
    private const val PER_PART = (LEVELS + 1) * 4
    private const val BODY_HEIGHT = 1.9
    private const val DEGREES = 57.295776f
    private const val FLOAT_PI = PI.toFloat()
    private const val MODE_DEPTH = 0
    private const val MODE_PASS = 3
    private const val MAX_SLICES = 12
    private var levels = LEVELS
    private var colorTime = 0.0
    private val ANG_X = FloatArray(PARTS)
    private val ANG_Y = FloatArray(PARTS)
    private val ANG_Z = FloatArray(PARTS)
    private val RP_X = FloatArray(PARTS)
    private val RP_Y = FloatArray(PARTS)
    private val RP_Z = FloatArray(PARTS)
    private val B_X = FloatArray(PARTS)
    private val B_Y = FloatArray(PARTS)
    private val B_Z = FloatArray(PARTS)
    private val B_W = FloatArray(PARTS)
    private val B_H = FloatArray(PARTS)
    private val B_D = FloatArray(PARTS)
    private val VX = DoubleArray(PARTS * PER_PART)
    private val VY = DoubleArray(PARTS * PER_PART)
    private val VZ = DoubleArray(PARTS * PER_PART)
    private val VT = FloatArray(PARTS * PER_PART)
    private val VA = FloatArray(PARTS * PER_PART)
    private val VC = IntArray(PARTS * PER_PART)
    private val AX = DoubleArray(PARTS * 3)
    private val AY = DoubleArray(PARTS * 3)
    private val AZ = DoubleArray(PARTS * 3)
    private val E = DoubleArray(9)
    private val P = DoubleArray(9)
    private val L = DoubleArray(9)
    private val T = DoubleArray(9)
    private val R1 = DoubleArray(9)
    private var pullMin = 0.0
    private var pullMax = 0.0
    private var pullLo = 0.0
    private var pullHi = 0.0

    private fun poseParts(p: PoseSnapshot) {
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
        part(HEAD, headX, headY, 0.0f, 0.0f, headRpY, 0.0f, -4.0f, -8.0f, -4.0f, 8.0f, 8.0f, 8.0f)
        part(BODY, bodyX, bodyY, 0.0f, 0.0f, 0.0f, 0.0f, -4.0f, 0.0f, -2.0f, 8.0f, 12.0f, 4.0f)
        val armW = if (p.slim) 3.0f else 4.0f
        val armRpY = if (p.slim) 2.5f else 2.0f
        part(RIGHT_ARM, rArmX, rArmY, rArmZ, rArmRpX, armRpY, rArmRpZ, if (p.slim) -2.0f else -3.0f, -2.0f, -2.0f, armW, 12.0f, 4.0f)
        part(LEFT_ARM, lArmX, lArmY, lArmZ, lArmRpX, armRpY, lArmRpZ, -1.0f, -2.0f, -2.0f, armW, 12.0f, 4.0f)
        part(RIGHT_LEG, rLegX, 0.0f, 0.0f, -1.9f, legRpY, legRpZ, -2.0f, 0.0f, -2.0f, 4.0f, 12.0f, 4.0f)
        part(LEFT_LEG, lLegX, 0.0f, 0.0f, 1.9f, legRpY, legRpZ, -2.0f, 0.0f, -2.0f, 4.0f, 12.0f, 4.0f)
    }

    private fun part(
        i: Int,
        ax: Float, ay: Float, az: Float,
        rpx: Float, rpy: Float, rpz: Float,
        bx: Float, by: Float, bz: Float,
        w: Float, h: Float, d: Float,
    ) {
        ANG_X[i] = ax
        ANG_Y[i] = ay
        ANG_Z[i] = az
        RP_X[i] = rpx
        RP_Y[i] = rpy
        RP_Z[i] = rpz
        B_X[i] = bx
        B_Y[i] = by
        B_Z[i] = bz
        B_W[i] = w
        B_H[i] = h
        B_D[i] = d
    }

    private fun mul(a: DoubleArray, b: DoubleArray, out: DoubleArray) {
        for (r in 0 until 3) {
            for (c in 0 until 3) {
                T[r * 3 + c] = a[r * 3] * b[c] + a[r * 3 + 1] * b[3 + c] + a[r * 3 + 2] * b[6 + c]
            }
        }
        System.arraycopy(T, 0, out, 0, 9)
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

    private fun build(pose: PoseSnapshot, inflate: Float, look: Look) {
        poseParts(pose)
        rotY(Math.toRadians((180.0f - pose.bodyYaw).toDouble()), E)
        rotZ(Math.toRadians(pose.deathAngle.toDouble()), R1)
        mul(E, R1, E)
        val s = pose.scale.toDouble()
        set9(R1, -s, 0.0, 0.0, 0.0, -s, 0.0, 0.0, 0.0, s)
        mul(E, R1, E)
        val baseY = -1.5078125 + (if (pose.sneaking) 0.2 else 0.0)
        val cx = pose.x
        val cy = pose.y + 0.95
        val cz = pose.z
        for (part in 0 until PARTS) {
            rotZ(ANG_Z[part].toDouble(), P)
            rotY(ANG_Y[part].toDouble(), R1)
            mul(P, R1, P)
            rotX(ANG_X[part].toDouble(), R1)
            mul(P, R1, P)
            mul(E, P, L)
            val ox = RP_X[part].toDouble() / 16.0
            val oy = baseY + RP_Y[part].toDouble() / 16.0
            val oz = RP_Z[part].toDouble() / 16.0
            val tx = pose.x + E[0] * ox + E[1] * oy + E[2] * oz
            val ty = pose.y + E[3] * ox + E[4] * oy + E[5] * oz
            val tz = pose.z + E[6] * ox + E[7] * oy + E[8] * oz
            for (k in 0 until 3) {
                val lx = L[k]
                val ly = L[3 + k]
                val lz = L[6 + k]
                val len = sqrt(lx * lx + ly * ly + lz * lz)
                val o = part * 3 + k
                AX[o] = lx / len
                AY[o] = ly / len
                AZ[o] = lz / len
            }
            val x0 = B_X[part] - inflate
            val x1 = B_X[part] + B_W[part] + inflate
            val z0 = B_Z[part] - inflate
            val z1 = B_Z[part] + B_D[part] + inflate
            val y0 = B_Y[part] - inflate
            val y1 = B_Y[part] + B_H[part] + inflate
            for (level in 0..levels) {
                val ly = (y0.toDouble() + ((y1 - y0) * level.toFloat()).toDouble() / levels.toDouble()) / 16.0
                for (c in 0 until 4) {
                    val lx = (if (c == 1 || c == 2) x1 else x0).toDouble() / 16.0
                    val lz = (if (c >= 2) z1 else z0).toDouble() / 16.0
                    val v = part * PER_PART + level * 4 + c
                    var wx = tx + L[0] * lx + L[1] * ly + L[2] * lz
                    var wy = ty + L[3] * lx + L[4] * ly + L[5] * lz
                    var wz = tz + L[6] * lx + L[7] * ly + L[8] * lz
                    if (look.stretch != 1.0f) {
                        val d = (wx - cx) * look.stretchX + (wy - cy) * look.stretchY + (wz - cz) * look.stretchZ
                        val k = d * (look.stretch - 1.0f).toDouble()
                        wx += look.stretchX * k
                        wy += look.stretchY * k
                        wz += look.stretchZ * k
                    }
                    VX[v] = wx + look.shiftX
                    VY[v] = wy + look.shiftY
                    VZ[v] = wz + look.shiftZ
                    val t = ((wy - pose.y) / BODY_HEIGHT).toFloat()
                    VT[v] = if (t < 0.0f) 0.0f else if (t > 1.0f) 1.0f else t
                }
            }
        }
    }

    private fun pull(look: Look, cam: Camera, offX: Double, offY: Double, offZ: Double, measure: Boolean) {
        if (look.pullDistance <= 0.0) {
            return
        }
        if (measure) {
            pullMin = Double.MAX_VALUE
            pullMax = 0.0
            for (v in VX.indices) {
                val rx = VX[v] - offX - cam.posX
                val ry = VY[v] - offY - cam.posY
                val rz = VZ[v] - offZ - cam.posZ
                val d = sqrt(rx * rx + ry * ry + rz * rz)
                pullMin = min(pullMin, d)
                pullMax = max(pullMax, d)
            }
            pullHi = look.pullDistance - 0.04
            pullLo = min(pullMin, look.pullDistance - 0.45)
        }
        if (pullMax <= pullHi || pullMax - pullMin < 1.0E-6) {
            return
        }
        val scale = (pullHi - pullLo) / (pullMax - pullMin)
        for (v in VX.indices) {
            val rx = VX[v] - offX - cam.posX
            val ry = VY[v] - offY - cam.posY
            val rz = VZ[v] - offZ - cam.posZ
            val d = sqrt(rx * rx + ry * ry + rz * rz)
            if (d < 1.0E-6) {
                continue
            }
            val k = (pullLo + (d - pullMin) * scale) / d
            VX[v] = cam.posX + rx * k + offX
            VY[v] = cam.posY + ry * k + offY
            VZ[v] = cam.posZ + rz * k + offZ
        }
    }

    private fun vertexAlpha(look: Look, cam: Camera, offX: Double, offY: Double, offZ: Double) {
        val used = (levels + 1) * 4
        for (v in VX.indices) {
            if (v % PER_PART >= used) {
                continue
            }
            val color = look.color
            VC[v] = color?.getColor(VT[v], colorTime) ?: look.staticColor
            var a = 1.0f
            if (look.dissolve >= 0.0f) {
                a *= Easing.smoothstep(look.dissolve - 0.02f, look.dissolve + 0.14f, VT[v])
            }
            if (look.nearOuter > 0.0f) {
                val dx = VX[v] - offX - cam.posX
                val dy = VY[v] - offY - cam.posY
                val dz = VZ[v] - offZ - cam.posZ
                a *= Easing.smoothstep(look.nearInner, look.nearOuter, sqrt(dx * dx + dy * dy + dz * dz).toFloat())
            }
            VA[v] = a
        }
    }

    @JvmStatic
    fun draw(pose: PoseSnapshot?, offX: Double, offY: Double, offZ: Double, look: Look) {
        if (pose == null || !pose.valid || look.alpha <= 0.003f) {
            return
        }
        levels = max(1, min(LEVELS, look.levels))
        colorTime = ColorSetting.clock()
        val cam = Vfx.camera()
        if (look.fill > 0.003f) {
            build(pose, look.inflate, look)
            pull(look, cam, offX, offY, offZ, true)
            vertexAlpha(look, cam, offX, offY, offZ)
            if (look.prepass) {
                Vfx.flush()
                GlStateManager.colorMask(false, false, false, false)
                GlStateManager.depthMask(true)
                faces(offX, offY, offZ, look, cam, MODE_DEPTH, true)
                Vfx.flush()
                GlStateManager.colorMask(true, true, true, true)
            }
            if (look.additive) {
                RenderState.additive()
            } else {
                RenderState.translucent(false)
            }
            faces(offX, offY, offZ, look, cam, FILL, false)
        }
        if (look.rim > 0.003f) {
            build(pose, look.inflate + look.rimWidth, look)
            pull(look, cam, offX, offY, offZ, look.fill <= 0.003f)
            vertexAlpha(look, cam, offX, offY, offZ)
            RenderState.additive()
            faces(offX, offY, offZ, look, cam, RIM, false)
        }
        RenderState.additive()
    }

    @JvmStatic
    fun drawGlitch(
        pose: PoseSnapshot?,
        offX: Double,
        offY: Double,
        offZ: Double,
        look: Look,
        colorA: Int,
        colorB: Int,
        sx: Double,
        sy: Double,
        sz: Double,
        slices: Int,
        seed: Int,
        shift: Float,
        alpha: Float,
        world: Boolean,
    ) {
        if (pose == null || !pose.valid || alpha <= 0.003f) {
            return
        }
        val oldColor = look.color
        val oldStatic = look.staticColor
        val oldAdditive = look.additive
        val oldPrepass = look.prepass
        val oldX = look.shiftX
        val oldY = look.shiftY
        val oldZ = look.shiftZ
        val oldAlpha = look.alpha
        try {
            look.color = null
            look.additive = true
            look.prepass = false
            look.alpha = alpha
            for (ch in 0 until 2) {
                val sign = if (ch == 0) 1.0 else -1.0
                look.staticColor = if (ch == 0) colorA else colorB
                look.shiftX = oldX + sx * sign
                look.shiftY = oldY + sy * sign
                look.shiftZ = oldZ + sz * sign
                draw(pose, offX, offY, offZ, look)
            }
            if (!world || slices <= 0) {
                return
            }
            val cam = Vfx.camera()
            val mc = Minecraft.getMinecraft()
            val h = mc.displayHeight
            val w = mc.displayWidth
            val scale = if (cam.projectionScaleY > 0.1) cam.projectionScaleY else 1.428
            val feet = screenY(pose.x - offX, pose.y - offY, pose.z - offZ, cam, scale, h)
            val head = screenY(pose.x - offX, pose.y + 1.95 - offY, pose.z - offZ, cam, scale, h)
            if (feet.isNaN() || head.isNaN()) {
                return
            }
            val lo = min(feet, head)
            val hi = max(feet, head)
            val n = min(MAX_SLICES, slices)
            look.staticColor = -1
            look.alpha = alpha * 0.75f
            Vfx.flush()
            GL11.glEnable(GL11.GL_SCISSOR_TEST)
            try {
                for (k in 0 until n) {
                    var hk = (seed * 668265261) xor ((k + 374761393) * -1640531535)
                    hk = hk xor (hk ushr 15)
                    hk *= -2048144789
                    hk = hk xor (hk ushr 13)
                    val r = (hk ushr 8).toFloat() / 1.6777216E7f
                    if (r >= 0.5f) {
                        continue
                    }
                    val jump = ((r / 0.5f).toDouble() * 2.0 - 1.0) * shift.toDouble()
                    val y0 = floor(lo + (hi - lo) * k.toDouble() / n.toDouble()).toInt()
                    val y1 = ceil(lo + (hi - lo) * (k + 1).toDouble() / n.toDouble()).toInt()
                    GL11.glScissor(0, max(0, y0), w, max(1, y1 - y0))
                    look.staticColor = if ((k and 1) == 0) colorA else colorB
                    look.shiftX = oldX + cam.rightX * jump
                    look.shiftY = oldY + cam.rightY * jump
                    look.shiftZ = oldZ + cam.rightZ * jump
                    draw(pose, offX, offY, offZ, look)
                    Vfx.flush()
                }
            } finally {
                GL11.glDisable(GL11.GL_SCISSOR_TEST)
            }
        } finally {
            look.color = oldColor
            look.staticColor = oldStatic
            look.additive = oldAdditive
            look.prepass = oldPrepass
            look.shiftX = oldX
            look.shiftY = oldY
            look.shiftZ = oldZ
            look.alpha = oldAlpha
        }
    }

    private fun screenY(x: Double, y: Double, z: Double, cam: Camera, scale: Double, height: Int): Double {
        val dx = x - cam.posX
        val dy = y - cam.posY
        val dz = z - cam.posZ
        val d = dx * cam.forwardX + dy * cam.forwardY + dz * cam.forwardZ
        if (d < 0.05) {
            return Double.NaN
        }
        val ndc = (dx * cam.upX + dy * cam.upY + dz * cam.upZ) / d * scale
        return (ndc + 1.0) * 0.5 * height.toDouble()
    }

    @JvmStatic
    fun drawPass(pose: PoseSnapshot?, offX: Double, offY: Double, offZ: Double, look: Look, pass: Int) {
        if (pose == null || !pose.valid || look.alpha <= 0.003f) {
            return
        }
        levels = max(1, min(LEVELS, look.levels))
        colorTime = ColorSetting.clock()
        val cam = Vfx.camera()
        if (pass == FILL) {
            if (look.fill <= 0.003f) {
                return
            }
            build(pose, look.inflate, look)
            vertexAlpha(look, cam, offX, offY, offZ)
            faces(offX, offY, offZ, look, cam, MODE_PASS, false)
        } else {
            if (look.rim <= 0.003f) {
                return
            }
            build(pose, look.inflate + look.rimWidth, look)
            vertexAlpha(look, cam, offX, offY, offZ)
            faces(offX, offY, offZ, look, cam, RIM, false)
        }
    }

    private fun faces(offX: Double, offY: Double, offZ: Double, look: Look, cam: Camera, mode: Int, depthOnly: Boolean) {
        for (part in 0 until PARTS) {
            val base = part * PER_PART
            for (c in 0 until 4) {
                val n = (c + 1) and 3
                val axis = if ((c and 1) == 0) 2 else 0
                val sign = if (c == 0 || c == 3) -1.0 else 1.0
                val nx = AX[part * 3 + axis] * sign
                val ny = AY[part * 3 + axis] * sign
                val nz = AZ[part * 3 + axis] * sign
                for (level in 0 until levels) {
                    val a = base + level * 4 + c
                    val b = base + level * 4 + n
                    quad(a, b, b + 4, a + 4, nx, ny, nz, offX, offY, offZ, look, cam, mode, depthOnly)
                }
            }
            val nx = AX[part * 3 + 1]
            val ny = AY[part * 3 + 1]
            val nz = AZ[part * 3 + 1]
            quad(base, base + 1, base + 2, base + 3, -nx, -ny, -nz, offX, offY, offZ, look, cam, mode, depthOnly)
            val top = base + levels * 4
            quad(top, top + 1, top + 2, top + 3, nx, ny, nz, offX, offY, offZ, look, cam, mode, depthOnly)
        }
    }

    private fun quad(
        a: Int,
        b: Int,
        c: Int,
        d: Int,
        nx: Double,
        ny: Double,
        nz: Double,
        offX: Double,
        offY: Double,
        offZ: Double,
        look: Look,
        cam: Camera,
        mode: Int,
        depthOnly: Boolean,
    ) {
        val mx = (VX[a] + VX[c]) * 0.5 - offX - cam.posX
        val my = (VY[a] + VY[c]) * 0.5 - offY - cam.posY
        val mz = (VZ[a] + VZ[c]) * 0.5 - offZ - cam.posZ
        val facing = nx * mx + ny * my + nz * mz
        if (mode == RIM && facing <= 0.0) {
            return
        }
        if (facing > 0.0 && (mode == MODE_DEPTH || mode == MODE_PASS || mode == FILL && look.prepass)) {
            return
        }
        if (depthOnly) {
            Vfx.quad(
                VX[a] - offX, VY[a] - offY, VZ[a] - offZ,
                VX[b] - offX, VY[b] - offY, VZ[b] - offZ,
                VX[c] - offX, VY[c] - offY, VZ[c] - offZ,
                VX[d] - offX, VY[d] - offY, VZ[d] - offZ,
                -1, -1, -1, -1,
            )
            return
        }
        val dist = sqrt(mx * mx + my * my + mz * mz)
        val edgeOn = if (dist < 1.0E-6) 0.0f else 1.0f - abs(facing / dist).toFloat()
        val k: Float
        val mixCore: Float
        if (mode == RIM) {
            k = look.rim * look.alpha
            mixCore = 0.45f
        } else {
            val light = 0.78f + 0.22f * max(0.0, ny).toFloat()
            k = look.fill * look.alpha * (0.72f + 0.55f * edgeOn * edgeOn) * light
            mixCore = 0.15f + 0.4f * edgeOn * edgeOn
        }
        Vfx.quad(
            VX[a] - offX, VY[a] - offY, VZ[a] - offZ,
            VX[b] - offX, VY[b] - offY, VZ[b] - offZ,
            VX[c] - offX, VY[c] - offY, VZ[c] - offZ,
            VX[d] - offX, VY[d] - offY, VZ[d] - offZ,
            color(a, k, mixCore),
            color(b, k, mixCore),
            color(c, k, mixCore),
            color(d, k, mixCore),
        )
    }

    private fun color(v: Int, k: Float, mixCore: Float): Int {
        val c = ColorUtil.lerp(VC[v], ColorUtil.core(VC[v]), mixCore)
        return ColorUtil.mulAlpha(c, min(1.0f, k * VA[v]))
    }

    @JvmStatic
    fun randomPoint(r1: Float, r2: Float, r3: Float, out: DoubleArray) {
        val part = min(5, (r1 * 6.0f).toInt())
        val level = min(levels, (r2 * (levels + 1).toFloat()).toInt())
        val c = min(3, (r3 * 4.0f).toInt())
        val v = part * PER_PART + level * 4 + c
        val w = part * PER_PART + level * 4 + ((c + 1) and 3)
        val f = r3 * 4.0f % 1.0f
        out[0] = VX[v] + (VX[w] - VX[v]) * f.toDouble()
        out[1] = VY[v] + (VY[w] - VY[v]) * f.toDouble()
        out[2] = VZ[v] + (VZ[w] - VZ[v]) * f.toDouble()
    }

    @JvmStatic
    fun randomPointHeight(r1: Float, r2: Float, r3: Float): Float {
        val part = min(5, (r1 * 6.0f).toInt())
        val level = min(levels, (r2 * (levels + 1).toFloat()).toInt())
        val c = min(3, (r3 * 4.0f).toInt())
        return VT[part * PER_PART + level * 4 + c]
    }

    class Look {
        @JvmField
        var color: ColorSetting? = null

        @JvmField
        var staticColor = -1

        @JvmField
        var alpha = 1.0f

        @JvmField
        var fill = 0.5f

        @JvmField
        var rim = 1.0f

        @JvmField
        var inflate = 0.25f

        @JvmField
        var rimWidth = 0.9f

        @JvmField
        var additive = true

        @JvmField
        var prepass = true

        @JvmField
        var dissolve = -1.0f

        @JvmField
        var stretchX = 0.0

        @JvmField
        var stretchY = 0.0

        @JvmField
        var stretchZ = 0.0

        @JvmField
        var stretch = 1.0f

        @JvmField
        var shiftX = 0.0

        @JvmField
        var shiftY = 0.0

        @JvmField
        var shiftZ = 0.0

        @JvmField
        var nearInner = 0.0f

        @JvmField
        var nearOuter = 0.0f

        @JvmField
        var pullDistance = 0.0

        @JvmField
        var levels = LEVELS

        fun reset(): Look {
            color = null
            staticColor = -1
            alpha = 1.0f
            fill = 0.5f
            rim = 1.0f
            inflate = 0.25f
            rimWidth = 0.9f
            additive = false
            prepass = true
            dissolve = -1.0f
            stretch = 1.0f
            stretchZ = 0.0
            stretchY = 0.0
            stretchX = 0.0
            shiftZ = 0.0
            shiftY = 0.0
            shiftX = 0.0
            nearOuter = 0.0f
            nearInner = 0.0f
            pullDistance = 0.0
            levels = LEVELS
            return this
        }
    }
}
