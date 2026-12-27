/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.watermark.music

import net.minecraft.client.renderer.GlStateManager
import xyz.zywl.visuals.core.ClientClock
import xyz.zywl.visuals.media.Cover
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.render.Textures

internal class CoverTexture private constructor() {
    private var known: Cover? = null
    private var older: Cover? = null
    private var texture = 0
    private var before = 0
    private var changedAt = 0L

    fun show(cover: Cover?) {
        if (cover === known) return
        if (before != 0) GlStateManager.deleteTexture(before)
        before = texture
        older = known
        known = cover
        texture = if (cover == null) 0 else Textures.uploadImage(cover.pixels, Cover.SIZE, Cover.SIZE, true, false)
        changedAt = ClientClock.millis()
    }

    fun current(): Int = texture

    fun previous(): Int = before

    fun mix(): Float = Easing.outCubic(Easing.clamp01((ClientClock.millis() - changedAt) / FADE_MS))

    fun vivid(otherwise: Int): Int = blend(older?.vivid, known?.vivid, otherwise)

    fun second(otherwise: Int): Int = blend(older?.second, known?.second, otherwise)

    private fun blend(from: Int?, to: Int?, otherwise: Int): Int =
        ColorUtil.lerp(usable(from, otherwise), usable(to, otherwise), mix())

    private fun usable(color: Int?, otherwise: Int): Int = if (color == null || color == Cover.PLAIN) otherwise else color

    companion object {
        private const val FADE_MS = 420.0f
        val ISLAND = CoverTexture()
        val MENU = CoverTexture()
    }
}
