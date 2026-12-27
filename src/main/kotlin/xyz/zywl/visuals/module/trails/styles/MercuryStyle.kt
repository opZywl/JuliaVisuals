/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.trails.styles

import java.util.Locale
import net.minecraft.util.MathHelper
import xyz.zywl.visuals.fx.Rng
import xyz.zywl.visuals.fx.kit.Liquid
import xyz.zywl.visuals.fx.pass.FxPass
import xyz.zywl.visuals.fx.trail.GroundCache
import xyz.zywl.visuals.fx.trail.TrailAnchor
import xyz.zywl.visuals.module.trails.PlayerTrail
import xyz.zywl.visuals.module.trails.TrailFrame
import xyz.zywl.visuals.module.trails.TrailStyle
import xyz.zywl.visuals.module.trails.TrailStyleBase
import xyz.zywl.visuals.module.trails.TrailsModule
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.render.material.Finish
import xyz.zywl.visuals.render.material.Material
import xyz.zywl.visuals.render.material.MeshBatch
import xyz.zywl.visuals.setting.BooleanSetting
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.Displayable
import xyz.zywl.visuals.setting.ModeSetting
import xyz.zywl.visuals.setting.SliderSetting

class MercuryStyle(module: TrailsModule) : TrailStyleBase(
    module, TrailStyle.MERCURY,
    spec().color("Tint", -2300950).signature(-4668208).length(1.2).anchor(TrailAnchor.WAIST, false),
) {
    private val ground = GroundCache()
    private var groundFrame: TrailFrame? = null
    private val rng = Rng()
    private var lastDrops = 0
    private var lastPuddles = 0
    private var lastSplashes = 0
    private var lastMode = -1
    private var dropPoints = 0
    private var dropTris = 0
    private var floorPoints = 0
    private var floorTris = 0
    private var dropCell = 0.0
    private var floorCell = 0.0
    private var spreadX = 0.0
    private var spreadY = 0.0
    private var spreadZ = 0.0
    private var lastAlpha = 0.0f
    @JvmField val material = materialSetting(Material.CHROME, "What the drops are made of. Custom takes the Tint, with a finish.")
    @JvmField val finish = finishSetting(Finish.METALLIC, material)

    init {
        color.visibleWhen<ColorSetting> { material.get() == Material.CUSTOM }
        doesNotApply(size, glow)
    }

    @JvmField val dropSize = setting(SliderSetting("mercury.dropSize", "Drop Size", "How big the drops are.", 50.0, 150.0, 100.0, 5.0).unit("%"))
    @JvmField val mergeStrength = setting(SliderSetting("mercury.mergeStrength", "Merge Strength", "How readily nearby drops flow into one.", 0.0, 100.0, 60.0, 1.0).unit("%"))
    @JvmField val puddles = setting(BooleanSetting("mercury.puddles", "Puddles", "Landing drops splash into small mirror puddles that ripple and shrink away.", true))
    @JvmField val quality = setting(ModeSetting("mercury.quality", "Quality", "How fine the liquid's surface is.", Quality::class.java, Quality.MEDIUM).style(ModeSetting.Style.CHIPS))

    override fun addLookTargets(out: MutableList<SliderSetting>) {
        out.add(dropSize)
    }

    override fun newStore(): TrailStyleBase.Store = Pools(this)

    override fun passes(): Int =
        if (material.get().translucent(finish.get())) FxPass.TRANSLUCENT.bit() else FxPass.SOLID.bit()

    override fun update(f: TrailFrame) {
        groundFrame = f
        super.update(f)
    }

    override fun renderPass(p: PlayerTrail, f: TrailFrame, pass: FxPass) {
        if (p.ghost || !spawnPass(pass)) return
        groundFrame = f
        val all = store<Pools>(f)!!
        val pool = all.of(p)
        pool.seen = all.clock
        pool.alpha = opacity.getFloat() / 100.0f * p.alpha
        pool.tint = tint
        pool.light = matLight
        pool.reduced = p.reduced
        pool.self = p.self
        val ax = Math.floor(p.headX / 4.0) * 4.0
        val ay = Math.floor(p.headY / 4.0) * 4.0
        val az = Math.floor(p.headZ / 4.0) * 4.0
        if (ax != pool.anchorX || ay != pool.anchorY || az != pool.anchorZ) {
            pool.anchorX = ax
            pool.anchorY = ay
            pool.anchorZ = az
            pool.field.forget()
            pool.floor.forget()
        }
        drip(p, f, pool)
    }

    override fun renderPiecesPass(f: TrailFrame, pass: FxPass) {
        val all = f.store(type) as Pools? ?: return
        for (i in 0 until all.count) draw(f, all.list[i]!!, pass)
    }

    private fun drip(p: PlayerTrail, f: TrailFrame, pool: Pool) {
        val due = piecesDue(p, if (p.isShot) SHOT_PER_BLOCK else PER_BLOCK, 2)
        if (due == 0) return
        val yaw = Math.toRadians(p.pose.bodyYaw.toDouble())
        val fx = -Math.sin(yaw)
        val fz = Math.cos(yaw)
        val r0 = DROP * dropSize.getFloat() / 100.0 * p.widthScale * pool.grow
        pool.merge = mergeStrength.getFloat() / 100.0f
        pool.makesPuddles = puddles.get()
        for (i in 0 until due) {
            if (pool.drops >= pool.most || module.piecesFull(f)) break
            placePiece(p, i)
            rng.seed((f.now * 6151.0).toInt() + i * 97 + p.entityId * 41)
            val side = rng.signed() * 0.2
            val k = pool.drops++
            pool.dx[k] = p.headX - fx * 0.15 + fz * side
            pool.dy[k] = p.headY - 0.05 + rng.signed() * 0.08
            pool.dz[k] = p.headZ - fz * 0.15 - fx * side
            pool.dvx[k] = -fx * (0.3 + rng.next() * 0.4) + fz * rng.signed() * 0.25
            pool.dvy[k] = rng.next() * 0.6
            pool.dvz[k] = -fz * (0.3 + rng.next() * 0.4) - fx * rng.signed() * 0.25
            pool.dr[k] = r0 * (0.75 + rng.next() * 0.5) * near(p, f, pool.dx[k], pool.dy[k], pool.dz[k])
            pool.dage[k] = 0.0f
        }
    }

    private fun step(p: Pool, dt: Float) {
        val pull = p.merge * 3.0f
        if (pull > 0.0f) {
            for (a in 0 until p.drops) {
                for (b in a + 1 until p.drops) {
                    val ex = p.dx[b] - p.dx[a]
                    val ey = p.dy[b] - p.dy[a]
                    val ez = p.dz[b] - p.dz[a]
                    val d2 = ex * ex + ey * ey + ez * ez
                    val reach = (p.dr[a] + p.dr[b]) * 2.2
                    if (d2 > reach * reach || d2 < 1.0E-8) continue
                    val d = Math.sqrt(d2)
                    val k = pull * (1.0 - d / reach) * dt / d
                    p.dvx[a] += ex * k
                    p.dvy[a] += ey * k
                    p.dvz[a] += ez * k
                    p.dvx[b] -= ex * k
                    p.dvy[b] -= ey * k
                    p.dvz[b] -= ez * k
                }
            }
        }
        val drag = Math.exp(-0.8 * dt)
        var i = 0
        while (i < p.drops) {
            p.dage[i] += dt
            p.dvx[i] *= drag
            p.dvz[i] *= drag
            p.dvy[i] -= GRAVITY * dt
            p.dx[i] += p.dvx[i] * dt
            p.dy[i] += p.dvy[i] * dt
            p.dz[i] += p.dvz[i] * dt
            val g = groundUnder(p.dx[i], p.dy[i] + 0.5, p.dz[i])
            val landed = !g.isNaN() && p.dy[i] - p.dr[i] * 0.6 <= g
            if (landed || p.dage[i] > DROP_LIFE) {
                if (landed) splash(p, i, g)
                removeDrop(p, i)
                continue
            }
            ++i
        }
        i = 0
        while (i < p.puddles) {
            p.page[i] += dt
            if (p.page[i] >= PUDDLE_LIFE) {
                val last = --p.puddles
                p.px[i] = p.px[last]
                p.py[i] = p.py[last]
                p.pz[i] = p.pz[last]
                p.pr[i] = p.pr[last]
                p.page[i] = p.page[last]
                p.pphase[i] = p.pphase[last]
                continue
            }
            ++i
        }
        i = 0
        while (i < p.splashes) {
            p.sage[i] += dt
            p.svy[i] -= GRAVITY * dt
            p.sx[i] += p.svx[i] * dt
            p.sy[i] += p.svy[i] * dt
            p.sz[i] += p.svz[i] * dt
            val g = if (p.svy[i] < 0.0) groundUnder(p.sx[i], p.sy[i] + 0.3, p.sz[i]) else Double.NaN
            if (p.sage[i] >= SPLASH_LIFE || !g.isNaN() && p.sy[i] <= g) {
                val last = --p.splashes
                p.sx[i] = p.sx[last]
                p.sy[i] = p.sy[last]
                p.sz[i] = p.sz[last]
                p.svx[i] = p.svx[last]
                p.svy[i] = p.svy[last]
                p.svz[i] = p.svz[last]
                p.sr[i] = p.sr[last]
                p.sage[i] = p.sage[last]
                continue
            }
            ++i
        }
    }

    private fun groundUnder(x: Double, y: Double, z: Double): Double =
        ground.surface(groundFrame?.world, x, y, z, 0.6, 4.0)

    private fun splash(p: Pool, i: Int, g: Double) {
        val r = p.dr[i]
        if (p.makesPuddles) {
            var into = -1
            for (k in 0 until p.puddles) {
                val ex = p.px[k] - p.dx[i]
                val ez = p.pz[k] - p.dz[i]
                if (ex * ex + ez * ez < p.pr[k] * p.pr[k] * 1.5 && Math.abs(p.py[k] - g) < 0.2) {
                    into = k
                    break
                }
            }
            if (into >= 0) {
                p.pr[into] = Math.min(p.pr[into] * 1.15, r * PUDDLE * 2.0)
                p.page[into] = Math.min(p.page[into], 0.25f)
            } else if (p.puddles < MAX_PUDDLES) {
                val k = p.puddles++
                p.px[k] = p.dx[i]
                p.py[k] = g
                p.pz[k] = p.dz[i]
                p.pr[k] = r * PUDDLE
                p.page[k] = 0.0f
                p.pphase[k] = (p.dage[i] * 31.0 % 6.283).toFloat()
            }
        }
        val n = if (p.self) 2 + ((p.dage[i] * 97.0).toInt() and 1) else 1
        for (k in 0 until n) {
            if (p.splashes >= MAX_SPLASH) break
            val s = p.splashes++
            val a = k * 2.4 + p.dage[i] * 13.0
            p.sx[s] = p.dx[i]
            p.sy[s] = g + r * 0.5
            p.sz[s] = p.dz[i]
            p.svx[s] = MathHelper.cos(a.toFloat()) * 0.7
            p.svy[s] = 1.3 + 0.4 * k
            p.svz[s] = MathHelper.sin(a.toFloat()) * 0.7
            p.sr[s] = r * (0.35 + 0.1 * k)
            p.sage[s] = 0.0f
        }
    }

    private fun removeDrop(p: Pool, i: Int) {
        val last = --p.drops
        p.dx[i] = p.dx[last]
        p.dy[i] = p.dy[last]
        p.dz[i] = p.dz[last]
        p.dvx[i] = p.dvx[last]
        p.dvy[i] = p.dvy[last]
        p.dvz[i] = p.dvz[last]
        p.dr[i] = p.dr[last]
        p.dage[i] = p.dage[last]
    }

    private fun draw(f: TrailFrame, pool: Pool, pass: FxPass) {
        val mine = pool.self && !f.preview
        if (mine) {
            lastDrops = pool.drops
            lastPuddles = pool.puddles
            lastSplashes = pool.splashes
        }
        if (pool.size() == 0 || pool.alpha <= 0.002f) return
        val fl = pool.field
        val floor = pool.floor
        fl.plain = pool.reduced || pool.owner.isShot
        floor.plain = fl.plain
        fl.begin(1.5 + 0.9 * pool.merge)
        floor.begin(1.5 + 0.9 * pool.merge)
        val alpha = pool.alpha
        val vx = f.viewX
        val vy = f.viewY
        val vz = f.viewZ
        for (i in 0 until pool.drops) {
            val grow = Easing.outCubic(Easing.clamp01(pool.dage[i] / 0.12f))
            val speed = Math.sqrt(pool.dvx[i] * pool.dvx[i] + pool.dvy[i] * pool.dvy[i] + pool.dvz[i] * pool.dvz[i])
            val stretch = 1.0 / (1.0 + Math.min(0.6, speed * 0.08))
            fl.ball(pool.dx[i] - vx, pool.dy[i] - vy, pool.dz[i] - vz, pool.dr[i] * (0.4 + 0.6 * grow), 1.0, pool.dvx[i], pool.dvy[i], pool.dvz[i], stretch)
        }
        for (i in 0 until pool.puddles) {
            val age = pool.page[i]
            val spread = Easing.outCubic(Easing.clamp01(age / 0.15f))
            val shrink = 1.0 - Easing.smoothstep(0.45f, 1.0f, age)
            val ripple = 1.0 + 0.09 * MathHelper.sin(age * 22.0f + pool.pphase[i]) * Math.exp(-age * 3.0)
            val r = pool.pr[i] * (0.4 + 0.6 * spread) * ripple * shrink
            if (!(r > 0.01)) continue
            floor.ball(pool.px[i] - vx, pool.py[i] + r * 0.06 - vy, pool.pz[i] - vz, r, 1.0, 0.0, 1.0, 0.0, 4.5)
        }
        for (i in 0 until pool.splashes) {
            fl.ball(pool.sx[i] - vx, pool.sy[i] - vy, pool.sz[i] - vz, pool.sr[i] * (1.0 - 0.5 * pool.sage[i] / 0.5), 1.0, pool.svx[i], pool.svy[i], pool.svz[i], 0.85)
        }
        if (fl.balls() == 0 && floor.balls() == 0) return
        val m = if (pool.tint != 0) Material.CUSTOM else material.get()
        val tintCol = if (pool.tint != 0) pool.tint or 0xFF000000.toInt()
            else if (m == Material.CUSTOM) color.getColor(0.5f) or 0xFF000000.toInt() else -1
        val ax = pool.anchorX - vx
        val ay = pool.anchorY - vy
        val az = pool.anchorZ - vz
        val ex = pool.anchorX + 2.0 - f.eyeX
        val ey = pool.anchorY + 2.0 - f.eyeY
        val ez = pool.anchorZ + 2.0 - f.eyeZ
        val cell = DROP * pool.grow * dropSize.getFloat() / 100.0 * (if (pool.self) quality.get().cell else Math.max(quality.get().cell, Quality.LOW.cell))
        MeshBatch.begin(m, if (pool.tint != 0) Finish.METALLIC else finish.get(), pool.light, RIM, -1, false, pass == FxPass.SOLID)
        try {
            val d2 = ex * ex + ey * ey + ez * ez
            if (fl.balls() > 0) fl.mesh(cell, ax, ay, az, d2, alpha, tintCol, null)
            if (floor.balls() > 0) floor.mesh(cell * PUDDLE_CELL, ax, ay, az, d2, alpha, tintCol, null)
        } finally {
            MeshBatch.end()
        }
        if (mine) {
            lastMode = if (fl.balls() > 0) fl.lastMode else floor.lastMode
            dropPoints = if (fl.balls() > 0) fl.lastPoints else 0
            dropCell = if (fl.balls() > 0) fl.lastCell else 0.0
            dropTris = if (fl.balls() > 0) fl.lastTriangles else 0
            floorPoints = if (floor.balls() > 0) floor.lastPoints else 0
            floorCell = if (floor.balls() > 0) floor.lastCell else 0.0
            floorTris = if (floor.balls() > 0) floor.lastTriangles else 0
            lastAlpha = alpha
            measureSpread(pool)
        }
    }

    private fun measureSpread(pool: Pool) {
        var x0 = Double.MAX_VALUE
        var y0 = Double.MAX_VALUE
        var z0 = Double.MAX_VALUE
        var x1 = -Double.MAX_VALUE
        var y1 = -Double.MAX_VALUE
        var z1 = -Double.MAX_VALUE
        for (i in 0 until pool.drops) {
            x0 = Math.min(x0, pool.dx[i])
            x1 = Math.max(x1, pool.dx[i])
            y0 = Math.min(y0, pool.dy[i])
            y1 = Math.max(y1, pool.dy[i])
            z0 = Math.min(z0, pool.dz[i])
            z1 = Math.max(z1, pool.dz[i])
        }
        for (i in 0 until pool.splashes) {
            x0 = Math.min(x0, pool.sx[i])
            x1 = Math.max(x1, pool.sx[i])
            y0 = Math.min(y0, pool.sy[i])
            y1 = Math.max(y1, pool.sy[i])
            z0 = Math.min(z0, pool.sz[i])
            z1 = Math.max(z1, pool.sz[i])
        }
        val any = pool.drops + pool.splashes > 0
        spreadX = if (any) x1 - x0 else 0.0
        spreadY = if (any) y1 - y0 else 0.0
        spreadZ = if (any) z1 - z0 else 0.0
    }

    override fun stateForTest(): String {
        val how = when (lastMode) {
            0 -> "meshed"
            1 -> "its last mesh"
            2 -> "spheres"
            else -> "nothing"
        }
        return String.format(
            Locale.ROOT, "%s, drops %.0f%%, merge %.0f%%, puddles %s, %s quality; %d drop(s), %d puddle(s), %d splash(es), %s (drops: %d points, cell %.3f, %d triangles, spread %.2f x %.2f x %.2f; puddles: %d points, cell %.3f, %d triangles; opacity %.2f)",
            material.get().displayName(), dropSize.getFloat(), mergeStrength.getFloat(), if (puddles.get()) "on" else "off",
            quality.get().displayName(), lastDrops, lastPuddles, lastSplashes, how, dropPoints, dropCell, dropTris,
            spreadX, spreadY, spreadZ, floorPoints, floorCell, floorTris, lastAlpha,
        )
    }

    enum class Quality(private val label: String, private val details: String, @JvmField val cell: Double) : Displayable {
        LOW("Low", "Coarse drops, the least work", 0.9),
        MEDIUM("Medium", "Round drops", 0.65),
        HIGH("High", "The smoothest surface", 0.5);

        override fun displayName(): String = label

        override fun description(): String = details
    }

    private class Pool(val owner: PlayerTrail) {
        val grow = if (owner.isShot) SHOT_DROP else 1.0
        val most = if (owner.isShot) SHOT_DROPS else MAX_DROPS
        val field = Liquid.Field(most + MAX_SPLASH)
        val floor = Liquid.Field(MAX_PUDDLES)
        var seen = 0.0
        var drops = 0
        var puddles = 0
        var splashes = 0
        var alpha = 1.0f
        var light = 1.0f
        var tint = 0
        var reduced = false
        var anchorX = 0.0
        var anchorY = 0.0
        var anchorZ = 0.0
        val dx = DoubleArray(most)
        val dy = DoubleArray(most)
        val dz = DoubleArray(most)
        val dvx = DoubleArray(most)
        val dvy = DoubleArray(most)
        val dvz = DoubleArray(most)
        val dr = DoubleArray(most)
        val dage = FloatArray(most)
        val px = DoubleArray(MAX_PUDDLES)
        val py = DoubleArray(MAX_PUDDLES)
        val pz = DoubleArray(MAX_PUDDLES)
        val pr = DoubleArray(MAX_PUDDLES)
        val page = FloatArray(MAX_PUDDLES)
        val pphase = FloatArray(MAX_PUDDLES)
        val sx = DoubleArray(MAX_SPLASH)
        val sy = DoubleArray(MAX_SPLASH)
        val sz = DoubleArray(MAX_SPLASH)
        val svx = DoubleArray(MAX_SPLASH)
        val svy = DoubleArray(MAX_SPLASH)
        val svz = DoubleArray(MAX_SPLASH)
        val sr = DoubleArray(MAX_SPLASH)
        val sage = FloatArray(MAX_SPLASH)
        var merge = 0.6f
        var makesPuddles = true
        var self = false

        fun size(): Int = drops + puddles + splashes
    }

    private class Pools(private val style: MercuryStyle) : TrailStyleBase.Store {
        var list = arrayOfNulls<Pool>(8)
        var count = 0
        var clock = 0.0

        fun of(t: PlayerTrail): Pool {
            for (i in 0 until count) {
                val p = list[i]!!
                if (p.owner === t) return p
            }
            if (count == list.size) list = list.copyOf(count * 2)
            val p = Pool(t)
            list[count++] = p
            p.seen = clock
            return p
        }

        override fun update(dt: Float) {
            clock += dt
            var i = 0
            while (i < count) {
                val p = list[i]!!
                if (clock - p.seen > 2.0 && p.size() == 0) {
                    list[i] = list[--count]
                    list[count] = null
                    continue
                }
                if (dt > 0.0f) style.step(p, Math.min(dt, 0.1f))
                ++i
            }
        }

        override fun size(): Int {
            var n = 0
            for (i in 0 until count) n += list[i]!!.size()
            return n
        }

        override fun clear() {
            list.fill(null, 0, count)
            count = 0
        }
    }

    companion object {
        const val MAX_DROPS = 24
        const val MAX_PUDDLES = 10
        const val MAX_SPLASH = 12
        private const val DROP = 0.065
        private const val GRAVITY = 12.0
        private const val PER_BLOCK = 1.6
        private const val SHOT_PER_BLOCK = 1.0
        private const val SHOT_DROP = 2.2
        private const val SHOT_DROPS = 40
        private const val PUDDLE_LIFE = 1.0f
        private const val SPLASH_LIFE = 0.5f
        private const val DROP_LIFE = 3.0f
        private const val PUDDLE = 2.6f
        private const val PUDDLE_CELL = 2.2
        private const val RIM = 0.25f
    }
}
