/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.weapons

import com.google.gson.GsonBuilder
import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.google.gson.JsonPrimitive
import java.awt.image.BufferedImage
import java.awt.image.IndexColorModel
import java.io.ByteArrayInputStream
import java.io.File
import java.io.IOException
import java.io.OutputStream
import java.io.ByteArrayOutputStream
import java.nio.file.Path
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.StandardCopyOption
import java.nio.file.StandardOpenOption
import java.nio.file.attribute.BasicFileAttributes
import javax.imageio.stream.MemoryCacheImageOutputStream
import javax.imageio.stream.MemoryCacheImageInputStream
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.util.ArrayList
import java.util.Arrays
import java.util.Base64
import java.util.Comparator
import java.util.HashMap
import java.util.LinkedHashMap
import java.util.LinkedHashSet
import java.util.Locale
import java.util.Random
import javax.imageio.ImageIO
import xyz.zywl.visuals.image.ImageLoader

internal object PixelImport {
    const val MAX_ELEMENTS: Int = 4096
    const val MAX_TEXTURE: Int = 1024
    const val MAX_VOX_SIDE: Int = 256
    const val MAX_VOXELS: Int = 200000
    const val MAX_GRID: Int = 256
    const val MAX_COLORS: Int = 80
    const val AUTO_COLORS: Int = 32
    @JvmField val PART_NAMES: Array<String> = arrayOf<String>("blade", "guard", "handle", "accent", "energy")
    const val BODY: String = "body"
    const val MADE_FROM: String = "madeFrom"
    const val MAX_FILE: Long = 0x1000000L
    @JvmField val FACES: Array<String> = arrayOf<String>("north", "east", "south", "west", "up", "down")

    @JvmStatic
    fun partName(name: String?):String? {
        if (name == null) {
            return null
        }
        val n: String = name.trim({ it <= ' ' }).lowercase(Locale.ROOT)
        for (p: String in PART_NAMES) {
            if (n != p) continue
            return p
        }
        return null
    }

    @JvmStatic
    @Throws(ImportException::class)
    fun readVox(b: ByteArray, notes: MutableList<String>):Grid {
        if (b.size < 20 || b[0].toInt() != 86 || b[1].toInt() != 79 || b[2].toInt() != 88 || b[3].toInt() != 32) {
            throw ImportException("it is not a MagicaVoxel file (no \"VOX \" at its start)")
        }
        var pos: Int = 8
        if ("MAIN" != id(b, pos)) {
            throw ImportException("it has no MAIN chunk")
        }
        val ownSize = int32(b, pos + 4)
        val childSize = int32(b, pos + 8)
        val endLong = pos + 12L + ownSize + childSize
        if (ownSize < 0 || childSize < 0 || endLong > b.size) throw ImportException("its MAIN chunk exceeds the file")
        val end = endLong.toInt()
        pos += 12 + ownSize
        val sizes: ArrayList<IntArray> = ArrayList<IntArray>()
        val models: ArrayList<ByteArray> = ArrayList<ByteArray>()
        var palette: IntArray? = null
        val nodes: HashMap<Int, Array<Any?>> = HashMap<Int, Array<Any?>>()
        var voxels: Int = 0
        while (pos + 12 <= end) {
            val id: String = id(b, pos)
            val n: Int = int32(b, pos + 4)
            val m: Int = int32(b, pos + 8)
            if (n < 0 || m < 0 || pos.toLong() + 12L + n + m > end) {
                throw ImportException("a " + id + " chunk runs past the end of the file")
            }
            val c: Int = pos + 12
            if ("SIZE" == id && n >= 12) {
                val sx: Int = int32(b, c)
                val sy: Int = int32(b, c + 4)
                val sz: Int = int32(b, c + 8)
                if (sx <= 0 || sy <= 0 || sz <= 0 || sx > 256 || sy > 256 || sz > 256) {
                    throw ImportException("a model is " + sx + " x " + sy + " x " + sz + " (at most " + 256 + " on a side)")
                }
                sizes.add(intArrayOf(sx, sy, sz))
            } else if ("XYZI" == id && n >= 4) {
                val count: Int = int32(b, c)
                if (count < 0 || 4L + 4L * count.toLong() > n.toLong()) {
                    throw ImportException("a model's voxels run past its chunk")
                }
                voxels += count
                if (voxels > 200000) {
                    throw ImportException("it has more than " + String.format(Locale.ROOT, "%,d", 200000) + " voxels")
                }
                models.add(Arrays.copyOfRange(b, c + 4, c + 4 + 4 * count))
            } else if ("RGBA" == id && n >= 1024) {
                palette = IntArray(256)
                for (i: Int in 0..255) {
                    val r: Int = b[c + i * 4].toInt() and 0xFF
                    val g: Int = b[c + i * 4 + 1].toInt() and 0xFF
                    val bl: Int = b[c + i * 4 + 2].toInt() and 0xFF
                    val a: Int = b[c + i * 4 + 3].toInt() and 0xFF
                    palette[i] = (a shl 24) or (r shl 16) or (g shl 8) or bl
                }
            } else if ("nTRN" == id || "nGRP" == id || "nSHP" == id) {
                readNode(b, c, c + n, id, nodes)
            }
            pos = c + n + m
        }
        if (models.isEmpty() || sizes.size < models.size) {
            throw ImportException("it has no voxels")
        }
        if (palette == null) {
            palette = madeUpPalette()
            notes.add("it has no palette of its own: its colors are made up")
        }
        val places: ArrayList<DoubleArray?> = ArrayList<DoubleArray?>()
        val names: ArrayList<String?> = ArrayList<String?>()
        for (i: Int in models.indices) {
            places.add(null)
            names.add(null)
        }
        if (nodes.containsKey(0)) {
            walk(nodes, 0, doubleArrayOf(1.0, 0.0, 0.0, 0.0, 1.0, 0.0, 0.0, 0.0, 1.0, 0.0, 0.0, 0.0), null, places, names, 0, intArrayOf(100000))
        }
        var placed: Boolean = false
        for (p2: DoubleArray? in places) {
            placed = placed or (p2 != null)
        }
        if (!placed) {
            places.set(0, doubleArrayOf(1.0, 0.0, 0.0, 0.0, 1.0, 0.0, 0.0, 0.0, 1.0, 0.0, 0.0, 0.0))
            if (models.size > 1) {
                notes.add("only its first model is used (it has no scene to place the others)")
            }
        }
        val all: ArrayList<IntArray> = ArrayList<IntArray>()
        var minX: Int = Integer.MAX_VALUE
        var minY: Int = Integer.MAX_VALUE
        var minZ: Int = Integer.MAX_VALUE
        var maxX: Int = Integer.MIN_VALUE
        var maxY: Int = Integer.MIN_VALUE
        var maxZ: Int = Integer.MIN_VALUE
        val box: Array<IntArray?> = arrayOfNulls<IntArray>(models.size)
        for (mi: Int in models.indices) {
            val t = places[mi] ?: continue
            val size: IntArray = sizes.get(mi)
            val v = models[mi]
            var k: Int = 0
            while (k + 3 < v.size) {
                val x: Int = v[k].toInt() and 0xFF
                val y: Int = v[k + 1].toInt() and 0xFF
                val z: Int = v[k + 2].toInt() and 0xFF
                val ci: Int = v[k + 3].toInt() and 0xFF
                if (ci != 0 && x < size[0] && y < size[1] && z < size[2]) {
                    val lx: Double = x.toDouble() + 0.5 - size[0].toDouble() / 2.0
                    val ly: Double = y.toDouble() + 0.5 - size[1].toDouble() / 2.0
                    val lz: Double = z.toDouble() + 0.5 - size[2].toDouble() / 2.0
                    val wx: Int = Math.floor(t[0] * lx + t[1] * ly + t[2] * lz + t[9]).toInt()
                    val wy: Int = Math.floor(t[3] * lx + t[4] * ly + t[5] * lz + t[10]).toInt()
                    val wz: Int = Math.floor(t[6] * lx + t[7] * ly + t[8] * lz + t[11]).toInt()
                    all.add(intArrayOf(wx, wy, wz, palette[ci - 1], mi))
                    var mb: IntArray? = box[mi]
                    if (mb == null) {
                        mb = intArrayOf(wx, wy, wz, wx, wy, wz)
                        box[mi] = mb
                    }
                    mb[0] = Math.min(mb[0], wx)
                    mb[1] = Math.min(mb[1], wy)
                    mb[2] = Math.min(mb[2], wz)
                    mb[3] = Math.max(mb[3], wx)
                    mb[4] = Math.max(mb[4], wy)
                    mb[5] = Math.max(mb[5], wz)
                    minX = Math.min(minX, wx)
                    minY = Math.min(minY, wy)
                    minZ = Math.min(minZ, wz)
                    maxX = Math.max(maxX, wx)
                    maxY = Math.max(maxY, wy)
                    maxZ = Math.max(maxZ, wz)
                }
                k += 4
            }
        }
        if (all.isEmpty()) {
            throw ImportException("it has no voxels")
        }
        fun extent(min: Int, max: Int): Int {
            val length = max.toLong() - min + 1
            if (length > 256) throw ImportException("its scene is larger than 256 voxels on a side")
            return length.toInt()
        }
        val g = Grid(extent(minX, maxX), extent(minZ, maxZ), extent(minY, maxY))
        val partOfModel: IntArray = IntArray(models.size)
        for (mi: Int in models.indices) {
            val p = partName(names.get(mi))
            partOfModel[mi] = if (p != null) g.partOf(p) else 0
        }
        val mi: Iterator<*> = all.iterator()
        while (mi.hasNext()) {
            val point: IntArray = mi.next() as IntArray
            g.put(point[0] - minX, point[2] - minZ, maxY - point[1], point[3], partOfModel[point[4]])
        }
        center(g)
        for (mi2: Int in models.indices) {
            val p = partName(names.get(mi2))
            val mb: IntArray? = box[mi2]
            if (p == null || mb == null || g.pivots.containsKey(p)) continue
            val cx: Double = (mb[0].toLong() + mb[3] + 1).toDouble() / 2.0
            val cy: Double = (mb[1].toLong() + mb[4] + 1).toDouble() / 2.0
            val cz: Double = (mb[2].toLong() + mb[5] + 1).toDouble() / 2.0
            g.pivots.put(p, floatArrayOf((cx - minX.toDouble() + g.ox.toDouble()).toFloat(), (cz - minZ.toDouble() + g.oy.toDouble()).toFloat(), ((maxY + 1L).toDouble() - cy + g.oz.toDouble()).toFloat()))
        }
        return g
    }

