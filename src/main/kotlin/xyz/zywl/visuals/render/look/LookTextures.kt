/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.render.look

import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sqrt
import net.minecraft.client.renderer.texture.TextureUtil
import net.minecraft.util.ResourceLocation
import xyz.zywl.visuals.core.Core
import xyz.zywl.visuals.fx.FxFrame
import xyz.zywl.visuals.render.PlayerModel
import xyz.zywl.visuals.render.SkinSampler
import xyz.zywl.visuals.render.Textures

object LookTextures {
    const val SKIN_WIDE = 0
    const val SKIN_SLIM = 1
    const val ARMOR_1 = 2
    const val ARMOR_2 = 3
    const val CAPE = 4
    const val P_KIND = 0
    const val P_INK_LEVELS = 1
    const val P_GRAIN = 2
    const val P_PALETTE = 3
    const val P_CELL = 4
    const val P_GLASS1 = 5
    const val P_GLASS2 = 6
    const val P_GLASS3 = 7
    const val P_LEAD = 8
    const val P_OPACITY = 9
    const val P_EMBERS = 10
    const val P_COUNT = 11
    const val FROM_SKIN = 0
    const val CATHEDRAL = 1
    const val TINTED = 2

    @JvmField
    val CATHEDRAL_SET = intArrayOf(0xFFC0263F.toInt(), 0xFF2B5CD9.toInt(), 0xFF1F9E6E.toInt(), 0xFFF2C14E.toInt())

    private const val MAX_KEPT = 24
    private const val HATCH_SIZE = 128
    private const val VISIBLE_ALPHA = 26
    private const val DEFAULT_LEAD = 0xFF1A1A1E.toInt()
    private const val INK_R = 28.0f
    private const val INK_G = 28.0f
    private const val INK_B = 31.0f
    private const val PAPER_R = 236.0f
    private const val PAPER_G = 229.0f
    private const val PAPER_B = 212.0f
    private const val STRIPE = 5.5f
    private val CACHE = LinkedHashMap<Key, Entry>(32, 0.75f, true)
    private val TO_DELETE = ArrayList<Int>()
    private val PROBE = IntArray(P_COUNT)
    private var worker: ExecutorService? = null
    private var uploadedThisFrame = false
    private var hatchTexture = 0
    private var frameSeen = -1L

    private fun scaleFor(w: Int, h: Int): Int = max(2, min(8, 512 / max(w, h)))

    @JvmStatic
    fun get(source: ResourceLocation?, look: BodyLook, params: IntArray): Int {
        if (source == null || !look.derived()) {
            return -1
        }
        val now = FxFrame.currentFrame()
        if (now != frameSeen) {
            frameSeen = now
            frame()
        }
        System.arraycopy(params, 0, PROBE, 0, P_COUNT)
        val e = CACHE[Key(source, look, PROBE)] ?: start(Key(source, look, PROBE.clone())) ?: return -1
        val levels = e.levels
        if (e.texture < 0 && levels != null && !uploadedThisFrame) {
            uploadedThisFrame = true
            e.texture = Textures.uploadChain(levels, e.width, e.height, false)
            e.levels = null
        }
        return e.texture
    }

    @JvmStatic
    fun hatch(): Int {
        if (hatchTexture == 0) {
            val px = IntArray(HATCH_SIZE * HATCH_SIZE)
            for (y in 0 until HATCH_SIZE) {
                for (x in 0 until HATCH_SIZE) {
                    val d = (x + y).toFloat() % 16.0f
                    val dist = min(d, 16.0f - d)
                    val line = clamp01(1.6f - dist) * (0.75f + 0.25f * hash(x, y, 79))
                    px[y * HATCH_SIZE + x] = (Math.round(255.0f * line) shl 24) or 0xFFFFFF
                }
            }
            hatchTexture = Textures.uploadImage(px, HATCH_SIZE, HATCH_SIZE, true, true)
        }
        return hatchTexture
    }

    @JvmStatic
    fun frame() {
        uploadedThisFrame = false
        for (id in TO_DELETE) {
            TextureUtil.deleteTexture(id)
        }
        TO_DELETE.clear()
    }

