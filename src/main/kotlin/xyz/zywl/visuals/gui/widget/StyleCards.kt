/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.gui.widget

internal interface StyleCards {
    val values: Array<out Enum<*>>

    val picked: Int

    val isVisible: Boolean

    fun draw(shown: List<Int>, w: Int, h: Int, cells: IntArray): Int

    fun cellUv(cell: Int, out: FloatArray): FloatArray

    fun title(index: Int): String

    fun about(index: Int): String

    fun swatch(index: Int): Int

    fun tip(index: Int): String

    fun pick(index: Int)
}
