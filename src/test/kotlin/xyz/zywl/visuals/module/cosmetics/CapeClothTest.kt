/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.cosmetics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import xyz.zywl.visuals.module.cosmetics.capes.CapeCloth

class CapeClothTest {
    private val last = (CapeCloth.ROWS - 1) * CapeCloth.COLUMNS + CapeCloth.COLUMNS / 2

    private fun worn(seconds: Double, move: (CosmeticMotion, Double) -> Unit): CosmeticContext {
        val c = CosmeticContext(4)
        val dt = 1.0 / 60.0
        var left = seconds
        while (left > 0.0) {
            c.time += dt
            move(c.move, dt)
            c.cloth.step(dt, c.move, c.time, 1.0)
            left -= dt
        }
        c.cloth.shape(c, 0.6, 1.02, 1.0)
        return c
    }

    @Test
    fun itHangsDownWhenStandingAndLiftsInASprint() {
        val calm = worn(4.0) { m, dt -> m.step(dt, 0.0, 0.0, true, false, false, 0.0, true) }
        val fast = worn(4.0) { m, dt -> m.step(dt, 5.6, 0.0, true, false, false, 0.0, true) }
        assertTrue(calm.cloth.y[last] < -0.9)
        assertTrue(fast.cloth.z[last] > calm.cloth.z[last] + 0.3)
        assertTrue(fast.cloth.y[last] > calm.cloth.y[last])
    }

    @Test
    fun itNeverEntersTheBackAndNeverBreaks() {
        val c = CosmeticContext(4)
        for (i in 0 until 6000) {
            val dt = if (i % 97 == 0) 0.4 else 0.016
            c.time += dt
            c.move.step(dt, (i / 50 * 29 % 9).toDouble(), (i / 70 * 31 % 40 - 25).toDouble(), i / 60 % 2 == 0, i / 300 % 4 == 3, i / 90 % 5 == 1, 300.0, true)
            c.cloth.step(dt, c.move, c.time, 2.0)
            if (i % 20 != 0) continue
            c.cloth.shape(c, 0.6, 1.02, 2.0)
            for (o in c.cloth.x.indices) {
                assertTrue(c.cloth.x[o].isFinite() && c.cloth.y[o].isFinite() && c.cloth.z[o].isFinite())
                assertTrue(c.cloth.z[o] > 0.13)
                val n = c.cloth.nx[o] * c.cloth.nx[o] + c.cloth.ny[o] * c.cloth.ny[o] + c.cloth.nz[o] * c.cloth.nz[o]
                assertEquals(1.0, n, 1.0E-6)
            }
        }
    }
}
