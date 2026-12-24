/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.fx.kit

import net.minecraft.client.renderer.GlStateManager
import org.lwjgl.opengl.GL11
import xyz.zywl.visuals.render.Camera
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.render.OptiFineCompat
import xyz.zywl.visuals.render.RenderState
import xyz.zywl.visuals.render.Vfx
import xyz.zywl.visuals.render.material.Material
import xyz.zywl.visuals.render.material.MeshBatch
import xyz.zywl.visuals.setting.Displayable
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

object Cards {
    const val OUTLINE = 20
    const val SYMBOL_Y = 0.1640625
    private const val CORNER_STEPS = 4
    private const val CORNERS = 24
    private const val MASK_W = 256
    private const val MASK_H = 384
    private const val OPAQUE = 0xFF000000.toInt()
    private const val EMBER = 0xFFFFF4D6.toInt()
    private val OX = DoubleArray(OUTLINE)
    private val OY = DoubleArray(OUTLINE)
    private val IX = DoubleArray(OUTLINE)
    private val IY = DoubleArray(OUTLINE)
    private val ONX = DoubleArray(OUTLINE)
    private val ONY = DoubleArray(OUTLINE)
    private val UV = FloatArray(4)
    private val QX = DoubleArray(CORNERS)
    private val QY = DoubleArray(CORNERS)
    private val QZ = DoubleArray(CORNERS)
    private val QA = DoubleArray(CORNERS)
    private val QB = DoubleArray(CORNERS)
    private val QC = DoubleArray(CORNERS)
    private val QU = DoubleArray(CORNERS)
    private val QV = DoubleArray(CORNERS)
    private val QG = FloatArray(CORNERS)
    private val SX = DoubleArray(CORNERS)
    private val SY = DoubleArray(CORNERS)
    private val SZ = DoubleArray(CORNERS)
    private val SA = DoubleArray(CORNERS)
    private val SB = DoubleArray(CORNERS)
    private val SC = DoubleArray(CORNERS)
    private val SU = DoubleArray(CORNERS)
    private val SV = DoubleArray(CORNERS)
    private val SG = FloatArray(CORNERS)
    private var qn = 0
    private val MASK = KitTextures.Painted("card burn mask") { paintMask() }

    init {
        val w = 0.5
        val h = 0.75
        val r = 0.09
        val inset = 0.055
        val centers = arrayOf(doubleArrayOf(w - r, h - r), doubleArrayOf(-w + r, h - r), doubleArrayOf(-w + r, -h + r), doubleArrayOf(w - r, -h + r))
        var i = 0
        for (c in 0 until 4) {
            for (s in 0..CORNER_STEPS) {
                val a = (c.toDouble() + s.toDouble() / CORNER_STEPS.toDouble()) * PI / 2.0
                val ca = cos(a)
                val sa = sin(a)
                OX[i] = centers[c][0] + ca * r
                OY[i] = centers[c][1] + sa * r
                IX[i] = OX[i] - ca * inset
                IY[i] = OY[i] - sa * inset
                ONX[i] = ca
                ONY[i] = sa
                i++
            }
        }
    }

    @JvmStatic
    fun withAlpha(color: Int, a: Float): Int =
        (Math.round(255f * Easing.clamp01(a) * ((color ushr 24).toFloat() / 255f)) shl 24) or (color and 0xFFFFFF)

    @JvmStatic
    fun body(c: Card, col: Int) {
        if (c.half <= 1.0E-4) {
            return
        }
        val s = c.half * 2.0
        for (side in -1..1 step 2) {
            val th = c.half * 0.04 * side.toDouble()
            if (c.cut) {
                qn = 0
                for (i in 0 until OUTLINE) {
                    put(IX[i] * s, IY[i] * s, th, 0.0, 0.0, side.toDouble(), 0f, 0.0, 0.0)
                }
                cutPolygon(c)
                mesh(c, col)
                continue
            }
            val base = MeshBatch.stage(OUTLINE + 1)
            val sx = c.nx * side.toDouble()
            val sy = c.ny * side.toDouble()
            val sz = c.nz * side.toDouble()
            MeshBatch.vertex(base, c.x + c.nx * th, c.y + c.ny * th, c.z + c.nz * th, sx, sy, sz, col, 0f)
            for (i in 0 until OUTLINE) {
                val lx = IX[i] * s
                val ly = IY[i] * s
                MeshBatch.vertex(base + 1 + i, c.px(lx, ly, th), c.py(lx, ly, th), c.pz(lx, ly, th), sx, sy, sz, col, 0f)
            }
            for (i in 0 until OUTLINE) {
                MeshBatch.tri(base, base + 1 + i, base + 1 + (i + 1) % OUTLINE)
            }
        }
    }

