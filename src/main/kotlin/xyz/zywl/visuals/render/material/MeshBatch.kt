/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.render.material

import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt
import net.minecraft.client.renderer.GlStateManager
import net.minecraft.client.renderer.Tessellator
import net.minecraft.client.renderer.vertex.DefaultVertexFormats
import net.minecraft.client.renderer.vertex.VertexFormat
import org.lwjgl.opengl.GL11
import xyz.zywl.visuals.core.GameClock
import xyz.zywl.visuals.render.RenderState
import xyz.zywl.visuals.render.Textures
import xyz.zywl.visuals.render.Vfx

object MeshBatch {
    const val MAX_STAGED = 24576
    private const val MAX_QUAD_INDICES = MAX_STAGED * 4
    private const val MAX_TRI_INDICES = MAX_STAGED * 2
    private const val MAPPED_INTS = 6
    private const val PACKED_INTS = 7
    private const val CHUNK_LEVELS = 18
    private const val REFERENCE_HEIGHT = 1080.0f
    private const val HASH = 65536
    private const val EMPTY = Int.MIN_VALUE

    @JvmField
    val X = FloatArray(MAX_STAGED)

    @JvmField
    val Y = FloatArray(MAX_STAGED)

    @JvmField
    val Z = FloatArray(MAX_STAGED)

    @JvmField
    val NX = FloatArray(MAX_STAGED)

    @JvmField
    val NY = FloatArray(MAX_STAGED)

    @JvmField
    val NZ = FloatArray(MAX_STAGED)

    @JvmField
    val C = IntArray(MAX_STAGED)

    @JvmField
    val G = FloatArray(MAX_STAGED)

    private val SU = FloatArray(MAX_STAGED)
    private val SV = FloatArray(MAX_STAGED)
    private val SC = IntArray(MAX_STAGED)
    private val SHEEN = IntArray(MAX_STAGED)
    private val QUADS = IntArray(MAX_QUAD_INDICES)
    private val TRIS = IntArray(MAX_TRI_INDICES)
    private var staged = 0
    private var quads = 0
    private var tris = 0
    private var material = Material.CUSTOM
    private var finish = Finish.METALLIC
    private var light = 1.0f
    private var rim = 0.0f
    private var rimColor = -1
    private var cull = false
    private var depthWrite = false
    private var open = false
    private val DATA = IntArray(MAX_QUAD_INDICES * PACKED_INTS)
    private val CHUNKS6 = arrayOfNulls<IntArray>(CHUNK_LEVELS)
    private val CHUNKS7 = arrayOfNulls<IntArray>(CHUNK_LEVELS)
    private var outlined = false
    private var outlineColor = 0
    private var outlineWidth = 0.0f
    private var outlineBoil = 0.0f
    private var outlineBoilStep = 0L
    private var hull: Hull? = null
    private val HX = FloatArray(MAX_STAGED)
    private val HY = FloatArray(MAX_STAGED)
    private val HZ = FloatArray(MAX_STAGED)
    private val PACKED = IntArray(MAX_STAGED * PACKED_INTS)

    @JvmStatic
    fun begin(m: Material?, f: Finish?, light: Float, rim: Float, rimColor: Int, cull: Boolean, depthWrite: Boolean) {
        material = m ?: Material.CUSTOM
        finish = f ?: Finish.METALLIC
        this.light = max(0.0f, min(1.0f, light))
        this.rim = max(0.0f, rim)
        this.rimColor = rimColor
        this.cull = cull
        this.depthWrite = depthWrite
        staged = 0
        quads = 0
        tris = 0
        open = true
        outlined = false
    }

    @JvmStatic
    fun outline(color: Int, widthPx: Float, boil: Float, boilRate: Float) {
        outline(color, widthPx, boil, boilRate, GameClock.nanos())
    }

    @JvmStatic
    fun outline(color: Int, widthPx: Float, boil: Float, boilRate: Float, now: Long) {
        outlined = widthPx > 0.0f && (color ushr 24) > 0
        outlineColor = color
        outlineWidth = widthPx
        outlineBoil = max(0.0f, min(1.0f, boil))
        outlineBoilStep = if (boilRate > 0.0f) floor(now.toDouble() / 1.0E9 * boilRate.toDouble()).toLong() else 0L
    }

