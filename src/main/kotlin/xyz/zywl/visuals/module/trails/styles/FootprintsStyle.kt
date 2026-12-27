/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.trails.styles

import java.util.Locale
import java.util.TreeSet
import net.minecraft.block.material.Material
import net.minecraft.util.BlockPos
import xyz.zywl.visuals.fx.FxFrame
import xyz.zywl.visuals.fx.Rng
import xyz.zywl.visuals.fx.Terrain
import xyz.zywl.visuals.fx.trail.TrailAnchor
import xyz.zywl.visuals.module.particles.LibraryImageSetting
import xyz.zywl.visuals.module.trails.PlayerTrail
import xyz.zywl.visuals.module.trails.TrailFrame
import xyz.zywl.visuals.module.trails.TrailStyle
import xyz.zywl.visuals.module.trails.TrailStyleBase
import xyz.zywl.visuals.module.trails.TrailsModule
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Distortion
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.render.RenderState
import xyz.zywl.visuals.render.Textures
import xyz.zywl.visuals.render.Vfx
import xyz.zywl.visuals.setting.Displayable
import xyz.zywl.visuals.setting.ModeSetting
import xyz.zywl.visuals.setting.SliderSetting

class FootprintsStyle(module: TrailsModule) : TrailStyleBase(
    module, TrailStyle.FOOTPRINTS,
    spec().color("Prints", -8395777).size(0.1, 0.6, 0.35, 0.01).length(3.0).anchor(TrailAnchor.FEET, true).fade(TrailStyleBase.FadeCurve.LATE),
) {
    @JvmField val variant: ModeSetting<Variant>
    @JvmField val shape: ModeSetting<Shape>
    @JvmField val image: LibraryImageSetting
    @JvmField val stride: SliderSetting
    @JvmField val popIn: SliderSetting
    private val rng = Rng()
    private val point = DoubleArray(3)

    init {
        variant = setting(ModeSetting("footprints.variant", "Variant", "How the prints look.", Variant::class.java, Variant.PRINTS))
        shape = setting(ModeSetting("footprints.shape", "Print Shape", "The shape of each print.", Shape::class.java, Shape.SHOE).style(ModeSetting.Style.CHIPS))
        image = setting(LibraryImageSetting("footprints.image", "Print Image", "An image from the Particles section's library (a missing file falls back to Shoe)."))
        image.visibleWhen<LibraryImageSetting> { shape.get() == Shape.CUSTOM }
        stride = setting(SliderSetting("footprints.stride", "Stride Spacing", "How far apart the prints are (100%: every step).", 50.0, 200.0, 100.0, 5.0).unit("%"))
        popIn = setting(SliderSetting("footprints.popIn", "Pop-in", "The soft flash and bounce of a new print.", 0.0, 100.0, 60.0, 1.0).unit("%"))
    }

    protected override fun addLookTargets(out: MutableList<SliderSetting>) {
        out.add(popIn)
    }

    override fun worksOnShots(): Boolean = false

    protected override fun newStore(): TrailStyleBase.Store {
        return Prints()
    }

    override fun render(p: PlayerTrail, f: TrailFrame) {
        if (p.ghost) {
            return
        }
        val st = p.style!!
        val cycle = 4.715689963359041 * stride.getFloat().toDouble() / 100.0
        val step = Math.floor(p.pose.limbSwing.toDouble() / cycle).toLong()
        if (st.vars[1] == 0.0) {
            st.vars[0] = step.toDouble()
            st.vars[1] = 1.0
            return
        }
        if (step == st.vars[0].toLong()) {
            return
        }
        st.vars[0] = step.toDouble()
        if (!p.growing || p.pose.limbAmount < 0.1f || module.piecesFull(f)) {
            return
        }
        if (density!!.getFloat() < 100.0f) {
            rng.seed(step.toInt() * 31 + p.entityId)
            if (rng.next() > density!!.getFloat() / 100.0f) {
                return
            }
        }
        val entity = p.entity
        if ((p.state and 1) == 0 || (p.state and 8) != 0 || entity != null && (entity.isInLava() || entity.isOnLadder())) {
            return
        }
        val leftFoot = (step and 1L) == 0L
        TrailAnchor.BOTH_FEET.place(p.pose, if (leftFoot) 0 else 1, point)
        val world = f.world
        val g = if (world == null) 0.0 else Terrain.surfaceAt(world, point[0], point[2], p.pose.y + 0.3, 0.35, 1.2)
        if (g.isNaN() || Math.abs(g - p.pose.y) > 0.6) {
            return
        }
        val prints = store<Prints>(f)!!
        val i = prints.add()
        val yaw = Math.toRadians(p.pose.bodyYaw.toDouble())
        prints.x[i] = point[0]
        prints.y[i] = g + 0.01
        prints.z[i] = point[2]
        prints.fx[i] = (-Math.sin(yaw)).toFloat()
        prints.fz[i] = Math.cos(yaw).toFloat()
        prints.size[i] = size.getFloat() * (1.0f + 0.35f * speedBoost(p.speed)) * p.widthScale
        prints.born[i] = prints.clock
        prints.life[i] = lengthNow(p.speed)
        prints.alpha[i] = Math.min(1.0f, p.alpha * (1.0f + 0.3f * Math.max(0.0f, speedBoost(p.speed))))
        prints.speed[i] = p.speed
        prints.left[i] = leftFoot
        prints.lite[i] = p.reduced
        prints.seed[i] = (step * 7919L + p.entityId.toLong()).toInt()
        prints.tint[i] = tint
    }

    protected override fun drawStore(f: TrailFrame, store: TrailStyleBase.Store) {
        val pr = store as Prints
        Textures.ensureTrailsLoaded()
        val tex = texture()
        val v = variant.get()
        val op = opacity.getFloat() / 100.0f
        val g = glow.getFloat() / 100.0f
        val pop = popIn.getFloat() / 100.0f
        val warp = v == Variant.RIPPLES && !f.preview && Distortion.refracts()
        RenderState.decal(true)
        if (warp) {
            warpRings(f, pr, op)
        }
        for (pass in 0 until 2) {
            if (pass == 0) {
                RenderState.translucent(false)
            } else {
                RenderState.additive()
            }
            for (i in 0 until pr.n) {
                val age = pr.clock - pr.born[i]
                val u = Math.min(1.0f, age / Math.max(0.05f, pr.life[i]))
                val wx = pr.x[i]
                val wy = pr.y[i]
                val wz = pr.z[i]
                val a = op * pr.alpha[i] * fade(u) * f.fog(wx, wy, wz) * f.nearFade(wx, wy, wz)
                if (a <= 0.004f) continue
                val c = lit(if (pr.tint[i] != 0) pr.tint[i] else colorAt(Rng.hash(pr.seed[i], 11), u, pr.speed[i], f.colorTime, 0.0f), f, wx, wy + 0.3, wz)
                var s: Float = pr.size[i]
                var flash: Float = 0.0f
                if (pop > 0.0f) {
                    val t = Easing.clamp01(age / 0.18f)
                    s *= 1.0f + pop * 0.35f * (1.0f - Easing.outBack(t, 2.4f))
                    flash = pop * (1.0f - Easing.clamp01(age / 0.22f))
                }
                val x = wx - f.viewX
                val y = wy - f.viewY
                val z = wz - f.viewZ
                when (v) {
                    Variant.FROST -> {
                        frost(pass, tex, pr, i, x, y, z, s * (1.0f + 0.15f * u), c, a * Math.pow((1.0f - u).toDouble(), 0.4).toFloat(), g, flash)
                    }
                    Variant.RIPPLES -> {
                        ripples(pass, tex, pr, i, x, y, z, s, c, a, u, g, warp && !pr.lite[i])
                    }
                    Variant.SCORCH -> {
                        scorch(pass, tex, pr, i, x, y, z, s, c, a, u, g)
                    }
                    Variant.PRINTS -> {
                        if (pass == 0) {
                            print(tex, pr, i, x, y, z, s, c, a * 0.8f)
                            continue
                        }
                        Vfx.flatSprite(Textures.GLOW, x, y + 0.002, z, (s * (0.9f + 0.9f * g)).toDouble(), 0.0, ColorUtil.mulAlpha(c, a * 0.5f * g))
                        print(tex, pr, i, x, y + 0.003, z, s, c, a * 0.55f)
                        if (!(flash > 0.01f)) continue
                        print(tex, pr, i, x, y + 0.004, z, s * 1.05f, ColorUtil.core(c), flash * a)
                    }
                }
            }
        }
        RenderState.decal(false)
        RenderState.additive()
    }

    fun printsForTest(f: TrailFrame): String {
        val pr = f.store(type) as Prints? ?: return "no prints"
        val world = f.world ?: return "no prints"
        var onSurface = 0
        var overEdge = 0
        val heights = TreeSet<String>()
        for (i in 0 until pr.n) {
            val y = pr.y[i] - 0.01
            val s = Terrain.surfaceAt(world, pr.x[i], pr.z[i], y + 0.3, 0.35, 1.2)
            if (!s.isNaN() && Math.abs(s - y) < 0.005) {
                ++onSurface
            }
            val m = world.getBlockState(BlockPos(pr.x[i], y - 0.02, pr.z[i])).block.material
            if (m === Material.air || m.isLiquid) {
                ++overEdge
            }
            heights.add(String.format(Locale.ROOT, "%.3f", y - Math.floor(y + 1e-4)))
        }
        return "${pr.n} prints, $onSurface exactly on the surface under their middle, $overEdge over air or liquid; heights $heights"
    }

    private fun texture(): Int = when (shape.get()) {
        Shape.BARE -> Textures.BARE_PRINT
        Shape.PAW -> Textures.PAW_PRINT
        Shape.STAR -> Textures.STAR
        Shape.HEART -> Textures.HEART
        Shape.HEX -> Textures.HEX_FILL
        Shape.DOT -> Textures.GLOW
        Shape.CUSTOM -> {
            val t = image.texture()
            if (t <= 0) image.warnIfMissing("Trails \u203a Footprints", "the shoe print shows instead")
            if (t > 0) t else Textures.SHOE_PRINT
        }
        Shape.SHOE -> Textures.SHOE_PRINT
    }

    private fun warpRings(f: TrailFrame, pr: Prints, op: Float) {
        Distortion.begin(FxFrame.currentFrame(), 0.06f, color.getColor(0.5f, f.colorTime), 0.25f, 1.0f, true)
        for (i in 0 until pr.n) {
            if (Distortion.room() < WARP_SEGMENTS * 4) break
            if (pr.lite[i]) continue
            val age = pr.clock - pr.born[i]
            val u = Math.min(1.0f, age / Math.max(0.05f, pr.life[i]))
            val wx = pr.x[i]
            val wy = pr.y[i]
            val wz = pr.z[i]
            val a = op * pr.alpha[i] * fade(u) * f.fog(wx, wy, wz) * f.nearFade(wx, wy, wz)
            for (ring in 0 until 2) {
                val t = ringT(u, ring)
                if (t <= 0.0f || t >= 1.0f || a <= 0.01f) continue
                val strength = Math.min(1.0f, a * (1.0f - t) * (1.0f - t) * 1.4f)
                val r = ringRadius(pr.size[i], t)
                val w = pr.size[i].toDouble() * 0.22
                val rIn = Math.max(0.0, r - w)
                val rOut = r + w * 0.4
                val x = wx - f.viewX
                val y = wy - f.viewY + 0.002
                val z = wz - f.viewZ
                for (k in 0 until WARP_SEGMENTS) {
                    val a0 = Math.PI * 2 * k.toDouble() / WARP_SEGMENTS.toDouble()
                    val a1 = Math.PI * 2 * (k + 1).toDouble() / WARP_SEGMENTS.toDouble()
                    warpVertex(x, y, z, rIn, a0, -0.55, strength)
                    warpVertex(x, y, z, rOut, a0, 0.7, strength)
                    warpVertex(x, y, z, rOut, a1, 0.7, strength)
                    warpVertex(x, y, z, rIn, a1, -0.55, strength)
                }
            }
        }
        Distortion.end()
    }

    enum class Variant(private val label: String, private val help: String) : Displayable {
        PRINTS("Prints", "Glowing prints"),
        FROST("Frost", "An icy patch with crystal edges that grows a little, then melts"),
        RIPPLES("Ripples", "Water-like rings spreading from each step"),
        SCORCH("Scorch", "Hot glowing prints that cool down as they age");

        override fun displayName(): String = label

        override fun description(): String = help
    }

    enum class Shape(private val label: String, private val help: String) : Displayable {
        SHOE("Shoe", "A shoe's sole"),
        BARE("Bare foot", "A bare foot with its toes"),
        PAW("Paw", "A paw print"),
        STAR("Star", "A star"),
        HEART("Heart", "A heart"),
        HEX("Hex", "A hexagon"),
        DOT("Dot", "A round dot"),
        CUSTOM("Custom image", "An image from the Particles section's library");

        override fun displayName(): String = label

        override fun description(): String = help
    }

    internal class Prints : TrailStyleBase.Store {
        companion object {
            const val CAP = 256
        }

        @JvmField val x = DoubleArray(CAP)
        @JvmField val y = DoubleArray(CAP)
        @JvmField val z = DoubleArray(CAP)
        @JvmField val fx = FloatArray(CAP)
        @JvmField val fz = FloatArray(CAP)
        @JvmField val size = FloatArray(CAP)
        @JvmField val born = FloatArray(CAP)
        @JvmField val life = FloatArray(CAP)
        @JvmField val alpha = FloatArray(CAP)
        @JvmField val speed = FloatArray(CAP)
        @JvmField val left = BooleanArray(CAP)
        @JvmField val lite = BooleanArray(CAP)
        @JvmField val seed = IntArray(CAP)
        @JvmField val tint = IntArray(CAP)
        @JvmField var n = 0
        @JvmField var oldest = 0
        @JvmField var clock = 0.0f

        @JvmName("add") internal fun add(): Int {
            val i: Int
            if (n < CAP) {
                i = n++
            } else {
                i = oldest
                oldest = (oldest + 1) % CAP
            }
            return i
        }

        override fun update(dt: Float) {
            clock += dt
            var w = 0
            for (i in 0 until n) {
                if (!(clock - born[i] < life[i])) continue
                if (w != i) {
                    copy(i, w)
                }
                ++w
            }
            n = w
            oldest = 0
        }

        private fun copy(from: Int, to: Int) {
            x[to] = x[from]
            y[to] = y[from]
            z[to] = z[from]
            fx[to] = fx[from]
            fz[to] = fz[from]
            size[to] = size[from]
            born[to] = born[from]
            life[to] = life[from]
            alpha[to] = alpha[from]
            speed[to] = speed[from]
            left[to] = left[from]
            lite[to] = lite[from]
            seed[to] = seed[from]
            tint[to] = tint[from]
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
        const val WARP_SEGMENTS = 18

        private fun print(tex: Int, pr: Prints, i: Int, x: Double, y: Double, z: Double, s: Float, c: Int, a: Float) {
            if (a <= 0.003f) {
                return
            }
            val fx = pr.fx[i].toDouble()
            val fz = pr.fz[i].toDouble()
            val rx = -fz
            val rz = fx
            val half = s.toDouble() * 0.5
            val side = if (pr.left[i]) -half else half
            Vfx.flatQuad(tex, x, y, z, rx * side, rz * side, -fx * half, -fz * half, 0.0f, 0.0f, 1.0f, 1.0f, ColorUtil.mulAlpha(c, a))
        }

        private fun frost(pass: Int, tex: Int, pr: Prints, i: Int, x: Double, y: Double, z: Double, s: Float, c: Int, a: Float, g: Float, flash: Float) {
            val ice = ColorUtil.lerp(c, -1640705, 0.6f)
            if (pass == 0) {
                print(tex, pr, i, x, y, z, s, ice, a * 0.7f)
                return
            }
            val rot = Rng.hash(pr.seed[i], 3) * 6.283f
            Vfx.flatSprite(Textures.SNOWFLAKE, x, y + 0.002, z, (s * 0.55f).toDouble(), rot.toDouble(), ColorUtil.mulAlpha(ice, a * 0.55f))
            print(tex, pr, i, x, y + 0.003, z, s, ice, a * 0.6f)
            Vfx.flatSprite(Textures.GLOW, x, y + 0.001, z, (s * (0.8f + 0.8f * g)).toDouble(), 0.0, ColorUtil.mulAlpha(c, a * 0.3f * g))
            if (flash > 0.01f) {
                print(tex, pr, i, x, y + 0.004, z, s * 1.05f, -1, flash * a * 0.8f)
            }
        }

        private fun ringT(u: Float, ring: Int): Float {
            return u * 1.6f - ring.toFloat() * 0.25f
        }

        private fun ringRadius(s: Float, t: Float): Double {
            return s.toDouble() * (0.25 + 1.4 * Easing.outCubic(t).toDouble())
        }

        private fun ripples(pass: Int, tex: Int, pr: Prints, i: Int, x: Double, y: Double, z: Double, s: Float, c: Int, a: Float, u: Float, g: Float, warp: Boolean) {
            if (pass == 0) {
                print(tex, pr, i, x, y, z, s * 0.9f, c, a * 0.45f * (1.0f - u))
                return
            }
            for (ring in 0 until 2) {
                val t = ringT(u, ring)
                if (t <= 0.0f || t >= 1.0f) continue
                val radius = ringRadius(s, t)
                val ra = a * (1.0f - t) * (1.0f - t)
                if (!warp) {
                    Vfx.flatRing(Textures.LINE_GLOW, x, y + 0.002 + ring.toDouble() * 5.0E-4, z, radius, s.toDouble() * (0.12 + 0.12 * g.toDouble()), 40, ColorUtil.mulAlpha(c, ra))
                }
                Vfx.flatRing(Textures.LINE_CORE, x, y + 0.003 + ring.toDouble() * 5.0E-4, z, radius, s.toDouble() * 0.035, 40, ColorUtil.mulAlpha(ColorUtil.core(c), ra * (if (warp) 0.5f else 0.8f)))
            }
            print(tex, pr, i, x, y + 0.001, z, s * 0.9f, c, a * 0.35f * (1.0f - u))
        }

        private fun warpVertex(x: Double, y: Double, z: Double, r: Double, ang: Double, tilt: Double, strength: Float) {
            val c = Math.cos(ang)
            val s = Math.sin(ang)
            val nx = c * tilt
            val nz = s * tilt
            val l = Math.sqrt(nx * nx + 1.0 + nz * nz)
            Distortion.vertex(x + c * r, y, z + s * r, nx / l, 1.0 / l, nz / l, strength)
        }

        private fun scorch(pass: Int, tex: Int, pr: Prints, i: Int, x: Double, y: Double, z: Double, s: Float, c: Int, a: Float, u: Float, g: Float) {
            val heat = 1.0f - Easing.smoothstep(0.1f, 0.8f, u)
            val hot = if (u < 0.12f) ColorUtil.lerp(ColorUtil.core(c), c, u / 0.12f) else ColorUtil.shade(c, 0.4f + 0.6f * heat)
            if (pass == 0) {
                print(tex, pr, i, x, y, z, s, ColorUtil.lerp(-14018030, hot, heat), a * (0.35f + 0.35f * (1.0f - heat)))
                return
            }
            Vfx.flatSprite(Textures.GLOW, x, y + 0.002, z, (s * (0.9f + 0.9f * g)).toDouble(), 0.0, ColorUtil.mulAlpha(hot, a * 0.5f * g * heat))
            print(tex, pr, i, x, y + 0.003, z, s, hot, a * 0.9f * heat)
        }
    }
}
