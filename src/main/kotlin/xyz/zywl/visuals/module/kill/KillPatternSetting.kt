/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.kill

import xyz.zywl.visuals.gui.widget.Widget
import xyz.zywl.visuals.setting.HasWidget
import xyz.zywl.visuals.setting.StringListSetting

internal class KillPatternSetting(id: String, name: String, description: String, vararg defaults: String) :
    StringListSetting(id, name, description, *defaults),
    HasWidget {
    override fun showInMenu(): Boolean = true

    override fun createWidget(): Widget = KillPatternWidget(this)

    companion object {
        const val MAX_LENGTH = 120

        @JvmStatic
        fun problem(pattern: String): String? {
            val p = pattern.trim { it <= ' ' }
            return when {
                p.isEmpty() -> "Type a message first"
                !p.contains(VICTIM) -> "A pattern needs {victim} where the name of the player who died appears"
                p.indexOf(VICTIM) != p.lastIndexOf(VICTIM) -> "Use {victim} only once"
                p.replace(VICTIM, "").replace("{me}", "").replace("*", "").trim { it <= ' ' }.length < 3 ->
                    "Add some of the message's words, or it matches everything"
                else -> null
            }
        }

        private const val VICTIM = "{victim}"
    }
}
