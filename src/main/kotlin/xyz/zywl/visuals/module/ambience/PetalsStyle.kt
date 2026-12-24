/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.ambience

import net.minecraft.util.MathHelper
import xyz.zywl.visuals.module.particles.LibraryImageSetting
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.render.MiniMesh
import xyz.zywl.visuals.render.RenderState
import xyz.zywl.visuals.render.Textures
import xyz.zywl.visuals.render.Vfx
import xyz.zywl.visuals.setting.BooleanSetting
import xyz.zywl.visuals.setting.Displayable
import xyz.zywl.visuals.setting.ModeSetting
import xyz.zywl.visuals.setting.SliderSetting

internal class PetalsStyle(module: AmbienceModule) : AmbientStyleBase(module, AmbientStyle.PETALS, spec()) {
    private val flow = FloatArray(3)
    private val corner = DoubleArray(12)

    @JvmField val kind = setting(ModeSetting("petals.kind", "Type", "What falls.", Kind::class.java, Kind.CHERRY))
    @JvmField val image = setting(LibraryImageSetting("petals.image", "Image", "The image that falls (from Particles > Custom Images)."))

    init {
        image.visibleWhen<LibraryImageSetting> { kind.get() == Kind.CUSTOM }
    }

    @JvmField val tinted = setting(BooleanSetting("petals.tinted", "Tinted", "Use the color above instead of their own colors.", false))
    @JvmField val fallSpeed = setting(SliderSetting("petals.fall", "Fall Speed", "How fast they fall.", 0.2, 3.0, 1.0, 0.05).unit("×"))
    @JvmField val flutter = setting(SliderSetting("petals.flutter", "Flutter", "How much they tumble and swing as they fall.", 0.0, 100.0, 60.0, 5.0).unit("%"))

    protected override fun spawn(env: AmbientEnv, i: Int, r: Float, fresh: Boolean): Boolean {
        if (!randomPlace(env, i, r, 0.0f)) return false
        val p = pool
        if (!fresh && !p.ground!![i].isNaN()) {
            val top = bandTop(env, i)
            val y = Math.max(p.ground!![i] + lowest().toDouble(), top - rng.next().toDouble() * Math.min(2.0, top - p.ground!![i]))
            if (!env.solidAt(p.x!![i], y, p.z!![i])) {
                p.teleport(i, p.x!![i], y, p.z!![i])
            }
        }
        p.a!![i] = rng.next() * 6.283f
        p.b!![i] = rng.signed() * 1.5f
        p.c!![i] = rng.next() * 6.283f
        p.vx!![i] = MathHelper.cos(p.c!![i] * 2.3f)
        p.vz!![i] = MathHelper.sin(p.c!![i] * 2.3f)
        val k = kind.get()
        p.d!![i] = if (k == Kind.AUTUMN) {
            if (rng.next() < 0.55f) 2.0f else 1.0f
        } else if (k == Kind.GREEN) 1.0f else 0.0f
        p.e!![i] = 0.0f
        p.size!![i] = rng.range(0.7f, 1.3f)
        p.life!![i] = rng.range(0.75f, 1.25f)
        return true
    }

    protected override fun step(env: AmbientEnv, i: Int, r: Float, dt: Float): Boolean {
        val p = pool
        if (p.e!![i] > 0.0f) {
            p.e!![i] += dt
            return p.e!![i] < SETTLE_SECONDS
        }
        val sp = speed.getFloat()
        val fl = flutter.getFloat() / 100.0f
        windAt(env, i, followWind.getFloat() / 100.0f, flow)
        val phase = p.age!![i] * 2.4f * sp + p.c!![i]
        val swing = MathHelper.sin(phase)
        val fall = 0.95f * fallSpeed.getFloat() * p.life!![i] * (1.0f - 0.45f * fl * swing * swing)
        val sx = p.vx!![i] * swing * fl * 1.1f
        val sz = p.vz!![i] * swing * fl * 1.1f
        val nx = p.x!![i] + ((flow[0] + sx) * sp * dt).toDouble()
        val ny = p.y!![i] + ((flow[1] * 0.3f - fall) * sp * dt).toDouble()
        val nz = p.z!![i] + ((flow[2] + sz) * sp * dt).toDouble()
        p.a!![i] += p.b!![i] * sp * dt
        var top = if (env.outdoorsOnly) env.groundAt(nx, nz) else Double.NaN
        var hit = !top.isNaN() && ny <= top
        if (!hit && !env.outdoorsOnly && env.solidAt(nx, ny, nz)) {
            hit = true
            top = Math.floor(ny) + 1.0
        }
        if (hit && checkNotNull(collides).get()) {
            if (env.liquidAt(nx, top - 0.5, nz) || !env.outdoorsOnly && env.solidAt(nx, top + 0.05, nz)) return false
            p.x!![i] = nx
            p.y!![i] = top + 0.02
            p.z!![i] = nz
            p.e!![i] = 0.001f
            return true
        }
        if (!p.ground!![i].isNaN() && ny < p.ground!![i] - 3.0) return false
        p.x!![i] = nx
        p.y!![i] = ny
        p.z!![i] = nz
        if (!top.isNaN()) p.ground!![i] = top
        return true
    }

    protected override fun wrap(env: AmbientEnv, i: Int, r: Float): Boolean = pool.e!![i] > 0.0f || super.wrap(env, i, r)

    private fun ownColor(i: Int): Int = when (kind.get()) {
        Kind.AUTUMN -> AUTUMN[(hash(i, 9) * AUTUMN.size.toFloat()).toInt() % AUTUMN.size]
        Kind.GREEN -> GREEN[(hash(i, 9) * GREEN.size.toFloat()).toInt() % GREEN.size]
        Kind.CUSTOM -> -1
        Kind.CHERRY -> CHERRY[(hash(i, 9) * CHERRY.size.toFloat()).toInt() % CHERRY.size]
    }

