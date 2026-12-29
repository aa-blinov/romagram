package dev.romagram.patcher

import org.junit.Assert.assertEquals
import org.junit.Test

class ApkPatcherMetadataTest {
    @Test
    fun updateMetadataRewritesUntouchedAndPatchedDexHashesAndAppendsPayloadOnce() {
        val original = """
            .root_relative
            classes2.dex old_patched_sha secondary.dex01.Canary
            classes6.dex stale_untouched_sha secondary.dex05.Canary
            classes8.dex keep_other_sha secondary.dex07.Canary
        """.trimIndent() + "\n"

        val result = ApkPatcher.updateMetadata(
            original = original.toByteArray(Charsets.UTF_8),
            dexSha1ByName = mapOf(
                "classes2.dex" to "new_patched_sha",
                "classes6.dex" to "fresh_untouched_sha",
                "classes8.dex" to "fresh_classes8_sha"
            ),
            payloadSha1 = "payload_sha_1"
        ).toString(Charsets.UTF_8)

        val expected = """
            .root_relative
            classes2.dex new_patched_sha secondary.dex01.Canary
            classes6.dex fresh_untouched_sha secondary.dex05.Canary
            classes8.dex fresh_classes8_sha secondary.dex07.Canary
            classes33.dex payload_sha_1 secondary.dex32.Canary
        """.trimIndent() + "\n"

        assertEquals(expected, result)
    }

    @Test
    fun updateMetadataUpdatesExistingPayloadEntryWithoutDuplicating() {
        val original = """
            .root_relative
            classes6.dex stale_sha secondary.dex05.Canary
            classes33.dex old_payload_sha secondary.dex32.Canary
        """.trimIndent() + "\n"

        val result = ApkPatcher.updateMetadata(
            original = original.toByteArray(Charsets.UTF_8),
            dexSha1ByName = mapOf("classes6.dex" to "fresh_sha"),
            payloadSha1 = "new_payload_sha"
        ).toString(Charsets.UTF_8)

        val expected = """
            .root_relative
            classes6.dex fresh_sha secondary.dex05.Canary
            classes33.dex new_payload_sha secondary.dex32.Canary
        """.trimIndent() + "\n"

        assertEquals(expected, result)
    }

    @Test(expected = IllegalStateException::class)
    fun updateMetadataFailsWhenDexHashMissing() {
        val original = """
            .root_relative
            classes6.dex stale_sha secondary.dex05.Canary
            classes8.dex other_sha secondary.dex07.Canary
        """.trimIndent() + "\n"

        ApkPatcher.updateMetadata(
            original = original.toByteArray(Charsets.UTF_8),
            dexSha1ByName = mapOf("classes6.dex" to "fresh_sha"),
            payloadSha1 = "payload_sha"
        )
    }
}
