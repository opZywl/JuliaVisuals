package xyz.zywl.visuals.module.misc

import org.junit.Assert.assertEquals
import org.junit.Test

class TimeChangerClockTest {
    @Test
    fun clockAnchorsMatchVanillaTicks() {
        assertEquals(0.0, TimeChanger.ticksOf(360), 0.0)
        assertEquals(6000.0, TimeChanger.ticksOf(720), 0.0)
        assertEquals(12000.0, TimeChanger.ticksOf(1080), 0.0)
        assertEquals(18000.0, TimeChanger.ticksOf(0), 0.0)
    }

    @Test
    fun everyClockMinuteRoundTripsAndTicksWrap() {
        for (minute in 0 until 1440) {
            assertEquals(minute, TimeChanger.minuteOf(TimeChanger.ticksOf(minute)))
        }
        assertEquals(360, TimeChanger.minuteOf(24000.0))
        assertEquals(0, TimeChanger.minuteOf(-6000.0))
        assertEquals(359, TimeChanger.minuteOf(-1000.0 / 60.0))
    }
}
