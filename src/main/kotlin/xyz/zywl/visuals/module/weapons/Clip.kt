/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.weapons

import com.google.gson.JsonElement
import com.google.gson.JsonObject

internal class Clip(@JvmField val name: String?, o: JsonObject) {
    @JvmField val length: Float
    @JvmField val loop: Boolean
    @JvmField val dirX: Float
    @JvmField val dirY: Float
    @JvmField val weaponInView: Boolean
    @JvmField val right: Track
    @JvmField val weapon: Track
    @JvmField val left: Track
    @JvmField val leftShow: Curve
    @JvmField val leftFree: Curve
    @JvmField val leftAtPart: String?
    @JvmField val leftAt: Curve
    @JvmField val glint: Curve
    @JvmField val reveal: Curve
    @JvmField val flare: Curve
    @JvmField val bend: Curve
    @JvmField val leftAlongFrom: FloatArray?
    @JvmField val leftAlongTo: FloatArray?
    @JvmField val leftAlong: Curve
    @JvmField val leftAlongHold: Curve
    @JvmField val parts: MutableMap<String, Array<Curve>> = LinkedHashMap()
    @JvmField val events: MutableList<Event> = ArrayList()

    init {
        length = Math.max(0.02, WeaponDef.num(o, "length", 1.0)).toFloat()
        loop = WeaponDef.bool(o, "loop", false)
        val dir = WeaponDef.floats(o, "dir", 2)
        val dl = if (dir == null) 0.0f else Math.sqrt((dir[0] * dir[0] + dir[1] * dir[1]).toDouble()).toFloat()
        dirX = if (dir != null && dl > 1.0E-4f) dir[0] / dl else 0.0f
        dirY = if (dir != null && dl > 1.0E-4f) dir[1] / dl else 0.0f
        weaponInView = "view".equals(WeaponDef.str(o, "weaponSpace", "fist"), ignoreCase = true)
        right = track(o.get("right"), true)
        weapon = track(o.get("weapon"), false)
        left = track(o.get("left"), true)
        leftShow = curve(o.get("leftShow"), 1)
        leftFree = curve(o.get("leftFree"), 1)
        val la = o.get("leftAt")
        if (la != null && la.isJsonObject) {
            leftAtPart = WeaponDef.str(la.asJsonObject, "part", null)
            leftAt = curve(la.asJsonObject.get("keys"), 1)
        } else {
            leftAtPart = null
            leftAt = Curve(0)
        }
        glint = curve(o.get("glint"), 1)
        reveal = curve(o.get("reveal"), 1)
        flare = curve(o.get("flare"), 1)
        bend = curve(o.get("bend"), 1)
        val lal = o.get("leftAlong")
        if (lal != null && lal.isJsonObject) {
            val leftAlongObject = lal.asJsonObject
            leftAlongFrom = WeaponDef.floats(leftAlongObject, "from", 3)
            leftAlongTo = WeaponDef.floats(leftAlongObject, "to", 3)
            leftAlong = curve(leftAlongObject.get("along"), 1)
            leftAlongHold = curve(leftAlongObject.get("hold"), 1)
        } else {
            leftAlongTo = null
            leftAlongFrom = null
            leftAlongHold = Curve(0)
            leftAlong = leftAlongHold
        }
        val pe = o.get("parts")
        if (pe != null && pe.isJsonObject) {
            for ((part, value) in pe.asJsonObject.entrySet()) {
                parts[part] = arrayOf(curve(value, 1), curve(value, 2), curveOr(value, 3, 1.0f))
            }
        }
        val ev = o.get("events")
        if (ev != null && ev.isJsonArray) {
            for (x in ev.asJsonArray) {
                val a = x.asJsonArray
                events.add(Event(a[0].asFloat, a[1].asString, if (a.size() > 2) a[2].asString else null))
            }
        }
    }

    fun sample(u: Float, out: Pose) {
        sample(u, out, null, null)
    }