    @JvmStatic
    fun foil(c: Card, col: Int, sweep: Double, shine: Boolean) {
        val hw = c.half
        if (hw <= 1.0E-4) {
            return
        }
        val th = hw * 0.04
        val raise = hw * 0.006
        if (c.cut) {
            foilCut(c, col, sweep, shine, th, raise)
            return
        }
        val base = MeshBatch.stage(OUTLINE * 6)
        for (i in 0 until OUTLINE) {
            val olx = OX[i] * hw * 2.0
            val oly = OY[i] * hw * 2.0
            val ilx = IX[i] * hw * 2.0
            val ily = IY[i] * hw * 2.0
            val gO = if (shine) glintAt(OX[i], OY[i], sweep) else 0f
            val gI = if (shine) glintAt(IX[i], IY[i], sweep) else 0f
            for (side in -1..1 step 2) {
                val z = (th + raise) * side.toDouble()
                val o = base + i * 6 + if (side < 0) 0 else 2
                vertex(o, c, olx, oly, z, ONX[i] * 0.35, ONY[i] * 0.35, side.toDouble(), col, gO)
                vertex(o + 1, c, ilx, ily, z, 0.0, 0.0, side.toDouble(), col, gI)
            }
            vertex(base + i * 6 + 4, c, olx, oly, -th, ONX[i], ONY[i], 0.0, col, gO)
            vertex(base + i * 6 + 5, c, olx, oly, th, ONX[i], ONY[i], 0.0, col, gO)
        }
        for (i in 0 until OUTLINE) {
            val a = base + i * 6
            val b = base + (i + 1) % OUTLINE * 6
            MeshBatch.quad(a, b, b + 1, a + 1)
            MeshBatch.quad(a + 2, b + 2, b + 3, a + 3)
            MeshBatch.quad(a + 4, b + 4, b + 5, a + 5)
        }
    }

    @JvmStatic
    fun glintAt(x: Double, y: Double, sweep: Double): Float {
        val d = (x * 0.8 + y * 0.6) / 1.2 + 0.5 - sweep
        return max(0.0, 1.0 - abs(d) / 0.12).toFloat() * 0.85f
    }

    private fun vertex(i: Int, c: Card, lx: Double, ly: Double, z: Double, nxl: Double, nyl: Double, nzl: Double, col: Int, glint: Float) {
        val vx = c.rx * nxl + c.ux * nyl + c.nx * nzl
        val vy = c.ry * nxl + c.uy * nyl + c.ny * nzl
        val vz = c.rz * nxl + c.uz * nyl + c.nz * nzl
        var l = sqrt(vx * vx + vy * vy + vz * vz)
        if (l < 1.0E-9) {
            l = 1.0
        }
        MeshBatch.vertex(i, c.px(lx, ly, z), c.py(lx, ly, z), c.pz(lx, ly, z), vx / l, vy / l, vz / l, col, glint)
    }