    private fun drawHull() {
        val h = hull ?: Hull().also { hull = it }
        for (i in 0 until staged) {
            val qx = Math.round(X[i] * 512.0f)
            val qy = Math.round(Y[i] * 512.0f)
            val qz = Math.round(Z[i] * 512.0f)
            var at = ((qx * 73856093) xor (qy * 19349663) xor (qz * 83492791)) and (HASH - 1)
            while (true) {
                if (h.keyX[at] == EMPTY) {
                    h.keyX[at] = qx
                    h.keyY[at] = qy
                    h.keyZ[at] = qz
                    h.sumX[at] = NX[i]
                    h.sumY[at] = NY[i]
                    h.sumZ[at] = NZ[i]
                    h.used[h.usedCount++] = at
                    break
                }
                if (h.keyX[at] == qx && h.keyY[at] == qy && h.keyZ[at] == qz) {
                    h.sumX[at] += NX[i]
                    h.sumY[at] += NY[i]
                    h.sumZ[at] += NZ[i]
                    break
                }
                at = (at + 1) and (HASH - 1)
            }
            h.slot[i] = at
        }
        val cam = Vfx.camera()
        val scaleY = if (cam.projectionScaleY > 0.1) cam.projectionScaleY else 1.428
        val perDepth = (outlineWidth / REFERENCE_HEIGHT).toDouble() * 2.0 / scaleY
        for (i in 0 until staged) {
            val at = h.slot[i]
            var mx = h.sumX[at]
            var my = h.sumY[at]
            var mz = h.sumZ[at]
            val ml = sqrt((mx * mx + my * my + mz * mz).toDouble()).toFloat()
            val dx: Float
            val dy: Float
            val dz: Float
            if (ml < 1.0E-4f) {
                dx = NX[i]
                dy = NY[i]
                dz = NZ[i]
            } else {
                mx /= ml
                my /= ml
                mz /= ml
                val own = max(0.3f, mx * NX[i] + my * NY[i] + mz * NZ[i])
                dx = mx / own
                dy = my / own
                dz = mz / own
            }
            val depth = (X[i].toDouble() - cam.posX) * cam.forwardX + (Y[i].toDouble() - cam.posY) * cam.forwardY + (Z[i].toDouble() - cam.posZ) * cam.forwardZ
            var w = perDepth * max(0.05, depth)
            if (outlineBoil > 0.0f) {
                var k = at * 31 + outlineBoilStep.toInt() * -1640531535
                k = k xor (k ushr 15)
                k *= -2048144789
                k = k xor (k ushr 13)
                w *= 1.0 + outlineBoil.toDouble() * (((k ushr 8) and 0xFFFF).toDouble() / 65535.0 - 0.5) * 1.1
            }
            HX[i] = (X[i].toDouble() + dx.toDouble() * w).toFloat()
            HY[i] = (Y[i].toDouble() + dy.toDouble() * w).toFloat()
            HZ[i] = (Z[i].toDouble() + dz.toDouble() * w).toFloat()
        }
        for (k in 0 until h.usedCount) {
            h.keyX[h.used[k]] = EMPTY
        }
        h.usedCount = 0
        GlStateManager.bindTexture(Textures.WHITE)
        Vfx.resetTextureBinding()
        GlStateManager.enableCull()
        GlStateManager.cullFace(GL11.GL_FRONT)
        try {
            submit(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX_COLOR, packHull(QUADS, quads), MAPPED_INTS)
            submit(GL11.GL_TRIANGLES, DefaultVertexFormats.POSITION_TEX_COLOR, packHull(TRIS, tris), MAPPED_INTS)
        } finally {
            GlStateManager.cullFace(GL11.GL_BACK)
            if (!cull) {
                GlStateManager.disableCull()
            }
        }
    }

    private fun packHull(idx: IntArray, count: Int): Int {
        val oa = outlineColor ushr 24
        for (k in 0 until count) {
            val i = idx[k]
            val o = k * MAPPED_INTS
            DATA[o] = HX[i].toRawBits()
            DATA[o + 1] = HY[i].toRawBits()
            DATA[o + 2] = HZ[i].toRawBits()
            DATA[o + 3] = 0.5f.toRawBits()
            DATA[o + 4] = 0.5f.toRawBits()
            val a = (C[i] ushr 24) * oa / 255
            DATA[o + 5] = abgr((a shl 24) or (outlineColor and 0xFFFFFF))
        }
        return count
    }

    @JvmStatic
    fun stage(n: Int): Int {
        if (staged + n > MAX_STAGED) {
            flush()
        }
        val at = staged
        staged += min(n, MAX_STAGED - staged)
        return at
    }

    @JvmStatic
    fun room(): Int = MAX_STAGED - staged

