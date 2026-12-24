/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.fx.style

import xyz.zywl.visuals.render.material.Finish
import xyz.zywl.visuals.render.material.Material
import xyz.zywl.visuals.setting.ModeSetting

object StyleMaterials {
    @JvmStatic
    fun material(key: String, defaultMaterial: Material, description: String): ModeSetting<Material> {
        return ModeSetting(key + ".material", "Material", description, Material::class.java, defaultMaterial)
            .style(ModeSetting.Style.CHIPS)
            .keywords("material", "metal", "gold", "silver", "chrome", "brass", "bronze", "iron", "obsidian", "pearl", "jade", "custom")
    }

    @JvmStatic
    fun finish(key: String, defaultFinish: Finish, material: ModeSetting<Material>): ModeSetting<Finish> {
        return ModeSetting(key + ".finish", "Finish", "How a Custom material takes the light: Metallic, Satin, Matte, Glass, Pearlescent or Toon (flat bands, like a comic).", Finish::class.java, defaultFinish)
            .keywords<ModeSetting<Finish>>("shine", "gloss", "matte", "glass", "pearl", "metallic", "satin", "toon", "cartoon", "cel")
            .visibleWhen { material.get() == Material.CUSTOM }
    }
}
