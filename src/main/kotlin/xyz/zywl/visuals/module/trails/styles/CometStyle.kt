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

class CometStyle(module: TrailsModule) : TrailStyleBase(
    module, TrailStyle.COMET,
    spec().color("Trail", -15253).size(0.04, 0.8, 0.3, 0.01).taper(100.0).anchor(TrailAnchor.BACK, false).animated(),
) {
    private val rng = Rng()
    @JvmField val headSize = setting(SliderSetting("comet.headSize", "Head Size", "How big the orb is.", 0.1, 1.0, 0.4, 0.01).unit(" blocks"))
    @JvmField val flare = setting(SliderSetting("comet.flare", "Flare", "The four-point flare around the orb.", 0.0, 100.0, 60.0, 1.0).unit("%"))
    @JvmField val sparkles = setting(SliderSetting("comet.sparkles", "Sparkle Amount", "How many sparkles the tail sheds.", 0.0, 200.0, 100.0, 5.0).unit("%"))
    @JvmField val bob = setting(SliderSetting("comet.bob", "Bob", "How much the orb floats up and down.", 0.0, 100.0, 50.0, 1.0).unit("%"))

    override fun addLookTargets(out: MutableList<SliderSetting>) {
        out.add(headSize)
        out.add(flare)
        out.add(sparkles)
        out.add(bob)
    }

    override fun render(p: PlayerTrail, f: TrailFrame) {
        val s = p.shape!!
        val anim = animSpeed!!.getFloat() / 100.0f
        val bobY = if (p.isShot) 0.0f else Math.sin(f.now * anim * Math.PI + p.entityId * 1.7).toFloat() * 0.07f * bob.getFloat() / 100.0f
        val glowAmount = glow.getFloat() / 100.0f
        for (k in 0 until s.runs) {
            val n = fill(p, f, k, size.getFloat(), -1.0f, 0.0f)
            if (n < 2) continue
            if (k == s.runs - 1 && p.attached) {
                val from = s.runStart[k]
                for (j in 0 until n) {
                    Vfx.Y[j] += bobY * (1.0f - smooth(0.0f, 0.9f, s.along[from + j]))
                }
            }
            TrailStrip.sides(0, n, 0, f.cam.posX, f.cam.posY, f.cam.posZ, 0.0f, null, 0)
            RenderState.translucent(false)
            TrailStrip.draw(Textures.LINE_GLOW, 0, n, 1.3f, 0.0, 0.55f)
            RenderState.additive()
            TrailStrip.draw(Textures.LINE_GLOW, 0, n, 1.5f + 2.8f * glowAmount, 0.0, 0.55f * glowAmount)
            TrailStrip.draw(Textures.LINE_GLOW, 0, n, 0.95f, 0.0, 0.6f)
            for (j in 0 until n) {
                val c = Vfx.C[j]
                Vfx.C[j] = (c and 0xFF000000.toInt()) or (ColorUtil.core(c) and 0xFFFFFF)
            }
            TrailStrip.draw(Textures.LINE_CORE, 0, n, 0.32f, 0.0, 0.9f)
        }
        if (!p.ghost && p.style!!.head > 0.004f) orb(p, f, bobY, anim)
        if (p.attached && p.alpha > 0.05f) shed(p, f)
    }

    private fun orb(p: PlayerTrail, f: TrailFrame, bobY: Float, anim: Float) {
        val wx = p.headX
        val wy = p.headY + bobY
        val wz = p.headZ
        val a = opacity.getFloat() / 100.0f * p.alpha * p.style!!.head * f.nearFade(wx, wy, wz) * f.fog(wx, wy, wz)
        if (a <= 0.004f) return
        val boost = Math.max(0.0f, speedBoost(p.speed))
        val r = headSize.getFloat() * Math.sqrt(p.widthScale.toDouble()).toFloat()
        val c = colorAt(0.0f, 0.0f, p.speed, f.colorTime, 0.0f)
        val x = wx - f.viewX
        val y = wy - f.viewY
        val z = wz - f.viewZ
        val g = glow.getFloat() / 100.0f
        RenderState.translucent(false)
        Vfx.sprite(Textures.GLOW, x, y, z, (r * 1.6f).toDouble(), 0.0f, ColorUtil.mulAlpha(c, a * 0.55f))
        RenderState.additive()
        Vfx.sprite(Textures.GLOW, x, y, z, (r * (2.4f + 2.4f * g)).toDouble(), 0.0f, ColorUtil.mulAlpha(c, a * (0.4f + 0.45f * g)))
        Vfx.sprite(Textures.SPARK, x, y, z, (r * 1.4f).toDouble(), 0.0f, ColorUtil.mulAlpha(ColorUtil.core(c), a))
        val fl = flare.getFloat() / 100.0f
        if (fl > 0.0f) {
            val rot = (f.now * 0.35 * anim).toFloat()
            Vfx.sprite(Textures.FLARE, x, y, z, (r * (2.0f + 3.2f * fl) * (1.0f + 0.5f * boost)).toDouble(), rot, ColorUtil.mulAlpha(ColorUtil.core(c), a * Math.min(1.0f, 0.55f * fl + 0.3f * boost)))
        }
    }

    private fun shed(p: PlayerTrail, f: TrailFrame) {
        val s = p.shape!!
        val perBlock = 3.0f * sparkles.getFloat() / 100.0f * p.density
        if (perBlock <= 0.0f || s.runs == 0) return
        val path = p.path ?: return
        val st = p.style!!
        val traveled = path.traveled() + path.sinceLast(p.headX, p.headY, p.headZ)
        val step = 1.0 / perBlock
        if (st.next[p.side] < traveled - 2.0 || st.next[p.side] > traveled + step) {
            st.next[p.side] = traveled + rng.next() * step
        }
        val k = s.runs - 1
        val from = s.runStart[k]
        val to = s.runEnd[k]
        val len = s.along[from]
        var spawned = 0
        while (st.next[p.side] <= traveled && spawned < 8) {
            val side = p.side
            st.next[side] += step * (0.6 + 0.8 * rng.next())
            ++spawned
            if (len < 0.4f || module.piecesFull(f)) continue
            val want = len * (0.12f + 0.7f * rng.next())
            var i = from
            while (i < to - 1 && s.along[i] > want) ++i
            val x = s.x[i]
            val y = s.y[i]
            val z = s.z[i]
            if (f.nearFade(x, y, z) < 0.5f) continue
            val u = Math.min(1.0f, s.along[i] / Math.max(0.001f, s.length))
            val life = (0.6f + 0.6f * rng.next()) * Math.max(0.6f, length.getFloat())
            val sz = (0.1f + 0.08f * rng.next()) * headSize.getFloat() / 0.4f
            val pool = f.pieces(type)
            pool.spawn(5, x, y, z, (rng.next() - 0.5f) * 0.5f, (rng.next() - 0.35f) * 0.4f, (rng.next() - 0.5f) * 0.5f, life, sz)
                .drag(1.5f).alpha(opacity.getFloat() / 100.0f * p.alpha).flags(2)
                .sway(0.0f, rng.next() * 10.0f).spin(rng.next() * 6.28f, (rng.next() - 0.5f) * 3.0f)
                .fade(0.1f, 0.35f).end(sz * 0.4f)
            colorPiece(pool, u, Math.min(1.0f, s.age[i] / Math.max(0.05f, p.maxAge)), s.speed[i])
        }
    }
}
