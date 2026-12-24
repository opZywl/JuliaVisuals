/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.weapons

import net.minecraft.client.renderer.GlStateManager
import net.minecraft.client.renderer.texture.TextureUtil
import org.lwjgl.opengl.GL11
import org.lwjgl.opengl.GLContext
import xyz.zywl.visuals.asset.AssetSource
import xyz.zywl.visuals.core.Core
import xyz.zywl.visuals.image.ImageLoader
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.ArrayDeque
import java.util.concurrent.PriorityBlockingQueue
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong

/** Decodes local and bundled display assets on a worker; uploads GL resources on the render thread. */
internal class WeaponAssets private constructor(@JvmField val def: WeaponDef, @JvmField val tier: Tier) {
    @Volatile private var state = State.EMPTY
    @Volatile private var error: String? = null
    @Volatile private var decoded: Decoded? = null
    @Volatile private var generation = 0
    private val steps = ArrayList<Runnable>()
    private var step = 0
    @JvmField val lods = arrayOfNulls<WeaponMesh>(3)
    @JvmField var albedo = -1
    @JvmField var material = -1
    @JvmField var normal = -1
    @JvmField @Volatile var pixelModel: PixelModel? = null
    @JvmField val pixelLods = arrayOfNulls<PixelMesh>(2)
    private val palettes = arrayOfNulls<PixelPalette>(WeaponOptions.Finish.values().size)
    private var pixelTwin: WeaponAssets? = null
    private var queued: Job? = null
    @JvmField var textureSize = 0
    private var gpuBytes = 0L
    private var lastUsed = System.currentTimeMillis()
    @JvmField var pinned = false
    private var wantedSize = 0
    @Volatile private var none = false
    @Volatile private var stamp: String? = null

    fun state(): State = state
    fun error(): String? = error
    fun ready(): Boolean = state == State.READY
    fun loading(): Boolean = state != State.READY && state != State.FAILED

    fun pixelTwin(): WeaponAssets = when {
        tier == Tier.PIXEL -> this
        else -> pixelTwin ?: of(def, Tier.PIXEL).also { pixelTwin = it }
    }

    fun arcs(pixel: Boolean): FloatArray? {
        if (pixel && def.arcs != null) {
            val twin = pixelTwin()
            if (twin.ready()) twin.pixelModel?.arcs?.let { return it }
        }
        return def.arcs
    }

    fun pixelMesh(lod: Int): PixelMesh? {
        if (state != State.READY) return null
        val want = if (lod <= 0) 0 else 1
        return pixelLods[want]?.takeIf { it.uploaded() }
            ?: pixelLods[1 - want]?.takeIf { it.uploaded() }
    }

    fun palette(finish: WeaponOptions.Finish): PixelPalette =
        palettes[finish.ordinal] ?: PixelPalette().also { palettes[finish.ordinal] = it }

    fun bakeColors(pm: PixelMesh, pal: PixelPalette, s: WeaponSettings?, key: Long) {
        val wear = (s?.wear?.getFloat() ?: 0f) / 100f
        val seed = def.id.hashCode() and 0x3ff
        val span = Math.max(1f, pm.alongMax - pm.alongMin)
        val colors = IntArray(pm.bakedQuadCount) { q ->
            val o = q * 6
            val quads = pm.bakedQuads!!
            val slot = quads[o]
            val px = quads[o + 1]
            val py = quads[o + 2]
            val pz = quads[o + 3]
            val axis = quads[o + 4] shr 1
            val flags = quads[o + 5]
            val along = Math.max(0f, Math.min(0.999f, (py + 0.5f - pm.alongMin) / span))
            0xff000000.toInt() or pal.color(slot, px, py, pz, axis, (flags and 1) != 0, (flags and 0x20) != 0, along, wear, seed)
        }
        pm.bake(colors, key)
    }

    fun request(textureSize: Int) = request(textureSize, tier == Tier.FULL)