    private fun start(key: Key): Entry? {
        val img = SkinSampler.image(key.source)
        val e = Entry()
        CACHE[key] = e
        trim()
        if (img == null) {
            e.failed = true
            return null
        }
        val w = img.width
        val h = img.height
        val scale = scaleFor(w, h)
        e.width = w * scale
        e.height = h * scale
        val src = img.pixels()
        worker().execute {
            try {
                val out = paint(key.look, key.params, src, w, h)
                e.levels = Textures.mipChain(out, w * scale, h * scale)
            } catch (ex: OutOfMemoryError) {
                paintFailed(e, key, ex)
            } catch (ex: RuntimeException) {
                paintFailed(e, key, ex)
            }
        }
        return e
    }

    private fun paintFailed(e: Entry, key: Key, ex: Throwable) {
        e.failed = true
        Core.LOG.warn("A body look's texture could not be made ({})", key.look, ex)
    }

    private fun trim() {
        val it = CACHE.entries.iterator()
        while (CACHE.size > MAX_KEPT && it.hasNext()) {
            val old = it.next().value
            if (old.texture >= 0) {
                TO_DELETE.add(old.texture)
            }
            it.remove()
        }
    }

    private fun worker(): ExecutorService = worker ?: Executors.newSingleThreadExecutor { r ->
        Thread(r, "Julia body looks").apply {
            isDaemon = true
            priority = 2
        }
    }.also { worker = it }

    @JvmStatic
    fun paintForTest(source: ResourceLocation, look: BodyLook, params: IntArray, size: IntArray): IntArray? {
        val img = SkinSampler.image(source) ?: return null
        val out = paint(look, params, img.pixels(), img.width, img.height)
        size[0] = img.width * scaleFor(img.width, img.height)
        size[1] = img.height * scaleFor(img.width, img.height)
        return out
    }

    @JvmStatic
    fun stateForTest(): String {
        var made = 0
        var waiting = 0
        var failed = 0
        for (e in CACHE.values) {
            when {
                e.failed -> failed++
                e.texture >= 0 -> made++
                else -> waiting++
            }
        }
        return "$made made, $waiting being made, $failed failed"
    }

    private fun paint(look: BodyLook, p: IntArray, src: IntArray, w: Int, h: Int): IntArray {
        val s = scaleFor(w, h)
        val faces = Faces(p[P_KIND], w, h)
        return when (look) {
            BodyLook.INK -> ink(src, w, h, s, faces, max(2, min(5, p[P_INK_LEVELS])), p[P_GRAIN] != 0)
            BodyLook.SKETCH -> sketch(src, w, h, s, faces)
            BodyLook.GLASS -> glass(src, w, h, s, faces, p)
            BodyLook.PAPER -> paper(src, w, h, s, (p[P_GRAIN] and 1) != 0, (p[P_GRAIN] and 2) != 0)
            BodyLook.SHADOW -> if (p[P_EMBERS] != 0) embers(src, w, h, s) else shadow(src, w, h, s)
            BodyLook.TOON -> toon(src, w, h, s)
            else -> upscale(src, w, h, s)
        }
    }

    private fun upscale(src: IntArray, w: Int, h: Int, s: Int): IntArray {
        val ow = w * s
        val oh = h * s
        val out = IntArray(ow * oh)
        for (y in 0 until oh) {
            for (x in 0 until ow) {
                out[y * ow + x] = src[y / s * w + x / s]
            }
        }
        return out
    }

    private fun ink(src: IntArray, w: Int, h: Int, s: Int, faces: Faces, levels: Int, grain: Boolean): IntArray {
        val ow = w * s
        val oh = h * s
        val out = IntArray(ow * oh)
        val level = IntArray(w * h)
        for (i in 0 until w * h) {
            val l = clamp01((luma(src[i]) - 0.07f) / 0.86f)
            level[i] = min(levels - 1, (l * levels.toFloat()).toInt())
        }
        for (y in 0 until oh) {
            val sy = y / s
            for (x in 0 until ow) {
                val sx = x / s
                val c = src[sy * w + sx]
                val a = c ushr 24
                if (a < VISIBLE_ALPHA) {
                    continue
                }
                val lv = level[sy * w + sx]
                val t = (lv.toFloat() / (levels - 1).toFloat()).toDouble().pow(0.9).toFloat()
                val pool = (noise(x.toFloat() * 0.045f, y.toFloat() * 0.045f, 11) - 0.5f) * 0.07f
                val k = clamp01(t + pool * (1.0f - t) * 2.0f)
                var r = lerp(INK_R, PAPER_R, k)
                var g = lerp(INK_G, PAPER_G, k)
                var b = lerp(INK_B, PAPER_B, k)
                val edge = edgeToDarker(level, w, h, s, faces, sx, sy, x, y, lv)
                if (edge > 0.0f) {
                    val d = edge * (0.55f + 0.25f * noise(x.toFloat() * 0.3f, y.toFloat() * 0.3f, 5))
                    r = lerp(r, INK_R, d)
                    g = lerp(g, INK_G, d)
                    b = lerp(b, INK_B, d)
                }
                if (grain) {
                    val n = (hash(x, y, 3) - 0.5f) * 10.0f + (noise(x.toFloat() * 0.5f, y.toFloat() * 0.12f, 9) - 0.5f) * 9.0f
                    r += n
                    g += n
                    b += n * 0.9f
                }
                out[y * ow + x] = argb(a, r, g, b)
            }
        }
        return out
    }

