/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.landing.styles

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt
import net.minecraft.client.Minecraft
import xyz.zywl.visuals.fx.FxFrame
import xyz.zywl.visuals.fx.Neon
import xyz.zywl.visuals.fx.Terrain
import xyz.zywl.visuals.module.landing.LandingFx
import xyz.zywl.visuals.module.landing.LandingImpactModule
import xyz.zywl.visuals.module.landing.LandingStyle
import xyz.zywl.visuals.module.landing.LandingStyleBase
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.render.RenderState
import xyz.zywl.visuals.render.Silhouette
import xyz.zywl.visuals.render.Textures
import xyz.zywl.visuals.render.Vfx
import xyz.zywl.visuals.setting.BooleanSetting
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.SliderSetting

class XRayScanStyle(module: LandingImpactModule) : LandingStyleBase(
    module,
    LandingStyle.XRAY_SCAN,
    1.5f,
    5.0f,
    ColorSetting("xray.color", "Ghost Color", "The afterimage (gradient: feet to head).", 0xFF40E0FF.toInt()),
) {
    @JvmField
    val gridColor: ColorSetting =
        setting(ColorSetting("xray.gridColor", "Grid Color", "The scan grid (gradient: centre to edge).", 0xFFFF40C8.toInt()).secondary())

    @JvmField
    val radius: SliderSetting = setting(SliderSetting("xray.radius", "Scan Radius", "How far the scan wave travels.", 3.0, 6.0, 4.5, 0.1).unit(" blocks"))

    @JvmField
    val ghost: BooleanSetting = setting(BooleanSetting("xray.ghost", "Afterimage", "The neon copy of the player.", true))

    @JvmField
    val grid: BooleanSetting = setting(BooleanSetting("xray.grid", "Scan Grid", "The grid wave over the block tops.", true))

    private val look = Silhouette.Look()
    private val point = DoubleArray(3)

    override fun start(fx: LandingFx) {
        if (grid.get()) {
            fx.data = scan(fx)
        }
    }

    private fun scanRadius(fx: LandingFx): Double = radius.get() * min(1.4f, max(0.8f, fx.size)).toDouble()

    private fun scan(fx: LandingFx): Scan {
        val world = if (fx.preview) null else Minecraft.getMinecraft().theWorld
        val r = scanRadius(fx)
        val cx = floor(fx.x()).toInt()
        val cz = floor(fx.z()).toInt()
        val span = ceil(r).toInt() + 1
        val tops = HashMap<Long, Float>()
        for (dx in -span..span) {
            for (dz in -span..span) {
                val mx = (cx + dx).toDouble() + 0.5
                val mz = (cz + dz).toDouble() + 0.5
                val ddx = mx - fx.x()
                val ddz = mz - fx.z()
                if (ddx * ddx + ddz * ddz > (r + 0.7) * (r + 0.7)) {
                    continue
                }
                val h = if (world == null) fx.y() else Terrain.surfaceAt(world, mx, mz, fx.y(), 2.0, 2.5)
                if (h.isNaN()) {
                    continue
                }
                tops[key(cx + dx, cz + dz)] = h.toFloat()
            }
        }
        val s = Scan(tops.size * 4 + 4, tops.size)
        for ((k, h) in tops) {
            val bx = (k shr 32).toInt()
            val bz = k.toInt()
            s.fx[s.faces] = bx.toFloat()
            s.fz[s.faces] = bz.toFloat()
            s.fy[s.faces] = h
            s.faces++
            edge(s, bx, bz, bx, bz + 1, h)
            edge(s, bx, bz, bx + 1, bz, h)
            val east = tops[key(bx + 1, bz)]
            if (east == null || abs(east - h).toDouble() > 0.001) {
                edge(s, bx + 1, bz, bx + 1, bz + 1, h)
            }
            val south = tops[key(bx, bz + 1)]
            if (south == null || abs(south - h).toDouble() > 0.001) {
                edge(s, bx, bz + 1, bx + 1, bz + 1, h)
            }
        }
        return s
    }

    override fun render(fx: LandingFx, f: FxFrame) {
        val p = fx.progress()
        val scan = fx.data
        if (grid.get() && scan is Scan) {
            drawGrid(fx, f, scan, p)
        }
        if (ghost.get()) {
            drawGhost(fx, f, p)
        }
    }

    private fun drawGrid(fx: LandingFx, f: FxFrame, s: Scan, p: Float) {
        val r = scanRadius(fx)
        val front = r * Easing.outCubic(Easing.clamp01(p / 0.72f)).toDouble()
        val a = fx.alpha() * (1.0f - Easing.smoothstep(0.72f, 1.0f, p))
        if (a <= 0.003f) {
            return
        }
        RenderState.decal(true)
        RenderState.translucent(false)
        for (i in 0 until s.faces) {
            val mx = s.fx[i].toDouble() + 0.5
            val mz = s.fz[i].toDouble() + 0.5
            val k = glow(sqrt((mx - fx.x()) * (mx - fx.x()) + (mz - fx.z()) * (mz - fx.z())), front, r)
            if (!(k > 0.02f)) {
                continue
            }
            val c = gridColor.getColor((hypot(mx - fx.x(), mz - fx.z()) / r).toFloat())
            Vfx.flatQuad(Textures.WHITE, f.rx(mx), f.ry(s.fy[i].toDouble() + 0.012), f.rz(mz), 0.5, 0.0, 0.0, 0.5, 0.0f, 0.0f, 1.0f, 1.0f, alpha(c, 0.14f * k * a))
        }
        for (pass in 0 until 3) {
            val tex = if (pass == 2) Textures.LINE_CORE else Textures.LINE_GLOW
            val w = when (pass) {
                0 -> 0.24
                1 -> 0.1
                else -> 0.03
            }
            val pa = when (pass) {
                0 -> 0.3f
                1 -> 0.85f
                else -> 0.95f
            }
            if (pass == 0) {
                RenderState.additive()
            } else {
                RenderState.translucent(false)
            }
            for (i in 0 until s.edges) {
                val d1 = hypot(s.x1[i].toDouble() - fx.x(), s.z1[i].toDouble() - fx.z())
                val d2 = hypot(s.x2[i].toDouble() - fx.x(), s.z2[i].toDouble() - fx.z())
                val k1 = glow(d1, front, r)
                val k2 = glow(d2, front, r)
                if (k1 + k2 <= 0.01f) {
                    continue
                }
                var c1 = gridColor.getColor((d1 / r).toFloat())
                var c2 = gridColor.getColor((d2 / r).toFloat())
                if (pass == 2) {
                    c1 = Neon.tint(c1)
                    c2 = Neon.tint(c2)
                }
                Vfx.flatLine(
                    tex, f.rx(s.x1[i].toDouble()), f.rz(s.z1[i].toDouble()), f.rx(s.x2[i].toDouble()), f.rz(s.z2[i].toDouble()),
                    f.ry(s.y[i].toDouble() + 0.014), w, alpha(c1, pa * k1 * a), alpha(c2, pa * k2 * a),
                )
            }
        }
        RenderState.additive()
        RenderState.decal(false)
    }

    private fun drawGhost(fx: LandingFx, f: FxFrame, p: Float) {
        if (!fx.land.pose.valid) {
            return
        }
        val a = fx.alpha() * Easing.smoothstep(0.0f, 0.03f, p) * (1.0f - Easing.smoothstep(0.9f, 1.0f, p))
        if (a <= 0.003f) {
            return
        }
        look.reset()
        look.color = color
        look.alpha = a
        look.fill = 0.55f
        look.rim = 1.0f
        look.inflate = 0.35f
        look.rimWidth = 0.9f
        val dissolve = Easing.smoothstep(0.5f, 0.95f, p)
        look.dissolve = if (dissolve > 0.0f) dissolve * 1.15f - 0.05f else -1.0f
        if (fx.land.self && f.firstPerson) {
            look.nearInner = 0.7f
            look.nearOuter = 1.7f
        }
        Silhouette.draw(fx.land.pose, f.viewX, f.viewY, f.viewZ, look)
        if (!fx.lod && look.dissolve > 0.0f && f.dt > 0.0f) {
            val spawn = min(6, Math.round(f.dt * 110.0f * fx.density))
            for (i in 0 until spawn) {
                val r1 = Math.random().toFloat()
                val r2 = Math.random().toFloat()
                val r3 = Math.random().toFloat()
                val h = Silhouette.randomPointHeight(r1, r2, r3)
                if (abs(h - look.dissolve) > 0.16f) {
                    continue
                }
                Silhouette.randomPoint(r1, r2, r3, point)
                fx.particles.spawn(
                    3, point[0], point[1], point[2],
                    (Math.random() - 0.5).toFloat() * 0.25f, 0.6f + Math.random().toFloat() * 0.6f, (Math.random() - 0.5).toFloat() * 0.25f,
                    fx.seconds(0.45f + Math.random().toFloat() * 0.3f), 0.05f,
                ).end(0.01f).drag(1.2f).color(color, h).alpha(fx.opacity).flags(2).sway(0.0f, Math.random().toFloat())
            }
        }
    }

    private class Scan(edgeCapacity: Int, faceCapacity: Int) {
        var edges = 0
        val x1 = FloatArray(edgeCapacity)
        val z1 = FloatArray(edgeCapacity)
        val x2 = FloatArray(edgeCapacity)
        val z2 = FloatArray(edgeCapacity)
        val y = FloatArray(edgeCapacity)
        var faces = 0
        val fx = FloatArray(faceCapacity)
        val fz = FloatArray(faceCapacity)
        val fy = FloatArray(faceCapacity)
    }

    private companion object {
        private fun key(x: Int, z: Int): Long = (x.toLong() shl 32) or (z.toLong() and 0xFFFFFFFFL)

        private fun edge(s: Scan, x1: Int, z1: Int, x2: Int, z2: Int, y: Float) {
            val i = s.edges++
            s.x1[i] = x1.toFloat()
            s.z1[i] = z1.toFloat()
            s.x2[i] = x2.toFloat()
            s.z2[i] = z2.toFloat()
            s.y[i] = y
        }

        private fun glow(d: Double, front: Double, r: Double): Float {
            val off = (d - front) / 0.5
            val wave = exp(-off * off).toFloat()
            val trail = if (d < front) 0.3f * exp(-(front - d) * 1.1).toFloat() else 0.0f
            val edge = 1.0f - Easing.smoothstep((r * 0.7).toFloat(), r.toFloat(), d.toFloat())
            return max(wave, trail) * edge
        }
    }
}