    @Throws(ImportException::class)
    private fun readNode(b: ByteArray, c: Int, end: Int, id: String, nodes: MutableMap<Int, Array<Any?>>) {
        val p: IntArray = intArrayOf(c)
        if (c > end - 4) throw ImportException("its scene has a broken node")
        val node: Int = int32(b, p[0])
        p[0] = p[0] + 4
        val attrs: Map<String, String> = dict(b, p, end)
        if ("nTRN" == id) {
            if (p[0] > end - 16) throw ImportException("its scene has a broken transform")
            val child: Int = int32(b, p[0])
            p[0] = p[0] + 12
            val frames: Int = int32(b, p[0])
            p[0] = p[0] + 4
            val t: DoubleArray = doubleArrayOf(1.0, 0.0, 0.0, 0.0, 1.0, 0.0, 0.0, 0.0, 1.0, 0.0, 0.0, 0.0)
            if (frames > 0) {
                val f: Map<String, String> = dict(b, p, end)
                val r: String? = f.get("_r")
                val tr: String? = f.get("_t")
                if (r != null) {
                    rotation(Integer.parseInt(r.trim({ it <= ' ' })), t)
                }
                if (tr != null) {
                    val s: Array<String> = tr.trim({ it <= ' ' }).split(("\\s+").toRegex()).dropLastWhile({ it.isEmpty() }).toTypedArray()
                    var i: Int = 0
                    while (i < 3 && i < s.size) {
                        t[9 + i] = java.lang.Double.parseDouble(s[i])
                        ++i
                    }
                }
            }
            nodes.put(node, arrayOf<Any?>(0, intArrayOf(child), null, t, attrs.get("_name")))
        } else if ("nGRP" == id) {
            if (p[0] > end - 4) throw ImportException("its scene has an incomplete entry")
            val n: Int = int32(b, p[0])
            p[0] = p[0] + 4
            if (n < 0 || p[0].toLong() + 4L * n.toLong() > end.toLong()) {
                throw ImportException("a group in its scene runs past its chunk")
            }
            val kids: IntArray = IntArray(n)
            for (i: Int in 0 until n) {
                kids[i] = int32(b, p[0])
                p[0] = p[0] + 4
            }
            nodes.put(node, arrayOf<Any?>(1, kids, null, null, attrs.get("_name")))
        } else {
            if (p[0] > end - 4) throw ImportException("its scene has an incomplete entry")
            val n: Int = int32(b, p[0])
            p[0] = p[0] + 4
            if (n < 0 || n > 4096) {
                throw ImportException("a shape in its scene has " + n + " models")
            }
            val ms: IntArray = IntArray(n)
            for (i: Int in 0 until n) {
                if (p[0] > end - 4) throw ImportException("its scene has an incomplete shape")
                ms[i] = int32(b, p[0])
                p[0] = p[0] + 4
                dict(b, p, end)
            }
            nodes.put(node, arrayOf<Any?>(2, null, ms, null, attrs.get("_name")))
        }
    }

    private fun walk(nodes: Map<Int, Array<Any?>>, id: Int, t: DoubleArray, name: String?, places: MutableList<DoubleArray?>, names: MutableList<String?>, depth: Int, steps: IntArray) {
        val n = nodes[id] ?: return
        if (depth > 64 || --steps[0] < 0) {
            return
        }
        val type: Int = n[0] as Int
        val own: String? = n[4] as String?
        val nm: String? = if (own != null) own else name
        if (type == 0) {
            val here: DoubleArray = multiply(t, n[3] as DoubleArray)
            for (k: Int in n[1] as IntArray) {
                walk(nodes, k, here, nm, places, names, depth + 1, steps)
            }
        } else if (type == 1) {
            for (k: Int in n[1] as IntArray) {
                walk(nodes, k, t, nm, places, names, depth + 1, steps)
            }
        } else {
            for (m: Int in n[2] as IntArray) {
                if (m < 0 || m >= places.size || places.get(m) != null) continue
                places.set(m, t)
                names.set(m, nm)
            }
        }
    }

    private fun multiply(a: DoubleArray, b: DoubleArray):DoubleArray {
        val o: DoubleArray = DoubleArray(12)
        for (r: Int in 0..2) {
            for (c: Int in 0..2) {
                o[r * 3 + c] = a[r * 3] * b[c] + a[r * 3 + 1] * b[3 + c] + a[r * 3 + 2] * b[6 + c]
            }
            o[9 + r] = a[r * 3] * b[9] + a[r * 3 + 1] * b[10] + a[r * 3 + 2] * b[11] + a[9 + r]
        }
        return o
    }

    private fun rotation(bits: Int, t: DoubleArray) {
        val c0: Int = bits and 3
        val c1: Int = (bits shr 2) and 3
        val c2: Int = 3 - c0 - c1
        if (c0 > 2 || c1 > 2 || c0 == c1 || c2 < 0 || c2 > 2) {
            return
        }
        Arrays.fill(t, 0, 9, 0.0)
        t[c0] = if ((bits and 0x10) != 0) -1.0 else 1.0
        t[3 + c1] = if ((bits and 0x20) != 0) -1.0 else 1.0
        t[6 + c2] = if ((bits and 0x40) != 0) -1.0 else 1.0
    }

    @Throws(ImportException::class)
    private fun dict(b: ByteArray, p: IntArray, end: Int):Map<String, String> {
        if (p[0] > end - 4) throw ImportException("its scene has an incomplete entry")
        val n: Int = int32(b, p[0])
        p[0] = p[0] + 4
        if (n < 0 || n > 256) {
            throw ImportException("its scene has a broken entry")
        }
        val m: HashMap<String, String> = HashMap<String, String>()
        for (i: Int in 0 until n) {
            val k: String = string(b, p, end)
            val v: String = string(b, p, end)
            m.put(k, v)
        }
        return m
    }

    @Throws(ImportException::class)
    private fun string(b: ByteArray, p: IntArray, end: Int):String {
        if (p[0] > end - 4) throw ImportException("its scene has an incomplete entry")
        val n: Int = int32(b, p[0])
        p[0] = p[0] + 4
        if (n < 0 || n > 4096 || p[0].toLong() + n.toLong() > end.toLong()) {
            throw ImportException("its scene has a broken name")
        }
        val s: String = String(b, p[0], n, StandardCharsets.UTF_8)
        p[0] = p[0] + n
        return s
    }

    private fun id(b: ByteArray, at: Int):String {
        return if (at + 4 <= b.size) String(b, at, 4, StandardCharsets.US_ASCII) else ""
    }

    private fun int32(b: ByteArray, at: Int):Int {
        if (at < 0 || at + 4 > b.size) {
            return -1
        }
        return b[at].toInt() and 0xFF or ((b[at + 1].toInt() and 0xFF) shl 8) or ((b[at + 2].toInt() and 0xFF) shl 16) or ((b[at + 3].toInt() and 0xFF) shl 24)
    }

    private fun madeUpPalette():IntArray {
        val p: IntArray = IntArray(256)
        for (i: Int in 0..255) {
            val h: Double = i.toDouble() * 137.508 % 360.0
            val l: Double = 0.45 + 0.35 * (i / 7 % 3).toDouble() / 2.0
            val a: Double = 0.11 * Math.cos(Math.toRadians(h))
            val bb: Double = 0.11 * Math.sin(Math.toRadians(h))
            p[i] = -0x1000000 or PixelPalette.Ramps.fromLab(l, a, bb)
        }
        return p
    }

    @Throws(ImportException::class)
    @JvmStatic fun readBlockbench(json: ByteArray, picked: Map<String, ByteArray>, notes: MutableList<String>):Grid {
        val o: JsonObject = PixelImport.parse(json)
        var resW: Double = 16.0
        var resH: Double = 16.0
        val res: JsonObject? = PixelImport.obj(o, "resolution")
        if (res != null) {
            resW = Math.max(1.0, WeaponDef.num(res, "width", 16.0))
            resH = Math.max(1.0, WeaponDef.num(res, "height", 16.0))
        }
        val textures = ArrayList<Texture?>()
        val byUuid: HashMap<String, Int> = HashMap<String, Int>()
        val tex: JsonArray? = PixelImport.arr(o, "textures")
        if (tex != null) {
            for (te: JsonElement in tex) {
                if (!te.isJsonObject()) {
                    textures.add(null)
                    continue
                }
                val t: JsonObject = te.getAsJsonObject()
                val name: String = WeaponDef.str(t, "name", "texture " + (textures.size + 1)) ?: ("texture " + (textures.size + 1))
                val source: String? = WeaponDef.str(t, "source", null)
                var png: ByteArray? = null
                if (source != null && source.startsWith("data:")) {
                    val comma: Int = source.indexOf(',')
                    if (!source.startsWith("data:image/png;base64,") || comma < 0) {
                        throw ImportException("its texture \"" + name + "\" is not a PNG")
                    }
                    try {
                        png = Base64.getDecoder().decode(source.substring(comma + 1).replace(("\\s").toRegex(), ""))
                    } catch (e: IllegalArgumentException) {
                        throw ImportException("its texture \"" + name + "\" can't be read")
                    }

                } else {
                    png = PixelImport.pickedImage(picked, name, WeaponDef.str(t, "path", null))
                    if (png == null) {
                        throw ImportException("its texture \"" + name + "\" isn't in the file: save the model with its textures embedded (or pick the texture too)")
                    }
                }
                val x: Texture = PixelImport.image(png, name)
                val uw: Double = WeaponDef.num(t, "uv_width", resW)
                val uh: Double = WeaponDef.num(t, "uv_height", resH)
                x.perU = x.w.toDouble() / Math.max(1.0, uw)
                x.perV = x.h.toDouble() / Math.max(1.0, uh)
                textures.add(x)
                val uuid: String? = WeaponDef.str(t, "uuid", null)
                if (uuid == null) continue
                byUuid.put(uuid, textures.size - 1)
            }
        }
        val partOfElement: HashMap<String, String> = HashMap<String, String>()
        val pivots: LinkedHashMap<String, DoubleArray> = LinkedHashMap<String, DoubleArray>()
        val groups: HashMap<String, JsonObject> = HashMap<String, JsonObject>()
        val groupList: JsonArray? = PixelImport.arr(o, "groups")
        if (groupList != null) {
            for (ge: JsonElement in groupList) {
                if (!ge.isJsonObject() || !ge.getAsJsonObject().has("uuid")) continue
                groups.put(ge.getAsJsonObject().get("uuid").getAsString(), ge.getAsJsonObject())
            }
        }
        val outliner = PixelImport.arr(o, "outliner")
        if (outliner != null) {
            for (n: JsonElement in outliner) {
                PixelImport.outline(n, BODY, groups, partOfElement, pivots, 0)
            }
        }
        val elements = PixelImport.arr(o, "elements")
        if (elements == null || elements.size() == 0) {
            throw ImportException("it has no elements")
        }
        if (elements.size() > 4096) {
            throw ImportException("it has " + elements.size() + " elements (at most " + 4096 + ")")
        }
        val cubes: ArrayList<Cube> = ArrayList<Cube>()
        val partIndex: LinkedHashMap<String, Int> = LinkedHashMap<String, Int>()
        partIndex.put(BODY, 0)
        var meshes: Int = 0
        for (ee: JsonElement in elements) {
            if (!ee.isJsonObject()) continue
            val e: JsonObject = ee.getAsJsonObject()
            val type: String = WeaponDef.str(e, "type", "cube") ?: ("cube")
            if ("cube" != type) {
                ++meshes
                continue
            }
            if (e.has("visibility") && e.get("visibility").isJsonPrimitive() && !e.get("visibility").getAsBoolean()) continue
            val c: Cube = Cube()
            PixelImport.vec(e, "from", c.from)
            PixelImport.vec(e, "to", c.to)
            PixelImport.vec(e, "origin", c.origin)
            val inflate: Double = WeaponDef.num(e, "inflate", 0.0)
            for (i: Int in 0..2) {
                val lo: Double = Math.min(c.from[i], c.to[i]) - inflate
                val hi: Double = Math.max(c.from[i], c.to[i]) + inflate
                c.from[i] = lo
                c.to[i] = hi
            }
            val r: DoubleArray = DoubleArray(3)
            if (e.has("rotation") && e.get("rotation").isJsonArray()) {
                PixelImport.vec(e, "rotation", r)
            }
            c.rot = PixelImport.euler(r[0], r[1], r[2])
            val faces: JsonObject? = PixelImport.obj(e, "faces")
            var f: Int = 0
            while (f < 6 && faces != null) {
                val ti: Int
                val fo: JsonObject? = PixelImport.obj(faces, FACES[f])
                if (fo == null || !fo.has("texture") || fo.get("texture").isJsonNull()) {
                    ++f
                    continue
                }
                val te: JsonElement = fo.get("texture")
                ti = if (te.isJsonPrimitive() && te.getAsJsonPrimitive().isNumber()) te.getAsInt() else (if (te.isJsonPrimitive() && te.getAsJsonPrimitive().isString() && byUuid.containsKey(te.getAsString())) byUuid.get(te.getAsString()) as Int else -1)
                if (ti < 0 || ti >= textures.size || textures.get(ti) == null) {
                    ++f
                    continue
                }
                val face: Face = Face()
                face.texture = textures.get(ti)
                face.uv = PixelImport.uv(fo, c, f, 16.0)
                face.rotation = WeaponDef.num(fo, "rotation", 0.0).toInt()
                c.faces[f] = face
                ++f
            }
            val uuid: String? = WeaponDef.str(e, "uuid", null)
            val p: String = if (uuid != null && partOfElement.containsKey(uuid)) partOfElement[uuid] ?: BODY else BODY
            val string: String = p
            if (!partIndex.containsKey(p)) {
                partIndex.put(p, partIndex.size)
            }
            c.part = partIndex.get(p) as Int
            cubes.add(c)
        }
        if (cubes.isEmpty()) {
            throw ImportException(if (meshes > 0) "it is made of meshes, not cubes: export it as OBJ and import that" else "it has no cubes")
        }
        if (meshes > 0) {
            notes.add(meshes.toString() + " mesh element" + (if (meshes == 1) " was" else "s were") + " left out (cubes only: export meshes as OBJ)")
        }
        return PixelImport.voxelize(cubes, textures, ArrayList<String>(partIndex.keys), pivots)
    }

