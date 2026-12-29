package dev.romagram.mod

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DirectFeatureRulesTest {
    @Test
    fun marksDeletedTextIdempotentlyInEnAndRu() {
        assertEquals("[Deleted] Hello", DirectFeatureRules.markDeletedText("Hello", russianLocale = false))
        assertEquals("[Удалено] Привет", DirectFeatureRules.markDeletedText("Привет", russianLocale = true))
        assertEquals("[Deleted] Hello", DirectFeatureRules.markDeletedText("[Deleted] Hello", russianLocale = false))
        assertEquals("[Удалено] Привет", DirectFeatureRules.markDeletedText("[Удалено] Привет", russianLocale = true))
        assertEquals("[Deleted]", DirectFeatureRules.markDeletedText(null, russianLocale = false))
        assertEquals("[Удалено]", DirectFeatureRules.markDeletedText("   ", russianLocale = true))
    }

    @Test
    fun rewritesViewOnceModesToPermanent() {
        assertEquals("permanent", DirectFeatureRules.rewriteViewOnceMode("once"))
        assertEquals("permanent", DirectFeatureRules.rewriteViewOnceMode("replayable"))
        assertEquals("permanent", DirectFeatureRules.rewriteViewOnceMode("permanent"))
        assertEquals("other", DirectFeatureRules.rewriteViewOnceMode("other"))
        assertNull(DirectFeatureRules.rewriteViewOnceMode(null))
    }

    @Test
    fun antiDeleteStoreEnforcesLruAndRoundTripsJson() {
        val store = DirectAntiDeleteStore(maxEntries = 2)
        store.record("m1", "t1", "first", 100L)
        store.record("m2", "t1", "second", 200L)
        assertEquals("first", store.lookup("m1")?.text) // touch m1
        store.record("m3", "t2", "third", 300L)
        assertFalse(store.contains("m2"))
        assertTrue(store.contains("m1"))
        assertTrue(store.contains("m3"))

        val json = store.toJsonString()
        val restored = DirectAntiDeleteStore(maxEntries = 5)
        restored.loadFromJsonString(json)
        assertEquals(2, restored.size())
        assertEquals("first", restored.lookup("m1")?.text)
        assertEquals("third", restored.lookup("m3")?.text)
        restored.trimTo(1)
        assertEquals(1, restored.size())
    }
}
