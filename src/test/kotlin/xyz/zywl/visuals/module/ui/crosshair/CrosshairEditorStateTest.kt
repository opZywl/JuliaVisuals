/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.ui.crosshair

import com.google.gson.JsonArray
import com.google.gson.JsonNull
import com.google.gson.JsonObject
import java.util.function.IntPredicate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CrosshairEditorStateTest {
    @Test
    fun localEditorCopiesMainOnceAndNeverLoopsDuringReload() {
        val defs = definitions()
        val editor = CrosshairDef.stored(CrosshairDef.Kind.MAIN)
        val state = CrosshairEditorState(defs)
        var changes = 0
        val changed = Runnable { changes++ }
        var itemEnabled = true
        val inUse = IntPredicate { it == 0 || it == 1 && itemEnabled }
        val size = editor.all().indexOf(editor.size)
        editor.size.addListener { state.editorChanged(size, editor, changed) }
        defs[0].size.set(15.0)

        state.useChanged(1, true, inUse, editor, changed)
        assertEquals(1, state.editing)
        assertEquals(15.0, defs[1].size.get(), 0.0)
        assertEquals(15.0, editor.size.get(), 0.0)
        assertEquals(1, changes)

        editor.size.set(19.0)
        assertEquals(19.0, defs[1].size.get(), 0.0)
        assertEquals(15.0, defs[0].size.get(), 0.0)
        assertEquals(2, changes)

        itemEnabled = false
        state.useChanged(1, true, inUse, editor, changed)
        assertEquals(0, state.editing)
        assertEquals(15.0, editor.size.get(), 0.0)
        itemEnabled = true
        state.useChanged(1, true, inUse, editor, changed)
        assertEquals(19.0, editor.size.get(), 0.0)
        assertEquals(2, changes)

        state.edit(-1, inUse, null)
        assertEquals(0, state.editing)
        state.edit(defs.size, inUse, null)
        assertEquals(0, state.editing)
    }

    @Test
    fun malformedSlotDoesNotDiscardOtherSlotsOrChangeSchema() {
        val defs = definitions()
        var reloads = 0
        var notified = 0
        var dirty = 0
        val keys = arrayOf("main", "item", "aiming")
        val store = CrosshairDefinitionStore(defs, { keys[it] }, { reloads++ }, { notified++ })
        store.addListener { dirty++ }
        val good = JsonObject().apply { addProperty("size", 18.0) }
        val bad = JsonObject().apply { add("size", JsonObject()) }
        val legacy = JsonObject().apply {
            addProperty("style", "IMAGE")
            addProperty("image", "old.png")
            add("size", JsonArray())
        }
        val json = JsonObject().apply {
            add("main", bad)
            add("item", good)
            add("aiming", legacy)
        }

        store.fromJson(json)
        assertEquals(CrosshairDef.stored(CrosshairDef.Kind.MAIN).size.get(), defs[0].size.get(), 0.0)
        assertEquals(18.0, defs[1].size.get(), 0.0)
        assertEquals(CrosshairStyle.CLASSIC, defs[2].style.get())
        assertEquals(1, reloads)
        assertEquals(1, notified)
        assertEquals(1, dirty)
        assertEquals(keys.asList(), store.toJson().entrySet().map { it.key })
        assertFalse(store.toJson().getAsJsonObject("aiming").has("image"))

        store.fromJson(JsonObject().apply { add("item", JsonNull.INSTANCE) })
        assertEquals(CrosshairDef.stored(CrosshairDef.Kind.ITEM).size.get(), defs[1].size.get(), 0.0)
        store.fromJson(null)
        assertEquals(3, reloads)
        assertEquals(1, notified)
        assertEquals(3, dirty)
    }

    @Test
    fun legacyNoticeIsReadAndDismissedIndependentlyOfOneTimeLoadWarning() {
        val state = CrosshairEditorState(definitions())
        assertNull(state.notice("image"))
        state.imageRemoved()
        state.definitionImageRemoved()
        assertTrue(state.isImageNoticeDue)
        assertFalse(state.isImageNoticeShown)
        assertEquals("config warning", state.consumeLoadWarning("config warning"))
        assertNull(state.consumeLoadWarning("config warning"))
        assertEquals("image", state.notice("image"))
        assertTrue(state.isImageNoticeShown)
        state.dismissViewedNotice()
        assertNull(state.notice("image"))
        assertFalse(state.isImageNoticeShown)
    }

    private fun definitions(): Array<CrosshairDef> = arrayOf(
        CrosshairDef.stored(CrosshairDef.Kind.MAIN),
        CrosshairDef.stored(CrosshairDef.Kind.ITEM),
        CrosshairDef.stored(CrosshairDef.Kind.AIMING),
    )
}
