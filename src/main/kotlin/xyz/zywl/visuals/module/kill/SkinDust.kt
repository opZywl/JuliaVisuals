/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.kill

import kotlin.math.max
import kotlin.math.min
import xyz.zywl.visuals.render.SkinSampler

class SkinDust(capacity: Int) {
    @JvmField
    val x = FloatArray(capacity)

    @JvmField
    val y = FloatArray(capacity)

    @JvmField
    val z = FloatArray(capacity)

    @JvmField
    val at = FloatArray(capacity)

    @JvmField
    val color = IntArray(capacity)

    @JvmField
    val part = ByteArray(capacity)

    @JvmField
    var count = 0

    @JvmField
    var next = 0

    private val keys = LongArray(capacity)
    private val tf = FloatArray(capacity)
    private val ti = IntArray(capacity)
    private val tb = ByteArray(capacity)
    private val lx = FloatArray(capacity)
    private val ly = FloatArray(capacity)
    private val lz = FloatArray(capacity)
    private val lc = IntArray(capacity)

    fun capacity(): Int = x.size

    fun sample(fx: KillFx, wanted: Int, threshold: Threshold?): SkinDust {
        val want = min(wanted, capacity())
        val per = max(1, want / 6)
        var n = 0
        val fallback = fx.color(0.5f)
        var p = 0
        while (p < 6 && n < want) {
            val body = fx.parts[p]
            if (body.visible) {
                val got = SkinSampler.sample(fx.ctx.body, p, min(per, want - n), fx.rng, lx, ly, lz, lc, 0, fallback)
                for (i in 0 until got) {
                    val wx = body.x + body.r[0] * lx[i] + body.r[1] * ly[i] + body.r[2] * lz[i]
                    val wy = body.y + body.r[3] * lx[i] + body.r[4] * ly[i] + body.r[5] * lz[i]
                    val wz = body.z + body.r[6] * lx[i] + body.r[7] * ly[i] + body.r[8] * lz[i]
                    x[n] = (wx - fx.ctx.feetX).toFloat()
                    y[n] = (wy - fx.ctx.feetY).toFloat()
                    z[n] = (wz - fx.ctx.feetZ).toFloat()
                    at[n] = if (threshold == null) 0.0f else max(0.0f, threshold.at(wx, wy, wz))
                    color[n] = lc[i]
                    part[n] = p.toByte()
                    n++
                }
            }
            p++
        }
        count = n
        next = 0
        if (threshold != null) {
            sort()
        }
        return this
    }

    private fun sort() {
        for (i in 0 until count) {
            keys[i] = (at[i].toBits().toLong() shl 32) or i.toLong()
        }
        keys.sort(0, count)
        permute(x)
        permute(y)
        permute(z)
        permute(at)
        for (i in 0 until count) {
            ti[i] = color[keys[i].toInt()]
            tb[i] = part[keys[i].toInt()]
        }
        ti.copyInto(color, 0, 0, count)
        tb.copyInto(part, 0, 0, count)
    }

    private fun permute(a: FloatArray) {
        for (i in 0 until count) {
            tf[i] = a[keys[i].toInt()]
        }
        tf.copyInto(a, 0, 0, count)
    }

    fun interface Threshold {
        fun at(x: Double, y: Double, z: Double): Float
    }
}
