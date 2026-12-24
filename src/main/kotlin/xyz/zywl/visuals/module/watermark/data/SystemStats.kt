/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.watermark.data

import com.sun.management.OperatingSystemMXBean
import java.lang.management.ManagementFactory

class SystemStats {
    @Volatile
    private var cpuSystem = -1.0f

    @Volatile
    private var cpuProcess = -1.0f

    @Volatile
    private var gpu = -1.0f

    @Volatile
    private var gpuNote = "GPU usage is not read in this offline build"

    @Volatile
    private var cpuNote = "Measuring…"

    @Volatile
    private var cpuWanted = false

    @Volatile
    private var gpuWanted = false

    @Volatile
    private var wantedUntil = 0L

    private var cpuThread: Thread? = null

    fun cpuSystem(): Float = cpuSystem

    fun cpuProcess(): Float = cpuProcess

    fun cpuNote(): String = cpuNote

    fun gpu(): Float = gpu

    fun gpuNote(): String = gpuNote

    @Synchronized
    fun want(cpu: Boolean, gpuToo: Boolean) {
        if (cpu || gpuToo) {
            wantedUntil = System.currentTimeMillis() + 2000L
        }
        cpuWanted = cpu
        gpuWanted = gpuToo
        val thread = cpuThread
        if (cpu && (thread == null || !thread.isAlive)) {
            cpuThread = daemon({ cpuLoop() }, "Julia CPU")
        }
    }

    @Synchronized
    fun stop() {
        cpuWanted = false
        gpuWanted = false
        wantedUntil = 0L
        cpuThread?.interrupt()
    }

    private fun stillWanted(gpuSide: Boolean): Boolean = (if (gpuSide) gpuWanted else cpuWanted) && System.currentTimeMillis() < wantedUntil

    private fun cpuLoop() {
        val os = try {
            ManagementFactory.getOperatingSystemMXBean() as OperatingSystemMXBean
        } catch (t: Throwable) {
            cpuNote = "CPU load is not available on this Java"
            return
        }
        cpuNote = "Whole system, or Minecraft only (see its options)"
        while (stillWanted(false)) {
            try {
                val system = os.systemCpuLoad
                val process = os.processCpuLoad
                cpuSystem = if (system < 0.0) -1.0f else (system * 100.0).toFloat()
                cpuProcess = if (process < 0.0) -1.0f else (process * 100.0).toFloat()
                Thread.sleep(1000L)
            } catch (e: InterruptedException) {
                return
            } catch (t: Throwable) {
                cpuNote = "CPU load is not available on this Java"
                cpuProcess = -1.0f
                cpuSystem = -1.0f
                return
            }
        }
    }

    private companion object {
        fun daemon(task: Runnable, name: String): Thread {
            val thread = Thread(task, name)
            thread.isDaemon = true
            thread.priority = Thread.MIN_PRIORITY
            thread.start()
            return thread
        }
    }
}
