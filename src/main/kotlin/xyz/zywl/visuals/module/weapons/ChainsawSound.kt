/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.weapons

import kotlin.math.max
import kotlin.math.min
import net.minecraft.client.Minecraft
import net.minecraft.client.audio.ISound
import net.minecraft.client.audio.MovingSound
import net.minecraft.client.entity.EntityPlayerSP
import net.minecraft.client.multiplayer.WorldClient
import net.minecraft.entity.player.EntityPlayer
import net.minecraft.util.ResourceLocation
import xyz.zywl.visuals.asset.AssetSounds
import xyz.zywl.visuals.core.Core
import xyz.zywl.visuals.sound.ModSounds

internal class ChainsawSound(private val module: WeaponsModule) {
    private var ticks = 0
    private var world: WorldClient? = null
    private val others = HashMap<EntityPlayer, Voice>()
    private val otherThrottle = HashMap<EntityPlayer, FloatArray>()
    private val localAudio = OwnChainsawAudio(
        object : OwnChainsawAudio.Sink<Voice> {
            override fun keep(previous: Voice?, cue: OwnChainsawAudio.Cue, volume: Float, pitch: Float): Voice? {
                if (volume <= SILENCE) {
                    previous?.end()
                    return null
                }
                return sustain(previous, localSound(cue), null, volume, pitch)
            }

            override fun start(cue: OwnChainsawAudio.Cue, volume: Float, pitch: Float): Voice {
                val voice = Voice(localSound(cue), false, null, volume, pitch, ticks)
                play(voice, pitch, volume)
                return voice
            }

            override fun end(voice: Voice) {
                voice.end()
            }

            override fun isPlaying(voice: Voice): Boolean = audible(voice)
        },
    )

    fun tick(mc: Minecraft) {
        ticks++
        val player = mc.thePlayer
        if (mc.theWorld !== world) {
            world = mc.theWorld
            stopAll()
        }
        if (player == null || mc.theWorld == null || !module.isEnabled || player.isDead || player.health <= 0.0f) {
            stopAll()
            return
        }
        if (localAudio.demoPlaying()) {
            localAudio.update(localAudio.stepPreview(), localAudio.previewVolume(), true, ticks)
        } else {
            val hand = engineHand()
            val s = hand?.def?.let { module.settingsOf(it) }
            localAudio.update(hand?.engine, volume(s), s?.soundIdle?.get() == true, ticks)
        }
        tickOthers(mc, player)
    }

    private fun engineHand(): ViewModels.Hand? = module.activeHand()?.takeIf { it.def?.engine == true }

    private fun sustain(previous: Voice?, location: ResourceLocation, at: EntityPlayer?, volume: Float, pitch: Float): Voice {
        var voice = previous
        if (voice == null || voice.isDonePlaying || ticks - voice.started > START_GRACE_TICKS && !audible(voice)) {
            voice?.end()
            voice = Voice(location, true, at, volume, pitch, ticks)
            play(voice, pitch, volume)
        }
        voice.targetVolume = volume
        voice.targetPitch = pitch
        return voice
    }

    fun pull() {
        val def = engineHand()?.def ?: return
        val vol = volume(module.settingsOf(def))
        if (vol > 0.0f) {
            localAudio.oneShot(OwnChainsawAudio.Cue.PULL, vol, 1.0f, PULL_TICKS, ticks)
        }
    }

    fun bite() {
        val hand = engineHand()
        val def = hand?.def
        if (def == null || !hand.engine.running) {
            return
        }
        val s = module.settingsOf(def)
        val vol = volume(s)
        if (vol > 0.0f && s.soundBite?.get() == true) {
            localAudio.oneShot(OwnChainsawAudio.Cue.BITE, vol, 0.97f + Math.random().toFloat() * 0.06f, BITE_TICKS, ticks)
        }
    }

    fun preview(s: WeaponSettings) {
        val sounds = ModSounds.settings()
        val volume = s.soundVolume
        if (sounds == null || sounds.mute.get() || volume == null) {
            return
        }
        localAudio.startPreview(volume.getFloat(), sounds.volume.getFloat())
    }

    fun playingForTest(): Int = localAudio.playingCount()

    private fun tickOthers(mc: Minecraft, me: EntityPlayerSP) {
        val s = module.library.get("chainsaw")?.let { module.settingsOf(it) }
        val vol = if (s?.soundOthers?.get() == true && module.otherPlayers.get()) volume(s) else 0.0f
        val near = if (vol > 0.0f) nearest(mc, me) else emptyList()
        others.entries.removeIf { (player, voice) ->
            val gone = player !in near
            if (gone) {
                voice.end()
                otherThrottle.remove(player)
            }
            gone
        }
        for (p in near) {
            val throttle = otherThrottle.getOrPut(p) { FloatArray(1) }
            throttle[0] = if (p.isSwingInProgress) 1.0f else max(0.0f, throttle[0] - THROTTLE_FALL)
            val volume = min(1.0f, vol * (0.75f + 0.25f * throttle[0]))
            val pitch = 0.95f + 0.6f * throttle[0]
            others[p] = sustain(others[p], OTHERS, p, volume, pitch)
        }
    }

