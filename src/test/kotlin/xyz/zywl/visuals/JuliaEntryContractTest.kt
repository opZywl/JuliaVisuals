/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals

import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class JuliaEntryContractTest {
    @Test
    fun kotlinEntryPointKeepsForgeModContract() {
        val entry = Julia::class.java
        assertNotNull(entry.getConstructor())
        assertTrue(entry.name.endsWith(".Julia"))
    }
}
