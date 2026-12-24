/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.misc.skins

import com.google.gson.GsonBuilder
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.google.gson.JsonPrimitive
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.nio.charset.StandardCharsets.UTF_8
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.FileAlreadyExistsException
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.Path
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import java.nio.file.StandardOpenOption.CREATE_NEW
import java.nio.file.StandardOpenOption.WRITE
import java.nio.file.attribute.BasicFileAttributes
import java.util.Collections
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.Executors
import java.util.function.Consumer
import net.minecraft.client.Minecraft
import net.minecraft.client.renderer.texture.TextureUtil
import net.minecraft.util.ResourceLocation
import xyz.zywl.visuals.core.ClientClock
import xyz.zywl.visuals.core.Core
import xyz.zywl.visuals.image.ImageLoader
import xyz.zywl.visuals.setting.Displayable
import xyz.zywl.visuals.setting.TextSetting

class SkinLibrary(private val dir: File) {
    private val catalog = SkinCatalogFiles(dir)
    private val entries = LinkedHashMap<String, Entry>()
    private val hashes = ConcurrentHashMap<String, String>()
    private val clientTasks = ConcurrentLinkedQueue<Runnable>()
    private val duplicates = HashMap<String, String>()
    private val worker by lazy {
        Executors.newSingleThreadExecutor { r ->
            Thread(r, "Julia skins").apply {
                isDaemon = true
                priority = Thread.MIN_PRIORITY
            }
        }
    }
    private var loaded = false
    private var scanned = false
    private var version = 0
    private var message: String? = null
    private var messageError = false
    private var messageAt = 0L
    private var highlight: String? = null
    private var highlightAt = 0L
    private var undoEntry: Entry? = null
    private var undoWasWorn = false
    private var onTexture: Runnable? = null
    @JvmField @Volatile internal var autoModel = true
    private var said: MutableList<String>? = null
    @Volatile private var saveStamp = 0L
    private val recent = ArrayList<String>()

    fun getDir(): File = dir

    fun version(): Int = version

    @JvmName("onTexture")
    internal fun onTexture(r: Runnable?) {
        onTexture = r
    }

    fun entries(): List<Entry> = entries.values.filterNot(Entry::deleting)

    fun sorted(sort: Sort, favoritesFirst: Boolean, filter: String?): List<Entry> {
        val normalized = filter?.javaTrim()?.lowercase(Locale.ROOT).orEmpty()
        return entries().filter { it.name.lowercase(Locale.ROOT).contains(normalized) }.sortedWith { a, b ->
            if (favoritesFirst && a.favorite != b.favorite) {
                return@sortedWith if (a.favorite) -1 else 1
            }
            val order = when (sort) {
                Sort.NAME -> a.name.compareTo(b.name, ignoreCase = true)
                Sort.ADDED -> b.added.compareTo(a.added)
                Sort.RECENT -> b.lastWorn.compareTo(a.lastWorn).takeUnless { it == 0 } ?: b.added.compareTo(a.added)
            }
            if (order != 0) order else a.name.compareTo(b.name, ignoreCase = true)
        }
    }

    fun contains(e: Entry?): Boolean = e != null && entries[e.file] === e && !e.deleting()

    fun byHash(hash: String?): Entry? =
        if (hash.isNullOrEmpty()) null else entries.values.firstOrNull { !it.deleting() && it.hash == hash }

    fun byName(name: String?): Entry? =
        if (name == null) null else entries.values.firstOrNull { !it.deleting() && it.name.equals(name, ignoreCase = true) }

    fun say(text: String, error: Boolean) {
        message = text
        messageError = error
        messageAt = ClientClock.millis()
        said?.add(text)
    }

    fun messagesForTest(keep: Boolean): List<String> {
        val out = said ?: ArrayList()
        said = if (keep) ArrayList() else null
        return out
    }

    fun message(): String? = message?.takeIf { ClientClock.millis() - messageAt < if (messageError) 12000L else 6000L }

    fun messageIsError(): Boolean = messageError

    fun highlight(): String? = highlight?.takeIf { ClientClock.millis() - highlightAt < 2000L }

    fun highlightAt(): Long = highlightAt

