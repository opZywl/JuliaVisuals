/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.asset

import java.io.InputStream

object ExtensionResources {
    @JvmStatic
    fun open(path: String): InputStream? {
        val relative = if (path.startsWith("/")) path.substring(1) else path
        val found = ExtensionResources::class.java.getResourceAsStream(if (path.startsWith("/")) path else "/$path")
        if (found != null) {
            return found
        }
        val own = ExtensionResources::class.java.classLoader ?: return null
        return own.getResourceAsStream(relative) ?: fromDelegate(own, relative)
    }

    private fun fromDelegate(loader: ClassLoader, relative: String): InputStream? {
        var type: Class<*>? = loader.javaClass
        while (type != null && type != Any::class.java) {
            for (field in type.declaredFields) {
                if (!ClassLoader::class.java.isAssignableFrom(field.type)) {
                    continue
                }
                try {
                    field.isAccessible = true
                    val delegate = field.get(loader) as ClassLoader?
                    if (delegate == null || delegate === loader) {
                        continue
                    }
                    return delegate.getResourceAsStream(relative) ?: continue
                } catch (ignored: Throwable) {
                }
            }
            type = type.superclass
        }
        return null
    }
}
