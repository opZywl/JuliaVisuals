/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.weapons

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonPrimitive
import xyz.zywl.visuals.asset.AssetSource
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.util.Collections
import java.util.Locale

/** Local display, rig and surface metadata for a bundled or imported cosmetic model. */
class WeaponDef private constructor(o: JsonObject, @JvmField val resourceRoot: String?, @JvmField val folder: File?) {
    @JvmField val id = str(o, "id", folder?.name ?: "weapon").lowercase(Locale.ROOT)
    @JvmField val name = str(o, "name", id)
    @JvmField val description = str(o, "description", "")
    @JvmField val category = if (folder == null) Category.of(str(o, "category", "imported")) else Category.IMPORTED
    @JvmField val tags = strings(o, "tags")
    @JvmField val twoHanded = num(o, "hands", 1.0) >= 2.0
    @JvmField val grip = if (twoHanded) Grip.TWO_HANDED else Grip.of(str(o, "grip", "hammer"))
    @JvmField val dualWield = !twoHanded && bool(o, "dualWield", true)
    @JvmField val mass = num(o, "mass", 0.6).toFloat()
    @JvmField val bounds = floats(o, "bounds", 6) ?: floatArrayOf(-0.1f, -0.2f, -0.05f, 0.1f, 0.6f, 0.05f)
    @JvmField val right: GripPoint
    @JvmField val left: GripPoint?
    @JvmField val parts: Map<String, Role>
    @JvmField val finish: String
    @JvmField val finishes: List<String>
    @JvmField val handleMaterial: String
    @JvmField val handleColor: Int
    @JvmField val metalColor: Int
    @JvmField val metalRoughness: Float

    init {
        val grips = obj(o, "grips") ?: JsonObject()
        right = gripPoint(grips, "right", FloatArray(3))
        left = if (grips.has("left")) gripPoint(grips, "left", floatArrayOf(0f, -0.3f, 0f)) else null
        val roles = LinkedHashMap<String, Role>()
        obj(o, "parts")?.entrySet()?.forEach { (name, role) -> roles[name] = Role.of(role.asString) }
        parts = Collections.unmodifiableMap(roles)
        val listed = strings(o, "finishes")
        finish = str(o, "finish", listed.firstOrNull() ?: "steel_polished")
        val offered = ArrayList(listed.ifEmpty { listOf(finish) })
        if (id != "vanilla") for (extra in listOf("bone", "crimson", "sapphire")) {
            if (extra !in offered) offered.add(extra)
        }
        finishes = Collections.unmodifiableList(offered)
        val handle = obj(o, "handle") ?: JsonObject()
        handleMaterial = str(handle, "material", "rubber")
        handleColor = color(str(handle, "color", "#202022"))
        val metal = obj(o, "metal") ?: JsonObject()
        metalColor = color(str(metal, "color", "#8A8C90"))
        metalRoughness = num(metal, "roughness", 0.35).toFloat()
    }

    @JvmField val animations = str(o, "animations", if (twoHanded) "heavy" else "sword")
    @JvmField val inspects = strings(o, "inspects")
    @JvmField val trail = str(o, "trail", "none")
    @JvmField val accentColor = color(str(o, "accent", "#B45CFF"))
    @JvmField val accentStatic = bool(o, "accentStatic", false)
    @JvmField val draw = str(o, "draw", null)
    @JvmField val firstPerson = Hold.read(obj(o, "firstPerson"), if (twoHanded) DEFAULT_FP_2H else DEFAULT_FP)
    @JvmField val thirdPerson = Hold.read(obj(o, "thirdPerson"), when {
        twoHanded -> TP_TWO_HANDED
        grip == Grip.REVERSE -> TP_REVERSE
        else -> TP_HAMMER
    })
    @JvmField val dualHold = obj(o, "dualHold")?.let { Hold.read(it, DEFAULT_FP) }
    @JvmField val pivots = readPivots(obj(o, "pivots"))
    @JvmField val dangle: Map<String, Float>
    @JvmField val idle: Map<String, FloatArray>