    private fun foilCut(c: Card, col: Int, sweep: Double, shine: Boolean, th: Double, raise: Double) {
        val s = c.half * 2.0
        for (i in 0 until OUTLINE) {
            val j = (i + 1) % OUTLINE
            val oix = OX[i] * s
            val oiy = OY[i] * s
            val ojx = OX[j] * s
            val ojy = OY[j] * s
            val iix = IX[i] * s
            val iiy = IY[i] * s
            val ijx = IX[j] * s
            val ijy = IY[j] * s
            val gOi = if (shine) glintAt(OX[i], OY[i], sweep) else 0f
            val gOj = if (shine) glintAt(OX[j], OY[j], sweep) else 0f
            val gIi = if (shine) glintAt(IX[i], IY[i], sweep) else 0f
            val gIj = if (shine) glintAt(IX[j], IY[j], sweep) else 0f
            for (side in -1..1 step 2) {
                val z = (th + raise) * side.toDouble()
                qn = 0
                put(oix, oiy, z, ONX[i] * 0.35, ONY[i] * 0.35, side.toDouble(), gOi, 0.0, 0.0)
                put(ojx, ojy, z, ONX[j] * 0.35, ONY[j] * 0.35, side.toDouble(), gOj, 0.0, 0.0)
                put(ijx, ijy, z, 0.0, 0.0, side.toDouble(), gIj, 0.0, 0.0)
                put(iix, iiy, z, 0.0, 0.0, side.toDouble(), gIi, 0.0, 0.0)
                cutPolygon(c)
                mesh(c, col)
            }
            qn = 0
            put(oix, oiy, -th, ONX[i], ONY[i], 0.0, gOi, 0.0, 0.0)
            put(ojx, ojy, -th, ONX[j], ONY[j], 0.0, gOj, 0.0, 0.0)
            put(ojx, ojy, th, ONX[j], ONY[j], 0.0, gOj, 0.0, 0.0)
            put(oix, oiy, th, ONX[i], ONY[i], 0.0, gOi, 0.0, 0.0)
            cutPolygon(c)
            mesh(c, col)
        }
    }

    private fun put(lx: Double, ly: Double, lz: Double, na: Double, nb: Double, nc: Double, glint: Float, u: Double, v: Double) {
        QX[qn] = lx
        QY[qn] = ly
        QZ[qn] = lz
        QA[qn] = na
        QB[qn] = nb
        QC[qn] = nc
        QG[qn] = glint
        QU[qn] = u
        QV[qn] = v
        qn++
    }

    private fun cutPolygon(c: Card) {
        var m = 0
        for (i in 0 until qn) {
            val j = if (i + 1 == qn) 0 else i + 1
            val di = c.cutA * QX[i] + c.cutB * QY[i] - c.cutD
            val dj = c.cutA * QX[j] + c.cutB * QY[j] - c.cutD
            if (di >= 0.0) {
                keep(m++, i, i, 0.0)
            }
            if ((di >= 0.0) != (dj >= 0.0)) {
                keep(m++, i, j, di / (di - dj))
            }
        }
        System.arraycopy(SX, 0, QX, 0, m)
        System.arraycopy(SY, 0, QY, 0, m)
        System.arraycopy(SZ, 0, QZ, 0, m)
        System.arraycopy(SA, 0, QA, 0, m)
        System.arraycopy(SB, 0, QB, 0, m)
        System.arraycopy(SC, 0, QC, 0, m)
        System.arraycopy(SG, 0, QG, 0, m)
        System.arraycopy(SU, 0, QU, 0, m)
        System.arraycopy(SV, 0, QV, 0, m)
        qn = m
    }

    private fun keep(m: Int, i: Int, j: Int, t: Double) {
        SX[m] = QX[i] + (QX[j] - QX[i]) * t
        SY[m] = QY[i] + (QY[j] - QY[i]) * t
        SZ[m] = QZ[i] + (QZ[j] - QZ[i]) * t
        SA[m] = QA[i] + (QA[j] - QA[i]) * t
        SB[m] = QB[i] + (QB[j] - QB[i]) * t
        SC[m] = QC[i] + (QC[j] - QC[i]) * t
        SG[m] = (QG[i].toDouble() + (QG[j] - QG[i]).toDouble() * t).toFloat()
        SU[m] = QU[i] + (QU[j] - QU[i]) * t
        SV[m] = QV[i] + (QV[j] - QV[i]) * t
    }

    private fun mesh(c: Card, col: Int) {
        if (qn < 3) {
            return
        }
        val base = MeshBatch.stage(qn)
        for (k in 0 until qn) {
            vertex(base + k, c, QX[k], QY[k], QZ[k], QA[k], QB[k], QC[k], col, QG[k])
        }
        var k = 1
        while (k + 1 < qn) {
            MeshBatch.tri(base, base + k, base + k + 1)
            k++
        }
    }

