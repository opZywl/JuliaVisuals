/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.render

import java.util.UUID
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import net.minecraft.client.Minecraft
import net.minecraft.client.entity.AbstractClientPlayer
import net.minecraft.client.renderer.GlStateManager
import net.minecraft.client.renderer.OpenGlHelper
import net.minecraft.client.renderer.RenderHelper
import net.minecraft.client.renderer.block.model.ItemCameraTransforms
import net.minecraft.client.resources.DefaultPlayerSkin
import net.minecraft.entity.EntityLivingBase
import net.minecraft.entity.player.EntityPlayer
import net.minecraft.item.ItemArmor
import net.minecraft.item.ItemStack
import net.minecraft.util.ResourceLocation
import org.lwjgl.opengl.GL11
import xyz.zywl.visuals.module.misc.MiscHooks
import xyz.zywl.visuals.render.look.BodyLook
import xyz.zywl.visuals.render.look.BodyLookShader
import xyz.zywl.visuals.render.look.EraseShader
import xyz.zywl.visuals.render.look.ItemLookShader
import xyz.zywl.visuals.render.look.LookTextures
import xyz.zywl.visuals.render.material.Finish
import xyz.zywl.visuals.render.material.Matcaps
import xyz.zywl.visuals.render.material.Material
import xyz.zywl.visuals.render.material.MeshBatch

object BodyProxy {
    const val PARTS = 6
    const val DETAIL_PLATES = 1
    private const val L_DEPTH = 0
    private const val L_LOOK = 1
    private const val L_HATCH = 2
    private const val L_EMBERS = 3
    private const val L_HULL = 4
    private const val L_MATCAP = 5
    private const val PLATE_PX = 64
    private const val PLATE = 0.234375
    private const val HATCH_INK = 0xFF46464C.toInt()
    private const val EDGE_COLOR = 0xFFFF8A3D.toInt()
    private const val MATERIAL_TINT = 0xFFDCE3EA.toInt()
    private const val OUTLINE_COLOR = 0xFF111111.toInt()
    private const val EMBER_COLOR = 0xFFFF4D2E.toInt()
    private const val GLITCH_A = 0xFFFF2BD6.toInt()
    private const val GLITCH_B = 0xFF00E5FF.toInt()
    private val FX = DoubleArray(PARTS)
    private val FY = DoubleArray(PARTS)
    private val FZ = DoubleArray(PARTS)
    private val FR = DoubleArray(PARTS * 9)
    private val C = FloatArray(3)
    private val UV = FloatArray(4)
    private val WX = DoubleArray(8)
    private val WY = DoubleArray(8)
    private val WZ = DoubleArray(8)
    private val PX = DoubleArray(12)
    private val PY = DoubleArray(12)
    private val PZ = DoubleArray(12)
    private val PU = DoubleArray(12)
    private val PV = DoubleArray(12)
    private val QX = DoubleArray(12)
    private val QY = DoubleArray(12)
    private val QZ = DoubleArray(12)
    private val QU = DoubleArray(12)
    private val QV = DoubleArray(12)
    private val L0 = normalize(0.2, 1.0, -0.7)
    private val L1 = normalize(-0.2, 1.0, 0.7)
    private val CAPE_C = DoubleArray(3)
    private val CAPE_R = DoubleArray(9)
    private val CAPE_PART = Part()
    private val ARMOR_TEXTURES = HashMap<String, ResourceLocation>()
    private val GLOW_LOOK = Look()
    private val SX = DoubleArray(12)
    private val SY = DoubleArray(12)
    private val SZ = DoubleArray(12)
    private val SA = DoubleArray(12)
    private val EDGES = arrayOf(
        intArrayOf(0, 1), intArrayOf(1, 2), intArrayOf(2, 3), intArrayOf(3, 0),
        intArrayOf(4, 5), intArrayOf(5, 6), intArrayOf(6, 7), intArrayOf(7, 4),
        intArrayOf(0, 4), intArrayOf(1, 5), intArrayOf(2, 6), intArrayOf(3, 7),
    )
    private val PARAMS = IntArray(LookTextures.P_COUNT)
    private val GLITCH_LOOK = Look()
    private val GLITCH_PARTS = newParts()
    private var hullPerDepth = 0.0
    private var hullBoilStep = 0L
    private var hullPart = 0
    private val SUV = FloatArray(2)
    private var lookSweep = false
    private var derivedReady = false
    private var platesTex = 0
    private var materialTilt = 0.0f

    @JvmStatic
    fun rest(s: Snapshot, parts: Array<Part>) {
        PlayerModel.frames(s.pose, FX, FY, FZ, FR)
        for (i in 0 until PARTS) {
            val p = parts[i]
            p.x = FX[i]
            p.y = FY[i]
            p.z = FZ[i]
            System.arraycopy(FR, i * 9, p.r, 0, 9)
            p.scale = 1.0f
            p.stretch = 1.0f
            p.alpha = 1.0f
            p.visible = true
            p.clip = false
            p.clip2 = false
            p.capColor = 0
        }
    }

    @JvmStatic
    fun newParts(): Array<Part> = Array(PARTS) { Part() }

    private fun normalize(x: Double, y: Double, z: Double): DoubleArray {
        val l = sqrt(x * x + y * y + z * z)
        return doubleArrayOf(x / l, y / l, z / l)
    }

