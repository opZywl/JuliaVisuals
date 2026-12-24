/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.fx.pass

import xyz.zywl.visuals.core.Core
import xyz.zywl.visuals.render.Camera
import xyz.zywl.visuals.render.RenderState
import xyz.zywl.visuals.render.Textures
import xyz.zywl.visuals.render.Vfx

object FxPasses {
    private val ITEMS = ArrayList<PassItem>()
    private val CLOCKS = ArrayList<Clock?>()
    private var order = arrayOfNulls<PassItem>(16)
    private var orderClocks = arrayOfNulls<Clock>(16)
    private val CAMERA = Camera()
    private val REPORTED = HashSet<String>()
    private var cameraTaken = false

    @JvmField
    var testSubmitter: Runnable? = null

    @JvmStatic
    fun beginFrame() {
        ITEMS.clear()
        CLOCKS.clear()
        cameraTaken = false
    }

    @JvmStatic
    fun submit(item: PassItem?, clock: Clock?) {
        if (item != null && item.passes() != 0) {
            ITEMS.add(item)
            CLOCKS.add(clock)
        }
    }

    @JvmStatic
    fun size(): Int = ITEMS.size

    @JvmStatic
    fun solid() {
        testSubmitter?.run()
        runPass(FxPass.SOLID)
    }

    @JvmStatic
    fun translucentAndGlow() {
        try {
            runPass(FxPass.TRANSLUCENT)
            runPass(FxPass.GLOW)
        } finally {
            ITEMS.clear()
            CLOCKS.clear()
        }
    }

    @JvmStatic
    fun camera(): Camera {
        if (!cameraTaken) {
            CAMERA.captureWorld()
            cameraTaken = true
        }
        return CAMERA
    }

    private fun runPass(pass: FxPass) {
        val n = gather(pass)
        if (n == 0) {
            return
        }
        Textures.ensureLoaded()
        RenderState.begin()
        try {
            Vfx.setCamera(camera())
            if (pass == FxPass.TRANSLUCENT) {
                sortFarToNear(n)
            }
            state(pass)
            for (i in 0 until n) {
                val item = order[i]!!
                val started = System.nanoTime()
                draw(item, pass)
                between(pass)
                orderClocks[i]?.let { it.nanos += System.nanoTime() - started }
                order[i] = null
                orderClocks[i] = null
            }
        } finally {
            RenderState.end()
        }
    }

    private fun draw(item: PassItem, pass: FxPass) {
        try {
            item.drawPass(pass)
        } catch (e: LinkageError) {
            failed(item, pass, e)
        } catch (e: RuntimeException) {
            failed(item, pass, e)
        }
    }

    private fun failed(item: PassItem, pass: FxPass, failure: Throwable) {
        report(item, pass, failure)
        item.passFailed()
    }

    private fun place(at: Int, item: PassItem, clock: Clock?) {
        if (at == order.size) {
            order = order.copyOf(at * 2)
            orderClocks = orderClocks.copyOf(at * 2)
        }
        order[at] = item
        orderClocks[at] = clock
    }

    private fun gather(pass: FxPass): Int {
        var n = 0
        val bit = pass.bit()
        for (i in ITEMS.indices) {
            val item = ITEMS[i]
            if ((item.passes() and bit) == 0) {
                continue
            }
            place(n, item, CLOCKS[i])
            ++n
        }
        return n
    }

    private fun sortFarToNear(n: Int) {
        for (i in 1 until n) {
            val item = order[i]!!
            val clock = orderClocks[i]
            val d = item.passDistanceSq()
            var k = i
            while (k > 0 && order[k - 1]!!.passDistanceSq() < d) {
                order[k] = order[k - 1]
                orderClocks[k] = orderClocks[k - 1]
                --k
            }
            order[k] = item
            orderClocks[k] = clock
        }
    }

    @JvmStatic
    fun state(pass: FxPass) {
        when (pass) {
            FxPass.SOLID -> RenderState.translucent(true)
            FxPass.TRANSLUCENT -> RenderState.translucent(false)
            FxPass.GLOW -> {
                RenderState.decal(false)
                RenderState.additive()
            }
        }
    }

    private fun between(pass: FxPass) {
        Vfx.flush()
        RenderState.decal(false)
        if (pass == FxPass.GLOW) {
            RenderState.additive()
        } else {
            state(pass)
        }
    }

    @JvmStatic
    fun drawNow(items: List<PassItem>) {
        for (pass in FxPass.values()) {
            var n = 0
            for (item in items) {
                if ((item.passes() and pass.bit()) == 0) {
                    continue
                }
                place(n, item, null)
                ++n
            }
            if (n == 0) {
                continue
            }
            if (pass == FxPass.TRANSLUCENT) {
                sortFarToNear(n)
            }
            state(pass)
            for (i in 0 until n) {
                draw(order[i]!!, pass)
                between(pass)
                order[i] = null
            }
        }
        RenderState.decal(false)
        RenderState.additive()
    }

    private fun report(item: PassItem, pass: FxPass, failure: Throwable) {
        if (REPORTED.add(item.javaClass.name + ':' + pass + ':' + failure.javaClass.name)) {
            Core.LOG.error("Effect {} failed in the {} pass (further identical errors are not logged)", item.javaClass.simpleName, pass, failure)
        }
    }

    class Clock {
        @JvmField
        var nanos = 0L

        fun takeMillis(): Float {
            val ms = nanos.toFloat() / 1000000.0f
            nanos = 0L
            return ms
        }
    }
}