    private fun quads(c: Card, tex: Int, col: Int) {
        var k = 1
        while (k + 1 < qn) {
            val b = k
            val d = k + 1
            Vfx.quadUV(
                tex,
                c.px(QX[0], QY[0], QZ[0]), c.py(QX[0], QY[0], QZ[0]), c.pz(QX[0], QY[0], QZ[0]), QU[0], QV[0], col,
                c.px(QX[b], QY[b], QZ[b]), c.py(QX[b], QY[b], QZ[b]), c.pz(QX[b], QY[b], QZ[b]), QU[b], QV[b], col,
                c.px(QX[d], QY[d], QZ[d]), c.py(QX[d], QY[d], QZ[d]), c.pz(QX[d], QY[d], QZ[d]), QU[d], QV[d], col,
                c.px(QX[d], QY[d], QZ[d]), c.py(QX[d], QY[d], QZ[d]), c.pz(QX[d], QY[d], QZ[d]), QU[d], QV[d], col,
            )
            k++
        }
    }

    @JvmStatic
    fun art(cards: Array<Card>, n: Int, design: Int, ink: Int, backShare: Float) {
        val faceTex = CardArt.face(design)
        val backTex = CardArt.back(design)
        val symTex = CardArt.symbols()
        if (faceTex != 0) {
            for (k in 0 until n) {
                decal(cards[k], faceTex, 0f, 0f, 1f, 1f, 0.0, 0.0, 1.0, 1.5, 1, withAlpha(ink, cards[k].alpha))
            }
        }
        if (symTex != 0) {
            for (k in 0 until n) {
                CardArt.cell(cards[k].symbol, UV)
                decal(cards[k], symTex, UV[0], UV[1], UV[2], UV[3], 0.0, SYMBOL_Y, 0.62, 0.62, 1, withAlpha(ink, cards[k].alpha))
            }
        }
        if (backTex != 0) {
            for (k in 0 until n) {
                decal(cards[k], backTex, 0f, 0f, 1f, 1f, 0.0, 0.0, 1.0, 1.5, -1, withAlpha(ink, cards[k].alpha * backShare))
            }
        }
    }

    @JvmStatic
    fun decal(c: Card, tex: Int, u0: Float, v0: Float, u1: Float, v1: Float, cx: Double, cy: Double, w: Double, h: Double, side: Int, col: Int) {
        val s = c.half * 2.0
        if (s <= 1.0E-4 || (col ushr 24) == 0) {
            return
        }
        val z = s * 0.024 * side.toDouble()
        val hx = w * 0.5 * s * side.toDouble()
        val hy = h * 0.5 * s
        if (c.cut) {
            val lx = cx * s
            val ly = cy * s
            qn = 0
            put(lx - hx, ly - hy, z, 0.0, 0.0, side.toDouble(), 0f, u0.toDouble(), v1.toDouble())
            put(lx + hx, ly - hy, z, 0.0, 0.0, side.toDouble(), 0f, u1.toDouble(), v1.toDouble())
            put(lx + hx, ly + hy, z, 0.0, 0.0, side.toDouble(), 0f, u1.toDouble(), v0.toDouble())
            put(lx - hx, ly + hy, z, 0.0, 0.0, side.toDouble(), 0f, u0.toDouble(), v0.toDouble())
            cutPolygon(c)
            quads(c, tex, col)
            return
        }
        val ccx = c.px(cx * s, cy * s, z)
        val ccy = c.py(cx * s, cy * s, z)
        val ccz = c.pz(cx * s, cy * s, z)
        corners(tex, c, ccx, ccy, ccz, hx, hy, u0, v0, u1, v1, col)
    }

    private fun corners(tex: Int, c: Card, cx: Double, cy: Double, cz: Double, hx: Double, hy: Double, u0: Float, v0: Float, u1: Float, v1: Float, col: Int) {
        Vfx.quadUV(
            tex,
            cx - c.rx * hx - c.ux * hy, cy - c.ry * hx - c.uy * hy, cz - c.rz * hx - c.uz * hy, u0.toDouble(), v1.toDouble(), col,
            cx + c.rx * hx - c.ux * hy, cy + c.ry * hx - c.uy * hy, cz + c.rz * hx - c.uz * hy, u1.toDouble(), v1.toDouble(), col,
            cx + c.rx * hx + c.ux * hy, cy + c.ry * hx + c.uy * hy, cz + c.rz * hx + c.uz * hy, u1.toDouble(), v0.toDouble(), col,
            cx - c.rx * hx + c.ux * hy, cy - c.ry * hx + c.uy * hy, cz - c.rz * hx + c.uz * hy, u0.toDouble(), v0.toDouble(), col,
        )
    }