    @JvmStatic
    fun draw(s: Snapshot?, parts: Array<Part>?, look: Look?, offX: Double, offY: Double, offZ: Double) {
        if (s == null || !s.valid || look!!.alpha <= 0.003f) {
            return
        }
        val all = parts!!
        if (look.kind != BodyLook.SKIN || look.sweepTo != null) {
            drawLooks(s, all, look, offX, offY, offZ)
            return
        }
        val mc = Minecraft.getMinecraft()
        var fading = look.alpha < 0.999f
        var i = 0
        while (i < PARTS && !fading) {
            fading = all[i].visible && all[i].alpha < 0.999f
            i++
        }
        val shader = look.dissolve >= 0.0f && DissolveShader.available()
        val lightmap = look.lit && look.lightmap
        Vfx.flush()
        if (lightmap) {
            mc.entityRenderer.enableLightmap()
            OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, (s.light and 0xFFFF).toFloat(), (s.light ushr 16).toFloat())
        }
        GlStateManager.enableAlpha()
        GlStateManager.alphaFunc(GL11.GL_GREATER, if (shader) 0.0f else 0.1f)
        try {
            if (fading) {
                RenderState.translucent(true)
                GlStateManager.colorMask(false, false, false, false)
                layers(s, all, look, offX, offY, offZ, false, true)
                Vfx.flush()
                GlStateManager.colorMask(true, true, true, true)
                RenderState.translucent(false)
            } else {
                RenderState.translucent(true)
            }
            if (shader) {
                DissolveShader.begin(look, s.pose.x - offX, s.pose.y - offY, s.pose.z - offZ)
            }
            layers(s, all, look, offX, offY, offZ, shader, false)
            Vfx.flush()
            if (shader) {
                DissolveShader.end()
            }
            if (look.glowAmount > 0.003f && look.dissolve < 0.0f) {
                RenderState.additive()
                GlStateManager.depthFunc(GL11.GL_LEQUAL)
                glowPass(s, all, look, offX, offY, offZ)
                Vfx.flush()
            }
        } finally {
            GlStateManager.alphaFunc(GL11.GL_GREATER, 0.1f)
            GlStateManager.disableAlpha()
            if (lightmap) {
                Vfx.flush()
                mc.entityRenderer.disableLightmap()
            }
            RenderState.translucent(false)
        }
        caps(s, all, look, offX, offY, offZ)
        if (look.heldItem && s.held != null && look.alpha > 0.6f && look.dissolve <= 0.0f) {
            val arm = all[PlayerModel.RIGHT_ARM]
            if (arm.visible && arm.alpha > 0.6f && !arm.clip && !arm.clip2 && arm.stretch == 1.0f) {
                heldItem(mc, s, arm, offX, offY, offZ)
            }
        }
    }

    private fun skinTexture(s: Snapshot): Int =
        texture(s.skin ?: DefaultPlayerSkin.getDefaultSkin(s.id ?: UUID(0L, 0L)))

    private fun layers(s: Snapshot, parts: Array<Part>, look: Look, offX: Double, offY: Double, offZ: Double, sweep: Boolean, depthOnly: Boolean) {
        val skin = skinTexture(s)
        for (i in 0 until PARTS) {
            val p = parts[i]
            if (!p.visible || p.alpha <= 0.003f) {
                continue
            }
            box(skin, PlayerModel.base(i, s.slim), p, 0.0f, 0.0f, s, look, offX, offY, offZ, -1, sweep, depthOnly)
            if (look.wear) {
                box(skin, PlayerModel.wear(i, s.slim), p, 0.0f, 0.0f, s, look, offX, offY, offZ, -1, sweep, depthOnly)
            }
        }
        if (look.armor) {
            for (slot in 0 until 4) {
                val stack = s.armor[slot]
                if (stack == null || stack.item !is ItemArmor) {
                    continue
                }
                armorSlot(s, parts, look, stack, slot, offX, offY, offZ, sweep, depthOnly)
            }
        }
        val capeSkin = s.cape
        if (look.cape && capeSkin != null) {
            val body = parts[PlayerModel.BODY]
            if (body.visible && body.alpha > 0.003f && !body.clip && !body.clip2) {
                PlayerModel.capeFrame(body.r, body.x, body.y, body.z, look.capeTilt, s.pose.sneaking, CAPE_C, CAPE_R)
                val cape = CAPE_PART
                cape.copy(body)
                cape.x = CAPE_C[0]
                cape.y = CAPE_C[1]
                cape.z = CAPE_C[2]
                System.arraycopy(CAPE_R, 0, cape.r, 0, 9)
                Vfx.flush()
                box(texture(capeSkin), PlayerModel.CAPE, cape, 0.0f, 0.0f, s, look, offX, offY, offZ, -1, sweep, depthOnly)
            }
        }
    }

    private fun armorSlot(
        s: Snapshot,
        parts: Array<Part>,
        look: Look,
        stack: ItemStack,
        slot: Int,
        offX: Double,
        offY: Double,
        offZ: Double,
        sweep: Boolean,
        depthOnly: Boolean,
    ) {
        val item = stack.item as ItemArmor
        val legs = slot == 1
        val forgeSlot = if (legs) 2 else 1
        val tex = armorTexture(s, stack, forgeSlot, legs, null)
        val color = item.getColor(stack)
        val tint = if (color == -1) -1 else 0xFF000000.toInt() or color
        for (pass in 0 until (if (color == -1) 1 else 2)) {
            val t = if (pass == 0) tex else armorTexture(s, stack, forgeSlot, legs, "overlay")
            val id = texture(t)
            Vfx.flush()
            for (i in 0 until PARTS) {
                val p = parts[i]
                if (!p.visible || p.alpha <= 0.003f || !PlayerModel.armorCovers(slot, i)) {
                    continue
                }
                val b = PlayerModel.armor(i, legs)
                val dx = PlayerModel.armorOffsetX(i, s.slim)
                val dy = PlayerModel.armorOffsetY(i, s.slim)
                box(id, b, p, dx, dy, s, look, offX, offY, offZ, if (pass == 0) tint else -1, sweep, depthOnly)
                if (slot == 3 && i == PlayerModel.HEAD) {
                    box(id, PlayerModel.HELMET_OVERLAY, p, dx, dy, s, look, offX, offY, offZ, if (pass == 0) tint else -1, sweep, depthOnly)
                }
            }
        }
    }

    private fun armorTexture(s: Snapshot, stack: ItemStack, slot: Int, legs: Boolean, type: String?): ResourceLocation {
        val item = stack.item as ItemArmor
        var texture = item.getArmorMaterial().getName()
        var domain = "minecraft"
        val idx = texture.indexOf(':')
        if (idx != -1) {
            domain = texture.substring(0, idx)
            texture = texture.substring(idx + 1)
        }
        val path = String.format("%s:textures/models/armor/%s_layer_%d%s.png", domain, texture, if (legs) 2 else 1, if (type == null) "" else "_$type")
        return ARMOR_TEXTURES[path] ?: ResourceLocation(path).also { ARMOR_TEXTURES[path] = it }
    }

    @JvmStatic
    fun texture(r: ResourceLocation): Int {
        val mc = Minecraft.getMinecraft()
        var t = mc.textureManager.getTexture(r)
        if (t == null) {
            mc.textureManager.bindTexture(r)
            Vfx.resetTextureBinding()
            t = mc.textureManager.getTexture(r)
        }
        return t?.glTextureId ?: Textures.WHITE
    }

    private fun box(
        texture: Int,
        b: PlayerModel.Box,
        p: Part,
        dx: Float,
        dy: Float,
        s: Snapshot,
        look: Look,
        offX: Double,
        offY: Double,
        offZ: Double,
        tint: Int,
        sweep: Boolean,
        depthOnly: Boolean,
    ) {
        val bcx = b.cx() - dx
        val bcy = b.cy() - dy
        val bcz = b.cz()
        val k = PlayerModel.PIXEL * p.scale.toDouble()
        for (c in 0 until 8) {
            PlayerModel.corner(b, c, C)
            val lx = (C[0] - bcx).toDouble() * k
            val ly = (C[1] - bcy).toDouble() * k
            val lz = (C[2] - bcz).toDouble() * k
            var wx = p.x + p.r[0] * lx + p.r[1] * ly + p.r[2] * lz
            var wy = p.y + p.r[3] * lx + p.r[4] * ly + p.r[5] * lz
            var wz = p.z + p.r[6] * lx + p.r[7] * ly + p.r[8] * lz
            if (p.stretch != 1.0f) {
                val d = (wx - p.ox) * p.sx + (wy - p.oy) * p.sy + (wz - p.oz) * p.sz
                val e = d * (p.stretch - 1.0f).toDouble()
                wx += p.sx * e
                wy += p.sy * e
                wz += p.sz * e
            }
            WX[c] = wx
            WY[c] = wy
            WZ[c] = wz
        }
        val cam = Vfx.camera()
        val alpha = look.alpha * p.alpha
        for (f in 0 until 6) {
            val fc = PlayerModel.FACE_CORNERS[f]
            val ax = WX[fc[1]] - WX[fc[0]]
            val ay = WY[fc[1]] - WY[fc[0]]
            val az = WZ[fc[1]] - WZ[fc[0]]
            val bx = WX[fc[3]] - WX[fc[0]]
            val by = WY[fc[3]] - WY[fc[0]]
            val bz = WZ[fc[3]] - WZ[fc[0]]
            var nx = ay * bz - az * by
            var ny = az * bx - ax * bz
            var nz = ax * by - ay * bx
            val mx = (WX[fc[0]] + WX[fc[2]]) * 0.5
            val my = (WY[fc[0]] + WY[fc[2]]) * 0.5
            val mz = (WZ[fc[0]] + WZ[fc[2]]) * 0.5
            val cx8 = (WX[0] + WX[6]) * 0.5
            val cy8 = (WY[0] + WY[6]) * 0.5
            val cz8 = (WZ[0] + WZ[6]) * 0.5
            if (nx * (mx - cx8) + ny * (my - cy8) + nz * (mz - cz8) < 0.0) {
                nx = -nx
                ny = -ny
                nz = -nz
            }
            val nl = sqrt(nx * nx + ny * ny + nz * nz)
            if (nl < 1.0E-12) {
                continue
            }
            nx /= nl
            ny /= nl
            nz /= nl
            val vx = mx - offX - cam.posX
            val vy = my - offY - cam.posY
            val vz = mz - offZ - cam.posZ
            if (nx * vx + ny * vy + nz * vz > 0.0 && !p.clip && !p.clip2) {
                continue
            }
            PlayerModel.faceUV(b, f, UV)
            val u1 = (UV[0] / b.texW.toFloat()).toDouble()
            val v1 = (UV[1] / b.texH.toFloat()).toDouble()
            val u2 = (UV[2] / b.texW.toFloat()).toDouble()
            val v2 = (UV[3] / b.texH.toFloat()).toDouble()
            for (k2 in 0 until 4) {
                val c = fc[k2]
                PX[k2] = WX[c]
                PY[k2] = WY[c]
                PZ[k2] = WZ[c]
                PU[k2] = if (k2 == 0 || k2 == 3) u2 else u1
                PV[k2] = if (k2 <= 1) v1 else v2
            }
            var n = 4
            if (p.clip) {
                n = clip(n, p.cnx, p.cny, p.cnz, p.cd)
                if (n < 3) {
                    continue
                }
            }
            if (p.clip2) {
                n = clip(n, p.c2x, p.c2y, p.c2z, p.c2d)
                if (n < 3) {
                    continue
                }
            }
            val color = if (depthOnly) -1 else faceColor(look, tint, nx, ny, nz, alpha)
            emit(texture, n, color, look, sweep, offX, offY, offZ)
        }
    }

    private fun faceColor(look: Look, tint: Int, nx: Double, ny: Double, nz: Double, alpha: Float): Int {
        var shade = 1.0f
        if (look.lit) {
            val d0 = max(0.0, nx * L0[0] + ny * L0[1] + nz * L0[2])
            val d1 = max(0.0, nx * L1[0] + ny * L1[1] + nz * L1[2])
            shade = min(1.0, 0.4 + 0.6 * (d0 + d1)).toFloat()
        }
        var r = ((tint shr 16) and 0xFF).toFloat() / 255.0f
        var g = ((tint shr 8) and 0xFF).toFloat() / 255.0f
        var b = (tint and 0xFF).toFloat() / 255.0f
        if (look.tintAmount > 0.0f) {
            val k = look.tintAmount
            r *= 1.0f + (((look.tint shr 16) and 0xFF).toFloat() / 255.0f - 1.0f) * k
            g *= 1.0f + (((look.tint shr 8) and 0xFF).toFloat() / 255.0f - 1.0f) * k
            b *= 1.0f + ((look.tint and 0xFF).toFloat() / 255.0f - 1.0f) * k
        }
        val ri = min(255, Math.round(r * shade * 255.0f))
        val gi = min(255, Math.round(g * shade * 255.0f))
        val bi = min(255, Math.round(b * shade * 255.0f))
        val ai = max(0, min(255, Math.round(alpha * 255.0f)))
        return (ai shl 24) or (ri shl 16) or (gi shl 8) or bi
    }

    private fun emit(texture: Int, n: Int, color: Int, look: Look?, sweep: Boolean, offX: Double, offY: Double, offZ: Double) {
        var k = 1
        while (k + 1 < n) {
            val a = 0
            val b = k
            val c = k + 1
            val ca = if (sweep) sweepColor(look!!, color, a) else color
            val cb = if (sweep) sweepColor(look!!, color, b) else color
            val cc = if (sweep) sweepColor(look!!, color, c) else color
            Vfx.quadUV(
                texture,
                PX[a] - offX, PY[a] - offY, PZ[a] - offZ, PU[a], PV[a], ca,
                PX[b] - offX, PY[b] - offY, PZ[b] - offZ, PU[b], PV[b], cb,
                PX[c] - offX, PY[c] - offY, PZ[c] - offZ, PU[c], PV[c], cc,
                PX[c] - offX, PY[c] - offY, PZ[c] - offZ, PU[c], PV[c], cc,
            )
            k++
        }
    }

    private fun sweepColor(look: Look, color: Int, i: Int): Int {
        val d = PX[i] * look.sweepX + PY[i] * look.sweepY + PZ[i] * look.sweepZ
        val t = (d - look.sweepFrom) / max(0.001, look.sweepLength)
        val a = 1 + Math.round(254.0 * max(0.0, min(1.0, t))).toInt()
        return (color and 0xFFFFFF) or (a shl 24)
    }

    private fun clip(n: Int, nx: Double, ny: Double, nz: Double, d: Double): Int {
        var m = 0
        for (i in 0 until n) {
            val j = (i + 1) % n
            val di = PX[i] * nx + PY[i] * ny + PZ[i] * nz - d
            val dj = PX[j] * nx + PY[j] * ny + PZ[j] * nz - d
            if (di >= 0.0) {
                put(m++, i, i, 0.0)
            }
            if ((di >= 0.0) == (dj >= 0.0)) {
                continue
            }
            val t = di / (di - dj)
            put(m++, i, j, t)
        }
        for (i in 0 until m) {
            PX[i] = QX[i]
            PY[i] = QY[i]
            PZ[i] = QZ[i]
            PU[i] = QU[i]
            PV[i] = QV[i]
        }
        return m
    }

    private fun put(m: Int, i: Int, j: Int, t: Double) {
        QX[m] = PX[i] + (PX[j] - PX[i]) * t
        QY[m] = PY[i] + (PY[j] - PY[i]) * t
        QZ[m] = PZ[i] + (PZ[j] - PZ[i]) * t
        QU[m] = PU[i] + (PU[j] - PU[i]) * t
        QV[m] = PV[i] + (PV[j] - PV[i]) * t
    }

    private fun glowPass(s: Snapshot, parts: Array<Part>, look: Look, offX: Double, offY: Double, offZ: Double) {
        val g = GLOW_LOOK
        g.alpha = look.alpha * look.glowAmount
        g.lit = false
        g.tint = look.glow
        g.tintAmount = 1.0f
        g.armor = look.armor
        g.wear = look.wear
        g.cape = look.cape
        val skin = skinTexture(s)
        for (i in 0 until PARTS) {
            val p = parts[i]
            if (!p.visible || !(p.alpha > 0.003f)) {
                continue
            }
            box(skin, PlayerModel.base(i, s.slim), p, 0.0f, 0.0f, s, g, offX, offY, offZ, -1, false, false)
        }
    }

    private fun caps(s: Snapshot, parts: Array<Part>, look: Look, offX: Double, offY: Double, offZ: Double) {
        var any = false
        for (p in parts) {
            any = any or (p.visible && (p.clip || p.clip2) && p.capColor != 0 && p.alpha > 0.003f)
        }
        if (!any) {
            return
        }
        RenderState.additive()
        for (i in 0 until PARTS) {
            val p = parts[i]
            if (!p.visible || p.capColor == 0 || p.alpha <= 0.003f) {
                continue
            }
            val b = PlayerModel.base(i, s.slim)
            if (p.clip) {
                capOf(p, b, look, offX, offY, offZ, p.cnx, p.cny, p.cnz, p.cd, p.clip2, p.c2x, p.c2y, p.c2z, p.c2d)
            }
            if (p.clip2) {
                capOf(p, b, look, offX, offY, offZ, p.c2x, p.c2y, p.c2z, p.c2d, p.clip, p.cnx, p.cny, p.cnz, p.cd)
            }
        }
        Vfx.flush()
    }

    private fun capOf(
        p: Part,
        b: PlayerModel.Box,
        look: Look,
        offX: Double,
        offY: Double,
        offZ: Double,
        pnx: Double,
        pny: Double,
        pnz: Double,
        pd: Double,
        other: Boolean,
        onx: Double,
        ony: Double,
        onz: Double,
        od: Double,
    ) {
        val k = PlayerModel.PIXEL * p.scale.toDouble()
        for (c in 0 until 8) {
            PlayerModel.corner(b, c, C)
            val lx = (C[0] - b.cx()).toDouble() * k
            val ly = (C[1] - b.cy()).toDouble() * k
            val lz = (C[2] - b.cz()).toDouble() * k
            WX[c] = p.x + p.r[0] * lx + p.r[1] * ly + p.r[2] * lz
            WY[c] = p.y + p.r[3] * lx + p.r[4] * ly + p.r[5] * lz
            WZ[c] = p.z + p.r[6] * lx + p.r[7] * ly + p.r[8] * lz
        }
        var n = 0
        for (e in EDGES) {
            val da = WX[e[0]] * pnx + WY[e[0]] * pny + WZ[e[0]] * pnz - pd
            val db = WX[e[1]] * pnx + WY[e[1]] * pny + WZ[e[1]] * pnz - pd
            if ((da >= 0.0) == (db >= 0.0)) {
                continue
            }
            val t = da / (da - db)
            SX[n] = WX[e[0]] + (WX[e[1]] - WX[e[0]]) * t
            SY[n] = WY[e[0]] + (WY[e[1]] - WY[e[0]]) * t
            SZ[n] = WZ[e[0]] + (WZ[e[1]] - WZ[e[0]]) * t
            n++
        }
        if (n < 3) {
            return
        }
        var cx = 0.0
        var cy = 0.0
        var cz = 0.0
        for (i in 0 until n) {
            cx += SX[i]
            cy += SY[i]
            cz += SZ[i]
        }
        cx /= n.toDouble()
        cy /= n.toDouble()
        cz /= n.toDouble()
        var ux: Double
        var uy: Double
        var uz: Double
        if (abs(pny) < 0.9) {
            ux = pnz
            uy = 0.0
            uz = -pnx
        } else {
            ux = 0.0
            uy = -pnz
            uz = pny
        }
        val ul = sqrt(ux * ux + uy * uy + uz * uz)
        uz /= ul
        uy /= ul
        val vx = pny * uz - pnz * uy
        ux /= ul
        val vy = pnz * ux - pnx * uz
        val vz = pnx * uy - pny * ux
        for (i in 0 until n) {
            val dx = SX[i] - cx
            val dy = SY[i] - cy
            val dz = SZ[i] - cz
            SA[i] = Math.atan2(dx * vx + dy * vy + dz * vz, dx * ux + dy * uy + dz * uz)
        }
        for (i in 1 until n) {
            var j = i
            while (j > 0 && SA[j] < SA[j - 1]) {
                swap(j, j - 1)
                j--
            }
        }
        if (other) {
            for (i in 0 until n) {
                PX[i] = SX[i]
                PY[i] = SY[i]
                PZ[i] = SZ[i]
                PU[i] = 0.0
                PV[i] = 0.0
            }
            n = clip(n, onx, ony, onz, od)
            if (n < 3) {
                return
            }
            cx = 0.0
            cy = 0.0
            cz = 0.0
            for (i in 0 until n) {
                SX[i] = PX[i]
                SY[i] = PY[i]
                SZ[i] = PZ[i]
                cx += SX[i]
                cy += SY[i]
                cz += SZ[i]
            }
            cx /= n.toDouble()
            cy /= n.toDouble()
            cz /= n.toDouble()
        }
        val color = ColorUtil.mulAlpha(p.capColor, look.alpha * p.alpha)
        val core = ColorUtil.mulAlpha(ColorUtil.core(p.capColor), look.alpha * p.alpha)
        for (i in 0 until n) {
            val j = (i + 1) % n
            Vfx.quadUV(
                Textures.WHITE,
                cx - offX, cy - offY, cz - offZ, 0.5, 0.5, core,
                SX[i] - offX, SY[i] - offY, SZ[i] - offZ, 0.5, 0.5, color,
                SX[j] - offX, SY[j] - offY, SZ[j] - offZ, 0.5, 0.5, color,
                SX[j] - offX, SY[j] - offY, SZ[j] - offZ, 0.5, 0.5, color,
            )
        }
    }

    private fun swap(a: Int, b: Int) {
        var t = SX[a]
        SX[a] = SX[b]
        SX[b] = t
        t = SY[a]
        SY[a] = SY[b]
        SY[b] = t
        t = SZ[a]
        SZ[a] = SZ[b]
        SZ[b] = t
        t = SA[a]
        SA[a] = SA[b]
        SA[b] = t
    }

    @JvmStatic
    fun sweepCrossfades(): Boolean = !BodyLookShader.usable()

    private fun drawLooks(s: Snapshot, parts: Array<Part>, look: Look, offX: Double, offY: Double, offZ: Double) {
        val mc = Minecraft.getMinecraft()
        val a = look.kind
        val b = look.sweepTo
        val t = if (b == null) 0.0f else max(0.0f, min(1.0f, look.sweep))
        if (b == null || t <= 0.0f) {
            one(s, parts, look, a, 0, 1.0f, offX, offY, offZ)
        } else if (t >= 1.0f) {
            one(s, parts, look, b, 0, 1.0f, offX, offY, offZ)
        } else if (BodyLookShader.usable() && !look.crossfade) {
            one(s, parts, look, a, -1, 1.0f, offX, offY, offZ)
            one(s, parts, look, b, 1, 1.0f, offX, offY, offZ)
        } else {
            one(s, parts, look, a, 0, 1.0f - t, offX, offY, offZ)
            one(s, parts, look, b, 0, t, offX, offY, offZ)
        }
        val itemLook = if (b != null && t >= 0.5f) b else a
        if (look.heldItem && s.held != null && look.alpha > 0.6f && look.dissolve <= 0.0f && itemLook != BodyLook.GLITCH) {
            val arm = parts[PlayerModel.RIGHT_ARM]
            if (arm.visible && arm.alpha > 0.6f && !arm.clip && !arm.clip2 && arm.stretch == 1.0f) {
                val shaded = itemLook != BodyLook.SKIN && ItemLookShader.usable()
                heldItem(mc, s, arm, offX, offY, offZ, if (shaded) itemLook else null, look)
            }
        }
    }

    private fun hullScale(look: Look) {
        val cam = Vfx.camera()
        val scaleY = if (cam.projectionScaleY > 0.1) cam.projectionScaleY else 1.428
        hullPerDepth = look.outlineWidth.toDouble() / 1080.0 * 2.0 / scaleY
        hullBoilStep = if (look.outlineBoilRate > 0.0f) floor(look.now.toDouble() / 1.0E9 * look.outlineBoilRate.toDouble()).toLong() else 0L
    }

    private fun one(
        s: Snapshot,
        parts: Array<Part>,
        look: Look,
        kind: BodyLook,
        side: Int,
        share: Float,
        offX: Double,
        offY: Double,
        offZ: Double,
    ) {
        var alpha = look.alpha * share
        if (alpha <= 0.003f) {
            return
        }
        if (kind == BodyLook.GLITCH) {
            glitch(s, parts, look, alpha, offX, offY, offZ)
            return
        }
        if (kind == BodyLook.MATERIAL && side == 0) {
            material(s, parts, look, alpha, offX, offY, offZ)
            return
        }
        var dissolve = look.dissolve >= 0.0f && side == 0
        if (dissolve && !DissolveShader.available()) {
            alpha *= 1.0f - max(0.0f, min(1.0f, look.dissolve))
            dissolve = false
            if (alpha <= 0.003f) {
                return
            }
        }
        var erase = look.eraseStrokes > 0 && side == 0 && !dissolve
        if (erase && !EraseShader.available()) {
            val strokes = min(EraseShader.STROKES, look.eraseStrokes)
            var gone = 0.0f
            for (i in 0 until strokes) {
                gone += if (look.eraseDone[i] >= 1.0f) 1.0f else 0.0f
            }
            alpha *= 1.0f - gone / strokes.toFloat()
            erase = false
            if (alpha <= 0.003f) {
                return
            }
        }
        val mc = Minecraft.getMinecraft()
        val lightmap = kind == BodyLook.SKIN && look.lit && look.lightmap
        if (dissolve) {
            dissolving(s, parts, look, kind, alpha, lightmap, offX, offY, offZ)
            return
        }
        if (erase) {
            erasing(s, parts, look, kind, alpha, lightmap, offX, offY, offZ)
            return
        }
        var fading = alpha < 0.999f || kind.seeThrough()
        var i = 0
        while (i < PARTS && !fading) {
            fading = parts[i].visible && parts[i].alpha < 0.999f
            i++
        }
        val cam = Vfx.camera()
        hullScale(look)
        Vfx.flush()
        if (lightmap) {
            mc.entityRenderer.enableLightmap()
            OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, (s.light and 0xFFFF).toFloat(), (s.light ushr 16).toFloat())
        }
        GlStateManager.enableAlpha()
        GlStateManager.alphaFunc(GL11.GL_GREATER, if (side != 0) 0.0f else 0.1f)
        val shader = side != 0
        try {
            if (shader) {
                BodyLookShader.begin(
                    cam,
                    look.sweepMode,
                    look.sweepOX - offX,
                    look.sweepOY - offY,
                    look.sweepOZ - offZ,
                    look.sweepSpan,
                    look.sweep,
                    look.sweepNoise,
                    look.sweepEdge,
                    look.sweepEdgeColor,
                    side,
                    lightmap,
                    0.1f,
                )
            }
            if (fading) {
                RenderState.translucent(true)
                GlStateManager.colorMask(false, false, false, false)
                layersLook(s, parts, look, kind, L_DEPTH, alpha, offX, offY, offZ)
                Vfx.flush()
                GlStateManager.colorMask(true, true, true, true)
                RenderState.translucent(false)
            } else {
                RenderState.translucent(true)
            }
            layersLook(s, parts, look, kind, if (kind == BodyLook.MATERIAL) L_MATCAP else L_LOOK, alpha, offX, offY, offZ)
            Vfx.flush()
            if (kind.outlined() && look.outlineWidth > 0.0f) {
                RenderState.translucent(!fading)
                layersLook(s, parts, look, kind, L_HULL, alpha, offX, offY, offZ)
                Vfx.flush()
            }
            if (kind == BodyLook.SKETCH && look.hatching > 0.003f) {
                RenderState.translucent(false)
                layersLook(s, parts, look, kind, L_HATCH, alpha, offX, offY, offZ)
                Vfx.flush()
            }
            if (kind == BodyLook.SHADOW && look.embers > 0.003f) {
                RenderState.additive()
                layersLook(s, parts, look, kind, L_EMBERS, alpha, offX, offY, offZ)
                Vfx.flush()
            }
        } finally {
            if (shader) {
                Vfx.flush()
                BodyLookShader.end()
            }
            GlStateManager.alphaFunc(GL11.GL_GREATER, 0.1f)
            GlStateManager.disableAlpha()
            if (lightmap) {
                Vfx.flush()
                mc.entityRenderer.disableLightmap()
            }
            RenderState.translucent(false)
        }
    }

    private fun dissolving(
        s: Snapshot,
        parts: Array<Part>,
        look: Look,
        kind: BodyLook,
        alpha: Float,
        lightmap: Boolean,
        offX: Double,
        offY: Double,
        offZ: Double,
    ) {
        val mc = Minecraft.getMinecraft()
        hullScale(look)
        Vfx.flush()
        if (lightmap) {
            mc.entityRenderer.enableLightmap()
            OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, (s.light and 0xFFFF).toFloat(), (s.light ushr 16).toFloat())
        }
        GlStateManager.enableAlpha()
        GlStateManager.alphaFunc(GL11.GL_GREATER, 0.0f)
        val before = look.alpha
        look.alpha = alpha
        try {
            RenderState.translucent(true)
            DissolveShader.begin(look, s.pose.x - offX, s.pose.y - offY, s.pose.z - offZ, lightmap)
            lookSweep = true
            try {
                layersLook(s, parts, look, kind, L_LOOK, alpha, offX, offY, offZ)
                Vfx.flush()
                if (kind.outlined() && look.outlineWidth > 0.0f) {
                    layersLook(s, parts, look, kind, L_HULL, alpha, offX, offY, offZ)
                    Vfx.flush()
                }
                if (kind == BodyLook.SHADOW && look.embers > 0.003f) {
                    RenderState.additive()
                    layersLook(s, parts, look, kind, L_EMBERS, alpha, offX, offY, offZ)
                    Vfx.flush()
                }
            } finally {
                lookSweep = false
                DissolveShader.end()
            }
        } finally {
            look.alpha = before
            GlStateManager.alphaFunc(GL11.GL_GREATER, 0.1f)
            GlStateManager.disableAlpha()
            if (lightmap) {
                Vfx.flush()
                mc.entityRenderer.disableLightmap()
            }
            RenderState.translucent(false)
        }
    }

    private fun erasing(
        s: Snapshot,
        parts: Array<Part>,
        look: Look,
        kind: BodyLook,
        alpha: Float,
        lightmap: Boolean,
        offX: Double,
        offY: Double,
        offZ: Double,
    ) {
        val mc = Minecraft.getMinecraft()
        hullScale(look)
        Vfx.flush()
        if (lightmap) {
            mc.entityRenderer.enableLightmap()
            OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, (s.light and 0xFFFF).toFloat(), (s.light ushr 16).toFloat())
        }
        GlStateManager.enableAlpha()
        GlStateManager.alphaFunc(GL11.GL_GREATER, 0.0f)
        try {
            RenderState.translucent(true)
            EraseShader.begin(
                look.eraseOX - offX,
                look.eraseOY - offY,
                look.eraseOZ - offZ,
                look.eraseRX,
                look.eraseRY,
                look.eraseRZ,
                look.eraseUX,
                look.eraseUY,
                look.eraseUZ,
                look.eraseSeg,
                look.eraseRadius,
                look.eraseDone,
            )
            try {
                layersLook(s, parts, look, kind, L_LOOK, alpha, offX, offY, offZ)
                Vfx.flush()
                if (kind.outlined() && look.outlineWidth > 0.0f) {
                    layersLook(s, parts, look, kind, L_HULL, alpha, offX, offY, offZ)
                    Vfx.flush()
                }
                if (kind == BodyLook.SKETCH && look.hatching > 0.003f) {
                    RenderState.translucent(false)
                    layersLook(s, parts, look, kind, L_HATCH, alpha, offX, offY, offZ)
                    Vfx.flush()
                }
            } finally {
                EraseShader.end()
            }
        } finally {
            GlStateManager.alphaFunc(GL11.GL_GREATER, 0.1f)
            GlStateManager.disableAlpha()
            if (lightmap) {
                Vfx.flush()
                mc.entityRenderer.disableLightmap()
            }
            RenderState.translucent(false)
        }
    }

    private fun layersLook(s: Snapshot, parts: Array<Part>, look: Look, kind: BodyLook, mode: Int, alpha: Float, offX: Double, offY: Double, offZ: Double) {
        val skinRl = s.skin ?: DefaultPlayerSkin.getDefaultSkin(s.id ?: UUID(0L, 0L))
        val skinTex = textureFor(skinRl, kind, mode, if (s.slim) LookTextures.SKIN_SLIM else LookTextures.SKIN_WIDE, look)
        val fallbackTint = if (mode == L_LOOK && skinTex >= 0 && kind.derived() && !derivedReady) standIn(kind) else -1
        for (i in 0 until PARTS) {
            val p = parts[i]
            if (!p.visible || p.alpha <= 0.003f) {
                continue
            }
            hullPart = i
            lookBox(skinTex, PlayerModel.base(i, s.slim), p, 0.0f, 0.0f, look, kind, mode, alpha, offX, offY, offZ, fallbackTint)
            if (look.wear && mode != L_HULL) {
                lookBox(skinTex, PlayerModel.wear(i, s.slim), p, 0.0f, 0.0f, look, kind, mode, alpha, offX, offY, offZ, fallbackTint)
            }
        }
        if (look.armor && mode != L_HATCH) {
            for (slot in 0 until 4) {
                val stack = s.armor[slot]
                if (stack == null || stack.item !is ItemArmor) {
                    continue
                }
                val item = stack.item as ItemArmor
                val legs = slot == 1
                val forgeSlot = if (legs) 2 else 1
                val color = item.getColor(stack)
                val tint = if (color == -1) -1 else 0xFF000000.toInt() or color
                for (pass in 0 until (if (color == -1) 1 else 2)) {
                    val rl = armorTexture(s, stack, forgeSlot, legs, if (pass == 0) null else "overlay")
                    val tex = textureFor(rl, kind, mode, if (legs) LookTextures.ARMOR_2 else LookTextures.ARMOR_1, look)
                    var t = if (pass == 0) tint else -1
                    if (mode == L_LOOK && kind.derived() && !derivedReady) {
                        t = ColorUtil.multiply(t, standIn(kind))
                    }
                    Vfx.flush()
                    for (i in 0 until PARTS) {
                        val p = parts[i]
                        if (!p.visible || p.alpha <= 0.003f || !PlayerModel.armorCovers(slot, i)) {
                            continue
                        }
                        hullPart = i + PARTS
                        val b = PlayerModel.armor(i, legs)
                        val dx = PlayerModel.armorOffsetX(i, s.slim)
                        val dy = PlayerModel.armorOffsetY(i, s.slim)
                        lookBox(tex, b, p, dx, dy, look, kind, mode, alpha, offX, offY, offZ, t)
                        if (slot == 3 && i == PlayerModel.HEAD) {
                            lookBox(tex, PlayerModel.HELMET_OVERLAY, p, dx, dy, look, kind, mode, alpha, offX, offY, offZ, t)
                        }
                    }
                }
            }
        }
        val capeSkin = s.cape
        if (look.cape && capeSkin != null && mode != L_HATCH) {
            val body = parts[PlayerModel.BODY]
            if (body.visible && body.alpha > 0.003f && !body.clip && !body.clip2) {
                PlayerModel.capeFrame(body.r, body.x, body.y, body.z, look.capeTilt, s.pose.sneaking, CAPE_C, CAPE_R)
                val cape = CAPE_PART
                cape.copy(body)
                cape.x = CAPE_C[0]
                cape.y = CAPE_C[1]
                cape.z = CAPE_C[2]
                System.arraycopy(CAPE_R, 0, cape.r, 0, 9)
                Vfx.flush()
                hullPart = PARTS * 2
                val tex = textureFor(capeSkin, kind, mode, LookTextures.CAPE, look)
                val tint = if (mode == L_LOOK && kind.derived() && !derivedReady) standIn(kind) else -1
                lookBox(tex, PlayerModel.CAPE, cape, 0.0f, 0.0f, look, kind, mode, alpha, offX, offY, offZ, tint)
            }
        }
    }

    private fun textureFor(rl: ResourceLocation, kind: BodyLook, mode: Int, texKind: Int, look: Look): Int {
        derivedReady = true
        return when (mode) {
            L_HULL -> Textures.WHITE
            L_HATCH -> LookTextures.hatch()
            L_MATCAP -> Matcaps.texture(look.material, look.finish, false)
            L_EMBERS -> {
                System.arraycopy(look.params, 0, PARAMS, 0, PARAMS.size)
                PARAMS[LookTextures.P_KIND] = texKind
                PARAMS[LookTextures.P_EMBERS] = 1
                LookTextures.get(rl, BodyLook.SHADOW, PARAMS)
            }
            L_LOOK -> {
                if (kind.derived()) {
                    System.arraycopy(look.params, 0, PARAMS, 0, PARAMS.size)
                    PARAMS[LookTextures.P_KIND] = texKind
                    PARAMS[LookTextures.P_EMBERS] = 0
                    val id = LookTextures.get(rl, kind, PARAMS)
                    if (id >= 0) {
                        return id
                    }
                    derivedReady = false
                }
                texture(rl)
            }
            else -> texture(rl)
        }
    }

    private fun standIn(kind: BodyLook): Int = when (kind) {
        BodyLook.INK -> 0xFF9A9894.toInt()
        BodyLook.SKETCH -> 0xFFE8E4DC.toInt()
        BodyLook.GLASS -> 0xFFB8D4FF.toInt()
        BodyLook.PAPER -> 0xFFF0E6D6.toInt()
        BodyLook.SHADOW -> 0xFF2E2226.toInt()
        else -> -1
    }

    private fun lookBox(
        texture: Int,
        b: PlayerModel.Box,
        p: Part,
        dx: Float,
        dy: Float,
        look: Look,
        kind: BodyLook,
        mode: Int,
        alpha: Float,
        offX: Double,
        offY: Double,
        offZ: Double,
        tint: Int,
    ) {
        if (texture < 0) {
            return
        }
        val bcx = b.cx() - dx
        val bcy = b.cy() - dy
        val bcz = b.cz()
        val k = PlayerModel.PIXEL * p.scale.toDouble()
        val cam = Vfx.camera()
        var grow = 0.0
        if (mode == L_HULL) {
            val depth = (p.x - offX - cam.posX) * cam.forwardX + (p.y - offY - cam.posY) * cam.forwardY + (p.z - offZ - cam.posZ) * cam.forwardZ
            grow = hullPerDepth * max(0.05, depth)
            if (look.outlineBoil > 0.0f) {
                var h = hullPart * 668265261 + hullBoilStep.toInt() * 374761393
                h = h xor (h ushr 15)
                h *= -2048144789
                h = h xor (h ushr 13)
                grow *= 1.0 + look.outlineBoil.toDouble() * (((h ushr 8) and 0xFFFF).toDouble() / 65535.0 - 0.5) * 1.1
            }
        }
        for (c in 0 until 8) {
            PlayerModel.corner(b, c, C)
            var lx = (C[0] - bcx).toDouble() * k
            var ly = (C[1] - bcy).toDouble() * k
            var lz = (C[2] - bcz).toDouble() * k
            if (grow > 0.0) {
                lx += Math.signum(lx) * grow
                ly += Math.signum(ly) * grow
                lz += Math.signum(lz) * grow
            }
            var wx = p.x + p.r[0] * lx + p.r[1] * ly + p.r[2] * lz
            var wy = p.y + p.r[3] * lx + p.r[4] * ly + p.r[5] * lz
            var wz = p.z + p.r[6] * lx + p.r[7] * ly + p.r[8] * lz
            if (p.stretch != 1.0f) {
                val d = (wx - p.ox) * p.sx + (wy - p.oy) * p.sy + (wz - p.oz) * p.sz
                val e = d * (p.stretch - 1.0f).toDouble()
                wx += p.sx * e
                wy += p.sy * e
                wz += p.sz * e
            }
            WX[c] = wx
            WY[c] = wy
            WZ[c] = wz
        }
        val a = alpha * p.alpha
        val cx8 = (WX[0] + WX[6]) * 0.5
        val cy8 = (WY[0] + WY[6]) * 0.5
        val cz8 = (WZ[0] + WZ[6]) * 0.5
        for (f in 0 until 6) {
            val fc = PlayerModel.FACE_CORNERS[f]
            val ax = WX[fc[1]] - WX[fc[0]]
            val ay = WY[fc[1]] - WY[fc[0]]
            val az = WZ[fc[1]] - WZ[fc[0]]
            val bx = WX[fc[3]] - WX[fc[0]]
            val by = WY[fc[3]] - WY[fc[0]]
            val bz = WZ[fc[3]] - WZ[fc[0]]
            var nx = ay * bz - az * by
            var ny = az * bx - ax * bz
            var nz = ax * by - ay * bx
            val mx = (WX[fc[0]] + WX[fc[2]]) * 0.5
            val my = (WY[fc[0]] + WY[fc[2]]) * 0.5
            val mz = (WZ[fc[0]] + WZ[fc[2]]) * 0.5
            if (nx * (mx - cx8) + ny * (my - cy8) + nz * (mz - cz8) < 0.0) {
                nx = -nx
                ny = -ny
                nz = -nz
            }
            val nl = sqrt(nx * nx + ny * ny + nz * nz)
            if (nl < 1.0E-12) {
                continue
            }
            val vx = mx - offX - cam.posX
            val vy = my - offY - cam.posY
            val vz = mz - offZ - cam.posZ
            nx /= nl
            ny /= nl
            nz /= nl
            val away = nx * vx + ny * vy + nz * vz > 0.0
            if (if (mode == L_HULL) !away else away && !p.clip && !p.clip2) {
                continue
            }
            if (mode == L_HATCH) {
                val la = sqrt(ax * ax + ay * ay + az * az) * 6.0
                val lb = sqrt(bx * bx + by * by + bz * bz) * 6.0
                for (k2 in 0 until 4) {
                    val c = fc[k2]
                    PX[k2] = WX[c]
                    PY[k2] = WY[c]
                    PZ[k2] = WZ[c]
                    PU[k2] = if (k2 == 1 || k2 == 2) la else 0.0
                    PV[k2] = if (k2 >= 2) lb else 0.0
                }
            } else {
                PlayerModel.faceUV(b, f, UV)
                val u1 = (UV[0] / b.texW.toFloat()).toDouble()
                val v1 = (UV[1] / b.texH.toFloat()).toDouble()
                val u2 = (UV[2] / b.texW.toFloat()).toDouble()
                val v2 = (UV[3] / b.texH.toFloat()).toDouble()
                for (k2 in 0 until 4) {
                    val c = fc[k2]
                    PX[k2] = WX[c]
                    PY[k2] = WY[c]
                    PZ[k2] = WZ[c]
                    PU[k2] = if (k2 == 0 || k2 == 3) u2 else u1
                    PV[k2] = if (k2 <= 1) v1 else v2
                }
            }
            var n = 4
            if (p.clip) {
                n = clip(n, p.cnx, p.cny, p.cnz, p.cd)
                if (n < 3) {
                    continue
                }
            }
            if (p.clip2) {
                n = clip(n, p.c2x, p.c2y, p.c2z, p.c2d)
                if (n < 3) {
                    continue
                }
            }
            val color = when (mode) {
                L_DEPTH -> -1
                L_HULL -> ColorUtil.mulAlpha(look.outlineColor, a)
                L_HATCH -> {
                    val shade = shade(nx, ny, nz)
                    val h = max(0.0f, min(1.0f, (0.86f - shade) * 2.4f)) * look.hatching
                    if (h <= 0.01f) {
                        continue
                    }
                    ColorUtil.mulAlpha(HATCH_INK, a * 0.8f * h)
                }
                L_EMBERS -> {
                    val time = look.now.toDouble() / 1.0E9
                    val flick = 0.62f + 0.38f * (0.5 + 0.5 * sin(time * 7.3 + hullPart.toDouble() * 2.1) * sin(time * 3.1 + f.toDouble())).toFloat()
                    val glow = (if (lookSweep) p.alpha else a) * look.embers * flick
                    if (lookSweep) ColorUtil.shade(look.emberColor, min(1.0f, glow)) else ColorUtil.mulAlpha(look.emberColor, glow)
                }
                L_MATCAP -> {
                    val base = if (look.material == Material.CUSTOM) look.materialTint else -1
                    ColorUtil.mulAlpha(ColorUtil.shade(base, look.worldLight), a)
                }
                else -> lookColor(kind, look, tint, nx, ny, nz, a)
            }
            if (mode == L_MATCAP) {
                emitMatcap(texture, n, color, nx, ny, nz, cx8, cy8, cz8, look.roundness, look.reflectTilt, offX, offY, offZ, cam)
                continue
            }
            emit(texture, n, color, look, lookSweep, offX, offY, offZ)
        }
    }

    private fun shade(nx: Double, ny: Double, nz: Double): Float {
        val d0 = max(0.0, nx * L0[0] + ny * L0[1] + nz * L0[2])
        val d1 = max(0.0, nx * L1[0] + ny * L1[1] + nz * L1[2])
        return min(1.0, 0.4 + 0.6 * (d0 + d1)).toFloat()
    }

    private fun lookColor(kind: BodyLook, look: Look, tint: Int, nx: Double, ny: Double, nz: Double, alpha: Float): Int {
        val s = if (look.lit) shade(nx, ny, nz) else 1.0f
        var k = when (kind) {
            BodyLook.INK -> 0.84f + 0.16f * s
            BodyLook.SKETCH -> 0.9f + 0.1f * s
            BodyLook.GLASS -> 0.74f + 0.2f * s + 0.3f * max(0.0, ny).toFloat()
            BodyLook.SHADOW -> 0.55f + 0.45f * s
            BodyLook.TOON -> if (s >= 0.78f) 1.0f else 0.74f
            else -> s
        }
        if (kind != BodyLook.SKIN) {
            k *= look.worldLight
        }
        var r = ((tint shr 16) and 0xFF).toFloat() / 255.0f * k
        var g = ((tint shr 8) and 0xFF).toFloat() / 255.0f * k
        var b = (tint and 0xFF).toFloat() / 255.0f * k
        if (look.tintAmount > 0.0f && kind.derived()) {
            val m = look.tintAmount
            r *= 1.0f + (((look.tint shr 16) and 0xFF).toFloat() / 255.0f - 1.0f) * m
            g *= 1.0f + (((look.tint shr 8) and 0xFF).toFloat() / 255.0f - 1.0f) * m
            b *= 1.0f + ((look.tint and 0xFF).toFloat() / 255.0f - 1.0f) * m
        }
        val ai = max(0, min(255, Math.round(alpha * 255.0f)))
        return (ai shl 24) or
            (min(255, Math.round(r * 255.0f)) shl 16) or
            (min(255, Math.round(g * 255.0f)) shl 8) or
            min(255, Math.round(b * 255.0f))
    }

    private fun emitMatcap(
        texture: Int,
        n: Int,
        color: Int,
        fnx: Double,
        fny: Double,
        fnz: Double,
        cx: Double,
        cy: Double,
        cz: Double,
        round: Float,
        tilt: Float,
        offX: Double,
        offY: Double,
        offZ: Double,
        cam: Camera,
    ) {
        for (i in 0 until n) {
            val ox = PX[i] - cx
            val oy = PY[i] - cy
            val oz = PZ[i] - cz
            var ol = sqrt(ox * ox + oy * oy + oz * oz)
            if (ol < 1.0E-9) {
                ol = 1.0
            }
            val vx = fnx * (1.0f - round).toDouble() + ox / ol * round.toDouble()
            val vy = fny * (1.0f - round).toDouble() + oy / ol * round.toDouble() - tilt.toDouble()
            val vz = fnz * (1.0f - round).toDouble() + oz / ol * round.toDouble()
            val vl = max(1.0E-9, sqrt(vx * vx + vy * vy + vz * vz))
            sphereUV(PX[i] - offX, PY[i] - offY, PZ[i] - offZ, vx / vl, vy / vl, vz / vl, cam)
            PU[i] = SUV[0].toDouble()
            PV[i] = SUV[1].toDouble()
        }
        emit(texture, n, color, null, false, offX, offY, offZ)
    }

    private fun sphereUV(x: Double, y: Double, z: Double, nxw: Double, nyw: Double, nzw: Double, cam: Camera) {
        val dx = x - cam.posX
        val dy = y - cam.posY
        val dz = z - cam.posZ
        val dl = max(1.0E-9, sqrt(dx * dx + dy * dy + dz * dz))
        val ux = (dx * cam.rightX + dy * cam.rightY + dz * cam.rightZ) / dl
        val uy = (dx * cam.upX + dy * cam.upY + dz * cam.upZ) / dl
        val uz = -(dx * cam.forwardX + dy * cam.forwardY + dz * cam.forwardZ) / dl
        val nx = nxw * cam.rightX + nyw * cam.rightY + nzw * cam.rightZ
        val ny = nxw * cam.upX + nyw * cam.upY + nzw * cam.upZ
        val nz = -(nxw * cam.forwardX + nyw * cam.forwardY + nzw * cam.forwardZ)
        val nu = nx * ux + ny * uy + nz * uz
        val rx = ux - 2.0 * nu * nx
        val ry = uy - 2.0 * nu * ny
        val rz = uz - 2.0 * nu * nz
        val m = 2.0 * sqrt(rx * rx + ry * ry + (rz + 1.0) * (rz + 1.0))
        SUV[0] = (rx / m + 0.5).toFloat()
        SUV[1] = (ry / m + 0.5).toFloat()
    }

    private fun material(s: Snapshot, parts: Array<Part>, look: Look, alpha: Float, offX: Double, offY: Double, offZ: Double) {
        val glass = look.material.translucent(look.finish)
        val solid = alpha >= 0.999f && !glass
        Vfx.flush()
        RenderState.translucent(solid)
        val base = if (look.material == Material.CUSTOM) look.materialTint else -1
        MeshBatch.begin(look.material, look.finish, look.worldLight, 0.18f, -1, true, solid)
        try {
            for (i in 0 until PARTS) {
                val p = parts[i]
                if (!p.visible || p.alpha <= 0.003f) {
                    continue
                }
                materialTilt = look.reflectTilt
                val color = ColorUtil.mulAlpha(base, alpha * p.alpha)
                materialBox(PlayerModel.base(i, s.slim), p, 0.0f, 0.0f, color, look.glint, look.roundness, offX, offY, offZ)
                if (!look.armor) {
                    continue
                }
                for (slot in 0 until 4) {
                    val stack = s.armor[slot]
                    if (stack == null || stack.item !is ItemArmor || !PlayerModel.armorCovers(slot, i)) {
                        continue
                    }
                    materialBox(
                        PlayerModel.armor(i, slot == 1), p,
                        PlayerModel.armorOffsetX(i, s.slim), PlayerModel.armorOffsetY(i, s.slim),
                        color, look.glint, look.roundness, offX, offY, offZ,
                    )
                }
            }
        } finally {
            MeshBatch.end()
        }
        try {
            if (look.detail == DETAIL_PLATES) {
                plates(s, parts, look, alpha, offX, offY, offZ)
            }
        } finally {
            RenderState.translucent(false)
        }
    }

    private fun platesTexture(): Int {
        if (platesTex == 0) {
            val n = PLATE_PX
            val px = IntArray(n * n)
            val rivets = doubleArrayOf(9.5, n - 9.5)
            for (y in 0 until n) {
                for (x in 0 until n) {
                    val edge = min(min(x, n - 1 - x), min(y, n - 1 - y))
                    var a = when {
                        edge < 1 -> 0.8f
                        edge < 2 -> 0.45f
                        edge < 3 -> 0.12f
                        else -> 0.0f
                    }
                    for (rx in rivets) {
                        for (ry in rivets) {
                            val ex = x + 0.5 - rx
                            val ey = y + 0.5 - ry
                            val d = sqrt(ex * ex + ey * ey)
                            if (!(d < 4.2)) {
                                continue
                            }
                            val lit = (ex + ey) / 4.2
                            a = max(a, if (d > 3.2) 0.85f else max(0.15, 0.45 + 0.3 * lit).toFloat())
                        }
                    }
                    px[y * n + x] = Math.round(a * 255.0f) shl 24
                }
            }
            platesTex = Textures.uploadImage(px, n, n, true, true)
        }
        return platesTex
    }

    private fun plates(s: Snapshot, parts: Array<Part>, look: Look, alpha: Float, offX: Double, offY: Double, offZ: Double) {
        val tex = platesTexture()
        val metal = if (look.material == Material.CUSTOM) look.materialTint else look.material.swatch()
        val col = ColorUtil.mulAlpha(ColorUtil.shade(metal, 0.28f * look.worldLight) or 0xFF000000.toInt(), alpha)
        val cam = Vfx.camera()
        RenderState.translucent(false)
        RenderState.decal(true)
        try {
            for (i in 0 until PARTS) {
                val p = parts[i]
                if (!p.visible || p.alpha <= 0.003f) {
                    continue
                }
                worldCorners(PlayerModel.base(i, s.slim), p, 0.0f, 0.0f, offX, offY, offZ)
                val cx8 = (WX[0] + WX[6]) * 0.5
                val cy8 = (WY[0] + WY[6]) * 0.5
                val cz8 = (WZ[0] + WZ[6]) * 0.5
                val pc = ColorUtil.mulAlpha(col, p.alpha)
                val tile = PLATE * p.scale.toDouble()
                for (f in 0 until 6) {
                    val fc = PlayerModel.FACE_CORNERS[f]
                    val mx = (WX[fc[0]] + WX[fc[2]]) * 0.5
                    val my = (WY[fc[0]] + WY[fc[2]]) * 0.5
                    val mz = (WZ[fc[0]] + WZ[fc[2]]) * 0.5
                    if ((mx - cx8) * (mx - cam.posX) + (my - cy8) * (my - cam.posY) + (mz - cz8) * (mz - cam.posZ) >= 0.0) {
                        continue
                    }
                    val ax = WX[fc[1]] - WX[fc[0]]
                    val ay = WY[fc[1]] - WY[fc[0]]
                    val az = WZ[fc[1]] - WZ[fc[0]]
                    val bx = WX[fc[3]] - WX[fc[0]]
                    val by = WY[fc[3]] - WY[fc[0]]
                    val bz = WZ[fc[3]] - WZ[fc[0]]
                    val la = sqrt(ax * ax + ay * ay + az * az) / tile
                    val lb = sqrt(bx * bx + by * by + bz * bz) / tile
                    Vfx.quadUV(
                        tex,
                        WX[fc[0]], WY[fc[0]], WZ[fc[0]], 0.0, 0.0, pc,
                        WX[fc[1]], WY[fc[1]], WZ[fc[1]], la, 0.0, pc,
                        WX[fc[2]], WY[fc[2]], WZ[fc[2]], la, lb, pc,
                        WX[fc[3]], WY[fc[3]], WZ[fc[3]], 0.0, lb, pc,
                    )
                }
            }
            Vfx.flush()
        } finally {
            RenderState.decal(false)
        }
    }

    private fun worldCorners(b: PlayerModel.Box, p: Part, dx: Float, dy: Float, offX: Double, offY: Double, offZ: Double) {
        val bcx = b.cx() - dx
        val bcy = b.cy() - dy
        val bcz = b.cz()
        val k = PlayerModel.PIXEL * p.scale.toDouble()
        for (c in 0 until 8) {
            PlayerModel.corner(b, c, C)
            val lx = (C[0] - bcx).toDouble() * k
            val ly = (C[1] - bcy).toDouble() * k
            val lz = (C[2] - bcz).toDouble() * k
            WX[c] = p.x + p.r[0] * lx + p.r[1] * ly + p.r[2] * lz - offX
            WY[c] = p.y + p.r[3] * lx + p.r[4] * ly + p.r[5] * lz - offY
            WZ[c] = p.z + p.r[6] * lx + p.r[7] * ly + p.r[8] * lz - offZ
        }
    }

    private fun materialBox(
        b: PlayerModel.Box,
        p: Part,
        dx: Float,
        dy: Float,
        color: Int,
        glint: Float,
        round: Float,
        offX: Double,
        offY: Double,
        offZ: Double,
    ) {
        worldCorners(b, p, dx, dy, offX, offY, offZ)
        val cx8 = (WX[0] + WX[6]) * 0.5
        val cy8 = (WY[0] + WY[6]) * 0.5
        val cz8 = (WZ[0] + WZ[6]) * 0.5
        val flat = (1.0f - round).toDouble()
        val curve = round.toDouble()
        val tilt = materialTilt.toDouble()
        var v = MeshBatch.stage(24)
        for (f in 0 until 6) {
            val fc = PlayerModel.FACE_CORNERS[f]
            var nx = (WX[fc[0]] + WX[fc[2]]) * 0.5 - cx8
            var ny = (WY[fc[0]] + WY[fc[2]]) * 0.5 - cy8
            var nz = (WZ[fc[0]] + WZ[fc[2]]) * 0.5 - cz8
            var nl = sqrt(nx * nx + ny * ny + nz * nz)
            if (nl < 1.0E-9) {
                nl = 1.0
            }
            nx /= nl
            ny /= nl
            nz /= nl
            val at = v
            for (k2 in 0 until 4) {
                val c = fc[k2]
                val ox = WX[c] - cx8
                val oy = WY[c] - cy8
                val oz = WZ[c] - cz8
                var ol = sqrt(ox * ox + oy * oy + oz * oz)
                if (ol < 1.0E-9) {
                    ol = 1.0
                }
                val vx = nx * flat + ox / ol * curve
                val vy = ny * flat + oy / ol * curve - tilt
                val vz = nz * flat + oz / ol * curve
                val vl = sqrt(vx * vx + vy * vy + vz * vz)
                MeshBatch.vertex(v++, WX[c], WY[c], WZ[c], vx / vl, vy / vl, vz / vl, color, glint)
            }
            MeshBatch.quad(at, at + 1, at + 2, at + 3)
        }
    }

    private fun glitch(s: Snapshot, parts: Array<Part>, look: Look, alpha: Float, offX: Double, offY: Double, offZ: Double) {
        val g = GLITCH_LOOK.reset()
        g.lit = look.lit
        g.lightmap = look.lightmap
        g.armor = look.armor
        g.heldItem = false
        g.cape = look.cape
        g.wear = look.wear
        g.capeTilt = look.capeTilt
        for (ch in 0 until 2) {
            val sign = if (ch == 0) 1.0 else -1.0
            for (i in 0 until PARTS) {
                val q = GLITCH_PARTS[i].copy(parts[i])
                q.x += look.glitchX * sign
                q.y += look.glitchY * sign
                q.z += look.glitchZ * sign
            }
            g.tint = if (ch == 0) look.glitchA else look.glitchB
            g.tintAmount = 0.9f
            g.alpha = alpha * 0.5f
            draw(s, GLITCH_PARTS, g, offX, offY, offZ)
        }
        g.tint = -1
        g.tintAmount = 0.0f
        g.alpha = alpha
        g.heldItem = look.heldItem
        if (look.slices <= 0) {
            draw(s, parts, g, offX, offY, offZ)
            return
        }
        val feet = s.pose.y
        val height = 1.95
        val gl = sqrt(look.glitchX * look.glitchX + look.glitchZ * look.glitchZ)
        val sx = if (gl < 1.0E-6) 1.0 else look.glitchX / gl
        val sz = if (gl < 1.0E-6) 0.0 else look.glitchZ / gl
        val n = min(12, look.slices)
        for (k in 0 until n) {
            val y0 = feet + height * k.toDouble() / n.toDouble()
            val y1 = feet + height * (k + 1).toDouble() / n.toDouble()
            val h = hash01(look.sliceSeed, k)
            val jump = if (h < 0.45f) ((h / 0.45f).toDouble() * 2.0 - 1.0) * look.sliceShift.toDouble() else 0.0
            for (i in 0 until PARTS) {
                val q = GLITCH_PARTS[i].copy(parts[i])
                q.x += sx * jump
                q.z += sz * jump
                q.clip = true
                q.cnx = 0.0
                q.cny = 1.0
                q.cnz = 0.0
                q.cd = y0
                q.clip2 = true
                q.c2x = 0.0
                q.c2y = -1.0
                q.c2z = 0.0
                q.c2d = -y1
                q.capColor = 0
            }
            g.heldItem = false
            draw(s, GLITCH_PARTS, g, offX, offY, offZ)
        }
    }

    private fun hash01(seed: Int, k: Int): Float {
        var h = (seed * 668265261) xor ((k + 374761393) * -1640531535)
        h = h xor (h ushr 15)
        h *= -2048144789
        h = h xor (h ushr 13)
        return (h ushr 8).toFloat() / 1.6777216E7f
    }

    @Suppress("DEPRECATION")
    private fun heldItem(
        mc: Minecraft,
        s: Snapshot,
        arm: Part,
        offX: Double,
        offY: Double,
        offZ: Double,
        lookKind: BodyLook? = null,
        look: Look? = null,
    ) {
        val holder: EntityLivingBase = s.entity ?: mc.thePlayer ?: return
        Vfx.flush()
        RenderState.suspend()
        RenderHelper.enableStandardItemLighting()
        GlStateManager.pushMatrix()
        try {
            val b = PlayerModel.base(PlayerModel.RIGHT_ARM, s.slim)
            val k = PlayerModel.PIXEL * arm.scale.toDouble()
            val lx = (-b.cx()).toDouble() * k
            val ly = (-b.cy()).toDouble() * k
            val lz = (-b.cz()).toDouble() * k
            val px = arm.x + arm.r[0] * lx + arm.r[1] * ly + arm.r[2] * lz
            val py = arm.y + arm.r[3] * lx + arm.r[4] * ly + arm.r[5] * lz
            val pz = arm.z + arm.r[6] * lx + arm.r[7] * ly + arm.r[8] * lz
            GlStateManager.translate((px - offX).toFloat(), (py - offY).toFloat(), (pz - offZ).toFloat())
            rotate(arm.r)
            val scale = 0.9375f * arm.scale
            GlStateManager.scale(scale, scale, scale)
            if (s.slim) {
                GlStateManager.translate(0.0625f, 0.0f, 0.0f)
            }
            GlStateManager.translate(-0.0625f, 0.4375f, 0.0625f)
            if (s.pose.sneaking) {
                GlStateManager.translate(0.0f, 0.203125f, 0.0f)
            }
            GlStateManager.enableRescaleNormal()
            mc.entityRenderer.enableLightmap()
            OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, (s.light and 0xFFFF).toFloat(), (s.light ushr 16).toFloat())
            GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f)
            if (lookKind != null) {
                val l = look!!
                val tint = if (l.material == Material.CUSTOM) l.materialTint else l.material.swatch()
                ItemLookShader.begin(lookKind, tint, l.params[LookTextures.P_INK_LEVELS])
            }
            try {
                mc.itemRenderer.renderItem(holder, s.held, ItemCameraTransforms.TransformType.THIRD_PERSON)
            } finally {
                if (lookKind != null) {
                    ItemLookShader.end()
                }
            }
        } catch (ignored: RuntimeException) {
        } finally {
            GlStateManager.popMatrix()
            RenderHelper.disableStandardItemLighting()
            mc.entityRenderer.disableLightmap()
            GlStateManager.disableRescaleNormal()
            RenderState.resume()
        }
    }

    private fun rotate(r: DoubleArray) {
        val trace = r[0] + r[4] + r[8]
        val angle = acos(max(-1.0, min(1.0, (trace - 1.0) / 2.0)))
        if (angle < 1.0E-6) {
            return
        }
        var ax = r[7] - r[5]
        var ay = r[2] - r[6]
        var az = r[3] - r[1]
        var len = sqrt(ax * ax + ay * ay + az * az)
        if (len < 1.0E-6) {
            ax = sqrt(max(0.0, (r[0] + 1.0) / 2.0))
            ay = sqrt(max(0.0, (r[4] + 1.0) / 2.0)) * (if (r[1] >= 0.0) 1.0 else -1.0)
            az = sqrt(max(0.0, (r[8] + 1.0) / 2.0)) * (if (r[2] >= 0.0) 1.0 else -1.0)
            len = sqrt(ax * ax + ay * ay + az * az)
        }
        GlStateManager.rotate(Math.toDegrees(angle).toFloat(), (ax / len).toFloat(), (ay / len).toFloat(), (az / len).toFloat())
    }

    class Snapshot {
        @JvmField val pose = PoseSnapshot()
        @JvmField var skin: ResourceLocation? = null
        @JvmField var cape: ResourceLocation? = null
        @JvmField var slim = false
        @JvmField val armor = arrayOfNulls<ItemStack>(4)
        @JvmField var held: ItemStack? = null
        @JvmField var entity: EntityLivingBase? = null
        @JvmField var name = ""
        @JvmField var id: UUID? = null
        @JvmField var entityId = -1
        @JvmField var vx = 0.0
        @JvmField var vy = 0.0
        @JvmField var vz = 0.0
        @JvmField var light = 0xF000F0
        @JvmField var valid = false

        fun capture(p: EntityPlayer, pt: Float): Snapshot {
            pose.capture(p, pt)
            entity = p
            name = p.name
            id = p.uniqueID
            entityId = p.entityId
            if (p is AbstractClientPlayer) {
                skin = p.locationSkin
                cape = p.locationCape
                slim = "slim" == p.skinType
            } else {
                skin = DefaultPlayerSkin.getDefaultSkin(p.uniqueID)
                cape = null
                slim = false
            }
            pose.slim = slim
            for (i in 0 until 4) {
                val s = p.getCurrentArmor(i)
                armor[i] = if (s == null || MiscHooks.hideArmor(p, i + 1)) null else s.copy()
            }
            held = p.heldItem?.copy()
            vx = (p.posX - p.prevPosX) * 20.0
            vy = (p.posY - p.prevPosY) * 20.0
            vz = (p.posZ - p.prevPosZ) * 20.0
            light = p.getBrightnessForRender(pt)
            valid = true
            return this
        }

        fun copy(o: Snapshot): Snapshot {
            pose.copy(o.pose)
            skin = o.skin
            cape = o.cape
            slim = o.slim
            System.arraycopy(o.armor, 0, armor, 0, 4)
            held = o.held
            entity = o.entity
            name = o.name
            id = o.id
            entityId = o.entityId
            vx = o.vx
            vy = o.vy
            vz = o.vz
            light = o.light
            valid = o.valid
            return this
        }
    }

    class Part {
        @JvmField var x = 0.0
        @JvmField var y = 0.0
        @JvmField var z = 0.0
        @JvmField val r = doubleArrayOf(1.0, 0.0, 0.0, 0.0, 1.0, 0.0, 0.0, 0.0, 1.0)
        @JvmField var scale = 1.0f
        @JvmField var stretch = 1.0f
        @JvmField var sx = 0.0
        @JvmField var sy = 1.0
        @JvmField var sz = 0.0
        @JvmField var ox = 0.0
        @JvmField var oy = 0.0
        @JvmField var oz = 0.0
        @JvmField var alpha = 1.0f
        @JvmField var visible = true
        @JvmField var clip = false
        @JvmField var cnx = 0.0
        @JvmField var cny = 0.0
        @JvmField var cnz = 0.0
        @JvmField var cd = 0.0
        @JvmField var clip2 = false
        @JvmField var c2x = 0.0
        @JvmField var c2y = 0.0
        @JvmField var c2z = 0.0
        @JvmField var c2d = 0.0
        @JvmField var capColor = 0

        fun copy(o: Part): Part {
            x = o.x
            y = o.y
            z = o.z
            System.arraycopy(o.r, 0, r, 0, 9)
            scale = o.scale
            stretch = o.stretch
            sx = o.sx
            sy = o.sy
            sz = o.sz
            ox = o.ox
            oy = o.oy
            oz = o.oz
            alpha = o.alpha
            visible = o.visible
            clip = o.clip
            cnx = o.cnx
            cny = o.cny
            cnz = o.cnz
            cd = o.cd
            clip2 = o.clip2
            c2x = o.c2x
            c2y = o.c2y
            c2z = o.c2z
            c2d = o.c2d
            capColor = o.capColor
            return this
        }
    }

    class Look {
        @JvmField var alpha = 1.0f
        @JvmField var tint = -1
        @JvmField var tintAmount = 0.0f
        @JvmField var glow = -1
        @JvmField var glowAmount = 0.0f
        @JvmField var lit = true
        @JvmField var lightmap = true
        @JvmField var armor = true
        @JvmField var heldItem = true
        @JvmField var cape = true
        @JvmField var wear = true
        @JvmField var capeTilt = 8.0f
        @JvmField var dissolve = -1.0f
        @JvmField var sweepX = 0.0
        @JvmField var sweepY = -1.0
        @JvmField var sweepZ = 0.0
        @JvmField var sweepFrom = 0.0
        @JvmField var sweepLength = 2.0
        @JvmField var dissolveNoise = 0.45f
        @JvmField var edgeColor = EDGE_COLOR
        @JvmField var edgeWidth = 0.08f
        @JvmField var kind = BodyLook.SKIN
        @JvmField var material = Material.GOLD
        @JvmField var finish = Finish.METALLIC
        @JvmField var materialTint = MATERIAL_TINT
        @JvmField var glint = 0.0f
        @JvmField var roundness = 0.65f
        @JvmField var reflectTilt = 0.0f
        @JvmField var detail = 0
        @JvmField var eraseStrokes = 0
        @JvmField var eraseOX = 0.0
        @JvmField var eraseOY = 0.0
        @JvmField var eraseOZ = 0.0
        @JvmField var eraseRX = 0.0
        @JvmField var eraseRY = 0.0
        @JvmField var eraseRZ = 0.0
        @JvmField var eraseUX = 0.0
        @JvmField var eraseUY = 0.0
        @JvmField var eraseUZ = 0.0
        @JvmField val eraseSeg = FloatArray(12)
        @JvmField val eraseRadius = FloatArray(3)
        @JvmField val eraseDone = FloatArray(3)
        @JvmField val params = IntArray(LookTextures.P_COUNT)
        @JvmField var outlineColor = OUTLINE_COLOR
        @JvmField var outlineWidth = 2.0f
        @JvmField var outlineBoil = 0.0f
        @JvmField var outlineBoilRate = 10.0f
        @JvmField var now = 0L
        @JvmField var worldLight = 1.0f
        @JvmField var emberColor = EMBER_COLOR
        @JvmField var embers = 1.0f
        @JvmField var hatching = 1.0f
        @JvmField var sweepTo: BodyLook? = null
        @JvmField var sweep = 0.0f
        @JvmField var sweepMode = 0
        @JvmField var sweepOX = 0.0
        @JvmField var sweepOY = 0.0
        @JvmField var sweepOZ = 0.0
        @JvmField var sweepSpan = 2.0f
        @JvmField var sweepNoise = 0.22f
        @JvmField var sweepEdge = 0.06f
        @JvmField var sweepEdgeColor = -1
        @JvmField var crossfade = false
        @JvmField var glitchA = GLITCH_A
        @JvmField var glitchB = GLITCH_B
        @JvmField var glitchX = 0.0
        @JvmField var glitchY = 0.0
        @JvmField var glitchZ = 0.0
        @JvmField var slices = 0
        @JvmField var sliceSeed = 0
        @JvmField var sliceShift = 0.12f

        init {
            resetParams()
        }

        fun resetParams() {
            params.fill(0)
            params[LookTextures.P_INK_LEVELS] = 3
            params[LookTextures.P_GRAIN] = 1
            params[LookTextures.P_PALETTE] = 0
            params[LookTextures.P_CELL] = 100
            params[LookTextures.P_GLASS1] = 0xFF2B5CD9.toInt()
            params[LookTextures.P_GLASS2] = 0xFFC0263F.toInt()
            params[LookTextures.P_GLASS3] = 0xFFF2C14E.toInt()
            params[LookTextures.P_LEAD] = 0xFF1A1A1E.toInt()
            params[LookTextures.P_OPACITY] = 75
        }

        fun reset(): Look {
            alpha = 1.0f
            tint = -1
            tintAmount = 0.0f
            glow = -1
            glowAmount = 0.0f
            lit = true
            lightmap = true
            wear = true
            cape = true
            heldItem = true
            armor = true
            capeTilt = 8.0f
            dissolve = -1.0f
            sweepX = 0.0
            sweepY = -1.0
            sweepZ = 0.0
            sweepFrom = 0.0
            sweepLength = 2.0
            dissolveNoise = 0.45f
            edgeColor = EDGE_COLOR
            edgeWidth = 0.08f
            kind = BodyLook.SKIN
            material = Material.GOLD
            finish = Finish.METALLIC
            materialTint = MATERIAL_TINT
            glint = 0.0f
            roundness = 0.65f
            reflectTilt = 0.0f
            detail = 0
            eraseStrokes = 0
            resetParams()
            outlineColor = OUTLINE_COLOR
            outlineWidth = 2.0f
            outlineBoil = 0.0f
            outlineBoilRate = 10.0f
            worldLight = 1.0f
            emberColor = EMBER_COLOR
            embers = 1.0f
            hatching = 1.0f
            sweepTo = null
            sweep = 0.0f
            sweepMode = 0
            sweepOX = 0.0
            sweepOY = 0.0
            sweepOZ = 0.0
            sweepSpan = 2.0f
            sweepNoise = 0.22f
            sweepEdge = 0.06f
            sweepEdgeColor = -1
            crossfade = false
            glitchA = GLITCH_A
            glitchB = GLITCH_B
            glitchX = 0.0
            glitchY = 0.0
            glitchZ = 0.0
            slices = 0
            sliceSeed = 0
            sliceShift = 0.12f
            return this
        }
    }
}
