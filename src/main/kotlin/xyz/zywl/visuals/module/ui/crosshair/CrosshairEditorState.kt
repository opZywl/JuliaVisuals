/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.ui.crosshair

import com.google.gson.JsonElement
import com.google.gson.JsonObject
import java.util.function.IntFunction
import java.util.function.IntPredicate
import xyz.zywl.visuals.module.MiniSection
import xyz.zywl.visuals.setting.Setting

/** State of the local crosshair editor; it does not read the running game or any entities. */
internal class CrosshairEditorState(private val defs: Array<CrosshairDef>) {
    var editing: Int = MAIN
        private set
    private var loadingEditor = false
    var isImageNoticeDue: Boolean = false
        private set
    var isImageNoticeShown: Boolean = false
        private set
    private var imageLoadedThisLoad = false

    fun edit(index: Int, isInUse: IntPredicate, editor: CrosshairDef?) {
        editing = if (index in defs.indices && isInUse.test(index)) index else MAIN
        loadEditor(editor)
    }

    fun reloadSelection(isInUse: IntPredicate, editor: CrosshairDef?) {
        if (!isInUse.test(editing)) editing = MAIN
        loadEditor(editor)
    }

    fun loadEditor(editor: CrosshairDef?) {
        if (editor == null) return
        loadingEditor = true
        try {
            editor.copyFrom(defs[editing])
        } finally {
            loadingEditor = false
        }
    }

    fun editorChanged(index: Int, editor: CrosshairDef?, changed: Runnable) {
        if (loadingEditor || editor == null) return
        defs[editing].all()[index].fromJson(editor.all()[index].toJson())
        changed.run()
    }

    fun useChanged(index: Int, copyMainWhenNew: Boolean, isInUse: IntPredicate, editor: CrosshairDef?, changed: Runnable) {
        if (isInUse.test(index)) {
            val definition = defs[index]
            if (copyMainWhenNew && definition.toJson() == CrosshairDef.stored(definition.kind).toJson()) {
                definition.copyFrom(defs[MAIN])
                changed.run()
            }
            if (index != MAIN) edit(index, isInUse, editor)
        } else if (editing == index) {
            edit(MAIN, isInUse, editor)
        }
    }

    fun applyTheme(editor: CrosshairDef?, changed: Runnable) {
        val main = defs[MAIN]
        if (main.style.get() != CrosshairStyle.VANILLA) return
        main.style.set(CrosshairStyle.CLASSIC)
        if (editing == MAIN) loadEditor(editor)
        changed.run()
    }

    fun imageRemoved() {
        isImageNoticeDue = true
        isImageNoticeShown = false
    }

    fun definitionImageRemoved() {
        imageLoadedThisLoad = true
    }

    fun notice(text: String): String? {
        if (!isImageNoticeDue) return null
        isImageNoticeShown = true
        return text
    }

    fun consumeLoadWarning(text: String): String? {
        val warning = if (imageLoadedThisLoad) text else null
        imageLoadedThisLoad = false
        return warning
    }

    fun clearImageNoticeDue() {
        isImageNoticeDue = false
    }

    fun dismissViewedNotice() {
        isImageNoticeDue = false
        isImageNoticeShown = false
    }

    fun profileSettings(settings: List<Setting>, section: MiniSection, definitions: Setting?, profiles: Setting): List<Setting> {
        val enableId = section.id + ".enabled"
        return settings.filterTo(ArrayList()) {
            it.owner === section && it.isSaved && it !== definitions && it !== profiles && it.id != enableId
        }
    }

    private companion object {
        const val MAIN = 0
    }
}

/** The original definition setting, now tolerant of a malformed individual slot. */
internal class CrosshairDefinitionStore(
    private val defs: Array<CrosshairDef>,
    private val key: IntFunction<String>,
    private val reloadEditor: Runnable,
    private val onImageConverted: Runnable,
) : Setting("crosshair.defs", "Crosshairs", "Every crosshair's settings.") {
    fun changed() = fireChanged()

    override fun showInMenu(): Boolean = false

    override fun reset() {
        for (definition in defs) definition.reset()
        reloadEditor.run()
        fireChanged()
    }

    override fun toJson(): JsonObject = JsonObject().also { obj ->
        for (index in defs.indices) obj.add(key.apply(index), defs[index].toJson())
    }

    override fun fromJson(json: JsonElement?) {
        val obj = json?.takeIf { it.isJsonObject }?.asJsonObject
        var image = false
        for (index in defs.indices) {
            val slot = obj?.get(key.apply(index))?.takeIf { it.isJsonObject }?.asJsonObject
            val definition = defs[index]
            try {
                image = definition.fromJson(slot) or image
            } catch (_: RuntimeException) {
                // Corrupt data in one slot must not skip valid settings in the other slots.
                definition.reset()
                if (CrosshairDef.wasImage(slot)) {
                    definition.style.set(CrosshairStyle.CLASSIC)
                    image = true
                }
            }
        }
        if (image) onImageConverted.run()
        reloadEditor.run()
        fireChanged()
    }
}
