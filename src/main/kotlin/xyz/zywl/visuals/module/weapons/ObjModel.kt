/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.weapons

import java.io.BufferedReader
import java.io.IOException
import java.io.InputStream
import java.io.InputStreamReader
import java.nio.charset.StandardCharsets
import java.util.regex.Pattern

internal class ObjModel {
    @JvmField val parts: MutableMap<String, Part> = LinkedHashMap()
    @JvmField val min = floatArrayOf(Float.MAX_VALUE, Float.MAX_VALUE, Float.MAX_VALUE)
    @JvmField val max = floatArrayOf(-Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE)

    fun triangles(): Int {
        var n = 0
        for (part in parts.values) n += part.triangles()
        return n
    }

    fun bakeChain(name: String?, path: FloatArray?) {
        val src = parts[name] ?: return
        if (path == null) return
        val out = Part(name + STATIC)
        val len = 2.0f * (path[2] - path[1]) + Math.PI.toFloat() * 2 * path[3]
        val c = FloatArray(3)
        val t = FloatArray(3)
        val o = FloatArray(3)
        val p = FloatArray(3)
        val n = FloatArray(3)
        val uv = FloatArray(2)
        var i = 0
        while (i + 8 <= src.floats) {
            val d = src.data
            chainPoint(d[i + 6] * len, path, c, t, o)
            for (k in 0 until 3) {
                p[k] = c[k] + t[k] * d[i] + o[k] * d[i + 1]
                n[k] = t[k] * d[i + 3] + o[k] * d[i + 4]
            }
            p[2] += d[i + 2]
            n[2] += d[i + 5]
            uv[0] = d[i + 6]
            uv[1] = d[i + 7]
            out.corner(p, n, uv)
            i += 8
        }
        parts[out.name] = out
    }

    class Part(@JvmField val name: String) {
        @JvmField var data = FloatArray(1024)
        @JvmField var floats = 0

        fun corner(p: FloatArray, n: FloatArray, t: FloatArray) {
            if (floats + 8 > data.size) {
                val bigger = FloatArray(data.size * 2)
                System.arraycopy(data, 0, bigger, 0, floats)
                data = bigger
            }
            data[floats++] = p[0]
            data[floats++] = p[1]
            data[floats++] = p[2]
            data[floats++] = n[0]
            data[floats++] = n[1]
            data[floats++] = n[2]
            data[floats++] = t[0]
            data[floats++] = t[1]
        }

        fun triangles(): Int = floats / 24
    }

