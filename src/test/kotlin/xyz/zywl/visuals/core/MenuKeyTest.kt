/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.core

import org.junit.Assert.assertEquals
import org.junit.Test

class MenuKeyTest {
    @Test
    fun rightShiftOnPlainForge() {
        assertEquals(54, menuKeyFor(fdp = false, oneConfig = false, forge = true))
    }

    @Test
    fun rightControlWhenTheHostAlreadyUsesRightShift() {
        assertEquals(157, menuKeyFor(fdp = true, oneConfig = false, forge = true))
        assertEquals(157, menuKeyFor(fdp = false, oneConfig = true, forge = true))
        assertEquals(157, menuKeyFor(fdp = false, oneConfig = false, forge = false))
    }
}
