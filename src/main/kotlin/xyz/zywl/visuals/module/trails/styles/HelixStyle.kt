/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.trails.styles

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
import xyz.zywl.visuals.setting.BooleanSetting
import xyz.zywl.visuals.setting.SliderSetting

class HelixStyle(module: TrailsModule) : TrailStyleBase(
    module, TrailStyle.HELIX,
    spec().color("Strands", -8587832).size(0.02, 0.3, 0.07, 0.01).taper(40.0).anchor(TrailAnchor.WAIST, false),
) {
    @JvmField val strands = setting(SliderSetting("helix.strands", "Strands", "How many orbs circle you, each drawing a strand.", 1.0, 4.0, 2.0, 1.0))
    @JvmField val radius = setting(SliderSetting("helix.radius", "Radius", "How far from the path the strands turn.", 0.3, 1.2, 0.6, 0.05).unit(" blocks"))
    @JvmField val spin = setting(SliderSetting("helix.spin", "Spin Speed", "How fast the orbs circle (turns a second).", 0.2, 3.0, 1.0, 0.1).unit("/s"))
    @JvmField val orbSize = setting(SliderSetting("helix.orbSize", "Orb Size", "How big the orbs are.", 0.05, 0.4, 0.14, 0.01).unit(" blocks"))
    @JvmField val rungs = setting(BooleanSetting("helix.rungs", "Rungs", "Thin lines join the strands, like the rungs of a DNA ladder.", false))

    override fun addLookTargets(out: MutableList<SliderSetting>) {
        out.add(radius)
        out.add(orbSize)
    }

    override fun render(p: PlayerTrail, f: TrailFrame) {
        val s = p.shape!!
        val count = strands.getInt()
        val r = radius.getFloat() * Math.sqrt(p.widthScale.toDouble())
        val turnsPerSecond = spin.getFloat().toDouble()
        val glowAmount = glow.getFloat() / 100.0f
        for (k in 0 until s.runs) {
            val n = fill(p, f, k, size.getFloat(), -1.0f, 0.0f)
            if (n < 2) continue
            frames(s, k, n, f.now, turnsPerSecond)
            for (st in 0 until count) {
                val offset = Math.PI * 2 * st / count
                place(n, r, offset)
                if (st > 0) recolor(p, f, k, n, st * 0.22f)
                TrailStrip.sides(0, n, 0, f.cam.posX, f.cam.posY, f.cam.posZ, 0.0f, null, 0)
                RenderState.translucent(false)
                TrailStrip.draw(Textures.LINE_GLOW, 0, n, 1.3f, 0.0, 0.5f)
                RenderState.additive()
                TrailStrip.draw(Textures.LINE_GLOW, 0, n, 1.6f + 2.6f * glowAmount, 0.0, 0.5f * glowAmount)
                for (j in 0 until n) {
                    val c = Vfx.C[j]
                    Vfx.C[j] = (c and 0xFF000000.toInt()) or (ColorUtil.core(c) and 0xFFFFFF)
                }
                TrailStrip.draw(Textures.LINE_CORE, 0, n, 0.45f, 0.0, 0.85f)
            }
            if (rungs.get() && count >= 2) drawRungs(f, s, k, n, r, count)
        }
        if (!p.ghost && p.style!!.head > 0.004f) orbs(p, f, r, count, turnsPerSecond)
    }

    private fun drawRungs(f: TrailFrame, s: TrailShape, k: Int, n: Int, r: Double, count: Int) {
        val from = s.runStart[k]
        var last = -1.0f
        rungs@ for (j in 0 until n) {
            val along = s.along[from + j]
            if (last >= 0.0f && last - along < 0.35f) continue
            last = along
            val a = Math.round(255.0f * POINT_ALPHA[j])
            if (a <= 2) continue
            for (st in 0 until count) {
                val a0 = PHASE[j] + Math.PI * 2 * st / count
                val a1 = PHASE[j] + Math.PI * 2 * ((st + 1) % count) / count
                val x0 = BX[j] + SX[j] * Math.cos(a0) * r + UX[j] * Math.sin(a0) * r
                val y0 = BY[j] + SY[j] * Math.cos(a0) * r + UY[j] * Math.sin(a0) * r
                val z0 = BZ[j] + SZ[j] * Math.cos(a0) * r + UZ[j] * Math.sin(a0) * r
                val x1 = BX[j] + SX[j] * Math.cos(a1) * r + UX[j] * Math.sin(a1) * r
                val y1 = BY[j] + SY[j] * Math.cos(a1) * r + UY[j] * Math.sin(a1) * r
                val z1 = BZ[j] + SZ[j] * Math.cos(a1) * r + UZ[j] * Math.sin(a1) * r
                val c = ColorUtil.withAlpha(colorAt(Math.min(1.0f, along / Math.max(0.001f, s.length)), 0.0f, s.speed[from + j], f.colorTime, 0.0f), a.toFloat() / 255.0f * 0.6f)
                Vfx.line(Textures.LINE_GLOW, x0, y0, z0, x1, y1, z1, BW[j] * 0.7, c, c)
                if (count == 2) continue@rungs
            }
        }
    }

    private fun orbs(p: PlayerTrail, f: TrailFrame, r: Double, count: Int, turnsPerSecond: Double) {
        val s = p.shape!!
        if (s.runs == 0) return
        val k = s.runs - 1
        val last = s.runEnd[k] - 1
        val prev = Math.max(s.runStart[k], last - 2)
        var tx = s.x[last] - s.x[prev]
        var tz = s.z[last] - s.z[prev]
        val tl = Math.sqrt(tx * tx + tz * tz)
        if (tl < 1.0E-4) {
            val yaw = Math.toRadians(p.pose.bodyYaw.toDouble())
            tx = -Math.sin(yaw)
            tz = Math.cos(yaw)
        } else {
            tx /= tl
            tz /= tl
        }
        val sx = -tz
        val sz = tx
        val phase = f.now * turnsPerSecond % 1.0 * Math.PI * 2.0
        val a = opacity.getFloat() / 100.0f * p.alpha * p.style!!.head
        val o = orbSize.getFloat() * Math.sqrt(p.widthScale.toDouble()).toFloat()
        for (st in 0 until count) {
            val ang = phase + Math.PI * 2 * st / count
            val c = Math.cos(ang) * r
            val wx = p.headX + sx * c
            val wy = p.headY + Math.sin(ang) * r
            val wz = p.headZ + sz * c
            val fa = a * f.nearFade(wx, wy, wz) * f.fog(wx, wy, wz)
            if (fa <= 0.004f) continue
            val col = colorAt(0.0f, 0.0f, p.speed, f.colorTime, st * 0.22f)
            val x = wx - f.viewX
            val y = wy - f.viewY
            val z = wz - f.viewZ
            Vfx.sprite(Textures.GLOW, x, y, z, (o * 3.2f).toDouble(), 0.0f, ColorUtil.mulAlpha(col, fa * 0.55f))
            Vfx.sprite(Textures.SPARK, x, y, z, (o * 1.6f).toDouble(), 0.0f, ColorUtil.mulAlpha(ColorUtil.core(col), fa))
        }
    }

    companion object {
        private val BX = DoubleArray(1024)
        private val BY = DoubleArray(1024)
        private val BZ = DoubleArray(1024)
        private val BW = FloatArray(1024)
        private val PHASE = FloatArray(1024)
        private val SX = DoubleArray(1024)
        private val SY = DoubleArray(1024)
        private val SZ = DoubleArray(1024)
        private val UX = DoubleArray(1024)
        private val UY = DoubleArray(1024)
        private val UZ = DoubleArray(1024)

        private fun frames(s: TrailShape, k: Int, n: Int, now: Double, turnsPerSecond: Double) {
            val from = s.runStart[k]
            var lx = 1.0
            var ly = 0.0
            var lz = 0.0
            for (j in 0 until n) {
                BX[j] = Vfx.X[j]
                BY[j] = Vfx.Y[j]
                BZ[j] = Vfx.Z[j]
                BW[j] = Vfx.W[j]
                val a = Math.max(0, j - 1)
                val b = Math.min(n - 1, j + 1)
                var tx = Vfx.X[b] - Vfx.X[a]
                var ty = Vfx.Y[b] - Vfx.Y[a]
                var tz = Vfx.Z[b] - Vfx.Z[a]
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
                var sy = 0.0
                var sz = tx
                val sl = Math.sqrt(sx * sx + sz * sz)
                if (sl < 1.0E-4) {
                    sx = lx
                    sy = ly
                    sz = lz
                } else {
                    sx /= sl
                    sz /= sl
                    if (j > 0 && sx * lx + sz * lz < 0.0) {
                        sx = -sx
                        sz = -sz
                    }
                }
                lx = sx
                ly = sy
                lz = sz
                SX[j] = sx
                SY[j] = sy
                SZ[j] = sz
                UX[j] = sy * tz - sz * ty
                UY[j] = sz * tx - sx * tz
                UZ[j] = sx * ty - sy * tx
                val laid = now - s.age[from + j]
                PHASE[j] = (laid * turnsPerSecond % 1.0 * Math.PI * 2.0).toFloat()
            }
        }

        private fun place(n: Int, r: Double, offset: Double) {
            for (j in 0 until n) {
                val a = PHASE[j] + offset
                val c = Math.cos(a) * r
                val sn = Math.sin(a) * r
                Vfx.X[j] = BX[j] + SX[j] * c + UX[j] * sn
                Vfx.Y[j] = BY[j] + SY[j] * c + UY[j] * sn
                Vfx.Z[j] = BZ[j] + SZ[j] * c + UZ[j] * sn
                Vfx.W[j] = BW[j]
            }
        }
    }
}
