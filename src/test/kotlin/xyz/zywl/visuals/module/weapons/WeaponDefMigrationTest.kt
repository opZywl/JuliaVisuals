/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.weapons

import com.google.gson.JsonParser
import org.junit.Assert.*
import org.junit.Test

class WeaponDefMigrationTest {
    private fun model(json: String) = WeaponDef.bundled(JsonParser().parse(json).asJsonObject, "weapon/")

    @Test fun nullableMetadataAndDefaultHoldsRemainIndependentOfTheArtStyle() {
        val def = model("""{"id":"EXAMPLE","hands":2,"new":true}""")
        assertEquals("example", def.id)
        assertTrue(def.isNew)
        assertFalse(def.isBow())
        assertNull(def.left)
        assertNull(def.eye)
        assertNull(def.draw)
        assertNull(def.dualHold)
        assertSame(WeaponDef.DEFAULT_FP_2H, def.firstPerson)
        assertSame(WeaponDef.TP_TWO_HANDED, def.thirdPerson)
        assertEquals(listOf("steel_polished", "bone", "crimson", "sapphire"), def.finishes)
        assertEquals("normal.png", def.texture("normal"))
        assertNull(def.texture("unknown"))
    }

    @Test fun missingParentsAreDetachedAndOnlyKnownPivotsCanCarryMotion() {
        val def = model("""{"pivots":{"self":{"parent":"self"},"orphan":{"parent":"missing"},
            "a":{"parent":"b"},"b":{"parent":"a"},"child":{"parent":"self"}},
            "idle":{"self":{"bob":[0.3,0.4]},"missing":{"spin":4}},
            "dangle":{"self":2.0,"missing":0.5}}""")
        assertNull(def.pivots.getValue("self").parent)
        assertNull(def.pivots.getValue("orphan").parent)
        assertNull(def.pivots.getValue("a").parent)
        assertEquals("a", def.pivots.getValue("b").parent)
        assertEquals("self", def.pivots.getValue("child").parent)
        assertEquals(mapOf("self" to 1f), def.dangle)
        assertEquals(setOf("self"), def.idle.keys)
        assertArrayEquals(floatArrayOf(0f, 0.3f, 0.4f), def.idle.getValue("self"), 0f)
    }

    @Test fun bowAndEyeValidateGeometryAndRetainUnspecifiedDefaults() {
        val def = model("""{"bow":{"tips":[[2,1,0],[2,-1,0]],"fan":{"left":5,"bad":"five"},"glowRest":-1.0},
            "pivots":{"gem":{}},"eye":{"at":[0,1,2],"gem":"gem","lids":["upper"],"pixels":[-5,2,5]}}""")
        val bow = checkNotNull(def.bow)
        assertArrayEquals(floatArrayOf(2f,0f,0f), bow.nock, 0f)
        assertEquals(mapOf("left" to 5f), bow.fan)
        assertEquals(0.5f, bow.glow(0.5f,0.2f), 0f)
        val eye = checkNotNull(def.eye)
        assertNull(eye.lower)
        assertTrue(eye.owns("upper"))
        assertArrayEquals(intArrayOf(0, 2, 4), eye.pixels)
        assertNull(model("""{"bow":{"tips":[[1,2],[3,4]]}}""").bow)
        assertNull(model("""{"eye":{"gem":"missing","at":[1,2,3]}}""").eye)
    }
}