    private fun point(hash: String) {
        highlight = hash
        highlightAt = ClientClock.millis()
    }

    @JvmName("post")
    internal fun post(task: Runnable) {
        clientTasks.add(task)
    }

    fun load() {
        if (loaded) return
        loaded = true
        var data: ByteArray? = null
        try {
            val bytes = catalog.readJson() ?: return
            data = bytes
            val root = JsonParser().parse(String(bytes, UTF_8))
            if (!root.isJsonObject || !root.asJsonObject.has("skins")) {
                catalog.keepBroken(bytes)
                return
            }
            val obj = root.asJsonObject
            if (obj.get("recent")?.isJsonArray == true) {
                for (el in obj.getAsJsonArray("recent")) {
                    if (!el.isJsonPrimitive || recent.size >= RECENT || SkinSearch.invalid(el.asString) != null) continue
                    recent.add(el.asString)
                }
            }
            for (el in obj.getAsJsonArray("skins")) {
                if (!el.isJsonObject) continue
                val o = el.asJsonObject
                val file = str(o, "file", "")
                if (!SkinCatalogFiles.isSkinName(file) || entries.containsKey(file)) continue
                val base = baseName(file)
                val e = Entry().apply {
                    this.file = file
                    name = cleanName(str(o, "name", base), base) ?: base
                    slim = str(o, "model", "classic") == "slim"
                    source = Source.of(str(o, "source", "folder"))
                    added = num(o, "added")
                    lastWorn = num(o, "lastWorn")
                    favorite = o.has("favorite") && o.get("favorite").asBoolean
                    hash = str(o, "hash", "")
                    size = num(o, "size").coerceIn(64L, 1024L).toInt()
                    account = o.has("account") && o.get("account").asBoolean
                }
                entries[file] = e
                if (e.hash.isNotEmpty()) hashes[e.hash] = file
            }
            ++version
        } catch (e: IOException) {
            reportReadFailure(e, data)
        } catch (e: RuntimeException) {
            reportReadFailure(e, data)
        }
    }

    private fun reportReadFailure(e: Exception, data: ByteArray?) {
        Core.LOG.warn("Skins: could not read {}; the folder's skins are listed again", File(dir, "library.json"), e)
        if (data != null) catalog.keepBroken(data)
    }

    fun save() {
        val root = JsonObject()
        root.addProperty("version", 1)
        val list = JsonArray()
        for (entry in entries.values) {
            val o = JsonObject()
            o.addProperty("name", entry.name)
            o.addProperty("file", entry.file)
            o.addProperty("model", if (entry.slim) "slim" else "classic")
            o.addProperty("source", entry.source.key)
            o.addProperty("added", entry.added)
            o.addProperty("lastWorn", entry.lastWorn)
            o.addProperty("favorite", entry.favorite)
            o.addProperty("hash", entry.hash)
            o.addProperty("size", entry.size)
            o.addProperty("hd", entry.hd())
            o.addProperty("account", entry.account)
            list.add(o)
        }
        root.add("skins", list)
        val searches = JsonArray()
        for (s in recent) searches.add(JsonPrimitive(s))
        root.add("recent", searches)
        val data = GSON.toJson(root).toByteArray(UTF_8)
        val stamp = ++saveStamp
        worker.submit {
            if (stamp != saveStamp) return@submit
            try {
                catalog.writeJson(data)
            } catch (e: IOException) {
                Core.LOG.warn("Skins: could not write {}", File(dir, "library.json"), e)
            } catch (e: RuntimeException) {
                Core.LOG.warn("Skins: could not write {}", File(dir, "library.json"), e)
            }
        }
    }

    fun hasScanned(): Boolean = scanned

