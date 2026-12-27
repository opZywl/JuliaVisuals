/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.hook

internal class TickGate {
    private var level = CLOSED

    fun opened(name: String?, parent: String?, depth: Int) {
        if ("gui" == name && "tick" == parent) level = depth
    }

    fun closes(name: String?, depth: Int): Boolean {
        if (level != depth || "gui" == name || "pick" == name) return false
        level = CLOSED
        return true
    }

    private companion object {
        const val CLOSED = -1
    }
}
