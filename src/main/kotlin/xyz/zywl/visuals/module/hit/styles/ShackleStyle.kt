/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.hit.styles

import java.util.ArrayDeque
import java.util.Locale
import java.util.function.BooleanSupplier
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import xyz.zywl.visuals.core.Core
import xyz.zywl.visuals.fx.Basis
import xyz.zywl.visuals.fx.FxFrame
import xyz.zywl.visuals.fx.kit.Chains
import xyz.zywl.visuals.fx.kit.Surface
import xyz.zywl.visuals.fx.pass.FxPass
import xyz.zywl.visuals.module.hit.HitEffectModule
import xyz.zywl.visuals.module.hit.HitFx
import xyz.zywl.visuals.module.hit.HitStyle
import xyz.zywl.visuals.module.hit.HitStyleBase
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.render.Textures
import xyz.zywl.visuals.render.Vfx
import xyz.zywl.visuals.render.material.Finish
import xyz.zywl.visuals.render.material.Material
import xyz.zywl.visuals.render.material.MeshBatch
import xyz.zywl.visuals.setting.BooleanSetting
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.Displayable
import xyz.zywl.visuals.setting.ModeSetting
import xyz.zywl.visuals.setting.SliderSetting

class ShackleStyle(module: HitEffectModule) : HitStyleBase(
    module,
    HitStyle.SHACKLE,
    0.7f,
    ColorSetting("shackle.color", "Tint", "The metal's color with the Custom material.", ColorSetting.Mode.STATIC, GILT, 0xFFFFE7A3.toInt(), 1.0),
) {
    @JvmField
    val material: ModeSetting<Material> = materialSetting("shackle", Material.GOLD, "What the chain is made of. Custom takes the Tint, with a finish.")

    @JvmField
    val finish: ModeSetting<Finish> = finishSetting("shackle", Finish.METALLIC, material)

    init {
        color.visibleWhen<ColorSetting>(BooleanSupplier { material.get() == Material.CUSTOM })
        signature(color, GILT)
        colorLast()
    }

    @JvmField
    val links: SliderSetting = look(setting(SliderSetting("shackle.links", "Links", "How many links the chain has.", 12.0, 36.0, 20.0, 1.0)))

    @JvmField
    val linkSize: SliderSetting = look(setting(SliderSetting("shackle.linkSize", "Link Size", "How big the links are.", 50.0, 150.0, 100.0, 5.0).unit("%")))

    @JvmField
    val wrapHeight: ModeSetting<WrapHeight> = setting(
        ModeSetting("shackle.wrapHeight", "Wrap Height", "Where the chain wraps round the target.", WrapHeight::class.java, WrapHeight.IMPACT)
            .style(ModeSetting.Style.CHIPS),
    )

    @JvmField
    val padlock: BooleanSetting = setting(BooleanSetting("shackle.padlock", "Padlock", "A padlock locks the chain's ends, then springs open.", true))

    @JvmField
    val glint: BooleanSetting = setting(BooleanSetting("shackle.glint", "Glint", "A glint runs round the chain as it snaps tight.", true))

    private val loop = Basis()
    private val point = DoubleArray(3)
    private val point2 = DoubleArray(3)
    private var n = 0
    private var turns = 0
    private var link = 0.0
    private var radius = 0.0
    private var coil = 0.0
    private val pool = ArrayDeque<State>()

    override fun start(fx: HitFx) {
        val s = pool.poll() ?: State()
        s.burst = false
        s.burstAt = 0.0f
        s.n = 0
        s.floor = fx.hit.groundY
        fx.data = s
    }

    override fun finish(fx: HitFx) {
        val s = fx.data
        if (s is State && pool.size < POOL) {
            pool.push(s)
        }
        fx.data = null
    }

    override fun passes(fx: HitFx): Int {
        val solid = if (material.get().translucent(finish.get())) FxPass.TRANSLUCENT.bit() else FxPass.SOLID.bit()
        val p = fx.progress()
        val light = glint.get() && !fx.lod && p >= WHIP && p <= max(HOLD, LOCK + CLICK)
        return if (light) solid or FxPass.GLOW.bit() else solid
    }

    private fun measure(fx: HitFx) {
        n = min(MAX_LINKS, links.getInt())
        radius = fx.hit.width * 0.5 + 0.06
        val want = 0.15 * linkSize.getFloat() / 100.0 * (0.85 + 0.15 * scale(fx))
        val round = TWO_PI * radius
        turns = max(1, min(MAX_TURNS, Math.round(n * PITCH * want / round).toInt()))
        link = turns * round / (n * PITCH)
        coil = if (turns > 1) link * LINK_WIDTH * 1.15 else 0.0
    }

    private fun height(fx: HitFx): Double = when (wrapHeight.get()) {
        WrapHeight.IMPACT -> max(fx.hit.height * 0.4, min(fx.hit.height * 0.75, fx.hit.offY))
        WrapHeight.WAIST -> fx.hit.height * 0.45
        else -> fx.hit.height * 0.68
    }

    private fun frame(fx: HitFx, k: Int, chains: Int) {
        val b = fx.basis
        val tip = 0.32 + max(0.0, -b.fy) * 0.5
        val st = sin(tip)
        var nx = b.fx * st
        var ny = cos(tip) + b.fy * st
        var nz = b.fz * st
        if (chains == 2) {
            val a = (if (k == 0) 1.0 else -1.0) * Math.toRadians(35.0)
            val c = cos(a)
            val s = sin(a)
            val dot = nx * b.fx + ny * b.fy + nz * b.fz
            val cx = b.fy * nz - b.fz * ny
            val cy = b.fz * nx - b.fx * nz
            val cz = b.fx * ny - b.fy * nx
            nx = nx * c + cx * s + b.fx * dot * (1.0 - c)
            ny = ny * c + cy * s + b.fy * dot * (1.0 - c)
            nz = nz * c + cz * s + b.fz * dot * (1.0 - c)
        }
        val nl = sqrt(nx * nx + ny * ny + nz * nz)
        loop.fx = nx / nl
        loop.fy = ny / nl
        loop.fz = nz / nl
        val d2 = -b.fx * loop.fx + -b.fy * loop.fy + -b.fz * loop.fz
        var tx = -b.fx - loop.fx * d2
        var ty = -b.fy - loop.fy * d2
        var tz = -b.fz - loop.fz * d2
        var tl = sqrt(tx * tx + ty * ty + tz * tz)
        if (tl < 1.0E-6) {
            tx = -b.rx
            ty = -b.ry
            tz = -b.rz
            tl = 1.0
        }
        loop.rx = tx / tl
        loop.ry = ty / tl
        loop.rz = tz / tl
        loop.ux = loop.fy * loop.rz - loop.fz * loop.ry
        loop.uy = loop.fz * loop.rx - loop.fx * loop.rz
        loop.uz = loop.fx * loop.ry - loop.fy * loop.rx
    }

    private fun at(fx: HitFx, h: Double, a: Double, r: Double, along: Double, out: DoubleArray) {
        val c = cos(a)
        val s = sin(a)
        out[0] = fx.cx() + (loop.rx * c + loop.ux * s) * r + loop.fx * along
        out[1] = fx.anchor.feetY() + h + (loop.ry * c + loop.uy * s) * r + loop.fy * along
        out[2] = fx.cz() + (loop.rz * c + loop.uz * s) * r + loop.fz * along
    }

    private fun start(k: Int): Double = (if (k == 0) 0.5 else -0.5) * TWO_PI * turns / n

    private fun angle(k: Int, u: Double): Double = start(k) + u * TWO_PI * turns / n

    private fun along(u: Double): Double = coil * turns * (0.5 - u / n)

    override fun renderPass(fx: HitFx, f: FxFrame, pass: FxPass) {
        val s = fx.data as State? ?: return
        val p = fx.progress()
        val opacity = fx.alpha() * (1.0f - Easing.smoothstep(FADE, 1.0f, p))
        if (opacity <= 0.003f) {
            return
        }
        val chains = if (fx.crit) 2 else 1
        measure(fx)
        if (pass == FxPass.GLOW) {
            glow(fx, f, p, opacity, chains)
            return
        }
        val custom = material.get() == Material.CUSTOM
        val time = ColorSetting.clock()
        MeshBatch.begin(material.get(), finish.get(), fx.light, RIM, WHITE, true, pass == FxPass.SOLID)
        if (p < HOLD || fx.lod) {
            for (k in 0 until chains) {
                wrapped(fx, f, p, opacity, k, chains, custom, time)
            }
        } else {
            burst(fx, f, s, p, opacity, chains, custom, time)
        }
        if (padlock.get()) {
            lock(fx, f, s, p, opacity, chains, custom, time)
        }
        MeshBatch.end()
    }

    private fun linkColor(custom: Boolean, along: Float, time: Double, a: Float): Int {
        val tint = if (custom) color.getColor(loop(along), time) else WHITE
        val a8 = Math.round(Easing.clamp01(a) * (if (custom) tint ushr 24 else 255).toFloat())
        return (a8 shl 24) or (tint and 0xFFFFFF)
    }

    private fun wrapped(fx: HitFx, f: FxFrame, p: Float, opacity: Float, k: Int, chains: Int, custom: Boolean, time: Double) {
        frame(fx, k, chains)
        val h = height(fx)
        val whip = Easing.outCubic(Easing.clamp01(p / WHIP))
        val snap = Easing.clamp01((p - WHIP) / (LOCK - WHIP))
        val whipping = p < WHIP
        val r = if (whipping) radius * (1.0 + 0.3 * (1.0 - whip) + 0.12) else radius * (1.0 + 0.12 * (1.0 - Easing.outBack(snap, 2.4f)))
        val shown = if (whipping) max(1, ceil((n * whip).toDouble()).toInt()) else n
        val pull = if (whipping) (1.0 - whip) * (1.0 - whip) else 0.0
        at(fx, h, start(k), r, along(0.0), point)
        val ox = fx.ix() - point[0]
        val oy = fx.iy() - point[1]
        val oz = fx.iz() - point[2]
        val glintAt = if (glint.get() && p >= WHIP) Easing.clamp01((p - WHIP) / (HOLD - WHIP)).toDouble() else -1.0
        val quarter = n * 0.25 / turns
        for (i in 0 until shown) {
            val w0 = pull * max(0.0, 1.0 - i / quarter)
            val w1 = pull * max(0.0, 1.0 - (i + 1) / quarter)
            val lead = if (whipping && i >= shown - 2) 1.0 + 0.2 * (1.0 - whip) else 1.0
            at(fx, h, angle(k, i.toDouble()), r * lead, along(i.toDouble()), point)
            at(fx, h, angle(k, (i + 1).toDouble()), r * lead, along((i + 1).toDouble()), point2)
            val x0 = point[0] + ox * w0
            val y0 = point[1] + oy * w0
            val z0 = point[2] + oz * w0
            val x1 = point2[0] + ox * w1
            val y1 = point2[1] + oy * w1
            val z1 = point2[2] + oz * w1
            var g = 0.0f
            if (glintAt >= 0.0) {
                val d = abs(i.toDouble() / n - glintAt)
                g = exp(-(d / 0.07) * (d / 0.07)).toFloat() * 0.95f
            }
            val mx = f.rx((x0 + x1) * 0.5)
            val my = f.ry((y0 + y1) * 0.5)
            val mz = f.rz((z0 + z1) * 0.5)
            val col = linkColor(custom, i.toFloat() / n, time, opacity * fx.keep.cover(mx, my, mz))
            Chains.linkBetween(f.rx(x0), f.ry(y0), f.rz(z0), f.rx(x1), f.ry(y1), f.rz(z1), loop.fx, loop.fy, loop.fz, i % 2 == 1, link, col, g)
        }
    }

    private fun burst(fx: HitFx, f: FxFrame, s: State, p: Float, opacity: Float, chains: Int, custom: Boolean, time: Double) {
        if (!s.burst) {
            breakLoose(fx, s, p, chains)
        }
        val t = ((p - s.burstAt) * fx.life).toDouble()
        val dt = (f.dt / max(0.25f, fx.timeScale)).toDouble()
        for (k in 0 until chains) {
            val rope = s.ropes[k]
            rope.step(dt, s)
            val ax = s.axes[k]
            val sp = s.spin[k]
            for (i in 0 until s.n) {
                val x = f.rx(rope.x(i))
                val y = f.ry(rope.y(i))
                val z = f.rz(rope.z(i))
                rotate(ax, i * 9, sp, i * 4, sp[i * 4 + 3] * (1.0 - exp(-2.0 * t)) * 0.5)
                val col = linkColor(custom, i.toFloat() / s.n, time, opacity * fx.keep.cover(x, y, z))
                Chains.link(x, y, z, R[0], R[1], R[2], R[3], R[4], R[5], R[6], R[7], R[8], link, col, 0.0f)
            }
        }
    }

    private fun breakLoose(fx: HitFx, s: State, p: Float, chains: Int) {
        s.burst = true
        s.burstAt = p
        s.n = n
        s.floor = fx.hit.groundY + link * 0.2
        val b = fx.basis
        val h = height(fx)
        for (k in 0 until chains) {
            frame(fx, k, chains)
            val rope = s.ropes[k]
            rope.reset(n, link * PITCH, fx.cx(), fx.cy(), fx.cz(), 1.0, 0.0, 0.0)
            rope.gravity(FALL)
            val ax = s.axes[k]
            val sp = s.spin[k]
            for (i in 0 until n) {
                val a = angle(k, i + 0.5)
                at(fx, h, a, radius, along(i + 0.5), point)
                rope.place(i, point[0], point[1], point[2])
                rope.loosen(i)
                var ox = point[0] - fx.cx()
                var oz = point[2] - fx.cz()
                val ol = sqrt(ox * ox + oz * oz) + 1.0E-9
                ox /= ol
                oz /= ol
                val c = cos(a)
                val sn = sin(a)
                val tx = -sn * loop.rx + c * loop.ux
                val ty = -sn * loop.ry + c * loop.uy
                val tz = -sn * loop.rz + c * loop.uz
                val id = fx.seed + k * 97 + i
                val kick = 1.6 + 1.2 * hash(id, 3)
                rope.push(i, ox * kick + b.fx * 1.4 + tx * 0.7, 0.3 + hash(id, 5) + b.fy * 0.6, oz * kick + b.fz * 1.4 + tz * 0.7)
                val qx = loop.fx
                val qy = loop.fy
                val qz = loop.fz
                val wx = qy * tz - qz * ty
                val wy = qz * tx - qx * tz
                val wz = qx * ty - qy * tx
                val turned = i % 2 == 1
                ax[i * 9] = tx
                ax[i * 9 + 1] = ty
                ax[i * 9 + 2] = tz
                ax[i * 9 + 3] = if (turned) wx else qx
                ax[i * 9 + 4] = if (turned) wy else qy
                ax[i * 9 + 5] = if (turned) wz else qz
                ax[i * 9 + 6] = if (turned) -qx else wx
                ax[i * 9 + 7] = if (turned) -qy else wy
                ax[i * 9 + 8] = if (turned) -qz else wz
                val hx = hash(id, 7) - 0.5
                val hy = hash(id, 11) - 0.5
                val hz = hash(id, 13) - 0.5
                val hl = sqrt(hx * hx + hy * hy + hz * hz) + 1.0E-9
                sp[i * 4] = hx / hl
                sp[i * 4 + 1] = hy / hl
                sp[i * 4 + 2] = hz / hl
                sp[i * 4 + 3] = 8.0 + 10.0 * hash(id, 17)
            }
        }
        lockAt(fx, chains)
        s.lx = point[0]
        s.ly = point[1]
        s.lz = point[2]
        s.lvx = b.fx * 1.2 - loop.rx * 0.6
        s.lvy = 2.2
        s.lvz = b.fz * 1.2 - loop.rz * 0.6
    }

    private fun lockSize(fx: HitFx, chains: Int): Double = (if (chains == 2) 0.2 else 0.14) * (0.85 + 0.15 * scale(fx)) * linkSize.getFloat() / 100.0

    private fun lockAt(fx: HitFx, chains: Int) {
        frame(fx, 0, chains)
        at(fx, height(fx), 0.0, radius, along(n.toDouble()), point)
        point[1] = point[1] - lockSize(fx, chains) * 0.75
    }

    private fun lock(fx: HitFx, f: FxFrame, s: State, p: Float, opacity: Float, chains: Int, custom: Boolean, time: Double) {
        val from = WHIP * 0.85f
        if (p < from) {
            return
        }
        val size = lockSize(fx, chains)
        var hx = -fx.basis.fx
        var hz = -fx.basis.fz
        var hl = sqrt(hx * hx + hz * hz)
        if (hl < 1.0E-6) {
            hx = -fx.basis.ux
            hz = -fx.basis.uz
            hl = sqrt(hx * hx + hz * hz) + 1.0E-9
        }
        hx /= hl
        hz /= hl
        if (p < HOLD || !s.burst) {
            val rise = Easing.outBack(Easing.clamp01((p - from) / 0.08f), 2.0f)
            val open = if (p < LOCK) 1.0 - Easing.clamp01((p - WHIP) / (LOCK - WHIP)) else 0.0
            lockAt(fx, chains)
            val x = f.rx(point[0])
            val y = f.ry(point[1])
            val z = f.rz(point[2])
            val col = linkColor(custom, 0.0f, time, opacity * fx.keep.cover(x, y, z))
            val g = if (glint.get()) 0.08f + 0.5f * click(p) else 0.08f
            Chains.padlock(x, y, z, hx, 0.0, hz, 0.0, 1.0, 0.0, size * rise, open, col, g)
            return
        }
        val t = ((p - s.burstAt) * fx.life).toDouble()
        val open = Easing.outCubic(Easing.clamp01(t / 0.04)).toDouble()
        val y = max(fx.hit.groundY + size * 0.45, s.ly + s.lvy * t - 10.0 * t * t)
        val ang = min(t, 0.3) * 7.0
        val c = cos(ang)
        val sn = sin(ang)
        val x = f.rx(s.lx + s.lvx * t)
        val z = f.rz(s.lz + s.lvz * t)
        val ry = f.ry(y)
        val col = linkColor(custom, 0.0f, time, opacity * fx.keep.cover(x, ry, z))
        Chains.padlock(x, ry, z, hx * c, -sn, hz * c, hx * sn, c, hz * sn, size, open, col, 0.08f)
    }

    private fun glow(fx: HitFx, f: FxFrame, p: Float, opacity: Float, chains: Int) {
        if (fx.lod || p < WHIP) {
            return
        }
        val col = if (material.get() == Material.CUSTOM) color.getColor(0.5f) else material.get().swatch()
        if (p <= HOLD) {
            val gp = Easing.clamp01((p - WHIP) / (HOLD - WHIP)).toDouble()
            val k8 = opacity * sin(PI * gp).toFloat()
            for (k in 0 until chains) {
                frame(fx, k, chains)
                val u = gp * n
                at(fx, height(fx), angle(k, u), radius, along(u), point)
                val x = f.rx(point[0])
                val y = f.ry(point[1])
                val z = f.rz(point[2])
                Vfx.sprite(Textures.FLARE, x, y, z, link * 2.2, (gp * 6.0).toFloat(), core(col, 0.9f * k8))
                Vfx.sprite(Textures.GLOW, x, y, z, link * 2.5, 0.0f, alpha(col, 0.35f * k8))
            }
        }
        val click = click(p)
        if (click > 0.0f && padlock.get() && !Core.instance!!.isReduceFlashing) {
            lockAt(fx, chains)
            Vfx.sprite(Textures.SPARK, f.rx(point[0]), f.ry(point[1]), f.rz(point[2]), link * 1.8, 0.0f, core(col, 0.8f * opacity * click))
        }
    }

    override fun stateForTest(fx: HitFx): String? {
        val s = fx.data as State? ?: return null
        measure(fx)
        val chains = if (fx.crit) 2 else 1
        val sb = StringBuilder(
            String.format(
                Locale.ROOT,
                "%s, wrap %.2f up (%s), radius %.2f, %d x %d links of %.3f, %d turn(s)",
                material.get().displayName(),
                height(fx),
                wrapHeight.get().displayName(),
                radius,
                chains,
                n,
                link,
                turns,
            ),
        )
        if (s.burst) {
            var grounded = 0
            var lowest = Double.MAX_VALUE
            for (k in 0 until chains) {
                for (i in 0 until s.n) {
                    val above = s.ropes[k].y(i) - s.floor
                    lowest = min(lowest, above)
                    if (above < 0.03) {
                        grounded++
                    }
                }
            }
            sb.append(String.format(Locale.ROOT, "; burst: %d of %d links on the ground, the lowest %.3f above it", grounded, chains * s.n, lowest))
        } else {
            sb.append(if (fx.progress() < LOCK) "; whipping round" else "; locked")
        }
        return sb.toString()
    }

    enum class WrapHeight(private val label: String, private val details: String) : Displayable {
        IMPACT("Impact point", "At the height you hit, on the torso"),
        CHEST("Chest", "Round the chest"),
        WAIST("Waist", "Round the waist"),
        ;

        override fun displayName(): String = label

        override fun description(): String = details
    }

    private class State : Surface {
        val ropes = arrayOf(Chains.Rope(), Chains.Rope())
        val axes = Array(2) { DoubleArray(MAX_LINKS * 9) }
        val spin = Array(2) { DoubleArray(MAX_LINKS * 4) }
        var burst = false
        var burstAt = 0.0f
        var n = 0
        var lx = 0.0
        var ly = 0.0
        var lz = 0.0
        var lvx = 0.0
        var lvy = 0.0
        var lvz = 0.0
        var floor = 0.0

        override fun at(x: Double, y: Double, z: Double): Double = floor
    }

    private companion object {
        private const val WHIP = 0.21428573f
        private const val LOCK = 0.35714287f
        private const val HOLD = 0.5f
        private const val FADE = 0.86f
        private const val CLICK = 0.05f
        private const val RIM = 0.16f
        private const val MAX_LINKS = 36
        private const val MAX_TURNS = 3
        private const val POOL = 8
        private const val FALL = 44.0
        private const val LINK_WIDTH = 0.54
        private const val PITCH = 0.72
        private const val GILT = 0xFFE8B84A.toInt()
        private const val WHITE = 0xFFFFFFFF.toInt()
        private val R = DoubleArray(9)

        private fun rotate(ax: DoubleArray, o: Int, sp: DoubleArray, q: Int, ang: Double) {
            val kx = sp[q]
            val ky = sp[q + 1]
            val kz = sp[q + 2]
            val c = cos(ang)
            val s = sin(ang)
            for (v in 0 until 3) {
                val x = ax[o + v * 3]
                val y = ax[o + v * 3 + 1]
                val z = ax[o + v * 3 + 2]
                val d = kx * x + ky * y + kz * z
                R[v * 3] = x * c + (ky * z - kz * y) * s + kx * d * (1.0 - c)
                R[v * 3 + 1] = y * c + (kz * x - kx * z) * s + ky * d * (1.0 - c)
                R[v * 3 + 2] = z * c + (kx * y - ky * x) * s + kz * d * (1.0 - c)
            }
        }

        private fun click(p: Float): Float = 1.0f - Easing.clamp01(abs(p - LOCK) / CLICK)

        private fun hash(a: Int, b: Int): Double {
            var h = (a * 668265261) xor ((b + 374761393) * -1640531535)
            h = h xor (h ushr 15)
            h *= -2048144789
            h = h xor (h ushr 13)
            return (h ushr 8).toDouble() / 1.6777216E7
        }
    }
}