    private fun outline(n: JsonElement, part: String, groups: Map<String, JsonObject>, partOfElement: MutableMap<String, String>, pivots: MutableMap<String, DoubleArray>, depth: Int) {
        if (depth > 64) {
            return
        }
        if (n.isJsonPrimitive()) {
            partOfElement.put(n.getAsString(), part)
            return
        }
        if (!n.isJsonObject()) {
            return
        }
        val g: JsonObject = n.getAsJsonObject()
        val def: JsonObject? = if (g.has("name")) g else (if (g.has("uuid")) groups.get(g.get("uuid").getAsString()) else null)
        var here = part
        val named = def?.let { PixelImport.partName(WeaponDef.str(it,"name",null)) }
        if (def != null && named != null) {
            here = named
            if (!pivots.containsKey(named)) {
                val origin: DoubleArray = DoubleArray(3)
                PixelImport.vec(def, "origin", origin)
                pivots.put(named, origin)
            }
        }
        val kids = PixelImport.arr(g, "children")
        if (kids != null) {
            for (k: JsonElement in kids) {
                PixelImport.outline(k, here, groups, partOfElement, pivots, depth + 1)
            }
        }
    }

    @Throws(ImportException::class)
    @JvmStatic fun readItemModel(json: ByteArray, picked: Map<String, ByteArray>, notes: List<String>):Grid {
        val o: JsonObject = PixelImport.parse(json)
        val tj: JsonObject? = PixelImport.obj(o, "textures")
        val names: HashMap<String, String> = HashMap<String, String>()
        if (tj != null) {
            for (e: Map.Entry<String, JsonElement> in tj.entrySet()) {
                if (!e.value.isJsonPrimitive()) continue
                names.put(e.key, e.value.getAsString())
            }
        }
        val loaded: HashMap<String, Texture> = HashMap<String, Texture>()
        val elements: JsonArray? = PixelImport.arr(o, "elements")
        if (elements == null || elements.size() == 0) {
            val layers: ArrayList<Texture> = ArrayList<Texture>()
            for (i: Int in 0..7) {
                val path: String? = PixelImport.resolve(names, "layer" + i)
                if (path == null) continue
                layers.add(PixelImport.itemTexture(path, picked, loaded))
            }
            if (layers.isEmpty()) {
                throw ImportException("it has no elements and no layer0 texture (a model with a parent other than item/generated needs that parent's elements)")
            }
            val w: Int = (layers.get(0.toInt())).w
            val h: Int = (layers.get(0.toInt())).h
            val g: Grid = Grid(w, h, 1)
            for (t: Texture in layers) {
                for (y: Int in 0 until h) {
                    for (x: Int in 0 until w) {
                        val ty: Int = y * t.h / h
                        val tx: Int = x * t.w / w
                        val c: Int = t.argb[ty * t.w + tx]
                        if (c.ushr(24) < 128) continue
                        g.put(x, h - 1 - y, 0, c, 0)
                    }
                }
            }
            PixelImport.center(g)
            g.oz = -0.5f
            g.unit = 1.0f / w.toFloat()
            return g
        }
        if (elements.size() > 4096) {
            throw ImportException("it has " + elements.size() + " elements (at most " + 4096 + ")")
        }
        val cubes: ArrayList<Cube> = ArrayList<Cube>()
        val all: ArrayList<Texture> = ArrayList<Texture>()
        for (ee: JsonElement in elements) {
            if (!ee.isJsonObject()) continue
            val e: JsonObject = ee.getAsJsonObject()
            val c: Cube = Cube()
            PixelImport.vec(e, "from", c.from)
            PixelImport.vec(e, "to", c.to)
            for (i: Int in 0..2) {
                val lo: Double = Math.min(c.from[i], c.to[i])
                val hi: Double = Math.max(c.from[i], c.to[i])
                c.from[i] = lo
                c.to[i] = hi
            }
            val r: JsonObject? = PixelImport.obj(e, "rotation")
            if (r != null) {
                PixelImport.vec(r, "origin", c.origin)
                val angle: Double = WeaponDef.num(r, "angle", 0.0)
                val axis: String = WeaponDef.str(r, "axis", "y") ?: ("y")
                c.rot = PixelImport.euler(if ("x" == axis) angle else 0.0, if ("y" == axis) angle else 0.0, if ("z" == axis) angle else 0.0)
            }
            val faces: JsonObject? = PixelImport.obj(e, "faces")
            var f: Int = 0
            while (f < 6 && faces != null) {
                val fo: JsonObject? = PixelImport.obj(faces, FACES[f])
                if (fo == null) {
                    ++f
                    continue
                }
                val ref: String? = WeaponDef.str(fo, "texture", null)
                val path: String? = if (ref == null) null else (if (ref.startsWith("#")) PixelImport.resolve(names, ref.substring(1)) else ref)
                if (path == null) {
                    ++f
                    continue
                }
                val t: Texture = PixelImport.itemTexture(path, picked, loaded)
                if (!all.contains(t)) {
                    all.add(t)
                }
                t.perU = t.w.toDouble() / 16.0
                t.perV = t.h.toDouble() / 16.0
                val face: Face = Face()
                face.texture = t
                face.uv = PixelImport.uv(fo, c, f, 16.0)
                face.rotation = WeaponDef.num(fo, "rotation", 0.0).toInt()
                c.faces[f] = face
                ++f
            }
            cubes.add(c)
        }
        if (cubes.isEmpty()) {
            throw ImportException("it has no elements")
        }
        return PixelImport.voxelize(cubes, all, listOf<String>(BODY), LinkedHashMap<String, DoubleArray>())
    }

    private fun resolve(names: Map<String, String>, key: String):String? {
        var v: String? = names.get(key)
        var i: Int = 0
        while (v != null && v.startsWith("#") && i < 16) {
            v = names.get(v.substring(1))
            ++i
        }
        return if (v != null && v.startsWith("#")) null else v
    }

    @Throws(ImportException::class)
    private fun itemTexture(path: String, picked: Map<String, ByteArray>, loaded: MutableMap<String, Texture>):Texture {
        var t: Texture? = loaded.get(path)
        if (t != null) {
            return t
        }
        val base = path.substringAfterLast('/').substringAfterLast(':')
        val png = PixelImport.pickedImage(picked, base, null)
        if (png == null) {
            throw ImportException("pick its texture too: " + base + ".png")
        }
        t = PixelImport.image(png, base + ".png")
        loaded.put(path, t)
        return t
    }

    private fun pickedImage(picked: Map<String, ByteArray>, name: String, path: String?):ByteArray? {
        val tries: ArrayList<String> = ArrayList<String>()
        for (s: String? in arrayOf(name, path)) {
            if (s == null) continue
            var f: String = s.replace('\\', '/')
            f = f.substring(f.lastIndexOf('/') + 1).lowercase(Locale.ROOT)
            tries.add(f)
            tries.add(if (f.endsWith(".png")) f else f + ".png")
        }
        for (entry: Map.Entry<*, *> in picked.entries) {
            if (!tries.contains((entry.key as String).lowercase(Locale.ROOT))) continue
            return entry.value as ByteArray
        }
        return null
    }

