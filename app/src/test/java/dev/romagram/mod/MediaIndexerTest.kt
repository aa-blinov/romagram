package dev.romagram.mod

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaIndexerTest {
    private val sampleJson = """
        {
          "tray": [
            {
              "user": {"pk": "42", "username": "alice_owner", "full_name": "Alice Wonder"},
              "items": [
                {
                  "pk": "story_1",
                  "media_type": 1,
                  "user": {"pk": "99", "username": "reshared_user"},
                  "caption": {"text": "Morning coffee   in   the park!"},
                  "image_versions2": {
                    "candidates": [
                      {"width": 320, "height": 320, "url": "https://cdn.ig/s320.jpg?a=1"},
                      {"width": 1080, "height": 1920, "url": "https://cdn.ig/s1080.jpg?a=1"}
                    ]
                  }
                }
              ]
            }
          ],
          "feed_items": [
            {
              "media_or_ad": {
                "pk": "post_1",
                "media_type": 8,
                "user": {"pk": "42"},
                "caption": "Carousel   trip   photos",
                "carousel_media": [
                  {"image_versions2": {"candidates": [{"width": 720, "height": 720, "url": "https://cdn.ig/c1.jpg?x=2"}]}},
                  {"video_versions": [{"width": 480, "height": 854, "url": "https://cdn.ig/c2.mp4?x=2", "bandwidth": 500}]}
                ]
              }
            }
          ]
        }
    """.trimIndent()

    @Test
    fun indexParsedDocsAndIndexRawBytesMatch() {
        val url = "https://i.instagram.com/api/v1/feed/timeline/"
        val cacheA = MediaCache(10)
        val dirA = UserDirectory(10)
        val countA = MediaIndexer.indexParsedDocs(url, listOf(JSONObject(sampleJson)), cacheA, dirA)

        val cacheB = MediaCache(10)
        val dirB = UserDirectory(10)
        val compact = JSONObject(sampleJson).toString() + "\n"
        val raw = compact.toByteArray(Charsets.UTF_8)
        val countB = MediaIndexer.indexRawBytes(url, raw, raw.size, cacheB, dirB)

        assertEquals(2, countA)
        assertEquals(countA, countB)
        assertEquals("alice_owner", dirA.lookup("42"))
        assertEquals("reshared_user", dirA.lookup("99"))

        val snapA = cacheA.snapshotDescending()
        val snapB = cacheB.snapshotDescending()
        assertEquals(snapA.map { it.key }, snapB.map { it.key })

        // Story retains inherited container owner "alice_owner".
        val story = snapA.first { it.key == "story_1" }
        assertEquals("alice_owner", story.username)
        assertTrue(story.aliases.contains("alice_owner"))
        assertTrue(story.aliases.contains("reshared_user"))
        assertEquals("https://cdn.ig/s1080.jpg?a=1", story.imageUrl)
        assertTrue(story.matchPaths.contains("https://cdn.ig/s1080.jpg"))
        assertEquals("morning coffee in the park!", story.normalizedCaption)

        // Post resolves username from userDirectory when only pk is present.
        val post = snapA.first { it.key == "post_1" }
        assertEquals("alice_owner", post.username)
        assertEquals(2, post.slides.size)
        assertEquals("https://cdn.ig/c2.mp4?x=2", post.slides[1].videoUrl)
    }

    @Test
    fun scoreCandidatesUsesPreNormalizedFieldsAndFormatLabel() {
        val url = "https://i.instagram.com/api/v1/feed/timeline/"
        val cache = MediaCache(10)
        val dir = UserDirectory(10)
        MediaIndexer.indexParsedDocs(url, listOf(JSONObject(sampleJson)), cache, dir)

        val scored = MediaIndexer.scoreCandidates(
            cache.snapshotDescending(),
            listOf("@alice_owner", "Morning coffee in the park!")
        )
        assertEquals(2, scored.size)
        assertEquals("story_1", scored[0].entry.key)
        assertEquals(180, scored[0].score)
        assertTrue(MediaIndexer.formatEntryLabel(scored[0].entry).contains("@alice_owner"))
        assertTrue(MediaIndexer.formatEntryLabel(scored[1].entry).contains("carousel 2"))
    }

    @Test
    fun mediaCacheAndUserDirectoryEnforceLruAndTrim() {
        val dir = UserDirectory(3)
        dir.putAll(mapOf("1" to "a", "2" to "b", "3" to "c"))
        assertEquals("a", dir.lookup("1")) // touch "1"
        dir.putAll(mapOf("4" to "d"))
        assertNull(dir.lookup("2")) // "2" was least recently used
        dir.trimTo(1)
        assertEquals(1, dir.size())
        dir.clear()
        assertEquals(0, dir.size())

        val cache = MediaCache(2)
        val e1 = MediaEntry("1", "u1", emptySet(), "", "", 1, null, null, emptyList(), emptySet(), 0, 0)
        val e2 = e1.copy(key = "2", username = "u2")
        val e3 = e1.copy(key = "3", username = "u3")
        cache.putAll(listOf(e1, e2, e3))
        assertEquals(2, cache.size())
        assertEquals(listOf("3", "2"), cache.snapshotDescending().map { it.key })
        cache.trimTo(1)
        assertEquals(1, cache.size())
        assertEquals("3", cache.snapshotDescending()[0].key)
    }

    @Test
    fun avatarDirectoryIndexesHdUrlsByUsernameUserIdAndThumbPath() {
        val json = """
            {
              "user": {
                "pk": "777",
                "username": "Alice_HD",
                "profile_pic_url": "https://cdn.ig/thumb.jpg?stp=s150",
                "hd_profile_pic_url_info": {"url": "https://cdn.ig/hd_full.jpg?stp=s1080"}
              }
            }
        """.trimIndent()
        val avatars = AvatarDirectory(10)
        val cache = MediaCache(10)
        val users = UserDirectory(10)
        val raw = JSONObject(json).toString().toByteArray(Charsets.UTF_8)
        MediaIndexer.indexRawBytes("https://i.instagram.com/api/v1/users/777/info/", raw, raw.size, cache, users, avatars)
        assertEquals("https://cdn.ig/hd_full.jpg?stp=s1080", avatars.lookupByUsername("alice_hd"))
        assertEquals("https://cdn.ig/hd_full.jpg?stp=s1080", avatars.lookupByUserId("777"))
        assertEquals("https://cdn.ig/hd_full.jpg?stp=s1080", avatars.lookupByThumbPath("https://cdn.ig/thumb.jpg"))
        avatars.trimTo(0)
        assertEquals(0, avatars.size())
    }
}