    init {
        val weights = LinkedHashMap<String, Float>()
        obj(o, "dangle")?.entrySet()?.forEach { (part, value) ->
            if (value.isJsonPrimitive && part in pivots) weights[part] = value.asFloat.coerceIn(0f, 1f)
        }
        dangle = Collections.unmodifiableMap(weights)
        val motions = LinkedHashMap<String, FloatArray>()
        obj(o, "idle")?.entrySet()?.forEach { (part, value) ->
            if (value.isJsonObject && part in pivots) {
                val motion = value.asJsonObject
                val bob = floats(motion, "bob", 2)
                motions[part] = floatArrayOf(num(motion, "spin", 0.0).toFloat(), bob?.get(0) ?: 0f, bob?.get(1) ?: 0f)
            }
        }
        idle = Collections.unmodifiableMap(motions)
    }

    @JvmField val chainPath = obj(o, "chain")?.let { floats(it, "path", 4) }
    @JvmField val engine = bool(o, "engine", false)
    @JvmField val exhaust = obj(o, "exhaust")?.let { e ->
        val pos = floats(e, "pos", 3)
        val dir = floats(e, "dir", 3)
        pos?.plus(dir ?: floatArrayOf(0f, 1f, 0f))
    }
    @JvmField val glow = obj(o, "glow")?.let { e -> span(e)?.plus(num(e, "width", 0.06).toFloat()) }
    @JvmField val glowPart = obj(o, "glow")?.let { str(it, "part", null) }
    @JvmField val trailSpan = obj(o, "trailSpan")?.let { span(it) }
    @JvmField val extend = str(o, "extend", null)
    @JvmField val runes = obj(o, "runes")?.let { floatArrayOf(num(it, "from", 0.0).toFloat(), num(it, "to", 1.0).toFloat()) }
    @JvmField val motes = obj(o, "motes")?.let { e ->
        val ends = span(e)
        val via = floats(e, "via", 3)
        ends?.let {
            val path = it + floatArrayOf(num(e, "rate", 2.0).toFloat(), num(e, "rise", 0.05).toFloat())
            if (via == null) path else path + via
        }
    }
    @JvmField val moteKind = obj(o, "motes")?.let { str(it, "kind", "mote") }
    @JvmField val moteBurst = if (motes == null) null else floats(o.getAsJsonObject("motes"), "burst", 3)
    @JvmField val dust = obj(o, "dust")?.let { floats(it, "at", 3) }
    @JvmField val bendFrom = obj(o, "bend")?.let { num(it, "from", 0.0).toFloat() } ?: 0f
    @JvmField val arcs = obj(o, "arcs")?.let { e ->
        span(e)?.plus(floatArrayOf(num(e, "width", 0.004).toFloat(), num(e, "rate", 1.0).toFloat()))
    }
    @JvmField val arcPart = obj(o, "arcs")?.let { str(it, "part", null) }
    @JvmField val heatIdle = obj(o, "heat")?.let { num(it, "idle", 0.5).toFloat().coerceIn(0f, 1f) } ?: 0f
    @JvmField val heatSwing = obj(o, "heat")?.let { num(it, "swing", 0.3).toFloat().coerceIn(0f, 1f) } ?: 0f
    @JvmField val core = obj(o, "core")?.let { e ->
        floats(e, "at", 3)?.plus(Math.max(0.01f, num(e, "reach", 1.0).toFloat()))
    }
    @JvmField val flareOnHit = bool(o, "flareOnHit", false)
    @JvmField val shimmer = obj(o, "shimmer")?.let { e -> span(e)?.plus(num(e, "height", 0.08).toFloat()) }
    @JvmField val bow = Bow.read(obj(o, "bow"))
    @JvmField val eye = Eye.read(obj(o, "eye"), pivots)
    @JvmField val isNew = folder == null && bool(o, "new", false)
    private val textures: Map<String, String> = listOf("albedo", "material", "normal").associateWith { kind ->
        obj(o, "textures")?.let { str(it, kind, "$kind.png") } ?: "$kind.png"
    }

    fun texture(kind: String?): String? = textures[kind]

    @Throws(IOException::class)
    fun open(name: String): InputStream? = if (folder != null) WeaponAssets.openFile(folder, name)
        else resourceRoot?.let { AssetSource.open(it + name) }

    fun isVanilla() = id == "vanilla"
    fun isImported() = folder != null
    fun isBow() = bow != null

    @get:JvmName("vanillaProperty")
    val isVanilla get() = isVanilla()
    @get:JvmName("importedProperty")
    val isImported get() = isImported()
    @get:JvmName("bowProperty")
    val isBow get() = isBow()

    fun length() = bounds[4] - bounds[1]
    fun categoryName() = category.displayName
    fun roleOf(group: String?): Role = parts[group] ?: Role.FIXED