    fun sample(u: Float, out: Pose, holdPos: FloatArray?, holdRot: FloatArray?) {
        out.identity()
        right.sample(u, out.rPos, out.rRot, holdPos, holdRot)
        weapon.sample(u, out.wPos, out.wRot, null, null)
        left.sample(u, out.lPos, out.lRot, null, null)
        out.lShow = if (leftShow.t.isEmpty()) 0.0f else leftShow.sample(u)
        out.lFree = if (leftFree.t.isEmpty()) 0.0f else leftFree.sample(u)
        out.lAtPart = leftAtPart
        out.lAt = if (leftAtPart == null || leftAt.t.isEmpty()) 0.0f else leftAt.sample(u)
        val g = if (glint.t.isEmpty()) -1.0f else glint.sample(u)
        out.glint = if (g >= 0.0f && g <= 1.0f) g else -1.0f
        val rv = if (reveal.t.isEmpty()) -1.0f else reveal.sample(u)
        out.reveal = if (rv >= 0.0f && rv <= 1.0f) rv else -1.0f
        out.flare = if (flare.t.isEmpty()) 0.0f else Math.max(-1.0f, flare.sample(u))
        out.bend = if (bend.t.isEmpty()) 0.0f else bend.sample(u)
        if (leftAlongFrom != null && leftAlongTo != null && leftAlongHold.t.isNotEmpty()) {
            out.lAlongFrom = leftAlongFrom
            out.lAlongTo = leftAlongTo
            out.lAlong = if (leftAlong.t.isEmpty()) 0.0f else leftAlong.sample(u)
            out.lAlongHold = Math.max(0.0f, Math.min(1.0f, leftAlongHold.sample(u)))
        }
        for ((part, c) in parts) {
            out.parts[part] = floatArrayOf(c[0].sample(u), c[1].sample(u), if (c[2].t.isEmpty()) 1.0f else c[2].sample(u), 1.0f)
        }
        var released = false
        for (ev in events) {
            if (ev.t > u) break
            when (ev.type) {
                "release" -> released = true
                "catch" -> released = false
            }
        }
        out.released = released
        out.weaponInView = weaponInView
    }

    fun eventBetween(from: Float, to: Float, type: String?): Event? {
        for (ev in events) {
            if (!(ev.t > from) || !(ev.t <= to) || (type != null && type != ev.type)) continue
            return ev
        }
        return null
    }

    private fun track(e: JsonElement?, viewSpace: Boolean): Track {
        if (e == null || !e.isJsonArray) {
            return Track(0)
        }
        val a = e.asJsonArray
        val tr = Track(a.size())
        for (i in 0 until a.size()) {
            if (a[i].isJsonObject) {
                val k = a[i].asJsonObject
                tr.t[i] = WeaponDef.num(k, "t", 0.0).toFloat()
                val pos = WeaponDef.floats(k, "pos", 3)
                val tip = WeaponDef.floats(k, "tip", 3)
                val edge = WeaponDef.floats(k, "edge", 3)
                if (pos == null || tip == null || edge == null) {
                    throw IllegalArgumentException("an exact key needs pos, tip and edge")
                }
                System.arraycopy(pos, 0, tr.pos[i], 0, 3)
                val x = FloatArray(3)
                val y = FloatArray(3)
                val z = FloatArray(3)
                Rig.basis(tip, edge, y, x, z)
                Mat4.fromBasis(x, y, z, tr.rot[i])
                tr.abs[i] = viewSpace
                tr.ease[i] = Ease.of(WeaponDef.str(k, "ease", "inOutSine"))
                continue
            }
            val ka = a[i].asJsonArray
            tr.t[i] = ka[0].asFloat
            val posA = ka[1].asJsonArray
            val rot = ka[2].asJsonArray
            for (j in 0 until 3) {
                tr.pos[i][j] = posA[j].asFloat
            }
            Mat4.euler(rot[0].asFloat, rot[1].asFloat, rot[2].asFloat, tr.rot[i])
            tr.ease[i] = Ease.of(if (ka.size() > 3) ka[3].asString else "inOutSine")
        }
        return tr
    }

    class Event(@JvmField val t: Float, @JvmField val type: String?, @JvmField val arg: String?)