    private fun edgeToDarker(level: IntArray, w: Int, h: Int, s: Int, faces: Faces, sx: Int, sy: Int, x: Int, y: Int, lv: Int): Float {
        val fx = ((x % s).toFloat() + 0.5f) / s.toFloat()
        val fy = ((y % s).toFloat() + 0.5f) / s.toFloat()
        var best = 0.0f
        val width = 1.7f / s.toFloat()
        if (sx > 0 && faces.same(sx, sy, sx - 1, sy) && level[sy * w + sx - 1] < lv) {
            best = max(best, 1.0f - fx / width)
        }
        if (sx + 1 < w && faces.same(sx, sy, sx + 1, sy) && level[sy * w + sx + 1] < lv) {
            best = max(best, 1.0f - (1.0f - fx) / width)
        }
        if (sy > 0 && faces.same(sx, sy, sx, sy - 1) && level[(sy - 1) * w + sx] < lv) {
            best = max(best, 1.0f - fy / width)
        }
        if (sy + 1 < h && faces.same(sx, sy, sx, sy + 1) && level[(sy + 1) * w + sx] < lv) {
            best = max(best, 1.0f - (1.0f - fy) / width)
        }
        return clamp01(best)
    }

    private fun sketch(src: IntArray, w: Int, h: Int, s: Int, faces: Faces): IntArray {
        val ow = w * s
        val oh = h * s
        val out = IntArray(ow * oh)
        val l = FloatArray(w * h)
        for (i in 0 until w * h) {
            l[i] = luma(src[i])
        }
        for (y in 0 until oh) {
            val sy = y / s
            for (x in 0 until ow) {
                val sx = x / s
                val c = src[sy * w + sx]
                val a = c ushr 24
                if (a < VISIBLE_ALPHA) {
                    continue
                }
                val dark = clamp01((0.78f - l[sy * w + sx]) / 0.7f)
                var lines = 0.0f
                val jitter = (noise(x.toFloat() * 0.08f, y.toFloat() * 0.08f, 21) - 0.5f) * 1.6f
                if (dark > 0.12f) {
                    val d = mod((x + y).toFloat() + jitter, STRIPE)
                    lines = max(lines, smoothLine(d, 0.55f + 0.9f * dark))
                }
                if (dark > 0.55f) {
                    val d = mod((x - y).toFloat() + jitter + 300.0f, STRIPE)
                    lines = max(lines, smoothLine(d, 0.4f + 0.8f * (dark - 0.55f) * 2.0f))
                }
                lines = max(lines, contour(l, w, s, faces, sx, sy, x, y))
                val tooth = (hash(x, y, 7) - 0.5f) * 0.25f
                val k = clamp01(lines * (0.82f + tooth))
                val r = lerp(244.0f, 66.0f, k)
                val g = lerp(241.0f, 66.0f, k)
                val b = lerp(234.0f, 72.0f, k)
                out[y * ow + x] = argb(a, r, g, b)
            }
        }
        return out
    }