    fun request(textureSize: Int, urgent: Boolean) {
        lastUsed = System.currentTimeMillis()
        val size = if (tier == Tier.CARD) CARD_TEXTURE else textureSize
        if (state == State.READY && size != wantedSize && tier == Tier.FULL) release()
        if (state == State.EMPTY) {
            if (!def.isImported() && !AssetSource.ready()) return
            wantedSize = size
            state = State.LOADING
            val gen = generation
            val job = Job(Runnable { load(gen, size) }, urgent)
            queued = job
            LOADER.execute(job)
        } else if (urgent && state == State.LOADING) {
            val pending = queued
            if (pending != null && !pending.urgent && LOADER.queue.remove(pending)) {
                val job = Job(pending.work, true)
                queued = job
                LOADER.execute(job)
            }
        }
    }

    fun pixelImport(): Boolean = none && ready()

    fun frame(lod: Int, out: FloatArray): Boolean {
        val m = mesh(lod)
        if (m != null) {
            System.arraycopy(m.min, 0, out, 0, 3)
            System.arraycopy(m.max, 0, out, 3, 3)
            return true
        }
        if (pixelImport()) {
            System.arraycopy(def.bounds, 0, out, 0, 6)
            return true
        }
        return false
    }

    fun mesh(lod: Int): WeaponMesh? {
        for (i in Math.max(0, Math.min(2, lod)) downTo 0) {
            val m = lods[i]
            if (m != null && m.uploaded()) return m
        }
        for (i in lod + 1 until 3) {
            val m = lods[i]
            if (m != null && m.uploaded()) return m
        }
        return null
    }

    fun gpuBytes(): Long = gpuBytes

    private fun publishDecoded(gen: Int, contents: Decoded) {
        if (gen != generation) return
        if (contents.none) none = true
        decoded = contents
        state = State.UPLOADING
        synchronized(UPLOADS) { UPLOADS.add(this) }
    }

    private fun failLoad(gen: Int, failure: Throwable, pixel: Boolean) {
        if (gen != generation) return
        error = failure.message
        state = State.FAILED
        if (pixel && failure.message == NO_PIXEL) return
        val label = if (pixel) "Weapon {}'s Pixelated variant could not be loaded: {}" else "Weapon {} could not be loaded: {}"
        Core.LOG.warn(label, def.id, failure.message, failure as? RuntimeException)
    }

    private fun loadPixel(gen: Int) {
        try {
            val m = PixelModel.read(def) ?: throw IOException(NO_PIXEL)
            val contents = Decoded()
            contents.pixel = m
            contents.pixelMeshes = arrayOf(PixelMesh.build(m, false), PixelMesh.build(m, true))
            publishDecoded(gen, contents)
        } catch (e: IOException) {
            failLoad(gen, e, true)
        } catch (e: OutOfMemoryError) {
            failLoad(gen, e, true)
        } catch (e: RuntimeException) {
            failLoad(gen, e, true)
        }
    }

    private fun load(gen: Int, size: Int) {
        stamp = stamp(def, tier)
        if (tier == Tier.PIXEL) {
            loadPixel(gen)
            return
        }
        try {
            val contents = Decoded()
            if (pixelOnly(def)) {
                contents.none = true
                publishDecoded(gen, contents)
                return
            }
            none = false
            loadMeshes(contents)
            loadTextures(contents, size)
            publishDecoded(gen, contents)
        } catch (e: IOException) {
            failLoad(gen, e, false)
        } catch (e: OutOfMemoryError) {
            failLoad(gen, e, false)
        } catch (e: RuntimeException) {
            failLoad(gen, e, false)
        } catch (e: ImageLoader.LoadException) {
            failLoad(gen, e, false)
        }
    }

    private fun loadMeshes(contents: Decoded) {
        if (tier == Tier.FULL) {
            val names = arrayOf("model.obj", "model_lod1.obj", "model_lod2.obj")
            for (i in names.indices) {
                val model = readModel(names[i], i == 0) ?: continue
                contents.meshes[i] = WeaponMesh.build(model)
            }
        } else {
            val m = readModel("model_lod1.obj", false) ?: checkNotNull(readModel("model.obj", true))
            contents.meshes[1] = WeaponMesh.build(m)
        }
        if (contents.meshes.all { it == null }) throw IOException("the weapon has no model")
    }

