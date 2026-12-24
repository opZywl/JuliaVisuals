/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.weapons

import com.google.gson.GsonBuilder
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonPrimitive
import net.minecraft.client.Minecraft
import xyz.zywl.visuals.compat.OpenFolder
import xyz.zywl.visuals.core.Core
import xyz.zywl.visuals.image.ImageLoader
import xyz.zywl.visuals.setting.Displayable
import java.awt.FileDialog
import java.awt.Frame
import java.awt.GraphicsEnvironment
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.nio.file.FileAlreadyExistsException
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.StandardCopyOption
import java.nio.file.StandardOpenOption
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import javax.imageio.ImageIO
import kotlin.concurrent.thread

internal object WeaponImport {
    private const val MIB = 1048576L
    private const val MAX_TRIANGLES = 150000
    private val picking = AtomicBoolean()
    private val reloading = AtomicBoolean()
    @Volatile @JvmField var lastId: String? = null

    @JvmStatic fun isPicking() = picking.get()
    @JvmStatic fun isReloading() = reloading.get()
    @JvmStatic @JvmOverloads fun reload(module: WeaponsModule, quiet: Boolean = false) {
        if (!reloading.compareAndSet(false, true)) return
        thread(isDaemon = true, name = "Julia weapon reload") {
            val problems = try {
                PixelImport.refreshAll(module.library.importFolder(), module.autoPixelate.get(), ArrayList())
            } finally {
                reloading.set(false)
            }
            schedule {
                module.library.reloadImported()
                if (!(quiet && problems.isEmpty())) {
                    val n = module.library.imported().size
                    val header = if (quiet) "" else "Reloaded the weapons folder: $n imported weapon" + if (n == 1) "." else "s."
                    sayProblems(module, header, problems)
                }
            }
        }
    }

    private fun schedule(action: () -> Unit) {
        Minecraft.getMinecraft().addScheduledTask(Runnable { action() })
    }

    private fun sayProblems(module: WeaponsModule, header: String, problems: Map<String, String>) {
        val messages = problems.map { (name, problem) -> "\"$name\": $problem." }
        module.sayImport((listOf(header).filter { it.isNotEmpty() } + messages).joinToString(" "), problems.isNotEmpty())
    }

    @JvmStatic fun pixelateMissing(module: WeaponsModule) {
        if (!reloading.compareAndSet(false, true)) return
        thread(isDaemon = true, name = "Julia weapon pixelate") {
            val made = ArrayList<String>()
            val problems = try {
                PixelImport.refreshAll(module.library.importFolder(), true, made)
            } finally {
                reloading.set(false)
            }
            if (made.isNotEmpty() || problems.isNotEmpty()) schedule {
                module.library.reloadImported()
                if (problems.isNotEmpty()) sayProblems(module, "", problems)
            }
        }
    }

    @JvmStatic fun pick(module: WeaponsModule) {
        if (isPicking()) return
        if (Minecraft.isRunningOnMac || GraphicsEnvironment.isHeadless()) {
            openFolder(module)
            module.sayImport("The file picker cannot open next to the game here: make a folder for your weapon in the one that just opened (model.obj, its texture and a weapon.json: see the README), then press Reload.", false)
            return
        }
        if (!picking.compareAndSet(false, true)) return
        thread(isDaemon = true, name = "Julia weapon import") {
            var owner: Frame? = null
            try {
                owner = Frame()
                owner.isUndecorated = true
                owner.isAlwaysOnTop = true
                owner.setSize(1, 1)
                owner.setLocationRelativeTo(null)
                owner.isVisible = true
                val dialog = FileDialog(owner, "Import a weapon (OBJ, Blockbench, item model or MagicaVoxel; an item model's textures too)", FileDialog.LOAD)
                val files = try {
                    dialog.isMultipleMode = true
                    dialog.setFilenameFilter { _, name -> kind(name) != null || name.endsWith(".png", true) }
                    if (System.getProperty("os.name", "").lowercase(Locale.ROOT).contains("win")) {
                        dialog.file = "*.obj;*.bbmodel;*.json;*.vox;*.png"
                    }
                    dialog.isVisible = true
                    dialog.files
                } finally {
                    dialog.dispose()
                }
                if (files.isNotEmpty()) importFiles(module, files)
            } catch (e: Exception) {
                Core.LOG.warn("Weapons: the file picker failed, opening the folder instead", e)
                openFolder(module)
                module.sayImport("The file picker could not open: make a folder for your weapon in the one that just opened (see the README), then press Reload.", true)
            } finally {
                owner?.dispose()
                picking.set(false)
            }
        }
    }

