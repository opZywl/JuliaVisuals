/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.particles

import java.io.File
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

class ParticleImageSetsTest {
    private var version = 0
    private var lookedUp = 0

    private fun entry(name: String, state: ImageLibrary.State, texture: Int, color: Int) =
        ImageLibrary.Entry(name, File(name)).apply {
            this.state = state
            this.texture = texture
            this.average = color
        }

    private val ready = entry("ready.png", ImageLibrary.State.READY, 23, 0xFFCC33BB.toInt())
    private val waiting = entry("waiting.png", ImageLibrary.State.WAITING, 51, 0xFF112233.toInt())
    private val invalid = entry("bad.png", ImageLibrary.State.READY, 0, -1)
    private val error = entry("broken.png", ImageLibrary.State.ERROR, 45, 0)
    private val cache = ParticleImageSets({ version }) {
        lookedUp++
        when (it) {
            ready.name -> ready
            waiting.name -> waiting
            invalid.name -> invalid
            error.name -> error
            else -> null
        }
    }

    @Test fun namesKeepTheirAssignedSlotsAndUnavailableImagesUseTheVanillaFallback() {
        val names = listOf(waiting.name, ready.name, "missing.png", invalid.name, error.name, null, ready.name)
        val set = cache.rebuild(1, 0, 1.5f, names)
        assertArrayEquals(intArrayOf(-1, 23, -1, -1, -1, -1, 23), set.textures)
        assertArrayEquals(intArrayOf(-1, ready.average, -1, -1, -1, -1, ready.average), set.averages)
        assertEquals(1.5f, set.scale, 0f)
        assertEquals(names.size, lookedUp)
        assertSame(set, cache.cached(1, 0, 1.5f))
        assertEquals(names.size, lookedUp)
    }

    @Test fun cacheSeparatesKindsAndInvalidatesOnSelectionLibraryOrScaleChange() {
        val crit = cache.rebuild(1, 0, 1f, listOf(ready.name))
        val sharp = cache.rebuild(2, 0, 1f, listOf(waiting.name))
        assertSame(crit, cache.cached(1, 0, 1f))
        assertSame(sharp, cache.cached(2, 0, 1f))
        assertNull(cache.cached(1, 1, 1f))
        assertNull(cache.cached(1, 0, 2f))
        version++
        waiting.state = ImageLibrary.State.READY
        assertNull(cache.cached(1, 0, 1f))
        assertNull(cache.cached(2, 0, 1f))
        val updated = cache.rebuild(2, 0, 1f, listOf(waiting.name))
        assertArrayEquals(intArrayOf(waiting.texture), updated.textures)
        assertSame(updated, cache.cached(2, 0, 1f))
    }

    @Test fun emptySelectionsShareThePreexistingEmptySetWithoutLookingUpImages() {
        assertSame(ParticleRenderer.ImageSet.EMPTY, cache.rebuild(1, 0, 3f, emptyList()))
        assertSame(ParticleRenderer.ImageSet.EMPTY, cache.cached(1, 0, 3f))
        assertNull(cache.cached(1, 0, 1f))
        assertEquals(0, lookedUp)
    }
}
