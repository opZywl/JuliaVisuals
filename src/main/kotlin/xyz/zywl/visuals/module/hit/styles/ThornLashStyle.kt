/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.hit.styles

import java.util.ArrayDeque
import java.util.Locale
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import xyz.zywl.visuals.core.Core
import xyz.zywl.visuals.fx.Basis
import xyz.zywl.visuals.fx.FxFrame
import xyz.zywl.visuals.fx.kit.Chains
import xyz.zywl.visuals.fx.kit.Vines
import xyz.zywl.visuals.fx.pass.FxPass
import xyz.zywl.visuals.module.hit.HitEffectModule
import xyz.zywl.visuals.module.hit.HitFx
import xyz.zywl.visuals.module.hit.HitStyle
import xyz.zywl.visuals.module.hit.HitStyleBase
import xyz.zywl.visuals.render.Camera
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.render.Vfx
import xyz.zywl.visuals.render.material.Finish
import xyz.zywl.visuals.render.material.Material
import xyz.zywl.visuals.render.material.MeshBatch
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.SliderSetting

class ThornLashStyle(module: HitEffectModule) : HitStyleBase(
    module,
    HitStyle.THORN_LASH,
    0.9f,
    ColorSetting("thornlash.color", "Vines", "The bramble's bark.", ColorSetting.Mode.STATIC, BARK, 0xFF3A2A1C.toInt(), 1.0),
) {
    init {
        signature(color, BARK)
    }

    @JvmField
    val tipColor: ColorSetting = setting(
        ColorSetting("thornlash.tips", "Thorn Tips", "The thorns' pale tips.", ColorSetting.Mode.STATIC, TIP, 0xFFFFF4E8.toInt(), 1.0).secondary(),
    ).also { signature(it, TIP) }

    @JvmField
    val petalColor: ColorSetting = setting(
        ColorSetting("thornlash.petals", "Petals", "The rose petals (and a crit's rose).", ColorSetting.Mode.STATIC, ROSE_RED, 0xFF5E0A1A.toInt(), 1.0).secondary(),
    ).also { signature(it, ROSE_RED) }

    @JvmField
    val vines: SliderSetting = look(setting(SliderSetting("thornlash.vines", "Vines", "How many vines lash out.", 1.0, 4.0, 3.0, 1.0)))

    @JvmField
    val thornDensity: SliderSetting =
        setting(SliderSetting("thornlash.thorns", "Thorn Density", "How thick with thorns the vines are.", 0.0, 100.0, 60.0, 5.0).unit("%"))

    @JvmField
    val coilTurns: SliderSetting = setting(SliderSetting("thornlash.turns", "Coil Turns", "How many times the vines wind round.", 0.5, 2.0, 1.0, 0.1).unit("x"))

    @JvmField
    val petals: SliderSetting = look(setting(SliderSetting("thornlash.petalCount", "Petals", "How many petals burst out as it snaps.", 0.0, 30.0, 14.0, 1.0)))

    @JvmField
    val drift: SliderSetting = setting(
        SliderSetting("thornlash.drift", "Petal Drift", "How much the petals drift on the wind (Ambience's, when it's on).", 0.0, 100.0, 40.0, 5.0).unit("%"),
    )

    private val kit = Vines(MAX_VINES * POINTS)
    private val coil = Basis()
    private val wind = FloatArray(3)
    private val point = DoubleArray(3)
    private val pool = ArrayDeque<State>()

    override fun start(fx: HitFx) {
        val s = pool.poll() ?: State()
        s.snapped = false
        s.snapAt = 0.0f
        s.splinters = 0
        s.petals = 0
        s.ground = fx.hit.groundY
        fx.data = s
    }

    override fun finish(fx: HitFx) {
        val s = fx.data
        if (s is State && pool.size < POOL) {
            pool.push(s)
        }
        fx.data = null
    }

    override fun passes(fx: HitFx): Int = FxPass.SOLID.bit()

    private fun frame(fx: HitFx) {
        val b = fx.basis
        val tip = 0.28 + max(0.0, -b.fy) * 0.6
        val st = sin(tip)
        val nx = b.fx * st
        val ny = cos(tip) + b.fy * st
        val nz = b.fz * st
        val nl = sqrt(nx * nx + ny * ny + nz * nz)
        coil.fx = nx / nl
        coil.fy = ny / nl
        coil.fz = nz / nl
        val d2 = -b.fx * coil.fx + -b.fy * coil.fy + -b.fz * coil.fz
        var tx = -b.fx - coil.fx * d2
        var ty = -b.fy - coil.fy * d2
        var tz = -b.fz - coil.fz * d2
        var tl = sqrt(tx * tx + ty * ty + tz * tz)
        if (tl < 1.0E-6) {
            tx = -b.rx
            ty = -b.ry
            tz = -b.rz
            tl = 1.0
        }
        coil.rx = tx / tl
        coil.ry = ty / tl
        coil.rz = tz / tl
        coil.ux = coil.fy * coil.rz - coil.fz * coil.ry
        coil.uy = coil.fz * coil.rx - coil.fx * coil.rz
        coil.uz = coil.fx * coil.ry - coil.fy * coil.rx
    }

    private fun vinePoint(fx: HitFx, k: Int, count: Int, u: Double, loose: Double, pull: Double) {
        val turns = coilTurns.getFloat().toDouble()
        val dir = if (k % 2 == 0) 1.0 else -1.0
        val spread = k - (count - 1) * 0.5
        val a = spread * 0.35 + dir * u * turns * TWO_PI
        val r = radius(fx) * loose * (1.0 + 0.05 * sin(u * 19.0 + k * 2.3))
        val lift = (spread * 0.11 + dir * 0.09 * (u - 0.5)) * scale(fx)
        val c = cos(a)
        val s = sin(a)
        val x = fx.cx() + (coil.rx * c + coil.ux * s) * r + coil.fx * lift
        val y = fx.anchor.feetY() + height(fx) + (coil.ry * c + coil.uy * s) * r + coil.fy * lift
        val z = fx.cz() + (coil.rz * c + coil.uz * s) * r + coil.fz * lift
        val w = pull * max(0.0, 1.0 - u / 0.22)
        point[0] = x + (fx.ix() - x) * w
        point[1] = y + (fx.iy() - y) * w
        point[2] = z + (fx.iz() - z) * w
    }

    override fun renderPass(fx: HitFx, f: FxFrame, pass: FxPass) {
        val s = fx.data as State? ?: return
        val p = fx.progress()
        val opacity = fx.alpha() * (1.0f - Easing.smoothstep(0.85f, 1.0f, p))
        if (opacity <= 0.003f) {
            return
        }
        frame(fx)
        val cam = Vfx.camera()
        val count = min(MAX_VINES, vines.getInt())
        if (p >= SNAP - 0.02f && !s.snapped) {
            snap(fx, s, p, count)
        }
        val dt = (f.dt / max(0.25f, fx.timeScale)).toDouble()
        MeshBatch.begin(Material.CUSTOM, Finish.MATTE, fx.light, 0.1f + 0.55f * fx.night, NIGHT_RIM, true, true)
        val vineAlpha = if (p < HOLD) 1.0f else 1.0f - Easing.clamp01((p - HOLD) / (SNAP - HOLD))
        if (vineAlpha > 0.003f) {
            for (k in 0 until count) {
                vine(fx, f, cam, p, k, count, opacity * vineAlpha)
            }
        }
        if (s.snapped) {
            splinters(fx, f, s, p, opacity, dt)
        }
        MeshBatch.end()
        MeshBatch.begin(Material.CUSTOM, Finish.SATIN, fx.light, 0.1f + 0.25f * fx.night, NIGHT_RIM, false, true)
        if (vineAlpha > 0.003f) {
            thorns(fx, p, count, opacity * vineAlpha)
        }
        if (fx.crit) {
            rose(fx, f, p, opacity)
        }
        if (s.snapped) {
            petals(fx, f, s, p, opacity, dt)
        }
        MeshBatch.end()
    }

    private fun vine(fx: HitFx, f: FxFrame, cam: Camera, p: Float, k: Int, count: Int, opacity: Float) {
        val g = grown(p)
        val loose = looseness(p)
        val pull = if (p < WHIP) 1.0 - g else 0.0
        val thick = 0.036 * scale(fx)
        val at = k * POINTS
        val bark = color.getColor(k.toFloat() / max(1, count - 1))
        for (j in 0 until POINTS) {
            val u = g * j / (POINTS - 1.0)
            vinePoint(fx, k, count, u, loose, pull)
            val i = at + j
            kit.px[i] = f.rx(point[0])
            kit.py[i] = f.ry(point[1])
            kit.pz[i] = f.rz(point[2])
            val tip = Easing.clamp01((g - u) / 0.1 + if (g >= 1.0) 0.35 else 0.0).toDouble()
            val knots = sin(u * 41.0 + k * 3.1) * sin(u * 17.0 + k * 1.7)
            kit.rad[i] = thick * (1.0 - 0.35 * u) * (1.0 + 0.18 * knots) * max(0.15, tip)
            val c = ColorUtil.shade(bark, (0.88 + 0.16 * sin(u * 29.0 + k * 2.3)).toFloat())
            kit.col[i] = OPAQUE or (c and 0xFFFFFF)
            kit.keep[i] = fx.keep.cover(kit.px[i], kit.py[i], kit.pz[i])
        }
        kit.frames(at, POINTS, false, f.rx(fx.cx()), f.rz(fx.cz()))
        kit.tube(at, POINTS, false, cam, opacity)
    }

    private fun thorns(fx: HitFx, p: Float, count: Int, opacity: Float) {
        val density = thornDensity.getFloat() / 100.0f
        if (density <= 0.0f || p < WHIP * 0.5f) {
            return
        }
        val flare = if (p < COIL) 0.35 + 0.65 * Easing.outBack(Easing.clamp01((p - WHIP) / (COIL - WHIP)), 3.0f) else 1.0
        val tip = tipColor.getColor(0.5f)
        val g = grown(p)
        for (k in 0 until count) {
            val n = Math.round(density * 16.0f * coilTurns.getFloat())
            for (q in 0 until n) {
                val u = (q + 0.5 + 0.6 * (hash(k * 31 + q, 3) - 0.5)) / n
                if (u < 0.06 || u > g - 0.04) {
                    continue
                }
                val at = u / max(1.0E-6, g) * (POINTS - 1)
                val len = 0.075 * scale(fx) * flare * (0.8 + 0.4 * hash(k * 17 + q, 23))
                kit.thorn(k * POINTS, POINTS, at, TWO_PI * hash(k * 13 + q, 7), len, tip, 0.0, opacity)
            }
        }
    }

    private fun rose(fx: HitFx, f: FxFrame, p: Float, opacity: Float) {
        val open = Easing.outCubic(Easing.clamp01((p - (HOLD - 0.06f)) / 0.1411111f))
        if (open <= 0.0f || p > SNAP + 0.02f) {
            return
        }
        val b = fx.basis
        val x = f.rx(fx.ix() - b.fx * 0.08)
        val y = f.ry(fx.iy() - b.fy * 0.08)
        val z = f.rz(fx.iz() - b.fz * 0.08)
        val size = 0.11 * scale(fx) * (0.4 + 0.6 * open)
        val a = opacity * fx.keep.cover(x, y, z) * (1.0f - Easing.clamp01((p - SNAP) / 0.02f))
        kit.rose(fx.seed and 7, x, y, z, -b.fx, -b.fy, -b.fz, size, open.toDouble(), petalColor.getColor(0.5f) or OPAQUE, a)
    }

    private fun snap(fx: HitFx, s: State, p: Float, count: Int) {
        s.snapped = true
        s.snapAt = p
        val b = fx.basis
        s.splinters = if (fx.lod) 0 else min(MAX_SPLINTERS, 6 + 5 * count)
        for (i in 0 until s.splinters) {
            val id = fx.seed + i * 13
            vinePoint(fx, i % count, count, 0.08 + 0.9 * hash(id, 1), 1.15, 0.0)
            s.sx[i] = point[0]
            s.sy[i] = point[1]
            s.sz[i] = point[2]
            val ox = point[0] - fx.cx()
            val oz = point[2] - fx.cz()
            val ol = sqrt(ox * ox + oz * oz) + 1.0E-9
            val out = 1.2 + 1.4 * hash(id, 2)
            val along = 0.8 + 1.2 * hash(id, 3)
            s.svx[i] = ox / ol * out + b.fx * along
            s.svy[i] = 1.0 + 1.5 * hash(id, 4) + b.fy * along
            s.svz[i] = oz / ol * out + b.fz * along
            s.slen[i] = (0.04 + 0.05 * hash(id, 5)) * scale(fx)
            s.sspin[i] = 10.0 + 14.0 * hash(id, 6)
            val ax = hash(id, 7) - 0.5
            val ay = hash(id, 8) - 0.5
            val az = hash(id, 9) - 0.5
            val al = sqrt(ax * ax + ay * ay + az * az) + 1.0E-9
            s.saxis[i * 3] = ax / al
            s.saxis[i * 3 + 1] = ay / al
            s.saxis[i * 3 + 2] = az / al
        }
        s.petals = min(MAX_PETALS, Math.round(petals.getInt() * fx.density * (if (fx.crit) 2.0f else 1.0f)))
        for (i in 0 until s.petals) {
            val id = fx.seed + i * 29 + 7
            val fromRose = fx.crit && i < s.petals / 2
            if (fromRose) {
                point[0] = fx.ix() - b.fx * 0.08
                point[1] = fx.iy() - b.fy * 0.08
                point[2] = fx.iz() - b.fz * 0.08
            } else {
                vinePoint(fx, i % count, count, 0.1 + 0.85 * hash(id, 1), 1.1, 0.0)
            }
            s.px[i] = point[0]
            s.py[i] = point[1]
            s.pz[i] = point[2]
            val out = 1.6 + 1.2 * hash(id, 3)
            val along = 0.5 + 0.6 * hash(id, 4)
            val up = 0.6 + 0.9 * hash(id, 8)
            val cy = fx.anchor.feetY() + height(fx)
            var sx = (point[0] - fx.cx()) * b.rx + (point[1] - cy) * b.ry + (point[2] - fx.cz()) * b.rz
            var sy = (point[0] - fx.cx()) * b.ux + (point[1] - cy) * b.uy + (point[2] - fx.cz()) * b.uz
            var sl = sqrt(sx * sx + sy * sy)
            if (fromRose || sl < 0.12 * radius(fx)) {
                val around = hash(id, 2) * TWO_PI
                sx = cos(around)
                sy = sin(around)
                sl = 1.0
            }
            sx /= sl
            sy /= sl
            s.pvx[i] = (b.rx * sx + b.ux * sy) * out + b.fx * along
            s.pvy[i] = (b.ry * sx + b.uy * sy) * out + b.fy * along + up
            s.pvz[i] = (b.rz * sx + b.uz * sy) * out + b.fz * along
            s.pspin[i] = hash(id, 5) * TWO_PI
            s.ptumble[i] = hash(id, 6) * TWO_PI
            s.psize[i] = (0.05 + 0.03 * hash(id, 7)) * scale(fx)
            s.landed[i] = false
        }
    }

    private fun splinters(fx: HitFx, f: FxFrame, s: State, p: Float, opacity: Float, dt: Double) {
        val t = ((p - s.snapAt) * fx.life / max(0.25f, fx.timeScale)).toDouble()
        val fade = 1.0f - Easing.smoothstep(0.12f, 0.3f, t.toFloat())
        if (fade <= 0.003f) {
            return
        }
        val bark = ColorUtil.shade(color.getColor(0.5f), 0.8f)
        val w = 0.011 * scale(fx)
        for (i in 0 until s.splinters) {
            s.svy[i] -= SPLINTER_GRAVITY * dt
            s.sx[i] += s.svx[i] * dt
            s.sy[i] += s.svy[i] * dt
            s.sz[i] += s.svz[i] * dt
            if (s.sy[i] < s.ground + w) {
                s.sy[i] = s.ground + w
                s.svy[i] = abs(s.svy[i]) * 0.3
                s.svx[i] *= 0.6
                s.svz[i] *= 0.6
            }
            val x = f.rx(s.sx[i])
            val y = f.ry(s.sy[i])
            val z = f.rz(s.sz[i])
            val ang = s.sspin[i] * t
            val kx = s.saxis[i * 3]
            val ky = s.saxis[i * 3 + 1]
            val kz = s.saxis[i * 3 + 2]
            val upright = abs(ky) < 0.9
            var ex = if (upright) -kz else 0.0
            var ey = if (upright) 0.0 else kz
            var ez = if (upright) kx else -ky
            val el = sqrt(ex * ex + ey * ey + ez * ez) + 1.0E-9
            ex /= el
            ey /= el
            ez /= el
            val fx2 = ky * ez - kz * ey
            val fy2 = kz * ex - kx * ez
            val fz2 = kx * ey - ky * ex
            val c = cos(ang)
            val sn = sin(ang)
            val ax = ex * c + fx2 * sn
            val ay = ey * c + fy2 * sn
            val az = ez * c + fz2 * sn
            val a = opacity * fade * fx.keep.cover(x, y, z)
            val col = (Math.round(255.0f * Easing.clamp01(a)) shl 24) or (bark and 0xFFFFFF)
            Chains.box(x, y, z, ax, ay, az, kx, ky, kz, ky * az - kz * ay, kz * ax - kx * az, kx * ay - ky * ax, s.slen[i] * 0.5, w, w * 0.7, col, 0.0f)
        }
    }

    private fun petals(fx: HitFx, f: FxFrame, s: State, p: Float, opacity: Float, dt: Double) {
        if (s.petals == 0) {
            return
        }
        val t = ((p - s.snapAt) * fx.life / max(0.25f, fx.timeScale)).toDouble()
        var wx = fx.basis.fx * 0.6
        var wz = fx.basis.fz * 0.6
        val ambience = if (fx.preview) null else Core.instance?.ambience
        if (ambience != null && ambience.windAt(fx.cx(), fx.cy(), fx.cz(), wind)) {
            wx = wind[0].toDouble()
            wz = wind[2].toDouble()
        }
        val amount = drift.getFloat() / 100.0
        val petal = petalColor.getColor(0.5f) or OPAQUE
        for (i in 0 until s.petals) {
            if (!s.landed[i]) {
                val flutter = sin(t * 9.0 + i * 1.7) * 0.9
                s.pvx[i] += ((wx * amount - s.pvx[i]) * PETAL_DRAG + flutter * cos(s.pspin[i])) * dt
                s.pvz[i] += ((wz * amount - s.pvz[i]) * PETAL_DRAG + flutter * sin(s.pspin[i])) * dt
                s.pvy[i] += (-PETAL_GRAVITY - s.pvy[i] * PETAL_DRAG * 0.6) * dt
                s.px[i] += s.pvx[i] * dt
                s.py[i] += s.pvy[i] * dt
                s.pz[i] += s.pvz[i] * dt
                s.pspin[i] += 3.0 * dt
                s.ptumble[i] += (5.0 + 3.0 * sin(i * 2.1)) * dt
                if (s.py[i] < s.ground + 0.01) {
                    s.py[i] = s.ground + 0.01
                    s.landed[i] = true
                    s.ptumble[i] = 0.0
                }
            }
            val x = f.rx(s.px[i])
            val y = f.ry(s.py[i])
            val z = f.rz(s.pz[i])
            val a = opacity * Easing.smoothstep(0.0f, 0.04f, t.toFloat()) * fx.keep.cover(x, y, z)
            kit.tumblingPetal(x, y, z, s.pspin[i], if (s.landed[i]) LYING else s.ptumble[i], s.psize[i], petal, a)
        }
    }

    override fun stateForTest(fx: HitFx): String? {
        val s = fx.data as State? ?: return null
        val p = fx.progress()
        val phase = when {
            p < WHIP -> "whipping out"
            p < COIL -> "coiling"
            p < HOLD -> "holding"
            p < SNAP -> "snapping"
            else -> "petals"
        }
        val landed = (0 until s.petals).count { s.landed[it] }
        return String.format(
            Locale.ROOT,
            "%s: %d vine(s) %.1f turn(s), grown %.2f, coil x%.2f; %d splinters, %d petals (%d landed); light %.2f, night %.2f",
            phase,
            min(MAX_VINES, vines.getInt()),
            coilTurns.getFloat(),
            grown(p),
            looseness(p),
            s.splinters,
            s.petals,
            landed,
            fx.light,
            fx.night,
        )
    }

    private class State {
        var snapped = false
        var snapAt = 0.0f
        var splinters = 0
        var petals = 0
        val sx = DoubleArray(MAX_SPLINTERS)
        val sy = DoubleArray(MAX_SPLINTERS)
        val sz = DoubleArray(MAX_SPLINTERS)
        val svx = DoubleArray(MAX_SPLINTERS)
        val svy = DoubleArray(MAX_SPLINTERS)
        val svz = DoubleArray(MAX_SPLINTERS)
        val slen = DoubleArray(MAX_SPLINTERS)
        val sspin = DoubleArray(MAX_SPLINTERS)
        val saxis = DoubleArray(MAX_SPLINTERS * 3)
        val px = DoubleArray(MAX_PETALS)
        val py = DoubleArray(MAX_PETALS)
        val pz = DoubleArray(MAX_PETALS)
        val pvx = DoubleArray(MAX_PETALS)
        val pvy = DoubleArray(MAX_PETALS)
        val pvz = DoubleArray(MAX_PETALS)
        val pspin = DoubleArray(MAX_PETALS)
        val ptumble = DoubleArray(MAX_PETALS)
        val psize = DoubleArray(MAX_PETALS)
        val landed = BooleanArray(MAX_PETALS)
        var ground = 0.0
    }

    private companion object {
        private const val WHIP = 0.13333334f
        private const val COIL = 0.35555556f
        private const val HOLD = 0.44444448f
        private const val SNAP = 0.5555556f
        private const val POINTS = 36
        private const val MAX_VINES = 4
        private const val MAX_PETALS = 60
        private const val MAX_SPLINTERS = 28
        private const val POOL = 8
        private const val NIGHT_RIM = 0xFFC9D4FF.toInt()
        private const val SPLINTER_GRAVITY = 12.0
        private const val PETAL_GRAVITY = 2.6
        private const val PETAL_DRAG = 1.4
        private const val LYING = 1.5707963
        private const val BARK = 0xFF1F2A20.toInt()
        private const val TIP = 0xFFE9D7C8.toInt()
        private const val ROSE_RED = 0xFFB3122E.toInt()
        private const val OPAQUE = 0xFF000000.toInt()

        private fun height(fx: HitFx): Double = max(fx.hit.height * 0.38, min(fx.hit.height * 0.72, fx.hit.offY))

        private fun radius(fx: HitFx): Double = fx.hit.width * 0.5 + 0.06

        private fun grown(p: Float): Double = Easing.outCubic(Easing.clamp01(p / WHIP)).toDouble()

        private fun looseness(p: Float): Double = when {
            p < WHIP -> 1.35
            p < COIL -> 1.0 + 0.35 * (1.0 - Easing.outBack(Easing.clamp01((p - WHIP) / (COIL - WHIP)), 2.6f))
            p < HOLD -> 1.0
            else -> 1.0 + 0.3 * Easing.outCubic(Easing.clamp01((p - HOLD) / (SNAP - HOLD)))
        }

        private fun hash(a: Int, b: Int): Double {
            var h = (a * 668265261) xor ((b + 374761393) * -1640531535)
            h = h xor (h ushr 15)
            h *= -2048144789
            h = h xor (h ushr 13)
            return (h ushr 8).toDouble() / 1.6777216E7
        }
    }
}
