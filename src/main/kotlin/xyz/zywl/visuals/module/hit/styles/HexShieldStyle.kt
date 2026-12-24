/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.hit.styles

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import xyz.zywl.visuals.fx.FxFrame
import xyz.zywl.visuals.fx.Neon
import xyz.zywl.visuals.module.hit.HitEffectModule
import xyz.zywl.visuals.module.hit.HitFx
import xyz.zywl.visuals.module.hit.HitStyle
import xyz.zywl.visuals.module.hit.HitStyleBase
import xyz.zywl.visuals.render.Distortion
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.render.RenderState
import xyz.zywl.visuals.render.Textures
import xyz.zywl.visuals.render.Vfx
import xyz.zywl.visuals.setting.BooleanSetting
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.SliderSetting

class HexShieldStyle(module: HitEffectModule) : HitStyleBase(
    module,
    HitStyle.HEX_SHIELD,
    0.5f,
    ColorSetting("hexshield.color", "Color", "Shield cells (gradient: from the impact outwards).", 0xFF3BFFD8.toInt()),
) {
    @JvmField
    val cellSize: SliderSetting = setting(SliderSetting("hexshield.cellSize", "Cell Size", "Size of the hexagons.", 0.6, 1.6, 1.0, 0.05).unit("x"))

    @JvmField
    val shimmer: BooleanSetting = setting(BooleanSetting("hexshield.shimmer", "Shimmer", "A faint glow over the whole shield.", true))

    private val cellX = DoubleArray(MAX_CELLS)
    private val cellY = DoubleArray(MAX_CELLS)
    private val cellZ = DoubleArray(MAX_CELLS)
    private val cellTheta = DoubleArray(MAX_CELLS)
    private val cellLocalY = DoubleArray(MAX_CELLS)
    private val cellS = DoubleArray(MAX_CELLS)
    private val cellColor = IntArray(MAX_CELLS)
    private val cellK = FloatArray(MAX_CELLS)
    private val cellGlow = FloatArray(MAX_CELLS)
    private var cells = 0

    override fun render(fx: HitFx, f: FxFrame) {
        val p = fx.progress()
        val a = fx.alpha() * (1.0f - Easing.smoothstep(0.72f, 1.0f, p)) * Easing.smoothstep(0.0f, 0.04f, p)
        if (a <= 0.003f) {
            return
        }
        val cx = fx.cx()
        val cy = fx.cy()
        val cz = fx.cz()
        val ra = (fx.hit.width * 0.5 + 0.34) * fx.size
        val rb = (fx.hit.height * 0.5 + 0.28) * fx.size
        var ex = fx.ix() - cx
        var ey = (fx.iy() - cy) * ra / rb
        var ez = fx.iz() - cz
        var el = sqrt(ex * ex + ey * ey + ez * ez)
        if (el < 1.0E-6) {
            ex = -fx.basis.fx
            ey = 0.0
            ez = -fx.basis.fz
            el = sqrt(ex * ex + ez * ez)
        }
        val hx = cx + ex / el * ra
        val hy = cy + ey / el * rb
        val hz = cz + ez / el * ra
        if (shimmer.get()) {
            drawShell(f, cx, cy, cz, ra, rb, 0.2f * a * (1.0f - Easing.smoothstep(0.2f, 0.9f, p)))
        }
        cells = 0
        val s = 0.13 * cellSize.get() * fx.size
        var columns = max(6, Math.round(TWO_PI * ra / (1.5 * s)).toInt())
        columns += columns % 2
        val colStep = TWO_PI / columns
        val rowStep = sqrt(3.0) * s
        val rows = floor(rb * 0.82 / rowStep).toInt()
        val front = 2.3 * fx.size * Easing.outQuad(Easing.clamp01(p / 0.85f))
        val cam = Vfx.camera()
        for (col in 0 until columns) {
            val theta = col * colStep
            val shift = (col % 2) * rowStep * 0.5
            for (row in -rows..rows) {
                val yLocal = row * rowStep + shift
                if (abs(yLocal) > rb * 0.86) {
                    continue
                }
                val ringR = ra * sqrt(max(0.0, 1.0 - yLocal / rb * (yLocal / rb)))
                val px = cx + cos(theta) * ringR
                val py = cy + yLocal
                val pz = cz + sin(theta) * ringR
                val nx = cos(theta)
                val ny = yLocal / rb * (ra / rb)
                val nz = sin(theta)
                val vx = f.rx(px) - cam.posX
                val vy = f.ry(py) - cam.posY
                val vz = f.rz(pz) - cam.posZ
                if (nx * vx + ny * vy + nz * vz > 0.0) {
                    continue
                }
                val dx = px - hx
                val dy = py - hy
                val dz = pz - hz
                val d3 = sqrt(dx * dx + dy * dy + dz * dz)
                val patch = exp(-(d3 * d3) / 0.12).toFloat() * (1.0f - Easing.smoothstep(0.1f, 0.45f, p))
                val off = (d3 - front) / 0.22
                val wave = exp(-off * off).toFloat() * (1.0f - 0.6f * Easing.smoothstep(0.8f, 2.6f, d3.toFloat()))
                val trail = if (d3 < front) 0.3f * exp(-(front - d3) * 2.5).toFloat() else 0.0f
                val glow = max(patch, max(wave, trail))
                val base = if (shimmer.get()) 0.1f * (1.0f - Easing.smoothstep(0.6f, 2.0f, d3.toFloat())) else 0.0f
                val k = max(glow, base) * a
                if (k <= 0.01f) {
                    continue
                }
                val c = color.getColor(Easing.clamp01((d3 / 1.8).toFloat()))
                keep(px, py, pz, theta, yLocal, s * (0.92 - 0.08 * glow), c, k, glow)
            }
        }
        RenderState.translucent(false)
        for (i in 0 until cells) {
            cell(f, i, ra, rb, alpha(cellColor[i], min(1.0f, cellK[i] * (0.45f + 0.5f * cellGlow[i]))), 1.0f)
        }
        RenderState.additive()
        for (i in 0 until cells) {
            cell(f, i, ra, rb, alpha(Neon.tint(cellColor[i]), min(1.0f, cellK[i] * 0.8f * cellGlow[i])), 0.9f)
        }
        for (i in 0 until cells) {
            if (cellGlow[i] > 0.45f) {
                Vfx.sprite(Textures.GLOW, f.rx(cellX[i]), f.ry(cellY[i]), f.rz(cellZ[i]), cellS[i] * 2.6, 0.0f, alpha(cellColor[i], 0.3f * cellK[i] * cellGlow[i]))
            }
        }
    }

    private fun keep(px: Double, py: Double, pz: Double, theta: Double, yLocal: Double, s: Double, c: Int, k: Float, glow: Float) {
        if (cells >= MAX_CELLS) {
            return
        }
        val i = cells++
        cellX[i] = px
        cellY[i] = py
        cellZ[i] = pz
        cellTheta[i] = theta
        cellLocalY[i] = yLocal
        cellS[i] = s
        cellColor[i] = c
        cellK[i] = k
        cellGlow[i] = glow
    }

    private fun cell(f: FxFrame, i: Int, ra: Double, rb: Double, col: Int, scale: Float) {
        val theta = cellTheta[i]
        val yLocal = cellLocalY[i]
        val s = cellS[i] * scale
        val tx = -sin(theta)
        val tz = cos(theta)
        val slope = -(yLocal / (rb * rb)) * ra * ra / max(0.001, ra * sqrt(max(1.0E-4, 1.0 - yLocal / rb * (yLocal / rb))))
        val rawUx = cos(theta) * slope
        val rawUz = sin(theta) * slope
        val ul = sqrt(rawUx * rawUx + 1.0 + rawUz * rawUz)
        val ux = rawUx / ul
        val uy = 1.0 / ul
        val uz = rawUz / ul
        val x = f.rx(cellX[i])
        val y = f.ry(cellY[i])
        val z = f.rz(cellZ[i])
        Vfx.quadUV(
            Textures.HEX_FILL,
            x - tx * s - rawUx * s, y - uy * s, z - tz * s - uz * s, 0.0, 1.0, col,
            x + tx * s - ux * s, y - uy * s, z + tz * s - uz * s, 1.0, 1.0, col,
            x + tx * s + ux * s, y + uy * s, z + tz * s + uz * s, 1.0, 0.0, col,
            x - tx * s + ux * s, y + uy * s, z - tz * s + uz * s, 0.0, 0.0, col,
        )
    }

    private fun drawShell(f: FxFrame, cx: Double, cy: Double, cz: Double, ra: Double, rb: Double, a: Float) {
        if (a <= 0.003f) {
            return
        }
        Distortion.begin(f.frameId, 0.0f, color.getColor(0.5f), 0.9f, a, false)
        for (j in 0 until SHELL_RINGS) {
            val lat0 = -PI / 2 + PI * j / SHELL_RINGS
            val lat1 = -PI / 2 + PI * (j + 1) / SHELL_RINGS
            for (i in 0 until SHELL_AROUND) {
                val lon0 = TWO_PI * i / SHELL_AROUND
                val lon1 = TWO_PI * (i + 1) / SHELL_AROUND
                shellVertex(f, cx, cy, cz, ra, rb, lat0, lon0)
                shellVertex(f, cx, cy, cz, ra, rb, lat0, lon1)
                shellVertex(f, cx, cy, cz, ra, rb, lat1, lon1)
                shellVertex(f, cx, cy, cz, ra, rb, lat1, lon0)
            }
        }
        Distortion.end()
    }

    private companion object {
        private const val MAX_CELLS = 600
        private const val SHELL_AROUND = 28
        private const val SHELL_RINGS = 14

        private fun shellVertex(f: FxFrame, cx: Double, cy: Double, cz: Double, ra: Double, rb: Double, lat: Double, lon: Double) {
            val cl = cos(lat)
            val dx = cl * cos(lon)
            val dy = sin(lat)
            val dz = cl * sin(lon)
            val nx = dx / ra
            val ny = dy / rb
            val nz = dz / ra
            val nl = sqrt(nx * nx + ny * ny + nz * nz)
            Distortion.vertex(f.rx(cx + dx * ra), f.ry(cy + dy * rb), f.rz(cz + dz * ra), nx / nl, ny / nl, nz / nl)
        }
    }
}