    class Track(n: Int) {
        @JvmField val t = FloatArray(n)
        @JvmField val pos = Array(n) { FloatArray(3) }
        @JvmField val rot = Array(n) { FloatArray(4) }
        @JvmField val ease = IntArray(n)
        @JvmField val abs = BooleanArray(n)
        private val dp = Array(4) { FloatArray(3) }
        private val dr = Array(4) { FloatArray(4) }
        private val inv = FloatArray(4)

        private fun delta(k: Int, holdPos: FloatArray?, holdRot: FloatArray?, outPos: FloatArray, outRot: FloatArray) {
            if (!abs[k] || holdPos == null) {
                System.arraycopy(pos[k], 0, outPos, 0, 3)
                System.arraycopy(rot[k], 0, outRot, 0, 4)
                return
            }
            outPos[0] = pos[k][0] - holdPos[0]
            outPos[1] = pos[k][1] - holdPos[1]
            outPos[2] = pos[k][2] - holdPos[2]
            Mat4.qconj(holdRot!!, inv)
            Mat4.qmul(rot[k], inv, outRot)
        }

        fun sample(u: Float, outPos: FloatArray, outRot: FloatArray, holdPos: FloatArray?, holdRot: FloatArray?) {
            val n = t.size
            if (n == 0) {
                outPos[2] = 0.0f
                outPos[1] = 0.0f
                outPos[0] = 0.0f
                Mat4.qidentity(outRot)
                return
            }
            if (u <= t[0] || n == 1) {
                delta(0, holdPos, holdRot, outPos, outRot)
                return
            }
            if (u >= t[n - 1]) {
                delta(n - 1, holdPos, holdRot, outPos, outRot)
                return
            }
            var i = 0
            while (i < n - 2 && u > t[i + 1]) {
                ++i
            }
            val span = Math.max(1.0E-6f, t[i + 1] - t[i])
            val s = Ease.apply(ease[i + 1], (u - t[i]) / span)
            delta(Math.max(0, i - 1), holdPos, holdRot, dp[0], dr[0])
            delta(i, holdPos, holdRot, dp[1], dr[1])
            delta(i + 1, holdPos, holdRot, dp[2], dr[2])
            delta(Math.min(n - 1, i + 2), holdPos, holdRot, dp[3], dr[3])
            for (k in 0 until 3) {
                outPos[k] = catmull(dp[0][k], dp[1][k], dp[2][k], dp[3][k], s)
            }
            Mat4.slerp(dr[1], dr[2], s, outRot)
        }
    }

    class Curve(n: Int) {
        @JvmField val t = FloatArray(n)
        @JvmField val v = FloatArray(n)
        @JvmField val ease = IntArray(n)

        fun sample(u: Float): Float {
            val n = t.size
            if (n == 0) {
                return 0.0f
            }
            if (u <= t[0] || n == 1) {
                return v[0]
            }
            if (u >= t[n - 1]) {
                return v[n - 1]
            }
            var i = 0
            while (i < n - 2 && u > t[i + 1]) {
                ++i
            }
            val s = Ease.apply(ease[i + 1], (u - t[i]) / Math.max(1.0E-6f, t[i + 1] - t[i]))
            return v[i] + (v[i + 1] - v[i]) * s
        }
    }

