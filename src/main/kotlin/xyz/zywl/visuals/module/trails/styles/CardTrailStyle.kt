/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.trails.styles

import java.util.Locale
import xyz.zywl.visuals.fx.Rng
import xyz.zywl.visuals.fx.kit.Cards
import xyz.zywl.visuals.fx.pass.FxPass
import xyz.zywl.visuals.fx.trail.TrailAnchor
import xyz.zywl.visuals.module.trails.PlayerTrail
import xyz.zywl.visuals.module.trails.TrailFrame
import xyz.zywl.visuals.module.trails.TrailStyle
import xyz.zywl.visuals.module.trails.TrailStyleBase
import xyz.zywl.visuals.module.trails.TrailsModule
import xyz.zywl.visuals.render.Camera
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.render.RenderState
import xyz.zywl.visuals.render.Vfx
import xyz.zywl.visuals.render.material.Finish
import xyz.zywl.visuals.render.material.Material
import xyz.zywl.visuals.render.material.MeshBatch
import xyz.zywl.visuals.setting.BooleanSetting
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.Displayable
import xyz.zywl.visuals.setting.ModeSetting
import xyz.zywl.visuals.setting.SliderSetting

class CardTrailStyle(module: TrailsModule) : TrailStyleBase(
    module, TrailStyle.CARD_TRAIL,
    spec().color("Card", -12903590).signature(-14996902).size(0.15, 0.6, 0.34, 0.01).length(2.4).anchor(TrailAnchor.BACK, false),
) {
    @JvmField val symbolColor: ColorSetting
    @JvmField val foilTint: ColorSetting
    @JvmField val foil: ModeSetting<Cards.Foil>
    @JvmField val spacing: SliderSetting
    @JvmField val flip: BooleanSetting
    @JvmField val design: ModeSetting<Cards.Design>
    @JvmField val symbols: ModeSetting<Cards.Symbols>
    @JvmField val exit: ModeSetting<Exit>
    private val rng = Rng()
    private val drawn = Array(MAX_CARDS) { Cards.Card() }
    private val drawnIndex = IntArray(MAX_CARDS)

    init {
        symbolColor = signatureColor("symbols", "Symbols", "The line art on the faces and the backs.", -1185802, -1)
        foil = setting(ModeSetting("card_trail.foil", "Foil", "The borders' metal leaf: Gold, Silver, Rose gold, or Custom (the Foil Tint).", Cards.Foil::class.java, Cards.Foil.GOLD).style(ModeSetting.Style.CHIPS).keywords<ModeSetting<Cards.Foil>>("foil", "gold", "silver", "rose gold", "material", "metal"))
        foil.group<ModeSetting<Cards.Foil>>("Colors")
        foilTint = setting(ColorSetting("card_trail.foilTint", "Foil Tint", "The foil's color with Custom.", ColorSetting.Mode.STATIC, -1851025, -597080, 1.0).secondary().visibleWhen<ColorSetting> { foil.get() == Cards.Foil.CUSTOM })
        foilTint.group<ColorSetting>("Colors")
        signature(foilTint, -1851025)
        doesNotApply(density, glow)
        spacing = setting(SliderSetting("card_trail.spacing", "Spacing", "How far you travel between two cards.", 1.0, 4.0, 2.0, 0.25).unit(" blocks"))
        flip = setting(BooleanSetting("card_trail.flip", "Flip", "The cards turn over and over, their backs and faces coming round in turn.", true))
        design = setting(ModeSetting("card_trail.design", "Card Design", "The frames on the faces and the pattern on the backs.", Cards.Design::class.java, Cards.Design.CELESTIAL).style(ModeSetting.Style.CHIPS))
        symbols = setting(ModeSetting("card_trail.symbolSet", "Symbols", "Which symbols the faces show.", Cards.Symbols::class.java, Cards.Symbols.SKY).style(ModeSetting.Style.CHIPS))
        exit = setting(ModeSetting("card_trail.exit", "Exit", "How each card leaves.", Exit::class.java, Exit.BURN).style(ModeSetting.Style.CHIPS))
    }

    protected override fun addLookTargets(out: MutableList<SliderSetting>) {
        out.add(spacing)
    }

    protected override fun newStore(): TrailStyleBase.Store {
        return Deck()
    }

    override fun passes(): Int {
        return FxPass.SOLID.bit() or FxPass.GLOW.bit()
    }

    override fun renderPass(p: PlayerTrail, f: TrailFrame, pass: FxPass) {
        if (p.ghost || !spawnPass(pass)) {
            return
        }
        val perBlock = 1.0 / spacing.getFloat()
        val due = piecesDue(p, perBlock, 2)
        if (due == 0) {
            return
        }
        val d = store<Deck>(f)!!
        val yawR = Math.toRadians(p.pose.bodyYaw.toDouble())
        val fx = (-Math.sin(yawR)).toFloat()
        val fz = Math.cos(yawR).toFloat()
        val set = symbols.get().set
        val life = lifeOf(p, perBlock, MAX_CARDS, lengthNow(p.speed))
        for (i in 0 until due) {
            if (module.piecesFull(f) || crowded(p, d.n, MAX_CARDS)) break
            placePiece(p, i)
            rng.seed((f.now * 3803.0).toInt() + i * 151 + p.entityId * 17)
            val x = p.headX - fx.toDouble() * 0.15
            val y = p.headY + 0.05
            val z = p.headZ - fz.toDouble() * 0.15
            if (f.nearFade(x, y, z) < 0.3f) continue
            val k = d.add()
            d.x[k] = x
            d.y[k] = y
            d.z[k] = z
            val side = rng.signed() * 0.35f
            d.vx[k] = -fx * (1.3f + rng.next() * 0.5f) + fz * side
            d.vz[k] = -fz * (1.3f + rng.next() * 0.5f) - fx * side
            d.vy[k] = 0.45f + rng.next() * 0.35f
            d.born[k] = d.clock
            d.life[k] = life * (0.85f + rng.next() * 0.3f)
            d.half[k] = size.getFloat() * 0.5f * p.widthScale * near(p, f, x, y, z)
            d.alpha[k] = opacity.getFloat() / 100.0f * p.alpha
            d.yaw[k] = (yawR + (if (rng.next() < 0.5f) 0.5 else -0.5) * Math.PI + rng.signed().toDouble() * 0.4).toFloat()
            d.spin[k] = rng.signed() * 0.45f
            d.flipAt[k] = rng.next()
            d.bob[k] = rng.next() * 6.283f
            d.tumble[k] = rng.signed()
            d.symbol[k] = set[d.dealt++ % set.size]
            d.tint[k] = tint
            d.far[k] = p.reduced
            d.burst[k] = false
        }
    }

    private fun exitOf(d: Deck, i: Int): Float {
        val age = d.clock - d.born[i]
        return Easing.clamp01((age - (d.life[i] - EXIT)) / EXIT)
    }

    private fun layout(f: TrailFrame, d: Deck): Int {
        var m = 0
        val how = exit.get()
        for (i in 0 until minOf(d.n, MAX_CARDS)) {
            val age = d.clock - d.born[i]
            val e = exitOf(d, i)
            val far = d.far[i]
            val peel = Easing.outCubic(Easing.clamp01(age / PEEL))
            val x = d.x[i]
            var y: Double = d.y[i] + Math.sin((age * 2.2f + d.bob[i]).toDouble()) * 0.035 * peel.toDouble()
            val z = d.z[i]
            var half: Double = d.half[i].toDouble() * (0.4 + 0.6 * peel.toDouble())
            var a: Float = d.alpha[i] * Easing.clamp01(age / 0.08f) * f.nearFade(x, y, z) * f.fog(x, y, z)
            var tilt: Double = 0.0
            if (far || how == Exit.BURN && !Cards.burnWorks()) {
                a *= 1.0f - e
            } else if (how == Exit.SPARKLE) {
                half *= 1.0 - 0.75 * Easing.inCubic(e).toDouble()
                a *= 1.0f - Easing.smoothstep(0.6f, 1.0f, e)
            } else if (how == Exit.FALL) {
                val drop = 1.4 * e.toDouble() * e.toDouble()
                y -= drop
                tilt = (d.tumble[i] * e).toDouble() * 2.2
                a *= 1.0f - e
            }
            if (a <= 0.01f || half <= 1e-4) continue
            var turn = d.yaw[i].toDouble()
            if (flip.get() && !far) {
                turn += (age / FLIP_SECONDS + d.flipAt[i]).toDouble() * Math.PI
            }
            val nx = Math.cos(turn)
            val nz = Math.sin(turn)
            val c = drawn[m]
            val ct = Math.cos(tilt)
            val st = Math.sin(tilt)
            val rx0 = -nz
            val rz0 = nx
            c.ux = rx0 * st
            c.uy = ct
            c.uz = rz0 * st
            c.nx = nx
            c.ny = 0.0
            c.nz = nz
            c.rx = c.uy * c.nz - c.uz * c.ny
            c.ry = c.uz * c.nx - c.ux * c.nz
            c.rz = c.ux * c.ny - c.uy * c.nx
            c.x = x - f.viewX
            c.y = y - f.viewY
            c.z = z - f.viewZ
            c.half = half
            c.alpha = a
            c.symbol = d.symbol[i]
            c.uncut()
            drawnIndex[m] = i
            ++m
        }
        return m
    }

    override fun renderPiecesPass(f: TrailFrame, pass: FxPass) {
        val d = f.store(type) as Deck?
        if (d == null || d.n == 0) {
            return
        }
        val cam = Vfx.camera()
        val m = layout(f, d)
        if (m == 0) {
            return
        }
        val burning = exit.get() == Exit.BURN && Cards.burnWorks()
        if (pass == FxPass.GLOW) {
            glow(f, d, m, cam, burning)
            return
        }
        if (burning) {
            for (k in 0 until m) {
                val i = drawnIndex[k]
                val e = exitOf(d, i)
                if (!(e > 0.0f) || d.far[i]) continue
                Cards.burnHoles(drawn[k], e, i % 4, cam)
            }
        }
        MeshBatch.begin(Material.CUSTOM, Finish.SATIN, matLight, RIM + 0.3f * night, -1, true, true)
        try {
            val body = color.getColor(0.5f)
            for (k in 0 until m) {
                val i = drawnIndex[k]
                Cards.body(drawn[k], Cards.withAlpha(if (d.tint[i] != 0) d.tint[i] else body, drawn[k].alpha))
            }
        } finally {
            MeshBatch.end()
        }
        val fl = foil.get()
        MeshBatch.begin(fl.material, Finish.METALLIC, matLight, RIM, -1, true, true)
        try {
            val tintCol = if (fl == Cards.Foil.CUSTOM) foilTint.getColor(0.5f) else -1
            for (k in 0 until m) {
                val i = drawnIndex[k]
                val sweep = ((d.clock - d.born[i]).toDouble() * 0.7 + d.flipAt[i].toDouble()) % 2.2 * 1.8 - 0.4
                Cards.foil(drawn[k], Cards.withAlpha(tintCol, drawn[k].alpha), sweep, true)
            }
        } finally {
            MeshBatch.end()
        }
        val ink = ColorUtil.shade(symbolColor.getColor(0.5f), Math.max(0.45f, matLight)) or ALPHA_MASK
        RenderState.decal(true)
        RenderState.translucent(false)
        try {
            Cards.art(drawn, m, design.get().ordinal, ink, 0.9f)
        } finally {
            RenderState.decal(false)
            RenderState.translucent(true)
        }
    }

    private fun glow(f: TrailFrame, d: Deck, m: Int, cam: Camera, burning: Boolean) {
        val how = exit.get()
        for (k in 0 until m) {
            val i = drawnIndex[k]
            val e = exitOf(d, i)
            if (e <= 0.0f || d.far[i]) continue
            val c = drawn[k]
            if (how == Exit.BURN && burning) {
                Cards.burnEdge(c, e, 0.07f, i % 4, EMBER, c.alpha, cam)
                continue
            }
            if (how != Exit.SPARKLE && (how != Exit.BURN || burning) || d.burst[i]) continue
            d.burst[i] = true
            sparkles(f, d, i)
        }
        val pool = f.piecesIfAny(type)
        if (pool != null) {
            pool.render(f.viewX, f.viewY, f.viewZ)
        }
    }

    private fun sparkles(f: TrailFrame, d: Deck, i: Int) {
        val pool = f.pieces(type)
        val fl = foil.get()
        val col = if (fl == Cards.Foil.CUSTOM) foilTint.getColor(0.5f) else fl.material.swatch()
        for (s in 0 until 7) {
            if (module.piecesFull(f)) break
            rng.seed(i * 97 + s * 13 + d.dealt)
            pool.spawn(if (s % 3 == 0) 5 else 1, d.x[i] + (rng.signed() * d.half[i]).toDouble(), d.y[i] + (rng.signed() * d.half[i]).toDouble() * 1.5, d.z[i] + (rng.signed() * d.half[i]).toDouble(), rng.signed() * 0.6f, 0.2f + rng.next() * 0.6f, rng.signed() * 0.6f, 0.45f + rng.next() * 0.3f, 0.03f + rng.next() * 0.025f).drag(1.5f).color(col).alpha(d.alpha[i]).end(0.01f)
        }
    }

    override fun stateForTest(): String {
        return String.format(Locale.ROOT, "spacing %.2f, flip %s, %s, %s, %s foil, exit %s (burn %s)", spacing.getFloat(), if (flip.get()) "on" else "off", design.get().displayName(), symbols.get().displayName(), foil.get().displayName(), exit.get().displayName(), if (Cards.burnWorks()) "with holes" else "as a fade")
    }

    enum class Exit(private val label: String, private val help: String) : Displayable {
        BURN("Burn away", "Eaten away from its edges with a thin ember line"),
        SPARKLE("Sparkle out", "A burst of gold sparkles as it shrinks away"),
        FALL("Fall and fade", "Tumbling down as it fades");

        override fun displayName(): String = label

        override fun description(): String = help
    }

    internal class Deck : TrailStyleBase.Store {
        @JvmField val x = DoubleArray(MAX_CARDS)
        @JvmField val y = DoubleArray(MAX_CARDS)
        @JvmField val z = DoubleArray(MAX_CARDS)
        @JvmField val vx = FloatArray(MAX_CARDS)
        @JvmField val vy = FloatArray(MAX_CARDS)
        @JvmField val vz = FloatArray(MAX_CARDS)
        @JvmField val born = FloatArray(MAX_CARDS)
        @JvmField val life = FloatArray(MAX_CARDS)
        @JvmField val half = FloatArray(MAX_CARDS)
        @JvmField val alpha = FloatArray(MAX_CARDS)
        @JvmField val yaw = FloatArray(MAX_CARDS)
        @JvmField val spin = FloatArray(MAX_CARDS)
        @JvmField val flipAt = FloatArray(MAX_CARDS)
        @JvmField val bob = FloatArray(MAX_CARDS)
        @JvmField val tumble = FloatArray(MAX_CARDS)
        @JvmField val symbol = IntArray(MAX_CARDS)
        @JvmField val tint = IntArray(MAX_CARDS)
        @JvmField val far = BooleanArray(MAX_CARDS)
        @JvmField val burst = BooleanArray(MAX_CARDS)
        @JvmField var n = 0
        @JvmField var dealt = 0
        @JvmField var clock = 0.0f

        @JvmName("add") internal fun add(): Int {
            if (n < MAX_CARDS) {
                return n++
            }
            var oldest: Int = 0
            for (i in 1 until n) {
                if (!(born[i] < born[oldest])) continue
                oldest = i
            }
            return oldest
        }

        override fun update(dt: Float) {
            clock += dt
            if (dt <= 0.0f) {
                return
            }
            val damp = Math.exp(-2.4 * dt.toDouble()).toFloat()
            var w = 0
            for (i in 0 until n) {
                val age = clock - born[i]
                if (age >= life[i]) continue
                vx[i] = vx[i] * damp
                vz[i] = vz[i] * damp
                vy[i] = vy[i] * damp
                x[i] = x[i] + (vx[i] * dt).toDouble()
                y[i] = y[i] + (vy[i] * dt).toDouble()
                z[i] = z[i] + (vz[i] * dt).toDouble()
                yaw[i] = yaw[i] + spin[i] * dt
                if (w != i) {
                    copy(i, w)
                }
                ++w
            }
            n = w
        }

        private fun copy(a: Int, b: Int) {
            x[b] = x[a]
            y[b] = y[a]
            z[b] = z[a]
            vx[b] = vx[a]
            vy[b] = vy[a]
            vz[b] = vz[a]
            born[b] = born[a]
            life[b] = life[a]
            half[b] = half[a]
            alpha[b] = alpha[a]
            yaw[b] = yaw[a]
            spin[b] = spin[a]
            flipAt[b] = flipAt[a]
            bob[b] = bob[a]
            tumble[b] = tumble[a]
            symbol[b] = symbol[a]
            tint[b] = tint[a]
            far[b] = far[a]
            burst[b] = burst[a]
        }

        override fun size(): Int {
            return n
        }

        override fun clear() {
            n = 0
        }
    }

    private companion object {
        const val MAX_CARDS = 96
        const val PEEL = 0.28f
        const val EXIT = 0.6f
        const val FLIP_SECONDS = 1.2f
        const val EMBER = -24512
        const val RIM = 0.2f
        const val ALPHA_MASK = -0x1000000
    }
}