    private fun loadTextures(contents: Decoded, size: Int) {
        val dims = IntArray(2)
        val albedoPx = checkNotNull(readImage(def.texture("albedo"), dims, true))
        val w = dims[0]
        val h = dims[1]
        val materialPx = readImage(def.texture("material"), dims, false)?.takeIf { dims[0] == w && dims[1] == h }
        val normalPx = readImage(def.texture("normal"), dims, false)?.takeIf { dims[0] == w && dims[1] == h }
        var levelsToSkip = 0
        while ((Math.max(w, h) shr levelsToSkip) > size && (Math.min(w, h) shr levelsToSkip) > 1) {
            levelsToSkip++
        }
        val sizes = ArrayList<IntArray>()
        contents.albedo = mips(albedoPx, w, h, levelsToSkip, false, sizes)
        contents.material = materialPx?.let { mips(it, w, h, levelsToSkip, false, null) }
        contents.normal = normalPx?.let { mips(it, w, h, levelsToSkip, true, null) }
        contents.sizes = IntArray(sizes.size * 2) { sizes[it / 2][it % 2] }
    }

    private fun readModel(name: String, required: Boolean): ObjModel? {
        val input = def.open(name)
        if (input == null) {
            if (required) throw IOException("its model ($name) is missing")
            return null
        }
        return input.use {
            try {
                val model = ObjModel.read(it, MAX_TRIANGLES)
                val chainPath = def.chainPath
                if (chainPath != null) for (part in model.parts.keys.toList()) {
                    if (def.roleOf(part) == WeaponDef.Role.CHAIN) model.bakeChain(part, chainPath)
                }
                model
            } catch (e: ArrayIndexOutOfBoundsException) {
                throw IOException("its model ($name) is not a valid OBJ file: " + e.message)
            } catch (e: NumberFormatException) {
                throw IOException("its model ($name) is not a valid OBJ file: " + e.message)
            }
        }
    }

    private fun readImage(name: String?, dims: IntArray, required: Boolean): IntArray? {
        val resource = name ?: "null"
        val folder = def.folder
        val bytes = if (folder != null) {
            LocalModelFiles.readTexture(folder, name) ?: run {
                if (!required) return null
                dims[0] = 4
                dims[1] = 4
                return IntArray(16) { -4934476 }
            }
        } else {
            val input = def.open(resource)
            if (input == null) {
                if (required) throw IOException("its texture $resource is missing")
                return null
            }
            input.use { it.readBytes() }
        }
        val img = ImageLoader.decodeBytes(bytes, resource, MAX_TEXTURE, false)
        dims[0] = img.width
        dims[1] = img.height
        return img.argb
    }

    private fun uploadStep(): Boolean {
        if (state != State.UPLOADING) return false
        val contents = decoded ?: return false
        if (steps.isEmpty()) planUpload(contents)
        if (step < steps.size) {
            try {
                steps[step++].run()
            } catch (e: LinkageError) {
                return failUpload(e)
            } catch (e: RuntimeException) {
                return failUpload(e)
            }
        }
        if (step >= steps.size) {
            steps.clear()
            step = 0
            decoded = null
            state = State.READY
            return false
        }
        return true
    }

    private fun failUpload(e: Throwable): Boolean {
        error = "the graphics card refused it (" + e.message + ")"
        state = State.FAILED
        Core.LOG.warn("Weapon {} could not be uploaded", def.id, e)
        deleteGpu()
        decoded = null
        steps.clear()
        return false
    }

