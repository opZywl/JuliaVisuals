/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.hit.styles

import java.util.ArrayDeque
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import xyz.zywl.visuals.fx.Breeze
import xyz.zywl.visuals.fx.FxFrame
import xyz.zywl.visuals.fx.kit.Paper
import xyz.zywl.visuals.fx.kit.Surface
import xyz.zywl.visuals.fx.pass.FxPass
import xyz.zywl.visuals.module.hit.HitEffectModule
import xyz.zywl.visuals.module.hit.HitFx
import xyz.zywl.visuals.module.hit.HitStyle
import xyz.zywl.visuals.module.hit.HitStyleBase
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.render.RenderState
import xyz.zywl.visuals.render.material.Finish
import xyz.zywl.visuals.render.material.Material
import xyz.zywl.visuals.render.material.MeshBatch
import xyz.zywl.visuals.setting.BooleanSetting
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.Displayable
import xyz.zywl.visuals.setting.ModeSetting
import xyz.zywl.visuals.setting.SliderSetting

class PaperBurstStyle(module: HitEffectModule) : HitStyleBase(
    module,
    HitStyle.PAPER_BURST,
    0.9f,
    ColorSetting("paperburst.color", "Paper", "The paper's color (One color, and where the Gradient starts).", ColorSetting.Mode.STATIC, PAPER, 0xFFBDB2FF.toInt(), 1.0),
) {
    init {
        signature(color, PAPER)
    }

    @JvmField
    val paperColors: ModeSetting<PaperColors> = setting(
        ModeSetting(
            "paperburst.paperColors",
            "Paper Colors",
            "Each piece a different pastel, all the Paper color, or the Paper color's hue turning across the burst.",
            PaperColors::class.java,
            PaperColors.PASTEL,
        ),
    )

    @JvmField
    val pieces: SliderSetting = look(setting(SliderSetting("paperburst.pieces", "Pieces", "How many paper squares burst out.", 4.0, 16.0, 8.0, 1.0)))

    @JvmField
    val shapes: ModeSetting<Shapes> =
        setting(ModeSetting("paperburst.shapes", "Shapes", "What the squares fold into.", Shapes::class.java, Shapes.MIXED).style(ModeSetting.Style.CHIPS))

    @JvmField
    val fold: BooleanSetting = setting(
        BooleanSetting("paperburst.fold", "Fold in Flight", "The squares fold themselves as they fly (off: they burst out already folded).", true),
    )

    @JvmField
    val flutter: SliderSetting = look(
        setting(SliderSetting("paperburst.flutter", "Flutter", "How much they sway and tumble on the way down.", 0.0, 100.0, 60.0, 5.0).unit("%")),
    )

    @JvmField
    val paperTexture: BooleanSetting = setting(BooleanSetting("paperburst.paperTexture", "Paper Texture", "The fine fibers of the paper.", true))

    private val pool = ArrayDeque<State>()
    private val pose = Paper.Pose()
    private val hsb = FloatArray(3)

    override fun start(fx: HitFx) {
        val s = pool.poll() ?: State()
        val b = fx.basis
        val n = min(MAX_PIECES, fx.count(pieces.getInt().toFloat(), false))
        s.n = n
        s.simTime = 0.0
        s.floor.y = fx.hit.groundY
        val sc = scale(fx)
        val sway = flutter.getFloat() / 100.0f
        val ix = fx.ix() - b.fx * 0.08
        val iy = fx.iy() - b.fy * 0.08
        val iz = fx.iz() - b.fz * 0.08
        for (i in 0 until n) {
            val id = fx.seed + i * 43
            s.shape[i] = shape(i, id)
            val a = TWO_PI * (i + 0.35 * hash(id, 1)) / n + hash(fx.seed, 2) * TWO_PI
            val dr = cos(a)
            val du = sin(a)
            val out = (2.0 + hash(id, 3)) * sc
            val along = (1.2 + hash(id, 4)) * sc
            val up = (0.2 + 0.7 * hash(id, 5)) * sc
            val vx = b.fx * along + (b.rx * dr + b.ux * du) * out
            val vy = b.fy * along + (b.ry * dr + b.uy * du) * out + up
            val vz = b.fz * along + (b.rz * dr + b.uz * du) * out
            s.fl[i].start(ix, iy, iz, vx, vy, vz, hash(id, 6).toFloat(), sway * (0.6f + 0.8f * hash(id, 7).toFloat()), (hash(id, 8) - 0.5) * 6.0)
            s.foldAt[i] = 0.05f.toDouble() + (FOLD * i).toDouble() / max(1.0, n - 1.0) * 0.8 + 0.03 * hash(id, 9)
            val tx = hash(id, 10) - 0.5
            val ty = hash(id, 11) - 0.5
            val tz = hash(id, 12) - 0.5
            val tl = sqrt(tx * tx + ty * ty + tz * tz) + 1.0E-9
            s.tumble[i * 3] = tx / tl
            s.tumble[i * 3 + 1] = ty / tl
            s.tumble[i * 3 + 2] = tz / tl
            s.tumbleRate[i] = (6.0 + 8.0 * hash(id, 13)) * (0.4 + 0.6 * sway)
            s.size[i] = PIECE * sc * (0.85 + 0.3 * hash(id, 14))
            s.along[i] = if (n <= 1) 0.0f else i.toFloat() / (n - 1)
        }
        Breeze.at(ix, iy, iz, fx.preview, s.wind)
        for (k in 0 until 3) {
            s.wind[k] *= PAPER_WIND
        }
        fx.data = s
    }

    private fun shape(i: Int, id: Int): Paper.Shape = when (shapes.get()) {
        Shapes.CRANES -> Paper.CRANE
        Shapes.STARS -> Paper.STAR
        Shapes.HEARTS -> Paper.HEART
        Shapes.PLANES -> Paper.PLANE
        else -> when ((i + (hash(id, 15) * 2.0).toInt()) % 4) {
            0 -> Paper.CRANE
            1 -> Paper.STAR
            2 -> Paper.HEART
            else -> Paper.PLANE
        }
    }

    override fun finish(fx: HitFx) {
        val s = fx.data
        if (s is State && pool.size < POOL) {
            pool.push(s)
        }
        fx.data = null
    }

    override fun passes(fx: HitFx): Int = FxPass.SOLID.bit()

    override fun renderPass(fx: HitFx, f: FxFrame, pass: FxPass) {
        val s = fx.data as State? ?: return
        val p = fx.progress()
        val opacity = fx.alpha() * (1.0f - Easing.smoothstep(FADE_FROM, 1.0f, p))
        if (opacity <= 0.003f) {
            return
        }
        advance(s, fx.styleTime() * FLUTTER_SPEED)
        val t = fx.styleTime().toDouble()
        val folded = !fold.get()
        val base = color.getColor(0.5f)
        MeshBatch.begin(Material.CUSTOM, Finish.MATTE, fx.light, RIM, WHITE, false, true)
        for (i in 0 until s.n) {
            if (!place(fx, f, s, i, t, folded)) {
                continue
            }
            val col = pieceColor(s, i, base)
            val a = opacity * Easing.clamp01((t / 0.04).toFloat()) * fx.keep.cover(pose.x, pose.y, pose.z)
            Paper.facets(s.shape[i]!!, pose, (Math.round(255.0f * Easing.clamp01(a)) shl 24) or (col and 0xFFFFFF))
        }
        if (fx.crit) {
            crane(fx, f, t, opacity, base)
        }
        MeshBatch.end()
        if (paperTexture.get()) {
            RenderState.decal(true)
            try {
                for (i in 0 until s.n) {
                    if (!place(fx, f, s, i, t, folded)) {
                        continue
                    }
                    val col = pieceColor(s, i, base)
                    val a = opacity * 0.55f * fx.keep.cover(pose.x, pose.y, pose.z)
                    if (a > 0.01f) {
                        Paper.fibers(s.shape[i]!!, pose, (Math.round(255.0f * a) shl 24) or (ColorUtil.shade(col, 0.55f * fx.light) and 0xFFFFFF))
                    }
                }
            } finally {
                RenderState.decal(false)
            }
        }
    }

    private fun pieceColor(s: State, i: Int, base: Int): Int = when (paperColors.get()) {
        PaperColors.ONE -> base
        PaperColors.GRADIENT -> Paper.hueTurn(base, (s.along[i] - 0.5f) * 0.33f, hsb)
        else -> Paper.PASTEL_SET[i % Paper.PASTEL_SET.size]
    }

    private fun place(fx: HitFx, f: FxFrame, s: State, i: Int, t: Double, folded: Boolean): Boolean {
        val fl = s.fl[i]
        val fold = if (folded) 1.0 else Easing.smoothstep(s.foldAt[i].toFloat(), (s.foldAt[i] + FOLD).toFloat(), t.toFloat()).toDouble()
        val grow = 0.35 + 0.65 * Easing.outCubic(Easing.clamp01((t / BURST).toFloat()))
        if (s.shape[i] === Paper.PLANE && !fl.landed) {
            val vl = sqrt(fl.vx * fl.vx + fl.vy * fl.vy + fl.vz * fl.vz)
            if (vl < 1.0E-6) {
                fl.pose(pose, s.size[i] * grow, fold)
            } else {
                val fx0 = fl.vx / vl
                val fy0 = fl.vy / vl
                val fz0 = fl.vz / vl
                var rx = -fz0
                var rz = fx0
                var rl = sqrt(rx * rx + rz * rz)
                if (rl < 1.0E-6) {
                    rx = 1.0
                    rz = 0.0
                    rl = 1.0
                }
                rx /= rl
                rz /= rl
                val ux = -rz * fy0
                val uy = rz * fx0 - rx * fz0
                val uz = rx * fy0
                val bank = 0.4 * fl.rock()
                val cb = cos(bank)
                val sb = sin(bank)
                pose.x = fl.x
                pose.y = fl.y
                pose.z = fl.z
                pose.fx = fx0
                pose.fy = fy0
                pose.fz = fz0
                pose.ux = ux * cb + rx * sb
                pose.uy = uy * cb
                pose.uz = uz * cb + rz * sb
                pose.rx = rx * cb - ux * sb
                pose.ry = -uy * sb
                pose.rz = rz * cb - uz * sb
                pose.scale = s.size[i] * grow
                pose.fold = fold
                pose.flap = 0.0
            }
        } else {
            fl.pose(pose, s.size[i] * grow, fold)
            if (!fl.landed) {
                tumble(s.tumble[i * 3], s.tumble[i * 3 + 1], s.tumble[i * 3 + 2], s.tumbleRate[i] * (1.0 - exp(-2.5 * t)) / 2.5)
            }
        }
        pose.x = f.rx(pose.x)
        pose.y = f.ry(pose.y)
        pose.z = f.rz(pose.z)
        return pose.scale > 1.0E-4
    }

    private fun tumble(kx: Double, ky: Double, kz: Double, ang: Double) {
        val c = cos(ang)
        val sn = sin(ang)
        val v = TMP
        v[0] = pose.fx
        v[1] = pose.fy
        v[2] = pose.fz
        rotate(v, kx, ky, kz, c, sn)
        pose.fx = v[0]
        pose.fy = v[1]
        pose.fz = v[2]
        v[0] = pose.ux
        v[1] = pose.uy
        v[2] = pose.uz
        rotate(v, kx, ky, kz, c, sn)
        pose.ux = v[0]
        pose.uy = v[1]
        pose.uz = v[2]
        v[0] = pose.rx
        v[1] = pose.ry
        v[2] = pose.rz
        rotate(v, kx, ky, kz, c, sn)
        pose.rx = v[0]
        pose.ry = v[1]
        pose.rz = v[2]
    }

    private fun crane(fx: HitFx, f: FxFrame, t: Double, opacity: Float, base: Int) {
        val b = fx.basis
        val sc = scale(fx)
        val life = 0.9
        val k = min(1.0, t / life)
        val ix = fx.ix() - b.fx * 0.08
        val iy = fx.iy() - b.fy * 0.08
        val iz = fx.iz() - b.fz * 0.08
        val along = 1.4 * sc * t
        val up = (3.0 * t - 1.6 * t * t) * sc
        val side = 0.55 * sc * sin(PI * k)
        val vx = b.fx * 1.4 + b.rx * 0.55 * PI / life * cos(PI * k)
        val vy = b.fy * 1.4 + (3.0 - 3.2 * t)
        val vz = b.fz * 1.4 + b.rz * 0.55 * PI / life * cos(PI * k)
        val vl = sqrt(vx * vx + vy * vy + vz * vz) + 1.0E-9
        val fx0 = vx / vl
        val fy0 = vy / vl
        val fz0 = vz / vl
        var rx = -fz0
        var rz = fx0
        val rl = sqrt(rx * rx + rz * rz) + 1.0E-9
        rx /= rl
        rz /= rl
        pose.x = f.rx(ix + b.fx * along + b.rx * side)
        pose.y = f.ry(iy + b.fy * along + up)
        pose.z = f.rz(iz + b.fz * along + b.rz * side)
        pose.fx = fx0
        pose.fy = fy0
        pose.fz = fz0
        pose.ux = -rz * fy0
        pose.uy = rz * fx0 - rx * fz0
        pose.uz = rx * fy0
        pose.rx = rx
        pose.ry = 0.0
        pose.rz = rz
        pose.scale = PIECE * 2.2 * sc * (0.4 + 0.6 * Easing.outBack(Easing.clamp01((t / 0.12).toFloat()), 1.6f))
        pose.fold = 1.0
        val beat = min(1.0, t / (life * 0.7))
        pose.flap = 0.65 * sin(beat * PI * 4.0) * (1.0 - beat * 0.3)
        val a = opacity * fx.keep.cover(pose.x, pose.y, pose.z)
        val col = if (paperColors.get() == PaperColors.PASTEL) WHITE else base
        Paper.facets(Paper.CRANE, pose, (Math.round(255.0f * Easing.clamp01(a)) shl 24) or (col and 0xFFFFFF))
    }

    override fun stateForTest(fx: HitFx): String? {
        val s = fx.data as State? ?: return null
        val t = fx.styleTime()
        var folding = 0
        var folded = 0
        var landed = 0
        for (i in 0 until s.n) {
            val k = if (fold.get()) Easing.smoothstep(s.foldAt[i].toFloat(), (s.foldAt[i] + FOLD).toFloat(), t).toDouble() else 1.0
            if (k >= 0.999) {
                folded++
            } else if (k > 0.001) {
                folding++
            }
            if (s.fl[i].landed) {
                landed++
            }
        }
        return String.format(
            Locale.ROOT,
            "%s, %s, %d pieces: %d folding, %d folded, %d landed; flutter %.0f%%%s",
            shapes.get().displayName(),
            paperColors.get().displayName(),
            s.n,
            folding,
            folded,
            landed,
            flutter.getFloat(),
            if (fx.crit) "; crit crane" else "",
        )
    }

    enum class PaperColors(private val label: String, private val details: String) : Displayable {
        PASTEL("Pastel set", "Each piece a different pastel"),
        ONE("One color", "Every piece the Paper color"),
        GRADIENT("Gradient across the burst", "The Paper color, its hue turning piece by piece"),
        ;

        override fun displayName(): String = label

        override fun description(): String = details
    }

    enum class Shapes(private val label: String, private val details: String) : Displayable {
        MIXED("Mixed", "Cranes, stars, hearts and planes"),
        CRANES("Cranes", "Paper cranes"),
        STARS("Stars", "Puffy folded stars"),
        HEARTS("Hearts", "Folded hearts"),
        PLANES("Planes", "Paper planes that glide"),
        ;

        override fun displayName(): String = label

        override fun description(): String = details
    }

    private class Floor : Surface {
        var y = 0.0

        override fun at(x: Double, y: Double, z: Double): Double = this.y
    }

    private class State {
        val fl = Array(MAX_PIECES) { Paper.Flutter() }
        val shape = arrayOfNulls<Paper.Shape>(MAX_PIECES)
        val foldAt = DoubleArray(MAX_PIECES)
        val tumble = DoubleArray(MAX_PIECES * 3)
        val tumbleRate = DoubleArray(MAX_PIECES)
        val size = DoubleArray(MAX_PIECES)
        val along = FloatArray(MAX_PIECES)
        val floor = Floor()
        var n = 0
        var simTime = 0.0
        val wind = FloatArray(3)
    }

    private companion object {
        private const val BURST = 0.1f
        private const val FOLD = 0.2f
        private const val FADE_FROM = 0.82f
        private const val MAX_PIECES = 16
        private const val POOL = 8
        private const val PIECE = 0.14
        private const val FLUTTER_SPEED = 1.5
        private const val RIM = 0.08f
        private const val PAPER_WIND = 0.6f
        private const val PAPER = 0xFFFFB4A2.toInt()
        private const val WHITE = 0xFFFFFFFF.toInt()
        private const val SIM_STEP = 1.0 / 120.0
        private val TMP = DoubleArray(3)

        private fun advance(s: State, t: Double) {
            while (s.simTime < t - 1.0E-6) {
                val dt = min(SIM_STEP, t - s.simTime)
                for (i in 0 until s.n) {
                    s.fl[i].step(dt, s.floor, 0.0, 0.0, 0.0, s.wind[0].toDouble(), s.wind[1].toDouble(), s.wind[2].toDouble())
                }
                s.simTime += dt
            }
        }

        private fun rotate(v: DoubleArray, kx: Double, ky: Double, kz: Double, c: Double, s: Double) {
            val x = v[0]
            val y = v[1]
            val z = v[2]
            val d = kx * x + ky * y + kz * z
            v[0] = x * c + (ky * z - kz * y) * s + kx * d * (1.0 - c)
            v[1] = y * c + (kz * x - kx * z) * s + ky * d * (1.0 - c)
            v[2] = z * c + (kx * y - ky * x) * s + kz * d * (1.0 - c)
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
