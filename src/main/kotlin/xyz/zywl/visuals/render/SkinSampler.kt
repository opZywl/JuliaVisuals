/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.render

import kotlin.math.max
import kotlin.math.min
import net.minecraft.client.renderer.GlStateManager
import net.minecraft.util.ResourceLocation
import org.lwjgl.BufferUtils
import org.lwjgl.opengl.GL11
import org.lwjgl.opengl.GL12
import xyz.zywl.visuals.core.Core
import xyz.zywl.visuals.fx.Rng

object SkinSampler {
    private const val MAX_CACHED = 24
    private const val MAX_SIZE = 1024
    private const val PIXEL = 0.05859375
    private val CACHE = object : LinkedHashMap<ResourceLocation, Image>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<ResourceLocation, Image>?): Boolean = size > MAX_CACHED
    }
    private var failed = false
    private val C0 = FloatArray(3)
    private val C1 = FloatArray(3)
    private val C2 = FloatArray(3)
    private val C3 = FloatArray(3)
    private val UV = FloatArray(4)

    @JvmStatic
    fun image(r: ResourceLocation?): Image? {
        if (r == null || failed) {
            return null
        }
        CACHE[r]?.let { return it }
        return try {
            val id = BodyProxy.texture(r)
            GlStateManager.bindTexture(id)
            Vfx.resetTextureBinding()
            val w = GL11.glGetTexLevelParameteri(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_WIDTH)
            val h = GL11.glGetTexLevelParameteri(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_HEIGHT)
            if (w <= 0 || h <= 0 || w > MAX_SIZE || h > MAX_SIZE) {
                return null
            }
            val buf = BufferUtils.createIntBuffer(w * h)
            GL11.glGetTexImage(GL11.GL_TEXTURE_2D, 0, GL12.GL_BGRA, GL12.GL_UNSIGNED_INT_8_8_8_8_REV, buf)
            val argb = IntArray(w * h)
            buf.get(argb)
            Image(w, h, argb).also { CACHE[r] = it }
        } catch (e: LinkageError) {
            readFailed(e)
        } catch (e: RuntimeException) {
            readFailed(e)
        }
    }

    private fun readFailed(e: Throwable): Image? {
        failed = true
        Core.LOG.warn("Skin colors could not be read; kill effects use plain colors instead", e)
        return null
    }

    @JvmStatic
    fun sample(
        s: BodyProxy.Snapshot,
        part: Int,
        count: Int,
        rng: Rng,
        lx: FloatArray,
        ly: FloatArray,
        lz: FloatArray,
        color: IntArray,
        offset: Int,
        fallback: Int,
    ): Int {
        val img = image(s.skin)
        val base = PlayerModel.base(part, s.slim)
        val wear = PlayerModel.wear(part, s.slim)
        val aw = base.w * base.h
        val ad = base.d * base.h
        val at = base.w * base.d
        val total = 2.0f * (aw + ad + at)
        var n = 0
        var k = 0
        while (k < count && offset + n < color.size) {
            val pick = rng.next() * total
            val face = when {
                pick < aw -> 4
                pick < 2.0f * aw -> 5
                pick < 2.0f * aw + ad -> 0
                pick < 2.0f * aw + 2.0f * ad -> 1
                pick < 2.0f * aw + 2.0f * ad + at -> 2
                else -> 3
            }
            val a = rng.next()
            val b = rng.next()
            val fc = PlayerModel.FACE_CORNERS[face]
            PlayerModel.corner(base, fc[0], C0)
            PlayerModel.corner(base, fc[1], C1)
            PlayerModel.corner(base, fc[2], C2)
            PlayerModel.corner(base, fc[3], C3)
            val px = C0[0] + (C1[0] - C0[0]) * a + (C3[0] - C0[0]) * b
            val py = C0[1] + (C1[1] - C0[1]) * a + (C3[1] - C0[1]) * b
            val pz = C0[2] + (C1[2] - C0[2]) * a + (C3[2] - C0[2]) * b
            val i = offset + n
            lx[i] = ((px - base.cx()).toDouble() * PIXEL).toFloat()
            ly[i] = ((py - base.cy()).toDouble() * PIXEL).toFloat()
            lz[i] = ((pz - base.cz()).toDouble() * PIXEL).toFloat()
            var c = fallback
            if (img != null) {
                PlayerModel.faceUV(wear, face, UV)
                val wu = ((UV[2] + (UV[0] - UV[2]) * a) / wear.texW.toFloat()).toDouble()
                val wv = ((UV[1] + (UV[3] - UV[1]) * b) / wear.texH.toFloat()).toDouble()
                val over = img.at(wu, wv)
                c = if ((over ushr 24) > 128) {
                    over or 0xFF000000.toInt()
                } else {
                    PlayerModel.faceUV(base, face, UV)
                    val u = ((UV[2] + (UV[0] - UV[2]) * a) / base.texW.toFloat()).toDouble()
                    val v = ((UV[1] + (UV[3] - UV[1]) * b) / base.texH.toFloat()).toDouble()
                    img.at(u, v) or 0xFF000000.toInt()
                }
            }
            color[i] = c
            n++
            k++
        }
        return n
    }

    @JvmStatic
    fun average(s: BodyProxy.Snapshot, part: Int, fallback: Int): Int {
        val img = image(s.skin) ?: return fallback
        val base = PlayerModel.base(part, s.slim)
        PlayerModel.faceUV(base, 4, UV)
        var r = 0L
        var g = 0L
        var b = 0L
        var n = 0
        for (k in 0 until 16) {
            val u = (UV[0].toDouble() + (UV[2] - UV[0]).toDouble() * ((k % 4).toDouble() + 0.5) / 4.0) / base.texW.toDouble()
            val v = (UV[1].toDouble() + (UV[3] - UV[1]).toDouble() * ((k / 4).toDouble() + 0.5) / 4.0) / base.texH.toDouble()
            val c = img.at(u, v)
            r += ((c shr 16) and 0xFF).toLong()
            g += ((c shr 8) and 0xFF).toLong()
            b += (c and 0xFF).toLong()
            n++
        }
        return 0xFF000000.toInt() or ((r / n).toInt() shl 16) or ((g / n).toInt() shl 8) or (b / n).toInt()
    }

    class Image internal constructor(
        @JvmField val width: Int,
        @JvmField val height: Int,
        private val argb: IntArray,
    ) {
        fun pixels(): IntArray = argb

        fun at(u: Double, v: Double): Int {
            val x = max(0, min(width - 1, (u * width.toDouble()).toInt()))
            val y = max(0, min(height - 1, (v * height.toDouble()).toInt()))
            return argb[y * width + x]
        }
    }
}