    fun refresh() {
        load()
        scanned = true
        val files = try {
            catalog.scan()
        } catch (e: IOException) {
            say("Could not open " + dir.path, true)
            return
        } catch (e: RuntimeException) {
            say("Could not open " + dir.path, true)
            return
        }
        val seen = HashSet<String>()
        var changed = false
        val now = System.currentTimeMillis()
        for ((name, info) in files) {
            seen.add(name)
            if (stamp(info.length, info.modified) == duplicates[name]) continue
            val entry = entries[name] ?: Entry().apply {
                file = name
                this.name = cleanName(baseName(name), "Skin") ?: "Skin"
                added = now
                source = Source.FOLDER
                length = -2L
                entries[name] = this
                changed = true
            }
            if (entry.length != info.length || entry.modified != info.modified) {
                queue(entry, info.length, info.modified)
            }
        }
        val it = entries.values.iterator()
        while (it.hasNext()) {
            val e = it.next()
            if (e.file in seen || e.deleting()) continue
            free(e)
            hashes.remove(e.hash)
            it.remove()
            changed = true
        }
        if (changed) {
            ++version
            save()
        }
    }

    private fun queue(e: Entry, length: Long, modified: Long) {
        val fresh = e.length == -2L
        e.length = length
        e.modified = modified
        e.queued = true
        if (e.state != State.READY) e.state = State.WAITING
        val file = e.file
        worker.submit {
            try {
                val img = SkinImage.read(catalog.readSkin(file), file)
                post { ready(e, img, fresh) }
            } catch (eLoad: ImageLoader.LoadException) {
                post { failed(e, eLoad.message) }
            } catch (error: Throwable) {
                Core.LOG.warn("Skins: could not read {}", file, error)
                post { failed(e, "Could not read this file.") }
            }
        }
    }

    private fun ready(e: Entry, img: SkinImage, fresh: Boolean) {
        e.queued = false
        if (entries[e.file] !== e) return
        val same = byHash(img.hash)
        if (same != null && same !== e) {
            duplicates[e.file] = stamp(e.length, e.modified)
            entries.remove(e.file)
            ++version
            say(e.file + " is already in your library as " + same.name + ".", false)
            point(same.hash)
            save()
            return
        }
        val pixelsChanged = img.hash != e.hash
        if (pixelsChanged && e.hash.isNotEmpty()) {
            hashes.remove(e.hash)
            free(e)
        }
        e.hash = img.hash
        e.size = img.size
        hashes[e.hash] = e.file
        if (fresh) e.slim = autoModel && img.slim
        val side = IntArray(1)
        val face = img.face(side)
        e.face = face
        e.faceSide = side[0]
        if (e.faceTexture > 0) TextureUtil.deleteTexture(e.faceTexture)
        e.faceTexture = uploadFace(face, side[0])
        e.state = State.READY
        e.error = null
        ++e.version
        if (System.currentTimeMillis() - e.wantedAt < 1500L && e.texture == null) upload(e, img)
        ++version
        if (pixelsChanged || fresh) save()
    }

    private fun failed(e: Entry, error: String?) {
        e.queued = false
        if (entries[e.file] !== e) return
        free(e)
        e.state = State.ERROR
        e.error = error
        ++version
    }

    private fun requestMissing(e: Entry) {
        val info = try {
            catalog.info(e.file)
        } catch (_: IOException) {
            null
        } catch (_: RuntimeException) {
            null
        }
        e.length = -1L
        queue(e, info?.length ?: 0L, info?.modified ?: 0L)
    }

    fun want(e: Entry?): Boolean {
        if (e == null || e.state == State.ERROR) return false
        e.wantedAt = System.currentTimeMillis()
        if (e.texture != null) return true
        if (!e.queued) requestMissing(e)
        return false
    }

    fun ensureFace(e: Entry?) {
        if (e != null && e.face == null && !e.queued && e.state != State.ERROR) requestMissing(e)
    }

    private fun upload(e: Entry, img: SkinImage) {
        val texture = SkinTexture(img.argb, img.size)
        Minecraft.getMinecraft().textureManager.loadTexture(e.location(), texture)
        e.texture = texture
        onTexture?.run()
    }

    private fun free(e: Entry) {
        e.texture?.deleteGlTexture()
        e.texture = null
    }

    fun update(keep: Entry?) {
        for (n in 0 until 3) {
            val task = clientTasks.poll() ?: break
            try {
                task.run()
            } catch (e: LinkageError) {
                Core.LOG.warn("Skins: a task failed", e)
            } catch (e: RuntimeException) {
                Core.LOG.warn("Skins: a task failed", e)
            }
        }
        val now = System.currentTimeMillis()
        val pending = undoEntry
        if (pending != null && now >= pending.deleteAt) finishDelete()
        for (e in entries.values) {
            if (e.texture != null && e !== keep && now - e.wantedAt > KEEP_TEXTURE) free(e)
        }
    }