    @JvmStatic fun kind(name: String): String? = listOf("obj", "bbmodel", "json", "vox").firstOrNull { name.endsWith(".$it", true) }

    @JvmStatic fun importFiles(module: WeaponsModule, files: Array<File>) {
        val candidates = files.filter { kind(it.name) != null }
        val model = candidates.firstOrNull { kind(it.name) != "json" } ?: candidates.firstOrNull()
        when {
            model == null -> module.sayImport("Pick a model: an OBJ (.obj), a Blockbench model (.bbmodel), an item model (.json, with its textures) or a MagicaVoxel model (.vox).", true)
            kind(model.name) == "obj" -> importFile(module, model)
            else -> importPixel(module, model, files.filter { it.name.endsWith(".png", true) })
        }
    }

    private fun bounded(stream: InputStream, max: Long): ByteArray = stream.use { input ->
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        var total = 0L
        while (true) {
            val n = input.read(buffer)
            if (n < 0) break
            total += n
            if (total > max) throw IOException("it is bigger than " + max / MIB + " MB")
            out.write(buffer, 0, n)
        }
        out.toByteArray()
    }

    @JvmStatic @Throws(IOException::class) fun read(f: File, max: Long): ByteArray {
        val path = f.toPath()
        if (!Files.isRegularFile(path, NOFOLLOW_LINKS)) throw IOException("not a regular file")
        if (Files.size(path) > max) throw IOException("it is bigger than " + max / MIB + " MB")
        return bounded(Files.newInputStream(path, StandardOpenOption.READ, NOFOLLOW_LINKS), max)
    }

    private fun writeNew(file: File, bytes: ByteArray) {
        Files.write(file.toPath(), bytes, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE)
    }

    @Throws(IOException::class, PixelImport.ImportException::class)
    fun decodePixel(kind: String?, bytes: ByteArray, picked: Map<String, ByteArray>, notes: MutableList<String>): PixelImport.Grid =
        when (kind) {
            "vox" -> PixelImport.readVox(bytes, notes)
            "bbmodel" -> PixelImport.readBlockbench(bytes, picked, notes)
            "json" -> PixelImport.readItemModel(bytes, picked, notes)
            else -> throw IOException("unsupported pixel model")
        }

    @JvmStatic fun importPixel(module: WeaponsModule, source: File, images: List<File>) {
        val file = source.name
        val k = kind(file)
        val notes = ArrayList<String>()
        val picked = LinkedHashMap<String, ByteArray>()
        val bytes: ByteArray
        val grid: PixelImport.Grid
        try {
            bytes = read(source, 16 * MIB)
            if (images.size > 128) throw IOException("too many textures")
            var total = 0L
            for (image in images) {
                val data = read(image, minOf(4 * MIB, 32 * MIB - total))
                total += data.size
                picked[image.name] = data
            }
            grid = decodePixel(k, bytes, picked, notes)
        } catch (e: PixelImport.ImportException) {
            module.sayImport("\"$file\": " + e.message + ".", true)
            return
        } catch (e: IOException) {
            module.sayImport("\"$file\" can't be read (" + e.message + ").", true)
            return
        } catch (e: RuntimeException) {
            Core.LOG.warn("Weapons: could not import $source", e)
            module.sayImport("\"$file\" can't be read: it may be broken, or from a newer version of its program.", true)
            return
        }
        val name = displayName(file)
        val dir: File
        try {
            dir = createFolder(module.library.importFolder(), folderName(name))
            val kept = File(dir, "pixel.$k")
            writeNew(kept, bytes)
            for ((imageName, image) in picked) {
                writeNew(File(dir, folderName(imageName.replace(Regex("(?i)\\.png$"), "")) + ".png"), image)
            }
            val bounds = PixelImport.write(grid, dir, grid.unit, 80, PixelImport.signature(kept))
            write(File(dir, "weapon.json"), newPixelJson(name, file, grid, bounds))
        } catch (e: Exception) {
            Core.LOG.warn("Weapons: could not import $source", e)
            module.sayImport("Could not make \"$file\" into a weapon (" + e.message + ").", true)
            return
        }
        val id = WeaponLibrary.importId(dir)
        lastId = id
        val count = String.format(Locale.ROOT, "%,d", grid.count())
        val extra = if (notes.isEmpty()) "" else " Note: " + notes.joinToString("; ") + "."
        schedule {
            module.library.reloadImported()
            module.select(id)
            module.sayImport("Imported \"$name\" ($count voxels, a pixel weapon). Set its grip under Grip Setup, then Save.$extra", false)
        }
    }


