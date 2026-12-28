/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.hook

import java.lang.reflect.Field
import java.util.Collections
import net.minecraft.client.Minecraft
import net.minecraft.entity.Entity
import net.minecraft.entity.player.EntityPlayer
import net.minecraft.profiler.Profiler
import net.minecraft.util.IChatComponent
import net.minecraft.world.World
import xyz.zywl.visuals.core.Core

object Install {
    internal val PROFILER_HOOKS = arrayOf("beforeHand", "beforeHud", "lightmapStart", "lightmapEnd")
    private val PROFILER: Field? = Hooks.field(Minecraft::class.java, "mcProfiler", "field_71424_I")
    private val WORLD_PROFILER: Field? = Hooks.field(World::class.java, "theProfiler", "field_72984_F")
    private val FAILED: MutableSet<String> = Collections.synchronizedSet(HashSet())
    private var installed = false
    private var pending = false

    @JvmStatic
    fun installed(): Boolean = installed

    @JvmStatic
    @Synchronized
    fun install() {
        if (installed) {
            return
        }
        val mc = Minecraft.getMinecraft()
        if (mc.ingameGUI == null || mc.renderManager == null || mc.effectRenderer == null || mc.mouseHelper == null || mc.itemRenderer == null) {
            pending = true
            return
        }
        pending = false
        installed = true
        Bridge.setActive(true)
        InputHooks.reset()
        step("resources") { ResourceHooks.install() }
        step("profiler") {
            val f = Swap.upgrade(Minecraft.getMinecraft().mcProfiler, Profiler::class.java, FvProfiler::class.java)
            if (f == null || PROFILER == null) {
                Core.LOG.warn("Hooks: the profiler could not be swapped; the frame hooks (sky, fog, weather, HUD order, hand) stay off")
            } else {
                Swap.set(PROFILER, Minecraft.getMinecraft(), f)
                syncWorldProfiler()
                Hooks.on(*PROFILER_HOOKS)
            }
        }
        step("world") {
            WorldHooks.sync(true)
            ParticleSwaps.syncWorld(true)
        }
        step("HUD") { HudHooks.install() }
        step("particles") { ParticleSwaps.install() }
        step("rendering") { RenderSwaps.install() }
        step("camera") { CameraHooks.install() }
        step("skins") { SkinSwap.install() }
        Core.LOG.info("Hooks in: {}", Hooks.INSTALLED)
    }

    @JvmStatic
    @Synchronized
    fun uninstall() {
        pending = false
        if (!installed) {
            return
        }
        installed = false
        Bridge.setActive(false)
        if (!Host.forge()) {
            step("host") { HostHooks.uninstall() }
        }
        step("skins") { SkinSwap.uninstall() }
        step("camera") { CameraHooks.uninstall() }
        step("rendering") { RenderSwaps.uninstall() }
        step("particles") { ParticleSwaps.uninstall() }
        step("HUD") { HudHooks.uninstall() }
        step("world") {
            WorldHooks.restoreWeather()
            WorldHooks.restoreTemperature()
            WorldHooks.sync(false)
        }
        step("profiler") {
            val mc = Minecraft.getMinecraft()
            if (Swap.ours(mc.mcProfiler, FvProfiler::class.java) && PROFILER != null) {
                Swap.set(PROFILER, mc, Swap.downgrade(mc.mcProfiler, Profiler::class.java))
                syncWorldProfiler()
            }
            Hooks.off(*PROFILER_HOOKS)
        }
        step("resources") { ResourceHooks.uninstall() }
        Hooks.INSTALLED.clear()
    }

    private inline fun step(what: String, block: () -> Unit) {
        try {
            block()
        } catch (t: Throwable) {
            Core.LOG.error("Hooks: the {} step failed", what, t)
        }
    }

    private fun syncWorldProfiler() {
        val mc = Minecraft.getMinecraft()
        val world = mc.theWorld
        if (WORLD_PROFILER != null && world != null && world.theProfiler !== mc.mcProfiler) {
            Swap.set(WORLD_PROFILER, world, mc.mcProfiler)
        }
    }

    internal fun sync() {
        if (!installed) {
            return
        }
        syncWorldProfiler()
        RenderSwaps.syncWorldItems()
        WorldHooks.sync(true)
        ParticleSwaps.syncWorld(true)
        SkinSwap.sync()
        InputHooks.checkScreen()
        HudHooks.syncScreen()
        if (!Host.forge()) {
            HostHooks.sync()
        }
    }

    @JvmStatic
    fun onTick() {
        try {
            if (pending) {
                install()
            }
            if (!installed) {
                return
            }
            ParticleSwaps.tickEnd()
            sync()
            if (Bridge.active()) {
                Bridge.events()?.onClientTick()
            }
        } catch (t: Throwable) {
            fail("client tick", t)
        }
    }

    @JvmStatic
    fun onMouse(button: Int, down: Boolean, wheel: Int): Boolean {
        if (!installed || !Bridge.active()) {
            return false
        }
        return try {
            InputHooks.mouseEvent(button, down, wheel)
        } catch (t: Throwable) {
            fail("mouse", t)
            false
        }
    }

    @JvmStatic
    fun onKey() {
        if (!installed) {
            return
        }
        try {
            InputHooks.keyInput()
        } catch (t: Throwable) {
            fail("key input", t)
        }
    }

    @JvmStatic
    fun onAttack(attacker: EntityPlayer?, target: Entity?) {
        if (!installed || attacker !== Minecraft.getMinecraft().thePlayer) {
            return
        }
        try {
            ParticleSwaps.attack()
            if (Bridge.active()) {
                Bridge.events()?.onAttack(attacker, target)
            }
        } catch (t: Throwable) {
            fail("attack", t)
        }
    }

    @JvmStatic
    fun onChat(message: IChatComponent?, type: Byte) {
        if (!installed || !Bridge.active()) {
            return
        }
        try {
            Bridge.events()?.onChat(message, type)
        } catch (t: Throwable) {
            fail("chat", t)
        }
    }

    private fun fail(what: String, t: Throwable) {
        GlRecovery.afterFailure()
        if (FAILED.add(what + ':' + t.javaClass.name)) {
            Core.LOG.error("Hooks: the {} hook threw; further identical errors are not logged", what, t)
        }
    }
}