    private fun contour(l: FloatArray, w: Int, s: Int, faces: Faces, sx: Int, sy: Int, x: Int, y: Int): Float {
        val fx = ((x % s).toFloat() + 0.5f) / s.toFloat()
        val fy = ((y % s).toFloat() + 0.5f) / s.toFloat()
        val width = 1.3f / s.toFloat()
        var best = 0.0f
        val own = l[sy * w + sx]
        if (sx > 0 && faces.same(sx, sy, sx - 1, sy) && abs(l[sy * w + sx - 1] - own) > 0.22f) {
            best = max(best, 1.0f - fx / width)
        }
        if (sy > 0 && faces.same(sx, sy, sx, sy - 1) && abs(l[(sy - 1) * w + sx] - own) > 0.22f) {
            best = max(best, 1.0f - fy / width)
        }
        return clamp01(best) * 0.85f
    }

    private fun glass(src: IntArray, w: Int, h: Int, s: Int, faces: Faces, p: IntArray): IntArray {
        val ow = w * s
        val oh = h * s
        val out = IntArray(ow * oh)
        val cell = 3.4f * max(0.5f, min(1.5f, p[P_CELL].toFloat() / 100.0f))
        val palette = p[P_PALETTE]
        val lead = if (p[P_LEAD] != 0) p[P_LEAD] else DEFAULT_LEAD
        val glassAlpha = Math.round(255.0f * clamp01(if (p[P_OPACITY] <= 0) 0.75f else p[P_OPACITY].toFloat() / 100.0f))
        val nearest = FloatArray(4)
        val leadW = 0.36f
        for (y in 0 until oh) {
            val sy = y / s
            for (x in 0 until ow) {
                val sx = x / s
                val c = src[sy * w + sx]
                if ((c ushr 24) < VISIBLE_ALPHA) {
                    continue
                }
                val px = (x.toFloat() + 0.5f) / s.toFloat()
                val py = (y.toFloat() + 0.5f) / s.toFloat()
                voronoi(px / cell, py / cell, 31, nearest)
                val border = (nearest[1] - nearest[0]) * cell
                val faceEdge = faces.edgeDistance(px, py)
                if (border < leadW || faceEdge < leadW * 0.8f) {
                    val rough = (hash(x, y, 13) - 0.5f) * 12.0f
                    out[y * ow + x] = argb(
                        255,
                        ((lead shr 16) and 0xFF).toFloat() + rough,
                        ((lead shr 8) and 0xFF).toFloat() + rough,
                        (lead and 0xFF).toFloat() + rough,
                    )
                    continue
                }
                val cx = nearest[2] * cell
                val cy = nearest[3] * cell
                val seedColor = faces.sampleInFace(src, w, h, sx, sy, cx, cy)
                val col = when (palette) {
                    CATHEDRAL -> nearestHue(seedColor, CATHEDRAL_SET)
                    TINTED -> {
                        val lum = luma(seedColor)
                        if (lum < 0.33f) p[P_GLASS1] else if (lum < 0.62f) p[P_GLASS2] else p[P_GLASS3]
                    }
                    else -> glassy(seedColor)
                }
                val mid = clamp01(1.0f - nearest[0] * 1.4f)
                val streak = (noise(px * 2.2f + py * 0.7f, py * 0.4f, 17) - 0.5f) * 0.12f
                val k = 0.82f + 0.24f * mid + streak
                out[y * ow + x] = argb(
                    glassAlpha,
                    ((col shr 16) and 0xFF).toFloat() * k,
                    ((col shr 8) and 0xFF).toFloat() * k,
                    (col and 0xFF).toFloat() * k,
                )
            }
        }
        return out
    }

    private fun glassy(c: Int): Int {
        val hsv = hsv(c)
        hsv[1] = min(1.0f, hsv[1] * 1.25f + 0.12f)
        hsv[2] = 0.5f + 0.5f * hsv[2]
        return rgb(hsv[0], hsv[1], hsv[2])
    }

    private fun nearestHue(c: Int, set: IntArray): Int {
        val hsv = hsv(c)
        if (hsv[1] < 0.18f) {
            return if (hsv[2] < 0.35f) set[1] else if (hsv[2] < 0.6f) set[2] else set[3]
        }
        var best = set[0]
        var bestD = 9.0f
        for (candidate in set) {
            var d = abs(hsv[0] - hsv(candidate)[0])
            d = min(d, 1.0f - d)
            if (d < bestD) {
                bestD = d
                best = candidate
            }
        }
        return best
    }

