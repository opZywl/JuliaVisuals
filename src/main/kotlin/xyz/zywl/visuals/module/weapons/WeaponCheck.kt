/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.weapons

import java.io.BufferedReader
import java.io.IOException
import java.io.InputStreamReader
import java.nio.charset.StandardCharsets
import java.util.Locale
import java.util.regex.Pattern

internal object WeaponCheck {
    const val MAX_TRIANGLES = 10000
    private val SPACES = Pattern.compile("\\s+")
    private val SLASH = Pattern.compile("/")

    @JvmStatic
    fun check(def: WeaponDef): Result {
        val r = Result(def.id)
        val hdTris = HashMap<String, MutableList<FloatArray>>()
        val hdParts = hdParts(def, r, def.pivots.keys, hdTris)
        val m = try {
            PixelModel.read(def)
        } catch (e: IOException) {
            r.problems.add("Pixelated: " + e.message)
            return r
        } catch (e: RuntimeException) {
            r.problems.add("Pixelated: " + e.message)
            return r
        }
        if (m == null) {
            r.problems.add("Pixelated: missing (no pixel/pixel.json)")
            return r
        }
        r.hasPixel = true
        val t0 = System.nanoTime()
        val near = PixelMesh.build(m, false)
        val far = PixelMesh.build(m, true)
        r.buildMs = (System.nanoTime() - t0).toFloat() / 1000000.0f
        r.triangles = near.triangles
        r.farTriangles = far.triangles
        if (near.triangles > MAX_TRIANGLES) {
            r.problems.add("Pixelated: " + near.triangles + " triangles after merging (at most " + MAX_TRIANGLES + ")")
        }
        val pxParts = LinkedHashSet<String?>()
        for (l in m.layers) {
            val part = l.part
            pxParts.add(part)
            if (hdParts.isEmpty() || (part != null && hdParts.contains(part))) continue
            r.problems.add("Pixelated: part \"" + part + "\" is not one of the HD model's " + hdParts)
        }
        for (moving in def.pivots.keys) {
            if (pxParts.contains(moving)) continue
            r.problems.add("Pixelated: the moving part \"" + moving + "\" has no pixels")
        }
        for (stretched in m.stretch.keys) {
            if (def.pivots.containsKey(stretched) && pxParts.contains(stretched)) continue
            r.problems.add("Pixelated: \"stretch\" names \"" + stretched + "\", which is not a moving part with pixels")
        }
        val px = m.pixel
        val len = near.max[1] - near.min[1]
        val hdLen = def.length()
        if (Math.abs(len - hdLen) > hdLen * 0.03f) {
            r.problems.add(String.format(Locale.ROOT, "Pixelated: %.1f pixels long, the HD model %.1f (%.1f%%; at most 3%%)",
                len / px, hdLen / px, (len - hdLen) / hdLen * 100.0f))
        }
        val handles = LinkedHashSet<String>()
        for ((key, role) in def.parts) {
            if (role != WeaponDef.Role.HANDLE) continue
            handles.add(key)
        }
        checkGrip(r, m, "right", def.right, handles, px)
        val left = def.left
        if (left != null && !def.isBow()) {
            checkGrip(r, m, "left", left, handles, px)
        }
        for ((key, pivot) in def.pivots) {
            val o = pivot.origin
            val d = nearest(m, key, o[0] / px, o[1] / px, o[2] / px)
            if (!(d > 1.0f && d < Float.MAX_VALUE)) continue
            val hdD = hdDistance(hdTris[key], o) / px
            if (!(Math.abs(d - hdD) > 1.0f)) continue
            r.problems.add(String.format(Locale.ROOT, "Pixelated: the pivot of \"%s\" is %.1f pixels from its pixels (HD %.1f)",
                key, d, hdD))
        }
        if (m.icon == null) {
            r.problems.add("Pixelated: no 32 x 32 icon")
        }
        if (m.icon16 == null) {
            r.problems.add("Pixelated: no 16 x 16 icon")
        }
        return r
    }