    class Ease {
        companion object {
            @JvmField
            val NAMES = arrayOf("linear", "inSine", "outSine", "inOutSine", "inCubic", "outCubic", "inOutCubic", "inQuart", "outQuart", "inOutQuart", "outBack", "inBack", "inOutBack", "step")

            private val UNKNOWN = ArrayList<String?>()

            @JvmStatic
            fun of(name: String?): Int {
                for (i in NAMES.indices) {
                    if (NAMES[i].equals(name, ignoreCase = true)) {
                        return i
                    }
                }
                synchronized(UNKNOWN) {
                    if (!UNKNOWN.contains(name)) {
                        UNKNOWN.add(name)
                    }
                }
                return 3
            }

            @JvmStatic
            fun takeUnknown(): List<String?> = synchronized(UNKNOWN) {
                val out = ArrayList(UNKNOWN)
                UNKNOWN.clear()
                out
            }

            @JvmStatic
            fun apply(ease: Int, progress: Float): Float {
                val s = when {
                    progress < 0.0f -> 0.0f
                    progress > 1.0f -> 1.0f
                    else -> progress
                }
                return when (ease) {
                    0 -> s
                    1 -> 1.0f - Math.cos(s.toDouble() * Math.PI / 2.0).toFloat()
                    2 -> Math.sin(s.toDouble() * Math.PI / 2.0).toFloat()
                    3 -> 0.5f - 0.5f * Math.cos(s.toDouble() * Math.PI).toFloat()
                    4 -> s * s * s
                    5 -> {
                        val r = 1.0f - s
                        1.0f - r * r * r
                    }
                    6 -> if (s < 0.5f) 4.0f * s * s * s else 1.0f - Math.pow((-2.0f * s + 2.0f).toDouble(), 3.0).toFloat() / 2.0f
                    7 -> s * s * s * s
                    8 -> {
                        val r = 1.0f - s
                        1.0f - r * r * r * r
                    }
                    9 -> if (s < 0.5f) 8.0f * s * s * s * s else 1.0f - Math.pow((-2.0f * s + 2.0f).toDouble(), 4.0).toFloat() / 2.0f
                    10 -> {
                        val c1 = 1.70158f
                        val c3 = c1 + 1.0f
                        val r = s - 1.0f
                        1.0f + c3 * r * r * r + c1 * r * r
                    }
                    11 -> {
                        val c1 = 1.70158f
                        val c3 = c1 + 1.0f
                        c3 * s * s * s - c1 * s * s
                    }
                    12 -> {
                        val c1 = 1.70158f
                        val c2 = c1 * 1.525f
                        if (s < 0.5f) {
                            (Math.pow((2.0f * s).toDouble(), 2.0) * ((c2 + 1.0f) * 2.0f * s - c2).toDouble()).toFloat() / 2.0f
                        } else {
                            (Math.pow((2.0f * s - 2.0f).toDouble(), 2.0) * ((c2 + 1.0f) * (s * 2.0f - 2.0f) + c2).toDouble() + 2.0).toFloat() / 2.0f
                        }
                    }
                    else -> if (s >= 1.0f) 1.0f else 0.0f
                }
            }
        }
    }

    private companion object {
        fun curve(e: JsonElement?, index: Int): Curve {
            if (e == null || !e.isJsonArray) {
                return Curve(0)
            }
            val a = e.asJsonArray
            val c = Curve(a.size())
            for (i in 0 until a.size()) {
                val k = a[i].asJsonArray
                c.t[i] = k[0].asFloat
                c.v[i] = if (k.size() > index && k[index].isJsonPrimitive && k[index].asJsonPrimitive.isNumber) k[index].asFloat else 0.0f
                var ease = "inOutSine"
                for (j in 1 until k.size()) {
                    if (!k[j].isJsonPrimitive || !k[j].asJsonPrimitive.isString) continue
                    ease = k[j].asString
                }
                c.ease[i] = Ease.of(ease)
            }
            return c
        }

        fun curveOr(e: JsonElement?, index: Int, fallback: Float): Curve {
            val c = curve(e, index)
            if (c.t.isNotEmpty()) {
                val a = e!!.asJsonArray
                for (i in 0 until a.size()) {
                    val k = a[i].asJsonArray
                    if (k.size() > index && k[index].isJsonPrimitive && k[index].asJsonPrimitive.isNumber) continue
                    c.v[i] = fallback
                }
            }
            return c
        }

        fun catmull(p0: Float, p1: Float, p2: Float, p3: Float, s: Float): Float {
            val s2 = s * s
            val s3 = s2 * s
            return 0.5f * (2.0f * p1 + (-p0 + p2) * s + (2.0f * p0 - 5.0f * p1 + 4.0f * p2 - p3) * s2 + (-p0 + 3.0f * p1 - 3.0f * p2 + p3) * s3)
        }
    }
}