    private fun uv(face: JsonObject?, c: Cube, f: Int, size: Double):DoubleArray {
        val uv: DoubleArray = DoubleArray(4)
        val e: JsonElement? = face!!.get("uv")
        if (e != null && e.isJsonArray() && e.getAsJsonArray().size() >= 4) {
            for (i: Int in 0..3) {
                uv[i] = e.getAsJsonArray().get(i).getAsDouble()
            }
            return uv
        }
        val a: DoubleArray = c.from
        val b: DoubleArray = c.to
        when (f) {
            0 -> {
                return doubleArrayOf(size - b[0], size - b[1], size - a[0], size - a[1])
            }
            1 -> {
                return doubleArrayOf(size - b[2], size - b[1], size - a[2], size - a[1])
            }
            2 -> {
                return doubleArrayOf(a[0], size - b[1], b[0], size - a[1])
            }
            3 -> {
                return doubleArrayOf(a[2], size - b[1], b[2], size - a[1])
            }
            4 -> {
                return doubleArrayOf(a[0], a[2], b[0], b[2])
            }
        }
        return doubleArrayOf(a[0], size - b[2], b[0], size - a[2])
    }

    @Throws(ImportException::class)
    private fun voxelize(cubes: List<Cube>, textures: List<Texture?>, partNames: List<String>, pivots: Map<String, DoubleArray>):Grid {
        var k: Int = 1
        for (t: Texture? in textures) {
            if (t == null) continue
            k = Math.max(k, Math.round(Math.max(t.perU, t.perV)).toInt())
        }
        k = Math.max(1, Math.min(4, k))
        val lo: DoubleArray = doubleArrayOf(1.0E9, 1.0E9, 1.0E9)
        val hi: DoubleArray = doubleArrayOf(-1.0E9, -1.0E9, -1.0E9)
        for (c: Cube in cubes) {
            for (corner: Int in 0..7) {
                val p: Any = doubleArrayOf(if ((corner and 1) == 0) c.from[0] else c.to[0], if ((corner and 2) == 0) c.from[1] else c.to[1], if ((corner and 4) == 0) c.from[2] else c.to[2])
                val w: DoubleArray = PixelImport.toModel(c, p as DoubleArray)
                for (i: Int in 0..2) {
                    lo[i] = Math.min(lo[i], w[i])
                    hi[i] = Math.max(hi[i], w[i])
                }
            }
        }
        while (k < 4 && !PixelImport.onGrid(cubes, lo, k) && (hi[0] - lo[0]) * k.toDouble() * 2.0 <= 256.0 && (hi[1] - lo[1]) * k.toDouble() * 2.0 <= 256.0 && (hi[2] - lo[2]) * k.toDouble() * 2.0 <= 256.0) {
            k *= 2
        }
        val base: DoubleArray = DoubleArray(3)
        val n: IntArray = IntArray(3)
        for (i: Int in 0..2) {
            base[i] = PixelImport.gridStart(lo[i], k)
            n[i] = Math.max(1, Math.ceil(hi[i] * k.toDouble() - base[i] - 1.0E-6).toInt())
        }
        val g: Grid = Grid(n[0], n[1], n[2])
        for (p: String in partNames) {
            g.partOf(p)
        }
        val probes = Array(9) { DoubleArray(3) }
        probes[0] = doubleArrayOf(0.5, 0.5, 0.5)
        for (s: Int in 0..7) {
            probes[1 + s] = doubleArrayOf(if ((s and 1) == 0) 0.2 else 0.8, if ((s and 2) == 0) 0.2 else 0.8, if ((s and 4) == 0) 0.2 else 0.8)
        }
        for (cube: Cube in cubes) {
            val a: IntArray = IntArray(3)
            val b: IntArray = IntArray(3)
            val clo: DoubleArray = doubleArrayOf(1.0E9, 1.0E9, 1.0E9)
            val chi: DoubleArray = doubleArrayOf(-1.0E9, -1.0E9, -1.0E9)
            for (corner: Int in 0..7) {
                val p: DoubleArray = doubleArrayOf(if ((corner and 1) == 0) cube.from[0] else cube.to[0], if ((corner and 2) == 0) cube.from[1] else cube.to[1], if ((corner and 4) == 0) cube.from[2] else cube.to[2])
                val w: DoubleArray = PixelImport.toModel(cube, p)
                for (i: Int in 0..2) {
                    clo[i] = Math.min(clo[i], w[i])
                    chi[i] = Math.max(chi[i], w[i])
                }
            }
            for (i: Int in 0..2) {
                a[i] = Math.max(0, Math.floor(clo[i] * k.toDouble() - base[i] + 1.0E-6).toInt())
                b[i] = Math.min(n[i] - 1, Math.ceil(chi[i] * k.toDouble() - base[i] - 1.0E-6).toInt() - 1)
            }
            val part: Int = g.partOf(partNames.get(Math.min(cube.part, partNames.size - 1)))
            val q: DoubleArray = DoubleArray(3)
            for (z: Int in a[2]..b[2]) {
                for (y: Int in a[1]..b[1]) {
                    block14@ for (x: Int in a[0]..b[0]) {
                        for (pr: DoubleArray in probes) {
                            val p: DoubleArray = doubleArrayOf((base[0] + x.toDouble() + pr[0]) / k.toDouble(), (base[1] + y.toDouble() + pr[1]) / k.toDouble(), (base[2] + z.toDouble() + pr[2]) / k.toDouble())
                            PixelImport.toLocal(cube, p, q)
                            if (q[0] < cube.from[0] || q[0] >= cube.to[0] || q[1] < cube.from[1] || q[1] >= cube.to[1] || q[2] < cube.from[2] || q[2] >= cube.to[2]) continue
                            val color: Int = PixelImport.texel(cube, q)
                            if (color == 0) continue@block14
                            g.put(x, y, z, color, part)
                            continue@block14
                        }
                    }
                }
            }
        }
        if (g.count() == 0) {
            throw ImportException("none of its faces has a texture to color it")
        }
        g.ox = base[0].toFloat()
        g.oy = base[1].toFloat()
        g.oz = base[2].toFloat()
        g.unit = 1.0f / (16.0f * k.toFloat())
        for (entry: Map.Entry<*, *> in pivots.entries) {
            val p: DoubleArray = entry.value as DoubleArray
            g.pivots.put(entry.key as String, floatArrayOf((p[0] * k.toDouble()).toFloat(), (p[1] * k.toDouble()).toFloat(), (p[2] * k.toDouble()).toFloat()))
        }
        return g
    }

    private fun gridStart(lo: Double, k: Int):Double {
        return Math.round(lo * k.toDouble() * 2.0).toDouble() / 2.0
    }

    private fun onGrid(cubes: List<Cube>, lo: DoubleArray, k: Int):Boolean {
        for (c: Cube in cubes) {
            var square: Boolean = true
            for (r: Double in c.rot) {
                square = square and (Math.abs(r) < 1.0E-6 || Math.abs(Math.abs(r) - 1.0) < 1.0E-6)
            }
            if (!square) continue
            val a: DoubleArray = PixelImport.toModel(c, c.from)
            val b: DoubleArray = PixelImport.toModel(c, c.to)
            for (i: Int in 0..2) {
                val base: Double = PixelImport.gridStart(lo[i], k)
                for (v: Double in doubleArrayOf(a[i], b[i])) {
                    val at: Double = v * k.toDouble() - base
                    if (!(Math.abs(at - Math.round(at).toDouble()) > 0.001)) continue
                    return false
                }
            }
        }
        return true
    }

    private fun texel(c: Cube, q: DoubleArray):Int {
        var t: Double
        var s: Double
        val d: DoubleArray = doubleArrayOf(q[2] - c.from[2], c.to[0] - q[0], c.to[2] - q[2], q[0] - c.from[0], c.to[1] - q[1], q[1] - c.from[1])
        var best: Int = -1
        for (f: Int in 0..5) {
            if (c.faces[f] == null || best >= 0 && !(d[f] < d[best])) continue
            best = f
        }
        if (best < 0) {
            return 0
        }
        val w: Double = Math.max(1.0E-9, c.to[0] - c.from[0])
        val h: Double = Math.max(1.0E-9, c.to[1] - c.from[1])
        val dz: Double = Math.max(1.0E-9, c.to[2] - c.from[2])
        when (best) {
            0 -> {
                s = (c.to[0] - q[0]) / w
                t = (c.to[1] - q[1]) / h
            }
            1 -> {
                s = (c.to[2] - q[2]) / dz
                t = (c.to[1] - q[1]) / h
            }
            2 -> {
                s = (q[0] - c.from[0]) / w
                t = (c.to[1] - q[1]) / h
            }
            3 -> {
                s = (q[2] - c.from[2]) / dz
                t = (c.to[1] - q[1]) / h
            }
            4 -> {
                s = (q[0] - c.from[0]) / w
                t = (q[2] - c.from[2]) / dz
            }
            else -> {
                s = (q[0] - c.from[0]) / w
                t = (c.to[2] - q[2]) / dz
            }
        }
        val face = c.faces[best] ?: return 0
        s = Math.max(1.0E-4, Math.min(0.9999, s))
        t = Math.max(1.0E-4, Math.min(0.9999, t))
        var r: Int = (face.rotation % 360 + 360) % 360
        while (r >= 90) {
            val ns: Double = t
            val nt: Double = 1.0 - s
            s = ns
            t = nt
            r -= 90
        }
        val u: Double = face.uv!![0] + s * (face.uv!![2] - face.uv!![0])
        val v: Double = face.uv!![1] + t * (face.uv!![3] - face.uv!![1])
        val tx: Texture? = face.texture
        var px: Int = Math.floor(u * tx!!.perU).toInt()
        var py: Int = Math.floor(v * tx.perV).toInt()
        px = Math.max(0, Math.min(tx.w - 1, px))
        py = Math.max(0, Math.min(tx.h - 1, py))
        val color: Int = tx.argb[py * tx.w + px]
        return if (color.ushr(24) < 128) 0 else color
    }

    private fun toModel(c: Cube, p: DoubleArray):DoubleArray {
        val x: Double = p[0] - c.origin[0]
        val y: Double = p[1] - c.origin[1]
        val z: Double = p[2] - c.origin[2]
        val r: DoubleArray = c.rot
        return doubleArrayOf(r[0] * x + r[1] * y + r[2] * z + c.origin[0], r[3] * x + r[4] * y + r[5] * z + c.origin[1], r[6] * x + r[7] * y + r[8] * z + c.origin[2])
    }

    private fun toLocal(c: Cube, p: DoubleArray, out: DoubleArray) {
        val x: Double = p[0] - c.origin[0]
        val y: Double = p[1] - c.origin[1]
        val z: Double = p[2] - c.origin[2]
        val r: DoubleArray = c.rot
        out[0] = r[0] * x + r[3] * y + r[6] * z + c.origin[0]
        out[1] = r[1] * x + r[4] * y + r[7] * z + c.origin[1]
        out[2] = r[2] * x + r[5] * y + r[8] * z + c.origin[2]
    }