    fun importFile(source: File): String? {
        val picked = source.name
        try {
            val bytes = SkinCatalogFiles.readSelectedSkin(source)
            val img = SkinImage.read(bytes, picked)
            if (hashes.containsKey(img.hash)) {
                post {
                    val same = byHash(img.hash)
                    say("Already in your library" + (if (same != null) ": " + same.name else "") + ".", false)
                    point(img.hash)
                }
                return null
            }
            val file = copyInto(bytes, baseName(picked)).name
            hashes[img.hash] = file
            val slim = autoModel && img.slim
            val name = cleanName(baseName(picked), "Skin") ?: "Skin"
            post {
                add(file, name, slim, Source.UPLOAD, img)
                say("Added " + name + (if (img.legacy) " (an old 64×32 skin, brought up to date)" else "") + ".", false)
            }
            return file
        } catch (e: ImageLoader.LoadException) {
            post { say(picked + ": " + e.message, true) }
        } catch (e: IOException) {
            importFailed(source, e)
        } catch (e: RuntimeException) {
            importFailed(source, e)
        }
        return null
    }

    private fun importFailed(source: File, e: Exception) {
        Core.LOG.warn("Skins: could not add {}", source, e)
        post { say("Could not copy the skin into the skins folder.", true) }
    }

    fun recent(): List<String> = Collections.unmodifiableList(recent)

    @JvmName("searched")
    internal fun searched(name: String) {
        recent.removeAll { it.equals(name, ignoreCase = true) }
        recent.add(0, name)
        while (recent.size > RECENT) recent.removeAt(recent.lastIndex)
        save()
    }

    fun clearRecent() {
        if (recent.isNotEmpty()) {
            recent.clear()
            save()
        }
    }

    fun recentForTest(names: List<String>) {
        recent.clear()
        recent.addAll(names)
        save()
    }

    // Stores bytes already supplied to the catalog; this method never retrieves or sends a skin.
    @JvmName("saveDownloaded")
    internal fun saveDownloaded(png: ByteArray, name: String, slim: Boolean, img: SkinImage, source: Source, then: Consumer<Entry>?) {
        val same = byHash(img.hash)
        if (same != null || hashes.containsKey(img.hash)) {
            say("Already in your library" + (if (same != null) ": " + same.name else "") + ".", false)
            point(img.hash)
            if (same != null) then?.accept(same)
            return
        }
        hashes[img.hash] = ""
        worker.submit {
            try {
                val target = copyInto(png, name)
                post {
                    val e = add(target.name, cleanName(name, "Skin") ?: "Skin", slim, source, img)
                    say("Saved " + e.name + " to your library.", false)
                    then?.accept(e)
                }
            } catch (e: IOException) {
                saveSuppliedFailed(name, img.hash, e)
            } catch (e: RuntimeException) {
                saveSuppliedFailed(name, img.hash, e)
            }
        }
    }

    private fun saveSuppliedFailed(name: String, hash: String, e: Exception) {
        Core.LOG.warn("Skins: could not save {}", name, e)
        hashes.remove(hash)
        post { say("Could not save the skin into the skins folder.", true) }
    }

    @JvmName("copyInto")
    @Throws(IOException::class)
    internal fun copyInto(bytes: ByteArray, base: String): File = catalog.createSkin(bytes, base).toFile()

    @JvmName("add")
    internal fun add(file: String, name: String, slim: Boolean, source: Source, img: SkinImage): Entry {
        val info = try {
            catalog.info(file)
        } catch (_: IOException) {
            null
        } catch (_: SecurityException) {
            null
        }
        val e = Entry().apply {
            this.file = file
            this.name = name
            this.slim = slim
            this.source = source
            added = System.currentTimeMillis()
            length = info?.length ?: 0L
            modified = info?.modified ?: 0L
            wantedAt = System.currentTimeMillis()
        }
        entries[file] = e
        ready(e, img, false)
        e.slim = slim
        ++version
        save()
        return e
    }

