/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.ui.crosshair

import xyz.zywl.visuals.setting.Displayable

enum class CrosshairStyle(private val displayName: String, private val description: String) : Displayable {
    VANILLA("Vanilla", "The resource pack's own crosshair, unchanged (hit markers and the charge ring can still show)"),
    CLASSIC("Classic", "Four lines with a gap and an optional dot, built line by line with the FPS builder"),
    DOT("Dot", "A center dot"),
    CIRCLE("Circle", "A thin ring, with an optional dot"),
    CIRCLE_CROSS("Circle + Cross", "A ring with four short lines crossing it"),
    BRACKETS("Brackets", "Four corner brackets framing the center; they snap in on a target"),
    CHEVRON("Chevron", "An upward chevron whose tip sits on the aim point"),
    TRIANGLE("Triangle", "Three short ticks at 120°, pointing inward"),
    TRI_DOT("Tri-dot", "Three small dots in a triangle around the center"),
    DIAMOND("Diamond", "A rotated square outline with a dot"),
    HEX("Hex", "A hexagon outline with a dot, slowly turning"),
    SHOTGUN("Shotgun", "A wide ring with four small ticks on it"),
    RED_DOT("Red Dot", "A bright, softly glowing dot inside a faint ring, like a red-dot sight"),
    SPINNER("Spinner", "A segmented ring that spins, faster on a target"),
    ORBIT("Orbit", "A dot with small dots orbiting it; the orbit tightens on a target"),
    PULSE("Pulse", "A dot with a ring that keeps expanding and fading, like a sonar ping"),
    RETICLE("Reticle", "Long thin lines with a small gap and a thin circle, like a scope");

    override fun displayName(): String = displayName

    override fun description(): String = description

    fun usesBasics(): Boolean = this != CLASSIC && this != VANILLA

    fun hasOwnDot(): Boolean =
        this == DOT || this == RED_DOT || this == ORBIT || this == PULSE || this == DIAMOND || this == HEX

    companion object {
        const val REMOVED_IMAGE = "IMAGE"
    }
}
