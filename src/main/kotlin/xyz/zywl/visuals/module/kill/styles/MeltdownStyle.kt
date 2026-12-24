/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.kill.styles

import java.util.Locale
import java.util.function.BooleanSupplier
import xyz.zywl.visuals.core.Core
import xyz.zywl.visuals.fx.FxFrame
import xyz.zywl.visuals.fx.kit.Liquid
import xyz.zywl.visuals.fx.pass.FxPass
import xyz.zywl.visuals.module.kill.KillEffectsModule
import xyz.zywl.visuals.module.kill.KillFx
import xyz.zywl.visuals.module.kill.KillStyle
import xyz.zywl.visuals.module.kill.KillStyleBase
import xyz.zywl.visuals.render.BodyProxy
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.render.RenderState
import xyz.zywl.visuals.render.Textures
import xyz.zywl.visuals.render.Vfx
import xyz.zywl.visuals.render.look.BodyLook
import xyz.zywl.visuals.render.material.Finish
import xyz.zywl.visuals.render.material.Material
import xyz.zywl.visuals.render.material.MeshBatch
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.Displayable
import xyz.zywl.visuals.setting.ModeSetting
import xyz.zywl.visuals.setting.SliderSetting

class MeltdownStyle(module: KillEffectsModule) : KillStyleBase(
    module, KillStyle.MELTDOWN, ColorSetting("meltdown.color", "Tint", "The metal's color with the Custom material.", ColorSetting.Mode.STATIC, -2300950, -6310712, 1.0)
) {
    @JvmField val material = materialSetting("meltdown", Material.CHROME, "What the body melts into. Custom takes the Tint, with a finish.")
    @JvmField val finish = finishSetting("meltdown", Finish.METALLIC, material)
    @JvmField val meltSpeed: SliderSetting
    @JvmField val puddleSize: SliderSetting
    @JvmField val droplets: SliderSetting
    @JvmField val quality: ModeSetting<Quality>

    init {
        color.visibleWhen<ColorSetting>(BooleanSupplier { material.get() == Material.CUSTOM })
        signature(color, -2300950)
        meltSpeed = look(setting(SliderSetting("meltdown.meltSpeed", "Melt Speed", "How fast the statue melts into a puddle.", 50.0, 200.0, 100.0, 5.0).unit("%")))
        puddleSize = look(setting(SliderSetting("meltdown.puddleSize", "Puddle Size", "How far the puddle spreads.", 50.0, 150.0, 100.0, 5.0).unit("%")))
        droplets = setting(SliderSetting("meltdown.droplets", "Droplets", "How many droplets jump out of the puddle.", 0.0, 8.0, 4.0, 1.0))
        quality = setting(ModeSetting<Quality>("meltdown.quality", "Quality", "How fine the liquid's surface is: Low, Medium or High (a little more work each frame).", Quality::class.java, Quality.MEDIUM))
    }

    private fun melt(): Float {
        return 70.0f / meltSpeed.getFloat()
    }

    override fun seconds(fx: KillFx): Float {
        return 0.7f + melt() + 0.4f + 0.4f
    }

    override fun passes(fx: KillFx): Int {
        val body = if (material.get().translucent(finish.get())) FxPass.TRANSLUCENT.bit() else FxPass.SOLID.bit()
        return body or FxPass.SOLID.bit() or FxPass.GLOW.bit()
    }

    override fun start(fx: KillFx) {
        val s = State()
        var ax = fx.ctx.dirX
        var az = fx.ctx.dirZ
        var l = Math.sqrt(ax * ax + az * az)
        if (l < 1.0E-4) {
            ax = 0.0
            az = 1.0
            l = 1.0
        }
        s.awayX = ax / l
        s.awayZ = az / l
        val size = fx.size.toDouble()
        val puddle = 0.85 * puddleSize.getFloat().toDouble() / 100.0 * size
        s.cx = fx.ctx.feetX + s.awayX * 0.3 * size
        s.cz = fx.ctx.feetZ + s.awayZ * 0.3 * size
        var b = 0
        for (part in 0 until 6) {
            val q = fx.rest[part]
            for (k in 0 until PER_PART[part]) {
                val along = if (PER_PART[part] == 1) 0.0 else (if (k == 0) -1 else 1).toDouble() * SPACING[part]
                s.sx[b] = q.x + q.r[1] * along
                s.sy[b] = q.y + q.r[4] * along
                s.sz[b] = q.z + q.r[7] * along
                s.r[b] = RADIUS[part] * size
                val ox = s.sx[b] - fx.ctx.feetX
                val oz = s.sz[b] - fx.ctx.feetZ
                var angle = Math.atan2(oz, ox) + (hash(fx.seed, b * 3 + 1) - 0.5) * 1.2
                if (ox * ox + oz * oz < 1.0E-4) {
                    angle = Math.PI * 2 * hash(fx.seed, b * 3 + 2)
                }
                val reach = puddle * (0.25 + 0.6 * hash(fx.seed, b * 3 + 3))
                s.px[b] = s.cx + Math.cos(angle) * reach
                s.pz[b] = s.cz + Math.sin(angle) * reach
                ++b
            }
        }
        s.droplets = if (fx.lod) droplets.getInt() / 2 else droplets.getInt()
        for (i in 0 until s.droplets) {
            val a = Math.PI * 2 * hash(fx.seed, 100 + i)
            var r = puddle * (0.2 + 0.55 * hash(fx.seed, 101 + i))
            s.dx[i] = s.cx + Math.cos(a) * r
            s.dz[i] = s.cz + Math.sin(a) * r
            s.dUp[i] = (1.1 + 0.7 * hash(fx.seed, 102 + i)) * Math.sqrt(size)
            s.dAt[i] = (0.05 + 0.5 * hash(fx.seed, 103 + i)).toFloat()
        }
        fx.data = s
    }

    private fun meltEnd(): Float {
        return 0.7f + melt()
    }

    private fun rippleEnd(): Float {
        return meltEnd() + 0.4f
    }

    private fun balls(fx: KillFx, f: FxFrame, s: State) {
        val fl = s.field
        val t = fx.t
        fl.begin(1.9)
        if (t < 0.68f) {
            return
        }
        val ground = fx.ctx.groundY
        val melt = fx.phase(0.7f, meltEnd())
        val ripple = fx.phase(meltEnd(), rippleEnd())
        val sphere = fx.phase(rippleEnd(), rippleEnd() + 0.4f)
        val size = fx.size.toDouble()
        val gather = Easing.inOutCubic(Easing.clamp01(sphere / 0.4f))
        val sphereR = 0.3 * Math.cbrt(puddleSize.getFloat().toDouble() / 100.0) * size
        val hop = if (sphere > 0.4f && sphere < 0.8f) Math.sin(Math.PI * (sphere - 0.4f).toDouble() / 0.4f.toDouble()) * 0.35 * size else 0.0
        val vanish = 1.0 - Easing.inCubic(Easing.clamp01((sphere - 0.75f) / 0.25f)).toDouble()
        for (b in 0 until 11) {
            var h = s.sy[b] - ground
            val q = Easing.inQuad(melt).toDouble()
            var flat = 1.0 + 1.6 * q
            var r = s.r[b] * (1.0 + 0.45 * q)
            var y = ground + r / flat * 0.9 + (h - r / flat * 0.9) * (1.0 - q)
            val spread = Easing.inOutCubic(melt).toDouble()
            var x = s.sx[b] + (s.px[b] - s.sx[b]) * spread + s.awayX * 0.3 * size * 0.3 * Math.sin(Math.PI * melt.toDouble())
            var z = s.sz[b] + (s.pz[b] - s.sz[b]) * spread + s.awayZ * 0.3 * size * 0.3 * Math.sin(Math.PI * melt.toDouble())
            if (ripple > 0.0f && sphere <= 0.0f) {
                val d = Math.sqrt((x - s.cx) * (x - s.cx) + (z - s.cz) * (z - s.cz))
                y += 0.012 * size * Math.sin(d * 18.0 - ripple.toDouble() * 20.0) * (1.0 - ripple.toDouble())
            }
            if (sphere > 0.0f) {
                x += (s.cx - x) * gather.toDouble()
                z += (s.cz - z) * gather.toDouble()
                y += (ground + sphereR + hop - y) * gather.toDouble()
                flat += (1.0 - flat) * gather.toDouble()
                r += (sphereR * 0.62 - r) * gather.toDouble()
                r *= vanish
            }
            if (r < 0.004) continue
            fl.ball(f.rx(x), f.ry(y), f.rz(z), r, 1.0, 0.0, 1.0, 0.0, flat)
        }
        if (ripple > 0.0f && sphere < 0.3f) {
            val radius = 0.85 * puddleSize.getFloat().toDouble() / 100.0 * size * 0.75 * (1.0 - gather.toDouble())
            val w = ripple.toDouble() * 30.0
            fl.ring(f.rx(s.cx), f.ry(ground + 0.03 * size), f.rz(s.cz), radius, 0.05 * size, 0.8 * (1.0 - gather.toDouble()), 0.025 * size * (1.0 - ripple.toDouble()), Math.cos(w), Math.sin(w))
        }
        val rt = t - meltEnd()
        for (i in 0 until s.droplets) {
            val air = (rt - s.dAt[i] * 0.4f).toDouble()
            val up = s.dUp[i] * air - 4.5 * air * air
            if (air <= 0.0 || up <= 0.0) continue
            fl.ball(f.rx(s.dx[i]), f.ry(ground + 0.04 + up), f.rz(s.dz[i]), 0.045 * size, 1.0, 0.0, 1.0, 0.0, 0.85)
        }
        if (fx.crit) {
            val c = fx.phase(meltEnd() - 0.05f, meltEnd() + 0.3f)
            if (c > 0.0f && c < 1.0f) {
                val radius = 0.85 * puddleSize.getFloat().toDouble() / 100.0 * size * 0.55
                val up = Math.sin(Math.PI * c.toDouble()) * 0.28 * size
                for (i in 0 until 8) {
                    val a = Math.PI * 2 * i.toDouble() / 8.0 + fx.seed.toDouble()
                    fl.ball(f.rx(s.cx + Math.cos(a) * radius * (1.0 + 0.3 * c.toDouble())), f.ry(ground + 0.05 + up), f.rz(s.cz + Math.sin(a) * radius * (1.0 + 0.3 * c.toDouble())), 0.04 * size, 1.0, 0.0, 1.0, 0.0, 0.7)
                }
            }
        }
    }

    override fun renderPass(fx: KillFx, f: FxFrame, pass: FxPass) {
        val s = fx.data as State?
        if (s == null) {
            return
        }
        if (pass == FxPass.GLOW) {
            glow(fx, f, s)
            return
        }
        val translucent = material.get().translucent(finish.get())
        if (pass == FxPass.SOLID) {
            statue(fx, f)
        }
        if ((pass == FxPass.TRANSLUCENT) != translucent) {
            return
        }
        balls(fx, f, s)
        if (s.field.balls() == 0) {
            return
        }
        s.field.plain = fx.lod
        val custom = material.get() == Material.CUSTOM
        val tint = if (custom) color.getColor(0.5f) else -1
        val a = (if (custom) fx.alpha() * (tint ushr 24).toFloat() / 255.0f else fx.alpha()) * fx.phase(0.68f, 0.74f)
        val cells = quality.get().cells.toDouble()
        val cell = 1.9 * fx.size.toDouble() / cells
        MeshBatch.begin(material.get(), finish.get(), fx.light, 0.22f, -1, true, pass == FxPass.SOLID)
        s.field.mesh(cell, f.rx(s.cx), f.ry(fx.ctx.groundY), f.rz(s.cz), f.distanceSqToEye(s.cx, fx.ctx.groundY, s.cz), a, tint, null)
        MeshBatch.end()
    }

    private fun statue(fx: KillFx, f: FxFrame) {
        val t = fx.t
        val gone = fx.phase(0.7f, 0.78f)
        if (gone >= 1.0f) {
            return
        }
        val look = fx.look
        look.material = material.get()
        look.finish = finish.get()
        look.materialTint = color.getColor(0.5f) or -0x1000000
        look.worldLight = fx.light
        look.glint = if (fx.crit) 0.1f + 0.45f * Math.sin(Math.PI * fx.phase(0.45f, 0.7f).toDouble()).toFloat() else 0.1f
        look.roundness = 0.9f
        look.reflectTilt = 0.35f
        if (t < 0.4f) {
            look.kind = BodyLook.SKIN
            look.sweepTo = BodyLook.MATERIAL
            look.sweep = Easing.inOutCubic(t / 0.4f)
            look.sweepMode = 0
            look.sweepOX = fx.ctx.feetX
            look.sweepOY = fx.ctx.feetY
            look.sweepOZ = fx.ctx.feetZ
            look.sweepSpan = 1.95f
            look.sweepEdgeColor = -1
        } else {
            look.kind = BodyLook.MATERIAL
            look.sweepTo = null
        }
        look.dissolve = -1.0f
        val before = look.alpha
        look.alpha = 1.0f - gone
        fx.drawBody(f)
        look.alpha = before
        RenderState.translucent(true)
    }

    private fun glow(fx: KillFx, f: FxFrame, s: State) {

        val alpha = fx.alpha()
        val calm = Core.instance!!.isReduceFlashing
        var b = fx.rest[1]
        if (fx.crit) {

            val g = fx.phase(0.45f, 0.7f)
            if (g > 0.0f && g < 1.0f) {
                val cam = Vfx.camera()
                val y = fx.ctx.feetY + 1.95 * fx.size.toDouble() * g.toDouble()
                var x = f.rx(b.x)
                val yy = f.ry(y)
                var z = f.rz(b.z)
                val tx = cam.posX - x
                val ty = cam.posY - yy
                val tz = cam.posZ - z
                val tl = Math.max(0.001, Math.sqrt(tx * tx + ty * ty + tz * tz))
                val pull = Math.min(0.4, tl * 0.5) / tl
                Vfx.sprite(Textures.FLARE, x + tx * pull, yy + ty * pull, z + tz * pull, 0.9 * fx.size.toDouble(), 0.2f, ColorUtil.mulAlpha(ColorUtil.core(-1), (if (calm) 0.35f else 0.75f) * alpha))
            }
        }
        val flash = 1.0f - Easing.clamp01(Math.abs(fx.t - 0.74f) / 0.09f)
        if (flash > 0.0f) {
            Vfx.sprite(Textures.GLOW, f.rx(b.x), f.ry(b.y), f.rz(b.z), 2.4 * fx.size.toDouble(), 0.0f, ColorUtil.mulAlpha(-1, (if (calm) 0.2f else 0.55f) * flash * alpha))
        }
        val sphere = fx.phase(rippleEnd(), rippleEnd() + 0.4f)
        if (sphere > 0.75f && sphere < 1.0f) {
            val k = Math.sin(Math.PI * (sphere - 0.75f).toDouble() / 0.25).toFloat()
            val y = fx.ctx.groundY + 0.3 * fx.size.toDouble()
            Vfx.sprite(Textures.SPARKLE, f.rx(s.cx), f.ry(y), f.rz(s.cz), 0.6 * fx.size.toDouble(), 0.1f, ColorUtil.mulAlpha(ColorUtil.core(-1), 0.6f * k * alpha))
        }
    }

    override fun stateForTest(fx: KillFx): String? {
        val s = fx.data as State?
        if (s == null) {
            return null
        }
        val t = fx.t
        val phase = when {
            t < 0.4f -> "turning to metal"
            t < 0.7f -> "a statue"
            t < meltEnd() -> "melting"
            t < rippleEnd() -> "the puddle ripples"
            else -> "the sphere"
        }
        val fl = s.field
        val how = when (fl.lastMode) {
            0 -> "meshed"
            1 -> "its last mesh"
            2 -> "spheres"
            else -> "nothing"
        }
        return String.format(Locale.ROOT, "%s; %s, %d balls (%s: %d vertices, %d points), %d droplets, %s quality%s", phase, material.get().displayName(), fl.balls(), how, fl.lastVertices, fl.lastPoints, s.droplets, quality.get().displayName(), if (fx.crit) ", crit" else "")
    }

    enum class Quality(private val label: String, private val details: String, @JvmField val cells: Int) : Displayable {
        LOW("Low", "16 cells across the body", 16),
        MEDIUM("Medium", "24 cells across the body", 24),
        HIGH("High", "32 cells across the body", 32);
        override fun displayName(): String = label
        override fun description(): String = details
    }

    private class State {
        val field = Liquid.Field(28)
        val sx = DoubleArray(11)
        val sy = DoubleArray(11)
        val sz = DoubleArray(11)
        val r = DoubleArray(11)
        val px = DoubleArray(11)
        val pz = DoubleArray(11)
        var cx: Double = 0.0
        var cz: Double = 0.0
        var awayX: Double = 0.0
        var awayZ: Double = 0.0
        var droplets: Int = 0
        val dx = DoubleArray(8)
        val dz = DoubleArray(8)
        val dUp = DoubleArray(8)
        val dAt = FloatArray(8)
    }

    private companion object {
        private const val SWEPT = 0.4f
        private const val STATUE = 0.7f
        private const val MELT = 0.7f
        private const val RIPPLE = 0.4f
        private const val SPHERE = 0.4f
        private const val FADE = 0.08f
        private const val GLINT_FROM = 0.45f
        private const val BALLS = 11
        private const val MAX_DROPLETS = 8
        private const val CROWN = 8
        private const val MAX = 28
        private const val PUDDLE = 0.85
        private const val SPHERE_R = 0.3
        private const val SAG = 0.3
        private const val RIM = 0.22f
        private val PER_PART = intArrayOf(1, 2, 2, 2, 2, 2)
        private val SPACING = doubleArrayOf(0.0, 0.18, 0.17, 0.17, 0.17, 0.17)
        private val RADIUS = doubleArrayOf(0.26, 0.21, 0.12, 0.12, 0.13, 0.13)

        private fun hash(a: Int, b: Int): Double {
            var h = (a * 668265261) xor ((b + 374761393) * -1640531535)
            h = h xor (h ushr 15)
            h *= -2048144789
            h = h xor (h ushr 13)
            return ((h ushr 8) and 0xFFFFFF).toDouble() / 1.6777216E7
        }
    }
}