    @JvmStatic fun importFile(module: WeaponsModule, obj: File) {
        val file = obj.name
        if (kind(file) != "obj") {
            module.sayImport("\"$file\" is not an OBJ model: export your model as Wavefront OBJ (.obj) and import that.", true)
            return
        }
        val bytes: ByteArray
        val model: ObjModel
        try {
            bytes = read(obj, 64 * MIB)
            model = ObjModel.read(bytes.inputStream(), MAX_TRIANGLES)
        } catch (e: IOException) {
            val message = if (e.message?.contains("triangles") == true) {
                "\"$file\" has more than 150,000 triangles: make it lighter (for example Blender's Decimate) and import it again."
            } else "\"$file\" can't be read (" + e.message + ")."
            module.sayImport(message, true)
            return
        } catch (e: RuntimeException) {
            Core.LOG.warn("Weapons: $obj is not a valid OBJ model", e)
            module.sayImport("\"$file\" is not a valid OBJ model (it has lines that can't be read): export it again from your 3D program as Wavefront OBJ.", true)
            return
        }
        if (model.triangles() == 0) {
            module.sayImport("\"$file\" has no faces: a weapon model needs at least one polygon.", true)
            return
        }
        val folder = obj.absoluteFile.parentFile
        val texture = textureName(obj, bytes)
        val imageBytes: ByteArray?
        val image: ImageLoader.Image?
        try {
            imageBytes = texture?.let { LocalModelFiles.readTexture(folder, it) }
            image = imageBytes?.let { ImageLoader.decodeBytes(it, texture ?: "", 4096, false) }
        } catch (e: Exception) {
            module.sayImport("Its texture \"$texture\": " + e.message, true)
            return
        }
        val name = displayName(file)
        val dir: File
        var albedo: String? = null
        try {
            dir = createFolder(module.library.importFolder(), folderName(name))
            writeNew(File(dir, "model.obj"), bytes)
            if (image != null && imageBytes != null) {
                albedo = if (image.format == ImageLoader.Format.JPEG) "albedo.jpg" else "albedo.png"
                val output = File(dir, albedo)
                if (image.format == ImageLoader.Format.PNG || image.format == ImageLoader.Format.JPEG) {
                    writeNew(output, imageBytes)
                } else {
                    Files.newOutputStream(output.toPath(), StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE).use {
                        if (!ImageIO.write(image.toBufferedImage(), "png", it)) throw IOException("PNG encoding unavailable")
                    }
                }
            }
            write(File(dir, "weapon.json"), newJson(name, file, model, albedo))
        } catch (e: Exception) {
            Core.LOG.warn("Weapons: could not import $obj", e)
            module.sayImport("Could not copy \"$file\" into the weapons folder (" + e.message + ").", true)
            return
        }
        val note = if (!module.autoPixelate.get()) "" else try {
            PixelImport.pixelateObj(dir)
            ""
        } catch (e: Exception) {
            " Its Pixelated version couldn't be made (" + e.message + "): it stays HD."
        }
        val id = WeaponLibrary.importId(dir)
        lastId = id
        val tris = String.format(Locale.ROOT, "%,d", model.triangles())
        val appearance = if (albedo == null) ", no texture found: plain grey" else ""
        schedule {
            module.library.reloadImported()
            module.select(id)
            module.sayImport("Imported \"$name\" ($tris triangles$appearance). Set its grip under Grip Setup, then Save.$note", false)
        }
    }

    // Resolve sidecars against the selected OBJ's directory, not against the process directory.
    // The guarded helpers perform the actual file reads; the parsed OBJ bytes are reused for copying.
    private fun relativeName(base: String, ref: String): String? {
        val name = ref.trim().replace('\\', '/')
        if (name.isEmpty() || name.startsWith("/") || ':' in name) return null
        val value = java.nio.file.Paths.get(base).resolve(name).normalize()
        return if (value.isAbsolute || value.startsWith("..") || value.toString().isEmpty()) null
               else value.toString().replace('\\', '/')
    }

