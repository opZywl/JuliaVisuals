/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.fx.kit

import xyz.zywl.visuals.core.Core
import xyz.zywl.visuals.render.Textures
import xyz.zywl.visuals.render.stroke.StrokeTextures
import java.util.Locale
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger

object KitTextures {
    private val READY = ConcurrentLinkedQueue<Painted>()
    private val PENDING = AtomicInteger()
    private var executor: ExecutorService? = null
    private var warmedAt = 0L

    @Volatile
    private var summary = "not warmed"

    @Synchronized
    private fun executor(): ExecutorService = executor ?: Executors.newSingleThreadExecutor { r ->
        Thread(r, "Julia kit textures").apply {
            isDaemon = true
            priority = Thread.MIN_PRIORITY
        }
    }.also { executor = it }

    @JvmStatic
    fun warmUp() {
        warmedAt = System.nanoTime()
        Ink.warmUp()
        Smoke.warmUp()
        Paper.warmUp()
        Glass.warmUp()
        Clockwork.warmUp()
        Cards.warmUp()
        Comic.warmUpTextures()
        Glitch.warmUp()
        StrokeTextures.warmUp()
    }

    @JvmStatic
    fun uploadReady() {
        while (true) {
            val p = READY.poll() ?: return
            val im = p.images
            if (!p.uploaded() && im != null) {
                p.upload(im)
                done()
                return
            }
            p.images = null
            done()
        }
    }

    private fun done() {
        if (PENDING.decrementAndGet() == 0) {
            summary = String.format(Locale.ROOT, "all painted ahead and uploaded %d ms after start-up", (System.nanoTime() - warmedAt) / 1_000_000L)
            Core.LOG.info("Kit textures: {}", summary)
        }
    }

    @JvmStatic
    fun stateForTest(): String {
        val left = PENDING.get()
        return if (left > 0) "$left still being painted or waiting for upload" else summary
    }

    class Image private constructor(
        internal val argb: Array<IntArray>?,
        internal val la: Array<ByteArray>?,
        internal val width: Int,
        internal val height: Int,
        internal val repeat: Boolean,
        internal val extra: Any?,
    ) {
        fun with(extra: Any?): Image = Image(argb, la, width, height, repeat, extra)

        internal fun upload(): Int =
            if (la != null) Textures.uploadLAChain(la, width, height, repeat) else Textures.uploadChain(argb!!, width, height, repeat)

        companion object {
            @JvmStatic
            fun argb(px: IntArray, width: Int, height: Int, mipmap: Boolean, repeat: Boolean): Image =
                Image(if (mipmap) Textures.mipChain(px, width, height) else arrayOf(px), null, width, height, repeat, null)

            @JvmStatic
            fun la(la: ByteArray, width: Int, height: Int, repeat: Boolean): Image =
                Image(null, Textures.laMipChain(la, width, height), width, height, repeat, null)
        }
    }

    fun interface Painter {
        fun paint(): Array<Image>
    }

    class Painted(internal val name: String, internal val painter: Painter) {
        @Volatile
        internal var images: Array<Image>? = null
        private var textures: IntArray? = null
        private var extras: Array<Any?>? = null

        fun texture(i: Int): Int {
            val known = textures ?: upload(images ?: painter.paint())
            return known[i]
        }

        fun texture(): Int = texture(0)

        fun extra(i: Int): Any? {
            texture(i)
            return extras!![i]
        }

        fun uploaded(): Boolean = textures != null

        internal fun upload(im: Array<Image>): IntArray {
            val t = IntArray(im.size)
            val x = arrayOfNulls<Any>(im.size)
            for (k in im.indices) {
                t[k] = im[k].upload()
                x[k] = im[k].extra
            }
            extras = x
            textures = t
            images = null
            return t
        }

        fun warm() {
            PENDING.incrementAndGet()
            executor().execute {
                if (textures != null) {
                    done()
                } else {
                    paintAhead()
                }
            }
        }

        private fun paintAhead() {
            try {
                val start = System.nanoTime()
                images = painter.paint()
                READY.add(this)
                Core.LOG.debug("Kit texture {} painted in {} ms", name, (System.nanoTime() - start) / 1_000_000L)
            } catch (e: LinkageError) {
                paintFailed(e)
            } catch (e: RuntimeException) {
                paintFailed(e)
            }
        }

        private fun paintFailed(e: Throwable) {
            Core.LOG.warn("Painting the kit texture {} ahead failed", name, e)
            done()
        }
    }
}
