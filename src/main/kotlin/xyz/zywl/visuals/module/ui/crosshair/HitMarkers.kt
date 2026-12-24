/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.ui.crosshair

import kotlin.math.min
import net.minecraft.client.renderer.GlStateManager
import net.minecraft.entity.Entity
import org.lwjgl.opengl.GL11
import xyz.zywl.visuals.core.Core
import xyz.zywl.visuals.gui.Ui
import xyz.zywl.visuals.hud.ScreenProjection
import xyz.zywl.visuals.setting.Displayable

internal class HitMarkers {
    private var hitNanos = -1L
    private var killNanos = -1L
    private var crit = false
    private var combo = 0
    private var target: Entity? = null
    private var hitDx = 0.0
    private var hitDy = 0.0
    private var hitDz = 0.0
    private val screen = FloatArray(2)

    fun hit(target: Entity?, crit: Boolean, now: Long) {
        combo = if (hitNanos >= 0L && now - hitNanos < COMBO_NANOS) min(MAX_COMBO, combo + 1) else 0
        hitNanos = now
        this.crit = crit
        this.target = target
        if (target != null) {
            hitDx = 0.0
            hitDy = target.height.toDouble() * 0.62
            hitDz = 0.0
        }
    }

    fun kill(now: Long) {
        killNanos = now
    }

    fun clear() {
        killNanos = -1L
        hitNanos = -1L
        combo = 0
        target = null
    }

    fun skullCover(e: CrosshairElement, now: Long): Float {
        if (!e.killMarker.get() || e.killStyle.get() != KillStyle.SKULL || killNanos < 0L) {
            return 0.0f
        }
        val age = (now - killNanos).toFloat() / 1.0E9f
        val dur = e.killDuration.getFloat() / 1000.0f
        return if (age >= dur) 0.0f else MarkerGlyphMath.fade(age / dur, false)
    }

    fun showing(e: CrosshairElement, now: Long): Boolean =
        e.hitMarker.get() && hitNanos >= 0L && now - hitNanos < (e.hitDuration.get() * 1000000.0).toLong() ||
            e.killMarker.get() && killNanos >= 0L && now - killNanos < (e.killDuration.get() * 1000000.0).toLong()

    fun draw(e: CrosshairElement, cx: Float, cy: Float, k: Float, reach: Float, partialTicks: Float, now: Long) {
        val clear = (reach + 2.0f) * k
        val calm = Core.instance!!.isReduceFlashing
        GlStateManager.enableBlend()
        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA)
        Ui.premultiplied(false)
        if (e.hitMarker.get() && hitNanos >= 0L) {
            val age = (now - hitNanos).toFloat() / 1.0E9f
            val dur = e.hitDuration.getFloat() / 1000.0f
            if (age < dur) {
                val onTarget = e.hitPosition.get() == Position.ON_TARGET && projectTarget(partialTicks)
                val size = e.hitSize.getFloat() * k * (if (crit) 1.25f else 1.0f) * (1.0f + 0.1f * combo.toFloat())
                val color = if (crit) e.critColor.getColor(0.5f) else e.hitColor.getColor(0.5f)
                MarkerGlyphPainter.drawHit(
                    e.hitStyle.get(),
                    if (onTarget) screen[0] else cx,
                    if (onTarget) screen[1] else cy,
                    size,
                    e.hitThickness.getFloat() * k,
                    color,
                    age / dur,
                    calm,
                    if (onTarget) 0.0f else clear,
                )
            } else {
                combo = 0
            }
        }
        if (e.killMarker.get() && killNanos >= 0L) {
            val age = (now - killNanos).toFloat() / 1.0E9f
            val dur = e.killDuration.getFloat() / 1000.0f
            if (age < dur) {
                MarkerGlyphPainter.drawKill(
                    e.killStyle.get(),
                    cx,
                    cy,
                    e.killSize.getFloat() * k,
                    e.hitThickness.getFloat() * k * 1.3f,
                    e.killColor.getColor(0.5f),
                    age / dur,
                    calm,
                    clear,
                )
            }
        }
    }

    private fun projectTarget(partialTicks: Float): Boolean {
        val t = target
        if (t == null || t.isDead) {
            return false
        }
        val pt = partialTicks.toDouble()
        return ScreenProjection.project(
            t.lastTickPosX + (t.posX - t.lastTickPosX) * pt + hitDx,
            t.lastTickPosY + (t.posY - t.lastTickPosY) * pt + hitDy,
            t.lastTickPosZ + (t.posZ - t.lastTickPosZ) * pt + hitDz,
            screen,
        )
    }

    enum class HitStyle(private val label: String, private val details: String) : Displayable {
        CLASSIC_X("Classic X", "Four short diagonal lines round the center"),
        BURST("Burst", "Four short ticks that fly outward"),
        RING("Ring", "A ring that opens out"),
        DOT("Dot", "A dot that pops"),
        ;

        override fun displayName(): String = label

        override fun description(): String = details
    }

    enum class KillStyle(private val label: String, private val details: String) : Displayable {
        RED_X("Red X", "A bigger, red hit marker"),
        SKULL("Skull", "A skull that pops in"),
        RING_BURST("Ring Burst", "A ring bursting out with sparks"),
        ;

        override fun displayName(): String = label

        override fun description(): String = details
    }

    enum class Position(private val label: String, private val details: String) : Displayable {
        ON_CROSSHAIR("On Crosshair", "Round the crosshair"),
        ON_TARGET("On Target", "Where the hit landed on the target, facing you"),
        ;

        override fun displayName(): String = label

        override fun description(): String = details
    }

    private companion object {
        const val COMBO_NANOS = 650_000_000L
        const val MAX_COMBO = 5
    }
}