    private fun materialTexture(folder: File, mtl: String): String? {
        if (!mtl.endsWith(".mtl", true)) return null
        val stream = LocalModelFiles.open(folder, mtl) ?: return null
        val bytes = bounded(stream, MIB)
        val directive = bytes.inputStream().bufferedReader(Charsets.UTF_8).useLines { lines ->
            lines.map { it.trim() }.firstOrNull { it.startsWith("map_Kd ") }
        } ?: return null
        var ref = directive.substring(7).trim()
        while (ref.startsWith("-")) ref = ref.split(Regex("\\s+"), limit = 3).getOrNull(2).orEmpty()
        val name = relativeName(mtl.substringBeforeLast('/', ""), ref) ?: return null
        return name.takeIf { ImageLoader.isImageName(it) && LocalModelFiles.hasFile(folder, it) }
    }

    private fun textureName(obj: File, bytes: ByteArray): String? {
        val folder = obj.absoluteFile.parentFile ?: return null
        try {
            val material = bytes.inputStream().bufferedReader(Charsets.UTF_8).useLines { lines ->
                lines.map { it.trim() }.filter { it.startsWith("mtllib ") }
                    .mapNotNull { relativeName("", it.substring(7)) }.distinct().take(128)
                    .mapNotNull { materialTexture(folder, it) }.firstOrNull()
            }
            if (material != null) return material
        } catch (ignored: IOException) {
            // Missing/unsupported materials fall back to conventionally named images.
        } catch (ignored: java.nio.file.InvalidPathException) {
            // Ignore a non-portable reference in an otherwise valid model.
        }
        val base = obj.name.substringBeforeLast('.')
        return listOf(".png", ".jpg", ".jpeg", ".PNG", ".JPG", ".JPEG")
            .map { base + it }.firstOrNull { LocalModelFiles.hasFile(folder, it) }
    }

    @JvmStatic fun findTexture(obj: File): File? = try {
        val file = textureName(obj, read(obj, 64 * MIB))
        file?.let { File(obj.absoluteFile.parentFile, it) }
    } catch (ignored: IOException) {
        null
    }

    @JvmStatic fun displayName(file: String): String {
        val dot = file.lastIndexOf('.')
        val stem = (if (dot > 0) file.substring(0, dot) else file).replace('_', ' ').replace('-', ' ').trim()
        return stem.split(Regex("\\s+")).filter { it.isNotEmpty() }
            .joinToString(" ") { Character.toUpperCase(it[0]) + it.substring(1) }.ifEmpty { "Imported Weapon" }
    }

    @JvmStatic fun folderName(name: String) = name.replace(Regex("[^\\p{L}\\p{N} _-]"), "").trim().ifEmpty { "weapon" }

    @JvmStatic fun freeFolder(parent: File, name: String): File {
        val stem = folderName(name)
        var i = 1
        var dir = File(parent, stem)
        while (Files.exists(dir.toPath(), NOFOLLOW_LINKS)) {
            i++
            dir = File(parent, "$stem $i")
        }
        return dir
    }

    private fun createFolder(parent: File, name: String): File {
        val path = parent.toPath().toAbsolutePath().normalize()
        val existingAncestor = generateSequence(path) { it.parent }.firstOrNull { Files.exists(it, NOFOLLOW_LINKS) }
            ?: throw IOException("missing local import directory")
        if (!Files.isDirectory(existingAncestor, NOFOLLOW_LINKS) || existingAncestor.toRealPath() != existingAncestor) {
            throw IOException("not a local import directory")
        }
        Files.createDirectories(path)
        if (!Files.isDirectory(path, NOFOLLOW_LINKS) || path.toRealPath() != path) {
            throw IOException("not a local import directory")
        }
        while (true) {
            val child = freeFolder(path.toFile(), name)
            try {
                Files.createDirectory(child.toPath())
                return child
            } catch (ignored: FileAlreadyExistsException) {
                // A competing import claimed the name first.
            }
        }
    }

    private fun header(name: String, file: String) = JsonObject().apply {
        addProperty("name", name)
        addProperty("category", "imported")
        addProperty("description", "Imported from $file")
    }