    @JvmStatic
    fun vertex(i: Int, x: Double, y: Double, z: Double, nx: Double, ny: Double, nz: Double, color: Int, glint: Float) {
        X[i] = x.toFloat()
        Y[i] = y.toFloat()
        Z[i] = z.toFloat()
        NX[i] = nx.toFloat()
        NY[i] = ny.toFloat()
        NZ[i] = nz.toFloat()
        C[i] = color
        G[i] = glint
    }

    @JvmStatic
    fun fade(from: Int, n: Int, k: Float) {
        if (k >= 0.999f) {
            return
        }
        for (i in from until from + n) {
            val a = Math.round((C[i] ushr 24).toFloat() * max(0.0f, k))
            C[i] = (a shl 24) or (C[i] and 0xFFFFFF)
        }
    }

    private fun facesOut(a: Int, b: Int, c: Int): Boolean {
        val uy = Y[b] - Y[a]
        val vz = Z[c] - Z[a]
        val uz = Z[b] - Z[a]
        val vy = Y[c] - Y[a]
        val cx = uy * vz - uz * vy
        val vx = X[c] - X[a]
        val ux = X[b] - X[a]
        val cy = uz * vx - ux * vz
        val cz = ux * vy - uy * vx
        return cx * (NX[a] + NX[b] + NX[c]) + cy * (NY[a] + NY[b] + NY[c]) + cz * (NZ[a] + NZ[b] + NZ[c]) >= 0.0f
    }

    @JvmStatic
    fun tri(a: Int, b: Int, c: Int) {
        if (tris + 3 > MAX_TRI_INDICES) {
            return
        }
        TRIS[tris++] = a
        if (facesOut(a, b, c)) {
            TRIS[tris++] = b
            TRIS[tris++] = c
        } else {
            TRIS[tris++] = c
            TRIS[tris++] = b
        }
    }

    @JvmStatic
    fun facingOut(a: Int, b: Int, c: Int): Boolean = facesOut(a, b, c)

    @JvmStatic
    fun quad(a: Int, b: Int, c: Int, d: Int, asGiven: Boolean) {
        if (quads + 4 > MAX_QUAD_INDICES) {
            return
        }
        QUADS[quads++] = a
        if (asGiven) {
            QUADS[quads++] = b
            QUADS[quads++] = c
            QUADS[quads++] = d
        } else {
            QUADS[quads++] = d
            QUADS[quads++] = c
            QUADS[quads++] = b
        }
    }

    @JvmStatic
    fun quad(a: Int, b: Int, c: Int, d: Int) {
        if (quads + 4 > MAX_QUAD_INDICES) {
            return
        }
        QUADS[quads++] = a
        if (facesOut(a, b, c)) {
            QUADS[quads++] = b
            QUADS[quads++] = c
            QUADS[quads++] = d
        } else {
            QUADS[quads++] = d
            QUADS[quads++] = c
            QUADS[quads++] = b
        }
    }

    @JvmStatic
    fun end() {
        flush()
        open = false
    }

    private fun flush() {
        if (!open || quads + tris == 0) {
            staged = 0
            quads = 0
            tris = 0
            return
        }
        Vfx.flush()
        val shader = MaterialShader.usable()
        val tintable = material == Material.CUSTOM
        val glass = material.translucent(finish)
        val texture = Matcaps.texture(material, finish, shader)
        val standInTint = if (Matcaps.ready(material, finish, shader) || tintable) 0 else material.swatch()
        GlStateManager.bindTexture(texture)
        Vfx.resetTextureBinding()
        if (cull) {
            GlStateManager.enableCull()
        }
        try {
            if (shader) {
                drawShaded(tintable, glass, standInTint)
            } else {
                drawFallback(tintable, glass, standInTint)
            }
            if (outlined) {
                drawHull()
            }
        } finally {
            if (cull) {
                GlStateManager.disableCull()
            }
            Vfx.resetTextureBinding()
            staged = 0
            quads = 0
            tris = 0
        }
    }

    private fun drawShaded(tintable: Boolean, glass: Boolean, standInTint: Int) {
        MaterialShader.begin(tintable || standInTint != 0, light, rimColor, rim, glass)
        try {
            packStaged(standInTint)
            submitCorners(GL11.GL_QUADS, QUADS, quads)
            submitCorners(GL11.GL_TRIANGLES, TRIS, tris)
        } finally {
            MaterialShader.end()
        }
    }

