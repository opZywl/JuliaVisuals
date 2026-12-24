/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.render.material

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sqrt

internal object MatcapPainter {
    const val SIZE = 512
    private const val TOON_SHADOW = 0.42f
    private const val TOON_MID = 0.74f
    private const val TOON_LIT = 0.97f
    private const val TOON_EDGE1 = 0.05f
    private const val TOON_EDGE2 = 0.55f
    private val KEY = unit(0.38f, 0.78f, 0.5f)
    private val FILL = unit(-0.75f, 0.08f, 0.66f)
    private val KX = KEY[0]
    private val KY = KEY[1]
    private val KZ = KEY[2]
    private val FX = FILL[0]
    private val FY = FILL[1]
    private val FZ = FILL[2]
    private val ENV = ThreadLocal.withInitial { FloatArray(3) }

    fun look(m: Material): Look = when (m) {
        Material.GOLD -> Look().base(1.0f, 0.78f, 0.32f).metal(0.22f, 0.9f).rim(0.22f, 1.0f, 0.92f, 0.7f)
        Material.ROSE_GOLD -> Look().base(0.98f, 0.7f, 0.6f).metal(0.24f, 0.9f).rim(0.22f, 1.0f, 0.88f, 0.84f)
        Material.SILVER -> Look().base(0.95f, 0.95f, 0.94f).metal(0.16f, 1.0f).rim(0.2f, 1.0f, 1.0f, 1.0f)
        Material.CHROME -> Look().base(0.93f, 0.95f, 0.97f).metal(0.012f, 1.25f).rim(0.18f, 0.95f, 0.98f, 1.0f)
        Material.BRASS -> Look().base(0.88f, 0.7f, 0.36f).metal(0.42f, 0.7f).rim(0.2f, 1.0f, 0.92f, 0.7f)
        Material.BRONZE -> Look().base(0.8f, 0.5f, 0.3f).metal(0.36f, 0.75f).rim(0.2f, 1.0f, 0.86f, 0.7f)
        Material.IRON -> Look().base(0.66f, 0.67f, 0.69f).metal(0.62f, 0.5f).rim(0.22f, 0.92f, 0.95f, 1.0f)
        Material.OBSIDIAN -> Look().base(0.13f, 0.12f, 0.15f).dielectric(0.04f, 1.15f, 1.25f).rim(0.32f, 0.8f, 0.82f, 0.93f)
            .sheen(0.22f, 0.64f, 0.5f, 0.8f).apply { ambient = 0.05f }
        Material.PEARL -> Look().base(0.96f, 0.95f, 0.93f).dielectric(0.45f, 0.35f, 0.55f).rim(0.18f, 1.0f, 1.0f, 1.0f)
            .apply { iridescence = 0.55f }
        Material.JADE -> Look().base(0.38f, 0.72f, 0.54f).dielectric(0.32f, 0.6f, 0.55f).rim(0.16f, 0.86f, 1.0f, 0.9f)
            .apply { subsurface = 0.75f }
        Material.CUSTOM -> look(Finish.SATIN)
    }

    fun look(f: Finish): Look = when (f) {
        Finish.METALLIC -> Look().metal(0.38f, 0.95f).rim(0.3f, 1.0f, 1.0f, 1.0f).apply { whiteSpec = true }
        Finish.MATTE -> Look().dielectric(1.0f, 0.0f, 0.04f).rim(0.08f, 1.0f, 1.0f, 1.0f).apply { ambient = 0.2f }
        Finish.GLASS -> Look().dielectric(0.03f, 1.1f, 1.35f).rim(0.5f, 1.0f, 1.0f, 1.0f).apply { ambient = 0.08f }
        Finish.PEARLESCENT -> Look().dielectric(0.4f, 0.45f, 0.5f).rim(0.2f, 1.0f, 1.0f, 1.0f).apply { iridescence = 0.6f }
        Finish.TOON -> Look().apply {
            toon = true
            rim = 0.0f
        }
        Finish.SATIN -> Look().dielectric(0.5f, 0.35f, 0.35f).rim(0.18f, 1.0f, 1.0f, 1.0f)
    }

    fun paint(k: Look, size: Int, tintable: Boolean): IntArray {
        val px = IntArray(size * size)
        val out = FloatArray(6)
        for (y in 0 until size) {
            val ny = (y.toFloat() + 0.5f) / size.toFloat() * 2.0f - 1.0f
            for (x in 0 until size) {
                var sx = (x.toFloat() + 0.5f) / size.toFloat() * 2.0f - 1.0f
                var sy = ny
                var d2 = sx * sx + sy * sy
                if (d2 > 0.996f) {
                    val s = (0.998 / sqrt(d2.toDouble())).toFloat()
                    sx *= s
                    sy *= s
                    d2 = sx * sx + sy * sy
                }
                val nz = sqrt(max(0.0f, 1.0f - d2).toDouble()).toFloat()
                if (k.toon) {
                    toon(sx, sy, nz, 2.0f / size.toFloat(), out)
                } else {
                    shade(k, sx, sy, nz, out)
                }
                val r = out[0] + out[3]
                val g = out[1] + out[4]
                val b = out[2] + out[5]
                var a = 255
                if (tintable) {
                    val tinted = lum(out[0], out[1], out[2])
                    val white = lum(out[3], out[4], out[5])
                    a = Math.round(255.0f * clamp01(tinted / max(1.0E-4f, tinted + white)))
                }
                px[y * size + x] = (a shl 24) or (encode(r) shl 16) or (encode(g) shl 8) or encode(b)
            }
        }
        return px
    }

