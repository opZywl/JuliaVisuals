/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.fx

import net.minecraft.world.World
import xyz.zywl.visuals.core.Core
import xyz.zywl.visuals.render.RenderState
import xyz.zywl.visuals.render.Vfx
import kotlin.math.max

class EffectEngine<T : EffectInstance>(private val name: String) {
    private val live = ArrayList<T>()
    private val reported = HashSet<String>()
    private var maxTotal = 32
    private var maxPerEntity = 3

    fun setLimits(maxTotal: Int, maxPerEntity: Int) {
        this.maxTotal = max(1, maxTotal)
        this.maxPerEntity = max(1, maxPerEntity)
    }

    fun countFor(entityId: Int): Int {
        var n = 0
        var i = 0
        while (i < live.size) {
            if (live[i].entityId == entityId) {
                n++
            }
            i++
        }
        return n
    }

    fun isRunning(entityId: Int, lifecycle: Lifecycle): Boolean {
        var i = 0
        while (i < live.size) {
            val fx = live[i]
            if (fx.entityId == entityId && fx.lifecycle == lifecycle) {
                return true
            }
            i++
        }
        return false
    }

    fun hasRoom(entityId: Int): Boolean = live.size < maxTotal && (entityId < 0 || countFor(entityId) < maxPerEntity)

    fun add(fx: T): Boolean {
        if (!hasRoom(fx.entityId) || !guard(fx, "start") { fx.start() }) {
            return false
        }
        live.add(fx)
        return true
    }

    fun update(dt: Float, partialTicks: Float, world: World?) {
        for (i in live.size - 1 downTo 0) {
            val fx = live[i]
            fx.anchor.update(partialTicks, world)
            fx.update(dt)
            if (fx.isFinished()) {
                live.removeAt(i)
                guard(fx, "finish") { fx.finished() }
            }
        }
    }

    fun render(f: FxFrame) {
        var i = 0
        while (i < live.size) {
            val fx = live[i]
            if (!guard(fx, "render") { fx.render(f) }) {
                fx.age = fx.life
            }
            Vfx.flush()
            RenderState.decal(false)
            RenderState.additive()
            i++
        }
    }

    private inline fun guard(fx: EffectInstance, what: String, action: () -> Unit): Boolean {
        try {
            action()
            return true
        } catch (e: LinkageError) {
            report(fx, what, e)
        } catch (e: RuntimeException) {
            report(fx, what, e)
        }
        return false
    }

    private fun report(fx: EffectInstance, what: String, e: Throwable) {
        if (reported.add(fx.javaClass.name + ':' + what + ':' + e.javaClass.name)) {
            Core.LOG.error("{} effect {} failed during {} (further identical errors are not logged)", name, fx.javaClass.simpleName, what, e)
        }
    }

    fun list(): MutableList<T> = live

    fun size(): Int = live.size

    fun isEmpty(): Boolean = live.isEmpty()

    fun clear() {
        live.clear()
    }
}
