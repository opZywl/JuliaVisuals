/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.particles

import java.util.function.Function
import java.util.function.IntSupplier

/** Resolves configured local images into immutable render-frame choices. */
internal class ParticleImageSets(
    private val libraryVersion: IntSupplier,
    private val findImage: Function<String?, ImageLibrary.Entry?>,
) {
    constructor(library: ImageLibrary) : this(library::version, library::find)

    private val sets = Array(3) { ParticleRenderer.ImageSet.EMPTY }
    private val selectionKeys = IntArray(3) { -1 }
    private val libraryVersions = IntArray(3) { -1 }
    private val scales = FloatArray(3)

    fun resolve(kind: Int, assignment: ImageAssignmentSetting, scale: Float): ParticleRenderer.ImageSet {
        val key = assignment.version() * 31 + assignment.getMode().ordinal
        return cached(kind, key, scale) ?: rebuild(kind, key, scale, assignment.active())
    }

    fun cached(kind: Int, key: Int, scale: Float): ParticleRenderer.ImageSet? =
        if (selectionKeys[kind] == key && libraryVersions[kind] == libraryVersion.asInt && scales[kind] == scale)
            sets[kind]
        else
            null

    fun rebuild(kind: Int, key: Int, scale: Float, names: List<String?>): ParticleRenderer.ImageSet {
        val textures = IntArray(names.size)
        val averages = IntArray(names.size)
        for (i in names.indices) {
            val entry = findImage.apply(names[i])
            val texture = readyTexture(entry)
            textures[i] = texture
            averages[i] = if (entry != null && texture > 0) entry.average else -1
        }
        val set = if (names.isEmpty()) ParticleRenderer.ImageSet.EMPTY
                  else ParticleRenderer.ImageSet(textures, averages, scale)
        sets[kind] = set
        selectionKeys[kind] = key
        libraryVersions[kind] = libraryVersion.asInt
        scales[kind] = scale
        return set
    }

    companion object {
        @JvmStatic fun readyTexture(entry: ImageLibrary.Entry?): Int =
            if (entry != null && entry.state == ImageLibrary.State.READY && entry.texture > 0) entry.texture else -1
    }
}
