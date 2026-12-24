/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.ambience

import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.render.RenderState
import xyz.zywl.visuals.render.Textures
import xyz.zywl.visuals.render.Vfx
import xyz.zywl.visuals.setting.BooleanSetting
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.Displayable
import xyz.zywl.visuals.setting.ModeSetting
import xyz.zywl.visuals.setting.SliderSetting
import net.minecraft.util.MathHelper

internal class SnowfallStyle(module: AmbienceModule) : AmbientStyleBase(module, AmbientStyle.SNOWFALL, spec()) {
    @JvmField val flakes: ModeSetting<Flakes>
    @JvmField val fallSpeed: SliderSetting
    @JvmField val sway: SliderSetting
    @JvmField val depthOfField: SliderSetting
    @JvmField val landAndMelt: BooleanSetting
    private val flow = FloatArray(3)

    init {
        flakes = setting(ModeSetting<Flakes>("snow.flakes", "Flakes", "Soft round flakes, crisp crystals, or both.", Flakes::class.java, Flakes.MIXED))
        fallSpeed = setting(SliderSetting("snow.fall", "Fall Speed", "How fast the flakes fall.", 0.2, 3.0, 1.0, 0.05).unit("\u00d7"))
        sway = setting(SliderSetting("snow.sway", "Sway", "How much they swing from side to side.", 0.0, 100.0, 50.0, 5.0).unit("%"))
        depthOfField = setting(SliderSetting("snow.dof", "Depth of Field", "Flakes right in front of the camera get bigger and softly blurred.", 0.0, 100.0, 60.0, 5.0).unit("%"))
        landAndMelt = setting(BooleanSetting("snow.melt", "Land & Melt", "A flake that reaches a block stays on it and melts away.", true))
    }

    protected override fun spawn(env: AmbientEnv, i: Int, r: Float, fresh: Boolean): Boolean {
        if (!randomPlace(env, i, r, 0.0f)) {
            return false
        }
        val p = pool
        if (!fresh && !java.lang.Double.isNaN(p.ground!![i])) {
            var top: Double = bandTop(env, i)
            val y: Double = Math.max(p.ground!![i] + lowest().toDouble(), top - rng.next().toDouble() * Math.min(2.0, top - p.ground!![i]))
            if (!env.solidAt(p.x!![i], y, p.z!![i])) {
                p.teleport(i, p.x!![i], y, p.z!![i])
            }
        }
        p.a!![i] = rng.next() * 6.283f
        p.b!![i] = rng.signed() * 1.4f
        p.c!![i] = rng.next() * 6.283f
        p.vx!![i] = MathHelper.cos((p.c!![i] * 3.1f).toFloat())
        p.vz!![i] = MathHelper.sin((p.c!![i] * 3.1f).toFloat())
        val f = flakes.get()
        p.d!![i] = when (f) {
            Flakes.SOFT -> 0.0f
            Flakes.CRYSTAL -> 1.0f
            else -> if (rng.next() < 0.45f) 1.0f else 0.0f
        }
        p.e!![i] = 0.0f
        p.size!![i] = rng.range(0.6f, 1.35f)
        p.life!![i] = rng.range(0.75f, 1.25f)
        p.age!![i] = 0.0f
        return true
    }

    protected override fun step(env: AmbientEnv, i: Int, r: Float, dt: Float): Boolean {
        val p = pool
        if (p.e!![i] > 0.0f) {
            val n: Int = i
            p.e!![n] = p.e!![n] + dt / 1.5f
            return p.e!![i] < 1.0f
        }
        val sp: Float = speed.getFloat()
        windAt(env, i, followWind.getFloat() / 100.0f, flow)
        val fall: Float = 1.15f * fallSpeed.getFloat() * p.life!![i] * (if (p.d!![i] > 0.5f) 0.85f else 1.0f)
        val sw: Float = sway.getFloat() / 100.0f * 0.9f
        val swing: Float = sw * MathHelper.sin((p.age!![i] * 2.1f * sp + p.c!![i]).toFloat())
        val swayX: Float = p.vx!![i] * swing
        val swayZ: Float = p.vz!![i] * swing
        val nx: Double = p.x!![i] + ((flow[0] * sp + swayX) * dt).toDouble()
        val ny: Double = p.y!![i] + ((flow[1] * 0.3f - fall) * sp * dt).toDouble()
        val nz: Double = p.z!![i] + ((flow[2] * sp + swayZ) * dt).toDouble()
        val n: Int = i
        p.a!![n] = p.a!![n] + p.b!![i] * dt * sp
        var top: Double = if (env.outdoorsOnly) env.groundAt(nx, nz) else Double.NaN
        var hit: Boolean = !java.lang.Double.isNaN(top) && ny <= top
        val collide: Boolean = checkNotNull(collides).get()
        if (!hit && collide && !env.outdoorsOnly && env.solidAt(nx, ny, nz)) {
            top = Math.floor(ny) + 1.0
            if (env.solidAt(nx, top + 0.05, nz)) {
                return false
            }
            hit = true
        }
        if (hit && collide) {
            if (!landAndMelt.get() || env.liquidAt(nx, top - 0.5, nz)) {
                return false
            }
            p.x!![i] = nx
            p.y!![i] = top + 0.03
            p.z!![i] = nz
            p.e!![i] = 0.001f
            return true
        }
        if (!java.lang.Double.isNaN(p.ground!![i]) && ny < p.ground!![i] - 3.0) {
            return false
        }
        p.x!![i] = nx
        p.y!![i] = ny
        p.z!![i] = nz
        if (!java.lang.Double.isNaN(top)) {
            p.ground!![i] = top
        }
        return true
    }