    private fun packStaged(standInTint: Int) {
        val noGlint = toon()
        for (i in 0 until staged) {
            val o = i * PACKED_INTS
            PACKED[o] = X[i].toRawBits()
            PACKED[o + 1] = Y[i].toRawBits()
            PACKED[o + 2] = Z[i].toRawBits()
            PACKED[o + 3] = (if (noGlint) 0.0f else G[i]).toRawBits()
            PACKED[o + 4] = 0
            PACKED[o + 5] = abgr(if (standInTint != 0) withAlpha(standInTint, C[i] ushr 24) else C[i])
            PACKED[o + 6] = ((NX[i] * 127.0f).toInt() and 0xFF) or
                (((NY[i] * 127.0f).toInt() and 0xFF) shl 8) or
                (((NZ[i] * 127.0f).toInt() and 0xFF) shl 16)
        }
    }

    private fun submitCorners(mode: Int, idx: IntArray, count: Int) {
        if (count == 0) {
            return
        }
        val tessellator = Tessellator.getInstance()
        val wr = tessellator.worldRenderer
        wr.begin(mode, DefaultVertexFormats.POSITION_TEX_COLOR_NORMAL)
        var at = 0
        for (k in CHUNKS7.size - 1 downTo 0) {
            val n = 1 shl k
            if ((count and n) == 0) {
                continue
            }
            val chunk = CHUNKS7[k] ?: IntArray(n * PACKED_INTS).also { CHUNKS7[k] = it }
            for (c in 0 until n) {
                System.arraycopy(PACKED, idx[at + c] * PACKED_INTS, chunk, c * PACKED_INTS, PACKED_INTS)
            }
            wr.addVertexData(chunk)
            at += n
        }
        tessellator.draw()
    }

