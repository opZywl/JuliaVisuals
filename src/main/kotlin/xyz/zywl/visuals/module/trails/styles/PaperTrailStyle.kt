/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.trails.styles

import java.util.Locale
import xyz.zywl.visuals.fx.Rng
import xyz.zywl.visuals.fx.kit.Paper
import xyz.zywl.visuals.fx.kit.Surface
import xyz.zywl.visuals.fx.pass.FxPass
import xyz.zywl.visuals.fx.trail.GroundCache
import xyz.zywl.visuals.fx.trail.TrailAnchor
import xyz.zywl.visuals.module.trails.PlayerTrail
import xyz.zywl.visuals.module.trails.TrailFrame
import xyz.zywl.visuals.module.trails.TrailStyle
import xyz.zywl.visuals.module.trails.TrailStyleBase
import xyz.zywl.visuals.module.trails.TrailsModule
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.render.RenderState
import xyz.zywl.visuals.render.material.Finish
import xyz.zywl.visuals.render.material.Material
import xyz.zywl.visuals.render.material.MeshBatch
import xyz.zywl.visuals.setting.BooleanSetting
import xyz.zywl.visuals.setting.Displayable
import xyz.zywl.visuals.setting.ModeSetting

class PaperTrailStyle(module: TrailsModule) : TrailStyleBase(
    module, TrailStyle.PAPER_TRAIL, spec().color("Paper", -19294).signature(-4345089).size(0.08, 0.3, 0.18, 0.01).length(2.2).anchor(TrailAnchor.BACK, false).windy()
) {
    @JvmField val paperColors: ModeSetting<PaperColors>
    @JvmField val shapes: ModeSetting<Shapes>
    @JvmField val flight: ModeSetting<Flight>
    @JvmField val settle: BooleanSetting
    @JvmField val paperTexture: BooleanSetting
    private val ground = GroundCache()
    private var groundFrame: TrailFrame? = null
    private val floor = Surface { x, y, z ->
        ground.surface(groundFrame?.world, x, y + 0.5, z, 0.8, 4.0)
    }
    private val rng = Rng()
    private val pose = Paper.Pose()
    private val hsb = FloatArray(3)
    private var spawned = 0

    init {
        paperColors = setting(ModeSetting<PaperColors>("paper_trail.paperColors", "Paper Colors", "Each piece a different pastel, all the Paper color, or the Paper color's hue turning piece by piece.", PaperColors::class.java, PaperColors.PASTEL))
        doesNotApply(glow)
        shapes = setting(ModeSetting<Shapes>("paper_trail.shapes", "Shapes", "What flutters off behind you.", Shapes::class.java, Shapes.MIXED).style(ModeSetting.Style.CHIPS))
        flight = setting(ModeSetting<Flight>("paper_trail.flight", "Flight", "Planes and cranes glide (stars and confetti tumble), or every piece tumbles down.", Flight::class.java, Flight.GLIDE))
        settle = setting(BooleanSetting("paper_trail.settle", "Settle on the Ground", "The pieces land, lie flat for a moment and fade (off: they fade as they land).", true))
        paperTexture = setting(BooleanSetting("paper_trail.paperTexture", "Paper Texture", "The fine fibers of the paper.", true))
    }

    protected override fun newStore(): TrailStyleBase.Store {
        return Pieces(floor)
    }

    override fun passes(): Int {
        return FxPass.SOLID.bit()
    }

    override fun update(f: TrailFrame) {
        groundFrame = f
        val d = f.store(type) as Pieces?
        if (d != null && d.n > 0) {
            val w = breeze(f, f.eyeX, f.eyeY, f.eyeZ, 0.0f)
            d.wx = w[0].toDouble()
            d.wy = w[1].toDouble()
            d.wz = w[2].toDouble()
        }
        super.update(f)
    }

    override fun renderPass(p: PlayerTrail, f: TrailFrame, pass: FxPass) {
        if (p.ghost || !spawnPass(pass)) {
            return
        }
        val due = piecesDue(p, PER_BLOCK, 3)
        if (due == 0) {
            return
        }
        groundFrame = f
        val d = store<Pieces>(f)!!
        val yaw = Math.toRadians(p.pose.bodyYaw.toDouble())
        val fx = -Math.sin(yaw)
        val fz = Math.cos(yaw)
        val life = lifeOf(p, PER_BLOCK, MAX_PIECES, lengthNow(p.speed))
        for (i in 0 until due) {
            if (module.piecesFull(f) || crowded(p, d.n, MAX_PIECES)) break
            placePiece(p, i)
            rng.seed((f.now * 5113.0).toInt() + i * 131 + p.entityId * 37)
            val side = rng.signed().toDouble()
            val x = p.headX - fx * 0.2 + fz * side * 0.25
            val y = p.headY + rng.signed().toDouble() * 0.1
            val z = p.headZ - fz * 0.2 - fx * side * 0.25
            if (f.nearFade(x, y, z) < 0.3f) continue
            val k = d.add()
            val shape = pick(rng.next())
            val glides = flight.get() == Flight.GLIDE && (shape == Paper.PLANE || shape == Paper.CRANE)
            val back = if (glides) 1.3 + rng.next().toDouble() * 0.6 else 0.5 + rng.next().toDouble() * 0.5
            val out = rng.signed().toDouble() * 0.6
            val vx = -fx * back + fz * out
            val vy = (if (glides) 0.45 else 0.8) + rng.next().toDouble() * 0.45
            val vz = -fz * back - fx * out
            d.fl[k].start(x, y, z, vx, vy, vz, rng.next(), (if (glides) 0.25f else 0.55f) + rng.next() * 0.4f, rng.signed().toDouble() * 3.0)
            d.shape[k] = shape
            d.age[k] = 0.0f
            d.life[k] = life * (0.85f + rng.next() * 0.3f)
            d.landed[k] = -1.0f
            d.size[k] = size.getFloat() * (0.85f + rng.next() * 0.3f) * p.widthScale * near(p, f, x, y, z)
            d.alpha[k] = opacity.getFloat() / 100.0f * p.alpha
            d.light[k] = matLight
            val tx = rng.signed().toDouble()
            val ty = rng.signed().toDouble()
            val tz = rng.signed().toDouble()
            val tl = Math.sqrt(tx * tx + ty * ty + tz * tz) + 1.0E-9
            d.ax[k] = (tx / tl).toFloat()
            d.ay[k] = (ty / tl).toFloat()
            d.az[k] = (tz / tl).toFloat()
            d.rate[k] = if (glides) 0.0f else 5.0f + rng.next() * 5.0f
            d.glides[k] = glides
            d.far[k] = p.reduced
            d.settles[k] = settle.get()
            colorOf(d, k, rng.next(), p.speed)
            ++spawned
        }
    }

    private fun pick(r: Float): Paper.Shape {
        return when (shapes.get()) {
            Shapes.PLANES -> Paper.PLANE
            Shapes.CRANES -> Paper.CRANE
            Shapes.STARS -> Paper.STAR
            Shapes.CONFETTI -> Paper.CONFETTI
            Shapes.MIXED -> when {
                r < 0.3f -> Paper.PLANE
                r < 0.55f -> Paper.CRANE
                r < 0.8f -> Paper.STAR
                else -> Paper.CONFETTI
            }
        }
    }

    private fun colorOf(d: Pieces, k: Int, r: Float, speed: Float) {
        d.spot[k] = 0.0f
        if (tint != 0) {
            d.color[k] = tint or ALPHA_MASK
            return
        }
        when (paperColors.get()) {
            PaperColors.PASTEL -> {
                d.color[k] = Paper.PASTEL_SET[Math.min(Paper.PASTEL_SET.size - 1, (r * Paper.PASTEL_SET.size.toFloat()).toInt())]
                return
            }
            PaperColors.GRADIENT -> {
                d.color[k] = Paper.hueTurn(color.getColor(0.0f) or ALPHA_MASK, (spawned % 12).toFloat() / 12.0f * 0.4f - 0.2f, hsb)
                return
            }
            PaperColors.ONE -> Unit
        }
        d.color[k] = 0
        d.spot[k] = when (colorAlong.get()) {
            TrailStyleBase.ColorAlong.BY_AGE -> -1.0f
            TrailStyleBase.ColorAlong.BY_SPEED -> Easing.clamp01((speed - 4.3f) / 6.8999996f)
            else -> r
        }
    }

    private fun alphaOf(d: Pieces, i: Int, f: TrailFrame): Float {
        var a = d.alpha[i] * Easing.clamp01(d.age[i] / 0.08f)
        if (d.landed[i] >= 0.0f) {
            val since = d.age[i] - d.landed[i]
            a *= if (d.settles[i]) 1.0f - Easing.smoothstep(0.9f, 1.4f, since) else 1.0f - Easing.clamp01(since / 0.3f)
        } else {
            a *= 1.0f - Easing.smoothstep(d.life[i] - 0.5f, d.life[i], d.age[i])
        }
        val fl = d.fl[i]
        return a * f.nearFade(fl.x, fl.y, fl.z) * f.fog(fl.x, fl.y, fl.z)
    }

    private fun colorNow(d: Pieces, i: Int, f: TrailFrame): Int {
        var c = d.color[i]
        if (c == 0) {
            val pos = if (d.spot[i] < 0.0f) Easing.clamp01(d.age[i] / Math.max(0.1f, d.life[i])) else d.spot[i]
            c = color.getColor(pos, f.colorTime) or ALPHA_MASK
        }
        val fl = d.fl[i]
        c = lit(c, f, fl.x, fl.y, fl.z)
        return if (d.light[i] < 0.999f) ColorUtil.shade(c, d.light[i]) else c
    }

    private fun place(d: Pieces, i: Int, f: TrailFrame): Boolean {
        val fl = d.fl[i]
        val age = d.age[i]
        val fold = if (d.far[i]) 1.0 else Easing.smoothstep(0.0f, 0.3f, age).toDouble()
        val scale = d.size[i].toDouble() * (0.5 + 0.5 * Easing.outCubic(Easing.clamp01(age / 0.3f)).toDouble())
        val vl = Math.sqrt(fl.vx * fl.vx + fl.vy * fl.vy + fl.vz * fl.vz)
        if (d.glides[i] && !fl.landed && vl > 1.0E-6) {
            val fx0 = fl.vx / vl
            val fy0 = fl.vy / vl
            val fz0 = fl.vz / vl
            var rx = -fz0
            var rz = fx0
            var rl = Math.sqrt(rx * rx + rz * rz)
            if (rl < 1.0E-6) {
                rx = 1.0
                rz = 0.0
                rl = 1.0
            }
            rz /= rl
            val ux = -rz * fy0
            rx /= rl
            val uy = rz * fx0 - rx * fz0
            val uz = rx * fy0
            val bank = 0.45 * fl.rock()
            val cb = Math.cos(bank)
            val sb = Math.sin(bank)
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
            pose.scale = scale
            pose.fold = fold
            pose.flap = 0.0
        } else {
            fl.pose(pose, scale, fold)
            if (!fl.landed && d.rate[i] > 0.0f) {
                tumble(d.ax[i].toDouble(), d.ay[i].toDouble(), d.az[i].toDouble(), (d.rate[i] * age).toDouble())
            }
        }
        if (d.shape[i] == Paper.CRANE) {
            pose.flap = if (age < 0.45f) 0.9 * Math.sin(Math.PI * 2 * age.toDouble() / 0.45f.toDouble()) else if (fl.landed) 0.0 else 0.18f.toDouble()
        }
        pose.x -= f.viewX
        pose.y -= f.viewY
        pose.z -= f.viewZ
        return pose.scale > 1.0E-4
    }

    private fun tumble(kx: Double, ky: Double, kz: Double, ang: Double) {
        var c = Math.cos(ang)
        val sn = Math.sin(ang)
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

    override fun renderPiecesPass(f: TrailFrame, pass: FxPass) {
        val d = f.store(type) as Pieces?
        if (d == null || d.n == 0 || pass != FxPass.SOLID) {
            return
        }
        MeshBatch.begin(Material.CUSTOM, Finish.MATTE, 1.0f, 0.08f, -1, false, true)
        try {
            for (i in 0 until d.n) {
                val a = alphaOf(d, i, f)
                if (a <= 0.01f || !place(d, i, f)) continue
                Paper.facets(d.shape[i]!!, pose, (Math.round(255.0f * Easing.clamp01(a)) shl 24) or (colorNow(d, i, f) and 0xFFFFFF))
            }
        } finally {
            MeshBatch.end()
        }
        if (!paperTexture.get()) {
            return
        }
        RenderState.decal(true)
        try {
            for (i in 0 until d.n) {
                if (d.far[i]) continue
                val a = alphaOf(d, i, f) * 0.55f
                if (a <= 0.01f || !place(d, i, f)) continue
                Paper.fibers(d.shape[i]!!, pose, (Math.round(255.0f * Easing.clamp01(a)) shl 24) or (ColorUtil.shade(colorNow(d, i, f), 0.55f) and 0xFFFFFF))
            }
        } finally {
            RenderState.decal(false)
        }
    }

    override fun stateForTest(): String {
        val d = groundFrame?.store(type) as Pieces?
        var flying = 0
        var down = 0
        if (d != null) {
            for (i in 0 until d.n) {
                if (d.landed[i] >= 0.0f) {
                    ++down
                    continue
                }
                ++flying
            }
        }
        return String.format(Locale.ROOT, "%s, %s, %s, settle %s, texture %s; %d flying, %d down", shapes.get().displayName(), flight.get().displayName(), paperColors.get().displayName(), if (settle.get()) "on" else "off", if (paperTexture.get()) "on" else "off", flying, down)
    }

    enum class PaperColors(private val displayName: String, private val description: String) : Displayable {
        PASTEL("Pastel set", "Each piece a different pastel"),
        ONE("One color", "Every piece the Paper color (Color Along the Trail)"),
        GRADIENT("Gradient", "The Paper color, its hue turning piece by piece");

        override fun displayName(): String = displayName

        override fun description(): String = description
    }

    enum class Shapes(private val displayName: String, private val description: String) : Displayable {
        MIXED("Mixed", "Planes, cranes, stars and confetti"),
        PLANES("Planes", "Paper planes that glide and bank"),
        CRANES("Cranes", "Paper cranes that flap once and glide"),
        STARS("Stars", "Folded stars that tumble"),
        CONFETTI("Confetti", "Confetti squares that tumble");

        override fun displayName(): String = displayName

        override fun description(): String = description
    }

    enum class Flight(private val displayName: String, private val description: String) : Displayable {
        GLIDE("Glide", "Planes and cranes glide; stars and confetti tumble"),
        TUMBLE("Tumble", "Every piece tumbles down");

        override fun displayName(): String = displayName

        override fun description(): String = description
    }


    private class Pieces(val floor: Surface) : TrailStyleBase.Store {
        val fl = Array(160) { Paper.Flutter() }
        val shape = arrayOfNulls<Paper.Shape>(160)
        val age = FloatArray(160)
        val life = FloatArray(160)
        val landed = FloatArray(160)
        val size = FloatArray(160)
        val alpha = FloatArray(160)
        val light = FloatArray(160)
        val ax = FloatArray(160)
        val ay = FloatArray(160)
        val az = FloatArray(160)
        val rate = FloatArray(160)
        val spot = FloatArray(160)
        val color = IntArray(160)
        val glides = BooleanArray(160)
        val far = BooleanArray(160)
        val settles = BooleanArray(160)

        var n = 0
        var oldest = 0
        var wx = 0.0
        var wy = 0.0
        var wz = 0.0

        fun add(): Int {
            if (n < 160) {
                return n++
            }
            val i = oldest
            oldest = (oldest + 1) % 160
            return i
        }

        override fun update(dt: Float) {
            if (dt <= 0.0f) {
                return
            }
            var w = 0
            for (i in 0 until n) {
                age[i] += dt
                val f = fl[i]
                var left = dt
                while (left > 1.0E-6f) {
                    val step = Math.min(0.008333334f, left)
                    f.step(step.toDouble(), floor, 0.0, 0.0, 0.0, wx, wy, wz)
                    left -= step
                }
                if (f.landed && landed[i] < 0.0f) {
                    landed[i] = age[i]
                }
                val gone = if (landed[i] >= 0.0f) age[i] - landed[i] >= (if (settles[i]) 1.4f else 0.3f) else age[i] >= life[i]
                if (gone) continue
                if (w != i) {
                    copy(i, w)
                }
                ++w
            }
            n = w
            oldest = 0
        }

        private fun copy(a: Int, b: Int) {
            val t = fl[b]
            fl[b] = fl[a]
            fl[a] = t
            shape[b] = shape[a]
            age[b] = age[a]
            life[b] = life[a]
            landed[b] = landed[a]
            size[b] = size[a]
            alpha[b] = alpha[a]
            light[b] = light[a]
            ax[b] = ax[a]
            ay[b] = ay[a]
            az[b] = az[a]
            rate[b] = rate[a]
            spot[b] = spot[a]
            color[b] = color[a]
            glides[b] = glides[a]
            far[b] = far[a]
            settles[b] = settles[a]
        }

        override fun size(): Int {
            return n
        }

        override fun clear() {
            n = 0
            oldest = 0
        }
    }

    private companion object {
        const val ALPHA_MASK = -0x1000000
        const val MAX_PIECES = 160
        const val FOLD = 0.3f
        const val LIE = 0.9f
        const val FADE = 0.5f
        const val SNAP = 0.3f
        const val BEAT = 0.45f
        const val GLIDE_FLAP = 0.18f
        const val RIM = 0.08f
        const val PER_BLOCK = 1.5
        val TMP = DoubleArray(3)

        private fun rotate(v: DoubleArray, kx: Double, ky: Double, kz: Double, c: Double, s: Double) {
            val x = v[0]
            val y = v[1]
            val z = v[2]
            val dt = kx * x + ky * y + kz * z
            v[0] = x * c + (ky * z - kz * y) * s + kx * dt * (1.0 - c)
            v[1] = y * c + (kz * x - kx * z) * s + ky * dt * (1.0 - c)
            v[2] = z * c + (kx * y - ky * x) * s + kz * dt * (1.0 - c)
        }
    }
}