    enum class Category(@JvmField val displayName: String) {
        VANILLA("Vanilla"), KNIVES("Knives"), SWORDS("Swords"), POLEARMS("Polearms"),
        AXES_HAMMERS("Axes & Hammers"), BOWS("Bows"), MODERN("Modern"), MAGIC("Magic"), IMPORTED("Imported");
        companion object {
            @JvmStatic fun of(s: String?): Category = values().firstOrNull { it.name.equals(s, true) } ?: IMPORTED
        }
    }

    enum class Grip {
        HAMMER, REVERSE, TWO_HANDED;
        companion object {
            @JvmStatic fun of(s: String?): Grip = when {
                "reverse".equals(s, true) -> REVERSE
                "two_handed".equals(s, true) || "two-handed".equals(s, true) -> TWO_HANDED
                else -> HAMMER
            }
        }
    }

    enum class Role {
        BLADE, METAL, HANDLE, ACCENT, ENERGY, FIXED, PAINT, CHAIN;
        companion object {
            @JvmStatic fun of(s: String?): Role = values().firstOrNull { it.name.equals(s, true) } ?: FIXED
        }
    }

    class Hold(
        @JvmField val pos: FloatArray, @JvmField val tip: FloatArray, @JvmField val edge: FloatArray,
        @JvmField val scale: Float, @JvmField val shoulder: FloatArray?, @JvmField val leftShoulder: FloatArray?,
        @JvmField val twist: Float, @JvmField val shoulderRest: Boolean
    ) {
        constructor(pos: FloatArray, tip: FloatArray, edge: FloatArray, scale: Float) :
            this(pos, tip, edge, scale, null, null, 18f, false)

        companion object {
            @JvmStatic fun read(o: JsonObject?, fallback: Hold): Hold {
                if (o == null) return fallback
                val rest = str(o, "rest", "")
                return Hold(
                    floats(o, "pos", 3) ?: fallback.pos, floats(o, "tip", 3) ?: fallback.tip,
                    floats(o, "edge", 3) ?: fallback.edge, num(o, "scale", fallback.scale.toDouble()).toFloat(),
                    floats(o, "shoulder", 3) ?: fallback.shoulder, floats(o, "leftShoulder", 3) ?: fallback.leftShoulder,
                    num(o, "twist", fallback.twist.toDouble()).toFloat(),
                    rest == "shoulder" || rest == "side" || (fallback.shoulderRest && !o.has("rest"))
                )
            }
        }
    }

    class Pivot(@JvmField val origin: FloatArray, @JvmField val axis: FloatArray, @JvmField val parent: String?)

    class Bow(
        @JvmField val tips: FloatArray, @JvmField val nock: FloatArray, @JvmField val draw: Float,
        @JvmField val from: Float, @JvmField val bend: Float, @JvmField val limbs: Array<Array<String>>,
        @JvmField val arrow: String?, @JvmField val stringColor: Int, @JvmField val aim: Hold,
        @JvmField val rest: FloatArray, @JvmField val fan: Map<String, Float>, @JvmField val stringGlow: Boolean,
        @JvmField val glowRest: Float, @JvmField val stringAlpha: Float
    ) {
        fun glow(pull: Float, flare: Float): Float = glowRest + (1f - glowRest) * Math.max(pull, flare).coerceIn(0f, 1f)

        companion object {
            @JvmField val AIM = Hold(floatArrayOf(0.06f, -0.2f, -0.78f), floatArrayOf(-0.12f, 1f, 0.02f), floatArrayOf(0f, 0f, -1f), 1f)

            @JvmStatic fun read(o: JsonObject?): Bow? {
                if (o == null) return null
                val vectors = o.get("tips")?.takeIf { it.isJsonArray }?.asJsonArray ?: return null
                if (vectors.size() != 2) return null
                val tips = FloatArray(6)
                for (i in 0..1) {
                    val vector = vectors[i]
                    if (!vector.isJsonArray || vector.asJsonArray.size() != 3) return null
                    for (k in 0..2) tips[i * 3 + k] = vector.asJsonArray[k].asFloat
                }
                val nock = floats(o, "nock", 3) ?: floatArrayOf(tips[0], 0f, 0f)
                val sides = o.get("limbs")?.takeIf { it.isJsonArray }?.asJsonArray
                val limbs = Array(2) { i ->
                    if (sides != null && sides.size() > i && sides[i].isJsonArray)
                        sides[i].asJsonArray.map { it.asString }.toTypedArray()
                    else emptyArray()
                }
                val rest = floats(o, "rest", 3) ?: floatArrayOf(0.08f, -0.32f, 0.1f)
                val fan = LinkedHashMap<String, Float>()
                obj(o, "fan")?.entrySet()?.forEach { (part, value) ->
                    if (value.isJsonPrimitive && value.asJsonPrimitive.isNumber) fan[part] = value.asFloat
                }
                return Bow(tips, nock, Math.max(0f, num(o, "draw", 0.5).toFloat()), Math.max(0f, num(o, "from", 0.1).toFloat()),
                    num(o, "bend", 0.15).toFloat(), limbs, str(o, "arrow", null), color(str(o, "string", "#2E2A24")),
                    Hold.read(obj(o, "aim"), AIM), rest, Collections.unmodifiableMap(fan), bool(o, "stringGlow", false),
                    num(o, "glowRest", 1.0).toFloat().coerceIn(0f, 1f), num(o, "stringAlpha", 1.0).toFloat().coerceIn(0.1f, 1f))
            }
        }
    }