    override fun draw(env: AmbientEnv) {
        val r = radius(env)
        val custom = if (kind.get() == Kind.CUSTOM) image.texture() else -1
        val useCustom = custom > 0
        val cell = 0.33333334f
        val s0 = 0.3f * size.getFloat()
        val order = backToFront(env)
        RenderState.translucent(false)
        for (k in 0 until pool.count) {
            val i = order[k]
            val s = s0 * pool.size!![i]
            if (!place(env, i, s)) continue
            var alpha = fade(env, i, r)
            if (pool.e!![i] > 0.0f) {
                alpha *= 1.0f - Easing.smoothstep(0.88000005f, SETTLE_SECONDS, pool.e!![i])
            }
            if (alpha <= 0.004f || fogK >= 1.0f) continue
            val baseColor = if (tinted.get()) color.getColor(hash(i, 9)) else ownColor(i)
            val c = fogColor(env, lit(env, baseColor))
            val tex: Int
            val u0: Float
            val u1: Float
            if (useCustom) {
                tex = custom
                u0 = 0.0f
                u1 = 1.0f
            } else {
                tex = Textures.FOLIAGE_ATLAS
                u0 = pool.d!![i].toInt().toFloat() * cell
                u1 = u0 + cell
            }
            flutterQuad(env, i, tex, u0, u1, s, c, alpha)
        }
        Vfx.flush()
    }

    private fun flutterQuad(env: AmbientEnv, i: Int, tex: Int, u0: Float, u1: Float, s: Float, c: Int, a: Float) {
        val p = pool
        val half = s.toDouble() * 0.5
        val yaw = (p.a!![i] + p.b!![i] * speed.getFloat() * 0.05f * (env.partialTicks - 1.0f)).toDouble()
        val landed = p.e!![i] > 0.0f
        val t = p.age!![i].toDouble() + env.partialTicks.toDouble() * 0.05
        val fl = flutter.getFloat() / 100.0f
        val rock = if (landed) 0.0 else 0.6 * fl.toDouble() * Math.sin(t * 2.4 * speed.getFloat().toDouble() + p.c!![i].toDouble()) + 0.5 +
            (if (fl > 0.0f) 0.6 * Math.sin(t * 0.9 + p.c!![i].toDouble() * 3.0) else 0.0)
        val ax = (hash(i, 1) * 2.0f - 1.0f).toDouble()
        val az = (hash(i, 2) * 2.0f - 1.0f).toDouble()
        MiniMesh.rotation(ax, 0.15, az, rock)
        val cy = Math.cos(yaw)
        val sy = Math.sin(yaw)
        val ux = cy * half
        val uz = sy * half
        val vx = -sy * half
        val vz = cy * half
        corner(ux, uz, vx, vz, -1, -1, 0)
        corner(ux, uz, vx, vz, 1, -1, 3)
        corner(ux, uz, vx, vz, 1, 1, 6)
        corner(ux, uz, vx, vz, -1, 1, 9)
        val light = (0.72 + 0.28 * Math.abs(MiniMesh.ry(0.0, 1.0, 0.0))).toFloat()
        val shaded = ColorUtil.mulAlpha(ColorUtil.shade(c, light), a)
        val lift = if (landed) 0.012 else 0.0
        Vfx.quadUV(
            tex,
            rx + corner[0], ry + corner[1] + lift, rz + corner[2], u0.toDouble(), 1.0, shaded,
            rx + corner[3], ry + corner[4] + lift, rz + corner[5], u1.toDouble(), 1.0, shaded,
            rx + corner[6], ry + corner[7] + lift, rz + corner[8], u1.toDouble(), 0.0, shaded,
            rx + corner[9], ry + corner[10] + lift, rz + corner[11], u0.toDouble(), 0.0, shaded
        )
    }

    private fun corner(ux: Double, uz: Double, vx: Double, vz: Double, a: Int, b: Int, offset: Int) {
        val lx = ux * a.toDouble() + vx * b.toDouble()
        val lz = uz * a.toDouble() + vz * b.toDouble()
        corner[offset] = MiniMesh.rx(lx, 0.0, lz)
        corner[offset + 1] = MiniMesh.ry(lx, 0.0, lz)
        corner[offset + 2] = MiniMesh.rz(lx, 0.0, lz)
    }

    enum class Kind(private val display: String, private val details: String) : Displayable {
        CHERRY("Cherry Petals", "Pink petals"),
        AUTUMN("Autumn Leaves", "Red, orange and golden leaves"),
        GREEN("Green Leaves", "Fresh green leaves"),
        CUSTOM("Custom Image", "An image from Particles > Custom Images");

        override fun displayName(): String = display
        override fun description(): String = details
    }

    private companion object {
        val CHERRY = intArrayOf(-18475, -13857, -24892, -10522, -548412)
        val AUTUMN = intArrayOf(-2074837, -1013212, -1525719, -4179669, -4889315, -678078)
        val GREEN = intArrayOf(-9650102, -11624643, -7613606, -12612561, -6039177)
        const val SETTLE_SECONDS = 2.2f

        fun spec() = AmbientStyleBase.Spec().apply {
            baseDensity = 0.005f
            nearBias = 1.6f
            opacity = 95.0f
            glow = false
            followWind = 70.0f
            heightMin = 0.0f
            heightMax = 16.0f
            heightLimit = 50.0f
            cap = 600
            collides = true
            light = true
            densityHelp = "How many petals or leaves there are."
        }
    }
}
