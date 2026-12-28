package dev.romagram.mod

import java.util.ArrayDeque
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