    class Eye(
        @JvmField val at: FloatArray, @JvmField val gem: String, @JvmField val iris: String?, @JvmField val pupil: String?,
        @JvmField val upper: String?, @JvmField val lower: String?, @JvmField val close: Float, @JvmField val pixels: IntArray
    ) {
        fun owns(part: String): Boolean = part == gem || part == iris || part == pupil || part == upper || part == lower

        companion object {
            @JvmStatic fun read(o: JsonObject?, pivots: Map<String, Pivot>): Eye? {
                if (o == null) return null
                val at = floats(o, "at", 3) ?: return null
                val gem = str(o, "gem", null) ?: return null
                if (gem !in pivots) return null
                val lids = strings(o, "lids")
                val pixels = intArrayOf(1, 1, 2)
                val p = o.get("pixels")
                if (p != null && p.isJsonArray && p.asJsonArray.size() == 3) {
                    for (i in 0..2) pixels[i] = p.asJsonArray[i].asInt.coerceIn(0, 4)
                }
                return Eye(at, gem, str(o, "iris", null), str(o, "pupil", null), lids.getOrNull(0), lids.getOrNull(1),
                    num(o, "close", 38.0).toFloat().coerceIn(0f, 90f), pixels)
            }
        }
    }

    class GripPoint(pos: FloatArray, axis: FloatArray, edge: FloatArray, @JvmField val reach: FloatArray?) {
        constructor(pos: FloatArray, axis: FloatArray, edge: FloatArray): this(pos, axis, edge, null)
        @JvmField val x = pos[0]
        @JvmField val y = pos[1]
        @JvmField val z = pos[2]
        @JvmField val ax = axis[0]
        @JvmField val ay = axis[1]
        @JvmField val az = axis[2]
        @JvmField val ex = edge[0]
        @JvmField val ey = edge[1]
        @JvmField val ez = edge[2]
    }

