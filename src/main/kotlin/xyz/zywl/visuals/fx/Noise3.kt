/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.fx

object Noise3 {
    private val GRAD = floatArrayOf(
        1f, 1f, 0f, -1f, 1f, 0f, 1f, -1f, 0f, -1f, -1f, 0f,
        1f, 0f, 1f, -1f, 0f, 1f, 1f, 0f, -1f, -1f, 0f, -1f,
        0f, 1f, 1f, 0f, -1f, 1f, 0f, 1f, -1f, 0f, -1f, -1f,
    )
    private val D = FloatArray(9)

    private fun grad(x: Int, y: Int, z: Int, seed: Int): Int {
        val h = Rng.mix((x * Rng.PRIME_A) xor (y * Rng.PRIME_B) xor (z * Rng.GOLDEN) xor (seed * Rng.MURMUR_1))
        return (h ushr 8) % 12 * 3
    }

    @JvmStatic
    fun noise(x: Float, y: Float, z: Float, seed: Int, d: FloatArray?, o: Int): Float {
        val ix = floor(x)
        val iy = floor(y)
        val iz = floor(z)
        val fx = x - ix.toFloat()
        val fy = y - iy.toFloat()
        val fz = z - iz.toFloat()
        val ux = fx * fx * fx * (fx * (fx * 6f - 15f) + 10f)
        val uy = fy * fy * fy * (fy * (fy * 6f - 15f) + 10f)
        val uz = fz * fz * fz * (fz * (fz * 6f - 15f) + 10f)
        val dux = 30f * fx * fx * (fx * (fx - 2f) + 1f)
        val duy = 30f * fy * fy * (fy * (fy - 2f) + 1f)
        val duz = 30f * fz * fz * (fz * (fz - 2f) + 1f)
        val a = grad(ix, iy, iz, seed)
        val b = grad(ix + 1, iy, iz, seed)
        val c = grad(ix, iy + 1, iz, seed)
        val dd = grad(ix + 1, iy + 1, iz, seed)
        val e = grad(ix, iy, iz + 1, seed)
        val f = grad(ix + 1, iy, iz + 1, seed)
        val g = grad(ix, iy + 1, iz + 1, seed)
        val h = grad(ix + 1, iy + 1, iz + 1, seed)
        val va = GRAD[a] * fx + GRAD[a + 1] * fy + GRAD[a + 2] * fz
        val vb = GRAD[b] * (fx - 1f) + GRAD[b + 1] * fy + GRAD[b + 2] * fz
        val vc = GRAD[c] * fx + GRAD[c + 1] * (fy - 1f) + GRAD[c + 2] * fz
        val vd = GRAD[dd] * (fx - 1f) + GRAD[dd + 1] * (fy - 1f) + GRAD[dd + 2] * fz
        val ve = GRAD[e] * fx + GRAD[e + 1] * fy + GRAD[e + 2] * (fz - 1f)
        val vf = GRAD[f] * (fx - 1f) + GRAD[f + 1] * fy + GRAD[f + 2] * (fz - 1f)
        val vg = GRAD[g] * fx + GRAD[g + 1] * (fy - 1f) + GRAD[g + 2] * (fz - 1f)
        val vh = GRAD[h] * (fx - 1f) + GRAD[h + 1] * (fy - 1f) + GRAD[h + 2] * (fz - 1f)
        val k1 = vb - va
        val k2 = vc - va
        val k3 = ve - va
        val k4 = va - vb - vc + vd
        val k5 = va - vc - ve + vg
        val k6 = va - vb - ve + vf
        val k7 = -va + vb + vc - vd + ve - vf - vg + vh
        val value = va + ux * k1 + uy * k2 + uz * k3 + ux * uy * k4 + uy * uz * k5 + uz * ux * k6 + ux * uy * uz * k7
        if (d != null) {
            for (axis in 0 until 3) {
                val ga = GRAD[a + axis]
                val gb = GRAD[b + axis]
                val gc = GRAD[c + axis]
                val gd = GRAD[dd + axis]
                val ge = GRAD[e + axis]
                val gf = GRAD[f + axis]
                val gg = GRAD[g + axis]
                val gh = GRAD[h + axis]
                d[o + axis] = ga + ux * (gb - ga) + uy * (gc - ga) + uz * (ge - ga) + ux * uy * (ga - gb - gc + gd) +
                    uy * uz * (ga - gc - ge + gg) + uz * ux * (ga - gb - ge + gf) + ux * uy * uz * (-ga + gb + gc - gd + ge - gf - gg + gh)
            }
            d[o] = d[o] + dux * (k1 + uy * k4 + uz * k6 + uy * uz * k7)
            d[o + 1] = d[o + 1] + duy * (k2 + uz * k5 + ux * k4 + uz * ux * k7)
            d[o + 2] = d[o + 2] + duz * (k3 + ux * k6 + uy * k5 + ux * uy * k7)
        }
        return value
    }

    @JvmStatic
    fun curl(x: Float, y: Float, z: Float, seed: Int, out: FloatArray) {
        noise(x, y, z, seed, D, 0)
        noise(x + 31.7f, y - 12.9f, z + 7.3f, seed + 101, D, 3)
        noise(x - 19.1f, y + 45.2f, z - 23.8f, seed + 211, D, 6)
        out[0] = D[7] - D[5]
        out[1] = D[2] - D[6]
        out[2] = D[3] - D[1]
    }

    private fun floor(v: Float): Int {
        val i = v.toInt()
        return if (v < i.toFloat()) i - 1 else i
    }
}
