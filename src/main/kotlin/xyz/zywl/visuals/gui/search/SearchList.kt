/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.gui.search

import xyz.zywl.visuals.setting.Setting

@JvmSuppressWildcards
interface SearchList {
    fun searchItems(out: Items)

    /** Null removes the filter and reveals all items. */
    fun searchFilter(keys: Set<Any>?)

    fun reveal(key: Any?): Float

    fun revealHeight(key: Any?): Float

    fun searchVersion(): Int

    interface Items {
        fun item(key: Any?, name: String?, description: String?, vararg keywords: String?)

        fun option(itemKey: Any?, option: Setting)
    }
}
