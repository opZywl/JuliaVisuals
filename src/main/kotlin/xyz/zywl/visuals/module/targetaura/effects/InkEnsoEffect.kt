/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.targetaura.effects

import java.util.Locale
import java.util.function.BooleanSupplier
import xyz.zywl.visuals.fx.kit.Ink
import xyz.zywl.visuals.fx.pass.FxPass
import xyz.zywl.visuals.module.targetaura.AuraEffect
import xyz.zywl.visuals.module.targetaura.EffectContext
import xyz.zywl.visuals.module.targetaura.EffectType
import xyz.zywl.visuals.module.targetaura.TargetAuraModule
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.render.Textures
import xyz.zywl.visuals.render.Vfx
import xyz.zywl.visuals.render.stroke.Strokes
import xyz.zywl.visuals.setting.BooleanSetting
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.Displayable
import xyz.zywl.visuals.setting.ModeSetting
import xyz.zywl.visuals.setting.SliderSetting

class InkEnsoEffect(module: TargetAuraModule) : AuraEffect(
    module, EffectType.INK_ENSO, "inkenso",
    ColorSetting("inkenso.color", "Ink", "The brush's ink.", ColorSetting.Mode.STATIC, -15461356, -14015424, 1.0),
    true
) {
    private val style = Strokes.Style()
    private var ox = 0.0
    private var oy = 0.0
    private var oz = 0.0
    private var ax = 0.0
    private var ay = 0.0
    private var az = 0.0
    private var bx = 0.0
    private var by = 0.0
    private var bz = 0.0
    private var radius = 0.0

    @JvmField val sealColor = setting(ColorSetting("inkenso.seal", "Seal", "The seal stamp's red.", ColorSetting.Mode.STATIC, -3660241, -2075078, 1.0).secondary())

    init {
        signature(sealColor, -3660241)
    }

    @JvmField val placement = setting(ModeSetting("inkenso.placement", "Placement", "Round the body facing you, or flat on the ground.", Placement::class.java, Placement.BODY))
    @JvmField val brushWidth = look(setting(SliderSetting("inkenso.width", "Brush Width", "How wide the brush is at its heaviest.", 0.05, 0.4, 0.18, 0.01).unit(" blocks")))
    @JvmField val paintSpeed = look(setting(SliderSetting("inkenso.paintSpeed", "Paint Speed", "How fast the circle is painted.", 50.0, 200.0, 100.0, 5.0).unit("%")))
    @JvmField val dryness = setting(SliderSetting("inkenso.dryness", "Dryness", "How soon the brush runs dry into bristle streaks.", 0.0, 100.0, 50.0, 5.0).unit("%"))
    @JvmField val gap = setting(SliderSetting("inkenso.gap", "Gap", "Where the circle doesn't close.", 0.0, 60.0, 25.0, 1.0).unit("\u00b0"))
    @JvmField val seal = setting(BooleanSetting("inkenso.sealOn", "Seal", "A red seal stamp at the circle's lower right.", true))
    @JvmField val sealDesign = setting(
        ModeSetting("inkenso.sealDesign", "Seal Design", "The seal's design.", Ink.SealDesign::class.java, Ink.SealDesign.SUN)
            .style(ModeSetting.Style.CHIPS)
            .visibleWhen<ModeSetting<Ink.SealDesign>>(BooleanSupplier { seal.get() })
    )
    @JvmField val splatter = look(setting(SliderSetting("inkenso.splatter", "Splatter", "Ink splatters round the seal and where the brush landed.", 0.0, 100.0, 40.0, 5.0).unit("%")))

    override fun render(c: EffectContext, pass: FxPass?) {
        if (pass == FxPass.TRANSLUCENT) {
            val opacity = intensity(c)
            if (opacity <= 0.003f) {
                return
            }
            plane(c)
            val painted = painted(c)
            stroke(c, opacity, painted)
            stamp(c, opacity)
        } else if (pass == FxPass.GLOW && c.night > 0.01f) {
            plane(c)
            nightLight(c, painted(c))
        }
    }

    private fun painted(c: EffectContext): Float {
        val f = Easing.clamp01((c.time / (0.45 / Math.max(0.25, paintSpeed.getFloat().toDouble() / 100.0))).toFloat())
        return if (f < 0.3f) 0.31f * Easing.inQuad(f / 0.3f) else 0.31f + 0.69f * Easing.outCubic((f - 0.3f) / 0.7f)
    }

    private fun plane(c: EffectContext) {
        val sz = size(c).toDouble()
        val cam = c.cam ?: Vfx.camera()
        if (placement.get() == Placement.GROUND) {
            ox = c.x
            oy = c.groundY + 0.02
            oz = c.z
            var rxv = cam.rightX
            var rzv = cam.rightZ
            var rl = Math.sqrt(rxv * rxv + rzv * rzv)
            if (rl < 1.0E-6) {
                rxv = 1.0
                rzv = 0.0
                rl = 1.0
            }
            ax = rxv / rl
            ay = 0.0
            az = rzv / rl
            bx = -az
            by = 0.0
            bz = ax
            val fx = cam.forwardX
            val fz = cam.forwardZ
            if (bx * fx + bz * fz < 0.0) {
                bx = -bx
                bz = -bz
            }
            radius = 0.85 * (0.8 + 0.2 * sz)
        } else {
            val fx = cam.forwardX
            val fz = cam.forwardZ
            val fl = Math.sqrt(fx * fx + fz * fz)
            val back = if (fl < 1.0E-6) 0.0 else 0.45 / fl
            ox = c.x + fx * back
            oy = c.y + c.height.toDouble() * 0.56
            oz = c.z + fz * back
            ax = cam.rightX
            ay = cam.rightY
            az = cam.rightZ
            bx = cam.upX
            by = cam.upY
            bz = cam.upZ
            radius = 0.97 * (0.8 + 0.2 * sz)
        }
    }

    private fun at(i: Int, a: Double, r: Double) {
        val ca = Math.cos(a)
        val sa = Math.sin(a)
        Strokes.X[i] = ox + (ax * ca + bx * sa) * r
        Strokes.Y[i] = oy + (ay * ca + by * sa) * r
        Strokes.Z[i] = oz + (az * ca + bz * sa) * r
    }

    private fun stroke(c: EffectContext, opacity: Float, painted: Float) {
        val sweep = Math.PI * 2 - Math.toRadians(gap.getFloat().toDouble())
        for (i in 0 until POINTS) {
            val u = i.toDouble() / 119.0
            val a = START - sweep * u
            val r = radius * (0.97 + 0.06 * u + 0.018 * Math.sin(a * 3.0 + 0.7) + 0.01 * Math.sin(a * 7.0 + 1.9))
            at(i, a, r)
        }
        style.reset()
        style.tool = Strokes.Tool.BRUSH
        style.color = color(c, 0.5f)
        style.width = (brushWidth.getFloat() * size(c)).toDouble() * (1.0 + 0.02 * Math.sin(c.time * 1.3))
        style.alpha = opacity
        style.progress = painted
        style.heavyStart = 1.0f
        style.dryness = dryness.getFloat() / 100.0f
        style.thinEnd = 0.45f + 0.3f * style.dryness
        style.diffuse = Easing.clamp01(c.outro)
        style.light = c.light
        if (placement.get() == Placement.GROUND) {
            style.flat = true
            style.normalX = 0.0
            style.normalY = 1.0
            style.normalZ = 0.0
        }
        Strokes.draw(POINTS, style)
    }

    private fun stamp(c: EffectContext, opacity: Float) {
        val t = c.time
        val sz = size(c).toDouble()
        val paintTime = 0.45 / Math.max(0.25, paintSpeed.getFloat().toDouble() / 100.0)
        val fade = 1.0f - Easing.smoothstep(0.0f, 0.8f, c.outro)
        val ink = ColorUtil.shade(color(c, 0.5f), c.light)
        val splats = Math.round(splatter.getFloat() / 100.0f * 7.0f)
        if (splats > 0) {
            val tex = Ink.splats()
            for (k in 0 until splats) {
                val nearSeal = (k and 1) == 1
                val startAt = if (nearSeal) paintTime else 0.02
                val show = Easing.smoothstep(0.0f, 0.06f, (t - startAt).toFloat())
                if (show <= 0.0f) continue
                val a = if (nearSeal) SEAL_AT + (hash(k, 3).toDouble() - 0.5) * 0.9 else START + (hash(k, 3).toDouble() - 0.3) * 0.45
                val r = radius * (if (nearSeal) 1.12 + 0.2 * hash(k, 5).toDouble() else 0.9 + 0.22 * hash(k, 5).toDouble())
                val s = sz * (0.035 + 0.06 * hash(k, 7).toDouble()) * (0.6 + 0.4 * show.toDouble())
                val col = alpha(ink, opacity * fade * 0.9f * show)
                quad(a, r, s, s, (hash(k, 9).toDouble() * Math.PI * 2.0).toFloat(), tex, k % 4, 4, col)
            }
        }
        if (!seal.get()) {
            return
        }
        val stampT = ((t - paintTime) / 0.16).toFloat()
        if (stampT <= 0.0f) {
            return
        }
        val e = Easing.outBack(Easing.clamp01(stampT), 2.0f)
        val sx = 1.0 + 0.25 * (1.0 - e.toDouble())
        val sy = 1.0 - 0.2 * (1.0 - e.toDouble())
        val s = (if (placement.get() == Placement.GROUND) 0.3 else 0.24) * sz
        val col = alpha(ColorUtil.shade(sealColor.getColor(0.5f), c.light), opacity * fade * Easing.clamp01(stampT * 3.0f))
        quad(SEAL_AT, radius + 0.19 * sz, s * sx, s * sy, 0.06f, Ink.seals(), sealDesign.get().ordinal, 4, col)
    }

    private fun quad(a: Double, r: Double, w: Double, h: Double, turn: Float, tex: Int, cell: Int, cells: Int, col: Int) {
        val ca = Math.cos(a)
        val sa = Math.sin(a)
        val px = ox + (ax * ca + bx * sa) * r
        val py = oy + (ay * ca + by * sa) * r
        val pz = oz + (az * ca + bz * sa) * r
        val ct = Math.cos(turn.toDouble())
        val st = Math.sin(turn.toDouble())
        val ux = (ax * ct + bx * st) * w * 0.5
        val uy = (ay * ct + by * st) * w * 0.5
        val uz = (az * ct + bz * st) * w * 0.5
        val vx = (bx * ct - ax * st) * h * 0.5
        val vy = (by * ct - ay * st) * h * 0.5
        val vz = (bz * ct - az * st) * h * 0.5
        val u0 = (cell.toFloat() / cells.toFloat()).toDouble()
        val u1 = ((cell + 1).toFloat() / cells.toFloat()).toDouble()
        Vfx.quadUV(tex,
            px - ux - vx, py - uy - vy, pz - uz - vz, u0, 1.0, col,
            px + ux - vx, py + uy - vy, pz + uz - vz, u1, 1.0, col,
            px + ux + vx, py + uy + vy, pz + uz + vz, u1, 0.0, col,
            px - ux + vx, py - uy + vy, pz - uz + vz, u0, 0.0, col)
    }

    private fun nightLight(c: EffectContext, painted: Float) {
        val a = intensity(c) * c.night * 0.12f * (1.0f - Easing.clamp01(c.outro))
        if (a <= 0.003f) {
            return
        }
        val sweep = (Math.PI * 2 - Math.toRadians(gap.getFloat().toDouble())) * painted.toDouble()
        val n = 28
        val s = ((brushWidth.getFloat() * size(c)).toDouble() * 3.2).toFloat()
        for (i in 0 until n) {
            val ang = START - sweep * i.toDouble() / (n.toDouble() - 1.0)
            val ca = Math.cos(ang)
            val sa = Math.sin(ang)
            Vfx.sprite(Textures.GLOW, ox + (ax * ca + bx * sa) * radius, oy + (ay * ca + by * sa) * radius, oz + (az * ca + bz * sa) * radius, s.toDouble(), 0.0f, alpha(NIGHT, a))
        }
    }

    fun stateForTest(c: EffectContext): String =
        String.format(Locale.ROOT, "painted %.2f, outro %.2f, %s", painted(c), c.outro, placement.get().displayName())

    enum class Placement(private val label: String, private val detail: String) : Displayable {
        BODY("Around body", "A circle round the target, facing you"),
        GROUND("On the ground", "A circle flat on the ground round their feet");

        override fun displayName(): String = label

        override fun description(): String = detail
    }

    private companion object {
        const val POINTS = 120
        const val NIGHT = -3549953
        val START = Math.toRadians(238.0)
        val SEAL_AT = Math.toRadians(-38.0)
    }
}
