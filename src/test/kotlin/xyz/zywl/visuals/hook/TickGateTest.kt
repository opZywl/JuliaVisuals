/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.hook

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TickGateTest {
    private val gate = TickGate()

    private fun open(parent: String = "tick") = gate.opened("gui", parent, INSIDE)

    private fun closed(vararg sections: Pair<String, Int>): List<String> = sections.filter { gate.closes(it.first, it.second) }.map { it.first }

    @Test fun theModTicksAtTheLastSectionOfTheTick() {
        open()
        assertEquals(listOf("particles"), closed("gui" to INSIDE, "pick" to INSIDE, "particles" to INSIDE))
    }

    @Test fun theTickOfAnEntityIsNotTheTickOfTheGame() {
        open()
        val entity = INSIDE + 4
        assertEquals(listOf("particles"), closed("gui" to INSIDE, "pick" to INSIDE, "entityBaseTick" to entity, "ai" to entity, "particles" to INSIDE))
    }

    @Test fun aTickWithoutAWorldHasNoPick() {
        open()
        assertEquals(listOf("keyboard"), closed("gui" to INSIDE, "keyboard" to INSIDE))
    }

    @Test fun oneTickRunsTheModOnce() {
        open()
        assertTrue(gate.closes("particles", INSIDE))
        assertFalse(gate.closes("particles", INSIDE))
        open()
        assertTrue(gate.closes("particles", INSIDE))
    }

    @Test fun theGuiOfTheFrameDoesNotOpenATick() {
        open("gameRenderer")
        assertFalse(gate.closes("particles", INSIDE))
    }

    private companion object {
        const val INSIDE = 2
    }
}
