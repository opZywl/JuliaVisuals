/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.mixin

import xyz.zywl.visuals.hook.Hooks
import java.lang.reflect.Field

internal object Access {
    fun field(owner: Class<*>, mcp: String, srg: String): Field? = Hooks.field(owner, mcp, srg)

    fun getInt(field: Field, owner: Any?): Int {
        return try {
            field.getInt(owner)
        } catch (e: Exception) {
            0
        }
    }

    fun setInt(field: Field, owner: Any?, value: Int) {
        try {
            field.setInt(owner, value)
        } catch (ignored: Exception) {
        }
    }

    fun get(field: Field, owner: Any?): Any? {
        return try {
            field.get(owner)
        } catch (e: Exception) {
            null
        }
    }
}
