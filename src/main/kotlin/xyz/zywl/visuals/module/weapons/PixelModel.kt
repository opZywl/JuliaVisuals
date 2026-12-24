/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.weapons

import com.google.gson.JsonElement
import com.google.gson.JsonParser
import java.awt.image.IndexColorModel
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.nio.charset.StandardCharsets
import java.util.Locale
import javax.imageio.ImageIO

internal class PixelModel {
    @JvmField var pixel = 0.03125f
    @JvmField val layers: MutableList<Layer> = ArrayList()
    @JvmField val fixed = arrayOfNulls<Fixed>(MAX_FIXED)
    @JvmField var icon: ByteArray? = null
    @JvmField var icon16: ByteArray? = null
    @JvmField var stretch: Map<String, Float> = java.util.Collections.emptyMap()
    @JvmField var arcs: FloatArray? = null

    enum class Plane { FRONT, SIDE, TOP }

    class Layer {
        @JvmField var part: String? = null
        @JvmField var plane: Plane? = null
        @JvmField var x = 0.0f
        @JvmField var y = 0.0f
        @JvmField var z = 0.0f
        @JvmField var w = 0
        @JvmField var h = 0
        @JvmField var depth = 1
        @JvmField var slot: ByteArray? = null
        @JvmField var depths: ByteArray? = null

        fun slot(c: Int, r: Int): Int = if (c < 0 || r < 0 || c >= w || r >= h) 0 else slot!![r * w + c].toInt() and 0xFF

        fun depth(c: Int, r: Int): Int {
            val values = depths
            val d = if (values == null) 0 else values[r * w + c].toInt() and 0xFF
            return if (d > 0) d else depth
        }
    }

    class Fixed {
        @JvmField var name: String? = null
        @JvmField var color = 0
        @JvmField var glow = false
        @JvmField var alpha = 1.0f
        @JvmField var shades: IntArray? = null
    }