    private fun shade(k: Look, nx: Float, ny: Float, nz: Float, out: FloatArray) {
        val rx = 2.0f * nz * nx
        val ry = 2.0f * nz * ny
        val rz = 2.0f * nz * nz - 1.0f
        val graze = 1.0f - nz
        val g2 = graze * graze
        val g5 = g2 * g2 * graze
        val f0 = 0.04f + 0.96f * k.metal
        val fresnel = f0 + (1.0f - f0) * g5
        val e = ENV.get()
        env(rx, ry, rz, k.rough, e)
        val er = e[0]
        val eg = e[1]
        val eb = e[2]
        val wrap = k.subsurface * 0.6f
        val key = max(0.0f, (nx * KX + ny * KY + nz * KZ + wrap) / (1.0f + wrap))
        val fill = max(0.0f, (nx * FX + ny * FY + nz * FZ + wrap) / (1.0f + wrap))
        val diffuse = k.ambient + 0.84f * key + 0.2f * fill
        val rdl = max(0.0f, rx * KX + ry * KY + rz * KZ)
        val shininess = 8.0f + 700.0f * cube(1.0f - k.rough)
        val spec = rdl.toDouble().pow(shininess.toDouble()).toFloat() * k.spec * (1.0f + 1.6f * (1.0f - k.rough) * (1.0f - k.rough))
        var tr: Float
        var tg: Float
        var tb: Float
        var wr: Float
        var wg: Float
        var wb: Float
        if (k.metal >= 0.5f) {
            val refl = k.env * (0.12f + 0.88f * fresnel)
            tr = k.br * (er * refl + 0.04f * diffuse)
            tg = k.bg * (eg * refl + 0.04f * diffuse)
            tb = k.bb * (eb * refl + 0.04f * diffuse)
            if (k.whiteSpec) {
                wr = spec
                wg = spec
                wb = spec
            } else {
                tr += k.br * spec
                tg += k.bg * spec
                tb += k.bb * spec
                val tinted = spec * 0.22f
                wr = tinted
                wg = tinted
                wb = tinted
            }
        } else {
            val keep = 1.0f - fresnel * min(1.0f, k.env) * 0.6f
            tr = k.br * diffuse * keep
            tg = k.bg * diffuse * keep
            tb = k.bb * diffuse * keep
            val refl = fresnel * k.env
            wr = er * refl + spec
            wg = eg * refl + spec
            wb = eb * refl + spec
            if (k.subsurface > 0.0f) {
                val core = k.subsurface * 0.32f * nz * nz
                tr += k.br * core * 1.6f
                tg += k.bg * core * 1.6f
                tb += k.bb * core * 1.6f
            }
        }
        val rim = k.rim * g2 * graze
        wr += k.rimR * rim
        wg += k.rimG * rim
        wb += k.rimB * rim
        if (k.iridescence > 0.0f) {
            val hue = 0.58f + graze * 1.05f + ny * 0.12f
            val a = k.iridescence * graze.toDouble().pow(1.6).toFloat() * 0.75f
            wr += a * rainbow(hue)
            wg += a * rainbow(hue - 0.33333334f)
            wb += a * rainbow(hue - 0.6666667f)
        }
        if (k.sheen > 0.0f) {
            val a = k.sheen * g2
            wr += k.sheenR * a
            wg += k.sheenG * a
            wb += k.sheenB * a
        }
        out[0] = tr
        out[1] = tg
        out[2] = tb
        out[3] = wr
        out[4] = wg
        out[5] = wb
    }

    private fun toon(nx: Float, ny: Float, nz: Float, pixel: Float, out: FloatArray) {
        val key = nx * KX + ny * KY + nz * KZ
        val aa = pixel * 1.5f
        val b1 = smooth(TOON_EDGE1 - aa, TOON_EDGE1 + aa, key)
        val b2 = smooth(TOON_EDGE2 - aa, TOON_EDGE2 + aa, key)
        val tone = TOON_SHADOW + (TOON_MID - TOON_SHADOW) * b1 + (TOON_LIT - TOON_MID) * b2
        val rx = 2.0f * nz * nx
        val ry = 2.0f * nz * ny
        val rz = 2.0f * nz * nz - 1.0f
        val rdl = rx * KX + ry * KY + rz * KZ
        val hi = smooth(0.965f - aa * 2.0f, 0.965f + aa * 2.0f, rdl)
        val lit = decode(tone) * (1.0f - hi)
        val white = decode(0.985f) * hi
        out[0] = lit
        out[1] = lit
        out[2] = lit
        out[3] = white
        out[4] = white
        out[5] = white
    }

