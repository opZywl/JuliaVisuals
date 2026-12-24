/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.kill.styles

import xyz.zywl.visuals.fx.FxFrame
import xyz.zywl.visuals.fx.Neon
import xyz.zywl.visuals.fx.Rng
import xyz.zywl.visuals.module.kill.KillEffectsModule
import xyz.zywl.visuals.module.kill.KillFx
import xyz.zywl.visuals.module.kill.KillStyle
import xyz.zywl.visuals.module.kill.KillStyleBase
import xyz.zywl.visuals.module.kill.SkinDust
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.DissolveShader
import xyz.zywl.visuals.render.Distortion
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.render.Procedural
import xyz.zywl.visuals.render.RenderState
import xyz.zywl.visuals.render.Textures
import xyz.zywl.visuals.render.Vfx
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.Displayable
import xyz.zywl.visuals.setting.ModeSetting
import xyz.zywl.visuals.setting.SliderSetting

class BeamStyle(module: KillEffectsModule) : KillStyleBase(
    module, KillStyle.BEAM, ColorSetting("beam.color", "Color", "Color of the beam's glow.", -8399617)
) {
    private val variant = setting(ModeSetting("beam.variant", "Variant", "Which beam.", Variant::class.java, Variant.PILLAR).style(ModeSetting.Style.CHIPS))
    private val width = setting(SliderSetting("beam.width", "Width", "How thick the beam is.", 0.5, 2.0, 1.0, 0.05).unit("x"))
    private val height = setting(SliderSetting("beam.height", "Height", "How high up the beam starts.", 10.0, 60.0, 30.0, 1.0).unit(" blocks"))
    private val duration = setting(SliderSetting("beam.duration", "Duration", "How long the beam lasts.", 0.5, 2.0, 1.0, 0.05).unit("x"))
    private val boltRng = Rng()

    private fun dustSample(fx: KillFx, s: State, up: Boolean, share: Float) {
        s.dust.sample(fx, fx.count(if (variant.get() == Variant.LIGHTNING) 320.0f else 260.0f, true)) { x, y, z ->
            val h = Easing.clamp01(((y - fx.ctx.feetY) / 2.0).toFloat())
            val noise = DissolveShader.noiseAt(x - fx.ctx.body.pose.x, y - fx.ctx.body.pose.y, z - fx.ctx.body.pose.z)
            DissolveShader.thresholdAt(if (up) h else 1.0f - h, noise, share, 0.08f)
        }
    }


    override fun seconds(fx: KillFx): Float {
        val base = if (variant.get() == Variant.LIGHTNING) 2.2f else if (variant.get() == Variant.ORBITAL) 2.6f else 2.3f
        return base * duration.getFloat()
    }

    private fun time(fx: KillFx): Float {
        return fx.t / duration.getFloat()
    }

    private fun beamWidth(fx: KillFx): Double {
        return 0.55 * width.getFloat().toDouble() * fx.size.toDouble() * (if (fx.crit) 1.5 else 1.0)
    }

    override fun start(fx: KillFx) {
        val s = State()
        fx.data = s
        val up = variant.get() != Variant.LIGHTNING
        val share = noiseShare()
        dustSample(fx, s, up, share)
        for (i in 0 until s.arc.size) {
            s.arc[i] = fx.rng.next() * 6.2832f
        }
    }

    private fun noiseShare(): Float {
        return if (variant.get() == Variant.LIGHTNING) 0.7f else 0.3f
    }

    private fun dissolve(fx: KillFx): Float {
        val t = time(fx)
        return when (variant.get()) {
            Variant.LIGHTNING -> Easing.smoothstep(0.0f, 1.0f, Easing.clamp01((t - 0.62f) / 1.0f))
            Variant.ORBITAL -> Easing.clamp01((t - 0.5f) / 0.55f)
            Variant.PILLAR -> Easing.clamp01((t - 0.35f) / 1.05f)
        }
    }

    override fun update(fx: KillFx, dt: Float) {
        val s = fx.data as State
        val v = variant.get()
        val t = time(fx)
        val p = dissolve(fx)
        val rng = fx.rng
        val lift = if (v == Variant.PILLAR) liftOf(t) else 0.0
        val d = s.dust
        while (d.next < d.count && d.at[d.next] <= p) {
            val i = d.next
            ++d.next
            val x = fx.ctx.feetX + d.x[i].toDouble()
            val y = fx.ctx.feetY + d.y[i].toDouble() + lift
            val z = fx.ctx.feetZ + d.z[i].toDouble()
            when (v) {
                Variant.LIGHTNING -> {
                    fx.particles.spawn(12, x, y, z, rng.signed() * 0.3f, 0.3f + rng.next() * 0.6f, rng.signed() * 0.3f, 1.2f + rng.next() * 0.8f, (0.03f + rng.next() * 0.03f) * fx.size).drag(0.8f).end(0.01f).color(ColorUtil.lerp(-14935528, -11909566, rng.next())).alpha(fx.opacity).fade(0.0f, 0.5f)
                    if (!(rng.next() < 0.3f)) continue
                    fx.particles.spawn(7, x, y, z, rng.signed() * 0.4f, 0.5f + rng.next() * 0.7f, rng.signed() * 0.4f, 0.6f + rng.next() * 0.6f, (0.04f + rng.next() * 0.03f) * fx.size).drag(1.0f).color(ColorUtil.lerp(-38374, -19641, rng.next())).alpha(fx.opacity).hot(0.9f)
                }
                Variant.ORBITAL -> {
                    fx.particles.spawn(7, x, y, z, rng.signed() * 0.8f, 2.0f + rng.next() * 3.0f, rng.signed() * 0.8f, 0.5f + rng.next() * 0.6f, (0.04f + rng.next() * 0.04f) * fx.size).drag(1.3f).color(ColorUtil.lerp(d.color[i], color.getColor(rng.next()), 0.6f)).alpha(fx.opacity).hot(0.8f)
                }
                Variant.PILLAR -> {
                    fx.particles.spawn(3, x, y, z, rng.signed() * 0.15f, 1.2f + rng.next() * 1.6f, rng.signed() * 0.15f, 0.8f + rng.next() * 0.8f, (0.05f + rng.next() * 0.04f) * fx.size).drag(0.4f).color(ColorUtil.lerp(d.color[i], color.getColor(rng.next()), 0.55f)).alpha(fx.opacity).hot(0.6f)
                }
            }
        }
        if (v != Variant.LIGHTNING && !fx.lod && beamOpen(fx) > 0.3f && rng.next() < dt * 40.0f) {
            val r = beamWidth(fx) * 0.45 * rng.next().toDouble()
            val a = rng.next().toDouble() * 6.2832
            fx.particles.spawn(3, fx.ctx.feetX + Math.cos(a) * r, fx.ctx.feetY + rng.next().toDouble() * 3.5, fx.ctx.feetZ + Math.sin(a) * r, 0.0f, 1.5f + rng.next() * 2.0f, 0.0f, 0.9f, 0.05f * fx.size).color(color, rng.next()).alpha(fx.opacity).hot(0.7f).flags(2)
        }
        if (v == Variant.LIGHTNING && !s.fired && t >= 0.0f) {
            s.fired = true
            fx.burst(fx.ctx.feetX, fx.ctx.feetY + 1.8, fx.ctx.feetZ, 0.0, 1.0, 0.0, fx.count(18.0f, true), 5.0f, 1.0f)
        }
        if (v == Variant.ORBITAL && !s.fired && t >= 0.45f) {
            s.fired = true
            if (!fx.lod) {
                for (i in 0 until fx.count(26.0f, true)) {
                    val a = rng.next().toDouble() * 6.2832
                    val sp = 3.0f + rng.next() * 4.0f
                    fx.particles.spawn(1, fx.ctx.feetX, fx.ctx.groundY + 0.05, fx.ctx.feetZ, Math.cos(a).toFloat() * sp, 1.0f + rng.next() * 2.0f, Math.sin(a).toFloat() * sp, 0.5f + rng.next() * 0.4f, 0.06f * fx.size).gravity(9.0f).drag(1.5f).ground(fx.ctx.groundY + 0.02, 1, 0.3f).color(color, rng.next()).alpha(fx.opacity).hot(0.8f)
                }
            }
        }
    }

    private fun liftOf(t: Float): Double {
        return 0.4 * Easing.inOutSine(Easing.clamp01((t - 0.3f) / 1.2f)).toDouble()
    }

    private fun beamOpen(fx: KillFx): Float {
        val t = time(fx)
        if (variant.get() == Variant.ORBITAL) {
            if (t < 0.45f) {
                return 0.0f
            }
            return Easing.outCubic(Easing.clamp01((t - 0.45f) / 0.08f)) * (1.0f - Easing.smoothstep(1.8f, 2.5f, t))
        }
        return Easing.outCubic(Easing.clamp01((t - 0.08f) / 0.3f)) * (1.0f - Easing.smoothstep(1.45f, 2.2f, t))
    }

    override fun render(fx: KillFx, f: FxFrame) {
        when (variant.get()) {
            Variant.LIGHTNING -> renderLightning(fx, f)
            Variant.ORBITAL -> renderOrbital(fx, f)
            Variant.PILLAR -> renderPillar(fx, f)
        }
    }

    private fun column(fx: KillFx, f: FxFrame, w: Double, a: Float, pulse: Float) {
        if (a <= 0.003f || w <= 0.002) {
            return
        }
        val x = f.rx(fx.ctx.feetX)
        val z = f.rz(fx.ctx.feetZ)
        val y0 = f.ry(fx.ctx.groundY)
        val y1 = f.ry(fx.ctx.groundY + height.getFloat().toDouble())
        val c = color.getColor(0.3f)
        val glow = Math.max(0.35f, fx.glow)
        RenderState.additive()
        Vfx.line(Textures.LINE_GLOW, x, y0, z, x, y1, z, w * 3.4, ColorUtil.mulAlpha(c, 0.3f * a * glow), ColorUtil.mulAlpha(c, 0.0f))
        Vfx.line(Textures.LINE_GLOW, x, y0, z, x, y1, z, w * 1.5, ColorUtil.mulAlpha(color.getColor(0.6f), 0.75f * a * pulse), ColorUtil.mulAlpha(c, 0.1f * a))
        Vfx.line(Textures.LINE_CORE, x, y0, z, x, y1, z, w * 0.42, coreColor(c, 0.95f * a), coreColor(c, 0.25f * a))
        val half = w * 0.6
        var rx = Vfx.camera().rightX
        var rz = Vfx.camera().rightZ
        val rl = Math.sqrt(rx * rx + rz * rz)
        if (rl > 1.0E-4) {
            val scroll = fx.t.toDouble() * 1.8
            val sc = ColorUtil.mulAlpha(ColorUtil.core(c), 0.35f * a)
            rx /= rl
            rz /= rl
            Vfx.quadUV(Textures.STREAKS, x - rx * half, y0, z - rz * half, 0.0, scroll, sc, x + rx * half, y0, z + rz * half, 1.0, scroll, sc, x + rx * half, y1, z + rz * half, 1.0, scroll + height.getFloat().toDouble() * 0.15, ColorUtil.mulAlpha(sc, 0.0f), x - rx * half, y1, z - rz * half, 0.0, scroll + height.getFloat().toDouble() * 0.15, ColorUtil.mulAlpha(sc, 0.0f))
        }
    }

    private fun shimmer(fx: KillFx, f: FxFrame, radius: Double, strength: Float, a: Float) {
        if (a <= 0.02f || fx.lod || f.preview || !Distortion.refracts()) {
            return
        }
        val x = fx.ctx.feetX - f.viewX
        val z = fx.ctx.feetZ - f.viewZ
        val y0 = fx.ctx.groundY - f.viewY
        val wobble = 0.85f + 0.15f * Math.sin((fx.t * 23.0f).toDouble()).toFloat()
        Vfx.flush()
        Distortion.begin(f.frameId, strength * wobble, -1, 0.0f, a * 0.6f, true)
        val segments = 16
        val rings = 4
        val top = height.getFloat().toDouble()
        for (j in 0 until rings) {
            val h0 = top * j.toDouble() / rings.toDouble()
            val h1 = top * (j + 1).toDouble() / rings.toDouble()
            val r0 = radius * (1.0 - 0.6 * j.toDouble() / rings.toDouble())
            val r1 = radius * (1.0 - 0.6 * (j + 1).toDouble() / rings.toDouble())
            for (i in 0 until segments) {
                val a0 = Math.PI * 2 * i.toDouble() / segments.toDouble()
                val a1 = Math.PI * 2 * (i + 1).toDouble() / segments.toDouble()
                val c0 = Math.cos(a0)
                val s0 = Math.sin(a0)
                val c1 = Math.cos(a1)
                val s1 = Math.sin(a1)
                Distortion.vertex(x + c0 * r0, y0 + h0, z + s0 * r0, c0, 0.0, s0)
                Distortion.vertex(x + c1 * r0, y0 + h0, z + s1 * r0, c1, 0.0, s1)
                Distortion.vertex(x + c1 * r1, y0 + h1, z + s1 * r1, c1, 0.0, s1)
                Distortion.vertex(x + c0 * r1, y0 + h1, z + s0 * r1, c0, 0.0, s0)
            }
        }
        Distortion.end()
        RenderState.additive()
    }

    private fun dissolveBody(fx: KillFx, f: FxFrame, p: Float, up: Boolean, edge: Int, lift: Double) {
        if (p >= 1.0f) {
            return
        }
        for (part in fx.parts) {
            part.y += lift
        }
        if (DissolveShader.available()) {
            fx.look.dissolve = p
            fx.look.sweepX = 0.0
            fx.look.sweepY = if (up) 1.0 else -1.0
            fx.look.sweepZ = 0.0
            fx.look.sweepFrom = if (up) fx.ctx.feetY else -(fx.ctx.feetY + 2.0)
            fx.look.sweepLength = 2.0
            fx.look.dissolveNoise = noiseShare()
            fx.look.edgeColor = edge or -0x1000000
            fx.look.edgeWidth = 0.08f
        } else {
            fx.look.dissolve = -1.0f
            fx.look.alpha = 1.0f - Easing.smoothstep(0.0f, 0.95f, p)
        }
        fx.drawBody(f)
        fx.look.alpha = 1.0f
        for (part in fx.parts) {
            part.y -= lift
        }
    }

    private fun renderPillar(fx: KillFx, f: FxFrame) {
        val t = time(fx)
        val a = fx.alpha()
        val open = beamOpen(fx)
        val w = beamWidth(fx) * (0.04 + 0.96 * open.toDouble()) * (1.0f - Easing.smoothstep(1.5f, 2.2f, t) * 0.7f).toDouble()
        val lineA = Easing.smoothstep(0.0f, 0.05f, t) * (1.0f - Easing.smoothstep(1.9f, 2.25f, t))
        val pulse = 0.85f + 0.15f * Math.sin((t * 17.0f).toDouble()).toFloat()
        fx.look.glow = color.getColor(0.5f)
        fx.look.glowAmount = 0.45f * open * Math.max(0.3f, fx.glow)
        dissolveBody(fx, f, dissolve(fx), true, ColorUtil.core(color.getColor(0.5f)), liftOf(t))
        column(fx, f, w, a * lineA, pulse)
        val gx = f.rx(fx.ctx.feetX)
        val gy = f.ry(fx.ctx.groundY) + 0.02
        val gz = f.rz(fx.ctx.feetZ)
        val ringT = Easing.clamp01((t - 0.2f) / 0.55f)
        if (ringT > 0.0f && ringT < 1.0f) {
            val r = (0.5 + 2.6 * Easing.outCubic(ringT).toDouble()) * fx.size.toDouble() * (if (fx.crit) 1.6 else 1.0)
            RenderState.decal(true)
            Vfx.flatRing(Textures.LINE_GLOW, gx, gy, gz, r, 0.45 * fx.size.toDouble(), 64, ColorUtil.mulAlpha(color.getColor(0.4f), a * (1.0f - ringT)))
            RenderState.decal(false)
        }
        val pool = open * a
        if (pool > 0.01f) {
            RenderState.decal(true)
            Vfx.flatSprite(Textures.GROUND_GLOW, gx, gy, gz, 1.6 * fx.size.toDouble() * (if (fx.crit) 1.4 else 1.0), t.toDouble() * 0.4, ColorUtil.mulAlpha(color.getColor(0.2f), 0.7f * pool))
            RenderState.decal(false)
        }
        Vfx.sprite(Textures.GLOW, gx, gy + 0.3, gz, 2.4 * fx.size.toDouble(), 0.0f, ColorUtil.mulAlpha(color.getColor(0.5f), 0.35f * pool * Math.max(0.3f, fx.glow)))
    }

    private fun flicker(fx: KillFx, t: Float): Int {
        val n = if (fx.crit) 4 else 3
        for (i in 0 until n) {
            if (!(t >= FLICKERS[i][0]) || !(t < FLICKERS[i][1])) continue
            return i
        }
        return -1
    }

    private fun renderLightning(fx: KillFx, f: FxFrame) {
        val s = fx.data as State
        val t = time(fx)
        val a = fx.alpha()
        val flash = if (flicker(fx, t) >= 0) 1.0f else 0.0f
        fx.look.glow = -1
        fx.look.glowAmount = flash * 0.9f
        fx.look.tint = -15461614
        fx.look.tintAmount = 0.93f * Easing.smoothstep(0.04f, 0.3f, t)
        dissolveBody(fx, f, dissolve(fx), false, -42478, 0.0)
        fx.look.glowAmount = 0.0f
        val gx = f.rx(fx.ctx.feetX)
        val gy = f.ry(fx.ctx.groundY) + 0.02
        val gz = f.rz(fx.ctx.feetZ)
        val scorch = (if (fx.crit) 1.5 else 1.1) * fx.size.toDouble()
        val mark = a * (1.0f - Easing.smoothstep(1.4f, 2.2f, t)) * Easing.smoothstep(0.0f, 0.06f, t)
        if (mark > 0.01f) {
            RenderState.translucent(false)
            RenderState.decal(true)
            Vfx.flatSprite(Textures.GLOW, gx, gy, gz, scorch * 1.1, fx.seed.toDouble(), ColorUtil.mulAlpha(-16119544, 0.95f * mark))
            Vfx.flatSprite(Textures.GLOW, gx, gy, gz, scorch * 0.6, (fx.seed + 1).toDouble(), ColorUtil.mulAlpha(-16448508, 0.8f * mark))
            RenderState.additive()
            val heat = 1.0f - Easing.smoothstep(0.05f, 1.4f, t)
            val hot = ColorUtil.lerp(-5232120, -20400, heat * heat)
            Vfx.flatSprite(Textures.GLOW, gx, gy + 0.005, gz, scorch * 0.55, fx.seed.toDouble() * 0.1, ColorUtil.mulAlpha(hot, 0.85f * mark * heat))
            RenderState.decal(false)
        }
        val crawl = a * Easing.smoothstep(0.05f, 0.15f, t) * (1.0f - Easing.smoothstep(0.9f, 1.3f, t))
        if (crawl > 0.01f && !fx.lod) {
            val bucket = (t / 0.05f).toInt()
            val arcs = if (fx.crit) 6 else 4
            for (k2 in 0 until arcs) {
                boltRng.seed(fx.seed + k2 * 131, bucket)
                val ang = s.arc[k2].toDouble() + boltRng.signed().toDouble() * 0.4
                val r0 = scorch * (0.3 + 0.3 * boltRng.next().toDouble())
                val r1 = r0 + scorch * (0.4 + 0.6 * boltRng.next().toDouble())
                val n = Procedural.bolt(boltRng, 0, fx.ctx.feetX + Math.cos(ang) * r0, fx.ctx.groundY + 0.04, fx.ctx.feetZ + Math.sin(ang) * r0, fx.ctx.feetX + Math.cos(ang) * r1, fx.ctx.groundY + 0.04, fx.ctx.feetZ + Math.sin(ang) * r1, 3, 0.35)
                for (i in 0 until n) {
                    Vfx.X[i] = f.rx(Vfx.X[i])
                    Vfx.Y[i] = f.ry(fx.ctx.groundY + 0.04)
                    Vfx.Z[i] = f.rz(Vfx.Z[i])
                    Vfx.W[i] = (0.05 * fx.size.toDouble() * (1.0 - i.toDouble() / n.toDouble())).toFloat()
                    Vfx.C[i] = ColorUtil.mulAlpha(color.getColor(i.toFloat() / n.toFloat()), crawl * (0.6f + 0.4f * boltRng.next()))
                }
                Neon.add(0, n, false)
                Neon.flush()
            }
        }
        val k = flicker(fx, t)
        if (k >= 0) {
            boltRng.seed(fx.seed, k * 7919)
            val topX = fx.ctx.feetX + (boltRng.signed() * 3.0f).toDouble()
            val topZ = fx.ctx.feetZ + (boltRng.signed() * 3.0f).toDouble()
            val topY = fx.ctx.groundY + height.getFloat().toDouble()
            val n = Procedural.bolt(boltRng, 0, topX, topY, topZ, fx.ctx.feetX, fx.ctx.feetY + 1.9, fx.ctx.feetZ, 6, 0.18)
            var offset = n
            val forks = 2 + boltRng.nextInt(3)
            for (j in 0 until forks) {
                if (n <= 8) break
                val from = 2 + boltRng.nextInt(n / 2)
                val bx = Vfx.X[from]
                val by = Vfx.Y[from]
                val bz = Vfx.Z[from]
                val len = 2.5 + boltRng.next().toDouble() * 4.0
                val bp = Procedural.bolt(boltRng, offset, bx, by, bz, bx + boltRng.signed().toDouble() * len * 0.7, by - len, bz + boltRng.signed().toDouble() * len * 0.7, 3, 0.3)
                boltPoints(f, offset, bp, 0.08 * width.getFloat().toDouble() * fx.size.toDouble(), a * 0.7f)
                offset += bp
            }
            boltPoints(f, 0, n, 0.2 * width.getFloat().toDouble() * fx.size.toDouble() * (if (fx.crit) 1.5 else 1.0), a)
            Neon.flush(1.2f, 1.0f, 1.2f)
            Vfx.sprite(Textures.GLOW, f.rx(fx.ctx.feetX), f.ry(fx.ctx.feetY + 1.2), f.rz(fx.ctx.feetZ), 5.0 * fx.size.toDouble(), 0.0f, ColorUtil.mulAlpha(-1, 0.55f * a * Math.max(0.4f, fx.glow)))
            Vfx.sprite(Textures.GLOW, f.rx(fx.ctx.feetX), f.ry(fx.ctx.groundY + 0.2), f.rz(fx.ctx.feetZ), 3.0 * fx.size.toDouble(), 0.0f, ColorUtil.mulAlpha(color.getColor(0.5f), 0.6f * a))
        }
    }

    private fun boltPoints(f: FxFrame, offset: Int, n: Int, w: Double, a: Float) {
        for (i in offset until (offset + n)) {
            val s = (i - offset).toFloat() / Math.max(1, n - 1).toFloat()
            Vfx.X[i] = f.rx(Vfx.X[i])
            Vfx.Y[i] = f.ry(Vfx.Y[i])
            Vfx.Z[i] = f.rz(Vfx.Z[i])
            Vfx.W[i] = (w * (0.6 + 0.4 * s.toDouble())).toFloat()
            Vfx.C[i] = ColorUtil.mulAlpha(color.getColor(s), a)
        }
        Neon.add(offset, n, false)
    }

    private fun renderOrbital(fx: KillFx, f: FxFrame) {
        val t = time(fx)
        val a = fx.alpha()
        val gx = f.rx(fx.ctx.feetX)
        val gy = f.ry(fx.ctx.groundY) + 0.02
        val gz = f.rz(fx.ctx.feetZ)
        val open = beamOpen(fx)
        fx.look.glow = color.getColor(0.5f)
        fx.look.glowAmount = 0.6f * open
        dissolveBody(fx, f, dissolve(fx), true, ColorUtil.core(color.getColor(0.5f)), 0.0)
        if (t < 0.55f) {
            val lock = Easing.smoothstep(0.0f, 0.4f, t)
            val wob = (1.0f - lock) * 1.6f
            val topX = fx.ctx.feetX + (Procedural.noise(t * 7.0f, fx.seed) * wob).toDouble()
            val topZ = fx.ctx.feetZ + (Procedural.noise(t * 7.0f, fx.seed + 5) * wob).toDouble()
            val aimX = fx.ctx.feetX + (Procedural.noise(t * 9.0f, fx.seed + 9) * wob).toDouble() * 0.3
            val aimZ = fx.ctx.feetZ + (Procedural.noise(t * 9.0f, fx.seed + 13) * wob).toDouble() * 0.3
            val blink = if (t < 0.4f) 1.0f else if ((t * 30.0f).toInt() % 2 == 0) 1.0f else 0.4f
            val la = a * Easing.smoothstep(0.0f, 0.05f, t) * blink
            val c = color.getColor(0.8f)
            Vfx.line(Textures.LINE_GLOW, f.rx(topX), f.ry(fx.ctx.groundY + height.getFloat().toDouble()), f.rz(topZ), f.rx(aimX), f.ry(fx.ctx.feetY + 1.0), f.rz(aimZ), 0.12 * fx.size.toDouble(), ColorUtil.mulAlpha(c, 0.0f), ColorUtil.mulAlpha(c, 0.8f * la))
            Vfx.line(Textures.LINE_CORE, f.rx(topX), f.ry(fx.ctx.groundY + height.getFloat().toDouble()), f.rz(topZ), f.rx(aimX), f.ry(fx.ctx.feetY + 1.0), f.rz(aimZ), 0.03 * fx.size.toDouble(), coreColor(c, 0.1f * la), coreColor(c, 0.95f * la))
            val r = (1.7 - 1.0 * lock.toDouble()) * fx.size.toDouble()
            RenderState.decal(true)
            Vfx.flatRing(Textures.LINE_CORE, gx, gy, gz, r, 0.05 * fx.size.toDouble(), 64, ColorUtil.mulAlpha(c, 0.85f * la))
            Vfx.flatRing(Textures.LINE_GLOW, gx, gy, gz, r, 0.3 * fx.size.toDouble(), 64, ColorUtil.mulAlpha(c, 0.35f * la))
            for (i in 0 until 4) {
                val ang = i.toDouble() * Math.PI / 2.0 + t.toDouble() * 3.0
                val cx = Math.cos(ang)
                val cz = Math.sin(ang)
                Vfx.flatLine(Textures.LINE_CORE, gx + cx * (r + 0.1), gz + cz * (r + 0.1), gx + cx * (r + 0.45 * fx.size.toDouble()), gz + cz * (r + 0.45 * fx.size.toDouble()), gy, 0.06 * fx.size.toDouble(), ColorUtil.mulAlpha(c, 0.9f * la), ColorUtil.mulAlpha(c, 0.2f * la))
            }
            RenderState.decal(false)
        }
        if (open <= 0.0f) {
            return
        }
        val w = beamWidth(fx) * 1.7 * open.toDouble()
        val pulse = 0.8f + 0.2f * Math.sin((t * 40.0f).toDouble()).toFloat()
        shimmer(fx, f, w * 0.75, 0.05f, a * open)
        column(fx, f, w, a, pulse)
        val ringT = Easing.clamp01((t - 0.45f) / 0.7f)
        if (ringT < 1.0f) {
            val r = (0.4 + 3.6 * Easing.outCubic(ringT).toDouble()) * fx.size.toDouble() * (if (fx.crit) 1.6 else 1.0)
            val band = 0.7 * fx.size.toDouble() * (1.0f - 0.5f * ringT).toDouble()
            RenderState.decal(true)
            Vfx.flatBand(Textures.WAVE, gx, gy, gz, Math.max(0.0, r - band), r, 0.0, Math.PI * 2, 64, ColorUtil.mulAlpha(color.getColor(0.4f), a * (1.0f - ringT)))
            RenderState.decal(false)
        }
        RenderState.decal(true)
        Vfx.flatSprite(Textures.GROUND_GLOW, gx, gy, gz, 2.2 * fx.size.toDouble() * (if (fx.crit) 1.4 else 1.0), t.toDouble(), ColorUtil.mulAlpha(ColorUtil.core(color.getColor(0.3f)), 0.8f * a * open))
        RenderState.decal(false)
        Vfx.sprite(Textures.GLOW, gx, gy + 0.4, gz, 4.0 * fx.size.toDouble(), 0.0f, ColorUtil.mulAlpha(color.getColor(0.5f), 0.4f * a * open * Math.max(0.3f, fx.glow)))
    }

    internal enum class Variant(private val title: String, private val blurb: String) : Displayable {
        PILLAR("Pillar of Light", "A beam from the sky lifts the body away"),
        LIGHTNING("Lightning", "A bolt strikes; the body chars and crumbles"),
        ORBITAL("Orbital Laser", "A targeting laser locks on, then the big one fires");

        override fun displayName(): String = title

        override fun description(): String = blurb
    }

    private class State {
        val dust = SkinDust(DUST)
        val arc = FloatArray(6)
        var fired = false
    }

    private companion object {
        const val DUST = 420
        val FLICKERS = arrayOf(floatArrayOf(0.0f, 0.08f), floatArrayOf(0.13f, 0.2f), floatArrayOf(0.29f, 0.34f), floatArrayOf(0.42f, 0.46f))

        fun coreColor(color: Int, alpha: Float): Int = ColorUtil.mulAlpha(ColorUtil.core(color), alpha)
    }
}