    fun rename(e: Entry, wanted: String?): Boolean {
        val clean = cleanName(wanted, null)
        if (clean == null) {
            say("Names are 1 to 32 letters long.", true)
            return false
        }
        if (clean != e.name) {
            e.name = clean
            ++version
            save()
        }
        return true
    }

    fun setSlim(e: Entry, slim: Boolean) {
        if (e.slim != slim) {
            e.slim = slim
            ++e.version
            ++version
            save()
        }
    }

    fun setFavorite(e: Entry, favorite: Boolean) {
        if (e.favorite != favorite) {
            e.favorite = favorite
            ++version
            save()
        }
    }

    @JvmName("markAccount")
    internal fun markAccount(e: Entry?) {
        for (x in entries.values) x.account = x === e
        ++version
        save()
    }

    @JvmName("worn")
    internal fun worn(e: Entry) {
        e.lastWorn = System.currentTimeMillis()
        ++version
        save()
    }

    fun delete(e: Entry, wasWorn: Boolean) {
        if (!contains(e)) return
        if (undoEntry != null) finishDelete()
        e.deleteAt = System.currentTimeMillis() + UNDO_MS
        undoEntry = e
        undoWasWorn = wasWorn
        ++version
    }

    fun undoEntry(): Entry? = undoEntry

    fun undo(wornOut: BooleanArray): Entry? {
        val e = undoEntry ?: return null
        undoEntry = null
        e.deleteAt = 0L
        wornOut[0] = undoWasWorn
        ++version
        return e
    }

    fun finishDelete() {
        val e = undoEntry ?: return
        undoEntry = null
        if (entries[e.file] !== e) return
        try {
            catalog.deleteSkin(e.file)
        } catch (error: IOException) {
            deleteFailed(e, error)
            return
        } catch (error: RuntimeException) {
            deleteFailed(e, error)
            return
        }
        free(e)
        if (e.faceTexture > 0) {
            TextureUtil.deleteTexture(e.faceTexture)
            e.faceTexture = -1
        }
        hashes.remove(e.hash)
        entries.remove(e.file)
        ++version
        save()
    }

    private fun deleteFailed(e: Entry, error: Exception) {
        Core.LOG.warn("Skins: could not delete {}", e.file, error)
        e.deleteAt = 0L
        say("Could not delete " + e.name + " (is the file open somewhere?).", true)
        ++version
    }

    enum class State { WAITING, READY, ERROR }

    enum class Source(@JvmField internal val key: String) {
        UPLOAD("upload"), FOLDER("folder"), SEARCH("search"), ACCOUNT("account");

        companion object {
            @JvmStatic @JvmName("of")
            internal fun of(key: String?): Source = values().firstOrNull { it.key == key } ?: FOLDER
        }
    }

    enum class Sort(private val label: String, private val help: String) : Displayable {
        RECENT("Recently used", "The skins you wore last come first"),
        NAME("Name", "A to Z"),
        ADDED("Date added", "The newest come first");

        override fun displayName(): String = label

        override fun description(): String = help
    }

    class Entry {
        @JvmField var name = ""
        @JvmField internal var file = ""
        @JvmField var slim = false
        @JvmField var source = Source.FOLDER
        @JvmField var added = 0L
        @JvmField var lastWorn = 0L
        @JvmField var favorite = false
        @JvmField var hash = ""
        @JvmField var size = 64
        @JvmField var account = false
        @JvmField internal var length = -1L
        @JvmField internal var modified = -1L
        @JvmField var state = State.WAITING
        @JvmField var error: String? = null
        @JvmField internal var queued = false
        @JvmField internal var face: IntArray? = null
        @JvmField internal var faceSide = 0
        @JvmField internal var faceTexture = -1
        @JvmField internal var texture: SkinTexture? = null
        @JvmField internal var wantedAt = 0L
        private var location: ResourceLocation? = null
        @JvmField internal var deleteAt = 0L
        @JvmField var version = 0

        fun location(): ResourceLocation {
            val current = location
            if (current != null && current.resourcePath.endsWith(hash)) return current
            return ResourceLocation("julia", "skins/" + hash).also { location = it }
        }

