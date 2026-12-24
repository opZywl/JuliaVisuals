/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.kill.styles

import java.util.Locale
import java.util.function.BooleanSupplier
import xyz.zywl.visuals.fx.FxFrame
import xyz.zywl.visuals.fx.kit.Glass
import xyz.zywl.visuals.fx.look.NearCamera
import xyz.zywl.visuals.fx.pass.FxPass
import xyz.zywl.visuals.module.kill.KillEffectsModule
import xyz.zywl.visuals.module.kill.KillFx
import xyz.zywl.visuals.module.kill.KillStyle
import xyz.zywl.visuals.module.kill.KillStyleBase
import xyz.zywl.visuals.render.BodyProxy
import xyz.zywl.visuals.render.Camera
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.render.RenderState
import xyz.zywl.visuals.render.SkinSampler
import xyz.zywl.visuals.render.Textures
import xyz.zywl.visuals.render.Vfx
import xyz.zywl.visuals.render.look.BodyLook
import xyz.zywl.visuals.render.look.GlassCells
import xyz.zywl.visuals.render.look.Portrait
import xyz.zywl.visuals.setting.BooleanSetting
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.Displayable
import xyz.zywl.visuals.setting.ModeSetting
import xyz.zywl.visuals.setting.SliderSetting

class SanctifyStyle(module: KillEffectsModule) : KillStyleBase(
    module, KillStyle.SANCTIFY, ColorSetting("sanctify.color", "Light", "The light pouring through the glass.", ColorSetting.Mode.STATIC, -3639, -9846, 1.0)
) {
    @JvmField val lead: ColorSetting
    @JvmField val glassColors: ModeSetting<Palette>
    @JvmField val glass1: ColorSetting
    @JvmField val glass2: ColorSetting
    @JvmField val glass3: ColorSetting
    @JvmField val window: ModeSetting<Window>
    @JvmField val cellSize: SliderSetting
    @JvmField val shafts: SliderSetting
    @JvmField val groundLight: BooleanSetting
    @JvmField val motes: BooleanSetting
    private val tu = DoubleArray(64)
    private val tv = DoubleArray(64)
    private val pane = Glass.Pane()
    private val hsv = FloatArray(3)
    private var wx = 0.0
    private var wy = 0.0
    private var wz = 0.0

    init {
        signature(color, -3639)
        lead = setting(ColorSetting("sanctify.lead", "Lead", "The lead between the cells and round the window.", ColorSetting.Mode.STATIC, -15066594, -12961212, 1.0).secondary())
        signature(lead, -15066594)
        glassColors = setting(ModeSetting<Palette>("sanctify.glassColors", "Glass Colors", "From the skin: the figure's own colors as glass. Cathedral: ruby, sapphire, emerald and gold. Tinted: the three glass colors.", Palette::class.java, Palette.SKIN).style(ModeSetting.Style.CHIPS))
        val tinted = BooleanSupplier { glassColors.get() == Palette.TINTED }
        glass1 = setting(ColorSetting("sanctify.glass1", "Glass 1", "The first glass color (Tinted): the figure's darkest parts.", ColorSetting.Mode.STATIC, -13935399, -9794305, 1.0).secondary().visibleWhen<ColorSetting>(tinted))
        glass2 = setting(ColorSetting("sanctify.glass2", "Glass 2", "The second glass color (Tinted).", ColorSetting.Mode.STATIC, -4184513, -38273, 1.0).secondary().visibleWhen<ColorSetting>(tinted))
        glass3 = setting(ColorSetting("sanctify.glass3", "Glass 3", "The third glass color (Tinted): the figure's brightest parts.", ColorSetting.Mode.STATIC, -868018, -6496, 1.0).secondary().visibleWhen<ColorSetting>(tinted))
        signature(glass1, -13935399)
        signature(glass2, -4184513)
        signature(glass3, -868018)
        window = setting(ModeSetting<Window>("sanctify.window", "Window", "The window's shape: a tall arch, a circle, or a rose window.", Window::class.java, Window.ARCHED).style(ModeSetting.Style.CHIPS))
        cellSize = look(setting(SliderSetting("sanctify.cellSize", "Cell Size", "How big the glass cells are.", 50.0, 150.0, 100.0, 5.0).unit("%")))
        shafts = look(setting(SliderSetting("sanctify.shafts", "Light Shafts", "How strong the shafts of light through the window are.", 0.0, 100.0, 60.0, 5.0).unit("%")))
        groundLight = setting(BooleanSetting("sanctify.groundLight", "Ground Light", "The glass casts colored light on the ground.", true))
        motes = setting(BooleanSetting("sanctify.motes", "Motes", "The glass goes into rising motes of colored light.", true))
    }

    override fun seconds(fx: KillFx): Float {
        return 2.4f
    }

    override fun passes(fx: KillFx): Int {
        return FxPass.SOLID.bit() or FxPass.TRANSLUCENT.bit() or FxPass.GLOW.bit()
    }

    override fun start(fx: KillFx) {
        val s = State()
        aim(s, -fx.ctx.dirX, -fx.ctx.dirZ)
        val size = fx.size.toDouble()
        val w = window.get()
        if (w == Window.ARCHED) {
            val o = Glass.outlineOf(1)
            s.width = 1.05 * size
            s.bottom = 0.25 * size
            s.outline = Math.min(52, o[0].size)
            s.top = s.bottom
            for (i in 0 until s.outline) {
                s.oa[i] = o[0][i] * s.width
                s.oh[i] = s.bottom + (o[1][i] + 1.0) * s.width
                s.top = Math.max(s.top, s.oh[i])
            }
            s.ma = 0.0
            s.mh = s.bottom + (s.top - s.bottom) * 0.45
            s.fig = 0.85 * size
            s.feet = s.bottom + 0.1 * size
        } else {
            s.round = true
            s.radius = 1.0 * size
            s.bottom = 0.25 * size
            s.outline = 48
            for (i in 0 until s.outline) {
                s.oa[i] = Glass.RING_COS[i] * s.radius
                s.oh[i] = s.bottom + s.radius + Glass.RING_SIN[i] * s.radius
            }
            s.top = s.bottom + 2.0 * s.radius
            s.width = 2.0 * s.radius
            s.ma = 0.0
            s.mh = s.bottom + s.radius
            s.fig = 0.78 * size
            s.feet = s.mh - 0.9 * s.fig
        }
        palette(fx, s)
        fx.data = s
    }

    private fun palette(fx: KillFx, s: State) {
        val p = glassColors.get()
        s.palette = p.ordinal
        if (p == Palette.TINTED) {
            val g1 = glass1.getColor(0.5f)
            val g2 = glass2.getColor(0.5f)
            val g3 = glass3.getColor(0.5f)
            s.cells[0] = g1
            s.cells[1] = g2
            s.cells[2] = g3
            s.cells[3] = ColorUtil.lerpOklab(g1, g3, 0.5f)
            System.arraycopy(s.cells, 0, s.light, 0, 4)
            backdrop(s, g1, g2)
            return
        }
        System.arraycopy(Glass.CATHEDRAL_SET, 0, s.cells, 0, 4)
        backdrop(s, Glass.CATHEDRAL_SET[1], Glass.CATHEDRAL_SET[0])
        if (p == Palette.CATHEDRAL) {
            System.arraycopy(Glass.CATHEDRAL_SET, 0, s.light, 0, 4)
            return
        }
        val parts = intArrayOf(1, 0, 4, 2)
        for (i in 0 until 4) {
            val c = SkinSampler.average(fx.ctx.body, parts[i], Glass.CATHEDRAL_SET[i])
            ColorUtil.toHsv(c, hsv)
            s.light[i] = ColorUtil.hsv(hsv[0], Math.min(1.0f, hsv[1] * 1.25f + 0.12f), 0.5f + 0.5f * hsv[2]) or -0x1000000
        }
    }

    override fun update(fx: KillFx, dt: Float) {
        val s = fx.data as State?
        if (s == null || !s.placed || !motes.get() || fx.t < 1.5500001f || fx.t > 2.4f) {
            return
        }
        s.motesDue += dt / 0.8000001f * fx.count(36.0f, true).toFloat()
        while (s.motesDue >= 1.0f) {
            s.motesDue -= 1.0f
            mote(fx, s)
        }
    }

    private fun mote(fx: KillFx, s: State) {
        var a = 0.0
        var h = 0.0
        var found = false
        for (tries in 0 until 8) {
            if (found) break
            a = (fx.rng.next().toDouble() - 0.5) * s.width
            h = s.bottom + fx.rng.next().toDouble() * (s.top - s.bottom)
            found = inside(s, a, h)
        }
        if (!found) {
            return
        }
        val x = fx.ctx.feetX + s.rX * a + s.nX * 0.04
        val y = fx.ctx.groundY + h
        val z = fx.ctx.feetZ + s.rZ * a + s.nZ * 0.04
        val col = s.light[fx.rng.nextInt(4)]
        val drift = fx.rng.signed() * 0.18f
        fx.particles.spawn(3, x, y, z, (s.rX * drift.toDouble() + s.nX * 0.12).toFloat(), 0.45f + fx.rng.next() * 0.6f, (s.rZ * drift.toDouble() + s.nZ * 0.12).toFloat(), 1.0f + fx.rng.next() * 0.6f, (0.05f + fx.rng.next() * 0.04f) * fx.size).drag(0.6f).color(ColorUtil.lerp(col, -1, 0.25f)).alpha(fx.alpha()).fade(0.1f, 0.55f).end(0.01f).wind(0.5f)
        ++s.motes
    }

    override fun renderPass(fx: KillFx, f: FxFrame, pass: FxPass) {
        val s = fx.data as State?
        if (s == null) {
            return
        }
        val cam = Vfx.camera()
        if (pass == FxPass.SOLID) {
            if (!s.placed) {
                place(fx, f, s, cam)
            }
            if (!s.tried && !fx.lod) {
                capture(fx, s)
            }
            body(fx, f, s)
        } else {
            if (!s.placed) {
                return
            }
            if (pass == FxPass.TRANSLUCENT) {
                window(fx, f, s, cam)
                if (fx.crit) {
                    rose(fx, f, s, false)
                }
            } else if (pass == FxPass.GLOW) {
                light(fx, f, s, cam)
            }
        }
    }

    private fun body(fx: KillFx, f: FxFrame, s: State) {
        if (fx.t >= 1.0f) {
            return
        }
        val look = fx.look
        val t = fx.t
        look.params[3] = if (s.palette == Palette.SKIN.ordinal) 0 else if (s.palette == Palette.CATHEDRAL.ordinal) 1 else 2
        look.params[4] = cellSize.getInt()
        look.params[5] = glass1.getColor(0.5f)
        look.params[6] = glass2.getColor(0.5f)
        look.params[7] = glass3.getColor(0.5f)
        look.params[8] = lead.getColor(0.5f) or -0x1000000
        look.params[9] = 80
        look.worldLight = fx.light
        if (t < 0.5f) {
            look.kind = BodyLook.SKIN
            look.sweepTo = BodyLook.GLASS
            look.sweep = Easing.inOutCubic(t / 0.5f)
            look.sweepMode = 0
            look.sweepOX = fx.ctx.feetX
            look.sweepOY = fx.ctx.feetY
            look.sweepOZ = fx.ctx.feetZ
            look.sweepSpan = 2.0f * fx.size
            look.sweepEdgeColor = color.getColor(0.5f) or -0x1000000
        } else {
            look.kind = BodyLook.GLASS
            look.sweepTo = null
        }
        val before = look.alpha
        look.alpha = 1.0f - Easing.smoothstep(0.8f, 1.0f, t)
        val k = Easing.inOutCubic(fx.phase(0.5f, 1.0f))
        val px = fx.ctx.feetX - s.nX * 0.03
        val pz = fx.ctx.feetZ - s.nZ * 0.03
        for (i in 0 until 6) {
            val q = fx.rest[i]
            val p = fx.parts[i]
            p.copy(q)
            if (k <= 0.0f) continue
            val dx = q.x - fx.ctx.feetX
            val dy = q.y - fx.ctx.feetY
            val dz = q.z - fx.ctx.feetZ
            val across = dx * s.rX + dz * s.rZ
            val tx = px + s.rX * across * s.fig
            val ty = fx.ctx.groundY + s.feet + dy * s.fig
            val tz = pz + s.rZ * across * s.fig
            p.x = q.x + (tx - q.x) * k.toDouble()
            p.y = q.y + (ty - q.y) * k.toDouble()
            p.z = q.z + (tz - q.z) * k.toDouble()
            p.scale = (1.0 + (s.fig - 1.0) * k.toDouble()).toFloat()
            p.stretch = (1.0 - 0.97 * k.toDouble()).toFloat()
            p.sx = s.nX
            p.sy = 0.0
            p.sz = s.nZ
            p.ox = px
            p.oy = fx.ctx.groundY + s.feet
            p.oz = pz
        }
        fx.drawBody(f)
        look.alpha = before
        RenderState.translucent(true)
    }

    private fun at(fx: KillFx, f: FxFrame, s: State, a: Double, h: Double, out: Double) {
        wx = f.rx(fx.ctx.feetX + s.rX * a + s.nX * out)
        wy = f.ry(fx.ctx.groundY + h)
        wz = f.rz(fx.ctx.feetZ + s.rZ * a + s.nZ * out)
    }

    private fun windowAlpha(fx: KillFx, f: FxFrame, s: State, cam: Camera): Float {
        val a = windowIn(fx) * fx.alpha()
        if (a <= 0.003f) {
            return 0.0f
        }
        at(fx, f, s, 0.0, (s.bottom + s.top) * 0.5, 0.0)
        return a * NearCamera.fade(cam, wx, wy, wz)
    }

    private fun window(fx: KillFx, f: FxFrame, s: State, cam: Camera) {
        val alpha = windowAlpha(fx, f, s, cam)
        if (alpha <= 0.003f) {
            return
        }
        val light = swell(fx)
        val gone = gone(fx)
        val dim = fx.light
        val portrait = s.picture >= 0 && !fx.lod
        RenderState.translucent(false)
        try {
            if (GlassCells.available()) {
                glassCells(fx, f, s, alpha, light, gone, dim, portrait, 0.0f)
            } else {
                fallbackGlass(fx, f, s, alpha * (1.0f - Easing.clamp01(gone)), light, dim, portrait)
            }
            val leadAlpha = alpha * (1.0f - Easing.smoothstep(0.6f, 1.05f, gone))
            if (leadAlpha > 0.003f) {
                val col = ColorUtil.mulAlpha(ColorUtil.shade(lead.getColor(0.5f), dim * (1.0f + 0.25f * light)) or -0x1000000, leadAlpha)
                RenderState.decal(true)
                frame(fx, f, s, col)
                if (window.get() == Window.ROSE) {
                    tracery(fx, f, s, col)
                }
                RenderState.decal(false)
            }
        } finally {
            Vfx.flush()
            RenderState.translucent(true)
        }
    }

    private fun glassCells(fx: KillFx, f: FxFrame, s: State, alpha: Float, light: Float, gone: Float, dim: Float, portrait: Boolean, glow: Float) {
        Vfx.flush()
        val cell = (0.1 * cellSize.getFloat().toDouble() / 100.0 * fx.size.toDouble()).toFloat()
        GlassCells.begin((1.4f.toDouble() * s.fig).toFloat(), (2.1f.toDouble() * s.fig).toFloat(), ((-0.7f).toDouble() * s.fig).toFloat(), ((-0.08f).toDouble() * s.fig + s.feet).toFloat(), cell, 0.075f, lead.getColor(0.5f), s.cells, s.back, s.palette, portrait, light, color.getColor(0.5f), gone, s.bottom.toFloat(), (s.top - s.bottom).toFloat(), glow, dim, 0.86f)
        try {
            fan(fx, f, s, if (portrait) s.picture else Textures.WHITE, ColorUtil.mulAlpha(-1, alpha), false)
            Vfx.flush()
        } finally {
            GlassCells.end()
        }
    }

    private fun fallbackGlass(fx: KillFx, f: FxFrame, s: State, alpha: Float, light: Float, dim: Float, portrait: Boolean) {
        if (alpha <= 0.003f) {
            return
        }
        val k = dim * (1.0f + 0.6f * light)
        val low = ColorUtil.mulAlpha(ColorUtil.shade(s.back[0], k) or -0x1000000, alpha * 0.86f)
        val high = ColorUtil.mulAlpha(ColorUtil.shade(s.back[2], k) or -0x1000000, alpha * 0.86f)
        gradientFan(fx, f, s, Glass.texture(), low, high, 1.2)
        if (portrait) {
            fan(fx, f, s, s.picture, ColorUtil.mulAlpha(ColorUtil.shade(-1, k) or -0x1000000, alpha), false)
        }
        val cell = 0.1 * cellSize.getFloat().toDouble() / 100.0 * fx.size.toDouble()
        gradientFan(fx, f, s, GlassCells.leadTexture(), ColorUtil.mulAlpha(lead.getColor(0.5f), alpha), ColorUtil.mulAlpha(lead.getColor(0.5f), alpha), 1.0 / (cell * 4.0))
    }

    private fun fan(fx: KillFx, f: FxFrame, s: State, texture: Int, col: Int, tiled: Boolean) {
        at(fx, f, s, s.ma, s.mh, 0.0)
        val cx = wx
        val cy = wy
        val cz = wz
        val cu = pu(s, s.ma)
        val cv = pv(s, s.mh)
        for (i in 0 until s.outline) {
            val j = (i + 1) % s.outline
            at(fx, f, s, s.oa[i], s.oh[i], 0.0)
            val ax = wx
            val ay = wy
            val az = wz
            at(fx, f, s, s.oa[j], s.oh[j], 0.0)
            Vfx.quadUV(texture, cx, cy, cz, cu, cv, col, ax, ay, az, pu(s, s.oa[i]), pv(s, s.oh[i]), col, wx, wy, wz, pu(s, s.oa[j]), pv(s, s.oh[j]), col, wx, wy, wz, pu(s, s.oa[j]), pv(s, s.oh[j]), col)
        }
    }

    private fun gradientFan(fx: KillFx, f: FxFrame, s: State, texture: Int, low: Int, high: Int, repeat: Double) {
        val span = Math.max(0.01, s.top - s.bottom)
        at(fx, f, s, s.ma, s.mh, 0.0)
        val cx = wx
        val cy = wy
        val cz = wz
        val cc = ColorUtil.lerp(low, high, ((s.mh - s.bottom) / span).toFloat())
        for (i in 0 until s.outline) {
            val j = (i + 1) % s.outline
            at(fx, f, s, s.oa[i], s.oh[i], 0.0)
            val ax = wx
            val ay = wy
            val az = wz
            val ca = ColorUtil.lerp(low, high, ((s.oh[i] - s.bottom) / span).toFloat())
            at(fx, f, s, s.oa[j], s.oh[j], 0.0)
            val cb = ColorUtil.lerp(low, high, ((s.oh[j] - s.bottom) / span).toFloat())
            Vfx.quadUV(texture, cx, cy, cz, s.ma * repeat, s.mh * repeat, cc, ax, ay, az, s.oa[i] * repeat, s.oh[i] * repeat, ca, wx, wy, wz, s.oa[j] * repeat, s.oh[j] * repeat, cb, wx, wy, wz, s.oa[j] * repeat, s.oh[j] * repeat, cb)
        }
    }

    private fun strip(fx: KillFx, f: FxFrame, s: State, a0: Double, h0: Double, a1: Double, h1: Double, width: Double, col: Int) {
        val ea = a1 - a0
        val eh = h1 - h0
        val l = Math.sqrt(ea * ea + eh * eh)
        if (l < 1.0E-6) {
            return
        }
        val hw = width * 0.5
        val ua = ea / l * hw
        val uh = eh / l * hw
        val na = -uh
        val nh = ua
        val startA = a0 - ua
        val startH = h0 - uh
        at(fx, f, s, startA - na, startH - nh, 0.004)
        val x0 = wx
        val y0 = wy
        val z0 = wz
        val endA = a1 + ua
        val endH = h1 + uh
        at(fx, f, s, endA - na, endH - nh, 0.004)
        val x1 = wx
        val y1 = wy
        val z1 = wz
        at(fx, f, s, endA + na, endH + nh, 0.004)
        val x2 = wx
        val y2 = wy
        val z2 = wz
        at(fx, f, s, startA + na, startH + nh, 0.004)
        Vfx.quadUV(Textures.WHITE, x0, y0, z0, 0.5, 0.5, col, x1, y1, z1, 0.5, 0.5, col, x2, y2, z2, 0.5, 0.5, col, wx, wy, wz, 0.5, 0.5, col)
    }

    private fun frame(fx: KillFx, f: FxFrame, s: State, col: Int) {
        val w = 0.065 * fx.size.toDouble()
        for (i in 0 until s.outline) {
            val j = (i + 1) % s.outline
            strip(fx, f, s, s.oa[i], s.oh[i], s.oa[j], s.oh[j], w, col)
        }
    }

    private fun tracery(fx: KillFx, f: FxFrame, s: State, col: Int) {

        val r = s.radius
        val w = 0.045 * fx.size.toDouble()
        val segs = 96
        var prevA = 0.0
        var prevH = 0.0
        for (i in 0..segs) {
            val th = i.toDouble() * (Math.PI * 2) / segs.toDouble()
            val x = th / 0.5235987755982988 % 1.0
            val bump = Math.pow(1.0 - Math.abs(2.0 * x - 1.0), 1.4)
            val pr = r * (0.3 + 0.38 * bump)
            val a = s.ma + Math.cos(th) * pr
            val h = s.mh + Math.sin(th) * pr
            if (i > 0) {
                strip(fx, f, s, prevA, prevH, a, h, w, col)
            }
            prevA = a
            prevH = h
        }
        circle(fx, f, s, r * 0.3, w, col)
        circle(fx, f, s, r * 0.12, w, col)
        for (k in 0 until 12) {
            val th = (k.toDouble() + 0.5) * (Math.PI * 2) / 12.0
            strip(fx, f, s, s.ma + Math.cos(th) * r * 0.68, s.mh + Math.sin(th) * r * 0.68, s.ma + Math.cos(th) * r, s.mh + Math.sin(th) * r, w, col)
        }
    }

    private fun circle(fx: KillFx, f: FxFrame, s: State, r: Double, w: Double, col: Int) {
        for (i in 0 until 48) {
            strip(fx, f, s, s.ma + Glass.RING_COS[i] * r, s.mh + Glass.RING_SIN[i] * r, s.ma + Glass.RING_COS[i + 1] * r, s.mh + Glass.RING_SIN[i + 1] * r, w, col)
        }
    }

    private fun rose(fx: KillFx, f: FxFrame, s: State, glow: Boolean) {
        val open = roseOpen(fx)
        val alpha = fx.alpha() * Easing.clamp01(open * 3.0f) * (1.0f - Easing.smoothstep(0.2f, 0.85f, gone(fx)))
        if (open <= 0.01f || alpha <= 0.003f) {
            return
        }
        val sc = 0.3 * fx.size.toDouble() * open.toDouble()
        val th = 0.5 * fx.t.toDouble()
        val c = Math.cos(th)
        val sn = Math.sin(th)
        at(fx, f, s, s.ma, if (s.round) s.top + 0.15 * fx.size.toDouble() else s.top - 0.45 * fx.size.toDouble(), 0.02)
        pane.ox = wx
        pane.oy = wy
        pane.oz = wz
        pane.rx = s.rX * c
        pane.ry = sn
        pane.rz = s.rZ * c
        pane.ux = -s.rX * sn
        pane.uy = c
        pane.uz = -s.rZ * sn
        pane.nx = s.nX
        pane.ny = 0.0
        pane.nz = s.nZ
        pane.scale = sc
        pane.offZ = 0.0
        pane.offY = 0.0
        pane.offX = 0.0
        val cells = Glass.rose()
        val light = swell(fx)
        val dim = fx.light
        if (glow) {
            for (i in 0 until cells.n) {
                val n = Glass.shard(cells, i, 0.0, 1.0, cells.cu[i], cells.cv[i], tu, tv)
                val col = s.light[cells.color[i]]
                Glass.glass(pane, tu, tv, n, cells.cu[i], cells.cv[i], ColorUtil.mulAlpha(col, 0.35f * (0.3f + 0.7f * light) * alpha), ColorUtil.mulAlpha(col, 0.08f * alpha))
            }
            Vfx.sprite(Textures.GLOW, pane.ox - s.nX * 0.03, pane.oy, pane.oz - s.nZ * 0.03, sc * 2.6, 0.0f, ColorUtil.mulAlpha(color.getColor(0.5f), 0.3f * (0.4f + 0.6f * light) * alpha))
            return
        }
        RenderState.translucent(false)
        RenderState.decal(true)
        try {
            val k = dim * (1.0f + 0.6f * light)
            for (i in 0 until cells.n) {
                val n = Glass.shard(cells, i, 0.0, 1.0, cells.cu[i], cells.cv[i], tu, tv)
                val base = ColorUtil.shade(s.light[cells.color[i]], k) or -0x1000000
                Glass.glass(pane, tu, tv, n, cells.cu[i], cells.cv[i], ColorUtil.mulAlpha(ColorUtil.lerp(base, -1, 0.15f), alpha * 0.86f), ColorUtil.mulAlpha(ColorUtil.shade(base, 0.8f), alpha * 0.86f))
            }
            val col = ColorUtil.mulAlpha(ColorUtil.shade(lead.getColor(0.5f), dim) or -0x1000000, alpha)
            for (i in 0 until cells.n) {
                val n = Glass.shard(cells, i, 0.0, 1.0, cells.cu[i], cells.cv[i], tu, tv)
                Glass.lead(pane, tu, tv, n, 0.028, col)
            }
            Glass.ringLead(pane, 0.875, 1.0, col)
        } finally {
            RenderState.decal(false)
            RenderState.translucent(true)
        }
    }

    private fun light(fx: KillFx, f: FxFrame, s: State, cam: Camera) {

        val alpha = fx.alpha()
        val glassed = fx.phase(0.1f, 0.5f)
        val light = swell(fx)
        val gone = Easing.clamp01(gone(fx))
        val fade = 1.0f - Easing.smoothstep(0.4f, 1.0f, gone)
        if (groundLight.get()) {

            val amount = (0.14f * glassed + 0.3f * light) * fade * alpha
            if (amount > 0.003f) {
                val gy = f.ry(fx.ctx.groundY + 0.02)
                for (i in 0 until 4) {
                    val side = (i.toDouble() - 1.5) * 0.42 * fx.size.toDouble()
                    val out = (0.35 + 0.25 * (i % 2).toDouble()) * fx.size.toDouble() + light.toDouble() * (0.9 + 0.35 * (i % 2).toDouble()) * fx.size.toDouble()
                    val x = fx.ctx.feetX + s.rX * side + s.nX * out
                    val z = fx.ctx.feetZ + s.rZ * side + s.nZ * out
                    Glass.patch(f.rx(x), gy, f.rz(z), ((0.8 + 0.5 * light.toDouble()) * fx.size.toDouble()).toFloat(), ColorUtil.mulAlpha(s.light[i], amount))
                }
            }
        }
        val win = windowAlpha(fx, f, s, cam)
        if (win > 0.003f && light > 0.01f) {
            if (GlassCells.available()) {
                glassCells(fx, f, s, win, light, gone(fx), fx.light, s.picture >= 0 && !fx.lod, 0.35f * light)
            } else {
                gradientFan(fx, f, s, Glass.texture(), ColorUtil.mulAlpha(color.getColor(0.5f), 0.3f * light * win * fade), ColorUtil.mulAlpha(color.getColor(0.5f), 0.3f * light * win * fade), 1.2)
            }
            at(fx, f, s, s.ma, (s.bottom + s.top) * 0.5, -0.08)
            Vfx.sprite(Textures.GLOW, wx, wy, wz, (s.top - s.bottom) * 1.5, 0.0f, ColorUtil.mulAlpha(color.getColor(0.5f), 0.26f * light * fade * alpha))
            val strength = shafts.getFloat() / 100.0f * (if (fx.crit) 1.5f else 1.0f)
            val a = 0.75f * strength * light * fade * win
            if (a > 0.003f) {
                for (k in 0 until 5) {
                    val u = (k.toDouble() - 2.0) / 4.0
                    val a0 = u * s.width * 0.6
                    val h0 = s.bottom + (s.top - s.bottom) * (0.55 + 0.15 * Math.cos(k.toDouble() * 1.7))
                    val reach = (1.0 + 0.35 * (k % 2).toDouble()) * fx.size.toDouble()
                    at(fx, f, s, a0, h0, 0.02)
                    val x0 = wx
                    val y0 = wy
                    val z0 = wz
                    at(fx, f, s, a0 * 2.2, 0.03, reach)
                    Glass.shaft(cam, x0, y0, z0, wx, wy, wz, 0.3 * fx.size.toDouble(), 0.7 * fx.size.toDouble(), ColorUtil.mulAlpha(s.light[k % 4], a))
                }
            }
        }
        if (fx.crit) {
            rose(fx, f, s, true)
        }
    }

    override fun stateForTest(fx: KillFx): String? {
        val s = fx.data as State?
        if (s == null) {
            return null
        }
        val t = fx.t
        val phase = when {
            t < 0.5f -> "turning to glass"
            t < 1.0f -> "rising into the window"
            t < 1.6f -> "the light swelling"
            else -> "dissolving"
        }
        val pic = when {
            fx.lod -> "plain glass (far)"
            !s.tried -> "not yet"
            s.picture < 0 -> "plain glass (no portrait)"
            else -> "the figure"
        }
        val cell = 0.1 * cellSize.getFloat().toDouble() / 100.0 * fx.size.toDouble()
        val cells = Math.round((if (s.round) Math.PI * s.radius * s.radius else Glass.outlineArea(1) * s.width * s.width) / (cell * cell)).toInt()
        return String.format(Locale.ROOT, "%s; %s window %.2f wide, %.2f high, %s, about %d cells of %.2f (%s), portrait %s (drawn in %.2f ms); window %.2f, light %.2f, gone %.2f, %d motes; crit rose %.2f; light %.2f", phase, window.get().displayName().lowercase(Locale.ROOT), s.width, s.top - s.bottom, glassColors.get().displayName(), cells, cell, GlassCells.stateForTest(), pic, s.pictureMillis, windowIn(fx), swell(fx), gone(fx), s.motes, roseOpen(fx), fx.light)
    }

    enum class Palette(private val label: String, private val details: String) : Displayable {
        SKIN("From the skin", "The figure's own colors, as glass"),
        CATHEDRAL("Cathedral", "Ruby, sapphire, emerald and gold"),
        TINTED("Tinted", "The three glass colors");

        override fun displayName(): String = label

        override fun description(): String = details
    }

    enum class Window(private val label: String, private val details: String) : Displayable {
        ARCHED("Arched", "A tall pointed arch"),
        ROUND("Round", "A circle"),
        ROSE("Rose", "A circle with a rose window's tracery over it");

        override fun displayName(): String = label

        override fun description(): String = details
    }

    private class State {
        var placed = false
        var nX = 0.0
        var nZ = 0.0
        var rX = 0.0
        var rZ = 0.0
        val oa = DoubleArray(52)
        val oh = DoubleArray(52)
        var outline = 0
        var ma = 0.0
        var mh = 0.0
        var bottom = 0.0
        var top = 0.0
        var width = 0.0
        var radius = 0.0
        var round = false
        var fig = 0.0
        var feet = 0.0
        var picture = -1
        var tried = false
        var pictureMillis = 0.0f
        val cells = IntArray(4)
        val light = IntArray(4)
        val back = IntArray(4)
        var palette = 0
        var motesDue = 0.0f
        var motes = 0
    }

    companion object {
        private const val GLASSED = 0.5f
        private const val WINDOWED = 1.0f
        private const val BRIGHT = 1.6f
        private const val END = 2.4f
        private const val WINDOW_FROM = 0.68f
        private const val WINDOW_TO = 0.95f
        private const val BODY_GONE_FROM = 0.8f
        private const val ARCH_W = 1.05
        private const val ROUND_R = 1.0
        private const val BOTTOM = 0.25
        private const val ARCH_FIG = 0.85
        private const val ROUND_FIG = 0.78
        private const val ARCH_FEET = 0.1
        private const val CELL = 0.1
        private const val LEAD_W = 0.075f
        private const val OPACITY = 0.86f
        private const val BEHIND = 0.03
        private const val FRAME = 0.065
        private const val TRACERY = 0.045
        private const val MAX_OUTLINE = 52
        private const val SHAFTS = 5
        private const val MOTE_WIND = 0.5f

        private fun backdrop(s: State, main: Int, accent: Int) {
            s.back[0] = ColorUtil.shade(main, 0.55f) or -0x1000000
            s.back[1] = ColorUtil.shade(main, 0.64f) or -0x1000000
            s.back[2] = ColorUtil.shade(main, 0.47f) or -0x1000000
            s.back[3] = ColorUtil.shade(accent, 0.55f) or -0x1000000
        }

        private fun aim(s: State, dx: Double, dz: Double) {
            val l = Math.sqrt(dx * dx + dz * dz)
            if (l < 1.0E-4) {
                if (s.nX == 0.0 && s.nZ == 0.0) {
                    s.nZ = 1.0
                    s.rX = 1.0
                }
                return
            }
            s.nX = dx / l
            s.nZ = dz / l
            s.rX = s.nZ
            s.rZ = -s.nX
        }

        private fun place(fx: KillFx, f: FxFrame, s: State, cam: Camera) {
            s.placed = true
            aim(s, f.viewX + cam.posX - fx.ctx.feetX, f.viewZ + cam.posZ - fx.ctx.feetZ)
        }

        private fun capture(fx: KillFx, s: State) {
            s.tried = true
            if (!Portrait.available()) {
                return
            }
            val t0 = System.nanoTime()
            val look = BodyProxy.Look()
            look.reset()
            look.armor = fx.look.armor
            look.heldItem = fx.look.heldItem
            look.cape = fx.look.cape
            val yaw = Math.toDegrees(Math.atan2(-s.nX, s.nZ)).toFloat()
            s.picture = Portrait.capture(fx.ctx.body, fx.rest, look, fx.ctx.feetX, fx.ctx.feetY, fx.ctx.feetZ, yaw)
            s.pictureMillis = (System.nanoTime() - t0).toFloat() / 1000000.0f
            RenderState.translucent(true)
        }

        private fun windowIn(fx: KillFx): Float {
            return Easing.smoothstep(0.68f, 0.95f, fx.t)
        }

        private fun swell(fx: KillFx): Float {
            return Easing.inOutCubic(fx.phase(1.0f, 1.6f))
        }

        private fun gone(fx: KillFx): Float {
            return fx.phase(1.6f, 2.3500001f) * 1.08f
        }

        private fun roseOpen(fx: KillFx): Float {
            return if (fx.crit) Easing.outBack(fx.phase(0.85f, 1.25f), 1.4f) else 0.0f
        }

        private fun inside(s: State, a: Double, h: Double): Boolean {
            if (s.round) {
                val da = a - s.ma
                val dh = h - s.mh
                return da * da + dh * dh <= s.radius * s.radius * 0.94
            }
            for (i in 0 until s.outline) {
                val j = (i + 1) % s.outline
                val ea = s.oa[j] - s.oa[i]
                val ch = h - s.oh[i]
                val eh = s.oh[j] - s.oh[i]
                val ca = a - s.oa[i]
                if (!(ea * ch - eh * ca < 0.0)) continue
                return false
            }
            return true
        }

        private fun pu(s: State, a: Double): Double {
            return (a / s.fig + 0.7f.toDouble()) / 1.4f.toDouble()
        }

        private fun pv(s: State, h: Double): Double {
            return ((h - s.feet) / s.fig + 0.08f.toDouble()) / 2.1f.toDouble()
        }
    }
}
