/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.weapons

import java.util.concurrent.CopyOnWriteArrayList
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiIngameMenu
import net.minecraft.client.gui.GuiScreen
import org.lwjgl.input.Keyboard
import org.lwjgl.input.Mouse
import xyz.zywl.visuals.core.ClientClock
import xyz.zywl.visuals.core.Core
import xyz.zywl.visuals.sound.ModSounds
import xyz.zywl.visuals.sound.Sfx

internal class WeaponWheel(
    private val s: WheelSettings,
    @JvmField val content: WheelContent,
) {
    @JvmField val renderer: WheelRenderer
    @JvmField var state = State.CLOSED
    @JvmField var inMenu = false
    @JvmField var selected = -1
    @JvmField var page = 0
    @JvmField var selX = 0.0f
    @JvmField var selY = 0.0f
    @JvmField var openedAt = 0L
    @JvmField var closedAt = 0L
    @JvmField var picked = -1
    private var pressedAt = 0L
    private var keyWasDown = false
    private var lastHurtTime = 0
    private var escUsed = false
    private var usedAtMs = -4611686018427387904L
    @JvmField var testKey: Boolean? = null

    init {
        renderer = WheelRenderer(this, s, content)
        ALL.add(this)
    }

    fun size(): Int = Math.min(48, content.size())

    fun perPage(): Int {
        val own = content.perPage()
        return Math.max(2, Math.min(12, if (own > 0) own else Math.round(s.perPage.get()).toInt()))
    }

    fun pages(): Int {
        val n = size()
        return Math.max(1, (n + perPage() - 1) / perPage())
    }

    fun pageStart(p: Int): Int = Math.max(0, p) * perPage()

    fun pageCount(p: Int): Int = Math.max(0, Math.min(perPage(), size() - pageStart(p)))

    private fun usable(mc: Minecraft): Boolean {
        val p = mc.thePlayer
        return content.usable() && WeaponHooks.hooksIn() && mc.theWorld != null && p != null && mc.currentScreen == null &&
            !p.isDead && p.health > 0.0f && (mc.playerController == null || !mc.playerController.isSpectator)
    }

    fun frame() {
        val mc = Minecraft.getMinecraft()
        val now = ClientClock.nanos()
        val real = System.nanoTime()
        if (state == State.CLOSING && now - closedAt > 150_000_000L) {
            state = State.CLOSED
            picked = -1
            renderer.closed()
        }
        if (inMenu) return

        val usable = usable(mc)
        val kb = content.key()
        val down = testKey ?: (kb != null && keyDown(kb.keyCode))
        val pressed = down && !keyWasDown
        keyWasDown = down
        if (!usable) {
            if (state == State.OPEN) {
                cancel(false)
            } else if (state == State.PENDING) {
                state = State.CLOSED
            }
            return
        }
        val hold = s.mode.get() == WeaponOptions.WheelMode.HOLD
        if (pressed) {
            usedAtMs = System.currentTimeMillis()
            content.pressed()
        }
        when (state) {
            State.CLOSED, State.CLOSING -> {
                if (pressed) {
                    if (hold && s.quickSwap.get()) {
                        state = State.PENDING
                        pressedAt = real
                    } else {
                        open()
                    }
                }
            }
            State.PENDING -> {
                if (!down) {
                    state = State.CLOSED
                    if (content.swapBack()) ModSounds.gui(Sfx.SELECT)
                } else if (real - pressedAt >= TAP_NANOS) {
                    open()
                }
            }
            State.OPEN -> {
                val commit = if (hold) !down else pressed
                if (commit) pickOrCancel()
            }
        }
    }

    fun tick() {
        val hurt = Minecraft.getMinecraft().thePlayer?.hurtTime ?: 0
        if (state == State.OPEN && !inMenu && s.closeOnDamage.get() && hurt > lastHurtTime) {
            cancel(true)
        }
        lastHurtTime = hurt
    }

    fun open() {
        for (wheel in ALL) {
            if (wheel === this || (wheel.state != State.OPEN && wheel.state != State.PENDING)) continue
            wheel.cancel(false)
        }
        state = State.OPEN
        openedAt = ClientClock.nanos()
        picked = -1
        selected = Math.min(content.current(), size() - 1)
        page = if (selected >= 0) selected / perPage() else 0
        if (selected >= 0) {
            pointAt(selected)
        } else {
            selY = 0.0f
            selX = 0.0f
        }
        renderer.opened()
        ModSounds.gui(Sfx.GUI_OPEN)
    }

    fun openInMenu() {
        inMenu = true
        usedAtMs = System.currentTimeMillis()
        content.pressed()
        open()
    }

    fun recentlyUsed(): Boolean = System.currentTimeMillis() - usedAtMs < KEEP_LOADED_MS

    fun pickOrCancel() {
        if (state != State.OPEN) return
        if (selected < 0 || selected >= size()) {
            cancel(true)
            return
        }
        val changed = content.apply(selected)
        picked = selected
        state = State.CLOSING
        closedAt = ClientClock.nanos()
        ModSounds.gui(if (changed) Sfx.SELECT else Sfx.GUI_CLOSE)
    }

    fun cancel(sound: Boolean) {
        if (state != State.OPEN && state != State.PENDING) return
        val wasOpen = state == State.OPEN
        state = if (wasOpen) State.CLOSING else State.CLOSED
        closedAt = ClientClock.nanos()
        picked = -1
        if (sound && wasOpen) {
            ModSounds.gui(Sfx.GUI_CLOSE)
        }
    }

    fun closeInMenu() {
        if (state == State.OPEN) cancel(false)
        inMenu = false
        state = State.CLOSED
        picked = -1
        renderer.closed()
    }

    fun isOpen(): Boolean = state == State.OPEN

    fun showing(): Boolean = state == State.OPEN || state == State.CLOSING

    private fun pointAt(index: Int) {
        val p = index / perPage()
        val n = pageCount(p)
        if (n <= 0) return
        val a = (index - pageStart(p)).toDouble() * (Math.PI * 2 / n.toDouble())
        selX = Math.sin(a).toFloat() * 0.72f
        selY = (-Math.cos(a)).toFloat() * 0.72f
    }

    private fun selectFromSelector() {
        val len = Math.sqrt((selX * selX + selY * selY).toDouble()).toFloat()
        val was = selected
        val n = pageCount(page)
        if (len < DEAD_ZONE || n <= 0) {
            selected = -1
        } else {
            var a = Math.atan2(selX.toDouble(), (-selY).toDouble())
            if (a < 0.0) a += Math.PI * 2
            val step = Math.PI * 2 / n.toDouble()
            var i = Math.floor((a + step / 2.0) / step).toInt() % n
            val start = pageStart(page)
            if (was >= start && was < start + n && was != start + i) {
                val center = (was - start).toDouble() * step
                val d = Math.abs(((a - center) % (Math.PI * 2) + Math.PI * 3) % (Math.PI * 2) - Math.PI)
                if (d < step / 2.0 + Math.toRadians(3.0)) {
                    i = was - start
                }
            }
            selected = start + i
        }
        if (selected != was) tickSound()
    }

    private fun tickSound() {
        val n = Math.max(1, size())
        ModSounds.sliderTick(if (selected < 0) 0.0 else selected.toDouble() / n.toDouble())
        content.lit(selected)
    }

    fun turn(yaw: Float, pitch: Float): Boolean {
        if (state != State.OPEN || inMenu || !s.freezeCamera.get()) return false
        val mc = Minecraft.getMinecraft()
        val invert = if (mc.gameSettings.invertMouse) -1.0f else 1.0f
        moveSelector(yaw * SELECTOR_PER_TURN, -pitch * invert * SELECTOR_PER_TURN)
        return true
    }

    fun moveSelector(dx: Float, dy: Float) {
        selX += dx
        selY += dy
        val len = Math.sqrt((selX * selX + selY * selY).toDouble()).toFloat()
        if (len > 1.0f) {
            selX /= len
            selY /= len
        }
        selectFromSelector()
    }

    fun pointSelector(x: Float, y: Float) {
        val len = Math.sqrt((x * x + y * y).toDouble()).toFloat()
        val px = if (len > 1.0f) x / len else x
        val py = if (len > 1.0f) y / len else y
        if (px != selX || py != selY) {
            selX = px
            selY = py
            selectFromSelector()
        }
    }

    fun scroll(dir: Int) {
        val n = size()
        if (n == 0) return
        val next = if (selected < 0) {
            if (dir > 0) pageStart(page) else pageStart(page) + Math.max(0, pageCount(page) - 1)
        } else {
            ((selected + dir) % n + n) % n
        }
        selected = next
        val p = next / perPage()
        if (p != page) {
            renderer.pageTurn(page, p, dir)
            page = p
        }
        pointAt(next)
        tickSound()
    }

    fun mouse(button: Int, down: Boolean, wheel: Int): Boolean {
        if (state != State.OPEN || inMenu) return false
        if (wheel != 0) {
            scroll(if (wheel < 0) 1 else -1)
            return true
        }
        if (button < 0 || !down) return false
        if (button == 0) {
            pickOrCancel()
        } else if (button == 1) {
            cancel(true)
        }
        return true
    }

    fun keyInput() {
        if (escUsed) {
            escUsed = false
            Minecraft.getMinecraft().soundHandler.resumeSounds()
        }
        if (state != State.OPEN || inMenu) return
        for (kb in Minecraft.getMinecraft().gameSettings.keyBindsHotbar) {
            while (kb.isPressed) {
                // Consume conflicting input while the wheel owns focus.
            }
        }
    }

    fun screenOpening(screen: GuiScreen?): Boolean {
        if (state == State.PENDING) {
            state = State.CLOSED
            return false
        }
        if (state != State.OPEN || inMenu || screen == null) return false
        val esc = screen is GuiIngameMenu || (Keyboard.getEventKey() == 1 && Keyboard.getEventKeyState())
        cancel(true)
        if (esc) {
            escUsed = true
            return true
        }
        return false
    }

    fun describe(): String = state.toString() + (if (inMenu) " (menu)" else "") + ", lit " + selected + ", page " + page + "/" + pages()

    enum class State { CLOSED, PENDING, OPEN, CLOSING }

    companion object {
        @JvmField val ALL: MutableList<WeaponWheel> = CopyOnWriteArrayList()
        const val TAP_NANOS = 200_000_000L
        const val DEAD_ZONE = 0.34f
        private const val SELECTOR_PER_TURN = 0.005882353f
        private const val KEEP_LOADED_MS = 300_000L

        private fun keyDown(code: Int): Boolean = try {
            when {
                code == 0 -> false
                code < 0 -> {
                    val button = code + 100
                    button >= 0 && button < 16 && Mouse.isButtonDown(button)
                }
                else -> code < 256 && Keyboard.isKeyDown(code)
            }
        } catch (_: LinkageError) {
            false
        } catch (_: RuntimeException) {
            false
        }

        @JvmStatic
        fun logForTest(line: String?) {
            Core.LOG.info("[Wheel] {}", *arrayOf<Any?>(line))
        }
    }
}