    companion object {
        const val STATIC = "#static"
        private val WHITESPACE = Pattern.compile("\\s+")
        private val SLASH = Pattern.compile("/")

        @JvmStatic
        @Throws(IOException::class)
        fun read(input: InputStream, maxTriangles: Int): ObjModel {
            val model = ObjModel()
            val v = ArrayList<FloatArray>()
            val vn = ArrayList<FloatArray>()
            val vt = ArrayList<FloatArray>()
            var part: Part? = null
            var tris = 0
            val reader = BufferedReader(InputStreamReader(input, StandardCharsets.UTF_8))
            val vi = IntArray(64)
            val ti = IntArray(64)
            val ni = IntArray(64)
            val zero2 = floatArrayOf(0.0f, 0.0f)
            while (true) {
                val line = reader.readLine() ?: break
                if (line.isEmpty() || line[0] == '#') continue
                val t = WHITESPACE.split(line.trim { it <= ' ' })
                when (t[0]) {
                    "v" -> {
                        val p = floatArrayOf(t[1].toFloat(), t[2].toFloat(), t[3].toFloat())
                        v.add(p)
                        for (k in 0 until 3) {
                            model.min[k] = Math.min(model.min[k], p[k])
                            model.max[k] = Math.max(model.max[k], p[k])
                        }
                    }
                    "vn" -> vn.add(floatArrayOf(t[1].toFloat(), t[2].toFloat(), t[3].toFloat()))
                    "vt" -> vt.add(floatArrayOf(t[1].toFloat(), 1.0f - (if (t.size > 2) t[2].toFloat() else 0.0f)))
                    "g", "o" -> {
                        val name = if (t.size > 1) t[1] else "default"
                        part = model.parts[name] ?: Part(name).also { model.parts[name] = it }
                    }
                    "f" -> {
                        val n = Math.min(64, t.size - 1)
                        if (n < 3) continue
                        for (k in 0 until n) {
                            val indices = SLASH.split(t[k + 1], -1)
                            vi[k] = index(indices[0], v.size)
                            ti[k] = if (indices.size > 1 && indices[1].isNotEmpty()) index(indices[1], vt.size) else -1
                            ni[k] = if (indices.size > 2 && indices[2].isNotEmpty()) index(indices[2], vn.size) else -1
                        }
                        val target = part ?: Part("default").also {
                            model.parts["default"] = it
                            part = it
                        }
                        var k = 1
                        while (k + 1 < n) {
                            val a = 0
                            val b = k
                            val c = k + 1
                            val pa = v[vi[a]]
                            val pb = v[vi[b]]
                            val pc = v[vi[c]]
                            val flat = if (ni[a] < 0 || ni[b] < 0 || ni[c] < 0) flatNormal(pa, pb, pc) else null
                            target.corner(pa, if (ni[a] >= 0) vn[ni[a]] else flat!!, if (ti[a] >= 0) vt[ti[a]] else zero2)
                            target.corner(pb, if (ni[b] >= 0) vn[ni[b]] else flat!!, if (ti[b] >= 0) vt[ti[b]] else zero2)
                            target.corner(pc, if (ni[c] >= 0) vn[ni[c]] else flat!!, if (ti[c] >= 0) vt[ti[c]] else zero2)
                            if (++tris > maxTriangles) {
                                throw IOException("The model has more than " + maxTriangles + " triangles")
                            }
                            ++k
                        }
                    }
                }
            }
            model.parts.values.removeIf { it.floats == 0 }
            return model
        }

        private fun chainPoint(at: Float, path: FloatArray, c: FloatArray, t: FloatArray, o: FloatArray) {
            val x0 = path[0]
            val y1 = path[2]
            val y0 = path[1]
            val d = y1 - y0
            val r = path[3]
            val half = Math.PI.toFloat() * r
            val len = 2.0f * d + 2.0f * half
            var s = (at % len + len) % len
            if (s < d) {
                set(t, 0.0f, 1.0f, 0.0f)
                set(o, 1.0f, 0.0f, 0.0f)
                set(c, x0 + r, y0 + s, 0.0f)
                return
            }
            s -= d
            if (s < half) {
                val a = (s / r).toDouble()
                val sin = Math.sin(a).toFloat()
                val cos = Math.cos(a).toFloat()
                set(t, -sin, cos, 0.0f)
                set(o, cos, sin, 0.0f)
                set(c, x0 + r * cos, y1 + r * sin, 0.0f)
                return
            }
            s -= half
            if (s < d) {
                set(t, 0.0f, -1.0f, 0.0f)
                set(o, -1.0f, 0.0f, 0.0f)
                set(c, x0 - r, y1 - s, 0.0f)
                return
            }
            s -= d
            val a = (s / r).toDouble()
            val sin = Math.sin(a).toFloat()
            val cos = Math.cos(a).toFloat()
            set(t, sin, -cos, 0.0f)
            set(o, -cos, -sin, 0.0f)
            set(c, x0 - r * cos, y0 - r * sin, 0.0f)
        }

        private fun set(v: FloatArray, x: Float, y: Float, z: Float) {
            v[0] = x
            v[1] = y
            v[2] = z
        }

        private fun index(s: String, count: Int): Int {
            val i = Integer.parseInt(s)
            val k = if (i < 0) count + i else i - 1
            if (k < 0 || k >= count) {
                throw NumberFormatException("index " + i + " out of range")
            }
            return k
        }

        private fun flatNormal(a: FloatArray, b: FloatArray, c: FloatArray): FloatArray {
            val uy = b[1] - a[1]
            val vz = c[2] - a[2]
            val uz = b[2] - a[2]
            val vy = c[1] - a[1]
            val nx = uy * vz - uz * vy
            val vx = c[0] - a[0]
            val ux = b[0] - a[0]
            val ny = uz * vx - ux * vz
            val nz = ux * vy - uy * vx
            val l = Math.sqrt((nx * nx + ny * ny + nz * nz).toDouble()).toFloat()
            return if (l < 1.0E-12f) floatArrayOf(0.0f, 1.0f, 0.0f) else floatArrayOf(nx / l, ny / l, nz / l)
        }
    }
}
