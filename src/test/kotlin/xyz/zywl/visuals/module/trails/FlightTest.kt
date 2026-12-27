/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.trails

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import xyz.zywl.visuals.fx.trail.TrailAnchor
import xyz.zywl.visuals.fx.trail.TrailPose

class FlightTest {
    private val pose = TrailPose()

    @Test fun itStartsWhereItWasShot() {
        val f = Flight(0.55, 0.0)
        f.next(0.0, 2.0, 0.0, 3.0, 2.0, 0.0, 3.0, 0.0, 0.0)
        f.place(pose, 0.0)
        assertEquals(0.0, pose.x, 1.0E-9)
        f.place(pose, 0.1)
        assertEquals(0.0, pose.x, 1.0E-9)
        f.place(pose, 0.5)
        assertEquals(1.5 - 0.55, pose.x, 1.0E-9)
        assertTrue(pose.point)
        assertEquals(60.0f, f.speed(), 1.0E-3f)
        assertEquals(-90.0f, pose.bodyYaw, 1.0E-3f)
    }

    @Test fun ticksJoinWithoutAJump() {
        val f = Flight(0.55, 0.0)
        f.next(0.0, 2.0, 0.0, 3.0, 2.0, 0.0, 3.0, 0.0, 0.0)
        f.place(pose, 1.0)
        val end = pose.x
        f.next(3.0, 2.0, 0.0, 6.0, 2.0, 0.0, 3.0, 0.0, 0.0)
        f.place(pose, 0.0)
        assertEquals(end, pose.x, 1.0E-9)
    }

    @Test fun aCorrectionFromTheServerBendsTheTrailInsteadOfBreakingIt() {
        val f = Flight(0.0, 0.0)
        val trail = PlayerTrail(1, true)
        val path = trail.path(TrailAnchor.WAIST, 0)
        for (tick in 0 until 8) {
            f.next(tick * 1.5, 0.0, 0.0, tick * 1.5 + 1.5, 0.0, 0.0, 1.5, 0.0, 0.0)
            for (k in 1..5) {
                f.place(pose, k / 5.0)
                path.feed(pose.x, pose.y, pose.z, tick + k / 5.0, 30.0f, 0.0f, 0, 0.0, true)
            }
        }
        assertEquals(0.0, f.offBy(12.0, 0.0, 0.0), 1.0E-9)
        assertEquals(0.5, f.offBy(12.0, 0.5, 0.0), 1.0E-9)
        f.shift(trail, 12.0, 0.5, 0.0)
        f.next(12.0, 0.5, 0.0, 13.5, 0.5, 0.0, 1.5, 0.0, 0.0)
        f.place(pose, 0.0)
        assertEquals(0.5, pose.y, 1.0E-9)
        val last = path.count() - 1
        assertEquals(12.0, path.x(last), 1.0E-9)
        assertEquals(0.5, path.y(last), 1.0E-9)
        assertEquals(0.0, path.y(0), 1.0E-9)
        for (i in 1..last) {
            assertTrue(path.y(i) >= path.y(i - 1) - 1.0E-9)
            assertTrue((path.y(i) - path.y(i - 1)) / (path.x(i) - path.x(i - 1)) < 0.11)
        }
        f.shift(trail, 15.0, 0.5, 0.0)
        assertEquals(15.0 - 1.5, path.x(last), 1.0E-9)
        var along = path.distance(0)
        for (i in 1..last) {
            along += path.x(i) - path.x(i - 1)
            assertEquals(along, path.distance(i), 0.02)
        }
        assertEquals(along, path.traveled(), 0.02)
    }

    @Test fun aFrozenFrameStillLeavesTheWholePath() {
        val f = Flight(0.55, 0.0)
        val ys = doubleArrayOf(0.0, 1.0, 1.5, 1.5, 1.0)
        f.next(0.0, ys[0], 0.0, 3.0, ys[1], 0.0, 3.0, 0.5, 0.0)
        f.begin(pose)
        assertEquals(0.0, pose.x, 1.0E-9)
        f.place(pose, 0.1)
        assertEquals(0, f.viaCount)
        for (i in 1 until 4) f.next(i * 3.0, ys[i], 0.0, i * 3.0 + 3.0, ys[i + 1], 0.0, 3.0, ys[i + 1] - ys[i] - 0.5, 0.0)
        f.place(pose, 0.6)
        assertEquals(3, f.ticks)
        assertEquals(4 * 3 + 2, f.viaCount)
        var x = 0.0
        for (i in 0 until f.viaCount) {
            assertTrue(f.via[i * 3] > x)
            x = f.via[i * 3]
        }
        assertTrue(pose.x > x)
        val atTheTop = f.via[(4 * 2 - 1) * 3 + 1]
        assertTrue("$atTheTop", atTheTop > 1.4)
        f.forget()
        f.place(pose, 0.7)
        assertEquals(0, f.viaCount)
    }

