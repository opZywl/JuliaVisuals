/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.trails.styles

import java.util.Locale
import xyz.zywl.visuals.fx.Rng
import xyz.zywl.visuals.fx.kit.Clockwork
import xyz.zywl.visuals.fx.pass.FxPass
import xyz.zywl.visuals.fx.trail.GroundCache
import xyz.zywl.visuals.fx.trail.TrailAnchor
import xyz.zywl.visuals.module.trails.PlayerTrail
import xyz.zywl.visuals.module.trails.TrailFrame
import xyz.zywl.visuals.module.trails.TrailStyle
import xyz.zywl.visuals.module.trails.TrailStyleBase
import xyz.zywl.visuals.module.trails.TrailsModule
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.render.RenderState
import xyz.zywl.visuals.render.Textures
import xyz.zywl.visuals.render.Vfx
import xyz.zywl.visuals.render.material.Finish
import xyz.zywl.visuals.render.material.Material
import xyz.zywl.visuals.render.material.MeshBatch
import xyz.zywl.visuals.setting.BooleanSetting
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.Displayable
import xyz.zywl.visuals.setting.ModeSetting
import xyz.zywl.visuals.setting.SliderSetting

class CogsStyle(module: TrailsModule) : TrailStyleBase(
    module, TrailStyle.COGS,
    spec().color("Tint", -3562422).signature(-993910).length(1.8).anchor(TrailAnchor.BACK, false),
) {
    @JvmField val material: ModeSetting<Material>
    @JvmField val finish: ModeSetting<Finish>
    @JvmField val glowColor: ColorSetting
    @JvmField val gearSize: SliderSetting
    @JvmField val clusters: BooleanSetting
    @JvmField val settle: BooleanSetting
    @JvmField val glints: BooleanSetting
    @JvmField val motion: ModeSetting<Motion>
    private val rng = Rng()
    private val ground = GroundCache()

    init {
        material = materialSetting(Material.BRASS, "What the gears are made of. Custom takes the Tint, with a finish.")
        finish = finishSetting(Finish.METALLIC, material)
        color.visibleWhen<ColorSetting> { material.get() == Material.CUSTOM }
        glowColor = signatureColor("glowColor", "Glow", "The glints on the teeth.", -6237, -15254)
        doesNotApply(size, glow)
        gearSize = setting(SliderSetting("cogs.gearSize", "Gear Size", "How big the gears are.", 50.0, 150.0, 100.0, 5.0).unit("%"))
        clusters = setting(BooleanSetting("cogs.clusters", "Clusters", "Two or three gears meshing together (off: single gears).", true))
        motion = setting(ModeSetting("cogs.motion", "Motion", "Ticking round like clockwork, or turning evenly.", Motion::class.java, Motion.CLOCKWORK).style(ModeSetting.Style.CHIPS))
        settle = setting(BooleanSetting("cogs.settle", "Settle on the Ground", "Gears that reach the ground roll a little and tick to a stop.", true))
        glints = setting(BooleanSetting("cogs.glints", "Glints", "Glints on the teeth as they turn.", true))
    }

    protected override fun addLookTargets(out: MutableList<SliderSetting>) {
        out.add(gearSize)
    }

    protected override fun newStore(): TrailStyleBase.Store {
        return Clusters()
    }

    override fun passes(): Int {
        val body = if (material.get().translucent(finish.get())) FxPass.TRANSLUCENT.bit() else FxPass.SOLID.bit()
        return if (glints.get()) body or FxPass.GLOW.bit() else body
    }

    override fun renderPass(p: PlayerTrail, f: TrailFrame, pass: FxPass) {
        if (p.ghost || !spawnPass(pass)) {
            return
        }
        val due = piecesDue(p, PER_BLOCK, 2)
        if (due == 0) {
            return
        }
        val d = store<Clusters>(f)!!
        val yaw = Math.toRadians(p.pose.bodyYaw.toDouble())
        val fx = (-Math.sin(yaw)).toFloat()
        val fz = Math.cos(yaw).toFloat()
        val life = lifeOf(p, PER_BLOCK, MAX_CLUSTERS, lengthNow(p.speed))
        for (i in 0 until due) {
            if (module.piecesFull(f) || crowded(p, d.n, MAX_CLUSTERS)) break
            placePiece(p, i)
            rng.seed((f.now * 4441.0).toInt() + i * 157 + p.entityId * 29)
            val x = p.headX - fx.toDouble() * 0.25 + (fz * rng.signed()).toDouble() * 0.2
            val y = p.headY + rng.signed().toDouble() * 0.1
            val z = p.headZ - fz.toDouble() * 0.25 - (fx * rng.signed()).toDouble() * 0.2
            if (f.nearFade(x, y, z) < 0.35f) continue
            val k = d.add()
            d.x[k] = x
            d.y[k] = y
            d.z[k] = z
            val back = 0.8f + rng.next() * 0.4f
            d.vx[k] = -fx * back + fz * rng.signed() * 0.25f
            d.vz[k] = -fz * back - fx * rng.signed() * 0.25f
            d.vy[k] = 0.5f + rng.next() * 0.4f
            d.born[k] = d.clock
            d.life[k] = life * (0.85f + rng.next() * 0.3f) + (if (settle.get()) 0.95f else 0.0f)
            d.alpha[k] = opacity.getFloat() / 100.0f * p.alpha
            val tilt = rng.signed().toDouble() * 0.5
            val swing = rng.signed().toDouble() * 0.4
            val axx = fz.toDouble() * Math.cos(swing) + fx.toDouble() * Math.sin(swing)
            val axz = (-fx).toDouble() * Math.cos(swing) + fz.toDouble() * Math.sin(swing)
            val axy = Math.sin(tilt)
            val l = Math.sqrt(axx * axx * Math.cos(tilt) * Math.cos(tilt) + axy * axy + axz * axz * Math.cos(tilt) * Math.cos(tilt))
            d.ax[k] = (axx * Math.cos(tilt) / l).toFloat()
            d.ay[k] = (axy / l).toFloat()
            d.az[k] = (axz * Math.cos(tilt) / l).toFloat()
            d.tumble[k] = rng.signed() * 0.8f
            d.landed[k] = -1.0f
            d.settles[k] = settle.get()
            val g = ground.surface(f.world, x, y, z, 0.5, 6.0)
            d.groundY[k] = if (g.isNaN()) Float.NaN else g.toFloat()
            d.radius[k] = GEAR * gearSize.getFloat() / 100.0f * (0.85f + rng.next() * 0.3f) * p.widthScale * near(p, f, x, y, z)
            d.phase[k] = rng.next() * 6.283f
            d.spin[k] = (if (rng.next() < 0.5f) 1.0f else -1.0f) * (0.9f + rng.next() * 0.5f)
            d.count[k] = if (p.reduced || !clusters.get()) 1 else 2 + (if (rng.next() < 0.45f) 1 else 0)
            d.tint[k] = tint
            d.seed[k] = (rng.next() * 10000.0f).toInt()
            d.far[k] = p.reduced
            d.self[k] = p.self
        }
    }

    private fun alphaOf(d: Clusters, i: Int, f: TrailFrame): Float {
        var age: Float = d.clock - d.born[i]
        val a = d.alpha[i] * Easing.clamp01(age / 0.1f) * (1.0f - Easing.smoothstep(d.life[i] - FADE, d.life[i], age))
        return a * f.nearFade(d.x[i], d.y[i], d.z[i]) * f.fog(d.x[i], d.y[i], d.z[i])
    }

    private fun driverTurn(d: Clusters, i: Int): Double {
        var age: Float = d.clock - d.born[i]
        val smooth = motion.get() == Motion.SMOOTH
        if (d.landed[i] >= 0.0f) {
            val since = d.clock - d.landed[i]
            val stop = 0.71999997f
            val slowed = if (since >= stop) stop * 0.5f else since - since * since / (2.0f * stop)
            age = d.landed[i] - d.born[i] + slowed
        }
        return d.phase[i].toDouble() + d.spin[i].toDouble() * Clockwork.ratchet(age.toDouble(), 0.22, 0.5235987755982988, smooth) * 1.0
    }

    override fun renderPiecesPass(f: TrailFrame, pass: FxPass) {
        val d = f.store(type) as Clusters?
        if (d == null || d.n == 0) {
            return
        }
        if (pass == FxPass.GLOW) {
            sparkle(f, d)
            return
        }
        val mat = material.get()
        batch(f, d, mat, pass, false)
        batch(f, d, Material.CUSTOM, pass, true)
    }

    private fun batch(f: TrailFrame, d: Clusters, m: Material, pass: FxPass, tinted: Boolean) {
        if ((0 until d.n).none { (d.tint[it] != 0) == tinted }) {
            return
        }
        MeshBatch.begin(m, if (tinted) Finish.METALLIC else finish.get(), matLight, 0.2f, -1, true, pass == FxPass.SOLID)
        try {
            for (i in 0 until d.n) {
                if ((d.tint[i] != 0) != tinted) continue
                val a = alphaOf(d, i, f)
                if (a <= 0.01f) continue
                val col = if (tinted) d.tint[i] or ALPHA_MASK else if (m == Material.CUSTOM) color.getColor(0.5f) or ALPHA_MASK else -1
                cluster(f, d, i, ColorUtil.mulAlpha(col, a))
            }
        } finally {
            MeshBatch.end()
        }
    }

    private fun cluster(f: TrailFrame, d: Clusters, i: Int, col: Int) {
        var ax = d.ax[i].toDouble()
        var ay = d.ay[i].toDouble()
        var az = d.az[i].toDouble()
        if (d.landed[i] >= 0.0f) {
            val lie = Easing.outCubic(Easing.clamp01((d.clock - d.landed[i]) / ROLL))
            ay = ay * (1.0f - lie).toDouble() + lie.toDouble()
            ax *= (1.0f - lie).toDouble()
            az *= (1.0f - lie).toDouble()
            val l = Math.sqrt(ax * ax + ay * ay + az * az)
            ax /= l
            ay /= l
            az /= l
        }
        val sideways = Math.abs(ay) < 0.9
        var ex = if (sideways) -az else 1.0
        var ey = 0.0
        var ez = if (sideways) ax else 0.0
        val el = Math.sqrt(ex * ex + ey * ey + ez * ez)
        ez /= el
        ey /= el
        val gx = ay * ez - az * ey
        ex /= el
        val gy = az * ex - ax * ez
        val gz = ax * ey - ay * ex
        val cx = d.x[i] - f.viewX
        val cy = d.y[i] - f.viewY
        val cz = d.z[i] - f.viewZ
        val full = d.self[i] && !d.far[i] && cx * cx + cy * cy + cz * cz < FULL_WITHIN * FULL_WITHIN
        val turn = driverTurn(d, i)
        val teeth0 = TEETH[d.seed[i] % 3]
        val r0 = d.radius[i].toDouble()
        val m = Clockwork.module(r0, teeth0)
        gear(cx, cy, cz, ax, ay, az, r0, turn, teeth0, full, col, d.seed[i])
        for (k in 1 until d.count[i]) {
            val teeth = TEETH[(d.seed[i] / 3 + k) % 4]
            val r = Clockwork.tipRadius(m, teeth)
            val dist = Clockwork.meshDistance(m, teeth0, teeth)
            val ang = (d.seed[i] % 628).toDouble() / 100.0 + (k - 1).toDouble() * 2.3
            val ox = (ex * Math.cos(ang) + gx * Math.sin(ang)) * dist
            val oy = (ey * Math.cos(ang) + gy * Math.sin(ang)) * dist
            val oz = (ez * Math.cos(ang) + gz * Math.sin(ang)) * dist
            val towards = Clockwork.angleOf(ax, ay, az, ox, oy, oz)
            val t = Clockwork.meshed(turn, teeth0, teeth, towards)
            gear(cx + ox, cy + oy, cz + oz, ax, ay, az, r, t, teeth, full, col, d.seed[i] + k)
        }
    }

    private fun gear(x: Double, y: Double, z: Double, ax: Double, ay: Double, az: Double, r: Double, turn: Double, teeth: Int, full: Boolean, col: Int, seed: Int) {
        if (full) {
            Clockwork.gear(x, y, z, ax, ay, az, r, r * THICK.toDouble(), turn, teeth, if (teeth >= 12) 4 else 3, col, 0.0f)
        } else {
            Clockwork.kiteGear(x, y, z, ax, ay, az, r, r * THICK.toDouble(), turn, col)
        }
    }

    private fun sparkle(f: TrailFrame, d: Clusters) {
        RenderState.additive()
        val time = f.now
        for (i in 0 until d.n) {
            if (d.far[i]) continue
            val run = time * 1.7 + (d.seed[i] % 97).toDouble() * 0.13
            val cyc = run - Math.floor(run)
            if (cyc > 0.18) continue
            val a = alphaOf(d, i, f) * Math.sin(Math.PI * cyc / 0.18).toFloat()
            if (a <= 0.02f) continue
            val r = d.radius[i].toDouble()
            val turn = driverTurn(d, i) + (d.seed[i] % 7).toDouble()
            var ax = d.ax[i].toDouble()
            var ay = d.ay[i].toDouble()
            var az = d.az[i].toDouble()
            var ex: Double = if (Math.abs(ay) < 0.9) -az else 1.0
            var ez: Double = if (Math.abs(ay) < 0.9) ax else 0.0
            val el = Math.sqrt(ex * ex + ez * ez)
            ez /= el
            val gx = ay * ez
            ex /= el
            val gy = az * ex - ax * ez
            val gz = -ay * ex
            val c = Math.cos(turn) * r * 0.9
            val s = Math.sin(turn) * r * 0.9
            val x = d.x[i] - f.viewX + ex * c + gx * s
            val y = d.y[i] - f.viewY + gy * s
            val z = d.z[i] - f.viewZ + ez * c + gz * s
            val col = slotColor(glowColor, 0.5f, f.colorTime)
            Vfx.sprite(Textures.SPARKLE, x, y, z, r * 1.1, (time * 2.0 + i.toDouble()).toFloat(), ColorUtil.mulAlpha(col, Math.min(1.0f, a)))
        }
    }

    override fun stateForTest(): String {
        return String.format(Locale.ROOT, "%s, gear %.0f%%, clusters %s, %s, settle %s, glints %s", material.get().displayName(), gearSize.getFloat(), if (clusters.get()) "on" else "off", motion.get().displayName(), if (settle.get()) "on" else "off", if (glints.get()) "on" else "off")
    }

    enum class Motion(private val label: String, private val help: String) : Displayable {
        CLOCKWORK("Clockwork", "Ticking round a tooth at a time"),
        SMOOTH("Smooth", "Turning evenly");

        override fun displayName(): String = label

        override fun description(): String = help
    }

    internal class Clusters : TrailStyleBase.Store {
        @JvmField val x = DoubleArray(MAX_CLUSTERS)
        @JvmField val y = DoubleArray(MAX_CLUSTERS)
        @JvmField val z = DoubleArray(MAX_CLUSTERS)
        @JvmField val vx = FloatArray(MAX_CLUSTERS)
        @JvmField val vy = FloatArray(MAX_CLUSTERS)
        @JvmField val vz = FloatArray(MAX_CLUSTERS)
        @JvmField val born = FloatArray(MAX_CLUSTERS)
        @JvmField val life = FloatArray(MAX_CLUSTERS)
        @JvmField val alpha = FloatArray(MAX_CLUSTERS)
        @JvmField val ax = FloatArray(MAX_CLUSTERS)
        @JvmField val ay = FloatArray(MAX_CLUSTERS)
        @JvmField val az = FloatArray(MAX_CLUSTERS)
        @JvmField val tumble = FloatArray(MAX_CLUSTERS)
        @JvmField val landed = FloatArray(MAX_CLUSTERS)
        @JvmField val groundY = FloatArray(MAX_CLUSTERS)
        @JvmField val radius = FloatArray(MAX_CLUSTERS)
        @JvmField val phase = FloatArray(MAX_CLUSTERS)
        @JvmField val spin = FloatArray(MAX_CLUSTERS)
        @JvmField val count = IntArray(MAX_CLUSTERS)
        @JvmField val tint = IntArray(MAX_CLUSTERS)
        @JvmField val seed = IntArray(MAX_CLUSTERS)
        @JvmField val far = BooleanArray(MAX_CLUSTERS)
        @JvmField val self = BooleanArray(MAX_CLUSTERS)
        @JvmField val settles = BooleanArray(MAX_CLUSTERS)
        @JvmField var n = 0
        @JvmField var oldest = 0
        @JvmField var clock = 0.0f

        @JvmName("add") internal fun add(): Int {
            if (n < MAX_CLUSTERS) {
                return n++
            }
            val i = oldest
            oldest = (oldest + 1) % MAX_CLUSTERS
            return i
        }

        override fun update(dt: Float) {
            clock += dt
            if (dt <= 0.0f) {
                return
            }
            val damp = Math.exp(-1.4 * dt.toDouble()).toFloat()
            var w = 0
            for (i in 0 until n) {
                if (clock - born[i] >= life[i]) continue
                if (landed[i] < 0.0f) {
                    vx[i] = vx[i] * damp
                    vz[i] = vz[i] * damp
                    vy[i] = vy[i] - 4.5f * dt
                    x[i] = x[i] + (vx[i] * dt).toDouble()
                    y[i] = y[i] + (vy[i] * dt).toDouble()
                    z[i] = z[i] + (vz[i] * dt).toDouble()
                    if (settles[i] && !groundY[i].isNaN() && y[i] - radius[i].toDouble() * 0.6 <= groundY[i].toDouble()) {
                        y[i] = (groundY[i] + radius[i] * 0.6f).toDouble()
                        landed[i] = clock
                    }
                } else {
                    val k = 1.0f - Easing.clamp01((clock - landed[i]) / ROLL)
                    x[i] = x[i] + (vx[i] * dt * k).toDouble()
                    z[i] = z[i] + (vz[i] * dt * k).toDouble()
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
            born[b] = born[a]
            life[b] = life[a]
            alpha[b] = alpha[a]
            ax[b] = ax[a]
            ay[b] = ay[a]
            az[b] = az[a]
            tumble[b] = tumble[a]
            landed[b] = landed[a]
            groundY[b] = groundY[a]
            radius[b] = radius[a]
            phase[b] = phase[a]
            spin[b] = spin[a]
            count[b] = count[a]
            tint[b] = tint[a]
            seed[b] = seed[a]
            far[b] = far[a]
            self[b] = self[a]
            settles[b] = settles[a]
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
        val TEETH = intArrayOf(10, 12, 14, 8)
        const val MAX_CLUSTERS = 96
        const val PER_BLOCK = 0.55
        const val GEAR = 0.15f
        const val THICK = 0.28f
        const val FULL_WITHIN = 5.0
        const val ROLL = 0.45f
        const val FADE = 0.5f
        const val ALPHA_MASK = -0x1000000
    }
}
