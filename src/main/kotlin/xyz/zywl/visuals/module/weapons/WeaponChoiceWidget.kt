/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.weapons

import xyz.zywl.visuals.gui.Theme
import xyz.zywl.visuals.gui.Ui
import xyz.zywl.visuals.gui.widget.Widget
import xyz.zywl.visuals.sound.ModSounds
import xyz.zywl.visuals.sound.Sfx

internal class WeaponChoiceWidget(
    private val module: WeaponsModule?,
    private val setting: WeaponChoiceSetting,
    private val owner: WeaponDef?
) : Widget() {
    private val chips = ChipRow()
    private val ids = ArrayList<String>()
    private var labels = emptyArray<String>()
    private var selected = BooleanArray(0)
    private var version = -1

    private fun refresh() {
        val library = module!!.library
        if (version == library.version()) return
        version = library.version()
        ids.clear()
        val names = ArrayList<String>()
        ids.add(WeaponChoiceSetting.SAME)
        names.add("Same, Mirrored")
        for (d in library.all()) {
            if (d === owner || d.twoHanded) continue
            ids.add(d.id)
            names.add(d.name)
        }
        labels = names.toTypedArray()
        selected = BooleanArray(labels.size)
    }

    override fun height(): Float {
        refresh()
        chips.layout(x, y + 22.0f, w, labels, null)
        return 22.0f + chips.height + 6.0f
    }

    override val isVisible: Boolean
        get() = setting.isVisible

    override fun render(mx: Float, my: Float, dt: Float, accent: Int) {
        refresh()
        chips.layout(x, y + 22.0f, w, labels, null)
        val usable = !owner!!.twoHanded
        Ui.pushAlpha(if (usable) 1.0f else 0.45f)
        Ui.text(setting.name, x, y + 4.0f, 10.0f, Theme.TEXT)
        val current = setting.get()
        for (i in ids.indices) selected[i] = ids[i] == current
        chips.draw(labels, selected, null, null, if (usable) mx else -1.0f, if (usable) my else -1.0f, dt, accent)
        Ui.popAlpha()
    }

    override fun mouseDown(mx: Float, my: Float, button: Int): Boolean {
        if (!contains(mx, my) || button != 0) return false
        if (owner!!.twoHanded) {
            ModSounds.gui(Sfx.ERROR)
            return true
        }
        val i = chips.at(mx, my)
        if (i >= 0) {
            setting.set(ids[i])
            ModSounds.gui(Sfx.SELECT)
        }
        return true
    }

    override fun tooltip(mx: Float, my: Float): String? {
        if (!contains(mx, my)) return null
        val currentOwner = owner!!
        if (currentOwner.isBow()) {
            return "Not for bows: a bow takes both hands, one on the bow and one on the string"
        }
        if (currentOwner.twoHanded) {
            return currentOwner.name + " is two-handed: it stays in both hands when Dual Wield is on"
        }
        return setting.description
    }
}
