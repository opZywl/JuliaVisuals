/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.particles

import java.util.Collections
import net.minecraft.client.entity.EntityPlayerSP
import net.minecraft.client.network.NetHandlerPlayClient
import net.minecraft.client.particle.EffectRenderer
import net.minecraft.client.particle.EntityParticleEmitter
import net.minecraft.client.renderer.RenderGlobal
import net.minecraft.client.renderer.WorldRenderer
import xyz.zywl.visuals.hook.Hooks

object HookStatus {
    const val SPAWN_HEAD = "spawnHead"
    const val SPAWN_TAIL = "spawnTail"
    const val EMIT_HEAD = "emitHead"
    const val EMITTER_SPAWN = "emitterSpawn"
    const val DRAW_PARTICLE = "drawParticle"
    const val DRAW_START = "drawStart"
    const val DRAW_END = "drawEnd"
    const val BYPASS_SETTING = "bypassSetting"
    const val CRIT_PREDICTION = "critPrediction"
    const val SHARP_PREDICTION = "sharpPrediction"
    const val CRIT_PACKET = "critPacket"
    private val SEEN = Collections.synchronizedSet(HashSet<String?>())
    private var installed: Set<String?>? = null
    private var pluginLoaded = false
    private var tagged = false
    private var looked = false

    private fun lookUp() {
        if (looked) return
        looked = true
        val targets = arrayOf(
            EffectRenderer::class.java, EntityParticleEmitter::class.java, RenderGlobal::class.java,
            EntityPlayerSP::class.java, NetHandlerPlayClient::class.java, WorldRenderer::class.java,
        )
        tagged = targets.isNotEmpty()
        pluginLoaded = true
        installed = Hooks.INSTALLED
    }

    @JvmStatic
    fun mixinActive(): Boolean {
        lookUp()
        return tagged
    }

    @JvmStatic
    fun has(hook: String?): Boolean {
        lookUp()
        if (!tagged) return false
        if (SEEN.contains(hook)) return true
        val current = installed
        return current == null || !pluginLoaded || current.contains(hook)
    }

    @JvmStatic
    fun seen(hook: String?) {
        if (!SEEN.contains(hook)) SEEN.add(hook)
    }

    @JvmStatic
    fun describe(): String {
        lookUp()
        val sb = StringBuilder()
        sb.append(if (tagged) "mixins on" else "MIXINS OFF")
            .append(if (pluginLoaded) ", plugin" else ", no plugin").append(": ")
        val all = arrayOf(
            SPAWN_HEAD, SPAWN_TAIL, EMIT_HEAD, EMITTER_SPAWN, DRAW_PARTICLE, DRAW_START, DRAW_END,
            BYPASS_SETTING, CRIT_PREDICTION, SHARP_PREDICTION, CRIT_PACKET,
        )
        for (h in all) sb.append(h).append(if (has(h)) "+" else "-").append(' ')
        return sb.toString().trim { it <= ' ' }
    }
}
