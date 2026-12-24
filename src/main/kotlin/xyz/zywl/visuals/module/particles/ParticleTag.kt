/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.particles

import java.lang.reflect.Field
import java.util.WeakHashMap
import net.minecraft.client.particle.EntityFX
import xyz.zywl.visuals.hook.Hooks

class ParticleTag private constructor(private val owner: Any?) {
    private var tag = 0
    private var seed = 0
    private var born = 0L

    fun getFvTag(): Int = tag

    fun setFvTag(tag: Int) {
        this.tag = tag
    }

    fun getFvSeed(): Int = seed

    fun setFvSeed(seed: Int) {
        this.seed = seed
    }

    fun getFvBorn(): Long = born

    fun setFvBorn(nanos: Long) {
        born = nanos
    }

    fun getFvAge(): Int = read(AGE, owner)

    fun getFvMaxAge(): Int = read(MAX_AGE, owner)

    companion object {
        const val CRIT = 1
        const val SHARP = 2
        const val KIND_MASK = 3
        const val MINE = 4
        const val REPLACED = 8
        const val HAS_IMAGE = 16
        const val IMAGE_SHIFT = 8
        const val IMAGE_MASK = 65280
        const val SILENT = 32

        private val TAGS: MutableMap<Any?, ParticleTag> = WeakHashMap()
        private val AGE = Hooks.field(EntityFX::class.java, "particleAge", "field_70546_d")
        private val MAX_AGE = Hooks.field(EntityFX::class.java, "particleMaxAge", "field_70547_e")

        @JvmStatic
        fun of(o: Any?): ParticleTag {
            val tag = TAGS[o]
            if (tag != null) {
                return tag
            }
            val created = ParticleTag(o)
            TAGS[o] = created
            return created
        }

        @JvmStatic
        fun tagOf(o: Any?): Int = TAGS[o]?.tag ?: 0

        @JvmStatic
        fun clear() {
            TAGS.clear()
        }

        private fun read(field: Field?, owner: Any?): Int {
            if (field == null || owner !is EntityFX) {
                return 0
            }
            return try {
                field.getInt(owner)
            } catch (_: IllegalAccessException) {
                0
            }
        }
    }
}
