/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.hook

import java.lang.reflect.Field
import java.lang.reflect.Method
import java.util.Collections

object Hooks {
    @JvmField
    val INSTALLED: MutableSet<String> = Collections.synchronizedSet(HashSet())

    @JvmStatic
    fun has(hook: String): Boolean = INSTALLED.contains(hook)

    internal fun on(vararg hooks: String) {
        Collections.addAll(INSTALLED, *hooks)
    }

    internal fun off(vararg hooks: String) {
        for (h in hooks) {
            INSTALLED.remove(h)
        }
    }

    @JvmStatic
    fun field(owner: Class<*>, vararg names: String): Field? {
        for (n in names) {
            try {
                return owner.getDeclaredField(n).apply { isAccessible = true }
            } catch (ignored: NoSuchFieldException) {
            }
        }
        return null
    }

    @JvmStatic
    fun method(owner: Class<*>, names: Array<String>, vararg params: Class<*>): Method? {
        for (n in names) {
            try {
                return owner.getDeclaredMethod(n, *params).apply { isAccessible = true }
            } catch (ignored: NoSuchMethodException) {
            }
        }
        return null
    }
}