    internal fun warmUp() {
        MASK.warm()
    }

    @JvmStatic
    fun burnWorks(): Boolean = !OptiFineCompat.shadersActive()

    @JvmStatic
    fun burnHoles(c: Card, progress: Float, variant: Int, cam: Camera) {
        if (progress <= 0f || c.half <= 1.0E-4 || !burnWorks()) {
            return
        }
        Vfx.flush()
        GlStateManager.enableAlpha()
        GlStateManager.alphaFunc(GL11.GL_LESS, min(1.001f, progress))
        GlStateManager.colorMask(false, false, false, false)
        GlStateManager.depthMask(true)
        maskSquare(c, variant, cam, 2.0, -1)
        Vfx.flush()
        GlStateManager.colorMask(true, true, true, true)
        GlStateManager.alphaFunc(GL11.GL_GREATER, 0.1f)
        GlStateManager.disableAlpha()
    }

    @JvmStatic
    fun burnEdge(c: Card, progress: Float, width: Float, variant: Int, color: Int, alpha: Float, cam: Camera) {
        if (progress <= 0f || progress >= 1f || c.half <= 1.0E-4 || !burnWorks()) {
            return
        }
        Vfx.flush()
        GlStateManager.enableAlpha()
        GlStateManager.depthMask(false)
        GlStateManager.blendFunc(GL11.GL_ONE, GL11.GL_ONE)
        GlStateManager.alphaFunc(GL11.GL_LESS, progress + width)
        maskSquare(c, variant, cam, 1.0, scaled(color, 0.55f * alpha))
        Vfx.flush()
        GlStateManager.alphaFunc(GL11.GL_LESS, progress + width * 0.35f)
        maskSquare(c, variant, cam, 1.0, scaled(EMBER, 0.8f * alpha))
        Vfx.flush()
        GlStateManager.alphaFunc(GL11.GL_GREATER, 0.1f)
        GlStateManager.disableAlpha()
        RenderState.additive()
    }

    private fun scaled(color: Int, amount: Float): Int {
        val k = Easing.clamp01(amount)
        val r = Math.round(((color shr 16) and 0xFF).toFloat() * k)
        val g = Math.round(((color shr 8) and 0xFF).toFloat() * k)
        val b = Math.round((color and 0xFF).toFloat() * k)
        return OPAQUE or (r shl 16) or (g shl 8) or b
    }

    private fun maskSquare(c: Card, variant: Int, cam: Camera, lifts: Double, col: Int) {
        val tex = mask()
        val s = c.half * 2.0
        val toCam = (cam.posX - c.x) * c.nx + (cam.posY - c.y) * c.ny + (cam.posZ - c.z) * c.nz
        val dist = sqrt((cam.posX - c.x) * (cam.posX - c.x) + (cam.posY - c.y) * (cam.posY - c.y) + (cam.posZ - c.z) * (cam.posZ - c.z))
        val hair = max(0.0015, dist * 4.0E-4)
        val z = (if (toCam >= 0.0) 1.0 else -1.0) * (c.half * 0.05 + hair * lifts)
        val hx = 0.53 * s
        val hy = 0.78 * s
        val m0 = -0.03f
        val m1 = 1.03f
        val n0 = -0.02f
        val n1 = 1.02f
        val u0 = if ((variant and 1) == 0) m0 else m1
        val u1 = if ((variant and 1) == 0) m1 else m0
        val v0 = if ((variant and 2) == 0) n0 else n1
        val v1 = if ((variant and 2) == 0) n1 else n0
        corners(tex, c, c.px(0.0, 0.0, z), c.py(0.0, 0.0, z), c.pz(0.0, 0.0, z), hx, hy, u0, v0, u1, v1, col)
    }

    private fun mask(): Int = MASK.texture()

