/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.cosmetics.art

import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import net.minecraft.client.renderer.GlStateManager
import xyz.zywl.visuals.core.Core
import xyz.zywl.visuals.core.GameClock
import xyz.zywl.visuals.render.Textures

internal class ArtTexture(private val name: String, private val w: Int, private val h: Int, private val paint: (ArtCanvas) -> Unit) {
    @Volatile private var chain: Array<IntArray>? = null
    @Volatile private var broken = false
    private var asked = false
    private var id = 0
    private var flat: IntArray? = null
    private var flats: LongArray? = null
    private var flatBuilt = -1L
    private var used = 0L

    fun ready(): Boolean {
        used = GameClock.frame()
        if (id != 0) return true
        if (broken) return false
        if (immediate) {
            build()
        } else if (!asked) {
            asked = true
            WORKERS.execute { build() }
            return false
        }
        val levels = chain ?: return false
        val frame = GameClock.frame()
        if (!immediate && frame == uploadFrame) return false
        uploadFrame = frame
        id = Textures.uploadChain(levels, w * 2, h, false)
        flat = levels[Math.min(FLAT_LEVEL, levels.size - 1)]
        chain = null
        KEPT.add(this)
        return true
    }

    private fun free() {
        GlStateManager.deleteTexture(id)
        id = 0
        flats?.let { table ->
            for (i in 0 until FLATS) if (table[i * FIELDS] != 0L) GlStateManager.deleteTexture(table[i * FIELDS].toInt())
        }
        flats = null
        flat = null
        asked = false
    }

    fun texture(): Int = id

    private fun build() {
        try {
            val canvas = ArtCanvas(w, h)
            paint(canvas)
            chain = canvas.pack()
        } catch (e: LinkageError) {
            failed(e)
        } catch (e: RuntimeException) {
            failed(e)
        }
    }

    private fun failed(e: Throwable) {
        broken = true
        Core.LOG.warn("Painting the cosmetic art {} failed", name, e)
    }

    fun flattened(look: ArtLook): Int {
        val src = flat ?: return id
        val table = flats ?: LongArray(FLATS * FIELDS).also { flats = it }
        val key = look.paletteKey()
        val frame = GameClock.frame()
        var slot = 0
        for (i in 0 until FLATS) {
            val o = i * FIELDS
            if (table[o] != 0L && table[o + 1] == key) {
                table[o + 2] = frame
                return table[o].toInt()
            }
            if (table[o] == 0L || table[slot * FIELDS] != 0L && table[o + 2] < table[slot * FIELDS + 2]) slot = i
        }
        val at = slot * FIELDS
        if (!immediate && table[at] != 0L && frame - flatBuilt < FLAT_EVERY) return table[at].toInt()
        flatBuilt = frame
        val wide = Math.max(2, w * 2 shr FLAT_LEVEL)
        val high = Math.max(1, h shr FLAT_LEVEL)
        val half = wide / 2
        val out = IntArray(half * high)
        for (y in 0 until high) {
            for (x in 0 until half) {
                out[y * half + x] = look.resolve(src[y * wide + x], src[y * wide + half + x])
            }
        }
        if (table[at] != 0L) GlStateManager.deleteTexture(table[at].toInt())
        table[at] = Textures.uploadImage(out, half, high, true, false).toLong()
        table[at + 1] = key
        table[at + 2] = frame
        return table[at].toInt()
    }

    companion object {
        private const val FLAT_LEVEL = 1
        private const val FLAT_EVERY = 10L
        private const val FLATS = 12
        private const val FIELDS = 3
        private const val IDLE_FRAMES = 7200L
        private const val KEEP = 12
        private val KEPT = ArrayList<ArtTexture>()
        private var uploadFrame = -1L

        @JvmField var immediate = false

        fun tidy() {
            if (KEPT.size <= KEEP) return
            val frame = GameClock.frame()
            val oldest = KEPT.minByOrNull { it.used } ?: return
            if (frame - oldest.used < IDLE_FRAMES) return
            KEPT.remove(oldest)
            oldest.free()
        }

        private val WORKERS: ExecutorService by lazy {
            Executors.newFixedThreadPool(2) { r ->
                Thread(r, "Julia cosmetics art").apply {
                    isDaemon = true
                    priority = Thread.MIN_PRIORITY
                }
            }
        }
    }
}
