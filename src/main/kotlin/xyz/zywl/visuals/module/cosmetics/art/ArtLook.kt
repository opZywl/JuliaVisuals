/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.cosmetics.art

import kotlin.math.max
import kotlin.math.min
import xyz.zywl.visuals.render.ColorUtil

internal class ArtLook {
    @JvmField var a = -1
    @JvmField var b = -1
    @JvmField var c = -1
    @JvmField var glow = -1
    @JvmField var glowPower = 0.0f
    @JvmField var gloss = 0.3f
    @JvmField var iridescence = 0.0f
    @JvmField var thin = 0.0f
    @JvmField var light = 1.0f
    @JvmField var rim = -1
    @JvmField var rimPower = 0.0f
    @JvmField var mode = PLAIN
    @JvmField var time = 0.0f
    @JvmField var amount = 0.0f
    @JvmField var scale = 1.0f
    @JvmField var opacity = 1.0f
    @JvmField var soft = false

    fun reset(): ArtLook {
        a = -1
        b = -1
        c = -1
        glow = -1
        glowPower = 0.0f
        gloss = 0.3f
        iridescence = 0.0f
        thin = 0.0f
        light = 1.0f
        rim = -1
        rimPower = 0.0f
        mode = PLAIN
        time = 0.0f
        amount = 0.0f
        scale = 1.0f
        opacity = 1.0f
        soft = false
        return this
    }

    fun palette(a: Int, b: Int, c: Int): ArtLook {
        this.a = a
        this.b = b
        this.c = c
        return this
    }

    fun glow(color: Int, power: Float): ArtLook {
        glow = color
        glowPower = power
        return this
    }

    fun rim(color: Int, power: Float): ArtLook {
        rim = color
        rimPower = power
        return this
    }

    fun surface(gloss: Float, iridescence: Float, thin: Float): ArtLook {
        this.gloss = gloss
        this.iridescence = iridescence
        this.thin = thin
        return this
    }

    fun effect(mode: Int, amount: Float, scale: Float): ArtLook {
        this.mode = mode
        this.amount = amount
        this.scale = scale
        return this
    }

    fun plainLight(): Float = when (mode) {
        PLAIN, SILK, LENS, CHROME, PULSE -> light
        SMOKE -> light + (1.0f - light) * 0.35f
        else -> 1.0f
    }

    fun plainTint(color: Int, v: Float): Int = when (mode) {
        SMOKE -> color or 0xFFFFFF
        FIRE -> {
            val heat = if (v < 0.42f) ColorUtil.lerp(c, a, v / 0.42f) else ColorUtil.lerp(a, b, min(1.0f, (v - 0.42f) / 0.5f))
            val alpha = Math.round((color ushr 24) * (1.0f - 0.65f * max(0.0f, v - 0.7f) / 0.3f))
            (alpha shl 24) or ((heat and 0xFF) shl 16) or (heat and 0xFF00) or ((heat shr 16) and 0xFF)
        }
        else -> color
    }

    fun paletteKey(): Long {
        if (mode == FIRE) return FIRE.toLong()
        var k = (a and QUANTUM).toLong()
        k = k * 1000003L + (b and QUANTUM)
        k = k * 1000003L + (c and QUANTUM)
        k = k * 1000003L + (glow and QUANTUM)
        return k * 1000003L + Math.round(glowPower * 8.0f)
    }

    fun resolve(tint: Int, mask: Int): Int {
        if (mode == FIRE) return tint or 0xFFFFFF
        val wa = ((tint shr 16) and 0xFF) / 255.0f
        val wb = ((tint shr 8) and 0xFF) / 255.0f
        val wc = (tint and 0xFF) / 255.0f
        val shade = (mask and 0xFF) / 127.5f
        val lit = ((mask shr 16) and 0xFF) / 255.0f * glowPower
        var out = tint and ArtCanvas.OPAQUE
        for (shift in intArrayOf(16, 8, 0)) {
            val v = (wa * ((a shr shift) and 0xFF) + wb * ((b shr shift) and 0xFF) + wc * ((c shr shift) and 0xFF)) * shade +
                lit * ((glow shr shift) and 0xFF)
            out = out or (max(0, min(255, Math.round(v))) shl shift)
        }
        return out
    }

    companion object {
        const val PLAIN = 0
        const val FIRE = 1
        const val GALAXY = 2
        const val HOLOGRAM = 3
        const val SILK = 4
        const val SMOKE = 5
        const val LENS = 6
        const val CHROME = 7
        const val ENERGY = 8
        const val PULSE = 9
        const val AURORA = 10
        private const val QUANTUM = 0xF8F8F8
    }
}
