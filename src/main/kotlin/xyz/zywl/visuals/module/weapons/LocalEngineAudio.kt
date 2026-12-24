/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.weapons

/** Own-player loop gains/pitches, reused each tick. No world or sound-system dependencies. */
internal class LocalEngineAudio {
    @JvmField var idleVolume = 0f
    @JvmField var fullVolume = 0f
    @JvmField var idlePitch = 0f
    @JvmField var fullPitch = 0f

    fun mix(volume: Float, throttle: Float, idleEnabled: Boolean, idleShare: Float, shotPlaying: Boolean) {
        idleVolume = if (idleEnabled) volume * 0.8f * (1f - throttle) * idleShare else 0f
        fullVolume = volume * throttle
        if (shotPlaying) {
            if (idleVolume >= fullVolume) fullVolume = 0f else idleVolume = 0f
        }
        idlePitch = 0.92f + 0.22f * throttle
        fullPitch = 0.86f + 0.16f * throttle
    }

    companion object {
        @JvmStatic
        fun previewVolume(itemPercent: Float, masterPercent: Float): Float =
            itemPercent / 100f * masterPercent / 100f

        /** Advances the menu's own demo engine; false ends this preview after its last update. */
        @JvmStatic
        fun stepPreview(demo: Engine, tick: Int): Boolean {
            if (tick == 22 || tick == 27 || tick == 31) demo.rev()
            if (tick == 58) demo.stop()
            demo.update(0.05f, false)
            return tick <= 64
        }
    }
}