    private fun hdParts(def: WeaponDef, r: Result, wanted: Set<String>, tris: MutableMap<String, MutableList<FloatArray>>): Set<String> {
        val parts = LinkedHashSet<String>()
        if (def.isVanilla()) return parts
        try {
            val input = def.open("model.obj")
            if (input == null) {
                r.problems.add("HD: model.obj is missing")
                return parts
            }
            try {
                val br = BufferedReader(InputStreamReader(input, StandardCharsets.UTF_8))
                val verts = ArrayList<FloatArray>()
                var into: MutableList<FloatArray>? = null
                while (true) {
                    val line = br.readLine() ?: break
                    if (line.startsWith("g ") || line.startsWith("o ")) {
                        val g = line.substring(2).trim { it <= ' ' }
                        parts.add(g)
                        into = null
                        if (!wanted.contains(g)) continue
                        into = tris[g]
                        if (into != null) continue
                        val triangles = ArrayList<FloatArray>()
                        into = triangles
                        tris[g] = triangles
                        continue
                    }
                    if (line.startsWith("v ")) {
                        val t = SPACES.split(line.trim { it <= ' ' })
                        if (t.size < 4) continue
                        verts.add(floatArrayOf(t[1].toFloat(), t[2].toFloat(), t[3].toFloat()))
                        continue
                    }
                    val group = into ?: continue
                    if (!line.startsWith("f ")) continue
                    val t = SPACES.split(line.trim { it <= ' ' })
                    val idx = IntArray(t.size - 1)
                    for (i in 1 until t.size) {
                        val k = SLASH.split(t[i])[0].toInt()
                        idx[i - 1] = if (k < 0) verts.size + k else k - 1
                    }
                    for (i in 1 until idx.size - 1) {
                        val a = verts[idx[0]]
                        val b = verts[idx[i]]
                        val c = verts[idx[i + 1]]
                        group.add(floatArrayOf(a[0], a[1], a[2], b[0], b[1], b[2], c[0], c[1], c[2]))
                    }
                }
            } catch (e: RuntimeException) {
                r.problems.add("HD: model.obj can't be read (" + e.message + ")")
            } finally {
                input.close()
            }
            for (lod in arrayOf("model_lod1.obj", "model_lod2.obj")) {
                val l = def.open(lod)
                if (l == null) {
                    r.problems.add("HD: " + lod + " is missing")
                    continue
                }
                l.close()
            }
            for (kind in arrayOf("albedo", "material", "normal")) {
                val name = def.texture(kind)
                val texture = if (name == null) null else def.open(name)
                if (texture == null) {
                    r.problems.add("HD: its " + kind + " map is missing")
                    continue
                }
                texture.close()
            }
        } catch (e: IOException) {
            r.problems.add("HD: " + e.message)
        }
        for (part in def.parts.keys) {
            if (parts.contains(part)) continue
            r.problems.add("HD: weapon.json names a part \"" + part + "\" the model doesn't have")
        }
        return parts
    }

    private fun checkGrip(r: Result, m: PixelModel, which: String, g: WeaponDef.GripPoint, handles: Set<String>, px: Float) {
        val p = floatArrayOf(g.x / px, g.y / px, g.z / px)
        val a = if (Math.abs(g.ax) > Math.abs(g.ay) && Math.abs(g.ax) > Math.abs(g.az)) 0
            else if (Math.abs(g.az) > Math.abs(g.ay)) 2 else 1
        val u = (a + 1) % 3
        val w = (a + 2) % 3
        val reach = 2.5f
        var u0 = Float.MAX_VALUE
        var u1 = -Float.MAX_VALUE
        var w0 = Float.MAX_VALUE
        var w1 = -Float.MAX_VALUE
        for (l in m.layers) {
            val part = l.part
            if (part == null || !handles.contains(part)) continue
            for (row in 0 until l.h) {
                for (c in 0 until l.w) {
                    if (l.slot(c, row) == 0) continue
                    val b = box(l, c, row)
                    if (p[a] < b[a] || p[a] > b[3 + a] ||
                        (b[u] + b[3 + u]) / 2.0f - p[u] > reach || p[u] - (b[u] + b[3 + u]) / 2.0f > reach ||
                        (b[w] + b[3 + w]) / 2.0f - p[w] > reach || p[w] - (b[w] + b[3 + w]) / 2.0f > reach) continue
                    u0 = Math.min(u0, b[u])
                    u1 = Math.max(u1, b[3 + u])
                    w0 = Math.min(w0, b[w])
                    w1 = Math.max(w1, b[3 + w])
                }
            }
        }
        if (u0 > u1) {
            r.problems.add("Pixelated: no handle pixels at the " + which + " grip")
            return
        }
        val du = (u0 + u1) / 2.0f - p[u]
        val dw = (w0 + w1) / 2.0f - p[w]
        if (Math.abs(du) > 1.0f || Math.abs(dw) > 1.0f) {
            r.problems.add(String.format(Locale.ROOT, "Pixelated: the %s grip is %.1f, %.1f pixels off the handle's middle",
                which, du, dw))
        }
    }

