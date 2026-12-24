/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.mixin

import net.minecraft.client.Minecraft
import net.minecraft.util.Timer

object AccessorMinecraft {
    private val TIMER = Access.field(Minecraft::class.java, "timer", "field_71428_T")

    @JvmStatic
    fun available(): Boolean = TIMER != null

    @JvmStatic
    fun getFvTimer(mc: Minecraft?): Timer? = TIMER?.let { Access.get(it, mc) as Timer? }
}
