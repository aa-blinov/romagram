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
}
