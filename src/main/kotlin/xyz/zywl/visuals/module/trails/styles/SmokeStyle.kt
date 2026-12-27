/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.trails.styles

import xyz.zywl.visuals.fx.Rng
import xyz.zywl.visuals.fx.trail.TrailAnchor
import xyz.zywl.visuals.module.trails.PlayerTrail
import xyz.zywl.visuals.module.trails.TrailFrame
import xyz.zywl.visuals.module.trails.TrailStyle
import xyz.zywl.visuals.module.trails.TrailStyleBase
import xyz.zywl.visuals.module.trails.TrailsModule
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.RenderState
import xyz.zywl.visuals.render.Textures
import xyz.zywl.visuals.render.Vfx
import xyz.zywl.visuals.setting.Displayable
import xyz.zywl.visuals.setting.ModeSetting
import xyz.zywl.visuals.setting.SliderSetting

class SmokeStyle(module: TrailsModule) : TrailStyleBase(
    module, TrailStyle.SMOKE,
    spec().color("Smoke", -5721918).size(0.2, 1.2, 0.45, 0.01).length(2.0).anchor(TrailAnchor.FEET, false).windy(),
) {
    private val rng = Rng()
    @JvmField val variant = setting(ModeSetting("smoke.variant", "Variant", "Smoke, mist or ink.", Variant::class.java, Variant.SMOKE))
    @JvmField val rise = setting(SliderSetting("smoke.rise", "Rise", "How fast the puffs rise.", 0.0, 100.0, 40.0, 1.0).unit("%"))
    @JvmField val spread = setting(SliderSetting("smoke.spread", "Spread", "How far the puffs spread sideways.", 0.0, 100.0, 50.0, 1.0).unit("%"))
    @JvmField val turbulence = setting(SliderSetting("smoke.turbulence", "Turbulence", "How much the puffs swirl.", 0.0, 100.0, 40.0, 1.0).unit("%"))

    override fun newStore(): TrailStyleBase.Store = Puffs()

    fun sortedForTest(f: TrailFrame): Boolean {
        val pf = f.store(type) as Puffs? ?: return true
        for (o in 1 until pf.n) {
            if (pf.dist[pf.order[o]] > pf.dist[pf.order[o - 1]] + 1.0E-9) return false
        }
        return true
    }

    override fun render(p: PlayerTrail, f: TrailFrame) {
        if (p.ghost) return
        val due = piecesDue(p, if (p.isShot) SHOT_PER_BLOCK else PER_BLOCK, 10)
        if (due == 0) return
        val puffs = store<Puffs>(f)!!
        val yaw = Math.toRadians(p.pose.bodyYaw.toDouble())
        val fx = (-Math.sin(yaw)).toFloat()
        val fz = Math.cos(yaw).toFloat()
        val w = wind(f, p.headX, p.headY, p.headZ)
        val windX = w[0]
        val windY = w[1]
        val windZ = w[2]
        val sp = spread.getFloat() / 100.0f
        val up = rise.getFloat() / 100.0f
        val tb = turbulence.getFloat() / 100.0f
        val sz = size.getFloat() * Math.sqrt(Math.max(0.25f, 1.0f + speedBoost(p.speed)).toDouble()).toFloat() * p.widthScale
        for (i in 0 until due) {
            if (module.piecesFull(f) || crowded(p, puffs.n, Puffs.CAP)) return
            placePiece(p, i)
            rng.seed((f.now * 3001.0).toInt() + i * 97 + p.entityId * 13)
            val x = p.headX - fx * 0.2 + rng.signed() * 0.12
            val y = p.headY + 0.05 + rng.next() * 0.1
            val z = p.headZ - fz * 0.2 + rng.signed() * 0.12
            if (f.nearFade(x, y, z) < 0.4f) continue
            val k = puffs.add()
            puffs.x[k] = x
            puffs.y[k] = y
            puffs.z[k] = z
            puffs.vx[k] = windX + rng.signed() * 0.6f * sp - fx * 0.3f
            puffs.vy[k] = windY + (0.15f + rng.next() * 0.5f) * up
            puffs.vz[k] = windZ + rng.signed() * 0.6f * sp - fz * 0.3f
            puffs.born[k] = puffs.clock
            puffs.life[k] = lifeOf(p, SHOT_PER_BLOCK, Puffs.CAP, lengthNow(p.speed)) * (0.75f + rng.next() * 0.5f)
            puffs.size[k] = sz * (0.7f + rng.next() * 0.6f) * near(p, f, x, y, z)
            puffs.rot[k] = rng.next() * 6.283f
            puffs.spin[k] = rng.signed() * 0.6f
            puffs.alpha[k] = p.alpha
            puffs.colorPos[k] = rng.next()
            puffs.turb[k] = 0.2f + 1.2f * tb
            puffs.phase[k] = rng.next() * 6.283f
            puffs.speed[k] = p.speed
            puffs.tint[k] = tint
        }
    }

    override fun drawStore(f: TrailFrame, store: TrailStyleBase.Store) {
        val pf = store as Puffs

        for (i in 0 until pf.n) {
            val dx = pf.x[i] - f.eyeX
            val dy = pf.y[i] - f.eyeY
            val dz = pf.z[i] - f.eyeZ
            pf.dist[i] = dx * dx + dy * dy + dz * dz
            var j = i
            while (j > 0 && pf.dist[pf.order[j - 1]] < pf.dist[i]) {
                pf.order[j] = pf.order[j - 1]
                --j
            }
            pf.order[j] = i
        }
        val v = variant.get()
        val op = opacity.getFloat() / 100.0f
        val g = glow.getFloat() / 100.0f
        if (v == Variant.MIST) RenderState.additive() else RenderState.translucent(false)
        for (o in 0 until pf.n) {
            val i = pf.order[o]
            val u = Math.min(1.0f, (pf.clock - pf.born[i]) / Math.max(0.05f, pf.life[i]))
            val wx = pf.x[i]
            val wy = pf.y[i]
            val wz = pf.z[i]
            val a = op * pf.alpha[i] * Math.min(1.0f, u * 8.0f) * fade(u) * f.nearFade(wx, wy, wz) * f.fog(wx, wy, wz)
            if (a <= 0.004f) continue
            val s = pf.size[i] * (1.0f + 1.6f * u)
            val c = lit(if (pf.tint[i] != 0) pf.tint[i] else colorAt(pf.colorPos[i], u, pf.speed[i], f.colorTime, 0.0f), f, wx, wy, wz)
            val x = wx - f.viewX
            val y = wy - f.viewY
            val z = wz - f.viewZ
            when (v) {
                Variant.MIST -> Vfx.sprite(Textures.SMOKE, x, y, z, s.toDouble(), pf.rot[i], ColorUtil.mulAlpha(ColorUtil.lerp(c, -1, 0.35f), a * 0.5f))
                Variant.INK -> Vfx.sprite(Textures.SMOKE, x, y, z, s.toDouble(), pf.rot[i], ColorUtil.mulAlpha(-15725032, a * 0.8f))
                Variant.SMOKE -> Vfx.sprite(Textures.SMOKE, x, y, z, s.toDouble(), pf.rot[i], ColorUtil.mulAlpha(c, a * 0.7f))
            }
        }
        if (v == Variant.INK && g > 0.0f) {
            RenderState.additive()
            for (o in 0 until pf.n) {
                val i = pf.order[o]
                val u = Math.min(1.0f, (pf.clock - pf.born[i]) / Math.max(0.05f, pf.life[i]))
                val wx = pf.x[i]
                val wy = pf.y[i]
                val wz = pf.z[i]
                val a = op * pf.alpha[i] * Math.min(1.0f, u * 8.0f) * fade(u) * f.nearFade(wx, wy, wz) * f.fog(wx, wy, wz) * g
                if (a <= 0.004f) continue
                val s = pf.size[i] * (1.0f + 1.6f * u) * 1.12f
                val c = lit(if (pf.tint[i] != 0) pf.tint[i] else colorAt(pf.colorPos[i], u, pf.speed[i], f.colorTime, 0.0f), f, wx, wy, wz)
                Vfx.sprite(Textures.SMOKE, wx - f.viewX, wy - f.viewY, wz - f.viewZ, s.toDouble(), pf.rot[i] + 0.4f, ColorUtil.mulAlpha(c, a * 0.22f))
            }
        }
        RenderState.additive()
    }

    enum class Variant(private val label: String, private val details: String) : Displayable {
        SMOKE("Smoke", "Soft, see-through puffs"),
        MIST("Mist", "Bright, airy light"),
        INK("Ink", "Dark curls with a thin glowing edge");

        override fun displayName(): String = label

        override fun description(): String = details
    }

    internal class Puffs : TrailStyleBase.Store {
        @JvmField val x = DoubleArray(CAP)
        @JvmField val y = DoubleArray(CAP)
        @JvmField val z = DoubleArray(CAP)
        @JvmField val vx = FloatArray(CAP)
        @JvmField val vy = FloatArray(CAP)
        @JvmField val vz = FloatArray(CAP)
        @JvmField val born = FloatArray(CAP)
        @JvmField val life = FloatArray(CAP)
        @JvmField val size = FloatArray(CAP)
        @JvmField val rot = FloatArray(CAP)
        @JvmField val spin = FloatArray(CAP)
        @JvmField val alpha = FloatArray(CAP)
        @JvmField val colorPos = FloatArray(CAP)
        @JvmField val turb = FloatArray(CAP)
        @JvmField val phase = FloatArray(CAP)
        @JvmField val speed = FloatArray(CAP)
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
            var w = 0
            val damp = Math.exp(-0.9 * dt).toFloat()
            for (i in 0 until n) {
                val age = clock - born[i]
                if (age >= life[i]) continue
                val t = age * 1.3f + phase[i]
                vx[i] = vx[i] * damp + Math.sin((t * 1.7f).toDouble()).toFloat() * turb[i] * dt
                vz[i] = vz[i] * damp + Math.cos((t * 1.3f + phase[i]).toDouble()).toFloat() * turb[i] * dt
                vy[i] = vy[i] * damp + 0.25f * turb[i] * dt * Math.sin((t * 0.9f).toDouble()).toFloat()
                x[i] += vx[i] * dt
                y[i] += vy[i] * dt
                z[i] += vz[i] * dt
                rot[i] += spin[i] * dt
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
            born[b] = born[a]
            life[b] = life[a]
            size[b] = size[a]
            rot[b] = rot[a]
            spin[b] = spin[a]
            alpha[b] = alpha[a]
            colorPos[b] = colorPos[a]
            turb[b] = turb[a]
            phase[b] = phase[a]
            speed[b] = speed[a]
            tint[b] = tint[a]
        }


        override fun size(): Int = n

        override fun clear() {
            n = 0
            oldest = 0
        }

        companion object {
            const val CAP = 320
        }
    }

    private companion object {
        const val PER_BLOCK = 5.0
        const val SHOT_PER_BLOCK = 1.8
    }
}
