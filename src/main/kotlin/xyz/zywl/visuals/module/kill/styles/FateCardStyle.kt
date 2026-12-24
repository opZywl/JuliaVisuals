/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.kill.styles

import java.util.Locale
import java.util.function.BooleanSupplier
import xyz.zywl.visuals.core.Core
import xyz.zywl.visuals.fx.FxFrame
import xyz.zywl.visuals.fx.kit.CardArt
import xyz.zywl.visuals.fx.kit.Cards
import xyz.zywl.visuals.fx.kit.Glitch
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
import xyz.zywl.visuals.render.Textures
import xyz.zywl.visuals.render.Vfx
import xyz.zywl.visuals.render.look.BodyLook
import xyz.zywl.visuals.render.look.LineArt
import xyz.zywl.visuals.render.look.Portrait
import xyz.zywl.visuals.render.material.Finish
import xyz.zywl.visuals.render.material.Material
import xyz.zywl.visuals.render.material.MeshBatch
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.Displayable
import xyz.zywl.visuals.setting.ModeSetting
import xyz.zywl.visuals.setting.SliderSetting

class FateCardStyle(module: KillEffectsModule) : KillStyleBase(
    module, KillStyle.FATE_CARD, ColorSetting("fatecard.color", "Card", "The card's deep background.", ColorSetting.Mode.STATIC, -12903590, -14996902, 1.0)
) {
    @JvmField val lines: ColorSetting
    @JvmField val foil: ModeSetting<Cards.Foil>
    @JvmField val foilTint: ColorSetting
    @JvmField val design: ModeSetting<Cards.Design>
    @JvmField val title: ModeSetting<Title>
    @JvmField val picture: ModeSetting<Picture>
    @JvmField val exit: ModeSetting<Exit>
    @JvmField val cardSize: SliderSetting
    private val plane = Glitch.Plane()
    private val uv = FloatArray(4)
    private val top = DoubleArray(4)

    init {
        signature(color, -12903590)
        lines = setting(ColorSetting("fatecard.lines", "Lines", "The portrait's line art, the title and the card's art.", ColorSetting.Mode.STATIC, -1185802, -1, 1.0).secondary())
        signature(lines, -1185802)
        foil = setting(ModeSetting<Cards.Foil>("fatecard.material", "Foil", "The border's metal leaf: Gold, Silver, Rose gold, or Custom (the Foil Tint).", Cards.Foil::class.java, Cards.Foil.GOLD).style(ModeSetting.Style.CHIPS).keywords<ModeSetting<Cards.Foil>>("foil", "gold", "silver", "rose gold", "material", "metal"))
        foilTint = setting(ColorSetting("fatecard.foilTint", "Foil Tint", "The foil's color with Custom.", ColorSetting.Mode.STATIC, -1851025, -597080, 1.0).secondary().visibleWhen<ColorSetting>(BooleanSupplier { foil.get() == Cards.Foil.CUSTOM }))
        signature(foilTint, -1851025)
        design = setting(ModeSetting<Cards.Design>("fatecard.design", "Card Design", "The frame on the face and the pattern on the back.", Cards.Design::class.java, Cards.Design.CELESTIAL).style(ModeSetting.Style.CHIPS))
        title = setting(ModeSetting<Title>("fatecard.title", "Title", "Along the bottom of the face: the victim's name, the kill's number in Roman numerals, or nothing.", Title::class.java, Title.NAME).style(ModeSetting.Style.CHIPS))
        picture = setting(ModeSetting<Picture>("fatecard.portrait", "Portrait", "The body on the card: in fine line art, or in full color.", Picture::class.java, Picture.LINE_ART).style(ModeSetting.Style.CHIPS))
        exit = setting(ModeSetting<Exit>("fatecard.exit", "Exit", "How the card goes: burning away from its edges, flying up and shrinking, or shuffled into a deck.", Exit::class.java, Exit.BURN).style(ModeSetting.Style.CHIPS))
        cardSize = look(setting(SliderSetting("fatecard.size", "Card Size", "How big the card is.", 50.0, 150.0, 100.0, 5.0).unit("%")))
    }

    override fun seconds(fx: KillFx): Float {
        return 2.0f
    }

    override fun passes(fx: KillFx): Int {
        return FxPass.SOLID.bit() or FxPass.GLOW.bit()
    }

    override fun start(fx: KillFx) {
        val s = State()
        s.title = when (title.get()) {
            Title.NAME -> fx.ctx.victimName?.trim { it <= ' ' } ?: ""
            Title.NUMERAL -> roman(module.getKillCount() + 1)
            Title.NONE -> ""
        }
        aim(s, -fx.ctx.dirX, -fx.ctx.dirZ)
        s.width = 1.6 * cardSize.getFloat().toDouble() / 100.0 * fx.size.toDouble()
        s.cx = fx.ctx.feetX + s.nX * 0.6
        s.cz = fx.ctx.feetZ + s.nZ * 0.6
        s.cy = fx.ctx.groundY + s.width * 0.75 + 0.04
        fx.data = s
    }

    override fun update(fx: KillFx, dt: Float) {
        val s = fx.data as State?
        if (s == null || !s.placed) {
            return
        }
        if (!s.sparked && fx.t > 0.03f) {
            s.sparked = true
            val col = foilColor()
            val n = fx.count(14.0f, false)
            for (i in 0 until n) {
                val u = (fx.rng.next().toDouble() - 0.5) * s.width
                fx.particles.spawn(1, s.cx + s.rX * u, fx.ctx.groundY + 0.03, s.cz + s.rZ * u, (s.nX * 0.4).toFloat() + fx.rng.signed() * 0.6f, 1.2f + fx.rng.next() * 1.6f, (s.nZ * 0.4).toFloat() + fx.rng.signed() * 0.6f, 0.5f + fx.rng.next() * 0.4f, (0.035f + fx.rng.next() * 0.03f) * fx.size).gravity(6.0f).drag(1.8f).color(col).alpha(fx.alpha()).end(0.01f)
            }
        }
    }

    private fun foilColor(): Int {
        return if (foil.get() == Cards.Foil.CUSTOM) foilTint.getColor(0.5f) else foil.get().material.swatch()
    }

    private fun layout(fx: KillFx, f: FxFrame, s: State, cam: Camera) {
        val c = s.card
        val w = s.width
        var half = w * 0.5
        val rise = Easing.outBack(fx.phase(0.0f, 0.3f), 1.3f)
        val y0 = fx.ctx.groundY - w * 0.75 - 0.02
        var cx = s.cx
        var cy = y0 + (s.cy - y0) * rise.toDouble()
        var cz = s.cz
        var phi = Math.PI * 2 * Easing.inOutCubic(fx.phase(0.7f, 1.3f)).toDouble()
        val theta = Math.PI * Easing.inOutCubic(fx.phase(1.3f, 1.5f)).toDouble()
        var alpha = fx.alpha()
        val e = exitOf(fx)
        val how = exit.get()
        s.deckCount = 0
        if (e > 0.0f) {
            if (how == Exit.FLY) {
                cy += 2.6 * w / 1.6 * Easing.inCubic(e).toDouble()
                phi += Math.PI * 3 * Easing.inQuad(e).toDouble()
                half *= Math.pow(1.0 - e.toDouble(), 1.3)
                alpha *= 1.0f - Easing.smoothstep(0.75f, 1.0f, e)
            } else if (how == Exit.SHUFFLE) {
                val top = deck(fx, f, s, e)
                val m = Easing.inOutCubic(Easing.clamp01(e / 0.45f))
                cx += (top[0] - cx) * m.toDouble()
                cy += (top[1] - cy) * m.toDouble()
                cz += (top[2] - cz) * m.toDouble()
                half += (top[3] - half) * m.toDouble()
            } else if (!Cards.burnWorks()) {
                alpha *= 1.0f - e
            }
        }
        axes(c, s, phi, theta)
        c.x = f.rx(cx)
        c.y = f.ry(cy)
        c.z = f.rz(cz)
        c.half = half
        c.alpha = alpha * nearFade(c, cam)
        c.symbol = 4
        if (fx.t < 0.35000002f) {
            c.cutBelow(f.ry(fx.ctx.groundY))
        } else {
            c.uncut()
        }
    }

    private fun deck(fx: KillFx, f: FxFrame, s: State, e: Float): DoubleArray {
        val w = s.width
        val dh = w * 0.13
        val scale = Easing.outBack(Easing.clamp01(e / 0.3f), 1.4f) * (1.0f - Easing.inCubic(Easing.clamp01((e - 0.75f) / 0.25f)))
        val bx = s.cx + s.nX * w * 0.12
        val bz = s.cz + s.nZ * w * 0.12
        val by = fx.ctx.groundY + 0.04 + w * 0.42 - dh * 1.5 * scale.toDouble()
        val riffle = Math.sin(Math.PI * Easing.clamp01((e - 0.35f) / 0.4f).toDouble()).toFloat()
        val rx = -s.rX
        val rz = -s.rZ
        s.deckCount = if (scale > 0.01f) DECK else 0
        for (k in 0 until s.deckCount) {
            val d = s.deck[k]
            val a = (k.toDouble() - 2.5) * 0.16 * riffle.toDouble()
            val ca = Math.cos(a)
            val sa = Math.sin(a)
            d.rx = rx * ca
            d.ry = -sa
            d.rz = rz * ca
            d.ux = rx * sa
            d.uy = ca
            d.uz = rz * sa
            d.nx = -s.nX
            d.ny = 0.0
            d.nz = -s.nZ
            val stack = 0.006 * w * k.toDouble()
            val reach = dh * 1.5 * scale.toDouble()
            d.x = f.rx(bx + s.nX * stack + d.ux * reach)
            d.y = f.ry(by + d.uy * reach)
            d.z = f.rz(bz + s.nZ * stack + d.uz * reach)
            d.half = dh * scale.toDouble()
            d.alpha = fx.alpha()
            d.uncut()
        }
        val stack = 0.006 * w * 6.0
        top[0] = bx + s.nX * stack
        top[1] = by + dh * 1.5 * scale.toDouble()
        top[2] = bz + s.nZ * stack
        top[3] = dh * scale.toDouble()
        return top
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
            layout(fx, f, s, cam)
            solid(fx, f, s, cam)
        } else if (pass == FxPass.GLOW && s.placed) {
            layout(fx, f, s, cam)
            glow(fx, f, s, cam)
        }
    }

    private fun solid(fx: KillFx, f: FxFrame, s: State, cam: Camera) {
        val c = s.card
        val drawn = Easing.inOutCubic(fx.phase(0.3f, 0.7f))
        val body = fx.t < 0.7f
        val first = drawn < 0.5f

        if (body && first) {
            drawIn(fx, f, s, drawn)
        }
        val e = exitOf(fx)
        if (exit.get() == Exit.BURN && e > 0.0f && Cards.burnWorks()) {
            Cards.burnHoles(c, e, 0, cam)
        }
        meshes(fx, s, c)
        art(fx, s, c)
        if (body && !first) {
            drawIn(fx, f, s, drawn)
        }
    }

    private fun meshes(fx: KillFx, s: State, c: Cards.Card) {
        val gold = goldOf(fx)
        val fl = foil.get()
        val tint = if (fl == Cards.Foil.CUSTOM) foilTint.getColor(0.5f) else -1
        val body = color.getColor(0.5f)
        val face = 0.18f + 0.82f * Easing.smoothstep(0.42000002f, 0.7f, fx.t)
        val cut = c.cut
        val ca = c.cutA
        val cb = c.cutB
        val cd = c.cutD
        val sc = c.half * 2.0
        if (gold < 1.0f) {
            if (gold >= 0.0f) {
                c.cutLine(0.6, 0.8, goldLine(sc, gold))
            }
            MeshBatch.begin(Material.CUSTOM, Finish.SATIN, fx.light, 0.14f, -1, true, true)
            if (c.half > 1.0E-4) {
                Cards.body(c, Cards.withAlpha(body, c.alpha * face))
            }
            for (k in 0 until s.deckCount) {
                Cards.body(s.deck[k], Cards.withAlpha(body, s.deck[k].alpha))
            }
            MeshBatch.end()
        }
        if (gold >= 0.0f && c.half > 1.0E-4) {
            if (gold < 1.0f) {
                c.cutLine(-0.6, -0.8, -goldLine(sc, gold))
            } else {
                c.uncut()
            }
            MeshBatch.begin(fl.material, Finish.METALLIC, fx.light, 0.14f, -1, true, true)
            Cards.body(c, Cards.withAlpha(tint, c.alpha))
            MeshBatch.end()
        }
        restoreCut(c, cut, ca, cb, cd)
        MeshBatch.begin(fl.material, Finish.METALLIC, fx.light, 0.14f, -1, true, true)
        val sweep = fx.t.toDouble() * 1.4 % 1.8 - 0.4
        if (c.half > 1.0E-4) {
            Cards.foil(c, Cards.withAlpha(tint, c.alpha), sweep, true)
        }
        for (k in 0 until s.deckCount) {
            Cards.foil(s.deck[k], Cards.withAlpha(tint, s.deck[k].alpha), sweep + k.toDouble() * 0.2, true)
        }
        MeshBatch.end()
    }

    private fun art(fx: KillFx, s: State, c: Cards.Card) {
        val d = design.get().ordinal
        val gold = goldOf(fx)
        val ink = ColorUtil.shade(lines.getColor(0.5f), fx.light)
        val engraved = ColorUtil.shade(foilColor(), 0.42f * fx.light) or -0x1000000
        val cut = c.cut
        val ca = c.cutA
        val cb = c.cutB
        val cd = c.cutD
        val sc = c.half * 2.0
        RenderState.decal(true)
        RenderState.translucent(false)
        try {
            if (c.half > 1.0E-4) {
                if (gold < 1.0f) {
                    if (gold >= 0.0f) {
                        c.cutLine(0.6, 0.8, goldLine(sc, gold))
                    }
                    faceArt(fx, s, c, d, ink, false)
                }
                if (gold >= 0.0f) {
                    if (gold < 1.0f) {
                        c.cutLine(-0.6, -0.8, -goldLine(sc, gold))
                    } else {
                        c.uncut()
                    }
                    faceArt(fx, s, c, d, engraved, true)
                }
                restoreCut(c, cut, ca, cb, cd)
                val titleAt = 0.8 * sc * -0.5234375
                val goldTitle = gold >= 0.0f && titleAt < goldLine(sc, gold)
                titleText(fx, s, c, if (goldTitle) engraved else ink)
            }
            val back = CardArt.back(d)
            if (back != 0) {
                for (k in 0 until s.deckCount) {
                    val dk = s.deck[k]
                    Cards.decal(dk, back, 0.0f, 0.0f, 1.0f, 1.0f, 0.0, 0.0, 1.0, 1.5, -1, Cards.withAlpha(ink, dk.alpha * 0.9f))
                }
            }
        } finally {
            RenderState.decal(false)
            RenderState.translucent(true)
        }
    }

    private fun faceArt(fx: KillFx, s: State, c: Cards.Card, d: Int, ink: Int, gold: Boolean) {
        val a = c.alpha
        val back = CardArt.back(d)
        if (back != 0) {
            Cards.decal(c, back, 0.0f, 0.0f, 1.0f, 1.0f, 0.0, 0.0, 1.0, 1.5, -1, Cards.withAlpha(ink, a * 0.9f))
        }
        val pictureIn = Easing.smoothstep(0.55f, 0.7f, fx.t)
        if (s.picture < 0 || fx.lod) {
            val face = CardArt.face(d)
            if (face != 0) {
                Cards.decal(c, face, 0.0f, 0.0f, 1.0f, 1.0f, 0.0, 0.0, 1.0, 1.5, 1, Cards.withAlpha(ink, a))
            }
            val sym = CardArt.symbols()
            if (sym != 0 && pictureIn > 0.003f) {
                CardArt.cell(c.symbol, uv)
                Cards.decal(c, sym, uv[0], uv[1], uv[2], uv[3], 0.0, 0.1640625, 0.62, 0.62, 1, Cards.withAlpha(ink, a * pictureIn))
            }
            return
        }
        val face = CardArt.portraitFace(d)
        if (face != 0) {
            Cards.decal(c, face, 0.0f, 0.0f, 1.0f, 1.0f, 0.0, 0.0, 1.0, 1.5, 1, Cards.withAlpha(ink, a))
        }
        if (pictureIn <= 0.003f) {
            return
        }
        val lineArt = picture.get() == Picture.LINE_ART && LineArt.usable()

        val col = if (lineArt) ink else if (gold) ColorUtil.shade(foilColor(), fx.light) or -0x1000000 else ColorUtil.shade(-1, fx.light)
        Vfx.flush()
        if (lineArt) {
            LineArt.begin(3, 0.3f, 0.45f)
        }
        try {
            Cards.decal(c, s.picture, 0.0f, 1.0f, 1.0f, 0.0f, 0.0, 0.0517578125, 0.6640625, 0.99609375, 1, Cards.withAlpha(col, a * pictureIn))
            Vfx.flush()
        } finally {
            if (lineArt) {
                LineArt.end()
            }
        }
    }

    private fun titleText(fx: KillFx, s: State, c: Cards.Card, ink: Int) {
        val a = c.alpha * fx.phase(0.62f, 0.82f)
        if (s.title.isEmpty() || a <= 0.003f || fx.lod || s.picture < 0) {
            return
        }
        val tex = Glitch.atlas()
        val sc = c.half * 2.0
        val z = sc * 0.0255
        plane.set(c.x + c.nx * z, c.y + c.ny * z, c.z + c.nz * z, c.rx, c.ry, c.rz, c.ux, c.uy, c.uz)
        var gh = sc * 0.1328125 * 0.4 / 0.52
        var wide = Glitch.textWidth(s.title) * gh
        val room = sc * 0.5859375
        if (wide > room) {
            gh *= room / wide
            wide = room
        }
        plane.text(tex, s.title, -wide * 0.5, sc * -0.5234375 - gh * 0.26, gh, Cards.withAlpha(ink, a))
    }

    private fun drawIn(fx: KillFx, f: FxFrame, s: State, k: Float) {
        val look = fx.look
        look.kind = BodyLook.SKIN
        look.sweepTo = null
        look.dissolve = -1.0f
        val before = look.alpha
        look.alpha = 1.0f - Easing.smoothstep(0.55f, 0.7f, fx.t)
        val w = s.width
        val scale = w * 0.99609375 / 2.1f.toDouble()
        val feet = w * -0.4462890625 + 0.08f.toDouble() * scale
        val face = w * 0.03
        val px = s.cx + s.nX * face
        val pz = s.cz + s.nZ * face
        for (i in 0 until 6) {
            val q = fx.rest[i]
            val p = fx.parts[i]
            p.copy(q)
            if (k <= 0.0f) continue
            val dx = q.x - fx.ctx.feetX
            val dy = q.y - fx.ctx.feetY
            val dz = q.z - fx.ctx.feetZ
            val across = dx * s.rX + dz * s.rZ
            val tx = px + s.rX * across * scale
            val ty = s.cy + feet + dy * scale
            val tz = pz + s.rZ * across * scale
            p.x = q.x + (tx - q.x) * k.toDouble()
            p.y = q.y + (ty - q.y) * k.toDouble()
            p.z = q.z + (tz - q.z) * k.toDouble()
            p.scale = (1.0 + (scale - 1.0) * k.toDouble()).toFloat()
            p.stretch = (1.0 - 0.97 * k.toDouble()).toFloat()
            p.sx = s.nX
            p.sy = 0.0
            p.sz = s.nZ
            p.ox = px
            p.oy = s.cy
            p.oz = pz
        }
        fx.drawBody(f)
        look.alpha = before
        RenderState.translucent(true)
    }

    private fun glow(fx: KillFx, f: FxFrame, s: State, cam: Camera) {

        val c = s.card
        val alpha = c.alpha
        val calm = Core.instance!!.isReduceFlashing
        val foilCol = foilColor()
        val out = fx.phase(0.0f, 0.06f) * (1.0f - fx.phase(0.25f, 0.5f))
        if (out > 0.01f) {
            val gy = f.ry(fx.ctx.groundY + 0.03)
            for (i in -3..3) {
                val u = i.toDouble() / 3.0 * s.width * 0.5
                Vfx.sprite(Textures.GLOW, f.rx(s.cx + s.rX * u), gy, f.rz(s.cz + s.rZ * u), s.width * 0.35, 0.0f, ColorUtil.mulAlpha(foilCol, 0.28f * out * fx.alpha()))
            }
        }
        if (c.half <= 1.0E-4) {
            return
        }
        val sc = c.half * 2.0
        val pull = Math.sin(Math.PI * fx.phase(0.3f, 0.8f).toDouble()).toFloat()
        if (pull > 0.01f) {
            val z = sc * 0.05
            val y = sc * 0.0517578125
            Vfx.sprite(Textures.GLOW, c.x + c.nx * z + c.ux * y, c.y + c.ny * z + c.uy * y, c.z + c.nz * z + c.uz * y, sc * 0.9, 0.0f, ColorUtil.mulAlpha(lines.getColor(0.5f), (if (calm) 0.12f else 0.22f) * pull * alpha))
        }
        val gold = goldOf(fx)
        if (gold >= 0.0f && gold < 1.0f) {
            val d = goldLine(sc, gold)
            val z = sc * 0.05
            for (i in -5..5) {
                val along = i.toDouble() / 5.0 * sc * 0.9
                val lx = 0.6 * d - 0.8 * along
                val ly = 0.8 * d + 0.6 * along
                if (Math.abs(lx) > sc * 0.5 || Math.abs(ly) > sc * 0.75) continue
                Vfx.sprite(Textures.GLOW, c.x + c.rx * lx + c.ux * ly + c.nx * z, c.y + c.ry * lx + c.uy * ly + c.ny * z, c.z + c.rz * lx + c.uz * ly + c.nz * z, sc * 0.16, 0.0f, ColorUtil.mulAlpha(ColorUtil.core(foilCol), (if (calm) 0.25f else 0.55f) * alpha))
            }
        }
        val e = exitOf(fx)
        if (e <= 0.0f) {
            return
        }
        val how = exit.get()
        if (how == Exit.BURN && Cards.burnWorks()) {
            Cards.burnEdge(c, e, 0.07f, 0, -15809, alpha, cam)
        } else if (how != Exit.SHUFFLE || e > 0.7f) {
            val at = if (how == Exit.SHUFFLE && s.deckCount > 0) s.deck[s.deckCount - 1] else c
            val k = Math.sin(Math.PI * (if (how == Exit.SHUFFLE) Easing.clamp01((e - 0.7f) / 0.3f) else e).toDouble()).toFloat() * fx.alpha()
            val r0 = Math.max(at.half, s.width * 0.08)
            for (i in 0 until 8) {
                val a = i.toDouble() * 0.785 + e.toDouble() * 4.0 + fx.seed.toDouble()
                val r = r0 * (1.2 + 0.6 * e.toDouble() + 0.25 * Math.sin(i.toDouble() * 2.3 + e.toDouble() * 9.0))
                val x = at.x + (at.rx * Math.cos(a) + at.ux * Math.sin(a) * 1.4) * r
                val y = at.y + (at.ry * Math.cos(a) + at.uy * Math.sin(a) * 1.4) * r
                val z = at.z + (at.rz * Math.cos(a) + at.uz * Math.sin(a) * 1.4) * r
                Vfx.sprite(Textures.SPARK, x, y, z, s.width * 0.06, 0.0f, ColorUtil.mulAlpha(ColorUtil.core(foilCol), 0.8f * k))
            }
        }
    }

    override fun stateForTest(fx: KillFx): String? {
        val s = fx.data as State?
        if (s == null) {
            return null
        }
        val t = fx.t
        val phase = when {
            t < 0.3f -> "rising"
            t < 0.7f -> "drawing the body in"
            t < 1.3f -> "turning"
            t < 1.5f -> "flipping"
            else -> exit.get().displayName().lowercase(Locale.ROOT)
        }
        val pic = when {
            fx.lod -> "the symbol (far)"
            !s.tried -> "not yet"
            s.picture < 0 -> "the symbol (no portrait)"
            picture.get() == Picture.LINE_ART -> "line art (" + LineArt.stateForTest() + ")"
            else -> "full color"
        }
        val gold = goldOf(fx)
        return String.format(Locale.ROOT, "%s; card %.2f wide, %s, %s, portrait %s, drawn in %.2f ms; title \"%s\"; exit %.2f (burn %s)%s; light %.2f", phase, s.width, design.get().displayName(), foil.get().displayName(), pic, s.pictureMillis, s.title, exitOf(fx), if (Cards.burnWorks()) "with holes" else "as a fade", if (gold < 0.0f) "" else String.format(Locale.ROOT, ", gold %.2f", gold), fx.light)
    }

    enum class Title(private val label: String, private val details: String) : Displayable {
        NAME("Victim's name", "The player's name"),
        NUMERAL("Roman numeral", "The kill's number this session: I, II, III ..."),
        NONE("None", "No title");

        override fun displayName(): String = label

        override fun description(): String = details
    }

    enum class Picture(private val label: String, private val details: String) : Displayable {
        LINE_ART("Line art", "Fine lines and a few flat tones"),
        FULL_COLOR("Full color", "The body as it was");

        override fun displayName(): String = label

        override fun description(): String = details
    }

    enum class Exit(private val label: String, private val details: String) : Displayable {
        BURN("Burn away", "The card burns away from its edges"),
        FLY("Fly up and shrink", "The card flies up, spinning, and shrinks away"),
        SHUFFLE("Shuffle into a deck", "The card shrinks into a deck that riffles and vanishes");

        override fun displayName(): String = label

        override fun description(): String = details
    }

    private class State {
        var placed = false
        var nX = 0.0
        var nZ = 0.0
        var rX = 0.0
        var rZ = 0.0
        var cx = 0.0
        var cy = 0.0
        var cz = 0.0
        var width = 0.0
        var picture = -1
        var tried = false
        var pictureMillis = 0.0f
        var title = ""
        var sparked = false
        val card = Cards.Card()
        val deck = Array(DECK) { Cards.Card() }
        var deckCount = 0
    }

    companion object {
        private const val RISEN = 0.3f
        private const val DRAWN = 0.7f
        private const val TURNED = 1.3f
        private const val FLIPPED = 1.5f
        private const val EXIT = 0.5f
        private const val PICTURE_FROM = 0.55f
        private const val TITLE_FROM = 0.62f
        private const val TITLE_TO = 0.82f
        private const val GOLD_FROM = 1.02f
        private const val GOLD_TO = 1.27f
        private const val WIDTH = 1.6
        private const val LIFT = 0.04
        private const val CLEAR = 0.18f
        private const val GA = 0.6
        private const val GB = 0.8
        private const val RIM = 0.14f
        private const val EMBER = -15809
        private const val DECK = 6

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
            val dx = f.viewX + cam.posX - fx.ctx.feetX
            val dz = f.viewZ + cam.posZ - fx.ctx.feetZ
            aim(s, dx, dz)
            val dist = Math.max(0.4, Math.min(0.75, Math.sqrt(dx * dx + dz * dz) - 1.8))
            s.cx = fx.ctx.feetX + s.nX * dist
            s.cz = fx.ctx.feetZ + s.nZ * dist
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

        private fun exitOf(fx: KillFx): Float {
            return fx.phase(1.5f, 2.0f)
        }

        private fun goldOf(fx: KillFx): Float {
            return if (!fx.crit || fx.t < 1.02f) -1.0f else fx.phase(1.02f, 1.27f)
        }

        private fun goldLine(s: Double, gold: Float): Double {
            return s * (-0.95 + 1.9 * gold.toDouble())
        }

        private fun axes(c: Cards.Card, s: State, phi: Double, theta: Double) {
            val cp = Math.cos(phi)
            val sp = Math.sin(phi)
            val ct = Math.cos(theta)
            val st = Math.sin(theta)
            val n1x = s.nX * cp + s.rX * sp
            val n1z = s.nZ * cp + s.rZ * sp
            c.rx = s.rX * cp - s.nX * sp
            c.ry = 0.0
            c.rz = s.rZ * cp - s.nZ * sp
            c.ux = n1x * st
            c.uy = ct
            c.uz = n1z * st
            c.nx = n1x * ct
            c.ny = -st
            c.nz = n1z * ct
        }

        private fun nearFade(c: Cards.Card, cam: Camera): Float {
            val vx = cam.posX - c.x
            val vy = cam.posY - c.y
            val vz = cam.posZ - c.z
            val lx = Math.max(-c.half, Math.min(c.half, vx * c.rx + vy * c.ry + vz * c.rz))
            val ly = Math.max(-c.half * 1.5, Math.min(c.half * 1.5, vx * c.ux + vy * c.uy + vz * c.uz))
            return NearCamera.fade(cam, c.x + c.rx * lx + c.ux * ly, c.y + c.ry * lx + c.uy * ly, c.z + c.rz * lx + c.uz * ly)
        }

        private fun restoreCut(c: Cards.Card, cut: Boolean, a: Double, b: Double, d: Double) {
            if (cut) {
                c.cutLine(a, b, d)
            } else {
                c.uncut()
            }
        }

        @JvmStatic
        @JvmName("roman")
        internal fun roman(number: Int): String {
            var n = (Math.max(1, number) - 1) % 3999 + 1
            val values = intArrayOf(1000, 900, 500, 400, 100, 90, 50, 40, 10, 9, 5, 4, 1)
            val digits = arrayOf("M", "CM", "D", "CD", "C", "XC", "L", "XL", "X", "IX", "V", "IV", "I")
            val sb = StringBuilder()
            for (i in 0 until values.size) {
                while (n >= values[i]) {
                    sb.append(digits[i])
                    n -= values[i]
                }
            }
            return sb.toString()
        }
    }
}
