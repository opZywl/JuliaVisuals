/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.kill.styles

import xyz.zywl.visuals.fx.FxFrame
import xyz.zywl.visuals.fx.Rng
import xyz.zywl.visuals.module.kill.KillEffectsModule
import xyz.zywl.visuals.module.kill.KillFx
import xyz.zywl.visuals.module.kill.KillStyle
import xyz.zywl.visuals.module.kill.KillStyleBase
import xyz.zywl.visuals.module.kill.SkinDust
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.render.Textures
import xyz.zywl.visuals.render.Vfx
import xyz.zywl.visuals.setting.BooleanSetting
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.Displayable
import xyz.zywl.visuals.setting.ModeSetting
import xyz.zywl.visuals.setting.SliderSetting

class FireworkStyle(module: KillEffectsModule) : KillStyleBase(
    module, KillStyle.FIREWORK, ColorSetting("firework.color", "Color", "Colors of the burst (a gradient spreads over it).", -41054)
) {
    private val flat = DoubleArray(2)
    private val height = setting(SliderSetting("firework.height", "Height", "How high the body flies before it bursts.", 2.0, 20.0, 3.0, 0.5).unit(" blocks"))
    private val burstSize = setting(SliderSetting("firework.size", "Burst Size", "How big the burst is.", 0.5, 2.0, 1.0, 0.05).unit("x"))
    private val shape = setting(ModeSetting("firework.shape", "Burst Shape", "The shape of the burst.", Shape::class.java, Shape.SPHERE).style(ModeSetting.Style.CHIPS))
    private val trail = setting(BooleanSetting("firework.trail", "Trails", "Every spark leaves a streak of light.", true))

    override fun seconds(fx: KillFx): Float = 2.65f

    override fun start(fx: KillFx) {
        val state = State()
        fx.data = state
        state.skin.sample(fx, 36, null)
    }

    private fun rise(fx: KillFx): Double {
        val u = Easing.clamp01(fx.t / LAUNCH).toDouble()
        return (if (fx.preview) 1.4 else height.getFloat().toDouble()) * u * u * (if (fx.crit) 1.15 else 1.0)
    }

    override fun update(fx: KillFx, dt: Float) {
        val state = fx.data as State
        val rng = fx.rng
        val y = fx.ctx.feetY + rise(fx)
        if (!state.burst && fx.t < LAUNCH) {
            state.trailed += dt * 140.0f * (if (fx.lod) 0.4f else 1.0f)
            while (state.trailed >= 1.0f) {
                state.trailed -= 1.0f
                fx.particles.spawn(
                    if (rng.next() < 0.3f) 5 else 1,
                    fx.ctx.feetX + rng.signed().toDouble() * 0.15, y, fx.ctx.feetZ + rng.signed().toDouble() * 0.15,
                    rng.signed() * 0.8f, -1.5f - rng.next() * 2.0f, rng.signed() * 0.8f,
                    0.4f + rng.next() * 0.5f, (0.05f + rng.next() * 0.04f) * fx.size
                ).gravity(3.0f).drag(1.5f).color(ColorUtil.lerp(-5720, color.getColor(rng.next()), rng.next() * 0.6f))
                    .alpha(fx.opacity).hot(0.9f).flags(2)
            }
        }
        if (!state.burst && fx.t >= LAUNCH) {
            state.burst = true
            burst(fx, state, fx.ctx.feetX, fx.ctx.feetY + rise(fx) + 1.0, fx.ctx.feetZ)
        }
    }

    private fun burst(fx: KillFx, state: State, x: Double, y: Double, z: Double) {
        val rng = fx.rng
        val k = burstSize.getFloat() * fx.size * (if (fx.crit) 1.3f else 1.0f) * (if (fx.preview) 0.4f else 1.0f)
        val n = fx.count(170.0f * burstSize.getFloat(), true)
        val rx = Vfx.camera().rightX
        val ry = Vfx.camera().rightY
        val rz = Vfx.camera().rightZ
        val ux = Vfx.camera().upX
        val uy = Vfx.camera().upY
        val uz = Vfx.camera().upZ
        val trails = trail.get() && !fx.lod
        for (i in 0 until n) {
            val u = i.toFloat() / n
            val sh = shape.get()
            var dx: Double
            var dy: Double
            var dz: Double
            if (sh == Shape.SPHERE) {
                val yy = 1.0 - 2.0 * ((i + 0.5) / n)
                val r = Math.sqrt(1.0 - yy * yy)
                val angle = i * 2.39996
                dx = Math.cos(angle) * r
                dy = yy
                dz = Math.sin(angle) * r
            } else {
                val p = flat(sh, u, rng)
                dx = rx * p[0] + ux * p[1]
                dy = ry * p[0] + uy * p[1]
                dz = rz * p[0] + uz * p[1]
                val fx2 = uy * rz - uz * ry
                val fy2 = uz * rx - ux * rz
                val fz2 = ux * ry - uy * rx
                val d = rng.signed().toDouble() * 0.12
                dx += fx2 * d
                dy += fy2 * d
                dz += fz2 * d
            }
            val speed = 9.0f * k * (0.92f + rng.next() * 0.16f)
            val kind = if (trails) 2 else 1
            fx.particles.spawn(
                kind, x, y, z, dx.toFloat() * speed, dy.toFloat() * speed, dz.toFloat() * speed,
                1.3f + rng.next() * 0.5f, (if (trails) 0.06f else 0.09f) * fx.size
            ).gravity(2.2f).drag(2.3f).color(color, u).alpha(fx.opacity).hot(0.8f).fade(0.0f, 0.6f).flags(2)
        }
        for (i in 0 until state.skin.count) {
            if (fx.lod) break
            val a = rng.next().toDouble() * 6.2832
            val e = rng.signed().toDouble() * 1.4
            val sp = (3.0f + rng.next() * 3.0f) * k
            fx.particles.spawn(
                10, x, y, z, (Math.cos(a) * Math.cos(e)).toFloat() * sp, Math.sin(e).toFloat() * sp,
                (Math.sin(a) * Math.cos(e)).toFloat() * sp, 1.0f + rng.next() * 0.6f, 0.07f * fx.size
            ).gravity(6.0f).drag(1.4f).color(state.skin.color[i]).alpha(fx.opacity).hot(0.2f)
                .spin(rng.next() * 6.0f, rng.signed() * 8.0f).axis(rng.signed(), rng.signed(), rng.signed()).end(0.02f)
        }
        var i = 0
        while (i < fx.count(24.0f, false) && !fx.lod) {
            val a = rng.next().toDouble() * 6.2832
            val e = rng.signed().toDouble() * 1.4
            val r = ((2.0f + rng.next() * 2.5f) * k).toDouble() * 0.55
            fx.particles.spawn(
                5, x + Math.cos(a) * Math.cos(e) * r, y + Math.sin(e) * r, z + Math.sin(a) * Math.cos(e) * r,
                0.0f, -0.3f, 0.0f, 0.35f, 0.12f * fx.size
            ).delay(0.45f + rng.next() * 0.6f).color(-3128).alpha(fx.opacity).flags(2)
            i++
        }
    }

    private fun flat(sh: Shape, u: Float, @Suppress("UNUSED_PARAMETER") rng: Rng): DoubleArray {
        val t = u.toDouble() * Math.PI * 2.0
        when (sh) {
            Shape.STAR -> {
                val seg = (u * 10.0f).toDouble()
                val i = seg.toInt()
                val f = seg - i
                val a0 = 1.5707963267948966 + i * Math.PI / 5.0
                val a1 = 1.5707963267948966 + (i + 1) * Math.PI / 5.0
                val r0 = if (i % 2 == 0) 1.0 else 0.42
                val r1 = if (i % 2 == 0) 0.42 else 1.0
                flat[0] = Math.cos(a0) * r0 + (Math.cos(a1) * r1 - Math.cos(a0) * r0) * f
                flat[1] = Math.sin(a0) * r0 + (Math.sin(a1) * r1 - Math.sin(a0) * r0) * f
            }
            Shape.HEART -> {
                val hx = 16.0 * Math.pow(Math.sin(t), 3.0)
                val hy = 13.0 * Math.cos(t) - 5.0 * Math.cos(2.0 * t) - 2.0 * Math.cos(3.0 * t) - Math.cos(4.0 * t)
                flat[0] = hx / 17.0
                flat[1] = hy / 17.0 + 0.1
            }
            Shape.SKULL -> {
                if (u < 0.5f) {
                    val a = Math.PI * (-0.2 + 1.4 * (u.toDouble() / 0.5))
                    flat[0] = Math.cos(a) * 0.95
                    flat[1] = Math.sin(a) * 0.95 + 0.15
                } else if (u < 0.66f) {
                    val v = ((u - 0.5f) / 0.16f).toDouble()
                    val jaw = doubleArrayOf(-0.62, -0.45, -0.42, -0.95, 0.42, -0.95, 0.62, -0.45)
                    val seg = Math.min(2, (v * 3.0).toInt())
                    val f = v * 3.0 - seg
                    flat[0] = jaw[seg * 2] + (jaw[seg * 2 + 2] - jaw[seg * 2]) * f
                    flat[1] = jaw[seg * 2 + 1] + (jaw[seg * 2 + 3] - jaw[seg * 2 + 1]) * f
                } else if (u < 0.9f) {
                    val v = ((u - 0.66f) / 0.24f).toDouble()
                    val left = v < 0.5
                    val a = (if (left) v * 2.0 else v * 2.0 - 1.0) * Math.PI * 2.0
                    flat[0] = (if (left) -0.36 else 0.36) + Math.cos(a) * 0.22
                    flat[1] = 0.05 + Math.sin(a) * 0.24
                } else {
                    val v = ((u - 0.9f) / 0.1f).toDouble()
                    val nose = doubleArrayOf(0.0, -0.18, -0.12, -0.42, 0.12, -0.42, 0.0, -0.18)
                    val seg = Math.min(2, (v * 3.0).toInt())
                    val f = v * 3.0 - seg
                    flat[0] = nose[seg * 2] + (nose[seg * 2 + 2] - nose[seg * 2]) * f
                    flat[1] = nose[seg * 2 + 1] + (nose[seg * 2 + 3] - nose[seg * 2 + 1]) * f
                }
            }
            Shape.RING, Shape.SPHERE -> {
                flat[0] = Math.cos(t)
                flat[1] = Math.sin(t)
            }
        }
        return flat
    }

    override fun render(fx: KillFx, f: FxFrame) {
        val state = fx.data as State
        val a = fx.alpha()
        if (!state.burst) {
            val lift = rise(fx)
            val turn = (fx.t * 4.0f).toDouble()
            val c = Math.cos(turn)
            val sn = Math.sin(turn)
            for (i in 0 until 6) {
                val part = fx.parts[i]
                val rest = fx.rest[i]
                part.copy(rest)
                val ox = rest.x - fx.ctx.feetX
                val oz = rest.z - fx.ctx.feetZ
                part.x = fx.ctx.feetX + ox * c - oz * sn
                part.z = fx.ctx.feetZ + ox * sn + oz * c
                part.y = rest.y + lift
                for (row in 0 until 3) {
                    val r0 = rest.r[row]
                    val r2 = rest.r[6 + row]
                    part.r[row] = r0 * c - r2 * sn
                    part.r[6 + row] = r0 * sn + r2 * c
                }
            }
            fx.look.glow = color.getColor(0.5f)
            fx.look.glowAmount = 0.6f * Easing.smoothstep(0.2f, LAUNCH, fx.t)
            fx.drawBody(f)
            fx.look.glowAmount = 0.0f
            val y = f.ry(fx.ctx.feetY + lift)
            Vfx.sprite(Textures.GLOW, f.rx(fx.ctx.feetX), y, f.rz(fx.ctx.feetZ), 1.1 * fx.size, 0.0f, ColorUtil.mulAlpha(-11654, 0.7f * a * Math.max(0.4f, fx.glow)))
            Vfx.sprite(Textures.SPARK, f.rx(fx.ctx.feetX), y, f.rz(fx.ctx.feetZ), 0.5 * fx.size, 0.0f, ColorUtil.mulAlpha(-1, 0.9f * a))
            return
        }
        val ft = (fx.t - LAUNCH) / 0.4f
        if (ft < 1.0f) {
            val y = f.ry(fx.ctx.feetY + rise(fx) + 1.0)
            val fl = 1.0f - ft
            Vfx.sprite(
                Textures.GLOW, f.rx(fx.ctx.feetX), y, f.rz(fx.ctx.feetZ), 6.0 * burstSize.getFloat() * fx.size,
                0.0f, ColorUtil.mulAlpha(color.getColor(0.5f), 0.7f * a * fl * fl * Math.max(0.4f, fx.glow))
            )
            Vfx.sprite(Textures.FLARE, f.rx(fx.ctx.feetX), y, f.rz(fx.ctx.feetZ), 2.5 * fx.size, ft, ColorUtil.mulAlpha(ColorUtil.core(color.getColor(0.5f)), a * fl))
        }
    }

    enum class Shape(private val displayName: String, private val description: String) : Displayable {
        SPHERE("Sphere", "A round burst"),
        RING("Ring", "A ring facing you"),
        STAR("Star", "A five-pointed star"),
        HEART("Heart", "A heart"),
        SKULL("Skull", "A skull");

        override fun displayName(): String = displayName

        override fun description(): String = description
    }

    private class State {
        var burst = false
        var trailed = 0.0f
        val skin = SkinDust(48)
    }

    private companion object {
        const val LAUNCH = 0.85f
    }
}
