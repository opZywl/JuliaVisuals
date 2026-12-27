/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.trails.styles

import xyz.zywl.visuals.fx.Rng
import xyz.zywl.visuals.fx.trail.GroundCache
import xyz.zywl.visuals.fx.trail.TrailAnchor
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
import xyz.zywl.visuals.setting.Displayable
import xyz.zywl.visuals.setting.ModeSetting
import xyz.zywl.visuals.setting.SliderSetting

class EmbersStyle(module: TrailsModule) : TrailStyleBase(
    module, TrailStyle.EMBERS,
    spec().color("Embers", -30147).size(0.02, 0.3, 0.12, 0.01).length(1.0).anchor(TrailAnchor.FEET, false).animated().windy(),
) {
    private val rng = Rng()
    private val ground = GroundCache()
    private var bursts = 0
    @JvmField val variant = setting(ModeSetting("embers.variant", "Variant", "Sparks, embers or flames.", Variant::class.java, Variant.SPARKS))
    @JvmField val gravity = setting(SliderSetting("embers.gravity", "Gravity or Rise", "How fast sparks fall, or (Embers, Flames) how fast they rise.", 0.0, 200.0, 100.0, 5.0).unit("%"))
    @JvmField val bounce = setting(BooleanSetting("embers.bounce", "Bounce", "Sparks bounce once on the ground.", true))
    @JvmField val flicker = setting(SliderSetting("embers.flicker", "Flicker", "How much they flicker.", 0.0, 100.0, 50.0, 1.0).unit("%"))

    override fun addLookTargets(out: MutableList<SliderSetting>) {
        out.add(flicker)
    }

    override fun newStore(): TrailStyleBase.Store = Wisps()

    fun burstsForTest(): Int = bursts

    override fun drawStore(f: TrailFrame, store: TrailStyleBase.Store) {
        val ws = store as Wisps
        Textures.ensureTrailsLoaded()

        for (i in 0 until ws.n) {
            val dx = ws.x[i] - f.eyeX
            val dy = ws.y[i] - f.eyeY
            val dz = ws.z[i] - f.eyeZ
            ws.dist[i] = dx * dx + dy * dy + dz * dz
            var j = i
            while (j > 0 && ws.dist[ws.order[j - 1]] < ws.dist[i]) {
                ws.order[j] = ws.order[j - 1]
                --j
            }
            ws.order[j] = i
        }
        val glowAmount = glow.getFloat() / 100.0f
        val flick = flicker.getFloat() / 100.0f
        val rate = 14.0f * animSpeed!!.getFloat() / 100.0f
        for (pass in 0 until 2) {
            if (pass == 0) RenderState.translucent(false) else RenderState.additive()
            for (o in 0 until ws.n) {
                val i = ws.order[o]
                val age = ws.clock - ws.born[i]
                val u = Math.min(1.0f, age / Math.max(0.05f, ws.life[i]))
                val wx = ws.x[i]
                val wy = ws.y[i]
                val wz = ws.z[i]
                val wave = Math.sin((age * 23.0f + ws.phase[i] * 40.0f).toDouble()).toFloat()
                val a = ws.alpha[i] * Easing.smoothstep(0.0f, 0.12f, u) * (1.0f - Easing.smoothstep(0.35f, 1.0f, u)) *
                    (1.0f - flick * 0.35f * (0.5f + 0.5f * wave)) * f.nearFade(wx, wy, wz) * f.fog(wx, wy, wz)
                if (a <= 0.004f) continue
                val h = ws.size[i] * (1.0f - 0.55f * u)
                val half = h * 0.5f
                val frame = (age * rate + ws.phase[i] * 4.0f).toInt() % 4
                val u0 = frame / 4.0f
                val u1 = (frame + 1) / 4.0f
                val c = lit(if (ws.tint[i] != 0) ws.tint[i] else colorAt(ws.spot[i], u, ws.speed[i], f.colorTime, 0.0f), f, wx, wy, wz)
                val x = wx - f.viewX
                val y = wy - f.viewY + half * 0.9
                val z = wz - f.viewZ
                if (pass == 0) {
                    Vfx.sprite(Textures.FLAME, x, y, z, half * 0.8, half.toDouble(), ws.lean[i], u0, 0.0f, u1, 1.0f, ColorUtil.mulAlpha(c, a * 0.65f))
                    continue
                }
                Vfx.sprite(Textures.FLAME, x, y, z, half * 0.8, half.toDouble(), ws.lean[i], u0, 0.0f, u1, 1.0f, ColorUtil.mulAlpha(c, a * (0.35f + 0.4f * glowAmount)))
                Vfx.sprite(Textures.FLAME, x, y - half * 0.25, z, half * 0.45, half * 0.6, ws.lean[i], u0, 0.0f, u1, 1.0f, ColorUtil.mulAlpha(ColorUtil.core(c), a * 0.6f))
            }
        }
        RenderState.additive()
    }

    override fun render(p: PlayerTrail, f: TrailFrame) {
        if (p.ghost) return
        val v = variant.get()
        val st = p.style
        var extra = 0
        if (v == Variant.SPARKS && f.dt > 0.0f) {
            val vars = st!!.vars
            val yaw = p.pose.bodyYaw
            val last = vars[2].toFloat()
            val turn = Math.abs(((yaw - last) % 360.0f + 540.0f) % 360.0f - 180.0f) / f.dt
            if (vars[3] != 0.0 && turn > 240.0f && p.growing) extra += 2
            if (p.growing) {
                vars[0] = 0.0
                vars[1] = Math.max(p.speed.toDouble(), vars[1] - 2.0 * f.dt)
            } else if (vars[0] == 0.0) {
                vars[0] = 1.0
                if (vars[3] != 0.0 && vars[1] > 4.8) {
                    extra += 10
                    ++bursts
                }
                vars[1] = 0.0
            }
            vars[2] = yaw.toDouble()
            vars[3] = 1.0
        }
        val perBlock = when (v) {
            Variant.FLAMES -> if (p.isShot) 3.0 else 5.0
            Variant.EMBERS -> 4.0
            Variant.SPARKS -> 6.0
        }
        val steady = piecesDue(p, perBlock, 14)
        val due = steady + extra
        if (due == 0) return
        val yawR = Math.toRadians(p.pose.bodyYaw.toDouble())
        val fx = (-Math.sin(yawR)).toFloat()
        val fz = Math.cos(yawR).toFloat()
        val w = wind(f, p.headX, p.headY, p.headZ)
        val windX = w[0]
        val windY = w[1]
        val windZ = w[2]
        val g = gravity.getFloat() / 100.0f
        val whole = size.getFloat() * Math.sqrt(Math.max(0.25f, 1.0f + speedBoost(p.speed)).toDouble()).toFloat() * p.widthScale
        val life = lengthNow(p.speed)
        val op = opacity.getFloat() / 100.0f * p.alpha
        val twinkle = flicker.getFloat() >= 25.0f
        val pool = f.pieces(type)
        val floor = if (p.isShot) ground.surface(f.world, p.headX, p.headY + 0.3, p.headZ, 0.6, 6.0) else p.pose.y
        for (i in 0 until due) {
            if (module.piecesFull(f)) return
            if (i < steady) placePiece(p, i)
            rng.seed((f.now * 4099.0).toInt() + i * 131 + p.entityId * 7)
            val x = p.headX - fx * 0.15 + rng.signed() * 0.18
            val y = p.headY + rng.next() * 0.06
            val z = p.headZ - fz * 0.15 + rng.signed() * 0.18
            if (f.nearFade(x, y, z) < 0.4f) continue
            val sz = whole * near(p, f, x, y, z)
            val side = rng.signed()
            when (v) {
                Variant.EMBERS -> {
                    pool.spawn(7, x, y, z, windX + rng.signed() * 0.35f, (0.4f + rng.next() * 0.8f) * g + windY, windZ + rng.signed() * 0.35f, life * (0.8f + rng.next() * 0.8f), sz * (0.6f + rng.next() * 0.6f))
                        .gravity(-0.5f * g).drag(0.7f).alpha(op).sway(0.0f, rng.next() * 10.0f).flags(if (twinkle) 2 else 0)
                    colorPiece(pool, rng.next(), 0.0f, p.speed)
                }
                Variant.FLAMES -> {
                    val ws = store<Wisps>(f)!!
                    if (crowded(p, ws.n, Wisps.CAP)) return
                    val k = ws.add()
                    ws.x[k] = x
                    ws.y[k] = if (p.isShot) y else p.pose.y + 0.02
                    ws.z[k] = z
                    ws.vx[k] = windX * 0.6f + rng.signed() * 0.12f
                    ws.vz[k] = windZ * 0.6f + rng.signed() * 0.12f
                    ws.vy[k] = 0.2f * g
                    ws.rise[k] = (0.7f + rng.next() * 0.6f) * g + windY
                    ws.born[k] = ws.clock
                    ws.life[k] = lifeOf(p, perBlock, Wisps.CAP, Math.min(0.95f, life * (0.45f + rng.next() * 0.3f)))
                    ws.size[k] = sz * (4.5f + rng.next() * 2.0f)
                    ws.alpha[k] = op
                    ws.spot[k] = rng.next()
                    ws.speed[k] = p.speed
                    ws.phase[k] = rng.next()
                    ws.lean[k] = rng.signed() * 0.18f
                    ws.tint[k] = tint
                    if (!(rng.next() < 0.25f)) continue
                    pool.spawn(7, x, y + 0.1, z, windX + rng.signed() * 0.4f, (1.0f + rng.next()) * g + windY, windZ + rng.signed() * 0.4f, life * (0.8f + rng.next() * 0.5f), sz * 0.6f)
                        .gravity(-0.6f * g).drag(0.8f).alpha(op).sway(0.0f, rng.next() * 10.0f).flags(2)
                    colorPiece(pool, rng.next(), 0.0f, p.speed)
                }
                Variant.SPARKS -> {
                    val back = 1.5f + rng.next() * 2.2f
                    val up = 1.4f + rng.next() * 1.8f
                    val vx = -fx * back + -fz * side * 1.3f
                    val vz = -fz * back + fx * side * 1.3f
                    pool.spawn(2, x, if (p.isShot) y else p.pose.y + 0.05, z, vx, if (p.isShot) up * 0.6f else up, vz, Math.min(1.2f, life * (0.35f + rng.next() * 0.35f)), sz * (0.5f + rng.next() * 0.6f))
                        .gravity(13.0f * g).drag(0.4f).ground(floor, if (bounce.get()) 1 else 0, 0.35f)
                        .alpha(op).hot(0.8f).sway(0.0f, rng.next() * 10.0f).flags(if (twinkle) 2 else 0)
                    val spot = rng.next()
                    if (colorAlong.get() == TrailStyleBase.ColorAlong.BY_SPEED || tint != 0) {
                        colorPiece(pool, spot, 0.0f, p.speed)
                    } else {
                        pool.color(color, spot)
                    }
                }
            }
        }
    }

    enum class Variant(private val label: String, private val details: String) : Displayable {
        SPARKS("Sparks", "Fast sparks scraped off behind your feet, bouncing once"),
        EMBERS("Embers", "Glowing specks floating up, flickering and cooling"),
        FLAMES("Flames", "Soft flame wisps licking up from the path");

        override fun displayName(): String = label

        override fun description(): String = details
    }

    internal class Wisps : TrailStyleBase.Store {
        @JvmField val x = DoubleArray(CAP)
        @JvmField val y = DoubleArray(CAP)
        @JvmField val z = DoubleArray(CAP)
        @JvmField val vx = FloatArray(CAP)
        @JvmField val vy = FloatArray(CAP)
        @JvmField val vz = FloatArray(CAP)
        @JvmField val rise = FloatArray(CAP)
        @JvmField val born = FloatArray(CAP)
        @JvmField val life = FloatArray(CAP)
        @JvmField val size = FloatArray(CAP)
        @JvmField val alpha = FloatArray(CAP)
        @JvmField val spot = FloatArray(CAP)
        @JvmField val speed = FloatArray(CAP)
        @JvmField val phase = FloatArray(CAP)
        @JvmField val lean = FloatArray(CAP)
        @JvmField val order = IntArray(CAP)
        @JvmField val tint = IntArray(CAP)
        @JvmField val dist = DoubleArray(CAP)

        @JvmField var n = 0
        @JvmField var oldest = 0
        @JvmField var clock = 0.0f

        fun add(): Int {
            if (n < CAP) return n++
            val i = oldest
            oldest = (oldest + 1) % CAP
            return i
        }

        override fun update(dt: Float) {
            clock += dt
            if (dt <= 0.0f) return
            val damp = Math.exp(-2.0 * dt).toFloat()
            val toRise = Math.exp(-4.0 * dt).toFloat()
            var w = 0
            for (i in 0 until n) {
                if (clock - born[i] >= life[i]) continue
                vx[i] *= damp
                vz[i] *= damp
                vy[i] = rise[i] + (vy[i] - rise[i]) * toRise
                x[i] += vx[i] * dt
                y[i] += vy[i] * dt
                z[i] += vz[i] * dt
                if (w != i) copy(i, w)
                ++w
            }
            n = w
            oldest = 0
        }

        private fun copy(a: Int, b: Int) {
            x[b] = x[a]
            y[b] = y[a]
            z[b] = z[a]
            vx[b] = vx[a]
            vy[b] = vy[a]
            vz[b] = vz[a]
            rise[b] = rise[a]
            born[b] = born[a]
            life[b] = life[a]
            size[b] = size[a]
            alpha[b] = alpha[a]
            spot[b] = spot[a]
            speed[b] = speed[a]
            phase[b] = phase[a]
            lean[b] = lean[a]
            tint[b] = tint[a]
        }


        override fun size(): Int = n

        override fun clear() {
            n = 0
            oldest = 0
        }

        companion object {
            const val CAP = 256
        }
    }
}