    private fun euler(xd: Double, yd: Double, zd: Double):DoubleArray {
        val x: Double = Math.toRadians(xd)
        val y: Double = Math.toRadians(yd)
        val z: Double = Math.toRadians(zd)
        val cx: Double = Math.cos(x)
        val sx: Double = Math.sin(x)
        val cy: Double = Math.cos(y)
        val sy: Double = Math.sin(y)
        val cz: Double = Math.cos(z)
        val sz: Double = Math.sin(z)
        val rx: DoubleArray = doubleArrayOf(1.0, 0.0, 0.0, 0.0, cx, -sx, 0.0, sx, cx)
        val ry: DoubleArray = doubleArrayOf(cy, 0.0, sy, 0.0, 1.0, 0.0, -sy, 0.0, cy)
        val rz: DoubleArray = doubleArrayOf(cz, -sz, 0.0, sz, cz, 0.0, 0.0, 0.0, 1.0)
        return PixelImport.mul3(rz, PixelImport.mul3(ry, rx))
    }

    private fun mul3(a: DoubleArray, b: DoubleArray):DoubleArray {
        val o: DoubleArray = DoubleArray(9)
        for (r: Int in 0..2) {
            for (c: Int in 0..2) {
                o[r * 3 + c] = a[r * 3] * b[c] + a[r * 3 + 1] * b[3 + c] + a[r * 3 + 2] * b[6 + c]
            }
        }
        return o
    }

    @Throws(ImportException::class)
    @JvmStatic fun image(png: ByteArray, name: String):Texture {
        val img: BufferedImage?
        if (png.size < 33 || (png[0].toInt() and 0xFF) != 137 || png[1].toInt() != 80 || png[2].toInt() != 78 || png[3].toInt() != 71) {
            throw ImportException("the texture \"" + name + "\" is not a PNG image")
        }
        val w: Int = ((png[16].toInt() and 0xFF) shl 24) or ((png[17].toInt() and 0xFF) shl 16) or ((png[18].toInt() and 0xFF) shl 8) or (png[19].toInt() and 0xFF)
        val h: Int = ((png[20].toInt() and 0xFF) shl 24) or ((png[21].toInt() and 0xFF) shl 16) or ((png[22].toInt() and 0xFF) shl 8) or (png[23].toInt() and 0xFF)
        if (w <= 0 || h <= 0 || w > 1024 || h > 1024) {
            throw ImportException("the texture \"" + name + "\" is " + w + " x " + h + " pixels (at most " + 1024 + " on a side)")
        }
        try {
            img = MemoryCacheImageInputStream(ByteArrayInputStream(png)).use { input ->
                val readers = ImageIO.getImageReadersByFormatName("png")
                if (!readers.hasNext()) throw IOException("PNG decoder unavailable")
                val reader = readers.next()
                try {
                    reader.setInput(input, true, true)
                    if (reader.getWidth(0) != w || reader.getHeight(0) != h) throw IOException("PNG dimensions changed")
                    reader.read(0)
                } finally {
                    reader.dispose()
                }
            }
        } catch (e: IOException) {
            throw ImportException("the texture \"" + name + "\" can't be read")
        } catch (e: RuntimeException) {
            throw ImportException("the texture \"" + name + "\" can't be read")
        }

        if (img == null || img.getWidth() != w || img.getHeight() != h) {
            throw ImportException("the texture \"" + name + "\" can't be read")
        }
        val argb: IntArray = img.getRGB(0, 0, w, h, null, 0, w)
        return Texture(argb, w, h)
    }

    @Throws(ImportException::class)
    private fun parse(json: ByteArray):JsonObject {
        try {
            val e: JsonElement = JsonParser().parse(String(json, StandardCharsets.UTF_8))
            if (!e.isJsonObject()) {
                throw ImportException("it is not a JSON object")
            }
            return e.getAsJsonObject()
        } catch (e: RuntimeException) {
            throw ImportException("it is not valid JSON")
        }

    }

    private fun obj(o: JsonObject?, key: String):JsonObject? {
        val e: JsonElement? = o!!.get(key)
        return if (e != null && e.isJsonObject()) e.getAsJsonObject() else null
    }

    private fun arr(o: JsonObject, key: String):JsonArray? {
        val e: JsonElement? = o.get(key)
        return if (e != null && e.isJsonArray()) e.getAsJsonArray() else null
    }

    private fun vec(o: JsonObject?, key: String, out: DoubleArray) {
        val e: JsonElement? = o!!.get(key)
        if (e != null && e.isJsonArray()) {
            val a: JsonArray = e.getAsJsonArray()
            var i: Int = 0
            while (i < 3 && i < a.size()) {
                try {
                    val v: Double = a.get(i).getAsDouble()
                    out[i] = if (java.lang.Double.isNaN(v) || java.lang.Double.isInfinite(v)) 0.0 else Math.max(-4096.0, Math.min(4096.0, v))
                    ++i
                    continue
                } catch (ex: RuntimeException) {
                    out[i] = 0.0
                }

                ++i
            }
        }
    }

    @JvmStatic
    fun center(g: Grid) {
        g.ox = (-g.nx / 2).toFloat()
        g.oy = 0f
        g.oz = (-g.nz / 2).toFloat()
    }

    @JvmStatic
    fun handleLine(g: Grid): FloatArray {
        val diag = Math.sqrt(0.5)
        val dirs = arrayOf(
            doubleArrayOf(1.0, 0.0, 0.0), doubleArrayOf(0.0, 1.0, 0.0), doubleArrayOf(0.0, 0.0, 1.0),
            doubleArrayOf(diag, diag, 0.0), doubleArrayOf(-diag, diag, 0.0)
        )
        val lo = DoubleArray(5) { 1.0e9 }
        val hi = DoubleArray(5) { -1.0e9 }
        val handle = g.parts.indexOf("handle")
        val all = DoubleArray(3)
        val held = DoubleArray(3)
        var count = 0
        var heldCount = 0
        val p = DoubleArray(3)
        fun position(x: Int, y: Int, z: Int) {
            p[0] = (x.toFloat() + g.ox).toDouble() + 0.5
            p[1] = (y.toFloat() + g.oy).toDouble() + 0.5
            p[2] = (z.toFloat() + g.oz).toDouble() + 0.5
        }
        for (z in 0 until g.nz) for (y in 0 until g.ny) for (x in 0 until g.nx) {
            val i = g.index(x, y, z)
            if (g.color[i] == 0) continue
            position(x, y, z)
            for (d in dirs.indices) {
                val s = p[0] * dirs[d][0] + p[1] * dirs[d][1] + p[2] * dirs[d][2]
                lo[d] = Math.min(lo[d], s)
                hi[d] = Math.max(hi[d], s)
            }
            for (k in 0..2) all[k] += p[k]
            count++
            if (handle < 0 || g.part[i].toInt() != handle) continue
            for (k in 0..2) held[k] += p[k]
            heldCount++
        }
        var best = 1
        for (d in 0..2) {
            if (hi[d] - lo[d] > hi[best] - lo[best] + 1e-9) best = d
        }
        for (d in 3..4) {
            val span = hi[d] - lo[d]
            if (span > 1.15 * Math.max(hi[0] - lo[0], hi[1] - lo[1]) &&
                span > hi[2] - lo[2] && span > hi[best] - lo[best]) {
                best = d
            }
        }
        val dir = dirs[best].clone()
        val at = DoubleArray(3)
        if (heldCount > 0) {
            var toRest = 0.0
            for (k in 0..2) {
                at[k] = held[k] / heldCount.toDouble()
                toRest += (all[k] / count.toDouble() - at[k]) * dir[k]
            }
            if (toRest < 0.0) for (k in 0..2) dir[k] = -dir[k]
        } else {
            val span = hi[best] - lo[best]
            val from = lo[best] + 0.06 * span - 0.5
            val to = lo[best] + 0.18 * span + 0.5
            val sum = DoubleArray(3)
            var n = 0
            for (z in 0 until g.nz) for (y in 0 until g.ny) for (x in 0 until g.nx) {
                if (g.color[g.index(x, y, z)] == 0) continue
                position(x, y, z)
                val s = p[0] * dir[0] + p[1] * dir[1] + p[2] * dir[2]
                if (!(s >= from && s <= to)) continue
                for (k in 0..2) sum[k] += p[k]
                n++
            }
            for (k in 0..2) at[k] = if (n > 0) sum[k] / n.toDouble() else all[k] / count.toDouble()
            val s = at[0] * dir[0] + at[1] * dir[1] + at[2] * dir[2]
            val want = lo[best] + 0.12 * span
            for (k in 0..2) at[k] += (want - s) * dir[k]
        }
        val u = g.unit
        return floatArrayOf(at[0].toFloat() * u, at[1].toFloat() * u, at[2].toFloat() * u,
            dir[0].toFloat(), dir[1].toFloat(), dir[2].toFloat())
    }

    @JvmStatic
    @Throws(ImportException::class)
    fun voxelizeObj(m: ObjModel, tex: IntArray?, tw: Int, th: Int, voxel: Float): Grid {
        if (!(voxel > 1.0e-6f)) throw ImportException("its size is too small to make pixels of")
        val base = IntArray(3)
        val n = IntArray(3)
        for (i in 0..2) {
            base[i] = Math.floor((m.min[i] / voxel).toDouble()).toInt()
            n[i] = Math.floor((m.max[i] / voxel).toDouble()).toInt() - base[i] + 1
        }
        if (n.any { it > 256 }) {
            throw ImportException("at its size it would be " + n[0] + " x " + n[1] + " x " + n[2] +
                " pixels (at most 256 on a side): make it smaller under Grip Setup")
        }
        val g = Grid(n[0], n[1], n[2])
        val a = FloatArray(8)
        val b = FloatArray(8)
        val c = FloatArray(8)
        for (part in m.parts.values) {
            val pi = partName(part.name)?.let { g.partOf(it) } ?: 0
            val d = part.data
            var t = 0
            while (t + 24 <= part.floats) {
                System.arraycopy(d, t, a, 0, 8)
                System.arraycopy(d, t + 8, b, 0, 8)
                System.arraycopy(d, t + 16, c, 0, 8)
                val edge = Math.max(len(a, b), Math.max(len(b, c), len(c, a)))
                val steps = Math.max(1, Math.min(1024, Math.ceil(edge / (voxel.toDouble() * 0.5)).toInt()))
                for (i in 0..steps) for (j in 0..(steps - i)) {
                    val u = i.toFloat() / steps.toFloat()
                    val v = j.toFloat() / steps.toFloat()
                    val w = 1.0f - u - v
                    val x = w * a[0] + u * b[0] + v * c[0]
                    val y = w * a[1] + u * b[1] + v * c[1]
                    val z = w * a[2] + u * b[2] + v * c[2]
                    val vx = Math.floor((x / voxel).toDouble()).toInt() - base[0]
                    val vy = Math.floor((y / voxel).toDouble()).toInt() - base[1]
                    val vz = Math.floor((z / voxel).toDouble()).toInt() - base[2]
                    if (g.at(vx, vy, vz) != 0) continue
                    val color = if (tex == null) -4934476 else {
                        var s = w * a[6] + u * b[6] + v * c[6]
                        var tt = w * a[7] + u * b[7] + v * c[7]
                        s -= Math.floor(s.toDouble()).toFloat()
                        tt -= Math.floor(tt.toDouble()).toFloat()
                        tex[Math.min(th - 1, (tt * th.toFloat()).toInt()) * tw +
                            Math.min(tw - 1, (s * tw.toFloat()).toInt())]
                    }
                    if (color.ushr(24) < 128) continue
                    g.put(vx, vy, vz, color, pi)
                }
                t += 24
            }
        }
        if (g.count() == 0) throw ImportException("it has no faces to make pixels of")
        g.ox = base[0].toFloat()
        g.oy = base[1].toFloat()
        g.oz = base[2].toFloat()
        g.unit = voxel
        return g
    }

