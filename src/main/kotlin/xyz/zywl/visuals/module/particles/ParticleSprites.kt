/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.particles

import java.awt.image.BufferedImage
import net.minecraft.client.Minecraft
import net.minecraft.client.renderer.texture.TextureUtil
import net.minecraft.client.resources.IReloadableResourceManager
import net.minecraft.client.resources.IResourceManager
import net.minecraft.client.resources.IResourceManagerReloadListener
import net.minecraft.util.ResourceLocation
import xyz.zywl.visuals.core.Core

internal class ParticleSprites : IResourceManagerReloadListener {
    private val cellAverage = IntArray(256) { -1 }
    private val cellGlow = FloatArray(256) { 1.0f }
    private var pixels: IntArray? = null
    private var width = 128
    private var height = 128
    private var snowballAverage = -854278
    private var critPlain = true
    private var sharpPlain = true
    private var smoothTexture = -1
    private var smoothDirty = true
    private var version = 0

    fun register() {
        try {
            if (Minecraft.getMinecraft().resourceManager is IReloadableResourceManager) {
                (Minecraft.getMinecraft().resourceManager as IReloadableResourceManager).registerReloadListener(this)
            }
        } catch (e: RuntimeException) {
            Core.LOG.warn("Particles: could not listen to resource reloads", e)
        }
    }

    override fun onResourceManagerReload(manager: IResourceManager?) {
        try {
            val image = read(manager, PARTICLES)
            val w = image.width
            val h = image.height
            val p = IntArray(w * h)
            image.getRGB(0, 0, w, h, p, 0, w)
            pixels = p
            width = w
            height = h
            val cw = Math.max(1, w / 16)
            val ch = Math.max(1, h / 16)
            for (i in 0 until 256) {
                val x0 = i % 16 * cw
                val y0 = i / 16 * ch
                cellAverage[i] = if (x0 + cw <= w && y0 + ch <= h) ImageOps.average(p, w, x0, y0, cw, ch) else -1
                cellGlow[i] = ParticleRenderer.glowStrength(cellAverage[i])
            }
            critPlain = isPlain(p, w, CRIT_SPRITE, cw, ch)
            sharpPlain = isPlain(p, w, SHARP_SPRITE, cw, ch)
        } catch (e: Exception) {
            Core.LOG.warn("Particles: could not read particles.png: {}", e.toString())
            pixels = null
        }
        try {
            val snow = read(manager, SNOWBALL)
            val p = IntArray(snow.width * snow.height)
            snow.getRGB(0, 0, snow.width, snow.height, p, 0, snow.width)
            snowballAverage = ImageOps.average(p, snow.width, 0, 0, snow.width, snow.height) or 0xff000000.toInt()
        } catch (_: Exception) {
            snowballAverage = -854278
        }
        smoothDirty = true
        ++version
    }

    fun width(): Int = width
    fun height(): Int = height
    fun version(): Int = version
    fun cellAverage(cell: Int): Int = cellAverage[cell]
    fun cellGlowStrength(cell: Int): Float = cellGlow[cell]
    fun spriteAverage(sprite: Int): Int = cellAverage[sprite and 0xff]
    fun snowballAverage(): Int = snowballAverage
    fun isPlain(sharp: Boolean): Boolean = if (sharp) sharpPlain else critPlain

    fun smoothTexture(): Int {
        if (!smoothDirty) return smoothTexture
        smoothDirty = false
        ImageOps.delete(smoothTexture)
        smoothTexture = -1
        val p = pixels
        if (p == null || width % 16 != 0 || height % 16 != 0) return -1
        try {
            val cw = width / 16
            val ch = height / 16
            var levels = 1
            var c = Math.min(cw, ch)
            while (c >= 4) {
                ++levels
                c = c shr 1
            }
            val ws = IntArray(levels)
            val hs = IntArray(levels)
            var level = p.clone()
            var w = width
            var h = height
            val data = Array(levels) { l ->
                bleedCells(level, w, h)
                val current = level
                ws[l] = w
                hs[l] = h
                if (l + 1 < levels) {
                    level = ImageOps.halve(level, w, h)
                    w = Math.max(1, w / 2)
                    h = Math.max(1, h / 2)
                }
                current
            }
            smoothTexture = ImageOps.upload(data, ws, hs, true)
        } catch (e: LinkageError) {
            Core.LOG.warn("Particles: could not make the smooth particle texture", e)
            smoothTexture = -1
        } catch (e: RuntimeException) {
            Core.LOG.warn("Particles: could not make the smooth particle texture", e)
            smoothTexture = -1
        }
        return smoothTexture
    }

    companion object {
        @JvmField
        val PARTICLES = ResourceLocation("textures/particle/particles.png")
        private val SNOWBALL = ResourceLocation("textures/items/snowball.png")
        const val CRIT_SPRITE = 65
        const val SHARP_SPRITE = 66

        @JvmStatic
        fun cell(u: Float, v: Float): Int {
            val x = Math.max(0, Math.min(15, (u * 16.0f + 0.01f).toInt()))
            val y = Math.max(0, Math.min(15, (v * 16.0f + 0.01f).toInt()))
            return y * 16 + x
        }

        private fun read(manager: IResourceManager?, location: ResourceLocation): BufferedImage {
            val input = manager!!.getResource(location).inputStream
            return TextureUtil.readBufferedImage(input)
        }

        private fun isPlain(p: IntArray, w: Int, sprite: Int, cw: Int, ch: Int): Boolean {
            val x0 = sprite % 16 * cw
            val y0 = sprite / 16 * ch
            var chroma = 0L
            var weight = 0L
            var max = 0
            for (y in y0 until y0 + ch) {
                for (x in x0 until x0 + cw) {
                    val c = p[y * w + x]
                    val a = c ushr 24
                    if (a < 32) continue
                    val r = c shr 16 and 0xff
                    val g = c shr 8 and 0xff
                    val b = c and 0xff
                    val spread = Math.max(r, Math.max(g, b)) - Math.min(r, Math.min(g, b))
                    chroma += spread.toLong() * a.toLong()
                    weight += a.toLong()
                    max = Math.max(max, spread)
                }
            }
            return weight == 0L || chroma / weight < 14L && max < 48
        }

        private fun bleedCells(p: IntArray, w: Int, h: Int) {
            val cw = w / 16
            val ch = h / 16
            if (cw < 1 || ch < 1) return
            val cell = IntArray(cw * ch)
            for (cy in 0 until 16) {
                for (cx in 0 until 16) {
                    for (y in 0 until ch) System.arraycopy(p, (cy * ch + y) * w + cx * cw, cell, y * cw, cw)
                    ImageOps.bleed(cell, cw, ch)
                    for (y in 0 until ch) System.arraycopy(cell, y * cw, p, (cy * ch + y) * w + cx * cw, cw)
                }
            }
        }
    }
}
