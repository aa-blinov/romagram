package dev.romagram.mod

import java.lang.ref.ReferenceQueue
import java.lang.ref.WeakReference
import java.util.ArrayDeque
import java.util.HashSet
import java.util.IdentityHashMap
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReferenceArray

/**
 * Small identity-keyed set with a hard size cap. Used for hook guards keyed by
 * short-lived Instagram view/list/builder instances so they can never grow for
 * the whole process lifetime.
 */
class BoundedIdentitySet(private val maxSize: Int) {
    private val map = IdentityHashMap<Any, Boolean>()
    private val order = ArrayDeque<Any>()

    @Synchronized
    fun contains(key: Any): Boolean = map.containsKey(key)

    @Synchronized
    fun add(key: Any) {
        addIfAbsent(key)
    }

    @Synchronized
    fun addIfAbsent(key: Any): Boolean {
        if (map.containsKey(key)) return false
        map[key] = true
        order.addLast(key)
        while (map.size > maxSize && order.isNotEmpty()) {
            val oldest = order.removeFirst()
            map.remove(oldest)
        }
        return true
    }

    @Synchronized
    fun remove(key: Any): Boolean {
        if (map.remove(key) == null) return false
        val it = order.iterator()
        while (it.hasNext()) {
            if (it.next() === key) {
                it.remove()
                break
            }
        }
        return true
    }

    @Synchronized
    fun clear() {
        map.clear()
        order.clear()
    }

    @Synchronized
    fun size(): Int = map.size
}

/**
 * Fixed-capacity lock-free identity ring cache for hot passthrough checks.
 * Trades strict LRU eviction for zero locks and zero allocations per lookup.
 */
class IdentityRingCache(capacity: Int = 64) {
    init {
        require(capacity > 0 && (capacity and (capacity - 1)) == 0) {
            "Capacity must be a power of two: $capacity"
        }
    }

    private val mask = capacity - 1
    private val slots = AtomicReferenceArray<Any?>(capacity)
    private val cursor = AtomicInteger(0)

    fun contains(item: Any): Boolean {
        for (i in 0..mask) {
            if (slots.get(i) === item) return true
        }
        return false
    }

    fun add(item: Any) {
        if (contains(item)) return
        val idx = cursor.getAndIncrement() and mask
        slots.set(idx, item)
    }

    fun remove(item: Any) {
        for (i in 0..mask) {
            if (slots.get(i) === item) {
                slots.compareAndSet(i, item, null)
            }
        }
    }

    fun clear() {
        for (i in 0..mask) {
            slots.set(i, null)
        }
    }
}

/**
 * Identity-keyed weak set backed by a ReferenceQueue. Avoids strongly retaining
 * short-lived Android Views and their hosting Activities.
 */
class WeakIdentitySet<T : Any> {
    private val queue = ReferenceQueue<T>()
    private val refs = HashSet<IdentityWeakRef<T>>()

    private class IdentityWeakRef<T : Any>(
        referent: T,
        queue: ReferenceQueue<T>?
    ) : WeakReference<T>(referent, queue) {
        private val hash = System.identityHashCode(referent)

        override fun hashCode(): Int = hash

        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (other !is IdentityWeakRef<*>) return false
            val a = get() ?: return false
            val b = other.get() ?: return false
            return a === b
        }
    }

    private fun expungeStale() {
        while (true) {
            val stale = queue.poll() ?: break
            refs.remove(stale)
        }
    }

    @Synchronized
    fun contains(key: T): Boolean {
        expungeStale()
        return refs.contains(IdentityWeakRef(key, null))
    }

    @Synchronized
    fun addIfAbsent(key: T): Boolean {
        expungeStale()
        return refs.add(IdentityWeakRef(key, queue))
    }

    @Synchronized
    fun remove(key: T): Boolean {
        expungeStale()
        return refs.remove(IdentityWeakRef(key, null))
    }

    @Synchronized
    fun clear() {
        refs.clear()
        while (queue.poll() != null) {
            // Drain queue.
        }
    }

    @Synchronized
    fun size(): Int {
        expungeStale()
        return refs.size
    }
}
