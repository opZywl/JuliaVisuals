/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.particles

import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.util.Arrays
import java.util.Collections
import java.util.Locale
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import xyz.zywl.visuals.core.ClientClock
import xyz.zywl.visuals.core.Core
import xyz.zywl.visuals.image.ImageLoader

internal class ImageLibrary(private val directory: File) {
    private val entries = LinkedHashMap<String, Entry>()
    private val clientTasks = ConcurrentLinkedQueue<Runnable>()
    private var worker: ExecutorService? = null
    private var square: ImageProcessor.Square? = ImageProcessor.Square.STRETCH
    private var maxSize = 512
    private var filtering: ParticlesModule.Filtering? = ParticlesModule.Filtering.AUTO
    private var generation = 0
    private var version = 0
    private var scanned = false
    private var message: String? = null
    private var messageError = false
    private var messageAt = 0L

    fun getDir(): File = directory

    fun version(): Int = version

    fun entries(): List<Entry> = Collections.unmodifiableList(ArrayList(entries.values))

    fun find(name: String?): Entry? = if (name == null) null else entries[name]

    fun hasScanned(): Boolean = scanned

    fun say(text: String?, error: Boolean) {
        message = text
        messageError = error
        messageAt = ClientClock.millis()
    }

    fun message(): String? =
        if (message != null && ClientClock.millis() - messageAt < (if (messageError) 12000L else 6000L)) message else null

    fun messageIsError(): Boolean = messageError

    fun post(task: Runnable) {
        clientTasks.add(task)
    }

    fun refresh() {
        scanned = true
        if (!directory.isDirectory && !directory.mkdirs()) {
            say("Could not create " + directory.path, true)
            return
        }
        val files = directory.listFiles() ?: return
        files.sort()
        val seen = HashSet<String>()
        val sorted = LinkedHashMap<String, Entry>()
        var changed = false
        for (file in files) {
            val name = file.name
            if (!file.isFile || !ImageLoader.isImageName(name)) continue
            seen.add(name)
            val entry = entries[name] ?: Entry(name, file).also { changed = true }
            sorted[name] = entry
            if (entry.length == file.length() && entry.modified == file.lastModified()) continue
            queue(entry)
            changed = true
        }
        for (entry in entries.values) {
            if (seen.contains(entry.name)) continue
            ImageOps.delete(entry.texture)
            entry.texture = -1
            changed = true
        }
        entries.clear()
        entries.putAll(sorted)
        if (changed) ++version
    }

    private fun queue(entry: Entry) {
        entry.length = entry.file.length()
        entry.modified = entry.file.lastModified()
        entry.state = State.WAITING
        entry.error = null
        val gen = generation
        val shape = square
        val max = maxSize
        val file = entry.file
        worker().submit(Runnable {
            try {
                val result = ImageProcessor.process(file, shape, max)
                post { ready(entry, result, gen) }
            } catch (e: ImageLoader.LoadException) {
                post { failed(entry, e.message, gen) }
            } catch (t: Throwable) {
                Core.LOG.warn("Particles: could not process {}", *arrayOf<Any>(file, t))
                post { failed(entry, "Could not read this image", gen) }
            }
        })
    }

    private fun worker(): ExecutorService {
        if (worker == null) {
            worker = Executors.newSingleThreadExecutor { task ->
                Thread(task, "Julia particle images").apply {
                    isDaemon = true
                    priority = Thread.MIN_PRIORITY
                }
            }
        }
        return worker!!
    }

    private fun ready(entry: Entry, result: ImageProcessor.Result, gen: Int) {
        if (entries[entry.name] !== entry || gen != generation) return
        ImageOps.delete(entry.texture)
        entry.pixel = pixelFor(result.size)
        entry.texture = ImageOps.upload(result.levels!!, result.levelSizes!!, result.levelSizes!!, !entry.pixel)
        entry.average = result.average
        entry.originalWidth = result.originalWidth
        entry.originalHeight = result.originalHeight
        entry.size = result.size
        entry.how = result.how
        entry.state = State.READY
        entry.error = null
        ++version
    }

    private fun failed(entry: Entry, error: String?, gen: Int) {
        if (entries[entry.name] !== entry || gen != generation) return
        ImageOps.delete(entry.texture)
        entry.texture = -1
        entry.state = State.ERROR
        entry.error = error
        ++version
    }

    fun update() {
        repeat(3) {
            val task = clientTasks.poll() ?: return
            try {
                task.run()
            } catch (e: LinkageError) {
                Core.LOG.warn("Particles: image task failed", e)
            } catch (e: RuntimeException) {
                Core.LOG.warn("Particles: image task failed", e)
            }
        }
    }

    fun setProcessing(square: ImageProcessor.Square?, maxSize: Int) {
        if (square === this.square && maxSize == this.maxSize) return
        this.square = square
        this.maxSize = maxSize
        ++generation
        if (scanned) {
            for (entry in entries.values) queue(entry)
            ++version
        }
    }

