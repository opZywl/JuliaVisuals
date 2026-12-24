/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.targetaura.effects

import xyz.zywl.visuals.fx.kit.Chains
import xyz.zywl.visuals.fx.pass.FxPass
import xyz.zywl.visuals.module.targetaura.AuraEffect
import xyz.zywl.visuals.module.targetaura.EffectContext
import xyz.zywl.visuals.module.targetaura.EffectType
import xyz.zywl.visuals.module.targetaura.TargetAuraModule
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.render.Textures
import xyz.zywl.visuals.render.Vfx
import xyz.zywl.visuals.render.material.Finish
import xyz.zywl.visuals.render.material.Material
import xyz.zywl.visuals.render.material.MeshBatch
import xyz.zywl.visuals.setting.BooleanSetting
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.ModeSetting
import xyz.zywl.visuals.setting.SliderSetting

class ChainBindEffect(module: TargetAuraModule) : AuraEffect(
    module,
    EffectType.CHAIN_BIND,
    "chains",
    ColorSetting("chains.color", "Color", "Metal color (the Custom material's).", -15809),
) {
    @JvmField val chains: SliderSetting = setting(SliderSetting("chains.count", "Chains", "Number of chains.", 1.0, 3.0, 2.0, 1.0))
    @JvmField val glint: BooleanSetting = setting(BooleanSetting("chains.glint", "Glint", "A shine sweeping along the chains.", true))
    @JvmField val material: ModeSetting<Material> = materialSetting(
        "chains", Material.CUSTOM, "What the chains are made of. Custom takes the chain color above, with a finish.",
    )
    @JvmField val finish: ModeSetting<Finish> = finishSetting("chains", Finish.METALLIC, material)

    override fun render(c: EffectContext, pass: FxPass?) {
        val m = material.get()
        val f = finish.get()
        val linkPass = if (m.translucent(f)) FxPass.TRANSLUCENT else FxPass.SOLID
        if (pass == linkPass) {
            links(c, m, f, pass == FxPass.SOLID)
        } else if (pass == FxPass.GLOW) {
            sparkles(c)
        }
    }

    private fun links(c: EffectContext, m: Material, f: Finish, solid: Boolean) {
        val sz = size(c)
        val inten = intensity(c)
        val spd = speed()
        val n = chains.getInt()
        val link = 0.17 * sz.toDouble()
        val reveal = Easing.outCubic(Easing.clamp01(c.intro / 0.9f))
        val tighten = 1.0 + 0.6 * (1.0 - Easing.outCubic(Easing.clamp01(c.intro / 0.7f)).toDouble())
        val glintPos = c.time * 0.3 * spd.toDouble() % 1.0
        val shine = glint.get()
        val custom = m == Material.CUSTOM
        MeshBatch.begin(m, f, c.light, RIM, -1, true, solid)
        for (ch in 0 until n) {
            val az = CHAIN_AZIMUTH[ch] + c.time * 0.3 * spd.toDouble()
            val tilt = CHAIN_TILT[ch]
            val hx = -Math.sin(az)
            val hz = Math.cos(az)
            val dx = Math.cos(az) * Math.cos(tilt)
            val dy = Math.sin(tilt)
            val dz = Math.sin(az) * Math.cos(tilt)
            val nx = dy * hz
            val ny = dz * hx - dx * hz
            val nz = -dy * hx
            val radius = (c.width.toDouble() * 0.5 + 0.22) * sz.toDouble() * CHAIN_RADIUS[ch] * tighten
            val cx = c.x
            val cy = c.y + c.height.toDouble() * CHAIN_HEIGHT[ch]
            val cz = c.z
            var links = Math.max(8L, Math.round(Math.PI * 2 * radius / (PITCH * link))).toInt()
            links += links and 1
            val step = Math.PI * 2 / links.toDouble()
            val slide = c.time * 0.25 * spd.toDouble() + ch.toDouble() * 0.37
            for (k in 0 until links) {
                val kf = k.toFloat() / links.toFloat()
                if (kf > reveal) break
                val frontier = Easing.clamp01((reveal - kf) * links.toFloat())
                val th = slide + k.toDouble() * step
                val cos = Math.cos(th)
                val sin = Math.sin(th)
                val px = cx + radius * (hx * cos + dx * sin)
                val py = cy + radius * (dy * sin)
                val pz = cz + radius * (hz * cos + dz * sin)
                val ax = -hx * sin + dx * cos
                val ay = dy * cos
                val az2 = -hz * sin + dz * cos
                val bx: Double
                val by: Double
                val bz: Double
                if ((k and 1) == 0) {
                    bx = nx
                    by = ny
                    bz = nz
                } else {
                    bx = hx * cos + dx * sin
                    by = dy * sin
                    bz = hz * cos + dz * sin
                }
                val qx = ay * bz - az2 * by
                val qy = az2 * bx - ax * bz
                val qz = ax * by - ay * bx
                val g = if (shine) {
                    var d = Math.abs(kf.toDouble() - glintPos)
                    d = Math.min(d, 1.0 - d)
                    Math.exp(-(d / 0.05) * (d / 0.05)).toFloat()
                } else {
                    0.0f
                }
                val opacity = inten * frontier * c.keep.solid(px, py, pz)
                if (opacity <= 0.003f) continue
                val tint = if (custom) color(c, loop(kf + ch.toFloat() * 0.25f)) else -1
                val a = Math.round(opacity * (if (custom) tint ushr 24 else 255).toFloat())
                Chains.link(px, py, pz, ax, ay, az2, bx, by, bz, qx, qy, qz, link, (a shl 24) or (tint and 0xFFFFFF), g * 0.9f)
            }
        }
        MeshBatch.end()
    }

    private fun sparkles(c: EffectContext) {
        if (!glint.get()) return
        val sz = size(c)
        val inten = intensity(c)
        val spd = speed()
        val n = chains.getInt()
        val reveal = Easing.outCubic(Easing.clamp01(c.intro / 0.9f))
        val tighten = 1.0 + 0.6 * (1.0 - Easing.outCubic(Easing.clamp01(c.intro / 0.7f)).toDouble())
        val glintPos = c.time * 0.3 * spd.toDouble() % 1.0
        if (glintPos > reveal.toDouble()) return
        for (ch in 0 until n) {
            val az = CHAIN_AZIMUTH[ch] + c.time * 0.3 * spd.toDouble()
            val tilt = CHAIN_TILT[ch]
            val hx = -Math.sin(az)
            val hz = Math.cos(az)
            val dx = Math.cos(az) * Math.cos(tilt)
            val dy = Math.sin(tilt)
            val dz = Math.sin(az) * Math.cos(tilt)
            val radius = (c.width.toDouble() * 0.5 + 0.22) * sz.toDouble() * CHAIN_RADIUS[ch] * tighten
            val th = c.time * 0.25 * spd.toDouble() + ch.toDouble() * 0.37 + glintPos * (Math.PI * 2)
            val px = c.x + radius * (hx * Math.cos(th) + dx * Math.sin(th))
            val py = c.y + c.height.toDouble() * CHAIN_HEIGHT[ch] + radius * (dy * Math.sin(th))
            val pz = c.z + radius * (hz * Math.cos(th) + dz * Math.sin(th))
            val col = if (material.get() == Material.CUSTOM) {
                color(c, loop(glintPos.toFloat() + ch.toFloat() * 0.25f))
            } else {
                material.get().swatch()
            }
            Vfx.sprite(Textures.GLOW, px, py, pz, (0.35f * sz).toDouble(), 0.0f, alpha(col, 0.35f * inten))
            Vfx.sprite(Textures.FLARE, px, py, pz, (0.45f * sz).toDouble(), (c.time * 1.2 + ch.toDouble()).toFloat(), core(col, 0.8f * inten))
        }
    }

    private companion object {
        const val PITCH = 0.72
        val CHAIN_TILT = doubleArrayOf(0.5, -0.5, 0.1)
        val CHAIN_AZIMUTH = doubleArrayOf(0.0, 0.0, 1.3)
        val CHAIN_HEIGHT = doubleArrayOf(0.52, 0.52, 0.3)
        val CHAIN_RADIUS = doubleArrayOf(1.0, 1.07, 0.96)
        const val RIM = 0.16f
    }
}
