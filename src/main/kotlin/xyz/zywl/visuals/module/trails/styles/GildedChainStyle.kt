/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.trails.styles

import java.util.IdentityHashMap
import java.util.Locale
import xyz.zywl.visuals.fx.kit.Chains
import xyz.zywl.visuals.fx.kit.Surface
import xyz.zywl.visuals.fx.pass.FxPass
import xyz.zywl.visuals.fx.trail.GroundCache
import xyz.zywl.visuals.fx.trail.TrailAnchor
import xyz.zywl.visuals.fx.trail.TrailShape
import xyz.zywl.visuals.module.trails.PlayerTrail
import xyz.zywl.visuals.module.trails.TrailFrame
import xyz.zywl.visuals.module.trails.TrailStyle
import xyz.zywl.visuals.module.trails.TrailStyleBase
import xyz.zywl.visuals.module.trails.TrailsModule
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.RenderState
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

class GildedChainStyle(module: TrailsModule) : TrailStyleBase(
    module, TrailStyle.GILDED_CHAIN,
    spec().color("Tint", -1525686).signature(-3656).taper(0.0).length(1.2).anchor(TrailAnchor.WAIST, false),
) {
    @JvmField val material: ModeSetting<Material>
    @JvmField val finish: ModeSetting<Finish>
    @JvmField val variant: ModeSetting<Variant>
    @JvmField val linkSize: SliderSetting
    @JvmField val loose: BooleanSetting
    @JvmField val glint: BooleanSetting
    @JvmField val chainLength: SliderSetting
    private val ground = GroundCache()
    private val drags = IdentityHashMap<PlayerTrail, Drag>()
    private var groundFrame: TrailFrame? = null
    private val floor = Surface { x, y, z -> ground.surface(groundFrame?.world, x, y + 0.5, z, 1.0, 3.0) }
    private val at = DoubleArray(8)
    private var cursor = 0

    init {
        material = materialSetting(Material.GOLD, "What the chain is made of. Custom takes the Tint, with a finish.")
        finish = finishSetting(Finish.METALLIC, material)
        color.visibleWhen<ColorSetting> { material.get() == Material.CUSTOM }
        doesNotApply(size, glow)
        variant = setting(ModeSetting("gilded_chain.variant", "Variant", "Along your path at the anchor's height, or hanging from it and dragging along the ground.", Variant::class.java, Variant.FLOATING).style(ModeSetting.Style.CHIPS))
        linkSize = setting(SliderSetting("gilded_chain.linkSize", "Link Size", "How big the links are.", 50.0, 150.0, 100.0, 5.0).unit("%"))
        loose = setting(BooleanSetting("gilded_chain.loose", "Loose Links at the Tail", "The last links come loose one by one, drop and fade.", true))
        glint = setting(BooleanSetting("gilded_chain.glint", "Glint", "The links glint as they catch the light.", true))
        chainLength = setting(SliderSetting("gilded_chain.chainLength", "Chain Length", "How long the dragging chain is.", 1.0, 8.0, 3.0, 0.5).unit(" blocks").visibleWhen<SliderSetting> { variant.get() == Variant.DRAGGING })
    }

    protected override fun addLookTargets(out: MutableList<SliderSetting>) {
        out.add(linkSize)
    }

    override fun passes(): Int {
        val body = if (material.get().translucent(finish.get())) FxPass.TRANSLUCENT.bit() else FxPass.SOLID.bit()
        return if (glint.get()) body or FxPass.GLOW.bit() else body
    }

    private var shotScale = 1.0

    private fun linkScale(u: Float): Double {
        val tp = (taper?.getFloat() ?: 0.0f) / 100.0f
        return LINK * shotScale * linkSize.getFloat().toDouble() / 100.0 * (1.0 - (tp * u).toDouble() * 0.6)
    }

    override fun update(f: TrailFrame) {
        super.update(f)
        if (!drags.isEmpty()) {
            val it = drags.entries.iterator()
            while (it.hasNext()) {
                val d = it.next().value
                if (d.scene !== f || !(f.now - d.seen > 2.0)) continue
                it.remove()
            }
        }
    }

    override fun renderPass(p: PlayerTrail, f: TrailFrame, pass: FxPass) {
        shotScale = p.scale.toDouble()
        val dragging = variant.get() == Variant.DRAGGING && !p.reduced && !p.ghost && !p.isShot
        if (pass == FxPass.GLOW) {
            val gx = p.headX - f.eyeX
            val gy = p.headY - f.eyeY
            val gz = p.headZ - f.eyeZ
            if (!p.reduced && (p.self || gx * gx + gy * gy + gz * gz < OTHERS_GLINT_WITHIN * OTHERS_GLINT_WITHIN)) {
                glints(p, f, dragging)
            }
            return
        }
        val m = materialFor(material.get())
        val vc = if (m == Material.CUSTOM) (if (tint != 0) tint else color.getColor(0.5f)) or ALPHA_MASK else -1
        MeshBatch.begin(m, finish.get(), matLight, RIM + 0.3f * night, -1, true, pass == FxPass.SOLID)
        try {
            if (dragging) {
                drag(p, f, vc, spawnPass(pass))
            } else {
                floating(p, f, vc)
            }
        } finally {
            MeshBatch.end()
        }
    }

    private fun pointAt(s: TrailShape, k: Int, along: Double, out: DoubleArray, fromHead: Boolean): Boolean {
        val from = s.runStart[k]
        val to = s.runEnd[k]
        if (fromHead || cursor > to - 1 || cursor <= from) {
            cursor = to - 1
        }
        for (i in cursor downTo from + 1) {
            val a0 = s.along[i].toDouble()
            val a1 = s.along[i - 1].toDouble()
            if (!(along >= a0) || !(along <= a1)) continue
            cursor = i
            val t = if (a1 - a0 < 1e-9) 0.0 else (along - a0) / (a1 - a0)
            out[0] = s.x[i] + (s.x[i - 1] - s.x[i]) * t
            out[1] = s.y[i] + (s.y[i - 1] - s.y[i]) * t
            out[2] = s.z[i] + (s.z[i - 1] - s.z[i]) * t
            var tx: Double = s.x[i] - s.x[i - 1]
            var ty: Double = s.y[i] - s.y[i - 1]
            var tz: Double = s.z[i] - s.z[i - 1]
            var tl: Double = Math.sqrt(tx * tx + ty * ty + tz * tz)
            if (tl < 1e-6) {
                tx = 1.0
                ty = 0.0
                tz = 0.0
                tl = 1.0
            }
            out[3] = tx / tl
            out[4] = ty / tl
            out[5] = tz / tl
            out[6] = s.age[i].toDouble() + (s.age[i - 1] - s.age[i]).toDouble() * t
            return true
        }
        return false
    }

    private fun floating(p: PlayerTrail, f: TrailFrame, vc: Int) {
        val s = p.shape
        if (s == null || s.runs == 0) {
            return
        }
        val full = if (p.self && !p.reduced) FULL_WITHIN * FULL_WITHIN else -1.0
        val coarse = if (p.reduced) -1.0 else if (p.self) COARSE_WITHIN * COARSE_WITHIN else OTHERS_COARSE_WITHIN * OTHERS_COARSE_WITHIN
        val tiny = if (p.reduced) -1.0 else if (p.self) TINY_WITHIN * TINY_WITHIN else OTHERS_TINY_WITHIN * OTHERS_TINY_WITHIN
        val drops = loose.get() && !p.reduced
        val pitch = linkScale(0.0f) * 0.72
        val reach = (MAX_LINKS * pitch).toFloat()
        val total = Math.min(reach, Math.max(0.001f, s.length))
        val cap = Math.min(reach, cap(p))
        val op = opacity.getFloat() / 100.0f * p.alpha
        val path = p.path
        val traveled = if (p.ghost || path == null) 0.0 else path.traveled() + path.sinceLast(p.headX, p.headY, p.headZ)
        val time = f.now
        for (k in 0 until s.runs) {
            val head = s.along[s.runEnd[k] - 1].toDouble()
            val runEnd = s.along[s.runStart[k]].toDouble()
            val phase = traveled % pitch
            var next = head + phase
            for (j in 0 until MAX_LINKS) {
                val a = next
                if (!(a <= runEnd)) break
                next += pitch
                if (!pointAt(s, k, a, at, j == 0)) continue
                val u = Math.min(1.0, a / total.toDouble()).toFloat()
                var alpha: Float = op * smooth(0.0f, 0.25f, a.toFloat()) * (1.0f - smooth(cap * 0.85f, cap, a.toFloat())) * f.nearFade(at[0], at[1], at[2]) * f.fog(at[0], at[1], at[2])
                val x = at[0]
                var y: Double = at[1]
                val z = at[2]
                val fx = at[3]
                val fy = at[4]
                val fz = at[5]
                val turned = (Math.floor((traveled - a) / pitch).toLong() and 1L) == 1L
                var spin: Double = 0.0
                if (u > LOOSE_FROM) {
                    val q = (u - LOOSE_FROM) / 0.19999999f
                    alpha *= fade(q)
                    if (drops) {
                        y -= (q * q).toDouble() * 0.7
                        spin = q.toDouble() * 1.4 * (if (turned) -1.0 else 1.0)
                    }
                }
                if (alpha <= 0.01f) continue
                val ex = x - f.viewX
                val ey = y - f.viewY
                val ez = z - f.viewZ
                val d22 = ex * ex + ey * ey + ez * ez
                link(f, x, y, z, fx, fy, fz, turned, spin, linkScale(u), ColorUtil.mulAlpha(vc, Math.min(1.0f, alpha)), glintAt(j, time), if (d22 < full) 0 else if (d22 < coarse) 1 else if (d22 < tiny) 2 else 3)
            }
        }
    }

    private fun glintAt(j: Int, time: Double): Float {
        if (!glint.get()) {
            return 0.0f
        }
        val v = time * 6.0 - j.toDouble() * 0.35
        val run = v - 9.0 * (v / 9.0).toLong().toDouble()
        return if (run < 0.0 || run > 1.0) 0.0f else Math.sin(Math.PI * run).toFloat() * 0.9f
    }

    private fun link(f: TrailFrame, x: Double, y: Double, z: Double, fx: Double, fy: Double, fz: Double, turned: Boolean, spin: Double, scale: Double, col: Int, shine: Float, detail: Int) {
        val sn: Double
        val c: Double
        var wx: Double = -fz
        val wy = 0.0
        var wz: Double = fx
        var wl: Double = Math.sqrt(wx * wx + wz * wz)
        if (wl < 1e-6) {
            wx = 1.0
            wz = 0.0
            wl = 1.0
        }
        wz /= wl
        val ux = fy * wz - fz * wy
        wx /= wl
        val uy = fz * wx - fx * wz
        val uz = fx * wy - fy * wx
        if (spin == 0.0) {
            c = if (turned) 0.0 else 1.0
            sn = if (turned) 1.0 else 0.0
        } else {
            val ang = (if (turned) 1.5707963267948966 else 0.0) + spin
            c = Math.cos(ang)
            sn = Math.sin(ang)
        }
        val bx = wx * c + ux * sn
        val by = wy * c + uy * sn
        val bz = wz * c + uz * sn
        val qx = ux * c - wx * sn
        val qy = uy * c - wy * sn
        val qz = uz * c - wz * sn
        Chains.linkDetail(x - f.viewX, y - f.viewY, z - f.viewZ, fx, fy, fz, bx, by, bz, qx, qy, qz, scale, col, shine, detail)
    }

    private fun drag(p: PlayerTrail, f: TrailFrame, vc: Int, step: Boolean) {
        var d = drags[p]
        val scale = linkScale(0.0f)
        val rest = scale * 0.72
        val n = Math.max(3, Math.min(40, Math.round(chainLength.getFloat().toDouble() / rest).toInt()))
        if (d == null) {
            d = Drag()
            drags.put(p, d)
        }
        if (!d.ready || d.rope.count() != n || Math.abs(d.rope.rest() - rest) > 1e-6) {
            d.rope.reset(n, rest, p.headX, p.headY, p.headZ, 0.0, -1.0, 0.0)
            d.ready = true
        }
        d.seen = f.now
        d.scene = f
        val r = d.rope
        if (step && f.dt > 0.0f) {
            groundFrame = f
            r.pin(0, true, p.headX, p.headY, p.headZ)
            r.step(Math.min(0.05, f.dt.toDouble()), floor)
        }
        val op = opacity.getFloat() / 100.0f * p.alpha
        val full = if (p.self) FULL_WITHIN * FULL_WITHIN else -1.0
        val coarse = if (p.self) COARSE_WITHIN * COARSE_WITHIN else OTHERS_COARSE_WITHIN * OTHERS_COARSE_WITHIN
        val time = f.now
        var i = 0
        while (i + 1 < r.count()) {
            val x0 = r.x(i)
            val y0 = r.y(i)
            val z0 = r.z(i)
            val x1 = r.x(i + 1)
            val y1 = r.y(i + 1)
            val z1 = r.z(i + 1)
            val alpha = op * f.nearFade(x0, y0, z0) * f.fog(x0, y0, z0)
            if (!(alpha <= 0.01f)) {
                val ex = x0 - f.viewX
                val ey = y0 - f.viewY
                val ez = z0 - f.viewZ
                val d2 = ex * ex + ey * ey + ez * ez
                Chains.linkBetween(ex, ey, ez, x1 - f.viewX, y1 - f.viewY, z1 - f.viewZ, 0.0, 1.0, 0.0, (i and 1) == 1, scale, ColorUtil.mulAlpha(vc, Math.min(1.0f, alpha)), glintAt(i, time), if (d2 < full) 0 else if (d2 < coarse) 1 else 2)
            }
            ++i
        }
    }

    private fun glints(p: PlayerTrail, f: TrailFrame, dragging: Boolean) {
        val op = opacity.getFloat() / 100.0f * p.alpha
        val time = f.now
        RenderState.additive()
        if (dragging) {
            val d = drags[p]
            if (d == null || !d.ready) {
                return
            }
            for (i in 0 until d.rope.count()) {
                val g = glintAt(i, time)
                if (!(g > 0.4f)) continue
                sparkle(f, d.rope.x(i), d.rope.y(i), d.rope.z(i), g * op, i)
            }
            return
        }
        val s = p.shape
        if (s == null || s.runs == 0) {
            return
        }
        val path = p.path
        val traveled = if (p.ghost || path == null) 0.0 else path.traveled() + path.sinceLast(p.headX, p.headY, p.headZ)
        val pitch = linkScale(0.0f) * 0.72
        val total = Math.min((MAX_LINKS * pitch).toFloat(), Math.max(0.001f, s.length))
        for (k in 0 until s.runs) {
            val head = s.along[s.runEnd[k] - 1].toDouble()
            val runEnd = s.along[s.runStart[k]].toDouble()
            var next = head + traveled % pitch
            var first = true
            for (j in 0 until MAX_LINKS) {
                val a = next
                if (!(a <= runEnd)) break
                next += pitch
                val g = glintAt(j, time)
                if (g <= 0.4f || !pointAt(s, k, a, at, first)) continue
                first = false
                val u = Math.min(1.0, a / total.toDouble()).toFloat()
                sparkle(f, at[0], at[1], at[2], g * op * fade((at[6] / Math.max(0.05f, p.maxAge).toDouble()).toFloat()) * (1.0f - u), j)
            }
        }
    }

    private fun sparkle(f: TrailFrame, x: Double, y: Double, z: Double, a: Float, i: Int) {
        val k = a * f.nearFade(x, y, z) * f.fog(x, y, z)
        if (k <= 0.01f) {
            return
        }
        val size = linkScale(0.0f) * 1.1
        Vfx.sprite(Textures.SPARKLE, x - f.viewX, y - f.viewY, z - f.viewZ, size, (i.toDouble() * 0.7 + f.now * 2.0).toFloat(), ColorUtil.mulAlpha(-2858, Math.min(1.0f, k)))
    }

    override fun stateForTest(): String {
        return String.format(Locale.ROOT, "%s, %s, link %.0f%%, loose %s, glint %s, %d dragging chain(s)", variant.get().displayName(), material.get().displayName(), linkSize.getFloat(), if (loose.get()) "on" else "off", if (glint.get()) "on" else "off", drags.size)
    }

    enum class Variant(private val label: String, private val help: String) : Displayable {
        FLOATING("Floating", "Along your path at the anchor's height"),
        DRAGGING("Dragging", "Hanging from the anchor, dragging along the ground");

        override fun displayName(): String = label

        override fun description(): String = help
    }

    private class Drag {
        @JvmField val rope = Chains.Rope()
        @JvmField var seen = 0.0
        @JvmField var scene: TrailFrame? = null
        @JvmField var ready = false
    }

    private companion object {
        const val LINK = 0.2
        const val LOOSE_FROM = 0.8f
        const val RIM = 0.25f
        const val MAX_LINKS = 280
        const val FULL_WITHIN = 3.5
        const val COARSE_WITHIN = 8.0
        const val TINY_WITHIN = 13.0
        const val OTHERS_COARSE_WITHIN = 3.0
        const val OTHERS_TINY_WITHIN = 5.0
        const val OTHERS_GLINT_WITHIN = 8.0
        const val ALPHA_MASK = -0x1000000
    }
}
