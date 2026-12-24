/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.hook

import java.lang.reflect.Field
import java.lang.reflect.Modifier
import sun.misc.Unsafe
import xyz.zywl.visuals.core.Core

object Swap {
    private val UNSAFE: Unsafe? = loadUnsafe()

    @JvmStatic
    fun <T, S : T> upgrade(current: Any?, base: Class<T>, sub: Class<S>): S? {
        if (current == null || UNSAFE == null) {
            return null
        }
        val c = current.javaClass
        if (c == sub) {
            return sub.cast(current)
        }
        if (!(c == base || c.superclass == base && c.name == sub.name)) {
            Core.LOG.warn("Hooks: {} is a {}, not a plain {}; that hook stays off", base.simpleName, c.name, base.name)
            return null
        }
        return copy(current, base, sub)
    }

    @JvmStatic
    fun <T> downgrade(current: Any?, base: Class<T>): T? {
        if (current == null || UNSAFE == null || current.javaClass == base) {
            return base.cast(current)
        }
        return copy(current, base, base)
    }

    @JvmStatic
    fun ours(o: Any?, sub: Class<*>): Boolean = o != null && o.javaClass.name == sub.name

    private fun <S> copy(from: Any, base: Class<*>, to: Class<S>): S? {
        val unsafe = UNSAFE!!
        return try {
            val o = unsafe.allocateInstance(to)
            var k: Class<*>? = base
            while (k != null && k != Any::class.java) {
                for (f in k.declaredFields) {
                    if (Modifier.isStatic(f.modifiers)) {
                        continue
                    }
                    val off = unsafe.objectFieldOffset(f)
                    when (f.type) {
                        Int::class.javaPrimitiveType -> unsafe.putInt(o, off, unsafe.getInt(from, off))
                        Float::class.javaPrimitiveType -> unsafe.putFloat(o, off, unsafe.getFloat(from, off))
                        Double::class.javaPrimitiveType -> unsafe.putDouble(o, off, unsafe.getDouble(from, off))
                        Long::class.javaPrimitiveType -> unsafe.putLong(o, off, unsafe.getLong(from, off))
                        Boolean::class.javaPrimitiveType -> unsafe.putBoolean(o, off, unsafe.getBoolean(from, off))
                        Byte::class.javaPrimitiveType -> unsafe.putByte(o, off, unsafe.getByte(from, off))
                        Short::class.javaPrimitiveType -> unsafe.putShort(o, off, unsafe.getShort(from, off))
                        Char::class.javaPrimitiveType -> unsafe.putChar(o, off, unsafe.getChar(from, off))
                        else -> unsafe.putObject(o, off, unsafe.getObject(from, off))
                    }
                }
                k = k.superclass
            }
            to.cast(o)
        } catch (t: Throwable) {
            Core.LOG.error("Hooks: could not copy a {}", base.name, t)
            null
        }
    }

    @JvmStatic
    fun set(f: Field?, owner: Any?, value: Any?) {
        if (f == null || UNSAFE == null) {
            return
        }
        UNSAFE.putObject(owner, UNSAFE.objectFieldOffset(f), value)
    }

    @JvmStatic
    fun getInt(f: Field?, owner: Any?): Int {
        if (f == null || UNSAFE == null) {
            return 0
        }
        return UNSAFE.getInt(owner, UNSAFE.objectFieldOffset(f))
    }

    @JvmStatic
    fun setInt(f: Field?, owner: Any?, value: Int) {
        if (f == null || UNSAFE == null) {
            return
        }
        UNSAFE.putInt(owner, UNSAFE.objectFieldOffset(f), value)
    }

    @JvmStatic
    fun setBoolean(f: Field?, owner: Any?, value: Boolean) {
        if (f == null || UNSAFE == null) {
            return
        }
        UNSAFE.putBoolean(owner, UNSAFE.objectFieldOffset(f), value)
    }

    @JvmStatic
    fun rebind(holder: Any?, from: Any?, to: Any?) {
        if (holder == null || from == null || UNSAFE == null) {
            return
        }
        var k: Class<*>? = holder.javaClass
        while (k != null && k != Any::class.java) {
            for (f in k.declaredFields) {
                if (Modifier.isStatic(f.modifiers) || f.type.isPrimitive) {
                    continue
                }
                val off = UNSAFE.objectFieldOffset(f)
                if (UNSAFE.getObject(holder, off) === from) {
                    UNSAFE.putObject(holder, off, to)
                }
            }
            k = k.superclass
        }
    }

    @JvmStatic
    fun get(f: Field?, owner: Any?): Any? {
        if (f == null || UNSAFE == null) {
            return null
        }
        return UNSAFE.getObject(owner, UNSAFE.objectFieldOffset(f))
    }

    private fun loadUnsafe(): Unsafe? = try {
        val f = Unsafe::class.java.getDeclaredField("theUnsafe")
        f.isAccessible = true
        f.get(null) as Unsafe
    } catch (t: Throwable) {
        Core.LOG.error("Hooks: no Unsafe, so none of the swapped-in hooks can install", t)
        null
    }
}
