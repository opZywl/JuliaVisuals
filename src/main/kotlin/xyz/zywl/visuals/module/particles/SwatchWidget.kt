/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.particles

import net.minecraft.client.Minecraft
import xyz.zywl.visuals.gui.Theme
import xyz.zywl.visuals.gui.Ui
import xyz.zywl.visuals.gui.widget.Widget
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.setting.ColorSetting

internal class SwatchWidget(private val module: ParticlesModule) : Widget() {
    private val tileHover = FloatArray(6)

    private fun blockW(): Float = 114.0f

    private fun sideBySide(): Boolean = 2.0f * blockW() + 26.0f <= w

    private fun hint(): String? {
        val crit = plainNative(1)
        val sharp = plainNative(2)
        if (!crit && !sharp) return null
        val which = if (crit && sharp) "crit and sharpness sprites are" else if (crit) "crit sprites are" else "sharpness sprites are"
        return "Your pack's $which white — Native will show white particles."
    }

    private fun plainNative(kind: Int): Boolean =
        module.colorSource(kind).get() === ParticlesModule.ColorSource.NATIVE &&
            module.sprites.isPlain(kind == 2) &&
            module.images(kind).activeCount() == 0

    override fun height(): Float {
        val blocks = if (sideBySide()) 1.0f else 2.0f
        return blocks * 64.0f + (if (hint() != null) 14.0f else 0.0f) + 2.0f
    }

    private fun tileX(kind: Int, source: Int): Float {
        val bx = if (sideBySide()) x + (kind - 1).toFloat() * (blockW() + 26.0f) else x
        return bx + source.toFloat() * (TILE + GAP)
    }

    private fun tileY(kind: Int): Float =
        if (sideBySide()) y + 14.0f else y + 14.0f + (kind - 1).toFloat() * 64.0f

    override fun render(mx: Float, my: Float, dt: Float, accent: Int) {
        val manager = Minecraft.getMinecraft().textureManager
        manager.bindTexture(ParticleSprites.PARTICLES)
        val particlesTex = manager.getTexture(ParticleSprites.PARTICLES)?.glTextureId ?: -1
        val t = ColorSetting.clock()
        val life = (t % 1.6 / 1.6).toFloat()
        for (kind in 1..2) {
            val setting = module.colorSource(kind)
            val selected = setting.get().ordinal
            val titleY = tileY(kind) - 14.0f
            Ui.textBold(if (kind == 1) "CRIT" else "SHARPNESS", tileX(kind, 0), titleY + 1.0f, 7.6f, Theme.TEXT_DIM)
            val images = module.imageSet(kind)
            val imageTex = if (images.textures.isNotEmpty()) images.textures[0] else -1
            val sprite = if (kind == 2) ParticleSprites.SHARP_SPRITE else ParticleSprites.CRIT_SPRITE
            val u0 = (sprite % 16).toFloat() / 16.0f
            val v0 = (sprite / 16).toFloat() / 16.0f
            for (s in LABELS.indices) {
                val tx = tileX(kind, s)
                val ty = tileY(kind)
                val h = (kind - 1) * 3 + s
                val over = mx >= tx && mx < tx + TILE && my >= ty && my < ty + TILE + 14.0f
                tileHover[h] = Easing.approach(tileHover[h], if (over) 1.0f else 0.0f, 16.0f, dt)
                val sel = s == selected
                Ui.roundRect(tx, ty, TILE, TILE, 8.0f, ColorUtil.lerp(-15724008, -14933974, tileHover[h]))
                if (sel) {
                    Ui.glow(tx + 17.0f, ty + 17.0f, 54.4f, ColorUtil.withAlpha(accent, 0.18f))
                    Ui.accentOutline(tx, ty, TILE, TILE, 8.0f, 1.2f, accent)
                } else {
                    Ui.outline(tx, ty, TILE, TILE, 8.0f, 0.8f, ColorUtil.mulAlpha(Theme.OUTLINE_HOVER, 0.6f + 0.4f * tileHover[h]))
                }
                val tint = tint(kind, s, life)
                val pad = 5.0f
                if (imageTex > 0) {
                    Ui.image(imageTex, tx + pad, ty + pad, TILE - 2.0f * pad, TILE - 2.0f * pad, 0.0f, 0.0f, 1.0f, 1.0f, tint)
                } else {
                    Ui.image(particlesTex, tx + pad, ty + pad, TILE - 2.0f * pad, TILE - 2.0f * pad, u0, v0, u0 + 0.0625f, v0 + 0.0625f, tint)
                }
                val label = LABELS[s]
                val lw = if (sel) Ui.widthBold(label, 8.0f) else Ui.width(label, 8.0f)
                Ui.textMiddle(label, tx + (TILE - lw) / 2.0f, ty + TILE + 8.0f, 8.0f, if (sel) Theme.TEXT else Theme.TEXT_DIM, sel)
            }
        }
        val hint = hint()
        if (hint != null) {
            val hy = if (sideBySide()) y + 14.0f + TILE + 18.0f else y + 128.0f + 2.0f
            Ui.text(Ui.ellipsize(hint, 8.2f, w, false), x, hy, 8.2f, Theme.TEXT_MUTED)
        }
    }

    private fun tint(kind: Int, source: Int, life: Float): Int {
        if (source == 1) return -1
        if (source == 2) return module.customColor(kind).getColor(life) or 0xff000000.toInt()
        val age = life * 10.0f
        val grey = 0.75f
        var r = 0.75f
        var g = grey * Math.pow(0.96, age.toDouble()).toFloat()
        val b = grey * Math.pow(0.9, age.toDouble()).toFloat()
        if (kind == 2) {
            r *= 0.3f
            g *= 0.8f
        }
        return ColorUtil.argb(255, (r * 255.0f).toInt(), (g * 255.0f).toInt(), (b * 255.0f).toInt())
    }

    private fun hit(kind: Int, mx: Float, my: Float): Int {
        for (s in LABELS.indices) {
            val tx = tileX(kind, s)
            val ty = tileY(kind)
            if (!(mx >= tx && mx < tx + TILE && my >= ty && my < ty + TILE + 14.0f)) continue
            return s
        }
        return -1
    }

    override fun mouseDown(mx: Float, my: Float, button: Int): Boolean {
        if (!contains(mx, my) || button != 0) return false
        for (kind in 1..2) {
            val s = hit(kind, mx, my)
            if (s < 0) continue
            module.colorSource(kind).set(ParticlesModule.ColorSource.values()[s])
            return true
        }
        return true
    }

    override fun tooltip(mx: Float, my: Float): String? {
        for (kind in 1..2) {
            val s = hit(kind, mx, my)
            if (s < 0) continue
            return ParticlesModule.ColorSource.values()[s].description()
        }
        return null
    }

    private companion object {
        const val TILE = 34.0f
        const val GAP = 6.0f
        val LABELS = arrayOf("Vanilla", "Native", "Custom")
    }
}
