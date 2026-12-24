/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.compat

import net.minecraft.client.Minecraft
import net.minecraft.client.settings.KeyBinding
import org.apache.commons.lang3.ArrayUtils
import xyz.zywl.visuals.hook.Hooks
import java.io.File
import java.io.IOException
import java.lang.reflect.Field
import java.nio.charset.StandardCharsets
import java.nio.file.Files

object ClientRegistry {
    private val ALL_KEYS: Field? = Hooks.field(KeyBinding::class.java, "keybindArray", "field_74516_a")
    private var saved: MutableMap<String, Int>? = null

    @JvmStatic
    fun registerKeyBinding(key: KeyBinding) {
        val settings = Minecraft.getMinecraft().gameSettings
        val name = key.keyDescription
        var list = settings.keyBindings
        for (i in list.indices.reversed()) {
            val other = list[i]
            if (other === key || name != other.keyDescription || key.keyCategory != other.keyCategory) {
                continue
            }
            list = ArrayUtils.remove(list, i)
            forget(other)
        }
        settings.keyBindings = list
        val code = saved()["key_$name"]
        if (code != null) {
            key.keyCode = code
        }
        if (!ArrayUtils.contains(settings.keyBindings, key)) {
            settings.keyBindings = ArrayUtils.add(settings.keyBindings, key)
        }
    }

    private fun forget(old: KeyBinding) {
        val field = ALL_KEYS ?: return
        try {
            @Suppress("UNCHECKED_CAST")
            val keys = field.get(null) as MutableList<Any?>
            keys.remove(old)
        } catch (ignored: Throwable) {
        }
    }

    private fun saved(): Map<String, Int> {
        saved?.let { return it }
        val map = HashMap<String, Int>()
        saved = map
        val file = File(Minecraft.getMinecraft().mcDataDir, "options.txt")
        if (!file.isFile) {
            return map
        }
        try {
            for (line in Files.readAllLines(file.toPath(), StandardCharsets.ISO_8859_1)) {
                val colon = line.lastIndexOf(':')
                if (!line.startsWith("key_") || colon <= 4) {
                    continue
                }
                try {
                    map[line.substring(0, colon)] = line.substring(colon + 1).trim { it <= ' ' }.toInt()
                } catch (ignored: NumberFormatException) {
                }
            }
        } catch (ignored: IOException) {
        } catch (ignored: RuntimeException) {
        }
        return map
    }
}
