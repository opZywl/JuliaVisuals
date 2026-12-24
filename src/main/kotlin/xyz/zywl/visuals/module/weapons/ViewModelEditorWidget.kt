/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.weapons

import xyz.zywl.visuals.core.ClientClock
import xyz.zywl.visuals.gui.Theme
import xyz.zywl.visuals.gui.Ui
import xyz.zywl.visuals.gui.widget.Pill
import xyz.zywl.visuals.gui.widget.Widget
import xyz.zywl.visuals.sound.ModSounds
import xyz.zywl.visuals.sound.Sfx

internal class ViewModelEditorWidget(
    private val module: WeaponsModule,
    private val row: PageRow,
    private val def: WeaponDef
) : Widget() {
    private val toggle = Pill()
    private val buttons = ChipRow()
    private val actions = ArrayList<String>()
    private var labels = emptyArray<String>()
    private var enabled = BooleanArray(0)
    private var status: String? = null
    private var statusUntil = 0L

    private fun build() {
        actions.clear()
        val names = ArrayList<String>()
        actions.add("swing")
        names.add("Swing")
        if (!def.isVanilla()) {
            actions.add("block")
            names.add(if (def.isBow()) "Draw" else "Block")
        }
        actions.add("draw")
        names.add(if (def.isBow()) "Equip" else "Draw")
        for (inspect in def.inspects) {
            actions.add("inspect:" + inspect)
            names.add(Inspects.displayName(inspect))
        }
        actions.add("reset")
        names.add("Reset")
        actions.add("copy")
        names.add("Copy to All Weapons")
        labels = names.toTypedArray()
        if (enabled.size != labels.size) {
            enabled = BooleanArray(labels.size)
        }
        val live = module.editorShowsOnScreen(def)
        for ((i, action) in actions.withIndex()) {
            enabled[i] = live || action == "reset" || action == "copy"
        }
    }

    override fun height(): Float {
        if (!module.editing()) return 34.0f
        build()
        buttons.layout(x, y + 40.0f, w, labels, null)
        return 40.0f + buttons.height + 10.0f
    }

    override val isVisible: Boolean
        get() = row.isVisible

    override fun render(mx: Float, my: Float, dt: Float, accent: Int) {
        module.editorShown()
        val editing = module.editing()
        val label = if (editing) "Done" else "Open Editor"
        toggle.layout(x + w - (Ui.width(label, 8.8f) + 20.0f), y + 5.0f, label)
        toggle.draw(label, mx, my, dt, accent, true, true)
        val room = toggle.x - x - 10.0f
        if (!editing) {
            Ui.text("View Model Editor", x, y + 5.0f, 10.0f, Theme.TEXT)
            Ui.text(Ui.ellipsize("Move, turn and size " + def.name + " on your real screen, then try its moves", 7.6f, room, false),
                x, y + 19.0f, 7.6f, Theme.TEXT_DIM)
            return
        }
        Ui.textBold(Ui.ellipsize("Editing " + def.name, 10.0f, room, true), x, y + 4.0f, 10.0f, Theme.TEXT)
        var note = if (module.editorShowsOnScreen(def)) {
            "Your view model is on the right: the settings below move it live."
        } else {
            "Hold an item a Vanilla rule covers (a sword) to see Vanilla's view model on the right."
        }
        val message = status
        if (message != null && ClientClock.millis() < statusUntil) {
            note = message
        }
        Ui.text(Ui.ellipsize(note, 7.6f, room, false), x, y + 20.0f, 7.6f,
            if (status != null && ClientClock.millis() < statusUntil) accent else Theme.TEXT_DIM)
        build()
        buttons.layout(x, y + 40.0f, w, labels, null)
        buttons.draw(labels, null, enabled, null, mx, my, dt, accent)
    }

    override fun mouseDown(mx: Float, my: Float, button: Int): Boolean {
        if (!contains(mx, my) || button != 0) return false
        if (toggle.contains(mx, my)) {
            module.setEditing(!module.editing())
            ModSounds.gui(if (module.editing()) Sfx.GUI_OPEN else Sfx.GUI_CLOSE)
            return true
        }
        if (!module.editing()) return true
        val index = buttons.at(mx, my)
        if (index !in actions.indices) return true
        if (!enabled[index]) {
            ModSounds.gui(Sfx.ERROR)
            return true
        }
        val action = actions[index]
        when {
            action == "swing" -> module.editorSwing()
            action == "block" -> module.editorBlock()
            action == "draw" -> module.editorDraw(def)
            action.startsWith("inspect:") -> {
                if (!module.editorInspect(action.substring(8))) {
                    ModSounds.gui(Sfx.ERROR)
                    return true
                }
            }
            action == "reset" -> {
                module.settingsOf(def).resetPlacement()
                say(def.name + "'s view model is back to its default")
                ModSounds.gui(Sfx.CONFIRM)
                return true
            }
            action == "copy" -> {
                val copied = module.copyPlacementToAll(def)
                say("Copied to " + copied + if (copied == 1) " weapon" else " weapons")
                ModSounds.gui(Sfx.SUCCESS)
                return true
            }
        }
        ModSounds.gui(Sfx.CLICK)
        return true
    }

    private fun say(message: String) {
        status = message
        statusUntil = ClientClock.millis() + 3000L
    }

    override fun tooltip(mx: Float, my: Float): String? {
        if (!contains(mx, my)) return null
        if (toggle.contains(mx, my)) {
            return if (module.editing()) "Back to the whole page" else "Shows only the editor, with your real view model beside it"
        }
        val index = if (module.editing()) buttons.at(mx, my) else -1
        if (index !in actions.indices) return null
        val action = actions[index]
        return when {
            action == "reset" -> "Puts this weapon's placement, turn, size, field of view and left-handed mode back to its default"
            action == "copy" -> "Gives every other weapon (Vanilla too) this placement, turn, size, field of view and left-handed mode"
            !enabled[index] -> "Hold an item a Vanilla rule covers to try it"
            else -> "Plays on your real view model (nothing is sent to the server)"
        }
    }
}
