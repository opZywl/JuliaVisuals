/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.kill.styles

import java.util.Locale
import xyz.zywl.visuals.fx.FxFrame
import xyz.zywl.visuals.fx.kit.Sketch
import xyz.zywl.visuals.fx.look.NearCamera
import xyz.zywl.visuals.fx.pass.FxPass
import xyz.zywl.visuals.module.kill.KillEffectsModule
import xyz.zywl.visuals.module.kill.KillFx
import xyz.zywl.visuals.module.kill.KillStyle
import xyz.zywl.visuals.module.kill.KillStyleBase
import xyz.zywl.visuals.render.Camera
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.render.RenderState
import xyz.zywl.visuals.render.Textures
import xyz.zywl.visuals.render.Vfx
import xyz.zywl.visuals.render.look.BodyLook
import xyz.zywl.visuals.render.look.EraseShader
import xyz.zywl.visuals.render.stroke.Strokes
import xyz.zywl.visuals.setting.BooleanSetting
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.Displayable
import xyz.zywl.visuals.setting.ModeSetting
import xyz.zywl.visuals.setting.SliderSetting

class ErasedStyle(module: KillEffectsModule) : KillStyleBase(
    module,
    KillStyle.ERASED,
    ColorSetting("erased.color", "Lines", "The sketch's lines and hatching (follows the Tool).", ColorSetting.Mode.STATIC, -12961222, -13668371, 1.0),
) {
    @JvmField val highlights: ColorSetting
    @JvmField val eraserColor: ColorSetting
    @JvmField val tool: ModeSetting<Sketch.Tool>
    @JvmField val hatching: BooleanSetting
    @JvmField val eraser: ModeSetting<Eraser>
    @JvmField val boil: SliderSetting
    @JvmField val crumbs: BooleanSetting
    private val style = Strokes.Style()
    private val plane = Sketch.Plane()
    private var lastTool: Sketch.Tool
    private val qx = DoubleArray(4)
    private val qy = DoubleArray(4)
    private val qz = DoubleArray(4)

    init {
        signature(color, -12961222)
        highlights = setting(ColorSetting("erased.highlights", "Highlights", "A crit's X and the eraser's shine.", ColorSetting.Mode.STATIC, -14020, -1, 1.0).secondary())
        signature(highlights, -14020)
        eraserColor = setting(ColorSetting("erased.eraser", "Eraser", "The eraser and its crumbs.", ColorSetting.Mode.STATIC, -743752, -10528, 1.0).secondary())
        signature(eraserColor, -743752)
        tool = setting(ModeSetting("erased.tool", "Tool", "What the sketch is drawn with (its line color comes along).", Sketch.Tool::class.java, Sketch.Tool.PENCIL).style(ModeSetting.Style.CHIPS))
        lastTool = tool.get()
        tool.addListener {
            val now = tool.get()
            val before = lastTool
            lastTool = now
            Sketch.followTool(color, before, now)
        }
        hatching = setting(BooleanSetting("erased.hatching", "Hatching", "Cross-hatching where the body is in shadow.", true))
        eraser = setting(ModeSetting("erased.eraserStyle", "Eraser", "A doodled pink eraser wipes it out, or only its smudges.", Eraser::class.java, Eraser.DOODLED).style(ModeSetting.Style.CHIPS))
        boil = setting(SliderSetting("erased.boil", "Boil", "How often the lines jitter (per second).", 0.0, 12.0, 10.0, 1.0))
        crumbs = setting(BooleanSetting("erased.crumbs", "Crumbs", "Eraser crumbs fall and fade.", true))
    }

    override fun seconds(fx: KillFx): Float {
        return END
    }

    override fun passes(fx: KillFx): Int {
        return FxPass.SOLID.bit() or FxPass.TRANSLUCENT.bit() or (if (fx.night > 0.01f && tool.get() == Sketch.Tool.PENCIL) FxPass.GLOW.bit() else 0)
    }

    override fun start(fx: KillFx) {
        fx.data = State()
    }

    private fun aim(fx: KillFx, s: State, cam: Camera) {
        s.aimed = true
        val b = fx.rest[1]
        s.ox = b.x
        s.oy = b.y
        s.oz = b.z
        var rx = cam.rightX
        var rz = cam.rightZ
        var rl = Math.sqrt(rx * rx + rz * rz)
        if (rl < 1e-4) {
            rx = 1.0
            rz = 0.0
            rl = 1.0
        }
        s.rx = rx / rl
        s.ry = 0.0
        s.rz = rz / rl
        s.ux = 0.0
        s.uy = 1.0
        s.uz = 0.0
        var sx = fx.ctx.swipeX * s.rx + fx.ctx.swipeZ * s.rz
        var sy = fx.ctx.swipeY
        var sl = Math.sqrt(sx * sx + sy * sy)
        if (sl < 0.001) {
            sx = 1.0
            sy = 0.0
            sl = 1.0
        }
        sx /= sl
        sy /= sl
        if (sx < 0.0) {
            sx = -sx
            sy = -sy
        }
        val lean = Math.max(-0.42, Math.min(0.42, Math.atan2(sy, sx)))
        val leftward = fx.ctx.swipeX * s.rx + fx.ctx.swipeZ * s.rz < 0.0
        val size = fx.size.toDouble()
        for (i in 0 until 3) {
            val l = if (i == 0) lean else if (i == 1) -lean * 0.6 - 0.12 else lean * 0.5 + 0.1
            val fromLeft = (i % 2 == 0) != leftward
            val dx = Math.cos(l) * ACROSS * size
            val dy = Math.sin(l) * ACROSS * size
            val my = ROW[i] * size
            val o = i * 4
            s.seg[o] = (if (fromLeft) -dx else dx).toFloat()
            s.seg[o + 1] = (my + (if (fromLeft) -dy else dy)).toFloat()
            s.seg[o + 2] = (if (fromLeft) dx else -dx).toFloat()
            s.seg[o + 3] = (my + (if (fromLeft) dy else -dy)).toFloat()
            s.radius[i] = (BAND * size).toFloat()
        }
    }

    override fun renderPass(fx: KillFx, f: FxFrame, pass: FxPass) {
        val s = fx.data as State?
        if (s == null) {
            return
        }
        val cam = Vfx.camera()
        if (!s.aimed) {
            aim(fx, s, cam)
        }
        if (pass == FxPass.SOLID) {
            body(fx, f, s)
        } else if (pass == FxPass.TRANSLUCENT) {
            plane.ox = f.rx(s.ox) - cam.forwardX * 0.42
            plane.oy = f.ry(s.oy) - cam.forwardY * 0.42
            plane.oz = f.rz(s.oz) - cam.forwardZ * 0.42
            plane.rx = s.rx
            plane.ry = s.ry
            plane.rz = s.rz
            plane.ux = s.ux
            plane.uy = s.uy
            plane.uz = s.uz
            if (fx.crit) {
                cross(fx, cam)
            }
            eraser(fx, s, cam)
            crumbs(fx, f, s)
        } else {
            night(fx, f)
        }
    }

    private fun body(fx: KillFx, f: FxFrame, s: State) {
        if (fx.t >= 1.45f) {
            return
        }
        val look = fx.look
        look.outlineColor = color.getColor(0.5f) or -0x1000000
        look.outlineWidth = 2.0f
        look.outlineBoil = if (boil.getInt() > 0) 1.0f else 0.0f
        look.outlineBoilRate = boil.getInt().toFloat()
        look.hatching = if (hatching.get()) 1.0f else 0.0f
        look.worldLight = fx.light
        look.dissolve = -1.0f
        if (fx.t < SWEPT) {
            look.kind = BodyLook.SKIN
            look.sweepTo = BodyLook.SKETCH
            look.sweep = Easing.inOutCubic(fx.t / SWEPT)
            look.sweepMode = 1
            look.sweepOX = fx.ctx.feetX
            look.sweepOY = fx.ctx.feetY
            look.sweepOZ = fx.ctx.feetZ
            look.sweepSpan = 1.95f
            look.sweepEdgeColor = -461072
        } else {
            look.kind = BodyLook.SKETCH
            look.sweepTo = null
        }
        var any = false
        for (i in 0 until 3) {
            s.done[i] = stroke(fx, i)
            any = any or (s.done[i] > 0.0f)
        }
        if (any) {
            look.eraseStrokes = 3
            look.eraseOX = s.ox
            look.eraseOY = s.oy
            look.eraseOZ = s.oz
            look.eraseRX = s.rx
            look.eraseRY = s.ry
            look.eraseRZ = s.rz
            look.eraseUX = s.ux
            look.eraseUY = s.uy
            look.eraseUZ = s.uz
            System.arraycopy(s.seg, 0, look.eraseSeg, 0, 12)
            System.arraycopy(s.radius, 0, look.eraseRadius, 0, 3)
            System.arraycopy(s.done, 0, look.eraseDone, 0, 3)
        } else {
            look.eraseStrokes = 0
        }
        fx.drawBody(f)
        look.eraseStrokes = 0
        RenderState.translucent(true)
    }

    private fun cross(fx: KillFx, cam: Camera) {
        val drawn = fx.phase(X_FROM, X_TO)
        val gone = Easing.smoothstep(0.0f, 1.0f, stroke(fx, 1))
        if (drawn <= 0.0f || gone >= 1.0f) {
            return
        }
        val h = 0.85 * fx.size.toDouble()
        val w = 0.45 * fx.size.toDouble()
        for (k in 0 until 2) {
            val n = 14
            for (i in 0 until n) {
                val t = i.toDouble() / (n.toDouble() - 1.0)
                val u = if (k == 0) -w + 2.0 * w * t else w - 2.0 * w * t
                val v = h * 0.75 - 1.6 * h * t
                plane.at(i, u, v)
                Strokes.A[i] = NearCamera.dark(cam, Strokes.X[i], Strokes.Y[i], Strokes.Z[i], 1.0f)
            }
            Strokes.wobble(n, 0.03 * fx.size.toDouble(), fx.seed + k * 7 + (fx.t * boil.getInt().toFloat()).toInt(), cam.forwardX, cam.forwardY, cam.forwardZ)
            draw(n, highlights.getColor(0.5f), Sketch.Tool.MARKER, 0.06 * fx.size.toDouble(), fx.alpha() * (1.0f - gone), Easing.clamp01(drawn * 2.0f - k.toFloat()), fx.light)
        }
    }

    private fun eraser(fx: KillFx, s: State, cam: Camera) {
        val pink = eraserColor.getColor(0.5f)
        val alpha = fx.alpha()
        for (i in 0 until 3) {
            val k = stroke(fx, i)
            if (k <= 0.0f) continue
            val o = i * 4
            val ax = s.seg[o].toDouble()
            val ay = s.seg[o + 1].toDouble()
            val bx = s.seg[o + 2].toDouble()
            val by = s.seg[o + 3].toDouble()
            val fade = 1.0f - Easing.smoothstep(0.0f, 0.45f, fx.t - (BOILED + (i + 1) * STROKE))
            val n = 10
            for (j in 0 until n) {
                val t = (k * j.toFloat()).toDouble() / (n.toDouble() - 1.0)
                plane.at(j, ax + (bx - ax) * t, ay + (by - ay) * t + Math.sin(t * 19.0 + i.toDouble()) * 0.03 * fx.size.toDouble())
            }
            draw(n, Sketch.smearColor(color.getColor(0.5f)), Sketch.Tool.CHALK, s.radius[i].toDouble() * 1.4, alpha * 0.28f * fade, 1.0f, fx.light)
            if (eraser.get() != Eraser.DOODLED || k >= 1.0f) continue
            val fx0 = ax + (bx - ax) * k.toDouble()
            val fy0 = ay + (by - ay) * k.toDouble() + Math.sin(fx.t.toDouble() * 60.0) * 0.02 * fx.size.toDouble()
            var dx = bx - ax
            var dy = by - ay
            val dl = Math.sqrt(dx * dx + dy * dy)
            val hw = 0.34 * fx.size.toDouble()
            val hh = s.radius[i].toDouble() * 0.72
            dx /= dl
            dy /= dl
            quad(fx0, fy0, dx, dy, hw, hh, pink, alpha)
            quad(fx0 - dx * hw * 0.45, fy0 - dy * hw * 0.45, dx, dy, hw * 0.55, hh * 1.06, -11567144, alpha)
            val corners = 9
            for (j in 0 until corners) {
                val c = j % 4
                val cu = (if (c == 0 || c == 3) -1.0 else 1.0) * hw
                val cv = (if (c < 2) -1.0 else 1.0) * hh
                plane.at(j, fx0 + dx * cu - dy * cv, fy0 + dy * cu + dx * cv)
            }
            Strokes.wobble(corners, 0.012 * fx.size.toDouble(), fx.seed + i, cam.forwardX, cam.forwardY, cam.forwardZ)
            draw(corners, color.getColor(0.5f), Sketch.Tool.PENCIL, 0.035 * fx.size.toDouble(), alpha, 1.0f, fx.light)
            plane.at(0, fx0 - dx * hw * 0.1 - dy * hh * 0.5, fy0 - dy * hw * 0.1 + dx * hh * 0.5)
            plane.at(1, fx0 + dx * hw * 0.8 - dy * hh * 0.5, fy0 + dy * hw * 0.8 + dx * hh * 0.5)
            draw(2, highlights.getColor(0.5f), Sketch.Tool.MARKER, 0.02 * fx.size.toDouble(), alpha * 0.8f, 1.0f, fx.light)
        }
    }

    private fun quad(u: Double, v: Double, dx: Double, dy: Double, hw: Double, hh: Double, col: Int, alpha: Float) {
        for (c in 0 until 4) {
            val pu = QU[c] * hw
            val pv = QV[c] * hh
            val uu = u + dx * pu - dy * pv
            val vv = v + dy * pu + dx * pv
            qx[c] = plane.ox + plane.rx * uu + plane.ux * vv
            qy[c] = plane.oy + plane.ry * uu + plane.uy * vv
            qz[c] = plane.oz + plane.rz * uu + plane.uz * vv
        }
        val cc = ColorUtil.mulAlpha(col, alpha)
        Vfx.quadUV(Textures.WHITE, qx[0], qy[0], qz[0], 0.5, 0.5, cc, qx[1], qy[1], qz[1], 0.5, 0.5, cc, qx[2], qy[2], qz[2], 0.5, 0.5, cc, qx[3], qy[3], qz[3], 0.5, 0.5, cc)
    }

    private fun crumbs(fx: KillFx, f: FxFrame, s: State) {
        if (!crumbs.get()) {
            return
        }
        val t = fx.t
        val dt = Math.max(0.0, Math.min(0.1, (t - s.lastT).toDouble()))
        s.lastT = t
        val total = if (fx.lod) MAX_CRUMBS / 2 else MAX_CRUMBS
        for (i in 0 until 3) {
            val k = stroke(fx, i)
            val want = Math.round(k * total.toFloat() / 3.0f) + i * total / 3
            if (k <= 0.0f) continue
            val o = i * 4
            while (s.spawned < Math.min(total, want) && k < 1.0f) {
                val c = s.spawned
                ++s.spawned
                val u = s.seg[o] + (s.seg[o + 2] - s.seg[o]) * k
                val v = s.seg[o + 1] + (s.seg[o + 3] - s.seg[o + 1]) * k
                s.cx[c] = s.ox + s.rx * u
                s.cy[c] = s.oy + (v.toDouble() - 0.08 * fx.size.toDouble())
                s.cz[c] = s.oz + s.rz * u
                s.vx[c] = s.rx * (hash(fx.seed, c * 3 + 1) - 0.5) * 1.2
                s.vy[c] = 0.4 + 0.8 * hash(fx.seed, c * 3 + 2)
                s.vz[c] = s.rz * (hash(fx.seed, c * 3 + 1) - 0.5) * 1.2
                s.born[c] = t
                s.crumbs = Math.max(s.crumbs, c + 1)
            }
        }
        val pink = ColorUtil.lerp(eraserColor.getColor(0.5f), -6645094, 0.35f)
        val groundKeep = Math.pow(0.5, dt * 60.0)
        for (c in 0 until s.crumbs) {
            s.vy[c] = s.vy[c] - 7.0 * dt
            s.cx[c] = s.cx[c] + s.vx[c] * dt
            s.cy[c] = s.cy[c] + s.vy[c] * dt
            s.cz[c] = s.cz[c] + s.vz[c] * dt
            if (s.cy[c] < fx.ctx.groundY + 0.02) {
                s.cy[c] = fx.ctx.groundY + 0.02
                s.vy[c] = 0.0
                s.vx[c] = s.vx[c] * groundKeep
                s.vz[c] = s.vz[c] * groundKeep
            }
            val age = t - s.born[c]
            val a = fx.alpha() * (1.0f - Easing.smoothstep(0.35f, 0.8f, age)) * (1.0f - fx.phase(1.65f, END))
            if (a <= 0.01f) continue
            val r = 0.03 * fx.size.toDouble()
            val spin = age.toDouble() * 9.0 + c.toDouble()
            for (j in 0 until 4) {
                val a2 = spin + j.toDouble() * 2.1
                Strokes.X[j] = f.rx(s.cx[c]) + Math.cos(a2) * r * s.rx
                Strokes.Y[j] = f.ry(s.cy[c]) + Math.sin(a2) * r
                Strokes.Z[j] = f.rz(s.cz[c]) + Math.cos(a2) * r * s.rz
            }
            draw(4, pink, Sketch.Tool.MARKER, 0.035 * fx.size.toDouble(), a, 1.0f, fx.light)
        }
    }

    private fun draw(n: Int, col: Int, t: Sketch.Tool, width: Double, alpha: Float, progress: Float, light: Float) {
        style.reset()
        style.tool = t.stroke()
        style.color = col
        style.width = width
        style.alpha = alpha
        style.progress = progress
        style.heavyStart = 0.3f
        style.thinEnd = 0.4f
        style.light = light
        Strokes.draw(n, style)
    }

    private fun night(fx: KillFx, f: FxFrame) {
        val a = fx.alpha() * fx.night * 0.12f * (1.0f - fx.phase(0.8f, 1.4000001f))
        if (a <= 0.003f) {
            return
        }
        val b = fx.rest[1]
        Vfx.sprite(Textures.GLOW, f.rx(b.x + fx.ctx.dirX * 0.3), f.ry(b.y + 0.2), f.rz(b.z + fx.ctx.dirZ * 0.3), 2.2 * fx.size.toDouble(), 0.0f, alpha(NIGHT, a))
    }

    override fun stateForTest(fx: KillFx): String? {
        val s = fx.data as State?
        if (s == null) {
            return null
        }
        val t = fx.t
        val phase = when {
            t < SWEPT -> "turning into a sketch"
            t < BOILED -> "boiling"
            t < 1.4000001f -> "erasing"
            else -> "the crumbs fall"
        }
        return String.format(Locale.ROOT, "%s; %s, hatching %s, boil %d/s, %s, wiped %.2f %.2f %.2f (%s), %d crumbs%s; light %.2f, night %.2f", phase, tool.get().displayName(), if (hatching.get()) "on" else "off", boil.getInt(), eraser.get().displayName(), stroke(fx, 0), stroke(fx, 1), stroke(fx, 2), if (EraseShader.available()) "shader" else "a fade a stroke", s.crumbs, if (fx.crit) ", crit X" else "", fx.light, fx.night)
    }

    enum class Eraser(private val label: String, private val help: String) : Displayable {
        DOODLED("Doodled eraser", "A pink eraser swipes across"),
        SMEAR("Smear only", "Only its smudges");

        override fun displayName(): String = label

        override fun description(): String = help
    }

    private class State {
        @JvmField var aimed = false
        @JvmField var ox = 0.0
        @JvmField var oy = 0.0
        @JvmField var oz = 0.0
        @JvmField var rx = 0.0
        @JvmField var ry = 0.0
        @JvmField var rz = 0.0
        @JvmField var ux = 0.0
        @JvmField var uy = 0.0
        @JvmField var uz = 0.0
        @JvmField val seg = FloatArray(12)
        @JvmField val radius = FloatArray(3)
        @JvmField val done = FloatArray(3)
        @JvmField var crumbs = 0
        @JvmField val cx = DoubleArray(MAX_CRUMBS)
        @JvmField val cy = DoubleArray(MAX_CRUMBS)
        @JvmField val cz = DoubleArray(MAX_CRUMBS)
        @JvmField val vx = DoubleArray(MAX_CRUMBS)
        @JvmField val vy = DoubleArray(MAX_CRUMBS)
        @JvmField val vz = DoubleArray(MAX_CRUMBS)
        @JvmField val born = FloatArray(MAX_CRUMBS)
        @JvmField var spawned = 0
        @JvmField var lastT = 0.0f
    }

    private companion object {
        const val SWEPT = 0.4f
        const val BOILED = 0.8f
        const val STROKE = 0.2f
        const val END = 1.8f
        const val X_FROM = 0.52f
        const val X_TO = 0.72f
        const val BAND = 0.37
        const val ACROSS = 0.78
        const val MAX_CRUMBS = 30
        const val NIGHT = -3549953
        val ROW = doubleArrayOf(0.52, -0.15, -0.82)
        val QU = doubleArrayOf(-1.0, 1.0, 1.0, -1.0)
        val QV = doubleArrayOf(-1.0, -1.0, 1.0, 1.0)
        private fun hash(a: Int, b: Int): Double {
            var h = (a * 668265261) xor ((b + 374761393) * -1640531535)
            h = h xor (h ushr 15)
            h *= -2048144789
            h = h xor (h ushr 13)
            return ((h ushr 8) and 0xFFFFFF).toDouble() / 16777216.0
        }

        private fun stroke(fx: KillFx, i: Int): Float {
            return fx.phase(BOILED + i * STROKE, BOILED + (i + 1) * STROKE)
        }
    }
}