    private fun paper(src: IntArray, w: Int, h: Int, s: Int, fibers: Boolean, plain: Boolean): IntArray {
        val ow = w * s
        val oh = h * s
        val out = IntArray(ow * oh)
        for (y in 0 until oh) {
            for (x in 0 until ow) {
                val c = src[y / s * w + x / s]
                val a = c ushr 24
                if (a < VISIBLE_ALPHA) {
                    continue
                }
                var r = ((c shr 16) and 0xFF).toFloat()
                var g = ((c shr 8) and 0xFF).toFloat()
                var b = (c and 0xFF).toFloat()
                val l = 0.299f * r + 0.587f * g + 0.114f * b
                if (plain) {
                    val gray = 128.0f + 127.0f * (l / 255.0f).toDouble().pow(0.8).toFloat()
                    r = gray
                    g = gray
                    b = gray
                } else {
                    r = lerp(lerp(r, l, 0.25f), 238.0f, 0.16f)
                    g = lerp(lerp(g, l, 0.25f), 233.0f, 0.16f)
                    b = lerp(lerp(b, l, 0.25f), 222.0f, 0.16f)
                }
                if (fibers) {
                    val n = (noise(x.toFloat() * 0.9f, y.toFloat() * 0.11f, 41) - 0.5f) * 10.0f +
                        (noise(x.toFloat() * 0.13f, y.toFloat() * 0.85f, 43) - 0.5f) * 8.0f +
                        (hash(x, y, 47) - 0.5f) * 6.0f
                    r += n
                    g += n
                    b += n
                }
                out[y * ow + x] = argb(a, r, g, b)
            }
        }
        return out
    }

    private fun shadow(src: IntArray, w: Int, h: Int, s: Int): IntArray {
        val ow = w * s
        val oh = h * s
        val out = IntArray(ow * oh)
        for (y in 0 until oh) {
            for (x in 0 until ow) {
                val c = src[y / s * w + x / s]
                val a = c ushr 24
                if (a < VISIBLE_ALPHA) {
                    continue
                }
                val l = luma(c) * 0.75f + (noise(x.toFloat() * 0.07f, y.toFloat() * 0.07f, 51) - 0.5f) * 0.18f
                val k = clamp01(l)
                out[y * ow + x] = argb(a, lerp(16.0f, 54.0f, k), lerp(12.0f, 40.0f, k), lerp(17.0f, 44.0f, k))
            }
        }
        return out
    }

    private fun embers(src: IntArray, w: Int, h: Int, s: Int): IntArray {
        val ow = w * s
        val oh = h * s
        val out = IntArray(ow * oh)
        val nearest = FloatArray(4)
        val cell = 4.2f
        for (y in 0 until oh) {
            for (x in 0 until ow) {
                val c = src[y / s * w + x / s]
                if ((c ushr 24) < VISIBLE_ALPHA) {
                    continue
                }
                val px = (x.toFloat() + 0.5f) / s.toFloat()
                val py = (y.toFloat() + 0.5f) / s.toFloat()
                voronoi(px / cell, py / cell, 61, nearest)
                val border = (nearest[1] - nearest[0]) * cell
                val keep = noise(px * 0.45f, py * 0.45f, 67)
                if (keep < 0.42f || border > 0.3f) {
                    continue
                }
                val k = (1.0f - border / 0.3f) * clamp01((keep - 0.42f) * 4.0f)
                val hot = 0.6f + 0.4f * noise(px * 1.7f, py * 1.7f, 71)
                val a = Math.round(255.0f * clamp01(k * hot))
                out[y * ow + x] = argb(a, 255.0f, 77.0f + 80.0f * k * hot, 46.0f + 40.0f * k)
            }
        }
        return out
    }

    private fun toon(src: IntArray, w: Int, h: Int, s: Int): IntArray {
        val flat = IntArray(w * h)
        for (i in 0 until w * h) {
            val c = src[i]
            val hsv = hsv(c)
            val v = if (hsv[2] < 0.3f) 0.38f else if (hsv[2] < 0.62f) 0.68f else 0.95f
            hsv[1] = min(1.0f, hsv[1] * 1.18f)
            flat[i] = (c and 0xFF000000.toInt()) or (rgb(hsv[0], hsv[1], v) and 0xFFFFFF)
        }
        return upscale(flat, w, h, s)
    }

