/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.landing

import kotlin.math.max
import xyz.zywl.visuals.fx.Anchor
import xyz.zywl.visuals.fx.EffectInstance
import xyz.zywl.visuals.fx.FxFrame
import xyz.zywl.visuals.fx.FxParticles
import xyz.zywl.visuals.fx.Terrain
import xyz.zywl.visuals.fx.pass.FxPass
import xyz.zywl.visuals.fx.pass.PassItem

class LandingFx internal constructor(
    @JvmField val style: LandingStyleBase,
    @JvmField val land: LandingContext,
    anchor: Anchor,
    life: Float,
    timeScale: Float,
    seed: Int,
    @JvmField val particles: FxParticles,
    @JvmField val size: Float,
    @JvmField val opacity: Float,
    @JvmField val density: Float,
    @JvmField val preview: Boolean,
) : EffectInstance(anchor, style.lifecycle(), life, timeScale, seed, land.playerId), PassItem {
    lateinit var ground: Terrain.HeightField

    @JvmField
    var data: Any? = null

    internal var passFrame: FxFrame? = null

    @JvmField
    var light = 1.0f

    @JvmField
    var night = 0.0f

    override fun start() {
        style.start(this)
    }

    override fun render(f: FxFrame) {
        style.render(this, f)
    }

    override fun passes(): Int = style.passes(this)

    override fun drawPass(pass: FxPass) {
        val f = passFrame ?: return
        style.renderPass(this, f, pass)
    }

    override fun passDistanceSq(): Double = passFrame?.distanceSqToEye(x(), y() + 0.5, z()) ?: 0.0

    override fun passFailed() {
        age = life
    }

    fun x(): Double = anchor.x

    fun y(): Double = anchor.y

    fun z(): Double = anchor.z

    fun alpha(): Float = opacity

    fun count(base: Float): Int = max(1, Math.round(base * density))

    fun seconds(base: Float): Float = base * timeScale
}
