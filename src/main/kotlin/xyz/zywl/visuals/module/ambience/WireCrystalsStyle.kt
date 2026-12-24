/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.ambience

import xyz.zywl.visuals.fx.Neon
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.render.MiniMesh
import xyz.zywl.visuals.render.Polyhedra
import xyz.zywl.visuals.render.RenderState
import xyz.zywl.visuals.render.Textures
import xyz.zywl.visuals.render.Vfx
import xyz.zywl.visuals.setting.Displayable
import xyz.zywl.visuals.setting.ModeSetting
import xyz.zywl.visuals.setting.SliderSetting

internal class WireCrystalsStyle(module: AmbienceModule) : AmbientStyleBase(module, AmbientStyle.WIRE_CRYSTALS, spec()) {
    @JvmField val shapes: ModeSetting<Shapes>
    @JvmField val crystalSize: SliderSetting
    @JvmField val spin: SliderSetting
    @JvmField val edgeThickness: SliderSetting
    @JvmField val faceOpacity: SliderSetting
    private val flow = FloatArray(3)

    init {
        shapes = setting(ModeSetting<Shapes>("crystals.shapes", "Shapes", "Which shapes float around.", Shapes::class.java, Shapes.MIXED))
        crystalSize = setting(SliderSetting("crystals.crystalSize", "Crystal Size", "How big the crystals are.", 0.2, 1.5, 0.75, 0.05).unit(" blocks"))
        spin = setting(SliderSetting("crystals.spin", "Spin Speed", "How fast they tumble.", 0.0, 3.0, 1.0, 0.05).unit("\u00d7"))
        edgeThickness = setting(SliderSetting("crystals.edge", "Edge Thickness", "How thick the glowing edges are.", 0.3, 3.0, 1.0, 0.05).unit("\u00d7"))
        faceOpacity = setting(SliderSetting("crystals.faces", "Face Opacity", "How strongly the faces are tinted.", 0.0, 60.0, 12.0, 1.0).unit("%"))
    }

    protected override fun spawn(env: AmbientEnv, i: Int, r: Float, fresh: Boolean): Boolean {
        if (!randomPlace(env, i, r, 0.0f)) {
            return false
        }
        val p = pool
        p.a!![i] = rng.next() * 6.283f
        p.b!![i] = rng.range(0.25f, 0.7f) * (if (rng.next() < 0.5f) -1 else 1).toFloat()
        p.c!![i] = rng.next() * 6.283f
        val sh = shapes.get()
        p.d!![i] = if (sh == Shapes.MIXED) rng.nextInt(3).toFloat() else sh.ordinal.toFloat()
        p.size!![i] = rng.range(0.7f, 1.3f)
        p.life!![i] = rng.range(9.0f, 20.0f)
        p.age!![i] = if (fresh) rng.next() * p.life!![i] * 0.6f else 0.0f
        return true
    }

    protected override fun step(env: AmbientEnv, i: Int, r: Float, dt: Float): Boolean {
        val p = pool
        if (p.age!![i] >= p.life!![i]) {
            return false
        }
        val sp: Float = speed.getFloat()
        windAt(env, i, followWind.getFloat() / 100.0f, flow)
        val bob: Float = 0.18f * Math.cos((p.age!![i] * 0.8f * sp + p.c!![i]).toDouble()).toFloat()
        val nx: Double = p.x!![i] + (flow[0] * 0.35f * sp * dt).toDouble()
        val nz: Double = p.z!![i] + (flow[2] * 0.35f * sp * dt).toDouble()
        val ny: Double = p.y!![i] + ((bob + flow[1] * 0.2f) * sp * dt).toDouble()
        if (env.solidAt(nx, ny, nz)) {
            return true
        }
        p.x!![i] = nx
        p.y!![i] = ny
        p.z!![i] = nz
        val n: Int = i
        p.a!![n] = p.a!![n] + p.b!![i] * spin.getFloat() * sp * dt
        return true
    }