    private fun voronoi(x: Float, y: Float, seed: Int, out: FloatArray) {
        val ix = floor(x.toDouble()).toInt()
        val iy = floor(y.toDouble()).toInt()
        var d1 = 9.0f
        var d2 = 9.0f
        var sx = 0.0f
        var sy = 0.0f
        for (j in -1..1) {
            for (i in -1..1) {
                val cx = ix + i
                val cy = iy + j
                val fx = cx.toFloat() + 0.15f + 0.7f * hash(cx, cy, seed)
                val fy = cy.toFloat() + 0.15f + 0.7f * hash(cx, cy, seed + 1)
                val dx = fx - x
                val dy = fy - y
                val d = sqrt((dx * dx + dy * dy).toDouble()).toFloat()
                if (d < d1) {
                    d2 = d1
                    d1 = d
                    sx = fx
                    sy = fy
                } else if (d < d2) {
                    d2 = d
                }
            }
        }
        out[0] = d1
        out[1] = d2
        out[2] = sx
        out[3] = sy
    }

    private fun smoothLine(d: Float, width: Float): Float {
        val dist = min(d, STRIPE - d)
        return clamp01(width * 0.5f + 0.5f - dist)
    }

    private fun mod(a: Float, m: Float): Float {
        val r = a % m
        return if (r < 0.0f) r + m else r
    }

    private fun hash(x: Int, y: Int, seed: Int): Float {
        var h = x * 374761393 + y * 668265263 + seed * 1442695041
        h = (h xor (h ushr 13)) * 1274126177
        h = h xor (h ushr 16)
        return (h and 0xFFFFFF).toFloat() / 1.6777216E7f
    }

    private fun noise(x: Float, y: Float, seed: Int): Float {
        val ix = floor(x.toDouble()).toInt()
        val iy = floor(y.toDouble()).toInt()
        var fx = x - ix.toFloat()
        var fy = y - iy.toFloat()
        fx = fx * fx * (3.0f - 2.0f * fx)
        fy = fy * fy * (3.0f - 2.0f * fy)
        val a = hash(ix, iy, seed)
        val b = hash(ix + 1, iy, seed)
        val c = hash(ix, iy + 1, seed)
        val d = hash(ix + 1, iy + 1, seed)
        return lerp(lerp(a, b, fx), lerp(c, d, fx), fy)
    }

    private fun luma(c: Int): Float =
        (0.299f * ((c shr 16) and 0xFF).toFloat() + 0.587f * ((c shr 8) and 0xFF).toFloat() + 0.114f * (c and 0xFF).toFloat()) / 255.0f

    private fun hsv(c: Int): FloatArray {
        val r = ((c shr 16) and 0xFF).toFloat() / 255.0f
        val g = ((c shr 8) and 0xFF).toFloat() / 255.0f
        val b = (c and 0xFF).toFloat() / 255.0f
        val most = max(r, max(g, b))
        val least = min(r, min(g, b))
        val d = most - least
        var hue = 0.0f
        if (d > 1.0E-5f) {
            hue = if (most == r) {
                (g - b) / d / 6.0f
            } else if (most == g) {
                ((b - r) / d + 2.0f) / 6.0f
            } else {
                ((r - g) / d + 4.0f) / 6.0f
            }
            if (hue < 0.0f) {
                hue += 1.0f
            }
        }
        return floatArrayOf(hue, if (most <= 1.0E-5f) 0.0f else d / most, most)
    }

    private fun rgb(hue: Float, s: Float, v: Float): Int {
        val i = floor((hue * 6.0f).toDouble()).toInt()
        val f = hue * 6.0f - i.toFloat()
        val p = v * (1.0f - s)
        val q = v * (1.0f - f * s)
        val t = v * (1.0f - (1.0f - f) * s)
        val r: Float
        val g: Float
        val b: Float
        when ((i % 6 + 6) % 6) {
            0 -> {
                r = v
                g = t
                b = p
            }
            1 -> {
                r = q
                g = v
                b = p
            }
            2 -> {
                r = p
                g = v
                b = t
            }
            3 -> {
                r = p
                g = q
                b = v
            }
            4 -> {
                r = t
                g = p
                b = v
            }
            else -> {
                r = v
                g = p
                b = q
            }
        }
        return 0xFF000000.toInt() or (Math.round(r * 255.0f) shl 16) or (Math.round(g * 255.0f) shl 8) or Math.round(b * 255.0f)
    }

