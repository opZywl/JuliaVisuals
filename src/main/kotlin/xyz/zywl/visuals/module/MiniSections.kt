/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module

import java.util.Collections
import xyz.zywl.visuals.core.ConfigManager
import xyz.zywl.visuals.module.watermark.IslandIcons
import xyz.zywl.visuals.setting.BooleanSetting

class MiniSections(internal val module: Module) {
    private val sections = ArrayList<MiniSection>()
    private var current: MiniSection? = null

    @JvmOverloads
    fun add(id: String, name: String, icon: IslandIcons.Icon, dividerBefore: Boolean = false): MiniSection {
        val s = MiniSection(this, id, name, icon, dividerBefore)
        sections.add(s)
        if (current == null) {
            current = s
        }
        return s
    }

    fun attachSwitch(s: MiniSection, sw: BooleanSetting): BooleanSetting {
        s.switch = sw
        sw.addListener {
            if (sw.get() && !module.isEnabled && !ConfigManager.isReadingSettings()) {
                module.isEnabled = true
            }
        }
        return sw
    }

    fun list(): List<MiniSection> = Collections.unmodifiableList(sections)

    fun current(): MiniSection? = current

    fun select(s: MiniSection?) {
        if (s != null && sections.contains(s)) {
            current = s
        }
    }

    fun byId(id: String?): MiniSection? = sections.firstOrNull { it.id == id }

    fun onCount(): IntArray {
        var on = 0
        var all = 0
        for (s in sections) {
            val sw = s.switch ?: continue
            all++
            if (sw.get()) {
                on++
            }
        }
        return intArrayOf(on, all)
    }
}
