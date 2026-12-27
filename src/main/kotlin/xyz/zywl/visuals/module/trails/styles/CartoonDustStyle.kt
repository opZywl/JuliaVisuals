/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.trails.styles

import java.util.Locale
import net.minecraft.client.Minecraft
import xyz.zywl.visuals.fx.Rng
import xyz.zywl.visuals.fx.kit.Comic
import xyz.zywl.visuals.fx.kit.Halftone
import xyz.zywl.visuals.fx.pass.FxPass
import xyz.zywl.visuals.fx.trail.GroundCache
import xyz.zywl.visuals.fx.trail.TrailAnchor
import xyz.zywl.visuals.module.trails.PlayerTrail
import xyz.zywl.visuals.module.trails.TrailFrame
import xyz.zywl.visuals.module.trails.TrailStyle
import xyz.zywl.visuals.module.trails.TrailStyleBase
import xyz.zywl.visuals.module.trails.TrailsModule
import xyz.zywl.visuals.render.Camera
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.render.RenderState
import xyz.zywl.visuals.render.Textures
import xyz.zywl.visuals.render.Vfx
import xyz.zywl.visuals.setting.BooleanSetting
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.SliderSetting

class CartoonDustStyle(module: TrailsModule) : TrailStyleBase(
    module, TrailStyle.CARTOON_DUST,
    spec().color("Puffs", -725535).signature(-2503240).length(0.8).anchor(TrailAnchor.FEET, true),
) {
    @JvmField val outline: ColorSetting
    @JvmField val puffSize: SliderSetting
    @JvmField val outlineWidth: SliderSetting
    @JvmField val halftone: BooleanSetting
    @JvmField val popOut: BooleanSetting
    @JvmField val skid: BooleanSetting
    @JvmField val actionLines: BooleanSetting
    private val rng = Rng()
    private val ground = GroundCache()
    private var linesShown = 0
    private var linesCounting = 0
    private var linesFrame = -1.0

    init {
        outline = signatureColor("outline", "Outline", "The puffs' bold outlines and the action lines.", -15658735, -12965302)
        doesNotApply(size, glow)
        puffSize = setting(SliderSetting("cartoon_dust.puffSize", "Puff Size", "How big the dust clouds are.", 50.0, 150.0, 100.0, 5.0).unit("%"))
        outlineWidth = setting(SliderSetting("cartoon_dust.outlineWidth", "Outline Width", "How bold the outlines are.", 50.0, 200.0, 100.0, 5.0).unit("%"))
        halftone = setting(BooleanSetting("cartoon_dust.halftone", "Halftone Shading", "Printed halftone dots in the puffs' shade.", true))
        popOut = setting(BooleanSetting("cartoon_dust.popOut", "Pop Out", "The puffs pop like bubbles at the end (off: they fade).", true))
        skid = setting(BooleanSetting("cartoon_dust.skid", "Skid Clouds", "Sharp turns kick up a bigger cloud.", true))
        actionLines = setting(BooleanSetting("cartoon_dust.actionLines", "Action Lines", "Short motion lines behind you while sprinting.", true))
    }

    protected override fun addLookTargets(out: MutableList<SliderSetting>) {
        out.add(puffSize)
    }

    protected override fun newStore(): TrailStyleBase.Store {
        return Puffs()
    }

    override fun update(f: TrailFrame) {
        val d = f.store(type) as Puffs?
        if (d != null && d.n > 0) {
            val w = breeze(f, f.eyeX, f.eyeY, f.eyeZ, PUFF_WIND)
            d.wx = w[0]
            d.wy = w[1]
            d.wz = w[2]
        }
        super.update(f)
    }

    override fun passes(): Int {
        return FxPass.TRANSLUCENT.bit()
    }

    override fun renderPass(p: PlayerTrail, f: TrailFrame, pass: FxPass) {
        if (p.ghost) {
            return
        }
        if (actionLines.get() && !p.isShot && !p.reduced && p.growing && p.speed > 5.0f) {
            lines(p, f)
        }
        if (!spawnPass(pass)) {
            return
        }
        val yaw = Math.toRadians(p.pose.bodyYaw.toDouble())
        val fx = (-Math.sin(yaw)).toFloat()
        val fz = Math.cos(yaw).toFloat()
        val due = piecesDue(p, 3.0, 6)
        val extra = if (skid.get() && p.growing && !p.isShot) turnSkid(p, f) else 0
        if (due == 0 && extra == 0) {
            return
        }
        val d = store<Puffs>(f)!!
        val w0 = PUFF * puffSize.getFloat() / 100.0f * p.widthScale
        val life = lengthNow(p.speed)
        for (i in 0 until due + extra) {
            if (module.piecesFull(f) || crowded(p, d.n, MAX_PUFFS)) break
            val big = i >= due
            placePiece(p, i)
            rng.seed((f.now * 5231.0).toInt() + i * 109 + p.entityId * 23)
            val side = rng.signed()
            val x = p.headX - fx.toDouble() * 0.25 + (fz * side).toDouble() * (if (big) 0.35 else 0.18)
            val z = p.headZ - fz.toDouble() * 0.25 - (fx * side).toDouble() * (if (big) 0.35 else 0.18)
            val g = if (p.isShot) Double.NaN else ground.surface(f.world, x, p.headY + 0.4, z, 0.6, 2.0)
            val y = (if (g.isNaN()) p.headY else g) + 0.12 + rng.next().toDouble() * 0.1
            if (f.nearFade(x, y, z) < 0.4f) continue
            val k = d.add()
            d.x[k] = x
            d.y[k] = y
            d.z[k] = z
            val back = if (big) 0.3f else 0.5f + rng.next() * 0.4f
            d.vx[k] = -fx * back + fz * side * 0.3f
            d.vz[k] = -fz * back - fx * side * 0.3f
            d.vy[k] = 0.2f + rng.next() * 0.3f
            d.born[k] = d.clock
            d.life[k] = life * (if (big) 1.2f else 0.6f + rng.next() * 0.4f)
            d.size[k] = w0 * (if (big) SKID else 0.8f + rng.next() * 0.4f) * near(p, f, x, y, z)
            d.turn[k] = rng.signed() * 0.4f
            d.alpha[k] = opacity.getFloat() / 100.0f * p.alpha
            d.spot[k] = rng.next()
            d.speed[k] = p.speed
            d.shape[k] = (rng.next() * 1000.0f).toInt()
            d.tint[k] = tint
            d.far[k] = p.reduced
        }
    }

    private fun turnSkid(p: PlayerTrail, f: TrailFrame): Int {
        val st = p.style!!
        val yaw = p.pose.bodyYaw
        if (f.now - st.vars[2] > 0.25) {
            val before = st.vars[1]
            st.vars[1] = yaw.toDouble()
            st.vars[2] = f.now
            val turn = Math.abs((((yaw.toDouble() - before) % 360.0 + 540.0) % 360.0 - 180.0).toFloat())
            if (turn > 55.0f && f.now - st.vars[0] > 0.45 && p.speed > 3.5f) {
                st.vars[0] = f.now
                return 3
            }
        }
        return 0
    }

    private fun lines(p: PlayerTrail, f: TrailFrame) {
        val yaw = Math.toRadians(p.pose.bodyYaw.toDouble())
        val fx = -Math.sin(yaw)
        val fz = Math.cos(yaw)
        val sz = -fx
        val ink = outlineColor() or ALPHA_MASK
        val op = opacity.getFloat() / 100.0f * p.alpha
        for (i in 0 until 3) {
            val phase = f.now * 6.5 + i.toDouble() * 2.1
            val cyc = phase - Math.floor(phase)
            if (cyc > 0.55) continue
            val a = op * Math.sin(Math.PI * cyc / 0.55).toFloat()
            val off = (i - 1).toDouble() * 0.22
            val h = 0.25 + i.toDouble() * 0.28
            val x0 = p.headX - fx * 0.45 + fz * off
            val y0 = p.headY + h
            val z0 = p.headZ - fz * 0.45 + sz * off
            val len = 0.5 + 0.15 * i.toDouble()
            val near = f.nearFade(x0, y0, z0)
            if (a * near <= 0.02f) continue
            for (k in 0 until 3) {
                val t = k.toDouble() / 2.0
                Vfx.X[k] = x0 - fx * len * t - f.viewX
                Vfx.Y[k] = y0 - f.viewY
                Vfx.Z[k] = z0 - fz * len * t - f.viewZ
                Vfx.W[k] = (0.035 * (if (k == 0) 1.0 else if (k == 1) 0.7 else 0.1)).toFloat()
                Vfx.C[k] = ColorUtil.mulAlpha(ink, a * near)
            }
            Vfx.ribbon(Textures.LINE_CORE, 3, false)
            if (!p.self || f.preview) continue
            if (f.now != linesFrame) {
                linesShown = linesCounting
                linesCounting = 0
                linesFrame = f.now
            }
            ++linesCounting
        }
    }

    private fun outlineColor(): Int {
        return if (tint != 0) ColorUtil.shade(tint, 0.25f) else outline.getColor(0.5f)
    }

    override fun renderPiecesPass(f: TrailFrame, pass: FxPass) {
        val d = f.store(type) as Puffs?
        if (d == null || d.n == 0) {
            return
        }
        for (i in 0 until d.n) {
            val dx = d.x[i] - f.eyeX
            val dy = d.y[i] - f.eyeY
            val dz = d.z[i] - f.eyeZ
            d.dist[i] = dx * dx + dy * dy + dz * dz
            var j = i
            while (j > 0 && d.dist[d.order[j - 1]] < d.dist[i]) {
                d.order[j] = d.order[j - 1]
                --j
            }
            d.order[j] = i
        }
        val cam = Vfx.camera()
        val ink = outline.getColor(0.5f) or ALPHA_MASK
        val lineW = outlineWidth.getFloat() / 100.0f
        RenderState.translucent(false)
        puffs(f, d, cam, ink, lineW, true)
        val dots = halftone.get() && Halftone.usable()
        if (dots) {
            Vfx.flush()
            val period = Math.max(3.0f, Minecraft.getMinecraft().displayHeight.toFloat() / 200.0f)
            Halftone.begin(period, (ink and 0xFFFFFF) or 0x99000000.toInt(), 1.0f)
        }
        try {
            puffs(f, d, cam, ink, lineW, false)
            Vfx.flush()
        } finally {
            if (dots) {
                Halftone.end()
            }
        }
    }

    private fun puffs(f: TrailFrame, d: Puffs, cam: Camera, ink: Int, lineW: Float, far: Boolean) {
        for (o in 0 until d.n) {
            val i = d.order[o]
            if (d.far[i] != far) continue
            val age = d.clock - d.born[i]
            val u = Math.min(1.0f, age / Math.max(0.05f, d.life[i]))
            val x = d.x[i]
            val y = d.y[i]
            val z = d.z[i]
            var scale: Float = Easing.outBack(Easing.clamp01(age / POP_IN), 2.6f) * (0.35f + 0.65f * Easing.clamp01(age / POP_IN))
            scale *= 1.0f + 0.3f * u
            var a: Float = d.alpha[i] * f.nearFade(x, y, z) * f.fog(x, y, z)
            if (popOut.get()) {
                val q = Easing.clamp01((u - 0.86f) / POP_OUT)
                scale *= if (q < 0.4f) 1.0f + 0.35f * (q / 0.4f) else 1.35f * (1.0f - Easing.smoothstep(0.4f, 1.0f, q))
            } else {
                a *= 1.0f - Easing.smoothstep(0.55f, 1.0f, u)
            }
            if (a <= 0.01f || scale <= 0.01f) continue
            val fill = lit(if (d.tint[i] != 0) d.tint[i] else colorAt(d.spot[i], u, d.speed[i], f.colorTime, 0.0f), f, x, y, z) or ALPHA_MASK
            val line = if (d.tint[i] != 0) ColorUtil.shade(d.tint[i], 0.25f) or ALPHA_MASK else ink
            val w = (d.size[i] * scale).toDouble()
            Comic.puff(d.shape[i], x - f.viewX, y - f.viewY, z - f.viewZ, cam.rightX, cam.rightY, cam.rightZ, cam.upX, cam.upY, cam.upZ, w, w * 0.82, d.turn[i].toDouble(), ColorUtil.mulAlpha(fill, a), ColorUtil.mulAlpha(line, a), lineW)
        }
    }

    override fun stateForTest(): String {
        return String.format(Locale.ROOT, "puff %.0f%%, outline %.0f%%, halftone %s (%s), pop out %s, skid %s, lines %s (%d of yours drawn lately)", puffSize.getFloat(), outlineWidth.getFloat(), if (halftone.get()) "on" else "off", if (Halftone.usable()) "shader" else "printed", if (popOut.get()) "on" else "off", if (skid.get()) "on" else "off", if (actionLines.get()) "on" else "off", Math.max(linesShown, linesCounting))
    }

    internal class Puffs : TrailStyleBase.Store {
        @JvmField val x = DoubleArray(MAX_PUFFS)
        @JvmField val y = DoubleArray(MAX_PUFFS)
        @JvmField val z = DoubleArray(MAX_PUFFS)
        @JvmField val vx = FloatArray(MAX_PUFFS)
        @JvmField val vy = FloatArray(MAX_PUFFS)
        @JvmField val vz = FloatArray(MAX_PUFFS)
        @JvmField val born = FloatArray(MAX_PUFFS)
        @JvmField val life = FloatArray(MAX_PUFFS)
        @JvmField val size = FloatArray(MAX_PUFFS)
        @JvmField val turn = FloatArray(MAX_PUFFS)
        @JvmField val alpha = FloatArray(MAX_PUFFS)
        @JvmField val spot = FloatArray(MAX_PUFFS)
        @JvmField val speed = FloatArray(MAX_PUFFS)
        @JvmField val shape = IntArray(MAX_PUFFS)
        @JvmField val tint = IntArray(MAX_PUFFS)
        @JvmField val order = IntArray(MAX_PUFFS)
        @JvmField val far = BooleanArray(MAX_PUFFS)
        @JvmField val dist = DoubleArray(MAX_PUFFS)
        @JvmField var n = 0
        @JvmField var oldest = 0
        @JvmField var clock = 0.0f
        @JvmField var wx = 0.0f
        @JvmField var wy = 0.0f
        @JvmField var wz = 0.0f

        @JvmName("add") internal fun add(): Int {
            if (n < MAX_PUFFS) {
                return n++
            }
            val i = oldest
            oldest = (oldest + 1) % MAX_PUFFS
            return i
        }

        override fun update(dt: Float) {
            clock += dt
            if (dt <= 0.0f) {
                return
            }
            val damp = Math.exp(-3.0 * dt.toDouble()).toFloat()
            var w = 0
            for (i in 0 until n) {
                if (clock - born[i] >= life[i]) continue
                vx[i] = vx[i] * damp
                vy[i] = vy[i] * damp
                vz[i] = vz[i] * damp
                x[i] = x[i] + ((vx[i] + wx) * dt).toDouble()
                y[i] = y[i] + ((vy[i] + wy) * dt).toDouble()
                z[i] = z[i] + ((vz[i] + wz) * dt).toDouble()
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
            size[b] = size[a]
            turn[b] = turn[a]
            alpha[b] = alpha[a]
            spot[b] = spot[a]
            speed[b] = speed[a]
            shape[b] = shape[a]
            tint[b] = tint[a]
            far[b] = far[a]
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
        const val MAX_PUFFS = 240
        const val PUFF = 0.42f
        const val SKID = 1.8f
        const val POP_IN = 0.12f
        const val POP_OUT = 0.14f
        const val PUFF_WIND = 0.3f
        const val ALPHA_MASK = -0x1000000
    }
}
