/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.kill.styles

import net.minecraft.client.renderer.GlStateManager
import xyz.zywl.visuals.fx.FxFrame
import xyz.zywl.visuals.fx.kit.Paper
import xyz.zywl.visuals.fx.pass.FxPass
import xyz.zywl.visuals.module.kill.KillEffectsModule
import xyz.zywl.visuals.module.kill.KillFx
import xyz.zywl.visuals.module.kill.KillStyle
import xyz.zywl.visuals.module.kill.KillStyleBase
import xyz.zywl.visuals.render.BodyProxy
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
import xyz.zywl.visuals.setting.BooleanSetting
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.Displayable
import xyz.zywl.visuals.setting.ModeSetting
import xyz.zywl.visuals.setting.SliderSetting
import java.util.Locale

class FoldAwayStyle(module: KillEffectsModule) : KillStyleBase(
    module, KillStyle.FOLD_AWAY,
    ColorSetting(
        "foldaway.color", "Paper", "The paper's back, and both its sides with Keep Skin Colors off.",
        ColorSetting.Mode.STATIC, -19294, -10587, 1.0
    )
) {
    @JvmField val shape: ModeSetting<FinalShape>
    @JvmField val flyAway: BooleanSetting
    @JvmField val keepSkin: BooleanSetting
    @JvmField val paperTexture: BooleanSetting
    @JvmField val foldSpeed: SliderSetting
    private val pose = Paper.Pose()
    private val fold = FloatArray(32)
    private val lift = FloatArray(32)
    private val map = DoubleArray(6)
    private val at = DoubleArray(3)
    private val hsb = FloatArray(3)

    init {
        signature(color, -19294)
        shape = setting(ModeSetting(
            "foldaway.shape", "Final Shape", "What the sheet folds into.", FinalShape::class.java, FinalShape.CRANE
        ).style(ModeSetting.Style.CHIPS))
        flyAway = setting(BooleanSetting(
            "foldaway.flyAway", "Fly Away", "It flies off into the sky. Off: it drops, settles on the ground and stays like any body (Linger, Body End).", true
        ))
        keepSkin = setting(BooleanSetting(
            "foldaway.keepSkin", "Keep Skin Colors", "The print in the skin's colors on white paper. Off: all in the paper's color.", true
        ))
        paperTexture = setting(BooleanSetting("foldaway.texture", "Paper Texture", "The paper's fibers.", true))
        foldSpeed = look(setting(SliderSetting("foldaway.foldSpeed", "Fold Speed", "How fast it folds.", 50.0, 200.0, 100.0, 5.0).unit("%")))
    }

    private fun foldEnd(): Float = FLAT + FOLD / Math.max(0.5f, foldSpeed.getFloat() / 100.0f)

    override fun seconds(fx: KillFx): Float = foldEnd() + if (flyAway.get()) FLY else DROP

    override fun leavesBody(): Boolean = !flyAway.get()

    override fun passes(fx: KillFx): Int = FxPass.SOLID.bit()

    override fun start(fx: KillFx) {
        val s = State()
        aim(s, -fx.ctx.dirX, -fx.ctx.dirZ)
        s.kind = shape.get().ordinal
        s.shape = SHAPES[s.kind]
        s.folded = foldEnd()
        s.fly = flyAway.get()
        fx.data = s
    }

    private fun folds(s: State, progress: Float) {
        val n = STEP_COUNT[s.kind]
        val steps = STEPS[s.kind]
        for (q in 0 until s.shape.points()) {
            val local = Easing.clamp01((progress * n - steps[q]) / 0.78f)
            fold[q] = Easing.inOutCubic(local)
            lift[q] = 0.0f
        }
        if (s.shape === Paper.STAR) {
            for (k in 0 until 5) {
                val local = Easing.clamp01((progress * n - k) / 0.78f)
                lift[2 + k] = (Math.sin(Math.PI * local) * 0.5).toFloat()
            }
        }
    }

    private fun scale(fx: KillFx, s: State, progress: Float): Double =
        SHEET[s.kind] * fx.size * (1.0 - 0.30000000000000004 * Easing.smoothstep(0.0f, 1.0f, progress))

    private fun foldedScale(fx: KillFx, s: State): Double = SHEET[s.kind] * fx.size * FOLDED

    private fun middleY(fx: KillFx, s: State): Double = fx.ctx.groundY + MIDDLE[s.kind] * fx.size

    private fun figure(fx: KillFx): Double = FIG * fx.size

    private fun figureFeet(fx: KillFx, s: State): Double = (MIDDLE[s.kind] + FIGURE_Y[s.kind]) * fx.size - 0.9 * figure(fx)

    private fun printMap(fx: KillFx, s: State) {
        val sheet = SHEET[s.kind] * fx.size
        val fig = figure(fx)
        val mid = MIDDLE[s.kind] * fx.size
        val feet = figureFeet(fx, s)
        map[0] = 0.0
        map[1] = sheet / (fig * 1.4f)
        map[2] = 0.5
        map[3] = sheet / (fig * 2.1f)
        map[4] = 0.0
        map[5] = ((mid - feet) / fig + 0.08f) / 2.1f
    }

    private fun flightAt(fx: KillFx, s: State, e: Float) {
        val away = AWAY * fx.size * Math.pow(e.toDouble(), 1.5)
        val up = RISE * fx.size * Math.pow(e.toDouble(), 1.2)
        at[0] = fx.ctx.feetX - s.nX * away
        at[1] = middleY(fx, s) + up
        at[2] = fx.ctx.feetZ - s.nZ * away
    }

    override fun update(fx: KillFx, dt: Float) {
        val s = fx.data as State? ?: return
        if (!s.placed || fx.t < s.folded) return
        val e = after(fx, s)
        if (s.fly) {
            if (fx.crit && e < 0.6f) {
                s.confettiDue += dt * 40.0f * fx.intensity * if (fx.lod) 0.5f else 1.0f
                while (s.confettiDue >= 1.0f) {
                    s.confettiDue -= 1.0f
                    flightAt(fx, s, e)
                    confetti(fx, at[0], at[1], at[2], Paper.PASTEL_SET[fx.rng.nextInt(Paper.PASTEL_SET.size)], 0.6f)
                    s.confetti++
                }
            }
            return
        }
        val rest = fx.ctx.groundY + REST[s.kind] * foldedScale(fx, s)
        if (!s.dropping) {
            s.dropping = true
            s.dropY = middleY(fx, s)
            s.dropVy = 0.6
        }
        if (!s.settled) {
            s.dropVy -= 14.0 * dt
            s.dropY += s.dropVy * dt
            if (s.dropY <= rest) {
                s.dropY = rest
                if (!s.bounced && s.dropVy < -1.0) {
                    s.bounced = true
                    s.dropVy = -s.dropVy * 0.22
                } else {
                    s.dropVy = 0.0
                    s.settled = true
                }
            }
        }
        if (fx.endPhase() > 0.0f && fx.bodyEnd == KillEffectsModule.BodyEnd.DUST && !s.scrapped) {
            s.scrapped = true
            val n = fx.count(16.0f, false)
            val back = color.getColor(0.5f)
            val front = if (keepSkin.get()) FRONT_PAPER else back
            for (i in 0 until n) {
                confetti(
                    fx, fx.ctx.feetX + fx.rng.signed() * 0.3, s.dropY + 0.05, fx.ctx.feetZ + fx.rng.signed() * 0.3,
                    if (i % 2 == 0) front else back, 1.4f
                )
            }
        }
    }

    private fun confetti(fx: KillFx, x: Double, y: Double, z: Double, col: Int, lift: Float) {
        val a = fx.rng.next() * Math.PI * 2.0
        val out = 0.3f + fx.rng.next() * 0.5f
        fx.particles.spawn(
            9, x, y, z, Math.cos(a).toFloat() * out, lift * (0.5f + fx.rng.next()), Math.sin(a).toFloat() * out,
            1.1f + fx.rng.next() * 0.5f, (0.06f + fx.rng.next() * 0.03f) * fx.size
        ).gravity(2.6f).drag(2.9f).axis((-Math.sin(a)).toFloat(), 0.0f, Math.cos(a).toFloat())
            .spin(fx.rng.next() * 6.28f, fx.rng.signed() * 4.0f).sway(0.4f, fx.rng.next() * 6.28f)
            .texture(Textures.WHITE).color(ColorUtil.shade(col, fx.light) or OPAQUE).alpha(fx.alpha())
            .fade(0.02f, 0.7f).flags(4).ground(fx.ctx.groundY + 0.02, 0, 0.0f).wind(PAPER_WIND)
    }

    override fun renderPass(fx: KillFx, f: FxFrame, pass: FxPass) {
        val s = fx.data as State? ?: return
        if (pass != FxPass.SOLID) return
        val cam = Vfx.camera()
        if (!s.placed) {
            s.placed = true
            aim(s, f.viewX + cam.posX - fx.ctx.feetX, f.viewZ + cam.posZ - fx.ctx.feetZ)
        }
        if (!s.tried && !fx.lod) capture(fx, s)
        if (fx.t >= SHEET_FROM) paper(fx, f, s)
        if (fx.t < FLAT) body(fx, f, s)
    }

    private fun body(fx: KillFx, f: FxFrame, s: State) {
        val look = fx.look
        val t = fx.t
        val skin = keepSkin.get()
        look.params[2] = (if (paperTexture.get()) 1 else 0) or (if (skin) 0 else 2)
        look.tint = color.getColor(0.5f) or OPAQUE
        look.tintAmount = if (skin) 0.0f else 1.0f
        look.worldLight = fx.light
        if (t < PAPERED) {
            look.kind = BodyLook.SKIN
            look.sweepTo = BodyLook.PAPER
            look.sweep = Easing.inOutCubic(t / PAPERED)
            look.sweepMode = 2
            look.sweepOX = fx.ctx.impactX
            look.sweepOY = fx.ctx.impactY
            look.sweepOZ = fx.ctx.impactZ
            look.sweepSpan = 2.2f * fx.size
            look.sweepEdgeColor = -2326
        } else {
            look.kind = BodyLook.PAPER
            look.sweepTo = null
        }
        val before = look.alpha
        look.alpha = 1.0f - Easing.smoothstep(BODY_GONE_FROM, FLAT, t)
        val k = Easing.inOutCubic(fx.phase(PAPERED, FLAT))
        val fig = figure(fx)
        val feet = figureFeet(fx, s)
        val px = fx.ctx.feetX + s.nX * BODY_OUT
        val pz = fx.ctx.feetZ + s.nZ * BODY_OUT
        for (i in 0 until 6) {
            val q = fx.rest[i]
            val p = fx.parts[i]
            p.copy(q)
            if (k <= 0.0f) continue
            val dx = q.x - fx.ctx.feetX
            val dy = q.y - fx.ctx.feetY
            val dz = q.z - fx.ctx.feetZ
            val across = dx * s.rX + dz * s.rZ
            val tx = px + s.rX * across * fig
            val ty = fx.ctx.groundY + feet + dy * fig
            val tz = pz + s.rZ * across * fig
            p.x = q.x + (tx - q.x) * k
            p.y = q.y + (ty - q.y) * k
            p.z = q.z + (tz - q.z) * k
            p.scale = (1.0 + (fig - 1.0) * k).toFloat()
            p.stretch = (1.0 - 0.97 * k).toFloat()
            p.sx = s.nX
            p.sy = 0.0
            p.sz = s.nZ
            p.ox = px
            p.oy = fx.ctx.groundY + feet
            p.oz = pz
        }
        fx.drawBody(f)
        look.alpha = before
        look.tintAmount = 0.0f
        RenderState.translucent(true)
    }

    private fun paper(fx: KillFx, f: FxFrame, s: State) {
        var alpha = fx.alpha() * Easing.smoothstep(SHEET_FROM, SHEET_TO, fx.t)
        val progress = folding(fx, s)
        folds(s, progress)
        val p = pose
        p.pointFold = fold
        p.pointLift = lift
        p.arc = ARC
        p.fold = progress.toDouble()
        p.flap = 0.0
        var phi = 0.0
        var roll = 0.0
        var spin = 0.0
        var cx = fx.ctx.feetX
        var cy = middleY(fx, s)
        var cz = fx.ctx.feetZ
        var sc = scale(fx, s, progress)
        if (fx.t >= s.folded) {
            val e = after(fx, s)
            sc = foldedScale(fx, s)
            if (s.fly) {
                flightAt(fx, s, e)
                cx = at[0]
                cy = at[1]
                cz = at[2]
                val dAway = 6.75 * Math.sqrt(Math.max(e.toDouble(), 0.001))
                val dUp = 3.12 * Math.pow(Math.max(e.toDouble(), 0.001), 0.2)
                val climb = Math.atan2(dUp, dAway)
                if (s.shape === Paper.STAR) {
                    spin = 7.853981633974483 * Math.pow(e.toDouble(), 1.2)
                } else {
                    phi = (1.5707963267948966 - climb) * Easing.smoothstep(0.0f, 0.3f, e)
                    roll = (if (s.shape === Paper.PLANE) 0.12 else 0.2) * Math.sin(8.79645943005142 * e) * Easing.smoothstep(0.2f, 0.45f, e)
                }
                if (s.shape === Paper.CRANE) {
                    p.flap = if (e < 0.45f) 0.6 * Math.sin(Math.PI * 4 * e / 0.45) else 0.25 * Math.sin(Math.PI * 6 * e)
                }
                sc *= 1.0 - 0.7 * Math.pow(e.toDouble(), 1.3)
                alpha *= 1.0f - Easing.smoothstep(0.7f, 1.0f, e)
            } else {
                phi = 1.5707963267948966 * Easing.smoothstep(0.0f, 0.35f, e)
                if (s.dropping) cy = s.dropY
                val end = fx.endPhase()
                if (end > 0.0f) {
                    alpha *= when (fx.bodyEnd) {
                        KillEffectsModule.BodyEnd.SINK -> {
                            cy -= Easing.inCubic(end) * 0.5 * fx.size
                            1.0f - Easing.smoothstep(0.7f, 1.0f, end)
                        }
                        KillEffectsModule.BodyEnd.DUST -> 1.0f - Easing.smoothstep(0.0f, 0.5f, end)
                        else -> 1.0f - Easing.smoothstep(0.0f, 1.0f, end)
                    }
                }
            }
        }
        if (alpha <= 0.003f || sc <= 1.0E-4) return
        axes(p, s, phi, roll, spin)
        p.x = f.rx(cx)
        p.y = f.ry(cy)
        p.z = f.rz(cz)
        p.scale = sc
        val skin = keepSkin.get()
        val back = ColorUtil.mulAlpha(color.getColor(0.5f) or OPAQUE, alpha)
        val front = if (skin) ColorUtil.mulAlpha(FRONT_PAPER, alpha) else back
        MeshBatch.begin(Material.CUSTOM, Finish.MATTE, fx.light, RIM, -1, true, alpha >= 0.999f)
        Paper.sides(s.shape, p, front, back)
        MeshBatch.end()
        RenderState.translucent(true)
        RenderState.decal(true)
        RenderState.translucent(false)
        try {
            if (s.picture >= 0 && !fx.lod) {
                printMap(fx, s)
                print(fx, s, p, skin, alpha)
            }
            if (paperTexture.get()) {
                val ink = ColorUtil.mulAlpha(ColorUtil.shade(color.getColor(0.5f), 0.45f * fx.light) or OPAQUE, 0.32f * alpha)
                Paper.fibers(s.shape, p, ink)
            }
            Vfx.flush()
        } finally {
            RenderState.decal(false)
            RenderState.translucent(true)
        }
    }

    private fun print(fx: KillFx, s: State, p: Paper.Pose, skin: Boolean, alpha: Float) {
        val lineArt = !skin && LineArt.usable()
        val col = if (skin) ColorUtil.shade(-1, fx.light) or OPAQUE
        else ColorUtil.shade(color.getColor(0.5f), (if (lineArt) 0.42f else 0.85f) * fx.light) or OPAQUE
        Vfx.flush()
        GlStateManager.enableCull()
        if (lineArt) LineArt.begin(3, 0.3f, 0.45f)
        try {
            Paper.print(s.shape, p, s.picture, map, ColorUtil.mulAlpha(col, alpha))
            Vfx.flush()
        } finally {
            if (lineArt) LineArt.end()
            GlStateManager.disableCull()
        }
    }

    override fun focus(fx: KillFx, out: DoubleArray): Boolean {
        val s = fx.data as State? ?: return false
        if (!s.fly || fx.t < s.folded) return false
        flightAt(fx, s, after(fx, s))
        out[0] = at[0]
        out[1] = at[2]
        return true
    }

    override fun stateForTest(fx: KillFx): String? {
        val s = fx.data as State? ?: return null
        val t = fx.t
        val phase = when {
            t < PAPERED -> "turning to paper"
            t < FLAT -> "flattening into the sheet"
            t < s.folded -> "folding"
            s.fly -> "flying away"
            s.settled -> if (fx.endPhase() > 0.0f) "body end" else "lying there"
            else -> "dropping"
        }
        val pic = when {
            fx.lod -> "plain paper (far)"
            !s.tried -> "not yet"
            s.picture < 0 -> "plain paper (no portrait)"
            keepSkin.get() -> "in color"
            LineArt.usable() -> "line art in the paper's color"
            else -> "tinted with the paper's color"
        }
        val progress = folding(fx, s)
        val count = STEP_COUNT[s.kind]
        val step = Math.min(count, Math.floor((progress * count).toDouble()).toInt() + if (progress > 0.0f) 1 else 0)
        return String.format(
            Locale.ROOT, "%s; %s, fold %.2f (crease %d of %d), %s at %.0f %%; print %s (drawn in %.2f ms); after %.2f%s; %d confetti; light %.2f",
            phase, shape.get().displayName(), progress, step, count, if (s.fly) "flies" else "drops", foldSpeed.getFloat(),
            pic, s.pictureMillis, if (fx.t >= s.folded) after(fx, s) else 0.0f,
            if (s.fly) "" else String.format(Locale.ROOT, ", at %.2f above the ground", s.dropY - fx.ctx.groundY),
            s.confetti, fx.light
        )
    }

    enum class FinalShape(private val label: String, private val details: String) : Displayable {
        CRANE("Crane", "A paper crane that flaps twice and flies off"),
        PLANE("Paper plane", "A paper dart that glides away"),
        STAR("Star", "A puffy folded star that spins away"),
        BOAT("Boat", "A paper boat that sails up into the sky");

        override fun displayName(): String = label
        override fun description(): String = details
    }

    private class State {
        var placed = false
        var nX = 0.0
        var nZ = 0.0
        var rX = 0.0
        var rZ = 0.0
        var kind = 0
        lateinit var shape: Paper.Shape
        var folded = 0.0f
        var fly = false
        var picture = -1
        var tried = false
        var pictureMillis = 0.0f
        var dropY = 0.0
        var dropVy = 0.0
        var dropping = false
        var settled = false
        var bounced = false
        var confettiDue = 0.0f
        var confetti = 0
        var scrapped = false
    }

    private companion object {
        const val PAPERED = 0.3f
        const val FLAT = 0.5f
        const val FOLD = 0.8f
        const val FLY = 0.9f
        const val DROP = 0.6f
        const val SHEET_FROM = 0.36f
        const val SHEET_TO = 0.48f
        const val BODY_GONE_FROM = 0.42f
        const val FIG = 0.9
        const val FOLDED = 0.7
        const val ARC = 0.35
        const val AWAY = 4.5
        const val RISE = 2.6
        const val FRONT_PAPER = -988191
        const val PAPER_WIND = 0.6f
        const val BODY_OUT = 0.012
        const val RIM = 0.06f
        const val OPAQUE = -0x1000000
        val SHEET = doubleArrayOf(1.05, 1.21, 1.15, 1.25)
        val MIDDLE = doubleArrayOf(1.05, 1.24, 1.0, 1.28)
        val FIGURE_Y = doubleArrayOf(0.0, -0.2, 0.0, 0.0)
        val REST = doubleArrayOf(0.3, 0.28, 0.24, 0.2)
        val SHAPES = arrayOf(Paper.CRANE, Paper.PLANE, Paper.STAR, Paper.BOAT)
        val STEPS = arrayOf(
            intArrayOf(0, 0, 0, 0, 0, 1, 1, 3, 3, 1, 1, 4, 0, 0, 5, 5, 2, 2),
            intArrayOf(0, 0, 0, 2, 3, 1),
            intArrayOf(5, 5, 0, 1, 2, 3, 4, 5, 5, 5, 5, 5),
            intArrayOf(3, 3, 2, 2, 0, 1, 4, 4, 4)
        )
        val STEP_COUNT = intArrayOf(6, 4, 6, 5)

        fun aim(s: State, dx: Double, dz: Double) {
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

        fun capture(fx: KillFx, s: State) {
            s.tried = true
            if (!Portrait.available()) return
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

        fun folding(fx: KillFx, s: State): Float = fx.phase(FLAT, s.folded)

        fun after(fx: KillFx, s: State): Float = fx.phase(s.folded, s.folded + if (s.fly) FLY else DROP)

        fun axes(p: Paper.Pose, s: State, phi: Double, roll: Double, spin: Double) {
            val cp = Math.cos(phi)
            val sp = Math.sin(phi)
            var fx = -s.nX * sp
            var fy = cp
            var fz = -s.nZ * sp
            var ux = s.nX * cp
            var uy = sp
            var uz = s.nZ * cp
            var rx = s.rX
            var ry = 0.0
            var rz = s.rZ
            if (spin != 0.0) {
                val c = Math.cos(spin)
                val sn = Math.sin(spin)
                val nfx = fx * c + rx * sn
                val nfy = fy * c + ry * sn
                val nfz = fz * c + rz * sn
                val nrx = rx * c - fx * sn
                val nry = ry * c - fy * sn
                val nrz = rz * c - fz * sn
                fx = nfx
                fy = nfy
                fz = nfz
                rx = nrx
                ry = nry
                rz = nrz
            }
            if (roll != 0.0) {
                val c = Math.cos(roll)
                val sn = Math.sin(roll)
                val nux = ux * c + rx * sn
                val nuy = uy * c + ry * sn
                val nuz = uz * c + rz * sn
                val nrx = rx * c - ux * sn
                val nry = ry * c - uy * sn
                val nrz = rz * c - uz * sn
                ux = nux
                uy = nuy
                uz = nuz
                rx = nrx
                ry = nry
                rz = nrz
            }
            p.fx = fx
            p.fy = fy
            p.fz = fz
            p.ux = ux
            p.uy = uy
            p.uz = uz
            p.rx = rx
            p.ry = ry
            p.rz = rz
        }
    }
}
