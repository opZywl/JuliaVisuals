/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.targetaura

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Test

class AuraPreviewFrameTest {
    @Test
    fun fadeInClampsShortDurationAndSaturatesAtFullOpacity() {
        assertEquals(0.5f, AuraPreviewFrame.advanceFade(0.25f, 0.125f, 0.5f), 0f)
        assertEquals(0.75f, AuraPreviewFrame.advanceFade(0.25f, 0.005f, 0f), 0f)
        assertEquals(1.0f, AuraPreviewFrame.advanceFade(0.95f, 0.02f, 0.1f), 0f)
    }

    @Test
    fun mannequinResetLeavesAnimationAndPreviewOwnershipAlone() {
        val ctx = EffectContext().apply {
            x = 4.0
            y = 5.0
            z = 6.0
            groundY = -3.0
            groundAlpha = 0.25f
            worldX = 100.0
            worldY = 64.0
            worldZ = 30.0
            worldGroundY = 63.0
            width = 2.0f
            height = 3.0f
            nameTop = 4.0f
            nameBottom = 3.9f
            headTop = 3.5f
            bodyYaw = -35.0f
            light = 0.3f
            lightLevel = 0.4f
            alpha = 0.9f
            time = 3.25
            seed = 77
        }
        val keep = ctx.keep

        AuraPreviewFrame.prepareMannequin(ctx)

        assertEquals(listOf(0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0),
            listOf(ctx.x, ctx.y, ctx.z, ctx.groundY, ctx.worldX, ctx.worldY, ctx.worldZ, ctx.worldGroundY))
        assertEquals(listOf(1.0f, 0.6f, 1.8f, 1.875f, 1.875f, 1.875f, 0.0f, 1.0f, 1.0f),
            listOf(ctx.groundAlpha, ctx.width, ctx.height, ctx.nameTop, ctx.nameBottom, ctx.headTop, ctx.bodyYaw, ctx.light, ctx.lightLevel))
        assertEquals(0.9f, ctx.alpha, 0f)
        assertEquals(3.25, ctx.time, 0.0)
        assertEquals(77, ctx.seed)
        assertFalse(ctx.preview)
        assertSame(keep, ctx.keep)
    }
}
