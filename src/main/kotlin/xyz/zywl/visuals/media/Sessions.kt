/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.media

internal interface Sessions : AutoCloseable {
    fun read(source: PlayerSource, now: Long): Song?

    fun cover(): ByteArray?

    fun send(command: PlayerCommand, value: Long): Boolean
}
