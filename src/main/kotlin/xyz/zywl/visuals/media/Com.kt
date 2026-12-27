/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.media

import com.sun.jna.Function
import com.sun.jna.Memory
import com.sun.jna.Native
import com.sun.jna.NativeLibrary
import com.sun.jna.Pointer
import com.sun.jna.WString

internal class ComFailure(what: String, @JvmField val code: Int) : Exception("$what failed (0x${Integer.toHexString(code)})") {
    companion object {
        const val NOT_READY = -2147024875
    }
}

internal class Com {
    private val cell = Memory(16)

    fun run(library: String, function: String, vararg args: Any?): Int =
        NativeLibrary.getInstance(library).getFunction(function).invoke(INT, args) as Int

    fun check(what: String, code: Int): Int {
        if (code < 0) throw ComFailure(what, code)
        return code
    }

    fun made(what: String, library: String, function: String, vararg args: Any?): Pointer {
        cell.clear()
        check(what, run(library, function, *args, cell))
        return cell.getPointer(0) ?: throw ComFailure(what, NOTHING)
    }

    fun call(self: Pointer, slot: Int, vararg args: Any?): Int {
        val entry = self.getPointer(0).getPointer(slot.toLong() * Native.POINTER_SIZE)
        return Function.getFunction(entry).invoke(INT, arrayOf<Any?>(self, *args)) as Int
    }

    fun find(what: String, self: Pointer, slot: Int, vararg args: Any?): Pointer? {
        cell.clear()
        check(what, call(self, slot, *args, cell))
        return cell.getPointer(0)
    }

    fun get(what: String, self: Pointer, slot: Int, vararg args: Any?): Pointer =
        find(what, self, slot, *args) ?: throw ComFailure(what, NOTHING)

    fun int(self: Pointer, slot: Int): Int {
        cell.clear()
        return if (call(self, slot, cell) < 0) 0 else cell.getInt(0)
    }

    fun long(self: Pointer, slot: Int): Long {
        cell.clear()
        return if (call(self, slot, cell) < 0) 0L else cell.getLong(0)
    }

    fun double(self: Pointer, slot: Int): Double {
        cell.clear()
        return if (call(self, slot, cell) < 0) 0.0 else cell.getDouble(0)
    }

    fun flag(self: Pointer, slot: Int): Boolean {
        cell.clear()
        return call(self, slot, cell) >= 0 && cell.getByte(0).toInt() != 0
    }

    fun text(self: Pointer, slot: Int): String {
        val handle = find("text", self, slot) ?: return ""
        try {
            cell.clear()
            val raw = NativeLibrary.getInstance(COMBASE).getFunction("WindowsGetStringRawBuffer").invoke(Pointer::class.java, arrayOf<Any?>(handle, cell)) as? Pointer
            val length = cell.getInt(0)
            return if (raw == null || length <= 0) "" else String(raw.getCharArray(0, Math.min(length, MAX_TEXT)))
        } finally {
            run(COMBASE, "WindowsDeleteString", handle)
        }
    }

    fun wide(text: Pointer): String {
        val out = StringBuilder()
        while (out.length < MAX_TEXT) {
            val c = text.getChar(out.length * 2L)
            if (c == '\u0000') break
            out.append(c)
        }
        return out.toString()
    }

    fun query(self: Pointer, id: Memory): Pointer = get("QueryInterface", self, 0, id)

    fun release(self: Pointer?) {
        if (self != null) call(self, RELEASE)
    }

    fun factory(name: String, id: Memory): Pointer {
        val text = made("WindowsCreateString", COMBASE, "WindowsCreateString", WString(name), name.length)
        try {
            return made(name, COMBASE, "RoGetActivationFactory", text, id)
        } finally {
            run(COMBASE, "WindowsDeleteString", text)
        }
    }

    fun await(what: String, operation: Pointer, results: Boolean, timeoutMs: Long): Pointer? {
        try {
            val info = query(operation, ASYNC_INFO)
            try {
                val until = System.nanoTime() + timeoutMs * 1_000_000L
                while (true) {
                    val status = int(info, 7)
                    if (status == 1) break
                    if (status != 0) throw ComFailure(what, int(info, 8))
                    if (System.nanoTime() > until) {
                        call(info, 9)
                        throw ComFailure(what, TIMEOUT)
                    }
                    Thread.sleep(3L)
                }
            } finally {
                release(info)
            }
            return if (results) find(what, operation, 8) else null
        } finally {
            release(operation)
        }
    }

    companion object {
        const val COMBASE = "combase"
        private const val RELEASE = 2
        private const val NOTHING = -2147467261
        private const val TIMEOUT = -2147023436
        private const val MAX_TEXT = 1024
        private val INT: Class<*> = Int::class.javaObjectType
        private val ASYNC_INFO = id("00000036-0000-0000-C000-000000000046")

        fun id(text: String): Memory {
            val hex = text.replace("-", "")
            val out = Memory(16)
            out.setInt(0, hex.substring(0, 8).toLong(16).toInt())
            out.setShort(4, hex.substring(8, 12).toInt(16).toShort())
            out.setShort(6, hex.substring(12, 16).toInt(16).toShort())
            for (i in 0 until 8) out.setByte(8L + i, hex.substring(16 + i * 2, 18 + i * 2).toInt(16).toByte())
            return out
        }
    }
}