    private fun planUpload(contents: Decoded) {
        step = 0
        if (contents.none) {
            steps.add(Runnable {})
            return
        }
        val pixels = contents.pixelMeshes
        if (pixels != null) {
            for ((i, mesh) in pixels.withIndex()) {
                steps.add(Runnable {
                    mesh.upload()
                    pixelLods[i] = mesh
                    gpuBytes += mesh.bytes
                })
            }
            steps.add(Runnable { pixelModel = contents.pixel })
            return
        }
        for ((i, mesh) in contents.meshes.withIndex()) {
            if (mesh == null) continue
            steps.add(Runnable {
                mesh.upload()
                lods[i] = mesh
                gpuBytes += mesh.bytes
            })
        }
        textureSize = Math.max(contents.sizes[0], contents.sizes[1])
        addTexture(contents, checkNotNull(contents.albedo), 0)
        contents.material?.let { addTexture(contents, it, 1) }
        contents.normal?.let { addTexture(contents, it, 2) }
    }

    private fun addTexture(contents: Decoded, levels: Array<ByteBuffer>, which: Int) {
        steps.add(Runnable {
            val id = TextureUtil.glGenTextures()
            when (which) {
                0 -> albedo = id
                1 -> material = id
                else -> normal = id
            }
            GlStateManager.bindTexture(id)
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR_MIPMAP_LINEAR)
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR)
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, 33071)
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, 33071)
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, 33085, levels.size - 1)
            val max = maxAnisotropy()
            if (max > 1f) {
                GL11.glTexParameterf(GL11.GL_TEXTURE_2D, GL_TEXTURE_MAX_ANISOTROPY, Math.min(8f, max))
            }
        })
        for (level in levels.indices) {
            steps.add(Runnable {
                val id = when (which) {
                    0 -> albedo
                    1 -> material
                    else -> normal
                }
                GlStateManager.bindTexture(id)
                val w = contents.sizes[level * 2]
                val h = contents.sizes[level * 2 + 1]
                GL11.glTexImage2D(GL11.GL_TEXTURE_2D, level, GL11.GL_RGBA8, w, h, 0, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, levels[level])
                gpuBytes += w.toLong() * h * 4L
            })
        }
        steps.add(Runnable { GlStateManager.bindTexture(0) })
    }

    fun release() {
        ++generation
        synchronized(UPLOADS) { UPLOADS.remove(this) }
        steps.clear()
        step = 0
        deleteGpu()
        decoded = null
        error = null
        state = State.EMPTY
    }

    private fun deleteGpu() {
        for (i in lods.indices) {
            lods[i]?.delete()
            lods[i] = null
        }
        for (i in pixelLods.indices) {
            pixelLods[i]?.delete()
            pixelLods[i] = null
        }
        for (p in palettes) p?.delete()
        pixelModel = null
        if (albedo >= 0) TextureUtil.deleteTexture(albedo)
        if (material >= 0) TextureUtil.deleteTexture(material)
        if (normal >= 0) TextureUtil.deleteTexture(normal)
        normal = -1
        material = -1
        albedo = -1
        gpuBytes = 0
    }

    enum class Tier { FULL, CARD, PIXEL }
    enum class State { EMPTY, LOADING, UPLOADING, READY, FAILED }

    private class Job(val work: Runnable, val urgent: Boolean) : Runnable, Comparable<Job> {
        private val order = NEXT.getAndIncrement()

        override fun run() {
            try {
                work.run()
            } catch (e: LinkageError) {
                Core.LOG.warn("A weapon loader job failed", e)
            } catch (e: RuntimeException) {
                Core.LOG.warn("A weapon loader job failed", e)
            }
        }

        override fun compareTo(other: Job): Int =
            if (urgent != other.urgent) {
                if (urgent) -1 else 1
            } else {
                order.compareTo(other.order)
            }

        companion object {
            private val NEXT = AtomicLong()
        }
    }

    private class Decoded {
        val meshes = arrayOfNulls<WeaponMesh>(3)
        var albedo: Array<ByteBuffer>? = null
        var material: Array<ByteBuffer>? = null
        var normal: Array<ByteBuffer>? = null
        var sizes = IntArray(0)
        var pixel: PixelModel? = null
        var pixelMeshes: Array<PixelMesh>? = null
        var none = false
    }

    companion object {
        const val UNLOAD_MS = 60_000L
        const val MAX_TRIANGLES = 150_000
        const val MAX_TEXTURE = 4096
        const val NO_PIXEL = "it has no Pixelated variant"
        private const val CARD_TEXTURE = 256
        private const val PUMP_NANOS = 2_000_000L
        private const val GL_TEXTURE_MAX_ANISOTROPY = 34046
        private const val GL_MAX_TEXTURE_MAX_ANISOTROPY = 34047
        private val LOADER = ThreadPoolExecutor(1, 1, 0L, TimeUnit.MILLISECONDS, PriorityBlockingQueue()) { work ->
            Thread(work, "Julia weapon loader").apply {
                isDaemon = true
                priority = 4
            }
        }
        private val ALL = HashMap<String, WeaponAssets>()
        private val UPLOADS = ArrayDeque<WeaponAssets>()
        private var anisotropy: Float? = null

        @JvmStatic
        fun runOnLoader(job: Runnable) = LOADER.execute(Job(job, false))

        @JvmStatic
        fun of(def: WeaponDef, tier: Tier): WeaponAssets {
            val key = def.id + "|" + tier + "|" + (def.folder?.absolutePath ?: "")
            return ALL.getOrPut(key) { WeaponAssets(def, tier) }
        }

        @JvmStatic
        fun pixelOnly(def: WeaponDef): Boolean = def.folder?.let {
            !LocalModelFiles.hasFile(it, "model.obj") && LocalModelFiles.hasFile(it, "pixel/pixel.json")
        } ?: false

        @JvmStatic
        fun pump() {
            val start = System.nanoTime()
            while (System.nanoTime() - start < PUMP_NANOS) {
                val asset = synchronized(UPLOADS) { UPLOADS.peek() } ?: return
                if (asset.uploadStep()) continue
                synchronized(UPLOADS) { UPLOADS.poll() }
            }
        }

        private fun maxAnisotropy(): Float {
            anisotropy?.let { return it }
            val maximum = try {
                val supported = try {
                    GLContext.getCapabilities().GL_EXT_texture_filter_anisotropic
                } catch (_: LinkageError) {
                    GL11.glGetString(GL11.GL_EXTENSIONS)?.contains("GL_EXT_texture_filter_anisotropic") == true
                }
                if (supported) GL11.glGetFloat(GL_MAX_TEXTURE_MAX_ANISOTROPY) else 1f
            } catch (_: LinkageError) {
                1f
            } catch (_: RuntimeException) {
                1f
            }
            anisotropy = maximum
            return maximum
        }

        @JvmStatic
        fun collect() {
            val now = System.currentTimeMillis()
            for (asset in ALL.values) {
                if (!asset.pinned && asset.state != State.EMPTY && now - asset.lastUsed > UNLOAD_MS) {
                    asset.release()
                }
            }
        }

        @JvmStatic
        fun stamp(def: WeaponDef, tier: Tier): String {
            val folder = def.folder ?: return ""
            val names = if (tier == Tier.PIXEL) {
                arrayOf("pixel/pixel.json")
            } else {
                arrayOf("model.obj", "model_lod1.obj", "model_lod2.obj",
                    def.texture("albedo"), def.texture("material"), def.texture("normal"))
            }
            return buildString {
                for (name in names) {
                    if (name == null) continue
                    append(name).append(' ').append(LocalModelFiles.stamp(folder, name)).append(';')
                }
                if (tier != Tier.PIXEL) {
                    append(if (LocalModelFiles.hasFile(folder, "pixel/pixel.json")) "pixel" else "-")
                }
            }
        }

        @JvmStatic
        fun dropChanged(now: Map<String, WeaponDef>) {
            val changed = HashSet<String>()
            for (a in ALL.values) {
                if (!a.def.isImported()) continue
                val d = now[a.def.id]
                val was = a.stamp
                if (d != null && a.def.folder == d.folder && (was == null || was == stamp(d, a.tier))) continue
                changed.add(a.def.id)
            }
            if (changed.isEmpty()) return
            val it = ALL.values.iterator()
            while (it.hasNext()) {
                val a = it.next()
                if (!a.def.isImported() || a.def.id !in changed) continue
                a.release()
                it.remove()
            }
        }

        @JvmStatic
        fun releaseAll() {
            for (asset in ALL.values) asset.release()
            ALL.clear()
        }

        @JvmStatic
        fun totalGpuBytes(): Long = ALL.values.sumOf { it.gpuBytes }

        @JvmStatic
        fun loadedCount(): Int = ALL.values.count { it.ready() }

        @JvmStatic
        fun unpinAll() {
            for (asset in ALL.values) asset.pinned = false
        }

        @JvmStatic
        @Throws(IOException::class)
        fun openFile(folder: File, name: String?): InputStream? = LocalModelFiles.open(folder, name)

        private fun mips(
            argb: IntArray, w: Int, h: Int, skip: Int,
            normalMap: Boolean, sizes: MutableList<IntArray>?
        ): Array<ByteBuffer> {
            val out = ArrayList<ByteBuffer>()
            var current = argb
            var cw = w
            var ch = h
            var level = 0
            while (true) {
                if (level >= skip) {
                    val buffer = ByteBuffer.allocateDirect(cw * ch * 4).order(ByteOrder.nativeOrder())
                    for (i in 0 until cw * ch) {
                        val color = current[i]
                        buffer.put((color shr 16).toByte()).put((color shr 8).toByte())
                            .put(color.toByte()).put((color ushr 24).toByte())
                    }
                    buffer.flip()
                    out.add(buffer)
                    sizes?.add(intArrayOf(cw, ch))
                }
                if (cw == 1 && ch == 1) break
                val nw = Math.max(1, cw / 2)
                val nh = Math.max(1, ch / 2)
                val next = IntArray(nw * nh)
                for (y in 0 until nh) {
                    for (x in 0 until nw) {
                        val x0 = Math.min(cw - 1, x * 2)
                        val x1 = Math.min(cw - 1, x * 2 + 1)
                        val y0 = Math.min(ch - 1, y * 2)
                        val y1 = Math.min(ch - 1, y * 2 + 1)
                        val a = current[y0 * cw + x0]
                        val b = current[y0 * cw + x1]
                        val c = current[y1 * cw + x0]
                        val d = current[y1 * cw + x1]
                        next[y * nw + x] = averageTexel(a, b, c, d, normalMap)
                    }
                }
                current = next
                cw = nw
                ch = nh
                level++
            }
            return out.toTypedArray()
        }

        private fun averageTexel(a: Int, b: Int, c: Int, d: Int, normalMap: Boolean): Int {
            val ca = ((a ushr 24) + (b ushr 24) + (c ushr 24) + (d ushr 24) + 2) shr 2
            var cr = ((a shr 16 and 0xff) + (b shr 16 and 0xff) + (c shr 16 and 0xff) + (d shr 16 and 0xff) + 2) shr 2
            var cg = ((a shr 8 and 0xff) + (b shr 8 and 0xff) + (c shr 8 and 0xff) + (d shr 8 and 0xff) + 2) shr 2
            var cb = ((a and 0xff) + (b and 0xff) + (c and 0xff) + (d and 0xff) + 2) shr 2
            if (normalMap) {
                val nx = cr / 127.5 - 1.0
                val ny = cg / 127.5 - 1.0
                val nz = cb / 127.5 - 1.0
                val length = Math.sqrt(nx * nx + ny * ny + nz * nz)
                if (length > 1.0E-6) {
                    cr = Math.round((nx / length * 0.5 + 0.5) * 255.0).toInt()
                    cg = Math.round((ny / length * 0.5 + 0.5) * 255.0).toInt()
                    cb = Math.round((nz / length * 0.5 + 0.5) * 255.0).toInt()
                }
            }
            return (ca shl 24) or (cr shl 16) or (cg shl 8) or cb
        }
    }
}