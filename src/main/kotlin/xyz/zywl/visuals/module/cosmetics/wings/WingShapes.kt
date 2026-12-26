/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.cosmetics.wings

import java.awt.geom.Path2D
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt
import xyz.zywl.visuals.module.cosmetics.art.Curves

internal object WingShapes {
    fun fore(): Path2D.Double = Curves.closed(
        0.030, 0.800, 0.140, 0.600, 0.330, 0.360, 0.560, 0.180, 0.780, 0.070, 0.920, 0.040, 0.975, 0.100,
        0.960, 0.240, 0.905, 0.420, 0.860, 0.590, 0.790, 0.760, 0.660, 0.855, 0.460, 0.885, 0.230, 0.870, 0.070, 0.845,
    )

    fun hind(): Path2D.Double = Curves.closed(
        0.035, 0.090, 0.170, 0.050, 0.400, 0.040, 0.640, 0.070, 0.830, 0.170, 0.930, 0.330, 0.930, 0.520,
        0.850, 0.700, 0.720, 0.850, 0.550, 0.945, 0.390, 0.930, 0.270, 0.790, 0.180, 0.580, 0.105, 0.340, 0.050, 0.180,
    )

    fun tailed(): Path2D.Double = Curves.closed(
        0.035, 0.070, 0.180, 0.035, 0.420, 0.030, 0.660, 0.060, 0.830, 0.150, 0.905, 0.290, 0.870, 0.420,
        0.800, 0.510, 0.740, 0.580, 0.715, 0.690, 0.720, 0.810, 0.750, 0.920, 0.700, 0.975, 0.630, 0.930,
        0.590, 0.800, 0.560, 0.680, 0.480, 0.650, 0.360, 0.660, 0.250, 0.570, 0.170, 0.420, 0.100, 0.250, 0.050, 0.140,
    )

    fun luna(): Path2D.Double = Curves.closed(
        0.030, 0.050, 0.160, 0.020, 0.380, 0.020, 0.600, 0.060, 0.740, 0.150, 0.770, 0.270, 0.700, 0.380, 0.600, 0.470,
        0.545, 0.580, 0.560, 0.700, 0.620, 0.820, 0.640, 0.920, 0.560, 0.985, 0.450, 0.960, 0.420, 0.860,
        0.400, 0.730, 0.365, 0.590, 0.300, 0.480, 0.210, 0.360, 0.120, 0.220, 0.050, 0.110,
    )

    fun lunaFore(): Path2D.Double = Curves.closed(
        0.030, 0.800, 0.110, 0.620, 0.260, 0.420, 0.470, 0.270, 0.700, 0.200, 0.880, 0.190, 0.975, 0.230,
        0.930, 0.330, 0.840, 0.440, 0.790, 0.560, 0.760, 0.700, 0.660, 0.810, 0.480, 0.860, 0.250, 0.870, 0.080, 0.850,
    )

    fun fairyFore(): Path2D.Double = Curves.closed(
        0.020, 0.880, 0.090, 0.690, 0.230, 0.440, 0.420, 0.230, 0.640, 0.080, 0.850, 0.020, 0.960, 0.060,
        0.940, 0.200, 0.830, 0.390, 0.690, 0.580, 0.500, 0.760, 0.280, 0.880, 0.090, 0.920,
    )

    fun fairyHind(): Path2D.Double = Curves.closed(
        0.030, 0.060, 0.200, 0.040, 0.420, 0.090, 0.640, 0.220, 0.820, 0.410, 0.930, 0.620, 0.950, 0.780,
        0.860, 0.850, 0.680, 0.780, 0.470, 0.620, 0.290, 0.430, 0.130, 0.240, 0.040, 0.120,
    )

    fun veins(root: DoubleArray, from: Double, to: Double, n: Int, reach: Double, bow: Double): List<Path2D.Double> = List(n) { i ->
        val t = if (n == 1) 0.5 else i / (n - 1.0)
        val a = from + (to - from) * t
        val p = Path2D.Double()
        p.moveTo(root[0], root[1])
        val mx = root[0] + cos(a + bow) * reach * 0.5
        val my = root[1] + sin(a + bow) * reach * 0.5
        p.quadTo(mx, my, root[0] + cos(a) * reach, root[1] + sin(a) * reach)
        p
    }

    fun along(shape: Path2D.Double, n: Int, inset: Double, cx: Double, cy: Double): DoubleArray {
        val xs = DoubleArray(n)
        val ys = DoubleArray(n)
        Curves.sample(shape, n, true, xs, ys)
        val out = DoubleArray(n * 2)
        for (i in 0 until n) {
            val dx = cx - xs[i]
            val dy = cy - ys[i]
            val l = max(1.0E-6, sqrt(dx * dx + dy * dy))
            out[i * 2] = xs[i] + dx / l * inset
            out[i * 2 + 1] = ys[i] + dy / l * inset
        }
        return out
    }
}