    companion object {
        @JvmField val DEFAULT_FP = Hold(floatArrayOf(0.38f, -0.42f, -0.72f), floatArrayOf(-0.5f, 0.3f, -0.8f), floatArrayOf(0f, -1f, -0.2f), 1f)
        @JvmField val DEFAULT_FP_2H = Hold(floatArrayOf(0.3f, -0.5f, -0.7f), floatArrayOf(-0.75f, 0.35f, -0.55f), floatArrayOf(0f, -1f, -0.3f), 1f)
        @JvmField val TP_HAMMER = Hold(FloatArray(3), floatArrayOf(0f, -0.72f, -0.7f), floatArrayOf(0f, 0.7f, -0.72f), 1f)
        @JvmField val TP_REVERSE = Hold(FloatArray(3), floatArrayOf(0f, -0.92f, 0.4f), floatArrayOf(0f, -0.4f, -0.92f), 1f)
        @JvmField val TP_TWO_HANDED = Hold(FloatArray(3), floatArrayOf(0.12f, -0.75f, -0.65f), floatArrayOf(-0.02f, 0.67f, -0.74f), 1f)

        @JvmStatic fun bundled(json: JsonObject, root: String?): WeaponDef = WeaponDef(json, root, null)
        @JvmStatic fun imported(json: JsonObject, folder: File?): WeaponDef = WeaponDef(json, null, folder)

        @JvmStatic fun vanilla(): WeaponDef {
            val json = JsonObject().apply {
                addProperty("id", "vanilla")
                addProperty("name", "Vanilla")
                addProperty("category", "vanilla")
                addProperty("description", "Your resource pack's own item, exactly as it draws it")
                addProperty("hands", 1)
                addProperty("mass", 0.5)
                add("tags", jsonStrings("vanilla", "default", "resource pack", "texture pack", "item"))
                add("inspects", jsonStrings("flip_present", "look_over", "twirl", "toss_catch"))
                addProperty("animations", "vanilla")
            }
            return WeaponDef(json, null, null)
        }

        private fun jsonStrings(vararg values: String) = JsonArray().apply {
            for (value in values) add(JsonPrimitive(value))
        }

        private fun obj(o: JsonObject, key: String): JsonObject? = o.get(key)?.takeIf { it.isJsonObject }?.asJsonObject

        private fun gripPoint(grips: JsonObject, key: String, fallbackPos: FloatArray): GripPoint {
            val g = obj(grips, key) ?: JsonObject()
            return GripPoint(floats(g, "pos", 3) ?: fallbackPos, floats(g, "axis", 3) ?: floatArrayOf(0f, 1f, 0f),
                floats(g, "edge", 3) ?: floatArrayOf(1f, 0f, 0f), floats(g, "reach", 3))
        }

        private fun readPivots(json: JsonObject?): Map<String, Pivot> {
            val out = LinkedHashMap<String, Pivot>()
            json?.entrySet()?.forEach { (name, value) ->
                if (value.isJsonObject) {
                    val p = value.asJsonObject
                    out[name] = Pivot(floats(p, "origin", 3) ?: FloatArray(3), floats(p, "axis", 3) ?: floatArrayOf(0f, 0f, 1f),
                        str(p, "parent", null)?.takeUnless { it == name })
                }
            }
            for (name in out.keys.toList()) {
                val pivot = out.getValue(name)
                val parent = pivot.parent ?: continue
                var up: String? = parent
                var depth = 0
                while (up != null && up in out && depth < 8) {
                    up = out.getValue(up).parent
                    depth++
                }
                if (parent !in out || depth >= 8) out[name] = Pivot(pivot.origin, pivot.axis, null)
            }
            return Collections.unmodifiableMap(out)
        }

        private fun span(o: JsonObject): FloatArray? {
            val from = floats(o, "from", 3)
            val to = floats(o, "to", 3)
            return if (from != null && to != null) from + to else null
        }

        @JvmStatic fun str(o: JsonObject, key: String, fallback: String?): String? =
            o.get(key)?.takeIf { it.isJsonPrimitive }?.asString ?: fallback

        @JvmStatic @JvmName("strWithDefault")
        fun str(o: JsonObject, key: String, fallback: String): String =
            o.get(key)?.takeIf { it.isJsonPrimitive }?.asString ?: fallback

        @JvmStatic fun num(o: JsonObject, key: String, fallback: Double): Double {
            val e = o.get(key)
            return try { if (e != null && e.isJsonPrimitive) e.asDouble else fallback }
            catch (ex: RuntimeException) { fallback }
        }

        @JvmStatic fun bool(o: JsonObject, key: String, fallback: Boolean): Boolean =
            o.get(key)?.takeIf { it.isJsonPrimitive }?.asBoolean ?: fallback

        @JvmStatic fun strings(o: JsonObject, key: String): List<String> {
            val out = ArrayList<String>()
            o.get(key)?.takeIf { it.isJsonArray }?.asJsonArray?.forEach { if (it.isJsonPrimitive) out.add(it.asString) }
            return Collections.unmodifiableList(out)
        }

        @JvmStatic fun floats(o: JsonObject, key: String, n: Int): FloatArray? {
            val arr = o.get(key)?.takeIf { it.isJsonArray }?.asJsonArray ?: return null
            return if (arr.size() < n) null else FloatArray(n) { arr[it].asFloat }
        }

        @JvmStatic fun color(hex: String): Int {
            val h = hex.removePrefix("#")
            return try {
                val v = java.lang.Long.parseLong(h, 16)
                if (h.length <= 6) (0xFF000000L or v).toInt() else v.toInt()
            } catch (ex: NumberFormatException) { -8355712 }
        }
    }
}
