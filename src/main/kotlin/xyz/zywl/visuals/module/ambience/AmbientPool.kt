/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.ambience

internal class AmbientPool {
    @JvmField var capacity = 0
    @JvmField var count = 0
    @JvmField val tail: Int
    @JvmField var x: DoubleArray? = null
    @JvmField var y: DoubleArray? = null
    @JvmField var z: DoubleArray? = null
    @JvmField var px: DoubleArray? = null
    @JvmField var py: DoubleArray? = null
    @JvmField var pz: DoubleArray? = null
    @JvmField var vx: FloatArray? = null
    @JvmField var vy: FloatArray? = null
    @JvmField var vz: FloatArray? = null
    @JvmField var kx: FloatArray? = null
    @JvmField var ky: FloatArray? = null
    @JvmField var kz: FloatArray? = null
    @JvmField var tx: FloatArray? = null
    @JvmField var ty: FloatArray? = null
    @JvmField var tz: FloatArray? = null
    @JvmField var age: FloatArray? = null
    @JvmField var life: FloatArray? = null
    @JvmField var fadeIn: FloatArray? = null
    @JvmField var fadeOut: FloatArray? = null
    @JvmField var size: FloatArray? = null
    @JvmField var a: FloatArray? = null
    @JvmField var b: FloatArray? = null
    @JvmField var c: FloatArray? = null
    @JvmField var d: FloatArray? = null
    @JvmField var e: FloatArray? = null
    @JvmField var seed: IntArray? = null
    @JvmField var flags: IntArray? = null
    @JvmField var ground: DoubleArray? = null
    @JvmField var hx: DoubleArray? = null
    @JvmField var hy: DoubleArray? = null
    @JvmField var hz: DoubleArray? = null
    @JvmField var head: IntArray? = null
    @JvmField var filled: IntArray? = null

    constructor(capacity: Int, tail: Int) {
        this.tail = tail
        allocate(capacity)
    }

    private fun allocate(cap: Int) {
        capacity = cap
        x = grow(x, cap)
        y = grow(y, cap)
        z = grow(z, cap)
        px = grow(px, cap)
        py = grow(py, cap)
        pz = grow(pz, cap)
        ground = grow(ground, cap)
        vx = grow(vx, cap)
        vy = grow(vy, cap)
        vz = grow(vz, cap)
        kx = grow(kx, cap)
        ky = grow(ky, cap)
        kz = grow(kz, cap)
        tx = grow(tx, cap)
        ty = grow(ty, cap)
        tz = grow(tz, cap)
        age = grow(age, cap)
        life = grow(life, cap)
        fadeIn = grow(fadeIn, cap)
        fadeOut = grow(fadeOut, cap)
        size = grow(size, cap)
        a = grow(a, cap)
        b = grow(b, cap)
        c = grow(c, cap)
        d = grow(d, cap)
        e = grow(e, cap)
        seed = grow(seed, cap)
        flags = grow(flags, cap)
        head = grow(head, cap)
        filled = grow(filled, cap)
        if (tail > 0) {
            hx = grow(hx, cap * tail)
            hy = grow(hy, cap * tail)
            hz = grow(hz, cap * tail)
        }
    }

    fun ensureCapacity(cap: Int) {
        if (cap > capacity) {
            allocate(Math.max(cap, capacity + capacity / 2))
        }
    }

    fun add(px0: Double, py0: Double, pz0: Double, seedValue: Int): Int {
        if (count >= capacity) {
            return -1
        }
        val i = count++
        px!![i] = px0
        x!![i] = px0
        py!![i] = py0
        y!![i] = py0
        pz!![i] = pz0
        z!![i] = pz0
        ground!![i] = Double.NaN
        vz!![i] = 0.0f
        vy!![i] = 0.0f
        vx!![i] = 0.0f
        kz!![i] = 0.0f
        ky!![i] = 0.0f
        kx!![i] = 0.0f
        tx!![i] = Float.NaN
        age!![i] = 0.0f
        life!![i] = 1.0E9f
        fadeIn!![i] = 0.0f
        fadeOut!![i] = 1.0f
        size!![i] = 1.0f
        e!![i] = 0.0f
        d!![i] = 0.0f
        c!![i] = 0.0f
        b!![i] = 0.0f
        a!![i] = 0.0f
        seed!![i] = seedValue
        flags!![i] = 0
        head!![i] = 0
        filled!![i] = 0
        return i
    }

    fun teleport(i: Int, nx: Double, ny: Double, nz: Double) {
        px!![i] = nx
        x!![i] = nx
        py!![i] = ny
        y!![i] = ny
        pz!![i] = nz
        z!![i] = nz
        tx!![i] = Float.NaN
        filled!![i] = 0
        head!![i] = 0
    }

    fun record(i: Int) {
        if (tail == 0) {
            return
        }
        val h = (head!![i] + 1) % tail
        head!![i] = h
        val o = i * tail + h
        hx!![o] = x!![i]
        hy!![o] = y!![i]
        hz!![o] = z!![i]
        if (filled!![i] < tail) {
            val n = i
            filled!![n] = filled!![n] + 1
        }
    }

    fun historyIndex(i: Int, k: Int): Int {
        return i * tail + ((head!![i] - k) % tail + tail) % tail
    }

    fun remove(i: Int) {
        val last = --count
        if (i == count) {
            return
        }
        x!![i] = x!![last]
        y!![i] = y!![last]
        z!![i] = z!![last]
        px!![i] = px!![last]
        py!![i] = py!![last]
        pz!![i] = pz!![last]
        ground!![i] = ground!![last]
        vx!![i] = vx!![last]
        vy!![i] = vy!![last]
        vz!![i] = vz!![last]
        kx!![i] = kx!![last]
        ky!![i] = ky!![last]
        kz!![i] = kz!![last]
        tx!![i] = tx!![last]
        ty!![i] = ty!![last]
        tz!![i] = tz!![last]
        age!![i] = age!![last]
        life!![i] = life!![last]
        fadeIn!![i] = fadeIn!![last]
        fadeOut!![i] = fadeOut!![last]
        size!![i] = size!![last]
        a!![i] = a!![last]
        b!![i] = b!![last]
        c!![i] = c!![last]
        d!![i] = d!![last]
        e!![i] = e!![last]
        seed!![i] = seed!![last]
        flags!![i] = flags!![last]
        head!![i] = head!![last]
        filled!![i] = filled!![last]
        if (tail > 0) {
            System.arraycopy(hx, last * tail, hx, i * tail, tail)
            System.arraycopy(hy, last * tail, hy, i * tail, tail)
            System.arraycopy(hz, last * tail, hz, i * tail, tail)
        }
    }

    fun clear() {
        count = 0
    }

    private companion object {
        fun grow(old: DoubleArray?, n: Int): DoubleArray {
            val result = DoubleArray(n)
            if (old != null) {
                System.arraycopy(old, 0, result, 0, Math.min(old.size, n))
            }
            return result
        }

        fun grow(old: FloatArray?, n: Int): FloatArray {
            val result = FloatArray(n)
            if (old != null) {
                System.arraycopy(old, 0, result, 0, Math.min(old.size, n))
            }
            return result
        }

        fun grow(old: IntArray?, n: Int): IntArray {
            val result = IntArray(n)
            if (old != null) {
                System.arraycopy(old, 0, result, 0, Math.min(old.size, n))
            }
            return result
        }
    }
}
