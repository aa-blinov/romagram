package dev.romagram.mod

import java.util.ArrayDeque
import java.util.IdentityHashMap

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
        if (map.containsKey(key)) return
        map[key] = true
        order.addLast(key)
        while (map.size > maxSize && order.isNotEmpty()) {
            val oldest = order.removeFirst()
            map.remove(oldest)
        }
    }

    @Synchronized
    fun size(): Int = map.size
}