    private fun hdDistance(tris: List<FloatArray>?, p: FloatArray): Float {
        var best = Float.MAX_VALUE
        if (tris == null) return best
        for (t in tris) {
            best = Math.min(best, pointTriangle(p, t))
        }
        return best
    }

    private fun pointTriangle(p: FloatArray, t: FloatArray): Float {
        val abx = t[3] - t[0]
        val aby = t[4] - t[1]
        val abz = t[5] - t[2]
        val acx = t[6] - t[0]
        val acy = t[7] - t[1]
        val acz = t[8] - t[2]
        val d1 = abx * (p[0] - t[0]) + aby * (p[1] - t[1]) + abz * (p[2] - t[2])
        val d2 = acx * (p[0] - t[0]) + acy * (p[1] - t[1]) + acz * (p[2] - t[2])
        val d3 = abx * (p[0] - t[3]) + aby * (p[1] - t[4]) + abz * (p[2] - t[5])
        val d4 = acx * (p[0] - t[3]) + acy * (p[1] - t[4]) + acz * (p[2] - t[5])
        val d5 = abx * (p[0] - t[6]) + aby * (p[1] - t[7]) + abz * (p[2] - t[8])
        val d6 = acx * (p[0] - t[6]) + acy * (p[1] - t[7]) + acz * (p[2] - t[8])
        val vc = d1 * d4 - d3 * d2
        val vb = d5 * d2 - d1 * d6
        val va = d3 * d6 - d5 * d4
        val v: Float
        val w: Float
        if (d1 <= 0.0f && d2 <= 0.0f) {
            v = 0.0f
            w = 0.0f
        } else if (d3 >= 0.0f && d4 <= d3) {
            v = 1.0f
            w = 0.0f
        } else if (vc <= 0.0f && d1 >= 0.0f && d3 <= 0.0f) {
            v = d1 / (d1 - d3)
            w = 0.0f
        } else if (d6 >= 0.0f && d5 <= d6) {
            v = 0.0f
            w = 1.0f
        } else if (vb <= 0.0f && d2 >= 0.0f && d6 <= 0.0f) {
            v = 0.0f
            w = d2 / (d2 - d6)
        } else if (va <= 0.0f && d4 - d3 >= 0.0f && d5 - d6 >= 0.0f) {
            w = (d4 - d3) / (d4 - d3 + (d5 - d6))
            v = 1.0f - w
        } else {
            val den = 1.0f / (va + vb + vc)
            v = vb * den
            w = vc * den
        }
        val qx = t[0] + abx * v + acx * w - p[0]
        val qy = t[1] + aby * v + acy * w - p[1]
        val qz = t[2] + abz * v + acz * w - p[2]
        return Math.sqrt((qx * qx + qy * qy + qz * qz).toDouble()).toFloat()
    }

    private fun nearest(m: PixelModel, part: String, x: Float, y: Float, z: Float): Float {
        var best = Float.MAX_VALUE
        for (l in m.layers) {
            if (l.part!! != part) continue
            for (row in 0 until l.h) {
                for (c in 0 until l.w) {
                    if (l.slot(c, row) == 0) continue
                    val b = box(l, c, row)
                    val dx = Math.max(0.0f, Math.max(b[0] - x, x - b[3]))
                    val dy = Math.max(0.0f, Math.max(b[1] - y, y - b[4]))
                    val dz = Math.max(0.0f, Math.max(b[2] - z, z - b[5]))
                    best = Math.min(best, Math.sqrt((dx * dx + dy * dy + dz * dz).toDouble()).toFloat())
                }
            }
        }
        return best
    }

    private fun box(l: PixelModel.Layer, c: Int, r: Int): FloatArray {
        val d = l.depth(c, r).toFloat()
        return when (l.plane!!) {
            PixelModel.Plane.FRONT -> floatArrayOf(l.x + c, l.y - r - 1.0f, l.z - d / 2.0f, l.x + c + 1.0f, l.y - r, l.z + d / 2.0f)
            PixelModel.Plane.SIDE -> floatArrayOf(l.x - d / 2.0f, l.y - r - 1.0f, l.z + c, l.x + d / 2.0f, l.y - r, l.z + c + 1.0f)
            PixelModel.Plane.TOP -> floatArrayOf(l.x + c, l.y - d / 2.0f, l.z + r, l.x + c + 1.0f, l.y + d / 2.0f, l.z + r + 1.0f)
        }
    }

    class Result(@JvmField val id: String) {
        @JvmField val problems: MutableList<String> = ArrayList()
        @JvmField var triangles = 0
        @JvmField var farTriangles = 0
        @JvmField var buildMs = 0.0f
        @JvmField var hasPixel = false
    }
}