    override fun draw(env: AmbientEnv) {
        val r: Float = radius(env)
        val faces: Float = faceOpacity.getFloat() / 100.0f
        val glowK: Float = glowK()
        if (faces > 0.0f) {
            RenderState.translucent(false)
            for (i in 0 until pool.count) {
                val a = crystal(env, i, r)
                if (!(a > 0.0f)) continue
                Polyhedra.faces(SHAPES[pool.d!![i].toInt()], rx, ry, rz, radiusOf(i), fogColor(env, lit(env, colorOf(i))), a * faces)
            }
            Vfx.flush()
        }
        RenderState.additive()
        if (glowK > 0.0f) {
            for (i in 0 until pool.count) {
                val a = crystal(env, i, r)
                if (!(a > 0.0f)) continue
                val w = Math.max(0.02, radiusOf(i) * 0.18 * edgeThickness.getFloat().toDouble())
                Polyhedra.edges(SHAPES[pool.d!![i].toInt()], rx, ry, rz, radiusOf(i), Textures.LINE_GLOW, w, colorOf(i), fogged(a) * 0.45f * glowK)
            }
            Vfx.flush()
        }
        for (i in 0 until pool.count) {
            val a = crystal(env, i, r)
            if (!(a > 0.0f)) continue
            val w = Math.max(0.008, radiusOf(i) * 0.045 * edgeThickness.getFloat().toDouble())
            Polyhedra.edges(SHAPES[pool.d!![i].toInt()], rx, ry, rz, radiusOf(i), Textures.LINE_CORE, w, Neon.tint(colorOf(i)), fogged(a))
        }
        Vfx.flush()
    }

    private fun radiusOf(i: Int): Double {
        return crystalSize.getFloat().toDouble() * 0.5 * pool.size!![i].toDouble() * size.getFloat().toDouble()
    }

    private fun colorOf(i: Int): Int {
        return color.getColor(hash(i, 11))
    }

    private fun crystal(env: AmbientEnv, i: Int, r: Float): Float {
        if (!place(env, i, radiusOf(i).toFloat() * 1.2f) || fogK >= 1.0f) {
            return 0.0f
        }
        val p = pool
        val life: Float = Easing.smoothstep(0.0f, 1.2f, p.age!![i]) * (1.0f - Easing.smoothstep(p.life!![i] - 1.5f, p.life!![i], p.age!![i]))
        var a: Float = fade(env, i, r) * life
        if (a <= 0.004f) {
            return 0.0f
        }
        val ax: Float = hash(i, 1) * 2.0f - 1.0f
        val ay: Float = hash(i, 2) * 2.0f - 1.0f + 0.4f
        val az: Float = hash(i, 3) * 2.0f - 1.0f
        val angle: Float = p.a!![i] - p.b!![i] * spin.getFloat() * speed.getFloat() * 0.05f * (1.0f - env.partialTicks)
        MiniMesh.rotation((ax).toDouble(), (ay).toDouble(), (az).toDouble(), (angle).toDouble())
        return a
    }

    enum class Shapes(private val label: String, private val details: String) : Displayable {
        CUBE("Cube", "Cubes"),
        OCTAHEDRON("Octahedron", "Eight-sided diamonds"),
        ICOSAHEDRON("Icosahedron", "Twenty-sided gems"),
        MIXED("Mixed", "All three");

        override fun displayName(): String = label

        override fun description(): String = details
    }

    private companion object {
        private val SHAPES = Polyhedra.Shape.values()

        private fun spec(): AmbientStyleBase.Spec {
            val s = AmbientStyleBase.Spec()
            s.baseDensity = 0.0018f
            s.nearBias = 1.3f
            s.opacity = 90.0f
            s.followWind = 25.0f
            s.heightMin = 1.0f
            s.heightMax = 10.0f
            s.heightLimit = 40.0f
            s.cap = 300
            s.densityHelp = "How many crystals float around."
            return s
        }
    }
}