    private fun nearest(mc: Minecraft, me: EntityPlayerSP): List<EntityPlayer> =
        mc.theWorld.playerEntities
            .filter { it !== me && !it.isDead && !(it.getDistanceToEntity(me) > OTHERS_RANGE) && module.thirdPerson().weaponOf(it)?.engine == true }
            .sortedBy { it.getDistanceSqToEntity(me) }
            .take(MAX_OTHERS)

    fun stopAll() {
        localAudio.stopSounds()
        for (voice in others.values) {
            voice.end()
        }
        others.clear()
        otherThrottle.clear()
        localAudio.clearPlaybackState()
    }

    private class Voice(
        location: ResourceLocation,
        loop: Boolean,
        private val at: EntityPlayer?,
        volume: Float,
        pitch: Float,
        val started: Int,
    ) : MovingSound(location) {
        var targetVolume = volume
        var targetPitch = pitch
        private var stop = false

        init {
            repeat = loop
            repeatDelay = 0
            attenuationType = if (at == null) ISound.AttenuationType.NONE else ISound.AttenuationType.LINEAR
            this.volume = max(0.001f, volume)
            this.pitch = pitch
            place()
        }

        private fun place() {
            val p = at ?: Minecraft.getMinecraft().thePlayer ?: return
            xPosF = p.posX.toFloat()
            yPosF = (p.posY + (if (at != null) p.height * 0.6 else p.getEyeHeight().toDouble())).toFloat()
            zPosF = p.posZ.toFloat()
        }

        fun end() {
            stop = true
            try {
                Minecraft.getMinecraft().soundHandler.stopSound(this)
            } catch (e: RuntimeException) {
                Core.LOG.debug("Could not stop {}", soundLocation, e)
            }
        }

        override fun update() {
            if (stop || at != null && (at.isDead || at.worldObj !== Minecraft.getMinecraft().theWorld)) {
                donePlaying = true
                return
            }
            volume = max(5.0E-4f, min(1.0f, targetVolume))
            pitch = max(0.5f, min(2.0f, targetPitch))
            place()
        }
    }

    private companion object {
        val IDLE = AssetSounds.event("chainsaw_idle")
        val FULL = AssetSounds.event("chainsaw_full")
        val START = AssetSounds.event("chainsaw_start")
        val PULL = AssetSounds.event("chainsaw_pull")
        val STOP = AssetSounds.event("chainsaw_stop")
        val BITE = AssetSounds.event("chainsaw_bite")
        val OTHERS = AssetSounds.event("chainsaw_others")
        const val SILENCE = 0.002f
        const val START_GRACE_TICKS = 10
        const val PULL_TICKS = 30
        const val BITE_TICKS = 7
        const val MAX_OTHERS = 3
        const val OTHERS_RANGE = 16.0f
        const val THROTTLE_FALL = 0.05f / 0.6f

        fun localSound(cue: OwnChainsawAudio.Cue): ResourceLocation = when (cue) {
            OwnChainsawAudio.Cue.IDLE -> IDLE
            OwnChainsawAudio.Cue.FULL -> FULL
            OwnChainsawAudio.Cue.START -> START
            OwnChainsawAudio.Cue.PULL -> PULL
            OwnChainsawAudio.Cue.STOP -> STOP
            OwnChainsawAudio.Cue.BITE -> BITE
        }

        fun volume(s: WeaponSettings?): Float {
            val sounds = ModSounds.settings()
            if (s?.sound?.get() != true || sounds == null || sounds.mute.get()) {
                return 0.0f
            }
            return s.soundVolume!!.getFloat() / 100.0f * sounds.volume.getFloat() / 100.0f
        }

        fun audible(voice: Voice): Boolean = Minecraft.getMinecraft().soundHandler.isSoundPlaying(voice)

        fun play(voice: Voice, pitch: Float, volume: Float) {
            ModSounds.noteForTest(voice.soundLocation.resourcePath, pitch, volume)
            if (!AssetSounds.ensure()) {
                return
            }
            try {
                Minecraft.getMinecraft().soundHandler.playSound(voice)
            } catch (e: RuntimeException) {
                Core.LOG.debug("Could not play {}", voice.soundLocation, e)
            }
        }
    }
}
