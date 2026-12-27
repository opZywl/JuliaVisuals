/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.trails

import org.junit.Assert.assertEquals
import org.junit.Test

class HandUseTest {
    private val hand = HandUse(FIREBALL)

    private fun use(slot: Int, held: Int, left: Int, pressed: Boolean, seesPresses: Boolean = true): Int =
        hand.uses(slot, held, left, pressed, seesPresses).also { hand.keep(slot, held, left) }

    @Test fun aThrowIsOneUse() {
        use(0, PEARL, 16, false)
        assertEquals(1, use(0, PEARL, 15, true))
        assertEquals(PEARL, hand.kind)
        assertEquals(0, use(0, PEARL, 15, false))
    }

    @Test fun severalThrowsInOneTickCount() {
        use(0, SNOWBALL, 16, false)
        assertEquals(3, use(0, SNOWBALL, 13, true))
    }

    @Test fun theOnlyPearlTakenAndThrownInOneTickIsKnown() {
        hand.keep(0, HandUse.NONE, 1)
        hand.keep(3, PEARL, 1)
        assertEquals(1, use(3, HandUse.NONE, 0, true))
        assertEquals(PEARL, hand.kind)
        assertEquals(0, use(3, HandUse.NONE, 0, false))
        assertEquals(HandUse.NONE, hand.kind)
    }

    @Test fun creativeThrowsAreSeenByTheClick() {
        use(0, SNOWBALL, 16, false)
        assertEquals(1, use(0, SNOWBALL, 16, true))
    }

    @Test fun aFireChargeThatShrinksLaterIsOneUse() {
        use(0, FIREBALL, 8, false)
        assertEquals(1, use(0, FIREBALL, 8, true))
        assertEquals(0, use(0, FIREBALL, 8, false))
        assertEquals(0, use(0, FIREBALL, 7, false))
    }

    @Test fun withoutTheClickTheShrinkCounts() {
        use(0, FIREBALL, 8, false, seesPresses = false)
        assertEquals(1, use(0, FIREBALL, 7, false, seesPresses = false))
    }

    @Test fun changingToASmallerStackIsNotAThrow() {
        hand.keep(0, SNOWBALL, 16)
        hand.keep(1, SNOWBALL, 4)
        use(0, SNOWBALL, 16, false)
        assertEquals(0, use(1, SNOWBALL, 4, false))
    }

    @Test fun aSwordClickOpensNoThrowKind() {
        hand.keep(0, HandUse.NONE, 1)
        assertEquals(1, use(0, HandUse.NONE, 1, true))
        assertEquals(HandUse.NONE, hand.kind)
    }

    private companion object {
        const val PEARL = 1
        const val SNOWBALL = 2
        const val FIREBALL = 6
    }
}