    @JvmStatic fun newPixelJson(name: String, file: String, grid: PixelImport.Grid, bounds: FloatArray): JsonObject {
        val o = header(name, file)
        val line = PixelImport.handleLine(grid)
        val axis = when {
            Math.abs(line[5]) > 0.9f -> 2
            Math.abs(line[3]) > 0.9f -> 0
            else -> 1
        }
        val diagonal = Math.abs(line[3 + axis]) < 0.9f
        val a1 = (axis + 1) % 3
        val a2 = (axis + 2) % 3
        val edge = if (diagonal) 0 else if (bounds[3 + a1] - bounds[a1] >= bounds[3 + a2] - bounds[a2]) a1 else a2
        val third = 3 - axis - edge
        val roll = if (diagonal) Math.toDegrees(Math.atan2(line[3].toDouble(), line[4].toDouble())).toFloat()
                   else if (line[3 + axis] < 0f) 180f else 0f
        val size = FloatArray(3) { Math.max(1.0e-4f, bounds[3 + it] - bounds[it]) }
        val mid = FloatArray(3) { (bounds[3 + it] + bounds[it]) / 2f }
        fun rounded(value: Float, min: Float) = Math.round(value.coerceIn(min, 1f) * 100f) / 100f
        val g = JsonObject().apply {
            add("min", array(bounds[0], bounds[1], bounds[2]))
            add("max", array(bounds[3], bounds[4], bounds[5]))
            addProperty("axis", axis)
            addProperty("edgeAxis", edge)
            addProperty("along", rounded((line[axis] - bounds[axis]) / size[axis], 0f))
            add("offset", array(rounded((line[edge] - mid[edge]) / (size[edge] / 2f), -1f),
                    rounded((line[third] - mid[third]) / (size[third] / 2f), -1f)))
            add("turn", array(0f, 0f, Math.round(roll).toFloat()))
            addProperty("size", Math.round((bounds[3 + axis] - bounds[axis]).toDouble() * 1000.0) / 1000.0)
            addProperty("hands", 1)
            addProperty("set", "sword")
            addProperty("pixel", true)
        }
        o.add("import", g)
        val parts = JsonObject()
        val pivots = JsonObject()
        for (p in grid.parts) {
            parts.addProperty(p, when (p) { "blade", "handle", "accent", "energy" -> p; "guard" -> "metal"; else -> "fixed" })
            val pv = grid.pivots[p] ?: continue
            pivots.add(p, JsonObject().apply {
                add("origin", array(pv[0] * grid.unit, pv[1] * grid.unit, pv[2] * grid.unit))
                add("axis", array(0f, 0f, 1f))
            })
        }
        o.add("parts", parts)
        if (pivots.entrySet().isNotEmpty()) o.add("pivots", pivots)
        applyGrip(o)
        return o
    }


    @JvmStatic fun newJson(name: String, file: String, model: ObjModel, texture: String?): JsonObject {
        val o = header(name, file)
        if (texture != null) o.add("textures", JsonObject().apply { addProperty("albedo", texture) })
        var axis = 0
        for (k in 1..2) if (model.max[k] - model.min[k] > model.max[axis] - model.min[axis]) axis = k
        val a1 = (axis + 1) % 3
        val a2 = (axis + 2) % 3
        o.add("import", JsonObject().apply {
            add("min", array(*model.min))
            add("max", array(*model.max))
            addProperty("axis", axis)
            addProperty("edgeAxis", if (model.max[a1] - model.min[a1] >= model.max[a2] - model.min[a2]) a1 else a2)
            addProperty("along", 0.12)
            add("offset", array(0f, 0f))
            add("turn", array(0f, 0f, 0f))
            addProperty("size", 1.0)
            addProperty("hands", 1)
            addProperty("set", "sword")
        })
        applyGrip(o)
        return o
    }