    private fun len(p: FloatArray, q: FloatArray): Double {
        val x = (p[0] - q[0]).toDouble()
        val y = (p[1] - q[1]).toDouble()
        val z = (p[2] - q[2]).toDouble()
        return Math.sqrt(x * x + y * y + z * z)
    }

    private const val MAX_MANIFEST = 2097152L
    private const val MAX_TEXTURE_FILE = 4194304L
    private const val MAX_PICKED_TEXTURES = 128
    private const val MAX_PICKED_BYTES = 33554432L
    private val SOURCE_KINDS = listOf("bbmodel", "json", "vox")

    @JvmStatic
    @Throws(IOException::class, ImportException::class)
    fun pixelateObj(dir: File): Boolean {
        if (!LocalModelFiles.hasFile(dir, "model.obj") || SOURCE_KINDS.any { LocalModelFiles.hasFile(dir, "pixel.$it") }) return false
        val element = LocalModelFiles.openManifest(dir)?.bufferedReader(Charsets.UTF_8)?.use { JsonParser().parse(it) } ?: return false
        if (!element.isJsonObject) return false
        val manifest = element.asJsonObject
        val scale = obj(manifest, "firstPerson")?.let { WeaponDef.num(it, "scale", 1.0) } ?: 1.0
        val voxel = (0.03125 / Math.max(1.0E-4, scale)).toFloat()
        val texName = obj(manifest, "textures")?.let { WeaponDef.str(it, "albedo", null) }
        ?.takeIf { LocalModelFiles.hasFile(dir, it) }
        val sig = signature(File(dir, "model.obj")) + (if (texName == null) "" else " " + signature(File(dir, texName))) +
        String.format(Locale.ROOT, " voxel %.6f", voxel)
        if (hasCurrentPixels(dir, sig)) return false
        val model = LocalModelFiles.open(dir, "model.obj")?.use { ObjModel.read(it, 150000) } ?: return false
        val tex = if (texName == null) null else {
            try {
                val bytes = LocalModelFiles.readTexture(dir, texName)
                bytes?.let { ImageLoader.decodeBytes(it, texName, 4096, false) }
            } catch (e: ImageLoader.LoadException) {
                throw ImportException("its texture can't be read (" + e.message + ")")
            }
        }
        write(voxelizeObj(model, tex?.argb, tex?.width ?: 0, tex?.height ?: 0, voxel), dir, voxel, AUTO_COLORS, sig)
        return true
    }

    private fun realDirectory(dir: File): Path = LocalModelFiles.checkedModelDirectory(dir)
        ?: throw IOException("not a local model directory")

    private fun listFiles(folder: Path): List<Path> =
    Files.newDirectoryStream(realDirectory(folder.toFile())).use { it.toList() }

    private fun hasCurrentPixels(dir: File, sig: String): Boolean {
        val output = realDirectory(dir).resolve("pixel")
        if (!Files.exists(output, NOFOLLOW_LINKS)) return false
        if (!Files.isDirectory(output, NOFOLLOW_LINKS) || output.toRealPath() != output) {
            throw ImportException("its pixel directory is not a local folder")
        }
        val manifest = output.resolve("pixel.json")
        if (!Files.exists(manifest, NOFOLLOW_LINKS)) return false
        val made = madeFrom(manifest.toFile())
        return made == null || made == sig
    }

    private fun readLocal(dir: File, name: String, max: Long): ByteArray? {
        val input = LocalModelFiles.open(dir, name) ?: return null
        return input.use {
            val bytes = ByteArrayOutputStream()
            val buffer = ByteArray(8192)
            var total = 0L
            while (true) {
                val n = input.read(buffer)
                if (n < 0) break
                total += n
                if (total > max) throw IOException("model asset exceeds the " + max / 1024 + " KiB limit")
                bytes.write(buffer, 0, n)
            }
            bytes.toByteArray()
        }
    }

    private fun readPixelManifest(pixelJson: File): JsonObject? {
        if (pixelJson.name != "pixel.json") return null
        val root = pixelJson.absoluteFile.parentFile ?: return null
        if (root.name !in setOf("pixel", "pixel.new")) return null
        val bytes = readLocal(root, "pixel.json", MAX_MANIFEST) ?: return null
        val element = JsonParser().parse(String(bytes, Charsets.UTF_8))
        return element.takeIf { it.isJsonObject }?.asJsonObject
    }

    private fun writeNew(folder: Path, name: String, open: (OutputStream) -> Unit) {
        if (name.isEmpty() || name.contains('/') || name.contains('\\') || name.contains(':') || name == "." || name == "..") {
            throw IOException("invalid generated asset name")
        }
        val path = realDirectory(folder.toFile()).resolve(name)
        Files.newOutputStream(path, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE, NOFOLLOW_LINKS).use(open)
    }

