/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.trails.styles

import xyz.zywl.visuals.fx.Rng
import xyz.zywl.visuals.fx.trail.TrailAnchor
import xyz.zywl.visuals.fx.trail.TrailShape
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

class LightningStyle(module: TrailsModule) : TrailStyleBase(
    module, TrailStyle.LIGHTNING,
    spec().color("Bolt", -2231809).size(0.01, 0.15, 0.035, 0.005).length(0.5).taper(30.0).anchor(TrailAnchor.FEET, false).animated(),
) {
    private val rng = Rng()
    @JvmField val glowColor = secondColor("glowColor", "Glow", "The colored glow around the bolts.", -9798401, false)
    @JvmField val arcs = setting(SliderSetting("lightning.arcs", "Arcs", "How many bolts crackle along the path at once.", 1.0, 4.0, 2.0, 1.0))
    @JvmField val jaggedness = setting(SliderSetting("lightning.jaggedness", "Jaggedness", "How wildly the bolts zigzag.", 0.0, 100.0, 55.0, 1.0).unit("%"))
    @JvmField val flicker = setting(SliderSetting("lightning.flicker", "Flicker Rate", "How often the bolts are drawn anew (100%: every 50 ms).", 25.0, 300.0, 100.0, 5.0).unit("%"))
    @JvmField val branches = setting(SliderSetting("lightning.branches", "Branches", "Small branches flicking off the bolts.", 0.0, 100.0, 40.0, 1.0).unit("%"))

    override fun addLookTargets(out: MutableList<SliderSetting>) {
        out.add(jaggedness)
        out.add(branches)
    }

    override fun render(p: PlayerTrail, f: TrailFrame) {
        val s = p.shape!!
        val glowAmount = glow.getFloat() / 100.0f
        val anim = animSpeed!!.getFloat() / 100.0f
        val slot = Math.floor(f.now * 20.0 * flicker.getFloat() / 100.0 * anim).toLong()
        val count = arcs.getInt()
        val jag = jaggedness.getFloat() / 100.0f
        for (k in 0 until s.runs) {
            val n = fill(p, f, k, size.getFloat(), -1.0f, 0.0f)
            if (n < 2) continue
            val knots = knots(s, k, n)
            if (knots < 2) continue
            for (a in 0 until count) {
                val seed = (slot * 31L + (a * 7919) + (k * 104729) + (p.entityId * 13)).toInt()
                bolt(f, knots, seed, jag, if (p.isShot) 0.22 * p.scale else 0.22, glowAmount, 1.0f)
                if (branches.getFloat() > 0.0f) branchesOf(f, knots, seed, jag, glowAmount)
            }
        }
        sparks(p, f)
    }

    private fun knots(s: TrailShape, k: Int, n: Int): Int {
        val from = s.runStart[k]
        val step = Math.max(KNOT_STEP, (s.along[from] - s.along[from + n - 1]) / (MAX_KNOTS - 2))
        var m = 0
        var lastAlong = Float.NaN
        var j = 0
        while (j < n && m < MAX_KNOTS) {
            val along = s.along[from + j]
            if (!(j != 0 && j != n - 1 && !lastAlong.isNaN() && lastAlong - along < step)) {
                lastAlong = along
                KX[m] = Vfx.X[j]
                KY[m] = Vfx.Y[j]
                KZ[m] = Vfx.Z[j]
                KW[m] = Vfx.W[j]
                KA[m] = POINT_ALPHA[j]
                KU[m] = if (s.length > 0.0f) Math.min(1.0f, along / s.length) else 0.0f
                KS[m] = s.speed[from + j]
                ++m
            }
            ++j
        }
        for (i in 0 until m) {
            val a = Math.max(0, i - 1)
            val b = Math.min(m - 1, i + 1)
            var tx = KX[b] - KX[a]
            var ty = KY[b] - KY[a]
            var tz = KZ[b] - KZ[a]
            val tl = Math.sqrt(tx * tx + ty * ty + tz * tz)
            if (tl < 1.0E-6) {
                tx = 0.0
                ty = 0.0
                tz = 1.0
            } else {
                tx /= tl
                ty /= tl
                tz /= tl
            }
            var sx = -tz
            var sz = tx
            val sl = Math.sqrt(sx * sx + sz * sz)
            if (sl < 1.0E-4) {
                sx = 1.0
                sz = 0.0
            } else {
                sx /= sl
                sz /= sl
            }
            KSX[i] = sx
            KSY[i] = 0.0
            KSZ[i] = sz
            KUX[i] = -sz * ty
            KUY[i] = sz * tx - sx * tz
            KUZ[i] = sx * ty
        }
        return m
    }

    private fun bolt(f: TrailFrame, knots: Int, seed: Int, jag: Float, spread: Double, glowAmount: Float, alphaScale: Float) {
        val n = Math.min(knots, 1024)
        for (i in 0 until n) {
            val amount = if (i == 0 || i == knots - 1) 0.0 else jag * spread
            val o1 = (Rng.hash(seed, i * 2) * 2.0f - 1.0f) * amount
            val o2 = (Rng.hash(seed, i * 2 + 1) * 2.0f - 1.0f) * amount
            Vfx.X[i] = KX[i] + KSX[i] * o1 + KUX[i] * o2
            Vfx.Y[i] = KY[i] + KSY[i] * o1 + KUY[i] * o2
            Vfx.Z[i] = KZ[i] + KSZ[i] * o1 + KUZ[i] * o2
            Vfx.W[i] = KW[i]
            Vfx.C[i] = ColorUtil.mulAlpha(slotColor(glowColor, KU[i], f.colorTime), KA[i] * alphaScale)
        }
        drawBolt(f, n, glowAmount, knots)
    }

    private fun drawBolt(f: TrailFrame, n: Int, glowAmount: Float, knots: Int) {
        if (n < 2) return
        TrailStrip.sides(0, n, 0, f.cam.posX, f.cam.posY, f.cam.posZ, 0.0f, null, 0)
        RenderState.additive()
        TrailStrip.draw(Textures.LINE_GLOW, 0, n, 3.0f + 7.0f * glowAmount, 0.0, 0.45f + 0.4f * glowAmount)
        for (j in 0 until n) {
            val a = Vfx.C[j] ushr 24
            val c = slotColor(color, KU[Math.min(j, knots - 1)], f.colorTime)
            Vfx.C[j] = (a shl 24) or (ColorUtil.core(c) and 0xFFFFFF)
        }
        TrailStrip.draw(Textures.LINE_CORE, 0, n, 1.0f, 0.0, 1.0f)
    }

    private fun branchesOf(f: TrailFrame, knots: Int, seed: Int, jag: Float, glowAmount: Float) {
        val chance = branches.getFloat() / 100.0f * 0.45f
        for (i in 1 until knots - 1) {
            if (Rng.hash(seed + 977, i) > chance || KA[i] < 0.05f) continue
            val dirA = Rng.hash(seed + 31, i) * Math.PI * 2.0
            val dx = KSX[i] * Math.cos(dirA) + KUX[i] * Math.sin(dirA)
            val dy = KSY[i] * Math.cos(dirA) + KUY[i] * Math.sin(dirA)
            val dz = KSZ[i] * Math.cos(dirA) + KUZ[i] * Math.sin(dirA)
            val len = 0.15 + 0.3 * Rng.hash(seed + 59, i)
            for (j in 0..3) {
                val t = j / 3.0
                val wob = if (j == 0) 0.0 else (Rng.hash(seed + 101 + j, i) * 2.0f - 1.0f) * 0.06 * (0.5 + jag)
                Vfx.X[j] = KX[i] + dx * len * t + KUX[i] * wob
                Vfx.Y[j] = KY[i] + dy * len * t + KUY[i] * wob
                Vfx.Z[j] = KZ[i] + dz * len * t + KUZ[i] * wob
                Vfx.W[j] = KW[i] * (0.7 * (1.0 - t * 0.6)).toFloat()
                Vfx.C[j] = ColorUtil.mulAlpha(slotColor(glowColor, KU[i], f.colorTime), KA[i] * (0.8 * (1.0 - t)).toFloat())
            }
            drawBolt(f, 4, glowAmount * 0.7f, knots)
        }
    }

    private fun sparks(p: PlayerTrail, f: TrailFrame) {
        val due = piecesDue(p, 2.5, 4)
        for (i in 0 until due) {
            if (module.piecesFull(f)) return
            rng.seed((f.now * 1000.0).toInt() + i * 17 + p.entityId)
            placePiece(p, i)
            val x = if (p.isShot) p.headX else p.pose.x
            val y = if (p.isShot) p.headY else p.pose.y + 0.05
            val z = if (p.isShot) p.headZ else p.pose.z
            if (f.nearFade(x, y, z) < 0.5f) continue
            val pool = f.pieces(type)
            pool.spawn(1, x, y, z, rng.signed() * 1.6f, 1.2f + rng.next() * 1.6f, rng.signed() * 1.6f, 0.18f + rng.next() * 0.2f, (0.03f + rng.next() * 0.03f) * near(p, f, x, y, z))
                .gravity(14.0f).ground(if (p.isShot) Double.NaN else p.pose.y, 1, 0.35f).alpha(opacity.getFloat() / 100.0f * p.alpha)
                .flags(2).sway(0.0f, rng.next() * 10.0f)
            colorPiece(pool, rng.next(), 0.0f, p.speed)
        }
    }

    companion object {
        private const val MAX_KNOTS = 96
        private const val KNOT_STEP = 0.22f
        private val KX = DoubleArray(MAX_KNOTS)
        private val KY = DoubleArray(MAX_KNOTS)
        private val KZ = DoubleArray(MAX_KNOTS)
        private val KSX = DoubleArray(MAX_KNOTS)
        private val KSY = DoubleArray(MAX_KNOTS)
        private val KSZ = DoubleArray(MAX_KNOTS)
        private val KUX = DoubleArray(MAX_KNOTS)
        private val KUY = DoubleArray(MAX_KNOTS)
        private val KUZ = DoubleArray(MAX_KNOTS)
        private val KW = FloatArray(MAX_KNOTS)
        private val KA = FloatArray(MAX_KNOTS)
        private val KU = FloatArray(MAX_KNOTS)
        private val KS = FloatArray(MAX_KNOTS)
    }
}
