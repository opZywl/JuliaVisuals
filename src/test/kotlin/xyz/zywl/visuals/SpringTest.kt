package xyz.zywl.visuals

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import xyz.zywl.visuals.module.watermark.Spring

class SpringTest {
    @Test
    fun usesJavaFieldDefaultsAndSnapsOnFirstUpdate() {
        val springType = Spring::class.java
        assertEquals(Float::class.javaPrimitiveType, springType.getField("value").type)
        assertEquals(Float::class.javaPrimitiveType, springType.getField("velocity").type)

        val spring = Spring()
        assertFalse(spring.isStarted())
        assertEquals(0.0f, spring.value, 0.0f)
        assertEquals(0.0f, spring.velocity, 0.0f)
        assertEquals(3.0f, spring.update(3.0f, 4.0f, -0.5f), 0.0f)
        assertTrue(spring.isStarted())
        assertEquals(3.0f, spring.value, 0.0f)
        assertEquals(0.0f, spring.velocity, 0.0f)
    }

    @Test
    fun nonPositiveTimePreservesJavaFieldMutations() {
        val spring = Spring()
        spring.snap(2.0f)
        Spring::class.java.getField("value").setFloat(spring, 1.25f)
        Spring::class.java.getField("velocity").setFloat(spring, -0.75f)

        assertEquals(1.25f, spring.update(5.0f, 4.0f, 0.0f), 0.0f)
        assertEquals(1.25f, spring.update(5.0f, 4.0f, -1.0f), 0.0f)
        assertEquals(-0.75f, spring.velocity, 0.0f)
    }

    @Test
    fun matchesAdvanceAndClampsWhenConverged() {
        val spring = Spring()
        spring.snap(0.0f)

        assertEquals(2.6424112f, spring.update(10.0f, 4.0f, 0.25f), 0.0f)
        assertEquals(14.715178f, spring.velocity, 0.0f)
        assertFalse(spring.isSettled(10.0f))
        assertEquals(10.0f, spring.update(10.0f, 4.0f, 10.0f), 0.0f)
        assertEquals(0.0f, spring.velocity, 0.0f)
        assertTrue(spring.isSettled(10.0f))
    }

    @Test
    fun settledLimitsAreStrictAndSnapResetsVelocity() {
        val spring = Spring()
        spring.value = 0.01f
        assertFalse(spring.isSettled(0.0f))
        spring.value = 0.005f
        spring.velocity = 0.05f
        assertFalse(spring.isSettled(0.0f))
        spring.velocity = 0.025f
        assertTrue(spring.isSettled(0.0f))

        spring.snap(5.0f)
        assertTrue(spring.isStarted())
        assertEquals(5.0f, spring.value, 0.0f)
        assertEquals(0.0f, spring.velocity, 0.0f)
    }
}
