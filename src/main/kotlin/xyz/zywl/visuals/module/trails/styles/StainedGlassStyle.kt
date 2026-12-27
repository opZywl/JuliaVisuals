/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.trails.styles

import java.util.Arrays
import java.util.IdentityHashMap
import java.util.Locale
import java.util.function.BooleanSupplier

import xyz.zywl.visuals.fx.Rng
import xyz.zywl.visuals.fx.kit.Glass
import xyz.zywl.visuals.fx.pass.FxPass
import xyz.zywl.visuals.fx.trail.TrailAnchor
import xyz.zywl.visuals.module.trails.GroundLayout
import xyz.zywl.visuals.module.trails.PlayerTrail
import xyz.zywl.visuals.module.trails.TrailFrame
import xyz.zywl.visuals.module.trails.TrailStyle
import xyz.zywl.visuals.module.trails.TrailStyleBase
import xyz.zywl.visuals.module.trails.TrailsModule
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.render.RenderState
import xyz.zywl.visuals.render.Textures
import xyz.zywl.visuals.render.Vfx
import xyz.zywl.visuals.setting.BooleanSetting
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.Displayable
import xyz.zywl.visuals.setting.ModeSetting
import xyz.zywl.visuals.setting.Setting
import xyz.zywl.visuals.setting.SliderSetting

