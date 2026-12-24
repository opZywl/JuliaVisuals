/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.landing.styles

import java.util.Locale
import java.util.function.BooleanSupplier
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import net.minecraft.client.Minecraft
import net.minecraft.client.renderer.block.model.BakedQuad
import net.minecraft.client.renderer.texture.TextureAtlasSprite
import net.minecraft.client.renderer.texture.TextureMap
import net.minecraft.util.BlockPos
import net.minecraft.util.EnumFacing
import net.minecraft.world.World
import xyz.zywl.visuals.fx.FxFrame
import xyz.zywl.visuals.fx.Terrain
import xyz.zywl.visuals.fx.kit.Glitch
import xyz.zywl.visuals.fx.look.NearCamera
import xyz.zywl.visuals.fx.pass.FxPass
import xyz.zywl.visuals.module.hit.styles.CorruptStyle
import xyz.zywl.visuals.module.landing.LandingFx
import xyz.zywl.visuals.module.landing.LandingImpactModule
import xyz.zywl.visuals.module.landing.LandingStyle
import xyz.zywl.visuals.module.landing.LandingStyleBase
import xyz.zywl.visuals.render.BodyProxy
import xyz.zywl.visuals.render.Camera
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.render.RenderState
import xyz.zywl.visuals.render.Textures
import xyz.zywl.visuals.render.Vfx
import xyz.zywl.visuals.setting.BooleanSetting
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.ModeSetting
import xyz.zywl.visuals.setting.SliderSetting
import xyz.zywl.visuals.setting.TextSetting

