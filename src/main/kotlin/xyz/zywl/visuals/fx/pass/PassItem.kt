/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.fx.pass

interface PassItem {
    fun passes(): Int

    fun drawPass(pass: FxPass)

    fun passDistanceSq(): Double

    fun passFailed() {
    }
}
