/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.outline.styles

import xyz.zywl.visuals.module.outline.OutlineLook
import xyz.zywl.visuals.module.outline.OutlineStyle

internal class SilkOutline : OutlineStyle("silk", Body(0.0085, 0.13, 0.42, 0.0)) {
    private val main = color("color", "First Thread", "The color on one side of the braid.", 0xFFC3DD)
    private val second = color("second", "Last Thread", "The color on the other side of the braid.", 0xC7A6FF)
    private val threads = count("threads", "Threads", "How many threads are braided.", 2, 5, 3)
    private val swing = percent("swing", "Swing", "How far the threads move away from the edge.", 25.0, 250.0, 100.0)

    override fun paint(look: OutlineLook) {
        look.colors(rgb(main), rgb(second))
        look.options(threads.getFloat(), reachOfThreads())
    }

    override fun beyond(look: OutlineLook): Float = look.reach + reachOfThreads()

    private fun reachOfThreads(): Float = 0.052f * share(swing)
}
