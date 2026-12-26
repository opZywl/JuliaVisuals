/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.cosmetics

import xyz.zywl.visuals.module.MiniSection
import xyz.zywl.visuals.module.PreviewStage
import xyz.zywl.visuals.setting.BooleanSetting

internal class WingsSlot(module: CosmeticsModule, tab: MiniSection) :
    CosmeticSlot<WingType>(module, tab, false, "pair of wings", WingType::class.java, WingType.ANGEL, true) {
    override val card = PreviewStage(162.0f, 9.0f, 7.0f, 3.75f, 1.32f)
    override val stage = PreviewStage(172.0f, 28.0f, 8.0f, 9.7f, 1.2f)
    private val size = percent("size", "Size", "How big they are.", 50.0, 160.0, 100.0)
    private val spread = percent("spread", "Spread", "How far they open; lower keeps them folded on your back.", 0.0, 100.0, 100.0)
    private val tilt = number("tilt", "Tilt", "Raises or lowers the tips.", -30.0, 30.0, 1.0, "\u00b0")
    private val speed = percent("speed", "Flap Speed", "How fast they beat.", 25.0, 200.0, 100.0)
    private val strength = percent("strength", "Flap Strength", "How wide each beat is; 0 holds them still.", 0.0, 200.0, 100.0)
    private val glow = percent("glow", "Glow", "How strong their light is.", 0.0, 150.0, 100.0)

    init {
        signatureColors()
    }

    override fun fit(c: CosmeticContext) {
        c.size = share(size)
        c.open = share(spread)
        c.lift = Math.toRadians(tilt.get())
        c.tempo = share(speed)
        c.strength = share(strength)
        c.glow = share(glow).toFloat()
    }
}

internal class GlassesSlot(module: CosmeticsModule, tab: MiniSection) :
    CosmeticSlot<GlassesType>(module, tab, true, "pair of glasses", GlassesType::class.java, GlassesType.CAPYBARA, true) {
    override val card = PreviewStage(24.0f, 14.0f, 4.0f, 1.62f, 1.60f)
    override val stage = PreviewStage(8.0f, 34.0f, 5.0f, 3.1f, 1.50f)
    private val size = percent("size", "Size", "How big they are.", 80.0, 130.0, 100.0)
    private val height = number("height", "Height", "Moves them up or down your face.", -3.0, 3.0, 0.25, " px")
    private val tilt = number("tilt", "Tilt", "Wears them crooked.", -20.0, 20.0, 1.0, "\u00b0")
    private val reflection = percent("reflection", "Reflection", "The light that crosses the lenses now and then; 0 turns it off.", 0.0, 100.0, 55.0)
    private val speed = percent("speed", "Reflection Speed", "How often that light crosses.", 25.0, 200.0, 100.0)
    private val glow = percent("glow", "Glow", "How strong the light of the lit ones is.", 0.0, 150.0, 100.0)
    private val slide: BooleanSetting = module.own(
        tab,
        BooleanSetting("glasses.slide", "Slide Down When Sneaking", "They slip down your nose while you sneak.", true).group(tab.name),
    )

    init {
        signatureColors()
    }

    override fun fit(c: CosmeticContext) {
        c.size = share(size)
        c.lift = height.get() * PIXEL
        c.tilt = Math.toRadians(tilt.get())
        c.strength = share(reflection)
        c.tempo = share(speed)
        c.glow = share(glow).toFloat()
        c.open = if (slide.get()) 1.0 else 0.0
    }
}

internal class HalosSlot(module: CosmeticsModule, tab: MiniSection) :
    CosmeticSlot<HaloType>(module, tab, true, "halo", HaloType::class.java, HaloType.ANGEL, false) {
    override val card = PreviewStage(22.0f, 14.0f, 9.0f, 2.0f, 1.80f)
    override val stage = PreviewStage(10.0f, 36.0f, 9.0f, 3.5f, 1.68f)
    private val size = percent("size", "Size", "How big it is.", 60.0, 150.0, 100.0)
    private val height = number("height", "Height", "Moves it up or down.", -3.0, 8.0, 0.25, " px")
    private val tilt = number("tilt", "Tilt", "Leans it forward or back.", -30.0, 30.0, 1.0, "\u00b0")
    private val glow = percent("glow", "Glow", "How strong its light is.", 0.0, 150.0, 100.0)

    init {
        signatureColors()
    }

    override fun fit(c: CosmeticContext) {
        c.size = share(size)
        c.lift = height.get() * PIXEL
        c.tilt = Math.toRadians(tilt.get())
        c.glow = share(glow).toFloat()
    }
}

internal class CapesSlot(module: CosmeticsModule, tab: MiniSection) :
    CosmeticSlot<CapeType>(module, tab, false, "cape", CapeType::class.java, CapeType.JULIA, false) {
    override val card = PreviewStage(164.0f, 14.0f, 6.0f, 2.5f, 0.86f)
    override val stage = PreviewStage(170.0f, 34.0f, 7.0f, 4.9f, 0.98f)
    private val size = percent("size", "Length", "How long it is.", 60.0, 125.0, 100.0)
    private val width = percent("width", "Width", "How wide it is.", 70.0, 130.0, 100.0)
    private val wind = percent("wind", "Wind", "How much the cloth waves; 0 keeps it calm.", 0.0, 200.0, 100.0)
    private val glow = percent("glow", "Glow", "How strong the light of the lit ones is.", 0.0, 150.0, 100.0)

    init {
        signatureColors()
    }

    override fun fit(c: CosmeticContext) {
        c.size = share(size)
        c.open = share(width)
        c.strength = share(wind)
        c.glow = share(glow).toFloat()
    }

    override fun move(c: CosmeticContext) {
        c.cloth.step(c.dt.toDouble(), c.move, c.time, c.strength)
    }
}