    @Test fun itEndsAtTheHit() {
        val f = Flight(0.0, 0.0)
        f.next(0.0, 0.0, 0.0, 0.0, 0.0, 2.0, 0.0, 0.0, 2.0)
        f.end(0.25)
        assertFalse(f.over(0.2))
        assertTrue(f.over(0.25))
        assertEquals(40.0f, f.speed(), 1.0E-3f)
        f.place(pose, 0.125)
        assertEquals(0.25, pose.z, 1.0E-9)
        f.place(pose, 0.9)
        assertEquals(0.5, pose.z, 1.0E-9)
    }

    @Test fun aShotThatBouncesOffEndsALittleAhead() {
        val f = Flight(0.0, 0.0)
        f.next(0.0, 0.0, 0.0, 3.0, 0.0, 0.0, 3.0, 0.0, 0.0)
        assertFalse(f.forward(-0.3, 0.0, 0.0))
        f.endAhead(f.step * 0.5)
        f.place(pose, 1.0)
        assertEquals(4.5, pose.x, 1.0E-9)
        assertEquals(60.0f, f.speed(), 1.0E-3f)
        assertTrue(f.ending)
    }

    @Test fun aJumpForwardFromTheServerLeavesNoCorner() {
        val f = Flight(0.0, 0.0)
        var y = 0.0
        var vy = 0.4
        var x = 0.0
        val path = ArrayList<DoubleArray>()
        for (tick in 0 until 14) {
            if (tick == 6) {
                repeat(4) {
                    x += 1.5
                    y += vy
                    vy -= 0.03
                }
            }
            f.next(x, y, 0.0, x + 1.5, y + vy, 0.0, 1.5, vy - 0.03, 0.0)
            x += 1.5
            y += vy
            vy -= 0.03
            for (k in 0 until 20) {
                f.place(pose, k / 20.0)
                path.add(doubleArrayOf(pose.x, pose.y))
            }
        }
        var sharpest = 0.0
        for (i in 2 until path.size) {
            val before = Math.atan2(path[i - 1][1] - path[i - 2][1], path[i - 1][0] - path[i - 2][0])
            val after = Math.atan2(path[i][1] - path[i - 1][1], path[i][0] - path[i - 1][0])
            sharpest = maxOf(sharpest, Math.abs(after - before))
        }
        assertTrue("sharpest corner " + Math.toDegrees(sharpest), Math.toDegrees(sharpest) < 0.6)
    }

    @Test fun theLastStretchReachesTheRestingArrow() {
        val f = Flight(0.55, 0.0)
        f.next(0.0, 0.0, 0.0, 3.0, 0.0, 0.0, 3.0, 0.0, 0.0)
        f.next(3.0, 0.0, 0.0, 4.2, 0.0, 0.0, 1.2, 0.0, 0.0)
        f.place(pose, 0.4)
        assertFalse(f.over(0.4))
        f.rest()
        assertTrue(f.over(0.02))
        f.place(pose, 0.02)
        assertEquals(4.2 - 0.55, pose.x, 1.0E-9)
        f.place(pose, 1.0)
        assertEquals(4.2 - 0.55, pose.x, 1.0E-9)
        f.shift(null, 4.3, -0.4, 0.0)
        f.place(pose, 1.0)
        assertEquals(4.3 - 0.55, pose.x, 1.0E-9)
        assertEquals(-0.4, pose.y, 1.0E-9)
    }

    @Test fun theHitIsWhereTheRayMetTheBlock() {
        val f = Flight(0.0, 0.0)
        f.next(0.0, 0.0, 0.0, 1.5, 0.0, 0.0, 1.5, 0.0, 0.0)
        f.next(3.0, 0.0, 0.0, 4.5, 0.0, 0.0, 1.5, 0.0, 0.0)
        f.endAt(3.6, 0.0, 0.0, 0.4)
        f.place(pose, 0.4)
        assertEquals(3.6, pose.x, 1.0E-9)
        assertTrue(f.over(0.4))
    }

    @Test fun aShotIsOnePointForEveryAnchor() {
        val out = DoubleArray(3)
        val body = TrailPose()
        pose.at(4.0, 5.0, 6.0, 30.0f)
        for (a in TrailAnchor.entries) {
            assertEquals(1, a.sides(pose))
            a.place(pose, 0, out)
            assertEquals(4.0, out[0], 0.0)
            assertEquals(5.0, out[1], 0.0)
            assertEquals(6.0, out[2], 0.0)
        }
        assertEquals(2, TrailAnchor.BOTH_FEET.sides(body))
        assertEquals(2, TrailAnchor.HANDS.sides(body))
        assertEquals(1, TrailAnchor.WAIST.sides(body))
    }

    @Test fun everyUsableStyleCanBePickedForShots() {
        val offered = ShotStyle.entries.mapNotNull { it.trail }
        assertEquals(offered.size, offered.toSet().size)
        assertEquals(null, ShotStyle.SAME.trail)
        val left = TrailStyle.entries.toSet() - offered.toSet()
        assertEquals(setOf(TrailStyle.FOOTPRINTS, TrailStyle.AFTERIMAGE, TrailStyle.ROSE_PATH, TrailStyle.STAINED_GLASS), left)
    }
}
