/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.hud

import com.google.gson.JsonElement
import com.google.gson.JsonObject
import xyz.zywl.visuals.setting.Setting
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

class HudPosition(id: String, name: String) : Setting(id, name, "Where it sits (set in Move HUD).") {
    private var moved = false
    private var anchorX = 0f
    private var anchorY = 0f
    private var offsetX = 0f
    private var offsetY = 0f

    fun moved(): Boolean = moved

    fun x(screenW: Float, w: Float): Float = inside(anchorX * screenW + offsetX - anchorX * w, screenW, w)

    fun y(screenH: Float, h: Float): Float = inside(anchorY * screenH + offsetY - anchorY * h, screenH, h)

    fun describe(): String =
        if (moved) String.format(Locale.ROOT, "anchor %.1f, %.1f, offset %.1f, %.1f", anchorX, anchorY, offsetX, offsetY) else "not moved"

    fun place(left: Float, top: Float, w: Float, h: Float, screenW: Float, screenH: Float) {
        anchorX = anchor((left + w / 2f) / max(1f, screenW))
        anchorY = anchor((top + h / 2f) / max(1f, screenH))
        offsetX = left + anchorX * w - anchorX * screenW
        offsetY = top + anchorY * h - anchorY * screenH
        moved = true
        fireChanged()
    }

    override fun showInMenu(): Boolean = false

    override fun reset() {
        if (moved) {
            clear()
            fireChanged()
        }
    }

    override fun toJson(): JsonElement {
        val o = JsonObject()
        o.addProperty("moved", moved)
        if (moved) {
            o.addProperty("anchorX", anchorX)
            o.addProperty("anchorY", anchorY)
            o.addProperty("offsetX", offsetX)
            o.addProperty("offsetY", offsetY)
        }
        return o
    }

    override fun fromJson(json: JsonElement?) {
        clear()
        if (json == null || !json.isJsonObject) {
            return
        }
        val o = json.asJsonObject
        try {
            if (o.has("moved") && o.get("moved").asBoolean) {
                anchorX = clamp01(o.get("anchorX").asFloat)
                anchorY = clamp01(o.get("anchorY").asFloat)
                offsetX = o.get("offsetX").asFloat
                offsetY = o.get("offsetY").asFloat
                moved = true
            }
        } catch (e: RuntimeException) {
            moved = false
        }
    }

    private fun clear() {
        moved = false
        anchorX = 0f
        anchorY = 0f
        offsetX = 0f
        offsetY = 0f
    }

    private fun inside(v: Float, screen: Float, size: Float): Float = if (size < screen) max(0f, min(screen - size, v)) else v

    private fun anchor(center: Float): Float = if (center < 1f / 3f) 0f else if (center > 2f / 3f) 1f else 0.5f

    private fun clamp01(v: Float): Float = max(0f, min(1f, v))
}
