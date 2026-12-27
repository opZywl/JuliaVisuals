/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.media

import com.sun.jna.Callback
import com.sun.jna.Memory
import com.sun.jna.Pointer
import com.sun.jna.Structure
import com.sun.jna.WString
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

internal class PlayerAudio(private val com: Com, process: Int) : AutoCloseable {
    private val client: Pointer = activate(process)
    private var capture: Pointer? = null
    private val size = Memory(4)
    private val frames = Memory(4)
    private val flags = Memory(4)
    private val data = Memory(8)
    private val samples = ShortArray(16384)

    init {
        try {
            com.check("Initialize", com.call(client, 3, 0, LOOPBACK or CONVERT, BUFFER, 0L, format(), null))
            capture = com.get("GetService", client, 14, CAPTURE_CLIENT)
            com.check("Start", com.call(client, 10))
        } catch (e: ComFailure) {
            close()
            throw e
        }
    }

    fun read(into: Spectrum): Int {
        val source = capture ?: return 0
        var total = 0
        while (total < RATE) {
            com.check("GetNextPacketSize", com.call(source, 5, size))
            if (size.getInt(0) == 0) break
            com.check("GetBuffer", com.call(source, 3, data, frames, flags, null, null))
            val count = frames.getInt(0)
            val from = data.getPointer(0)
            if (flags.getInt(0) and SILENT != 0 || from == null) {
                into.silence(count)
            } else {
                val n = Math.min(count * 2, samples.size)
                from.read(0L, samples, 0, n)
                into.add(samples, n)
            }
            com.check("ReleaseBuffer", com.call(source, 4, count))
            total += count
        }
        return total
    }

    override fun close() {
        com.call(client, 11)
        com.release(capture)
        capture = null
        com.release(client)
    }

    private fun activate(process: Int): Pointer {
        val wrapped = Memory(40)
        wrapped.clear()
        wrapped.setShort(0, BLOB)
        wrapped.setInt(8, 12)
        wrapped.setPointer(16, wrapped.share(24L))
        wrapped.setInt(24, 1)
        wrapped.setInt(28, process)
        val handler = Handler()
        val operation = com.made("ActivateAudioInterfaceAsync", "mmdevapi", "ActivateAudioInterfaceAsync", WString("VAD\\Process_Loopback"), AUDIO_CLIENT, wrapped, handler.self)
        try {
            if (!handler.done.await(3L, TimeUnit.SECONDS)) throw ComFailure("ActivateCompleted", -1)
            val result = Memory(4)
            val made = com.find("GetActivateResult", operation, 3, result)
            com.check("Activate", result.getInt(0))
            return made ?: throw ComFailure("Activate", -1)
        } finally {
            com.release(operation)
            handler.keep()
        }
    }

    interface Query : Callback {
        fun callback(self: Pointer?, id: Pointer?, out: Pointer?): Int
    }

    interface Count : Callback {
        fun callback(self: Pointer?): Int
    }

    interface Done : Callback {
        fun callback(self: Pointer?, operation: Pointer?): Int
    }

    open class Table : Structure() {
        @JvmField var query: Query? = null
        @JvmField var add: Count? = null
        @JvmField var release: Count? = null
        @JvmField var completed: Done? = null

        override fun getFieldOrder(): List<String> = listOf("query", "add", "release", "completed")
    }

    private class Handler {
        val self = Memory(8)
        val done = CountDownLatch(1)
        private val table = Table()

        init {
            table.query = object : Query {
                override fun callback(self: Pointer?, id: Pointer?, out: Pointer?): Int {
                    if (id == null || out == null) return NO_INTERFACE
                    val known = ANSWERS.any { it.getLong(0) == id.getLong(0) && it.getLong(8) == id.getLong(8) }
                    out.setPointer(0, if (known) this@Handler.self else null)
                    return if (known) 0 else NO_INTERFACE
                }
            }
            val one = object : Count {
                override fun callback(self: Pointer?): Int = 1
            }
            table.add = one
            table.release = one
            table.completed = object : Done {
                override fun callback(self: Pointer?, operation: Pointer?): Int {
                    done.countDown()
                    return 0
                }
            }
            table.write()
            self.setPointer(0, table.pointer)
        }

        fun keep() {
            synchronized(KEPT) {
                KEPT.addLast(this)
                while (KEPT.size > 4) KEPT.removeFirst()
            }
        }
    }