    private fun paintMask(): Array<KitTextures.Image> {
        val px = IntArray(MASK_W * MASK_H)
        for (y in 0 until MASK_H) {
            for (x in 0 until MASK_W) {
                val u = (x.toDouble() + 0.5) / MASK_W.toDouble()
                val v = (y.toDouble() + 0.5) / MASK_H.toDouble() * 1.5
                val edge = min(min(u, 1.0 - u), min(v, 1.5 - v)) / 0.5
                val n = noise(u * 6.0, v * 6.0) * 0.65 + noise(u * 17.0 + 9.1, v * 17.0 + 3.7) * 0.35
                val m = 0.6 * edge + 0.4 * n
                val a = max(3, min(255, Math.round(m * 255.0).toInt()))
                px[y * MASK_W + x] = (a shl 24) or 0xFFFFFF
            }
        }
        return arrayOf(KitTextures.Image.argb(px, MASK_W, MASK_H, true, false))
    }

    private fun noise(x: Double, y: Double): Double {
        val ix = floor(x).toInt()
        val iy = floor(y).toInt()
        var fx = x - ix.toDouble()
        var fy = y - iy.toDouble()
        fx = fx * fx * (3.0 - 2.0 * fx)
        fy = fy * fy * (3.0 - 2.0 * fy)
        val a = hash(ix, iy)
        val b = hash(ix + 1, iy)
        val c = hash(ix, iy + 1)
        val d = hash(ix + 1, iy + 1)
        return a + (b - a) * fx + (c - a) * fy + (a - b - c + d) * fx * fy
    }

    private fun hash(x: Int, y: Int): Double {
        var h = x * 374761393 + y * 668265263
        h = (h xor (h ushr 13)) * 1274126177
        return ((h xor (h ushr 16)) and 0xFFFF).toDouble() / 65535.0
    }

    enum class Foil(private val displayName: String, @JvmField val material: Material) : Displayable {
        GOLD("Gold", Material.GOLD),
        SILVER("Silver", Material.SILVER),
        ROSE_GOLD("Rose gold", Material.ROSE_GOLD),
        CUSTOM("Custom", Material.CUSTOM);

        override fun displayName(): String = displayName

        override fun description(): String = if (this == CUSTOM) "The Foil Tint color, metallic" else "$displayName leaf"
    }

    enum class Design(private val displayName: String, private val description: String) : Displayable {
        CELESTIAL("Celestial", "Stars and moons"),
        FLORAL("Floral", "Leaves and rosettes"),
        MINIMAL("Minimal", "Fine lines");

        override fun displayName(): String = displayName

        override fun description(): String = description
    }

    enum class Symbols(private val displayName: String, private val description: String, @JvmField vararg val set: Int) : Displayable {
        SKY("Sky", "Sun, moon, star", 0, 1, 2),
        FATE("Fate", "Eye, tower, wheel", 3, 4, 5),
        MIXED("Mixed", "All six", 0, 3, 1, 4, 2, 5);

        override fun displayName(): String = displayName

        override fun description(): String = description
    }

    class Card {
        @JvmField
        var x = 0.0

        @JvmField
        var y = 0.0

        @JvmField
        var z = 0.0

        @JvmField
        var rx = 0.0

        @JvmField
        var ry = 0.0

        @JvmField
        var rz = 0.0

        @JvmField
        var ux = 0.0

        @JvmField
        var uy = 0.0

        @JvmField
        var uz = 0.0

        @JvmField
        var nx = 0.0

        @JvmField
        var ny = 0.0

        @JvmField
        var nz = 0.0

        @JvmField
        var half = 0.0

        @JvmField
        var alpha = 1f

        @JvmField
        var symbol = 0

        @JvmField
        var cut = false

        @JvmField
        var cutA = 0.0

        @JvmField
        var cutB = 0.0

        @JvmField
        var cutD = 0.0

        fun cutBelow(y: Double) {
            cutLine(ry, uy, y - this.y)
        }

        fun cutLine(a: Double, b: Double, d: Double) {
            cut = true
            cutA = a
            cutB = b
            cutD = d
        }

        fun uncut() {
            cut = false
        }

        internal fun px(lx: Double, ly: Double, lz: Double): Double = x + rx * lx + ux * ly + nx * lz

        internal fun py(lx: Double, ly: Double, lz: Double): Double = y + ry * lx + uy * ly + ny * lz

        internal fun pz(lx: Double, ly: Double, lz: Double): Double = z + rz * lx + uz * ly + nz * lz
    }
}
