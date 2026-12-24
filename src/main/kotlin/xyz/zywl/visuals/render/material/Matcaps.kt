/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.render.material

import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import kotlin.math.min
import net.minecraft.client.renderer.GlStateManager
import net.minecraft.client.renderer.texture.TextureUtil
import org.lwjgl.BufferUtils
import org.lwjgl.opengl.EXTTextureFilterAnisotropic
import org.lwjgl.opengl.GL11
import org.lwjgl.opengl.GL12
import org.lwjgl.opengl.GLContext
import xyz.zywl.visuals.core.Core

object Matcaps {
    private const val STAND_IN_SIZE = 32
    private const val MAX_ANISOTROPY = 4.0f
    private val PRESETS = Material.values().size - 1
    private val FINISHES = Finish.values().size
    private val SLOTS = PRESETS + FINISHES * 2
    private val TEXTURES = IntArray(SLOTS)
    private val REQUESTED = BooleanArray(SLOTS)
    private val PAINTED = arrayOfNulls<IntArray>(SLOTS)
    private var standIn = 0
    private var maxAnisotropy = -1.0f
    private val PAINTER: ExecutorService = Executors.newSingleThreadExecutor { r ->
        Thread(r, "Julia matcaps").apply {
            isDaemon = true
            priority = Thread.MIN_PRIORITY
        }
    }

    @JvmStatic
    fun prefetch() {
        request(slot(Material.CUSTOM, Finish.METALLIC, true))
        request(slot(Material.CUSTOM, Finish.METALLIC, false))
    }

    private fun slot(m: Material, f: Finish?, shader: Boolean): Int {
        if (m != Material.CUSTOM) {
            return m.ordinal
        }
        return PRESETS + (if (shader) 0 else FINISHES) + f!!.ordinal
    }

    @JvmStatic
    fun ready(m: Material, f: Finish?, shader: Boolean): Boolean {
        val s = slot(m, f, shader)
        pollUpload(s)
        return TEXTURES[s] != 0
    }

    @JvmStatic
    fun texture(m: Material, f: Finish?, shader: Boolean): Int {
        val s = slot(m, f, shader)
        pollUpload(s)
        if (TEXTURES[s] != 0) {
            return TEXTURES[s]
        }
        request(s)
        return standIn()
    }

    private fun pollUpload(s: Int) {
        if (TEXTURES[s] != 0) {
            return
        }
        synchronized(PAINTED) {
            val px = PAINTED[s]
            PAINTED[s] = null
            if (px != null) {
                TEXTURES[s] = upload(px, MatcapPainter.SIZE)
            }
        }
    }

    private fun request(s: Int) {
        if (REQUESTED[s]) {
            return
        }
        REQUESTED[s] = true
        PAINTER.execute {
            try {
                val start = System.nanoTime()
                val px = MatcapPainter.paint(lookOf(s), MatcapPainter.SIZE, tintable(s))
                synchronized(PAINTED) {
                    PAINTED[s] = px
                }
                Core.LOG.debug("Matcap {} painted in {} ms", s, (System.nanoTime() - start) / 1000000L)
            } catch (e: RuntimeException) {
                Core.LOG.warn("Painting a material failed; it keeps its stand-in", e)
            }
        }
    }

    private fun lookOf(s: Int): MatcapPainter.Look {
        if (s < PRESETS) {
            return MatcapPainter.look(Material.values()[s])
        }
        return MatcapPainter.look(Finish.values()[(s - PRESETS) % FINISHES])
    }

    private fun tintable(s: Int): Boolean = s >= PRESETS && s < PRESETS + FINISHES

    private fun standIn(): Int {
        if (standIn == 0) {
            standIn = upload(MatcapPainter.paint(MatcapPainter.look(Finish.SATIN), STAND_IN_SIZE, false), STAND_IN_SIZE)
        }
        return standIn
    }

    @JvmStatic
    fun paintAllForTest() {
        for (s in 0 until SLOTS) {
            if (TEXTURES[s] != 0) {
                continue
            }
            REQUESTED[s] = true
            TEXTURES[s] = upload(MatcapPainter.paint(lookOf(s), MatcapPainter.SIZE, tintable(s)), MatcapPainter.SIZE)
        }
    }

    @JvmStatic
    fun stateForTest(): String = "${TEXTURES.count { it != 0 }} of $SLOTS"

    private fun upload(argb: IntArray, size: Int): Int {
        val id = TextureUtil.glGenTextures()
        GlStateManager.bindTexture(id)
        val levels = Integer.numberOfTrailingZeros(size)
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_MAX_LEVEL, levels)
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR_MIPMAP_LINEAR)
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR)
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE)
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE)
        if (anisotropy() > 1.0f) {
            GL11.glTexParameterf(GL11.GL_TEXTURE_2D, EXTTextureFilterAnisotropic.GL_TEXTURE_MAX_ANISOTROPY_EXT, min(MAX_ANISOTROPY, anisotropy()))
        }
        var level = argb
        var s = size
        for (l in 0..levels) {
            val buffer = BufferUtils.createIntBuffer(s * s)
            buffer.put(level, 0, s * s)
            buffer.flip()
            GL11.glTexImage2D(GL11.GL_TEXTURE_2D, l, GL11.GL_RGBA8, s, s, 0, GL12.GL_BGRA, GL12.GL_UNSIGNED_INT_8_8_8_8_REV, buffer)
            if (l < levels) {
                level = half(level, s)
                s /= 2
            }
        }
        return id
    }

    private fun half(src: IntArray, s: Int): IntArray {
        val h = s / 2
        val dst = IntArray(h * h)
        for (y in 0 until h) {
            for (x in 0 until h) {
                var a = 0
                var r = 0
                var g = 0
                var b = 0
                for (k in 0 until 4) {
                    val c = src[(y * 2 + (k shr 1)) * s + x * 2 + (k and 1)]
                    a += c ushr 24
                    r += (c shr 16) and 0xFF
                    g += (c shr 8) and 0xFF
                    b += c and 0xFF
                }
                dst[y * h + x] = ((a + 2) / 4 shl 24) or ((r + 2) / 4 shl 16) or ((g + 2) / 4 shl 8) or ((b + 2) / 4)
            }
        }
        return dst
    }

    private fun anisotropy(): Float {
        if (maxAnisotropy < 0.0f) {
            maxAnisotropy = try {
                if (GLContext.getCapabilities().GL_EXT_texture_filter_anisotropic) {
                    GL11.glGetFloat(EXTTextureFilterAnisotropic.GL_MAX_TEXTURE_MAX_ANISOTROPY_EXT)
                } else {
                    1.0f
                }
            } catch (e: LinkageError) {
                1.0f
            } catch (e: RuntimeException) {
                1.0f
            }
        }
        return maxAnisotropy
    }
}
