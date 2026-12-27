/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.hook

import net.minecraft.client.Minecraft
import net.minecraft.profiler.Profiler

open class FvProfiler : Profiler() {
    private var stack: MutableList<String?>? = null
    private var untracked = false
    private var switching = false

    private fun stack(): MutableList<String?> = stack ?: ArrayList<String?>().also { stack = it }

    private fun top(stack: List<String?>, depth: Int): String? = if (stack.size < depth) "" else stack[stack.size - depth]

    override fun startSection(name: String?) {
        super.startSection(name)
        if (untracked || !Minecraft.getMinecraft().isCallingFromMinecraftThread) {
            return
        }
        val stack = stack()
        if ("root" == name) {
            stack.clear()
        }
        val parent = top(stack, 1)
        val grand = top(stack, 2)
        val depth = stack.size
        stack.add(name)
        Sections.start(name, parent, grand, depth)
    }

    override fun endSection() {
        val closing = !switching
        switching = false
        super.endSection()
        if (untracked || !Minecraft.getMinecraft().isCallingFromMinecraftThread) {
            return
        }
        val stack = stack()
        if (stack.isEmpty()) {
            return
        }
        val name = stack.removeAt(stack.size - 1)
        val parent = top(stack, 1)
        val grand = top(stack, 2)
        Sections.end(name, parent, grand)
        if (closing) {
            Sections.closed(name, stack.size)
        }
    }

    override fun endStartSection(name: String?) {
        if ("mountHealth" == name && Minecraft.getMinecraft().isCallingFromMinecraftThread && isOpenOnTop("gui")) {
            untracked = true
            try {
                super.endStartSection(name)
            } finally {
                untracked = false
            }
            return
        }
        switching = true
        super.endStartSection(name)
    }

    internal fun closeIfOpenOnTop(name: String) {
        if (isOpenOnTop(name)) {
            val stack = stack()
            stack.removeAt(stack.size - 1)
        }
    }

    private fun isOpenOnTop(name: String): Boolean {
        val stack = stack()
        return stack.isNotEmpty() && name == stack[stack.size - 1]
    }
}