    protected override fun wrap(env: AmbientEnv, i: Int, r: Float): Boolean {
        return pool.e!![i] > 0.0f || super.wrap(env, i, r)
    }

    override fun draw(env: AmbientEnv) {
        val r: Float = radius(env)
        val order: IntArray = backToFront(env)
        val base: Float = 0.13f * size.getFloat()
        val dof: Float = depthOfField.getFloat() / 100.0f
        val cell: Float = 0.33333334f
        RenderState.translucent(false)
        for (k in 0 until pool.count) {
            val i = order[k]
            var s = base * pool.size!![i]
            if (!place(env, i, s * 3.0f)) continue
            var a = fade(env, i, r)
            val melt: Float = pool.e!![i]
            if (melt > 0.0f) {
                a *= 1.0f - Easing.smoothstep(0.1f, 1.0f, melt)
                s *= 1.0f - 0.55f * melt
            }
            if (a <= 0.004f || fogK >= 1.0f) continue
            val c: Int = fogColor(env, lit(env, color.getColor(hash(i, 3))))
            var cellIndex: Int = if (pool.d!![i] > 0.5f) 1 else 0
            if (dof > 0.0f && dist < 2.6f) {
                val k2: Float = (1.0f - dist / 2.6f) * dof
                s *= 1.0f + 2.2f * k2
                a *= 1.0f - 0.45f * k2
                if (k2 > 0.35f) {
                    cellIndex = 2
                }
            }
            val u0: Float = cellIndex.toFloat() * cell
            if (env.light > 0.5f && dist < 24.0f) {
                val ub: Float = 2.0f * cell
                Vfx.sprite(Textures.SNOW_ATLAS, rx, ry, rz, (s.toDouble() * 0.85).toDouble(), (s.toDouble() * 0.85).toDouble(), 0.0f, ub, 0.0f, ub + cell, 1.0f, ColorUtil.mulAlpha(-14011064, a * 0.16f))
            }
            Vfx.sprite(Textures.SNOW_ATLAS, rx, ry, rz, (s.toDouble() * 0.5).toDouble(), (s.toDouble() * 0.5).toDouble(), pool.a!![i], u0, 0.0f, u0 + cell, 1.0f, ColorUtil.mulAlpha(c, a))
        }
        Vfx.flush()
        val glowK: Float = glowK()
        if (glowK > 0.0f) {
            RenderState.additive()
            for (i in 0 until pool.count) {
                val s = base * pool.size!![i]
                if (!place(env, i, s * 3.0f)) continue
                val a = fogged(fade(env, i, r)) * (1.0f - pool.e!![i])
                if (!(a > 0.004f)) continue
                Vfx.sprite(Textures.GLOW, rx, ry, rz, (s * 3.2f).toDouble(), 0.0f, ColorUtil.mulAlpha(color.getColor(hash(i, 3)), a * 0.22f * glowK))
            }
            Vfx.flush()
        }
    }

    enum class Flakes(private val label: String, private val details: String) : Displayable {
        SOFT("Soft", "Soft round flakes"),
        CRYSTAL("Crystal", "Crisp six-pointed crystals"),
        MIXED("Mixed", "Both");

        override fun displayName(): String = label

        override fun description(): String = details
    }

    private companion object {
        private const val MELT_SECONDS = 1.5f

        private fun spec(): AmbientStyleBase.Spec {
            var s = AmbientStyleBase.Spec()
            s.baseDensity = 0.028f
            s.nearBias = 2.5f
            s.opacity = 90.0f
            s.glow = false
            s.followWind = 40.0f
            s.heightMin = 0.0f
            s.heightMax = 14.0f
            s.heightLimit = 60.0f
            s.cap = 1500
            s.collides = true
            s.light = true
            s.color = ColorSetting("snow.color", "Color", "The flakes' color (white by default).", ColorSetting.Mode.STATIC, -1, -2691841, 1.0)
            s.densityHelp = "How much snow falls."
            return s
        }
    }
}
