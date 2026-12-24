/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.kill.styles

import xyz.zywl.visuals.fx.FxFrame
import xyz.zywl.visuals.fx.WarpShell
import xyz.zywl.visuals.module.kill.KillEffectsModule
import xyz.zywl.visuals.module.kill.KillFx
import xyz.zywl.visuals.module.kill.KillStyle
import xyz.zywl.visuals.module.kill.KillStyleBase
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Distortion
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.render.RenderState
import xyz.zywl.visuals.render.Textures
import xyz.zywl.visuals.render.Vfx
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.SliderSetting

class BlackHoleStyle(module: KillEffectsModule) : KillStyleBase(
    module, KillStyle.BLACK_HOLE, ColorSetting("blackhole.color", "Glow", "Color of the light falling in and the flash.", -4948737)
) {
    private val holeSize = setting(SliderSetting("blackhole.size", "Size", "How big the hole grows.", 0.5, 2.0, 1.0, 0.05).unit("x"))
    private val pull = setting(SliderSetting("blackhole.pull", "Pull Time", "How long it takes to swallow the body.", 0.6, 2.5, 1.3, 0.05).unit(" s"))
    private val ringColor = setting(ColorSetting("blackhole.ring", "Ring Color", "Color of the accretion ring.", -26052).secondary())

    private fun pullTime(fx: KillFx): Float = pull.getFloat() * if (fx.crit) 0.85f else 1.0f

    override fun seconds(fx: KillFx): Float = FORM + pullTime(fx) + COLLAPSE + 0.9f

    private fun radius(fx: KillFx): Double = 0.28 * holeSize.getFloat() * fx.size * if (fx.crit) 1.3 else 1.0

    override fun start(fx: KillFx) {
        val state = State()
        fx.data = state
        state.hx = fx.ctx.feetX - fx.ctx.dirX * 0.1
        state.hy = fx.ctx.feetY + 1.15
        state.hz = fx.ctx.feetZ - fx.ctx.dirZ * 0.1
        val order = floatArrayOf(0.28f, 0.4f, 0.03f, 0.08f, 0.15f, 0.21f)
        for (i in order.indices) {
            state.start[i] = order[i] + fx.rng.next() * 0.04f
            state.turn[i] = fx.rng.signed() * 5.0f
        }
        for (k in 0 until STREAKS) {
            state.streakAngle[k] = fx.rng.next() * 6.2832f
            state.streakStart[k] = fx.rng.next() * 0.85f
            state.streakRadius[k] = 1.6f + fx.rng.next() * 1.4f
        }
    }

    private fun pulling(fx: KillFx): Float = Easing.clamp01((fx.t - FORM) / pullTime(fx))

    private fun holeRadius(fx: KillFx): Double {
        val r = radius(fx)
        val t = fx.t
        val grow = Easing.outBack(Easing.clamp01(t / FORM))
        val end = FORM + pullTime(fx)
        val shrink = 1.0f - Easing.inCubic(Easing.clamp01((t - end) / COLLAPSE))
        return r * grow * shrink * (1.0 + 0.3 * pulling(fx))
    }

    override fun update(fx: KillFx, dt: Float) {
        val state = fx.data as State
        val end = FORM + pullTime(fx) + COLLAPSE
        if (!state.flashed && fx.t >= end) {
            state.flashed = true
            if (!fx.lod) {
                repeat(fx.count(34.0f, true)) {
                    val a = fx.rng.next() * 6.2832
                    val e = fx.rng.signed() * 1.2
                    val sp = 3.0f + fx.rng.next() * 4.0f
                    fx.particles.spawn(
                        1, state.hx, state.hy, state.hz, (Math.cos(a) * Math.cos(e)).toFloat() * sp, Math.sin(e).toFloat() * sp,
                        (Math.sin(a) * Math.cos(e)).toFloat() * sp, 0.45f + fx.rng.next() * 0.35f, 0.06f * fx.size
                    ).drag(2.5f).color(color, fx.rng.next()).alpha(fx.opacity).hot(0.8f)
                }
            }
        }
        if (!fx.lod && fx.t > 0.175f && fx.t < end && fx.rng.next() < dt * 30.0f) {
            val a = fx.rng.next() * 6.2832
            val e = fx.rng.signed() * 0.8
            val r = 1.5 + fx.rng.next()
            val x = state.hx + Math.cos(a) * Math.cos(e) * r
            val y = state.hy + Math.sin(e) * r
            val z = state.hz + Math.sin(a) * Math.cos(e) * r
            val life = 0.5f
            fx.particles.spawn(
                3, x, y, z, ((state.hx - x) / life).toFloat(), ((state.hy - y) / life).toFloat(),
                ((state.hz - z) / life).toFloat(), life, 0.05f * fx.size
            ).end(0.005f).color(color, fx.rng.next()).alpha(fx.opacity).hot(0.6f)
        }
    }

    override fun render(fx: KillFx, f: FxFrame) {
        val state = fx.data as State
        val a = fx.alpha()
        val pull = pulling(fx)
        val hr = holeRadius(fx)
        pullParts(fx, state, pull)
        fx.look.glow = color.getColor(0.5f)
        fx.look.glowAmount = 0.35f * Easing.smoothstep(0.0f, 0.3f, pull)
        fx.drawBody(f)
        fx.look.glowAmount = 0.0f
        RenderState.additive()
        val cx = f.rx(state.hx)
        val cy = f.ry(state.hy)
        val cz = f.rz(state.hz)
        val end = FORM + pullTime(fx)
        val warp = a * Easing.smoothstep(0.0f, FORM, fx.t) * (1.0f - Easing.smoothstep(end, end + COLLAPSE, fx.t))
        if (warp > 0.02f && !fx.lod && !f.preview && Distortion.refracts()) {
            WarpShell.draw(
                f, state.hx, state.hy, state.hz, hr * 2.4 + 0.1, 0.0, 1.0, 0.0, 1.0, 1.0,
                0.0, 1.0, 0.0, 0.0, 1.0, false, -1.1f, -1, 0.0f, warp * 0.7f, true
            )
            RenderState.additive()
        }
        if (hr > 0.002) {
            drawRing(fx, f, state, hr, a)
            RenderState.translucent(false)
            Vfx.sprite(Textures.GLOW, cx, cy, cz, hr * 3.2, 0.0f, ColorUtil.mulAlpha(-16777216, 0.85f * a))
            Vfx.sprite(Textures.BUBBLE, cx, cy, cz, hr * 2.05, 0.0f, ColorUtil.mulAlpha(-16777216, a))
            Vfx.flush()
            RenderState.additive()
            circle(cx, cy, cz, hr * 1.05, 0.03 * fx.size, ColorUtil.mulAlpha(ColorUtil.core(color.getColor(0.5f)), 0.8f * a))
        }
        drawStreaks(fx, f, state, a)
        val ft = (fx.t - (end + 0.132f)) / 0.6f
        if (ft > 0.0f && ft < 1.0f) {
            val fl = 1.0f - ft
            val g = Math.max(0.35f, fx.glow)
            Vfx.sprite(Textures.GLOW, cx, cy, cz, 4.5 * fx.size, 0.0f, ColorUtil.mulAlpha(color.getColor(0.5f), 0.8f * a * fl * fl * g))
            Vfx.sprite(Textures.FLARE, cx, cy, cz, 3.0 * fx.size, ft * 2.0f, ColorUtil.mulAlpha(ColorUtil.core(color.getColor(0.5f)), a * fl))
            val rr = (0.3 + 2.6 * Easing.outCubic(ft)) * fx.size
            circle(cx, cy, cz, rr, 0.25 * fx.size * fl, ColorUtil.mulAlpha(color.getColor(0.3f), 0.7f * a * fl))
        }
    }

    private fun pullParts(fx: KillFx, s: State, pull: Float) {
        for (i in 0 until 6) {
            val part = fx.parts[i]
            val rest = fx.rest[i]
            part.copy(rest)
            val u = Easing.clamp01((pull - s.start[i]) / 0.55f)
            if (u <= 0.0f) continue
            val e = Easing.inCubic(u)
            val ox = rest.x - s.hx
            val oy = rest.y - s.hy
            val oz = rest.z - s.hz
            val dist = Math.sqrt(ox * ox + oy * oy + oz * oz)
            val ang = e * (2.4 + s.turn[i] * 0.1)
            val c = Math.cos(ang)
            val sn = Math.sin(ang)
            val rx = ox * c - oz * sn
            val rz = ox * sn + oz * c
            val k = (1.0f - e).toDouble()
            part.x = s.hx + rx * k
            part.y = s.hy + oy * k
            part.z = s.hz + rz * k
            if (dist > 1.0E-4) {
                part.stretch = 1.0f + 2.5f * Math.sin(Math.PI * Math.min(1.0f, u * 1.2f)).toFloat()
                part.sx = s.hx - part.x
                part.sy = s.hy - part.y
                part.sz = s.hz - part.z
                val l = Math.sqrt(part.sx * part.sx + part.sy * part.sy + part.sz * part.sz)
                if (l > 1.0E-4) {
                    part.sx /= l
                    part.sy /= l
                    part.sz /= l
                    part.ox = part.x
                    part.oy = part.y
                    part.oz = part.z
                } else {
                    part.stretch = 1.0f
                }
            }
            part.scale = Math.max(0.05, 1.0 - 0.9 * e).toFloat()
            part.alpha = 1.0f - Easing.smoothstep(0.75f, 1.0f, u)
            part.visible = u < 1.0f
            val t = (s.turn[i] * e).toDouble()
            val ct = Math.cos(t)
            val st = Math.sin(t)
            for (row in 0 until 3) {
                val r0 = rest.r[row * 3]
                val r2 = rest.r[row * 3 + 2]
                part.r[row * 3] = r0 * ct - r2 * st
                part.r[row * 3 + 2] = r0 * st + r2 * ct
            }
        }
    }

    private fun drawRing(fx: KillFx, f: FxFrame, s: State, hr: Double, a: Float) {
        val n = 64
        val spinA = fx.t * 3.4
        val hx = f.rx(s.hx)
        val cam = Vfx.camera()
        var tx = cam.posX - hx
        val hy = f.ry(s.hy)
        var ty = cam.posY - hy
        val hz = f.rz(s.hz)
        var tz = cam.posZ - hz
        var tl = Math.sqrt(tx * tx + ty * ty + tz * tz)
        if (tl < 1.0E-4) {
            tx = 0.0
            ty = 0.0
            tz = 1.0
            tl = 1.0
        }
        var nx = tx / tl * 0.8
        var ny = ty / tl * 0.8 + 0.6
        var nz = tz / tl * 0.8
        val nl = Math.sqrt(nx * nx + ny * ny + nz * nz)
        ny /= nl
        nz /= nl
        nx /= nl
        var ex = ny * 0.0 - nz * 1.0
        var ey = nz * 0.0 - nx * 0.0
        var ez = nx * 1.0 - ny * 0.0
        var el = Math.sqrt(ex * ex + ey * ey + ez * ez)
        if (el < 1.0E-4) {
            ex = 1.0
            ey = 0.0
            ez = 0.0
            el = 1.0
        }
        ez /= el
        ey /= el
        ex /= el
        val gx = ny * ez - nz * ey
        val gy = nz * ex - nx * ez
        val gz = nx * ey - ny * ex
        for (band in 0 until 2) {
            val r = hr * if (band == 0) 2.2 else 1.55
            val w = hr * if (band == 0) 1.1 else 0.5
            for (i in 0 until n) {
                val ang = Math.PI * 2 * i / n
                val c = Math.cos(ang) * r
                val sn = Math.sin(ang) * r
                Vfx.X[i] = hx + ex * c + gx * sn
                Vfx.Y[i] = hy + ey * c + gy * sn
                Vfx.Z[i] = hz + ez * c + gz * sn
                Vfx.W[i] = w.toFloat()
                val along = ((ang + spinA) / (Math.PI * 2) % 1.0).toFloat()
                val bright = 0.55f + 0.45f * Math.sin(ang + spinA).toFloat()
                val color = ringColor.getColor(along)
                Vfx.C[i] = ColorUtil.mulAlpha(if (band == 0) color else ColorUtil.core(color), a * bright * if (band == 0) 0.7f else 0.9f)
            }
            Vfx.ribbon(Textures.LINE_GLOW, n, true)
        }
    }

    private fun drawStreaks(fx: KillFx, f: FxFrame, s: State, a: Float) {
        val p = pulling(fx)
        if (p <= 0.0f || p >= 1.0f || fx.lod) return
        var offset = 0
        for (k in 0 until STREAKS) {
            val u = (p - s.streakStart[k] * 0.6f) / 0.4f
            if (u <= 0.0f || u >= 1.0f) continue
            for (i in 0 until STREAK_POINTS) {
                val q = Easing.clamp01(u - i * 0.035f)
                val r = (s.streakRadius[k] * fx.size * (1.0f - Easing.inCubic(q))).toDouble() + 0.05
                val ang = s.streakAngle[k] + q * 4.5
                Vfx.X[offset + i] = f.rx(s.hx + Math.cos(ang) * r)
                Vfx.Y[offset + i] = f.ry(s.hy + Math.sin(ang * 0.7 + k) * r * 0.25)
                Vfx.Z[offset + i] = f.rz(s.hz + Math.sin(ang) * r)
                val fade = 1.0f - i.toFloat() / STREAK_POINTS
                Vfx.W[offset + i] = (0.05 * fx.size * fade).toFloat()
                Vfx.C[offset + i] = ColorUtil.mulAlpha(color.getColor(k.toFloat() / STREAKS), a * fade * (1.0f - u))
            }
            Vfx.ribbon(Textures.LINE_GLOW, offset, STREAK_POINTS, false)
            offset += STREAK_POINTS
        }
    }

    private class State {
        var hx = 0.0
        var hy = 0.0
        var hz = 0.0
        val start = FloatArray(6)
        val turn = FloatArray(6)
        val streakAngle = FloatArray(STREAKS)
        val streakStart = FloatArray(STREAKS)
        val streakRadius = FloatArray(STREAKS)
        var flashed = false
    }

    private companion object {
        const val FORM = 0.35f
        const val COLLAPSE = 0.22f
        const val STREAKS = 14
        const val STREAK_POINTS = 10

        fun circle(cx: Double, cy: Double, cz: Double, r: Double, w: Double, color: Int) {
            val n = 48
            val cam = Vfx.camera()
            for (i in 0 until n) {
                val a = Math.PI * 2 * i / n
                val c = Math.cos(a)
                val s = Math.sin(a)
                Vfx.X[i] = cx + (cam.rightX * c + cam.upX * s) * r
                Vfx.Y[i] = cy + (cam.rightY * c + cam.upY * s) * r
                Vfx.Z[i] = cz + (cam.rightZ * c + cam.upZ * s) * r
                Vfx.W[i] = w.toFloat()
                Vfx.C[i] = color
            }
            Vfx.ribbon(Textures.LINE_GLOW, n, true)
        }
    }
}
