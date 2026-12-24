/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.targetaura.effects

import java.util.Locale
import xyz.zywl.visuals.fx.kit.Smoke
import xyz.zywl.visuals.fx.pass.FxPass
import xyz.zywl.visuals.module.targetaura.AuraEffect
import xyz.zywl.visuals.module.targetaura.EffectContext
import xyz.zywl.visuals.module.targetaura.EffectType
import xyz.zywl.visuals.module.targetaura.TargetAuraModule
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.render.Textures
import xyz.zywl.visuals.render.Vfx
import xyz.zywl.visuals.setting.BooleanSetting
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.ModeSetting
import xyz.zywl.visuals.setting.SliderSetting

class ShadowVeilEffect(module: TargetAuraModule) : AuraEffect(
    module, EffectType.SHADOW_VEIL, "shadowveil",
    ColorSetting("shadowveil.color", "Smoke", "The smoke's color (dark).", ColorSetting.Mode.STATIC, -15593964, -14019536, 1.0),
    true,
) {
    private val cloud = Smoke.Puffs(MAX_PUFFS)
    private val px = cloud.x
    private val py = cloud.y
    private val pz = cloud.z
    private val psize = cloud.size
    private val palpha = cloud.alpha
    private val pturn = cloud.turn
    private val pcell = cloud.cell
    private var puffs = 0

    @JvmField val emberColor: ColorSetting = setting(
        ColorSetting("shadowveil.embers", "Embers", "The embers glowing in the darkest smoke.", ColorSetting.Mode.STATIC, -45778, -19641, 1.0).secondary(),
    )
    @JvmField val edgeColor: ColorSetting = setting(
        ColorSetting("shadowveil.edge", "Edge Light", "The faint rim of light round the smoke.", ColorSetting.Mode.STATIC, -4124129, -45715, 1.0),
    )

    init {
        signature(emberColor, -45778)
        signature(edgeColor, -4124129)
    }

    @JvmField val density: SliderSetting = look(
        setting(SliderSetting("shadowveil.density", "Density", "How thick the smoke is.", 0.0, 100.0, 60.0, 5.0).unit("%")),
    )
    @JvmField val height: SliderSetting = setting(
        SliderSetting("shadowveil.height", "Height", "How high the smoke rises, as a share of the target's height.", 50.0, 120.0, 90.0, 5.0).unit("%"),
    )
    @JvmField val flowSpeed: SliderSetting = look(
        setting(SliderSetting("shadowveil.flow", "Flow Speed", "How fast the smoke flows up.", 50.0, 200.0, 100.0, 5.0).unit("%")),
    )
    @JvmField val embers: SliderSetting = setting(
        SliderSetting("shadowveil.emberAmount", "Embers", "How many embers glow in the smoke.", 0.0, 100.0, 40.0, 5.0).unit("%"),
    )
    @JvmField val groundMist: BooleanSetting = setting(BooleanSetting("shadowveil.mist", "Ground Mist", "Dark mist pooling on the ground.", true))
    @JvmField val edgeLight: ModeSetting<Smoke.EdgeLight> = setting(
        ModeSetting(
            "shadowveil.edgeLight", "Edge Light", "A faint red rim round the smoke: on Auto when it is dark round the target.",
            Smoke.EdgeLight::class.java, Smoke.EdgeLight.AUTO,
        ),
    )

    override fun render(c: EffectContext, pass: FxPass?) {
        val alpha = intensity(c)
        if (alpha <= 0.003f) return
        if (pass == FxPass.TRANSLUCENT) {
            layout(c)
            if (groundMist.get()) mist(c, alpha)
            smoke(c, alpha)
        } else if (pass == FxPass.GLOW) {
            layout(c)
            embers(c, alpha)
            edge(c, alpha)
        }
    }

    private fun layout(c: EffectContext) {
        val s = size(c).toDouble()
        val t = c.time
        val flow = flowSpeed.getFloat().toDouble() / 100.0 * speed().toDouble()
        val dens = density.getFloat() / 100.0f
        puffs = Math.min(MAX_PUFFS, 20 + Math.round(60.0f * dens))
        val top = (c.height * height.getFloat()).toDouble() / 100.0
        val ground = Math.max(c.groundY, c.y - 0.6)
        val fadeIn = Easing.outCubic(Easing.clamp01((t / 0.3).toFloat()))
        val out = c.outro
        val cam = c.cam ?: Vfx.camera()
        for (k in 0 until puffs) {
            val m = k % TENDRILS
            var phase = t * flow * (0.32 + 0.08 * hash(k, 3).toDouble()) + k.toDouble() / puffs.toDouble() + hash(k, 5).toDouble() * 0.3
            phase -= Math.floor(phase)
            val dir = if ((m and 1) == 0) 1.0 else -1.0
            val base = Math.PI * 2 * m.toDouble() / TENDRILS.toDouble() + hash(m, 7).toDouble() * 0.6
            var angle = base + dir * phase * 2.4 + 0.45 * Math.sin(t * 0.7 * flow + m.toDouble() * 1.9) + hash(k, 9).toDouble() * 0.5
            var radius = s * (0.52 + 0.18 * Math.sin(phase * Math.PI) - 0.12 * phase + 0.08 * hash(k, 11).toDouble())
            var y = ground + 0.02 + (c.y + top - ground) * Math.pow(phase, 0.85)
            val swirl = 0.09 * s
            val dx = swirl * Math.sin(1.7 * y + 1.3 * t * flow + m.toDouble()) + 0.04 * Math.sin(3.1 * y - 2.0 * t * flow + k.toDouble())
            val dz = swirl * Math.cos(1.5 * y - 1.1 * t * flow + (m * 2).toDouble()) + 0.04 * Math.cos(2.7 * y + 1.7 * t * flow + k.toDouble())
            y = ground + (y - ground) * (0.2 + 0.8 * fadeIn.toDouble()) + 0.4 * out.toDouble() * phase
            angle += (1.0f - fadeIn).toDouble() * 3.0 * dir
            radius *= 1.0 + 1.6 * (1.0f - fadeIn).toDouble() + 1.8 * out.toDouble()
            val x = c.x + Math.cos(angle) * radius + dx
            val z = c.z + Math.sin(angle) * radius + dz
            px[k] = x
            py[k] = y
            pz[k] = z
            psize[k] = (s * (0.72 - 0.32 * phase) * (0.8 + 0.4 * hash(k, 13).toDouble()) * (1.0 + 0.6 * out.toDouble())).toFloat()
            val a = (Math.pow(1.0 - phase, 1.1) * Easing.smoothstep(0.0f, 0.08f, phase.toFloat()).toDouble()).toFloat()
            palpha[k] = a * ((0.6f + 0.4f * dens) * Math.pow((1.0f - out).toDouble(), 1.5).toFloat())
            pturn[k] = (hash(k, 17).toDouble() * (Math.PI * 2) + t * (hash(k, 19).toDouble() - 0.5) * 0.8).toFloat()
            pcell[k] = (hash(k, 23) * 4.0f).toInt()
        }
        cloud.count = puffs
        cloud.sort(cam)
    }

    fun stateForTest(c: EffectContext): String {
        layout(c)
        val alpha = intensity(c)
        val cam = c.cam ?: Vfx.camera()
        val cx = c.x - cam.posX
        val cy = c.y + c.height.toDouble() * 0.5 - cam.posY
        val cz = c.z - cam.posZ
        val bodyDepth = cx * cam.forwardX + cy * cam.forwardY + cz * cam.forwardZ
        val front = bodyDepth - c.width.toDouble() * 0.5
        var darkest = 0.0
        for (gy in 0..16) {
            for (gx in 0..8) {
                val u = (gx.toDouble() / 8.0 - 0.5) * 0.9
                val v = (gy.toDouble() / 16.0 - 0.5) * c.height.toDouble()
                val sx = (cx * cam.rightX + cy * cam.rightY + cz * cam.rightZ + u) / bodyDepth
                val sy = (cx * cam.upX + cy * cam.upY + cz * cam.upZ + v) / bodyDepth
                var clear = 1.0
                for (k in 0 until puffs) {
                    val dx = px[k] - cam.posX
                    val dy = py[k] - cam.posY
                    val dz = pz[k] - cam.posZ
                    val d2 = dx * cam.forwardX + dy * cam.forwardY + dz * cam.forwardZ
                    if (d2 <= 0.05 || d2 >= front) continue
                    val ox = (dx * cam.rightX + dy * cam.rightY + dz * cam.rightZ) / d2 - sx
                    val oy = (dx * cam.upX + dy * cam.upY + dz * cam.upZ) / d2 - sy
                    val r = Math.sqrt(ox * ox + oy * oy) / (psize[k].toDouble() * 0.5 / d2)
                    if (r >= 1.0) continue
                    val cover = (1.0 - r) * (1.0 - r) * 0.9
                    clear *= 1.0 - readable(c, px[k], py[k], pz[k], psize[k].toDouble() * 0.5, alpha * palpha[k]).toDouble() * cover
                }
                darkest = Math.max(darkest, 1.0 - clear)
            }
        }
        return String.format(Locale.ROOT, "%d puffs; the body at most %.2f dark (cap %.2f)", puffs, darkest, c.keep.darkCap())
    }

    private fun smoke(c: EffectContext, alpha: Float) {
        val cam = c.cam ?: Vfx.camera()
        cloud.draw(color(c, 0.5f), alpha, c.keep, cam, c.x, c.z, STACK)
    }

    private fun mist(c: EffectContext, alpha: Float) {
        val s = size(c).toDouble()
        val t = c.time
        val fadeIn = Easing.smoothstep(0.05f, 0.35f, t.toFloat())
        val out = 1.0f - Easing.smoothstep(0.0f, 0.7f, c.outro)
        val a = alpha * 0.42f * (0.5f + 0.5f * density.getFloat() / 100.0f) * fadeIn * out * c.groundAlpha
        if (a <= 0.004f) return
        val smoke = color(c, 0.2f)
        val y = c.groundY + 0.015
        for (i in 0 until MIST) {
            val ang = Math.PI * 2 * i.toDouble() / MIST.toDouble() + t * 0.08 * (if (i % 2 == 0) 1.0 else -1.0)
            val r = s * (0.25 + 0.45 * hash(i, 29).toDouble()) * (1.0 + 0.8 * c.outro.toDouble())
            val cx = c.x + Math.cos(ang) * r
            val cz = c.z + Math.sin(ang) * r
            val half = s * (0.6 + 0.35 * hash(i, 31).toDouble()) * (1.0 + 0.5 * c.outro.toDouble())
            Smoke.mist(cx, y, cz, half, t * 0.1 + i.toDouble(), i % 4, alphaOf(smoke, readable(c, cx, y, cz, half, a)))
        }
    }

    private fun embers(c: EffectContext, opacity: Float) {
        val amount = this.embers.getFloat() / 100.0f
        if (amount <= 0.0f) return
        val t = c.time
        val s = size(c).toDouble()
        val col = emberColor.getColor(0.5f)
        val fade = Math.pow((1.0f - c.outro).toDouble(), 1.5).toFloat() * Easing.smoothstep(0.1f, 0.4f, t.toFloat())
        val n = Math.round(amount * 14.0f)
        for (i in 0 until n) {
            val k = (i * 7 + 3) % Math.max(1, puffs)
            val flick = 0.45f + 0.55f * (0.5 + 0.5 * Math.sin(t * 1.8 + i.toDouble() * 2.3)).toFloat()
            val a = opacity * fade * flick * Math.min(1.0f, palpha[k] * 2.2f)
            val ox = (hash(i, 37).toDouble() - 0.5) * 0.12
            val oz = (hash(i, 41).toDouble() - 0.5) * 0.12
            Smoke.ember(px[k] + ox, py[k], pz[k] + oz, 0.16f * s.toFloat(), 0.045f * s.toFloat(), col, a)
        }
        if (groundMist.get()) {
            val ca = opacity * fade * amount * c.groundAlpha * (0.4f + 0.3f * Math.sin(t * 1.1).toFloat())
            if (ca > 0.004f) {
                val y = c.groundY + 0.02
                for (k in 0 until CRACKS) {
                    val ang = Math.PI * 2 * (k.toDouble() + 0.3 * hash(k, 43).toDouble()) / CRACKS.toDouble()
                    val r = s * 0.15
                    var x0 = c.x + Math.cos(ang) * r
                    var z0 = c.z + Math.sin(ang) * r
                    for (p in 0 until CRACK_POINTS - 1) {
                        val a0 = ang + (hash(k * 11 + p, 47).toDouble() - 0.5) * 0.8
                        val len = s * (0.1 + 0.08 * hash(k * 11 + p, 53).toDouble())
                        val x1 = x0 + Math.cos(a0) * len
                        val z1 = z0 + Math.sin(a0) * len
                        val fadeOut = 1.0f - p.toFloat() / (CRACK_POINTS - 1).toFloat()
                        Smoke.crack(x0, y, z0, x1, z1, 0.035 * s, alpha(col, ca * fadeOut))
                        x0 = x1
                        z0 = z1
                    }
                }
            }
        }
    }

    private fun edge(c: EffectContext, opacity: Float) {
        val amount = when (edgeLight.get()) {
            Smoke.EdgeLight.ON -> 1.0f
            Smoke.EdgeLight.OFF -> 0.0f
            Smoke.EdgeLight.AUTO -> c.night
        }
        if (amount <= 0.01f) return
        val col = edgeColor.getColor(0.5f)
        for (k in 0 until puffs step 3) {
            val a = opacity * amount * 0.13f * palpha[k]
            if (a <= 0.003f) continue
            Vfx.sprite(Textures.GLOW, px[k], py[k], pz[k], (psize[k] * 1.35f).toDouble(), 0.0f, alpha(col, a))
        }
    }

    private companion object {
        const val TENDRILS = 5
        const val MAX_PUFFS = 80
        const val MIST = 6
        const val CRACKS = 3
        const val CRACK_POINTS = 6
        const val STACK = 5.0

        fun readable(c: EffectContext, x: Double, y: Double, z: Double, half: Double, a: Float): Float {
            val cam = c.cam ?: Vfx.camera()
            return Smoke.readable(c.keep, cam, c.x, c.z, x, y, z, half, a, STACK)
        }

        fun alphaOf(color: Int, a: Float): Int =
            (Math.round(255.0f * Easing.clamp01(a) * ((color ushr 24).toFloat() / 255.0f)) shl 24) or (color and 0xFFFFFF)
    }
}
