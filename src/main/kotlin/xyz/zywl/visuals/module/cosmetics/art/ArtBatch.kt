/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.cosmetics.art

import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt
import net.minecraft.client.renderer.GlStateManager
import net.minecraft.client.renderer.Tessellator
import net.minecraft.client.renderer.vertex.DefaultVertexFormats
import org.lwjgl.opengl.GL11
import xyz.zywl.visuals.render.Vfx

internal object ArtBatch {
    private const val MAX = 16384
    private const val MAX_CORNERS = MAX * 5
    private const val STRIDE = 7
    private const val PLAIN_STRIDE = 6
    private const val LEVELS = 18
    private val DATA = IntArray(MAX * STRIDE)
    private val QUADS = IntArray(MAX_CORNERS)
    private val CHUNKS = arrayOfNulls<IntArray>(LEVELS)
    private val PLAIN = arrayOfNulls<IntArray>(LEVELS)
    private var vertices = 0
    private var corners = 0
    private var art: ArtTexture? = null
    private var look = ArtLook()

    fun begin(art: ArtTexture, look: ArtLook): Boolean {
        if (!art.ready()) return false
        this.art = art
        this.look = look
        vertices = 0
        corners = 0
        return true
    }

    fun vertex(x: Double, y: Double, z: Double, u: Double, v: Double, nx: Double, ny: Double, nz: Double, color: Int): Int {
        if (vertices == MAX) return MAX - 1
        val o = vertices * STRIDE
        DATA[o] = x.toFloat().toRawBits()
        DATA[o + 1] = y.toFloat().toRawBits()
        DATA[o + 2] = z.toFloat().toRawBits()
        DATA[o + 3] = u.toFloat().toRawBits()
        DATA[o + 4] = v.toFloat().toRawBits()
        DATA[o + 5] = (color and 0xFF00FF00.toInt()) or ((color shr 16) and 0xFF) or ((color and 0xFF) shl 16)
        val k = 127.0 / max(1.0E-6, sqrt(nx * nx + ny * ny + nz * nz))
        DATA[o + 6] = ((nx * k).toInt() and 0xFF) or (((ny * k).toInt() and 0xFF) shl 8) or (((nz * k).toInt() and 0xFF) shl 16)
        return vertices++
    }

    fun vertex(s: Space, u: Double, v: Double, color: Int): Int = vertex(s.x, s.y, s.z, u, v, s.nx, s.ny, s.nz, color)

    fun quad(a: Int, b: Int, c: Int, d: Int) {
        if (corners + 4 > MAX_CORNERS) return
        QUADS[corners++] = a
        QUADS[corners++] = b
        QUADS[corners++] = c
        QUADS[corners++] = d
    }

    fun grid(first: Int, columns: Int, rows: Int) {
        for (r in 0 until rows - 1) {
            for (c in 0 until columns - 1) {
                val i = first + r * columns + c
                quad(i, i + 1, i + columns + 1, i + columns)
            }
        }
    }

    fun end() {
        val source = art ?: return
        art = null
        if (corners == 0) return
        Vfx.flush()
        if (ArtShader.usable()) {
            GlStateManager.bindTexture(source.texture())
            ArtShader.begin(look)
            try {
                submit(CHUNKS, STRIDE) { chunk, at, n ->
                    for (k in 0 until n) System.arraycopy(DATA, QUADS[at + k] * STRIDE, chunk, k * STRIDE, STRIDE)
                }
            } finally {
                ArtShader.end()
            }
        } else {
            GlStateManager.bindTexture(source.flattened(look))
            shadePlain()
            submit(PLAIN, PLAIN_STRIDE) { chunk, at, n ->
                for (k in 0 until n) System.arraycopy(DATA, QUADS[at + k] * STRIDE, chunk, k * PLAIN_STRIDE, PLAIN_STRIDE)
            }
        }
        Vfx.resetTextureBinding()
    }

    private fun shadePlain() {
        val cam = Vfx.camera()
        val lx = cam.rightX * 0.35 + cam.upX * 0.79 - cam.forwardX * 0.5
        val ly = cam.rightY * 0.35 + cam.upY * 0.79 - cam.forwardY * 0.5
        val lz = cam.rightZ * 0.35 + cam.upZ * 0.79 - cam.forwardZ * 0.5
        val floor = look.plainLight()
        for (i in 0 until vertices) {
            val o = i * STRIDE
            val n = DATA[o + 6]
            var nx = (n shl 24 shr 24) / 127.0
            var ny = (n shl 16 shr 24) / 127.0
            var nz = (n shl 8 shr 24) / 127.0
            if (nx * cam.forwardX + ny * cam.forwardY + nz * cam.forwardZ > 0.0) {
                nx = -nx
                ny = -ny
                nz = -nz
            }
            val k = (0.62 + 0.38 * max(0.0, nx * lx + ny * ly + nz * lz)).toFloat() * floor
            val c = look.plainTint(DATA[o + 5], java.lang.Float.intBitsToFloat(DATA[o + 4]))
            DATA[o + 5] = (min(255, Math.round((c ushr 24) * look.opacity)) shl 24) or
                (Math.round(((c shr 16) and 0xFF) * k) shl 16) or
                (Math.round(((c shr 8) and 0xFF) * k) shl 8) or
                Math.round((c and 0xFF) * k)
        }
    }

    private inline fun submit(chunks: Array<IntArray?>, stride: Int, fill: (IntArray, Int, Int) -> Unit) {
        val tessellator = Tessellator.getInstance()
        val wr = tessellator.worldRenderer
        wr.begin(GL11.GL_QUADS, if (stride == STRIDE) DefaultVertexFormats.POSITION_TEX_COLOR_NORMAL else DefaultVertexFormats.POSITION_TEX_COLOR)
        var at = 0
        for (k in LEVELS - 1 downTo 0) {
            val n = 1 shl k
            if ((corners and n) == 0) continue
            val chunk = chunks[k] ?: IntArray(n * stride).also { chunks[k] = it }
            fill(chunk, at, n)
            wr.addVertexData(chunk)
            at += n
        }
        tessellator.draw()
    }
}
