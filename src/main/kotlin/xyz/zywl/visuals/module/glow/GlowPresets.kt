/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.glow

import java.util.Arrays
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.PresetSetting

internal class GlowPresets(private val module: GlowModule) : PresetSetting(
    "preset",
    "Presets",
    "Shape, motion and animation in one click; colors stay.",
    GlowModule.BUILT_IN[0].id
) {
    private val decoded = HashMap<String, PresetCodec.Preset?>()
    private val chips = ArrayList<PresetSetting.Chip>()
    private var chipsDirty = true

    init {
        addListener { chipsDirty = true }
    }

    override fun chips(): List<PresetSetting.Chip> {
        if (!chipsDirty) {
            return chips
        }
        chipsDirty = false
        chips.clear()
        for (b in GlowModule.BUILT_IN) {
            chips.add(PresetSetting.Chip(b.id, b.name, b.description, b.colorA, b.colorB, b.mode, false))
        }
        for (u in userPresets()) {
            val p = decode(u[1])
            val mode = if (p != null && p.hasColor) p.mode else ColorSetting.Mode.GLOBAL
            chips.add(PresetSetting.Chip(
                "user:" + u[0], u[0], "Your preset (right-click: copy its code)",
                p?.colorA ?: -1, p?.colorB ?: -1, mode, true
            ))
        }
        return chips
    }

    override fun current(): String {
        val id = selected
        val steps = stepsOf(id)
        return if (id != null && steps != null && Arrays.equals(steps, module.currentSteps())) id else "custom"
    }

    fun stepsOf(id: String?): IntArray? {
        if (id == null) {
            return null
        }
        val b = GlowModule.builtIn(id)
        if (b != null) {
            return b.steps
        }
        val p = decode(userCode(id))
        return if (p == null) null else module.completeSteps(p.steps)
    }

    fun nameOf(id: String?): String? {
        val b = GlowModule.builtIn(id)
        if (b != null) {
            return b.name
        }
        return if (userCode(id) != null) id!!.substring("user:".length) else null
    }

    override fun apply(id: String?) {
        val steps = stepsOf(id)
        if (steps != null) {
            module.applySteps(steps)
            select(id)
        }
    }

    override fun applySuggestedColor(id: String?) {
        val b = GlowModule.builtIn(id)
        if (b != null) {
            module.applyColor(b.mode, b.colorA, b.colorB, b.direction.ordinal)
            return
        }
        val p = decode(userCode(id))
        if (p != null && p.hasColor) {
            module.applyColor(p.mode, p.colorA, p.colorB, p.direction)
        }
    }

    override fun saveCurrent(): String {
        val name = freeName("My preset")
        val id = putUser(name, module.capture(name))
        select(id)
        return id
    }

    override fun exportCode(): String {
        val id = current()
        val name = if (id == "custom") "Custom" else nameOf(id)
        return module.capture(name ?: "Custom")
    }

    override fun codeOf(id: String?): String? {
        val code = userCode(id)
        if (code != null) {
            return code
        }
        val b = GlowModule.builtIn(id)
        return if (b == null) null else module.encodeBuiltIn(b)
    }

    override fun importCode(code: String?): String {
        val p = PresetCodec.decode(code) ?: return "The clipboard holds no Glow preset code"
        val base = if (p.name.isEmpty() || p.name.equals("Custom", ignoreCase = true)) "Pasted preset" else p.name
        val name = freeName(base)
        val clean = code!!.replace(whitespace, "")
        val id = putUser(name, clean)
        apply(id)
        return "Added \"" + name + "\""
    }

    private fun decode(code: String?): PresetCodec.Preset? {
        if (code == null) {
            return null
        }
        var p = decoded[code]
        if (p == null && !decoded.containsKey(code)) {
            p = PresetCodec.decode(code)
            decoded[code] = p
        }
        return p
    }

    private companion object {
        val whitespace = Regex("\\s+")
    }
}
