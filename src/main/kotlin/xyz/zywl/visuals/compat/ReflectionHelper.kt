/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.compat

import java.lang.reflect.Field
import java.lang.reflect.Method

object ReflectionHelper {
    @JvmStatic
    fun findField(clazz: Class<*>, vararg fieldNames: String): Field {
        var failed: Exception? = null
        for (name in fieldNames) {
            try {
                val field = clazz.getDeclaredField(name)
                field.isAccessible = true
                return field
            } catch (e: Exception) {
                failed = e
            }
        }
        throw UnableToFindFieldException(fieldNames, failed)
    }

    @JvmStatic
    fun findMethod(clazz: Class<*>, instance: Any?, methodNames: Array<String>, vararg methodTypes: Class<*>): Method {
        var failed: Exception? = null
        for (name in methodNames) {
            try {
                val method = clazz.getDeclaredMethod(name, *methodTypes)
                method.isAccessible = true
                return method
            } catch (e: Exception) {
                failed = e
            }
        }
        throw UnableToFindMethodException(methodNames, failed)
    }

    class UnableToFindMethodException(names: Array<out String>, cause: Exception?) : RuntimeException(names.joinToString("/"), cause)

    class UnableToFindFieldException(names: Array<out String>, cause: Exception?) : RuntimeException(names.joinToString("/"), cause)
}