class BadSectorStyle(module: LandingImpactModule) : LandingStyleBase(
    module,
    LandingStyle.BAD_SECTOR,
    END,
    1.0f,
    ColorSetting("badsector.color", "Channel A", "The first channel's color.", ColorSetting.Mode.STATIC, CHANNEL_A, 0xFFFF8A2B.toInt(), 1.0),
) {
    init {
        signature(color, CHANNEL_A)
    }

    @JvmField
    val channelB: ColorSetting = setting(
        ColorSetting("badsector.channelB", "Channel B", "The second channel's color.", ColorSetting.Mode.STATIC, CHANNEL_B, 0xFF2BFF88.toInt(), 1.0).secondary(),
    ).also { signature(it, CHANNEL_B) }

    @JvmField
    val glyphColor: ColorSetting = setting(
        ColorSetting("badsector.glyphs", "Glyphs", "The error glyphs, the outlines' cores and the line.", ColorSetting.Mode.STATIC, GLYPH, WHITE, 1.0).secondary(),
    ).also { signature(it, GLYPH) }

    @JvmField
    val radius: SliderSetting =
        setting(SliderSetting("badsector.radius", "Radius", "How far round the feet the ground glitches.", 1.0, 5.0, 2.5, 0.1).unit(" blocks"))

    @JvmField
    val intensity: SliderSetting = look(
        setting(
            SliderSetting("badsector.intensity", "Intensity", "How strong the glitch is: the split, the jumps, how many tiles and streaks.", 0.0, 100.0, 60.0, 5.0)
                .unit("%"),
        ),
    )

    @JvmField
    val tiles: BooleanSetting = setting(BooleanSetting("badsector.tiles", "Tiles", "Square tiles of the ground jump up and sideways.", true))

    @JvmField
    val streaks: BooleanSetting = setting(BooleanSetting("badsector.streaks", "Streaks", "Pixel-sort streaks smear outward over the ground.", true))

    @JvmField
    val glyphs: BooleanSetting = setting(BooleanSetting("badsector.glyphsOn", "Glyphs", "Error glyphs flicker on the ground.", true))

    @JvmField
    val glyphSet: ModeSetting<CorruptStyle.GlyphSet> = setting(
        ModeSetting("badsector.glyphSet", "Glyph Set", "What the glyphs say.", CorruptStyle.GlyphSet::class.java, CorruptStyle.GlyphSet.ERRORS)
            .style(ModeSetting.Style.CHIPS).visibleWhen(BooleanSupplier { glyphs.get() }),
    )

    @JvmField
    val text: TextSetting = setting(
        TextSetting("badsector.text", "Custom Text", "The glyphs' text with Custom text.", "BAD SECTOR", 12)
            .visibleWhen(BooleanSupplier { glyphs.get() && glyphSet.get() == CorruptStyle.GlyphSet.CUSTOM }),
    )

    private val plane = Glitch.Plane()
    private val hexText = StringBuilder(6)
    private val q = DoubleArray(2)
    private val axes = DoubleArray(4)
    private val quad = DoubleArray(8)
    private val edgeU = FloatArray(4)
    private val edgeV = FloatArray(4)

    override fun passes(fx: LandingFx): Int = FxPass.TRANSLUCENT.bit() or FxPass.GLOW.bit()

    override fun start(fx: LandingFx) {
        val s = State()
        s.jump = fx.land.jump
        val level = intensity.getFloat() / 100.0f
        s.r = (radius.getFloat() * max(0.6f, min(1.6f, fx.size))).toDouble() * (if (s.jump) 0.45 else 1.0)
        val world: World? = if (fx.preview) null else Minecraft.getMinecraft().theWorld
        scan(fx, s, world)
        s.texture = if (world == null) Textures.STONE else BodyProxy.texture(TextureMap.locationBlocksTexture)
        if (s.faces == 0) {
            fx.data = s
            return
        }
        val k = sqrt(s.r / 2.5)
        val half = if (s.jump) 0.5 else 1.0
        s.tiles = if (fx.lod) 0 else min(MAX_TILES, Math.round((5.0f + 14.0f * level).toDouble() * k * half).toInt())
        for (i in 0 until s.tiles) {
            val face = (fx.rand(100 + i) * fx.rand(140 + i) * s.faces).toInt() % s.faces
            s.tFace[i] = face
            val size = if (fx.rand(180 + i) < 0.35f) 0.25f else 0.5f
            s.tSize[i] = size
            s.tX[i] = (fx.rand(220 + i) * (1.0f / size)).toInt() * size
            s.tZ[i] = (fx.rand(260 + i) * (1.0f / size)).toInt() * size
            s.tTint[i] = picture(world, s, face, s.tUv, i * 8)
        }
        s.streaks = min(MAX_STREAKS, Math.round((6.0f + 12.0f * level).toDouble() * k * half).toInt())
        for (i in 0 until s.streaks) {
            s.sAngle[i] = fx.rand(300 + i) * TWO_PI
            s.sFrom[i] = s.r * (0.12 + 0.45 * fx.rand(340 + i))
            s.sLen[i] = s.r * (0.3 + 0.5 * fx.rand(380 + i))
            s.sWidth[i] = 0.07 + 0.12 * fx.rand(420 + i)
            val face = nearestFace(s, fx.x() + cos(s.sAngle[i]) * s.sFrom[i], fx.z() + sin(s.sAngle[i]) * s.sFrom[i])
            s.sColor[i] = if (world == null) GREY else Terrain.mapColor(world, s.bx[face] + 0.5, s.by[face].toDouble(), s.bz[face] + 0.5, GREY)
        }
        s.glyphs = if (fx.lod) 0 else min(MAX_GLYPHS, 2 + Math.round(4.0f * level) + (if (s.r > 3.5) 2 else 0))
        if (s.jump) {
            s.glyphs = min(s.glyphs, 2)
        }
        for (i in 0 until s.glyphs) {
            val a = fx.rand(540 + i) * TWO_PI
            val d = s.r * (0.3 + 0.55 * fx.rand(580 + i))
            s.gX[i] = fx.x() + cos(a) * d
            s.gZ[i] = fx.z() + sin(a) * d
            s.gH[i] = (0.22 + 0.12 * fx.rand(620 + i)) * sqrt(max(0.6f, fx.size).toDouble())
            s.gPick[i] = (fx.rand(660 + i) * 1000.0f).toInt()
        }
        fx.data = s
    }

    private fun axes(cam: Camera) {
        var ux = cam.rightX
        var uz = cam.rightZ
        var ul = sqrt(ux * ux + uz * uz)
        if (ul < 1.0E-4) {
            ux = 1.0
            uz = 0.0
            ul = 1.0
        }
        axes[0] = ux / ul
        axes[1] = uz / ul
        axes[2] = -axes[1]
        axes[3] = axes[0]
        if (cam.forwardX * axes[2] + cam.forwardZ * axes[3] < 0.0) {
            axes[2] = -axes[2]
            axes[3] = -axes[3]
        }
    }

    private fun squash(fx: LandingFx, x: Double, z: Double, ku: Double, kv: Double) {
        val dx = x - fx.x()
        val dz = z - fx.z()
        val u = (dx * axes[0] + dz * axes[1]) * ku
        val v = (dx * axes[2] + dz * axes[3]) * kv
        q[0] = fx.x() + axes[0] * u + axes[2] * v
        q[1] = fx.z() + axes[1] * u + axes[3] * v
    }

    override fun renderPass(fx: LandingFx, f: FxFrame, pass: FxPass) {
        val s = fx.data as State? ?: return
        if (s.faces == 0) {
            return
        }
        val t = fx.styleTime()
        val opacity = fx.alpha()
        if (s.jump && t >= JUMP_GONE || opacity <= 0.003f) {
            return
        }
        val cam = Vfx.camera()
        axes(cam)
        val o = out(fx, s)
        val kv = Glitch.crtHeight(o).toDouble()
        val ku = Glitch.crtWidth(o).toDouble()
        val g = glitch(fx, s)
        val calm = Glitch.reduceFlashing()
        val slot = floor((t / RENOISE).toDouble()).toInt()
        val level = intensity.getFloat() / 100.0f
        val ca = color.getColor(0.5f) or OPAQUE
        val cb = channelB.getColor(0.5f) or OPAQUE
        val cg = glyphColor.getColor(0.5f) or OPAQUE
        val d = (0.012 + 0.05 * level) * (0.5 + 0.5 * g)
        if (pass == FxPass.GLOW) {
            line(fx, f, s, o, ku, calm, ca, cb, cg, opacity)
            return
        }
        if (g > 0.003f) {
            val a = opacity * g
            val jumps = tiles.get() && !calm && !fx.lod
            RenderState.decal(true)
            try {
                RenderState.translucent(false)
                if (jumps) {
                    holes(fx, f, s, slot, level, ku, kv, a, ca, cb)
                }
                outlines(fx, f, s, slot, calm, ku, kv, d, a, ca, cb, cg)
                if (streaks.get()) {
                    streaks(fx, f, s, t, slot, ku, kv, d, a, ca, cb)
                }
                if (glyphs.get() && !fx.lod) {
                    glyphs(fx, f, s, slot, calm, ku, kv, d, a, ca, cb, cg)
                }
            } finally {
                RenderState.decal(false)
            }
            if (jumps) {
                jumped(fx, f, s, cam, slot, level, ku, kv, d, a, ca, cb)
            }
        }
        lineCore(fx, f, s, o, ku, calm, cg, opacity)
        RenderState.translucent(true)
    }

    private fun holes(fx: LandingFx, f: FxFrame, s: State, slot: Int, level: Float, ku: Double, kv: Double, a: Float, ca: Int, cb: Int) {
        for (i in 0 until s.tiles) {
            if (!jumping(i, slot, level)) {
                continue
            }
            val face = s.tFace[i]
            val x0 = (s.bx[face] + s.tX[i]).toDouble()
            val z0 = (s.bz[face] + s.tZ[i]).toDouble()
            val sz = s.tSize[i].toDouble()
            val y = f.ry(s.by[face] + 0.004)
            corner(fx, f, x0, z0, ku, kv, 0)
            corner(fx, f, x0 + sz, z0, ku, kv, 2)
            corner(fx, f, x0 + sz, z0 + sz, ku, kv, 4)
            corner(fx, f, x0, z0 + sz, ku, kv, 6)
            val c = ColorUtil.mulAlpha(HOLE, 0.92f * a)
            Vfx.quadUV(
                Textures.WHITE,
                quad[0], y, quad[1], 0.5, 0.5, c,
                quad[2], y, quad[3], 0.5, 0.5, c,
                quad[4], y, quad[5], 0.5, 0.5, c,
                quad[6], y, quad[7], 0.5, 0.5, c,
            )
            val ea = Glitch.alphaOf(ca, 0.7f * a)
            val eb = Glitch.alphaOf(cb, 0.7f * a)
            for (e in 0 until 4) {
                val p = e * 2
                val n = (e + 1) % 4 * 2
                Vfx.flatLine(
                    Textures.WHITE, quad[p] - axes[0] * 0.01, quad[p + 1] - axes[1] * 0.01, quad[n] - axes[0] * 0.01, quad[n + 1] - axes[1] * 0.01,
                    y + 0.001, 0.0168, ea, ea,
                )
                Vfx.flatLine(
                    Textures.WHITE, quad[p] + axes[0] * 0.01, quad[p + 1] + axes[1] * 0.01, quad[n] + axes[0] * 0.01, quad[n + 1] + axes[1] * 0.01,
                    y + 0.001, 0.0168, eb, eb,
                )
            }
        }
    }

    private fun corner(fx: LandingFx, f: FxFrame, x: Double, z: Double, ku: Double, kv: Double, at: Int) {
        squash(fx, x, z, ku, kv)
        quad[at] = f.rx(q[0])
        quad[at + 1] = f.rz(q[1])
    }

    private fun jumped(fx: LandingFx, f: FxFrame, s: State, cam: Camera, slot: Int, level: Float, ku: Double, kv: Double, d: Double, a: Float, ca: Int, cb: Int) {
        RenderState.translucent(true)
        for (i in 0 until s.tiles) {
            if (!jumping(i, slot, level)) {
                continue
            }
            val face = s.tFace[i]
            val seed = slot * 31 + i
            val up = (0.05 + 0.25 * Glitch.hash(seed, 3)) * (0.5 + 0.5 * level)
            val sx = (Glitch.hash(seed, 5) - 0.5) * 0.5 * (0.4 + 0.6 * level)
            val sz = (Glitch.hash(seed, 7) - 0.5) * 0.5 * (0.4 + 0.6 * level)
            val x0 = (s.bx[face] + s.tX[i]).toDouble() + sx
            val z0 = (s.bz[face] + s.tZ[i]).toDouble() + sz
            val size = s.tSize[i].toDouble()
            val y = f.ry(s.by[face] + up)
            val fade = a * NearCamera.fade(cam, f.rx(x0 + size * 0.5), y, f.rz(z0 + size * 0.5))
            if (fade <= 0.003f) {
                continue
            }
            corner(fx, f, x0, z0, ku, kv, 0)
            corner(fx, f, x0 + size, z0, ku, kv, 2)
            corner(fx, f, x0 + size, z0 + size, ku, kv, 4)
            corner(fx, f, x0, z0 + size, ku, kv, 6)
            val lx0 = s.tX[i]
            val lz0 = s.tZ[i]
            val lx1 = lx0 + s.tSize[i]
            val lz1 = lz0 + s.tSize[i]
            val b = i * 8
            edgeU[0] = sub(s.tUv, b, 0, lx0, lz0)
            edgeV[0] = sub(s.tUv, b, 1, lx0, lz0)
            edgeU[1] = sub(s.tUv, b, 0, lx1, lz0)
            edgeV[1] = sub(s.tUv, b, 1, lx1, lz0)
            edgeU[2] = sub(s.tUv, b, 0, lx1, lz1)
            edgeV[2] = sub(s.tUv, b, 1, lx1, lz1)
            edgeU[3] = sub(s.tUv, b, 0, lx0, lz1)
            edgeV[3] = sub(s.tUv, b, 1, lx0, lz1)
            val lit = ColorUtil.shade(s.tTint[i], max(0.25f, fx.light)) or OPAQUE
            val ka = Glitch.alphaOf(ColorUtil.multiply(lit, ca), 0.55f * fade)
            val kb = Glitch.alphaOf(ColorUtil.multiply(lit, cb), 0.55f * fade)
            for (ch in -1..1 step 2) {
                val ox = axes[0] * d * 1.6 * ch
                val oz = axes[1] * d * 1.6 * ch
                val c = if (ch < 0) ka else kb
                Vfx.quadUV(
                    s.texture,
                    quad[0] + ox, y - 0.002, quad[1] + oz, eu(0), ev(0), c,
                    quad[2] + ox, y - 0.002, quad[3] + oz, eu(1), ev(1), c,
                    quad[4] + ox, y - 0.002, quad[5] + oz, eu(2), ev(2), c,
                    quad[6] + ox, y - 0.002, quad[7] + oz, eu(3), ev(3), c,
                )
            }
            val c = ColorUtil.mulAlpha(lit, fade)
            Vfx.quadUV(
                s.texture,
                quad[0], y, quad[1], eu(0), ev(0), c,
                quad[2], y, quad[3], eu(1), ev(1), c,
                quad[4], y, quad[5], eu(2), ev(2), c,
                quad[6], y, quad[7], eu(3), ev(3), c,
            )
            val side = ColorUtil.mulAlpha(ColorUtil.shade(lit, 0.62f) or OPAQUE, fade)
            val yb = y - TILE_DEPTH * min(1.0, kv + 0.2)
            for (e in 0 until 4) {
                val next = (e + 1) % 4
                val p = e * 2
                val n = next * 2
                Vfx.quadUV(
                    s.texture,
                    quad[p], y, quad[p + 1], eu(e), ev(e), side,
                    quad[n], y, quad[n + 1], eu(next), ev(next), side,
                    quad[n], yb, quad[n + 1], eu(next), ev(next), side,
                    quad[p], yb, quad[p + 1], eu(e), ev(e), side,
                )
            }
        }
        RenderState.translucent(false)
    }

    private fun eu(k: Int): Double = edgeU[k].toDouble()

    private fun ev(k: Int): Double = edgeV[k].toDouble()

    private fun outlines(fx: LandingFx, f: FxFrame, s: State, slot: Int, calm: Boolean, ku: Double, kv: Double, d: Double, a: Float, ca: Int, cb: Int, cg: Int) {
        val n = min(s.faces, if (fx.lod) OUTLINED / 2 else OUTLINED)
        val reach = max(1.3, s.r * 0.75)
        val ea = Glitch.alphaOf(ca, 0.8f * a)
        val eb = Glitch.alphaOf(cb, 0.8f * a)
        val coreCol = Glitch.alphaOf(cg, 0.45f * a)
        for (i in 0 until n) {
            val mx = s.bx[i] + 0.5
            val mz = s.bz[i] + 0.5
            if (hypot(mx - fx.x(), mz - fx.z()) > reach || !calm && Glitch.hash(slot, i * 3 + 11) > 0.62f) {
                continue
            }
            val y = f.ry(s.by[i] + 0.012)
            val jx = if (calm) 0.0 else (Glitch.hash(slot, i * 3 + 19) - 0.5) * 0.08
            val jz = if (calm) 0.0 else (Glitch.hash(slot, i * 3 + 23) - 0.5) * 0.08
            corner(fx, f, s.bx[i] + jx, s.bz[i] + jz, ku, kv, 0)
            corner(fx, f, (s.bx[i] + 1) + jx, s.bz[i] + jz, ku, kv, 2)
            corner(fx, f, (s.bx[i] + 1) + jx, (s.bz[i] + 1) + jz, ku, kv, 4)
            corner(fx, f, s.bx[i] + jx, (s.bz[i] + 1) + jz, ku, kv, 6)
            val dd = d * (if (calm) 1.0 else 0.6 + 0.8 * Glitch.hash(slot, i * 3 + 13))
            for (e in 0 until 4) {
                if (!calm && Glitch.hash(slot * 4 + e, i * 3 + 17) < 0.25f) {
                    continue
                }
                val p = e * 2
                val m = (e + 1) % 4 * 2
                Vfx.flatLine(
                    Textures.WHITE, quad[p] - axes[0] * dd, quad[p + 1] - axes[1] * dd, quad[m] - axes[0] * dd, quad[m + 1] - axes[1] * dd,
                    y, OUTLINE_W, ea, ea,
                )
                Vfx.flatLine(
                    Textures.WHITE, quad[p] + axes[0] * dd, quad[p + 1] + axes[1] * dd, quad[m] + axes[0] * dd, quad[m + 1] + axes[1] * dd,
                    y, OUTLINE_W, eb, eb,
                )
                Vfx.flatLine(Textures.WHITE, quad[p], quad[p + 1], quad[m], quad[m + 1], y + 5.0E-4, 0.012, coreCol, coreCol)
            }
        }
    }

    private fun streaks(fx: LandingFx, f: FxFrame, s: State, t: Float, slot: Int, ku: Double, kv: Double, d: Double, a: Float, ca: Int, cb: Int) {
        val grow = Easing.outCubic(Easing.clamp01(t / (if (s.jump) 0.15f else 0.3f))).toDouble()
        val light = max(0.35f, fx.light)
        for (i in 0 until s.streaks) {
            val cx = cos(s.sAngle[i])
            val cz = sin(s.sAngle[i])
            val px = -cz
            val pz = cx
            val len = s.sLen[i] * grow
            val w = s.sWidth[i]
            val base = s.sColor[i] or OPAQUE
            for (j in 0 until STREAK_SEGS) {
                val r0 = s.sFrom[i] + len * j / STREAK_SEGS
                val r1 = s.sFrom[i] + len * (j + 1) / STREAK_SEGS
                val shift = (Glitch.hash(slot * 13 + i, j) - 0.5) * w * 0.9
                val mx = fx.x() + cx * (r0 + r1) * 0.5 + px * shift
                val mz = fx.z() + cz * (r0 + r1) * 0.5 + pz * shift
                val gy = groundAt(s, mx, mz)
                if (gy.isNaN()) {
                    break
                }
                val sorted = j / (STREAK_SEGS - 1.0f)
                val tone = if (sorted < 0.5f) ColorUtil.brighten(base, 0.5f * (1.0f - 2.0f * sorted)) else ColorUtil.shade(base, 1.0f - 0.5f * (2.0f * sorted - 1.0f))
                val lit = ColorUtil.shade(tone, light) or OPAQUE
                val y = f.ry(gy + 0.014 + 4.0E-4 * j)
                val k = a * (1.0f - j.toFloat() / STREAK_SEGS) * 0.9f
                val hw = w * 0.5 * (1.0 - 0.25 * j / STREAK_SEGS)
                corner(fx, f, fx.x() + cx * r0 + px * (shift - hw), fx.z() + cz * r0 + pz * (shift - hw), ku, kv, 0)
                corner(fx, f, fx.x() + cx * r1 + px * (shift - hw), fx.z() + cz * r1 + pz * (shift - hw), ku, kv, 2)
                corner(fx, f, fx.x() + cx * r1 + px * (shift + hw), fx.z() + cz * r1 + pz * (shift + hw), ku, kv, 4)
                corner(fx, f, fx.x() + cx * r0 + px * (shift + hw), fx.z() + cz * r0 + pz * (shift + hw), ku, kv, 6)
                val c = ColorUtil.mulAlpha(lit, k)
                Vfx.quadUV(
                    Textures.WHITE,
                    quad[0], y, quad[1], 0.5, 0.5, c,
                    quad[2], y, quad[3], 0.5, 0.5, c,
                    quad[4], y, quad[5], 0.5, 0.5, c,
                    quad[6], y, quad[7], 0.5, 0.5, c,
                )
                val ea = Glitch.alphaOf(ca, 0.6f * k)
                val eb = Glitch.alphaOf(cb, 0.6f * k)
                Vfx.flatLine(Textures.WHITE, quad[0] - axes[0] * d, quad[1] - axes[1] * d, quad[2] - axes[0] * d, quad[3] - axes[1] * d, y + 5.0E-4, 0.0144, ea, ea)
                Vfx.flatLine(Textures.WHITE, quad[6] + axes[0] * d, quad[7] + axes[1] * d, quad[4] + axes[0] * d, quad[5] + axes[1] * d, y + 5.0E-4, 0.0144, eb, eb)
            }
        }
    }

    private fun glyphs(fx: LandingFx, f: FxFrame, s: State, slot: Int, calm: Boolean, ku: Double, kv: Double, d: Double, a: Float, ca: Int, cb: Int, cg: Int) {
        val tex = Glitch.atlas()
        for (i in 0 until s.glyphs) {
            if (!calm && Glitch.hash(slot, i * 5 + 71) > 0.68f) {
                continue
            }
            val str = glyphText(s.gPick[i])
            if (str.isEmpty()) {
                continue
            }
            val gx = s.gX[i] + (if (calm) 0.0 else (Glitch.hash(slot, i * 5 + 73) - 0.5) * 0.08)
            val gz = s.gZ[i] + (if (calm) 0.0 else (Glitch.hash(slot, i * 5 + 75) - 0.5) * 0.08)
            val gy = groundAt(s, gx, gz)
            if (gy.isNaN()) {
                continue
            }
            squash(fx, gx, gz, ku, kv)
            val gh = s.gH[i]
            val width = Glitch.textWidth(str) * gh
            plane.set(f.rx(q[0]), f.ry(gy + 0.016), f.rz(q[1]), axes[0] * ku, 0.0, axes[1] * ku, axes[2] * kv, 0.0, axes[3] * kv)
            plane.splitText(
                tex, str, -width * 0.5, -gh * 0.3, gh, d * 1.2,
                Glitch.alphaOf(ca, 0.7f * a), Glitch.alphaOf(cb, 0.7f * a), Glitch.alphaOf(cg, 0.95f * a),
            )
        }
    }

    private fun glyphText(pick: Int): CharSequence = when (glyphSet.get()) {
        CorruptStyle.GlyphSet.HEX -> {
            hexText.setLength(0)
            hexText.append('0').append('x').append(HEX_DIGITS[pick % 16]).append(HEX_DIGITS[pick / 16 % 16])
        }
        CorruptStyle.GlyphSet.BLOCKS -> BLOCKS[pick % BLOCKS.size]
        CorruptStyle.GlyphSet.CUSTOM -> text.get()
        else -> ERRORS[pick % ERRORS.size]
    }

    private fun lineCore(fx: LandingFx, f: FxFrame, s: State, o: Float, ku: Double, calm: Boolean, cg: Int, opacity: Float) {
        val k = lineStrength(o) * (if (calm) 0.45f else 1.0f) * opacity
        if (k <= 0.003f) {
            return
        }
        RenderState.decal(true)
        RenderState.translucent(false)
        drawLine(fx, f, s, Textures.LINE_CORE, s.r * ku, 0.05, Glitch.alphaOf(cg, k))
        RenderState.decal(false)
    }

    private fun line(fx: LandingFx, f: FxFrame, s: State, o: Float, ku: Double, calm: Boolean, ca: Int, cb: Int, cg: Int, opacity: Float) {
        if (s.jump || calm) {
            return
        }
        val k = lineStrength(o) * opacity
        if (k > 0.003f) {
            RenderState.decal(true)
            drawLine(fx, f, s, Textures.LINE_GLOW, s.r * ku, 0.34, Glitch.alphaOf(ColorUtil.lerp(ca, cb, 0.5f), 0.55f * k))
            drawLine(fx, f, s, Textures.LINE_GLOW, s.r * ku, 0.14, Glitch.alphaOf(cg, 0.8f * k))
            RenderState.decal(false)
        }
        val dot = Glitch.crtDot(o) * opacity
        if (dot > 0.003f) {
            val gy = groundAt(s, fx.x(), fx.z())
            val y = if (gy.isNaN()) fx.y() else gy
            Vfx.sprite(Textures.GLOW, f.rx(fx.x()), f.ry(y + 0.06), f.rz(fx.z()), 0.5 * sqrt(s.r / 2.5), 0.0f, Glitch.alphaOf(cg, 0.9f * dot))
        }
    }

    private fun drawLine(fx: LandingFx, f: FxFrame, s: State, tex: Int, half: Double, width: Double, col: Int) {
        if (half <= 0.01) {
            return
        }
        val parts = max(2, ceil(half * 4.0).toInt())
        for (p in 0 until parts) {
            val a0 = -half + 2.0 * half * p / parts
            val a1 = -half + 2.0 * half * (p + 1) / parts
            val am = (a0 + a1) * 0.5
            val gy = groundAt(s, fx.x() + axes[0] * am, fx.z() + axes[1] * am)
            if (gy.isNaN()) {
                continue
            }
            Vfx.flatLine(
                tex, f.rx(fx.x() + axes[0] * a0), f.rz(fx.z() + axes[1] * a0), f.rx(fx.x() + axes[0] * a1), f.rz(fx.z() + axes[1] * a1),
                f.ry(gy + 0.018), width, col, col,
            )
        }
    }

    override fun stateForTest(fx: LandingFx): String? {
        val s = fx.data as State? ?: return null
        val t = fx.styleTime()
        val o = out(fx, s)
        val phase = if (s.jump) {
            when {
                t < JUMP_BURST -> "a short burst"
                t < JUMP_GONE -> "fading"
                else -> "gone"
            }
        } else {
            when {
                t < GLITCH -> "glitching"
                o < 0.55f -> "collapsing into a line"
                o < 1.0f -> "switching off"
                else -> "gone"
            }
        }
        return String.format(
            Locale.ROOT,
            "%s; radius %.2f, %d tops, %d tiles, %d streaks, %d glyphs (%s), %s, glitch %.2f, line %.2f x %.2f; reduce flashing %s; fall %.1f (x%.2f)%s; %s, light %.2f",
            phase,
            s.r,
            s.faces,
            if (tiles.get()) s.tiles else 0,
            if (streaks.get()) s.streaks else 0,
            if (glyphs.get()) s.glyphs else 0,
            glyphSet.get().displayName(),
            if (s.texture == Textures.STONE) "stone picture" else "block pictures",
            glitch(fx, s),
            Glitch.crtHeight(o),
            Glitch.crtWidth(o),
            if (Glitch.reduceFlashing()) "on" else "off",
            fx.land.fallHeight,
            fx.land.fallScale,
            if (s.jump) ", a jump" else "",
            if (fx.lod) "far" else "near",
            fx.light,
        )
    }

    private class State {
        var jump = false
        var r = 0.0
        var faces = 0
        val bx = IntArray(MAX_FACES)
        val bz = IntArray(MAX_FACES)
        val by = FloatArray(MAX_FACES)
        var span = 0
        var cx = 0
        var cz = 0
        lateinit var grid: FloatArray
        var texture = 0
        var tiles = 0
        var streaks = 0
        var glyphs = 0
        val tFace = IntArray(MAX_TILES)
        val tTint = IntArray(MAX_TILES)
        val tX = FloatArray(MAX_TILES)
        val tZ = FloatArray(MAX_TILES)
        val tSize = FloatArray(MAX_TILES)
        val tUv = FloatArray(MAX_TILES * 8)
        val sAngle = DoubleArray(MAX_STREAKS)
        val sFrom = DoubleArray(MAX_STREAKS)
        val sLen = DoubleArray(MAX_STREAKS)
        val sWidth = DoubleArray(MAX_STREAKS)
        val sColor = IntArray(MAX_STREAKS)
        val gX = DoubleArray(MAX_GLYPHS)
        val gZ = DoubleArray(MAX_GLYPHS)
        val gH = DoubleArray(MAX_GLYPHS)
        val gPick = IntArray(MAX_GLYPHS)
    }

    private companion object {
        private const val GLITCH = 0.5f
        private const val END = 0.9f
        private const val RENOISE = 0.05f
        private const val JUMP_BURST = 0.25f
        private const val JUMP_GONE = 0.36f
        private const val MAX_FACES = 260
        private const val MAX_TILES = 28
        private const val MAX_STREAKS = 22
        private const val MAX_GLYPHS = 8
        private const val STREAK_SEGS = 6
        private const val OUTLINED = 26
        private const val TILE_DEPTH = 0.0625
        private const val OUTLINE_W = 0.024
        private const val HEX_DIGITS = "0123456789ABCDEF"
        private const val HOLE = 0xFF07070C.toInt()
        private const val CHANNEL_A = 0xFFFF2BD6.toInt()
        private const val CHANNEL_B = 0xFF00E5FF.toInt()
        private const val GLYPH = 0xFFF5F5F5.toInt()
        private const val GREY = 0xFF8A8A8A.toInt()
        private const val WHITE = 0xFFFFFFFF.toInt()
        private const val OPAQUE = 0xFF000000.toInt()
        private val ERRORS = arrayOf("ERR", "NULL", "404", "BAD", "NaN", "0xDEAD", "I/O")
        private val BLOCKS = arrayOf("█▓▒", "▒░▓", "▓█░")

        private fun scan(fx: LandingFx, s: State, world: World?) {
            val cx = floor(fx.x()).toInt()
            val cz = floor(fx.z()).toInt()
            val span = ceil(s.r).toInt() + 1
            s.cx = cx
            s.cz = cz
            s.span = span
            val side = span * 2 + 1
            s.grid = FloatArray(side * side) { Float.NaN }
            val reach = (s.r + 0.7) * (s.r + 0.7)
            for (ring in 0..span) {
                for (dx in -ring..ring) {
                    for (dz in -ring..ring) {
                        if (max(abs(dx), abs(dz)) != ring) {
                            continue
                        }
                        val mx = (cx + dx) + 0.5
                        val mz = (cz + dz) + 0.5
                        val ddx = mx - fx.x()
                        val ddz = mz - fx.z()
                        if (ddx * ddx + ddz * ddz > reach) {
                            continue
                        }
                        val h = if (world == null) fx.y() else Terrain.surfaceAt(world, mx, mz, fx.y(), 2.0, 2.5)
                        if (h.isNaN() || world != null && world.getBlockState(BlockPos(cx + dx, floor(h + 0.001).toInt(), cz + dz)).block.material.isLiquid) {
                            continue
                        }
                        s.grid[(dx + span) * side + (dz + span)] = h.toFloat()
                        if (s.faces >= MAX_FACES) {
                            continue
                        }
                        val i = s.faces++
                        s.bx[i] = cx + dx
                        s.bz[i] = cz + dz
                        s.by[i] = h.toFloat()
                    }
                }
            }
        }

        private fun groundAt(s: State, x: Double, z: Double): Double {
            val dx = floor(x).toInt() - s.cx + s.span
            val dz = floor(z).toInt() - s.cz + s.span
            val side = s.span * 2 + 1
            if (dx < 0 || dz < 0 || dx >= side || dz >= side) {
                return Double.NaN
            }
            return s.grid[dx * side + dz].toDouble()
        }

        private fun nearestFace(s: State, x: Double, z: Double): Int {
            val bx = floor(x).toInt()
            val bz = floor(z).toInt()
            for (i in 0 until s.faces) {
                if (s.bx[i] == bx && s.bz[i] == bz) {
                    return i
                }
            }
            return 0
        }

        private fun picture(world: World?, s: State, face: Int, uv: FloatArray, at: Int): Int {
            if (world != null) {
                try {
                    val pos = BlockPos(s.bx[face], floor(s.by[face] - 0.001).toInt(), s.bz[face])
                    val state = world.getBlockState(pos)
                    val mc = Minecraft.getMinecraft()
                    val model = mc.blockRendererDispatcher.getModelFromBlockState(state, world, pos)
                    var top: BakedQuad? = null
                    if (model != null) {
                        val quads = model.getFaceQuads(EnumFacing.UP)
                        if (quads != null && quads.isNotEmpty()) {
                            top = quads[0]
                        } else if (model.generalQuads != null) {
                            top = model.generalQuads.firstOrNull { it.face == EnumFacing.UP }
                        }
                    }
                    if (top != null && corners(top.vertexData, uv, at)) {
                        return if (top.hasTintIndex()) OPAQUE or state.block.colorMultiplier(world, pos, top.tintIndex) else WHITE
                    }
                    if (sprite(mc.blockRendererDispatcher.blockModelShapes.getTexture(state), uv, at)) {
                        return WHITE
                    }
                } catch (ignored: RuntimeException) {
                }
                if (sprite(Minecraft.getMinecraft().textureMapBlocks.getAtlasSprite("minecraft:blocks/stone"), uv, at)) {
                    return WHITE
                }
            }
            uv[at] = 0.0f
            uv[at + 1] = 0.0f
            uv[at + 2] = 1.0f
            uv[at + 3] = 0.0f
            uv[at + 4] = 0.0f
            uv[at + 5] = 1.0f
            uv[at + 6] = 1.0f
            uv[at + 7] = 1.0f
            return GREY
        }

        private fun sprite(sprite: TextureAtlasSprite?, uv: FloatArray, at: Int): Boolean {
            if (sprite == null) {
                return false
            }
            uv[at] = sprite.minU
            uv[at + 1] = sprite.minV
            uv[at + 2] = sprite.maxU
            uv[at + 3] = sprite.minV
            uv[at + 4] = sprite.minU
            uv[at + 5] = sprite.maxV
            uv[at + 6] = sprite.maxU
            uv[at + 7] = sprite.maxV
            return true
        }

        private fun corners(data: IntArray?, uv: FloatArray, at: Int): Boolean {
            if (data == null || data.size < 24 || data.size % 4 != 0) {
                return false
            }
            val stride = data.size / 4
            var seen = 0
            for (v in 0 until 4) {
                val x = Float.fromBits(data[v * stride])
                val z = Float.fromBits(data[v * stride + 2])
                val u = Float.fromBits(data[v * stride + 4])
                val w = Float.fromBits(data[v * stride + 5])
                if (u !in 0.0f..1.0f || w !in 0.0f..1.0f || abs(x - Math.round(x).toFloat()) > 0.01f || abs(z - Math.round(z).toFloat()) > 0.01f) {
                    return false
                }
                val c = (if (z > 0.5f) 2 else 0) + (if (x > 0.5f) 1 else 0)
                if ((seen and (1 shl c)) != 0) {
                    return false
                }
                seen = seen or (1 shl c)
                uv[at + c * 2] = u
                uv[at + c * 2 + 1] = w
            }
            return seen == 15
        }

        private fun out(fx: LandingFx, s: State): Float = if (s.jump) 0.0f else Easing.clamp01((fx.styleTime() - GLITCH) / (END - GLITCH))

        private fun glitch(fx: LandingFx, s: State): Float {
            if (s.jump) {
                return 1.0f - Easing.smoothstep(JUMP_BURST, JUMP_GONE, fx.styleTime())
            }
            return 1.0f - Easing.smoothstep(0.25f, 0.6f, out(fx, s))
        }

        private fun jumping(i: Int, slot: Int, level: Float): Boolean {
            val p = 0.22f + 0.38f * level
            return Glitch.hash(slot, i * 7 + 1) < p || Glitch.hash(slot - 1, i * 7 + 1) < p * 0.5f
        }

        private fun sub(uv: FloatArray, b: Int, k: Int, x: Float, z: Float): Float {
            val a = uv[b + k] + (uv[b + 2 + k] - uv[b + k]) * x
            val c = uv[b + 4 + k] + (uv[b + 6 + k] - uv[b + 4 + k]) * x
            return a + (c - a) * z
        }

        private fun lineStrength(o: Float): Float = Easing.smoothstep(0.2f, 0.5f, o) * (1.0f - Easing.smoothstep(0.8f, 0.92f, o))
    }
}
