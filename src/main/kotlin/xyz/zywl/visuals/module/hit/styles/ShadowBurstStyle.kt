/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.hit.styles

import java.util.Locale
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import xyz.zywl.visuals.fx.Breeze
import xyz.zywl.visuals.fx.FxFrame
import xyz.zywl.visuals.fx.kit.Smoke
import xyz.zywl.visuals.fx.look.NearCamera
import xyz.zywl.visuals.fx.pass.FxPass
import xyz.zywl.visuals.module.hit.HitEffectModule
import xyz.zywl.visuals.module.hit.HitFx
import xyz.zywl.visuals.module.hit.HitStyle
import xyz.zywl.visuals.module.hit.HitStyleBase
import xyz.zywl.visuals.render.Camera
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.render.Textures
import xyz.zywl.visuals.render.Vfx
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.ModeSetting
import xyz.zywl.visuals.setting.SliderSetting

class ShadowBurstStyle(module: HitEffectModule) : HitStyleBase(
    module,
    HitStyle.SHADOW_BURST,
    0.7f,
    ColorSetting("shadowburst.color", "Smoke", "The smoke's color (dark).", ColorSetting.Mode.STATIC, SMOKE, 0xFF2A1430.toInt(), 1.0),
) {
    init {
        signature(color, SMOKE)
    }

    @JvmField
    val emberColor: ColorSetting = setting(
        ColorSetting("shadowburst.embers", "Embers", "The embers and the cracks in the thickest smoke.", ColorSetting.Mode.STATIC, EMBER, 0xFFFFB347.toInt(), 1.0)
            .secondary(),
    ).also { signature(it, EMBER) }

    @JvmField
    val edgeColor: ColorSetting = setting(
        ColorSetting("shadowburst.edge", "Edge Light", "The thin rim of light round the smoke.", ColorSetting.Mode.STATIC, EDGE, 0xFFFF4D6D.toInt(), 1.0).secondary(),
    ).also { signature(it, EDGE) }

    @JvmField
    val density: SliderSetting = look(setting(SliderSetting("shadowburst.density", "Density", "How thick the smoke is.", 0.0, 100.0, 60.0, 5.0).unit("%")))

    @JvmField
    val puffs: SliderSetting = look(setting(SliderSetting("shadowburst.puffs", "Puffs", "How many puffs of smoke burst out.", 6.0, 24.0, 12.0, 1.0)))

    @JvmField
    val spread: SliderSetting =
        setting(SliderSetting("shadowburst.spread", "Spread", "How wide the cone of smoke opens.", 30.0, 120.0, 70.0, 5.0).unit("°"))

    @JvmField
    val embers: SliderSetting =
        setting(SliderSetting("shadowburst.emberAmount", "Embers", "How many embers drift out of the smoke.", 0.0, 100.0, 40.0, 5.0).unit("%"))

    @JvmField
    val edgeLight: ModeSetting<Smoke.EdgeLight> = setting(
        ModeSetting(
            "shadowburst.edgeLight",
            "Edge Light",
            "A thin red rim round the smoke: on Auto when it is dark round the target.",
            Smoke.EdgeLight::class.java,
            Smoke.EdgeLight.AUTO,
        ),
    )

    private val cloud = Smoke.Puffs(64)
    private val flow = DoubleArray(3)
    private val wind = FloatArray(3)

    override fun passes(fx: HitFx): Int = FxPass.TRANSLUCENT.bit() or FxPass.GLOW.bit()

    private fun layout(fx: HitFx, f: FxFrame, cam: Camera) {
        val b = fx.basis
        val s = scale(fx)
        val t = fx.styleTime().toDouble()
        val p = fx.progress()
        val n = min(MAX_PUFFS, Math.round(puffs.getInt() * fx.density * 1.5f))
        val half = Math.toRadians(spread.getFloat().toDouble()) * 0.5
        val dens = density.getFloat() / 100.0f
        val life = Easing.smoothstep(0.0f, 0.06f, p) * (1.0f - Easing.smoothstep(0.45f, 1.0f, p))
        val ground = fx.hit.groundY + 0.05
        Breeze.at(fx.ix(), fx.iy(), fx.iz(), fx.preview, wind)
        val windX = wind[0] * SMOKE_WIND * t
        val windY = wind[1] * SMOKE_WIND * t
        val windZ = wind[2] * SMOKE_WIND * t
        var count = 0
        for (k in 0 until n) {
            val id = fx.seed + k * 13
            val cone = half * sqrt(hash(id, 1))
            val around = hash(id, 2) * TWO_PI
            val sc = sin(cone)
            val cc = cos(cone)
            val ca = cos(around)
            val sa = sin(around)
            val dx = b.fx * cc + (b.rx * ca + b.ux * sa) * sc
            val dy = b.fy * cc + (b.ry * ca + b.uy * sa) * sc
            val dz = b.fz * cc + (b.rz * ca + b.uz * sa) * sc
            val speed = (1.6 + 1.6 * hash(id, 3)) * s
            val travel = speed * (1.0 - exp(-3.2 * t)) / 3.2
            val spill = (1.4 + 1.0 * hash(id, 9)) * s * (1.0 - exp(-2.8 * t)) / 2.8
            val lx = b.rx * ca + b.ux * sa
            val ly = b.ry * ca + b.uy * sa
            val lz = b.rz * ca + b.uz * sa
            var x = fx.ix() + dx * travel + lx * spill
            var y = fx.iy() + dy * travel + ly * spill
            var z = fx.iz() + dz * travel + lz * spill
            Smoke.curl(x, y, z, t + k * 0.37, 2.2, flow)
            val curl = 0.22 * s * Easing.clamp01((t / 0.25).toFloat())
            x += flow[0] * curl + windX
            y += flow[1] * curl + 0.12 * t + windY
            z += flow[2] * curl + windZ
            val size = s * (0.3 + 0.55 * Easing.outCubic(Easing.clamp01((t / 0.45).toFloat()))) * (0.75 + 0.5 * hash(id, 4))
            val floor = ground + size * 0.3
            if (y < floor) {
                val under = floor - y
                var hx = dx
                var hz = dz
                var hl = sqrt(hx * hx + hz * hz)
                if (hl < 0.001) {
                    hx = cos(around)
                    hz = sin(around)
                    hl = 1.0
                }
                x += hx / hl * under
                z += hz / hl * under
                y = floor
            }
            cloud.x[count] = f.rx(x)
            cloud.y[count] = f.ry(y)
            cloud.z[count] = f.rz(z)
            cloud.size[count] = size.toFloat()
            cloud.alpha[count] = life * (0.55f + 0.45f * dens) * (0.8 + 0.2 * hash(id, 5)).toFloat()
            cloud.turn[count] = (hash(id, 6) * TWO_PI + t * (hash(id, 7) - 0.5) * 1.5).toFloat()
            cloud.cell[count] = (hash(id, 8) * 4.0).toInt() % 4
            count++
        }
        if (fx.crit) {
            val rt = Easing.outCubic(Easing.clamp01((t / 0.55).toFloat())).toDouble()
            val dist = (0.2 + 1.6 * rt) * s
            val radius = (0.25 + 0.75 * rt) * s
            val ringLife = Easing.smoothstep(0.0f, 0.05f, p) * (1.0f - Easing.smoothstep(0.35f, 0.9f, p))
            for (k in 0 until RING) {
                val a = TWO_PI * k / RING + t * 1.4
                val ca = cos(a)
                val sa = sin(a)
                val x = fx.ix() + b.fx * dist + (b.rx * ca + b.ux * sa) * radius
                val y = fx.iy() + b.fy * dist + (b.ry * ca + b.uy * sa) * radius
                val z = fx.iz() + b.fz * dist + (b.rz * ca + b.uz * sa) * radius
                cloud.x[count] = f.rx(x)
                cloud.y[count] = f.ry(y)
                cloud.z[count] = f.rz(z)
                cloud.size[count] = (s * (0.3 + 0.2 * rt)).toFloat()
                cloud.alpha[count] = ringLife * (0.6f + 0.35f * dens)
                cloud.turn[count] = (a * 2.0).toFloat()
                cloud.cell[count] = k % 4
                count++
            }
        }
        cloud.count = count
        cloud.sort(cam)
    }

    override fun renderPass(fx: HitFx, f: FxFrame, pass: FxPass) {
        val opacity = fx.alpha()
        if (opacity <= 0.003f) {
            return
        }
        val cam = Vfx.camera()
        layout(fx, f, cam)
        if (pass == FxPass.TRANSLUCENT) {
            smoke(fx, f, cam, opacity)
        } else {
            light(fx, cam, opacity)
        }
    }

    private fun smoke(fx: HitFx, f: FxFrame, cam: Camera, opacity: Float) {
        val tex = Smoke.sheet()
        val col = color.getColor(0.5f)
        val bx = f.rx(fx.cx())
        val bz = f.rz(fx.cz())
        for (i in 0 until cloud.count) {
            val k = cloud.order(i)
            val x = cloud.x[k]
            val y = cloud.y[k]
            val z = cloud.z[k]
            val h = cloud.size[k] * 0.5
            var a = opacity * cloud.alpha[k]
            a = Smoke.readable(fx.keep, cam, bx, bz, x, y, z, h, a, STACK)
            a = NearCamera.dark(cam, x, y, z, a)
            if (a <= 0.004f) {
                continue
            }
            val u0 = cloud.cell[k] / 4.0f
            val u1 = (cloud.cell[k] + 1) / 4.0f
            Vfx.sprite(tex, x, y, z, h, h, cloud.turn[k], u0, 0.0f, u1, 1.0f, Smoke.alphaOf(col, a))
        }
    }

    private fun light(fx: HitFx, cam: Camera, opacity: Float) {
        val s = scale(fx)
        val t = fx.styleTime().toDouble()
        val p = fx.progress()
        val ember = emberColor.getColor(0.5f)
        val amount = embers.getFloat() / 100.0f
        if (amount > 0.0f && !fx.lod) {
            val n = Math.round(amount * 12.0f * fx.density)
            var i = 0
            while (i < n && cloud.count > 0) {
                val k = (i * 5 + 2) % cloud.count
                val up = 0.25 * t + 0.08 * sin(t * 6.0 + i)
                val side = 0.1 * sin(t * 3.0 + i * 2.1)
                val flick = 0.5f + 0.5f * sin(t * 22.0 + i * 1.7).toFloat()
                val a = opacity * Easing.smoothstep(0.05f, 0.2f, p) * (1.0f - Easing.smoothstep(0.6f, 1.0f, p)) * (0.4f + 0.6f * flick)
                Smoke.ember(cloud.x[k] + cam.rightX * side, cloud.y[k] + up, cloud.z[k] + cam.rightZ * side, 0.12f * s.toFloat(), 0.035f * s.toFloat(), ember, a)
                i++
            }
            val ca = opacity * amount * (1.0f - Easing.smoothstep(0.3f, 0.7f, p)) * Easing.smoothstep(0.04f, 0.12f, p)
            for (c in 0 until min(CRACKS, cloud.count)) {
                val flick = 0.35f + 0.65f * abs(sin(t * 17.0 + c * 2.9)).toFloat()
                var x = cloud.x[c]
                var y = cloud.y[c]
                var z = cloud.z[c]
                val len = cloud.size[c] * 0.18
                for (seg in 0 until 3) {
                    val a0 = (hash(fx.seed + c * 7, seg) - 0.5) * 2.4 + c
                    val x1 = x + (cam.rightX * cos(a0) + cam.upX * sin(a0)) * len
                    val y1 = y + (cam.rightY * cos(a0) + cam.upY * sin(a0)) * len
                    val z1 = z + (cam.rightZ * cos(a0) + cam.upZ * sin(a0)) * len
                    crackSegment(cam, x, y, z, x1, y1, z1, 0.016 * s, Smoke.alphaOf(ember, ca * flick * (1.0f - seg * 0.25f)))
                    x = x1
                    y = y1
                    z = z1
                }
            }
        }
        val edge = when (edgeLight.get()) {
            Smoke.EdgeLight.ON -> 1.0f
            Smoke.EdgeLight.OFF -> 0.0f
            else -> fx.night
        }
        if (edge > 0.01f) {
            val col = edgeColor.getColor(0.5f)
            for (k in 0 until cloud.count step 2) {
                val a = opacity * edge * 0.14f * cloud.alpha[k]
                if (a > 0.003f) {
                    Vfx.sprite(Textures.GLOW, cloud.x[k], cloud.y[k], cloud.z[k], (cloud.size[k] * 1.3f).toDouble(), 0.0f, alpha(col, a))
                }
            }
        }
    }

    override fun stateForTest(fx: HitFx): String? = String.format(
        Locale.ROOT,
        "%d puffs%s, spread %.0f deg, edge light %s (night %.2f), light %.2f",
        cloud.count,
        if (fx.crit) " (with the ring)" else "",
        spread.get(),
        edgeLight.get().displayName(),
        fx.night,
        fx.light,
    )

    private companion object {
        private const val MAX_PUFFS = 48
        private const val RING = 16
        private const val CRACKS = 4
        private const val STACK = 4.0
        private const val SMOKE_WIND = 0.4f
        private const val SMOKE = 0xFF120E14.toInt()
        private const val EMBER = 0xFFFF4D2E.toInt()
        private const val EDGE = 0xFFC1121F.toInt()

        private fun crackSegment(cam: Camera, x0: Double, y0: Double, z0: Double, x1: Double, y1: Double, z1: Double, w: Double, col: Int) {
            if ((col ushr 24) == 0) {
                return
            }
            val dx = x1 - x0
            val dy = y1 - y0
            val dz = z1 - z0
            var vx = (y0 - cam.posY) * dz - (z0 - cam.posZ) * dy
            var vy = (z0 - cam.posZ) * dx - (x0 - cam.posX) * dz
            var vz = (x0 - cam.posX) * dy - (y0 - cam.posY) * dx
            val vl = sqrt(vx * vx + vy * vy + vz * vz)
            if (vl < 1.0E-9) {
                return
            }
            val k = w * 0.5 / vl
            vx *= k
            vy *= k
            vz *= k
            Vfx.quadUV(
                Textures.LINE_GLOW,
                x0 - vx, y0 - vy, z0 - vz, 0.0, 0.0, col,
                x1 - vx, y1 - vy, z1 - vz, 1.0, 0.0, col,
                x1 + vx, y1 + vy, z1 + vz, 1.0, 1.0, col,
                x0 + vx, y0 + vy, z0 + vz, 0.0, 1.0, col,
            )
        }

        private fun hash(a: Int, b: Int): Double {
            var h = (a * 668265261) xor ((b + 374761393) * -1640531535)
            h = h xor (h ushr 15)
            h *= -2048144789
            h = h xor (h ushr 13)
            return (h ushr 8).toDouble() / 1.6777216E7
        }
    }
}