        fun hd(): Boolean = size > 64
        fun textureReady(): Boolean = texture != null
        fun faceTexture(): Int = faceTexture
        fun fileName(): String = file

        @JvmName("deleting")
        internal fun deleting(): Boolean = deleteAt != 0L
    }

    companion object {
        private const val KEEP_TEXTURE = 4000L
        const val UNDO_MS = 5000L
        internal const val RECENT = 10
        private val GSON = GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create()

        @JvmStatic @JvmName("baseName")
        internal fun baseName(file: String): String {
            val dot = file.lastIndexOf('.')
            return if (dot > 0) file.substring(0, dot) else file
        }

        @JvmStatic @JvmName("cleanName")
        internal fun cleanName(name: String?, fallback: String?): String? =
            TextSetting.clean(name.orEmpty().javaTrim(), 32).javaTrim().ifEmpty { fallback }

        private fun String.javaTrim(): String = trim { it <= ' ' }
        private fun stamp(length: Long, modified: Long): String = "$length:$modified"

        private fun str(o: JsonObject, key: String, fallback: String): String =
            o.get(key)?.takeIf { it.isJsonPrimitive }?.asString ?: fallback

        private fun num(o: JsonObject, key: String): Long = try {
            o.get(key)?.takeIf { it.isJsonPrimitive }?.asLong ?: 0L
        } catch (_: RuntimeException) {
            0L
        }

        private fun uploadFace(face: IntArray, side: Int): Int {
            val id = TextureUtil.glGenTextures()
            TextureUtil.allocateTexture(id, side, side)
            TextureUtil.uploadTexture(id, face, side, side)
            return id
        }
    }
}

/** Only explicit picker input may be read from outside this fixed, local catalog directory. */
private class SkinCatalogFiles(dir: File) {
    private val requested = dir.toPath().toAbsolutePath().normalize()
    private val path by lazy { requested.parent?.toFile()?.canonicalFile?.toPath()?.resolve(requested.fileName) ?: requested }

    data class Info(val length: Long, val modified: Long)

    @Throws(IOException::class)
    private fun root(create: Boolean): Path {
        if (create) Files.createDirectories(path)
        if (!Files.isDirectory(path, NOFOLLOW_LINKS) || path.toRealPath() != path) {
            throw IOException("The skins catalog is not a local directory.")
        }
        return path
    }

    private fun skin(root: Path, name: String): Path {
        if (!isSkinName(name)) throw IOException("Invalid skin filename.")
        return root.resolve(name)
    }

    private fun regular(file: Path): BasicFileAttributes? {
        if (Files.notExists(file, NOFOLLOW_LINKS)) return null
        val attributes = Files.readAttributes(file, BasicFileAttributes::class.java, NOFOLLOW_LINKS)
        if (!attributes.isRegularFile || file.toRealPath() != file) {
            throw IOException("The catalog entry is not a regular file.")
        }
        return attributes
    }

    private fun BasicFileAttributes.info(): Info = Info(size(), lastModifiedTime().toMillis())

    fun readJson(): ByteArray? {
        if (Files.notExists(path, NOFOLLOW_LINKS)) return null
        val file = root(false).resolve("library.json")
        if (regular(file) == null) return null
        return Files.newInputStream(file, NOFOLLOW_LINKS).use { readBounded(it, MAX_JSON, "The skin catalog is too large.") }
    }

    fun writeJson(data: ByteArray) = writeMetadata("library.json", data)

    fun keepBroken(data: ByteArray) {
        try {
            writeMetadata("library.json.broken", data)
        } catch (e: IOException) {
            Core.LOG.warn("Skins: could not keep a copy of the catalog", e)
        } catch (e: RuntimeException) {
            Core.LOG.warn("Skins: could not keep a copy of the catalog", e)
        }
    }

    private fun writeMetadata(name: String, data: ByteArray) {
        if (data.size > MAX_JSON) throw IOException("The skin catalog is too large.")
        val root = root(true)
        val target = root.resolve(name)
        regular(target)
        val temp = Files.createTempFile(root, "library-", ".tmp")
        try {
            Files.write(temp, data, WRITE, NOFOLLOW_LINKS)
            try {
                Files.move(temp, target, REPLACE_EXISTING, ATOMIC_MOVE)
            } catch (_: AtomicMoveNotSupportedException) {
                Files.move(temp, target, REPLACE_EXISTING)
            }
        } finally {
            Files.deleteIfExists(temp)
        }
    }