class StainedGlassStyle(module: TrailsModule) : TrailStyleBase(
    module, TrailStyle.STAINED_GLASS, spec().color("Glass 1", -13935399).signature(-9794305).length(1.6).anchor(TrailAnchor.FEET, true).fade(TrailStyleBase.FadeCurve.LATE)
) {
    @JvmField val glassColors: ModeSetting<Glass.GlassColors>
    @JvmField val glass2: ColorSetting
    @JvmField val glass3: ColorSetting
    @JvmField val lead: ColorSetting
    @JvmField val variant: ModeSetting<Variant>
    @JvmField val height: SliderSetting
    @JvmField val cellSize: SliderSetting
    @JvmField val leadWidth: SliderSetting
    @JvmField val glassOpacity: SliderSetting
    @JvmField val groundLight: BooleanSetting
    @JvmField val motes: BooleanSetting
    private val cells = Glass.periodic(10, 5743078L, 2.0, 1.0)
    private val minU = DoubleArray(10)
    private val maxU = DoubleArray(10)
    private val minV = DoubleArray(10)
    private val maxV = DoubleArray(10)
    private val palette = IntArray(4)
    private val rng = Rng()
    private val wallsOf = IdentityHashMap<PlayerTrail, Array<Wall?>>()
    private val pu = DoubleArray(40)
    private val pv = DoubleArray(40)
    private val qu = DoubleArray(40)
    private val qv = DoubleArray(40)
    private val mx = DoubleArray(41)
    private val my = DoubleArray(41)
    private val mz = DoubleArray(41)
    private var drawnCells = 0
    private var droppingCells = 0
    private var counting = false

    init {
        lead = signatureColor("leadColor", "Lead", "The lead lines between the cells.", -15066594, -12961212)
        glass3 = signatureColor("glass3Color", "Glass 3", "The third glass color (Tinted).", -868018, -6496)
        glass2 = signatureColor("glass2Color", "Glass 2", "The second glass color (Tinted).", -4184513, -38273)
        glassColors = setting(ModeSetting<Glass.GlassColors>("stained_glass.glassColors", "Glass Colors", "Cathedral: ruby, sapphire, emerald and gold. Tinted: the three glass colors.", Glass.GlassColors::class.java, Glass.GlassColors.CATHEDRAL).style(ModeSetting.Style.CHIPS))
        glassColors.group<ModeSetting<Glass.GlassColors>>("Colors")
        val tinted = BooleanSupplier { glassColors.get() == Glass.GlassColors.TINTED }
        color.visibleWhen<Setting>(tinted)
        glass2.visibleWhen<Setting>(tinted)
        glass3.visibleWhen<Setting>(tinted)
        doesNotApply(size, taper)
        variant = setting(ModeSetting<Variant>("stained_glass.variant", "Variant", "A low wall standing along your path, or a band lying on the ground.", Variant::class.java, Variant.WALL).style(ModeSetting.Style.CHIPS))
        height = setting(SliderSetting("stained_glass.height", "Height", "How tall the wall stands (Floor: how wide the band is).", 0.2, 2.0, 0.7, 0.05).unit(" blocks"))
        cellSize = setting(SliderSetting("stained_glass.cellSize", "Cell Size", "How big the glass cells are.", 50.0, 150.0, 100.0, 5.0).unit("%"))
        leadWidth = setting(SliderSetting("stained_glass.leadWidth", "Lead Width", "How wide the lead lines are.", 50.0, 200.0, 100.0, 5.0).unit("%"))
        glassOpacity = setting(SliderSetting("stained_glass.glassOpacity", "Glass Opacity", "How solid the glass looks.", 40.0, 100.0, 75.0, 1.0).unit("%"))
        groundLight = setting(BooleanSetting("stained_glass.groundLight", "Ground Light", "Colored light falls on the ground on both sides.", true))
        motes = setting(BooleanSetting("stained_glass.motes", "Motes", "Dust motes drift slowly up in the light.", false))
        for (c in 0 until cells.n) {
            var a0 = Double.MAX_VALUE
            var a1 = -1.7976931348623157E308
            var b0 = Double.MAX_VALUE
            var b1 = -1.7976931348623157E308
            for (k in cells.start[c] until cells.start[c] + cells.count[c]) {
                a0 = Math.min(a0, cells.u[k])
                a1 = Math.max(a1, cells.u[k])
                b0 = Math.min(b0, cells.v[k])
                b1 = Math.max(b1, cells.v[k])
            }
            minU[c] = a0
            maxU[c] = a1
            minV[c] = b0
            maxV[c] = b1
        }
    }

    protected override fun addLookTargets(out: MutableList<SliderSetting>) {
        out.add(height)
        out.add(glassOpacity)
    }

    override fun worksOnShots(): Boolean = false

    override fun passes(): Int {
        return FxPass.TRANSLUCENT.bit() or FxPass.GLOW.bit()
    }

    override fun update(f: TrailFrame) {
        super.update(f)
        if (!wallsOf.isEmpty()) {
            val it = wallsOf.entries.iterator()
            while (it.hasNext()) {
                var seen = -1.0
                var scene: TrailFrame? = null
                for (w in it.next().value) {
                    if (w == null) continue
                    seen = Math.max(seen, w.seen)
                    scene = w.scene
                }
                if (scene !== f || !(f.now - seen > 2.0)) continue
                it.remove()
            }
        }
    }

    override fun renderPass(p: PlayerTrail, f: TrailFrame, pass: FxPass) {
        val s = p.shape
        if (s == null || s.runs == 0) {
            return
        }
        var slots = wallsOf.get(p)
        if (slots == null) {
            slots = arrayOfNulls<Wall>(4)
            wallsOf.put(p, slots)
        }
        val slot = p.side * 2 + (if (p.ghost) 1 else 0)
        if (slots[slot] == null) {
            slots[slot] = Wall()
        }
        val w = slots[slot]!!
        w.seen = f.now
        w.scene = f
        if (pass == FxPass.GLOW) {
            if (w.stamp == f.now) {
                RenderState.additive()
                light(w)
            }
            return
        }
        counting = p.self && !p.ghost && !f.preview
        if (counting) {
            droppingCells = 0
            drawnCells = 0
        }
        w.stamp = f.now
        w.cells = 0
        w.points = 0
        w.floor = variant.get() == Variant.FLOOR
        w.even = !p.self
        palette(f)
        val head = traveledAtHead(p)
        val step = if (p.reduced) 0.3 else if (p.self) 0.125 else 0.2
        RenderState.translucent(false)
        for (k in 0 until s.runs) {
            if (GroundLayout.lay(this, p, f, k, head, 1.0f, step) < 2 || GroundLayout.pieces <= 0) continue
            wall(p, f, w, head, Math.max(0.001f, s.length))
        }
        leads(w, 0.035 * leadWidth.getFloat().toDouble() / 100.0 * 0.5, slotColor(lead, 0.5f, f.colorTime) or ALPHA_MASK)
        if (motes.get() && !p.reduced && !p.ghost && spawnPass(pass)) {
            motes(p, f)
        }
    }

    private fun palette(f: TrailFrame) {
        if (tint != 0) {
            for (i in 0 until 4) {
                palette[i] = ColorUtil.shade(tint or ALPHA_MASK, 0.7f + 0.1f * i.toFloat())
            }
        } else if (glassColors.get() == Glass.GlassColors.TINTED) {
            Glass.tinted(color.getColor(0.5f, f.colorTime), glass2.getColor(0.5f, f.colorTime), glass3.getColor(0.5f, f.colorTime), palette)
        } else {
            System.arraycopy(Glass.CATHEDRAL_SET, 0, palette, 0, 4)
        }
        if (light < 0.999f) {
            for (i in 0 until 4) {
                palette[i] = ColorUtil.shade(palette[i], light)
            }
        }
    }

    private fun wall(p: PlayerTrail, f: TrailFrame, w: Wall, head: Double, total: Float) {
        val floor = w.floor
        val unit = 0.75 * cellSize.getFloat().toDouble() / 100.0
        val hb = (height.getFloat() * p.widthScale).toDouble()
        val hu = hb / unit
        val u0 = GroundLayout.DIST[0] / unit
        val u1 = GroundLayout.DIST[GroundLayout.n - 1] / unit
        val ku0 = Math.floor(u0 / 2.0).toLong() - 1L
        val ku1 = Math.floor(u1 / 2.0).toLong() + 1L
        val kv1 = Math.floor(hu / 1.0).toInt() + 1
        val tintedGlass1 = tint == 0 && glassColors.get() == Glass.GlassColors.TINTED
        val patches = groundLight.get() && !p.reduced && !floor
        val opacityK = glassOpacity.getFloat() / 100.0f
        w.spread = 0.3 + 0.2 * hb
        w.size = 0.5 + 0.25 * hb
        for (ku in ku0..ku1) {
            val ou = ku.toDouble() * 2.0
            for (kv in -1..kv1) {
                val ov = kv.toDouble() * 1.0
                for (c in 0 until cells.n) {
                    if (maxU[c] + ou <= u0 || minU[c] + ou >= u1 || maxV[c] + ov <= 0.0 || minV[c] + ov >= hu) continue
                    val np = clip(c, ou, ov, u0, u1, hu)
                    if (np < 3) continue
                    var cu = 0.0
                    var cv = 0.0
                    for (k in 0 until np) {
                        cu += pu[k]
                        cv += pv[k]
                    }
                    cv /= np.toDouble()
                    cu /= np.toDouble()
                    val dc = cu * unit
                    val qc = GroundLayout.indexAt(dc)
                    val piece = GroundLayout.PIECE[qc]
                    if (piece < 0 || GroundLayout.PIECE[qc + 1] != piece) continue
                    val share = ((head - dc) / total.toDouble()).toFloat()
                    val id = (ku * 31L + kv.toLong() * 977L + c.toLong() * 7919L).toInt()
                    val t0 = 0.62f + 0.3f * Rng.hash(id, 5)
                    val dark = Easing.smoothstep(t0, t0 + 0.06f, share)
                    val drop = Easing.clamp01((share - t0 - 0.06f) / 0.12f)
                    if (drop >= 1.0f) continue
                    val fall = (drop * drop).toDouble() * 0.9
                    val tip = drop.toDouble() * 0.9 * (if (Rng.hash(id, 7) < 0.5f) -1 else 1).toDouble()
                    if (!place(np, cu, cv, tip, unit, hb, head, floor, piece, fall)) continue
                    val a = alphaAt(dc) * (1.0f - drop)
                    if (a <= 0.01f) continue
                    var col = palette[cells.color[c]]
                    if (tintedGlass1 && cells.color[c] == 1) {
                        col = colorAt(Easing.clamp01(share), Easing.clamp01(share), 0.0f, f.colorTime, 0.0f)
                    }
                    col = ColorUtil.shade(col, 1.0f - 0.75f * dark) or ALPHA_MASK
                    glass(np, ou, ov, ColorUtil.mulAlpha(col, a * opacityK))
                    keep(w, np, col, a, patches && drop <= 0.0f && cv * unit <= 0.4, qc)
                    if (!counting) continue
                    ++drawnCells
                    if (!(drop > 0.0f)) continue
                    ++droppingCells
                }
            }
        }
    }

    private fun clip(c: Int, ou: Double, ov: Double, u0: Double, u1: Double, hu: Double): Int {
        var n = Math.min(40, cells.count[c])
        for (k in 0 until n) {
            pu[k] = cells.u[cells.start[c] + k] + ou
            pv[k] = cells.v[cells.start[c] + k] + ov
        }
        n = clipSide(n, 1.0, 0.0, -u0)
        n = clipSide(n, -1.0, 0.0, u1)
        n = clipSide(n, 0.0, 1.0, 0.0)
        return clipSide(n, 0.0, -1.0, hu)
    }

    private fun clipSide(n: Int, a: Double, b: Double, d: Double): Int {
        if (n < 3) {
            return n
        }
        var m = 0
        for (k in 0 until n) {
            val kn = (k + 1) % n
            val e0 = a * pu[k] + b * pv[k] + d
            val e1 = a * pu[kn] + b * pv[kn] + d
            if (e0 >= 0.0 && m < 40) {
                qu[m] = pu[k]
                qv[m] = pv[k]
                ++m
            }
            if ((e0 < 0.0) == (e1 < 0.0) || m >= 40) continue
            val t = e0 / (e0 - e1)
            qu[m] = pu[k] + (pu[kn] - pu[k]) * t
            qv[m] = pv[k] + (pv[kn] - pv[k]) * t
            ++m
        }
        System.arraycopy(qu, 0, pu, 0, m)
        System.arraycopy(qv, 0, pv, 0, m)
        return m
    }

    private fun place(np: Int, cu: Double, cv: Double, tip: Double, unit: Double, hb: Double, head: Double, floor: Boolean, piece: Int, fall: Double): Boolean {
        val ct = Math.cos(tip)
        val st = Math.sin(tip)
        var k = 0
        while (k <= np) {
            var u = if (k == np) cu else pu[k]
            var v = if (k == np) cv else pv[k]
            if (tip != 0.0) {
                val du = u - cu
                val dv = v - cv
                u = cu + du * ct - dv * st
                v = cv + du * st + dv * ct
            }
            if (!map(u, v, unit, hb, head, floor, piece, k)) {
                return false
            }
            val n = k++
            my[n] = my[n] - fall
        }
        return true
    }

    private fun map(u: Double, v: Double, unit: Double, hb: Double, head: Double, floor: Boolean, piece: Int, i: Int): Boolean {
        val d = u * unit
        val q = GroundLayout.indexAt(d)
        if (GroundLayout.PIECE[q] != piece || GroundLayout.PIECE[q + 1] != piece) {
            return false
        }
        val b = GroundLayout.DIST[q + 1]
        val a = GroundLayout.DIST[q]
        val t = if (b - a > 1.0E-9) Math.max(0.0, Math.min(1.0, (d - a) / (b - a))) else 0.0
        val x = GroundLayout.X[q] + (GroundLayout.X[q + 1] - GroundLayout.X[q]) * t
        val z = GroundLayout.Z[q] + (GroundLayout.Z[q + 1] - GroundLayout.Z[q]) * t
        val ground = GroundLayout.GROUND[q] + (GroundLayout.GROUND[q + 1] - GroundLayout.GROUND[q]) * t
        val h = v * unit
        if (floor) {
            val sx = GroundLayout.SIDE_X[q] + (GroundLayout.SIDE_X[q + 1] - GroundLayout.SIDE_X[q]) * t
            val sz = GroundLayout.SIDE_Z[q] + (GroundLayout.SIDE_Z[q + 1] - GroundLayout.SIDE_Z[q]) * t
            val across = h - hb * 0.5
            mx[i] = x + sx * across
            my[i] = ground + 0.012
            mz[i] = z + sz * across
        } else {
            val rise = Easing.smoothstep(0.0f, 0.6f, (head - d).toFloat()).toDouble()
            mx[i] = x
            my[i] = ground + h - (1.0 - rise) * (hb + 0.05)
            mz[i] = z
        }
        return true
    }

    private fun glass(np: Int, ou: Double, ov: Double, col: Int) {
        val tex = Glass.texture()
        val u0 = (pu[0] - ou) * 2.0
        val v0 = (pv[0] - ov) * 2.0
        var k = 1
        while (k + 1 < np) {
            val k2 = k + 1
            val k3 = Math.min(np - 1, k + 2)
            Vfx.quadUV(tex, mx[0], my[0], mz[0], u0, v0, col, mx[k], my[k], mz[k], (pu[k] - ou) * 2.0, (pv[k] - ov) * 2.0, col, mx[k2], my[k2], mz[k2], (pu[k2] - ou) * 2.0, (pv[k2] - ov) * 2.0, col, mx[k3], my[k3], mz[k3], (pu[k3] - ou) * 2.0, (pv[k3] - ov) * 2.0, col)
            k += 2
        }
    }

    private fun leads(w: Wall, hw: Double, leadCol: Int) {
        val lift = if (w.floor) 0.002 else 0.0
        for (c in 0 until w.cells) {
            val at = w.start[c]
            val np = w.count[c]
            val col = ColorUtil.mulAlpha(leadCol, Math.min(1.0f, w.alpha[c] * 1.15f))
            val nx = if (w.floor) 0.0 else w.nx[c]
            val ny = if (w.floor) 1.0 else 0.0
            val nz = if (w.floor) 0.0 else w.nz[c]
            for (k in 0 until np) {
                val i2 = at + (k + 1) % np
                val i = at + k
                var ex = w.x[i2] - w.x[i]
                var ey = w.y[i2] - w.y[i]
                var ez = w.z[i2] - w.z[i]
                val el = Math.sqrt(ex * ex + ey * ey + ez * ez)
                if (el < 1.0E-6) continue
                ey /= el
                ez /= el
                var wx = ey * nz - ez * ny
                ex /= el
                var wy = ez * nx - ex * nz
                var wz = ex * ny - ey * nx
                val wl = Math.sqrt(wx * wx + wy * wy + wz * wz)
                if (wl < 1.0E-6) continue
                wx *= hw / wl
                wy *= hw / wl
                wz *= hw / wl
                val ax = w.x[i] - ex * hw
                val ay = w.y[i] - ey * hw + lift
                val az = w.z[i] - ez * hw
                val bx = w.x[i2] + ex * hw
                val by = w.y[i2] + ey * hw + lift
                val bz = w.z[i2] + ez * hw
                Vfx.quadUV(Textures.WHITE, ax - wx, ay - wy, az - wz, 0.5, 0.5, col, bx - wx, by - wy, bz - wz, 0.5, 0.5, col, bx + wx, by + wy, bz + wz, 0.5, 0.5, col, ax + wx, ay + wy, az + wz, 0.5, 0.5, col)
            }
        }
    }

    private fun keep(w: Wall, np: Int, col: Int, a: Float, lights: Boolean, q: Int) {
        val c = w.add(np)
        val at = w.start[c]
        for (k in 0..np) {
            w.x[at + k] = mx[k]
            w.y[at + k] = my[k]
            w.z[at + k] = mz[k]
        }
        w.color[c] = col
        w.alpha[c] = a
        w.nx[c] = GroundLayout.SIDE_X[q]
        w.nz[c] = GroundLayout.SIDE_Z[q]
        if (lights) {
            w.gx[c] = mx[np]
            w.gy[c] = GroundLayout.GROUND[q] + 0.02
            w.gz[c] = mz[np]
            w.sx[c] = GroundLayout.SIDE_X[q]
            w.sz[c] = GroundLayout.SIDE_Z[q]
        } else {
            w.gy[c] = Double.NaN
        }
    }

    private fun light(w: Wall) {
        val glowAmount = glow.getFloat() / 100.0f
        if (glowAmount <= 0.005f) {
            return
        }
        var k = glowAmount * (if (w.floor) 0.55f else 0.3f)
        for (c in 0 until w.cells) {
            val at = w.start[c]
            val np = w.count[c]
            val mid = at + np
            val a = w.alpha[c] * k
            if (a <= 0.005f) continue
            val col = w.color[c]
            if (w.even) {
                val even = ColorUtil.mulAlpha(col, a * 0.7f)
                var i = 1
                while (i + 1 < np) {
                    val i2 = i + 1
                    val i3 = Math.min(np - 1, i + 2)
                    Vfx.quadUV(Textures.WHITE, w.x[at], w.y[at], w.z[at], 0.5, 0.5, even, w.x[at + i], w.y[at + i], w.z[at + i], 0.5, 0.5, even, w.x[at + i2], w.y[at + i2], w.z[at + i2], 0.5, 0.5, even, w.x[at + i3], w.y[at + i3], w.z[at + i3], 0.5, 0.5, even)
                    i += 2
                }
                continue
            }
            val center = ColorUtil.mulAlpha(col, a)
            val edge = ColorUtil.mulAlpha(col, a * 0.4f)
            for (i in 0 until np) {
                val i2 = (i + 1) % np
                Vfx.quadUV(Textures.WHITE, w.x[mid], w.y[mid], w.z[mid], 0.5, 0.5, center, w.x[at + i], w.y[at + i], w.z[at + i], 0.5, 0.5, edge, w.x[at + i2], w.y[at + i2], w.z[at + i2], 0.5, 0.5, edge, w.x[at + i2], w.y[at + i2], w.z[at + i2], 0.5, 0.5, edge)
            }
        }
        for (c in 0 until w.cells) {
            if (w.gy[c].isNaN()) continue
            val patch = ColorUtil.mulAlpha(w.color[c], w.alpha[c] * glowAmount * 0.3f)
            for (side in -1..1 step 2) {
                Glass.patch(w.gx[c] + w.sx[c] * w.spread * side.toDouble(), w.gy[c], w.gz[c] + w.sz[c] * w.spread * side.toDouble(), w.size.toFloat(), patch)
            }
        }
    }

    private fun motes(p: PlayerTrail, f: TrailFrame) {
        val due = piecesDue(p, 1.2, 2)
        if (due == 0 || GroundLayout.n < 2) {
            return
        }
        val pool = f.pieces(type)
        val hb = height.getFloat().toDouble()
        for (i in 0 until due) {
            if (module.piecesFull(f)) break
            rng.seed((f.now * 3917.0).toInt() + i * 113 + p.entityId * 19)
            val q = (rng.next() * (GroundLayout.n - 1).toFloat()).toInt()
            if (GroundLayout.GROUND[q].isNaN()) continue
            val side = rng.signed().toDouble() * 0.4
            val x = GroundLayout.X[q] + GroundLayout.SIDE_X[q] * side + f.viewX
            val y = GroundLayout.GROUND[q] + rng.next().toDouble() * hb + f.viewY
            val z = GroundLayout.Z[q] + GroundLayout.SIDE_Z[q] * side + f.viewZ
            pool.spawn(3, x, y, z, rng.signed() * 0.05f, 0.08f + rng.next() * 0.08f, rng.signed() * 0.05f, 1.6f + rng.next(), 0.025f + rng.next() * 0.02f).alpha(0.7f * opacity.getFloat() / 100.0f * p.alpha).flags(2).color(palette[(rng.next() * 4.0f).toInt() and 3]).wind(0.5f)
        }
    }

    override fun renderPiecesPass(f: TrailFrame, pass: FxPass) {
        if (pass != FxPass.GLOW) {
            return
        }
        val pool = f.piecesIfAny(type)
        if (pool != null) {
            pool.render(f.viewX, f.viewY, f.viewZ)
        }
    }

    override fun stateForTest(): String {
        return String.format(Locale.ROOT, "%s, %s, height %.2f, cells %.0f%%, lead %.0f%%, glass %.0f%%, ground light %s, motes %s; drawn: %d cell(s), %d dropping out", variant.get().displayName(), glassColors.get().displayName(), height.getFloat(), cellSize.getFloat(), leadWidth.getFloat(), glassOpacity.getFloat(), if (groundLight.get()) "on" else "off", if (motes.get()) "on" else "off", drawnCells, droppingCells)
    }

    enum class Variant(private val displayName: String, private val description: String) : Displayable {
        WALL("Wall", "A low wall of glass standing along your path"),
        FLOOR("Floor", "A band of glass lying on the ground, lit from below");

        override fun displayName(): String = displayName

        override fun description(): String = description
    }

    private class Wall {
        var stamp = -1.0
        var seen = 0.0
        var scene: TrailFrame? = null
        var cells = 0
        var points = 0
        var floor = false
        var even = false
        var start = IntArray(64)
        var count = IntArray(64)
        var color = IntArray(64)
        var alpha = FloatArray(64)
        var nx = DoubleArray(64)
        var nz = DoubleArray(64)
        var gx = DoubleArray(64)
        var gy = DoubleArray(64)
        var gz = DoubleArray(64)
        var sx = DoubleArray(64)
        var sz = DoubleArray(64)
        var spread = 0.0
        var size = 0.0
        var x = DoubleArray(512)
        var y = DoubleArray(512)
        var z = DoubleArray(512)

        fun add(n: Int): Int {
            if (cells == start.size) {
                val cap = cells * 2
                start = Arrays.copyOf(start, cap)
                count = Arrays.copyOf(count, cap)
                color = Arrays.copyOf(color, cap)
                alpha = Arrays.copyOf(alpha, cap)
                nx = Arrays.copyOf(nx, cap)
                nz = Arrays.copyOf(nz, cap)
                gx = Arrays.copyOf(gx, cap)
                gy = Arrays.copyOf(gy, cap)
                gz = Arrays.copyOf(gz, cap)
                sx = Arrays.copyOf(sx, cap)
                sz = Arrays.copyOf(sz, cap)
            }
            if (points + n + 1 > x.size) {
                val cap = Math.max(x.size * 2, points + n + 1)
                x = Arrays.copyOf(x, cap)
                y = Arrays.copyOf(y, cap)
                z = Arrays.copyOf(z, cap)
            }
            val c = cells++
            start[c] = points
            count[c] = n
            points += n + 1
            return c
        }
    }

    private companion object {
        const val ALPHA_MASK = -0x1000000
        const val TILE_U = 2.0
        const val TILE_V = 1.0
        const val UNIT = 0.75
        const val CELLS = 10
        const val SEED = 5743078L
        const val MOTTLE = 2.0
        const val STEP = 0.125
        const val OTHERS_STEP = 0.2
        const val FAR_STEP = 0.3
        const val LEAD = 0.035
        const val RISE = 0.6
        const val LIT_BELOW = 0.4
        const val MAX_POLY = 40
        const val MOTE_WIND = 0.5f

        private fun alphaAt(d: Double): Float {
            val q = GroundLayout.indexAt(d)
            val b = GroundLayout.DIST[q + 1]
            val a = GroundLayout.DIST[q]
            val t = if (b - a > 1.0E-9) Easing.clamp01((d - a) / (b - a)) else 0.0f
            return GroundLayout.ALPHA[q] + (GroundLayout.ALPHA[q + 1] - GroundLayout.ALPHA[q]) * t
        }
    }
}
