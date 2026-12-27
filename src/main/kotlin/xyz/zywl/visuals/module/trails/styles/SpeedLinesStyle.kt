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
import xyz.zywl.visuals.setting.BooleanSetting
import xyz.zywl.visuals.setting.SliderSetting

class SpeedLinesStyle(module: TrailsModule) : TrailStyleBase(
    module, TrailStyle.SPEED_LINES,
    spec().color("Lines", -1511169).size(0.005, 0.08, 0.02, 0.005).length(0.35).anchor(TrailAnchor.WAIST, true).along(TrailStyleBase.ColorAlong.HEAD_TO_TAIL),
) {
    private val rng = Rng()
    @JvmField val lineLength = setting(SliderSetting("speed_lines.lineLength", "Line Length", "How long each line is at walking speed.", 0.3, 3.0, 1.2, 0.1).unit(" blocks"))
    @JvmField val spread = setting(SliderSetting("speed_lines.spread", "Spread", "How far around your body the lines appear.", 0.0, 100.0, 50.0, 1.0).unit("%"))
    @JvmField val curve = setting(SliderSetting("speed_lines.curve", "Curve", "How much the lines bow around your body.", 0.0, 100.0, 30.0, 1.0).unit("%"))
    @JvmField val onlySprinting = setting(BooleanSetting("speed_lines.sprintOnly", "Only While Sprinting", "Lines only while sprinting.", true))

    override fun addLookTargets(out: MutableList<SliderSetting>) {
        out.add(lineLength)
    }

    override fun newStore(): TrailStyleBase.Store = Lines()

    override fun sprintOnly(): Boolean = onlySprinting.get()

    override fun render(p: PlayerTrail, f: TrailFrame) {
        if (p.ghost || !p.isShot && (p.reduced || onlySprinting.get() && (p.state and 2) == 0)) return
        val airborne = !p.isShot && (p.state and 1) == 0
        val due = piecesDue(p, if (airborne) 14.0 else PER_BLOCK, 12)
        if (due == 0 || p.path == null) return
        val lines = store<Lines>(f)!!
        val path = p.path!!
        var mx = 0.0
        var my = 0.0
        var mz = 0.0
        var last = path.count() - 1
        while (last >= Math.max(0, path.count() - 8)) {
            mx = p.headX - path.x(last)
            my = p.headY - path.y(last)
            mz = p.headZ - path.z(last)
            if (mx * mx + my * my + mz * mz > LEAST_WAY * LEAST_WAY) break
            --last
        }
        val ml = Math.sqrt(mx * mx + my * my + mz * mz)
        if (p.isShot && ml <= LEAST_WAY) return
        if (ml < 1.0E-5) {
            val yaw = Math.toRadians(p.pose.bodyYaw.toDouble())
            mx = -Math.sin(yaw)
            my = 0.0
            mz = Math.cos(yaw)
        } else {
            mx /= ml
            my /= ml
            mz /= ml
        }
        var sx = -mz
        var sz = mx
        val sl = Math.sqrt(sx * sx + sz * sz)
        if (sl < 1.0E-5) {
            sx = 1.0
            sz = 0.0
        } else {
            sx /= sl
            sz /= sl
        }
        val ux = -sz * my
        val uy = sz * mx - sx * mz
        val uz = sx * my
        val sp = spread.getFloat() / 100.0f
        val len = lineLength.getFloat() * (0.5f + p.speed / 8.0f) * (1.0f + 0.5f * Math.max(0.0f, speedBoost(p.speed)))
        val wid = size.getFloat() * p.widthScale
        val round = if (p.isShot) p.scale * 0.6 else 1.0
        for (i in 0 until due) {
            if (module.piecesFull(f) || crowded(p, lines.n, Lines.CAP)) return
            placePiece(p, i)
            rng.seed((f.now * 7919.0).toInt() + i * 53 + p.entityId * 11)
            val ang = rng.next() * Math.PI * 2.0
            val r = (0.3 + 0.55 * sp * (0.6 + 0.4 * rng.next())) * round
            val cx = if (p.isShot) p.headX else p.pose.x
            val cy = if (p.isShot) p.headY else p.pose.y + if (p.pose.sneaking) 0.75 else 0.95
            val cz = if (p.isShot) p.headZ else p.pose.z
            val ox = sx * Math.cos(ang) * r + ux * Math.sin(ang) * r * 1.4
            val oy = uy * Math.sin(ang) * r * 1.4
            val oz = sz * Math.cos(ang) * r + uz * Math.sin(ang) * r * 1.4
            val back = rng.next() * 0.5
            val x = cx + ox - mx * back
            val y = cy + oy - my * back
            val z = cz + oz - mz * back
            if (f.nearFade(x, y, z) < 0.5f) continue
            val k = lines.add()
            lines.x[k] = x
            lines.y[k] = y
            lines.z[k] = z
            lines.dx[k] = mx.toFloat()
            lines.dy[k] = my.toFloat()
            lines.dz[k] = mz.toFloat()
            val ol = Math.sqrt(ox * ox + oy * oy + oz * oz)
            lines.ox[k] = (if (ol > 1.0E-6) ox / ol else 0.0).toFloat()
            lines.oy[k] = (if (ol > 1.0E-6) oy / ol else 0.0).toFloat()
            lines.oz[k] = (if (ol > 1.0E-6) oz / ol else 0.0).toFloat()
            lines.len[k] = Math.min(len * (0.6f + 0.6f * rng.next()), Math.max(SHORTEST, away(p, f, x, y, z) - CLEAR))
            lines.born[k] = lines.clock
            lines.life[k] = lifeOf(p, PER_BLOCK, Lines.CAP, lengthNow(p.speed)) * (0.7f + 0.6f * rng.next())
            lines.width[k] = wid * (0.6f + 0.8f * rng.next()) * near(p, f, x, y, z)
            lines.alpha[k] = p.alpha
            lines.drift[k] = 2.0f + 2.0f * rng.next()
            lines.speed[k] = p.speed
            lines.tint[k] = tint
        }
    }

    override fun drawStore(f: TrailFrame, store: TrailStyleBase.Store) {
        val l = store as Lines
        val op = opacity.getFloat() / 100.0f
        val g = glow.getFloat() / 100.0f
        val bow = curve.getFloat() / 100.0f
        RenderState.additive()
        for (i in 0 until l.n) {
            val u = Math.min(1.0f, (l.clock - l.born[i]) / Math.max(0.05f, l.life[i]))
            val wx = l.x[i]
            val wy = l.y[i]
            val wz = l.z[i]
            val a = op * l.alpha[i] * Math.min(1.0f, u * 7.0f) * fade(u) * f.nearFade(wx, wy, wz) * f.fog(wx, wy, wz)
            if (a <= 0.004f) continue
            val shade = f.lightAt(wx, wy, wz)
            val n = 5
            for (j in 0 until n) {
                val t = j.toFloat() / (n - 1)
                val b = Math.sin(t * Math.PI) * bow * 0.12 * l.len[i]
                Vfx.X[j] = wx - (l.dx[i] * l.len[i] * t) + l.ox[i] * b - f.viewX
                Vfx.Y[j] = wy - (l.dy[i] * l.len[i] * t) + l.oy[i] * b - f.viewY
                Vfx.Z[j] = wz - (l.dz[i] * l.len[i] * t) + l.oz[i] * b - f.viewZ
                Vfx.W[j] = l.width[i] * (0.4 + 0.6 * Math.sin(t * Math.PI + 0.15)).toFloat()
                var c = if (l.tint[i] != 0) l.tint[i] else colorAt(t, u, l.speed[i], f.colorTime, 0.0f)
                if (shade < 0.999f) c = ColorUtil.shade(c, shade)
                Vfx.C[j] = ColorUtil.mulAlpha(c, a * Math.sin(t * Math.PI * 0.92 + 0.12).toFloat())
            }
            TrailStrip.sides(0, n, 0, f.cam.posX, f.cam.posY, f.cam.posZ, 0.0f, null, 0)
            TrailStrip.draw(Textures.LINE_GLOW, 0, n, 2.5f + 3.0f * g, 0.0, 0.35f * (0.4f + g))
            for (j in 0 until n) {
                val c = Vfx.C[j]
                Vfx.C[j] = (c and 0xFF000000.toInt()) or (ColorUtil.core(c) and 0xFFFFFF)
            }
            TrailStrip.draw(Textures.LINE_CORE, 0, n, 1.0f, 0.0, 0.9f)
        }
    }

    internal class Lines : TrailStyleBase.Store {
        @JvmField val x = DoubleArray(CAP)
        @JvmField val y = DoubleArray(CAP)
        @JvmField val z = DoubleArray(CAP)
        @JvmField val dx = FloatArray(CAP)
        @JvmField val dy = FloatArray(CAP)
        @JvmField val dz = FloatArray(CAP)
        @JvmField val ox = FloatArray(CAP)
        @JvmField val oy = FloatArray(CAP)
        @JvmField val oz = FloatArray(CAP)
        @JvmField val len = FloatArray(CAP)
        @JvmField val born = FloatArray(CAP)
        @JvmField val life = FloatArray(CAP)
        @JvmField val width = FloatArray(CAP)
        @JvmField val alpha = FloatArray(CAP)
        @JvmField val drift = FloatArray(CAP)
        @JvmField val speed = FloatArray(CAP)
        @JvmField val tint = IntArray(CAP)

        @JvmField var n = 0
        @JvmField var oldest = 0
        @JvmField var clock = 0.0f

        fun add(): Int {
            if (n < CAP) return n++
            val i = oldest
            oldest = (oldest + 1) % CAP
            return i
        }

        override fun update(dt: Float) {
            clock += dt
            var w = 0
            for (i in 0 until n) {
                if (clock - born[i] >= life[i]) continue
                x[i] -= dx[i] * drift[i] * dt
                y[i] -= dy[i] * drift[i] * dt
                z[i] -= dz[i] * drift[i] * dt
                if (w != i) copy(i, w)
                ++w
            }
            n = w
            oldest = 0
        }

        private fun copy(a: Int, b: Int) {
            x[b] = x[a]
            y[b] = y[a]
            z[b] = z[a]
            dx[b] = dx[a]
            dy[b] = dy[a]
            dz[b] = dz[a]
            ox[b] = ox[a]
            oy[b] = oy[a]
            oz[b] = oz[a]
            len[b] = len[a]
            born[b] = born[a]
            life[b] = life[a]
            width[b] = width[a]
            alpha[b] = alpha[a]
            drift[b] = drift[a]
            speed[b] = speed[a]
            tint[b] = tint[a]
        }


        override fun size(): Int = n

        override fun clear() {
            n = 0
            oldest = 0
        }

        companion object {
            const val CAP = 240
        }
    }

    private companion object {
        const val PER_BLOCK = 7.0
        const val SHORTEST = 0.4f
        const val CLEAR = 3.0f
        const val LEAST_WAY = 0.3
    }
}
