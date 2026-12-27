/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.trails.styles

import xyz.zywl.visuals.fx.Rng
import xyz.zywl.visuals.fx.trail.TrailAnchor
import xyz.zywl.visuals.module.particles.LibraryImageSetting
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
import xyz.zywl.visuals.setting.EnumSetSetting
import xyz.zywl.visuals.setting.SliderSetting

class IconsStyle(module: TrailsModule) : TrailStyleBase(
    module, TrailStyle.ICONS,
    spec().color("Icons", -36944).size(0.1, 0.8, 0.3, 0.01).length(1.6).anchor(TrailAnchor.BACK, false).animated().windy().along(TrailStyleBase.ColorAlong.HEAD_TO_TAIL),
) {
    private val rng = Rng()
    private val picked = IntArray(Icon.entries.size)
    private var pickedCount = 0
    @JvmField val icons = setting(EnumSetSetting("icons.set", "Icon Set", "Which icons pop out (each is a random one of these).", Icon::class.java, true, Icon.HEARTS))
    @JvmField val image = setting(LibraryImageSetting("icons.image", "Icon Image", "An image from the Particles section's library (a missing file is left out).")).also { it.visibleWhen<LibraryImageSetting> { icons.includes(Icon.CUSTOM) } }
    @JvmField val floatUp = setting(SliderSetting("icons.floatUp", "Float Up", "How fast the icons float up.", 0.0, 100.0, 50.0, 1.0).unit("%"))
    @JvmField val spin = setting(SliderSetting("icons.spin", "Spin", "How much the icons turn as they float.", 0.0, 100.0, 40.0, 1.0).unit("%"))
    @JvmField val bounce = setting(SliderSetting("icons.bounce", "Bounce", "How bouncy their pop-in is.", 0.0, 100.0, 60.0, 1.0).unit("%"))
    @JvmField val tintIcons = setting(BooleanSetting("icons.tint", "Tint", "Tint the icons with the color; off, images keep their own colors.", true))

    override fun addLookTargets(out: MutableList<SliderSetting>) {
        out.add(floatUp)
    }

    override fun newStore(): TrailStyleBase.Store = Icons()

    private fun pick() {
        pickedCount = 0
        for (i in Icon.entries) {
            if (!icons.includes(i)) continue
            val t = texture(i)
            if (t > 0) picked[pickedCount++] = t
        }
        if (pickedCount == 0) picked[pickedCount++] = Textures.HEART
    }

    private fun texture(i: Icon): Int = when (i) {
        Icon.STARS -> Textures.STAR
        Icon.SPARKLES -> Textures.SPARKLE
        Icon.NOTES -> Textures.NOTE
        Icon.PETALS -> Textures.PETAL
        Icon.SNOWFLAKES -> Textures.SNOWFLAKE
        Icon.SKULLS -> Textures.SKULL
        Icon.CUSTOM -> {
            val texture = image.texture()
            if (texture <= 0) image.warnIfMissing("Trails \u203a Icons", "it is left out of the icon set")
            texture
        }
        Icon.HEARTS -> Textures.HEART
    }

    override fun render(p: PlayerTrail, f: TrailFrame) {
        if (p.ghost) return
        val due = piecesDue(p, 1.8, 6)
        if (due == 0) return
        Textures.ensureTrailsLoaded()
        pick()
        val ic = store<Icons>(f)!!
        val yaw = Math.toRadians(p.pose.bodyYaw.toDouble())
        val fx = (-Math.sin(yaw)).toFloat()
        val fz = Math.cos(yaw).toFloat()
        val w = wind(f, p.headX, p.headY, p.headZ)
        val windX = w[0]
        val windY = w[1]
        val windZ = w[2]
        val up = floatUp.getFloat() / 100.0f
        val sp = spin.getFloat() / 100.0f
        val sz = size.getFloat() * Math.sqrt(Math.max(0.25f, 1.0f + speedBoost(p.speed)).toDouble()).toFloat() * p.widthScale
        for (i in 0 until due) {
            if (module.piecesFull(f) || crowded(p, ic.n, Icons.CAP)) return
            placePiece(p, i)
            rng.seed((f.now * 5003.0).toInt() + i * 211 + p.entityId * 17)
            val side = rng.signed()
            val x = p.headX - fx * 0.25 - (fz * side) * 0.25
            val y = p.headY + rng.signed() * 0.15
            val z = p.headZ - fz * 0.25 + (fx * side) * 0.25
            if (f.nearFade(x, y, z) < 0.5f) continue
            val k = ic.add()
            ic.x[k] = x
            ic.y[k] = y
            ic.z[k] = z
            val out = 0.5f + 0.6f * rng.next()
            ic.vx[k] = windX - fx * out - fz * side * 0.6f
            ic.vz[k] = windZ - fz * out + fx * side * 0.6f
            ic.vy[k] = windY + 0.6f + 0.6f * rng.next()
            ic.rise[k] = windY + (0.15f + 1.1f * up) * (0.8f + 0.4f * rng.next())
            ic.born[k] = ic.clock
            ic.life[k] = lengthNow(p.speed) * (0.8f + 0.4f * rng.next())
            ic.size[k] = sz * (0.8f + 0.4f * rng.next()) * near(p, f, x, y, z)
            ic.rot[k] = rng.signed() * 0.35f
            ic.spin[k] = rng.signed() * (0.3f + 2.2f * sp) * Math.sqrt((animSpeed!!.getFloat() / 100.0f).toDouble()).toFloat()
            ic.alpha[k] = p.alpha
            ic.spot[k] = rng.next()
            ic.speed[k] = p.speed
            ic.phase[k] = rng.next() * 6.283f
            ic.tex[k] = picked[Math.min(pickedCount - 1, (rng.next() * pickedCount).toInt())]
            ic.tint[k] = tint
        }
    }

    override fun drawStore(f: TrailFrame, store: TrailStyleBase.Store) {
        val ic = store as Icons

        for (i in 0 until ic.n) {
            val dx = ic.x[i] - f.eyeX
            val dy = ic.y[i] - f.eyeY
            val dz = ic.z[i] - f.eyeZ
            ic.dist[i] = dx * dx + dy * dy + dz * dz
            var j = i
            while (j > 0 && ic.dist[ic.order[j - 1]] < ic.dist[i]) {
                ic.order[j] = ic.order[j - 1]
                --j
            }
            ic.order[j] = i
        }
        val op = opacity.getFloat() / 100.0f
        val g = glow.getFloat() / 100.0f
        val bn = bounce.getFloat() / 100.0f
        val tinted = tintIcons.get()
        if (g > 0.0f) {
            RenderState.additive()
            for (o in 0 until ic.n) {
                val i = ic.order[o]
                val a = strength(ic, i, f, op)
                if (a <= 0.004f) continue
                val c = iconColor(ic, i, f, tinted)
                Vfx.sprite(Textures.GLOW, ic.x[i] - f.viewX, ic.y[i] - f.viewY, ic.z[i] - f.viewZ, (scale(ic, i, bn) * (1.4f + 1.2f * g)).toDouble(), 0.0f, ColorUtil.mulAlpha(c, a * 0.35f * g))
            }
        }
        RenderState.translucent(false)
        for (o in 0 until ic.n) {
            val i = ic.order[o]
            val a = strength(ic, i, f, op)
            if (a <= 0.004f) continue
            val c = iconColor(ic, i, f, tinted)
            Vfx.sprite(ic.tex[i], ic.x[i] - f.viewX, ic.y[i] - f.viewY, ic.z[i] - f.viewZ, scale(ic, i, bn).toDouble(), ic.rot[i], ColorUtil.mulAlpha(c, a))
        }
        RenderState.additive()
    }

    private fun iconColor(ic: Icons, i: Int, f: TrailFrame, tinted: Boolean): Int {
        val c = if (!tinted) -1 else if (ic.tint[i] != 0) ic.tint[i] else colorAt(ic.spot[i], age(ic, i), ic.speed[i], f.colorTime, 0.0f)
        return lit(c, f, ic.x[i], ic.y[i], ic.z[i])
    }

    private fun age(ic: Icons, i: Int): Float = Math.min(1.0f, (ic.clock - ic.born[i]) / Math.max(0.05f, ic.life[i]))

    private fun strength(ic: Icons, i: Int, f: TrailFrame, op: Float): Float {
        val wx = ic.x[i]
        val wy = ic.y[i]
        val wz = ic.z[i]
        return op * ic.alpha[i] * fade(age(ic, i)) * f.nearFade(wx, wy, wz) * f.fog(wx, wy, wz)
    }

    private fun scale(ic: Icons, i: Int, bn: Float): Float {
        val t = Easing.clamp01((ic.clock - ic.born[i]) / 0.28f)
        val s = if (bn > 0.0f) Easing.outBack(t, 0.6f + 3.4f * bn) else Easing.outCubic(t)
        return ic.size[i] * Math.max(0.0f, s)
    }

    enum class Icon(private val label: String, private val details: String) : Displayable {
        HEARTS("Hearts", "Hearts"),
        STARS("Stars", "Five-point stars"),
        SPARKLES("Sparkles", "Four-point sparkles"),
        NOTES("Music notes", "Music notes"),
        PETALS("Petals", "Flower petals"),
        SNOWFLAKES("Snowflakes", "Snowflakes"),
        SKULLS("Skulls", "Skulls"),
        CUSTOM("Custom image", "An image from the Particles section's library");

        override fun displayName(): String = label

        override fun description(): String = details
    }

    internal class Icons : TrailStyleBase.Store {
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
        @JvmField val rot = FloatArray(CAP)
        @JvmField val spin = FloatArray(CAP)
        @JvmField val alpha = FloatArray(CAP)
        @JvmField val spot = FloatArray(CAP)
        @JvmField val speed = FloatArray(CAP)
        @JvmField val phase = FloatArray(CAP)
        @JvmField val tex = IntArray(CAP)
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
            val damp = Math.exp(-1.6 * dt).toFloat()
            var w = 0
            for (i in 0 until n) {
                val age = clock - born[i]
                if (age >= life[i]) continue
                vx[i] *= damp
                vz[i] *= damp
                vy[i] = rise[i] + (vy[i] - rise[i]) * damp
                val sway = Math.sin((age * 2.3f + phase[i]).toDouble()).toFloat() * 0.12f
                x[i] += (vx[i] + sway * Math.cos(phase[i].toDouble()).toFloat()) * dt
                y[i] += vy[i] * dt
                z[i] += (vz[i] + sway * Math.sin(phase[i].toDouble()).toFloat()) * dt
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
            rise[b] = rise[a]
            born[b] = born[a]
            life[b] = life[a]
            size[b] = size[a]
            rot[b] = rot[a]
            spin[b] = spin[a]
            alpha[b] = alpha[a]
            spot[b] = spot[a]
            speed[b] = speed[a]
            phase[b] = phase[a]
            tex[b] = tex[a]
            tint[b] = tint[a]
        }


        override fun size(): Int = n

        override fun clear() {
            n = 0
            oldest = 0
        }

        companion object {
            const val CAP = 200
        }
    }
}