    private fun decode(screen: Float): Float {
        val t = min(0.995, max(0.0, screen.toDouble())).pow(2.2)
        return (-ln(1.0 - t) / 1.3).toFloat()
    }

    private fun env(rx: Float, ry: Float, rz: Float, rough: Float, o: FloatArray) {
        val up = smooth(0.0f, 0.8f, ry)
        val skyR = lerp(1.0f, 0.36f, up)
        val skyG = lerp(1.04f, 0.52f, up)
        val skyB = lerp(1.1f, 0.92f, up)
        val down = smooth(0.0f, -0.7f, ry)
        val gR = lerp(0.34f, 0.05f, down)
        val gG = lerp(0.3f, 0.045f, down)
        val gB = lerp(0.26f, 0.042f, down)
        val w = 0.012f + 0.75f * rough
        val t = smooth(-w, w, ry)
        val r = lerp(gR, skyR, t)
        val g = lerp(gG, skyG, t)
        val b = lerp(gB, skyB, t)
        val bw = 0.03f + 0.4f * rough
        val band = exp((-(ry / bw) * (ry / bw)).toDouble()).toFloat() * 0.45f / (1.0f + 8.0f * rough)
        val sx = rx + 0.45f
        val sy = ry - 0.52f
        val spread = 1.0f + 9.0f * rough
        val window = exp((-(sx * sx / (0.022f * spread) + sy * sy / (0.04f * spread))).toDouble()).toFloat() * 1.15f / (1.0f + 2.5f * rough)
        val behind = 0.88f + 0.12f * (1.0f - max(0.0f, rz))
        o[0] = (r + band + window) * behind
        o[1] = (g + band + window) * behind
        o[2] = (b + band * 1.05f + window) * behind
    }

    private fun rainbow(h: Float): Float {
        val wrapped = h - floor(h.toDouble()).toFloat()
        return 0.5f + 0.5f * cos(wrapped.toDouble() * PI * 2.0).toFloat()
    }

    private fun encode(c: Float): Int {
        val t = 1.0f - exp((-1.3f * max(0.0f, c)).toDouble()).toFloat()
        return Math.round(255.0f * t.toDouble().pow(0.45454545454545453).toFloat())
    }

    private fun lum(r: Float, g: Float, b: Float): Float = 0.2126f * r + 0.7152f * g + 0.0722f * b

    private fun cube(v: Float): Float = v * v * v

    private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t

    private fun smooth(e0: Float, e1: Float, x: Float): Float {
        val t = clamp01((x - e0) / (e1 - e0))
        return t * t * (3.0f - 2.0f * t)
    }

    private fun clamp01(v: Float): Float = if (v < 0.0f) 0.0f else if (v > 1.0f) 1.0f else v

    private fun unit(x: Float, y: Float, z: Float): FloatArray {
        val l = sqrt((x * x + y * y + z * z).toDouble()).toFloat()
        return floatArrayOf(x / l, y / l, z / l)
    }

    class Look {
        @JvmField
        var br = 1.0f

        @JvmField
        var bg = 1.0f

        @JvmField
        var bb = 1.0f

        @JvmField
        var metal = 0.0f

        @JvmField
        var rough = 0.3f

        @JvmField
        var spec = 0.6f

        @JvmField
        var env = 1.0f

        @JvmField
        var rim = 0.25f

        @JvmField
        var rimR = 1.0f

        @JvmField
        var rimG = 1.0f

        @JvmField
        var rimB = 1.0f

        @JvmField
        var ambient = 0.16f

        @JvmField
        var iridescence = 0.0f

        @JvmField
        var subsurface = 0.0f

        @JvmField
        var sheen = 0.0f

        @JvmField
        var sheenR = 0.0f

        @JvmField
        var sheenG = 0.0f

        @JvmField
        var sheenB = 0.0f

        @JvmField
        var whiteSpec = false

        @JvmField
        var toon = false

        fun base(r: Float, g: Float, b: Float): Look {
            br = linear(r)
            bg = linear(g)
            bb = linear(b)
            return this
        }

        fun metal(rough: Float, spec: Float): Look {
            metal = 1.0f
            this.rough = rough
            this.spec = spec
            return this
        }

        fun dielectric(rough: Float, spec: Float, env: Float): Look {
            metal = 0.0f
            this.rough = rough
            this.spec = spec
            this.env = env
            return this
        }

        fun rim(amount: Float, r: Float, g: Float, b: Float): Look {
            rim = amount
            rimR = linear(r)
            rimG = linear(g)
            rimB = linear(b)
            return this
        }

        fun sheen(amount: Float, r: Float, g: Float, b: Float): Look {
            sheen = amount
            sheenR = linear(r)
            sheenG = linear(g)
            sheenB = linear(b)
            return this
        }

        private fun linear(srgb: Float): Float = max(0.0f, srgb).toDouble().pow(2.2).toFloat()
    }
}
