/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.setting

interface Displayable {
    fun displayName(): String

    fun description(): String

    fun tag(): String? = null

    fun keywords(): Array<String>? = null

    fun isNew(): Boolean = false
}
