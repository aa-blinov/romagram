package dev.romagram.mod

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BoundedIdentitySetTest {
    @Test
    fun evictsOldestIdentityKeys() {
        val set = BoundedIdentitySet(3)
        val a = Any()
        val b = Any()
        val c = Any()
        val d = Any()
        set.add(a)
        set.add(b)
        set.add(c)
        assertTrue(set.contains(a))
        set.add(d)
        assertFalse(set.contains(a))
        assertTrue(set.contains(b))
        assertTrue(set.contains(c))
        assertTrue(set.contains(d))
        assertTrue(set.size() == 3)
    }

    @Test
    fun addSameKeyDoesNotGrow() {
        val set = BoundedIdentitySet(2)
        val key = Any()
        set.add(key)
        set.add(key)
        assertTrue(set.size() == 1)
    }

    @Test
    fun identityNotEquals() {
        val set = BoundedIdentitySet(4)
        val first = StringBuilder("x")
        val second = StringBuilder("x")
        set.add(first)
        assertTrue(set.contains(first))
        assertFalse(set.contains(second))
    }

    @Test
    fun addIfAbsentReturnsTrueOnlyOnce() {
        val set = BoundedIdentitySet(2)
        val a = Any()
        val b = Any()
        val c = Any()
        assertTrue(set.addIfAbsent(a))
        assertFalse(set.addIfAbsent(a))
        assertTrue(set.addIfAbsent(b))
        assertTrue(set.addIfAbsent(c))
        assertFalse(set.contains(a))
        assertTrue(set.size() == 2)
    }

    @Test
    fun removeAndClearWork() {
        val set = BoundedIdentitySet(4)
        val a = Any()
        val b = Any()
        set.add(a)
        set.add(b)
        assertTrue(set.remove(a))
        assertFalse(set.remove(a))
        assertFalse(set.contains(a))
        assertTrue(set.contains(b))
        set.clear()
        assertTrue(set.size() == 0)
        assertFalse(set.contains(b))
    }

    @Test
    fun identityRingCacheTracksIdentityRemoveAndWrapAround() {
        val ring = IdentityRingCache(4)
        val a = StringBuilder("same")
        val b = StringBuilder("same")
        val c = Any()
        val d = Any()
        val e = Any()
        ring.add(a)
        assertTrue(ring.contains(a))
        assertFalse(ring.contains(b))
        ring.add(a)
        ring.add(b)
        ring.add(c)
        ring.add(d)
        assertTrue(ring.contains(a))
        assertTrue(ring.contains(d))
        ring.add(e)
        assertFalse(ring.contains(a))
        assertTrue(ring.contains(e))
        ring.remove(c)
        assertFalse(ring.contains(c))
        assertTrue(ring.contains(e))
        ring.clear()
        assertFalse(ring.contains(b))
        assertFalse(ring.contains(d))
        assertFalse(ring.contains(e))
    }

    @Test
    fun weakIdentitySetUsesIdentityAndSupportsAddRemoveClear() {
        val set = WeakIdentitySet<StringBuilder>()
        val first = StringBuilder("same")
        val second = StringBuilder("same")
        assertTrue(set.addIfAbsent(first))
        assertFalse(set.addIfAbsent(first))
        assertTrue(set.contains(first))
        assertFalse(set.contains(second))
        assertTrue(set.addIfAbsent(second))
        assertTrue(set.size() == 2)
        assertTrue(set.remove(first))
        assertFalse(set.remove(first))
        assertFalse(set.contains(first))
        assertTrue(set.contains(second))
        set.clear()
        assertTrue(set.size() == 0)
        assertFalse(set.contains(second))
    }
}
