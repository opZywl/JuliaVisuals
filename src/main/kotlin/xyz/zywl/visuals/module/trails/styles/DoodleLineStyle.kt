/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.trails.styles

import java.util.Locale
import net.minecraft.client.Minecraft
import xyz.zywl.visuals.fx.Rng
import xyz.zywl.visuals.fx.kit.Sketch
import xyz.zywl.visuals.fx.look.NearCamera
import xyz.zywl.visuals.fx.pass.FxPass
import xyz.zywl.visuals.fx.trail.GroundCache
import xyz.zywl.visuals.fx.trail.TrailAnchor
import xyz.zywl.visuals.fx.trail.TrailShape
import xyz.zywl.visuals.module.trails.PlayerTrail
import xyz.zywl.visuals.module.trails.TrailFrame
import xyz.zywl.visuals.module.trails.TrailStyle
import xyz.zywl.visuals.module.trails.TrailStyleBase
import xyz.zywl.visuals.module.trails.TrailsModule
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.render.Vfx
import xyz.zywl.visuals.render.stroke.Strokes
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.Displayable
import xyz.zywl.visuals.setting.ModeSetting
import xyz.zywl.visuals.setting.SliderSetting

class DoodleLineStyle(module: TrailsModule) : TrailStyleBase(
    module, TrailStyle.DOODLE_LINE,
    spec().color("Lines", Sketch.Tool.PENCIL.color()).signature(-13668371).size(0.03, 0.2, 0.09, 0.005).taper(30.0).length(1.4).anchor(TrailAnchor.WAIST, false),
) {
    @JvmField val highlights: ColorSetting
    @JvmField val orientation: ModeSetting<Orientation>
    @JvmField val tool: ModeSetting<Sketch.Tool>
    @JvmField val doodles: ModeSetting<Doodles>
    @JvmField val doodleSpacing: SliderSetting
    @JvmField val wobble: SliderSetting
    @JvmField val boil: SliderSetting
    private val style = Strokes.Style()
    private val plane = Sketch.Plane()
    private val ground = GroundCache()
    private var lastTool: Sketch.Tool
    private var drawnPoints = 0
    private var drawnDoodles = 0
    private var lastSeed = 0
    private var counting = false

    init {
        highlights = signatureColor("highlightsColor", "Highlights", "The doodles along the line.", -14020, -37986)
        doesNotApply(glow)
        orientation = setting(ModeSetting("doodle_line.orientation", "Orientation", "Facing you, or drawn on the ground like chalk on pavement.", Orientation::class.java, Orientation.FACING).style(ModeSetting.Style.CHIPS))
        tool = setting(ModeSetting("doodle_line.tool", "Tool", "Pencil, marker or chalk. With Lines Static and still the tool's color, switching the tool switches the color too.", Sketch.Tool::class.java, Sketch.Tool.PENCIL).style(ModeSetting.Style.CHIPS))
        doodles = setting(ModeSetting("doodle_line.doodles", "Doodles", "What is drawn along the line every few blocks.", Doodles::class.java, Doodles.MIXED).style(ModeSetting.Style.CHIPS))
        doodleSpacing = setting(SliderSetting("doodle_line.doodleSpacing", "Doodle Spacing", "How far apart the doodles are.", 1.0, 6.0, 3.0, 0.5).unit(" blocks"))
        wobble = setting(SliderSetting("doodle_line.wobble", "Wobble", "How shaky the hand is.", 0.0, 100.0, 50.0, 1.0).unit("%"))
        boil = setting(SliderSetting("doodle_line.boil", "Boil", "How many times a second the line is redrawn with a new wobble.", 0.0, 12.0, 8.0, 1.0).unit("/s"))
        lastTool = tool.get()
        tool.addListener {
            val now = tool.get()
            val before = lastTool
            lastTool = now
            Sketch.followTool(color, before, now)
        }
    }

    protected override fun addLookTargets(out: MutableList<SliderSetting>) {
        out.add(wobble)
    }

    override fun passes(): Int {
        return FxPass.TRANSLUCENT.bit()
    }

    override fun renderPass(p: PlayerTrail, f: TrailFrame, pass: FxPass) {
        counting = p.self && !p.ghost && !f.preview
        if (counting) {
            drawnDoodles = 0
            drawnPoints = 0
        }
        val s = p.shape
        if (s == null || s.runs == 0) {
            return
        }
        val pencil = tool.get() == Sketch.Tool.PENCIL
        val mine = pencil && p.self && !f.preview && Minecraft.getMinecraft().gameSettings.thirdPersonView == 0
        val head = traveledAtHead(p)
        val seed = if (p.reduced || boil.getFloat() <= 0.0f) 0 else Math.floor(f.now * boil.getFloat().toDouble()).toInt()
        if (counting) {
            lastSeed = seed
        }
        for (k in 0 until s.runs) {
            line(p, f, k, head, seed, pencil, mine)
        }
        if (!p.reduced && doodles.get() != Doodles.NONE) {
            doodlesAlong(p, f, head, seed, mine)
        }
    }

    private fun line(p: PlayerTrail, f: TrailFrame, k: Int, head: Double, seed: Int, pencil: Boolean, mine: Boolean) {
        val filled = fill(p, f, k, size.getFloat(), 0.0f, 0.0f)
        if (filled < 2) {
            return
        }
        val n = Math.min(filled, STROKE_CAP)
        val s = p.shape!!
        val from = s.runStart[k]
        val total = Math.max(0.001f, s.length)
        val grounded = !p.isShot && orientation.get() == Orientation.GROUND
        var last: Double = Double.NaN
        for (j in 0 until n) {
            val i = filled - 1 - j
            val x = Vfx.X[i]
            var y: Double = Vfx.Y[i]
            val z = Vfx.Z[i]
            if (grounded) {
                val wx = x + f.viewX
                val feet = y + f.viewY - 0.06
                val wz = z + f.viewZ
                var g: Double = ground.surface(f.world, wx, feet, wz, 1.6, 3.0)
                if (g.isNaN()) {
                    g = if (last.isNaN()) feet else last
                }
                last = g
                y = g - f.viewY + 0.01
            }
            Strokes.X[j] = x
            Strokes.Y[j] = y
            Strokes.Z[j] = z
            AT[j] = head - s.along[from + i].toDouble()
            val u = Math.min(1.0f, s.along[from + i] / total)
            var a: Float = POINT_ALPHA[i] * (1.0f - Easing.smoothstep(ERASE_FROM, 1.0f, u))
            if (mine) {
                a = NearCamera.dark(Vfx.camera(), x, y, z, a)
            }
            val near = near(p, f, x + f.viewX, y + f.viewY, z + f.viewZ)
            a *= near * near
            Strokes.A[j] = a
            Strokes.PC[j] = Vfx.C[i] or ALPHA_MASK
        }
        val amount = wobble.getFloat().toDouble() / 100.0 * WOBBLE
        val nx = if (grounded) 0.0 else f.cam.forwardX
        val ny = if (grounded) 1.0 else f.cam.forwardY
        val nz = if (grounded) 0.0 else f.cam.forwardZ
        System.arraycopy(Strokes.X, 0, BASE_X, 0, n)
        System.arraycopy(Strokes.Y, 0, BASE_Y, 0, n)
        System.arraycopy(Strokes.Z, 0, BASE_Z, 0, n)
        Strokes.wobbleAt(n, amount, seed * 2, nx, ny, nz, AT)
        val tl = tool.get()
        style.reset()
        style.tool = tl.stroke()
        style.color = -1
        style.pointColor = true
        style.pointAlpha = true
        style.width = (size.getFloat() * p.widthScale).toDouble()
        style.heavyStart = 0.3f
        style.thinEnd = if (taper == null) 0.3f else taper.getFloat() / 100.0f
        style.flat = grounded
        style.normalX = 0.0
        style.normalY = 1.0
        style.normalZ = 0.0
        style.tile = 0.5
        style.light = matLight
        if (pencil && night > 0.01f) {
            style.pointColor = false
            style.color = NIGHT
            style.alpha = 0.16f * night
            style.width *= 2.2
            Strokes.draw(n, style)
            style.pointColor = true
            style.color = -1
            style.alpha = 1.0f
            style.width = (size.getFloat() * p.widthScale).toDouble()
        }
        Strokes.draw(n, style)
        System.arraycopy(BASE_X, 0, Strokes.X, 0, n)
        System.arraycopy(BASE_Y, 0, Strokes.Y, 0, n)
        System.arraycopy(BASE_Z, 0, Strokes.Z, 0, n)
        Strokes.wobbleAt(n, amount, seed * 2 + 1, nx, ny, nz, AT)
        style.alpha = 0.6f
        style.width = size.getFloat().toDouble() * 0.8 * p.widthScale.toDouble()
        Strokes.draw(n, style)
        if (counting) {
            drawnPoints += n
        }
        smear(p, f, n, grounded, total, s, from, filled)
    }

    private fun smear(p: PlayerTrail, f: TrailFrame, n: Int, grounded: Boolean, total: Float, s: TrailShape, from: Int, filled: Int) {
        val want = 0.9f * total
        var j: Int = -1
        for (q in 0 until n) {
            if (!(s.along[from + filled - 1 - q] >= want)) continue
            j = q
            break
        }
        if (j < 1 || j >= n - 1) {
            return
        }
        var tx = Strokes.X[j + 1] - Strokes.X[j - 1]
        var ty = Strokes.Y[j + 1] - Strokes.Y[j - 1]
        var tz = Strokes.Z[j + 1] - Strokes.Z[j - 1]
        val tl = Math.sqrt(tx * tx + ty * ty + tz * tz)
        if (tl < 1e-6) {
            return
        }
        val nz = if (grounded) 0.0 else f.cam.forwardZ
        val ny = if (grounded) 1.0 else f.cam.forwardY
        ty /= tl
        tz /= tl
        val ux = ty * nz - tz * ny
        val nx = if (grounded) 0.0 else f.cam.forwardX
        tx /= tl
        val uy = tz * nx - tx * nz
        val uz = tx * ny - ty * nx
        val ul = Math.sqrt(ux * ux + uy * uy + uz * uz)
        if (ul < 1e-6) {
            return
        }
        plane.ox = Strokes.X[j]
        plane.oy = Strokes.Y[j]
        plane.oz = Strokes.Z[j]
        plane.rx = tx
        plane.ry = ty
        plane.rz = tz
        plane.ux = ux / ul
        plane.uy = uy / ul
        plane.uz = uz / ul
        val a = Strokes.A[Math.max(0, j - 2)]
        val lines = Strokes.PC[j]
        val w = (size.getFloat() * p.widthScale).toDouble()
        val m = Sketch.smear(plane, 0.0, w * 2.2, w * 1.2)
        style.reset()
        style.tool = Strokes.Tool.CHALK
        style.color = Sketch.smearColor(lines)
        style.width = w * 2.6
        style.alpha = 0.35f * Math.min(1.0f, a * 2.0f + 0.3f) * p.alpha
        style.light = matLight
        style.flat = grounded
        style.normalX = 0.0
        style.normalY = 1.0
        style.normalZ = 0.0
        Strokes.draw(m, style)
    }

    private fun doodlesAlong(p: PlayerTrail, f: TrailFrame, head: Double, seed: Int, mine: Boolean) {
        val s = p.shape!!
        val total = Math.max(0.001f, s.length)
        val gap = doodleSpacing.getFloat().toDouble()
        val grounded = !p.isShot && orientation.get() == Orientation.GROUND
        val tail = head - s.length.toDouble()
        val q0 = Math.floor(tail / gap).toLong()
        val q1 = Math.floor(head / gap).toLong()
        val high = slotColor(highlights, 0.5f, f.colorTime) or ALPHA_MASK
        val tl = tool.get()
        val amount = wobble.getFloat().toDouble() / 100.0 * 0.03
        for (q in q0..q1) {
            val qi = q.toInt()
            val at = (q.toDouble() + 0.4 * (Rng.hash(qi, 3).toDouble() - 0.5)) * gap
            val along = head - at
            if (along < 0.25 || along > total.toDouble() || !pointAt(s, along)) continue
            val u = (along / total.toDouble()).toFloat()
            val erase = Easing.smoothstep(0.75f, 0.97f, u)
            var a = (1.0f - erase) * p.alpha * opacity.getFloat() / 100.0f * fade(PA_AGE / Math.max(0.05f, p.maxAge)) * f.nearFade(PX, PY, PZ) * f.fog(PX, PY, PZ)
            if (a <= 0.01f) continue
            val drawOn = Easing.outCubic(Easing.clamp01(PA_AGE / 0.35f))
            if (drawOn <= 0.01f) continue
            val side = if ((qi and 1) == 0) 1.0 else -1.0
            val near = near(p, f, PX, PY, PZ)
            val r = DOODLE * (0.85 + 0.3 * Rng.hash(qi, 5).toDouble()) * Math.sqrt(size.getFloat().toDouble() / 0.09) * near
            val x = PX - f.viewX
            var y: Double = PY - f.viewY
            val z = PZ - f.viewZ
            if (grounded) {
                val g = ground.surface(f.world, PX, PY - 0.06, PZ, 1.6, 3.0)
                y = (if (g.isNaN()) PY - 0.06 else g) - f.viewY + 0.012
                val sx = -PTZ
                val sz = PTX
                plane.ox = x + sx * side * (r + 0.15)
                plane.oy = y
                plane.oz = z + sz * side * (r + 0.15)
                plane.rx = PTX
                plane.ry = 0.0
                plane.rz = PTZ
                plane.ux = sx
                plane.uy = 0.0
                plane.uz = sz
            } else {
                plane.ox = x + f.cam.upX * side * (r + 0.12)
                plane.oy = y + f.cam.upY * side * (r + 0.12)
                plane.oz = z + f.cam.upZ * side * (r + 0.12)
                plane.rx = f.cam.rightX
                plane.ry = f.cam.rightY
                plane.rz = f.cam.rightZ
                plane.ux = f.cam.upX
                plane.uy = f.cam.upY
                plane.uz = f.cam.upZ
            }
            if (mine) {
                a = NearCamera.dark(Vfx.camera(), plane.ox, plane.oy, plane.oz, a)
            }
            val n = when (kind(qi)) {
                Doodles.STARS -> Sketch.star(plane, 0.0, 0.0, r)
                Doodles.SPIRALS -> Sketch.swirl(plane, 0.0, 0.0, r, 2.2, if ((qi and 2) == 0) 1 else -1, Rng.hash(qi, 7).toDouble() * Math.PI * 2.0)
                Doodles.LOOPS -> Sketch.loops(plane, 0.0, 0.0, r * 2.4, r * 0.9, 3)
                else -> Sketch.heart(plane, 0.0, 0.0, r)
            }
            val nrm = NORMAL
            plane.normal(nrm)
            Strokes.wobble(n, amount, seed * 31 + qi, nrm[0], nrm[1], nrm[2])
            style.reset()
            style.tool = tl.stroke()
            style.color = high
            style.width = size.getFloat().toDouble() * 0.9 * p.widthScale.toDouble() * near
            style.alpha = a
            style.progress = drawOn
            style.heavyStart = 0.2f
            style.thinEnd = 0.3f
            style.tile = 0.5
            style.light = matLight
            style.flat = grounded
            style.normalX = 0.0
            style.normalY = 1.0
            style.normalZ = 0.0
            Strokes.draw(n, style)
            if (!counting) continue
            ++drawnDoodles
        }
    }

    private fun kind(qi: Int): Doodles {
        val d = doodles.get()
        if (d != Doodles.MIXED) {
            return d
        }
        val k = (qi + (Rng.hash(qi, 11) * 2.0f).toInt()) and 3
        return when (k) {
            0 -> Doodles.STARS
            1 -> Doodles.SPIRALS
            2 -> Doodles.LOOPS
            else -> Doodles.HEARTS
        }
    }

    override fun stateForTest(): String {
        return String.format(Locale.ROOT, "%s, %s, %s every %.1f blocks, wobble %.0f%%, boil %.0f/s (seed %d); drawn: %d point(s), %d doodle(s)", orientation.get().displayName(), tool.get().displayName(), doodles.get().displayName(), doodleSpacing.getFloat(), wobble.getFloat(), boil.getFloat(), lastSeed, drawnPoints, drawnDoodles)
    }

    enum class Orientation(private val label: String, private val help: String) : Displayable {
        FACING("Facing camera", "The line faces you"),
        GROUND("On the ground", "Drawn on the ground, like chalk on pavement");

        override fun displayName(): String = label

        override fun description(): String = help
    }

    enum class Doodles(private val label: String, private val help: String) : Displayable {
        MIXED("Mixed", "Stars, spirals, loops and hearts"),
        STARS("Stars", "Five-pointed stars"),
        SPIRALS("Spirals", "Little spirals"),
        LOOPS("Loops", "A row of cursive loops"),
        HEARTS("Hearts", "Little hearts"),
        NONE("None", "Just the line");

        override fun displayName(): String = label

        override fun description(): String = help
    }

    private companion object {
        val BASE_X = DoubleArray(STROKE_CAP)
        val BASE_Y = DoubleArray(STROKE_CAP)
        val BASE_Z = DoubleArray(STROKE_CAP)
        val AT = DoubleArray(STROKE_CAP)
        val NORMAL = DoubleArray(3)
        var PX = 0.0
        var PY = 0.0
        var PZ = 0.0
        var PTX = 0.0
        var PTZ = 0.0
        var PA_AGE = 0.0f

        const val STROKE_CAP = 512
        const val WOBBLE = 0.1
        const val DOODLE = 0.4
        const val ERASE_FROM = 0.8f
        const val NIGHT = -1512203
        const val ALPHA_MASK = -0x1000000

        private fun pointAt(s: TrailShape, along: Double): Boolean {
            for (k in s.runs - 1 downTo 0) {
                val b = s.runEnd[k]
                val a = s.runStart[k]
                if (b - a < 2 || along < s.along[b - 1].toDouble() || along > s.along[a].toDouble()) continue
                for (i in b - 1 downTo a + 1) {
                    val a0 = s.along[i].toDouble()
                    val a1 = s.along[i - 1].toDouble()
                    if (!(along >= a0) || !(along <= a1)) continue
                    val t = if (a1 - a0 < 1e-9) 0.0 else (along - a0) / (a1 - a0)
                    PX = s.x[i] + (s.x[i - 1] - s.x[i]) * t
                    PY = s.y[i] + (s.y[i - 1] - s.y[i]) * t
                    PZ = s.z[i] + (s.z[i - 1] - s.z[i]) * t
                    val tx = s.x[i] - s.x[i - 1]
                    val tz = s.z[i] - s.z[i - 1]
                    val tl = Math.sqrt(tx * tx + tz * tz)
                    PTX = if (tl < 1e-6) 1.0 else tx / tl
                    PTZ = if (tl < 1e-6) 0.0 else tz / tl
                    PA_AGE = s.age[i] + (s.age[i - 1] - s.age[i]) * t.toFloat()
                    return true
                }
            }
            return false
        }
    }
}
