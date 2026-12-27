package dev.romagram.mod

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FeedQualityPatcherTest {
    private fun sampleRoot(): JSONObject {
        return JSONObject(
            """
            {
              "feed_items": [
                {
                  "media_or_ad": {
                    "pk": "1",
                    "image_versions2": {
                      "candidates": [
                        {"width": 150, "height": 150, "url": "u150"},
                        {"width": 320, "height": 320, "url": "u320"},
                        {"width": 720, "height": 720, "url": "u720"},
                        {"width": 1080, "height": 1080, "url": "u1080"}
                      ]
                    },
                    "video_versions": [
                      {"width": 480, "height": 854, "url": "v480", "bandwidth": 400000},
                      {"width": 720, "height": 1280, "url": "v720", "bandwidth": 1200000},
                      {"width": 1080, "height": 1920, "url": "v1080", "bandwidth": 2500000}
                    ],
                    "carousel_media": [
                      {
                        "image_versions2": {
                          "candidates": [
                            {"width": 200, "height": 200, "url": "c200"},
                            {"width": 900, "height": 900, "url": "c900"}
                          ]
                        }
                      }
                    ]
                  }
                }
              ]
            }
            """.trimIndent()
        )
    }

    private fun imageUrls(root: JSONObject): List<String> {
        val out = ArrayList<String>()
        val items = root.getJSONArray("feed_items")
        val media = items.getJSONObject(0).getJSONObject("media_or_ad")
        val cands = media.getJSONObject("image_versions2").getJSONArray("candidates")
        for (i in 0 until cands.length()) out.add(cands.getJSONObject(i).getString("url"))
        return out
    }

    private fun videoUrls(root: JSONObject): List<String> {
        val media = root.getJSONArray("feed_items").getJSONObject(0).getJSONObject("media_or_ad")
        val versions = media.getJSONArray("video_versions")
        val out = ArrayList<String>()
        for (i in 0 until versions.length()) out.add(versions.getJSONObject(i).getString("url"))
        return out
    }

    @Test
    fun autoLeavesCandidatesUntouched() {
        val root = sampleRoot()
        assertEquals(0, FeedQualityPatcher.rewriteInPlace(root, FeedQuality.AUTO))
        assertEquals(listOf("u150", "u320", "u720", "u1080"), imageUrls(root))
        assertEquals(listOf("v480", "v720", "v1080"), videoUrls(root))
    }

    @Test
    fun saverKeepsLargestCandidateUpTo480() {
        val root = sampleRoot()
        assertTrue(FeedQualityPatcher.rewriteInPlace(root, FeedQuality.SAVER) > 0)
        assertEquals(listOf("u320"), imageUrls(root))
        assertEquals(listOf("v480"), videoUrls(root))
        val carousel = root.getJSONArray("feed_items").getJSONObject(0)
            .getJSONObject("media_or_ad").getJSONArray("carousel_media")
            .getJSONObject(0).getJSONObject("image_versions2").getJSONArray("candidates")
        assertEquals(1, carousel.length())
        assertEquals("c200", carousel.getJSONObject(0).getString("url"))
    }

    @Test
    fun balancedAndHighPickExpectedCandidates() {
        val balanced = sampleRoot()
        FeedQualityPatcher.rewriteInPlace(balanced, FeedQuality.BALANCED)
        assertEquals(listOf("u720"), imageUrls(balanced))
        assertEquals(listOf("v720"), videoUrls(balanced))

        val high = sampleRoot()
        FeedQualityPatcher.rewriteInPlace(high, FeedQuality.HIGH)
        assertEquals(listOf("u1080"), imageUrls(high))
        assertEquals(listOf("v1080"), videoUrls(high))
    }

    @Test
    fun rewriteIsIdempotent() {
        val root = sampleRoot()
        FeedQualityPatcher.rewriteInPlace(root, FeedQuality.SAVER)
        assertEquals(0, FeedQualityPatcher.rewriteInPlace(root, FeedQuality.SAVER))
        assertEquals(listOf("u320"), imageUrls(root))
    }

    @Test
    fun fallsBackToSmallestWhenEverythingIsAboveTarget() {
        val root = JSONObject(
            """{"image_versions2":{"candidates":[{"width":1080,"height":1080,"url":"big"},{"width":720,"height":720,"url":"mid"}]}}"""
        )
        FeedQualityPatcher.rewriteInPlace(root, FeedQuality.SAVER)
        val c = root.getJSONObject("image_versions2").getJSONArray("candidates")
        assertEquals(1, c.length())
        assertEquals("mid", c.getJSONObject(0).getString("url"))
    }

    @Test
    fun fromKeyResolvesKnownValuesAndFallsBackToAuto() {
        assertEquals(FeedQuality.AUTO, FeedQuality.fromKey(null))
        assertEquals(FeedQuality.AUTO, FeedQuality.fromKey("unknown"))
        assertEquals(FeedQuality.SAVER, FeedQuality.fromKey("saver"))
        assertEquals(FeedQuality.BALANCED, FeedQuality.fromKey("balanced"))
        assertEquals(FeedQuality.HIGH, FeedQuality.fromKey("high"))
    }

    @Test
    fun rewritesNestedAdditionalCandidatesAndHandlesLargeTree() {
        val root = JSONObject(
            """
            {
              "image_versions2": {
                "candidates": [
                  {"width": 320, "height": 320, "url": "main320"},
                  {"width": 1080, "height": 1080, "url": "main1080"}
                ],
                "additional_candidates": {
                  "first_frame": {
                    "image_versions2": {
                      "candidates": [
                        {"width": 240, "height": 240, "url": "ff240"},
                        {"width": 960, "height": 960, "url": "ff960"}
                      ]
                    }
                  }
                }
              },
              "video_versions": [
                {"width": 360, "height": 640, "url": "v360"},
                {"width": 1080, "height": 1920, "url": "v1080"}
              ]
            }
            """.trimIndent()
        )
        val changed = FeedQualityPatcher.rewriteInPlace(root, FeedQuality.SAVER)
        assertEquals(3, changed)
        val ff = root.getJSONObject("image_versions2")
            .getJSONObject("additional_candidates")
            .getJSONObject("first_frame")
            .getJSONObject("image_versions2")
            .getJSONArray("candidates")
        assertEquals(1, ff.length())
        assertEquals("ff240", ff.getJSONObject(0).getString("url"))
    }
}