    companion object {
        const val BLADE = 0
        const val EDGE = 1
        const val METAL = 2
        const val HANDLE = 3
        const val ACCENT = 4
        const val ENERGY = 5
        const val PAINT = 6
        const val CHAIN = 7
        @JvmField val MATERIAL_NAMES = arrayOf("blade", "edge", "metal", "handle", "accent", "energy", "paint", "chain")
        const val MAX_FIXED = 16
        @JvmField val MATERIALS = MATERIAL_NAMES.size + MAX_FIXED
        @JvmField val SLOTS = 1 + MATERIALS * 5
        const val MAX_SIDE = 1024
        const val MAX_PIXELS = 0x100000L
        private const val MAX_FILE = 0x400000

        @JvmStatic
        fun slot(material: Int, shade: Int): Int = 1 + material * 5 + shade

        @JvmStatic
        fun material(slot: Int): Int = (slot - 1) / 5

        @JvmStatic
        fun shade(slot: Int): Int = (slot - 1) % 5

        @JvmStatic
        @Throws(IOException::class)
        fun read(def: WeaponDef): PixelModel? {
            val json = bytes(def, "pixel/pixel.json", 262144) ?: return null
            val o = try {
                val element = JsonParser().parse(String(json, StandardCharsets.UTF_8))
                if (!element.isJsonObject) {
                    throw IOException("pixel/pixel.json is not a JSON object")
                }
                element.asJsonObject
            } catch (error: RuntimeException) {
                throw IOException("pixel/pixel.json is not valid JSON: " + error.message)
            }
            val model = PixelModel()
            model.pixel = WeaponDef.num(o, "pixel", 0.03125).toFloat()
            if (!(model.pixel > 1.0E-5f) || !(model.pixel < 10000.0f)) {
                throw IOException("pixel/pixel.json: \"pixel\" must be between 0.00001 and 10000 model units")
            }
            val map = IntArray(256) { -1 }
            map[0] = 0
            if (o.has("materials") && o.get("materials").isJsonObject) {
                val mats = o.getAsJsonObject("materials")
                for (mi in MATERIAL_NAMES.indices) {
                    if (!mats.has(MATERIAL_NAMES[mi])) continue
                    mapRamp(map, mats.get(MATERIAL_NAMES[mi]), mi, MATERIAL_NAMES[mi])
                }
                for ((key, _) in mats.entrySet()) {
                    if (MATERIAL_NAMES.indexOf(key) >= 0) continue
                    throw IOException("pixel/pixel.json: unknown material \"" + key + "\"")
                }
            }
            if (o.has("fixed") && o.get("fixed").isJsonArray) {
                val fx = o.getAsJsonArray("fixed")
                if (fx.size() > MAX_FIXED) {
                    throw IOException("pixel/pixel.json: more than 16 fixed colors")
                }
                for (i in 0 until fx.size()) {
                    if (!fx.get(i).isJsonObject) continue
                    val f = fx.get(i).asJsonObject
                    val x = Fixed()
                    val name = WeaponDef.str(f, "name", "fixed " + (i + 1))
                    x.name = name
                    x.color = color(WeaponDef.str(f, "color", "#808080"))
                    x.glow = f.has("glow") && f.get("glow").isJsonPrimitive && f.get("glow").asBoolean
                    x.alpha = Math.max(0.05, Math.min(1.0, WeaponDef.num(f, "alpha", 1.0))).toFloat()
                    if (f.has("shades")) {
                        val jsonElement = f.get("shades")
                        if (!jsonElement.isJsonArray || jsonElement.asJsonArray.size() != 5) {
                            throw IOException("pixel/pixel.json: the shades of \"" + name + "\" must be five colors (darkest first)")
                        }
                        val shades = IntArray(5)
                        x.shades = shades
                        for (s in 0 until 5) {
                            shades[s] = color(jsonElement.asJsonArray.get(s).asString)
                        }
                    }
                    model.fixed[i] = x
                    if (!f.has("slots")) continue
                    mapRamp(map, f.get("slots"), MATERIAL_NAMES.size + i, name)
                }
            }
            if (!o.has("layers") || !o.get("layers").isJsonArray) {
                throw IOException("pixel/pixel.json has no \"layers\"")
            }
            var pixels = 0L
            for (le in o.getAsJsonArray("layers")) {
                if (!le.isJsonObject) continue
                val jsonObject = le.asJsonObject
                val layer = Layer()
                val part = WeaponDef.str(jsonObject, "part", null)
                layer.part = part
                val sprite = WeaponDef.str(jsonObject, "sprite", null)
                if (part == null || sprite == null) {
                    throw IOException("pixel/pixel.json: a layer needs a \"part\" and a \"sprite\"")
                }
                val plane = WeaponDef.str(jsonObject, "plane", "front").lowercase(Locale.ROOT)
                layer.plane = when (plane) {
                    "side" -> Plane.SIDE
                    "top" -> Plane.TOP
                    else -> Plane.FRONT
                }
                val at = WeaponDef.floats(jsonObject, "at", 3) ?: FloatArray(3)
                layer.x = half(at[0], sprite)
                layer.y = half(at[1], sprite)
                layer.z = half(at[2], sprite)
                layer.depth = Math.max(1.0, Math.min(32.0, WeaponDef.num(jsonObject, "depth", 1.0))).toInt()
                val dims = IntArray(2)
                val idx = indexed(def, "pixel/" + sprite, dims, true)
                layer.w = dims[0]
                layer.h = dims[1]
                pixels += layer.w.toLong() * layer.h.toLong()
                if (pixels > MAX_PIXELS) {
                    throw IOException("the pixel sprites are too big together")
                }
                val slots = ByteArray(layer.w * layer.h)
                layer.slot = slots
                for (i in idx.indices) {
                    val s = map[idx[i] and 0xFF]
                    if (s < 0) {
                        throw IOException("pixel/" + sprite + ": palette slot " + idx[i] + " belongs to no material in pixel.json")
                    }
                    slots[i] = s.toByte()
                }
                val depthMap = WeaponDef.str(jsonObject, "depthMap", null)
                if (depthMap != null) {
                    val d = indexed(def, "pixel/" + depthMap, dims, false)
                    if (dims[0] != layer.w || dims[1] != layer.h) {
                        throw IOException("pixel/" + depthMap + " is not the size of " + sprite)
                    }
                    val depths = ByteArray(d.size)
                    layer.depths = depths
                    for (i in d.indices) {
                        depths[i] = Math.max(0, Math.min(32, d[i])).toByte()
                    }
                }
                model.layers.add(layer)
            }
            if (model.layers.isEmpty()) {
                throw IOException("pixel/pixel.json has no layers")
            }
            if (o.has("stretch") && o.get("stretch").isJsonObject) {
                val st = HashMap<String, Float>()
                for ((key, value) in o.getAsJsonObject("stretch").entrySet()) {
                    if (!value.isJsonPrimitive || !value.asJsonPrimitive.isNumber) {
                        throw IOException("pixel/pixel.json: the stretch of \"" + key + "\" is not a number")
                    }
                    val f = value.asFloat
                    if (!(f > 0.001f) || !(f <= 100.0f)) {
                        throw IOException("pixel/pixel.json: the stretch of \"" + key + "\" must be between 0.001 and 100")
                    }
                    st[key] = f
                }
                model.stretch = st
            }
            val sourceArcs = def.arcs
            if (sourceArcs != null && o.has("arcs") && o.get("arcs").isJsonObject) {
                val ao = o.getAsJsonObject("arcs")
                val from = WeaponDef.floats(ao, "from", 3)
                val to = WeaponDef.floats(ao, "to", 3)
                if (from == null || to == null) {
                    throw IOException("pixel/pixel.json: \"arcs\" needs \"from\" and \"to\" (3 numbers each)")
                }
                val arcs = FloatArray(8)
                model.arcs = arcs
                for (i in 0 until 3) {
                    if (!(Math.abs(from[i]) <= 4096.0f) || !(Math.abs(to[i]) <= 4096.0f)) {
                        throw IOException("pixel/pixel.json: the arcs' ends must be within 4096 pixels")
                    }
                    arcs[i] = from[i] * model.pixel
                    arcs[3 + i] = to[i] * model.pixel
                }
                val width = WeaponDef.num(ao, "width", (sourceArcs[6] / model.pixel).toDouble()).toFloat()
                if (!(width >= 0.01f) || !(width <= 4.0f)) {
                    throw IOException("pixel/pixel.json: the arcs' width must be between 0.01 and 4 pixels")
                }
                arcs[6] = width * model.pixel
                arcs[7] = sourceArcs[7]
            }
            model.icon = icon(def, WeaponDef.str(o, "icon", null), 32, map)
            model.icon16 = icon(def, WeaponDef.str(o, "icon16", null), 16, map)
            return model
        }

        @Throws(IOException::class)
        private fun half(v: Float, sprite: String): Float {
            val h = v * 2.0f
            if (Math.abs(h - Math.round(h).toFloat()) > 0.001f || Math.abs(v) > 4096.0f) {
                throw IOException("pixel/pixel.json: " + sprite + " is placed off the half-pixel grid (" + v + ")")
            }
            return Math.round(h).toFloat() / 2.0f
        }

        @Throws(IOException::class)
        private fun icon(def: WeaponDef, name: String?, size: Int, map: IntArray): ByteArray? {
            if (name == null) return null
            val dims = IntArray(2)
            val idx = indexed(def, "pixel/" + name, dims, true)
            if (dims[0] != size || dims[1] != size) {
                throw IOException("pixel/" + name + " must be " + size + " x " + size + " pixels")
            }
            val out = ByteArray(idx.size)
            for (i in idx.indices) {
                val s = map[idx[i] and 0xFF]
                out[i] = Math.max(0, s).toByte()
            }
            return out
        }

        @Throws(IOException::class)
        private fun mapRamp(map: IntArray, e: JsonElement?, material: Int, what: String) {
            if (e == null || !e.isJsonArray || e.asJsonArray.size() == 0 || e.asJsonArray.size() > 5) {
                throw IOException("pixel/pixel.json: \"" + what + "\" needs 1 to 5 slots (darkest first)")
            }
            val a = e.asJsonArray
            for (k in 0 until a.size()) {
                val s = a.get(k).asInt
                if (s < 1 || s > 255) {
                    throw IOException("pixel/pixel.json: slot " + s + " of \"" + what + "\" is not 1 to 255")
                }
                if (map[s] >= 0) {
                    throw IOException("pixel/pixel.json: slot " + s + " is in two materials")
                }
                val shade = if (a.size() == 1) 2 else Math.round(k.toFloat() * 4.0f / (a.size() - 1).toFloat())
                map[s] = slot(material, shade)
            }
        }

        @JvmStatic
        @Throws(IOException::class)
        fun color(hex: String): Int {
            try {
                val h = if (hex.startsWith("#")) hex.substring(1) else hex
                return Integer.parseInt(h, 16) and 0xFFFFFF
            } catch (_: NumberFormatException) {
                throw IOException("pixel/pixel.json: \"" + hex + "\" is not a color like #E8DCC0")
            }
        }

        @JvmStatic
        @Throws(IOException::class)
        fun indexed(def: WeaponDef, name: String, dims: IntArray, palette: Boolean): IntArray {
            val data = bytes(def, name, MAX_FILE) ?: throw IOException(name + " is missing")
            return indexed(data, name, dims, palette)
        }

        @JvmStatic
        @Throws(IOException::class)
        fun indexed(data: ByteArray, name: String, dims: IntArray, palette: Boolean): IntArray {
            if (data.size < 33 || unsigned(data[0]) != 137 || data[1].toInt() != 80 || data[2].toInt() != 78 ||
                data[3].toInt() != 71 || data[12].toInt() != 73 || data[13].toInt() != 72
            ) {
                throw IOException(name + " is not a PNG image")
            }
            val w = pngInt(data, 16)
            val h = pngInt(data, 20)
            val type = unsigned(data[25])
            if (w <= 0 || h <= 0 || w > MAX_SIDE || h > MAX_SIDE) {
                throw IOException(name + " is " + w + " x " + h + " pixels (at most " + MAX_SIDE + " on a side)")
            }
            if (type != 3 && (palette || type != 0)) {
                val kind = when (type) {
                    0 -> "grey"
                    2 -> "RGB"
                    6 -> "RGBA"
                    else -> "type " + type
                }
                throw IOException(name + " must be a palette PNG (each pixel a palette slot), not " + kind)
            }
            val img = try {
                ImageIO.read(ByteArrayInputStream(data))
            } catch (error: IOException) {
                throw IOException(name + " could not be read: " + error.message)
            } catch (error: RuntimeException) {
                throw IOException(name + " could not be read: " + error.message)
            }
            if (img == null || img.width != w || img.height != h) {
                throw IOException(name + " could not be read")
            }
            if (type == 3 && img.colorModel !is IndexColorModel) {
                throw IOException(name + " lost its palette while loading")
            }
            val raster = img.raster
            val out = IntArray(w * h)
            for (y in 0 until h) {
                for (x in 0 until w) {
                    out[y * w + x] = raster.getSample(x, y, 0)
                }
            }
            dims[0] = w
            dims[1] = h
            return out
        }

        private fun unsigned(b: Byte): Int = b.toInt() and 0xFF

        private fun pngInt(data: ByteArray, at: Int): Int =
            (unsigned(data[at]) shl 24) or (unsigned(data[at + 1]) shl 16) or
                (unsigned(data[at + 2]) shl 8) or unsigned(data[at + 3])

        @JvmStatic
        @Throws(IOException::class)
        fun bytes(def: WeaponDef, name: String, max: Int): ByteArray? {
            val input = def.open(name) ?: return null
            try {
                val out = ByteArrayOutputStream()
                val buf = ByteArray(16384)
                while (true) {
                    val n = input.read(buf)
                    if (n <= 0) break
                    out.write(buf, 0, n)
                    if (out.size() <= max) continue
                    throw IOException(name + " is too big")
                }
                return out.toByteArray()
            } finally {
                input.close()
            }
        }
    }
}
