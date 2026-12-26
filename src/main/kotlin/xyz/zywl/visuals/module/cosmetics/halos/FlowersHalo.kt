/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.cosmetics.halos

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import xyz.zywl.visuals.fx.pass.FxPass
import xyz.zywl.visuals.module.cosmetics.CosmeticContext
import xyz.zywl.visuals.module.cosmetics.Flakes
import xyz.zywl.visuals.module.cosmetics.art.ArtBatch
import xyz.zywl.visuals.module.cosmetics.art.ArtCanvas
import xyz.zywl.visuals.module.cosmetics.art.ArtTexture
import xyz.zywl.visuals.module.cosmetics.art.Blossoms
import xyz.zywl.visuals.module.cosmetics.art.Solid
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.material.Finish
import xyz.zywl.visuals.render.material.Material

internal class FlowersHalo : HaloStyle("flowers") {
    private val first = color("color", "Roses", "The color of the big flowers.", 0xFF7FA6)
    private val second = color("second", "Daisies", "The color of the small flowers.", 0xFFF7EA)
    private val leaves = color("leaves", "Leaves", "The color of the leaves.", 0x4F8F4A)
    private val falling = toggle("falling", "Falling Petals", "Petals fall now and then.", true)
    private val rose = ArtTexture("rose", 128, 128) { Blossoms.rose(it, 0.5, 0.5, 0.48, 0.0, ArtCanvas.A, ArtCanvas.mix(ArtCanvas.A, ArtCanvas.B, 0.75)) }
    private val daisy = ArtTexture("daisy", 128, 128) { Blossoms.daisy(it, 0.5, 0.5, 0.48, 0.0, ArtCanvas.A, ArtCanvas.B) }
    private val leaf = ArtTexture("leaf", 64, 128) { Blossoms.leaf(it, 0.5, 1.94, 1.88, 0.0, ArtCanvas.A) }

    override val level = 0.462
    override val floats = 0.0

    override fun uses(pass: FxPass): Boolean = pass == FxPass.SOLID

    override fun paint(c: CosmeticContext, pass: FxPass) {
        mesh(c, Material.CUSTOM, Finish.MATTE, 0.1f, -1) {
            val s = c.place.reset().at(0.0, height(c), 0.0).turnX(c.tilt)
            s.scale = c.size
            for (i in 0 until LOOP) {
                val a = PI * 2 * i / LOOP
                Solid.point(i, square(a, true), 0.008 * sin(i * 1.9), square(a, false), 0.012, ColorUtil.shade(rgb(leaves), 0.7f))
            }
            Solid.tube(s, LOOP, 6, true, 1.0, true, 0.0f)
        }
        c.look.reset().palette(rgb(leaves), rgb(leaves), rgb(leaves)).surface(0.35f, 0.0f, 0.5f)
        batch(c, leaf) { for (i in 0 until 27) petal(c, PI * 2 * (i + 0.5) / 27, 0.004, 0.040, 0.088, (if (i % 2 == 0) 1.0 else -1.0) * (1.0 + 0.7 * hash(i, 2)), 0.04 + 0.08 * hash(i, 3), -0.002) }
        c.look.reset().palette(rgb(second), 0xFFFFC22E.toInt(), -1).surface(0.15f, 0.0f, 0.5f)
        batch(c, daisy) { for (i in 0 until 9) petal(c, PI * 2 * (i + 0.5) / 9, 0.016 * sin(i * 2.0), 0.050, 0.050, i * 1.1, 0.10, 0.016) }
        c.look.reset().palette(rgb(first), ColorUtil.shade(rgb(first), 0.45f), -1).surface(0.20f, 0.0f, 0.5f)
        batch(c, rose) { for (i in 0 until 9) petal(c, PI * 2 * i / 9, 0.012 * sin(i * 3.0), 0.068 + 0.010 * hash(i, 6), 0.068 + 0.010 * hash(i, 6), i * 0.7, 0.16, 0.030) }
    }

    private inline fun batch(c: CosmeticContext, art: ArtTexture, draw: () -> Unit) {
        c.look.light = c.light
        if (!ArtBatch.begin(art, c.look)) return
        draw()
        ArtBatch.end()
    }

    private fun square(a: Double, x: Boolean): Double {
        val u = cos(a)
        val v = sin(a)
        val k = 1.0 / (abs(u).pow(7.0) + abs(v).pow(7.0)).pow(1.0 / 7.0)
        return 0.292 * k * if (x) u else v
    }

    private fun petal(c: CosmeticContext, a: Double, dy: Double, w: Double, h: Double, turn: Double, lean: Double, out: Double = 0.006) {
        val base = c.place.reset().at(0.0, height(c), 0.0).turnX(c.tilt)
        base.scale = c.size
        base.point(square(a, true) + cos(a) * out, dy, square(a, false) + sin(a) * out)
        val s = base.at(base.x, base.y, base.z).turnY(PI / 2 - a).turnX(-lean).turnZ(turn)
        val cup = 0.018
        var first = -1
        for (r in 0..2) {
            for (k in 0..2) {
                val u = k - 1.0
                val v = 1.0 - r
                val y = if (h > w * 1.5) (v * 0.5 + 0.45) * h else v * h
                s.map(u * w, y, cup * (u * u + v * v) * 0.6, -u * 0.35, -v * 0.35, 1.0)
                val at = ArtBatch.vertex(s, k * 0.5, r * 0.5, -1)
                if (first < 0) first = at
            }
        }
        ArtBatch.grid(first, 3, 3)
    }

    override fun shed(c: CosmeticContext) {
        if (!falling.get()) return
        repeat(c.due(0, 0.9)) {
            val a = c.rnd(0.0, PI * 2)
            val s = c.place.reset().at(0.0, height(c), 0.0)
            s.scale = c.size
            release(c, s, square(a, true), 0.0, square(a, false), Flakes.Kind.PETAL, 0.060, 2.8, rgb(first), -0.05, 0.20, 0.9, 0.18, 0.08)
        }
    }
}
