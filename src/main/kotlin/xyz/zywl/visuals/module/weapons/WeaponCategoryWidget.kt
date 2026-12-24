/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.weapons

import xyz.zywl.visuals.gui.widget.Widget
import xyz.zywl.visuals.sound.ModSounds
import xyz.zywl.visuals.sound.Sfx

internal class WeaponCategoryWidget(private val module: WeaponsModule) : Widget() {
    private val chips = ChipRow()
    private val labels = Array(CATEGORIES.size) { i -> CATEGORIES[i]?.displayName ?: "All" }
    private val selected = BooleanArray(CATEGORIES.size)
    private val enabled = BooleanArray(CATEGORIES.size)

    override fun height(): Float {
        chips.layout(x, y + 2.0f, w, labels, null)
        return chips.height + 8.0f
    }

    override val isVisible: Boolean
        get() = !module.editing()

    override fun render(mx: Float, my: Float, dt: Float, accent: Int) {
        chips.layout(x, y + 2.0f, w, labels, null)
        for (i in CATEGORIES.indices) {
            val category = CATEGORIES[i]
            selected[i] = category === module.category
            enabled[i] = category == null || module.countIn(category) > 0
        }
        chips.draw(labels, selected, enabled, null, mx, my, dt, accent)
    }

    override fun mouseDown(mx: Float, my: Float, button: Int): Boolean {
        if (!contains(mx, my) || button != 0) return false
        val i = chips.at(mx, my)
        if (i >= 0) {
            val category = CATEGORIES[i]
            if (category != null && module.countIn(category) == 0) {
                ModSounds.gui(Sfx.ERROR)
            } else if (module.category !== category) {
                module.category = category
                ModSounds.gui(Sfx.SELECT)
            }
        }
        return true
    }

    override fun tooltip(mx: Float, my: Float): String? {
        if (!contains(mx, my)) return null
        val i = chips.at(mx, my)
        if (i < 0) return null
        val category = CATEGORIES[i] ?: return "Every weapon"
        val count = module.countIn(category)
        if (count == 0) {
            return if (category === WeaponDef.Category.IMPORTED) "No imported weapons yet: import one under Import" else "No weapons here"
        }
        val what = count.toString() + (if (count == 1) " weapon" else " weapons") + " (Vanilla stays first)"
        return if (category === WeaponDef.Category.BOWS) what + ". Bows only replace bows" else what
    }

    companion object {
        @JvmField
        val CATEGORIES = arrayOf(
            null,
            WeaponDef.Category.KNIVES,
            WeaponDef.Category.SWORDS,
            WeaponDef.Category.POLEARMS,
            WeaponDef.Category.AXES_HAMMERS,
            WeaponDef.Category.BOWS,
            WeaponDef.Category.MODERN,
            WeaponDef.Category.MAGIC,
            WeaponDef.Category.IMPORTED
        )
    }
}