    companion object {
        const val RATE = 44100
        private const val LOOPBACK = 0x00020000
        private const val CONVERT = 0x80000000.toInt()
        private const val SILENT = 2
        private const val BUFFER = 2_000_000L
        private const val BLOB: Short = 65
        private const val NO_INTERFACE = -2147467262
        private const val CONTEXT = 23
        private const val QUERY_NAME = 0x1000
        private const val PATH = 1024
        private val AUDIO_CLIENT = Com.id("1CB9AD4C-DBFA-4c32-B178-C2F568A703B2")
        private val CAPTURE_CLIENT = Com.id("C8ADBD64-E71E-48a0-A4DE-185C395CD317")
        private val ENUMERATOR = Com.id("BCDE0395-E52F-467C-8E3D-C4579291692E")
        private val DEVICE_ENUMERATOR = Com.id("A95664D2-9614-4F35-A746-DE8DB63617E6")
        private val SESSION_MANAGER = Com.id("77AA99A0-1BD6-484F-8BC7-2C654C9A9B6F")
        private val SESSION_CONTROL = Com.id("bfb7ff88-7239-4fc9-8fa2-07c950be9c6d")
        private val ANSWERS = arrayOf(
            Com.id("00000000-0000-0000-C000-000000000046"),
            Com.id("94ea2b94-e9cc-49e0-c0ff-ee64ca8f5b90"),
            Com.id("41D949AB-9862-444A-80F6-C261334DA5EB")
        )
        private val KEPT = java.util.ArrayDeque<Handler>()

        private fun format(): Memory {
            val out = Memory(18)
            out.setShort(0, 1)
            out.setShort(2, 2)
            out.setInt(4, RATE)
            out.setInt(8, RATE * 4)
            out.setShort(12, 4)
            out.setShort(14, 16)
            out.setShort(16, 0)
            return out
        }

        fun processOf(com: Com, app: String): Int {
            val devices = com.made("MMDeviceEnumerator", "ole32", "CoCreateInstance", ENUMERATOR, null, CONTEXT, DEVICE_ENUMERATOR)
            try {
                val list = com.get("EnumAudioEndpoints", devices, 3, 0, 1)
                try {
                    var quiet = 0
                    for (i in 0 until com.int(list, 3)) {
                        val device = com.find("Item", list, 4, i) ?: continue
                        val found = try {
                            sessionOn(com, device, app)
                        } catch (e: ComFailure) {
                            0
                        } finally {
                            com.release(device)
                        }
                        if (found > 0) return found
                        if (found < 0) quiet = -found
                    }
                    return quiet
                } finally {
                    com.release(list)
                }
            } finally {
                com.release(devices)
            }
        }

        private fun sessionOn(com: Com, device: Pointer, app: String): Int {
            val manager = com.get("Activate", device, 3, SESSION_MANAGER, CONTEXT, null)
            try {
                val list = com.get("GetSessionEnumerator", manager, 5)
                try {
                    var quiet = 0
                    for (i in 0 until com.int(list, 3)) {
                        val control = com.find("GetSession", list, 4, i) ?: continue
                        try {
                            val session = com.query(control, SESSION_CONTROL)
                            try {
                                val process = com.int(session, 14)
                                if (process <= 0 || !PlayerNames.plays(app, name(com, session, process))) continue
                                if (com.int(session, 3) == 1) return process
                                quiet = -process
                            } finally {
                                com.release(session)
                            }
                        } finally {
                            com.release(control)
                        }
                    }
                    return quiet
                } finally {
                    com.release(list)
                }
            } finally {
                com.release(manager)
            }
        }

        private fun name(com: Com, session: Pointer, process: Int): String {
            val text = com.find("GetSessionInstanceIdentifier", session, 13) ?: return path(com, process)
            val name = try {
                com.wide(text)
            } finally {
                com.run("ole32", "CoTaskMemFree", text)
            }
            return if (PlayerNames.executable(name).endsWith(".exe")) name else path(com, process)
        }

        private fun path(com: Com, process: Int): String {
            val handle = com.run("kernel32", "OpenProcess", QUERY_NAME, 0, process).toLong()
            if (handle == 0L) return ""
            try {
                val text = Memory(PATH * 2L)
                val length = Memory(4)
                length.setInt(0, PATH)
                return if (com.run("kernel32", "QueryFullProcessImageNameW", handle, 0, text, length) == 0) "" else com.wide(text)
            } finally {
                com.run("kernel32", "CloseHandle", handle)
            }
        }
    }
}