    private fun drawFallback(tintable: Boolean, glass: Boolean, standInTint: Int) {
        val cam = Vfx.camera()
        var anySheen = false
        for (i in 0 until staged) {
            val dx = X[i].toDouble() - cam.posX
            val dy = Y[i].toDouble() - cam.posY
            val dz = Z[i].toDouble() - cam.posZ
            var dl = sqrt(dx * dx + dy * dy + dz * dz)
            if (dl < 1.0E-9) {
                dl = 1.0E-9
            }
            var nx = NX[i].toDouble() * cam.rightX + NY[i].toDouble() * cam.rightY + NZ[i].toDouble() * cam.rightZ
            val ux = (dx * cam.rightX + dy * cam.rightY + dz * cam.rightZ) / dl
            var ny = NX[i].toDouble() * cam.upX + NY[i].toDouble() * cam.upY + NZ[i].toDouble() * cam.upZ
            val uy = (dx * cam.upX + dy * cam.upY + dz * cam.upZ) / dl
            var nz = -(NX[i].toDouble() * cam.forwardX + NY[i].toDouble() * cam.forwardY + NZ[i].toDouble() * cam.forwardZ)
            val uz = -(dx * cam.forwardX + dy * cam.forwardY + dz * cam.forwardZ) / dl
            var nu = nx * ux + ny * uy + nz * uz
            if (nu > 0.0) {
                nx = -nx
                ny = -ny
                nz = -nz
                nu = -nu
            }
            val rx = ux - 2.0 * nu * nx
            val ry = uy - 2.0 * nu * ny
            val rz = uz - 2.0 * nu * nz
            val m = 2.0 * sqrt(rx * rx + ry * ry + (rz + 1.0) * (rz + 1.0))
            SU[i] = (rx / m + 0.5).toFloat()
            SV[i] = (ry / m + 0.5).toFloat()
            val facing = min(1.0, -nu).toFloat()
            val edge = 1.0f - facing
            val c = C[i]
            var alpha = c ushr 24
            if (glass) {
                alpha = Math.round(alpha.toFloat() * (0.3f + 0.65f * edge * edge))
            }
            val base = if (standInTint != 0) standInTint else if (tintable) c else -1
            val r = ((base shr 16) and 0xFF).toFloat() / 255.0f * light
            val g = ((base shr 8) and 0xFF).toFloat() / 255.0f * light
            val b = (base and 0xFF).toFloat() / 255.0f * light
            SC[i] = (alpha shl 24) or (channel(r) shl 16) or (channel(g) shl 8) or channel(b)
            val rimA = rim * edge * edge * edge
            val glint = if (toon()) 0.0f else G[i] * (0.35f + 0.65f * facing) * max(light, 0.35f)
            val sr = ((rimColor shr 16) and 0xFF).toFloat() / 255.0f * rimA + glint
            val sg = ((rimColor shr 8) and 0xFF).toFloat() / 255.0f * rimA + glint
            val sb = (rimColor and 0xFF).toFloat() / 255.0f * rimA + glint
            val s = max(sr, max(sg, sb))
            if (s > 0.004f && alpha > 0) {
                anySheen = true
                SHEEN[i] = (alpha shl 24) or (channel(sr) shl 16) or (channel(sg) shl 8) or channel(sb)
            } else {
                SHEEN[i] = 0
            }
        }
        submit(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX_COLOR, packMapped(QUADS, quads), MAPPED_INTS)
        submit(GL11.GL_TRIANGLES, DefaultVertexFormats.POSITION_TEX_COLOR, packMapped(TRIS, tris), MAPPED_INTS)
        if (!anySheen) {
            return
        }
        GlStateManager.bindTexture(Textures.WHITE)
        Vfx.resetTextureBinding()
        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA)
        GlStateManager.depthMask(false)
        submit(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX_COLOR, packSheen(QUADS, quads, 4), MAPPED_INTS)
        submit(GL11.GL_TRIANGLES, DefaultVertexFormats.POSITION_TEX_COLOR, packSheen(TRIS, tris, 3), MAPPED_INTS)
        RenderState.translucent(depthWrite)
    }

    private fun channel(v: Float): Int = Math.round(min(1.0f, v) * 255.0f)

    private fun packMapped(idx: IntArray, count: Int): Int {
        for (k in 0 until count) {
            val i = idx[k]
            val o = k * MAPPED_INTS
            DATA[o] = X[i].toRawBits()
            DATA[o + 1] = Y[i].toRawBits()
            DATA[o + 2] = Z[i].toRawBits()
            DATA[o + 3] = SU[i].toRawBits()
            DATA[o + 4] = SV[i].toRawBits()
            DATA[o + 5] = abgr(SC[i])
        }
        return count
    }

    private fun packSheen(idx: IntArray, count: Int, corners: Int): Int {
        var n = 0
        var k = 0
        while (k + corners <= count) {
            var any = 0
            for (j in 0 until corners) {
                any = any or SHEEN[idx[k + j]]
            }
            if (any != 0) {
                for (j in 0 until corners) {
                    val i = idx[k + j]
                    val o = n * MAPPED_INTS
                    DATA[o] = X[i].toRawBits()
                    DATA[o + 1] = Y[i].toRawBits()
                    DATA[o + 2] = Z[i].toRawBits()
                    DATA[o + 3] = 0.5f.toRawBits()
                    DATA[o + 4] = 0.5f.toRawBits()
                    DATA[o + 5] = abgr(SHEEN[i])
                    n++
                }
            }
            k += corners
        }
        return n
    }

    private fun submit(mode: Int, format: VertexFormat, vertices: Int, intsPerVertex: Int) {
        if (vertices == 0) {
            return
        }
        val tessellator = Tessellator.getInstance()
        val wr = tessellator.worldRenderer
        wr.begin(mode, format)
        val chunks = if (intsPerVertex == PACKED_INTS) CHUNKS7 else CHUNKS6
        var offset = 0
        for (k in chunks.size - 1 downTo 0) {
            val n = 1 shl k
            if ((vertices and n) == 0) {
                continue
            }
            val chunk = chunks[k] ?: IntArray(n * intsPerVertex).also { chunks[k] = it }
            System.arraycopy(DATA, offset, chunk, 0, n * intsPerVertex)
            wr.addVertexData(chunk)
            offset += n * intsPerVertex
        }
        tessellator.draw()
    }

    private fun toon(): Boolean = finish == Finish.TOON && material == Material.CUSTOM

    private fun abgr(c: Int): Int = (c and 0xFF00FF00.toInt()) or ((c shr 16) and 0xFF) or ((c and 0xFF) shl 16)

    private fun withAlpha(rgb: Int, alpha: Int): Int = (alpha shl 24) or (rgb and 0xFFFFFF)

    @JvmStatic
    fun stateForTest(): String = MaterialShader.stateForTest() + ", matcaps " + Matcaps.stateForTest()

    @JvmStatic
    fun forceFallbackForTest(on: Boolean?) {
        MaterialShader.forceFallbackForTest(on)
    }

    private class Hull {
        val keyX = IntArray(HASH).apply { fill(EMPTY) }
        val keyY = IntArray(HASH)
        val keyZ = IntArray(HASH)
        val sumX = FloatArray(HASH)
        val sumY = FloatArray(HASH)
        val sumZ = FloatArray(HASH)
        val used = IntArray(HASH)
        val slot = IntArray(MAX_STAGED)
        var usedCount = 0
    }
}