    private fun generatedInventory(folder: Path): List<String> {
        val items = listFiles(folder)
        if (items.isEmpty()) return emptyList()
        val manifest = try {
            readPixelManifest(folder.resolve("pixel.json").toFile())
        } catch (e: IOException) {
            null
        } catch (e: RuntimeException) {
            null
        }
        if (manifest == null || !manifest.has(MADE_FROM)) {
            throw ImportException("its folder already has pixel files of its own (pixel/pixel.json): those are kept")
        }
        val allowed = hashSetOf("pixel.json", "icon.png", "icon16.png")
        val layers = manifest.get("layers")?.takeIf { it.isJsonArray }?.asJsonArray
        if (layers != null) for (layer in layers) {
            val sprite = layer.takeIf { it.isJsonObject }?.asJsonObject?.get("sprite")
            ?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isString }?.asString ?: continue
            if (sprite.matches(Regex("[\\p{L}\\p{N}_-]+_[0-9]{3}\\.png"))) allowed.add(sprite)
        }
        val found = items.map { path ->
            val name = path.fileName.toString()
            if (name !in allowed || !Files.isRegularFile(path, NOFOLLOW_LINKS) || path.toRealPath() != path) {
                throw ImportException("its folder already has pixel files of its own (pixel/pixel.json): those are kept")
            }
            name
        }
        return found
    }

    /** Delete only files recorded as ours; spare unusual files or directories even when cleaning up. */
    private fun cleanDirectory(folder: Path, names: Collection<String>) {
        if (!Files.exists(folder, NOFOLLOW_LINKS)) return
        val plain = realDirectory(folder.toFile())
        for (name in names) {
            val file = plain.resolve(name)
            if (file.parent != plain || !Files.exists(file, NOFOLLOW_LINKS)) continue
            if (Files.isRegularFile(file, NOFOLLOW_LINKS) && file.toRealPath() == file) {
                Files.deleteIfExists(file)
            }
        }
        Files.deleteIfExists(plain)
    }

    private fun publishPixels(parent: Path, staging: Path) {
        val current = realDirectory(parent.toFile()).resolve("pixel")
        if (!Files.exists(current, NOFOLLOW_LINKS)) {
            Files.move(staging, current, StandardCopyOption.ATOMIC_MOVE)
            return
        }
        val names = generatedInventory(current)
        val backup = Files.createTempDirectory(parent, ".pixel-backup-")
        val saved = backup.resolve("pixel")
        try {
            Files.move(current, saved, StandardCopyOption.ATOMIC_MOVE)
            try {
                Files.move(staging, current, StandardCopyOption.ATOMIC_MOVE)
            } catch (e: IOException) {
                try {
                    if (!Files.exists(current, NOFOLLOW_LINKS)) Files.move(saved, current, StandardCopyOption.ATOMIC_MOVE)
                } catch (restore: IOException) {
                    e.addSuppressed(restore)
                }
                throw e
            }
            try {
                cleanDirectory(saved, names)
            } catch (_: IOException) {
                // Old files may still be open in a renderer. Keep the backup if it cannot be cleaned.
            }
        } finally {
            if (!Files.exists(saved, NOFOLLOW_LINKS)) Files.deleteIfExists(backup)
        }
    }

    @JvmStatic
    @Synchronized
    @Throws(IOException::class, ImportException::class)
    fun write(g: Grid, dir: File, pixel: Float, maxColors: Int, madeFrom: String): FloatArray {
        val parent = realDirectory(dir)
        val energy = g.parts.indexOf("energy")
        fun key(i: Int) = (g.color[i] and 0xFFFFFF) or (if (energy >= 0 && g.part[i].toInt() == energy) 0x1000000 else 0)
        val counts = LinkedHashMap<Int, IntArray>()
        for (i in g.color.indices) if (g.color[i] != 0) counts.getOrPut(key(i)) { IntArray(1) }[0]++
        if (counts.isEmpty()) throw ImportException("it has no voxels to draw")

        var slotOf: Map<Int, Int>? = null
        var ramps = ArrayList<IntArray>()
        var glows = ArrayList<Boolean>()
        for (limit in minOf(maxColors, MAX_COLORS) downTo 8 step 8) {
            val colors = quantize(counts, limit)
            ramps = ArrayList()
            glows = ArrayList()
            slotOf = ramps(colors, ramps, glows)
            if (slotOf != null) break
        }
        val slotsByColor = slotOf ?: throw ImportException("its colors could not be laid out in ramps")
        val previewPalette = IntArray(256)
        for (f in ramps.indices) for (s in 0 until 5) {
            previewPalette[PixelModel.slot(PixelModel.MATERIAL_NAMES.size + f, s)] = ramps[f][s]
        }
        val json = JsonObject().apply {
            addProperty("pixel", pixel)
            addProperty(MADE_FROM, madeFrom)
        }
        val fixed = JsonArray()
        for (f in ramps.indices) {
            val fo = JsonObject().apply {
                addProperty("name", "color " + (f + 1))
                addProperty("color", hex(ramps[f][2]))
            }
            val shades = JsonArray()
            val slots = JsonArray()
            for (s in 0 until 5) {
                shades.add(JsonPrimitive(hex(ramps[f][s])))
                slots.add(JsonPrimitive(PixelModel.slot(PixelModel.MATERIAL_NAMES.size + f, s)))
            }
            fo.add("shades", shades)
            fo.add("slots", slots)
            if (glows[f]) fo.addProperty("glow", true)
            fixed.add(fo)
        }
        json.add("fixed", fixed)
        val staging = Files.createTempDirectory(parent, ".pixel-stage-")
        val names = LinkedHashSet<String>()
        try {
            val layers = JsonArray()
            for (p in g.parts.indices) for (z in 0 until g.nz) {
                var x0 = g.nx
                var x1 = -1
                var y0 = g.ny
                var y1 = -1
                for (y in 0 until g.ny) for (x in 0 until g.nx) {
                    val i = g.index(x, y, z)
                    if (g.color[i] == 0 || g.part[i].toInt() != p) continue
                    x0 = minOf(x0, x)
                    x1 = maxOf(x1, x)
                    y0 = minOf(y0, y)
                    y1 = maxOf(y1, y)
                }
                if (x1 < 0) continue
                val w = x1 - x0 + 1
                val h = y1 - y0 + 1
                val slots = ByteArray(w * h)
                for (r in 0 until h) for (c in 0 until w) {
                    val i = g.index(x0 + c, y1 - r, z)
                    if (g.color[i] == 0 || g.part[i].toInt() != p) continue
                    slots[r * w + c] = slotsByColor.getValue(key(i)).toByte()
                }
                val name = String.format(Locale.ROOT, "%s_%03d.png", g.parts[p].replace(' ', '_'), z)
                names.add(name)
                writeIndexed(staging, name, slots, w, h, previewPalette)
                layers.add(JsonObject().apply {
                        addProperty("part", g.parts[p])
                        addProperty("sprite", name)
                        addProperty("plane", "front")
                        add("at", JsonArray().apply {
                            add(JsonPrimitive(g.ox + x0.toFloat()))
                            add(JsonPrimitive(g.oy + y1.toFloat() + 1f))
                            add(JsonPrimitive(g.oz + z.toFloat() + 0.5f))
                        })
                        addProperty("depth", 1)
                    })
            }
            if (layers.size() == 0) throw ImportException("it has no voxels to draw")
            json.add("layers", layers)
            names.add("icon.png")
            writeIndexed(staging, "icon.png", icon(g, slotsByColor, energy, 32), 32, 32, previewPalette)
            names.add("icon16.png")
            writeIndexed(staging, "icon16.png", icon(g, slotsByColor, energy, 16), 16, 16, previewPalette)
            json.addProperty("icon", "icon.png")
            json.addProperty("icon16", "icon16.png")
            val jsonBytes = GsonBuilder().setPrettyPrinting().create().toJson(json).toByteArray(Charsets.UTF_8)
            if (jsonBytes.size > MAX_MANIFEST) throw ImportException("the generated pixel index exceeds its size limit")
            names.add("pixel.json")
            writeNew(staging, "pixel.json") { it.write(jsonBytes) }
            publishPixels(parent, staging)
        } finally {
            try {
                cleanDirectory(staging, names)
            } catch (_: IOException) {
                // Never delete unexpected files when recovering a failed import.
            }
        }
        return floatArrayOf(g.ox * pixel, g.oy * pixel, g.oz * pixel,
            (g.ox + g.nx.toFloat()) * pixel, (g.oy + g.ny.toFloat()) * pixel, (g.oz + g.nz.toFloat()) * pixel)
    }

    @JvmStatic
    fun refreshAll(importFolder: File, autoPixelate: Boolean, made: MutableList<String>): Map<String, String> {
        val problems = LinkedHashMap<String, String>()
        val catalog = try {
            realDirectory(importFolder)
        } catch (_: IOException) {
            return problems
        }
        val entries = try {
            listFiles(catalog)
        } catch (_: IOException) {
            return problems
        }
        for (path in entries) {
            val dir = path.toFile()
            if (!LocalModelFiles.isModelDirectory(catalog.toFile(), dir)) continue
            try {
                if (refresh(dir) || (autoPixelate && pixelateObj(dir))) made.add(dir.name)
            } catch (e: ImportException) {
                problems[dir.name] = e.message.orEmpty()
            } catch (e: IOException) {
                problems[dir.name] = "its pixel files could not be made (" + e.message + ")"
            } catch (e: RuntimeException) {
                problems[dir.name] = "its pixel files could not be made (" + e.message + ")"
            }
        }
        return problems
    }

    @JvmStatic
    @Throws(IOException::class, ImportException::class)
    fun refresh(dir: File): Boolean {
        val kind = SOURCE_KINDS.firstOrNull { LocalModelFiles.hasFile(dir, "pixel.$it") } ?: return false
        val source = "pixel.$kind"
        val sig = signature(File(dir, source))
        if (hasCurrentPixels(dir, sig)) return false
        val bytes = readLocal(dir, source, MAX_FILE) ?: return false
        val images = LinkedHashMap<String, ByteArray>()
        var used = 0L
        for (path in listFiles(realDirectory(dir))) {
            val name = path.fileName.toString()
            if (!name.endsWith(".png", true) || !LocalModelFiles.hasFile(dir, name)) continue
            if (Files.size(path) > MAX_TEXTURE_FILE) continue
            if (images.size == MAX_PICKED_TEXTURES) throw ImportException("too many textures")
            val data = readLocal(dir, name, minOf(MAX_TEXTURE_FILE, MAX_PICKED_BYTES - used)) ?: continue
            images[name] = data
            used += data.size
        }
        val notes = ArrayList<String>()
        val g = when (kind) {
            "vox" -> readVox(bytes, notes)
            "bbmodel" -> readBlockbench(bytes, images, notes)
            else -> readItemModel(bytes, images, notes)
        }
        val element = LocalModelFiles.openManifest(dir)?.bufferedReader(Charsets.UTF_8)?.use { JsonParser().parse(it) }
        val bounds = write(g, dir, g.unit, MAX_COLORS, sig)
        val manifest = element?.takeIf { it.isJsonObject }?.asJsonObject
        val grip = manifest?.get("import")?.takeIf { it.isJsonObject }?.asJsonObject
        if (manifest != null && grip != null) {
            grip.add("min", WeaponImport.array(bounds[0], bounds[1], bounds[2]))
            grip.add("max", WeaponImport.array(bounds[3], bounds[4], bounds[5]))
            WeaponImport.applyGrip(manifest)
            WeaponImport.write(File(dir, "weapon.json"), manifest)
        }
        return true
    }

    @JvmStatic fun signature(source: File): String {
        val path = source.toPath()
        return try {
            val a = Files.readAttributes(path, BasicFileAttributes::class.java, NOFOLLOW_LINKS)
            if (a.isRegularFile) source.name + " " + a.size() + " " + a.lastModifiedTime().toMillis() else source.name + " 0 0"
        } catch (_: IOException) {
            source.name + " 0 0"
        }
    }

    @JvmStatic fun madeHere(pixelJson: File): Boolean = madeFrom(pixelJson) != null

    @JvmStatic fun madeFrom(pixelJson: File): String? = try {
        readPixelManifest(pixelJson)?.get(MADE_FROM)
        ?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isString }?.asString
    } catch (_: IOException) {
        null
    } catch (_: RuntimeException) {
        null
    }

    @JvmStatic fun deleteGenerated(folder: File) {
        if (folder.name !in setOf("pixel", "pixel.new")) return
        try {
            val path = realDirectory(folder)
            cleanDirectory(path, generatedInventory(path))
        } catch (_: IOException) {
            // Leave non-local or protected destinations untouched.
        } catch (_: ImportException) {
            // Leave user-authored content untouched.
        }
    }

    private fun quantize(counts: Map<Int, IntArray>, limit: Int): Map<Int, Int> {
        val out = LinkedHashMap<Int, Int>()
        val keys = counts.keys.toList()
        if (keys.size <= limit) {
            for (key in keys) out[key] = key
            return out
        }
        for (glow in 0..1) {
            val colors = keys.filter { it.ushr(24) == glow }
            if (colors.isEmpty()) continue
            val n = Math.max(1, Math.round((limit * colors.size).toFloat() / keys.size.toFloat()))
            val lab = Array(colors.size) { PixelPalette.Ramps.lab(colors[it] and 0xFFFFFF) }
            val weight = DoubleArray(colors.size) { counts.getValue(colors[it])[0].toDouble() }
            val assign = kMeans(lab, weight, Math.min(n, colors.size))
            val best = HashMap<Int, Int>()
            for (i in colors.indices) {
                val prior = best[assign[i]]
                if (prior != null && !(weight[i] > weight[prior])) continue
                best[assign[i]] = i
            }
            for (i in colors.indices) out[colors[i]] = colors[best.getValue(assign[i])]
        }
        return out
    }

    private fun kMeans(p: Array<DoubleArray>, w: DoubleArray, k: Int): IntArray {
        val random = Random(20261006L)
        val n = p.size
        val c = Array(k) { DoubleArray(3) }
        c[0] = p[0].clone()
        val d = DoubleArray(n)
        for (j in 1 until k) {
            var sum = 0.0
            for (i in 0 until n) {
                var closest = Double.MAX_VALUE
                for (q in 0 until j) closest = Math.min(closest, dist(p[i], c[q]))
                d[i] = closest * w[i]
                sum += d[i]
            }
            var remaining = random.nextDouble() * sum
            var pick = n - 1
            for (i in 0 until n) {
                remaining -= d[i]
                if (!(remaining <= 0.0)) continue
                pick = i
                break
            }
            c[j] = p[pick].clone()
        }
        val assign = IntArray(n)
        repeat(12) {
            for (i in 0 until n) {
                var bestIndex = 0
                var bestDistance = Double.MAX_VALUE
                for (q in 0 until k) {
                    val distance = dist(p[i], c[q])
                    if (!(distance < bestDistance)) continue
                    bestDistance = distance
                    bestIndex = q
                }
                assign[i] = bestIndex
            }
            val sums = Array(k) { DoubleArray(3) }
            val weights = DoubleArray(k)
            for (i in 0 until n) {
                val group = assign[i]
                for (a in 0 until 3) sums[group][a] += p[i][a] * w[i]
                weights[group] += w[i]
            }
            for (q in 0 until k) {
                if (!(weights[q] > 0.0)) continue
                for (a in 0 until 3) c[q][a] = sums[q][a] / weights[q]
            }
        }
        return assign
    }

    private fun dist(a: DoubleArray, b: DoubleArray): Double {
        val l = a[0] - b[0]
        val x = a[1] - b[1]
        val y = a[2] - b[2]
        return l * l + x * x + y * y
    }

    private fun ramps(to: Map<Int, Int>, ramps: MutableList<IntArray>, glows: MutableList<Boolean>): Map<Int, Int>? {
        val kept = LinkedHashSet(to.values)
        val slotOfKept = HashMap<Int, Int>()
        for (glow in 0..1) for (grey in 1 downTo 0) {
            val colors = ArrayList<DoubleArray>()
            val byLightness = grey == 1
            for (color in kept) {
                if (color.ushr(24) != glow) continue
                val lab = PixelPalette.Ramps.lab(color and 0xFFFFFF)
                if ((Math.hypot(lab[1], lab[2]) < 0.04) != byLightness) continue
                colors.add(doubleArrayOf(color.toDouble(), lab[0], Math.atan2(lab[2], lab[1])))
            }
            colors.sortWith(Comparator { a, b -> java.lang.Double.compare(a[if (byLightness) 1 else 2], b[if (byLightness) 1 else 2]) })
            val ramp = ArrayList<DoubleArray>()
            for (i in 0..colors.size) {
                val c = colors.getOrNull(i)
                val fits = c != null && ramp.size < 5 && (byLightness || ramp.isEmpty() ||
                    Math.abs(Math.atan2(Math.sin(c[2] - ramp[0][2]), Math.cos(c[2] - ramp[0][2]))) < Math.toRadians(30.0))
                if (!fits && ramp.isNotEmpty()) {
                    if (ramps.size >= 16) return null
                    ramp.sortWith(Comparator { a, b -> java.lang.Double.compare(a[1], b[1]) })
                    val f = ramps.size
                    ramps.add(IntArray(5) { ramp[Math.min(it, ramp.lastIndex)][0].toInt() and 0xFFFFFF })
                    glows.add(glow == 1)
                    for (s in ramp.indices) slotOfKept[ramp[s][0].toInt()] = PixelModel.slot(PixelModel.MATERIAL_NAMES.size + f, s)
                    ramp.clear()
                }
                if (c != null) ramp.add(c)
            }
        }
        val out = HashMap<Int, Int>()
        for ((key, color) in to) out[key] = slotOfKept.getValue(color)
        return out
    }
    private fun icon(g: Grid, slotOf: Map<Int, Int>?, energy: Int, size: Int):ByteArray {
        val dArray: DoubleArray
        val line: FloatArray = PixelImport.handleLine(g)
        val up: DoubleArray = doubleArrayOf(line[3].toDouble(), line[4].toDouble(), line[5].toDouble())
        val fromSide: Boolean = Math.abs(up[2]) > 0.9
        val bl: Boolean = fromSide
        if (fromSide) {
            val dArray2: DoubleArray = DoubleArray(3)
            dArray2[0] = 1.0
            dArray2[1] = 0.0
            dArray = dArray2
            dArray2[2] = 0.0
        } else {
            val dArray3: DoubleArray = DoubleArray(3)
            dArray3[0] = 0.0
            dArray3[1] = 0.0
            dArray = dArray3
            dArray3[2] = 1.0
        }
        val look: DoubleArray = dArray
        val right: DoubleArray = doubleArrayOf(up[1] * look[2] - up[2] * look[1], up[2] * look[0] - up[0] * look[2], up[0] * look[1] - up[1] * look[0])
        val square: Boolean = Math.abs(up[0]) > 0.5 && Math.abs(up[1]) > 0.5
        val r2: Double = Math.sqrt(0.5)
        var du0: Double = 1.0E9
        var du1: Double = -1.0E9
        var dv0: Double = 1.0E9
        var dv1: Double = -1.0E9
        for (z: Int in 0 until g.nz) {
            for (y: Int in 0 until g.ny) {
                for (x: Int in 0 until g.nx) {
                    if (g.color[g.index(x, y, z)] == 0) continue
                    val pu: Double = (x.toDouble() + 0.5) * up[0] + (y.toDouble() + 0.5) * up[1] + (z.toDouble() + 0.5) * up[2]
                    val pw: Double = (x.toDouble() + 0.5) * right[0] + (y.toDouble() + 0.5) * right[1] + (z.toDouble() + 0.5) * right[2]
                    val du: Double = (pu + pw) * r2
                    val dv: Double = (pw - pu) * r2
                    du0 = Math.min(du0, du)
                    du1 = Math.max(du1, du)
                    dv0 = Math.min(dv0, dv)
                    dv1 = Math.max(dv1, dv)
                }
            }
        }
        val half: Double = if (square) 0.5 else r2
        du1 += half
        du0 -= half
        val wd: Double = du1 - du0
        dv1 += half
        dv0 -= half
        val hd: Double = dv1 - dv0
        var s: Double = (size - 2).toDouble() / Math.max(wd, hd)
        var left: Double = (size.toDouble() - s * wd) / 2.0
        var top: Double = (size.toDouble() - s * hd) / 2.0
        if (square && s >= 1.0) {
            s = Math.floor(s)
            left = Math.floor((size.toDouble() - s * wd) / 2.0)
            top = Math.floor((size.toDouble() - s * hd) / 2.0)
        }
        val out: ByteArray = ByteArray(size * size)
        for (j: Int in 0 until size) {
            block4@ for (i: Int in 0 until size) {
                val du: Double = du0 + (i.toDouble() + 0.5 - left) / s
                val dv: Double = dv0 + (j.toDouble() + 0.5 - top) / s
                val pu: Double = (du - dv) * r2
                val pw: Double = (du + dv) * r2
                val x: Int = Math.floor(pu * up[0] + pw * right[0]).toInt()
                val y: Int = Math.floor(pu * up[1] + pw * right[1]).toInt()
                val z: Int = Math.floor(pu * up[2] + pw * right[2]).toInt()
                for (d: Int in (if (fromSide) g.nx else g.nz) - 1 downTo 0) {
                    val vx: Int = if (fromSide) d else x
                    val vz = if (fromSide) z else d
                    val c = g.at(vx, y, vz)
                    if (c == 0) continue
                    val p: Byte = g.part[g.index(vx, y, vz)]
                    out[j * size + i] = slotOf!!.getValue(c and 0xFFFFFF or (if (energy >= 0 && p.toInt() == energy) 0x1000000 else 0)).toByte()
                    continue@block4
                }
            }
        }
        val lined: ByteArray = out.clone()
        for (j: Int in 0 until size) {
            block7@ for (i: Int in 0 until size) {
                if (out[j * size + i].toInt() != 0) continue
                val near: Array<IntArray> = arrayOf<IntArray>(intArrayOf(i - 1, j), intArrayOf(i + 1, j), intArrayOf(i, j - 1), intArrayOf(i, j + 1))
                for (nb: IntArray in near) {
                    if (nb[0] < 0 || nb[1] < 0 || nb[0] >= size || nb[1] >= size || out[nb[1] * size + nb[0]].toInt() == 0) continue
                    val slot: Int = out[nb[1] * size + nb[0]].toInt() and 0xFF
                    lined[j * size + i] = PixelModel.slot(PixelModel.material(slot), 0).toByte()
                    continue@block7
                }
            }
        }
        return lined
    }

    private fun writeIndexed(folder: Path, name: String, slots: ByteArray, w: Int, h: Int, palette: IntArray) {
        val r = ByteArray(256)
        val g = ByteArray(256)
        val b = ByteArray(256)
        val a = ByteArray(256)
        for (i in 1 until 256) {
            r[i] = (palette[i] shr 16).toByte()
            g[i] = (palette[i] shr 8).toByte()
            b[i] = palette[i].toByte()
            a[i] = (-1).toByte()
        }
        val colors = IndexColorModel(8, 256, r, g, b, a)
        val img = BufferedImage(w, h, BufferedImage.TYPE_BYTE_INDEXED, colors)
        img.raster.setDataElements(0, 0, w, h, slots)
        writeNew(folder, name) { stream ->
            MemoryCacheImageOutputStream(stream).use { output ->
                if (!ImageIO.write(img, "png", output)) throw IOException("could not write $name")
            }
        }
    }

    private fun hex(rgb: Int): String = String.format(Locale.ROOT, "#%06X", rgb and 0xFFFFFF)

    class ImportException(message: String) : Exception(message)

    class Grid @Throws(ImportException::class) constructor(@JvmField val nx: Int, @JvmField val ny: Int, @JvmField val nz: Int) {
        @JvmField val color: IntArray
        @JvmField val part: ByteArray
        @JvmField val parts: MutableList<String> = arrayListOf(BODY)
        @JvmField val pivots: MutableMap<String, FloatArray> = LinkedHashMap()
        @JvmField var ox: Float = 0f
        @JvmField var oy: Float = 0f
        @JvmField var oz: Float = 0f
        @JvmField var unit: Float = 0.03125f

        init {
            if (nx <= 0 || ny <= 0 || nz <= 0) throw ImportException("it has nothing in it")
            if (nx > MAX_GRID || ny > MAX_GRID || nz > MAX_GRID) {
                throw ImportException("it is $nx x $ny x $nz voxels (at most $MAX_GRID on a side)")
            }
            color = IntArray(nx * ny * nz)
            part = ByteArray(nx * ny * nz)
        }

        fun index(x: Int, y: Int, z: Int) = (z * ny + y) * nx + x
        fun at(x: Int, y: Int, z: Int) = if (x in 0 until nx && y in 0 until ny && z in 0 until nz) color[index(x, y, z)] else 0
        fun partOf(name: String): Int {
            val i = parts.indexOf(name)
            if (i >= 0 || parts.size >= 16) return maxOf(0, i)
            parts.add(name)
            return parts.lastIndex
        }

        fun put(x: Int, y: Int, z: Int, argb: Int, p: Int) {
            if (x !in 0 until nx || y !in 0 until ny || z !in 0 until nz) return
            val i = index(x, y, z)
            color[i] = if (argb ushr 24 < 128) 0 else 0xFF000000.toInt() or argb
            part[i] = p.toByte()
        }

        fun count() = color.count { it != 0 }
    }

    class Texture(@JvmField val argb: IntArray, @JvmField val w: Int, @JvmField val h: Int) {
        @JvmField var perU = 1.0
        @JvmField var perV = 1.0
    }

    class Face {
        @JvmField var texture: Texture? = null
        @JvmField var uv: DoubleArray? = null
        @JvmField var rotation: Int = 0
    }

    class Cube {
        @JvmField val from = DoubleArray(3)
        @JvmField val to = DoubleArray(3)
        @JvmField val origin = DoubleArray(3)
        @JvmField var rot = doubleArrayOf(1.0, 0.0, 0.0, 0.0, 1.0, 0.0, 0.0, 0.0, 1.0)
        @JvmField val faces = arrayOfNulls<Face>(6)
        @JvmField var part: Int = 0
    }
}
