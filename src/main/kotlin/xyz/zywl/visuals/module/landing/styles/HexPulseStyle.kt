/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.landing.styles

import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import xyz.zywl.visuals.fx.FxFrame
import xyz.zywl.visuals.fx.Ground
import xyz.zywl.visuals.fx.Neon
import xyz.zywl.visuals.module.landing.LandingFx
import xyz.zywl.visuals.module.landing.LandingImpactModule
import xyz.zywl.visuals.module.landing.LandingStyle
import xyz.zywl.visuals.module.landing.LandingStyleBase
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.render.RenderState
import xyz.zywl.visuals.render.Textures
import xyz.zywl.visuals.render.Vfx
import xyz.zywl.visuals.setting.BooleanSetting
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.Displayable
import xyz.zywl.visuals.setting.ModeSetting

class HexPulseStyle(module: LandingImpactModule) : LandingStyleBase(
    module,
    LandingStyle.HEX_PULSE,
    1.0f,
    2.0f,
    ColorSetting("hexpulse.color", "Color", "Hexagon glow (gradient: around the outline).", 0xFF00F5A0.toInt()),
) {
    @JvmField
    val honeycomb: BooleanSetting = setting(BooleanSetting("hexpulse.honeycomb", "Honeycomb", "Six smaller hexagons light up around it.", true))

    @JvmField
    val align: ModeSetting<Align> = setting(ModeSetting("hexpulse.align", "Align", "Which way the hexagon points.", Align::class.java, Align.FACING))

    private val hexX = DoubleArray(MAX_HEXES)
    private val hexZ = DoubleArray(MAX_HEXES)
    private val hexR = DoubleArray(MAX_HEXES)
    private val hexA = FloatArray(MAX_HEXES)
    private val hexT = FloatArray(MAX_HEXES)
    private val hexW = FloatArray(MAX_HEXES)
    private var hexes = 0

    override fun render(fx: LandingFx, f: FxFrame) {
        val p = fx.progress()
        val a = fx.alpha() * (1.0f - Easing.smoothstep(0.45f, 1.0f, p))
        if (a <= 0.003f) {
            return
        }
        val base = if (align.get() == Align.FACING) Math.toRadians((fx.land.yaw + 90.0f).toDouble()) else TWO_PI * fx.rand(1).toDouble()
        val rot = base + 0.26 * Easing.outCubic(p).toDouble()
        val pop = max(0.0f, Easing.outBack(Easing.clamp01(p / 0.22f), 1.9f))
        val r = 0.95 * fx.size.toDouble() * pop.toDouble()
        RenderState.decal(true)
        hexes = 0
        keep(fx.x(), fx.z(), r, a, 0.0f, 1.0f)
        if (honeycomb.get()) {
            val small = 0.95 * fx.size.toDouble() * 0.42
            for (k in 0 until 6) {
                val q = Easing.clamp01((p - 0.12f - k.toFloat() * 0.045f) / 0.3f)
                if (q <= 0.0f) {
                    continue
                }
                val popK = max(0.0f, Easing.outBack(q, 2.2f))
                val ak = a * Easing.smoothstep(0.0f, 0.3f, q) * (1.0f - 0.35f * Easing.smoothstep(0.4f, 1.0f, q))
                val dir = base + SIXTH_TURN + k.toDouble() * Math.PI / 3.0 + 0.26 * Easing.outCubic(p).toDouble()
                val dist = 0.95 * fx.size.toDouble() + small * 0.98
                keep(fx.x() + cos(dir) * dist, fx.z() + sin(dir) * dist, small * popK.toDouble(), ak, (k + 1).toFloat() / 7.0f, 0.7f)
            }
        }
        RenderState.translucent(false)
        for (i in 0 until hexes) {
            Ground.disc(f, fx.ground, Textures.HEX_FILL, hexX[i], hexZ[i], hexR[i], rot, alpha(color.getColor(hexT[i] + 0.5f), 0.36f * hexA[i]), 3, 24)
        }
        var offset = 0
        for (i in 0 until hexes) {
            offset = outline(fx, f, i, rot, offset)
        }
        Neon.flush()
        RenderState.decal(false)
    }

    private fun keep(cx: Double, cz: Double, r: Double, a: Float, t0: Float, width: Float) {
        if (r <= 0.01 || a <= 0.003f || hexes >= MAX_HEXES) {
            return
        }
        hexX[hexes] = cx
        hexZ[hexes] = cz
        hexR[hexes] = r
        hexA[hexes] = a
        hexT[hexes] = t0
        hexW[hexes] = width
        hexes++
    }

    private fun outline(fx: LandingFx, f: FxFrame, i: Int, rot: Double, offset: Int): Int {
        val per = 5
        val n = 6 * per + 1
        for (k in 0 until n) {
            val side = min(5, k / per)
            val along = (k - side * per).toFloat() / per.toFloat()
            val a0 = rot + side.toDouble() * Math.PI / 3.0
            val a1 = rot + (side + 1).toDouble() * Math.PI / 3.0
            val x0 = hexX[i] + cos(a0) * hexR[i]
            val z0 = hexZ[i] + sin(a0) * hexR[i]
            val x1 = hexX[i] + cos(a1) * hexR[i]
            val z1 = hexZ[i] + sin(a1) * hexR[i]
            Vfx.X[offset + k] = x0 + (x1 - x0) * along.toDouble()
            Vfx.Z[offset + k] = z0 + (z1 - z0) * along.toDouble()
            Vfx.W[offset + k] = (0.1 * hexW[i].toDouble() * sqrt(fx.size.toDouble())).toFloat()
            Vfx.C[offset + k] = alpha(color.getColor(loop(hexT[i] + (side.toFloat() + along) / 6.0f)), hexA[i])
        }
        Ground.toRender(f, fx.ground, offset, n)
        Neon.addFlat(offset, n)
        return offset + n
    }

    enum class Align(private val label: String, private val details: String) : Displayable {
        FACING("Facing", "Lined up with the player"),
        RANDOM("Random", "A random angle"),
        ;

        override fun displayName(): String = label

        override fun description(): String = details
    }

    private companion object {
        private const val MAX_HEXES = 7
        private const val SIXTH_TURN = 0.5235987755982988
    }
}
