/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.targetaura.effects

import java.util.Locale
import xyz.zywl.visuals.core.Core
import xyz.zywl.visuals.fx.kit.Vines
import xyz.zywl.visuals.fx.pass.FxPass
import xyz.zywl.visuals.module.targetaura.AuraEffect
import xyz.zywl.visuals.module.targetaura.EffectContext
import xyz.zywl.visuals.module.targetaura.EffectType
import xyz.zywl.visuals.module.targetaura.TargetAuraModule
import xyz.zywl.visuals.render.Camera
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.render.Textures
import xyz.zywl.visuals.render.Vfx
import xyz.zywl.visuals.render.material.Finish
import xyz.zywl.visuals.render.material.Material
import xyz.zywl.visuals.render.material.MeshBatch
import xyz.zywl.visuals.setting.BooleanSetting
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.SliderSetting

class ThornCrownEffect(module: TargetAuraModule) : AuraEffect(
    module, EffectType.THORN_CROWN, "thorncrown",
    ColorSetting("thorncrown.color", "Roses", "The roses blooming on the crown.", ColorSetting.Mode.STATIC, -5041618, -2078108, 1.0),
    true
) {
    private val kit = Vines(PATH_POINTS)
    private val px = kit.px
    private val py = kit.py
    private val pz = kit.pz
    private val rad = kit.rad
    private val col = kit.col
    private val keepK = kit.keep
    private val vineGrown = DoubleArray(MAX_VINES)
    private val strandPoints = IntArray(2)
    private val wind = FloatArray(3)
    private var s = 0.0
    private var radial = 0.0
    private var rootY = 0.0
    private var crownY = 0.0
    private var crownR = 0.0
    private var grow = 0.0
    private var crownGrow = 0.0
    private var bloom = 0.0
    private var wither = 0.0
    private var turn = 0.0
    private var swayX = 0.0
    private var swayZ = 0.0
    private var air = 0.0
    private var tiltX = 0.0
    private var tiltZ = 0.0
    private var vineCount = 0
    private var crownOn = false

    @JvmField val thornColor = setting(ColorSetting("thorncrown.thorn", "Thorn Tips", "The pale tips of the thorns.", ColorSetting.Mode.STATIC, -1452088, -1, 1.0).secondary())
    @JvmField val vineColor = setting(ColorSetting("thorncrown.vine", "Vines", "The dark bark of the vines.", ColorSetting.Mode.STATIC, -14734816, -12899812, 1.0))

    init {
        signature(thornColor, -1452088)
        signature(vineColor, -14734816)
    }

    @JvmField val vines = look(setting(SliderSetting("thorncrown.vines", "Vines", "How many vines climb the body.", 1.0, 4.0, 3.0, 1.0)))
    @JvmField val thornDensity = look(setting(SliderSetting("thorncrown.thornDensity", "Thorn Density", "How thorny the vines and the crown are.", 0.0, 100.0, 60.0, 5.0).unit("%")))
    @JvmField val roses = look(setting(SliderSetting("thorncrown.roses", "Roses", "Roses blooming on the crown.", 0.0, 6.0, 4.0, 1.0)))
    @JvmField val crown = setting(BooleanSetting("thorncrown.crown", "Crown", "The ring of thorns round the head; off: the vines only.", true))
    @JvmField val height = setting(SliderSetting("thorncrown.height", "Height", "How high the vines climb, as a share of the target's height.", 50.0, 120.0, 100.0, 5.0).unit("%"))
    @JvmField val sway = look(setting(SliderSetting("thorncrown.sway", "Wind Sway", "How much the vines sway in the wind.", 0.0, 100.0, 40.0, 5.0).unit("%")))
    @JvmField val petals = setting(BooleanSetting("thorncrown.petals", "Falling Petals", "Now and then a petal falls from a rose and drifts on the wind.", true))

    override fun render(c: EffectContext, pass: FxPass?) {
        if (pass == FxPass.SOLID) {
            val opacity = intensity(c)
            if (opacity <= 0.003f) {
                return
            }
            layout(c)
            paths(c)
            val cam = c.cam ?: Vfx.camera()
            val rim = 0.1f + 0.55f * c.night
            MeshBatch.begin(Material.CUSTOM, Finish.MATTE, c.light, rim, NIGHT_RIM, true, true)
            for (i in 0 until vineCount) {
                tube(i * VINE_POINTS, VINE_POINTS, false, cam, opacity)
            }
            if (crownOn) {
                for (k in 0 until 2) {
                    if (strandPoints[k] < 2) continue
                    tube(CROWN_AT + k * CROWN_POINTS, strandPoints[k], crownGrow >= 1.0, cam, opacity)
                }
            }
            MeshBatch.end()
            MeshBatch.begin(Material.CUSTOM, Finish.SATIN, c.light, 0.1f + 0.25f * c.night, NIGHT_RIM, false, true)
            thorns(opacity)
            if (crownOn) {
                roses(c, opacity)
            }
            MeshBatch.end()
        } else if (pass == FxPass.GLOW && c.night > 0.01f && crown.get()) {
            layout(c)
            nightHalo(c)
        }
    }

    private fun layout(c: EffectContext) {
        s = size(c).toDouble()
        radial = 0.8 + 0.2 * s
        vineCount = vines.getInt()
        crownOn = crown.get()
        val t = c.time
        wither = Easing.clamp01(c.outro).toDouble()
        grow = 0.06 + 0.94 * Easing.outCubic(Easing.clamp01(t / 0.5)).toDouble()
        crownGrow = Easing.outCubic(Easing.clamp01((t - 0.3) / 0.25)).toDouble()
        bloom = Easing.outCubic(Easing.clamp01((t - 0.5) / 0.2)).toDouble()
        turn = t * speed().toDouble() * Math.toRadians(6.0)
        air = Easing.smoothstep(0.05f, 0.4f, (c.y - c.groundY).toFloat()).toDouble()
        val ground = c.groundY - 0.04
        val top = (c.headTop.toDouble() - 0.09) * height.getFloat().toDouble() / 100.0
        val sink = Easing.inCubic(wither.toFloat()).toDouble() * (top + 0.35)
        rootY = ground + (c.y - 0.5 - ground) * air - sink
        crownY = c.y + top - sink
        crownR = radial * 0.38
        val ambience = if (c.preview) null else Core.instance?.ambience
        val wx: Double
        val wz: Double
        if (ambience != null && ambience.windAt(c.worldX, c.worldY + 1.0, c.worldZ, wind)) {
            wx = wind[0].toDouble()
            wz = wind[2].toDouble()
        } else {
            wx = 1.1 + 0.5 * Math.sin(t * 0.7)
            wz = 0.6 + 0.4 * Math.sin(t * 0.53 + 1.3)
        }
        val amount = sway.getFloat().toDouble() / 100.0
        swayX = clamp(wx / 5.0, -1.2, 1.2) * 0.17 * amount
        swayZ = clamp(wz / 5.0, -1.2, 1.2) * 0.17 * amount
        tiltX = swayX * 0.25
        tiltZ = swayZ * 0.25
    }

    private fun paths(c: EffectContext) {
        for (i in 0 until vineCount) {
            vinePath(c, i, c.time)
        }
        if (crownOn) {
            for (k in 0 until 2) {
                strandPath(c, k)
            }
        }
    }

    fun layoutForTest(c: EffectContext): String {
        layout(c)
        return String.format(Locale.ROOT, "roots %.2f and crown %.2f above the feet (the ground %.2f); grown %.2f, crown %.2f, bloom %.2f, wither %.2f", rootY - c.y, crownY - c.y, c.groundY - c.y, grow, crownGrow, bloom, wither)
    }

    private fun vinePhase(i: Int): Double =
        Math.PI * 2 * i.toDouble() / vineCount.toDouble() + 0.6 + 0.35 * hash(i, 11).toDouble()

    private fun vineTopAngle(i: Int): Double =
        vinePhase(i) + Math.PI * 2 * (1.0 + 0.25 * hash(i, 5).toDouble()) + turn

    private fun vinePath(c: EffectContext, i: Int, t: Double) {
        val at = i * VINE_POINTS
        val n = VINE_POINTS
        val phase = vinePhase(i)
        val turns = 1.0 + 0.25 * hash(i, 5).toDouble()
        val gust = 0.75 + 0.25 * Math.sin(t * 1.7 * speed().toDouble() + i.toDouble() * 1.9)
        val wob = 0.02 * sway.getFloat().toDouble() / 100.0 * Math.sin(t * 2.3 * speed().toDouble() + i.toDouble() * 2.7)
        val sxv = swayX * gust - swayZ * wob * 4.0
        val szv = swayZ * gust + swayX * wob * 4.0
        val thick = s * 0.03 * (1.0 - 0.45 * wither)
        val g = grow
        vineGrown[i] = g
        val bark0 = vineColor.getColor(0.0f)
        val bark1 = vineColor.getColor(1.0f)
        for (j in 0 until n) {
            val u = g * j.toDouble() / (n.toDouble() - 1.0)
            val kink = Math.sin(u * 53.0 + i.toDouble() * 4.1)
            val y = rootY + (crownY - rootY) * u * (1.25 - 0.25 * u) + 0.02 * Math.sin(u * 23.0 + i.toDouble() * 1.3) + 0.008 * kink
            val ang = phase + Math.PI * 2 * turns * u + turn * u * u * u
            val rr = radial * (0.36 + 0.13 * Math.exp(-sq((u - 0.6) / 0.28)) + 0.025 * Math.sin(u * 17.0 + i.toDouble() * 2.1) + 0.01 * kink)
            val bend = Math.sin(Math.PI * u)
            val p = at + j
            px[p] = c.x + Math.cos(ang) * rr + sxv * bend
            py[p] = y
            pz[p] = c.z + Math.sin(ang) * rr + szv * bend
            var tip = Easing.clamp01((g - u) / 0.08).toDouble()
            if (crownOn) {
                tip = Math.max(tip, crownGrow)
            }
            val knots = Math.sin(u * 41.0 + i.toDouble() * 3.1) * Math.sin(u * 17.0 + i.toDouble() * 1.7)
            rad[p] = thick * (1.0 - 0.4 * u) * (1.0 + 0.2 * knots) * tip
            var bark = if (vineColor.mode == ColorSetting.Mode.STATIC) bark0 else ColorUtil.lerp(bark0, bark1, u.toFloat())
            bark = ColorUtil.shade(bark, (0.9 + 0.16 * Math.sin(u * 29.0 + i.toDouble() * 2.3)).toFloat())
            if (wither > 0.0) {
                bark = ColorUtil.lerp(bark, WITHERED, (0.6 * wither).toFloat())
            }
            val a = (1.0 - air + air * Easing.smoothstep(0.0f, 0.5f, (y - rootY).toFloat()).toDouble()).toFloat()
            col[p] = (Math.round(255.0f * Easing.clamp01(a)) shl 24) or (bark and 0xFFFFFF)
            var k = c.keep.solid(px[p], y, pz[p])
            val face = Easing.smoothstep((c.y + c.headTop.toDouble() - 0.52).toFloat(), (c.y + c.headTop.toDouble() - 0.42).toFloat(), y.toFloat()) *
                (1.0f - Easing.smoothstep(0.93f, 0.99f, u.toFloat()))
            if (face > 0.0f) {
                k += (c.keep.face(px[p], y, pz[p]) - k) * face
            }
            keepK[p] = k
        }
        frames(c, at, n, false)
    }

    private fun strandPath(c: EffectContext, k: Int) {
        val at = CROWN_AT + k * CROWN_POINTS
        val closed = crownGrow >= 1.0
        val n = if (closed) CROWN_POINTS else Math.max(0, Math.min(CROWN_POINTS, Math.ceil(crownGrow * CROWN_POINTS.toDouble()).toInt() + 1))
        strandPoints[k] = n
        if (n < 2) {
            return
        }
        val start = vineTopAngle(0)
        val dir = if (k == 0) 1.0 else -1.0
        val span = if (closed) Math.PI * 2 else Math.PI * 2 * crownGrow
        val thick = s * 0.017 * (1.0 - 0.45 * wither)
        var bark = vineColor.getColor(0.5f)
        if (wither > 0.0) {
            bark = ColorUtil.lerp(bark, WITHERED, (0.6 * wither).toFloat())
        }
        for (j in 0 until n) {
            val f = if (closed) j.toDouble() / n.toDouble() else j.toDouble() / (n.toDouble() - 1.0)
            val a = start + dir * span * f
            val braid = 3.0 * (a - turn) + k.toDouble() * Math.PI
            val cos = Math.cos(a)
            val sin = Math.sin(a)
            val rr = crownR + 0.022 * s * Math.cos(braid)
            val p = at + j
            px[p] = c.x + cos * rr
            pz[p] = c.z + sin * rr
            py[p] = crownY + 0.03 * s * Math.sin(braid) + tiltX * cos + tiltZ * sin
            val tip = if (closed) 1.0 else Easing.clamp01((1.0 - f) * n.toDouble() / 3.0).toDouble()
            rad[p] = thick * tip
            col[p] = OPAQUE or (bark and 0xFFFFFF)
            keepK[p] = c.keep.solid(px[p], py[p], pz[p])
        }
        frames(c, at, n, closed)
    }

    private fun frames(c: EffectContext, at: Int, n: Int, closed: Boolean) {
        kit.frames(at, n, closed, c.x, c.z)
    }

    private fun tube(at: Int, n: Int, closed: Boolean, cam: Camera, opacity: Float) {
        kit.tube(at, n, closed, cam, opacity)
    }

    private fun thorns(opacity: Float) {
        val density = thornDensity.getFloat() / 100.0f
        if (density <= 0.0f) {
            return
        }
        val tipColor = thornColor.getColor(0.5f)
        for (i in 0 until vineCount) {
            val count = Math.round(density * 14.0f)
            for (q in 0 until count) {
                val u = (q.toDouble() + 0.5 + 0.7 * (hash(i * 31 + q, 3).toDouble() - 0.5)) / count.toDouble()
                if (u < 0.05 || u > vineGrown[i] - 0.04) continue
                val f = u / vineGrown[i] * 27.0
                thorn(i * VINE_POINTS, VINE_POINTS, f, Math.PI * 2 * hash(i * 17 + q, 7).toDouble(), 1.0, tipColor, opacity)
            }
        }
        if (crownOn) {
            val count = Math.round(density * 18.0f)
            for (q in 0 until count) {
                val k = q and 1
                val n = strandPoints[k]
                if (n < 2) continue
                val f = (q.toDouble() + 0.5 + 0.6 * (hash(q, 13).toDouble() - 0.5)) / count.toDouble() * CROWN_POINTS.toDouble()
                if (f > n.toDouble() - 1.5) continue
                thorn(CROWN_AT + k * CROWN_POINTS, n, f, (hash(q, 19).toDouble() - 0.5) * 2.2, 0.8, tipColor, opacity)
            }
        }
    }

    private fun thorn(at: Int, n: Int, f: Double, around: Double, scale: Double, tipColor: Int, opacity: Float) {
        val len = s * 0.055 * scale * (0.8 + 0.4 * hash((f * 7.0).toInt() + at, 23).toDouble()) * (1.0 - 0.4 * wither)
        kit.thorn(at, n, f, around, len, tipColor, wither, opacity)
    }

    private fun roses(c: EffectContext, opacity: Float) {
        val count = roses.getInt()
        if (count <= 0) {
            return
        }
        val t = c.time
        val bud = Easing.smoothstep(0.42f, 0.6f, t.toFloat())
        if (bud <= 0.0f) {
            return
        }
        val start = vineTopAngle(0)
        for (r in 0 until count) {
            val a = start + Math.PI * 2 * (r.toDouble() + 0.5) / count.toDouble()
            val cos = Math.cos(a)
            val sin = Math.sin(a)
            val breathe = 1.0 + 0.03 * Math.sin(t * speed().toDouble() * (Math.PI * 2) / 3.2 + r.toDouble() * 1.7)
            val size = s * 0.072 * (0.9 + 0.2 * hash(r, 9).toDouble()) * breathe * bud.toDouble() * (1.0 - 0.35 * wither)
            val ox = c.x + cos * (crownR + 0.012)
            val oy = crownY + 0.035 * s + tiltX * cos + tiltZ * sin
            val oz = c.z + sin * (crownR + 0.012)
            val axx = cos * 0.55
            val axy = 0.83
            val axz = sin * 0.55
            val a0 = opacity * c.keep.solid(ox, oy, oz)
            rose(c, r, ox, oy, oz, axx, axy, axz, size, bloom * (1.0 - 0.6 * wither), a0)
            if (!petals.get()) continue
            fallingPetal(c, r, ox, oy, oz, size, a0)
        }
    }

    private fun rose(c: EffectContext, r: Int, ox: Double, oy: Double, oz: Double, ax: Double, ay: Double, az: Double, size: Double, open: Double, opacity: Float) {
        var roseColor = color(c, r.toFloat() / Math.max(1, roses.getInt() - 1).toFloat())
        if (wither > 0.0) {
            roseColor = ColorUtil.lerp(roseColor, -14022128, (0.55 * wither).toFloat())
        }
        kit.rose(r, ox, oy, oz, ax, ay, az, size, open, roseColor, opacity)
    }

    private fun fallingPetal(c: EffectContext, r: Int, ox: Double, oy: Double, oz: Double, size: Double, opacity: Float) {
        if (size <= 1.0E-4) {
            return
        }
        val roseColor = color(c, r.toFloat() / Math.max(1, roses.getInt() - 1).toFloat()) or OPAQUE
        if (wither > 0.0) {
            for (q in 0 until 3) {
                val f = Easing.clamp01(wither * (1.15 - 0.12 * q.toDouble())).toDouble()
                val ph = r.toDouble() * 1.3 + q.toDouble() * 2.1
                val fx = ox + Math.cos(ph) * (0.05 + 0.12 * f) + swayX * 0.8 * f
                val fz = oz + Math.sin(ph) * (0.05 + 0.12 * f) + swayZ * 0.8 * f
                val fy = oy - 0.15 * f - 0.55 * f * f
                val a = opacity * (1.0f - (f * f).toFloat())
                tumblingPetal(fx, fy, fz, ph + f * 5.0, 1.0 + f * 4.0, size * 0.8, roseColor, a)
            }
            return
        }
        if (bloom < 1.0) {
            return
        }
        val period = 3.4
        val fall = 1.6
        val tau = (c.time * speed().toDouble() + hash(r, 29).toDouble() * period) % period
        if (tau >= fall) {
            return
        }
        val f = tau / fall
        val ph = hash(r, 31).toDouble() * (Math.PI * 2) + Math.floor((c.time * speed().toDouble() + hash(r, 29).toDouble() * period) / period) * 2.4
        val flutter = 0.07 * Math.sin(f * 9.0 + ph)
        val fx = ox + swayX * 1.4 * f + Math.cos(ph) * (0.06 + flutter)
        val fz = oz + swayZ * 1.4 * f + Math.sin(ph) * (0.06 + flutter)
        val fy = oy - 0.15 * f - 0.9 * f * f
        val a = opacity * Easing.smoothstep(0.0f, 0.08f, f.toFloat()) * (1.0f - Easing.smoothstep(0.62f, 1.0f, f.toFloat()))
        tumblingPetal(fx, fy, fz, ph + f * 3.0, 1.2 + f * 5.0, size * 0.8, roseColor, a)
    }

    private fun tumblingPetal(x: Double, y: Double, z: Double, spin: Double, tumble: Double, size: Double, color: Int, opacity: Float) {
        kit.tumblingPetal(x, y, z, spin, tumble, size, color, opacity)
    }

    private fun nightHalo(c: EffectContext) {
        val a = intensity(c) * c.night * 0.11f * crownGrow.toFloat() * (1.0 - wither).toFloat()
        if (a <= 0.003f) {
            return
        }
        val cc = alpha(NIGHT_RIM, a)
        val n = 10
        for (i in 0 until n) {
            val ang = turn + Math.PI * 2 * i.toDouble() / n.toDouble()
            Vfx.sprite(Textures.GLOW, c.x + Math.cos(ang) * crownR, crownY, c.z + Math.sin(ang) * crownR, (0.32f * s.toFloat()).toDouble(), 0.0f, cc)
        }
    }

    private companion object {
        const val MAX_VINES = 4
        const val VINE_POINTS = 28
        const val CROWN_POINTS = 44
        const val CROWN_AT = 112
        const val PATH_POINTS = 200
        const val NIGHT_RIM = -3549953
        const val WITHERED = -15856630
        const val OPAQUE = 0xFF000000.toInt()

        fun sq(v: Double): Double = v * v

        fun clamp(v: Double, lo: Double, hi: Double): Double = if (v < lo) lo else if (v > hi) hi else v
    }
}