    fun scan(): List<Pair<String, Info>> {
        val root = root(true)
        return Files.newDirectoryStream(root).use { stream ->
            stream.mapNotNull { file ->
                val name = file.fileName.toString()
                if (!isSkinName(name)) return@mapNotNull null
                val info = try {
                    regular(file)?.info()
                } catch (_: IOException) {
                    null
                }
                info?.let { name to it }
            }
        }
    }

    fun info(name: String): Info? = regular(skin(root(false), name))?.info()

    fun readSkin(name: String): ByteArray {
        val file = skin(root(false), name)
        val fileSize = regular(file)?.size() ?: throw ImageLoader.LoadException(ImageLoader.CANT_OPEN)
        if (fileSize > SkinImage.MAX_FILE) throw ImageLoader.LoadException(tooLarge(fileSize))
        return Files.newInputStream(file, NOFOLLOW_LINKS).use { readBounded(it, SkinImage.MAX_FILE.toInt(), SKIN_LIMIT_TEXT) }
    }

    fun createSkin(bytes: ByteArray, base: String): Path {
        if (bytes.size.toLong() > SkinImage.MAX_FILE) throw IOException(SKIN_LIMIT_TEXT)
        val root = root(true)
        val clean = base.map { if (it in INVALID || it < ' ' || it == '\u007f') '_' else it }.joinToString("").trim()
        val stem = if (clean.isEmpty() || clean.startsWith('.') || !isSkinName(clean + ".png")) "skin" else clean
        var n = 1
        while (true) {
            val target = skin(root, if (n == 1) stem + ".png" else stem + " (" + n + ").png")
            try {
                return Files.write(target, bytes, WRITE, CREATE_NEW, NOFOLLOW_LINKS)
            } catch (_: FileAlreadyExistsException) {
                ++n
            }
        }
    }

    fun deleteSkin(name: String) {
        if (Files.notExists(path, NOFOLLOW_LINKS)) return
        val file = skin(root(false), name)
        if (regular(file) != null) Files.deleteIfExists(file)
    }

    companion object {
        private const val MAX_JSON = 4 * 1024 * 1024
        private const val SKIN_LIMIT_TEXT = "Skins can be up to 8 MB."
        private const val INVALID = "\\/:*?\"<>|"
        private val DEVICE = Regex("(?:CON|PRN|AUX|NUL|COM[1-9¹²³]|LPT[1-9¹²³])")

        fun isSkinName(name: String): Boolean =
            name.length > 4 && name.endsWith(".png", ignoreCase = true) &&
                name.none { it in INVALID || it < ' ' || it == '\u007f' } &&
                !DEVICE.matches(name.substringBefore('.').trimEnd().uppercase(Locale.ROOT))

        fun readSelectedSkin(file: File): ByteArray {
            if (!file.isFile) throw ImageLoader.LoadException(ImageLoader.CANT_OPEN)
            val size = file.length()
            if (size > SkinImage.MAX_FILE) throw ImageLoader.LoadException(tooLarge(size))
            try {
                return Files.newInputStream(file.toPath()).use { readBounded(it, SkinImage.MAX_FILE.toInt(), SKIN_LIMIT_TEXT) }
            } catch (e: IOException) {
                throw ImageLoader.LoadException(e.message?.takeIf { it == SKIN_LIMIT_TEXT } ?: ImageLoader.CANT_OPEN, e)
            }
        }

        private fun tooLarge(size: Long): String =
            String.format(Locale.ROOT, "This file is %.1f MB; skins can be up to 8 MB.", size / 1048576.0)

        private fun readBounded(input: InputStream, limit: Int, message: String): ByteArray {
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(8192)
            while (true) {
                val length = input.read(buffer)
                if (length < 0) return out.toByteArray()
                if (length > limit - out.size()) throw IOException(message)
                out.write(buffer, 0, length)
            }
        }
    }
}