    @JvmStatic fun applyGrip(o: JsonObject) {
        val g = o.getAsJsonObject("import")
        val min = floats(g, "min", 3)
        val max = floats(g, "max", 3)
        val off = floats(g, "offset", 2)
        val turn = floats(g, "turn", 3)
        val axis = g.get("axis").asInt.coerceIn(0, 2)
        val along = g.get("along").asFloat
        val size = Math.max(0.05f, g.get("size").asFloat)
        val two = g.get("hands").asInt >= 2
        val set = AnimSet.of(g.get("set").asString)
        val a1 = g.get("edgeAxis")?.asInt?.takeIf { it in 0..2 && it != axis } ?: ((axis + 1) % 3)
        val a2 = 3 - axis - a1
        val length = Math.max(1.0e-4f, max[axis] - min[axis])
        val pos = FloatArray(3)
        pos[axis] = min[axis] + length * along
        pos[a1] = (min[a1] + max[a1]) / 2f + off[0] * (max[a1] - min[a1]) / 2f
        pos[a2] = (min[a2] + max[a2]) / 2f + off[1] * (max[a2] - min[a2]) / 2f
        val up = FloatArray(3).apply { this[axis] = 1f }
        val side = FloatArray(3).apply { this[a1] = 1f }
        val out = FloatArray(3)
        Mat4.cross(side, up, out)
        val back = Mat4().rotate(-turn[0], 1f, 0f, 0f)
            .rotate(-turn[1], 0f, 1f, 0f).rotate(-turn[2], 0f, 0f, 1f)
        val u = FloatArray(3)
        val e = FloatArray(3)
        back.direction(0f, 1f, 0f, u)
        back.direction(1f, 0f, 0f, e)
        fun combine(d: FloatArray) = FloatArray(3) { side[it] * d[0] + up[it] * d[1] + out[it] * d[2] }
        val gripAxis = combine(u)
        val gripEdge = combine(e)
        val scale = size * (if (two) 1.5f else 1f) / length
        val grips = JsonObject().apply {
            add("right", grip(pos, gripAxis, gripEdge))
            if (two) {
                val d = 0.3f / scale
                add("left", grip(FloatArray(3) { pos[it] - gripAxis[it] * d }, gripAxis, gripEdge))
            }
        }
        o.add("grips", grips)
        o.addProperty("hands", if (two) 2 else 1)
        o.addProperty("grip", if (two) "two_handed" else "hammer")
        o.addProperty("dualWield", !two)
        o.addProperty("animations", set.clips)
        o.add("inspects", JsonArray().apply { for (id in set.inspects) add(JsonPrimitive(id)) })
        o.add("bounds", array(min[0], min[1], min[2], max[0], max[1], max[2]))
        o.add("firstPerson", JsonObject().apply { addProperty("scale", scale) })
        o.add("thirdPerson", JsonObject().apply { addProperty("scale", scale) })
    }

    private fun grip(pos: FloatArray, axis: FloatArray, edge: FloatArray) = JsonObject().apply {
        add("pos", array(*pos))
        add("axis", array(*axis))
        add("edge", array(*edge))
    }

    @JvmStatic fun floats(o: JsonObject, key: String, n: Int): FloatArray {
        val out = FloatArray(n)
        val a = o.get(key)?.takeIf { it.isJsonArray }?.asJsonArray ?: return out
        for (i in 0 until minOf(n, a.size())) out[i] = a.get(i).asFloat
        return out
    }

    @JvmStatic fun array(vararg v: Float) = JsonArray().apply {
        for (f in v) add(JsonPrimitive(Math.round(f.toDouble() * 100000.0) / 100000.0))
    }

    @JvmStatic @Throws(IOException::class) fun write(f: File, o: JsonObject) {
        val requested = f.toPath().toAbsolutePath().normalize()
        val requestedParent = requested.parent ?: throw IOException("missing model directory")
        val parent = LocalModelFiles.checkedModelDirectory(requestedParent.toFile())
            ?: throw IOException("not a local model directory")
        val target = parent.resolve(requested.fileName)
        val temporary = Files.createTempFile(parent, ".weapon-", ".tmp")
        try {
            Files.newOutputStream(temporary, StandardOpenOption.WRITE, NOFOLLOW_LINKS).bufferedWriter(Charsets.UTF_8).use { w ->
                GsonBuilder().setPrettyPrinting().create().toJson(o, w)
            }
            Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
        } finally {
            Files.deleteIfExists(temporary)
        }
    }

    @JvmStatic fun openFolder(module: WeaponsModule) {
        val dir = module.library.importFolder()
        thread(isDaemon = true, name = "Julia open folder") {
            try {
                OpenFolder.open(dir)
            } catch (e: Exception) {
                Core.LOG.warn("Weapons: could not open $dir", e)
            }
        }
    }

    enum class AnimSet(
        @JvmField val label: String,
        @JvmField val description: String,
        @JvmField val clips: String,
        @JvmField val inspects: Array<String>
    ) : Displayable {
        KNIFE("Knife", "Quick stabs and slashes", "knife", arrayOf("toss_catch", "flip_present", "look_over")),
        SWORD("Sword", "Slashes and a thrust", "saber", arrayOf("look_over", "twirl", "toss_catch")),
        HEAVY("Heavy", "Big two-handed chops and sweeps", "greatsword", arrayOf("look_over")),
        POLEARM("Polearm", "Thrusts and wide sweeps with a long shaft", "polearm", arrayOf("look_over"));

        override fun displayName() = label
        override fun description() = description
        companion object {
            @JvmStatic fun of(s: String?) = values().firstOrNull { it.name.equals(s, ignoreCase = true) } ?: SWORD
        }
    }
}
