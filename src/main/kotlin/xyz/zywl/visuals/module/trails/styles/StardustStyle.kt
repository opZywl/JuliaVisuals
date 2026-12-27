/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.trails.styles

import xyz.zywl.visuals.fx.Rng
import xyz.zywl.visuals.fx.trail.TrailAnchor
import xyz.zywl.visuals.fx.trail.TrailStrip
import xyz.zywl.visuals.module.trails.PlayerTrail
import xyz.zywl.visuals.module.trails.TrailFrame
import xyz.zywl.visuals.module.trails.TrailStyle
import xyz.zywl.visuals.module.trails.TrailStyleBase
import xyz.zywl.visuals.module.trails.TrailsModule
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.RenderState
import xyz.zywl.visuals.render.Textures
import xyz.zywl.visuals.render.Vfx
import xyz.zywl.visuals.setting.SliderSetting

class StardustStyle(module: TrailsModule) : TrailStyleBase(
    module, TrailStyle.STARDUST,
    spec().color("Nebula", -6657025).size(0.1, 1.5, 0.55, 0.01).taper(55.0).anchor(TrailAnchor.WAIST, false).animated(),
) {
    private val rng = Rng()
    @JvmField val stars = secondColor("stars", "Stars", "The stars' color (white at first).", -1, true)
    @JvmField val nebula = setting(SliderSetting("stardust.nebula", "Nebula Strength", "How thick the drifting clouds are.", 0.0, 100.0, 70.0, 1.0).unit("%"))
    @JvmField val starCount = setting(SliderSetting("stardust.starCount", "Star Count", "How many stars twinkle in the band.", 0.0, 200.0, 100.0, 5.0).unit("%"))
    @JvmField val twinkle = setting(SliderSetting("stardust.twinkle", "Twinkle Speed", "How fast the stars twinkle.", 25.0, 300.0, 100.0, 5.0).unit("%"))
    @JvmField val drift = setting(SliderSetting("stardust.drift", "Drift", "How fast the clouds drift along the band.", 0.0, 100.0, 40.0, 1.0).unit("%"))

    override fun addLookTargets(out: MutableList<SliderSetting>) {
        out.add(nebula)
        out.add(starCount)
    }

    override fun render(p: PlayerTrail, f: TrailFrame) {
        val s = p.shape!!
        val neb = nebula.getFloat() / 100.0f
        val glowAmount = glow.getFloat() / 100.0f
        val flow = f.now * (0.15 + 0.85 * drift.getFloat() / 100.0) * animSpeed!!.getFloat() / 100.0
        for (k in 0 until s.runs) {
            val n = fill(p, f, k, size.getFloat(), -1.0f, 0.0f)
            if (n < 2) continue
            val from = s.runStart[k]
            for (j in 0 until n) BASE_W[j] = Vfx.W[j]
            TrailStrip.sides(0, n, 0, f.cam.posX, f.cam.posY, f.cam.posZ, 0.0f, null, 0)
            for (strand in 0 until 3) {
                val off = (strand - 1) * 0.33
                for (j in 0 until n) {
                    val along = s.along[from + j]
                    val cloud = noise((along * 1.4 - flow + strand * 7.31).toFloat(), strand * 3.7f)
                    val dense = 1.0f - neb + neb * cloud
                    val c = colorAt(Math.min(1.0f, along / Math.max(0.001f, s.length)), 0.0f, s.speed[from + j], f.colorTime, (strand - 1) * 0.12f + (cloud - 0.5f) * 0.25f)
                    Vfx.C[j] = ColorUtil.mulAlpha(c, POINT_ALPHA[j] * dense)
                    Vfx.W[j] = BASE_W[j] * 0.55f
                }
                RenderState.translucent(false)
                TrailStrip.draw(Textures.LINE_GLOW, 0, n, 1.2f, off / 0.55, 0.32f)
                RenderState.additive()
                TrailStrip.draw(Textures.LINE_GLOW, 0, n, 1.6f + 1.4f * glowAmount, off / 0.55, 0.38f * (0.5f + glowAmount))
            }
            for (j in 0 until n) Vfx.W[j] = BASE_W[j]
        }
        starsOf(p, f)
        drifting(p, f)
    }

    private fun starsOf(p: PlayerTrail, f: TrailFrame) {
        val r = p.path ?: return
        if (p.ghost) return
        val perPoint = 0.55f * starCount.getFloat() / 100.0f
        if (perPoint <= 0.0f) return
        val maxAge = Math.max(0.05f, p.maxAge)
        val tw = (twinkle.getFloat() / 100.0f * animSpeed!!.getFloat() / 100.0f).toDouble()
        val half = size.getFloat() * 0.5f * p.widthScale
        val op = opacity.getFloat() / 100.0f * p.alpha
        val count = r.count()
        for (i in 1 until count) {
            if ((r.flags(i) and 0x40) != 0 || r.time(i) < p.style!!.since) continue
            val age = f.now - r.time(i)
            if (age > maxAge || age < 0.0) continue
            val seed = (r.distance(i) * 1000.0).toInt()
            if (Rng.hash(seed, 7) > perPoint) continue
            val dx = r.x(i) - r.x(i - 1)
            val dz = r.z(i) - r.z(i - 1)
            val dl = Math.sqrt(dx * dx + dz * dz)
            if (dl < 1.0E-6) continue
            val across = ((Rng.hash(seed, 11) * 2.0f - 1.0f) * half).toDouble()
            val up = ((Rng.hash(seed, 13) * 2.0f - 1.0f) * half) * 0.6
            val wx = r.x(i) - dz / dl * across
            val wy = r.y(i) + up
            val wz = r.z(i) + dx / dl * across
            val fade = fade((age / maxAge).toFloat())
            val sparkle = 0.45f + 0.55f * Math.max(0.0, Math.sin(f.now * tw * (6.0 + Rng.hash(seed, 17) * 8.0) + Rng.hash(seed, 19) * 6.283)).toFloat()
            val a = op * fade * sparkle * f.nearFade(wx, wy, wz) * f.fog(wx, wy, wz)
            if (a <= 0.01f) continue
            val sz = (0.05f + 0.07f * Rng.hash(seed, 23)) * Math.max(0.5f, size.getFloat() / 0.55f)
            val c = starColor(Rng.hash(seed, 29), f.colorTime)
            Vfx.sprite(Textures.SPARKLE, wx - f.viewX, wy - f.viewY, wz - f.viewZ, (sz * 2.0f).toDouble(), (f.now * 0.6).toFloat(), ColorUtil.mulAlpha(c, a))
            Vfx.sprite(Textures.GLOW, wx - f.viewX, wy - f.viewY, wz - f.viewZ, (sz * 3.0f).toDouble(), 0.0f, ColorUtil.mulAlpha(c, a * 0.35f))
        }
    }

    private fun drifting(p: PlayerTrail, f: TrailFrame) {
        val due = piecesDue(p, 1.2 * starCount.getFloat() / 100.0, 3)
        if (due == 0) return
        val s = p.shape!!
        if (s.runs == 0) return
        val k = s.runs - 1
        val from = s.runStart[k]
        val to = s.runEnd[k]
        for (i in 0 until due) {
            if (module.piecesFull(f)) return
            rng.seed((f.now * 997.0).toInt() + i * 31 + p.entityId)
            val j = from + (rng.next() * (to - from)).toInt()
            val x = s.x[j]
            val y = s.y[j]
            val z = s.z[j]
            if (f.nearFade(x, y, z) < 0.5f) continue
            val sz = (0.07f + 0.05f * rng.next()) * near(p, f, x, y, z)
            val pool = f.pieces(type)
            pool.spawn(5, x, y, z, rng.signed() * 0.45f, rng.signed() * 0.3f + 0.1f, rng.signed() * 0.45f, 0.8f + rng.next() * 0.7f, sz)
                .drag(0.8f).alpha(opacity.getFloat() / 100.0f * p.alpha).flags(2)
                .sway(0.0f, rng.next() * 10.0f).fade(0.15f, 0.5f).end(sz * 0.5f)
            if (tint != 0 || light < 0.999f) {
                pool.color(starColor(rng.next(), f.colorTime))
            } else {
                pool.color(stars, rng.next())
            }
        }
    }

    private fun starColor(pos: Float, time: Double): Int {
        val c = if (tint != 0) ColorUtil.lerp(tint, -1, 0.6f) else stars.getColor(pos, time)
        return if (light < 0.999f) ColorUtil.shade(c, light) else c
    }

    companion object {
        private val BASE_W = FloatArray(1024)

        private fun noise(x: Float, seed: Float): Float =
            0.65f * value(x, seed) + 0.35f * value(x * 2.3f + 13.1f, seed + 5.7f)

        private fun value(x: Float, seed: Float): Float {
            val i = Math.floor(x.toDouble()).toInt()
            val t = x - i
            val a = Rng.hash(i, (seed * 1000.0f).toInt())
            val b = Rng.hash(i + 1, (seed * 1000.0f).toInt())
            val u = t * t * (3.0f - 2.0f * t)
            return a + (b - a) * u
        }
    }
}