    private fun argb(a: Int, r: Float, g: Float, b: Float): Int =
        (max(0, min(255, a)) shl 24) or (clamp255(r) shl 16) or (clamp255(g) shl 8) or clamp255(b)

    private fun clamp255(v: Float): Int = if (v <= 0.0f) 0 else if (v >= 255.0f) 255 else Math.round(v)

    private fun clamp01(v: Float): Float = if (v < 0.0f) 0.0f else if (v > 1.0f) 1.0f else v

    private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t

    private class Key(val source: ResourceLocation, val look: BodyLook, val params: IntArray) {
        private val hash = (source.hashCode() * 31 + look.ordinal) * 31 + params.contentHashCode()

        override fun equals(other: Any?): Boolean =
            other is Key && other.hash == hash && other.look == look && other.source == source && other.params.contentEquals(params)

        override fun hashCode(): Int = hash
    }

    private class Entry {
        @Volatile
        var levels: Array<IntArray>? = null

        @Volatile
        var failed = false

        var width = 0
        var height = 0
        var texture = -1
    }

    private class Faces(kind: Int, private val w: Int, private val h: Int) {
        private val owner = IntArray(w * h).apply { fill(-1) }
        private val rects = ArrayList<FloatArray>()

        init {
            val sx = w.toFloat() / 64.0f
            val sy = h.toFloat() / (if (kind == ARMOR_1 || kind == ARMOR_2 || kind == CAPE || h == 32) 32.0f else 64.0f)
            val uv = FloatArray(4)
            val boxes = ArrayList<PlayerModel.Box>()
            when (kind) {
                CAPE -> boxes.add(PlayerModel.CAPE)
                ARMOR_1, ARMOR_2 -> {
                    for (part in 0 until 6) {
                        boxes.add(PlayerModel.armor(part, kind == ARMOR_2))
                    }
                    boxes.add(PlayerModel.HELMET_OVERLAY)
                }
                else -> for (part in 0 until 6) {
                    boxes.add(PlayerModel.base(part, kind == SKIN_SLIM))
                    boxes.add(PlayerModel.wear(part, kind == SKIN_SLIM))
                }
            }
            for (b in boxes) {
                for (f in 0 until 6) {
                    PlayerModel.faceUV(b, f, uv)
                    val u1 = min(uv[0], uv[2]) * sx
                    val u2 = max(uv[0], uv[2]) * sx
                    val v1 = min(uv[1], uv[3]) * sy
                    val v2 = max(uv[1], uv[3]) * sy
                    if (u2 - u1 < 0.5f || v2 - v1 < 0.5f) {
                        continue
                    }
                    val id = rects.size
                    rects.add(floatArrayOf(u1, v1, u2, v2))
                    var y = floor(v1.toDouble()).toInt()
                    while (y.toDouble() < ceil(v2.toDouble()) && y < h) {
                        var x = floor(u1.toDouble()).toInt()
                        while (x.toDouble() < ceil(u2.toDouble()) && x < w) {
                            if (x >= 0 && y >= 0 && owner[y * w + x] < 0) {
                                owner[y * w + x] = id
                            }
                            x++
                        }
                        y++
                    }
                }
            }
        }

        fun same(ax: Int, ay: Int, bx: Int, by: Int): Boolean = owner[ay * w + ax] == owner[by * w + bx]

        fun edgeDistance(px: Float, py: Float): Float {
            val x = min(w - 1, max(0, px.toInt()))
            val y = min(h - 1, max(0, py.toInt()))
            val id = owner[y * w + x]
            if (id < 0) {
                return 99.0f
            }
            val r = rects[id]
            return min(min(px - r[0], r[2] - px), min(py - r[1], r[3] - py))
        }

        fun sampleInFace(src: IntArray, srcW: Int, srcH: Int, sx: Int, sy: Int, cx: Float, cy: Float): Int {
            val id = owner[sy * srcW + sx]
            var x = cx.toInt()
            var y = cy.toInt()
            if (id >= 0) {
                val r = rects[id]
                x = max(r[0], min(r[2] - 0.01f, cx)).toInt()
                y = max(r[1], min(r[3] - 0.01f, cy)).toInt()
            }
            x = max(0, min(srcW - 1, x))
            y = max(0, min(srcH - 1, y))
            val c = src[y * srcW + x]
            return if ((c ushr 24) < 128) src[sy * srcW + sx] else c
        }
    }
}
