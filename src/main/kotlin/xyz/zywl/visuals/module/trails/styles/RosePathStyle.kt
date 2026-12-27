/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.trails.styles

import java.util.Locale
import xyz.zywl.visuals.fx.Rng
import xyz.zywl.visuals.fx.kit.Vines
import xyz.zywl.visuals.fx.look.NearCamera
import xyz.zywl.visuals.fx.pass.FxPass
import xyz.zywl.visuals.fx.trail.GroundCache
import xyz.zywl.visuals.fx.trail.TrailAnchor
import xyz.zywl.visuals.module.trails.GroundLayout
import xyz.zywl.visuals.module.trails.PlayerTrail
import xyz.zywl.visuals.module.trails.TrailFrame
import xyz.zywl.visuals.module.trails.TrailStyle
import xyz.zywl.visuals.module.trails.TrailStyleBase
import xyz.zywl.visuals.module.trails.TrailsModule
import xyz.zywl.visuals.render.Camera
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.render.material.Finish
import xyz.zywl.visuals.render.material.Material
import xyz.zywl.visuals.render.material.MeshBatch
import xyz.zywl.visuals.setting.BooleanSetting
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.SliderSetting
import net.minecraft.client.Minecraft
import net.minecraft.util.MathHelper

class RosePathStyle(module: TrailsModule) : TrailStyleBase(
    module, TrailStyle.ROSE_PATH, spec().color("Vines", -14734816).signature(-15854577).size(0.03, 0.15, 0.085, 0.005).taper(25.0).length(1.5).anchor(TrailAnchor.FEET, true).along(TrailStyleBase.ColorAlong.BY_AGE).fade(TrailStyleBase.FadeCurve.LATE).windy()
) {
    @JvmField val thornColor: ColorSetting
    @JvmField val roseColor: ColorSetting
    @JvmField val stems: SliderSetting
    @JvmField val roses: SliderSetting
    @JvmField val thornDensity: SliderSetting
    @JvmField val wither: BooleanSetting
    @JvmField val petals: BooleanSetting
    private val ground = GroundCache()

    private val kit = Vines(1200)
    private val rng = Rng()
    private var drawnPieces = 0
    private var drawnRoses = 0
    private var drawnThorns = 0
    private var livePetals = 0
    private var counting = false

    init {
        roseColor = signatureColor("roseColor", "Roses", "The roses along the vine, and their petals.", -5041618, -10614246)
        thornColor = signatureColor("thornColor", "Thorn Tips", "The thorns' pale tips.", -1452088, -2840)
        doesNotApply(glow)
        stems = setting(SliderSetting("rose_path.stems", "Stems", "How many bramble stems twist round each other.", 1.0, 3.0, 2.0, 1.0))
        roses = setting(SliderSetting("rose_path.roses", "Roses", "How many roses bloom along the vine.", 0.0, 100.0, 40.0, 1.0).unit("%"))
        thornDensity = setting(SliderSetting("rose_path.thornDensity", "Thorn Density", "How thick with thorns the stems are.", 0.0, 100.0, 60.0, 1.0).unit("%"))
        wither = setting(BooleanSetting("rose_path.wither", "Wither Toward the Tail", "Toward its tail the vine darkens, thins and sinks into the ground, and the roses wilt.", true))
        petals = setting(BooleanSetting("rose_path.petals", "Falling Petals", "The roses drop their petals near the tail; they tumble to the ground and fade.", true))
    }

    protected override fun addLookTargets(out: MutableList<SliderSetting>) {
        out.add(thornDensity)
    }

    override fun passes(): Int {
        return FxPass.SOLID.bit()
    }

    override fun worksOnShots(): Boolean = false

    protected override fun newStore(): TrailStyleBase.Store {
        return Petals()
    }

    override fun update(f: TrailFrame) {
        val d = f.store(type) as Petals?
        if (d != null && d.n > 0) {
            val w = breeze(f, f.eyeX, f.eyeY, f.eyeZ, 0.0f)
            d.wx = w[0]
            d.wy = w[1]
            d.wz = w[2]
        }
        super.update(f)
    }

    override fun renderPass(p: PlayerTrail, f: TrailFrame, pass: FxPass) {
        counting = p.self && !p.ghost && !f.preview
        if (counting) {
            drawnThorns = 0
            drawnRoses = 0
            drawnPieces = 0
        }
        val s = p.shape
        if (s == null || s.runs == 0) {
            return
        }
        val mine = p.self && !f.preview && Minecraft.getMinecraft().gameSettings.thirdPersonView == 0
        val head = traveledAtHead(p)
        val step = if (p.reduced) 0.3 else if (p.self) 0.125 else 0.2
        for (k in 0 until s.runs) {
            if (GroundLayout.lay(this, p, f, k, head, size.getFloat(), step) < 2 || GroundLayout.pieces <= 0) continue
            vine(p, f, head, mine, spawnPass(pass))
        }
    }

    private fun vine(p: PlayerTrail, f: TrailFrame, head: Double, mine: Boolean, spawn: Boolean) {
        val pieces = GroundLayout.pieces
        val pa = GroundLayout.PIECE_FROM
        val pb = GroundLayout.PIECE_TO
        if (counting) {
            drawnPieces += pieces
        }
        val count = Math.max(1, Math.min(3, stems.getInt()))
        val withers = wither.get()
        val cam = f.cam
        for (pc in 0 until pieces) {
            for (q in pa[pc] until pb[pc]) {
                WANDER[q] = wander(GroundLayout.DIST[q])
            }
        }
        for (i in 0 until count) {
            for (pc in 0 until pieces) {
                for (q in pa[pc] until pb[pc]) {
                    stemPoint(i, count, q, head, withers, mine, cam)
                }
            }
        }
        val coarse = !p.self || p.reduced
        MeshBatch.begin(Material.CUSTOM, Finish.MATTE, matLight, 0.1f + 0.55f * night, -3549953, true, true)
        try {
            for (i in 0 until count) {
                for (pc in 0 until pieces) {
                    val at = i * 400 + pa[pc]
                    val n = pb[pc] - pa[pc]
                    kit.groundFrames(at, n)
                    kit.tube(at, n, false, cam, 1.0f, coarse)
                }
            }
        } finally {
            MeshBatch.end()
        }
        MeshBatch.begin(Material.CUSTOM, Finish.SATIN, matLight, 0.1f + 0.25f * night, -3549953, false, true)
        try {
            val dens = thornDensity.getFloat() / 100.0f
            if (dens > 0.0f) {
                val tipColor = slotColor(thornColor, 0.5f, f.colorTime) or ALPHA_MASK
                for (i in 0 until count) {
                    for (pc in 0 until pieces) {
                        thorns(p, i, pa[pc], pb[pc], head, dens, tipColor, withers)
                    }
                }
            }
            if (!p.reduced && roses.getFloat() > 0.0f) {
                val shed = spawn && petals.get() && !p.ghost
                for (pc in 0 until pieces) {
                    roses(p, f, pa[pc], pb[pc], head, count, withers, mine, cam, shed)
                }
            }
        } finally {
            MeshBatch.end()
        }
    }

    private fun stemPoint(i: Int, count: Int, q: Int, head: Double, withers: Boolean, mine: Boolean, cam: Camera) {
        val up: Double
        var across: Double
        val a = GroundLayout.DIST[q]
        val u = GroundLayout.SHARE[q]
        var w = if (withers) Easing.smoothstep(0.55f, 1.0f, u) else 0.0f
        val r = GroundLayout.WIDTH[q].toDouble() * 0.5 * (1.0 - 0.45 * w.toDouble()) * tip(head - a)
        if (count == 1) {
            across = sin(a * 1.7) * r * 0.8
            up = 0.0
        } else {
            val th = a * 4.0 + i.toDouble() * (Math.PI * 2) / count.toDouble()
            across = cos(th) * r * 1.8
            up = (1.0 + sin(th)) * 0.5 * r * 1.8
        }
        val sink = if (withers) Easing.smoothstep(0.8f, 1.0f, u).toDouble() else 0.0
        val idx = i * 400 + q
        across += WANDER[q]
        val x = GroundLayout.X[q] + GroundLayout.SIDE_X[q] * across
        val z = GroundLayout.Z[q] + GroundLayout.SIDE_Z[q] * across
        val y = GroundLayout.GROUND[q] + 0.01 + r + up - (2.2 * r + up) * sink
        kit.px[idx] = x
        kit.py[idx] = y
        kit.pz[idx] = z
        kit.rad[idx] = r
        val bark = ColorUtil.shade(ColorUtil.lerp(GroundLayout.COLOR[q], -15856630, 0.65f * w), (0.84 + 0.16 * sin(a * 9.0 + i.toDouble() * 2.3)).toFloat())
        kit.col[idx] = ColorUtil.mulAlpha(bark or ALPHA_MASK, GroundLayout.ALPHA[q])
        kit.keep[idx] = if (mine) NearCamera.dark(cam, x, y, z, 1.0f) else 1.0f
    }

    private fun thorns(p: PlayerTrail, i: Int, a: Int, b: Int, head: Double, dens: Float, tipColor: Int, withers: Boolean) {
        val rate = (1.2 + 5.0 * dens.toDouble()) * (if (p.reduced) 0.4 else if (p.self) 1.0 else 0.7)
        val gap = 1.0 / rate
        val thick = Math.sqrt(size.getFloat().toDouble() / 0.085) * p.widthScale.toDouble()
        val q0 = Math.floor(GroundLayout.DIST[a] / gap).toLong()
        val q1 = Math.ceil(GroundLayout.DIST[b - 1] / gap).toLong()
        var m = a
        for (q in q0..q1) {
            val qi = q.toInt()
            val at = (q.toDouble() + 0.7 * (Rng.hash(qi, 31 + i).toDouble() - 0.5)) * gap
            if (at <= GroundLayout.DIST[a] || at >= GroundLayout.DIST[b - 1] || head - at < 0.2) continue
            while (m < b - 2 && GroundLayout.DIST[m + 1] < at) {
                ++m
            }
            val fr = (at - GroundLayout.DIST[m]) / Math.max(1.0E-9, GroundLayout.DIST[m + 1] - GroundLayout.DIST[m])
            val u = GroundLayout.SHARE[m] + (GroundLayout.SHARE[m + 1] - GroundLayout.SHARE[m]) * fr.toFloat()
            val w = if (withers) Easing.smoothstep(0.55f, 1.0f, u) else 0.0f
            val around = (if ((qi and 1) == 0) 1 else -1).toDouble() * (0.35 + 0.9 * Rng.hash(qi, 37 + i).toDouble())
            val len = 0.1 * thick * (0.8 + 0.4 * Rng.hash(qi, 41 + i).toDouble()) * (1.0 - 0.4 * w.toDouble()) * tip(head - at)
            kit.thorn(i * 400 + a, b - a, (m - a).toDouble() + fr, around, len, tipColor, w.toDouble(), 1.0f)
            if (!counting) continue
            ++drawnThorns
        }
    }

    private fun roses(p: PlayerTrail, f: TrailFrame, a: Int, b: Int, head: Double, count: Int, withers: Boolean, mine: Boolean, cam: Camera, shed: Boolean) {
        val amount = roses.getFloat() / 100.0f
        val gap = 1.1 / (0.1 + 0.9 * amount.toDouble())
        val k = Math.sqrt(size.getFloat().toDouble() / 0.085) * p.widthScale.toDouble()
        val q0 = Math.floor(GroundLayout.DIST[a] / gap).toLong()
        val q1 = Math.ceil(GroundLayout.DIST[b - 1] / gap).toLong()
        var m = a
        for (q in q0..q1) {
            val qi = q.toInt()
            val at = (q.toDouble() + 0.6 * (Rng.hash(qi, 101).toDouble() - 0.5)) * gap
            if (at <= GroundLayout.DIST[a] || at >= GroundLayout.DIST[b - 1]) continue
            while (m < b - 2 && GroundLayout.DIST[m + 1] < at) {
                ++m
            }
            val fr = (at - GroundLayout.DIST[m]) / Math.max(1.0E-9, GroundLayout.DIST[m + 1] - GroundLayout.DIST[m])
            val t = fr.toFloat()
            val u = GroundLayout.SHARE[m] + (GroundLayout.SHARE[m + 1] - GroundLayout.SHARE[m]) * t
            val age = GroundLayout.AGE[m] + (GroundLayout.AGE[m + 1] - GroundLayout.AGE[m]) * t
            val alpha = GroundLayout.ALPHA[m] + (GroundLayout.ALPHA[m + 1] - GroundLayout.ALPHA[m]) * t
            val r = (GroundLayout.WIDTH[m] + (GroundLayout.WIDTH[m + 1] - GroundLayout.WIDTH[m]) * t).toDouble() * 0.5 * tip(head - at)
            val w = if (withers) Easing.smoothstep(0.6f, 0.95f, u) else 0.0f
            val open = Easing.outBack(Easing.clamp01((age - 0.05f) / 0.45f), 1.4f).toDouble()
            val sz = 0.16 * k * (0.85 + 0.3 * Rng.hash(qi, 103).toDouble()) * (0.3 + 0.7 * Math.min(1.0, open))
            val sx = GroundLayout.SIDE_X[m] + (GroundLayout.SIDE_X[m + 1] - GroundLayout.SIDE_X[m]) * t.toDouble()
            val sz2 = GroundLayout.SIDE_Z[m] + (GroundLayout.SIDE_Z[m + 1] - GroundLayout.SIDE_Z[m]) * t.toDouble()
            val side = (Rng.hash(qi, 107).toDouble() - 0.5) * 0.09 + wander(at)
            val sink = if (withers) Easing.smoothstep(0.8f, 1.0f, u).toDouble() else 0.0
            val x = GroundLayout.X[m] + (GroundLayout.X[m + 1] - GroundLayout.X[m]) * fr + sx * side
            val z = GroundLayout.Z[m] + (GroundLayout.Z[m + 1] - GroundLayout.Z[m]) * fr + sz2 * side
            val base = GroundLayout.GROUND[m] + (GroundLayout.GROUND[m + 1] - GroundLayout.GROUND[m]) * fr
            val y = base + 0.01 + r * (if (count > 1) 2.35 else 1.4) - (sz * 0.8 + r * 2.2) * sink
            val lean = (Rng.hash(qi, 109).toDouble() - 0.5) * 0.9
            val ax = sx * lean
            val ay = 1.0
            val az = sz2 * lean
            val al = Math.sqrt(ax * ax + ay * ay + az * az)
            val col = ColorUtil.lerp(slotColor(roseColor, Rng.hash(qi, 111), f.colorTime) or ALPHA_MASK, -15856630, 0.7f * w) or ALPHA_MASK
            val shown = if (mine) NearCamera.dark(cam, x, y, z, alpha) else alpha
            val f2 = shown
            if (shown > 0.01f) {
                kit.rose(qi and 7, x, y, z, ax / al, ay / al, az / al, sz, Math.min(1.1, open) * (1.0 - 0.35 * w.toDouble()), col, shown)
                if (counting) {
                    ++drawnRoses
                }
            }
            if (!shed || !(u >= 0.72f) || !(at > p.style!!.vars[p.side])) continue
            p.style!!.vars[p.side] = at
            shed(p, f, x, y, z, sz, col, alpha, qi)
        }
    }

    private fun shed(p: PlayerTrail, f: TrailFrame, x: Double, y: Double, z: Double, roseSize: Double, col: Int, alpha: Float, qi: Int) {
        val d = store<Petals>(f)!!
        var wx = x + f.viewX
        var wy = y + f.viewY
        var wz = z + f.viewZ
        val g = ground.surface(f.world, wx, wy, wz, 0.5, 3.0)
        val floor = ((if (g.isNaN()) wy - 3.0 else g) + 0.012).toFloat()
        val petal = ColorUtil.shade(ColorUtil.lerp(col, -15856630, 0.25f), Math.max(0.2f, matLight)) or ALPHA_MASK
        val count = 3 + (if (Rng.hash(qi, 113) > 0.6f) 1 else 0)
        rng.seed(qi, p.entityId)
        for (e in 0 until count) {
            if (module.piecesFull(f)) break
            val i = d.add()
            val ang = rng.next() * (Math.PI.toFloat() * 2)
            val out = 0.15f + rng.next() * 0.2f
            d.x[i] = wx + Math.cos(ang.toDouble()) * roseSize * 0.3
            d.y[i] = wy + roseSize * 0.25
            d.z[i] = wz + Math.sin(ang.toDouble()) * roseSize * 0.3
            d.vx[i] = Math.cos(ang.toDouble()).toFloat() * out
            d.vy[i] = 0.25f + rng.next() * 0.3f
            d.vz[i] = Math.sin(ang.toDouble()).toFloat() * out
            d.groundY[i] = floor
            d.age[i] = 0.0f
            d.life[i] = 4.0f
            d.landed[i] = -1.0f
            d.size[i] = (roseSize * (0.45 + 0.2 * rng.next().toDouble())).toFloat()
            d.alpha[i] = alpha
            d.spin[i] = rng.next() * (Math.PI.toFloat() * 2)
            d.spinRate[i] = rng.signed() * 2.5f
            d.phase[i] = rng.next() * (Math.PI.toFloat() * 2)
            d.rest[i] = 0.06f + rng.next() * 0.25f
            d.color[i] = petal
        }
    }

    override fun renderPiecesPass(f: TrailFrame, pass: FxPass) {
        val d = f.store(type) as Petals?
        livePetals = d?.n ?: 0
        if (d == null || d.n == 0 || pass != FxPass.SOLID) {
            return
        }
        MeshBatch.begin(Material.CUSTOM, Finish.SATIN, 1.0f, 0.1f, -3549953, false, true)
        try {
            for (i in 0 until d.n) {
                val x = d.x[i]
                val y = d.y[i]
                val z = d.z[i]
                val age = d.age[i]
                val a = d.alpha[i] * Easing.clamp01(age / 0.12f) * (1.0f - Easing.smoothstep(d.life[i] - 0.7f, d.life[i], age)) * f.nearFade(x, y, z) * f.fog(x, y, z)
                if (a <= 0.01f) continue
                val down = d.landed[i] >= 0.0f
                val flight = if (down) d.landed[i] else age
                val spin = (d.spin[i] + d.spinRate[i] * flight).toDouble()
                val tumble = if (down) d.rest[i].toDouble() else 0.9 * Math.sin(age.toDouble() * 5.0 + d.phase[i].toDouble())
                kit.tumblingPetal(x - f.viewX, y - f.viewY, z - f.viewZ, spin, tumble, d.size[i].toDouble(), d.color[i], a)
            }
        } finally {
            MeshBatch.end()
        }
    }

    override fun stateForTest(): String {
        return String.format(Locale.ROOT, "%d stem(s), roses %.0f%%, thorns %.0f%%, wither %s, petals %s; drawn: %d piece(s), %d rose(s), %d thorn(s); %d petal(s) falling or lying", stems.getInt(), roses.getFloat(), thornDensity.getFloat(), if (wither.get()) "on" else "off", if (petals.get()) "on" else "off", drawnPieces, drawnRoses, drawnThorns, livePetals)
    }

    private class Petals : TrailStyleBase.Store {
        val x = DoubleArray(160)
        val y = DoubleArray(160)
        val z = DoubleArray(160)
        val vx = FloatArray(160)
        val vy = FloatArray(160)
        val vz = FloatArray(160)
        val groundY = FloatArray(160)
        val age = FloatArray(160)
        val life = FloatArray(160)
        val landed = FloatArray(160)
        val size = FloatArray(160)
        val alpha = FloatArray(160)
        val spin = FloatArray(160)
        val spinRate = FloatArray(160)
        val phase = FloatArray(160)
        val rest = FloatArray(160)
        val color = IntArray(160)
        var n = 0
        var oldest = 0
        var wx = 0.0f
        var wy = 0.0f
        var wz = 0.0f

        fun add(): Int {
            if (n < 160) {
                return n++
            }
            val i = oldest
            oldest = (oldest + 1) % 160
            return i
        }

        override fun update(dt: Float) {
            if (dt <= 0.0f) {
                return
            }
            val drag = Math.exp(-1.6 * dt.toDouble()).toFloat()
            var w = 0
            for (i in 0 until n) {
                age[i] += dt
                if (age[i] >= life[i]) continue
                if (landed[i] < 0.0f) {
                    vx[i] *= drag
                    vz[i] *= drag
                    vy[i] = Math.max(-0.65f, vy[i] - 1.6f * dt)
                    val sway = Math.sin((age[i] * 4.2f + phase[i]).toDouble()).toFloat() * 0.18f
                    x[i] += ((vx[i] + wx + sway * Math.cos(phase[i].toDouble()).toFloat()) * dt).toDouble()
                    y[i] += ((vy[i] + wy) * dt).toDouble()
                    z[i] += ((vz[i] + wz + sway * Math.sin(phase[i].toDouble()).toFloat()) * dt).toDouble()
                    if (y[i] <= groundY[i].toDouble()) {
                        y[i] = groundY[i].toDouble()
                        landed[i] = age[i]
                        life[i] = age[i] + 1.1f
                    }
                }
                if (w != i) {
                    copy(i, w)
                }
                ++w
            }
            n = w
            oldest = 0
        }

        private fun copy(a: Int, b: Int) {
            x[b] = x[a]
            y[b] = y[a]
            z[b] = z[a]
            vx[b] = vx[a]
            vy[b] = vy[a]
            vz[b] = vz[a]
            groundY[b] = groundY[a]
            age[b] = age[a]
            life[b] = life[a]
            landed[b] = landed[a]
            size[b] = size[a]
            alpha[b] = alpha[a]
            spin[b] = spin[a]
            spinRate[b] = spinRate[a]
            phase[b] = phase[a]
            rest[b] = rest[a]
            color[b] = color[a]
        }

        override fun size(): Int {
            return n
        }

        override fun clear() {
            n = 0
            oldest = 0
        }
    }

    private companion object {
        const val ALPHA_MASK = -0x1000000
        const val TWO_PI = Math.PI * 2
        const val STEP = 0.125
        const val OTHERS_STEP = 0.2
        const val FAR_STEP = 0.3
        const val MAX_STEMS = 3
        const val MAX_LAID = 400
        const val TWIST = 4.0
        const val WIND = 1.8
        const val SIZE_DEFAULT = 0.085
        const val ROSE = 0.16
        const val THORN = 0.1
        const val WITHER_FROM = 0.55f
        const val SHED_AT = 0.72f
        const val SINK_FROM = 0.8f
        const val MAX_PETALS = 160
        const val NIGHT_RIM = -3549953
        const val PETAL_GRAVITY = 1.6f
        const val PETAL_FALL = 0.65f
        const val PETAL_LIE = 1.1f
        val WANDER = DoubleArray(400)

        private fun wander(a: Double): Double {
            return sin(a * 0.83 + 1.3) * 0.035 + sin(a * 2.1) * 0.012
        }

        private fun sin(x: Double): Double {
            return MathHelper.sin((x - Math.PI * 2 * Math.floor(x / (Math.PI * 2))).toFloat()).toDouble()
        }

        private fun cos(x: Double): Double {
            return MathHelper.cos((x - Math.PI * 2 * Math.floor(x / (Math.PI * 2))).toFloat()).toDouble()
        }

        private fun tip(along: Double): Double {
            return 0.3 + 0.7 * Easing.smoothstep(0.0f, 0.6f, along.toFloat()).toDouble()
        }
    }
}