    fun setFiltering(filtering: ParticlesModule.Filtering?) {
        if (filtering === this.filtering) return
        this.filtering = filtering
        for (entry in entries.values) {
            if (entry.state !== State.READY || entry.texture <= 0) continue
            entry.pixel = pixelFor(entry.size)
            ImageOps.setFilter(entry.texture, !entry.pixel)
        }
        ++version
    }

    private fun pixelFor(size: Int): Boolean = when (filtering!!) {
        ParticlesModule.Filtering.PIXEL -> true
        ParticlesModule.Filtering.SMOOTH -> false
        else -> size <= 64
    }

    fun importFile(source: File): String? {
        val picked = source.name
        try {
            val image = ImageLoader.load(source, ImageProcessor.MAX_SIDE, true)
            if (!directory.isDirectory && !directory.mkdirs()) throw IOException("cannot create $directory")
            val name = source.name
            val dot = name.lastIndexOf('.')
            var base = if (dot > 0) name.substring(0, dot) else name
            var ext = if (dot > 0) name.substring(dot).lowercase(Locale.ROOT) else ""
            if (!ImageLoader.isImageName(name)) {
                base = name
                ext = image.format.extension()
            }
            var target = File(directory, base + ext)
            var n = 2
            while (target.exists() && (target.length() != source.length() || !sameContent(target, source))) {
                target = File(directory, "$base ($n)$ext")
                ++n
            }
            if (!target.exists()) Files.copy(source.toPath(), target.toPath())
            val imported = target.name
            post {
                refresh()
                say("Imported $imported", false)
            }
            return imported
        } catch (e: ImageLoader.LoadException) {
            post { say("$picked: " + e.message, true) }
        } catch (e: IOException) {
            reportCopyFailed(source, e)
        } catch (e: RuntimeException) {
            reportCopyFailed(source, e)
        }
        return null
    }

    private fun reportCopyFailed(source: File, error: Throwable) {
        Core.LOG.warn("Particles: could not import {}", *arrayOf<Any>(source, error))
        post { say("Could not copy the image into the particles folder.", true) }
    }

    fun delete(name: String?): Boolean {
        if (name == null) return false
        val entry = entries[name] ?: return false
        try {
            Files.deleteIfExists(entry.file.toPath())
        } catch (_: IOException) {
            say("Could not delete $name (is it open somewhere?)", true)
            return false
        }
        ImageOps.delete(entry.texture)
        entry.texture = -1
        entries.remove(name)
        ++version
        say("Deleted $name", false)
        return true
    }

    fun rename(name: String?, wanted: String?): String? {
        if (name == null) return null
        val entry = entries[name] ?: return null
        var clean = INVALID_NAME.replace(wanted!!.trim { it <= ' ' }, "")
        val dot = name.lastIndexOf('.')
        val ext = if (dot > 0) name.substring(dot) else ""
        if (clean.lowercase(Locale.ROOT).endsWith(ext.lowercase(Locale.ROOT)) && ext.isNotEmpty()) {
            clean = clean.substring(0, clean.length - ext.length).trim { it <= ' ' }
        }
        if (clean.isEmpty() || clean.startsWith(".")) {
            say("That name cannot be used.", true)
            return null
        }
        val target = clean + ext
        if (target == name) return name
        val to = File(directory, target)
        if (to.exists()) {
            say("$target already exists.", true)
            return null
        }
        if (!entry.file.renameTo(to)) {
            say("Could not rename $name.", true)
            return null
        }
        val copy = LinkedHashMap(entries)
        entries.clear()
        for ((key, value) in copy) {
            if (key == name) {
                entry.name = target
                entry.file = to
                entry.modified = to.lastModified()
                entries[target] = entry
                continue
            }
            entries[key] = value
        }
        ++version
        say("Renamed to $target", false)
        return target
    }

    enum class State { WAITING, READY, ERROR }

    class Entry(@JvmField var name: String, @JvmField var file: File) {
        @JvmField var length = -1L
        @JvmField var modified = -1L
        @JvmField var state = State.WAITING
        @JvmField var error: String? = null
        @JvmField var originalWidth = 0
        @JvmField var originalHeight = 0
        @JvmField var size = 0
        @JvmField var how: String? = null
        @JvmField var texture = -1
        @JvmField var average = -1
        @JvmField var pixel = false

        fun sizes(): String = originalWidth.toString() + "×" + originalHeight + " → " + size + "×" + size + " (" + how + ")"
    }

    private companion object {
        val INVALID_NAME = Regex("""[\\/:*?"<>|]""")

        fun sameContent(a: File, b: File): Boolean = try {
            Arrays.equals(Files.readAllBytes(a.toPath()), Files.readAllBytes(b.toPath()))
        } catch (_: IOException) {
            false
        }
    }
}
