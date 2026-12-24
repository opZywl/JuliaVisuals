package xyz.zywl.visuals.module.trails

import org.junit.Assert.assertEquals
import org.junit.Test
import xyz.zywl.visuals.fx.trail.TrailShape

class TrailGeometryMetricsTest {
    private fun segmentedShape() = TrailShape().apply {
        runs = 2
        runStart[0] = 0
        runEnd[0] = 2
        runStart[1] = 2
        runEnd[1] = 4
        x[1] = 3.0
        y[1] = 4.0
        x[2] = 100.0
        y[2] = -2.0
        x[3] = 104.0
        y[3] = -5.0
        along[1] = 7.5f
        age[0] = 0.25f
        age[1] = 0.5f
    }

    @Test fun gapsBetweenRunsAreNotSegmentsAndTheFirstTieWins() {
        val metrics = TrailGeometryMetrics()
        metrics.resetFrame()
        metrics.measure(segmentedShape())
        assertEquals(4, metrics.drawnPoints)
        assertEquals(5f, metrics.longestSegment, 0f)
        assertEquals(9f, metrics.height(), 0f)
        assertEquals("run 1 of 2, point 1 of 2, 7.50 blocks from the head, ages 0.50 and 0.25 s",
            metrics.longestWhere())
    }

    @Test fun multipleShapesAccumulateAndAnEmptyFrameResetsNumericStats() {
        val metrics = TrailGeometryMetrics()
        metrics.resetFrame()
        repeat(2) { metrics.measure(segmentedShape()) }
        metrics.measureHeadGap(3.0, 4.0, 0.0)
        metrics.measureHeadGap(0.0, 0.0, 2.0)
        assertEquals(8, metrics.drawnPoints)
        assertEquals(5f, metrics.headGap, 0f)
        val location = metrics.longestWhere()
        metrics.resetFrame()
        assertEquals(0, metrics.drawnPoints)
        assertEquals(0f, metrics.longestSegment, 0f)
        assertEquals(0f, metrics.height(), 0f)
        assertEquals(0f, metrics.headGap, 0f)
        assertEquals(location, metrics.longestWhere())
    }

    @Test fun nonFiniteSegmentsDoNotDisplaceTheLongestFiniteSegment() {
        val shape = segmentedShape()
        shape.x[2] = Double.NaN
        val metrics = TrailGeometryMetrics()
        metrics.resetFrame()
        metrics.measure(shape)
        assertEquals(5f, metrics.longestSegment, 0f)
        assertEquals(9f, metrics.height(), 0f)
    }
}
