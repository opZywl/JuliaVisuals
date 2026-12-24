/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.glow

import xyz.zywl.visuals.module.glow.GlowModule.BuiltIn
import xyz.zywl.visuals.module.glow.GlowModule.Direction
import xyz.zywl.visuals.module.glow.GlowModule.Falloff
import xyz.zywl.visuals.module.glow.GlowModule.FlowDirection
import xyz.zywl.visuals.module.glow.GlowModule.TrailStyle
import xyz.zywl.visuals.setting.ColorSetting.Mode

/** Preset order is the picker order; [definitions] retains the caller-provided Heartbeat preset. */
internal object GlowPresetCatalog {
    @JvmStatic
    fun definitions(heartbeat: BuiltIn): Array<BuiltIn> = arrayOf(
        BuiltIn(
            "emerald_edge", "Emerald Edge", "A thin mint rim, a soft halo and a smoky trail",
            Mode.STATIC, -8519782, -14756192, Direction.EDGE
        ),
        BuiltIn(
            "white_aura", "White Aura", "An overexposed rim in a wide, milky halo and trail",
            Mode.STATIC, -1, -2694401, Direction.EDGE
        ).set("rim.width", 3.0)
            .set("rim.intensity", 1.2)
            .set("rim.hotCore", 0.9)
            .set("halo.radius", 32.0)
            .set("halo.intensity", 1.0)
            .set("trail.length", 280.0)
            .set("trail.intensity", 0.9)
            .set("trail.spread", 0.6),
        BuiltIn(
            "neon_outline", "Neon Outline", "A crisp neon tube around the item, no trail",
            Mode.CHROMA, -53905, -13773569, Direction.AROUND
        ).set("rim.width", 3.0)
            .set("rim.softness", 0.1)
            .set("rim.intensity", 1.3)
            .set("rim.hotCore", 0.35)
            .set("halo.radius", 5.0)
            .set("trail.length", 0.0),
        BuiltIn(
            "soft_bloom", "Soft Bloom", "No outline: a wide, dreamy bloom",
            Mode.STATIC, -19495, -10516, Direction.EDGE
        ).set("rim.width", 0.0)
            .set("halo.radius", 45.0)
            .set("halo.intensity", 0.55)
            .set("halo.falloff", Falloff.EXPONENTIAL.ordinal.toDouble())
            .set("trail.length", 150.0),
        BuiltIn(
            "ghost_echo", "Ghost Echo", "Swings leave crisp ghost copies behind",
            Mode.STATIC, -11668481, -8745729, Direction.EDGE
        ).set("rim.width", 2.0)
            .set("halo.radius", 12.0)
            .set("trail.length", 450.0)
            .set("trail.intensity", 0.9)
            .set("trail.style", TrailStyle.ECHO.ordinal.toDouble()),
        BuiltIn(
            "ember", "Ember", "Flickering flames rising off the item",
            Mode.GRADIENT, -24023, -54758, Direction.VERTICAL
        ).set("rim.width", 2.0)
            .set("halo.radius", 22.0)
            .set("halo.intensity", 1.0)
            .set("flow.amount", 0.6)
            .set("flow.direction", FlowDirection.UP.ordinal.toDouble())
            .set("flow.scale", 1.2)
            .set("flow.speed", 1.3)
            .set("flicker.amount", 0.3)
            .set("flicker.speed", 9.0),
        heartbeat,
        BuiltIn(
            "inner_light", "Inner Light", "Lit from within, with a golden touch",
            Mode.STATIC, -11702, -3920, Direction.EDGE
        ).set("rim.width", 1.5)
            .set("halo.radius", 8.0)
            .set("inner.glow", 0.6)
            .set("inner.tint", 0.15),
        BuiltIn(
            "electric", "Electric", "Fast crackling flicker and a light sweeping along it",
            Mode.STATIC, -12737025, -4659969, Direction.EDGE
        ).set("rim.width", 2.0)
            .set("halo.radius", 10.0)
            .set("flicker.amount", 0.6)
            .set("flicker.speed", 22.0)
            .set("shimmer", 1.0)
            .set("shimmer.speed", 1.6)
            .set("shimmer.width", 0.12)
            .set("shimmer.pause", 0.5)
    )
}
