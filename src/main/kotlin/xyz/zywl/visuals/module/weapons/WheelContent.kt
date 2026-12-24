/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.weapons

import net.minecraft.client.settings.KeyBinding

interface WheelContent {
    fun size(): Int

    fun perPage(): Int

    fun current(): Int

    fun apply(index: Int): Boolean

    fun swapBack(): Boolean

    fun name(index: Int): String

    fun detail(index: Int): String

    fun target(): String

    fun usable(): Boolean

    fun key(): KeyBinding?

    fun pressed()

    fun lit(index: Int)

    fun idle()

    fun prepare(shown: IntArray, count: Int, lit: Int, middle: Int, slotPx: Int, bigPx: Int, live: Boolean, time: Double)

    fun picture(index: Int, x: Float, y: Float, size: Float, alpha: Float): Boolean

    fun bigPicture(index: Int, x: Float, y: Float, size: Float, alpha: Float): Boolean
}
