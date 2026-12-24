/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.setting

import com.google.gson.JsonElement
import com.google.gson.JsonNull
import net.minecraft.client.Minecraft
import net.minecraft.client.resources.I18n
import net.minecraft.client.settings.GameSettings
import net.minecraft.client.settings.KeyBinding
import xyz.zywl.visuals.gui.widget.KeyBindWidget
import xyz.zywl.visuals.gui.widget.Widget
import java.util.function.Supplier

class KeyBindSetting(id: String, name: String, description: String, private val binding: Supplier<out KeyBinding?>) : Setting(id, name, description), HasWidget {
    init {
        personal<Setting>()
    }

    val keyCode: Int
        get() = binding.get()?.keyCode ?: 0

    override val isSaved: Boolean
        get() = false

    fun binding(): KeyBinding? = binding.get()

    fun set(keyCode: Int) {
        val key = binding.get() ?: return
        if (key.keyCode == keyCode) {
            return
        }
        Minecraft.getMinecraft().gameSettings.setOptionKeyBinding(key, keyCode)
        KeyBinding.resetKeyBindingArrayAndHash()
        fireChanged()
    }

    fun keyName(): String {
        val code = keyCode
        return if (code == 0) "None" else GameSettings.getKeyDisplayString(code)
    }

    fun conflict(): String? {
        val key = binding.get()
        val code = keyCode
        if (key == null || code == 0) {
            return null
        }
        for (other in Minecraft.getMinecraft().gameSettings.keyBindings) {
            if (other !== key && other.keyCode == code) {
                return I18n.format(other.keyDescription)
            }
        }
        return null
    }

    override fun createWidget(): Widget = KeyBindWidget(this)

    override fun reset() {
        val key = binding.get() ?: return
        set(key.keyCodeDefault)
    }

    override fun toJson(): JsonElement = JsonNull.INSTANCE

    override fun fromJson(json: JsonElement?) {
    }
}
