/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.sky

import net.minecraft.client.renderer.GlStateManager
import net.minecraft.client.renderer.texture.TextureUtil
import org.lwjgl.opengl.GL11
import org.lwjgl.opengl.GL12
import xyz.zywl.visuals.core.Core
import xyz.zywl.visuals.image.ImageLoader
import xyz.zywl.visuals.render.ColorUtil
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.io.File

internal class SkyImage(private val panoramaFile: File) {
    private var texture = -1
    private var loadedModified = -1L
    private var lastCheck = 0L
    private var horizon = DEFAULT_HORIZON
    @Volatile private var ready: Loaded? = null
    @Volatile private var loading = false

    fun getFile(): File = panoramaFile

    fun texture(): Int {
        val done = ready
        if (done != null) {
            ready = null
            upload(done)
        }
        val now = System.currentTimeMillis()
        if (!loading && (now - lastCheck >= CHECK_EVERY_MS || (texture < 0 && lastCheck == 0L))) {
            lastCheck = now
            val modified = if (panoramaFile.isFile) panoramaFile.lastModified() else -1L
            if (modified != loadedModified) {
                loadedModified = modified
                if (modified < 0L) delete() else load(modified)
            }
        }
        return texture
    }

    fun horizonColor(): Int = horizon

    private fun load(modified: Long) {
        loading = true
        val thread = Thread({
            try {
                val loaded = ImageLoader.load(panoramaFile, LOAD_SIDE, true)
                var image = loaded.toBufferedImage()
                if (image.width > MAX_WIDTH) {
                    val height = Math.max(1, image.height * MAX_WIDTH / image.width)
                    val scaled = BufferedImage(MAX_WIDTH, height, BufferedImage.TYPE_INT_ARGB)
                    val graphics = scaled.createGraphics()
                    graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR)
                    graphics.drawImage(image, 0, 0, MAX_WIDTH, height, null)
                    graphics.dispose()
                    image = scaled
                }
                ready = Loaded(image, averageMiddle(image), modified)
                Core.LOG.info(
                    "Loaded sky panorama {} ({}x{}, from {}x{})",
                    panoramaFile, image.width, image.height, loaded.fileWidth, loaded.fileHeight
                )
            } catch (_: ImageLoader.LoadException) {
                ready = Loaded(null, 0, modified)
            } catch (error: OutOfMemoryError) {
                loadFailed(error, modified)
            } catch (error: RuntimeException) {
                loadFailed(error, modified)
            } finally {
                loading = false
            }
        }, "Julia sky image")
        thread.isDaemon = true
        thread.priority = Thread.MIN_PRIORITY
        thread.start()
    }

    private fun loadFailed(error: Throwable, modified: Long) {
        Core.LOG.warn("Could not load the sky panorama {}", panoramaFile, error)
        ready = Loaded(null, 0, modified)
    }

    private fun upload(done: Loaded) {
        if (done.modified != loadedModified) return
        delete()
        val image = done.image ?: return
        try {
            horizon = done.horizon
            texture = TextureUtil.glGenTextures()
            TextureUtil.uploadTextureImageAllocate(texture, image, true, false)
            GlStateManager.bindTexture(texture)
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE)
        } catch (error: RuntimeException) {
            Core.LOG.warn("Could not upload the sky panorama {}", panoramaFile, error)
            delete()
        }
    }

    private fun delete() {
        if (texture >= 0) {
            TextureUtil.deleteTexture(texture)
            texture = -1
        }
    }

    fun release() {
        delete()
        ready = null
        loadedModified = -1L
        lastCheck = 0L
    }

    private class Loaded(val image: BufferedImage?, val horizon: Int, val modified: Long)

    private companion object {
        const val MAX_WIDTH = 4096
        const val LOAD_SIDE = 8192
        const val CHECK_EVERY_MS = 2000L
        const val DEFAULT_HORIZON = -13420476

        fun averageMiddle(image: BufferedImage): Int {
            val width = image.width
            val height = image.height
            var r = 0L
            var g = 0L
            var b = 0L
            var n = 0L
            val y0 = (height.toDouble() * 0.45).toInt()
            val y1 = Math.max(y0 + 1, (height.toDouble() * 0.55).toInt())
            val stride = Math.max(1, width / 256)
            for (y in y0 until y1) {
                for (x in 0 until width step stride) {
                    val color = image.getRGB(x, y)
                    r += (color shr 16 and 0xFF).toLong()
                    g += (color shr 8 and 0xFF).toLong()
                    b += (color and 0xFF).toLong()
                    n++
                }
            }
            if (n == 0L) return DEFAULT_HORIZON
            return ColorUtil.argb(255, (r / n).toInt(), (g / n).toInt(), (b / n).toInt())
        }
    }
}
